# Task: documentation for the v2 upgrade

Read `docs/agents/AGENT_RULES.md` first. You work **in the main checkout** `/home/bao/Projects/Mobile/NexusExpo`.
Do not run `git commit/reset/checkout/stash`. Docs only: you may edit `README.md`, `docs/ARCHITECTURE.md`,
`docs/AI_USAGE.md` and add files under `docs/`. No code changes.

Language and style: Vietnamese, plain and factual like the existing README (short paragraphs, each claim followed by
markdown links to the files that prove it, no marketing words, no emoji, no bold labels, no "not X but Y" phrasing,
no rule-of-three lists). Keep the existing structure; update numbers and links that changed. The map agent already
rewrote the map paragraphs (object counts, layout, legend) — keep their wording, only fix broken links.

## What changed (read the code and these files to describe it accurately)
- Design system v2: `core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/{Color,Theme,Type,Motion,Glass,Shaders}.kt`,
  `component/{Buttons,Chips,Misc,Celebrate}.kt` — cool-neutral palette, elevation, spring/emphasized motion tokens,
  `nexusClickable`, reduce-motion, Haze 2.1 glass (`nexusGlass`, `LocalHazeState`, `LocalBottomChromeInset`),
  AGSL aurora/hologram with gradient fallbacks below Android 13, `SuccessBurst`.
- Screens: Agenda timeline (`feature/agenda`), Exhibitors directory with district cards and A–Z rail, Profile with
  pass card, Badge (hologram + tilt via `ui/Tilt.kt`), Settings, Session detail (hero + facts card), Auth and
  Onboarding (aurora, parallax), `MainShell` floating glass tab bar + Material 3 Adaptive navigation rail,
  shared-element transitions (`ui/SharedTransitions.kt`, `navigation/NexusApp.kt`), startup error screen
  (`navigation/StartupScreen.kt`).
- Map (map agent's report in `docs/agents/REPORT_map.md` if present, else read `feature/map/**` and `tools/venuegen`).
- 3D: Blender pipeline `tools/venue3d/build_glb.py` → `app/src/main/assets/venue3d/nexus_venue.glb`, loaded by
  `feature/venue3d/.../Venue3DView.kt` (SceneView `RenderQuality.Default`, IBL + sun shadows, highlight by node name,
  `LEVEL_2` lift, primitive fallback). Add the regeneration command to the README section that lists generators.
- Backend/data: `supabase/migrations/20261126120000_hardening.sql` (not yet applied to the hosted project — say so),
  `core/data` hardening (`docs/agents/TASK_BACKEND_HARDENING.md`), lazy Supabase client (`REPORT_startup.md`).
- Performance and quality: `docs/perf/{FINDINGS,BENCHMARKS,COMPOSE_STABILITY,SCREENSHOTS}.md`, `:baselineprofile`,
  JankStats (`core/JankReporter.kt`), Roborazzi goldens, routing speed-ups.
- Tech review that motivated it: `Đánh giá công nghệ Nexus.pdf` (text extract:
  /tmp/claude-1000/-home-bao-Projects-Mobile-NexusExpo/1603ade5-fd5d-403c-a9da-a18f1a2719d9/scratchpad/danhgia.txt). Note which
  proposals were adopted and which were not and why: Rive/Lottie (no authoring tool for .riv/.json assets in this
  project; replaced by Compose `SuccessBurst` and AGSL), Lucide icons (kept Material Symbols Rounded for consistency
  with outlined/filled tab states), Coil (no remote images).

## Deliverables
1. `README.md`: update the run/test commands (new test tasks, Roborazzi verify, baseline profile commands), the module
   diagram (`:baselineprofile`), the tech list, and add a short "Giao diện v2" section (what the visitor sees and the
   files behind it).
2. `docs/ARCHITECTURE.md`: a section on the design-system layers (tokens → components → screens), glass/backdrop
   ownership (`LocalHazeState` for the shell, the map's own state), motion rules, and the 3D asset pipeline.
3. `docs/AI_USAGE.md`: add rows for this round: Claude Code lead (design system, screens, shell, transitions,
   shaders, 3D pipeline, integration), Claude Code map agent (layout, renderer, gesture bug, sheet), Codex runs
   (backend hardening, performance/R8/routing/benchmarks/Roborazzi, startup, screen tests, this docs task) with the
   briefs in `docs/agents/`, and the problems met (Codex credit/usage limits mid-task, two agents building at once →
   KSP cache corruption and dex failures resolved by re-running, a shared emulator, the venue enum mismatch
   `CLOAKROOM`). Keep the student self-check section untouched.
4. Run `python3 -I app/src/test/verify_vi.py` (should still pass; you don't edit strings) and check every relative
   link you add exists (`python3` script). Report the link check result.

## Report (final message, also written to docs/agents/REPORT_docs.md)
Sections changed per file and the link-check output.
