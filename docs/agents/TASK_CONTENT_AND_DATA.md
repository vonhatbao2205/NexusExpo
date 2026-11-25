# Task: (1) expo content catalogue, then (2) the `:core:data` module

You own: `tools/venuegen/content/**` (part 1) and `core/data/**` (part 2). Do part 1 first and write it to disk
as soon as it is done (the lead is waiting for it), then do part 2.

NEXUS EXPO 2026 is a **fictional** world's-fair-style technology expo (10–12 Dec 2026, Thu Thiem, Ho Chi Minh City,
timezone Asia/Ho_Chi_Minh). Districts (zone keys): `SPACE`, `ROBOTICS`, `GAMING`, `DIGITAL_ARTS`, `MOBILITY`,
`GREEN` on Level 1 around a central keynote hall "The Core", plus `LAUNCHPAD` (startup pods on Level 2 skybridges)
and the Level 2 conference rooms.

## Part 1 — content (English, polished, believable, original)
All names must be **fictional** — never use real companies, products, brands, celebrities or real people.
Avoid names that are one letter away from a real brand. Tone: confident, concrete, product-marketing quality,
no lorem ipsum, no repeated sentence templates, vary sentence structure. Use plain ASCII punctuation except
Vietnamese diacritics where Vietnamese is used.

### `tools/venuegen/content/exhibitors.json`
```json
{ "SPACE": [ExhibitorContent × 40], "ROBOTICS": [× 40], "GAMING": [× 40], "DIGITAL_ARTS": [× 40],
  "MOBILITY": [× 40], "GREEN": [× 40], "LAUNCHPAD": [× 45] }
```
`ExhibitorContent = { "name", "tagline" (≤ 60 chars), "description" (2–3 sentences, 220–380 chars),
"category" (short, e.g. "Launch systems", "Indie studio"), "country" (ISO-3166 alpha-2; mix ~35% Asia incl. ~10% VN,
30% Europe, 20% Americas, rest elsewhere), "brandColor" ("#RRGGBB", saturated but not neon, varied),
"monogram" (1–2 uppercase letters), "products" (3 items, ≤ 40 chars each), "tags" (3–5 lowercase keywords),
"demos" (2 demo titles, ≤ 48 chars) }`.
Order each list from flagship (first 4 are large "pavilion" exhibitors) to small. LAUNCHPAD = early-stage startups
spread across all six themes (add `"theme": "<ZONE KEY>"` to each LAUNCHPAD item).

### `tools/venuegen/content/sessions.json`
```json
{ "CORE":   { "keynotes": [SessionContent × 12], "shows": [SessionContent × 3] },
  "SPACE": [× 18], "ROBOTICS": [× 18], "GAMING": [× 18], "DIGITAL_ARTS": [× 18], "MOBILITY": [× 18], "GREEN": [× 18],
  "SUMMIT": [× 18], "WORKSHOPS": [× 36] }
```
`SessionContent = { "title" (≤ 70 chars), "kind" (one of KEYNOTE TALK WORKSHOP PANEL DEMO SHOW), "description"
(2–3 sentences, 200–360 chars), "level" (Beginner | Intermediate | Advanced | All levels), "language" ("EN", or "VI"
for ~20% — then title + description are in natural Vietnamese), "tags" (2–4), "speakers" (integer 0–3, how many
speakers the generator should assign), "zone" (required only in SUMMIT and WORKSHOPS: which district it belongs to) }`.
District lists (18) are what happens on that district's stage: mix of TALK/PANEL/DEMO plus 2 SHOW items.
CORE keynotes are big-picture visionary talks; CORE shows are evening spectacles (light/projection/drone shows).
WORKSHOPS are hands-on (kind WORKSHOP), SUMMIT is cross-industry PANEL/TALK.

### `tools/venuegen/content/speakers.json`
`[ { "name", "title", "company", "bio" (1–2 sentences ≤ 220 chars) } × 110 ]` — fictional people, culturally diverse
(include ~15 Vietnamese names with correct diacritics), companies may reference the fictional exhibitors.

### `tools/venuegen/content/meeting_rooms.json`
`[ { "name" (e.g. "Saigon Room"), "description" (1 sentence), "amenities": [3–4 short items] } × 16 ]`.

Validate with a short Python script (`python3 -I`) that every file parses, counts match, required keys exist,
lengths are respected and names are unique across the whole catalogue. Report the validation output.

## Part 2 — `:core:data` (package `com.nexus.expo.data`)
Implement the repository contracts in `core/model/src/main/kotlin/com/nexus/expo/model/repository/Repositories.kt`
using the domain types in `core/model/.../user/UserModels.kt` and `.../venue/Venue.kt`. `core/data/build.gradle.kts`
already declares Room, DataStore, WorkManager, Hilt, supabase-kt 3.9.0 (auth-kt, postgrest-kt, realtime-kt) and Ktor OkHttp.
Read the actual supabase-kt 3.9 API from the downloaded sources/jars in the Gradle cache before using it
(it changed a lot between versions) — do not guess.

