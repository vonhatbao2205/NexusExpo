# Task: faster, failure-proof startup (data layer + app start)

Read `docs/agents/AGENT_RULES.md` first. You work **in the main checkout** `/home/bao/Projects/Mobile/NexusExpo`
(dev shell: `nix develop --command <cmd>`), at the same time as the lead (UI) and a map agent. Do not run
`git commit/reset/checkout/stash`, never `./gradlew clean`, never start/stop the emulator.

Context: `docs/perf/FINDINGS.md` (section "Findings for other owners") lists two startup problems that you now own.

## You own
- `core/data/**`
- `app/src/main/java/com/nexus/expo/navigation/AppViewModel.kt`, `app/src/main/java/com/nexus/expo/MainActivity.kt`,
  `app/src/main/java/com/nexus/expo/NexusApplication.kt`, `app/src/main/java/com/nexus/expo/di/**`
- tests for these (`core/data/src/test`, `app/src/test/java/com/nexus/expo/navigation/`)

Everything else is read-only for you. `core/model` contracts must stay source compatible.

## Goals
1. **Lazy Supabase.** The first `AppViewModel` resolves the auth repository, whose constructor graph builds the Supabase
   client (OkHttp, Auth, PostgREST, Realtime) on the main thread during the splash. Inject a `Provider`/`Lazy`
   (or a small `SupabaseClientHolder` that builds the client on `Dispatchers.IO` once) through the auth/remote chain so
   nothing network-related is constructed on the main thread before the first frame. Guest users and the offline
   path must not create the client at all until they sign in or a sync is scheduled. Keep behaviour identical otherwise.
2. **Splash can never hang.** If reading DataStore or opening Room throws during the local identity transition, the
   start destination currently stays `Loading` forever. Add a retryable startup state: the splash ends, the app shows a
   small error screen with a Retry button (simple Compose in `navigation/`, use `com.nexus.expo.designsystem`
   components: `EmptyState` + `NexusButton(tone = ButtonTone.Signal)`; strings EN + VI appended in a block marked
   `<!-- startup -->` in `app/src/main/res/values/strings.xml` and `values-vi/strings.xml`, re-read each file right
   before editing because others edit it too, and run `python3 -I app/src/test/verify_vi.py`).
3. **Tests.** Unit tests proving: the Supabase client is not created for a guest start; a throwing DataStore/Room leads
   to the error state and Retry recovers; the existing 34 `:core:data` tests still pass.
   Run `./gradlew :core:data:testDebugUnitTest :app:testDebugUnitTest`.
4. **Measure.** Add a JVM micro-measurement or a Logcat `reportFullyDrawn()` hook (one line in `MainActivity` when the
   first real destination is shown) so the lead can compare cold start with `adb shell am start -W` before/after.

If the build fails in a file you do not own (the others are mid-edit), wait a minute and retry; do not edit it.

## Report (final message)
Files changed, what moved off the main thread, the new startup states, test summary lines, and how to measure.
