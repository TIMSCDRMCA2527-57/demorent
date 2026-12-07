-- supabase/47_product_deletion_images_fix.sql
-- Fixes:
--   1. Product deletion: allow lender to DELETE own products (any status), not just DRAFT
--   2. Product images storage: create product-images bucket + RLS (lender writes own, public read)
--   3. Grants: INSERT/UPDATE/DELETE on product_images for authenticated
--   4. Add 'OUT_OF_STOCK' as valid status variant for UI

-- ── 1. Fix product DELETE RLS ────────────────────────────────────────
-- Current policy only allows DELETE on DRAFT. Change to allow lender to delete own products
-- (soft-delete via REMOVED status is preferred; hard delete needs this policy for cleanup).
drop policy if exists "products_lender_delete" on public.products;
create policy "products_lender_delete" on public.products for delete
  using (lender_id = auth.uid());

-- Also add OUT_OF_STOCK handling: when available_qty = 0, treat as out of stock in UI.
-- No new status enum value needed; UI derives from available_qty.

-- ── 2. Product Images storage bucket ─────────────────────────────────
-- Create dedicated bucket for product images (public read, lender writes own folder).
insert into storage.buckets (id, name, public) values ('product-images','product-images',true)
on conflict (id) do nothing;

-- RLS: public read
drop policy if exists "product images read" on storage.objects;
create policy "product images read" on storage.objects for select
  using (bucket_id = 'product-images');

-- RLS: lender writes to their own folder (userId/products/...)
drop policy if exists "product images write own" on storage.objects;
create policy "product images write own" on storage.objects for insert
  with check (
    bucket_id = 'product-images'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "product images update own" on storage.objects;
create policy "product images update own" on storage.objects for update
  using (
    bucket_id = 'product-images'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "product images delete own" on storage.objects;
create policy "product images delete own" on storage.objects for delete
  using (
    bucket_id = 'product-images'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

-- ── 3. Grants ────────────────────────────────────────────────────────
grant insert, update, delete on public.product_images to authenticated;

-- ── 4. Ensure products table has grants (migration 46 should have this) ──
grant insert, update, delete on public.products to authenticated;