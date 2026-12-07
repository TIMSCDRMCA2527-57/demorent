-- supabase/30_categories_rls.sql
-- RLS policies for categories: public read active, admin write

alter table public.categories enable row level security;

-- Public/Authenticated: read active categories
drop policy if exists "categories_public_select" on public.categories;
create policy "categories_public_select" on public.categories for select
  using (active = true);

-- Admin: full access
drop policy if exists "categories_admin_all" on public.categories;
create policy "categories_admin_all" on public.categories for all
  using (public.is_admin())
  with check (public.is_admin());