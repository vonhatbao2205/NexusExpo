#!/usr/bin/env python3
"""NEXUS EXPO 2026 — venue generator.

Builds the complete mock data set consumed by the app (geometry of both levels, interactive
objects, scenery, navigation graph, exhibitors, sessions, speakers, meeting-room baseline) and
writes it to `app/src/main/assets/venue/nexus_expo_2026.json`.

Run:  python3 -I tools/venuegen/generate.py [--preview out.svg]
The output is deterministic (fixed random seed) so the data set can be regenerated at any time.

Plan (world metres, x east, y south, angles clockwise from east):

* **Hub.** The Core keynote dome sits in the middle of a paved plaza. Around it runs the covered
  promenade under the Nexus Ring, an elevated timber deck whose top is the Summit Level (L2).
* **Petals.** Six district halls of identical trapezoid shape face the hub, like the themed districts
  around Al Wasl Plaza at Expo 2020 Dubai. One envelope for every hall keeps spacing and alignment
  consistent; each district keeps its identity through its interior and its colour.
* **Spokes.** Between two halls runs a straight court with one job: arrival, food, lounge + charging or
  care + north gate. Courts are mirror-symmetric about the arrival axis, so the east and west halves of
  the plan offer the same services at the same places.
* **Summit Level.** One ring deck (conference rooms, studios, Summit Hall) with six skybridges that run
  above the courts and carry the Launchpad startup pods.
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from geometry import (Frame, annular_sector, centroid, chamfer_corners, circle, dist, normalize,  # noqa: E402
                      parallelogram, point_in_poly, r2, rect, round_corners, rounded_rect, segment_crosses,
                      stadium)
import content_fallback  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/assets/venue/nexus_expo_2026.json"
CONTENT_DIR = Path(__file__).resolve().parent / "content"

SEED = 20261210
# The first published data set scattered scenery trees with this generator before any content was drawn.
# Those draws are skipped so that availability, seat counts, demo slots and room schedules stay identical
# to the published Supabase seed and to the plans visitors have already saved.
PUBLISHED_LAYOUT_DRAWS = 1436
rng = random.Random(SEED)
for _ in range(PUBLISHED_LAYOUT_DRAWS):
    rng.random()

CX, CY = 210.0, 225.0          # centre of The Core
L1, L2 = 1, 2

# hub
CORE_R = 22.0                  # keynote dome
PLAZA_R = 28.0                 # Core Plaza around the dome
PROMENADE_R = 48.0             # outer edge of the covered promenade
RING_NODE_R = 38.0             # walking line of the promenade
DECK_R0, DECK_R1 = 24.0, 60.0  # the Ring deck = Summit Level
LIFT_R = 24.4

# halls: trapezoids whose side walls run parallel-ish to the courts
HALL_R = 62.0                  # distance from the centre to a hall's front wall
HALL_D = 64.0                  # depth
HALL_F = 24.0                  # half-width of the front wall
HALL_K = math.tan(math.radians(18))   # flare: half-width grows by K per metre of depth
SPINE = 3.0                    # half-width of each hall's central aisle
SIDE_AISLE = 3.0               # aisle along the side walls
SITE_APOTHEM = HALL_R + HALL_D + 10.0
COURT_END = 144.0              # where each court meets the edge of the grounds

DISTRICTS = [
    # key, angle (hall axis), id-prefix, code letter. The list order is the content order (do not reorder).
    ("ROBOTICS", 60, "ROB", "R"),
    ("DIGITAL_ARTS", 180, "ART", "A"),
    ("GREEN", 300, "GRN", "E"),
    ("MOBILITY", 0, "MOB", "M"),
    ("GAMING", 120, "GAM", "G"),
    ("SPACE", 240, "SPC", "S"),
]
# Pavilion numbers of the first published plan. Content is handed out pavilions first, so keeping these
# numbers keeps every EX-<booth id> on the same company, logo and demo programme.
PUBLISHED_PAVILIONS = {"ROBOTICS": [5, 10, 35, 36], "DIGITAL_ARTS": [29, 30], "GREEN": [22, 23],
                       "MOBILITY": [20, 21, 22], "GAMING": [29, 30], "SPACE": [31, 32]}

POD_THEMES = ["SPACE", "ROBOTICS", "GAMING", "DIGITAL_ARTS", "MOBILITY", "GREEN"]

ARRIVAL, NORTH = 90, 270
COURTS = {   # spoke angle -> job
    ARRIVAL: "ARRIVAL", 30: "FOOD", 150: "FOOD", 330: "LOUNGE", 210: "LOUNGE", NORTH: "CARE",
}

ZONE_META = {
    "CORE": dict(name="Nexus Ring", short="Ring", color="#C08A3E", level=L1,
                 tagline="The beating heart of the expo",
                 description="The covered promenade under the timber Ring links The Core, every district hall and every court. "
                             "Walk the Ring and you pass all six front doors.",
                 inspired=[dict(event="Expo 2025 Osaka, Kansai", city="Osaka", venue="Yumeshima — Grand Ring",
                                borrowed="An elevated timber ring you can walk under and on top of: the promenade below, the Summit Level above."),
                           dict(event="Expo 2020 Dubai", city="Dubai", venue="Al Wasl Plaza",
                                borrowed="Themed districts arranged as petals around one central plaza, so every district is the same short walk from the hub.")]),
    "SPACE": dict(name="Space Frontier", short="Space", color="#4C6FFF", level=L1,
                  tagline="Launch systems, satellites and life beyond orbit",
                  description="The quiet north-west hall. Booths frame the Orbital Plaza; two observatory domes and the Planetarium close the hall.",
                  inspired=[dict(event="Paris Air Show", city="Paris", venue="Paris–Le Bourget",
                                 borrowed="Flagship hardware displayed in free-standing pavilions next to the main hall.")]),
    "ROBOTICS": dict(name="Robotics Works", short="Robotics", color="#F26B1D", level=L1,
                     tagline="Machines that build, move and care",
                     description="First hall on the right of the Main Avenue: a numbered grid of stands around a robot test lane, closed by the caged Robot Arena.",
                     inspired=[dict(event="Hannover Messe", city="Hannover", venue="Deutsche Messe exhibition grounds",
                                    borrowed="Modular stands on a numbered grid so any booth can be found by row and column."),
                               dict(event="World Robot Conference", city="Beijing", venue="Beijing Etrong International Exhibition Center",
                                    borrowed="A central competition arena surrounded by exhibitor demos.")]),
    "GAMING": dict(name="Game Arena", short="Gaming", color="#E0218A", level=L1,
                   tagline="Play first, ask questions later",
                   description="First hall on the left of the Main Avenue, where the crowds are. The 800-seat Nexus Arena stands in the middle of a dark hall.",
                   inspired=[dict(event="gamescom", city="Cologne", venue="Koelnmesse",
                                  borrowed="Halls grouped by genre, with an exhibitor search tied directly to the hall plan."),
                             dict(event="Tokyo Game Show", city="Chiba", venue="Makuhari Messe",
                                  borrowed="Big-screen stages at the centre of the hall that pull visitors through every aisle.")]),
    "DIGITAL_ARTS": dict(name="Digital Arts Gallery", short="Digital Arts", color="#8A5CF6", level=L1,
                         tagline="Art that listens, glows and reacts",
                         description="Angled gallery walls under a saw-tooth roof lead to the Prism Dome. It sits between Game Arena and Space Frontier, the other hall with a dome.",
                         inspired=[dict(event="Ars Electronica Festival", city="Linz", venue="POSTCITY & Ars Electronica Center",
                                        borrowed="Works staged as a walk-through gallery with a dome for full-surround projection.")]),
    "MOBILITY": dict(name="Future Mobility", short="Mobility", color="#0BA5A0", level=L1,
                     tagline="Everything that moves people and goods",
                     description="Next to Robotics Works (autonomy) and Green Future (clean transport). Vehicle showcases sit inside a live indoor test track, watched from the Grandstand.",
                     inspired=[dict(event="IAA Mobility", city="Munich", venue="Messe München",
                                    borrowed="Vehicles shown in motion on a demo track instead of on static plinths."),
                               dict(event="Japan Mobility Show", city="Tokyo", venue="Tokyo Big Sight",
                                    borrowed="Concept pavilions arranged as an island you can walk all the way around.")]),
    "GREEN": dict(name="Green Future", short="Green", color="#2E9E5B", level=L1,
                  tagline="Clean energy, circular cities, living materials",
                  description="The calm north-east hall and the only green on the plan: curved timber stands ring an indoor garden and pond, opening onto the Green Amphitheatre.",
                  inspired=[dict(event="Expo 2020 Dubai", city="Dubai", venue="Sustainability District (Terra)",
                                 borrowed="Exhibits wrapped around a planted courtyard so the building itself is part of the story.")]),
    "CONFERENCE": dict(name="Summit Level", short="Summit", color="#5B6B8C", level=L2,
                       tagline="Talks, workshops and meetings on top of the Ring",
                       description="The deck of the Ring: Summit Hall, four workshop studios, twelve bookable meeting rooms and the press centre. "
                                   "The grand escalators at the end of the Main Avenue arrive at Summit Registration.",
                       inspired=[dict(event="Web Summit", city="Lisbon", venue="MEO Arena & FIL",
                                      borrowed="Conference stages kept one level apart from the expo floor, with meeting rooms bookable from the app.")]),
    "LAUNCHPAD": dict(name="Launchpad Skybridges", short="Launchpad", color="#E3A008", level=L2,
                      tagline="Early-stage startups on six skybridges",
                      description="Six skybridges run from the Ring deck above the courts. Each one hosts the startups of the district beside it and ends with stairs down into its court.",
                      inspired=[dict(event="CES — Eureka Park", city="Las Vegas", venue="Venetian Expo",
                                     borrowed="A dedicated area of small, identical pods where startups pitch side by side.")]),
}

# ───────────────────────────── builder ─────────────────────────────


class Builder:
    def __init__(self) -> None:
        self.objects: list[dict] = []
        self.decor: list[dict] = []
        self.nodes: list[dict] = []
        self.edges: set[tuple[int, int, bool]] = set()
        self._node_index: dict[tuple[int, int, int], int] = {}

    # nav graph -------------------------------------------------------
    def node(self, p: tuple[float, float], level: int, kind: str = "WALKWAY") -> int:
        key = (round(p[0] * 2), round(p[1] * 2), level)
        if key in self._node_index:
            return self._node_index[key]
        nid = len(self.nodes)
        self.nodes.append(dict(id=nid, x=round(p[0], 2), y=round(p[1], 2), levelId=level, kind=kind))
        self._node_index[key] = nid
        return nid

    def edge(self, a: int, b: int, step_free: bool = True) -> None:
        if a == b:
            return
        lo, hi = min(a, b), max(a, b)
        self.edges.add((lo, hi, step_free))

    def chain(self, ids: list[int]) -> None:
        for a, b in zip(ids, ids[1:]):
            self.edge(a, b)

    def xy(self, nid: int) -> tuple[float, float]:
        return self.nodes[nid]["x"], self.nodes[nid]["y"]

    def nearest_node(self, p: tuple[float, float], level: int, among: list[int] | None = None) -> int:
        pool = among if among is not None else [n["id"] for n in self.nodes if n["levelId"] == level]
        return min(pool, key=lambda i: dist(p, self.xy(i)))

    # scenery -----------------------------------------------------------
    def add_decor(self, kind: str, level: int, pts: list, height: float = 0.0, radius: float = 0.0,
                  zone: str | None = None, label: str | None = None, keep_order: bool = False) -> None:
        points = [r2(p) for p in pts] if keep_order else (normalize(pts) if len(pts) >= 3 else [r2(p) for p in pts])
        self.decor.append(dict(kind=kind, levelId=level, points=[dict(x=p[0], y=p[1]) for p in points],
                               height=height, radius=radius, zoneId=zone, label=label))

    # interactive objects ------------------------------------------------
    def add_object(self, oid: str, code: str, kind: str, level: int, zone: str, name: str, poly: list,
                   height: float, shape: str = "BOX", entrance: tuple[float, float] | None = None,
                   nav_pool: list[int] | None = None, **extra) -> dict:
        poly = normalize(poly)
        c = centroid(poly)
        ent = entrance if entrance is not None else c
        nav = self.nearest_node(ent, level, nav_pool)
        obj = dict(id=oid, code=code, kind=kind, levelId=level, zoneId=zone, name=name,
                   footprint=[dict(x=p[0], y=p[1]) for p in poly], height=height, shape=shape,
                   entrance=dict(x=round(ent[0], 2), y=round(ent[1], 2)), navNodeId=nav)
        obj.update({k: v for k, v in extra.items() if v is not None})
        self.objects.append(obj)
        return obj


B = Builder()


def polar(r: float, deg: float) -> tuple[float, float]:
    return (CX + r * math.cos(math.radians(deg)), CY + r * math.sin(math.radians(deg)))


def hall_frame(angle: float) -> Frame:
    ox, oy = polar(HALL_R, angle)
    return Frame(ox, oy, angle)


def spoke(angle: float) -> Frame:
    """Frame of a court: u = lateral offset t (positive = clockwise side), v = distance s from the centre."""
    return Frame(CX, CY, angle)


# ───────────────────────────── hall layouts ─────────────────────────────
# Every hall uses the same trapezoid envelope in its local frame: u runs along the front wall (to the right of
# a visitor walking in), v runs inward from the front wall (0) to the back wall (HALL_D). Booths are numbered
# front-to-back by explicit row, then left-to-right, so "R14" is always further in than "R07".


def half(v: float) -> float:
    """Half-width of the hall interior at depth v."""
    return HALL_F + HALL_K * v


def edge(v: float) -> float:
    """Outer limit for stands at depth v (leaves the side aisle free)."""
    return half(v) - SIDE_AISLE


def envelope() -> list:
    return [(-HALL_F, 0), (HALL_F, 0), (half(HALL_D), HALL_D), (-half(HALL_D), HALL_D)]


class Layout:
    """Interior of one hall: stands, the district stage, aisles for the walking graph and scenery."""

    def __init__(self, outline: list) -> None:
        self.outline = outline
        self.booths: list[dict] = []
        self.stage: tuple | None = None
        self.rows_v: list[float] = []       # cross aisles
        self.lanes_u: list[float] = []      # extra lane offsets (positive values, mirrored)
        self.loops: list[list] = []         # extra walking loops (local polylines, closed)
        self.links: list[tuple] = []        # extra walking segments (local)
        self.side_door_v = 0.0
        self.extras: list[tuple] = []

    def booth(self, poly, row, kind="BOOTH", shape="BOX", h=3.2) -> None:
        self.booths.append(dict(poly=poly, row=row, kind=kind, shape=shape, height=h))

    def row(self, u0, u1, v0, v1, n, row, gap=0.35, **kw) -> None:
        """n equal stands between u0 and u1."""
        w = (u1 - u0) / n
        for i in range(n):
            self.booth(rect(u0 + i * w + gap, v0 + gap, u0 + (i + 1) * w - gap, v1 - gap), row, **kw)

    def pair(self, v0, v1, n, row, inner=SPINE, outer=None, **kw) -> None:
        """n stands on each side of the spine, from the spine aisle to the side aisle (measured at v0)."""
        e = outer if outer is not None else edge(v0)
        self.row(-e, -inner, v0, v1, n, row, **kw)
        self.row(inner, e, v0, v1, n, row, **kw)

    def block(self, v0, v1, n, row, **kw) -> None:
        """Back-to-back stands: two rows that share the band [v0, v1]."""
        e = kw.pop("outer", None) or edge(v0)
        mid = (v0 + v1) / 2
        self.pair(v0, mid, n, row, outer=e, **kw)
        self.pair(mid, v1, n, row + 1, outer=e, **kw)

    def gallery(self, u0, u1, v0, v1, n, row, skew, gap=0.4, **kw) -> None:
        """Parallelogram stands (angled gallery walls); the skew stays inside each stand's cell."""
        w = (u1 - u0) / n
        for i in range(n):
            x0 = u0 + i * w + gap + max(0.0, -skew)
            self.booth(parallelogram(x0, v0 + gap, w - 2 * gap - abs(skew), v1 - v0 - 2 * gap, skew), row, **kw)


