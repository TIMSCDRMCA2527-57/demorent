-- supabase/13_login_by_mobile.sql
-- Resolves a mobile number to the account email for login. Security-definer, minimal disclosure.

alter table public.profiles add column if not exists mobile text;
create unique index if not exists profiles_mobile_unique on public.profiles (mobile) where mobile is not null;

create or replace function public.get_email_by_mobile(p_mobile text)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare v_email text;
begin
  select u.email into v_email
  from public.profiles p
  join auth.users u on u.id = p.id
  where p.mobile = p_mobile
  limit 1;
  return v_email; -- null if no match
end;
$$;

revoke all on function public.get_email_by_mobile(text) from public;
grant execute on function public.get_email_by_mobile(text) to anon, authenticated;

-- NOTE: This RPC can be used to enumerate registered mobiles (returns email or null).
-- Mitigation: rate-limit at Supabase/edge, and consider returning a generic message in the app.
-- Signup metadata keys: the app must send user metadata with keys "full_name" and "mobile"
-- (see handle_new_user trigger below). Update trigger to persist mobile.

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, full_name, mobile)
  values (new.id, coalesce(new.raw_user_meta_data->>'full_name',''),
          nullif(new.raw_user_meta_data->>'mobile',''));
  insert into public.user_roles (user_id, role) values (new.id, 'RENTER');
  return new;
end;
$$;
