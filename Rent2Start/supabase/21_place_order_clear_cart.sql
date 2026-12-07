-- supabase/21_place_order_clear_cart.sql
-- Modify place_order to clear the renter's cart after successful order creation.
-- (Replace the existing place_order function; keep signature.)

create or replace function public.place_order(p_idempotency_key text, p_items jsonb, p_address_id uuid, p_payment_method text)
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
  select id into v_existing from public.orders where idempotency_key = p_idempotency_key;
  if v_existing is not null then return v_existing; end if;

  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid for update;
    if v_product.available_qty < (v_item->>'quantity')::int then
      raise exception 'insufficient availability';
    end if;
    if v_product.status <> 'ACTIVE' then
      raise exception 'product not available';
    end if;
  end loop;

  insert into public.orders (user_id, address_id, payment_method, idempotency_key, status)
  values (auth.uid(), p_address_id, p_payment_method, p_idempotency_key, 'CONFIRMED')
  returning id into v_order_id;

  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid;
    insert into public.order_items (order_id, product_id, quantity, rental_plan, start_at, end_at, unit_price, deposit, lender_id, commission_rate)
    values (v_order_id, (v_item->>'product_id')::uuid, (v_item->>'quantity')::int,
            (v_item->>'rental_plan')::rental_plan, (v_item->>'start_at')::timestamptz, (v_item->>'end_at')::timestamptz,
            coalesce(v_product.price_daily,0), v_product.deposit_amount, v_product.lender_id, 10.00);
    update public.products set available_qty = available_qty - (v_item->>'quantity')::int where id = (v_item->>'product_id')::uuid;
  end loop;

  -- clear cart
  select id into v_cart_id from public.carts where user_id = auth.uid();
  if v_cart_id is not null then
    delete from public.cart_items where cart_id = v_cart_id;
  end if;

  return v_order_id;
end;
$$;
grant execute on function public.place_order(text, jsonb, uuid, text) to authenticated;
