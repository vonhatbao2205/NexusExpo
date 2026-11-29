# Task: a brand logo for NEXUS EXPO (two parallel directions, for review)

You are one of two Codex agents designing the brand mark of the NEXUS EXPO Android app. Each agent explores its own
creative direction (yours is at the end of this brief) and delivers **three distinct concepts**. The student and the
coordinator (Claude Code) will review all six side by side and pick one, which will then be built into the app (launcher
icon, splash, store art) in a later task. Nothing you make ships yet: this is a design exploration that must look like
the work of a professional brand studio.

## The brand

- **NEXUS EXPO 2026**, "Worlds of tomorrow, one Ring away". A three-day future-technology expo (10–12 December 2026)
  at Nexus Convention Park, Thu Thiem, Ho Chi Minh City. The app is its guide: venue map, agenda, exhibitors, plan.
- **The venue** (see `README.md` and `app/src/main/assets/venue/nexus_expo_2026.json`): a hexagonal site. At its centre
  **The Core**, a dome, sits inside the **Nexus Ring**, a timber ring canopy the visitors walk under (inspired by the
  Grand Ring of Expo 2025 Osaka; districts around a central plaza as at Al Wasl Plaza, Expo 2020 Dubai). Six district
  halls fan out around the Ring like petals, with a court between each pair: Space Frontier, Robotics Works, Game Arena,
  Digital Arts Gallery, Future Mobility, Green Future. Level 2 is the deck of the Ring itself (Summit Hall, studios,
  meeting rooms) with six skybridges.
- **Existing visual language** (`core/designsystem`): signal indigo `#4353FF` (night `#7C88FF`), violet accent
  `#8B5CF6`, the "aurora" gradient `#4353FF → #8B5CF6 → #EC4899` used sparingly, ink `#0D1220`, paper `#F5F6FA`, night
  background `#090B12`, Ring timber `#C08A3E`. District colours: Space `#4C6FFF`, Robotics `#F26B1D`, Game `#E0218A`,
  Digital Arts `#8A5CF6`, Mobility `#0BA5A0`, Green `#2E9E5B`, Launchpad `#E3A008`. Typefaces: **Space Grotesk**
  (display) and **Be Vietnam Pro** (text), both in `core/designsystem/src/main/res/font/`. You may propose a refined
  palette for the mark, but it must sit well next to these colours in the app, in light and dark themes.
- **Current mark** (to be replaced): `app/src/main/res/drawable/ic_launcher_foreground.xml`, a ring crossed by an
  orbit ellipse with a dot. It reads as a generic planet.

## What makes a good answer

- A **symbol** that is simple, geometric and ownable: recognisable at 24 px, memorable at billboard size, built from a
  clear idea that you can explain in two sentences. It must work in one flat colour (for Android's themed/monochrome
  icon) as well as in the brand colours.
- A **wordmark** "NEXUS EXPO" (optionally with "2026") whose lettering suits the symbol: a clean geometric sans in the
  spirit of the app's Space Grotesk, deliberate tracking and weight; the relationship to the symbol is part of the design.
- It must not resemble any existing brand or event identity. In particular avoid: the Expo 2020 Dubai logo (a ring of
  gold dots), the Expo 2025 Osaka logo (red cells with eyes), Google's old Nexus marks, Nexus Mods, Meta's infinity,
  Olympic rings, Mastercard circles. No clip-art globes, no lightbulbs, no generic "tech swoosh".

## Method: generate the artwork as images

The student wants the logos **generated as images with the image generation tool**, not drawn in code. The artwork
(symbol, lockups, icon) must come from image generation; code is only for cropping, padding, scaling and laying the
generated images out on boards. Do not hand-write SVG or draw the mark programmatically. Turning the chosen logo into
vectors for the app is a later task, after the review.

1. Read `README.md` (the venue section) and `docs/ARCHITECTURE.md` briefly and look at the app screenshots in
   `app/src/test/screenshots/` so the mark fits the product.
2. Explore widely with the image generation tool: generate many variations of your direction, look at every image
   critically, discard weak ideas, then narrow to three concepts. Write precise prompts: flat vector-style brand mark,
   centred, plain background, the exact colours (hex), no mock-up clutter for the master images.
