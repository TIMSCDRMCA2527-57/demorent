-- Migration 39: Home screen grants and banners table
-- Grants needed for HomeFragment queries

-- 1. Categories - public read for authenticated users
grant select on public.categories to authenticated;

-- 2. Products - public read for active products (RLS already handles visibility)
grant select on public.products to authenticated;

-- 3. User roles - users can read their own roles
grant select on public.user_roles to authenticated;

-- 4. Wishlists - users manage their own
grant select, insert, delete on public.wishlists to authenticated;

-- 5. Banners table for home screen carousel
create table if not exists public.banners (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  subtitle text,
  image_url text not null,
  link_type text not null check (link_type in ('product', 'category', 'url', 'none')),
  link_id uuid,           -- product_id or category_id
  link_url text,          -- external URL
  sort_order int not null default 0,
  active boolean not null default true,
  start_date timestamptz,
  end_date timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Enable RLS on banners
alter table public.banners enable row level security;

-- Public read for active banners within date range
drop policy if exists "banners public read" on public.banners;
create policy "banners public read" on public.banners
  for select using (
    active = true
    and (start_date is null or start_date <= now())
    and (end_date is null or end_date >= now())
  );

-- Admin write (we'll add admin check later if needed)
grant insert, update, delete on public.banners to authenticated;

-- Trigger for updated_at
drop trigger if exists banners_touch on public.banners;
create trigger banners_touch before update on public.banners
  for each row execute function public.touch_updated_at();

-- 6. Fix notifications query - ensure user_id column exists and is queryable
-- (Assuming notifications table already exists with user_id column)
grant select on public.notifications to authenticated;