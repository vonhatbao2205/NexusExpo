"""Cuts the generated track to the video's timeline (288 s).

    python edit_music.py IN.wav OUT.wav

The track (ACE-Step, 121 BPM, one bar = 1.98333 s) has its first drop at 47.64 s, a breakdown at 161.59 s,
the second drop at 176.81 s and its final hit at 293.24 s. Jumps inside a section move by whole phrases
(16 or 51 bars) so the beat never stumbles; the two cuts between sections sit inside the quiet breakdown
or under a whoosh and get a longer crossfade.
"""
import sys

import numpy as np
from pedalboard.io import AudioFile

SR = 48000
BAR = 31.7329 / 16
D1, BD, D2, END = 47.64, 161.59, 176.81, 293.24
TOTAL = 288.0

# (target start, source start, crossfade into this segment in seconds)
SEGMENTS = [
    (0.0, D1 - 16.6, 0.0),             # build-up; the first drop lands at 16.6 s as the phone appears
    (16.6 + 2 * 16 * BAR, D1 + 16 * BAR, 0.03),  # after 32 bars, step back 16 bars to stretch the groove
    (165.8, D2 - 4.2, 0.4),            # end of the breakdown (riser) under the dark-theme switch
    (170.0, D2, 0.03),                 # second drop as the night section starts
    (255.2, BD, 0.45),                 # breakdown under the architecture scene...
    (255.2 + (D2 - BD), D2, 0.03),     # ...whose drop lands on the closing logo
    (255.2 + (D2 - BD) + 2 * BAR, D2 + 2 * BAR + 51 * BAR, 0.03),  # jump 51 bars to the track's ending
]


def main():
    src_p, out_p = sys.argv[1:3]
    with AudioFile(src_p).resampled_to(SR) as f:
        src = f.read(f.frames).astype(np.float32)
    if src.shape[0] == 1:
        src = np.vstack([src, src])
    n = int(TOTAL * SR)
    out = np.zeros((2, n), np.float32)
    bounds = [s[0] for s in SEGMENTS[1:]] + [TOTAL]
    for (t0, s0, xf), t1 in zip(SEGMENTS, bounds):
        nxt_xf = next((s[2] for s in SEGMENTS if s[0] == t1), 0.0)
        a = int((t0 - xf / 2) * SR)
        b = min(n, int((t1 + nxt_xf / 2) * SR))
        a = max(0, a)
        sa = int((s0 - (t0 * SR - a) / SR) * SR)
        seg = src[:, sa:sa + (b - a)]
        if seg.shape[1] < b - a:
            seg = np.pad(seg, ((0, 0), (0, b - a - seg.shape[1])))
        g = np.ones(b - a, np.float32)
        if xf > 0 and t0 > 0:
            k = int(xf * SR)
            g[:k] = np.sin(np.linspace(0, np.pi / 2, k)) ** 2
        if nxt_xf > 0 and t1 < TOTAL:
            k = int(nxt_xf * SR)
            g[-k:] = np.cos(np.linspace(0, np.pi / 2, k)) ** 2
        out[:, a:b] += seg * g
    # fade the first second in and keep the tail after the final hit
    k = int(1.2 * SR)
    out[:, :k] *= np.linspace(0, 1, k) ** 1.5
    k = int(1.0 * SR)
    out[:, -k:] *= np.linspace(1, 0, k)
    with AudioFile(out_p, "w", SR, 2, bit_depth=24) as f:
        f.write(out)
    print("edited", out_p)


if __name__ == "__main__":
    main()
