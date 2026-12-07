-- supabase/22_orders_contact_paymentstatus.sql
alter table public.orders add column if not exists contact_number text;

-- payment_status enum (if not exists)
do $$ begin
  create type payment_status as enum ('PENDING','PAID','SIMULATED','FAILED','REFUNDED');
exception when duplicate_object then null; end $$;

alter table public.orders add column if not exists payment_status payment_status not null default 'PENDING';

-- RLS: owner-only select on orders and order_items
alter table public.orders enable row level security;
drop policy if exists "orders owner select" on public.orders;
create policy "orders owner select" on public.orders for select using (auth.uid() = user_id);
alter table public.order_items enable row level security;
drop policy if exists "order_items owner select" on public.order_items;
create policy "order_items owner select" on public.order_items for select
  using (exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid()));
