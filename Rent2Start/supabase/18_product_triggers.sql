-- supabase/18_product_triggers.sql
-- Recompute product rating from reviews (assuming reviews table has product_id and rating).
create or replace function public.refresh_product_rating()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  update public.products p
  set rating = (select coalesce(avg(r.rating),0) from public.reviews r where r.product_id = coalesce(new.product_id, old.product_id))
  where p.id = coalesce(new.product_id, old.product_id);
  return coalesce(new, old);
end;
$$;

-- increment total_rentals when an order item is confirmed/completed
create or replace function public.increment_product_rentals()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if (tg_op = 'INSERT') then
    update public.products set total_rentals = total_rentals + new.quantity where id = new.product_id;
  end if;
  return new;
end;
$$;

-- Lender column protection: block changes to rating, total_rentals, suspended/removed status by non-admin
create or replace function public.protect_product_columns()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.user_roles where user_id = auth.uid() and role = 'ADMIN' and active) then
    new.rating := old.rating;
    new.total_rentals := old.total_rentals;
    if new.status in ('SUSPENDED','REMOVED') then new.status := old.status; end if;
  end if;
  return new;
end;
$$;

drop trigger if exists products_protect on public.products;
create trigger products_protect before update on public.products
  for each row execute function public.protect_product_columns();
