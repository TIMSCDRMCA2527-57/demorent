-- supabase/04_orders_payments.sql
-- Create orders, order_items, payments, transactions, platform_settings tables

create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  address_id uuid references public.addresses(id),
  payment_method text,
  status text not null default 'CONFIRMED',
  payment_status text not null default 'PENDING',
  contact_number text,
  idempotency_key text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create unique index if not exists orders_user_idempotency_unique
  on public.orders (user_id, idempotency_key) where idempotency_key is not null;

create table if not exists public.order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  product_id uuid not null references public.products(id),
  quantity int not null default 1,
  rental_plan rental_plan,
  start_at timestamptz,
  end_at timestamptz,
  unit_price numeric(12,2),
  deposit numeric(12,2),
  lender_id uuid references auth.users(id),
  commission_rate numeric(5,2),
  created_at timestamptz not null default now()
);

create table if not exists public.payments (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  method text,
  amount numeric(12,2),
  status text not null default 'PENDING',
  transaction_ref text,
  created_at timestamptz not null default now()
);

create table if not exists public.platform_settings (
  id uuid primary key default gen_random_uuid(),
  key text not null unique,
  value text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

insert into public.platform_settings (key, value) values
  ('commission_percent', '10'),
  ('cod_enabled', 'true'),
  ('tax_percent', '18')
on conflict (key) do nothing;

create table if not exists public.transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references auth.users(id),
  order_id uuid references public.orders(id),
  type text,
  amount numeric(12,2),
  created_at timestamptz not null default now()
);

drop trigger if exists orders_touch on public.orders;
create trigger orders_touch before update on public.orders
  for each row execute function public.touch_updated_at();
drop trigger if exists platform_settings_touch on public.platform_settings;
create trigger platform_settings_touch before update on public.platform_settings
  for each row execute function public.touch_updated_at();