3. For each concept, generate (and regenerate until clean) the images listed under Deliverables. Keep the symbol
   identical across them: when you need the same mark on another background or in a lockup, prefer generating with the
   previous image as reference, or composite the generated symbol onto the background with `magick`
   (`/run/current-system/sw/bin/magick`) or Pillow (`nix shell nixpkgs#python3Packages.pillow --command python3 …`).
4. **Text in generated images:** image models misspell. Every image containing "NEXUS EXPO" or "2026" must be checked
   letter by letter; regenerate any image with wrong, broken or extra letters. If a lockup keeps failing, generate the
   wordmark lettering on its own until it is right and composite it with the symbol.
5. Review every concept at real sizes before you call it done (look at `small-sizes.png`), and iterate until it looks
   like the work of a professional brand studio, not a prototype.

## Deliverables (in your worktree, committed on your branch)

For each concept `<n>` in `docs/branding/<your-letter>/concept-<n>-<short-name>/`, all generated with the image tool
(post-processed only by cropping, padding, scaling and compositing):

- `symbol.png`: the symbol alone, centred, on a plain light background, at least 1024 px; `symbol-dark.png` on
  `#090B12`; `symbol-mono.png` in one flat colour (for Android's themed icon).
- `lockup-horizontal.png` and `lockup-stacked.png`: symbol + "NEXUS EXPO" (correctly spelled), on light (`#F5F6FA`) and
  dark (`#090B12`) backgrounds.
- `app-icon.png`: the app icon as it would look on an Android home screen (circle and rounded-square masks), plus the
  monochrome version.
- `small-sizes.png`: the symbol and the icon scaled to 96, 48, 32 and 24 px on light and dark (scaling is done in code),
  to judge legibility.
- `board.png`: one presentation board (about 2400 × 1500) combining the images above with the colours (hex) and a
  three-line rationale; this is what the student will look at first. Laying it out with `magick` is fine.
- `concept.md`: name, idea, rationale, colours, typography direction, the main prompts you used, how it behaves at small
  sizes, risks.

Also `docs/branding/<your-letter>/overview.png`: the three boards side by side, and
`docs/branding/<your-letter>/sketches/` with at most 8 of your best exploration images. Keep `docs/branding/<letter>/`
under 25 MB in total (PNG or high-quality WebP).

## Rules

- Work only in your Orca worktree and branch, both created from `main`. Commit with conventional messages
  (`design(brand): …`). Do not push, do not merge, do not touch other branches or `app/src` code: this task only adds
  files under `docs/branding/`.
- The machine has 15 GB of RAM shared with other work: never start an emulator, do not use adb, and run Gradle only for
  the optional preview above with `--max-workers=2`.
- The Codex usage quota can run out mid-task. Commit after each finished concept so nothing is lost.
- When done, send the coordinator a note (write the body to a file first, no heredocs):
  `orca orchestration send --to term_8e31447f-ed1f-48f8-b7b5-0c8ebd7a37f0 --type merge_ready --subject "Brand logo <your letter>" --body-file <file> --json`
  with your branch, commits, the path of each `board.png` and `overview.png`, a one-line pitch per concept, and which
  concept you would pick and why. If you are blocked on a decision only the student can make, send `--type question`.

## Directions

### A · "The Ring" (folder `docs/branding/a/`, branch `design/logo-a`)

The mark comes from the place itself: the Nexus Ring around The Core, the hexagonal site, six districts meeting at one
centre ("one Ring away"). Think of how a ring can read as a gathering, a portal, an orbit of worlds, a halo seen from
above; how six parts can meet without becoming a flower or a chemistry diagram; how timber warmth (`#C08A3E`) can meet
the indigo of the app. Explore at least: a ring-and-core emblem, a ring built from six segments or arcs, and a hexagonal
or architectural reading of the Ring seen in perspective. Pick the three strongest, clearly different from each other.

### B · "The Nexus" (folder `docs/branding/b/`, branch `design/logo-b`)

The mark comes from the word: a nexus is the point where paths meet. Explore letter-led and connection-led ideas: an N
(or an N/X) drawn by routes that cross, paths converging into one node, a monogram that also reads as an arrow, a map pin
or a meeting point, a kinetic sign charged with the aurora gradient (`#4353FF → #8B5CF6 → #EC4899`) used with restraint.
It should feel like a technology brand, but warm and human (it guides visitors through a fair). Pick the three strongest,
clearly different from each other.
