-- ============================================================================
-- CONSOLIDATED MIGRATION 01: ROW LEVEL SECURITY POLICIES
-- Run AFTER 00_core_schema.sql - All RLS policies for all tables
-- ============================================================================

-- Enable RLS on all tables
alter table public.profiles enable row level security;
alter table public.user_roles enable row level security;
alter table public.role_applications enable row level security;
alter table public.categories enable row level security;
alter table public.products enable row level security;
alter table public.product_images enable row level security;
alter table public.addresses enable row level security;
alter table public.carts enable row level security;
alter table public.cart_items enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;
alter table public.delivery_tasks enable row level security;
alter table public.wishlists enable row level security;
alter table public.banners enable row level security;
alter table public.notifications enable row level security;

-- ============================================================================
-- PROFILES
-- ============================================================================
drop policy if exists "profiles owner select" on public.profiles;
create policy "profiles owner select" on public.profiles for select using (auth.uid() = id);

drop policy if exists "profiles owner update" on public.profiles;
create policy "profiles owner update" on public.profiles for update
  using (auth.uid() = id) with check (auth.uid() = id and account_status = (select account_status from public.profiles where id = auth.uid()));

drop policy if exists "profiles admin select" on public.profiles;
create policy "profiles admin select" on public.profiles for select using (public.is_admin());

-- Profile field protection trigger
create or replace function public.protect_profile_fields()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() = old.id then
    new.id := old.id;
  end if;
  return new;
end;
$$;

drop trigger if exists profiles_protect on public.profiles;
create trigger profiles_protect before update on public.profiles
  for each row execute function public.protect_profile_fields();

-- ============================================================================
-- USER_ROLES
-- ============================================================================
drop policy if exists "user_roles owner select" on public.user_roles;
create policy "user_roles owner select" on public.user_roles for select using (user_id = auth.uid());

drop policy if exists "user_roles admin select" on public.user_roles;
create policy "user_roles admin select" on public.user_roles for select using (public.is_admin());

drop policy if exists "user_roles admin insert" on public.user_roles;
create policy "user_roles admin insert" on public.user_roles for insert with check (public.is_admin());

drop policy if exists "user_roles admin update" on public.user_roles;
create policy "user_roles admin update" on public.user_roles for update
  using (public.is_admin()) with check (public.is_admin());

drop policy if exists "user_roles admin delete" on public.user_roles;
create policy "user_roles admin delete" on public.user_roles for delete using (public.is_admin());

-- ============================================================================
-- ROLE_APPLICATIONS
-- ============================================================================
drop policy if exists "role_applications owner select" on public.role_applications;
create policy "role_applications owner select" on public.role_applications for select using (auth.uid() = user_id);

drop policy if exists "role_applications owner insert" on public.role_applications;
create policy "role_applications owner insert" on public.role_applications for insert with check (
  auth.uid() = user_id and requested_role = 'LENDER' and status = 'PENDING'
);

-- ============================================================================
-- CATEGORIES
-- ============================================================================
drop policy if exists "categories public select" on public.categories;
create policy "categories public select" on public.categories for select using (active = true);

drop policy if exists "categories admin all" on public.categories;
create policy "categories admin all" on public.categories for all using (public.is_admin()) with check (public.is_admin());

-- ============================================================================
-- PRODUCTS
-- ============================================================================
-- Renter: read ACTIVE products only
drop policy if exists "products_renter_select" on public.products;
create policy "products_renter_select" on public.products for select using (status = 'ACTIVE');

-- Lender: read own products (all statuses) + lenders with active role
drop policy if exists "products_lender_select" on public.products;
create policy "products_lender_select" on public.products for select using (
  lender_id = auth.uid()
  or exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'LENDER' and active)
);

-- Admin: read all
drop policy if exists "products_admin_select" on public.products;
create policy "products_admin_select" on public.products for select using (public.is_admin());

-- Lender: insert own products
drop policy if exists "products_lender_insert" on public.products;
create policy "products_lender_insert" on public.products for insert with check (lender_id = auth.uid());

