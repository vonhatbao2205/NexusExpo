# Task: exhibitor logo set (image generation)

You own: `app/src/main/assets/logos/**`, `tools/logos/**`. Do not edit Kotlin code or other assets.

The app currently shows each exhibitor as a coloured square with two letters (a "monogram"). Replace that with a
professional, consistent set of **logo marks** for all 216 exhibitors in
`app/src/main/assets/venue/nexus_expo_2026.json` (`exhibitors[]`: `id`, `name`, `category`, `zoneId`, `tagline`,
`brandColor`). The companies are fictional; the marks must not resemble any real brand.

## Art direction
* Flat vector-style **symbol marks only**: no letters, no words, no numbers, no taglines, no mock-ups, no photos,
  no gradients heavier than a subtle two-tone, no drop shadows, no 3D renders.
* Each mark is centred on a plain **white** square with generous padding (mark occupies ~60 % of the tile).
* Main colour = the exhibitor's `brandColor` (one accent tone allowed). Same visual weight across the set.
* Motifs should hint at the district and category: SPACE (orbits, crescents, satellites, stars), ROBOTICS (joints,
  grippers, modular hexes, gears used sparingly), GAMING (playful geometric characters, dice, pixels, arcs),
  DIGITAL_ARTS (prisms, waves, brush strokes, lenses), MOBILITY (paths, wheels, arrows, wings), GREEN (leaves,
  water drops, suns, seeds), LAUNCHPAD (sparks, rockets, seedlings, abstract dots). Vary shapes so neighbours in
  the same district are clearly different.

## Method (keep it efficient)
1. Group exhibitors by district, 16 per batch. For each batch generate ONE image laid out as an exact **4 × 4 grid**
   of equal square cells on white with clear white gutters, cell order left→right, top→bottom matching your list.
   Describe each cell's mark individually in the prompt (colour hex + motif), and repeat "no text, no letters".
2. Inspect every generated sheet yourself. Regenerate a sheet (or a single cell, as a separate single-logo image)
   if any cell contains text/letters, looks like a real brand, is off-centre, or is visually broken.
3. Slice sheets into cells with a script in `tools/logos/` (use ImageMagick through
   `nix shell nixpkgs#imagemagick --command magick …`, or Pillow through
   `nix shell nixpkgs#python3Packages.pillow --command python3 …`). Trim to the mark, re-pad to a square with
   ~20 % white margin, resize to **192×192**, export **WebP quality 82** to
   `app/src/main/assets/logos/<exhibitor id>.webp` (e.g. `EX-SPC-27.webp`).
4. Write `app/src/main/assets/logos/index.json` = `{ "<exhibitor id>": "<file name>", … }` for every logo produced.
5. Build a contact sheet `tools/logos/contact_sheet.webp` (all logos in a grid) and look at it for consistency.
6. Keep the generated source sheets in `tools/logos/sheets/` only if their total size is < 15 MB; otherwise
   delete them (the per-logo WebPs are what ship). Total size of `assets/logos` must stay under 3 MB.

Memory budget: never start an emulator; do not run Gradle unless needed (it is not needed for this task).
Report: number of logos, total size, sheets regenerated and why, anything you could not fix.
