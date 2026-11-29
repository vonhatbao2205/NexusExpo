# NEXUS EXPO map, visual upgrade v3 ("every place says what it is before you tap")

You are one of three Codex agents working in parallel with a Claude coordinator on the Android app NEXUS EXPO
(Kotlin, Jetpack Compose, native Android; not Expo/React Native despite the name). Read README.md and
docs/ARCHITECTURE.md first for the architecture. The venue map is drawn with Compose Canvas:

- `core/map-engine` (pure JVM): `SceneModel` (world geometry per level), `ProjectedScene` (2.5D projection, extruded
  faces with `FaceRole` TOP/SIDE/CAP/SHADOW, painter's order, anchors), `Lod` (OVERVIEW < 1.7 dp/m, DISTRICT 1.7-4.2,
  DETAIL > 4.2).
- `app/src/main/java/com/nexus/expo/feature/map/render/`: `MapRenderModel` (per-object colours/status, precomputed),
  `MapDrawing.kt` (`drawBase` = scenery + extruded objects in scene space under the camera transform; `drawLabels` =
  screen-space labels, logos, service badges, pins with `LabelRects` collision; `drawFx`), `MapPalette` (day/night,
  `blend(night)`), `MapLabels` (pre-measured text), `VenueCanvas` (layers, gestures), `ScenePaths`/`PathPool`.
- `feature/map/MapLevelFrame.kt` builds the `LevelFrame` (scene, paths, render, labels, logos, route marks).
- Data: `app/src/main/assets/venue/nexus_expo_2026.json` (278 objects on 2 levels: 201 booths, 15 pavilions,
  6 stages, 6 halls, 12 meeting rooms, 38 services; 9 zones with colours; 216 exhibitors with brandColor, monogram,
  category, tags, products). Exhibitor logos: `app/src/main/assets/logos/<exhibitorId>.webp` (192 px illustrated marks).

## The problem we are solving

The user finds the map monotonous: stands are identical pastel boxes in their district colour, landmarks are just
bigger boxes, and a visitor has to tap to learn what anything is. Goal: places are truly different from each other,
the map carries imagery, and it looks professional and grand. References (Mobbin, iOS): Polarsteps and Luma use photo
thumbnails as map markers for landmarks/events; Apple Maps/Viator/Mindtrip use colour-coded category glyphs with
labels; Walmart's store map prints department names into the blocks.

The work is split four ways:
1. Coordinator (Claude): branded stands. Exhibitor logo printed on each stand's roof (perspective-mapped decal), brand
   colour on the roof and a front fascia band, booth label redesign (code, name, category line), dark theme. Owns the
   booth branch of `drawLabels`, `MapRenderModel` colours, new `render/BoothDressing.kt`, and integration of all branches.
2. Codex A: district floors and lighting (`render/ZoneFloors.kt`).
3. Codex B: landmark picture markers (Blender-rendered thumbnails + `render/LandmarkMarkers.kt`).
4. Codex C: signature architecture (shape-specific geometry in `ProjectedScene` for DOME/ARENA/PODIUM/GALLERY/CYLINDER).

Stay inside your file ownership (see your task). If you must touch a shared file (`MapDrawing.kt`, `MapPalette.kt`,
`LevelFrame`), keep the edit small and local (a call into your own file), so the coordinator can merge four branches.

## Rules

- Work only in your Orca worktree and branch (based on `feat/map-visual-v3`). Commit there with conventional commit
  messages (`feat(map): ...`). Do not push, do not merge, do not touch other branches.
- Visual check without a device: `MapPreviewTest` renders the real map screen at fixed cameras (overview, district,
  detail; day, night 19:10, dark theme; level 1 and 2; flat plan; a selected stand):
  `nix develop --command ./gradlew --max-workers=2 :app:testDebugUnitTest --tests 'com.nexus.expo.feature.map.MapPreviewTest' -PmapPreview`
  then look at `app/build/map-previews/*.png`. Add shots to that test if you need other cameras. Look at your
  images critically and iterate until they look like a professional product, not a prototype.
- Before you finish, these must pass: `nix develop --command ./gradlew --max-workers=2 :core:map-engine:test
  :app:testDebugUnitTest :app:verifyRoborazziDebug :core:designsystem:verifyRoborazziDebug :app:assembleDebug`
  (the map is not in the Roborazzi baselines; if a baseline you did not mean to change breaks, fix your change).
- Resources are tight: the machine has 15 GB RAM shared by four agents. Always pass `--max-workers=2`, run only the
  tasks you need, and never start an emulator or use adb (a physical phone is connected; never install on it).
- Performance matters: the base layer is re-recorded every frame while panning. No allocation inside draw loops;
  precompute geometry, colours, matrices, bitmaps and shaders when the level/projection/state changes (the
  `MapRenderModel`/`LevelFrame` pattern). Keep text legible over anything you add.
- Night (`night` 0..1, from 18:30) and the dark app theme must both look right; check the night previews.
- Code style: match the codebase. KDoc and comments in English explain why, briefly. User-facing docs are in
  Vietnamese in README.md; update it only where your change alters documented behaviour or a regeneration command.
- When done, send the coordinator a merge-ready note (write the body to a file first, no heredocs):
  `orca orchestration send --to term_18aa1765-afcc-405e-bbd2-58564e4c2395 --type merge_ready --subject "<task>" --body-file <file> --json`
  with: branch name, commits, files touched, which preview PNGs show the change, and anything risky or unfinished.
  If you are blocked on a decision only the coordinator can make, send `--type question` the same way and keep
  working on what you can.

## Coordinator messages sent during the work

### 1. Base branch updated (014396d)

Coordinator update: commit 014396d on feat/map-visual-v3 ("brand every exhibitor stand").

What changed in shared code:
- New `render/BoothDressing.kt`; `LevelFrame` gained a last constructor parameter `dressing: BoothDressing` (built in `MapLevelFrame.kt` from the scene with its own `PathPool`).
- `drawBase` object loop: after each SIDE fill it draws the stand's fascia band (`dressing.fascia[idx][f]`), and at the end of the item (after status marks and the selection outline) it draws the roof logo decal (`dressing.drawDecal`). `MapStrokes.density` is now public and `MapStrokes.halo(color)` returns a text-halo `Shadow`.
- `drawLabels`: the stand branch is now `drawStandLabel(...)` (brand-coloured code pill below the roof logo, name + category at detail). The floating logo badge is gone.
- `MapRenderModel`: branded stands/pavilions get a pastel roof in their brand colour; walls keep the zone colour.
- `MapScreen`: the map uses the night plan whenever the app theme is dark, so the "-dark" previews now look like the night ones.

Before you send merge_ready, run `git merge feat/map-visual-v3` in your worktree and resolve conflicts there, keeping both sides' behaviour (call your code around mine; for example Codex A: keep the fascia call right after your SIDE fill, and the decal call last in the item). Then re-run the previews and the checks.

### 2. Low Codex quota

The Codex weekly quota is down to about 9 %, so you may be cut off before you finish. Commit working progress on your branch after every meaningful step (a compiling state with a short conventional message, `wip:` is fine), so nothing is lost; the coordinator will finish whatever is left. Prioritise the part of your task that changes the map's look the most, and skip polish until that is committed.

### 3. Restart after the usage limit

All three sessions stopped at the Codex usage limit. At the student's request each worktree got a fresh session with this brief, the update above, and a note listing the commits already made and the uncommitted work left in the worktree, ending with: finish and commit it, merge `feat/map-visual-v3`, re-run the previews and the checks, then send merge_ready. Codex C also got the answer to its question about roof decals (fixed in 442017b).
