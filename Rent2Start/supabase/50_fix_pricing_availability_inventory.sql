-- supabase/50_fix_pricing_availability_inventory.sql
-- Fixes:
-- 1. quote_order uses price_daily regardless of rental_plan -> uses correct plan price
-- 2. check_availability doesn't check date overlaps -> checks overlapping reservations
-- 3. place_order decrements inventory permanently -> reserves inventory with lifecycle
-- 4. Adds reserved_qty column to products for inventory tracking

-- ============================================================================
-- 1. Add reserved_qty column to products for inventory tracking
-- ============================================================================
alter table public.products
  add column if not exists reserved_qty int not null default 0;

-- ============================================================================
-- 2. Fix check_availability: check date overlaps against existing reservations
-- ============================================================================
create or replace function public.check_availability(
  p_product_id uuid,
  p_start timestamptz,
  p_end timestamptz,
  p_qty int
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  v_avail int;
  v_reserved int;
  v_overlap_qty int;
begin
  select available_qty, reserved_qty into v_avail, v_reserved
  from public.products
  where id = p_product_id and status = 'ACTIVE';

  if v_avail is null then return false; end if;

  -- Available = available_qty - reserved_qty
  if (v_avail - v_reserved) < p_qty then return false; end if;

  -- Check overlapping existing reservations (CONFIRMED, ACTIVE, IN_RENTAL, PENDING_LENDER_APPROVAL)
  select coalesce(sum(oi.quantity), 0) into v_overlap_qty
  from public.order_items oi
  join public.orders o on o.id = oi.order_id
  where oi.product_id = p_product_id
    and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL', 'PENDING_LENDER_APPROVAL')
    and oi.start_at < p_end
    and oi.end_at > p_start;

  if (v_avail - v_reserved - v_overlap_qty) < p_qty then return false; end if;

  return true;
end;
$$;

grant execute on function public.check_availability(uuid, timestamptz, timestamptz, int) to anon, authenticated;

-- ============================================================================
-- 3. Fix quote_order: use correct price based on rental_plan
-- ============================================================================
create or replace function public.quote_order(
  p_items jsonb,
  p_address_id uuid
)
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
  v_plan text;
  v_unit_price numeric;
begin
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product
    from public.products
    where id = (v_item->>'product_id')::uuid and status = 'ACTIVE';

    if not found then raise exception 'product not available'; end if;

    v_plan := coalesce(v_item->>'rental_plan', 'DAILY');

    -- Select the correct price column based on rental plan
    case v_plan
      when 'HOURLY' then v_unit_price := coalesce(v_product.price_hourly, 0);
      when 'DAILY' then v_unit_price := coalesce(v_product.price_daily, 0);
      when 'WEEKLY' then v_unit_price := coalesce(v_product.price_weekly, 0);
      when 'MONTHLY' then v_unit_price := coalesce(v_product.price_monthly, 0);
      when 'QUARTERLY' then v_unit_price := coalesce(v_product.price_quarterly, 0);
      when 'SIX_MONTH' then v_unit_price := coalesce(v_product.price_6month, 0);
      when 'YEARLY' then v_unit_price := coalesce(v_product.price_yearly, 0);
      else v_unit_price := coalesce(v_product.price_daily, 0);
    end case;

    -- Calculate duration in days for the rental period
    v_days := greatest(1, ceil(extract(epoch from ((v_item->>'end_at')::timestamptz - (v_item->>'start_at')::timestamptz)) / 86400.0)::int);

    -- For non-daily plans, convert duration to plan units
    case v_plan
      when 'WEEKLY' then v_days := greatest(1, ceil(v_days / 7.0)::int);
      when 'MONTHLY' then v_days := greatest(1, ceil(v_days / 30.0)::int);
      when 'QUARTERLY' then v_days := greatest(1, ceil(v_days / 90.0)::int);
      when 'SIX_MONTH' then v_days := greatest(1, ceil(v_days / 180.0)::int);
      when 'YEARLY' then v_days := greatest(1, ceil(v_days / 365.0)::int);
    end case;

    v_subtotal := v_subtotal + (v_unit_price * v_days * (v_item->>'quantity')::int);
    v_deposit := v_deposit + (v_product.deposit_amount * (v_item->>'quantity')::int);
  end loop;

  return jsonb_build_object(
    'rental_charge', round(v_subtotal, 2),
    'deposit', round(v_deposit, 2),
    'delivery_charge', 0,
    'tax', round(v_subtotal * 0.18, 2),
    'total', round(v_subtotal + v_deposit + (v_subtotal * 0.18), 2)
  );
end;
$$;

grant execute on function public.quote_order(jsonb, uuid) to authenticated;

-- ============================================================================
-- 4. Fix place_order: use correct price based on rental_plan, reserve inventory
-- ============================================================================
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
  v_plan text;
  v_unit_price numeric;
begin
  -- Idempotency check
  select id into v_existing from public.orders where idempotency_key = p_idempotency_key;
  if v_existing is not null then return v_existing; end if;

  -- Row lock + availability check
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product
    from public.products
    where id = (v_item->>'product_id')::uuid for update;

    if v_product.available_qty - v_product.reserved_qty < (v_item->>'quantity')::int then
      raise exception 'insufficient availability';
    end if;
    if v_product.status <> 'ACTIVE' then
      raise exception 'product not available';
    end if;

    -- Check date overlaps against existing confirmed/active reservations
    declare
      v_overlap_qty int;
    begin
      select coalesce(sum(oi.quantity), 0) into v_overlap_qty
      from public.order_items oi
      join public.orders o on o.id = oi.order_id
      where oi.product_id = v_product.id
        and o.status in ('CONFIRMED', 'ACTIVE', 'IN_RENTAL', 'PENDING_LENDER_APPROVAL')
        and oi.start_at < (v_item->>'end_at')::timestamptz
        and oi.end_at > (v_item->>'start_at')::timestamptz;

      if (v_product.available_qty - v_product.reserved_qty - v_overlap_qty) < (v_item->>'quantity')::int then
        raise exception 'insufficient availability for selected dates';
      end if;
    end;
  end loop;

  -- Create order
  insert into public.orders (user_id, address_id, payment_method, idempotency_key, contact_number, status, payment_status)
  values (auth.uid(), p_address_id, p_payment_method, p_idempotency_key, p_contact_number, 'CONFIRMED', 'SIMULATED')
  returning id into v_order_id;

  -- Create order items, reserve inventory, snapshot correct plan price
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product
    from public.products
    where id = (v_item->>'product_id')::uuid;

    v_plan := coalesce(v_item->>'rental_plan', 'DAILY');

    case v_plan
      when 'HOURLY' then v_unit_price := coalesce(v_product.price_hourly, 0);
      when 'DAILY' then v_unit_price := coalesce(v_product.price_daily, 0);
      when 'WEEKLY' then v_unit_price := coalesce(v_product.price_weekly, 0);
      when 'MONTHLY' then v_unit_price := coalesce(v_product.price_monthly, 0);
      when 'QUARTERLY' then v_unit_price := coalesce(v_product.price_quarterly, 0);
      when 'SIX_MONTH' then v_unit_price := coalesce(v_product.price_6month, 0);
      when 'YEARLY' then v_unit_price := coalesce(v_product.price_yearly, 0);
      else v_unit_price := coalesce(v_product.price_daily, 0);
    end case;

    insert into public.order_items (
      order_id, product_id, quantity, rental_plan, start_at, end_at,
      unit_price, deposit, lender_id, commission_rate
    )
    values (
      v_order_id, (v_item->>'product_id')::uuid, (v_item->>'quantity')::int,
      v_plan::rental_plan, (v_item->>'start_at')::timestamptz, (v_item->>'end_at')::timestamptz,
      v_unit_price, v_product.deposit_amount, v_product.lender_id, 10.00
    );

    -- Reserve inventory (decrement available, increment reserved)
    update public.products
    set available_qty = available_qty - (v_item->>'quantity')::int,
        reserved_qty = reserved_qty + (v_item->>'quantity')::int
    where id = (v_item->>'product_id')::uuid;
  end loop;

  -- Clear cart
  select id into v_cart_id from public.carts where user_id = auth.uid();
  if v_cart_id is not null then
    delete from public.cart_items where cart_id = v_cart_id;
  end if;

  return v_order_id;
end;
$$;

grant execute on function public.place_order(text, jsonb, uuid, text, text) to authenticated;

-- ============================================================================
-- 5. Add function to release reserved inventory (for cancellation/return)
-- ============================================================================
create or replace function public.release_reserved_inventory(
  p_order_id uuid
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_item jsonb;
begin
  -- Only release if order is cancelled or returned
  if not exists (
    select 1 from public.orders
    where id = p_order_id and user_id = auth.uid()
      and status in ('CANCELLED', 'RETURNED')
  ) then
    raise exception 'order not in cancellable state';
  end if;

  for v_item in select * from jsonb_array_elements(
    (select coalesce(
      (select jsonb_agg(jsonb_build_object(
        'product_id', product_id::text,
        'quantity', quantity
      )) order by id),
      '[]'::jsonb)
    from public.order_items where order_id = p_order_id
  )) loop
    update public.products
    set reserved_qty = greatest(0, reserved_qty - (v_item->>'quantity')::int)
    where id = (v_item->>'product_id')::uuid;
  end loop;
end;
$$;

grant execute on function public.release_reserved_inventory(uuid) to authenticated;
