# Task: generate the Baseline Profile, run the benchmarks and smoke-test the release build

Read `docs/agents/AGENT_RULES.md` first. You work **in the main checkout** `/home/bao/Projects/Mobile/NexusExpo`
(dev shell `nix develop --command <cmd>`). Do not run `git commit/reset/checkout/stash`, never `./gradlew clean`.

For this task you have the emulator `emulator-5554` (API 36, x86_64, already booted) to yourself. Do not start a second
emulator and do not shut this one down. Use `adb -s emulator-5554`.

## Steps
1. Read `docs/perf/BENCHMARKS.md` and `baselineprofile/src/main/java/com/nexus/expo/benchmark/ExpoJourney.kt`. The UI
   was redesigned after the selectors were written: update selectors so the journey works on the current UI (floating
   glass tab bar labels, Agenda/Exhibitors titles, map search hint; both English and Vietnamese). Change only files
   under `baselineprofile/`.
2. Generate the profile: `./gradlew --max-workers=2 :app:generateReleaseBaselineProfile` (append
   `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR` if needed). Review the
   produced `app/src/release/generated/baselineProfiles/baseline-prof.txt` (it should contain
   `com/nexus/expo/feature/...` and Compose entries) and keep it.
3. Run `StartupBenchmark` and `ScrollBenchmark` as documented; collect the medians (timeToInitialDisplay cold/warm for
   `None` vs `Partial(Require)`, frameDurationCpuMs / frameOverrunMs P50/P90/P99 for Agenda scrolling).
4. Release smoke test: `./gradlew :app:assembleRelease`, install `app/build/outputs/apk/release/app-release.apk`
   (`adb install -r`; uninstalling first is fine), launch, continue as guest, open each tab, open a session, open the
   pass, open the 3D model from the map, then check `adb logcat -b crash` is empty and save screenshots to
   `docs/perf/release-smoke/` (PNG, scaled to 40%). If R8 breaks something, fix it in `app/proguard-rules.pro` or
   `core/routing/consumer-rules.pro` with a commented keep rule and re-test.
5. Measure cold start for the debug and release builds with `adb shell am start -S -W -n com.nexus.expo/.MainActivity`
   (10 runs each, median TotalTime) and the `Fully drawn` log line.
6. Write all numbers into `docs/perf/BENCHMARKS.md` (a results table with device, date and build) and finish.

## Report (final message, also written to docs/agents/REPORT_bench.md)
Selector changes, profile size (lines), the benchmark tables, release smoke result with screenshot paths, any keep
rules added.
