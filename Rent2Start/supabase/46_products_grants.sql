-- supabase/46_products_grants.sql
-- Fix 403 on product insert/update/delete: grant table-level privileges
-- Migration 39 granted SELECT only; RLS policies (migration 28) handle row security.

grant insert, update, delete on public.products to authenticated;

-- Also grant on product_images for lender image uploads
grant insert, update, delete on public.product_images to authenticated;