-- supabase/40_role_applications_grants.sql
-- Lender application 403 fix:
--   Migration 34 created RLS policies on role_applications but never granted
--   table-level privileges to the PostgREST `authenticated` role.
--   PostgREST checks table GRANTs before RLS, so inserts return:
--     HTTP 403 { "code": "42501", "message": "permission denied for table role_applications" }
--   Grant SELECT + INSERT; RLS (migration 34) still restricts rows.

grant select, insert on public.role_applications to authenticated;