def layout_robotics() -> Layout:
    L = Layout(chamfer_corners(envelope(), 5))
    # row 1: four stands flanking the robot welcome plaza at the door
    L.row(-edge(5), -9, 5, 10, 2, 1)
    L.row(9, edge(5), 5, 10, 2, 1)
    # row 2: corner pavilions and four stands between them
    e = edge(13)
    L.booth(rect(-e, 13.4, -e + 10, 21.6), 2, kind="PAVILION", h=6.0)
    L.row(-e + 10.6, -SPINE, 13, 18.5, 2, 2)
    L.row(SPINE, e - 10.6, 13, 18.5, 2, 2)
    L.booth(rect(e - 10, 13.4, e, 21.6), 2, kind="PAVILION", h=6.0)
    L.block(25, 35, 4, 3)                    # rows 3–4: modular grid
    L.pair(38, 44, 4, 5, h=3.4)              # row 5 faces the arena
    e = edge(49)
    L.booth(rect(-e, 49.4, -e + 13.6, 61.6), 6, kind="PAVILION", h=5.0)
    L.booth(rect(e - 13.6, 49.4, e, 61.6), 6, kind="PAVILION", h=5.0)
    L.stage = (rect(-15, 49, 15, 62), "Robot Arena", "ARENA", 4.5, 300)
    L.rows_v = [2.5, 11.5, 23.3, 36.5, 46.5]
    L.lanes_u = [16.0]
    L.side_door_v = 23.3
    L.extras = [("PLAZA", rect(-SPINE + 0.6, 19, SPINE - 0.6, 48.5), 0.0, "Robot test lane")]
    return L