-- Lender: update own products (protected columns via trigger)
drop policy if exists "products_lender_update" on public.products;
create policy "products_lender_update" on public.products for update
  using (lender_id = auth.uid()) with check (lender_id = auth.uid());

-- Lender: delete own products (any status - hard delete)
drop policy if exists "products_lender_delete" on public.products;
create policy "products_lender_delete" on public.products for delete using (lender_id = auth.uid());

-- ============================================================================
-- PRODUCT_IMAGES
-- ============================================================================
drop policy if exists "product_images read" on public.product_images;
create policy "product_images read" on public.product_images for select using (
  exists (
    select 1 from public.products p
    where p.id = product_images.product_id
      and (p.lender_id = auth.uid() or p.status = 'ACTIVE')
  )
);

drop policy if exists "product_images lender insert" on public.product_images;
create policy "product_images lender insert" on public.product_images for insert with check (
  exists (
    select 1 from public.products p
    where p.id = product_images.product_id and p.lender_id = auth.uid()
  )
);

drop policy if exists "product_images lender delete" on public.product_images;
create policy "product_images lender delete" on public.product_images for delete using (
  exists (
    select 1 from public.products p
    where p.id = product_images.product_id and p.lender_id = auth.uid()
  )
);

-- ============================================================================
-- ADDRESSES
-- ============================================================================
drop policy if exists "addresses owner select" on public.addresses;
create policy "addresses owner select" on public.addresses for select using (auth.uid() = user_id);

drop policy if exists "addresses owner insert" on public.addresses;
create policy "addresses owner insert" on public.addresses for insert with check (auth.uid() = user_id);

drop policy if exists "addresses owner update" on public.addresses;
create policy "addresses owner update" on public.addresses for update using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "addresses owner delete" on public.addresses;
create policy "addresses owner delete" on public.addresses for delete using (auth.uid() = user_id);

-- ============================================================================
-- CARTS & CART_ITEMS
-- ============================================================================
drop policy if exists "carts_owner_select" on public.carts;
create policy "carts_owner_select" on public.carts for select using (user_id = auth.uid());

drop policy if exists "carts_owner_insert" on public.carts;
create policy "carts_owner_insert" on public.carts for insert with check (user_id = auth.uid());

drop policy if exists "carts_owner_update" on public.carts;
create policy "carts_owner_update" on public.carts for update using (user_id = auth.uid()) with check (user_id = auth.uid());

drop policy if exists "carts_owner_delete" on public.carts;
create policy "carts_owner_delete" on public.carts for delete using (user_id = auth.uid());

drop policy if exists "cart_items_owner_select" on public.cart_items;
create policy "cart_items_owner_select" on public.cart_items for select using (
  exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid())
);

drop policy if exists "cart_items_owner_insert" on public.cart_items;
create policy "cart_items_owner_insert" on public.cart_items for insert with check (
  exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid())
);

drop policy if exists "cart_items_owner_update" on public.cart_items;
create policy "cart_items_owner_update" on public.cart_items for update using (
  exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid())
) with check (
  exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid())
);

drop policy if exists "cart_items_owner_delete" on public.cart_items;
create policy "cart_items_owner_delete" on public.cart_items for delete using (
  exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid())
);

-- ============================================================================
-- ORDERS
-- ============================================================================
drop policy if exists "orders renter select" on public.orders;
create policy "orders renter select" on public.orders for select using (auth.uid() = user_id);

drop policy if exists "orders lender select" on public.orders;
create policy "orders lender select" on public.orders for select using (
  exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.order_id = orders.id and p.lender_id = auth.uid()
  )
);

drop policy if exists "orders admin select" on public.orders;
create policy "orders admin select" on public.orders for select using (public.is_admin());

drop policy if exists "orders lender update" on public.orders;
create policy "orders lender update" on public.orders for update using (
  exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.order_id = orders.id and p.lender_id = auth.uid() and orders.status = 'PENDING_LENDER_APPROVAL'
  )
) with check (
  exists (
    select 1 from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.order_id = orders.id and p.lender_id = auth.uid()
  )
);

