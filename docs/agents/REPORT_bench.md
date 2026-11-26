# NEXUS EXPO Android benchmark run

## Journey

Updated `baselineprofile/src/main/java/com/nexus/expo/benchmark/ExpoJourney.kt` to find the floating navigation controls by their English or Vietnamese child labels, and to distinguish Agenda and Exhibitors screen titles from identically named tabs. The Explore check accepts the localized search hint or the editable field exposed above it. The You check waits for the entry badge. List flings start above the floating tabs. During collection, down and up flings reached different sessions and different directory entries on the emulator.

## Generated profile

The generated Baseline Profile contains 29,219 distinct rule lines (3,146,532 bytes), including 1,292 app feature rules and 15,189 AndroidX Compose rules by declaring class. AndroidX reported a stable profile on iteration 15. The release APK contains both `assets/dexopt/baseline.prof` and `assets/dexopt/baseline.profm`. [Generated profile](../../app/src/release/generated/baselineProfiles/baseline-prof.txt)

## Device results on 26 November 2026

All timings are in milliseconds. Tests ran on `emulator-5554` (`nexus36`, Google `sdk_gphone64_x86_64`, Android 16 / API 36, build `BE2A.250530.026.F3`), at 1080 × 2400, 420 dpi and 60 Hz, on AC power. The app was NEXUS EXPO 1.0.0 (1), built in the shared checkout. Profile generation began on the v2 changes over `64d2fcf`, the benchmark APK was built at `6444bd7`, and the release and debug APKs were assembled at `7e50519`. The timing runs used English and the guest account. These numbers describe this emulator on a shared development host.

### Startup macrobenchmark

Median of 10 launches per cell on the minified, profileable `benchmarkRelease` build. Partial compilation required successful installation of the packaged profile.

| Startup mode | Compilation | Initial display (ms) | Full display (ms) |
| --- | --- | ---: | ---: |
| Cold | None | 258.21 | 258.21 |
| Cold | Partial (Require) | 205.83 | 205.83 |
| Warm | None | 46.89 | 49.66 |
| Warm | Partial (Require) | 37.18 | 43.24 |

### Agenda scrolling macrobenchmark

Five down/up fling pairs on `benchmarkRelease` with partial compilation. AndroidX calculated these percentiles across 3,092 sampled frames. The median iteration recorded 614 frames. Positive overrun means the frame missed its deadline.

| Frame metric (ms) | P50 | P90 | P99 |
| --- | ---: | ---: | ---: |
| CPU duration (`frameDurationCpuMs`) | 21.35 | 30.66 | 42.64 |
| Deadline overrun (`frameOverrunMs`) | 5.72 | 19.27 | 32.13 |

### Direct cold launches

Each APK was installed with `adb -s emulator-5554 install -r`. With the same English guest state, each launch used `adb -s emulator-5554 shell am start -S -W -n com.nexus.expo/.MainActivity`. All 20 launches returned `LaunchState: COLD` and `Status: ok`. The ActivityTaskManager `Fully drawn` duration matched `TotalTime` on each run. These APK installs used ordinary device compilation settings.

| APK build | Ten TotalTime readings (ms), in run order | Median TotalTime (ms) | Median fully drawn (ms) |
| --- | --- | ---: | ---: |
| `debug` | 942, 924, 916, 909, 953, 923, 948, 901, 907, 880 | 919.5 | 919.5 |
| `release` | 212, 234, 199, 209, 194, 204, 203, 220, 193, 217 | 206.5 | 206.5 |

The first debug launch logged `Fully drawn com.nexus.expo/.MainActivity: +942ms`. The first release launch logged `Fully drawn com.nexus.expo/.MainActivity: +212ms`.

### Release smoke test

Passed on a fresh Vietnamese guest launch of the minified release APK. The guest opened Explore, Agenda, the “When a Wheel Starts Digging” session, Exhibitors, You, the QR entry pass and the map’s 3D model. The model rendered and the crash buffer, cleared immediately before launch, was empty after the walkthrough. Existing R8 keep rules were sufficient. All eight PNGs are 432 × 960, 40% of the device’s native dimensions.

[Guest sign-in](../perf/release-smoke/01-guest-sign-in.png) · [Explore](../perf/release-smoke/02-explore.png) · [Agenda](../perf/release-smoke/03-agenda.png) · [Session detail](../perf/release-smoke/04-session.png) · [Exhibitors](../perf/release-smoke/05-exhibitors.png) · [You](../perf/release-smoke/06-you.png) · [Entry pass](../perf/release-smoke/07-pass.png) · [3D model](../perf/release-smoke/08-3d.png)

The generator reported `BUILD SUCCESSFUL in 10m 16s`. The macrobenchmark run reported `BUILD SUCCESSFUL in 4m 35s` with five tests passed, zero failures, zero errors and zero skipped. Release and debug assembly reported `BUILD SUCCESSFUL in 1m 23s`. [Raw benchmark JSON](../../baselineprofile/build/outputs/connected_android_test_additional_output/benchmarkRelease/connected/nexus36%28AVD%29%20-%2016/com.nexus.expo.benchmark-benchmarkData.json) · [Build and benchmark commands](../perf/BENCHMARKS.md)
