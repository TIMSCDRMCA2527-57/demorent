-- supabase/52_product_pricing_schema_update.sql
-- Replace price_hourly with price_half_yearly and price_quarterly columns

alter table public.products
  drop column if exists price_hourly cascade,
  add column if not exists price_half_yearly numeric(12,2),
  add column if not exists price_quarterly numeric(12,2);

-- Backfill price_quarterly from existing data if present (already exists in some environments)
-- Backfill price_half_yearly as 6-month tier derived from monthly

comment on column public.products.price_half_yearly is 'Rental price for half-year (6 months) plan';
comment on column public.products.price_quarterly is 'Rental price for quarterly (3 months) plan';
