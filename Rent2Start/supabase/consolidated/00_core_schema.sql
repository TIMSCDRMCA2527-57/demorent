-- ============================================================================
-- CONSOLIDATED MIGRATION 00: CORE SCHEMA & EXTENSIONS
-- Run FIRST - Creates all base tables, enums, extensions, and helper functions
-- ============================================================================

-- Extensions
create extension if not exists "uuid-ossp";
create extension if not exists "pgcrypto";

-- Enums
do $$ begin
  create type application_status as enum ('PENDING','APPROVED','REJECTED');
  create type role_name as enum ('RENTER','LENDER','ADMIN','DELIVERY_AGENT');
  create type product_status as enum ('DRAFT','ACTIVE','UNAVAILABLE','UNDER_MAINTENANCE','SUSPENDED','REMOVED');
  create type rental_plan as enum ('HOURLY','DAILY','WEEKLY','MONTHLY','YEARLY');
  create type payment_status as enum ('PENDING','PAID','SIMULATED','FAILED','REFUNDED');
exception when duplicate_object then null; end $$;

-- ============================================================================
-- CORE TABLES
-- ============================================================================

-- profiles (1:1 with auth.users)
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text,
  phone text,
  mobile text,
  avatar_url text,
  account_status text not null default 'ACTIVE',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create unique index if not exists profiles_mobile_unique on public.profiles (mobile) where mobile is not null;

-- user_roles (many roles per user)
create table if not exists public.user_roles (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  role role_name not null,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  revoked_at timestamptz,
  revoked_by uuid references auth.users(id),
  unique (user_id, role)
);

-- role_applications (lender onboarding requests)
create table if not exists public.role_applications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  requested_role role_name not null,
  status application_status not null default 'PENDING',
  notes text,
  reviewed_by uuid references auth.users(id),
  reviewed_at timestamptz,
  created_at timestamptz not null default now()
);

-- categories
create table if not exists public.categories (
  id uuid primary key default gen_random_uuid(),
  name text not null unique,
  slug text not null unique,
  image_url text,
  parent_id uuid references public.categories(id),
  sort_order int not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now()
);

-- products
create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  lender_id uuid not null references auth.users(id) on delete cascade,
  category_id uuid references public.categories(id),
  title text not null,
  description text,
  price_hourly numeric(12,2),
  price_daily numeric(12,2),
  price_weekly numeric(12,2),
  price_monthly numeric(12,2),
  price_quarterly numeric(12,2),
  price_6month numeric(12,2),
  price_yearly numeric(12,2),
  deposit_amount numeric(12,2) not null default 0,
  available_qty int not null default 1,
  total_qty int not null default 1,
  status product_status not null default 'DRAFT',
  suspended_reason text,
  removed_reason text,
  rating numeric(3,2),
  total_rentals int not null default 0,
  lowest_price numeric(12,2)
    generated always as (coalesce(price_hourly, price_daily, price_weekly, price_monthly, price_yearly)) stored,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists products_lowest_price_idx on public.products (lowest_price);
create index if not exists products_rating_idx on public.products (rating);
create index if not exists products_total_rentals_idx on public.products (total_rentals);

-- product_images
create table if not exists public.product_images (
  id uuid primary key default gen_random_uuid(),
  product_id uuid not null references public.products(id) on delete cascade,
  image_url text not null,
  sort_order int not null default 0,
  created_at timestamptz not null default now()
);

