"""Cuts the looping README clips (animated WebP + JPEG poster) out of the rendered showcase.

    python readme_media.py SHOWCASE.mp4 OUT_DIR [name ...]

Each clip is a few seconds of the 2560x1440 film: the required features are cropped square around the phone,
the multi-phone scenes keep the wide frame.
"""
import os
import subprocess
import sys

SQUARE = "crop=1440:1440:560:0"
WIDE = "crop=2560:1440:0:0"

# name: (start s, duration s, crop, output width)
CLIPS = {
    "hero": (2.2, 6.2, WIDE, 960),
    "pan": (35.8, 6.0, SQUARE, 480),
    "pinch": (44.4, 6.0, SQUARE, 480),
    "hit-test": (70.6, 5.0, SQUARE, 480),
    "states": (81.2, 6.2, SQUARE, 480),
    "search": (98.8, 5.8, SQUARE, 480),
    "filters": (106.6, 5.4, SQUARE, 480),
    "bottom-sheet": (136.8, 6.2, SQUARE, 480),
    "reset": (144.8, 5.2, SQUARE, 480),
    "rotate": (154.0, 6.2, SQUARE, 480),
    "views": (170.4, 6.4, SQUARE, 480),
    "night-3d": (204.0, 6.0, WIDE, 640),
    "lists": (219.0, 6.0, WIDE, 640),
    "badge": (231.2, 6.0, SQUARE, 480),
    "account": (239.0, 6.0, WIDE, 640),
    "wall": (247.8, 6.4, WIDE, 640),
}


def run(*args):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *args], check=True)


def main():
    src, out = sys.argv[1], sys.argv[2]
    names = sys.argv[3:] or list(CLIPS)
    os.makedirs(out, exist_ok=True)
    for name in names:
        start, dur, crop, width = CLIPS[name]
        h = width if crop == SQUARE else round(width * 9 / 16 / 2) * 2
        vf = f"{crop},fps=20,scale={width}:{h}:flags=lanczos"
        webp = os.path.join(out, f"{name}.webp")
        run("-ss", str(start), "-t", str(dur), "-i", src, "-vf", vf, "-loop", "0", "-c:v", "libwebp_anim",
            "-quality", "68", "-compression_level", "6", "-preset", "picture", webp)
        run("-ss", str(start + dur * 0.55), "-i", src, "-frames:v", "1", "-vf", f"{crop},scale={width}:{h}:flags=lanczos",
            "-q:v", "3", os.path.join(out, f"{name}.poster.jpg"))
        print(f"{name:13s} {os.path.getsize(webp) / 1e6:5.2f} MB")


if __name__ == "__main__":
    main()
