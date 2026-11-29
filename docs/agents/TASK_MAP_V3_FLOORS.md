# Your task (Codex A): district floors and lighting

Make each district read as its own place from the overview, through the floor finish of its hall, and give the
buildings softer, more convincing light.

## Floors
New file `app/src/main/java/com/nexus/expo/feature/map/render/ZoneFloors.kt`. For each `ZoneTheme`, a tileable
finish applied to that zone's `DecorKind.FLOOR` (and in-hall `PLAZA`) paths in `drawBase`:
- SPACE: deep-blue terrazzo with fine star speckles and a few faint orbit arcs.
- ROBOTICS: engineering blueprint grid (fine + major lines), hazard-stripe accent along the hall edge.
- GAMING: dark floor already exists; add a neon grid with a soft glow (stronger at night).
- DIGITAL_ARTS: soft colour-field gradient / painterly strokes in the violet family.
- MOBILITY: asphalt grain with lane chevrons (the test track decor already exists, don't fight it).
- GREEN: terracotta/stone pavers with grass joints (the lawn decor already exists).
- CORE (the Ring promenade): timber decking running around the Ring.
- Level 2 CONFERENCE: carpet weave; LAUNCHPAD: hex launch-pad grid.

Implementation guidance: build each pattern once (per density and per night step) into a small tile bitmap or a
procedural shader, wrap it in an `ImageShader`/`ShaderBrush` with `TileMode.Repeated`, and size it in metres in scene
space (it is drawn under the camera transform, so set the shader's local matrix in scene units; it must stay glued to
the floor while panning and zooming, and stay crisp enough at detail zoom). Keep contrast subtle in daylight
(roughly 6-12 %, the zone colour still dominant) and let it glow more at night. Labels and stands must stay legible on
top. Cache everything; nothing is created per frame. A pure Kotlin helper that can be unit-tested is welcome (for
example the pattern parameters per theme).

## Light
- Top faces: a gentle linear gradient (lighter toward the upper left of the screen, where the light already comes
  from in `ProjectedScene`'s side shading) instead of a flat fill.
- Ambient occlusion: a darker gradient band along the bottom of visible side faces so stands sit on the floor.
- Contact shadows: softer (for example a wide faint pass plus a tight darker one) instead of one hard polygon.
Do this without breaking the selection outline, status marks (FULL hatching, LIMITED outline, CLOSED dashes) or the
filtered-out alpha. Precompute gradient brushes per item where needed (they depend on the projected bounds only).

## Ownership
Yours: new `render/ZoneFloors.kt` (and `render/MapLighting.kt` if useful), the ground-decor loop, shadow pass and the
SIDE/TOP fill calls in `drawBase`, additions to `MapPalette`. Not yours: labels (`drawLabels`), the booth roof
content, `ProjectedScene` geometry (Codex C adds new face roles there; keep your fills generic per role), landmark
markers. Branch name: `feat/map-v3-floors`.
