# Task: redesign the venue map (layout, rendering, interaction, sheet)

Agent: Claude Code (Opus 5.5, extra-high effort), working **in the main checkout** `/home/bao/Projects/Mobile/NexusExpo`
next to the lead, who is redesigning the rest of the app at the same time. Rules in `docs/agents/AGENT_RULES.md` apply
(dev shell through `nix develop --command`, no `git commit/reset/checkout/stash`, never `./gradlew clean`), except that
you may edit the files listed below.

## Why
The visitor said the map looks rough and unfinished:
1. The round green blobs (trees) scattered over every gap between halls are visual noise. Nobody knows what they are for.
2. The layout feels scattered ("rời rạc"): six halls float around the ring with random lawns, ponds and trees between them.
   Every area must have a clear purpose for a visitor (arrive, orient, eat, rest, find a district, go upstairs), and the
   composition must read as one deliberate venue plan.
3. After tapping the L1/L2 switcher the map can no longer be panned or zoomed. Root cause (confirmed on the emulator):
   `MapScreen` creates a new `MapCameraController` per level (`remember(levelId)`), but `VenueCanvas` installs its gesture
   detectors with `pointerInput(Unit)` and captures `controller` directly, so gestures keep driving the old level's
   controller. Fix it properly (key the pointer input on the controller or read it through `rememberUpdatedState`), then
   hunt for every other path that can leave the map unresponsive: returning from the 3D screen, "Show on map" from
   another tab (cross-level fly-to), dragging the bottom sheet, dismissing the filter/legend/time sheets, rotating,
   a gesture starting on a floating control, a fling still running when the level changes.
4. Animations are not smooth. Level switches cut abruptly, camera moves and selection feel mechanical.

## You own
- `tools/venuegen/**` and the generated `app/src/main/assets/venue/nexus_expo_2026.json`
- `core/map-engine/**`
- `app/src/main/java/com/nexus/expo/feature/map/**` (screen, view model, state, `render/`, `sheet/`)
- `app/src/main/java/com/nexus/expo/feature/immersive/**`, `feature/venue3d/**`
- the map paragraphs of `README.md` and the map sections of `docs/ARCHITECTURE.md` (update them at the end, in the same
  plain Vietnamese style, numbers taken from the generator output)
- `core/model/**` only for **additive** changes (e.g. a new `DecorKind`), because other modules compile against it.

Shared files: `app/src/main/res/values/strings.xml` and `values-vi/strings.xml`. Add new keys only, in one block
marked `<!-- map v2 -->`, both languages, and re-read the file right before each edit (the lead edits it too).
Do not edit `core/designsystem/**`, `app/src/main/java/com/nexus/expo/core/**` (a Codex agent owns it), `core/data/**`,
`supabase/**`, or other features. If you need something there, message the lead.

## Data constraints (do not break other parts of the app)
- Keep every **session id**, the **stage / hall / room ids** (`*-STAGE`, `CORE-HALL`, `SUM-HALL`, `CNF-*`), the booth id
  scheme `PREFIX-NN` and the **number of booths per district and Launchpad pods**, so that exhibitor ids `EX-<booth id>`,
  the 216 logos in `app/src/main/assets/logos`, the Supabase seed and users' saved plans/favourites stay valid.
  Geometry, positions, numbering order and decor are yours to change.
- Each level must stay within 50–250 interactive objects (assignment rule).
- `nav` graph must stay connected, every object's `navNodeId` reachable from Main Gate on both levels, elevators step-free.
- `python3 -I tools/venuegen/generate.py --preview <scratch>/v.svg` renders an SVG per level; convert with
  `magick in.svg out.png` to look at the plan while you iterate.
- Must pass: `./gradlew :core:model:test :core:map-engine:test :core:routing:testDebugUnitTest :app:testDebugUnitTest`.

## Layout direction (decide the details yourself, write the reasoning into `ZONE_META`/comments)
Keep the brand idea (the Nexus Ring around The Core, six themed districts, Summit Level above) but make it a plan a
real organiser would sign off:
- A clear **arrival sequence**: Main Gate → forecourt with registration/info/cloakroom → Main Avenue → Ring. Secondary gates
  only where they serve a district.
- Districts placed with intent (adjacency of related themes, high-traffic districts nearest the main gate, quieter ones
  further away). Say why in `ZONE_META`.
