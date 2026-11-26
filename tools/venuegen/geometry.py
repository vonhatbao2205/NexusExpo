"""Small 2D geometry toolkit used by the venue generator (world units = metres, y points south)."""
from __future__ import annotations

import math
from dataclasses import dataclass

Point = tuple[float, float]


def r2(p: Point) -> Point:
    return (round(p[0], 2), round(p[1], 2))


def signed_area(poly: list[Point]) -> float:
    a = 0.0
    for i in range(len(poly)):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % len(poly)]
        a += x1 * y2 - x2 * y1
    return a / 2.0


def normalize(poly: list[Point]) -> list[Point]:
    """Positive shoelace area (clockwise on a y-down screen) and rounded coordinates."""
    if signed_area(poly) < 0:
        poly = list(reversed(poly))
    return [r2(p) for p in poly]


def centroid(poly: list[Point]) -> Point:
    xs = [p[0] for p in poly]
    ys = [p[1] for p in poly]
    return (sum(xs) / len(xs), sum(ys) / len(ys))


def dist(a: Point, b: Point) -> float:
    return math.hypot(a[0] - b[0], a[1] - b[1])


def point_in_poly(p: Point, poly: list[Point]) -> bool:
    x, y = p
    inside = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-12) + xi:
            inside = not inside
        j = i
    return inside


def circle(cx: float, cy: float, r: float, n: int = 32, start_deg: float = 0.0) -> list[Point]:
    return [(cx + r * math.cos(math.radians(start_deg + 360 * i / n)),
             cy + r * math.sin(math.radians(start_deg + 360 * i / n))) for i in range(n)]


def ellipse(cx: float, cy: float, rx: float, ry: float, n: int = 40) -> list[Point]:
    return [(cx + rx * math.cos(2 * math.pi * i / n), cy + ry * math.sin(2 * math.pi * i / n)) for i in range(n)]


def annular_sector(cx: float, cy: float, r0: float, r1: float, a0: float, a1: float, step_deg: float = 4.0) -> list[Point]:
    """Polygon of a ring sector between radii r0<r1 and angles a0<a1 (degrees)."""
    n = max(2, int(math.ceil((a1 - a0) / step_deg)) + 1)
    outer = [(cx + r1 * math.cos(math.radians(a0 + (a1 - a0) * i / (n - 1))),
              cy + r1 * math.sin(math.radians(a0 + (a1 - a0) * i / (n - 1)))) for i in range(n)]
    inner = [(cx + r0 * math.cos(math.radians(a1 - (a1 - a0) * i / (n - 1))),
              cy + r0 * math.sin(math.radians(a1 - (a1 - a0) * i / (n - 1)))) for i in range(n)]
    return outer + inner


def rounded_rect(x0: float, y0: float, x1: float, y1: float, r: float, seg: int = 5) -> list[Point]:
    pts: list[Point] = []
    corners = [(x1 - r, y0 + r, -90), (x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90), (x0 + r, y0 + r, 180)]
    for cx, cy, start in corners:
        for i in range(seg + 1):
            a = math.radians(start + 90 * i / seg)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def chamfer_rect(x0: float, y0: float, x1: float, y1: float, c: float) -> list[Point]:
    return [(x0 + c, y0), (x1 - c, y0), (x1, y0 + c), (x1, y1 - c), (x1 - c, y1), (x0 + c, y1), (x0, y1 - c), (x0, y0 + c)]


def stadium(cx: float, cy: float, length: float, radius: float, n: int = 14) -> list[Point]:
    """Horizontal stadium (rectangle with semicircular ends) centred at (cx, cy) in local coords."""
    half = length / 2 - radius
    pts: list[Point] = []
    for i in range(n + 1):
        a = math.radians(-90 + 180 * i / n)
        pts.append((cx + half + radius * math.cos(a), cy + radius * math.sin(a)))
    for i in range(n + 1):
        a = math.radians(90 + 180 * i / n)
        pts.append((cx - half + radius * math.cos(a), cy + radius * math.sin(a)))
    return pts


@dataclass(frozen=True)
class Frame:
    """Local frame of a district hall: `u` runs along the hall's front (tangential), `v` runs inward (radial).

    The origin is the middle of the hall's front wall, which faces the central ring.
    """

    ox: float
    oy: float
    angle_deg: float  # direction of +v (pointing away from the ring centre)

    def to_world(self, u: float, v: float) -> Point:
        a = math.radians(self.angle_deg)
        er = (math.cos(a), math.sin(a))
        et = (-math.sin(a), math.cos(a))
        return (self.ox + u * et[0] + v * er[0], self.oy + u * et[1] + v * er[1])

    def poly(self, local: list[Point]) -> list[Point]:
        return [self.to_world(u, v) for (u, v) in local]


def rect(u0: float, v0: float, u1: float, v1: float) -> list[Point]:
    return [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]


def parallelogram(u0: float, v0: float, w: float, d: float, skew: float) -> list[Point]:
    return [(u0 + skew, v0), (u0 + w + skew, v0), (u0 + w, v0 + d), (u0, v0 + d)]


def round_corners(poly: list[Point], r: float, seg: int = 4) -> list[Point]:
    """Rounds every corner of a convex polygon with an arc of radius ``r`` (clamped to half the shorter edge)."""
    n = len(poly)
    out: list[Point] = []
    for i in range(n):
        p0, p1, p2 = poly[i - 1], poly[i], poly[(i + 1) % n]
        a = (p0[0] - p1[0], p0[1] - p1[1])
        b = (p2[0] - p1[0], p2[1] - p1[1])
        la, lb = math.hypot(*a), math.hypot(*b)
        a, b = (a[0] / la, a[1] / la), (b[0] / lb, b[1] / lb)
        half_angle = math.acos(max(-1.0, min(1.0, a[0] * b[0] + a[1] * b[1]))) / 2
        rr = min(r, la / 2 * math.tan(half_angle), lb / 2 * math.tan(half_angle))
        d = rr / math.tan(half_angle)                     # distance from the corner to the tangent points
        t0 = (p1[0] + a[0] * d, p1[1] + a[1] * d)
        t1 = (p1[0] + b[0] * d, p1[1] + b[1] * d)
        bis = (a[0] + b[0], a[1] + b[1])
        lbis = math.hypot(*bis)
        c = (p1[0] + bis[0] / lbis * rr / math.sin(half_angle), p1[1] + bis[1] / lbis * rr / math.sin(half_angle))
        s0 = math.atan2(t0[1] - c[1], t0[0] - c[0])
        s1 = math.atan2(t1[1] - c[1], t1[0] - c[0])
        sweep = (s1 - s0 + math.pi) % (2 * math.pi) - math.pi
        for k in range(seg + 1):
            s = s0 + sweep * k / seg
            out.append((c[0] + rr * math.cos(s), c[1] + rr * math.sin(s)))
    return out


def chamfer_corners(poly: list[Point], c: float) -> list[Point]:
    """Cuts every corner of a polygon by ``c`` along both edges."""
    n = len(poly)
    out: list[Point] = []
    for i in range(n):
        p0, p1, p2 = poly[i - 1], poly[i], poly[(i + 1) % n]
        for q in (p0, p2):
            d = dist(p1, q)
            out.append((p1[0] + (q[0] - p1[0]) * c / d, p1[1] + (q[1] - p1[1]) * c / d))
    return out


def segment_crosses(a: Point, b: Point, poly: list[Point], samples: int = 12) -> bool:
    """True when the open segment a→b passes through the interior of ``poly`` (sampled)."""
    for k in range(1, samples):
        t = k / samples
        if point_in_poly((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t), poly):
            return True
    return False
