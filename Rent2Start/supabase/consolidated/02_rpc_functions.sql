-- ============================================================================
-- CONSOLIDATED MIGRATION 02: RPC FUNCTIONS
-- Run AFTER 01_rls_policies.sql - All security-definer RPC functions
-- ============================================================================

-- ============================================================================
-- AUTH / PROFILE RPCs
-- ============================================================================

-- Get email by mobile (for mobile login)
create or replace function public.get_email_by_mobile(p_mobile text)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare v_email text;
begin
  select u.email into v_email
  from public.profiles p
  join auth.users u on u.id = p.id
  where p.mobile = p_mobile
  limit 1;
  return v_email; -- null if no match
end;
$$;
revoke all on function public.get_email_by_mobile(text) from public;
grant execute on function public.get_email_by_mobile(text) to anon, authenticated;

-- Update own profile (bypasses fragile WITH CHECK policy)
create or replace function public.update_my_profile(
  p_full_name text,
  p_phone text,
  p_avatar_url text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then raise exception 'not authenticated'; end if;
  update public.profiles
  set full_name = p_full_name,
      phone = p_phone,
      mobile = p_phone,
      avatar_url = coalesce(p_avatar_url, avatar_url),
      updated_at = now()
  where id = auth.uid();
  if not found then raise exception 'profile not found'; end if;
end;
$$;
grant execute on function public.update_my_profile(text, text, text) to authenticated;

-- Set default address
create or replace function public.set_default_address(p_address_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare v_user uuid;
begin
  select user_id into v_user from public.addresses where id = p_address_id;
  if v_user is null or v_user <> auth.uid() then raise exception 'not allowed'; end if;
  update public.addresses set is_default = false where user_id = v_user and is_default = true;
  update public.addresses set is_default = true where id = p_address_id;
end;
$$;
grant execute on function public.set_default_address(uuid) to authenticated;

-- ============================================================================
-- PRODUCT RPCs
-- ============================================================================

-- Check availability
create or replace function public.check_availability(p_product_id uuid, p_start timestamptz, p_end timestamptz, p_qty int)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare v_avail int;
begin
  select available_qty into v_avail from public.products where id = p_product_id and status = 'ACTIVE';
  if v_avail is null or v_avail < p_qty then return false; end if;
  return true;
end;
$$;
grant execute on function public.check_availability(uuid, timestamptz, timestamptz, int) to anon, authenticated;

-- Quote order (server-side calculation)
create or replace function public.quote_order(p_items jsonb, p_address_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_subtotal numeric := 0;
  v_deposit numeric := 0;
  v_item jsonb;
  v_product record;
  v_days int;
begin
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid and status = 'ACTIVE';
    if not found then raise exception 'product not available'; end if;
    v_days := greatest(1, ceil(extract(epoch from ((v_item->>'end_at')::timestamptz - (v_item->>'start_at')::timestamptz)) / 86400.0)::int);
    v_subtotal := v_subtotal + (coalesce(v_product.price_daily,0) * v_days * (v_item->>'quantity')::int);
    v_deposit := v_deposit + (v_product.deposit_amount * (v_item->>'quantity')::int);
  end loop;
  return jsonb_build_object(
    'rental_charge', v_subtotal,
    'deposit', v_deposit,
    'delivery_charge', 0,
    'tax', round(v_subtotal * 0.18, 2),
    'total', v_subtotal + v_deposit + round(v_subtotal * 0.18, 2)
  );
end;
$$;
grant execute on function public.quote_order(jsonb, uuid) to authenticated;

-- Place order (idempotent, clears cart, locks products)
create or replace function public.place_order(
  p_idempotency_key text,
  p_items jsonb,
  p_address_id uuid,
  p_payment_method text,
  p_contact_number text
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
  v_existing uuid;
  v_order_id uuid;
  v_item jsonb;
  v_product record;
  v_cart_id uuid;
begin
  -- Idempotency check
  select id into v_existing from public.orders where idempotency_key = p_idempotency_key;
  if v_existing is not null then return v_existing; end if;

  -- Row lock + availability check
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid for update;
    if v_product.available_qty < (v_item->>'quantity')::int then raise exception 'insufficient availability'; end if;
    if v_product.status <> 'ACTIVE' then raise exception 'product not available'; end if;
  end loop;

  -- Create order
  insert into public.orders (user_id, address_id, payment_method, idempotency_key, contact_number, status, payment_status)
  values (auth.uid(), p_address_id, p_payment_method, p_idempotency_key, p_contact_number, 'CONFIRMED', 'SIMULATED')
  returning id into v_order_id;

  -- Create order items & decrement availability
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid;
    insert into public.order_items (order_id, product_id, quantity, rental_plan, start_at, end_at, unit_price, deposit, lender_id, commission_rate)
    values (v_order_id, (v_item->>'product_id')::uuid, (v_item->>'quantity')::int,
            (v_item->>'rental_plan')::rental_plan, (v_item->>'start_at')::timestamptz, (v_item->>'end_at')::timestamptz,
            coalesce(v_product.price_daily,0), v_product.deposit_amount, v_product.lender_id, 10.00);
    update public.products set available_qty = available_qty - (v_item->>'quantity')::int where id = (v_item->>'product_id')::uuid;
  end loop;

  -- Clear cart
  select id into v_cart_id from public.carts where user_id = auth.uid();
  if v_cart_id is not null then delete from public.cart_items where cart_id = v_cart_id; end if;

  return v_order_id;
end;
$$;
grant execute on function public.place_order(text, jsonb, uuid, text, text) to authenticated;

-- Get order tracking
create or replace function public.get_order_tracking(p_order_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_order record;
  v_task record;
begin
  select * into v_order from public.orders where id = p_order_id and user_id = auth.uid();
  if not found then raise exception 'not allowed'; end if;
  select * into v_task from public.delivery_tasks where order_id = p_order_id limit 1;
  return jsonb_build_object(
    'order_status', v_order.status,
    'created_at', v_order.created_at,
    'task_status', v_task.status,
    'agent_name', v_task.agent_name,
    'agent_phone', v_task.agent_phone,
    'delivery_address', v_order.address_id,
    'estimated_delivery', v_task.estimated_delivery,
    'otp', v_task.delivery_otp
  );
end;
$$;
grant execute on function public.get_order_tracking(uuid) to authenticated;

-- ============================================================================
-- LENDER ONBOARDING RPCs
-- ============================================================================

-- Get current user's lender application status
create or replace function public.get_lender_application_status()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_is_lender boolean;
  v_status text;
  v_notes jsonb;
  v_created timestamptz;
begin
  if v_uid is null then
    return jsonb_build_object('applicationStatus','NOT_APPLIED','isLender',false);
  end if;

  select exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'LENDER' and active
  ) into v_is_lender;

  select status::text, notes::jsonb, created_at
    into v_status, v_notes, v_created
  from public.role_applications
  where user_id = v_uid and requested_role = 'LENDER'
  order by created_at desc
  limit 1;

  if v_is_lender then v_status := 'APPROVED'; end if;
  if v_status is null then v_status := 'NOT_APPLIED'; end if;

  return jsonb_build_object(
    'applicationStatus', v_status,
    'isLender', coalesce(v_is_lender, false),
    'businessName', coalesce(v_notes->>'businessName', ''),
    'lenderType', coalesce(v_notes->>'lenderType', ''),
    'businessAddress', coalesce(v_notes->>'businessAddress', ''),
    'description', coalesce(v_notes->>'description', ''),
    'createdAt', v_created
  );
end;
$$;
grant execute on function public.get_lender_application_status() to authenticated;

-- ============================================================================
-- ADMIN RPCs (role applications & role management)
-- ============================================================================

-- Admin: list role applications
create or replace function public.admin_list_role_applications(
  p_status text default null,
  p_search text default null,
  p_limit int default 50,
  p_offset int default 0
)
returns table (
  id uuid, user_id uuid, full_name text, phone text, avatar_url text,
  requested_role text, status text, notes jsonb, created_at timestamptz, reviewed_at timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
  ) then raise exception 'not authorized as admin'; end if;

  return query
  select
    ra.id, ra.user_id,
    coalesce(pr.full_name, '') as full_name,
    coalesce(pr.phone, '') as phone,
    pr.avatar_url,
    ra.requested_role::text,
    ra.status::text,
    ra.notes::jsonb,
    ra.created_at, ra.reviewed_at
  from public.role_applications ra
  left join public.profiles pr on pr.id = ra.user_id
  where (p_status is null or ra.status::text = p_status)
    and (
      p_search is null or p_search = ''
      or coalesce(pr.full_name, '') ilike '%' || p_search || '%'
      or coalesce(pr.phone, '') ilike '%' || p_search || '%'
    )
  order by
    case ra.status::text when 'PENDING' then 0 else 1 end,
    ra.created_at desc
  limit p_limit offset p_offset;
end;
$$;
grant execute on function public.admin_list_role_applications(text, text, int, int) to authenticated;

-- Admin: review (approve/reject) role application
create or replace function public.admin_review_role_application(
  p_application_id uuid,
  p_admin_id uuid,
  p_decision text,
  p_notes text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid;
  v_status text;
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
  ) then raise exception 'not authorized as admin'; end if;

  if p_decision not in ('APPROVE', 'REJECT') then raise exception 'invalid decision'; end if;

  select ra.user_id, ra.status::text into v_user_id, v_status
  from public.role_applications ra where ra.id = p_application_id;

  if v_user_id is null then raise exception 'application not found'; end if;
  if v_status <> 'PENDING' then raise exception 'application already reviewed'; end if;

  if p_decision = 'APPROVE' then
    update public.role_applications
    set status = 'APPROVED', reviewed_by = p_admin_id, reviewed_at = now()
    where id = p_application_id;

    insert into public.user_roles (user_id, role)
    values (v_user_id, 'LENDER')
    on conflict (user_id, role) do update set active = true;
  else
    update public.role_applications
    set status = 'REJECTED', reviewed_by = p_admin_id, reviewed_at = now()
    where id = p_application_id;
  end if;
end;
$$;
grant execute on function public.admin_review_role_application(uuid, uuid, text, text) to authenticated;

-- Admin: assign role to user
create or replace function public.admin_assign_role(
  p_user_id uuid,
  p_role text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_count int;
begin
  if not exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'ADMIN' and active
  ) then raise exception 'not authorized as admin'; end if;

  if p_role not in ('RENTER','LENDER','ADMIN','DELIVERY_AGENT') then
    raise exception 'invalid role: %', p_role;
  end if;

  insert into public.user_roles (user_id, role, active)
  values (p_user_id, p_role::role_name, true)
  on conflict (user_id, role) do update
    set active = true, revoked_at = null, revoked_by = null, updated_at = now();

  get diagnostics v_count = row_count;

  return jsonb_build_object(
    'success', true,
    'user_id', p_user_id,
    'role', p_role,
    'action', case when v_count > 0 then 'assigned' else 'reactivated' end
  );
end;
$$;
grant execute on function public.admin_assign_role(uuid, text) to authenticated;

-- Admin: revoke role from user (soft delete)
create or replace function public.admin_revoke_role(
  p_user_id uuid,
  p_role text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_count int;
begin
  if not exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'ADMIN' and active
  ) then raise exception 'not authorized as admin'; end if;

  if p_role not in ('RENTER','LENDER','ADMIN','DELIVERY_AGENT') then
    raise exception 'invalid role: %', p_role;
  end if;

  if p_user_id = v_uid and p_role = 'ADMIN' then
    raise exception 'cannot revoke your own ADMIN role';
  end if;

  update public.user_roles
  set active = false, revoked_at = now(), revoked_by = v_uid, updated_at = now()
  where user_id = p_user_id and role = p_role::role_name and active = true;

  get diagnostics v_count = row_count;

  if v_count = 0 then
    return jsonb_build_object(
      'success', false,
      'message', 'role not found or already revoked'
    );
  end if;

  return jsonb_build_object(
    'success', true,
    'user_id', p_user_id,
    'role', p_role,
    'action', 'revoked'
  );
end;
$$;
grant execute on function public.admin_revoke_role(uuid, text) to authenticated;

-- Admin: list roles for a specific user
create or replace function public.admin_list_user_roles(p_user_id uuid)
returns table (
  id uuid, role text, active boolean, created_at timestamptz, revoked_at timestamptz, revoked_by uuid
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles
    where user_id = auth.uid() and role = 'ADMIN' and active
  ) then raise exception 'not authorized as admin'; end if;

  return query
  select ur.id, ur.role::text, ur.active, ur.created_at, ur.revoked_at, ur.revoked_by
  from public.user_roles ur
  where ur.user_id = p_user_id
  order by ur.created_at;
end;
$$;
grant execute on function public.admin_list_user_roles(uuid) to authenticated;

-- Admin: list all role assignments (paginated, filterable)
create or replace function public.admin_list_all_roles(
  p_status text default null,
  p_search text default null,
  p_limit int default 50,
  p_offset int default 0
)
returns table (
  id uuid, user_id uuid, full_name text, phone text, role text,
  active boolean, created_at timestamptz, revoked_at timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
  ) then raise exception 'not authorized as admin'; end if;

  return query
  select
    ur.id, ur.user_id,
    coalesce(pr.full_name, '') as full_name,
    coalesce(pr.phone, '') as phone,
    ur.role::text,
    ur.active,
    ur.created_at,
    ur.revoked_at
  from public.user_roles ur
  left join public.profiles pr on pr.id = ur.user_id
  where
    (p_status is null
      or (p_status = 'active' and ur.active = true)
      or (p_status = 'revoked' and ur.active = false))
    and (
      p_search is null or p_search = ''
      or coalesce(pr.full_name, '') ilike '%' || p_search || '%'
      or coalesce(pr.phone, '') ilike '%' || p_search || '%'
    )
  order by ur.active desc, ur.created_at desc
  limit p_limit offset p_offset;
end;
$$;
grant execute on function public.admin_list_all_roles(text, text, int, int) to authenticated;

-- ============================================================================
-- LENDER DASHBOARD RPCs (with ownership check: p_lender_id = auth.uid())
-- ============================================================================

-- Enhanced lender dashboard stats
create or replace function public.get_lender_dashboard_stats(p_lender_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_result jsonb;
  v_total_products int;
  v_active_products int;
  v_unavailable_products int;
  v_out_of_stock_products int;
  v_active_rentals int;
  v_pending_requests int;
  v_total_earnings numeric;
  v_current_month_earnings numeric;
  v_pending_payments numeric;
  v_completed_payments numeric;
  v_total_completed int;
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then raise exception 'not authorized'; end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;

  select count(*) into v_total_products from public.products where lender_id = p_lender_id;

  select count(*) into v_active_products
  from public.products where lender_id = p_lender_id and status = 'ACTIVE';

  select count(*) into v_unavailable_products
  from public.products where lender_id = p_lender_id and status = 'UNAVAILABLE';

  select count(*) into v_out_of_stock_products
  from public.products where lender_id = p_lender_id and available_qty = 0 and status not in ('REMOVED', 'DRAFT');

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
  where p.lender_id = p_lender_id
    and o.status in ('COMPLETED', 'RETURNED')
    and o.payment_status = 'COMPLETED'
    and date_trunc('month', o.updated_at) = date_trunc('month', now());

  select coalesce(sum(oi.unit_price), 0)
  into v_pending_payments
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id
    and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL')
    and o.payment_status = 'PENDING';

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
    'activeProducts', v_active_products,
    'unavailableProducts', v_unavailable_products,
    'outOfStockProducts', v_out_of_stock_products,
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

-- Get lender rental requests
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
  if p_lender_id is null or p_lender_id <> auth.uid() then raise exception 'not authorized'; end if;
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

-- Get lender transactions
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
  if p_lender_id is null or p_lender_id <> auth.uid() then raise exception 'not authorized'; end if;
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

-- Accept rental request
create or replace function public.accept_rental_request(p_request_id uuid, p_lender_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then raise exception 'not authorized'; end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;
  if not exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.id = p_request_id and p.lender_id = p_lender_id
  ) then raise exception 'request not found or not authorized'; end if;

  update public.orders
  set status = 'CONFIRMED', updated_at = now()
  where id = (select order_id from public.order_items where id = p_request_id)
    and status = 'PENDING_LENDER_APPROVAL';

  if not found then raise exception 'request already processed or invalid status'; end if;
end;
$$;
grant execute on function public.accept_rental_request(uuid, uuid) to authenticated;

-- Reject rental request
create or replace function public.reject_rental_request(
  p_request_id uuid, p_lender_id uuid, p_reason text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_lender_id is null or p_lender_id <> auth.uid() then raise exception 'not authorized'; end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;
  if not exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.id = p_request_id and p.lender_id = p_lender_id
  ) then raise exception 'request not found or not authorized'; end if;

  update public.orders
  set status = 'CANCELLED', updated_at = now()
  where id = (select order_id from public.order_items where id = p_request_id)
    and status = 'PENDING_LENDER_APPROVAL';

  if not found then raise exception 'request already processed or invalid status'; end if;
end;
$$;
grant execute on function public.reject_rental_request(uuid, uuid, text) to authenticated;

-- ============================================================================
-- PRODUCT TRIGGERS (column protection + rating/rental computation)
-- ============================================================================

-- Protect platform-controlled columns on products (rating, total_rentals, reserved statuses)
create or replace function public.protect_product_columns()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'ADMIN' and active) then
    new.rating := old.rating;
    new.total_rentals := old.total_rentals;
    if new.status in ('SUSPENDED','REMOVED') then new.status := old.status; end if;
    if old.status in ('SUSPENDED','REMOVED') and new.status <> old.status then
      new.status := old.status;
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists products_protect on public.products;
create trigger products_protect before update on public.products
  for each row execute function public.protect_product_columns();

-- Increment total_rentals when order item inserted
create or replace function public.increment_product_rentals()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'INSERT' then
    update public.products set total_rentals = total_rentals + new.quantity where id = new.product_id;
  end if;
  return new;
end;
$$;

drop trigger if exists order_items_increment_rentals on public.order_items;
create trigger order_items_increment_rentals after insert on public.order_items
  for each row execute function public.increment_product_rentals();

-- ============================================================================
-- NOTIFICATIONS TRIGGER
-- ============================================================================
drop trigger if exists notifications_touch on public.notifications;
create trigger notifications_touch before update on public.notifications
  for each row execute function public.touch_updated_at();