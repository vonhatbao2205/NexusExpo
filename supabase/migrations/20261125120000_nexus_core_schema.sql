-- NEXUS EXPO 2026 — core schema
-- Accounts (profiles), personal visit plan, favourites, and session registrations
-- with server-side capacity + waitlist handling. Session seat counts are broadcast
-- through Supabase Realtime so every client sees live availability.

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

-- ───────────────────────── profiles ─────────────────────────
create table public.profiles (
  id            uuid primary key references auth.users (id) on delete cascade,
  display_name  text not null default '' check (char_length(display_name) <= 80),
  company       text not null default '' check (char_length(company) <= 120),
  job_title     text not null default '' check (char_length(job_title) <= 120),
  interests     text[] not null default '{}',
  badge_tier    text not null default 'visitor' check (badge_tier in ('visitor','pro','press','exhibitor')),
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
);
alter table public.profiles enable row level security;

create policy "profiles: read own"   on public.profiles for select to authenticated
  using ((select auth.uid()) = id);
create policy "profiles: update own" on public.profiles for update to authenticated
  using ((select auth.uid()) = id) with check ((select auth.uid()) = id);

grant select, update (display_name, company, job_title, interests, updated_at) on public.profiles to authenticated;

create or replace function private.handle_new_user()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, display_name)
  values (new.id, coalesce(nullif(new.raw_user_meta_data ->> 'display_name', ''), split_part(new.email, '@', 1)));
  return new;
end $$;

create trigger on_auth_user_created after insert on auth.users
  for each row execute function private.handle_new_user();

create or replace function private.touch_updated_at()
returns trigger language plpgsql set search_path = '' as $$
begin new.updated_at := now(); return new; end $$;

create trigger profiles_touch before update on public.profiles
  for each row execute function private.touch_updated_at();

-- ───────────────────────── sessions (catalogue) ─────────────────────────
create table public.sessions (
  id               text primary key,
  title            text not null,
  venue_object_id  text not null,
  kind             text not null check (kind in ('keynote','talk','workshop','panel','demo','show')),
  starts_at        timestamptz not null,
  ends_at          timestamptz not null,
  capacity         integer not null check (capacity > 0),
  registered_count integer not null default 0,
  constraint sessions_time_ok check (ends_at > starts_at),
  constraint sessions_count_ok check (registered_count between 0 and capacity)
);
create index sessions_venue_object_idx on public.sessions (venue_object_id);
alter table public.sessions enable row level security;

create policy "sessions: public read" on public.sessions for select to anon, authenticated using (true);
grant select on public.sessions to anon, authenticated;

-- ───────────────────────── registrations ─────────────────────────
create table public.registrations (
  user_id     uuid not null references auth.users (id) on delete cascade,
  session_id  text not null references public.sessions (id) on delete cascade,
  status      text not null default 'registered' check (status in ('registered','waitlisted')),
  created_at  timestamptz not null default now(),
  primary key (user_id, session_id)
);
create index registrations_session_idx on public.registrations (session_id, status, created_at);
alter table public.registrations enable row level security;

create policy "registrations: read own"   on public.registrations for select to authenticated
  using ((select auth.uid()) = user_id);
create policy "registrations: insert own" on public.registrations for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy "registrations: delete own" on public.registrations for delete to authenticated
  using ((select auth.uid()) = user_id);
grant select, insert (user_id, session_id), delete on public.registrations to authenticated;

-- Capacity is decided by the server, never by the client: the session row is locked,
-- the seat is taken if one is free, otherwise the attendee joins the waitlist.
create or replace function private.registration_before_insert()
returns trigger language plpgsql security definer set search_path = '' as $$
declare s public.sessions%rowtype;
begin
  if new.user_id is distinct from auth.uid() then
    raise exception 'cannot register on behalf of another user' using errcode = '42501';
  end if;
  select * into s from public.sessions where id = new.session_id for update;
  if not found then raise exception 'unknown session %', new.session_id using errcode = 'P0002'; end if;
  if s.ends_at < now() then raise exception 'session already ended' using errcode = 'P0001'; end if;
  if s.registered_count < s.capacity then
    new.status := 'registered';
    update public.sessions set registered_count = registered_count + 1 where id = s.id;
  else
    new.status := 'waitlisted';
  end if;
  new.created_at := now();
  return new;