def layout_gaming() -> Layout:
    L = Layout(envelope())
    L.block(5, 15, 3, 1, h=4.0)                       # rows 1–2 at the door
    for row, (v0, v1) in ((3, (19, 29)), (5, (32, 42))):  # stand blocks either side of the arena
        L.block(v0, v1, 2, row, inner=17.0, h=4.0)
    e = edge(51)
    L.booth(rect(-e, 51.4, -e + 14.6, 62.4), 7, kind="PAVILION", h=7.0)   # streaming studios
    L.booth(rect(e - 14.6, 51.4, e, 62.4), 7, kind="PAVILION", h=7.0)
    L.stage = (circle(0, 33, 13.5, 8, 22.5), "Nexus Arena", "ARENA", 7.0, 800)
    L.rows_v = [2.5, 17, 30.5, 45.5, 49.5]
    L.lanes_u = [15.2]
    L.side_door_v = 30.5
    L.extras = [("PLAZA", rect(-20, 51.5, 20, 62.5), 0.0, "Fan zone"),
                ("SCREEN", [(-9, 17.6), (9, 17.6)], 6.0, None), ("SCREEN", [(-9, 49.2), (9, 49.2)], 6.0, None)]
    return L


def layout_space() -> Layout:
    L = Layout(chamfer_corners(envelope(), 3))
    L.block(5, 15, 3, 1, h=3.4)
    L.block(18, 28, 2, 3, inner=12.0, h=3.4)               # stands framing the Orbital Plaza
    L.block(31, 41, 2, 5, inner=12.0, h=3.4)
    L.pair(44, 49, 1, 7, inner=14.0, outer=23.0, h=3.4)
    L.booth(circle(-31, 56, 6.2, 20), 8, kind="PAVILION", shape="DOME", h=8.0)   # observatory domes
    L.booth(circle(31, 56, 6.2, 20), 8, kind="PAVILION", shape="DOME", h=8.0)
    L.stage = (circle(0, 54.5, 9.2, 24), "Planetarium", "DOME", 12.0, 220)
    L.rows_v = [2.5, 16.5, 29.5, 42.5]
    L.lanes_u = [10.5]
    L.side_door_v = 29.5
    L.extras = [("PLAZA", circle(0, 29.5, 8.5, 28), 0.0, "Orbital Plaza")]
    return L


def layout_digital_arts() -> Layout:
    L = Layout(envelope())
    for row, (v0, v1, n, inner) in enumerate([(6, 13, 3, SPINE), (17, 24, 3, SPINE), (28, 35, 4, SPINE), (39, 46, 4, 11.0)], start=1):
        skew = 1.6 if row % 2 else -1.6
        e = edge(v0)
        L.gallery(-e, -inner, v0, v1, n, row, -skew, shape="GALLERY", h=4.2)    # mirrored about the spine
        L.gallery(inner, e, v0, v1, n, row, skew, shape="GALLERY", h=4.2)
    e = edge(51)
    L.booth(rect(-e, 51.4, -e + 14, 62), 5, kind="PAVILION", shape="GALLERY", h=6.5)
    L.booth(rect(e - 14, 51.4, e, 62), 5, kind="PAVILION", shape="GALLERY", h=6.5)
    L.stage = (circle(0, 54.5, 9.5, 6, 30), "Prism Dome", "DOME", 10.0, 180)
    L.rows_v = [3, 15, 26, 37, 48.5]
    L.lanes_u = [14.0]
    L.side_door_v = 26
    L.extras = [("ROOF", [(-half(v), v), (half(v), v)], 0.0, None) for v in (15, 26, 37)]
    return L


def layout_mobility() -> Layout:
    L = Layout(round_corners(envelope(), 10, 4))
    L.block(4, 15, 3, 1, h=3.6)                                   # rows 1–2: suppliers at the door
    L.pair(18, 23, 2, 3, outer=15.0, h=3.6)                       # row 3: in front of the track
    for row, (v0, v1) in ((4, (24, 30)), (6, (45, 51))):           # trackside stands
        e = edge(v0)
        L.booth(rect(-e, v0, -e + 6.5, v1), row, h=3.6)
        L.booth(rect(e - 6.5, v0, e, v1), row, h=3.6)
    e = edge(34)
    L.booth(rect(-e, 34, -e + 6.5, 40), 5, h=3.6)
    for u in (-10, 0, 10):                                          # vehicle showcases on the infield
        L.booth(rect(u - 3.5, 34, u + 3.5, 40), 5, kind="PAVILION", shape="PODIUM", h=2.4)
    L.booth(rect(e - 6.5, 34, e, 40), 5, h=3.6)
    L.row(-34, -19, 53, 60, 2, 7, h=3.6)                           # beside the Grandstand
    L.row(19, 34, 53, 60, 2, 7, h=3.6)
    L.stage = (rect(-16, 53, 16, 61), "Grandstand", "PODIUM", 5.0, 400)
    L.rows_v = [2, 16.5, 31, 42.5, 52]
    L.lanes_u = [17.0]
    L.side_door_v = 42.5
    L.extras = [("TRACK", stadium(0, 38, 42, 10), 0.0, "Test Track")]
    return L


def layout_green() -> Layout:
    L = Layout(round_corners(envelope(), 16, 5))
    gc = (0.0, 30.0)

    def sector(r0, r1, a0, a1):
        return annular_sector(gc[0], gc[1], r0, r1, a0, a1, 3)

    def row_of(poly):
        return 1 + round(centroid(poly)[1] / 6)

    # garden ring: gaps toward the door (270°) and toward the amphitheatre (90°)
    for a0, a1 in ((-65, -22.3), (-21.3, 21.3), (22.3, 65)):
        for lo, hi in ((a0, a1), (180 - a1, 180 - a0)):
            p = sector(10.0, 14.0, lo + 0.5, hi - 0.5)
            L.booth(p, row_of(p), h=3.0)
    for a0, a1 in ((-62, -32), (-31, 0), (1, 31), (32, 62)):
        for lo, hi in ((a0, a1), (180 - a1, 180 - a0)):
            p = sector(17.0, 21.0, lo + 0.6, hi - 0.6)
            L.booth(p, row_of(p), h=3.0)
    for v0 in (24, 32, 40):                                          # stands along the side walls
        e = edge(v0)
        for p in (rect(-e, v0 + 0.3, -e + 5.5, v0 + 5.7), rect(e - 5.5, v0 + 0.3, e, v0 + 5.7)):
            L.booth(p, row_of(p), h=3.0)
    island = circle(gc[0], gc[1], 2.4, 16)                           # the Living Lab on the pond's island
    L.booth(island, row_of(island), shape="CYLINDER", h=3.0)
    e = edge(52)
    L.booth(rect(-e + 4, 52, -e + 19, 62), 99, kind="PAVILION", h=6.0)
    L.booth(rect(e - 19, 52, e - 4, 62), 99, kind="PAVILION", h=6.0)
    L.stage = (annular_sector(0, 64, 3, 12, 180, 360, 10), "Green Amphitheatre", "PODIUM", 2.0, 350)
    L.rows_v = [2.5, 48.5]
    L.side_door_v = 30.0
    L.loops = [circle(gc[0], gc[1], 15.5, 12, -90), circle(gc[0], gc[1], 23.0, 16, -90)]
    side = half(gc[1]) - 1.5
    L.links = [((0, 2.5), (0, gc[1] - 23)), ((0, gc[1] - 23), (0, gc[1] - 15.5)), ((0, gc[1] + 15.5), (0, gc[1] + 23)),
               ((0, gc[1] + 23), (0, 48.5)), ((23, gc[1]), (side, gc[1])), ((-23, gc[1]), (-side, gc[1]))]
    L.extras = [("LAWN", circle(gc[0], gc[1], 8.8, 32), 0.0, "Indoor garden"),
                ("WATER", circle(gc[0], gc[1], 4.8, 28), 0.0, None),
                ("TREE", [(gc[0] - 6.0, gc[1] - 5.0)], 1.5, None), ("TREE", [(gc[0] + 6.2, gc[1] - 4.6)], 1.3, None),
                ("TREE", [(gc[0] - 5.8, gc[1] + 5.4)], 1.2, None), ("TREE", [(gc[0] + 6.0, gc[1] + 5.0)], 1.4, None)]
    return L


