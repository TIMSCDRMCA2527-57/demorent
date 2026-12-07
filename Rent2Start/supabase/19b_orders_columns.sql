-- supabase/19b_orders_columns.sql
alter table public.orders add column if not exists idempotency_key text;
create unique index if not exists orders_renter_idempotency_unique
  on public.orders (user_id, idempotency_key) where idempotency_key is not null;

alter table public.order_items add column if not exists unit_price numeric(12,2);
alter table public.order_items add column if not exists deposit numeric(12,2);
alter table public.order_items add column if not exists commission_rate numeric(5,2);
alter table public.order_items add column if not exists lender_id uuid references auth.users(id);
alter table public.order_items add column if not exists rental_plan rental_plan;
alter table public.order_items add column if not exists start_at timestamptz;
alter table public.order_items add column if not exists end_at timestamptz;

-- quote_order and place_order use auth.uid() only; no user_id/price/total params.
-- quote_order(p_items jsonb, p_address_id uuid) returns jsonb with keys:
--   rental_charge, deposit, delivery_charge, tax, total
-- place_order(p_idempotency_key text, p_items jsonb, p_address_id uuid, p_payment_method text) returns uuid (order id)
