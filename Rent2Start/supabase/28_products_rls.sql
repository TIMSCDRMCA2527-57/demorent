-- supabase/28_products_rls.sql
-- RLS policies for products: renter reads ACTIVE, lender reads own, admin reads all

alter table public.products enable row level security;

-- Renter: read ACTIVE products only
drop policy if exists "products_renter_select" on public.products;
create policy "products_renter_select" on public.products for select
  using (status = 'ACTIVE');

-- Lender: read own products (all statuses)
drop policy if exists "products_lender_select" on public.products;
create policy "products_lender_select" on public.products for select
  using (
    lender_id = auth.uid()
    or exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'LENDER' and active)
  );

-- Admin: already has products_admin_select from 27_security_audit.sql

-- Lender: insert own products
drop policy if exists "products_lender_insert" on public.products;
create policy "products_lender_insert" on public.products for insert
  with check (lender_id = auth.uid());

-- Lender: update own products (protected columns via trigger)
drop policy if exists "products_lender_update" on public.products;
create policy "products_lender_update" on public.products for update
  using (lender_id = auth.uid())
  with check (lender_id = auth.uid());

-- Lender: delete own products (only if DRAFT)
drop policy if exists "products_lender_delete" on public.products;
create policy "products_lender_delete" on public.products for delete
  using (lender_id = auth.uid() and status = 'DRAFT');