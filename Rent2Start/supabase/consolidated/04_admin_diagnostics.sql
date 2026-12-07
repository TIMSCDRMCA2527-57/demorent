-- ============================================================================
-- CONSOLIDATED MIGRATION 04: ADMIN UTILITIES & DIAGNOSTICS
-- Run AFTER 03_grants.sql - Optional admin helpers and diagnostic queries
-- ============================================================================

-- ============================================================================
-- ADMIN DIAGNOSTIC QUERIES
-- Run these in Supabase SQL Editor to troubleshoot permission issues
-- ============================================================================

-- CHECK 1: Verify admin user has active ADMIN role
-- Expected: Returns row if admin role assigned
select
  ur.user_id, ur.role, ur.active,
  pr.full_name, pr.phone, pr.account_status
from public.user_roles ur
left join public.profiles pr on pr.id = ur.user_id
where ur.role = 'ADMIN';

-- If EMPTY → insert admin role:
-- insert into public.user_roles (user_id, role, active)
-- values ('ADMIN_USER_UUID', 'ADMIN', true)
-- on conflict (user_id, role) do update set active = true;

-- CHECK 2: Verify lender applications exist
select
  ra.id, ra.user_id, ra.requested_role, ra.status, ra.created_at,
  pr.full_name, pr.phone
from public.role_applications ra
left join public.profiles pr on pr.id = ra.user_id
where ra.requested_role = 'LENDER'
order by ra.created_at desc;

-- CHECK 3: Verify table GRANTs for authenticated role
-- All should return TRUE
select 'user_roles SELECT' as privilege,
  has_table_privilege('authenticated', 'public.user_roles', 'SELECT') as granted
union all
select 'role_applications SELECT',
  has_table_privilege('authenticated', 'public.role_applications', 'SELECT')
union all
select 'role_applications INSERT',
  has_table_privilege('authenticated', 'public.role_applications', 'INSERT')
union all
select 'products INSERT',
  has_table_privilege('authenticated', 'public.products', 'INSERT')
union all
select 'product_images INSERT',
  has_table_privilege('authenticated', 'public.product_images', 'INSERT');

-- CHECK 4: Test admin_list_role_applications RPC
-- select * from public.admin_list_role_applications(null, null, 50, 0);

-- CHECK 5: Test is_admin() function
-- select public.is_admin() as is_admin_result;
-- Should return TRUE when run as admin user, FALSE otherwise.
-- If FALSE but CHECK 1 shows ADMIN row → user needs to log out and log back in.

-- ============================================================================
-- QUICK ADMIN SETUP (run once to make current user admin)
-- ============================================================================
-- insert into public.user_roles (user_id, role, active, granted_by)
-- values (auth.uid(), 'ADMIN', true, auth.uid())
-- on conflict (user_id, role) do update set active = true, granted_by = auth.uid();

-- ============================================================================
-- USER DATA DELETION (DESTRUCTIVE - use with extreme caution)
-- ============================================================================
-- Replace 'USER_UUID_HERE' with target user's auth.users.id
-- Run as postgres/service role in Supabase SQL Editor
--
-- begin;
-- delete from public.notifications       where user_id = 'USER_UUID_HERE';
-- delete from public.wishlists           where user_id = 'USER_UUID_HERE';
-- delete from public.delivery_tasks      where agent_id = 'USER_UUID_HERE';
-- delete from public.order_items         where order_id in (select id from public.orders where user_id = 'USER_UUID_HERE');
-- delete from public.orders              where user_id = 'USER_UUID_HERE';
-- delete from public.carts               where user_id = 'USER_UUID_HERE';
-- delete from public.addresses           where user_id = 'USER_UUID_HERE';
-- delete from public.product_images      where product_id in (select id from public.products where lender_id = 'USER_UUID_HERE');
-- delete from public.products            where lender_id = 'USER_UUID_HERE';
-- delete from public.role_applications   where user_id = 'USER_UUID_HERE';
-- delete from public.user_roles          where user_id = 'USER_UUID_HERE';
-- delete from public.profiles            where id = 'USER_UUID_HERE';
-- delete from auth.users where id = 'USER_UUID_HERE';
-- commit;