LAYOUTS = {"ROBOTICS": layout_robotics, "GAMING": layout_gaming, "SPACE": layout_space,
           "DIGITAL_ARTS": layout_digital_arts, "MOBILITY": layout_mobility, "GREEN": layout_green}

# ───────────────────────────── level 1 ─────────────────────────────

ring_nodes: dict[int, int] = {}
court_nodes: dict[int, list[int]] = {}
side_doors: dict[int, list[int]] = {}         # court angle -> hall side doors opening onto it
booth_slots: dict[str, list[dict]] = {}
stage_objects: dict[str, dict] = {}

SERVICE_CODES = dict(INFO="i", FOOD="F", LOUNGE="L", RESTROOM="WC", FIRST_AID="+", ENTRANCE="Gate ", CHARGING="⚡",
                     ELEVATOR="EV", ESCALATOR="ES", CLOAKROOM="CL")
SERVICE_DESC = dict(
    INFO="Maps, lost & found, accessibility help and badge reprints.",
    FOOD="Hot food, coffee and vegetarian options. Card and QR payments only.",
    LOUNGE="Quiet seating, Wi-Fi 7 and power at every seat.",
    RESTROOM="Accessible restrooms, baby-changing room and refill station.",
    FIRST_AID="Medical team on duty from opening until 30 minutes after close.",
    ENTRANCE="Badge scan, bag check and the shuttle stop.",
    CHARGING="Free fast-charging lockers for phones and laptops.",
    ELEVATOR="Step-free lift between the Expo Floor and the Summit Level.",
    ESCALATOR="Escalator between the Expo Floor and the Summit Level.",
    CLOAKROOM="Coats, luggage and large bags, free of charge until closing.",
)

# Vertical circulation sits where the spokes meet the Ring: the grand escalators at the end of the Main Avenue,
# lifts at the food courts (the busiest step-free spots) and at the north court.
LIFTS = [("EV1", 30), ("EV2", 150), ("EV3", NORTH)]
ESCALATORS = [("ES1", -6.5), ("ES2", 6.5)]     # lateral offsets on the arrival axis
ESCALATOR_S = (35.0, 45.0)


def to_court(c: float, p: tuple[float, float]) -> tuple[float, float]:
    """World point -> (t, s) in the frame of the court at angle c."""
    a = math.radians(c)
    dx, dy = p[0] - CX, p[1] - CY
    return dx * -math.sin(a) + dy * math.cos(a), dx * math.cos(a) + dy * math.sin(a)


def court_wall(c: float, s: float) -> float:
    """Distance from the court axis to the hall walls at distance s from the centre."""
    f = hall_frame(c + 30)
    t0, s0 = to_court(c, f.to_world(-HALL_F, 0))
    t1, s1 = to_court(c, f.to_world(-half(HALL_D), HALL_D))
    return t0 + (t1 - t0) * (s - s0) / (s1 - s0)


def court_box(c: float, s0: float, s1: float, side: int, inner: float, margin: float = 1.6) -> list:
    """A building on one side of a court's walkway, aligned with the court and clear of both hall walls."""
    outer = court_wall(c, s0) - margin
    t0, t1 = (inner, outer) if side > 0 else (-outer, -inner)
    return spoke(c).poly(rect(t0, s0, t1, s1))


def build_hub() -> None:
    B.add_decor("PLAZA", L1, circle(CX, CY, PLAZA_R, 64), label="Core Plaza")
    B.add_decor("CORRIDOR", L1, annular_sector(CX, CY, PLAZA_R, PROMENADE_R, 0, 360, 4), label="Ring Promenade")
    for deg in range(0, 360, 15):
        ring_nodes[deg] = B.node(polar(RING_NODE_R, deg), L1)
    degs = sorted(ring_nodes)
    for i, d in enumerate(degs):
        B.edge(ring_nodes[d], ring_nodes[degs[(i + 1) % len(degs)]])
    core_doors = []
    for deg in (90, 270, 0, 180):
        door = B.node(polar(CORE_R + 1.5, deg), L1, "DOOR")
        B.edge(door, ring_nodes[deg % 360])
        core_doors.append(door)
    core = B.add_object("CORE-HALL", "CORE", "HALL", L1, "CORE", "The Core", circle(CX, CY, CORE_R, 40), 18.0, "DOME",
                        entrance=polar(CORE_R + 1.5, 90), nav_pool=core_doors, capacity=1200,
                        description="The 1,200-seat keynote dome at the centre of the Ring. Keynotes by day, the Night at NEXUS show after dark.",
                        tags=["keynote", "show", "main stage"])
    stage_objects["CORE"] = core
    # the rim of the elevated timber Ring (its deck is the Summit Level)
    B.add_decor("RING", L1, annular_sector(CX, CY, DECK_R1 - 5.5, DECK_R1, 0, 360, 3), height=8.0, label="Nexus Ring")


def lane_point(outline: list, u: float, v: float) -> tuple[float, float]:
    """Pulls a side-lane point inside rounded or chamfered hall corners."""
    while not point_in_poly((u, v), outline) and abs(u) > 1:
        u -= math.copysign(0.5, u)
    return (u, v)


def build_halls() -> None:
    for key, angle, prefix, code in DISTRICTS:
        f = hall_frame(angle)
        L = LAYOUTS[key]()
        B.add_decor("FLOOR", L1, f.poly(L.outline), height=0.5, zone=key)
        blockers = [b["poly"] for b in L.booths] + [L.stage[0]]
        # walking lanes: cross aisles, side aisles, the spine and any loops, minus segments that cut a stand
        rows = L.rows_v
        side_vs = sorted(set(rows + [L.side_door_v]))
        lanes_u = sorted(L.lanes_u)
        segments: list[tuple] = []
        for v in rows:
            us = [-(half(v) - 1.5)] + [-u for u in reversed(lanes_u)] + [0.0] + lanes_u + [half(v) - 1.5]
            pts = [lane_point(L.outline, u, v) for u in us]
            segments += list(zip(pts, pts[1:]))
        for sgn in (-1, 1):
            pts = [lane_point(L.outline, sgn * (half(v) - 1.5), v) for v in side_vs]
            segments += list(zip(pts, pts[1:]))
        spine = [(0.0, v) for v in rows]
        segments += list(zip(spine, spine[1:]))
        for loop in L.loops:
            segments += list(zip(loop, loop[1:] + loop[:1]))
        segments += L.links
        pool: set[int] = set()
        for a, b in segments:
            if any(segment_crosses(a, b, poly, 24) for poly in blockers):
                continue
            na, nb = B.node(f.to_world(*a), L1), B.node(f.to_world(*b), L1)
            B.edge(na, nb)
            pool |= {na, nb}
        pool_list = sorted(pool)
        # front door on the hub, side doors onto both courts
        entrance = B.node(f.to_world(0, 0), L1, "DOOR")
        B.chain([ring_nodes[angle % 360], B.node(polar(HALL_R - 7, angle), L1), entrance])
        B.edge(entrance, B.nearest_node(f.to_world(0, rows[0]), L1, pool_list))
        for sgn in (-1, 1):
            v = L.side_door_v
            door = B.node(f.to_world(sgn * (half(v) + 0.4), v), L1, "DOOR")
            B.edge(door, B.nearest_node(f.to_world(*lane_point(L.outline, sgn * (half(v) - 1.5), v)), L1, pool_list))
            side_doors.setdefault((angle + 30 * sgn) % 360, []).append(door)
        for kind, pts, h, label in L.extras:
            keep = kind in ("SCREEN", "ROOF", "TRACK")
            if kind == "TREE":
                B.add_decor("TREE", L1, f.poly(pts), height=h, radius=h, zone=key)
            else:
                B.add_decor(kind, L1, f.poly(pts), height=h, zone=key, label=label, keep_order=keep)
        s_poly, s_name, s_shape, s_h, s_cap = L.stage
        stage_objects[key] = B.add_object(f"{prefix}-STAGE", f"{code}·S", "STAGE", L1, key, s_name, f.poly(s_poly), s_h,
                                          s_shape, nav_pool=pool_list, capacity=s_cap)
        # stands: front-to-back by row, then left-to-right as seen from the door
        slots = sorted(L.booths, key=lambda b: (b["row"], centroid(b["poly"])[0]))
        booth_slots[key] = []
        for n, s in enumerate(slots, start=1):
            world = f.poly(s["poly"])
            c = centroid(world)
            booth_slots[key].append(dict(poly=world, kind=s["kind"], shape=s["shape"], height=s["height"], center=c,
                                         nav=B.nearest_node(c, L1, pool_list), id=f"{prefix}-{n:02d}", code=f"{code}{n:02d}"))
        pavilions = [n for n, s in enumerate(slots, start=1) if s["kind"] == "PAVILION"]
        assert pavilions == PUBLISHED_PAVILIONS[key], f"{key}: pavilions {pavilions} moved"


