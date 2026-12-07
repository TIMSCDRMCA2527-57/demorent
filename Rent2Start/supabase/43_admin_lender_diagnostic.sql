-- supabase/43_admin_lender_diagnostic.sql
-- Run this in Supabase SQL Editor to diagnose why admin can't see lender applications.
-- Read the results of each query below.

-- ═══════════════════════════════════════════════════════════════════
-- CHECK 1: Does the admin user have an active ADMIN role?
-- ═══════════════════════════════════════════════════════════════════
select
  ur.user_id,
  ur.role,
  ur.active,
  pr.full_name,
  pr.phone,
  pr.account_status
from public.user_roles ur
left join public.profiles pr on pr.id = ur.user_id
where ur.role = 'ADMIN';

-- If EMPTY → admin role is not assigned. Fix:
--   insert into public.user_roles (user_id, role, active)
--   values ('ADMIN_USER_UUID', 'ADMIN', true)
--   on conflict (user_id, role) do update set active = true;


-- ═══════════════════════════════════════════════════════════════════
-- CHECK 2: Are there any LENDER applications in the database?
-- ═══════════════════════════════════════════════════════════════════
select
  ra.id,
  ra.user_id,
  ra.requested_role,
  ra.status,
  ra.created_at,
  pr.full_name,
  pr.phone
from public.role_applications ra
left join public.profiles pr on pr.id = ra.user_id
where ra.requested_role = 'LENDER'
order by ra.created_at desc;

-- If EMPTY → no one has applied yet. Submit a test application from a renter account.
-- If rows exist → data is there; the problem is permissions or the RPC.


-- ═══════════════════════════════════════════════════════════════════
-- CHECK 3: Does the authenticated role have the required GRANTs?
-- ═══════════════════════════════════════════════════════════════════
select
  'user_roles SELECT' as privilege,
  has_table_privilege('authenticated', 'public.user_roles', 'SELECT') as granted
union all
select
  'role_applications SELECT',
  has_table_privilege('authenticated', 'public.role_applications', 'SELECT')
union all
select
  'role_applications INSERT',
  has_table_privilege('authenticated', 'public.role_applications', 'INSERT');

-- If any FALSE → apply the missing migration:
--   supabase/39_home_grants_and_banners.sql  (grants user_roles SELECT)
--   supabase/40_role_applications_grants.sql  (grants role_applications SELECT+INSERT)


-- ═══════════════════════════════════════════════════════════════════
-- CHECK 4: Can the admin_list_role_applications RPC execute?
-- ═══════════════════════════════════════════════════════════════════
-- This will fail with "not authorized as admin" if CHECK 1 failed.
-- It will return rows if everything is correct.
select * from public.admin_list_role_applications(null, null, 50, 0);


-- ═══════════════════════════════════════════════════════════════════
-- CHECK 5: Is the is_admin() function working?
-- ═══════════════════════════════════════════════════════════════════
select public.is_admin() as is_admin_result;

-- Should return TRUE when run as an admin user, FALSE otherwise.
-- If FALSE but CHECK 1 shows an ADMIN row → the admin's JWT may be stale
-- (user needs to log out and log back in).


-- ═══════════════════════════════════════════════════════════════════
-- SUMMARY: Most likely fixes in order
-- ═══════════════════════════════════════════════════════════════════
-- 1. CHECK 1 empty  → insert ADMIN row into user_roles
-- 2. CHECK 2 empty  → submit a lender application from renter account
-- 3. CHECK 3 FALSE  → apply migrations 39 and 40
-- 4. CHECK 4 error  → re-apply migration 35 (RPC definition)
-- 5. CHECK 5 FALSE  → user needs to re-login for fresh JWT