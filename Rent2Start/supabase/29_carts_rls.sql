-- supabase/29_carts_rls.sql
-- RLS policies for carts and cart_items: owner full access

alter table public.carts enable row level security;
alter table public.cart_items enable row level security;

-- carts: owner full access
drop policy if exists "carts_owner_select" on public.carts;
create policy "carts_owner_select" on public.carts for select
  using (user_id = auth.uid());

drop policy if exists "carts_owner_insert" on public.carts;
create policy "carts_owner_insert" on public.carts for insert
  with check (user_id = auth.uid());

drop policy if exists "carts_owner_update" on public.carts;
create policy "carts_owner_update" on public.carts for update
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "carts_owner_delete" on public.carts;
create policy "carts_owner_delete" on public.carts for delete
  using (user_id = auth.uid());

-- cart_items: owner via cart ownership
drop policy if exists "cart_items_owner_select" on public.cart_items;
create policy "cart_items_owner_select" on public.cart_items for select
  using (exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid()));

drop policy if exists "cart_items_owner_insert" on public.cart_items;
create policy "cart_items_owner_insert" on public.cart_items for insert
  with check (exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid()));

drop policy if exists "cart_items_owner_update" on public.cart_items;
create policy "cart_items_owner_update" on public.cart_items for update
  using (exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid()))
  with check (exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid()));

drop policy if exists "cart_items_owner_delete" on public.cart_items;
create policy "cart_items_owner_delete" on public.cart_items for delete
  using (exists (select 1 from public.carts c where c.id = cart_id and c.user_id = auth.uid()));