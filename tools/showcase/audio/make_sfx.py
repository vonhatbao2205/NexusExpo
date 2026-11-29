"""Synthesises the showcase sound effects (48 kHz stereo WAV) into OUT_DIR."""
import os
import sys

import numpy as np
from pedalboard import Pedalboard, Reverb, HighpassFilter, LowpassFilter, Compressor, Gain
from scipy.io import wavfile
from scipy.signal import butter, sosfilt

SR = 48000
OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7)


def t(d):
    return np.arange(int(d * SR)) / SR


def env_ad(n, a, d, curve=4.0):
    x = np.arange(n) / SR
    e = np.where(x < a, x / max(a, 1e-6), np.exp(-(x - a) / max(d, 1e-6) * curve / 4))
    return e


def bandsweep(noise, f0, f1, q=2.0, steps=64):
    out = np.zeros_like(noise)
    n = len(noise)
    seg = n // steps + 1
    zi = None
    for i in range(steps):
        s, e = i * seg, min(n, (i + 1) * seg)
        if s >= n:
            break
        f = f0 * (f1 / f0) ** (i / (steps - 1))
        lo, hi = max(20, f / (1 + 1 / q)), min(SR / 2 - 100, f * (1 + 1 / q))
        sos = butter(2, [lo, hi], btype="band", fs=SR, output="sos")
        out[s:e] = sosfilt(sos, noise[s:e])
    return out


def stereo(mono, pan_from=0.0, pan_to=0.0):
    p = np.linspace(pan_from, pan_to, len(mono))
    l = mono * np.cos((p + 1) * np.pi / 4)
    r = mono * np.sin((p + 1) * np.pi / 4)
    return np.stack([l, r], 1)


def fx(x, *plugins):
    board = Pedalboard(list(plugins))
    y = board(x.T.astype(np.float32), SR).T if x.ndim == 2 else board(x.astype(np.float32), SR)
    return y


def save(name, x, peak=0.89):
    x = np.asarray(x, np.float32)
    if x.ndim == 1:
        x = np.stack([x, x], 1)
    m = np.max(np.abs(x)) or 1
    x = x / m * peak
    wavfile.write(os.path.join(OUT, name + ".wav"), SR, (x * 32767).astype(np.int16))


# whooshes: band-passed noise sweeping up then down, moving across the stereo field
for name, d, f0, f1, p0, p1 in (("whoosh", 0.75, 300, 3200, -0.7, 0.7), ("whoosh_long", 1.4, 180, 2600, 0.8, -0.8),
                               ("whoosh_soft", 0.6, 500, 1800, -0.4, 0.4)):
    n = int(d * SR)
    noise = rng.standard_normal(n)
    half = n // 2
    s = np.concatenate([bandsweep(noise[:half], f0, f1), bandsweep(noise[half:], f1, f0 * 0.7)])
    e = np.sin(np.pi * np.linspace(0, 1, n)) ** 1.6
    x = stereo(s * e, p0, p1)
    save(name, fx(x, HighpassFilter(120), Reverb(room_size=0.35, wet_level=0.18, dry_level=0.9)), 0.8)

# UI tap: a soft wooden "tock"
n = int(0.12 * SR)
x = t(0.12)
tock = (np.sin(2 * np.pi * 1450 * x) * 0.6 + np.sin(2 * np.pi * 820 * x) * 0.4) * np.exp(-x * 60)
tock += rng.standard_normal(n) * np.exp(-x * 400) * 0.25
save("tap", fx(tock, HighpassFilter(300), Reverb(room_size=0.15, wet_level=0.08)), 0.55)

# key press: tiny filtered click
x = t(0.05)
key = rng.standard_normal(len(x)) * np.exp(-x * 220)
save("key", fx(key, HighpassFilter(1800), LowpassFilter(7000)), 0.35)

# check tick: glassy two-tone ping
x = t(0.6)
tick = (np.sin(2 * np.pi * 2637 * x) + 0.6 * np.sin(2 * np.pi * 3951 * x) + 0.25 * np.sin(2 * np.pi * 5274 * x)) * np.exp(-x * 9)
tick[: int(0.004 * SR)] *= np.linspace(0, 1, int(0.004 * SR))
save("tick", fx(tick, Reverb(room_size=0.5, wet_level=0.25, dry_level=0.8)), 0.5)

# pop: pitched blip for chips and pins
x = t(0.18)
f = 520 + 900 * np.exp(-x * 30)
pop = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * 26)
save("pop", fx(pop, Reverb(room_size=0.2, wet_level=0.1)), 0.5)

# riser: noise + rising tone, filter opening, cut at the top
d = 1.8
x = t(d)
n = len(x)
noise = bandsweep(rng.standard_normal(n), 200, 6000, q=1.2)
tone = np.sin(2 * np.pi * np.cumsum(180 * (1 + 3 * (x / d) ** 2)) / SR) * 0.4
r = (noise * 0.8 + tone) * (x / d) ** 2.2
save("riser", fx(stereo(r, -0.3, 0.3), Reverb(room_size=0.6, wet_level=0.25)), 0.75)

# impact: sub drop + transient + long tail
d = 2.6
x = t(d)
f = 70 * np.exp(-x * 1.6) + 32
boom = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * 2.2)
boom = np.tanh(boom * 2.2)
hit = rng.standard_normal(len(x)) * np.exp(-x * 35) * 0.5
imp = boom + fx(hit, LowpassFilter(5000))
save("impact", fx(stereo(imp), Reverb(room_size=0.85, wet_level=0.28, dry_level=0.9), Compressor(-12, 3)), 0.9)

# shimmer: scattered high chimes for the hologram
d = 2.4
x = t(d)
sh = np.zeros(len(x))
for k in range(26):
    at = rng.uniform(0, d * 0.75)
    f = rng.uniform(2400, 7200)
    s = int(at * SR)
    xx = x[: len(x) - s]
    sh[s:] += np.sin(2 * np.pi * f * xx) * np.exp(-xx * rng.uniform(5, 11)) * rng.uniform(0.2, 0.6)
sh *= np.sin(np.pi * np.linspace(0, 1, len(x))) ** 0.5
save("shimmer", fx(stereo(sh, -0.6, 0.6), Reverb(room_size=0.8, wet_level=0.4, dry_level=0.7)), 0.55)

# logo sting: bright rising chord swell
d = 2.2
x = t(d)
chord = sum(np.sin(2 * np.pi * f * x) / (i + 1) for i, f in enumerate((293.66, 440.0, 587.33, 739.99, 880.0)))
sw = chord * (1 - np.exp(-x * 3)) * np.exp(-np.maximum(0, x - 1.2) * 2.5)
save("sting", fx(stereo(sw), LowpassFilter(6000), Reverb(room_size=0.9, wet_level=0.45, dry_level=0.6)), 0.6)

# glitch/transition tick for word carousel
x = t(0.09)
gl = np.sign(np.sin(2 * np.pi * 180 * x)) * np.exp(-x * 50) * 0.3 + rng.standard_normal(len(x)) * np.exp(-x * 90) * 0.4
save("flick", fx(gl, HighpassFilter(700), LowpassFilter(9000), Reverb(room_size=0.2, wet_level=0.12)), 0.4)
print("sfx ok", sorted(os.listdir(OUT)))
