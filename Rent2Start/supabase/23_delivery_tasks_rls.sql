-- supabase/23_delivery_tasks_rls.sql
alter table public.delivery_tasks enable row level security;

drop policy if exists "renter read own delivery tasks" on public.delivery_tasks;
create policy "renter read own delivery tasks" on public.delivery_tasks for select
  using (exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid()));

-- Ensure RLS on orders/order_items already owner-only (from SQL 22).
-- Optional: expose only safe agent fields via a view if needed.
