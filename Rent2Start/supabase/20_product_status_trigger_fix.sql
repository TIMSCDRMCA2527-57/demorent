-- supabase/20_product_status_trigger_fix.sql
create or replace function public.protect_product_columns()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'ADMIN' and active) then
    -- block platform-controlled columns
    new.rating := old.rating;
    new.total_rentals := old.total_rentals;
    -- block reserved statuses
    if new.status in ('SUSPENDED','REMOVED') then new.status := old.status; end if;
    if old.status in ('SUSPENDED','REMOVED') and new.status <> old.status then
      -- only admin can leave suspended/removed
      new.status := old.status;
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists products_protect on public.products;
create trigger products_protect before update on public.products
  for each row execute function public.protect_product_columns();
