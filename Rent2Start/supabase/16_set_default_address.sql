-- supabase/16_set_default_address.sql
create or replace function public.set_default_address(p_address_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare v_user uuid;
begin
  select user_id into v_user from public.addresses where id = p_address_id;
  if v_user is null or v_user <> auth.uid() then
    raise exception 'not allowed';
  end if;
  update public.addresses set is_default = false where user_id = v_user and is_default = true;
  update public.addresses set is_default = true where id = p_address_id;
end;
$$;
grant execute on function public.set_default_address(uuid) to authenticated;
