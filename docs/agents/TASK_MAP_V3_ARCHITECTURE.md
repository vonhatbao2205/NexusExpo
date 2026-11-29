# Your task (Codex C): signature architecture

Landmark buildings should look like what they are. Today every `Shape` except DOME is extruded as a plain box, and
the DOME is three stepped rings. Make the 2.5D venue look grand and varied.

## Geometry (`core/map-engine`, pure JVM)
In `ProjectedScene.extrude` (move the shape builders into a new file if it gets long), produce shape-specific faces:
- DOME (The Core, Prism Dome, Planetarium, two Space pavilions): a smooth dome (6-8 rings, shading that follows the
  curvature so it reads as round), optional glazing ribs or an oculus for the Planetarium.
- ARENA (Robot Arena, Nexus Arena): a bowl. Outer wall, tiered seating rings stepping down toward a central floor or
  stage, a roof/canopy ring if it helps legibility from the tilted view.
- PODIUM (Green Amphitheatre, Grandstand, three Mobility pavilions): stepped terraces (about three tiers).
- GALLERY (Digital Arts pavilions and 28 gallery stands): saw-tooth north-light roof (skylight strips).
- CYLINDER (one stand): a round volume with banded sides.
Use the footprint polygon (world metres, clockwise) and the object's height; keep everything inside the footprint.
Add `FaceRole` values if you need them (for example GLASS, SEATS, ACCENT, SCREEN), but keep exactly one TOP face per
object (the selection outline, status marks and the coordinator's roof decal draw on it; for a bowl use the rim or
the stage floor, whichever reads best) and keep `hitPolygons`, `bounds`, `depth` and the label anchor consistent.
Mind painter's order inside an object (back faces first). Flat plan (tilt 0) must still work: it only shows tops.
Add unit tests under `core/map-engine/src/test` (face counts per shape, all points inside the projected bounds, one
TOP per object, anchors above the top, no NaN).

## Drawing
In `drawBase`'s per-face loop in `MapDrawing.kt`, give any new roles their look (glass: a cool reflective gradient;
seats: alternating zone-tinted rows; accent: zone colour; screen: bright at night). Keep it data-driven (colours in
`MapRenderModel` or `MapPalette`), allocation-free per frame, and fine at night.

## Ownership
Yours: `core/map-engine` (ProjectedScene and helpers, `FaceRole`, tests), the face-role colour handling in
`drawBase`'s object loop, `MapPalette` additions. Not yours: floor decor and lighting gradients (Codex A owns the
ground loop and the TOP/SIDE fill calls, so add your roles as new `when` branches and leave TOP/SIDE as they are),
labels, landmark markers, the stand roof content. Branch name: `feat/map-v3-architecture`.
