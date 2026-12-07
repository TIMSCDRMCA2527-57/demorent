-- supabase/17_product_sort_columns.sql
alter table public.products add column if not exists rating numeric(3,2);
alter table public.products add column if not exists total_rentals int not null default 0;
alter table public.products add column if not exists lowest_price numeric(12,2)
  generated always as (coalesce(price_hourly, price_daily, price_weekly, price_monthly, price_yearly)) stored;

create index if not exists products_lowest_price_idx on public.products (lowest_price);
create index if not exists products_rating_idx on public.products (rating);
create index if not exists products_total_rentals_idx on public.products (total_rentals);