Backend: Supabase project (schema already deployed; see `supabase/migrations/*.sql` for tables, RLS, triggers).
URL + publishable key are provided by the app as Hilt-injected `SupabaseConfig(url, key)` — create that data class in
`core/data` and let the app module provide it (lead will wire it from BuildConfig `SUPABASE_URL`/`SUPABASE_KEY`).
Deep-link scheme for auth redirects: `nexusexpo://auth/callback`.

Requirements:
* **VenueRepository** — `AssetVenueRepository` parses `assets/venue/nexus_expo_2026.json` (lives in the app module;
  open through `Context.assets`) with kotlinx.serialization (`ignoreUnknownKeys`), on `Dispatchers.Default`,
  memoised behind a `Mutex`.
* **AuthRepository** — supabase-kt Auth (email + password). `signUp` returns `NeedsEmailConfirmation` when no session
  comes back. Map GoTrue errors to `AuthError` (invalid credentials, email not confirmed, user already exists,
  weak password, rate limit, network). Guest mode persisted in DataStore. `authState` combines both.
  `deleteAccount` calls RPC `delete_my_account` then signs out locally. `updateProfile` updates `public.profiles`.
  Profile is fetched after sign-in. Session persisted by supabase-kt (use its default SettingsSessionManager or a
  DataStore-backed one).
* **Offline-first user data** in Room (`NexusDatabase`): plan items, favourites, registrations, room bookings, and an
  outbox table of pending remote operations. UI reads Room flows (`stateIn` an application `CoroutineScope`).
  - Guest: everything stays local; registrations/bookings are *simulated* against the mock capacities/baselines
    (seat taken if `registeredBase + local < capacity`, else waitlisted; bookings rejected if overlapping busy slots).
  - Signed in: write locally first + enqueue outbox op, a `SyncWorker` (Hilt WorkManager, unique work, network
    constraint, exponential backoff) pushes to Supabase (`plan_items`, `favorites` upsert/delete). Registrations and
    room bookings are **server-authoritative**: call Supabase directly (insert/delete), store the returned status/row;
    map errors (exclusion violation → `SLOT_TAKEN`, limit → `LIMIT_REACHED`, IO → `OFFLINE`).
  - On sign-in: merge the guest's local plan/favourites into the account (upload), then pull remote state
    (plan, favourites, registrations, bookings). On sign-out: clear user tables (keep nothing of the previous account).
* **Live data**: `RegistrationRepository.live` = mock baseline (`Session.capacity/registeredBase`) overlaid with
  `public.sessions.registered_count` fetched on start and kept fresh by a Realtime postgres-changes subscription
  on `sessions` (only while the app process is in foreground — expose `start()/stop()` or use
  `ProcessLifecycleOwner`). `RoomBookingRepository.busy` = baseline (`Venue.roomBaselineBusy`) + `room_busy_slots`
  (realtime) + my bookings flagged `mine=true`. Time conversion: expo day N = 2026-12-(9+N) in +07:00; minutes since
  local midnight.
* **SettingsRepository** — DataStore Preferences for `AppSettings`.
* **Reminders** — `SessionReminderScheduler`: when a registration becomes REGISTERED (and settings allow), schedule a
  WorkManager one-time work at `start - reminderLeadMin` (real expo time; skip if in the past) that posts a
  notification (channel "session_reminders"; small icon: use `android.R.drawable.ic_popup_reminder`; content intent
  opens the app with extra `session_id`). Cancel on unregister/sign-out.
* **Hilt**: `DataModule` binding every repository as `@Singleton`, providing `SupabaseClient`, `NexusDatabase`,
  DataStore, `@ApplicationScope CoroutineScope`, `RouteEngine` (from `RouteEngineFactory.create()` in `:core:routing` —
  if that module is not ready yet, depend only on the `RouteEngine` interface and provide it via a small
  `RouteEngineProvider` that the lead can swap).
* Network monitor (`ConnectivityManager` callback flow) exposed as `NetworkMonitor.isOnline: StateFlow<Boolean>`.
* Tests (`./gradlew :core:data:testDebugUnitTest`, Robolectric where needed): DAO tests with in-memory Room,
  guest registration/waitlist simulation, booking overlap rejection, outbox enqueue/compaction (add then remove →
  no remote op), time conversion, error mapping.

Done when `nix develop --command ./gradlew :core:data:assembleDebug :core:data:testDebugUnitTest` passes.
