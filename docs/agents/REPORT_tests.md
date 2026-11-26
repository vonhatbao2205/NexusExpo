# Redesigned screen tests

Recorded ten design-system goldens and ten app goldens. The app tests render the public screen entry points using real ViewModels with fixture repositories. Agenda and Session detail show day one at 09:45. Profile shows a guest pass and a registered session. Exhibitors shows the directory with bundled logos and a favourite booth.

## Files

- Added `app/src/test/java/com/nexus/expo/testing/ScreenScreenshotTest.kt`, `docs/perf/SCREENSHOTS.md` and this report at `docs/agents/REPORT_tests.md`.
- Updated `core/designsystem/src/test/kotlin/com/nexus/expo/designsystem/ComponentScreenshotTest.kt` to capture populated and focused search fields, a mid-animation success burst and the solid glass fallback.
- Updated `app/src/test/java/com/nexus/expo/feature/agenda/AgendaViewModelTest.kt` to cover unfiltered day counts, deduplicated per-day personal counts, today, active filter counts and clearing track/format filters while preserving day, mine and query.
- Updated `app/build.gradle.kts` with the Roborazzi plugin, test dependencies, Android unit-test resources and golden output directory.

## Goldens

Each table cell is a filename relative to the directory immediately above its table.

`core/designsystem/src/test/screenshots/`

| Light | Dark |
| --- | --- |
| controls-light.png | controls-dark.png |
| lists-light.png | lists-dark.png |
| status-light.png | status-dark.png |
| search-light.png | search-dark.png |
| celebration-light.png | celebration-dark.png |

`app/src/test/screenshots/`

| Light | Dark |
| --- | --- |
| agenda-en-light.png | agenda-en-dark.png |
| agenda-vi-light.png | agenda-vi-dark.png |
| exhibitors-en-light.png | exhibitors-en-dark.png |
| profile-en-light.png | profile-en-dark.png |
| session-detail-en-light.png | session-detail-en-dark.png |

## Verification

```sh
nix develop --command ./gradlew :core:designsystem:verifyRoborazziDebug :app:verifyRoborazziDebug :app:testDebugUnitTest
```

All 34 tests passed when verifying against the last compiled app classes. This included 10 design-system and 10 app screenshots, 3 Agenda ViewModel tests, 10 map ViewModel tests and 1 startup ViewModel test. JUnit reported zero failures, errors or skips. The directory baselines include the app's 96 px logo decodes.

The following diagnostic run used the production app jars that were already built. Gradle recompiled the new test code.

```sh
nix develop --command ./gradlew :core:designsystem:verifyRoborazziDebug :app:verifyRoborazziDebug :app:testDebugUnitTest \
  -x :app:bundleDebugClassesToCompileJar -x :app:bundleDebugClassesToRuntimeJar \
  -x :app:compressDebugJavaRes -x :app:transformDebugClassesWithAsm --no-build-cache
```

```text
BUILD SUCCESSFUL in 13s
122 actionable tasks: 6 executed, 116 up-to-date
```

The full source build currently fails in `:app:compileDebugKotlin` on unresolved `Schedule` and `Tune` icons in `MapChrome.kt` (lines 135 and 141). The map owner can resolve these by importing `androidx.compose.material.icons.rounded.Schedule` and `androidx.compose.material.icons.rounded.Tune`.

```text
BUILD FAILED in 4s
118 actionable tasks: 2 executed, 116 up-to-date
```

## Coverage limits and production follow-up

Coverage exercises isolated screens in Robolectric API 35. The map, navigation transitions and hardware backdrop blur are outside these captures. The public screen entry points suffice for all four tests. The English Profile golden shows “Favourites” truncated at 411 dp. Reducing horizontal padding in that stat tile would give the label more room.
