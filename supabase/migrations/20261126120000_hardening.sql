-- Hosted projects may install this event trigger separately from the app migrations.
-- Changing the function's ACL keeps the existing event trigger and its owner intact.
do $$
begin
  if to_regprocedure('public.rls_auto_enable()') is not null then
    revoke execute on function public.rls_auto_enable() from public, anon, authenticated;
    alter function public.rls_auto_enable() set search_path = '';
  end if;
end $$;

-- Venue-object lookup is in the Android asset. Session refreshes page by primary key.
drop index public.sessions_venue_object_idx;
-- Keep registrations_session_idx: seat release selects the oldest waitlisted row
-- for a session, and the foreign key needs its leading session_id on cascade.
-- Busy-slot refresh pages by id; the overlap constraint has its own GiST index.
drop index public.room_busy_room_idx;

-- Owner policies already scope to authenticated and use (select auth.uid()).
-- Catalogue sessions and anonymized busy slots are intentionally readable by guests.
-- Serialize concurrent inserts for one visitor before counting their bookings.
create or replace function private.room_booking_before_insert()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if new.user_id is distinct from auth.uid() then
    raise exception 'cannot book on behalf of another user' using errcode = '42501';
  end if;
  perform 1 from auth.users where id = new.user_id for no key update;
  if (select count(*) from public.room_bookings where user_id = new.user_id) >= 10 then
    raise exception 'booking limit reached' using errcode = 'P0001';
  end if;
  insert into public.room_busy_slots (id, room_id, during, source)
  values (new.id, new.room_id, tstzrange(new.starts_at, new.ends_at, '[)'), 'booking');
  return new;
exception when exclusion_violation then
  raise exception 'slot already taken' using errcode = '23P01';
end $$;