end $$;

create trigger registrations_capacity before insert on public.registrations
  for each row execute function private.registration_before_insert();

-- Cancelling a confirmed seat frees it and promotes the oldest waitlisted attendee.
create or replace function private.registration_after_delete()
returns trigger language plpgsql security definer set search_path = '' as $$
declare promoted uuid;
begin
  if old.status = 'registered' then
    perform 1 from public.sessions where id = old.session_id for update;
    select user_id into promoted from public.registrations
      where session_id = old.session_id and status = 'waitlisted'
      order by created_at limit 1 for update skip locked;
    if promoted is not null then
      update public.registrations set status = 'registered'
        where session_id = old.session_id and user_id = promoted;
    else
      update public.sessions set registered_count = greatest(registered_count - 1, 0) where id = old.session_id;
    end if;
  end if;
  return old;
end $$;

create trigger registrations_release after delete on public.registrations
  for each row execute function private.registration_after_delete();

-- ───────────────────────── personal plan ─────────────────────────
create table public.plan_items (
  user_id     uuid not null references auth.users (id) on delete cascade,
  item_id     text not null check (char_length(item_id) <= 40),
  item_kind   text not null check (item_kind in ('booth','session','room','hall')),
  sort_order  integer not null default 0,
  note        text not null default '' check (char_length(note) <= 280),
  created_at  timestamptz not null default now(),
  primary key (user_id, item_id)
);
alter table public.plan_items enable row level security;
create policy "plan: read own"   on public.plan_items for select to authenticated using ((select auth.uid()) = user_id);
create policy "plan: insert own" on public.plan_items for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "plan: update own" on public.plan_items for update to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "plan: delete own" on public.plan_items for delete to authenticated using ((select auth.uid()) = user_id);
grant select, insert, update, delete on public.plan_items to authenticated;

-- ───────────────────────── favourites ─────────────────────────
create table public.favorites (
  user_id     uuid not null references auth.users (id) on delete cascade,
  object_id   text not null check (char_length(object_id) <= 40),
  created_at  timestamptz not null default now(),
  primary key (user_id, object_id)
);
alter table public.favorites enable row level security;
create policy "favorites: read own"   on public.favorites for select to authenticated using ((select auth.uid()) = user_id);
create policy "favorites: insert own" on public.favorites for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "favorites: delete own" on public.favorites for delete to authenticated using ((select auth.uid()) = user_id);
grant select, insert, delete on public.favorites to authenticated;

-- ───────────────────────── account deletion ─────────────────────────
create or replace function private.delete_current_user()
returns void language plpgsql security definer set search_path = '' as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not authenticated' using errcode = '42501'; end if;
  delete from public.registrations where user_id = uid;   -- fires seat release / waitlist promotion
  delete from auth.users where id = uid;                    -- cascades to profile, plan, favourites
end $$;

create or replace function public.delete_my_account()
returns void language sql security invoker set search_path = '' as $$
  select private.delete_current_user();
$$;

grant usage on schema private to authenticated;
revoke all on function private.delete_current_user() from public, anon;
grant execute on function private.delete_current_user() to authenticated;
revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
revoke all on function private.handle_new_user() from public, anon, authenticated;
revoke all on function private.registration_before_insert() from public, anon, authenticated;
revoke all on function private.registration_after_delete() from public, anon, authenticated;
revoke all on function private.touch_updated_at() from public, anon, authenticated;

-- ───────────────────────── realtime ─────────────────────────
alter publication supabase_realtime add table public.sessions;
alter publication supabase_realtime add table public.registrations;
