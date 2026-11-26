# Map redesign report (Claude Code map agent)

Verified on emulator-5554. Tests after a forced rerun: `:core:model` 9/9, `:core:map-engine` 16/16,
`:core:routing` 14/14, `:core:data` 41/41, `:app` 27/27; `:app:assembleDebug` builds.

## Bugs and root causes
1. Map froze after tapping L1/L2: `MapScreen` created a camera controller per level while the gesture detectors were
   installed once (`pointerInput(Unit)`), so gestures drove the old level's camera. Now one controller per screen and
   detectors keyed on it.
2. Cross-level "Show on map": same root cause plus a race where the fly-to started before the level switch and was
   overridden by the level overview. The fly-to now waits for the new level and plays a "locating" ripple on arrival.
3. A fling still running during a level switch kept moving the old camera; any new move now cancels it.
4. The saved camera used the projection from when the screen opened; after a tilt or level change it saved the wrong
   spot. Fixed.
5. Dragging the sheet recomposed the whole map every frame (sheet offset read during composition). Now only a derived
   value is read.
6. A long press followed by a drag also panned the map (detector order). Fixed.
7. The map redrew every frame forever, also under other tabs (pulse animation read during composition). It runs on
   its own layer, and `visible = false` stops drawing and animation.

Paths verified to keep pan/pinch working: L2 switch, return from 3D, sheet drag, legend, filters, time sheet, drag
starting on a control, rotation, interrupted fling, cross-level Show on map (two-finger touches injected with an
`app_process` helper because `adb input` cannot pinch).

## Layout (tools/venuegen)
- Hexagon plan: The Core and the Ring at the centre, six identical trapezoid halls (front wall r 62, depth 64), six
  straight courts between them, each with one job mirrored across the entrance axis.
- Arrival (south): Main Gate → forecourt (registration, info, cloakroom) → Main Avenue with one row of planters →
  grand escalators to the Summit Level.
- Courts: food on the two southern sides, lounge + charging on the two northern sides, North Gate with info, first aid
  and restrooms at the top.
- Districts: Robotics and Game Arena (largest stages) flank the entrance; neighbours share themes (Robotics–Mobility
  autonomy, Mobility–Green clean transport, Green–Space earth observation, Space–Digital Arts domes, Digital Arts–Gaming
  interactive). Reasoning in `ZONE_META`.
- Greenery only in Green Future's garden and the avenue planters; 160 random trees and 13 lawns removed.
- Level 2: the Ring deck is the Summit Level (Summit Hall, 4 studios, 12 meeting rooms, press centre, business lounge),
  service cores beside Summit Hall and the press centre, registration at the escalators, six skybridges with 6 pods.
- Numbering front-to-back, then left-to-right.
- Counts: L1 213 (165 booths, 15 pavilions, 1 hall, 6 stages, 26 services); L2 65 (36 pods, 5 halls, 12 meeting
  rooms, 12 services); total 278. Decor 228 → 68; nav graph 362 nodes, 427 edges.
- Stable: all session/stage/hall/room/booth ids, booth counts per district, pavilion numbers, every `EX-<id>` (name,
  colour, availability, demos), sessions and room schedules (Supabase seed unchanged). Regenerating from the current
  content catalogue changed display text only (categories, 32 descriptions, 20 product lists, demo titles, 105 speaker
  companies).
- Additive model changes: `ServiceType.CLOAKROOM`, `DecorKind.PLANTER`. `VenueRoutingTest` re-pinned after its
  Floyd–Warshall oracle passed.

## Rendering and chrome
- Cool day/night palettes, pastel stand tops on zone-coloured sides, light service blocks with category icon badges,
  timber Ring rim with ground shadow.
- Selection: raised block in full zone colour, primary outline, floor halo, a pin that drops in with the name.
- Route: solid line with chevrons; glows at night (AGSL on Android 13+, blur on 12, wide strokes below).
- Level cross-fade with a slight vertical slide while the camera glides; emphasized easing for fly-to and double tap.
- Glass chrome on the map's own HazeState: search + quick filters card, L1/L2 segmented control with sliding thumb,
  tool capsule, recenter button riding on the sheet. Glass is frosted at rest and solid while the camera moves.
- Place sheet: code, district, level, name, status + one key fact, action row with one primary action; plan/search
  summary with shortcuts when nothing is selected; tabs fade in when pulled up; `SuccessBurst` on room booked and
  route optimised; legend with the new colours and a service key. Sheet peek respects `LocalBottomChromeInset`.

## Performance (dumpsys gfxinfo while panning/pinching)
| Setup | Janky frames |
|---|---|
| Glass on all chrome + blurred label halos | 17.3% (P90 61 ms) |
| Halos removed | 7.3% |
| No map glass | 0.4% |
| Final, realistic long pans | 0.62% (P90 42 ms, P99 46 ms) |
| Final, 18 rapid back-to-back swipes | 2.4% |

## New files
`feature/map/MapChrome.kt`, `feature/map/MapLevelFrame.kt`, `feature/map/render/MapDrawing.kt`; changes in
`tools/venuegen/generate.py`, `geometry.py`, the venue JSON, `core/map-engine` (Camera, SceneModel, ProjectedScene),
`feature/map/**`, and the map paragraphs of `README.md` / map sections of `docs/ARCHITECTURE.md`.
