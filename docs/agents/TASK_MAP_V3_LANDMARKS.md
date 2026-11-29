# Your task (Codex B): landmark picture markers

Pavilions, stages and halls should show a picture of the place right on the map, like photo markers in Polarsteps or
Luma, so a visitor recognises Robot Arena, the Planetarium or a pavilion without tapping.

## Images (Blender, offline)
`blender` is installed (`/run/current-system/sw/bin/blender`). `tools/venue3d/build_glb.py` already builds the whole
venue from the JSON with PBR materials (see the README section "Sinh lại dữ liệu, mô hình 3D..."). Write
`tools/venue3d/render_landmarks.py` that reuses that scene build (import its functions, don't fork the geometry) and
renders one thumbnail per landmark object: kinds PAVILION (15), STAGE (6) and HALL (6, including level 2's Summit
Hall and Studios), plus one shared image for MEETING_ROOM. Frame each object in a 3/4 aerial close-up with its
neighbourhood slightly visible, flattering light (sun + sky, soft shadows, a touch of bloom; Eevee is fine), zone
colours as in the model, transparent or softly graded background. You may add simple thematic props in the render
scene only (a rocket silhouette at the Planetarium, robot arms at Robot Arena, screens at Nexus Arena, trees at the
Green Amphitheatre) if it makes the picture tell what happens there, but keep it tasteful and consistent.
Output `app/src/main/assets/landmarks/<objectId>.webp` (256x256, quality ~82) and an `index.json`; keep the folder
under ~1.5 MB. Add the regeneration command to the README section that documents `build_glb.py` (Vietnamese, one
sentence + code block). Check the renders by looking at them, and redo framing/light until they look premium.

## Markers (app)
- A small store that decodes these thumbnails off the main thread and caches them (mirror `LogoStore`/
  `rememberLogoStore` in `ui/ExhibitorLogo.kt`), wired into `MapLevelFrame.kt` like `logos` (add a `landmarks` map to
  `LevelFrame`).
- New file `render/LandmarkMarkers.kt` with the drawing, called from `drawLabels`:
  - DISTRICT and DETAIL zoom: a rounded-square thumbnail (around 44 dp at district, 56 dp at detail) with a 2 dp white
    rim, soft shadow and a short stem/pointer down to the object's anchor, plus a name chip. Live stages/halls get a
    red LIVE pill; at DETAIL also the current session title, truncated.
  - OVERVIEW: keep it calm: small thumbnails (about 28 dp) for stages and The Core only, district chips stay readable.
  - Use `LabelRects` for collisions (landmarks win over stand labels; the selection pin still wins over everything),
    skip the selected object (it has the pin), dim or hide when filtered out, look right at night and in the dark
    theme, and fall back gracefully (zone-coloured glyph tile) when an image is missing.
- Pavilions currently fall into the stand (`else`) branch of `drawLabels`; route PAVILION to your markers. Stages and
  halls are the `isStage` branch.

## Ownership
Yours: the Blender script, `assets/landmarks/`, the store, `render/LandmarkMarkers.kt`, the `LevelFrame`/
`MapLevelFrame` wiring, the `isStage` branch and the pavilion routing in `drawLabels`, the README line. Not yours:
the stand (`else`) branch for booths, floors, `ProjectedScene` geometry, `drawBase`. Branch name:
`feat/map-v3-landmarks`.
