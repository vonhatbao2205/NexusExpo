"""Gesture timeline builder for touchplay.

Builds natural-feeling multi-touch gestures (eased pans, pinches around a focal
point, taps, long-presses) in display pixels, converts them to the emulator's
raw 0..32767 touchscreen space, and keeps a JSON log of every finger position so
the video can draw matching touch indicators.
"""
import json
import math

RAW = 32767
HZ = 120.0


def ease_in_out(t):  # smootherstep: gentle start and stop like a real finger
    return t * t * t * (t * (t * 6 - 15) + 10)


def ease_out(t):
    return 1 - (1 - t) ** 3


class Timeline:
    def __init__(self, width=1080, height=2400, rotation=0):
        self.w, self.h, self.rot = width, height, rotation  # w,h of the *current* display orientation
        self.t = 0.0  # ms
        self.lines = []
        self.log = []  # (t_ms, kind, data)

    # display px (current orientation) -> panel px (natural portrait orientation)
    def panel(self, x, y):
        if self.rot == 0:
            return x, y
        if self.rot == 1:  # display rotated 90°: display x runs up the panel
            return y, self.w - 1 - x
        if self.rot == 3:
            return self.h - 1 - y, x
        raise ValueError(self.rot)

    def panel_size(self):
        return (self.w, self.h) if self.rot in (0, 2) else (self.h, self.w)

    # display px -> raw touchscreen units (0..32767 over the natural panel)
    def raw(self, x, y):
        px, py = self.panel(x, y)
        W, H = self.panel_size()
        return round(px / (W - 1) * RAW), round(py / (H - 1) * RAW)

    def _emit(self, t, a, slot, x, y):
        rx, ry = self.raw(x, y)
        self.lines.append(f"{t:.2f} {a} {slot} {rx} {ry}")

    def wait(self, ms):
        self.t += ms
        return self

    def tap(self, x, y, hold=70, label=None):
        t0 = self.t
        self._emit(t0, "d", 0, x, y)
        self._emit(t0 + hold, "u", 0, x, y)
        self.log.append({"t": t0, "type": "tap", "p": self.panel(x, y), "dur": hold, "label": label})
        self.t = t0 + hold
        return self

    def long_press(self, x, y, hold=650, label=None):
        t0 = self.t
        self._emit(t0, "d", 0, x, y)
        # tiny jitter-free hold, keep finger still
        self._emit(t0 + hold, "u", 0, x, y)
        self.log.append({"t": t0, "type": "longpress", "p": self.panel(x, y), "dur": hold, "label": label})
        self.t = t0 + hold
        return self

    def drag(self, path, dur, ease=ease_in_out, label=None, hold_end=40):
        """path: list of (x,y) control points (polyline, Catmull-Rom smoothed)."""
        pts = _smooth(path)
        n = max(2, int(dur / 1000 * HZ))
        t0 = self.t
        samples = []
        for i in range(n + 1):
            u = ease(i / n)
            x, y = _along(pts, u)
            tt = t0 + dur * i / n
            self._emit(tt, "d" if i == 0 else "m", 0, x, y)
            samples.append([round(tt, 1), *[round(v, 1) for v in self.panel(x, y)]])
        end = t0 + dur + hold_end
        self._emit(end, "u", 0, *_along(pts, 1.0))
        self.log.append({"t": t0, "type": "drag", "dur": dur + hold_end, "fingers": [samples], "label": label})
        self.t = end
        return self

    def pinch(self, cx, cy, r0, r1, dur, angle=-35, drift=(0, 0), rot=0, ease=ease_in_out, label=None):
        """Two fingers around focal point (cx,cy), radius r0 -> r1 (px)."""
        n = max(2, int(dur / 1000 * HZ))
        t0 = self.t
        f = [[], []]
        for i in range(n + 1):
            u = ease(i / n)
            r = r0 + (r1 - r0) * u
            a = math.radians(angle + rot * u)
            ox, oy = cx + drift[0] * u, cy + drift[1] * u
            p = [(ox + r * math.cos(a), oy + r * math.sin(a)), (ox - r * math.cos(a), oy - r * math.sin(a))]
            for fx, fy in p:
                if not (0 <= fx < self.w and 0 <= fy < self.h):
                    raise ValueError(f"pinch finger leaves the screen: {fx:.0f},{fy:.0f}")
            tt = t0 + dur * i / n
            for s in (0, 1):
                self._emit(tt, "d" if i == 0 else "m", s, *p[s])
                f[s].append([round(tt, 1), *[round(v, 1) for v in self.panel(*p[s])]])
        end = t0 + dur + 50
        for s in (0, 1):
            self._emit(end, "u", s, 0, 0)
        self.log.append({"t": t0, "type": "pinch", "dur": dur + 50, "fingers": f, "focal": self.panel(cx, cy), "label": label})
        self.t = end
        return self

    def double_tap(self, x, y, label=None):
        t0 = self.t
        self._emit(t0, "d", 0, x, y); self._emit(t0 + 60, "u", 0, x, y)
        self._emit(t0 + 160, "d", 0, x, y); self._emit(t0 + 220, "u", 0, x, y)
        self.log.append({"t": t0, "type": "doubletap", "p": self.panel(x, y), "dur": 220, "label": label})
        self.t = t0 + 220
        return self

    def mark(self, name):
        self.log.append({"t": self.t, "type": "mark", "label": name})
        return self

    def save(self, txt_path, json_path):
        with open(txt_path, "w") as f:
            f.write("\n".join(self.lines) + "\n")
        with open(json_path, "w") as f:
            json.dump({"w": self.w, "h": self.h, "rot": self.rot, "events": self.log, "end": self.t}, f)


