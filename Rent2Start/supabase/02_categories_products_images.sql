-- supabase/02_categories_products_images.sql

do $$ begin
  create type product_status as enum ('DRAFT','ACTIVE','UNAVAILABLE','UNDER_MAINTENANCE','SUSPENDED','REMOVED');
exception when duplicate_object then null; end $$;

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
  price_yearly numeric(12,2),
  deposit_amount numeric(12,2) not null default 0,
  available_qty int not null default 1,
  total_qty int not null default 1,
  status product_status not null default 'DRAFT',
  suspended_reason text,
  removed_reason text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.product_images (
  id uuid primary key default gen_random_uuid(),
  product_id uuid not null references public.products(id) on delete cascade,
  image_url text not null,
  sort_order int not null default 0,
  created_at timestamptz not null default now()
);

drop trigger if exists products_touch on public.products;
create trigger products_touch before update on public.products
  for each row execute function public.touch_updated_at();
