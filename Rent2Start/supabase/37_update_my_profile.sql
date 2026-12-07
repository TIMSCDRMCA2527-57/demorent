-- supabase/37_update_my_profile.sql
-- Reliable profile update that matches the real profiles schema
-- (full_name, phone, mobile, avatar_url) and avoids the fragile
-- profiles_self_update WITH CHECK policy from migration 27.
create or replace function public.update_my_profile(
  p_full_name text,
  p_phone text,
  p_avatar_url text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    raise exception 'not authenticated';
  end if;

  update public.profiles
  set full_name = p_full_name,
      phone = p_phone,
      mobile = p_phone,
      avatar_url = coalesce(p_avatar_url, avatar_url),
      updated_at = now()
  where id = auth.uid();

  if not found then
    raise exception 'profile not found';
  end if;
end;
$$;

grant execute on function public.update_my_profile(text, text, text) to authenticated;