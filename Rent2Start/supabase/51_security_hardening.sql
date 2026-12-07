-- supabase/51_security_hardening.sql
-- Fixes:
-- 1. Remove excessive table grants on user_roles and banners
-- 2. Fix admin RPCs to use auth.uid() instead of client-supplied p_admin_id
-- 3. Revoke public execute on unused RPCs

-- ============================================================================
-- 1. Revoke excessive grants on user_roles (only admin should modify roles)
-- ============================================================================
revoke all on public.user_roles from authenticated;
grant select on public.user_roles to authenticated;

-- ============================================================================
-- 2. Revoke excessive grants on banners (only admin should modify banners)
-- ============================================================================
revoke all on public.banners from authenticated;
grant select on public.banners to authenticated;

-- ============================================================================
-- 3. Fix admin_review_role_application: use auth.uid() instead of p_admin_id
-- ============================================================================
create or replace function public.admin_review_role_application(
  p_application_id uuid,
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
  v_admin_id uuid := auth.uid();
begin
  if not exists (
    select 1 from public.user_roles ur
    where ur.user_id = v_admin_id and ur.role = 'ADMIN' and ur.active
  ) then raise exception 'not authorized as admin'; end if;

  if p_decision not in ('APPROVE', 'REJECT') then raise exception 'invalid decision'; end if;

  select ra.user_id, ra.status::text into v_user_id, v_status
  from public.role_applications ra where ra.id = p_application_id;

  if v_user_id is null then raise exception 'application not found'; end if;
  if v_status <> 'PENDING' then raise exception 'application already reviewed'; end if;

  if p_decision = 'APPROVE' then
    update public.role_applications
    set status = 'APPROVED', reviewed_by = v_admin_id, reviewed_at = now()
    where id = p_application_id;

    insert into public.user_roles (user_id, role)
    values (v_user_id, 'LENDER')
    on conflict (user_id, role) do update set active = true;
  else
    update public.role_applications
    set status = 'REJECTED', reviewed_by = v_admin_id, reviewed_at = now()
    where id = p_application_id;
  end if;
end;
$$;

grant execute on function public.admin_review_role_application(uuid, text, text) to authenticated;
revoke all on function public.admin_review_role_application(uuid, uuid, text, text) from public;

-- ============================================================================
-- 4. Fix admin_assign_role: uses auth.uid() already (good), but ensure revoke
--    of old signature with p_admin_id parameter
-- ============================================================================
-- admin_assign_role already uses auth.uid() as v_uid - no change needed

-- ============================================================================
-- 5. Fix admin_revoke_role: uses auth.uid() already (good)
-- ============================================================================
-- admin_revoke_role already uses auth.uid() as v_uid - no change needed

-- ============================================================================
-- 6. Revoke old function signatures that accepted client-supplied admin IDs
-- ============================================================================
revoke all on function public.admin_review_role_application(uuid, uuid, text, text) from public, authenticated;

-- ============================================================================
-- 7. Ensure RLS on user_roles prevents non-admin modifications
-- ============================================================================
-- Policies already restrict user_roles modifications to admin via is_admin()
-- The grant revocation above ensures only SELECT is available to authenticated
