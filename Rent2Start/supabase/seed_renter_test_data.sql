-- supabase/seed_renter_test_data.sql
-- Run AFTER creating a lender account via the app (or Supabase Auth). Replace <LENDER_USER_ID> with the lender's auth.users.id.
-- profile-photos: owner read/write in own folder
create policy "profile_photos_owner_read" on storage.objects for select
  using (bucket_id = 'profile-photos' AND auth.uid()::text = (storage.foldername(name))[1]);

create policy "profile_photos_owner_write" on storage.objects for insert
  with check (bucket_id = 'profile-photos' AND auth.uid()::text = (storage.foldername(name))[1]);

-- product-images: public read, lender write own
create policy "product_images_public_read" on storage.objects for select
  using (bucket_id = 'product-images');

create policy "product_images_lender_write" on storage.objects for insert
  with check (bucket_id = 'product-images' AND auth.uid() = owner);

-- dispute-evidence: owner read/write
create policy "dispute_evidence_owner_read" on storage.objects for select
  using (bucket_id = 'dispute-evidence' AND auth.uid()::text = (storage.foldername(name))[1]);

create policy "dispute_evidence_owner_write" on storage.objects for insert
  with check (bucket_id = 'dispute-evidence' AND auth.uid()::text = (storage.foldername(name))[1]);

-- documents: owner read/write
create policy "documents_owner_read" on storage.objects for select
  using (bucket_id = 'documents' AND auth.uid()::text = (storage.foldername(name))[1]);

create policy "documents_owner_write" on storage.objects for insert
  with check (bucket_id = 'documents' AND auth.uid()::text = (storage.foldername(name))[1]);


insert into public.user_roles (user_id, role) values ('<LENDER_USER_ID>'::uuid, 'LENDER') on conflict do nothing;

insert into public.categories (name, slug, sort_order) values
 ('Electronics','electronics',1),('Furniture','furniture',2),('Vehicles','vehicles',3),
 ('Tools','tools',4),('Sports','sports',5) on conflict (slug) do nothing;

-- Insert 10 ACTIVE products for the lender. Image URLs are placeholders; replace with real storage URLs.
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
