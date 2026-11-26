# Android startup

Guest and signed-out launches now select a destination using local preferences, the saved session and Room. A signed-in visitor can open cached data offline. The session reader uses the SDK’s existing project-specific storage key, so existing installations can restore their account.

Hilt supplies a lazy client holder to auth, PostgREST and realtime. First use constructs OkHttp and the Supabase plugins on `Dispatchers.IO`. Concurrent requests share one client. Foreground subscriptions wait for a signed-in visitor, a matching Room account and validated connectivity. Guest visits use the bundled venue data for availability.

Startup waits in `Loading` until the app reads the settings and reconciles the visitor. A DataStore or Room exception releases the platform splash and displays `Error` with a localized Retry button. Retry rereads local state and can enter `Onboarding`, `Auth` or `Main`. AndroidX Compose reports the first drawn navigable destination through the activity’s fully-drawn reporter.

## Files

| Area | Files changed |
| --- | --- |
| `core/data/src/main/kotlin/com/nexus/expo/data/` | `AccountRepository.kt`, `DataModule.kt`, `LiveVenue.kt`, `RemoteStore.kt`, new `SupabaseClientHolder.kt`, `VenueAndSettings.kt` |
| `core/data/src/test/kotlin/com/nexus/expo/data/` | New `AccountStartupTest.kt`, updated `RemoteStoreTest.kt` |
| `app/src/main/java/com/nexus/expo/` | `MainActivity.kt`, `navigation/AppViewModel.kt`, new `navigation/StartupScreen.kt` |
| `app/src/main/res/` | Startup blocks in `values/strings.xml` and `values-vi/strings.xml` |
| `app/src/test/java/com/nexus/expo/navigation/` | New `AppViewModelTest.kt` |

## Verification

```sh
nix develop --command ./gradlew :core:data:testDebugUnitTest :app:testDebugUnitTest
python3 -I app/src/test/verify_vi.py
```

- `:core:data:testDebugUnitTest` — 41 passed, 0 failures, 0 errors, 0 skipped. Includes the existing 34 and seven new tests.
- `:app:testDebugUnitTest` — 24 passed, 0 failures, 0 errors, 0 skipped. The new navigation test covers the splash, Error, Retry and each successful destination.
- Combined Gradle run — `BUILD SUCCESSFUL in 12s`.
- `291 Vietnamese strings verified. All keys and placeholders match.`

## Cold-start measurement

From the dev shell, use the same device, build variant, onboarding state and visitor on both revisions. Start with the app installed and the device unlocked. Repeat the process-cold launch several times per build and compare median values.

```sh
nix develop --command adb shell am start -S -W -n com.nexus.expo/.MainActivity
nix develop --command adb logcat -d -s ActivityTaskManager:I ActivityManager:I | rg 'Fully drawn com\.nexus\.expo/' | tail -1
```

The `TotalTime` line from `am start -W` measures initial display. The matching `Fully drawn` Logcat entry measures time to the first navigable destination on the instrumented build. Pair log entries with the launch timestamp when comparing runs. No before/after device timings were collected.
