# Merge-ready reports, map visual upgrade v3

The three Codex agents sent these notes to the coordinator (Claude Code) through Orca mail on 29 November 2026, after
their restarted sessions finished. The coordinator merged the branches into `feat/map-visual-v3` (merges `601b85a`,
`1408b9a`, `b86bb70`), re-ran the checks and then measured the result on an emulator and a phone. Briefs:
[shared](TASK_MAP_V3.md) · [Codex A](TASK_MAP_V3_FLOORS.md) · [Codex B](TASK_MAP_V3_LANDMARKS.md) ·
[Codex C](TASK_MAP_V3_ARCHITECTURE.md).

## Codex B · landmark picture markers (`feat/map-v3-landmarks`, a45a0d2)

Commits: `8fc0d21` adds picture markers, background decoding, tap targets and fixed-camera previews. `8505f13` adds the
Blender renderer, reviewed WebPs, index and Vietnamese regeneration command. `7d15783` keeps The Core and Prism Dome
visible around district labels, keeps name chips legible at screen edges and softens marker shadows. `a45a0d2` merges
`feat/map-visual-v3` cleanly.

Files: `README.md`, `tools/venue3d/render_landmarks.py`, `app/src/main/assets/landmarks/` (28 WebPs at 256 × 256 and
`index.json`), `core/LandmarkStore.kt`, `feature/map/MapLevelFrame.kt`, `render/LandmarkMarkers.kt`, `render/MapDrawing.kt`,
`render/VenueCanvas.kt`, `MapPreviewTest.kt`.

Checks reported: post-merge `MapPreviewTest`, `:core:map-engine:test`, `:app:testDebugUnitTest`, both
`verifyRoborazziDebug` tasks and `:app:assembleDebug` passed. The APK contains the reviewed images and index, covering
all 39 landmark IDs in 127,448 bytes. Picture markers claim their screen rectangles after the selection, itinerary pins
and overview district names, before stand labels; at crowded zooms lower-priority markers can be omitted.

## Codex C · signature architecture (`feat/map-v3-architecture`, c0e4554)

Commits: `18cea17` adds smooth ribbed domes, arena bowls, stepped podiums, saw-tooth galleries and a banded cylinder,
plus the renderer materials and tests. `7e4d1b5` sizes a bowl's rake to its footprint so the narrow Robot Arena keeps
its raised stage outline visible. `bc060d9` merges the coordinator's fitted roof decals. `c0e4554` places the gallery's
broad branding panel in front of its two short roof bays, so its status outline follows a visible edge.

Files: `core/map-engine` (`ProjectedScene`, `BuildingFaces`, `GalleryRoof`, `BuildingFacesTest`),
`render/ArchitectureMaterials.kt`, `render/MapPalette.kt`, `render/MapDrawing.kt`, `render/VenueCanvas.kt`,
`MapPreviewTest.kt`.

Checks reported: 20 preview shots, 21 map-engine tests, app unit tests, both Roborazzi verifications and
`assembleDebug` passed. Open point raised: a stand's code pill overlapped the small logo on a dome lantern (S31); the
coordinator fixed it in `cad5a3f`. Earlier, Codex C asked the coordinator to fit roof decals to the actual roof polygon
of gallery, podium and dome shapes; that became `442017b`.

## Codex A · district floors and lighting (`feat/map-v3-floors`, 07b23be)

Commits: `3263b3d` (nine district finishes and building lighting), `f8e4fc8` (shared tile cache, continuous Ring
lighting and annular floor borders), `07b23be` (wall shading under pitched roofs), merges `280f762` and `f1dd4a8`.

Files: new `render/ZoneFloors.kt` and `render/MapLighting.kt`, modified `render/MapDrawing.kt`, `render/VenueCanvas.kt`,
`MapLevelFrame.kt`, `MapPreviewTest.kt`.

Checks reported: 27 `MapPreviewTest` shots, `:core:map-engine:test`, `:app:testDebugUnitTest`, both Roborazzi
verifications and `:app:assembleDebug` passed. Visual checks used Robolectric; frame timing on a physical GPU was not
measured.

## What the coordinator found after merging

Measured on a phone (vivo V2338A, Android 16, 120 Hz, release build) while panning at detail zoom, the merged map took
46 to 53 ms per frame against 23 ms before v3; on the emulator (debug) about 125 ms against 40 to 50 ms. No single
feature dominated: switching each one off in turn saved 1 to 6 ms. The soft shadows of Codex A (six stroked passes per
frame) were the largest single cost on the emulator. The coordinator recorded the base layer once in scene space,
rasterised the shadows off the main thread and pans the base as a texture (`dbb53a2`, `d9863a4`). Afterwards the phone
measured 11 ms per frame and 1.9 % janky frames while panning, and 9 ms median, 18 ms p90 while selecting a stand.
