-- supabase/31_wishlists.sql
-- Wishlists table and RLS (from SQL 14)

create table if not exists public.wishlists (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  created_at timestamptz not null default now(),
  unique (user_id, product_id)
);

alter table public.wishlists enable row level security;

-- Owner full access
drop policy if exists "wishlist_owner_select" on public.wishlists;
create policy "wishlist_owner_select" on public.wishlists for select
  using (user_id = auth.uid());

drop policy if exists "wishlist_owner_insert" on public.wishlists;
create policy "wishlist_owner_insert" on public.wishlists for insert
  with check (user_id = auth.uid());

drop policy if exists "wishlist_owner_delete" on public.wishlists;
create policy "wishlist_owner_delete" on public.wishlists for delete
  using (user_id = auth.uid());

-- check_availability RPC (idempotent)
create or replace function public.check_availability(p_product_id uuid, p_start timestamptz, p_end timestamptz, p_qty int)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare v_avail int;
begin
  select available_qty into v_avail from public.products where id = p_product_id and status = 'ACTIVE';
  if v_avail is null or v_avail < p_qty then return false; end if;
  return true;
end;
$$;
grant execute on function public.check_availability(uuid, timestamptz, timestamptz, int) to anon, authenticated;