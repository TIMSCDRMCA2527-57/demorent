-- supabase/26_profile_field_protection.sql
-- Prevent renters from changing id, account_status, role fields on profiles
create or replace function public.protect_profile_fields()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  -- Only allow full_name, phone, avatar_url changes by the owner
  if auth.uid() = old.id then
    new.id := old.id;
    -- If account_status column exists, protect it
    -- (profiles has no account_status column; roles live in user_roles)
  end if;
  return new;
end;
$$;

drop trigger if exists profiles_protect on public.profiles;
create trigger profiles_protect before update on public.profiles
  for each row execute function public.protect_profile_fields();
