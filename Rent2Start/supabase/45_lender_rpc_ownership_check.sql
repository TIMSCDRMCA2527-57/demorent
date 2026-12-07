-- supabase/45_lender_rpc_ownership_check.sql
-- Security fix: lender RPCs (migration 33) accept a client-supplied p_lender_id
-- and only check that the caller has the LENDER role. A malicious lender could
-- pass ANOTHER lender's UUID and read their earnings / requests / products.
-- Fix: enforce p_lender_id = auth.uid() in every lender RPC.
-- The Android client already passes its own SessionManager userId, so this is
-- transparent to legitimate use.

-- ── 1. get_lender_dashboard_stats ────────────────────────────────────
create or replace function public.get_lender_dashboard_stats(p_lender_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_result jsonb;
  v_total_products int;
  v_active_rentals int;
  v_pending_requests int;
  v_total_earnings numeric;
  v_current_month_earnings numeric;
  v_pending_payments numeric;
  v_completed_payments numeric;
  v_total_completed int;
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;

  select count(*) into v_total_products from public.products where lender_id = p_lender_id;

  select count(*) into v_active_rentals
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL');

  select count(*) into v_pending_requests
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status = 'PENDING_LENDER_APPROVAL';

  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_total_earnings
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED') and o.payment_status = 'COMPLETED';

  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_current_month_earnings
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED')
    and o.payment_status = 'COMPLETED' and date_trunc('month', o.updated_at) = date_trunc('month', now());

  select coalesce(sum(oi.unit_price), 0)
  into v_pending_payments
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL') and o.payment_status = 'PENDING';

  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_completed_payments
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED') and o.payment_status = 'COMPLETED';

  select count(*) into v_total_completed
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED');

  v_result := jsonb_build_object(
    'totalProductsListed', v_total_products,
    'activeRentals', v_active_rentals,
    'pendingRequests', v_pending_requests,
    'totalEarnings', v_total_earnings,
    'currentMonthEarnings', v_current_month_earnings,
    'pendingPayments', v_pending_payments,
    'completedRentalPayments', v_completed_payments,
    'totalCompletedRentals', v_total_completed,
    'productViews', 0,
    'bookingConversionRate', 0,
    'averageRating', 0,
    'totalReviews', 0
  );
  return v_result;
end;
$$;
grant execute on function public.get_lender_dashboard_stats(uuid) to authenticated;

-- ── 2. get_lender_rental_requests ────────────────────────────────────
create or replace function public.get_lender_rental_requests(
  p_lender_id uuid,
  p_status text default null,
  p_limit int default 20,
  p_offset int default 0
)
returns table (
  id uuid, order_id uuid, product_id uuid, lender_id uuid, renter_id uuid,
  renter_name text, renter_phone text, renter_avatar_url text,
  product_title text, product_image_url text,
  start_at timestamptz, end_at timestamptz, rental_plan text,
  unit_price numeric, deposit numeric, quantity int,
  status text, created_at timestamptz, updated_at timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;

  return query
  select
    oi.id, o.id as order_id, oi.product_id, p.lender_id, o.user_id as renter_id,
    pr.full_name as renter_name, pr.phone as renter_phone, pr.avatar_url as renter_avatar_url,
    p.title as product_title,
    (select pi.image_url from public.product_images pi where pi.product_id = p.id order by pi.sort_order limit 1) as product_image_url,
    oi.start_at, oi.end_at, oi.rental_plan::text, oi.unit_price, oi.deposit, oi.quantity,
    o.status, o.created_at, o.updated_at
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  left join public.profiles pr on pr.id = o.user_id
  where p.lender_id = p_lender_id and (p_status is null or o.status = p_status)
  order by o.created_at desc
  limit p_limit offset p_offset;
end;
$$;
grant execute on function public.get_lender_rental_requests(uuid, text, int, int) to authenticated;

-- ── 3. get_lender_transactions ───────────────────────────────────────
create or replace function public.get_lender_transactions(
  p_lender_id uuid,
  p_status text default null,
  p_limit int default 50,
  p_offset int default 0
)
returns table (
  id uuid, order_id uuid, product_id uuid, product_title text,
  renter_id uuid, renter_name text, amount numeric, platform_fee numeric,
  lender_amount numeric, status text, payment_method text,
  payout_status text, payout_date timestamptz,
  created_at timestamptz, completed_at timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;

  return query
  select
    oi.id, o.id as order_id, oi.product_id, p.title as product_title,
    o.user_id as renter_id, pr.full_name as renter_name,
    oi.unit_price as amount,
    (oi.unit_price * coalesce(oi.commission_rate, 0.10) / 100) as platform_fee,
    (oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)) as lender_amount,
    o.status, o.payment_method,
    case when o.payment_status = 'COMPLETED' then 'PAID'
         when o.payment_status = 'PENDING' then 'PENDING'
         else 'FAILED' end as payout_status,
    case when o.payment_status = 'COMPLETED' then o.updated_at else null end as payout_date,
    o.created_at,
    case when o.status in ('COMPLETED', 'RETURNED') then o.updated_at else null end as completed_at
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  left join public.profiles pr on pr.id = o.user_id
  where p.lender_id = p_lender_id and (p_status is null or o.payment_status = p_status)
  order by o.created_at desc
  limit p_limit offset p_offset;
end;
$$;
grant execute on function public.get_lender_transactions(uuid, text, int, int) to authenticated;

-- ── 4. accept_rental_request ─────────────────────────────────────────
create or replace function public.accept_rental_request(p_request_id uuid, p_lender_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;
  if not exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.id = p_request_id and p.lender_id = p_lender_id
  ) then
    raise exception 'request not found or not authorized';
  end if;

  update public.orders
  set status = 'CONFIRMED', updated_at = now()
  where id = (select order_id from public.order_items where id = p_request_id)
    and status = 'PENDING_LENDER_APPROVAL';

  if not found then
    raise exception 'request already processed or invalid status';
  end if;
end;
$$;
grant execute on function public.accept_rental_request(uuid, uuid) to authenticated;

-- ── 5. reject_rental_request ─────────────────────────────────────────
create or replace function public.reject_rental_request(
  p_request_id uuid, p_lender_id uuid, p_reason text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;
  if not exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.id = p_request_id and p.lender_id = p_lender_id
  ) then
    raise exception 'request not found or not authorized';
  end if;

  update public.orders
  set status = 'CANCELLED', updated_at = now()
  where id = (select order_id from public.order_items where id = p_request_id)
    and status = 'PENDING_LENDER_APPROVAL';

  if not found then
    raise exception 'request already processed or invalid status';
  end if;
end;
$$;
grant execute on function public.reject_rental_request(uuid, uuid, text) to authenticated;