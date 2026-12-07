-- supabase/44_fix_ambiguous_user_id.sql
-- Fixes "column reference user_id is ambiguous" in admin RPC functions.
-- The return table has a `user_id` column that conflicts with unqualified
-- `user_id` references in the admin-check subquery inside the function body.
-- Fix: qualify every `user_id` reference with the table alias `ur.`.

-- ── Fix admin_list_role_applications (migration 35) ──────────────────
create or replace function public.admin_list_role_applications(
  p_status text default null,
  p_search text default null,
  p_limit int default 50,
  p_offset int default 0
)
returns table (
  id uuid,
  user_id uuid,
  full_name text,
  phone text,
  avatar_url text,
  requested_role text,
  status text,
  notes jsonb,
  created_at timestamptz,
  reviewed_at timestamptz
)
language plpgsql
security definer
set search_path = public
as $$
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
  ) then
    raise exception 'not authorized as admin';
  end if;

  return query
  select
    ra.id,
    ra.user_id,
    coalesce(pr.full_name, '') as full_name,
    coalesce(pr.phone, '') as phone,
    pr.avatar_url,
    ra.requested_role::text,
    ra.status::text,
    ra.notes::jsonb,
    ra.created_at,
    ra.reviewed_at
  from public.role_applications ra
  left join public.profiles pr on pr.id = ra.user_id
  where (p_status is null or ra.status::text = p_status)
    and (
      p_search is null or p_search = ''
      or coalesce(pr.full_name, '') ilike '%' || p_search || '%'
      or coalesce(pr.phone, '') ilike '%' || p_search || '%'
    )
  order by
    case ra.status::text when 'PENDING' then 0 else 1 end,
    ra.created_at desc
  limit p_limit offset p_offset;
end;
$$;

grant execute on function public.admin_list_role_applications(text, text, int, int) to authenticated;

-- ── Fix admin_review_role_application (migration 35) ─────────────────
create or replace function public.admin_review_role_application(
  p_application_id uuid,
  p_admin_id uuid,
  p_decision text,
  p_notes text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid;
  v_status text;
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
  ) then
    raise exception 'not authorized as admin';
  end if;

  if p_decision not in ('APPROVE', 'REJECT') then
    raise exception 'invalid decision';
  end if;

  select ra.user_id, ra.status::text into v_user_id, v_status
  from public.role_applications ra where ra.id = p_application_id;

  if v_user_id is null then
    raise exception 'application not found';
  end if;

  if v_status <> 'PENDING' then
    raise exception 'application already reviewed';
  end if;

  if p_decision = 'APPROVE' then
    update public.role_applications
    set status = 'APPROVED', reviewed_by = p_admin_id, reviewed_at = now()
    where id = p_application_id;

    insert into public.user_roles (user_id, role)
    values (v_user_id, 'LENDER')
    on conflict (user_id, role) do update set active = true;
  else
    update public.role_applications
    set status = 'REJECTED', reviewed_by = p_admin_id, reviewed_at = now()
    where id = p_application_id;
  end if;
end;
$$;

grant execute on function public.admin_review_role_application(uuid, uuid, text, text) to authenticated;

-- ── Fix admin_list_all_roles (migration 41) ──────────────────────────
create or replace function public.admin_list_all_roles(
  p_status text default null,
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
    select 1 from public.user_roles ur
    where ur.user_id = auth.uid() and ur.role = 'ADMIN' and ur.active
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