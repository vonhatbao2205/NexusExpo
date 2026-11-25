#!/usr/bin/env nix-shell
#! nix-shell -i python3 -p python3Packages.pillow
"""Build the exhibitor WebPs from imagegen sheets, or validate the shipped set."""

import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path

from PIL import Image, ImageChops, ImageColor, ImageDraw, ImageFont, ImageOps


TOOLS = Path(__file__).resolve().parent
ASSETS = TOOLS.parents[1] / "app/src/main/assets"
DEST = ASSETS / "logos"
SIZE = 192
MARK = 116


def read_json(path):
    return json.loads(path.read_text())


def ink_depth(image):
    red, green, blue = image.convert("RGB").split()
    return ImageOps.invert(ImageChops.darker(red, ImageChops.darker(green, blue)))


def render(cell, color):
    # Project the single-ink artwork onto the venue's brand color. Reject the
    # tiny near-white variations of the source paper, preserving edge coverage.
    depth = ink_depth(cell)
    counts = depth.histogram()
    if sum(counts[65:]) < 100:
        raise ValueError("Empty source cell")
    mask = depth.point(lambda v: min(255, max(0, (v - 18) * 255 / 50)))
    bounds = mask.point(lambda v: 255 if v > 48 else 0).getbbox()
    mask = mask.crop(bounds)
    mask.thumbnail((MARK, MARK), Image.Resampling.LANCZOS)
    tile = Image.new("RGB", (SIZE, SIZE), "white")
    offset = ((SIZE - mask.width) // 2, (SIZE - mask.height) // 2)
    tile.paste(
        ImageColor.getrgb(color),
        offset + (offset[0] + mask.width, offset[1] + mask.height),
        mask,
    )
    return tile


def gutter_edges(projection):
    # The generator can shift a row slightly. Snap the nominal grid boundary
    # to nearby white paper so an adjoining tile never loses a tip or a dot.
    length = len(projection)
    edges = [0]
    for division in (1, 2, 3):
        middle = round(division * length / 4)
        radius = round(length / 10)
        clear = [
            i
            for i in range(middle - radius, middle + radius)
            if not any(projection[i - 3 : i + 4])
        ]
        if not clear:
            raise ValueError(f"No white gutter near {middle}")
        edges.append(min(clear, key=lambda i: abs(i - middle)))
    return edges + [length]


def sheet_cells(sheet, count):
    mask = ink_depth(sheet).point(lambda v: 255 if v > 40 else 0)
    _, vertical = mask.getprojection()
    row_edges = gutter_edges(vertical)
    for row in range((count + 3) // 4):
        top, bottom = row_edges[row : row + 2]
        horizontal, _ = mask.crop((0, top, sheet.width, bottom)).getprojection()
        col_edges = gutter_edges(horizontal)
        for col in range(min(4, count - 4 * row)):
            left, right = col_edges[col : col + 2]
            yield sheet.crop((left, top, right, bottom))


def contact_sheet(batches):
    # Separate district blocks and label the tiles outside the white artwork.
    cols, pitch, line = 12, 108, 122
    groups = {}
    for batch in batches:
        for cell in batch["cells"]:
            district = cell["id"].split("-")[1]
            groups.setdefault(district, []).append(cell["id"])
    height = sum(44 + (len(ids) + cols - 1) // cols * line for ids in groups.values())
    canvas = Image.new("RGB", (cols * pitch, height), "#e4e7e9")
    draw = ImageDraw.Draw(canvas)
    heading = ImageFont.load_default(size=18)
    label = ImageFont.load_default(size=12)
    names = {
        "ROB": "Robotics",
        "ART": "Digital arts",
        "GRN": "Green",
        "MOB": "Mobility",
        "GAM": "Gaming",
        "SPC": "Space",
        "LPD": "Launchpad",
    }
    top = 0
    for group, ids in groups.items():
        draw.text((10, top + 10), names[group], font=heading, fill="#203040")
        top += 44
        for i, exhibitor_id in enumerate(ids):
            row, col = divmod(i, cols)
            x, y = col * pitch, top + row * line
            with Image.open(DEST / f"{exhibitor_id}.webp") as tile:
                canvas.paste(
                    tile.resize((100, 100), Image.Resampling.LANCZOS), (x + 4, y)
                )
            draw.text(
                (x + pitch // 2, y + 103),
                exhibitor_id,
                anchor="mt",
                font=label,
                fill="#203040",
            )
        top += (len(ids) + cols - 1) // cols * line
    canvas.save(TOOLS / "contact_sheet.webp", quality=88, method=6)


def build(sources, exhibitors):
    batches = read_json(TOOLS / "batches.json")
    revisions = {r["sheet"] for r in read_json(TOOLS / "revisions.json")}
    ids = [c["id"] for b in batches for c in b["cells"]]
    if Counter(ids) != Counter(exhibitors.keys()) or not revisions.issubset(ids):
        raise ValueError("The generation manifest and venue disagree")
    DEST.mkdir(exist_ok=True)
    for batch in batches:
        with Image.open(sources / (batch["sheet"] + ".webp")) as sheet:
            for cell, source in zip(
                batch["cells"], sheet_cells(sheet, len(batch["cells"])), strict=True
            ):
                ident = cell["id"]
                if ident in revisions:
                    with Image.open(sources / f"{ident}.webp") as single:
                        source = single.convert("RGB")
                tile = render(source, exhibitors[ident]["brandColor"])
                tile.save(DEST / f"{ident}.webp", quality=82, method=6)
    index = {ident: f"{ident}.webp" for ident in sorted(ids)}
    (DEST / "index.json").write_text(json.dumps(index, indent=2) + "\n")
    contact_sheet(batches)


def verify(exhibitors):
    expected = {ident: f"{ident}.webp" for ident in exhibitors}
    if read_json(DEST / "index.json") != expected:
        raise ValueError("Index does not match venue IDs and filenames")
    if {p.name for p in DEST.iterdir()} != set(expected.values()) | {"index.json"}:
        raise ValueError("Unexpected or missing files in logos")
    hashes = set()
    for ident, filename in expected.items():
        with Image.open(DEST / filename) as tile:
            if tile.format != "WEBP" or tile.mode != "RGB" or tile.size != (SIZE, SIZE):
                raise ValueError(f"{ident}: invalid format or dimensions")
            mask = ink_depth(tile).point(lambda v: 255 if v > 65 else 0)
            left, top, right, bottom = mask.getbbox()
            if (
                abs(left + right - SIZE) > 3
                or abs(top + bottom - SIZE) > 3
                or abs(max(right - left, bottom - top) - MARK) > 3
            ):
                raise ValueError(f"{ident}: invalid margins")
            ink_colors = [
                (n, rgb) for n, rgb in tile.getcolors(SIZE * SIZE) if min(rgb) < 190
            ]
            dominant = sorted(ink_colors, reverse=True)[:4]
            target = ImageColor.getrgb(exhibitors[ident]["brandColor"])
            if not any(
                max(abs(a - b) for a, b in zip(rgb, target)) <= 6 for _, rgb in dominant
            ):
                raise ValueError(f"{ident}: incorrect brand color")
            digest = hashlib.sha256(mask.tobytes()).digest()
            if digest in hashes:
                raise ValueError(f"{ident}: duplicate mark")
            hashes.add(digest)
    total = sum(p.stat().st_size for p in DEST.iterdir())
    if total >= 3_000_000:
        raise ValueError(f"Shipping assets exceed budget: {total} bytes")
    print(
        f"PASS {len(expected)}/{len(exhibitors)} indexed, unique 192x192 WebPs; {total:,} bytes including index"
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sheets", type=Path, default=TOOLS / "sheets")
    parser.add_argument(
        "--check", action="store_true", help="verify existing shipping assets only"
    )
    args = parser.parse_args()
    venue = read_json(ASSETS / "venue/nexus_expo_2026.json")
    exhibitors = {e["id"]: e for e in venue["exhibitors"]}
    if not args.check:
        build(args.sheets, exhibitors)
    verify(exhibitors)
