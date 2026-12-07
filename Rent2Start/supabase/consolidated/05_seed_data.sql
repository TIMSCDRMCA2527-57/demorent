-- ============================================================================
-- CONSOLIDATED MIGRATION 05: SEED / TEST DATA
-- Run LAST - Only for development/testing environments
-- ============================================================================

-- ============================================================================
-- CATEGORIES (idempotent)
-- ============================================================================
insert into public.categories (name, slug, sort_order) values
  ('Electronics','electronics',1),
  ('Furniture','furniture',2),
  ('Vehicles','vehicles',3),
  ('Tools','tools',4),
  ('Sports','sports',5)
on conflict (slug) do nothing;

-- ============================================================================
-- PLATFORM SETTINGS (idempotent)
-- ============================================================================
insert into public.platform_settings (key, value) values
  ('commission_percent', '10'),
  ('cod_enabled', 'true'),
  ('tax_percent', '18')
on conflict (key) do nothing;

-- ============================================================================
-- TEST DATA SEEDING (requires existing lender user)
-- ============================================================================
-- 1. Create a test lender user in Supabase Auth first, then get their UUID
-- 2. Replace <LENDER_USER_ID> below with the actual UUID
-- 3. Run this block

/*
-- Assign LENDER role
insert into public.user_roles (user_id, role)
values ('<LENDER_USER_ID>'::uuid, 'LENDER')
on conflict (user_id, role) do nothing;

-- Insert 10 ACTIVE products for the lender
-- Image URLs are placeholders; replace with real storage URLs after upload
insert into public.products (lender_id, category_id, title, description, price_daily, deposit_amount, available_qty, total_qty, status)
select '<LENDER_USER_ID>'::uuid, c.id, t.title, t.descr, t.price, t.dep, 3, 3, 'ACTIVE'::product_status
from (values
  ('Drill Machine','Cordless drill 18V', 150, 500),
  ('Mountain Bike','21-speed MTB', 300, 1000),
  ('Sofa Set','3-seater sofa', 500, 2000),
  ('Projector','1080p projector', 400, 1500),
  ('Tent','4-person camping tent', 200, 800),
  ('Camera','DSLR with lens', 600, 2500),
  ('Generator','3kVA generator', 700, 3000),
  ('Wheelchair','Foldable wheelchair', 100, 400),
  ('Kayak','Single kayak', 350, 1200),
  ('Ladder','10ft aluminum ladder', 80, 300)
) as t(title, descr, price, dep)
cross join lateral (select id from public.categories order by random() limit 1) c;
*/

-- ============================================================================
-- STORAGE POLICIES FOR ADDITIONAL BUCKETS (if needed)
-- ============================================================================
-- Run these AFTER creating buckets in Supabase Dashboard or via SQL:
-- insert into storage.buckets (id, name, public) values ('dispute-evidence','dispute-evidence',false) on conflict do nothing;
-- insert into storage.buckets (id, name, public) values ('documents','documents',false) on conflict do nothing;

-- dispute-evidence: owner read/write
-- create policy "dispute_evidence_owner_read" on storage.objects for select
--   using (bucket_id = 'dispute-evidence' AND auth.uid()::text = (storage.foldername(name))[1]);
-- create policy "dispute_evidence_owner_write" on storage.objects for insert
--   with check (bucket_id = 'dispute-evidence' AND auth.uid()::text = (storage.foldername(name))[1]);

-- documents: owner read/write
-- create policy "documents_owner_read" on storage.objects for select
--   using (bucket_id = 'documents' AND auth.uid()::text = (storage.foldername(name))[1]);
-- create policy "documents_owner_write" on storage.objects for insert
--   with check (bucket_id = 'documents' AND auth.uid()::text = (storage.foldername(name))[1]);