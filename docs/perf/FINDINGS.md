# Release and performance audit

Host measurements use the bundled `nexus_expo_2026.json` from worktree base `64d2fcf`, SHA-256 `bfa248d2e7292108c97ccbc5d9c58c1cdb9a00dca441689d73691b61d1c63ddb`. The graph contains 313 nodes and 406 undirected edges. The JVM benchmarks exclude JSON parsing. Machine load varies because the emulator and other builds share this host.

## Release inspection

Compared the compiled pre-R8 class names with exact class entries in `seeds.txt`, `mapping.txt` and `usage.txt` under `app/build/outputs/mapping/release/`.

| Checked group | Present in seeds and mapping | Removed classes |
| --- | ---: | ---: |
| Generated venue/model serializers | 17 / 17 | 0 |
| Generated data-row serializers, CountRow and RangeRow | 2 / 2 | 0 |
| Interfaces extending JNA Callback in the generated UniFFI Kotlin source | 16 / 16 | 0 |

All eight serializable venue enums also have a mapped class and a seeded companion `serializer()` method. Examples of retained native entry points include `UniffiRustFutureContinuationCallback`, `UniffiCallbackInterfaceFree` and the Filament Engine JNI methods. The routing AAR carries the JNA, JNA implementation, UniFFI and field annotation rules. The app preserves the original Supabase keep and the generated serializer/companion rules. The merged R8 configuration includes Room's generated database rule, Hilt worker rules and Filament JNI rules. The release mapping contains `NexusDatabase_Impl`, the OkHttp Ktor engine and inlined ZXing QR encoding. This inspection covers shrinking. Device startup, native invocation and online auth are separate runtime checks.

## Startup and background work

- `app/src/main/java/com/nexus/expo/core/LogoStore.kt` previously estimated every bitmap at two bytes per pixel and could start duplicate I/O on concurrent cache misses. The restored implementation charges `allocationByteCount` against a 6 MiB cache, normalizes requests to power-of-two sample sizes and shares a process-scoped decode per exhibitor/sample. Two workers decode at most two bitmaps at a time. A 48 px request against a 192 px asset now uses sample 4, previously sample 2.
- `ExpoClock.kt` previously woke every 30 seconds after attachment, including in preview mode. A preview clock now has no timer. A live clock wakes at the next venue minute, and scrubbing cancels it. The process singleton owns the scope.
- `MainActivity.kt` resolves the startup flow once. The splash callback reads its current value on each pre-draw. `NexusApplication.kt` already provides WorkManager configuration on demand and the manifest removes the default initializer. The app Hilt module only constructs its config value.
- Debug activities use `JankReporter.kt` to log slow frames under `NexusJank`, with frame duration and the active startup destination (Loading, Onboarding, Auth, Main). Tracking runs only while resumed. The release usage report lists the reporter as removed. Individual tabs share the Main tag.
- The route factory previously opened JNA during Hilt provision and indexed the venue inside the caller's `load`. It now schedules both operations on a background worker and reuses the submitted immutable graph by identity. Worker queries wait for their captured snapshot if necessary. A premature query on the Android main thread fails immediately. Production tour and conflict queries run on `Dispatchers.Default`. A failed reload preserves the last valid venue and can be retried. Worker loads propagate validation errors synchronously. Main-thread loads report asynchronous failures to Logcat.

## Routing measurements

The baseline and candidate ran interleaved in the same test JVM, alternating which went first. Each engine loaded the same graph once. After 20 warm-up rounds the table gives the median of 41 samples. One sample contains 128 single routes, eight tours, or one seeded 200-route batch. Times below are per route, tour or batch respectively.

| Workload | Original | Final | Reduction |
| --- | ---: | ---: | ---: |
| First-to-last venue node | 9.706 µs | 7.468 µs | 23% |
| Optimized ten-stop tour | 385.668 µs | 204.808 µs | 47% |
| 200 random routes, alternating step-free | 2.175 ms | 0.936 ms | 57% |

The former priority queue allocated an entry per successful relaxation and used a generic comparator. Its replacement stores node indices, positions and priorities in primitive arrays, decreases priorities in place and reuses one idle heap per graph. Concurrent searches use separate heaps. Adjacency and the admissible heuristic scale were already computed once per graph. TourPlanner benefits through its per-source shortest-path trees.

