-- Run in the Supabase SQL editor. User data is isolated by authenticated.uid().
create table if not exists public.user_backups (
  user_id uuid primary key references auth.users(id) on delete cascade,
  payload text not null,
  updated_at timestamptz not null default now(),
  constraint user_backups_payload_size check (octet_length(payload) <= 90000000)
);

alter table public.user_backups enable row level security;
revoke all on public.user_backups from anon;
grant select, insert, update, delete on public.user_backups to authenticated;

drop policy if exists "read own encrypted backup" on public.user_backups;
create policy "read own encrypted backup" on public.user_backups
  for select to authenticated using (auth.uid() = user_id);
drop policy if exists "insert own encrypted backup" on public.user_backups;
create policy "insert own encrypted backup" on public.user_backups
  for insert to authenticated with check (auth.uid() = user_id);
drop policy if exists "update own encrypted backup" on public.user_backups;
create policy "update own encrypted backup" on public.user_backups
  for update to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "delete own encrypted backup" on public.user_backups;
create policy "delete own encrypted backup" on public.user_backups
  for delete to authenticated using (auth.uid() = user_id);
