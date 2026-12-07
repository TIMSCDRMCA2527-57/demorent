-- supabase/41_admin_role_management.sql
-- Admin role management: assign/revoke roles, audit columns, RPCs, grants.
--
-- Architecture:
--   user_roles (existing) + audit columns (revoked_at, revoked_by, updated_at)
--   RPCs are security definer + check is_admin() internally -> bypass RLS safely
--   Revoke = soft delete (active = false) to preserve audit trail
--   is_admin() already checks active = true, so revoked roles are auto-excluded

-- ── 1. Schema: audit columns ─────────────────────────────────────────
alter table public.user_roles
  add column if not exists updated_at  timestamptz not null default now(),
  add column if not exists revoked_at  timestamptz,
  add column if not exists revoked_by  uuid references auth.users(id);

-- Auto-update updated_at on any change
drop trigger if exists user_roles_touch on public.user_roles;
create trigger user_roles_touch before update on public.user_roles
  for each row execute function public.touch_updated_at();

-- ── 2. RLS: admin can update (revoke) and delete ─────────────────────
drop policy if exists "user_roles_admin_update" on public.user_roles;
create policy "user_roles_admin_update" on public.user_roles for update
  using (public.is_admin())
  with check (public.is_admin());

drop policy if exists "user_roles_admin_delete" on public.user_roles;
create policy "user_roles_admin_delete" on public.user_roles for delete
  using (public.is_admin());

-- Owner can see own roles (needed for app to check current roles)
drop policy if exists "user_roles_owner_select" on public.user_roles;
create policy "user_roles_owner_select" on public.user_roles for select
  using (user_id = auth.uid());

-- ── 3. Grants ────────────────────────────────────────────────────────
grant select, insert, update, delete on public.user_roles to authenticated;

-- ── 4. RPC: admin_assign_role ────────────────────────────────────────
-- Assign a role to a user. If the (user_id, role) pair already exists but
-- is inactive (revoked), reactivate it. Otherwise insert a new row.
create or replace function public.admin_assign_role(
  p_user_id uuid,
  p_role    text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_count int;
begin
  -- Admin check
  if not exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'ADMIN' and active
  ) then
    raise exception 'not authorized as admin';
  end if;

  -- Validate role
  if p_role not in ('RENTER','LENDER','ADMIN','DELIVERY_AGENT') then
    raise exception 'invalid role: %', p_role;
  end if;

  -- Upsert: insert or reactivate
  insert into public.user_roles (user_id, role, active)
  values (p_user_id, p_role::role_name, true)
  on conflict (user_id, role) do update
    set active = true, revoked_at = null, revoked_by = null, updated_at = now();

  get diagnostics v_count = row_count;

  return jsonb_build_object(
    'success', true,
    'user_id', p_user_id,
    'role', p_role,
    'action', case when v_count > 0 then 'assigned' else 'reactivated' end
  );
end;
$$;

grant execute on function public.admin_assign_role(uuid, text) to authenticated;

-- ── 5. RPC: admin_revoke_role ────────────────────────────────────────
-- Revoke a role from a user (soft delete: active = false).
create or replace function public.admin_revoke_role(
  p_user_id uuid,
  p_role    text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_count int;
begin
  -- Admin check
  if not exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'ADMIN' and active
  ) then
    raise exception 'not authorized as admin';
  end if;

  -- Validate role
  if p_role not in ('RENTER','LENDER','ADMIN','DELIVERY_AGENT') then
    raise exception 'invalid role: %', p_role;
  end if;

  -- Prevent self-revocation of ADMIN (lockout protection)
  if p_user_id = v_uid and p_role = 'ADMIN' then
    raise exception 'cannot revoke your own ADMIN role';
  end if;

  update public.user_roles
  set active = false, revoked_at = now(), revoked_by = v_uid, updated_at = now()
  where user_id = p_user_id and role = p_role::role_name and active = true;

  get diagnostics v_count = row_count;

  if v_count = 0 then
    return jsonb_build_object(
      'success', false,
      'message', 'role not found or already revoked'
    );
  end if;

  return jsonb_build_object(
    'success', true,
    'user_id', p_user_id,
    'role', p_role,
    'action', 'revoked'
  );
end;
$$;

grant execute on function public.admin_revoke_role(uuid, text) to authenticated;

-- ── 6. RPC: admin_list_user_roles ────────────────────────────────────
-- List all roles for a specific user (admin only).
create or replace function public.admin_list_user_roles(
  p_user_id uuid
)
returns table (
  id          uuid,
  role        text,
  active      boolean,
  created_at  timestamptz,
  revoked_at  timestamptz,
  revoked_by  uuid
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles
    where user_id = auth.uid() and role = 'ADMIN' and active
  ) then
    raise exception 'not authorized as admin';
  end if;

  return query
  select ur.id, ur.role::text, ur.active, ur.created_at, ur.revoked_at, ur.revoked_by
  from public.user_roles ur
  where ur.user_id = p_user_id
  order by ur.created_at;
end;
$$;

grant execute on function public.admin_list_user_roles(uuid) to authenticated;

-- ── 7. RPC: admin_list_all_roles ─────────────────────────────────────
-- Paginated list of all role assignments with user info (admin only).
create or replace function public.admin_list_all_roles(
  p_status text default null,   -- 'active', 'revoked', or null for all
  p_search text default null,
  p_limit  int  default 50,
  p_offset int  default 0
)
returns table (
  id          uuid,
  user_id     uuid,
  full_name   text,
  phone       text,
  role        text,
  active      boolean,
  created_at  timestamptz,
  revoked_at  timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles
    where user_id = auth.uid() and role = 'ADMIN' and active
  ) then
    raise exception 'not authorized as admin';
  end if;

  return query
  select
    ur.id,
    ur.user_id,
    coalesce(pr.full_name, '') as full_name,
    coalesce(pr.phone, '')    as phone,
    ur.role::text,
    ur.active,
    ur.created_at,
    ur.revoked_at
  from public.user_roles ur
  left join public.profiles pr on pr.id = ur.user_id
  where
    (p_status is null
      or (p_status = 'active'  and ur.active = true)
      or (p_status = 'revoked' and ur.active = false))
    and (
      p_search is null or p_search = ''
      or coalesce(pr.full_name, '') ilike '%' || p_search || '%'
      or coalesce(pr.phone, '')    ilike '%' || p_search || '%'
    )
  order by ur.active desc, ur.created_at desc
  limit p_limit offset p_offset;
end;
$$;

grant execute on function public.admin_list_all_roles(text, text, int, int) to authenticated;