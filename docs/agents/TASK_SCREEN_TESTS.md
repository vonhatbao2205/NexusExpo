# Task: screenshot + ViewModel tests for the redesigned screens

Read `docs/agents/AGENT_RULES.md` first. You work **in the main checkout** `/home/bao/Projects/Mobile/NexusExpo`
(dev shell: `nix develop --command <cmd>`), at the same time as the lead (UI) and a map agent. Do not run
`git commit/reset/checkout/stash`, never `./gradlew clean`, never start/stop the emulator.

The lead redesigned the app (design system v2 in `core/designsystem`: tokens, `Motion.kt`, `Glass.kt` (Haze 2.1),
`Shaders.kt` (AGSL with fallbacks), components incl. `Celebrate.kt`; screens: Agenda, Exhibitors, Profile/Badge/
Settings, Session detail, Auth, Onboarding, MainShell with a floating glass tab bar). Roborazzi is already set up in
`:core:designsystem` (`ComponentScreenshotTest.kt`, goldens in `core/designsystem/src/test/screenshots/`) but the
goldens were recorded against an older snapshot of the components.

## You own (new/updated test code only)
- `core/designsystem/src/test/**` and its goldens
- `app/src/test/**` (new screenshot tests, ViewModel tests); `app/build.gradle.kts` only to add the Roborazzi plugin
  and test dependencies (copy the setup from `core/designsystem/build.gradle.kts`; add catalog entries only, never
  change versions)
- `docs/perf/SCREENSHOTS.md` (how to record/verify)

Do not edit production code. If something cannot be tested without a production change, describe the smallest change
in your report.

## Goals
1. Re-record the design-system goldens for the current components and extend `ComponentScreenshotTest` to cover the new
   ones: `ActionTile`, `TextAction`, `SearchField` (empty + text + focused if possible), `ListRow`/`GroupedList`,
   `ProgressLine`, `ScreenHeader`, `Avatar`/`AvatarStack`, `SuccessBurst` (mid-animation via the paused frame clock),
   `GlassSurface` (with a null `LocalHazeState` → solid fallback), light + dark.
2. App screenshot tests (Robolectric, `@GraphicsMode(NATIVE)`, fixed device config 411×891 dp, both themes, `en` and
   `vi` for one screen) for the stateless parts you can drive with fake data: the Agenda timeline (build an
   `AgendaUiState` from `app/src/test/java/com/nexus/expo/testing/VenueFixture.kt`; the screen composables are
   `private`, so test through `AgendaScreen` with a fake `AgendaViewModel` built from the existing
   `ViewModelFixture.kt`, or report what needs to become `internal`), the Exhibitors directory, the Profile screen and
   the Session detail. Freeze the expo clock (fixture) so "now" lines and live cards are deterministic.
3. ViewModel tests for the new `AgendaUiState` fields (`dayCounts`, `mineCount`, `filterCount`, `isToday`,
   `clearTracksAndKinds()` keeping day/mine/query).
4. Make `./gradlew :core:designsystem:verifyRoborazziDebug :app:verifyRoborazziDebug :app:testDebugUnitTest` pass and
   paste the summary lines. Note: the map screen and venue JSON are still changing — do not snapshot the map.

If the build fails in a file you do not own (the others are mid-edit), wait a minute and retry; do not edit it.

## Report (final message)
Files added, list of goldens (paths), any production change you recommend, test summary lines.
