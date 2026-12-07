-- supabase/53_cart_rental_plan_enum_extend.sql
-- Extend rental_plan enum with QUARTERLY and HALF_YEARLY values
-- Required because ProductDetailsActivity now supports these rental plans

do $$ begin
  alter type public.rental_plan add value if not exists 'QUARTERLY';
exception when duplicate_object then null; end $$;

do $$ begin
  alter type public.rental_plan add value if not exists 'HALF_YEARLY';
exception when duplicate_object then null; end $$;

-- Note: PostgreSQL does not support ALTER TYPE ... DROP VALUE.
-- Removed values (SIX_MONTH) remain valid for existing rows but cannot be newly inserted.