def add_service(sid: str, code: str, stype: str, name: str, poly: list, h: float, pool: list[int], level: int = L1,
                zone: str = "CORE", shape: str = "BOX", entrance=None, description: str | None = None) -> None:
    B.add_object(sid, code, "SERVICE", level, zone, name, poly, h, shape, entrance=entrance, nav_pool=pool,
                 serviceType=stype, description=description or SERVICE_DESC[stype])


def build_courts() -> None:
    for c, job in COURTS.items():
        fr = spoke(c)
        w = 6.0 if job == "ARRIVAL" else 3.5
        end = COURT_END - 1
        B.add_decor("CORRIDOR", L1, fr.poly(rect(-w, PROMENADE_R - 2, w, end)), label="Main Avenue" if job == "ARRIVAL" else None)
        stations = [52, 64, 78, 92, 106, 120, 134, end - 2]
        path = [ring_nodes[c % 360]] + [B.node(fr.to_world(0, s), L1) for s in stations]
        B.chain(path)
        court_nodes[c] = path
        for door in side_doors.get(c % 360, []):
            B.edge(door, B.nearest_node(B.xy(door), L1, path))
        inner = w + 2.0
        if job == "ARRIVAL":
            build_arrival(c, path, inner, end)
        elif job == "FOOD":
            east = c == 30
            names = ("Pit Lane Diner", "Gearbox Kitchen") if east else ("Palette Café", "Respawn Food Hall")
            ids = ("SRV-FOOD-1", "SRV-FOOD-2") if east else ("SRV-FOOD-4", "SRV-FOOD-3")
            for side, sid, name in zip((-1, 1), ids, names):
                add_service(sid, "F" + sid[-1], "FOOD", name, court_box(c, 96, 114, side, inner), 4.0, path)
                B.add_decor("PLAZA", L1, court_box(c, 118, 132, side, inner - 1), label="Seating")
            wc_side = 1 if east else -1
            add_service("SRV-WC-2" if east else "SRV-WC-3", "WC2" if east else "WC3", "RESTROOM",
                        "Restrooms · East Food Court" if east else "Restrooms · West Food Court",
                        court_box(c, 74, 84, wc_side, inner), 3.0, path)
        elif job == "LOUNGE":
            east = c == 330
            lounge_side = -1 if east else 1
            add_service("SRV-LOUNGE-1" if east else "SRV-LOUNGE-2", "L1" if east else "L2", "LOUNGE",
                        "Orbit VIP Lounge" if east else "Creator Lounge", court_box(c, 94, 114, lounge_side, inner), 4.5, path)
            add_service("SRV-CHARGING-1" if east else "SRV-CHARGING-2", "⚡1" if east else "⚡2", "CHARGING",
                        "Charge Bar East" if east else "Charge Bar West", court_box(c, 96, 106, -lounge_side, inner), 3.0, path)
            add_service("SRV-WC-4" if east else "SRV-WC-5", "WC4" if east else "WC5", "RESTROOM",
                        "Restrooms · East Lounge Court" if east else "Restrooms · West Lounge Court",
                        court_box(c, 74, 84, -lounge_side, inner), 3.0, path)
            for side in (-1, 1):
                B.add_decor("PLAZA", L1, court_box(c, 118, 132, side, inner - 1), label="Quiet terrace")
        else:   # CARE: the north gate, an info point, first aid and restrooms for the far side of the Ring
            add_service("SRV-WC-6", "WC6", "RESTROOM", "Restrooms · North Court", court_box(c, 74, 84, 1, inner), 3.0, path)
            add_service("SRV-INFO-1", "i2", "INFO", "North Info Point", court_box(c, 100, 110, -1, inner), 3.0, path)
            add_service("SRV-FIRSTAID-2", "+2", "FIRST_AID", "First Aid · North Court", court_box(c, 100, 110, 1, inner), 3.0, path)
            gate = fr.poly(rect(-12, end - 8, 12, end - 3))
            add_service("SRV-ENTRANCE-1", "Gate 2", "ENTRANCE", "North Gate", gate, 5.0, path, entrance=fr.to_world(0, end - 2),
                        description="Second entrance for the shuttle and accessible drop-off, closest to Green Future and Space Frontier.")


def build_arrival(c: float, path: list[int], inner: float, end: float) -> None:
    """Main Gate → forecourt (registration, cloakroom) → Main Avenue with planters → the Ring."""
    fr = spoke(c)
    add_service("SRV-WC-1", "WC1", "RESTROOM", "Restrooms · Main Avenue", court_box(c, 120, 130, 1, inner), 3.0, path)
    add_service("SRV-FIRSTAID-1", "+1", "FIRST_AID", "First Aid", court_box(c, 120, 130, -1, inner), 3.0, path)
    for side in (-1, 1):                     # one disciplined row of planters on each side of the avenue
        for k in range(7):
            s = 70 + k * 7.0
            t = side * 7.6
            B.add_decor("PLANTER", L1, fr.poly(rect(t - 1.0, s, t + 1.0, s + 4.6)), height=0.6, zone=None)
    fc0, fc1 = end - 6, end + 34                # forecourt beyond the tip of the site
    B.add_decor("PLAZA", L1, fr.poly(rounded_rect(-36, fc0, 36, fc1, 12)), label="Expo Forecourt")
    gate_s = fc1 - 7
    fore = [B.node(fr.to_world(0, s), L1) for s in (end + 8, gate_s - 4)]
    gate_node = B.node(fr.to_world(0, gate_s), L1, "DOOR")
    B.chain([path[-1]] + fore + [gate_node])
    add_service("SRV-ENTRANCE-2", "Gate 1", "ENTRANCE", "Main Gate", fr.poly(rect(-16, gate_s - 2.5, 16, gate_s + 2.5)), 5.0,
                [gate_node], entrance=fr.to_world(0, gate_s))
    add_service("SRV-INFO-2", "i1", "INFO", "Main Info Desk", fr.poly(rounded_rect(-32, end + 4, -14, end + 16, 3)), 3.5, fore,
                description="Registration, badge pick-up, maps and accessibility help.")
    add_service("SRV-CLOAKROOM-1", "CL1", "CLOAKROOM", "Cloakroom", fr.poly(rounded_rect(14, end + 4, 32, end + 16, 3)), 3.5, fore)


def build_vertical_l1() -> None:
    for code, deg in LIFTS:
        p = polar(LIFT_R, deg)
        n = B.node(p, L1, "ELEVATOR")
        B.edge(n, ring_nodes[deg % 360])
        B.add_object(f"SRV-{code}-L1", code, "SERVICE", L1, "CORE", f"Lift {code[-1]} → Summit Level",
                     Frame(*p, deg).poly(rect(-2.4, -2.2, 2.4, 2.2)), 4.0, entrance=p, nav_pool=[n],
                     serviceType="ELEVATOR", description=SERVICE_DESC["ELEVATOR"])
    fr = spoke(ARRIVAL)
    for code, t in ESCALATORS:
        p = fr.to_world(t, sum(ESCALATOR_S) / 2)
        n = B.node(p, L1, "ESCALATOR")
        B.edge(n, ring_nodes[ARRIVAL])
        B.add_object(f"SRV-{code}-L1", code, "SERVICE", L1, "CORE", f"Escalator {code[-1]} → Summit Level",
                     fr.poly(rect(t - 1.2, ESCALATOR_S[0], t + 1.2, ESCALATOR_S[1])), 4.0, entrance=p, nav_pool=[n],
                     serviceType="ESCALATOR", description=SERVICE_DESC["ESCALATOR"])