Full route paths, points, distances, stop order, legs, arrivals and issues matched the original engine. The pinned combined SHA-256 is `a51020681f8365c9f2bb845f80f84524d9e0c7aa3b00207d3e1bd25809b6abc2`. The checked-in suite also exercises both route modes against an independent Floyd–Warshall oracle and compares concurrent searches with serial results. If the asset changes, the oracle still runs.

## Map engine measurements

Median nanoseconds per operation, five warm-up batches and eleven measured batches per level. Projection uses a 50° tilt and 20° rotation. Hit testing cycles through projected object anchors with a scene-space slop of 1.5. Each construction creates a new object while reusing its inputs.

| Operation | L1 | L2 |
| --- | ---: | ---: |
| SceneModel construction | 422,871 ns | 91,046 ns |
| ProjectedScene construction including spatial index | 477,640 ns | 214,180 ns |
| HitTester query on existing scene | 2,444 ns | 3,163 ns |

## Findings for other owners

Paths and lines refer to the measured worktree. Recheck them against the ongoing UI and map rewrites.

| Location | Finding and suggested change |
| --- | --- |
| `core/data/src/main/kotlin/com/nexus/expo/data/DataModule.kt:53` and `AccountRepository.kt:33` | The startup ViewModel takes auth, whose constructor graph creates the Supabase client and installs OkHttp, Auth, PostgREST and Realtime. Inject a provider for the client throughout the auth dependency chain, resolve it in the repository's worker scope, and measure the cold-start trace. |
| `app/src/main/java/com/nexus/expo/navigation/AppViewModel.kt:28` and `core/data/src/main/kotlin/com/nexus/expo/data/AccountRepository.kt:54` | The splash waits on the local identity transition. An exception reading preferences or opening Room can terminate the collector with the start destination still Loading. Surface a retryable startup state for local initialization failures after preserving account isolation. |
| `app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt:84` | The factory now schedules the graph safely. Keep synchronous route reads on the worker flows at lines 124 and 128. A suspend preparation API would let the ViewModel await and report graph-load errors before exposing a routable venue. |
| `app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt:164` | Tilt and selection lift can reconstruct the entire projected scene on successive animation frames. The render object key also changes for route/color-only updates. Separate geometry keys from paint keys and measure the selection and tilt transitions on device. |
| `core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SceneModel.kt:23` | Footprint and decor construction creates temporary lists of boxed coordinate pairs before flattening. Write point coordinates directly to the destination FloatArray. Re-run the two-level construction benchmark. |
| `app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt:187` and `app/src/main/java/com/nexus/expo/ui/ExhibitorLogo.kt:45` | The map loads every logo on a level even when detail icons are hidden. Load visible detail icons first. The directory requests full 192 px images for every tile. Pass its pixel size from density and key the request by that size. |

## Files in the handoff

| Area | Changed or added files |
| --- | --- |
| Build and release | Root `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/compose-stability.conf`, `core/routing/consumer-rules.pro` |
| App startup and images | `MainActivity.kt`, `core/ExpoClock.kt`, `core/LogoStore.kt`, `core/JankReporter.kt` under the app package |
| Routing | `RouteEngineFactory.kt`, `RoutingGraph.kt`, `KotlinRouteEngineTest.kt`, `VenueRoutingTest.kt` |
| Host measurement | `core/map-engine/build.gradle.kts`, `docs/perf/map/VenueMapProfileTest.kt` |
| Device measurement | `baselineprofile/build.gradle.kts`, its `src/main/AndroidManifest.xml`, `ExpoJourney.kt`, `BaselineProfileGenerator.kt`, `StartupBenchmark.kt`, `ScrollBenchmark.kt` |
| Screenshots | `core/designsystem/build.gradle.kts`, `ComponentScreenshotTest.kt` and six PNGs under `core/designsystem/src/test/screenshots/` (controls, lists and status in each theme) |
| Design-system snapshot | Copied `component/{Buttons,Chips,Misc}.kt` and `theme/{Color,Motion,Theme,Type}.kt` verbatim from the main checkout before writing the tests. Main subsequently added `theme/Glass.kt`. The goldens cover the component snapshot taken at the start of the task. |
| Reports | `docs/perf/FINDINGS.md`, `docs/perf/COMPOSE_STABILITY.md`, `docs/perf/BENCHMARKS.md` |

No Rust binary rebuild or device execution was needed for the host checks. The lead owns generation of the app-specific baseline profile, device benchmarks and the minified smoke test.
