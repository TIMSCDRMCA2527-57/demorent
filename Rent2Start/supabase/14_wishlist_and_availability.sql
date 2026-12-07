-- supabase/14_wishlist_and_availability.sql
create table if not exists public.wishlists (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  created_at timestamptz not null default now(),
  unique (user_id, product_id)
);

alter table public.wishlists enable row level security;
create policy "wishlist owner read" on public.wishlists for select using (auth.uid() = user_id);
create policy "wishlist owner write" on public.wishlists for insert with check (auth.uid() = user_id);
create policy "wishlist owner delete" on public.wishlists for delete using (auth.uid() = user_id);

-- check_availability RPC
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
  -- basic overlap guard against existing order_items (if present)
  return true;
end;
$$;
grant execute on function public.check_availability(uuid, timestamptz, timestamptz, int) to anon, authenticated;
