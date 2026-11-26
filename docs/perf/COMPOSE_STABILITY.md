# Compose stability

Measurements use the debug app at base commit `64d2fcf` and the design-system Kotlin sources copied from the main checkout before recording goldens. The settings below apply to both modules. Reports and metrics are opt-in with `-PcomposeReports=true`. The stability contract applies in every build.

| Compiler output | Before | After |
| --- | ---: | ---: |
| App named restartable functions in composables CSV | 53 | 53 |
| Of those, skippable | 53 | 53 |
| Design-system named restartable functions | 25 | 25 |
| Of those, skippable | 25 | 25 |
| App known-stable arguments | 5,876 | 5,887 |
| App known-unstable arguments | 80 | 70 |
| App unknown arguments | 80 | 79 |
| App inferred-unstable classes | 24 | 17 |

Every named restartable function in both CSVs is skippable before and after. The compiler enables strong skipping. The app module JSON counts 309 restartable and 124 skippable composables overall, and the design system reports 65 and 33. These aggregate counts include compiler-generated code. Subtracting them does not identify additional named UI functions.

## Changes at call sites

- `SessionCard` and `SessionRow` change their `Session` parameter from unstable to stable. The same change appears for `VenueObject` in the map detail sheet, `Venue` in the map legend and `Exhibitor` in the logo component. Compose can compare equal value snapshots structurally and skip a call even when a new instance carries the same value.
- The class report changes `MapUiState`, `AgendaUiState`, `DirectoryState`, `ProfileState`, `ObjectFacts` and `PlanEntry` from unstable to stable. `Venue` and `TourPlan` are explicitly stable. The report still labels ordinary collection properties as runtime-dependent, including agenda groups, map facts, seats and bookings. `SessionDetailState` changes from unstable to runtime-dependent on its `List<Session>` of clashes.
- `ProjectedScene` in `VenueCanvas` stays unstable. It owns arrays and a mutable spatial index. View models with mutable state, the navigation controller and the `Any` start destination also appear as unstable parameters. Strong skipping compares unstable parameters by identity. The design system has no domain-model parameters and its named function classifications stayed the same.

## Contract and reproduction

The venue is decoded once and published as a read-only snapshot. Its lazy indices only derive values from that snapshot. The venue, routing and user data classes use `val` fields. Routing completes list and map construction before returning a path or plan. Changes to profiles, settings and UI selections publish replacements. The configuration covers those values and immutable collection interfaces. It excludes repositories, the stateful route engine and mutable collection builders. A future producer that mutates a published list in place would violate this contract.

From the worktree, regenerate complete debug outputs with

```sh
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 \
  -PcomposeReports=true -Pkotlin.incremental=false --no-build-cache \
  :core:designsystem:compileDebugKotlin --rerun :app:compileDebugKotlin --rerun
```

Read each module's `build/compose/reports/*-classes.txt`, `*-composables.csv` and `build/compose/metrics/debug/*-module.json`. The comparison used the same screen and component sources with and without the configuration file. The after build also contains the debug frame reporter.
