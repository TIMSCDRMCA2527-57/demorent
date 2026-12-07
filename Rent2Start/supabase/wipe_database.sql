-- ============================================================================
-- COMPLETE DATABASE WIPE - RUN IN SUPABASE SQL EDITOR AS postgres/service_role
-- ============================================================================
-- THIS DESTROYS ALL DATA, TABLES, FUNCTIONS, POLICIES, TRIGGERS, BUCKETS
-- USE ONLY FOR FRESH START IN DEVELOPMENT
-- ============================================================================

-- Disable RLS on all tables first (required before dropping policies)
do $$
declare r record;
begin
  for r in select tablename from pg_tables where schemaname = 'public' loop
    execute 'alter table public.' || quote_ident(r.tablename) || ' disable row level security';
  end loop;
end $$;

-- Drop all policies
do $$
declare r record;
begin
  for r in select policyname, tablename from pg_policies where schemaname = 'public' loop
    execute 'drop policy if exists ' || quote_ident(r.policyname) || ' on public.' || quote_ident(r.tablename);
  end loop;
end $$;

-- Drop all triggers on public tables
do $$
declare r record;
begin
  for r in select trigger_name, event_object_table from information_schema.triggers where trigger_schema = 'public' loop
    execute 'drop trigger if exists ' || quote_ident(r.trigger_name) || ' on public.' || quote_ident(r.event_object_table);
  end loop;
end $$;

-- Drop all functions in public schema
do $$
declare r record;
begin
  for r in select proname, oidvectortypes(proargtypes) as args
           from pg_proc p
           join pg_namespace n on n.oid = p.pronamespace
           where n.nspname = 'public' loop
    execute 'drop function if exists public.' || quote_ident(r.proname) || '(' || r.args || ') cascade';
  end loop;
end $$;

-- Drop all tables in public schema (cascades to dependent objects)
do $$
declare r record;
begin
  for r in select tablename from pg_tables where schemaname = 'public' loop
    execute 'drop table if exists public.' || quote_ident(r.tablename) || ' cascade';
  end loop;
end $$;

-- Drop all custom types/enums in public schema
do $$
declare r record;
begin
  for r in select typname from pg_type t
           join pg_namespace n on n.oid = t.typnamespace
           where n.nspname = 'public' and t.typtype = 'e' loop
    execute 'drop type if exists public.' || quote_ident(r.typname) || ' cascade';
  end loop;
end $$;

-- Drop all sequences in public schema
do $$
declare r record;
begin
  for r in select sequence_name from information_schema.sequences where sequence_schema = 'public' loop
    execute 'drop sequence if exists public.' || quote_ident(r.sequence_name) || ' cascade';
  end loop;
end $$;

-- Drop all views in public schema
do $$
declare r record;
begin
  for r in select table_name from information_schema.views where table_schema = 'public' loop
    execute 'drop view if exists public.' || quote_ident(r.table_name) || ' cascade';
  end loop;
end $$;

-- ============================================================================
-- STORAGE CLEANUP
-- ============================================================================

-- Drop storage policies
do $$
declare r record;
begin
  for r in select policyname from pg_policies where schemaname = 'storage' and tablename = 'objects' loop
    execute 'drop policy if exists ' || quote_ident(r.policyname) || ' on storage.objects';
  end loop;
end $$;

-- NOTE: Buckets cannot be deleted via SQL in Supabase.
-- Delete buckets manually via one of these methods:
-- 1. Supabase Dashboard: Storage > Buckets > click "..." > Delete bucket
-- 2. Supabase CLI: supabase storage buckets delete <bucket-id>
-- 3. Storage REST API: DELETE /storage/v1/bucket/<bucket-id>
-- Bucket IDs to delete: 'profile-photos', 'product-images'
--
-- After deleting buckets via Dashboard/CLI, run the verification query below.

-- ============================================================================
-- CLEAN AUTH USERS (optional - uncomment if you want to wipe auth too)
-- ============================================================================
-- delete from auth.users;
-- delete from auth.identities;

-- ============================================================================
-- RESET EXTENSIONS (optional - uncomment if you want to reset extensions)
-- ============================================================================
-- drop extension if exists "uuid-ossp" cascade;
-- drop extension if exists "pgcrypto" cascade;
-- create extension if not exists "uuid-ossp";
-- create extension if not exists "pgcrypto";

-- ============================================================================
-- VERIFICATION: Should return empty results
-- ============================================================================
select 'Tables' as object_type, count(*) from pg_tables where schemaname = 'public'
union all select 'Functions', count(*) from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public'
union all select 'Policies', count(*) from pg_policies where schemaname='public'
union all select 'Triggers', count(*) from information_schema.triggers where trigger_schema='public'
union all select 'Types/Enums', count(*) from pg_type t join pg_namespace n on n.oid=t.typnamespace where n.nspname='public' and t.typtype='e'
union all select 'Buckets (manual delete required)', count(*) from storage.buckets;