def build_site() -> None:
    """The grounds: the hexagon around the six hall backs, cut flat where each court ends."""
    vertex = SITE_APOTHEM / math.cos(math.radians(30))
    hexagon = [polar(vertex, c) for c in sorted(COURTS)]
    lam = 2 * (vertex - COURT_END) / vertex      # fraction of each edge removed at the court ends
    outline = []
    for k, v in enumerate(hexagon):
        prev, nxt = hexagon[k - 1], hexagon[(k + 1) % 6]
        outline.append((v[0] + (prev[0] - v[0]) * lam, v[1] + (prev[1] - v[1]) * lam))
        outline.append((v[0] + (nxt[0] - v[0]) * lam, v[1] + (nxt[1] - v[1]) * lam))
    B.decor.insert(0, dict(kind="SITE", levelId=L1, points=[dict(x=p[0], y=p[1]) for p in normalize(round_corners(outline, 10, 4))],
                           height=0.0, radius=0.0, zoneId=None, label=None))


# ───────────────────────────── level 2 ─────────────────────────────

l2_inner: dict[int, int] = {}
l2_outer: dict[int, int] = {}
room_slots: list[dict] = []
pod_slots: list[dict] = []

ROOM_R0, ROOM_MID, ROOM_R1 = 31.0, 41.0, 51.0    # room band of the deck (inner rooms | outer rooms)
BRIDGE_LEN = 32.0


def build_level2() -> None:
    B.add_decor("FLOOR", L2, annular_sector(CX, CY, DECK_R0, DECK_R1, 0, 360, 3), height=0.8, zone="CONFERENCE")
    B.add_decor("ROOF", L2, circle(CX, CY, CORE_R, 40), height=18.0, label="The Core (below)")
    B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, DECK_R0 + 0.4, ROOM_R0 - 0.5, 0, 360, 4))
    B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, ROOM_R1 + 0.5, DECK_R1 - 0.4, 0, 360, 3))
    for deg in range(0, 360, 15):
        l2_inner[deg] = B.node(polar(27.5, deg), L2)
    for deg in range(0, 360, 10):
        l2_outer[deg] = B.node(polar(55.5, deg), L2)
    for ring in (l2_inner, l2_outer):
        ks = sorted(ring)
        for i, k in enumerate(ks):
            B.edge(ring[k], ring[ks[(i + 1) % len(ks)]])
    # junctions through the room band at every spoke; the arrival atrium is wider for the escalators
    gaps = {c: (11.5 if c == ARRIVAL else 4.5) for c in COURTS}
    for c, g in gaps.items():
        mid = B.node(polar(ROOM_MID, c), L2)
        B.chain([l2_inner[c % 360], mid, l2_outer[c % 360]])
        B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, ROOM_R0 - 0.6, ROOM_R1 + 0.6, c - g, c + g, 2.0))
    # vertical links (same spots as on the Expo Floor)
    for code, deg in LIFTS:
        p = polar(LIFT_R, deg)
        n2 = B.node(p, L2, "ELEVATOR")
        B.edge(n2, l2_inner[deg % 360])
        B.edge(B._node_index[(round(p[0] * 2), round(p[1] * 2), L1)], n2, step_free=True)
        B.add_object(f"SRV-{code}-L2", code, "SERVICE", L2, "CONFERENCE", f"Lift {code[-1]} → Expo Floor",
                     Frame(*p, deg).poly(rect(-2.4, -2.2, 2.4, 2.2)), 3.0, entrance=p, nav_pool=[n2],
                     serviceType="ELEVATOR", description=SERVICE_DESC["ELEVATOR"])
    fr = spoke(ARRIVAL)
    atrium = B.node(polar(ROOM_MID, ARRIVAL), L2)
    for code, t in ESCALATORS:
        p = fr.to_world(t, sum(ESCALATOR_S) / 2)
        n2 = B.node(p, L2, "ESCALATOR")
        B.edge(n2, atrium)
        B.edge(B._node_index[(round(p[0] * 2), round(p[1] * 2), L1)], n2, step_free=False)
        B.add_object(f"SRV-{code}-L2", code, "SERVICE", L2, "CONFERENCE", f"Escalator {code[-1]} → Expo Floor",
                     fr.poly(rect(t - 1.2, ESCALATOR_S[0], t + 1.2, ESCALATOR_S[1])), 3.0, entrance=p, nav_pool=[n2],
                     serviceType="ESCALATOR", description=SERVICE_DESC["ESCALATOR"])
    add_service("SRV-INFO-L2", "i3", "INFO", "Summit Registration", fr.poly(rounded_rect(-4.2, 36.5, 4.2, 43.5, 1.5)), 3.0,
                [atrium], level=L2, zone="CONFERENCE",
                description="Right at the top of the grand escalators: workshop check-in, speaker desk and room-booking help.")
    build_rooms(gaps)
    build_bridges()


def build_rooms(gaps: dict) -> None:
    inner_pool = list(l2_inner.values())
    outer_pool = list(l2_outer.values())
    g = {k % 360: v for k, v in gaps.items()}

    def span(centre: float) -> tuple[float, float]:
        return centre - 30 + g[(centre - 30) % 360] + 0.6, centre + 30 - g[(centre + 30) % 360] - 0.6

    def full(a0, a1, **kw):
        return dict(poly=annular_sector(CX, CY, ROOM_R0, ROOM_R1, a0, a1, 2.0), entrance=polar(ROOM_R0 - 0.5, (a0 + a1) / 2),
                    pool=inner_pool, **kw)

    def meeting_rooms(centre, first_no):
        a0, a1 = span(centre)
        n = first_no
        for r0, r1, ent_r, pool in ((ROOM_R0, ROOM_MID - 0.5, ROOM_R0 - 0.5, inner_pool), (ROOM_MID + 0.5, ROOM_R1, ROOM_R1 + 0.5, outer_pool)):
            for i in range(3):
                s0 = a0 + i * (a1 - a0) / 3 + 0.4
                s1 = a0 + (i + 1) * (a1 - a0) / 3 - 0.4
                room_slots.append(dict(id=f"CNF-R{n:02d}", code=f"C{n}", kind="MEETING_ROOM", shape="BOX", height=4.0,
                                       poly=annular_sector(CX, CY, r0, r1, s0, s1, 2), entrance=polar(ent_r, (s0 + s1) / 2),
                                       pool=pool, capacity=[8, 12, 16, 10, 24, 12][(n - 1) % 6]))
                n += 1

    def studios(centre, first_no):
        a0, a1 = span(centre)
        m = (a0 + a1) / 2
        for k, (s0, s1) in enumerate(((a0, m - 0.4), (m + 0.4, a1))):
            no = first_no + k
            room_slots.append(full(s0, s1, id=f"CNF-W{no:02d}", code=f"W{no}", kind="HALL", name=f"Studio {no}", shape="BOX",
                                   height=5.0, capacity=[60, 40, 80, 50][no - 1]))

    # NE: Summit Hall with a service core (restrooms + café) toward the north junction
    a0, a1 = span(300)
    core = a0 + 11.5
    room_slots.append(full(core + 0.4, a1, id="SUM-HALL", code="SUM", kind="HALL", name="Summit Hall", shape="BOX", height=7.0, capacity=500))
    meeting_rooms(60, 1)          # SE, beside the arrival atrium
    studios(0, 1)                 # E
    # NW: press centre and business lounge, with the mirrored service core toward the north junction
    b0, b1 = span(240)
    core_w = b1 - 11.5
    third = (b0 + core_w) / 2
    room_slots.append(full(b0, third - 0.4, id="CNF-PRESS", code="PR", kind="SERVICE", serviceType="INFO", name="Press Centre",
                           shape="BOX", height=4.0, description="Accredited media only: interview booths, live-stream desk and press kits."))
    room_slots.append(full(third + 0.4, core_w - 0.4, id="CNF-LOUNGE", code="BL", kind="SERVICE", serviceType="LOUNGE",
                           name="Business Lounge", shape="BOX", height=4.0, description="Hosted meetings, espresso bar and a view over the Core plaza."))
    studios(180, 3)               # W
    meeting_rooms(120, 7)         # SW
    # service cores flanking the north junction
    for sid, code, stype, name, lo, hi, r0, r1, pool, ent_r in (
        ("SRV-WC-L2-1", "WC7", "RESTROOM", "Restrooms · Summit Level", a0, core, ROOM_R0, ROOM_MID - 0.5, inner_pool, ROOM_R0 - 0.5),
        ("SRV-FOOD-L2", "F5", "FOOD", "Skyline Café", a0, core, ROOM_MID + 0.5, ROOM_R1, outer_pool, ROOM_R1 + 0.5),
        ("SRV-WC-L2-2", "WC8", "RESTROOM", "Restrooms · Summit Level", core_w, b1, ROOM_R0, ROOM_MID - 0.5, inner_pool, ROOM_R0 - 0.5),
        ("SRV-CHARGING-L2", "⚡3", "CHARGING", "Charge Point · Summit", core_w, b1, ROOM_MID + 0.5, ROOM_R1, outer_pool, ROOM_R1 + 0.5),
    ):
        add_service(sid, code, stype, name, annular_sector(CX, CY, r0, r1, lo, hi, 2), 3.2, pool, level=L2, zone="CONFERENCE",
                    entrance=polar(ent_r, (lo + hi) / 2))


