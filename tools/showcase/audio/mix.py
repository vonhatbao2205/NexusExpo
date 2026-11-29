"""Final mix of the showcase: music + narration + sound effects.

    python mix.py MUSIC.wav VOICE.wav SFX.wav OUT.wav

- The music is mastered (EQ for air and punch, gentle compression) and follows a level curve per section.
- It ducks under the narration with a smooth sidechain (computed from the voice stem), a few dB rather
  than a fixed drop, so it keeps its energy between sentences.
- The bus gets a glue compressor and a limiter; loudness is normalised afterwards with ffmpeg loudnorm.
"""
import sys

import numpy as np
from pedalboard import Compressor, HighpassFilter, HighShelfFilter, Limiter, LowShelfFilter, Pedalboard, PeakFilter
from pedalboard.io import AudioFile

SR = 48000

# music level by section (seconds, linear gain); the video timeline lives in video/src/timeline.ts
LEVEL = [
    (0.0, 1.0), (16.2, 1.0), (17.4, 0.86), (165.6, 0.86), (167.8, 1.0), (170.6, 0.95),
    (254.6, 0.95), (256.2, 1.0), (269.8, 1.0), (270.8, 1.0), (285.0, 1.0), (287.8, 0.0),
]
DUCK_DB = 6.0        # most the music drops under speech
ATTACK, RELEASE = 0.03, 0.45


def load(path, channels=2):
    with AudioFile(path).resampled_to(SR) as f:
        a = f.read(f.frames)
    if a.shape[0] == 1 and channels == 2:
        a = np.vstack([a, a])
    return a.astype(np.float32)


def fit(a, n):
    if a.shape[1] >= n:
        return a[:, :n]
    return np.pad(a, ((0, 0), (0, n - a.shape[1])))


def level_curve(n):
    t = np.arange(n) / SR
    xs, ys = zip(*LEVEL)
    return np.interp(t, xs, ys).astype(np.float32)


def duck_curve(voice, n):
    mono = np.abs(voice).mean(0)
    win = int(0.04 * SR)
    rms = np.sqrt(np.convolve(mono ** 2, np.ones(win) / win, mode="same") + 1e-12)
    db = 20 * np.log10(rms + 1e-9)
    # amount of ducking from speech level: none below -48 dBFS, full above -30 dBFS
    target = np.clip((db + 48) / 18, 0, 1) * DUCK_DB
    # smooth with separate attack / release (decimate for speed)
    hop = 48
    tgt = target[::hop]
    out = np.zeros_like(tgt)
    a = np.exp(-hop / (ATTACK * SR))
    r = np.exp(-hop / (RELEASE * SR))
    g = 0.0
    for i, x in enumerate(tgt):
        k = a if x > g else r
        g = k * g + (1 - k) * x
        out[i] = g
    gr = np.repeat(out, hop)[:n]
    return (10 ** (-gr / 20)).astype(np.float32)


def main():
    music_p, voice_p, sfx_p, out_p = sys.argv[1:5]
    voice = load(voice_p)
    n = voice.shape[1]
    music = fit(load(music_p), n)
    sfx = fit(load(sfx_p), n)

    master_music = Pedalboard([
        HighpassFilter(28),
        LowShelfFilter(cutoff_frequency_hz=95, gain_db=2.0),
        PeakFilter(cutoff_frequency_hz=320, gain_db=-1.8, q=0.9),
        PeakFilter(cutoff_frequency_hz=2500, gain_db=-1.5, q=1.2),  # room for the voice
        HighShelfFilter(cutoff_frequency_hz=8500, gain_db=3.5),
        Compressor(threshold_db=-16, ratio=2.2, attack_ms=18, release_ms=160),
    ])
    music = master_music(music, SR)
    music *= level_curve(n)[None, :] * duck_curve(voice, n)[None, :]

    voice_chain = Pedalboard([HighpassFilter(80), PeakFilter(cutoff_frequency_hz=3200, gain_db=1.0, q=1.0)])
    voice = voice_chain(voice, SR)

    mix = music * 0.9 + voice * 1.0 + sfx * 0.85
    bus = Pedalboard([
        Compressor(threshold_db=-12, ratio=1.8, attack_ms=30, release_ms=220),
        Limiter(threshold_db=-1.2, release_ms=120),
    ])
    mix = bus(mix, SR)
    with AudioFile(out_p, "w", SR, 2, bit_depth=24) as f:
        f.write(mix)
    print("mixed", out_p, round(n / SR, 2), "s")


if __name__ == "__main__":
    main()
