-- supabase/32_consolidated_signup_trigger.sql
-- Consolidated signup trigger: creates profile with full_name AND mobile, assigns default RENTER role.
-- Replaces the trigger functions from 01_extensions_enums_profiles_roles.sql and 13_login_by_mobile.sql.
-- Run this AFTER 01 and 13 to ensure only one trigger exists on auth.users.

-- Drop the old trigger if it exists (from 01 and 13)
drop trigger if exists on_auth_user_created on auth.users;

-- Single consolidated function
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, full_name, phone)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'full_name', ''),
    nullif(new.raw_user_meta_data->>'mobile', '')
  );
  insert into public.user_roles (user_id, role) values (new.id, 'RENTER');
  return new;
end;
$$;

-- Create the single trigger
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- Verify: list triggers on auth.users
-- select tgname, proname from pg_trigger t
-- join pg_proc p on p.oid = t.tgfoid
-- where tgrelid = 'auth.users'::regclass;