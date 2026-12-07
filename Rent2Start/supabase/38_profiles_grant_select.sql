-- supabase/38_profiles_grant_select.sql
-- The PostgREST role `authenticated` lacks the table-level SELECT privilege
-- on public.profiles, so direct reads return:
--   HTTP 403 { "code": "42501", "message": "permission denied for table profiles" }
-- Row-level security is already enforced by:
--   - "profiles owner select"       (migration 25)  -> auth.uid() = id
--   - "profiles_admin_select"       (migration 27)  -> is_admin()
-- Granting the table privilege only lets RLS decide which rows are visible.

grant select on public.profiles to authenticated;