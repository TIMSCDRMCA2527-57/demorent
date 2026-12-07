-- supabase/34_lender_applications.sql
-- Lender onboarding: role_applications RLS, status RPC, product_images RLS

-- 1. role_applications: owners can read and create their own LENDER application.
alter table public.role_applications enable row level security;

drop policy if exists "role_applications owner select" on public.role_applications;
create policy "role_applications owner select" on public.role_applications
  for select using (auth.uid() = user_id);

drop policy if exists "role_applications owner insert" on public.role_applications;
create policy "role_applications owner insert" on public.role_applications
  for insert with check (
    auth.uid() = user_id
    and requested_role = 'LENDER'
    and status = 'PENDING'
  );

-- No owner update/delete: approval is performed by an admin (service role).

-- 2. Current user's lender application status.
create or replace function public.get_lender_application_status()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_is_lender boolean;
  v_status text;
  v_notes jsonb;
  v_created timestamptz;
begin
  if v_uid is null then
    return jsonb_build_object('applicationStatus','NOT_APPLIED','isLender',false);
  end if;

  select exists (
    select 1 from public.user_roles
    where user_id = v_uid and role = 'LENDER' and active
  ) into v_is_lender;

  select status::text, notes::jsonb, created_at
    into v_status, v_notes, v_created
  from public.role_applications
  where user_id = v_uid and requested_role = 'LENDER'
  order by created_at desc
  limit 1;

  if v_is_lender then
    v_status := 'APPROVED';
  end if;

  if v_status is null then
    v_status := 'NOT_APPLIED';
  end if;

  return jsonb_build_object(
    'applicationStatus', v_status,
    'isLender', coalesce(v_is_lender, false),
    'businessName', coalesce(v_notes->>'businessName', ''),
    'lenderType', coalesce(v_notes->>'lenderType', ''),
    'businessAddress', coalesce(v_notes->>'businessAddress', ''),
    'description', coalesce(v_notes->>'description', ''),
    'createdAt', v_created
  );
end;
$$;

grant execute on function public.get_lender_application_status() to authenticated;

-- 3. product_images RLS: public read for active products, lender manages own.
alter table public.product_images enable row level security;

drop policy if exists "product_images read" on public.product_images;
create policy "product_images read" on public.product_images
  for select using (
    exists (
      select 1 from public.products p
      where p.id = product_images.product_id
        and (p.lender_id = auth.uid() or p.status = 'ACTIVE')
    )
  );

drop policy if exists "product_images lender insert" on public.product_images;
create policy "product_images lender insert" on public.product_images
  for insert with check (
    exists (
      select 1 from public.products p
      where p.id = product_images.product_id and p.lender_id = auth.uid()
    )
  );

drop policy if exists "product_images lender delete" on public.product_images;
create policy "product_images lender delete" on public.product_images
  for delete using (
    exists (
      select 1 from public.products p
      where p.id = product_images.product_id and p.lender_id = auth.uid()
    )
  );