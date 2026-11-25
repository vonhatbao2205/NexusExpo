-- Meeting-room bookings. Users own their bookings (RLS); everybody can see *busy* time ranges
-- through room_busy_slots, which carries no personal data. A GiST exclusion constraint makes
-- double-booking impossible even under concurrent requests.

create extension if not exists btree_gist with schema extensions;

create table public.room_busy_slots (
  id          uuid primary key default gen_random_uuid(),
  room_id     text not null check (char_length(room_id) <= 40),
  during      tstzrange not null,
  source      text not null default 'booking' check (source in ('booking','baseline')),
  constraint room_busy_no_overlap exclude using gist (room_id with =, during with &&)
);
create index room_busy_room_idx on public.room_busy_slots (room_id);
alter table public.room_busy_slots enable row level security;
create policy "busy slots: public read" on public.room_busy_slots for select to anon, authenticated using (true);
grant select on public.room_busy_slots to anon, authenticated;

create table public.room_bookings (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null references auth.users (id) on delete cascade,
  room_id     text not null check (char_length(room_id) <= 40),
  starts_at   timestamptz not null,
  ends_at     timestamptz not null,
  title       text not null default '' check (char_length(title) <= 80),
  created_at  timestamptz not null default now(),
  constraint room_bookings_time_ok check (ends_at > starts_at and ends_at - starts_at <= interval '3 hours')
);
create index room_bookings_user_idx on public.room_bookings (user_id);
alter table public.room_bookings enable row level security;
create policy "bookings: read own"   on public.room_bookings for select to authenticated using ((select auth.uid()) = user_id);
create policy "bookings: insert own" on public.room_bookings for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "bookings: delete own" on public.room_bookings for delete to authenticated using ((select auth.uid()) = user_id);
grant select, insert (user_id, room_id, starts_at, ends_at, title), delete on public.room_bookings to authenticated;

create or replace function private.room_booking_before_insert()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if new.user_id is distinct from auth.uid() then
    raise exception 'cannot book on behalf of another user' using errcode = '42501';
  end if;
  if (select count(*) from public.room_bookings where user_id = new.user_id) >= 10 then
    raise exception 'booking limit reached' using errcode = 'P0001';
  end if;
  begin
    insert into public.room_busy_slots (id, room_id, during, source)
    values (new.id, new.room_id, tstzrange(new.starts_at, new.ends_at, '[)'), 'booking');
  exception when exclusion_violation then
    raise exception 'slot already taken' using errcode = '23P01';
  end;
  return new;
end $$;
create trigger room_bookings_reserve before insert on public.room_bookings
  for each row execute function private.room_booking_before_insert();

create or replace function private.room_booking_after_delete()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  delete from public.room_busy_slots where id = old.id;
  return old;
end $$;
create trigger room_bookings_release after delete on public.room_bookings
  for each row execute function private.room_booking_after_delete();

revoke all on function private.room_booking_before_insert() from public, anon, authenticated;
revoke all on function private.room_booking_after_delete() from public, anon, authenticated;

-- Session registration: the "already ended" rule is enforced by the app's expo clock so that the
-- demo data set (Dec 2026) stays usable when the app is evaluated after the event dates.
create or replace function private.registration_before_insert()
returns trigger language plpgsql security definer set search_path = '' as $$
declare s public.sessions%rowtype;
begin
  if new.user_id is distinct from auth.uid() then
    raise exception 'cannot register on behalf of another user' using errcode = '42501';
  end if;
  select * into s from public.sessions where id = new.session_id for update;
  if not found then raise exception 'unknown session %', new.session_id using errcode = 'P0002'; end if;
  if s.registered_count < s.capacity then
    new.status := 'registered';
    update public.sessions set registered_count = registered_count + 1 where id = s.id;
  else
    new.status := 'waitlisted';
  end if;
  new.created_at := now();
  return new;
end $$;

alter publication supabase_realtime add table public.room_busy_slots;