def build_bridges() -> None:
    """Six skybridges above the courts. Each carries the startups of the district beside it (content order)."""
    for key, angle, prefix, code in DISTRICTS:
        c = angle + 30
        fr = Frame(*polar(DECK_R1, c), c)
        B.add_decor("BRIDGE", L2, fr.poly(rect(-6.6, -0.5, 6.6, BRIDGE_LEN)), height=0.8, zone="LAUNCHPAD",
                    label=f"Skybridge · {ZONE_META[key]['short']}")
        nodes = [l2_outer[c % 360]] + [B.node(fr.to_world(0, v), L2) for v in (3, 11, 19, 27)]
        stair = B.node(fr.to_world(0, BRIDGE_LEN - 1), L2, "STAIRS")
        B.chain(nodes + [stair])
        B.edge(stair, B.nearest_node(fr.to_world(0, BRIDGE_LEN - 1), L1, court_nodes[c % 360]), step_free=False)
        for side in (-1, 1):
            for i in range(3):
                v0 = 2.0 + i * 9.5
                u0, u1 = (-6.3, -2.4) if side < 0 else (2.4, 6.3)
                pod_slots.append(dict(poly=fr.poly(rect(u0, v0 + 0.3, u1, v0 + 8.5)), pool=nodes,
                                      entrance=fr.to_world(side * 2.2, v0 + 4.4), theme=key))

# ───────────────────────────── content ─────────────────────────────


def load_content():
    def load(name, fallback):
        p = CONTENT_DIR / name
        if p.exists():
            try:
                return json.loads(p.read_text(encoding="utf-8"))
            except json.JSONDecodeError as e:   # partially written by another process
                print(f"! {name} unreadable ({e}); using fallback", file=sys.stderr)
        return fallback()
    return (load("exhibitors.json", content_fallback.exhibitors), load("sessions.json", content_fallback.sessions),
            load("speakers.json", content_fallback.speakers), load("meeting_rooms.json", content_fallback.meeting_rooms))


def availability_for(i: int) -> str:
    roll = rng.random()
    if roll < 0.06:
        return "CLOSED"
    if roll < 0.15:
        return "FULL"
    if roll < 0.33:
        return "LIMITED"
    return "OPEN"


def minutes(h: int, m: int = 0) -> int:
    return h * 60 + m


def build_people_and_sessions(exh_content, ses_content, spk_content, room_content):
    exhibitors = []
    # district booths
    for key, angle, prefix, code in DISTRICTS:
        items = exh_content[key]
        slots = booth_slots[key]
        pav = [s for s in slots if s["kind"] == "PAVILION"]
        std = [s for s in slots if s["kind"] != "PAVILION"]
        ordered = pav + std
        for i, s in enumerate(ordered):
            c = items[i % len(items)]
            ex_id = f"EX-{s['id']}"
            obj = B.add_object(s["id"], s["code"], s["kind"], L1, key, c["name"], s["poly"], s["height"], s["shape"],
                               entrance=s["center"], nav_pool=[s["nav"]], exhibitorId=ex_id,
                               availability=availability_for(i), tags=c["tags"][:4])
            exhibitors.append(make_exhibitor(ex_id, c, key, obj["id"]))
    # launchpad pods
    # Each skybridge mixes one startup from every theme (cross-pollination, as in Eureka Park): pod p of bridge b is
    # the b-th startup of POD_THEMES[p]. This is the order the logos and visitors' favourites were published with.
    pods = exh_content["LAUNCHPAD"]
    content_order = [k for k, *_ in DISTRICTS]
    for i, s in enumerate(pod_slots, start=1):
        bridge, slot = divmod(i - 1, 6)
        c = pods[6 * content_order.index(POD_THEMES[slot]) + bridge]
        oid = f"LPD-{i:02d}"
        ex_id = f"EX-{oid}"
        B.add_object(oid, f"L{i:02d}", "BOOTH", L2, "LAUNCHPAD", c["name"], s["poly"], 2.6, "BOX",
                     entrance=s["entrance"], nav_pool=s["pool"], exhibitorId=ex_id, availability=availability_for(i),
                     tags=c["tags"][:4] + [s["theme"].lower().replace("_", " ")])
        exhibitors.append(make_exhibitor(ex_id, c, "LAUNCHPAD", oid))
    # conference rooms
    rooms_meta = iter(room_content)
    for s in room_slots:
        extra = {}
        name = s.get("name")
        desc = s.get("description", "")
        tags: list[str] = []
        if s["kind"] == "MEETING_ROOM":
            m = next(rooms_meta)
            name = m["name"]
            desc = m["description"]
            tags = m.get("amenities", [])[:4]
        if s.get("serviceType"):
            extra["serviceType"] = s["serviceType"]
        if name == "Summit Hall":
            desc = "500-seat conference hall for cross-industry panels and fireside talks."
        elif s["id"].startswith("CNF-W"):
            desc = f"Hands-on workshop studio for {s['capacity']} people, with laptops, screens and a demo bench."
        obj = B.add_object(s["id"], s["code"], s["kind"], L2, "CONFERENCE", name, s["poly"], s["height"], s["shape"],
                           entrance=s["entrance"], nav_pool=s["pool"], capacity=s.get("capacity", 0),
                           description=desc, tags=tags or None, **extra)
        if s["kind"] in ("HALL",):
            stage_objects[s["id"]] = obj
    # speakers
    speakers = []
    for i, sp in enumerate(spk_content, start=1):
        speakers.append(dict(id=f"SPK-{i:03d}", name=sp["name"], title=sp["title"], company=sp["company"],
                             bio=sp["bio"], avatarColor=PALETTE[i % len(PALETTE)]))
    spk_cursor = [0]

    def take_speakers(n: int) -> list[str]:
        out = []
        for _ in range(n):
            out.append(speakers[spk_cursor[0] % len(speakers)]["id"])
            spk_cursor[0] += 1
        return out

    sessions = []

    def add_session(sid, c, kind, obj_id, zone, day, start, end, cap):
        r = rng.random()
        if r < 0.14:
            base = cap
        elif r < 0.36:
            base = int(cap * rng.uniform(0.86, 0.98))
        else:
            base = int(cap * rng.uniform(0.25, 0.8))
        sessions.append(dict(id=sid, title=c["title"], kind=kind, objectId=obj_id, zoneId=zone, day=day, startMin=start,
                             endMin=end, capacity=cap, registeredBase=min(base, cap),
                             speakerIds=take_speakers(int(c.get("speakers", 1))), description=c["description"],
                             level=c.get("level", "All levels"), language=c.get("language", "EN"),
                             tags=c.get("tags", [])[:4]))

    core = ses_content["CORE"]
    core_slots = [(minutes(9, 30), minutes(10, 15)), (minutes(11), minutes(11, 45)), (minutes(14), minutes(14, 45)),
                  (minutes(16), minutes(16, 45))]
    k = 0
    for day in (1, 2, 3):
        for (a, b) in core_slots:
            add_session(f"KEY-{day}{k % 4 + 1}", core["keynotes"][k % len(core["keynotes"])], "KEYNOTE", "CORE-HALL",
                        "CORE", day, a, b, 1200)
            k += 1
        add_session(f"SHOW-{day}", core["shows"][(day - 1) % len(core["shows"])], "SHOW", "CORE-HALL", "CORE", day,
                    minutes(19, 30), minutes(20, 15), 1200)
    district_slots = [minutes(10), minutes(11, 15), minutes(13), minutes(14, 15), minutes(15, 30), minutes(17)]
    for key, angle, prefix, code in DISTRICTS:
        items = list(ses_content[key])
        shows = [c for c in items if c["kind"] == "SHOW"]
        others = [c for c in items if c["kind"] != "SHOW"]
        stage = stage_objects[key]
        oi = 0
        for day in (1, 2, 3):
            for si, start in enumerate(district_slots):
                if si == 5 and day <= len(shows):
                    c = shows[day - 1]
                else:
                    c = others[oi % len(others)]
                    oi += 1
                dur = 30 if c["kind"] == "DEMO" else 45
                add_session(f"{prefix}-S{day}{si + 1}", c, c["kind"], stage["id"], key, day, start, start + dur,
                            stage["capacity"])
    summit = ses_content["SUMMIT"]
    for day in (1, 2, 3):
        for si, start in enumerate([minutes(9, 30), minutes(10, 45), minutes(13), minutes(14, 15), minutes(15, 30), minutes(16, 45)]):
            c = summit[((day - 1) * 6 + si) % len(summit)]
            add_session(f"SUM-S{day}{si + 1}", c, c["kind"] if c["kind"] in ("PANEL", "TALK", "KEYNOTE") else "TALK",
                        "SUM-HALL", c.get("zone", "CONFERENCE"), day, start, start + 60, 500)
    workshops = ses_content["WORKSHOPS"]
    wi = 0
    for day in (1, 2, 3):
        for studio in range(1, 5):
            oid = f"CNF-W{studio:02d}"
            cap = stage_objects[oid]["capacity"]
            for (a, b) in [(minutes(10), minutes(11, 30)), (minutes(13, 30), minutes(15)), (minutes(15, 30), minutes(17))]:
                c = workshops[wi % len(workshops)]
                wi += 1
                add_session(f"WS-{studio}{day}{(a // 60):02d}", c, "WORKSHOP", oid, c.get("zone", "CONFERENCE"), day, a, b, cap)
    # meeting-room baseline occupancy
    busy = []
    for s in room_slots:
        if s["kind"] != "MEETING_ROOM":
            continue
        for day in (1, 2, 3):
            t = minutes(9) + rng.choice([0, 30, 60])
            while t < minutes(18):
                length = rng.choice([30, 60, 60, 90])
                if rng.random() < 0.45 and t + length <= minutes(18):
                    busy.append(dict(roomId=s["id"], day=day, startMin=t, endMin=t + length))
                    t += length + rng.choice([30, 60])
                else:
                    t += 30
    return exhibitors, sessions, speakers, busy


