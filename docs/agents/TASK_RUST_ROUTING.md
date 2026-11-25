# Task: Rust routing core + `:core:routing` Android module

You own: `rust/**`, `core/routing/**`, `scripts/build-rust.sh`.

## Goal
A production-quality path-finding + itinerary engine written in Rust, exposed to Kotlin through
**UniFFI** (proc-macro based, latest stable uniffi crate) and loaded on Android through JNA.
The Kotlin side implements the contract `com.nexus.expo.model.routing.RouteEngine`
(read `core/model/src/main/kotlin/com/nexus/expo/model/routing/Routing.kt` and
`core/model/src/main/kotlin/com/nexus/expo/model/venue/Venue.kt` → `NavGraphData`, `NavNode`, `NavEdge`).

## Rust crate `rust/nexus-core` (cdylib + lib, crate name `nexus_core`)
* `NavGraph` built from nodes (`id: u32, x: f32, y: f32, level: u8, kind`) and undirected edges
  (`a, b, step_free: bool`). Edge cost = euclidean length in metres; edges whose endpoints are on different
  levels are vertical connectors with fixed cost (ELEVATOR 25 m-equivalent, ESCALATOR 15, STAIRS 20).
  `step_free=false` edges (stairs/escalators) are skipped when `RouteOptions.step_free` is set.
* `nearest_node(x, y, level)` — use a uniform grid spatial index (not a linear scan).
* `shortest_path(from, to, options)` — A* with euclidean heuristic (admissible; vertical cost lower bound 0).
  Returns node ids, points (x, y, level) and total length. `None` if unreachable.
* `plan_tour(request)` — order the stops to minimise walking while respecting time anchors:
  - Stops with `fixed_start_min` are sessions: they must be visited in chronological order at their times.
  - Flexible stops (booths) are inserted into the gaps between anchors using cheapest insertion
    (the extra walking + dwell must fit before the next anchor's start; if not it goes after the last anchor),
    then improved with 2-opt **within** each flexible segment. If `optimize_order=false`, keep the given order.
  - Pairwise distances come from a cached all-pairs shortest path among the stop nodes
    (run Dijkstra once per stop; cache keyed by node id).
  - Output: ordered stop ids, legs (with full paths), estimated arrival minute per stop,
    total length, total walking minutes (`length / walk_speed`), and issues
    (`LATE_ARRIVAL` with minutes late when the plan reaches a session after it started, `UNREACHABLE`).
* `detect_conflicts(items, walk_speed, min_transfer_min)` — sort by start; `OVERLAP` when two items overlap
  (minutes = overlap length); `TIGHT_TRANSFER` when the gap between consecutive items is smaller than
  max(min_transfer_min, walking time between their nodes) (minutes = shortfall). Items without node ids
  only use `min_transfer_min`.
* Thread-safe: the UniFFI object `RouteCore` holds the graph behind `Arc`/`RwLock` and can be called from any thread.
* Thorough `cargo test` unit tests (grid graph, multi-level graph, step-free avoidance, unreachable,
  time windows, late arrival, 2-opt improvement, conflicts). Also run `cargo clippy -- -D warnings` clean.
* Keep dependencies minimal (uniffi, thiserror if needed). Edition 2021, `[profile.release]` with lto + opt-level 3 + strip.

## Build script `scripts/build-rust.sh`
Builds release `.so` for `arm64-v8a` and `x86_64` with `cargo ndk` (NDK path is `$ANDROID_NDK_HOME`, API 26)
into `core/routing/src/main/jniLibs/<abi>/libnexus_core.so`, then generates the Kotlin bindings with
`uniffi-bindgen` (use the in-crate bindgen binary pattern: `rust/nexus-core/src/bin/uniffi-bindgen.rs`, library mode)
into `core/routing/src/main/java/` (package `uniffi.nexus_core`). Rust toolchain: `rustup` is available in the dev
shell — run `rustup toolchain install stable --profile minimal` and
`rustup target add aarch64-linux-android x86_64-linux-android` (and the host target) as needed.
Commit-ready outputs: the generated `.so` files and the generated Kotlin file ARE checked in (so graders can build
without Rust); `rust/**/target` is git-ignored.

## Kotlin module `:core:routing` (package `com.nexus.expo.routing`)
`core/routing/build.gradle.kts` already exists (android library, JNA aar). Implement:
* `RustRouteEngine : RouteEngine` — maps domain types ⇄ UniFFI records, holds a `RouteCore`.
* `KotlinRouteEngine : RouteEngine` — pure-Kotlin fallback with the same semantics (A*, cheapest insertion
  + 2-opt, conflicts). Must not depend on Android APIs.
* `RouteEngineFactory.create(): RouteEngine` — try native (`System.loadLibrary` via JNA load), fall back to Kotlin
  and log the reason with `android.util.Log` (guard so JVM unit tests do not crash).
* JVM unit tests for `KotlinRouteEngine` (same scenarios as the Rust tests) — `./gradlew :core:routing:testDebugUnitTest`.
* consumer ProGuard rules for JNA/UniFFI in `core/routing/consumer-rules.pro`.

## Done when
* `cargo test` and `cargo clippy` pass, `scripts/build-rust.sh` produces both ABIs + bindings,
* `nix develop --command ./gradlew :core:routing:assembleDebug :core:routing:testDebugUnitTest` passes.