def _smooth(path, k=12):
    if len(path) < 3:
        return list(path)
    p = [path[0]] + list(path) + [path[-1]]
    out = []
    for i in range(1, len(p) - 2):
        p0, p1, p2, p3 = p[i - 1], p[i], p[i + 1], p[i + 2]
        for j in range(k):
            t = j / k
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * ((2 * p1[d]) + (-p0[d] + p2[d]) * t + (2 * p0[d] - 5 * p1[d] + 4 * p2[d] - p3[d]) * t2 + (-p0[d] + 3 * p1[d] - 3 * p2[d] + p3[d]) * t3) for d in (0, 1)))
    out.append(path[-1])
    return out


def _along(pts, u):
    if len(pts) == 1:
        return pts[0]
    seg = [math.dist(a, b) for a, b in zip(pts, pts[1:])]
    total = sum(seg) or 1
    target = u * total
    acc = 0
    for (a, b), s in zip(zip(pts, pts[1:]), seg):
        if acc + s >= target:
            k = (target - acc) / (s or 1)
            return (a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k)
        acc += s
    return pts[-1]


# Gboard (English, portrait 1080x2400) key centres, measured from a screenshot
_K = 1080 / 420
_ROWS = {
    "qwertyuiop": (665, [21, 64, 106, 148, 190, 232, 274, 316, 358, 398]),
    "asdfghjkl": (727, [43, 85, 127, 169, 211, 253, 295, 337, 379]),
    "zxcvbnm": (790, [85, 127, 169, 211, 253, 295, 337]),
}
KEYS = {}
for letters, (y, xs) in _ROWS.items():
    for ch, x in zip(letters, xs):
        KEYS[ch] = (x * _K, y * _K)
KEYS[" "] = (230 * _K, 848 * _K)
KEYS["\b"] = (386 * _K, 790 * _K)


def type_keys(tl, text, gap=(150, 230), seed=3):
    """Tap the on-screen keyboard like a person: a varied rhythm per key."""
    import random
    rnd = random.Random(seed)
    for ch in text:
        x, y = KEYS[ch]
        tl.tap(x + rnd.uniform(-8, 8), y + rnd.uniform(-6, 6), hold=rnd.randint(55, 85), label="key")
        tl.wait(rnd.randint(*gap))
    return tl
