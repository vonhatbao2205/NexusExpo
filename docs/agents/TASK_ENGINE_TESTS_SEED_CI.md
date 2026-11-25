# Task: map-engine tests, data-set validation, Supabase seed, CI

You own: `core/map-engine/src/test/**`, `core/model/src/test/**`, `tools/supabase/**`, `supabase/seed/**`,
`.github/workflows/**`. Read-only for you: everything else (in particular `core/map-engine/src/main` — if you find a
bug there, describe it precisely in your report with a failing test, but do not change main code).

## 1. JVM unit tests for `:core:map-engine` (`./gradlew :core:map-engine:test`)
Read `core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/*.kt` first (Projection, Camera, CameraBounds,
SceneModel, ProjectedScene, SpatialGrid, HitTester, Lod). Write focused tests:
* Projection: `unprojectFloor(sceneX(p), sceneY(p, 0))` returns p for flat and tilted/rotated projections;
  `blend(0)` is the identity; depth ordering is monotonic along the rotated y axis.
* Camera: `zoomAround` keeps the scene point under the focus fixed (within 1e-3), respects `ZoomLimits`;
  `toScene(toScreen(p)) == p`; `fit` puts the content centre at the visible centre and the content inside the
  visible area; `CameraBounds.clamp` never lets the content leave so that less than half of the visible area is
  covered (test extreme pans in all 4 directions and extreme zooms).
* HitTester with a tiny synthetic `Venue` (build `Venue`/`VenueObject` instances in the test): direct hit,
  miss, near-edge hit within the slop and miss beyond it, hit after pan and after zoom (screen → scene with a
  non-identity camera), front-most wins when two silhouettes overlap in the tilted projection, `isEligible`
  excludes objects.
* Real data set: load `app/src/main/assets/venue/nexus_expo_2026.json` (path relative to the root project dir;
  use `System.getProperty("user.dir")` and walk up until `settings.gradle.kts` is found) with
  `Json { ignoreUnknownKeys = true }`. For both levels, for projections blend(0), blend(0.5), blend(1) and for
  ≥ 5 different cameras (random seeded pans/zooms within limits): tapping the screen position of every object's
  top-face centroid must return that object (allowing an object in front of it only in tilted mode — then assert
  the returned object is in front, i.e. larger depth). Report the number of checks performed.
* Lod thresholds.

## 2. Data-set validation (`:core:model` tests, `./gradlew :core:model:test`)
Load the same JSON into `com.nexus.expo.model.venue.Venue` and assert: each level has between 50 and 250
interactive objects; total > 250; all ids unique; every exhibitor's `boothId` exists and points back via
`exhibitorId`; every session's `objectId` exists and is a HALL/STAGE/MEETING_ROOM; sessions in the same room do
not overlap; every `navNodeId` exists; every object's nav node can reach every other object's nav node
(BFS on `nav.edges`, both directions); footprints have ≥ 3 points and positive area; no two objects on the same
level overlap (sample interior points of each polygon and test containment in others; allow touching edges);
every zone referenced exists; `roomBaselineBusy` only references MEETING_ROOMs and does not overlap per room.

## 3. Supabase seed (`tools/supabase/make_seed.py`, run with `python3 -I`)
Generate `supabase/seed/seed.sql` from the venue JSON: idempotent upsert of `public.sessions`
(id, title, venue_object_id, kind lower-case, starts_at/ends_at = expo day N → 2026-12-(9+N) local time +07:00,
capacity, registered_count = registeredBase) using `insert … on conflict (id) do update`, and the meeting-room
baseline into `public.room_busy_slots` with `source='baseline'` (delete existing baseline rows first, then insert;
`during = tstzrange(start, end, '[)')`). Keep statements under ~900 KB per file (split into seed_01.sql, seed_02.sql …
if needed). See `supabase/migrations/*.sql` for the schema. Do NOT try to execute it — the lead runs it.

## 4. CI (`.github/workflows/android.yml`)
On push/PR: checkout, JDK 21 (temurin), Android SDK with `platforms;android-37.0` (or whatever sdkmanager id
matches compileSdk 37) + build-tools, Gradle cache, `./gradlew :app:assembleDebug testDebugUnitTest
:core:map-engine:test :core:model:test`, a Rust job running `cargo test` + `cargo clippy -D warnings` in
`rust/nexus-core`, and upload the debug APK as an artifact. Make the workflow independent of Nix.
In `local.properties`-less CI the app must still build (it does: defaults are in `app/build.gradle.kts`).

Done when `nix develop --command ./gradlew :core:map-engine:test :core:model:test` passes (or the failing tests
document real bugs in main code, reported precisely) and the seed SQL is generated.