-- ============================================================================
-- ORDER_ITEMS
-- ============================================================================
drop policy if exists "order_items renter select" on public.order_items;
create policy "order_items renter select" on public.order_items for select using (
  exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid())
);

drop policy if exists "order_items lender select" on public.order_items;
create policy "order_items lender select" on public.order_items for select using (
  exists (select 1 from public.products p where p.id = order_items.product_id and p.lender_id = auth.uid())
);

drop policy if exists "order_items admin select" on public.order_items;
create policy "order_items admin select" on public.order_items for select using (public.is_admin());

-- ============================================================================
-- DELIVERY_TASKS
-- ============================================================================
drop policy if exists "delivery_tasks renter select" on public.delivery_tasks;
create policy "delivery_tasks renter select" on public.delivery_tasks for select using (
  exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid())
);

drop policy if exists "delivery_tasks admin select" on public.delivery_tasks;
create policy "delivery_tasks admin select" on public.delivery_tasks for select using (public.is_admin());

drop policy if exists "delivery_tasks agent update" on public.delivery_tasks;
create policy "delivery_tasks agent update" on public.delivery_tasks for update
  using (auth.uid() = agent_id or public.is_admin());

-- ============================================================================
-- WISHLISTS
-- ============================================================================
drop policy if exists "wishlist owner select" on public.wishlists;
create policy "wishlist owner select" on public.wishlists for select using (user_id = auth.uid());

drop policy if exists "wishlist owner insert" on public.wishlists;
create policy "wishlist owner insert" on public.wishlists for insert with check (user_id = auth.uid());

drop policy if exists "wishlist owner delete" on public.wishlists;
create policy "wishlist owner delete" on public.wishlists for delete using (user_id = auth.uid());

-- ============================================================================
-- BANNERS
-- ============================================================================
drop policy if exists "banners public read" on public.banners;
create policy "banners public read" on public.banners for select using (
  active = true
  and (start_date is null or start_date <= now())
  and (end_date is null or end_date >= now())
);

-- ============================================================================
-- NOTIFICATIONS
-- ============================================================================
drop policy if exists "notifications user read" on public.notifications;
create policy "notifications user read" on public.notifications for select using (user_id = auth.uid());

drop policy if exists "notifications user update" on public.notifications;
create policy "notifications user update" on public.notifications for update using (user_id = auth.uid());

-- ============================================================================
-- STORAGE OBJECTS (profile-photos & product-images)
-- ============================================================================
-- profile-photos: owner read/write in own folder
drop policy if exists "profile photos read" on storage.objects;
create policy "profile photos read" on storage.objects for select using (bucket_id = 'profile-photos');

drop policy if exists "profile photos write own" on storage.objects;
create policy "profile photos write own" on storage.objects for insert with check (
  bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text
);

drop policy if exists "profile photos update own" on storage.objects;
create policy "profile photos update own" on storage.objects for update using (
  bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text
);

drop policy if exists "profile photos delete own" on storage.objects;
create policy "profile photos delete own" on storage.objects for delete using (
  bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text
);

-- product-images: public read, lender writes own folder
drop policy if exists "product images read" on storage.objects;
create policy "product images read" on storage.objects for select using (bucket_id = 'product-images');

drop policy if exists "product images write own" on storage.objects;
create policy "product images write own" on storage.objects for insert with check (
  bucket_id = 'product-images' and (storage.foldername(name))[1] = auth.uid()::text
);

drop policy if exists "product images update own" on storage.objects;
create policy "product images update own" on storage.objects for update using (
  bucket_id = 'product-images' and (storage.foldername(name))[1] = auth.uid()::text
);

drop policy if exists "product images delete own" on storage.objects;
create policy "product images delete own" on storage.objects for delete using (
  bucket_id = 'product-images' and (storage.foldername(name))[1] = auth.uid()::text
);