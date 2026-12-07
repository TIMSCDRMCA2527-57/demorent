-- supabase/15_addresses_rls.sql
alter table public.addresses enable row level security;

drop policy if exists "addresses owner select" on public.addresses;
create policy "addresses owner select" on public.addresses for select using (auth.uid() = user_id);
drop policy if exists "addresses owner insert" on public.addresses;
create policy "addresses owner insert" on public.addresses for insert with check (auth.uid() = user_id);
drop policy if exists "addresses owner update" on public.addresses;
create policy "addresses owner update" on public.addresses for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "addresses owner delete" on public.addresses;
create policy "addresses owner delete" on public.addresses for delete using (auth.uid() = user_id);

-- at most one default address per user
create unique index if not exists addresses_one_default_per_user
  on public.addresses (user_id) where is_default = true;