- The gaps between halls become **purposeful courts**, each with one job (food court, lounge + charging, restrooms +
  first aid, vertical circulation) laid out symmetrically along its walkway — not lawns with random trees.
- Greenery only where it means something (Green Future's garden, a disciplined row of planters along the Main Avenue),
  drawn flat and quiet. No random tree scattering anywhere.
- Compact composition: less empty site, halls closer to the ring, consistent spacing and alignment.
- Readable wayfinding: hall letters / aisle numbers or similar, consistent booth numbering front-to-back.
- Level 2 should read as one coherent deck (conference ring + skybridges), with services where people need them.

## Rendering and interaction direction
The lead is moving the app to design language v2: cool neutral surfaces instead of the beige "paper" (light: background
`#F5F6FA`, surface `#FFFFFF`, muted `#EEF0F6`, ink `#0D1220`, soft ink `#4A5367`, faint ink `#8A93A8`, hairline `#E3E6EE`;
dark: background `#090B12`, surface `#11141D`, raised `#171B26`, ink `#F3F5FA`), primary `#4353FF` (dark `#7C88FF`),
selection uses the primary tint instead of black pills, soft layered shadows, motion with springs and the emphasized
easing `CubicBezier(0.2, 0, 0, 1)`. Match it in `MapPalette` (both day and night palettes) so the map and the chrome
look like one product. Keep zone colours (they are data).
- Flat, crisp, calm base map (site plate, paved concourses, hall floors with a light zone tint, clear outlines); objects
  with tasteful extrusion and soft contact shadows in 2.5D; strong but clean selection state (e.g. raised block +
  marker pin with label), clean route line with direction feel, labels with good collision handling and hierarchy.
- Smooth transitions: level switch (cross-fade/slide of the floor with camera fit), tilt, fly-to, selection lift,
  zoom on double-tap, fling. Keep 60 fps while panning; avoid per-frame allocations in `drawMap`.
- Map chrome: search bar, quick-filter chips, a grouped control stack (level switcher, 2D/2.5D, 3D, legend, reset) that
  looks designed rather than a column of identical circles, and a "You are here"/gate cue if it helps orientation.
- Bottom sheet (Explore / Details / Plan tabs and the modals in `sheet/`): redesign as a modern place sheet. Mobbin
  references (iOS, for structure): Google Maps place sheet with action-button row
  https://mobbin.com/screens/5b38f4ff-989f-4634-a8e6-1072bbd2d9ab , Fly Delta gate card with one primary
  "Get Directions" CTA https://mobbin.com/screens/01c43dd1-fbdc-4553-902a-c4e7aee59ce8 , Grab mall map with vertical floor
  switcher https://mobbin.com/screens/329d6526-ac3b-46e5-be92-2781d23987f3 , Pangea map + place sheet + chips
  https://mobbin.com/screens/35d864c0-77f9-492e-8ffb-595593434807 , AllTrails attraction sheet
  https://mobbin.com/screens/f0f46755-ccc0-4d4a-a8e9-e554a717d22a , Tabby store sheet with clear key facts
  https://mobbin.com/screens/51ac2bca-7f2b-4dd6-b258-7cbd7b2d24bb .
  Use the components from `core/designsystem` (the lead is upgrading them; existing function signatures stay
  compatible, new ones appear in `designsystem/component/` and motion tokens in `designsystem/theme/Motion.kt`).
  Do the sheet after the base map work; by then the new design system is in place.

## Verification
- Build `./gradlew :app:assembleDebug`, install on the shared emulator `emulator-5554` (`adb install -r
  app/build/outputs/apk/debug/app-debug.apk`), screenshot with `adb exec-out screencap -p`. The lead also installs
  builds on the same emulator; take your screenshots right after your own install.
- Reproduce and verify the gesture fix with `adb shell input` (tap L2, then swipe/pinch must move the map), for each
  path listed in "Why" item 3.
- Check frame pacing while panning: `adb shell dumpsys gfxinfo com.nexus.expo reset`, pan for a few seconds with
  `input swipe`, then `dumpsys gfxinfo com.nexus.expo` (janky frames %).
- If the build fails in a file you do not own, the lead is probably mid-edit: wait a minute and retry, do not "fix" it.

## Report (final message)
What changed and why (layout decisions per area), before/after screenshots (paths), the bug list with root causes,
gfxinfo numbers, test summary lines, object counts per level, and anything the lead must integrate.
