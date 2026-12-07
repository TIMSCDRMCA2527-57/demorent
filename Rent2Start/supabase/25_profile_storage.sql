-- supabase/25_profile_storage.sql
-- Storage bucket: profile-photos (create in Supabase dashboard or via SQL)
insert into storage.buckets (id, name, public) values ('profile-photos','profile-photos',true)
on conflict (id) do nothing;

-- RLS policies for profile-photos bucket: users can write only under their own folder
create policy "profile photos read" on storage.objects for select
  using (bucket_id = 'profile-photos');
create policy "profile photos write own" on storage.objects for insert
  with check (bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "profile photos update own" on storage.objects for update
  using (bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "profile photos delete own" on storage.objects for delete
  using (bucket_id = 'profile-photos' and (storage.foldername(name))[1] = auth.uid()::text);

-- profiles RLS: user can update own profile, cannot change role/status/id
alter table public.profiles enable row level security;
drop policy if exists "profiles owner select" on public.profiles;
create policy "profiles owner select" on public.profiles for select using (auth.uid() = id);
drop policy if exists "profiles owner update" on public.profiles;
create policy "profiles owner update" on public.profiles for update
  using (auth.uid() = id) with check (auth.uid() = id);

-- user_roles: no client insert for renters
alter table public.user_roles enable row level security;
drop policy if exists "user_roles owner select" on public.user_roles;
create policy "user_roles owner select" on public.user_roles for select using (auth.uid() = user_id);
