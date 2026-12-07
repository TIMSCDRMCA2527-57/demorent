-- supabase/27_security_audit.sql
-- Comprehensive RLS audit: admin is_admin() policies, renter/lender scoped access, no anon.

-- is_admin helper (create FIRST)
create or replace function public.is_admin()
returns boolean language sql security definer set search_path = public as $$
  select exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'ADMIN' and active);
$$;
grant execute on function public.is_admin() to authenticated;

-- account_status on profiles
alter table public.profiles add column if not exists account_status text not null default 'ACTIVE';

-- delivery_tasks: drop generic read, add scoped policies
drop policy if exists "delivery_tasks_read" on public.delivery_tasks;
drop policy if exists "renter read own delivery tasks" on public.delivery_tasks;

create policy "delivery_tasks_renter_select" on public.delivery_tasks for select
  using (exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid()));
create policy "delivery_tasks_admin_select" on public.delivery_tasks for select
  using (public.is_admin());
create policy "delivery_tasks_agent_update" on public.delivery_tasks for update
  using (auth.uid() = agent_id or public.is_admin());

-- orders: admin select all
drop policy if exists "orders_read" on public.orders;
create policy "orders_renter_select" on public.orders for select
  using (auth.uid() = user_id);
create policy "orders_admin_select" on public.orders for select
  using (public.is_admin());

-- order_items: admin select all
drop policy if exists "order_items_read" on public.order_items;
create policy "order_items_renter_select" on public.order_items for select
  using (exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid()));
create policy "order_items_admin_select" on public.order_items for select
  using (public.is_admin());

-- profiles: admin select all, user cannot change account_status
drop policy if exists "profiles_self_update" on public.profiles;
create policy "profiles_self_update" on public.profiles for update
  using (auth.uid() = id) with check (auth.uid() = id and account_status = (select account_status from public.profiles where id = auth.uid()));
create policy "profiles_admin_select" on public.profiles for select
  using (public.is_admin());

-- user_roles: admin select all, admin insert
create policy "user_roles_admin_select" on public.user_roles for select
  using (public.is_admin());
create policy "user_roles_admin_insert" on public.user_roles for insert
  with check (public.is_admin());

-- products: admin select all (including suspended/removed)
create policy "products_admin_select" on public.products for select
  using (public.is_admin());

