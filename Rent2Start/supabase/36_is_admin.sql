-- supabase/36_is_admin.sql
-- Reliable admin check that bypasses client-side RLS on user_roles.
create or replace function public.is_admin()
returns boolean
language sql
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.user_roles
    where user_id = auth.uid() and role = 'ADMIN' and active
  );
$$;

grant execute on function public.is_admin() to authenticated;