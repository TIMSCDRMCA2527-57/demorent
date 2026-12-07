-- supabase/48_lender_dashboard_enhanced_stats.sql
-- Enhanced lender dashboard stats: active/unavailable/out-of-stock product counts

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
  if p_lender_id is null or p_lender_id <> auth.uid() then
    raise exception 'not authorized';
  end if;
  if not exists (select 1 from public.user_roles where user_id = p_lender_id and role = 'LENDER' and active) then
    raise exception 'not authorized as lender';
  end if;

  -- Total products
  select count(*) into v_total_products from public.products where lender_id = p_lender_id;

  -- Active products (status = ACTIVE)
  select count(*) into v_active_products
  from public.products where lender_id = p_lender_id and status = 'ACTIVE';

  -- Unavailable products (status = UNAVAILABLE)
  select count(*) into v_unavailable_products
  from public.products where lender_id = p_lender_id and status = 'UNAVAILABLE';

  -- Out of stock (available_qty = 0, excluding REMOVED)
  select count(*) into v_out_of_stock_products
  from public.products where lender_id = p_lender_id and available_qty = 0 and status not in ('REMOVED', 'DRAFT');

  -- Active rentals
  select count(*) into v_active_rentals
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL');

  -- Pending requests
  select count(*) into v_pending_requests
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status = 'PENDING_LENDER_APPROVAL';

  -- Total earnings (completed, paid)
  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_total_earnings
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED') and o.payment_status = 'COMPLETED';

  -- Current month earnings
  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_current_month_earnings
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id
    and o.status in ('COMPLETED', 'RETURNED')
    and o.payment_status = 'COMPLETED'
    and date_trunc('month', o.updated_at) = date_trunc('month', now());

  -- Pending payments
  select coalesce(sum(oi.unit_price), 0)
  into v_pending_payments
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id
    and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL')
    and o.payment_status = 'PENDING';

  -- Completed payments
  select coalesce(sum(oi.unit_price * (1 - coalesce(oi.commission_rate, 0.10) / 100)), 0)
  into v_completed_payments
  from public.order_items oi
  join public.products p on p.id = oi.product_id
  join public.orders o on o.id = oi.order_id
  where p.lender_id = p_lender_id and o.status in ('COMPLETED', 'RETURNED') and o.payment_status = 'COMPLETED';

  -- Total completed rentals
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