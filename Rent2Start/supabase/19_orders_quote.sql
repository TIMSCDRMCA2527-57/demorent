-- supabase/19_orders_quote.sql
-- Quote RPC: server-side calculation of charges (renter calls before checkout).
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

-- place_order: idempotent, availability re-check with row lock, price snapshot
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
begin
  -- idempotency
  select id into v_existing from public.orders where idempotency_key = p_idempotency_key;
  if v_existing is not null then return v_existing; end if;

  -- row lock + availability check
  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid for update;
    if v_product.available_qty < (v_item->>'quantity')::int then
      raise exception 'insufficient availability';
    end if;
  end loop;

  insert into public.orders (user_id, address_id, payment_method, idempotency_key, status)
  values (auth.uid(), p_address_id, p_payment_method, p_idempotency_key, 'CONFIRMED')
  returning id into v_order_id;

  for v_item in select * from jsonb_array_elements(p_items) loop
    select * into v_product from public.products where id = (v_item->>'product_id')::uuid;
    insert into public.order_items (order_id, product_id, quantity, rental_plan, start_at, end_at, unit_price, deposit)
    values (v_order_id, (v_item->>'product_id')::uuid, (v_item->>'quantity')::int,
            (v_item->>'rental_plan')::rental_plan, (v_item->>'start_at')::timestamptz, (v_item->>'end_at')::timestamptz,
            coalesce(v_product.price_daily,0), v_product.deposit_amount);
    update public.products set available_qty = available_qty - (v_item->>'quantity')::int where id = (v_item->>'product_id')::uuid;
  end loop;

  return v_order_id;
end;
$$;
grant execute on function public.place_order(text, jsonb, uuid, text) to authenticated;
