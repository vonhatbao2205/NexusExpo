#!/usr/bin/env python3
"""NEXUS EXPO 2026 — venue generator.

Builds the complete mock data set consumed by the app (geometry of both levels, interactive
objects, scenery, navigation graph, exhibitors, sessions, speakers, meeting-room baseline) and
writes it to `app/src/main/assets/venue/nexus_expo_2026.json`.

Run:  python3 -I tools/venuegen/generate.py [--preview out.svg]
The output is deterministic (fixed random seed) so the data set can be regenerated at any time.
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from geometry import (Frame, annular_sector, centroid, chamfer_rect, circle, dist, normalize,  # noqa: E402
                      parallelogram, point_in_poly, r2, rect, rounded_rect, stadium)
import content_fallback  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/assets/venue/nexus_expo_2026.json"
CONTENT_DIR = Path(__file__).resolve().parent / "content"

rng = random.Random(20261210)

CX, CY = 210.0, 225.0          # centre of The Core
HALL_IN = 96.0                 # radius of the halls' front walls
HALL_W, HALL_L = 84.0, 72.0
L1, L2 = 1, 2

DISTRICTS = [
    # key,         angle, prefix, code, id-prefix
    ("ROBOTICS",     -60, "ROB", "R"),
    ("DIGITAL_ARTS",   0, "ART", "A"),
    ("GREEN",         60, "GRN", "E"),
    ("MOBILITY",     120, "MOB", "M"),
    ("GAMING",       180, "GAM", "G"),
    ("SPACE",        240, "SPC", "S"),
]
WEDGES = [-90, -30, 30, 90, 150, 210]

ZONE_META = {
    "CORE": dict(name="Nexus Ring", short="Ring", color="#C08A3E", level=L1,
                 tagline="The beating heart of the expo",
                 description="A timber ring promenade wrapped around The Core keynote dome. Every district is one boulevard away.",
                 inspired=[dict(event="Expo 2025 Osaka, Kansai", city="Osaka", venue="Yumeshima — Grand Ring",
                                borrowed="A single circular timber promenade that links every pavilion and doubles as a landmark you can always find.")]),
    "SPACE": dict(name="Space Frontier", short="Space", color="#4C6FFF", level=L1,
                  tagline="Launch systems, satellites and life beyond orbit",
                  description="White halls and observatory domes. The Planetarium hosts mission briefings and night-sky shows.",
                  inspired=[dict(event="Paris Air Show", city="Paris", venue="Paris–Le Bourget",
                                 borrowed="Flagship hardware displayed in free-standing pavilions next to the main hall.")]),
    "ROBOTICS": dict(name="Robotics Works", short="Robotics", color="#F26B1D", level=L1,
                     tagline="Machines that build, move and care",
                     description="A strict modular grid modelled on an industrial fair, with a caged Robot Arena for live demos.",
                     inspired=[dict(event="Hannover Messe", city="Hannover", venue="Deutsche Messe exhibition grounds",
                                    borrowed="Modular stands on a numbered grid so any booth can be found by row and column."),
                               dict(event="World Robot Conference", city="Beijing", venue="Beijing Etrong International Exhibition Center",
                                    borrowed="A central competition arena surrounded by exhibitor demos.")]),
    "GAMING": dict(name="Game Arena", short="Gaming", color="#E0218A", level=L1,
                   tagline="Play first, ask questions later",
                   description="A dark, high-contrast hall built around the 800-seat Nexus Arena for tournaments and reveals.",
                   inspired=[dict(event="gamescom", city="Cologne", venue="Koelnmesse",
                                  borrowed="Halls grouped by genre, with an exhibitor search tied directly to the hall plan."),
                             dict(event="Tokyo Game Show", city="Chiba", venue="Makuhari Messe",
                                  borrowed="Big-screen stages at the centre of the hall that pull visitors through every aisle.")]),
    "DIGITAL_ARTS": dict(name="Digital Arts Gallery", short="Digital Arts", color="#8A5CF6", level=L1,
                         tagline="Art that listens, glows and reacts",
                         description="Angled gallery walls under a saw-tooth roof lead to the Prism Dome, an immersive projection theatre.",
                         inspired=[dict(event="Ars Electronica Festival", city="Linz", venue="POSTCITY & Ars Electronica Center",
                                        borrowed="Works staged as a walk-through gallery with a dome for full-surround projection.")]),
    "MOBILITY": dict(name="Future Mobility", short="Mobility", color="#0BA5A0", level=L1,
                     tagline="Everything that moves people and goods",
                     description="Vehicle showcases sit inside a live indoor test track, watched from the Grandstand.",
                     inspired=[dict(event="IAA Mobility", city="Munich", venue="Messe München",
                                    borrowed="Vehicles shown in motion on a demo track instead of on static plinths."),
                               dict(event="Japan Mobility Show", city="Tokyo", venue="Tokyo Big Sight",
                                    borrowed="Concept pavilions arranged as an island you can walk all the way around.")]),
    "GREEN": dict(name="Green Future", short="Green", color="#2E9E5B", level=L1,
                  tagline="Clean energy, circular cities, living materials",
                  description="Curved timber stands ring an indoor garden and pond, opening onto the Green Amphitheatre.",
                  inspired=[dict(event="Expo 2020 Dubai", city="Dubai", venue="Sustainability District (Terra)",
                                 borrowed="Exhibits wrapped around a planted courtyard so the building itself is part of the story.")]),
    "CONFERENCE": dict(name="Summit Level", short="Summit", color="#5B6B8C", level=L2,
                       tagline="Talks, workshops and meetings above the Ring",
                       description="The upper deck of the Ring: Summit Hall, four workshop studios, twelve bookable meeting rooms and the press centre.",
                       inspired=[dict(event="Web Summit", city="Lisbon", venue="MEO Arena & FIL",
                                      borrowed="Conference stages kept one level apart from the expo floor, with meeting rooms bookable from the app.")]),
    "LAUNCHPAD": dict(name="Launchpad Skybridges", short="Launchpad", color="#E3A008", level=L2,
                      tagline="Early-stage startups on six skybridges",
                      description="Each skybridge leads to a district and hosts the startups working on that theme.",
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

    def nearest_node(self, p: tuple[float, float], level: int, among: list[int] | None = None) -> int:
        pool = among if among is not None else [n["id"] for n in self.nodes if n["levelId"] == level]
        return min(pool, key=lambda i: dist(p, (self.nodes[i]["x"], self.nodes[i]["y"])))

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
    ox, oy = polar(HALL_IN, angle)
    return Frame(ox, oy, angle)


# ───────────────────────────── hall layouts ─────────────────────────────
# Every layout works in the hall's local frame: u ∈ [-42, 42] along the front wall, v ∈ [0, 72] inwards.
# Each returns (outline, booths, stage, lanes_u, lanes_v, extras) where a booth is (local polygon, kind, shape, height).


def block(u0: float, v0: float, u1: float, v1: float, cols: int, rows: int = 2) -> list[list]:
    """Split a rectangular block into cols × rows booths (rows are back-to-back)."""
    out = []
    w = (u1 - u0) / cols
    d = (v1 - v0) / rows
    for r in range(rows):
        for c in range(cols):
            out.append(rect(u0 + c * w + 0.35, v0 + r * d + 0.35, u0 + (c + 1) * w - 0.35, v0 + (r + 1) * d - 0.35))
    return out


def layout_robotics():
    outline = chamfer_rect(-42, 0, 42, 72, 8)
    booths = []
    cols = [(-39, -23), (-17, -3), (3, 17), (23, 39)]
    for i, (u0, u1) in enumerate(cols):            # row 1: pavilions on the outer columns
        if i in (0, 3):
            booths.append((rect(u0 + 0.4, 6.4, u1 - 0.4, 15.6), "PAVILION", "BOX", 6.0))
        else:
            booths += [(p, "BOOTH", "BOX", 3.2) for p in block(u0, 6, u1, 16, 2)]
    for (u0, u1) in cols:                          # row 2
        booths += [(p, "BOOTH", "BOX", 3.2) for p in block(u0, 22, u1, 32, 2)]
    for (u0, u1) in (cols[0], cols[3]):            # row 3 (outer columns, centre is the robot test lane)
        booths += [(p, "BOOTH", "BOX", 3.2) for p in block(u0, 38, u1, 48, 2)]
    for (u0, u1) in (cols[0], cols[3]):            # back corners
        booths.append((rect(u0 + 0.4, 55.4, u1 - 0.4, 67.6), "PAVILION", "BOX", 5.0))
    stage = (rect(-15, 54, 15, 69), "Robot Arena", "ARENA", 4.5, 300)
    lanes_u = [-41, -20, 0, 20, 41]
    lanes_v = [3, 19, 35, 51]
    extras = [("PLAZA", rect(-15, 38, 15, 48), 0.0, "Test lane")]
    return outline, booths, stage, lanes_u, lanes_v, extras


def layout_gaming():
    outline = rect(-42, 0, 42, 72)
    booths = []
    for (u0, u1) in [(-40, -24), (-20, -5), (5, 20), (24, 40)]:
        booths += [(p, "BOOTH", "BOX", 4.0) for p in block(u0, 6, u1, 17, 2)]
    for side in (-1, 1):                           # side columns beside the arena
        u0, u1 = (-40, -26) if side < 0 else (26, 40)
        for (v0, v1) in [(24, 36), (40, 52)]:
            booths += [(p, "BOOTH", "BOX", 4.0) for p in block(u0, v0, u1, v1, 1, 2)]
    for (u0, u1) in [(-40, -24), (24, 40)]:        # streaming studios at the back corners
        booths.append((rect(u0 + 0.4, 57.4, u1 - 0.4, 69.6), "PAVILION", "BOX", 7.0))
    for (u, v) in [(-17, 59), (-7, 61), (7, 61), (17, 59)]:   # esports pods behind the arena
        booths.append((rect(u - 3.6, v - 3, u + 3.6, v + 3), "BOOTH", "BOX", 3.0))
    octa = circle(0, 38, 14.5, 8, 22.5)
    stage = (octa, "Nexus Arena", "ARENA", 7.0, 800)
    lanes_u = [-41, -22, 0, 22, 41]
    lanes_v = [3, 20, 38, 55]
    extras = [("SCREEN", [(-9, 22.5), (9, 22.5)], 6.0, None), ("SCREEN", [(-9, 53.5), (9, 53.5)], 6.0, None)]
    return outline, booths, stage, lanes_u, lanes_v, extras


def layout_space():
    outline = rect(-42, 0, 42, 60)
    booths = []
    for (u0, u1) in [(-40, -24), (-20, -5), (5, 20), (24, 40)]:
        booths += [(p, "BOOTH", "BOX", 3.4) for p in block(u0, 6, u1, 17, 2)]
    for (u0, u1) in [(-40, -24), (24, 40)]:
        booths += [(p, "BOOTH", "BOX", 3.4) for p in block(u0, 23, u1, 35, 2)]
    for (u0, u1) in [(-40, -24), (24, 40)]:
        booths += [(p, "BOOTH", "BOX", 3.4) for p in block(u0, 41, u1, 53, 2, 1)]
    for (u0, u1) in [(-17, -6), (6, 17)]:
        booths += [(p, "BOOTH", "BOX", 3.4) for p in block(u0, 46, u1, 57, 1, 1)]
    # observatory domes behind the hall (outside the outline, linked by short corridors)
    booths.append((circle(-26, 74, 8.5, 20), "PAVILION", "DOME", 8.0))
    booths.append((circle(26, 74, 8.5, 20), "PAVILION", "DOME", 8.0))
    stage = (circle(0, 78, 12, 24), "Planetarium", "DOME", 12.0, 220)
    lanes_u = [-41, -22, 0, 22, 41]
    lanes_v = [3, 20, 38, 58.5]
    extras = [("PLAZA", circle(0, 29, 10.5, 28), 0.0, "Orbital Plaza"),
              ("CORRIDOR", rect(-4, 59, 4, 67), 0.0, None),
              ("CORRIDOR", rect(-28, 59, -24, 66.5), 0.0, None),
              ("CORRIDOR", rect(24, 59, 28, 66.5), 0.0, None)]
    return outline, booths, stage, lanes_u, lanes_v, extras


def layout_digital_arts():
    outline = rect(-42, 0, 42, 72)
    booths = []
    for row, v0 in enumerate([7, 21, 35]):
        skew = 2.6 if row % 2 == 0 else -2.6
        for side in (-1, 1):
            for i in range(4):
                u0 = (-40 + i * 9.0) if side < 0 else (5 + i * 9.0)
                booths.append((parallelogram(u0 + 0.5, v0, 7.6, 7.0, skew), "BOOTH", "GALLERY", 4.2))
    for (u0, u1) in [(-40, -24), (24, 40)]:
        booths += [(p, "BOOTH", "GALLERY", 4.2) for p in block(u0, 47, u1, 59, 1, 2)]
    booths.append((rect(-39.6, 61.4, -24.4, 69.6), "PAVILION", "GALLERY", 6.5))
    booths.append((rect(24.4, 61.4, 39.6, 69.6), "PAVILION", "GALLERY", 6.5))
    stage = (circle(0, 57, 12.5, 6, 30), "Prism Dome", "DOME", 10.0, 180)
    lanes_u = [-41, -21, 0, 21, 41]
    lanes_v = [3.5, 17.5, 31.5, 45]
    extras = [("ROOF", [(-42, 16), (42, 16)], 0.0, None), ("ROOF", [(-42, 30), (42, 30)], 0.0, None),
              ("ROOF", [(-42, 44), (42, 44)], 0.0, None)]
    return outline, booths, stage, lanes_u, lanes_v, extras


def layout_mobility():
    outline = rounded_rect(-42, 0, 42, 72, 18)
    booths = []
    for (u0, u1) in [(-38, -22), (-19, -5), (5, 19), (22, 38)]:
        booths += [(p, "BOOTH", "BOX", 3.6) for p in block(u0, 4, u1, 14, 2)]
    for side in (-1, 1):
        u0, u1 = (-41, -34) if side < 0 else (34, 41)
        for (v0, v1) in [(22, 30), (32, 40), (42, 50)]:
            booths.append((rect(u0 + 0.3, v0 + 0.3, u1 - 0.3, v1 - 0.3), "BOOTH", "BOX", 3.6))
    for u in (-13, 0, 13):                         # vehicle showcases on the infield
        booths.append((rect(u - 5, 33, u + 5, 43), "PAVILION", "PODIUM", 2.4))
    for (u0, u1) in [(-34, -22), (22, 34)]:
        booths += [(p, "BOOTH", "BOX", 3.6) for p in block(u0, 61, u1, 69, 2, 1)]
    stage = (rect(-18, 62, 18, 70), "Grandstand", "PODIUM", 5.0, 400)
    lanes_u = [-31, -20, 0, 20, 31]
    lanes_v = [17.5, 38, 57]
    extras = [("TRACK", stadium(0, 38, 62, 17.5, 16), 0.0, "Test Track")]
    return outline, booths, stage, lanes_u, lanes_v, extras


def layout_green():
    outline = rounded_rect(-42, 0, 42, 72, 26)
    booths = []
    gc = (0.0, 27.0)

    def sector(r0, r1, a0, a1):
        return annular_sector(gc[0], gc[1], r0, r1, a0, a1, 3)

    # inner ring around the garden (gaps toward the entrance and toward the stage)
    for a0 in (-60, -20, 20, 112, 152, 192):
        booths.append((sector(13.5, 19.0, a0 + 1, a0 + 35), "BOOTH", "BOX", 3.0))
    # outer ring
    for a0 in (-70, -40, -10, 20, 102, 132, 162, 192, 222):
        booths.append((sector(23.0, 29.0, a0 + 1, a0 + 27), "BOOTH", "BOX", 3.0))
    for side in (-1, 1):                           # straight stands along the side walls
        u0, u1 = (-41, -33.5) if side < 0 else (33.5, 41)
        for (v0, v1) in [(18, 26), (28, 36), (38, 46)]:
            booths.append((rect(u0, v0 + 0.3, u1, v1 - 0.3), "BOOTH", "BOX", 3.0))
    booths.append((rect(-36, 50, -22, 62), "PAVILION", "BOX", 6.0))
    booths.append((rect(22, 50, 36, 62), "PAVILION", "BOX", 6.0))
    stage = (annular_sector(0, 70, 3, 13, 180, 360, 10), "Green Amphitheatre", "PODIUM", 2.0, 350)
    lanes_u = [-31, -21, 0, 21, 31]
    lanes_v = [6, 27, 48]
    extras = [("LAWN", circle(gc[0], gc[1], 10.5, 28), 0.0, None),
              ("WATER", circle(gc[0] + 1.5, gc[1] + 1, 5.2, 22), 0.0, None),
              ("TREE", [(gc[0] - 6, gc[1] - 5)], 4.0, None), ("TREE", [(gc[0] + 6, gc[1] - 6)], 5.0, None),
              ("TREE", [(gc[0] - 7, gc[1] + 5)], 4.5, None), ("TREE", [(gc[0] + 8, gc[1] + 4)], 3.5, None)]
    return outline, booths, stage, lanes_u, lanes_v, extras


LAYOUTS = {"ROBOTICS": layout_robotics, "GAMING": layout_gaming, "SPACE": layout_space,
           "DIGITAL_ARTS": layout_digital_arts, "MOBILITY": layout_mobility, "GREEN": layout_green}

# ───────────────────────────── level 1 ─────────────────────────────

ring_nodes: dict[int, int] = {}
hall_entrance_nodes: dict[str, int] = {}
booth_slots: dict[str, list[dict]] = {}
stage_objects: dict[str, dict] = {}


def build_ring_and_core():
    # site ground + lawns are added at the end (they need the final bounds)
    B.add_decor("PLAZA", L1, circle(CX, CY, 34, 64), label="Core Plaza")
    B.add_decor("CORRIDOR", L1, annular_sector(CX, CY, 34, 47, 0, 360, 4))
    for deg in range(0, 360, 15):
        ring_nodes[deg] = B.node(polar(40.5, deg), L1)
    degs = sorted(ring_nodes)
    for i, d in enumerate(degs):
        B.edge(ring_nodes[d], ring_nodes[degs[(i + 1) % len(degs)]])
    core_doors = []
    for deg in (90, 270, 0, 180):
        door = B.node(polar(23.5, deg), L1, "DOOR")
        B.edge(door, ring_nodes[deg % 360])
        core_doors.append(door)
    core = B.add_object("CORE-HALL", "CORE", "HALL", L1, "CORE", "The Core", circle(CX, CY, 22, 40), 18.0, "DOME",
                        entrance=polar(23.5, 90), nav_pool=core_doors, capacity=1200,
                        description="The 1,200-seat keynote dome at the centre of the Ring. Keynotes by day, the Night at NEXUS show after dark.",
                        tags=["keynote", "show", "main stage"])
    stage_objects["CORE"] = core
    # the timber Ring canopy (the expo's landmark) floats above the promenade
    B.add_decor("RING", L1, annular_sector(CX, CY, 41.5, 47, 0, 360, 3), height=9.0, label="Nexus Ring")


def build_districts():
    for key, angle, prefix, code in DISTRICTS:
        f = hall_frame(angle)
        outline, booths, stage, lanes_u, lanes_v, extras = LAYOUTS[key]()
        world_outline = f.poly(outline)
        B.add_decor("FLOOR", L1, world_outline, height=0.5, zone=key)
        # boulevard from the ring to the hall entrance
        B.add_decor("CORRIDOR", L1, Frame(*polar(46, angle), angle).poly(rect(-6.5, -1, 6.5, HALL_IN - 46 + 1)))
        blvd = [ring_nodes[angle % 360], B.node(polar(58, angle), L1), B.node(polar(72, angle), L1),
                B.node(polar(86, angle), L1)]
        entrance = B.node(f.to_world(0, 0), L1, "DOOR")
        B.chain(blvd + [entrance])
        hall_entrance_nodes[key] = entrance
        # aisle lattice
        lattice: dict[tuple[float, float], int] = {}
        for u in lanes_u:
            for v in lanes_v:
                lattice[(u, v)] = B.node(f.to_world(u, v), L1)
        for i, u in enumerate(lanes_u):
            for j, v in enumerate(lanes_v):
                if i + 1 < len(lanes_u):
                    B.edge(lattice[(u, v)], lattice[(lanes_u[i + 1], v)])
                if j + 1 < len(lanes_v):
                    B.edge(lattice[(u, v)], lattice[(u, lanes_v[j + 1])])
        B.edge(entrance, lattice[(0, lanes_v[0])] if (0, lanes_v[0]) in lattice else
               min(lattice.values(), key=lambda n: dist((B.nodes[n]["x"], B.nodes[n]["y"]), f.to_world(0, 0))))
        pool = list(lattice.values())
        # side doors toward the neighbouring wedges
        for side in (-1, 1):
            door = B.node(f.to_world(side * 46, lanes_v[len(lanes_v) // 2]), L1, "DOOR")
            B.edge(door, lattice[(lanes_u[0] if side < 0 else lanes_u[-1], lanes_v[len(lanes_v) // 2])])
        for kind, pts, h, label in extras:
            if kind == "TREE":
                B.add_decor("TREE", L1, f.poly(pts), height=h, radius=2.2, zone=key)
            elif kind in ("SCREEN", "ROOF"):
                B.add_decor(kind, L1, f.poly(pts), height=h, zone=key, keep_order=True)
            elif kind == "TRACK":
                B.add_decor("TRACK", L1, f.poly(pts), zone=key, label=label, keep_order=True)
            else:
                B.add_decor(kind, L1, f.poly(pts), height=h, zone=key, label=label)
        # stage
        s_poly, s_name, s_shape, s_h, s_cap = stage
        s_world = f.poly(s_poly)
        stage_obj = B.add_object(f"{prefix}-STAGE", f"{code}·S", "STAGE", L1, key, s_name, s_world, s_h, s_shape,
                                 nav_pool=pool, capacity=s_cap)
        stage_objects[key] = stage_obj
        if key == "SPACE":   # domes sit outside the hall: give them their own walkway
            back = B.node(f.to_world(0, 62), L1)
            B.edge(back, lattice[(0, lanes_v[-1])])
            for u in (-26, 26):
                n = B.node(f.to_world(u, 63.5), L1)
                B.edge(n, lattice[(u if (u, lanes_v[-1]) in lattice else (-22 if u < 0 else 22), lanes_v[-1])])
            pool = pool + [back]
            stage_obj["navNodeId"] = back
        # booths
        slots = []
        for idx, (poly, kind, shape, h) in enumerate(booths):
            world = f.poly(poly)
            c = centroid(world)
            slots.append(dict(poly=world, kind=kind, shape=shape, height=h, center=c,
                              local=centroid(poly)))
        # number booths front-to-back, left-to-right in the local frame
        slots.sort(key=lambda s: (round(s["local"][1] / 6), s["local"][0]))
        booth_slots[key] = []
        for n, s in enumerate(slots, start=1):
            ent_node = B.nearest_node(s["center"], L1, pool)
            s["nav"] = ent_node
            s["id"] = f"{prefix}-{n:02d}"
            s["code"] = f"{code}{n:02d}"
            booth_slots[key].append(s)


def build_wedges():
    """Landscape, gates and services in the six wedges between the districts."""
    services = {
        -90: [("ENTRANCE", "North Gate", 150), ("INFO", "North Info Point", 64)],
        -30: [("LOUNGE", "Orbit VIP Lounge", 120), ("FOOD", "Orbit Food Hall", 80)],
        30: [("FOOD", "Garden Kitchen", 82), ("CHARGING", "Charge Bar East", 120)],
        90: [("ENTRANCE", "Main Gate", 162), ("INFO", "Main Info Desk", 64), ("FIRST_AID", "First Aid", 112)],
        150: [("LOUNGE", "Creator Lounge", 120), ("FOOD", "Pit Lane Diner", 80)],
        210: [("ENTRANCE", "West Gate", 150), ("CHARGING", "Charge Bar West", 100)],
    }
    counter: dict[str, int] = {}
    for deg in WEDGES:
        a = deg % 360
        path = [ring_nodes[a]]
        for r in (58, 80, 104, 128, 152):
            path.append(B.node(polar(r, deg), L1))
        B.chain(path)
        B.add_decor("CORRIDOR", L1, Frame(*polar(47, deg), deg).poly(rect(-3.2, 0, 3.2, 108)))
        # lawns either side of the footpath
        for side in (-1, 1):
            a0, a1 = (deg - 22, deg - 2.6) if side < 0 else (deg + 2.6, deg + 22)
            B.add_decor("LAWN", L1, annular_sector(CX, CY, 52, 158, a0, a1, 4))
        # connect the hall side doors of both neighbours to this footpath
        for n in B.nodes:
            if n["kind"] == "DOOR" and n["levelId"] == L1:
                p = (n["x"], n["y"])
                rr = dist(p, (CX, CY))
                ang = math.degrees(math.atan2(p[1] - CY, p[0] - CX))
                diff = (ang - deg + 540) % 360 - 180
                if 100 < rr < 175 and abs(diff) < 30 and n["id"] not in hall_entrance_nodes.values():
                    B.edge(n["id"], B.nearest_node(p, L1, path))
        for stype, name, r in services[deg]:
            counter[stype] = counter.get(stype, 0) + 1
            sid = f"SRV-{stype.replace('_', '')}-{counter[stype]}"
            off = 9.5 if stype not in ("ENTRANCE",) else 0
            side = 1 if (counter[stype] + deg) % 2 == 0 else -1
            fr = Frame(*polar(r, deg), deg)
            if stype == "ENTRANCE":
                poly = fr.poly(rect(-11, -3, 11, 5))
                h, shape = 5.0, "BOX"
            elif stype == "FOOD":
                poly = fr.poly(rounded_rect(side * off - 8, -6, side * off + 8, 6, 3))
                h, shape = 4.0, "BOX"
            elif stype == "LOUNGE":
                poly = fr.poly(rounded_rect(side * off - 7, -6, side * off + 7, 6, 5))
                h, shape = 4.5, "BOX"
            else:
                poly = fr.poly(rounded_rect(side * 7 - 3, -3, side * 7 + 3, 3, 1.5))
                h, shape = 3.0, "CYLINDER" if stype in ("INFO", "CHARGING") else "BOX"
            ent = fr.to_world(side * 3 if stype not in ("ENTRANCE",) else 0, 0)
            B.add_object(sid, SERVICE_CODES[stype] + str(counter[stype]), "SERVICE", L1, "CORE", name, poly, h, shape,
                         entrance=ent, nav_pool=path, serviceType=stype, description=SERVICE_DESC[stype])
        # trees: scattered on the lawns, never inside a hall, a service building or on a path
        blockers = [[(q["x"], q["y"]) for q in d["points"]] for d in B.decor
                    if d["levelId"] == L1 and d["kind"] in ("FLOOR", "WATER", "PLAZA")]
        blockers += [[(q["x"], q["y"]) for q in o["footprint"]] for o in B.objects if o["levelId"] == L1]
        placed = 0
        for _try in range(400):
            if placed >= 26:
                break
            rr = rng.uniform(55, 165)
            aa = deg + rng.uniform(-24, 24)
            if abs(aa - deg) < 4.5:
                continue
            p = polar(rr, aa)
            if any(point_in_poly(p, poly) or min(dist(p, q) for q in poly) < 4 for poly in blockers):
                continue
            if any(d["kind"] == "TREE" and dist(p, (d["points"][0]["x"], d["points"][0]["y"])) < 7 for d in B.decor[-30:]):
                continue
            B.add_decor("TREE", L1, [p], height=rng.uniform(4, 9), radius=rng.uniform(2.2, 3.6))
            placed += 1
    # restrooms beside every hall entrance
    for i, (key, angle, prefix, code) in enumerate(DISTRICTS, start=1):
        fr = Frame(*polar(80, angle), angle)
        poly = fr.poly(rect(9, -4, 16, 4))
        B.add_object(f"SRV-WC-{i}", f"WC{i}", "SERVICE", L1, "CORE", f"Restrooms · {ZONE_META[key]['short']}", poly, 3.0,
                     entrance=fr.to_world(8.5, 0), serviceType="RESTROOM", description=SERVICE_DESC["RESTROOM"])
    # main avenue + reflecting pools at the Main Gate, a garden plaza at the North Gate
    B.add_decor("CORRIDOR", L1, Frame(*polar(47, 90), 90).poly(rect(-9, 0, 9, 130)), label="Main Avenue")
    B.add_decor("WATER", L1, Frame(*polar(60, 90), 90).poly(rounded_rect(-24, 0, -11, 80, 6)))
    B.add_decor("WATER", L1, Frame(*polar(60, 90), 90).poly(rounded_rect(11, 0, 24, 80, 6)))
    B.add_decor("CORRIDOR", L1, Frame(*polar(47, -90), -90).poly(rect(-7, 0, 7, 112)), label="North Avenue")
    B.add_decor("PLAZA", L1, circle(*polar(176, 90), 22, 40), label="Expo Forecourt")


SERVICE_CODES = dict(INFO="i", FOOD="F", LOUNGE="L", RESTROOM="WC", FIRST_AID="+", ENTRANCE="Gate ", CHARGING="⚡",
                     ELEVATOR="EV", ESCALATOR="ES")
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
)

vertical_links: list[tuple[str, float, str]] = [
    ("ELEVATOR", 30, "EV1"), ("ELEVATOR", 150, "EV2"), ("ELEVATOR", 270, "EV3"),
    ("ESCALATOR", 330, "ES1"), ("ESCALATOR", 210, "ES2"),
]


def build_vertical_l1():
    for stype, deg, code in vertical_links:
        p = polar(29.5, deg)
        kind = "ELEVATOR" if stype == "ELEVATOR" else "ESCALATOR"
        n = B.node(p, L1, kind)
        B.edge(n, ring_nodes[int(round(deg / 15.0) * 15) % 360])
        fr = Frame(*p, deg)
        poly = fr.poly(rect(-2.4, -2.2, 2.4, 2.2) if stype == "ELEVATOR" else rect(-1.8, -4.5, 1.8, 4.5))
        B.add_object(f"SRV-{code}-L1", code, "SERVICE", L1, "CORE",
                     ("Lift " if stype == "ELEVATOR" else "Escalator ") + code[-1] + " → Summit Level", poly,
                     4.0, entrance=p, nav_pool=[n], serviceType=stype, description=SERVICE_DESC[stype])


# ───────────────────────────── level 2 ─────────────────────────────

l2_inner: dict[int, int] = {}
l2_outer: dict[int, int] = {}
room_slots: list[dict] = []
pod_slots: list[dict] = []


def build_level2():
    B.add_decor("FLOOR", L2, annular_sector(CX, CY, 26, 66, 0, 360, 3), height=0.8, zone="CONFERENCE")
    B.add_decor("ROOF", L2, circle(CX, CY, 22, 40), height=18.0, label="The Core (below)")
    B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, 26.5, 36, 0, 360, 4))
    B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, 56.5, 65.5, 0, 360, 3))
    for deg in range(0, 360, 15):
        l2_inner[deg] = B.node(polar(31, deg), L2)
    for deg in range(0, 360, 10):
        l2_outer[deg] = B.node(polar(61, deg), L2)
    for ring in (l2_inner, l2_outer):
        ks = sorted(ring)
        for i, k in enumerate(ks):
            B.edge(ring[k], ring[ks[(i + 1) % len(ks)]])
    hall_angles = [a for _, a, _, _ in DISTRICTS]
    for a in hall_angles:   # gaps through the room band
        aa = a % 360
        mid = B.node(polar(46, a), L2)
        B.chain([l2_inner[aa], mid, l2_outer[aa]])
        B.add_decor("CORRIDOR", L2, annular_sector(CX, CY, 35.5, 57, a - 5, a + 5, 2.5))
    # vertical links
    for stype, deg, code in vertical_links:
        p = polar(29.5, deg)
        n2 = B.node(p, L2, stype)
        B.edge(n2, l2_inner[int(round(deg / 15.0) * 15) % 360])
        n1 = B._node_index[(round(p[0] * 2), round(p[1] * 2), L1)]
        B.edge(n1, n2, step_free=(stype == "ELEVATOR"))
        fr = Frame(*p, deg)
        poly = fr.poly(rect(-2.4, -2.2, 2.4, 2.2) if stype == "ELEVATOR" else rect(-1.8, -4.5, 1.8, 4.5))
        B.add_object(f"SRV-{code}-L2", code, "SERVICE", L2, "CONFERENCE",
                     ("Lift " if stype == "ELEVATOR" else "Escalator ") + code[-1] + " → Expo Floor", poly, 3.0,
                     entrance=p, nav_pool=[n2], serviceType=stype, description=SERVICE_DESC[stype])
    # rooms in the six arcs between the gaps
    inner_pool = list(l2_inner.values())
    outer_pool = list(l2_outer.values())
    arcs = {-90: "SUMMIT", -30: "ROOMS", 30: "STUDIOS", 90: "PRESS", 150: "STUDIOS", 210: "ROOMS"}
    room_no = 0
    studio_no = 0
    for centre, kind in arcs.items():
        a0, a1 = centre - 25, centre + 25
        if kind == "SUMMIT":
            room_slots.append(dict(id="SUM-HALL", code="SUM", kind="HALL", name="Summit Hall", shape="BOX", height=7.0,
                                   poly=annular_sector(CX, CY, 37, 56, a0, a1, 2.5), entrance=polar(36.5, centre),
                                   pool=inner_pool, capacity=500))
        elif kind == "ROOMS":
            for band, (r0, r1, ent_r, pool) in enumerate([(37, 46, 36.5, inner_pool), (46.5, 56, 56.5, outer_pool)]):
                for i in range(3):
                    s0 = a0 + i * (50 / 3) + 0.6
                    s1 = a0 + (i + 1) * (50 / 3) - 0.6
                    room_no += 1
                    room_slots.append(dict(id=f"CNF-R{room_no:02d}", code=f"C{room_no}", kind="MEETING_ROOM",
                                           shape="BOX", height=4.0, poly=annular_sector(CX, CY, r0, r1, s0, s1, 2),
                                           entrance=polar(ent_r, (s0 + s1) / 2), pool=pool,
                                           capacity=[8, 12, 16, 10, 24, 12][(room_no - 1) % 6]))
        elif kind == "STUDIOS":
            for i in range(2):
                studio_no += 1
                s0 = a0 + i * 25 + 0.6
                s1 = a0 + (i + 1) * 25 - 0.6
                room_slots.append(dict(id=f"CNF-W{studio_no:02d}", code=f"W{studio_no}", kind="HALL",
                                       name=f"Studio {studio_no}", shape="BOX", height=5.0,
                                       poly=annular_sector(CX, CY, 37, 56, s0, s1, 2), entrance=polar(36.5, (s0 + s1) / 2),
                                       pool=inner_pool, capacity=[60, 40, 80, 50][studio_no - 1]))
        elif kind == "PRESS":
            room_slots.append(dict(id="CNF-PRESS", code="PR", kind="SERVICE", serviceType="INFO", name="Press Centre",
                                   shape="BOX", height=4.0, poly=annular_sector(CX, CY, 37, 56, a0 + 0.6, centre - 0.6, 2.5),
                                   entrance=polar(36.5, centre - 12), pool=inner_pool,
                                   description="Accredited media only: interview booths, live-stream desk and press kits."))
            room_slots.append(dict(id="CNF-LOUNGE", code="BL", kind="SERVICE", serviceType="LOUNGE",
                                   name="Business Lounge", shape="BOX", height=4.0,
                                   poly=annular_sector(CX, CY, 37, 56, centre + 0.6, a1 - 0.6, 2.5),
                                   entrance=polar(36.5, centre + 12), pool=inner_pool,
                                   description="Hosted meetings, espresso bar and a view over the Core plaza."))
    # skybridges with Launchpad pods
    for key, angle, prefix, code in DISTRICTS:
        fr = Frame(*polar(65.5, angle), angle)
        B.add_decor("BRIDGE", L2, fr.poly(rect(-7.5, 0, 7.5, HALL_IN - 65.5 + 1)), height=0.8, zone="LAUNCHPAD",
                    label=f"Skybridge → {ZONE_META[key]['short']}")
        nodes = [l2_outer[angle % 360]] + [B.node(fr.to_world(0, v), L2) for v in (4, 12, 20, 28)]
        stair = B.node(fr.to_world(0, HALL_IN - 65.5 - 0.5), L2, "STAIRS")
        B.chain(nodes + [stair])
        B.edge(stair, hall_entrance_nodes[key], step_free=False)
        for side in (-1, 1):
            for i in range(3):
                v0 = 2.0 + i * 9.5
                u0, u1 = (-7.2, -2.8) if side < 0 else (2.8, 7.2)
                pod_slots.append(dict(poly=fr.poly(rect(u0, v0 + 0.3, u1, v0 + 8.5)), pool=nodes,
                                      entrance=fr.to_world(side * 2.6, v0 + 4.4), theme=key))
    # services on the outer walkway
    for i, deg in enumerate((-90, 90), start=1):
        fr = Frame(*polar(66.5, deg), deg)
        B.add_object(f"SRV-WC-L2-{i}", f"WC{6 + i}", "SERVICE", L2, "CONFERENCE", "Restrooms · Summit Level",
                     fr.poly(rect(-6, 0, 6, 6)), 3.0, entrance=fr.to_world(0, 0), nav_pool=outer_pool,
                     serviceType="RESTROOM", description=SERVICE_DESC["RESTROOM"])
    fr = Frame(*polar(66.5, 30), 30)
    B.add_object("SRV-FOOD-L2", "F4", "SERVICE", L2, "CONFERENCE", "Skyline Café", fr.poly(rounded_rect(-7, 0, 7, 8, 3)), 3.5,
                 entrance=fr.to_world(0, 0), nav_pool=outer_pool, serviceType="FOOD", description=SERVICE_DESC["FOOD"])
    fr = Frame(*polar(66.5, 150), 150)
    B.add_object("SRV-INFO-L2", "i3", "SERVICE", L2, "CONFERENCE", "Summit Registration", fr.poly(rounded_rect(-5, 0, 5, 6, 2)), 3.0,
                 entrance=fr.to_world(0, 0), nav_pool=outer_pool, serviceType="INFO",
                 description="Workshop check-in, speaker desk and room-booking help.")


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
    pods = exh_content["LAUNCHPAD"]
    for i, s in enumerate(pod_slots, start=1):
        c = pods[(i - 1) % len(pods)]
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
        if d["levelId"] == level and d["kind"] not in ("SITE",):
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
            outline = LAYOUTS[key]()[0]
            boundary = normalize(f.poly(outline))
            anchor = f.to_world(0, 100 if key == "SPACE" else HALL_L + 10)
        elif key == "CORE":
            boundary = normalize(circle(CX, CY, 47, 36))
            anchor = (CX, CY + 60)
        elif key == "CONFERENCE":
            boundary = normalize(circle(CX, CY, 66, 36))
            anchor = (CX, CY - 46)
        else:
            boundary = normalize(circle(CX, CY, HALL_IN + 2, 36))
            anchor = polar(82, 90)
        zones.append(dict(id=key, name=meta["name"], shortName=meta["short"], theme=key, levelId=meta["level"],
                          color=meta["color"], tagline=meta["tagline"], description=meta["description"],
                          boundary=[dict(x=p[0], y=p[1]) for p in boundary],
                          labelAnchor=dict(x=round(anchor[0], 1), y=round(anchor[1], 1)),
                          inspiredBy=meta["inspired"]))
    return zones


def main() -> None:
    preview = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    exh, ses, spk, rooms = load_content()
    build_ring_and_core()
    build_districts()
    build_wedges()
    build_vertical_l1()
    build_level2()
    exhibitors, sessions, speakers, busy = build_people_and_sessions(exh, ses, spk, rooms)
    b1 = bounds_of(L1, 14)
    B.decor.insert(0, dict(kind="SITE", levelId=L1, points=[dict(x=p[0], y=p[1]) for p in normalize(
        rounded_rect(b1["left"], b1["top"], b1["right"], b1["bottom"], 28))], height=0.0, radius=0.0, zoneId=None, label=None))
    b2 = bounds_of(L2, 18)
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
        kinds[o["kind"]] = kinds.get(o["kind"], 0) + 1
    print(f"objects per level {per_level} total={len(B.objects)} kinds={kinds}")
    print(f"exhibitors={len(exhibitors)} sessions={len(sessions)} speakers={len(speakers)} busy={len(busy)} "
          f"decor={len(B.decor)} nodes={len(B.nodes)} edges={len(B.edges)} bytes={OUT.stat().st_size}")
    if preview:
        import preview_svg
        preview_svg.render(venue, preview)


if __name__ == "__main__":
    main()