-- addresses
create table if not exists public.addresses (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  label text,
  full_name text not null,
  phone text not null,
  line1 text not null,
  line2 text,
  city text not null,
  state text not null,
  pincode text not null,
  is_default boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create unique index if not exists addresses_one_default_per_user
  on public.addresses (user_id) where is_default = true;

-- carts & cart_items
create table if not exists public.carts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null unique references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.cart_items (
  id uuid primary key default gen_random_uuid(),
  cart_id uuid not null references public.carts(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  rental_plan rental_plan not null,
  quantity int not null default 1 check (quantity > 0),
  start_at timestamptz not null,
  end_at timestamptz not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  check (end_at > start_at)
);

-- orders
create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  address_id uuid references public.addresses(id),
  payment_method text,
  status text not null default 'CONFIRMED',
  payment_status payment_status not null default 'PENDING',
  contact_number text,
  idempotency_key text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create unique index if not exists orders_user_idempotency_unique
  on public.orders (user_id, idempotency_key) where idempotency_key is not null;

-- order_items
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

-- payments
create table if not exists public.payments (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  method text,
  amount numeric(12,2),
  status text not null default 'PENDING',
  transaction_ref text,
  created_at timestamptz not null default now()
);

-- platform_settings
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

-- transactions
create table if not exists public.transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references auth.users(id),
  order_id uuid references public.orders(id),
  type text,
  amount numeric(12,2),
  created_at timestamptz not null default now()
);

-- delivery_tasks
create table if not exists public.delivery_tasks (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  agent_id uuid references auth.users(id),
  agent_name text,
  agent_phone text,
  status text not null default 'CREATED',
  estimated_delivery timestamptz,
  picked_up_at timestamptz,
  in_transit_at timestamptz,
  out_for_delivery_at timestamptz,
  delivered_at timestamptz,
  delivery_otp text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- wishlists
create table if not exists public.wishlists (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  created_at timestamptz not null default now(),
  unique (user_id, product_id)
);

-- banners (home screen carousel)
create table if not exists public.banners (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  subtitle text,
  image_url text not null,
  link_type text not null check (link_type in ('product', 'category', 'url', 'none')),
  link_id uuid,
  link_url text,
  sort_order int not null default 0,
  active boolean not null default true,
  start_date timestamptz,
  end_date timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- notifications
create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null,
  message text,
  type text not null default 'info' check (type in ('info', 'success', 'warning', 'error')),
  read boolean not null default false,
  related_type text,
  related_id uuid,
  created_at timestamptz not null default now()
);

-- ============================================================================
-- HELPER FUNCTIONS & TRIGGERS
-- ============================================================================

-- updated_at trigger helper
create or replace function public.touch_updated_at()
returns trigger language plpgsql as $$
begin new.updated_at = now(); return new; end;
$$;

-- Apply updated_at triggers to all tables
drop trigger if exists profiles_touch on public.profiles;
create trigger profiles_touch before update on public.profiles
  for each row execute function public.touch_updated_at();

drop trigger if exists user_roles_touch on public.user_roles;
create trigger user_roles_touch before update on public.user_roles
  for each row execute function public.touch_updated_at();

drop trigger if exists categories_touch on public.categories;
create trigger categories_touch before update on public.categories
  for each row execute function public.touch_updated_at();

drop trigger if exists products_touch on public.products;
create trigger products_touch before update on public.products
  for each row execute function public.touch_updated_at();

drop trigger if exists addresses_touch on public.addresses;
create trigger addresses_touch before update on public.addresses
  for each row execute function public.touch_updated_at();

drop trigger if exists carts_touch on public.carts;
create trigger carts_touch before update on public.carts
  for each row execute function public.touch_updated_at();

drop trigger if exists cart_items_touch on public.cart_items;
create trigger cart_items_touch before update on public.cart_items
  for each row execute function public.touch_updated_at();

drop trigger if exists orders_touch on public.orders;
create trigger orders_touch before update on public.orders
  for each row execute function public.touch_updated_at();

drop trigger if exists platform_settings_touch on public.platform_settings;
create trigger platform_settings_touch before update on public.platform_settings
  for each row execute function public.touch_updated_at();

drop trigger if exists delivery_tasks_touch on public.delivery_tasks;
create trigger delivery_tasks_touch before update on public.delivery_tasks
  for each row execute function public.touch_updated_at();

drop trigger if exists banners_touch on public.banners;
create trigger banners_touch before update on public.banners
  for each row execute function public.touch_updated_at();

-- is_admin() - bypasses RLS, used in admin policies
create or replace function public.is_admin()
returns boolean
language sql
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.user_roles
    where user_id = auth.uid() and role = 'ADMIN' and active
  );
$$;
grant execute on function public.is_admin() to authenticated;

-- ============================================================================
-- SIGNUP TRIGGER (consolidated - creates profile + RENTER role + persists mobile)
-- ============================================================================

drop trigger if exists on_auth_user_created on auth.users;

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, full_name, phone)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'full_name', ''),
    nullif(new.raw_user_meta_data->>'mobile', '')
  );
  insert into public.user_roles (user_id, role) values (new.id, 'RENTER');
  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ============================================================================
-- STORAGE BUCKETS
-- ============================================================================

-- profile-photos bucket
insert into storage.buckets (id, name, public) values ('profile-photos','profile-photos',true)
on conflict (id) do nothing;

-- product-images bucket
insert into storage.buckets (id, name, public) values ('product-images','product-images',true)
on conflict (id) do nothing;