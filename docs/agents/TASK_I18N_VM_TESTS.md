# Task: Vietnamese localisation + ViewModel unit tests

You own: `app/src/main/res/values-vi/**`, `app/src/test/**`, and you may add test-only dependencies to
`app/build.gradle.kts` (`testImplementation(...)` lines only) and `gradle/libs.versions.toml` (new entries only).

## 1. Vietnamese translation
Translate **every** string in `app/src/main/res/values/strings.xml` into natural, concise Vietnamese UI copy
(the tone of a polished Vietnamese consumer app — e.g. "Thêm vào lịch trình", "Còn chỗ", "Đang diễn ra",
"Sắp đầy", "Hết chỗ", "Tạm đóng", "Đặt phòng", "Danh sách chờ"). Keep every placeholder (`%1$d`, `%1$s`…) and
escape apostrophes/ampersands correctly. Keep proper nouns (NEXUS EXPO, Nexus Ring, The Core, district names such as
"Game Arena") in English. Keep strings short enough for chips/buttons (≤ the English length + 30 %).
Output `app/src/main/res/values-vi/strings.xml`. `generateLocaleConfig` is already enabled
(`app/src/main/res/resources.properties` sets `unqualifiedResLocale=en-US`), so per-app language picking will list vi.
Verify with `nix develop --command ./gradlew :app:processDebugResources` and a script that checks both files have the
same key set and matching placeholders.

## 2. JVM unit tests for app state holders (`./gradlew :app:testDebugUnitTest`)
Read `app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt`, `MapState.kt`, `core/ExpoClock.kt`,
`feature/agenda/AgendaViewModel.kt`. Write tests with simple in-memory fakes of the repository interfaces in
`core/model/.../repository/Repositories.kt` and the real venue JSON (`app/src/main/assets/venue/nexus_expo_2026.json`,
loaded from the file system in the test) plus `KotlinRouteEngine` from `:core:routing`. Use
`kotlinx-coroutines-test` (`Dispatchers.setMain`, `runTest`) and Turbine if helpful. Cover the exam requirements:
* tap selects; tapping the same object deselects; tapping empty space deselects; selecting another object only
  changes the selection (no other object's state changes),
* long-press toggles plan membership (multi-selection) and `planOrder` facts follow plan order,
* removing a plan item from the sheet (`removePlanItem`) clears that object's `planOrder` immediately,
* filter: zone/kind/status/query combinations (AND across groups, OR within), result ranking (exact code first),
  `matches=false` for the rest, `clearFilter` restores everything; the current selection is preserved when it
  does not match (and its facts report `matches=false`),
* `resetView` emits `MapEvent.ResetView` and changes neither filter, selection nor plan,
* saved state survives a new ViewModel built from the same `SavedStateHandle` (rotation),
* statuses vs. the expo clock (booths CLOSED after 19:00, stage LIVE during a session, meeting room FULL during a busy slot),
* AgendaViewModel: day switch, "my agenda" filter.
Note `MapViewModel.state` uses `stateIn(WhileSubscribed)` — collect it in the test (backgroundScope) before asserting.
If something in main code makes a requirement untestable or is wrong, describe it precisely in your report
(with the failing test) instead of editing main code.