PALETTE = ["#4C6FFF", "#F26B1D", "#E0218A", "#8A5CF6", "#0BA5A0", "#2E9E5B", "#C08A3E", "#E3A008", "#5B6B8C", "#D9485F"]


def make_exhibitor(ex_id: str, c: dict, zone: str, booth_id: str) -> dict:
    demos = []
    titles = c.get("demos", [])[:2]
    for day in (1, 2, 3):
        for j, t in enumerate(titles):
            start = rng.choice([minutes(10, 30), minutes(11, 30), minutes(13, 30)]) if j == 0 else \
                rng.choice([minutes(14, 30), minutes(15, 30), minutes(16, 30)])
            cap = rng.choice([10, 12, 16, 20])
            booked = cap if rng.random() < 0.2 else rng.randint(0, cap - 1)
            demos.append(dict(day=day, startMin=start, durationMin=rng.choice([20, 30]), title=t, capacity=cap, booked=booked))
    slug = "".join(ch for ch in c["name"].lower() if ch.isalnum())[:18]
    return dict(id=ex_id, name=c["name"], tagline=c["tagline"], description=c["description"], zoneId=zone,
                boothId=booth_id, category=c["category"], country=c["country"], brandColor=c["brandColor"],
                monogram=c["monogram"][:2].upper(), products=c["products"][:3], tags=c["tags"][:5], demoSlots=demos,
                website=f"{slug}.example")


# ───────────────────────────── assemble ─────────────────────────────


def bounds_of(level: int, margin: float) -> dict:
    xs, ys = [], []
    for o in B.objects:
        if o["levelId"] == level:
            xs += [p["x"] for p in o["footprint"]]
            ys += [p["y"] for p in o["footprint"]]
    for d in B.decor:
        if d["levelId"] == level:
            xs += [p["x"] for p in d["points"]]
            ys += [p["y"] for p in d["points"]]
    return dict(left=round(min(xs) - margin, 1), top=round(min(ys) - margin, 1),
                right=round(max(xs) + margin, 1), bottom=round(max(ys) + margin, 1))


def zone_records() -> list[dict]:
    zones = []
    for key, meta in ZONE_META.items():
        if key in LAYOUTS:
            angle = next(a for k, a, _, _ in DISTRICTS if k == key)
            f = hall_frame(angle)
            boundary = normalize(f.poly(LAYOUTS[key]().outline))
            anchor = f.to_world(0, HALL_D * 0.5)
        elif key == "CORE":
            boundary = normalize(circle(CX, CY, HALL_R, 36))
            anchor = polar(RING_NODE_R + 4, NORTH)
        elif key == "CONFERENCE":
            boundary = normalize(circle(CX, CY, DECK_R1, 36))
            anchor = (CX, CY)
        else:
            boundary = normalize(circle(CX, CY, DECK_R1 + BRIDGE_LEN, 36))
            anchor = polar(DECK_R1 + BRIDGE_LEN + 8, ARRIVAL)
        zones.append(dict(id=key, name=meta["name"], shortName=meta["short"], theme=key, levelId=meta["level"],
                          color=meta["color"], tagline=meta["tagline"], description=meta["description"],
                          boundary=[dict(x=p[0], y=p[1]) for p in boundary],
                          labelAnchor=dict(x=round(anchor[0], 1), y=round(anchor[1], 1)),
                          inspiredBy=meta["inspired"]))
    return zones


def main() -> None:
    preview = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    exh, ses, spk, rooms = load_content()
    build_hub()
    build_halls()
    build_courts()
    build_vertical_l1()
    build_site()
    build_level2()
    exhibitors, sessions, speakers, busy = build_people_and_sessions(exh, ses, spk, rooms)
    b1 = bounds_of(L1, 8)
    b2 = bounds_of(L2, 14)
    venue = dict(
        id="nexus-expo-2026", name="NEXUS EXPO", edition="2026", tagline="Worlds of tomorrow, one Ring away",
        city="Ho Chi Minh City", address="Nexus Convention Park, Thu Thiem, Thu Duc City", timezone="Asia/Ho_Chi_Minh",
        days=[dict(index=1, dateIso="2026-12-10", label="Thu 10 Dec", opensMin=minutes(9), closesMin=minutes(21)),
              dict(index=2, dateIso="2026-12-11", label="Fri 11 Dec", opensMin=minutes(9), closesMin=minutes(21)),
              dict(index=3, dateIso="2026-12-12", label="Sat 12 Dec", opensMin=minutes(9), closesMin=minutes(21))],
        levels=[dict(id=L1, name="Expo Floor", shortName="L1", elevation=0.0, bounds=b1),
                dict(id=L2, name="Summit Level", shortName="L2", elevation=8.0, bounds=b2)],
        zones=zone_records(), objects=B.objects, exhibitors=exhibitors, sessions=sessions, speakers=speakers,
        decor=B.decor, nav=dict(nodes=B.nodes, edges=[dict(a=a, b=b, stepFree=s) for (a, b, s) in sorted(B.edges)]),
        roomBaselineBusy=busy,
    )
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(venue, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    per_level = {lv: sum(1 for o in B.objects if o["levelId"] == lv) for lv in (L1, L2)}
    kinds: dict[str, int] = {}
    for o in B.objects:
        kinds[f"L{o['levelId']}:{o['kind']}"] = kinds.get(f"L{o['levelId']}:{o['kind']}", 0) + 1
    print(f"objects per level {per_level} total={len(B.objects)} kinds={dict(sorted(kinds.items()))}")
    print(f"exhibitors={len(exhibitors)} sessions={len(sessions)} speakers={len(speakers)} busy={len(busy)} "
          f"decor={len(B.decor)} nodes={len(B.nodes)} edges={len(B.edges)} bytes={OUT.stat().st_size}")
    print(f"bounds L1={b1} L2={b2}")
    if preview:
        import preview_svg
        preview_svg.render(venue, preview)


if __name__ == "__main__":
    main()
