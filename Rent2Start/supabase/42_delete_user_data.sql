-- supabase/42_delete_user_data.sql
-- ⚠️  DESTRUCTIVE: deletes ALL data for a user across all tables.
-- Replace 'USER_UUID_HERE' with the target user's ID.
-- Run in Supabase SQL Editor as postgres/service role.
--
-- To find the user's UUID first:
--   select id, email from auth.users where email = 'user@example.com';

begin;

-- 1. Delete user's data from dependent tables
delete from public.notifications       where user_id = 'USER_UUID_HERE';
delete from public.wishlists           where user_id = 'USER_UUID_HERE';
delete from public.delivery_tasks      where agent_id = 'USER_UUID_HERE';
delete from public.order_items         where order_id in (select id from public.orders where user_id = 'USER_UUID_HERE');
delete from public.orders              where user_id = 'USER_UUID_HERE';
delete from public.carts               where user_id = 'USER_UUID_HERE';
delete from public.addresses           where user_id = 'USER_UUID_HERE';
delete from public.product_images      where product_id in (select id from public.products where lender_id = 'USER_UUID_HERE');
delete from public.products            where lender_id = 'USER_UUID_HERE';
delete from public.role_applications   where user_id = 'USER_UUID_HERE';
delete from public.user_roles          where user_id = 'USER_UUID_HERE';
delete from public.profiles            where id = 'USER_UUID_HERE';

-- 2. Delete the auth user (cascades to any remaining FK references)
delete from auth.users where id = 'USER_UUID_HERE';

commit;