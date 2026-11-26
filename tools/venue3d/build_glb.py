"""Builds the architectural 3D model of NEXUS EXPO as a glTF binary (GLB) for the immersive screen.

Run headless from the repository root:

    blender -b --factory-startup --python tools/venue3d/build_glb.py -- \
        --venue app/src/main/assets/venue/nexus_expo_2026.json \
        --out app/src/main/assets/venue3d/nexus_venue.glb [--preview preview.png]

The model is generated from the same venue JSON as the 2D/2.5D map, so every interactive object keeps its id and
position: each one becomes a mesh node named exactly like `VenueObject.id`, which the app uses to highlight the
selected booth. Scenery is merged per material and level to keep the draw-call count low on phones.

Axes: Blender X = venue x (east), Blender Y = -venue y (north), Z = up, metres, centred on Level 1. The glTF exporter
converts to Y-up, so in the app x = east, y = up, z = south.
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

import bmesh
import bpy
from mathutils import Vector

# ───────────────────────────── arguments ─────────────────────────────

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument("--venue", default="app/src/main/assets/venue/nexus_expo_2026.json")
ap.add_argument("--out", default="app/src/main/assets/venue3d/nexus_venue.glb")
ap.add_argument("--preview", default=None)
ap.add_argument("--close", action="store_true")
args = ap.parse_args(argv)

venue = json.loads(Path(args.venue).read_text(encoding="utf-8"))
L1 = next(l for l in venue["levels"] if l["id"] == 1)
CX = (L1["bounds"]["left"] + L1["bounds"]["right"]) / 2.0
CY = (L1["bounds"]["top"] + L1["bounds"]["bottom"]) / 2.0
ELEV = {l["id"]: float(l.get("elevation", 0.0)) for l in venue["levels"]}
ZONES = {z["id"]: z for z in venue["zones"]}


def xy(p) -> tuple[float, float]:
    return (p["x"] - CX, -(p["y"] - CY))


def hex_rgb(h: str) -> tuple[float, float, float]:
    h = h.lstrip("#")[-6:]
    srgb = [int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    # Blender's base colour is linear
    return tuple(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in srgb)


def mix(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


# ───────────────────────────── scene + materials ─────────────────────────────

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene

_materials: dict[str, bpy.types.Material] = {}


def material(name: str, rgb, rough=0.6, metal=0.0, alpha=1.0, emission=None, emission_strength=0.0, coat=0.0):
    if name in _materials:
        return _materials[name]
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    bsdf = next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = (*rgb, 1.0)
    bsdf.inputs["Roughness"].default_value = rough
    bsdf.inputs["Metallic"].default_value = metal
    if "Coat Weight" in bsdf.inputs and coat > 0:
        bsdf.inputs["Coat Weight"].default_value = coat
    if alpha < 1.0:
        bsdf.inputs["Alpha"].default_value = alpha
        try:
            m.surface_render_method = "BLENDED"
        except AttributeError:  # older Blender
            m.blend_method = "BLEND"
    if emission is not None:
        bsdf.inputs["Emission Color"].default_value = (*emission, 1.0)
        bsdf.inputs["Emission Strength"].default_value = emission_strength
    _materials[name] = m
    return m


WHITE = hex_rgb("#F4F5F8")
CONCRETE = hex_rgb("#D9DDE4")
PAVING = hex_rgb("#EEF0F4")
GLASS = hex_rgb("#CFE3F2")
SLATE = hex_rgb("#5B6577")
TIMBER = hex_rgb("#C88A2E")
LAWN = hex_rgb("#9CC48A")
WATER = hex_rgb("#6FA8D6")
ASPHALT = hex_rgb("#3B3F48")

M_SITE = material("Site", CONCRETE, rough=0.92)
M_PAVING = material("Paving", PAVING, rough=0.85)
M_DECK = material("Deck", WHITE, rough=0.7)
M_WALL = material("WallBase", WHITE, rough=0.55)
M_GLASS = material("Glass", GLASS, rough=0.06, alpha=0.28, coat=0.6)
M_DOME_GLASS = material("DomeGlass", mix(GLASS, (1, 1, 1), 0.3), rough=0.08, alpha=0.55, coat=0.8)
M_TIMBER = material("Timber", TIMBER, rough=0.55, metal=0.15)
M_STEEL = material("Steel", hex_rgb("#AEB6C2"), rough=0.3, metal=0.9)
M_LAWN = material("Lawn", LAWN, rough=1.0)
M_WATER = material("Water", WATER, rough=0.05, coat=1.0)
M_ASPHALT = material("Track", ASPHALT, rough=0.8)
M_SCREEN = material("Screen", hex_rgb("#101626"), rough=0.2, emission=hex_rgb("#5B6BFF"), emission_strength=2.5)
M_SERVICE = material("Service", SLATE, rough=0.5)
M_GATE = material("Gate", hex_rgb("#4353FF"), rough=0.35, coat=0.5)
M_FOLIAGE = material("Foliage", hex_rgb("#5E9B5A"), rough=0.9)
M_TRUNK = material("Trunk", hex_rgb("#6B4F3A"), rough=0.9)


def zone_material(zone_id: str, kind: str):
    base = hex_rgb(ZONES.get(zone_id, {}).get("color", "#8A93A8"))
    if kind == "floor":
        return material(f"Floor_{zone_id}", mix(WHITE, base, 0.10), rough=0.65)
    if kind == "stage":
        return material(f"Stage_{zone_id}", mix(base, (0, 0, 0), 0.12), rough=0.35, coat=0.4)
    if kind == "room":
        return material(f"Room_{zone_id}", mix(base, WHITE, 0.55), rough=0.5)
    return material(f"Booth_{zone_id}", mix(base, WHITE, 0.08), rough=0.42, coat=0.25)


# ───────────────────────────── mesh helpers ─────────────────────────────

collection = scene.collection


def new_object(name: str, bm: bmesh.types.BMesh, mat, parent=None) -> bpy.types.Object:
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    mesh.materials.append(mat)
    for p in mesh.polygons:
        p.use_smooth = False
    obj = bpy.data.objects.new(name, mesh)
    collection.objects.link(obj)
    if parent is not None:
        obj.parent = parent
    return obj


def prism(points, z0: float, h: float, bevel: float = 0.0) -> bmesh.types.BMesh:
    """Extruded polygon (closed, flat top) from z0 to z0 + h."""
    bm = bmesh.new()
    verts = [bm.verts.new((x, y, z0)) for x, y in points]
    if len(verts) < 3:
        return bm
    try:
        face = bm.faces.new(verts)
    except ValueError:
        return bm
    if face.normal.z < 0:
        face.normal_flip()
    res = bmesh.ops.extrude_face_region(bm, geom=[face])
    top = [v for v in res["geom"] if isinstance(v, bmesh.types.BMVert)]
    bmesh.ops.translate(bm, verts=top, vec=(0, 0, h))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    if bevel > 0 and h > bevel * 3:
        edges = [e for e in bm.edges if all(abs(v.co.z - (z0 + h)) < 1e-4 for v in e.verts)]
        bmesh.ops.bevel(bm, geom=edges, offset=bevel, segments=1, affect="EDGES", clamp_overlap=True)
    return bm


def slab(points, z: float, thickness: float = 0.05) -> bmesh.types.BMesh:
    return prism(points, z - thickness, thickness)


def cylinder(cx: float, cy: float, r: float, z0: float, h: float, segments: int = 32) -> bmesh.types.BMesh:
    pts = [(cx + r * math.cos(2 * math.pi * i / segments), cy + r * math.sin(2 * math.pi * i / segments)) for i in range(segments)]
    return prism(pts, z0, h)


def dome(cx: float, cy: float, r: float, z0: float, h: float) -> bmesh.types.BMesh:
    """Hemisphere of radius r scaled to height h, sitting on z0."""
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=32, v_segments=16, radius=r)
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if v.co.z < -1e-4], context="VERTS")
    for v in bm.verts:
        v.co.z = v.co.z * (h / r) + z0
        v.co.x += cx
        v.co.y += cy
    return bm


def ribbon(points, z: float, width: float, closed: bool) -> bmesh.types.BMesh:
    """Flat strip of [width] following a polyline."""
    bm = bmesh.new()
    n = len(points)
    if n < 2:
        return bm
    left, right = [], []
    for i in range(n):
        a = Vector(points[i - 1] if (i > 0 or closed) else points[i])
        b = Vector(points[(i + 1) % n] if (i < n - 1 or closed) else points[i])
        d = (b - a)
        if d.length < 1e-6:
            d = Vector((1, 0))
        d.normalize()
        nrm = Vector((-d.y, d.x)) * (width / 2)
        p = Vector(points[i])
        left.append(bm.verts.new((p.x + nrm.x, p.y + nrm.y, z)))
        right.append(bm.verts.new((p.x - nrm.x, p.y - nrm.y, z)))
    segs = n if closed else n - 1
    for i in range(segs):
        j = (i + 1) % n
        try:
            f = bm.faces.new([left[i], right[i], right[j], left[j]])
            if f.normal.z < 0:
                f.normal_flip()
        except ValueError:
            pass
    return bm


def wall_ring(points, z0: float, h: float, t: float) -> bmesh.types.BMesh:
    """Thin walls of thickness [t] along every edge of a closed polygon."""
    bm = bmesh.new()
    n = len(points)
    for i in range(n):
        a = Vector(points[i]); b = Vector(points[(i + 1) % n])
        d = b - a
        if d.length < 0.3:
            continue
        nrm = Vector((-d.y, d.x)).normalized() * (t / 2)
        quad = [a + nrm, b + nrm, b - nrm, a - nrm]
        sub = prism([(q.x, q.y) for q in quad], z0, h)
        tmp = bpy.data.meshes.new("tmp")
        sub.to_mesh(tmp); sub.free()
        bm.from_mesh(tmp)
        bpy.data.meshes.remove(tmp)
    return bm


# merged scenery per (level, material)
_scenery: dict[tuple[int, str], bmesh.types.BMesh] = {}


def add_scenery(level: int, mat, part: bmesh.types.BMesh):
    key = (level, mat.name)
    target = _scenery.get(key)
    if target is None:
        target = bmesh.new()
        _scenery[key] = target
    tmp = bpy.data.meshes.new("tmp")
    part.to_mesh(tmp); part.free()
    target.from_mesh(tmp)
    bpy.data.meshes.remove(tmp)


def centroid(points):
    xs = [p[0] for p in points]; ys = [p[1] for p in points]
    return sum(xs) / len(xs), sum(ys) / len(ys)


def radius_of(points, c):
    return max(math.hypot(p[0] - c[0], p[1] - c[1]) for p in points)


# ───────────────────────────── build ─────────────────────────────

levels = {}
for lv in venue["levels"]:
    empty = bpy.data.objects.new(f"LEVEL_{lv['id']}", None)
    collection.objects.link(empty)
    levels[lv["id"]] = empty

for d in venue["decor"]:
    lv = d["levelId"]
    z = ELEV.get(lv, 0.0)
    pts = [xy(p) for p in d["points"]]
    kind = d["kind"]
    if kind == "SITE":
        add_scenery(lv, M_SITE, slab(pts, z - 0.02, 0.6))
    elif kind in ("PLAZA",):
        add_scenery(lv, M_PAVING, slab(pts, z + 0.03, 0.05))
    elif kind == "CORRIDOR":
        add_scenery(lv, M_PAVING if lv == 1 else M_DECK, slab(pts, z + (0.02 if lv == 1 else 0.05), 0.05 if lv == 1 else 0.5))
    elif kind == "LAWN":
        add_scenery(lv, M_LAWN, slab(pts, z + 0.04, 0.05))
    elif kind == "WATER":
        add_scenery(lv, M_WATER, slab(pts, z + 0.035, 0.05))
    elif kind == "FLOOR":
        zone = d.get("zoneId") or ""
        add_scenery(lv, zone_material(zone, "floor"), slab(pts, z + 0.08, 0.5 if lv > 1 else 0.12))
        if lv == 1:
            # architectural shell: white plinth + glass curtain wall, open to the visitor's eye
            add_scenery(lv, M_WALL, wall_ring(pts, z, 0.9, 0.35))
            add_scenery(lv, M_GLASS, wall_ring(pts, z + 0.9, 4.2, 0.12))
        else:
            add_scenery(lv, M_GLASS, wall_ring(pts, z, 1.1, 0.08))
    elif kind == "BRIDGE":
        add_scenery(lv, M_DECK, slab(pts, z + 0.05, 0.45))
        add_scenery(lv, M_GLASS, wall_ring(pts, z + 0.05, 1.1, 0.06))
    elif kind == "RING":
        c = centroid(pts)  # the annulus is symmetric about The Core, not about the level's bounding box
        rs = sorted(math.hypot(p[0] - c[0], p[1] - c[1]) for p in pts)
        r_in, r_out = rs[0], rs[-1]
        top = z + max(d.get("height", 9.0), 6.0)
        seg = 96
        ring = bmesh.new()
        outer = [ring.verts.new((c[0] + r_out * math.cos(2 * math.pi * i / seg), c[1] + r_out * math.sin(2 * math.pi * i / seg), top)) for i in range(seg)]
        inner = [ring.verts.new((c[0] + r_in * math.cos(2 * math.pi * i / seg), c[1] + r_in * math.sin(2 * math.pi * i / seg), top)) for i in range(seg)]
        for i in range(seg):
            j = (i + 1) % seg
            ring.faces.new([outer[i], outer[j], inner[j], inner[i]])
        bmesh.ops.recalc_face_normals(ring, faces=ring.faces[:])
        geom = bmesh.ops.extrude_face_region(ring, geom=ring.faces[:])
        bmesh.ops.translate(ring, verts=[v for v in geom["geom"] if isinstance(v, bmesh.types.BMVert)], vec=(0, 0, -0.7))
        bmesh.ops.recalc_face_normals(ring, faces=ring.faces[:])
        add_scenery(lv, M_TIMBER, ring)
        for i in range(24):  # slim columns carrying the canopy
            a = 2 * math.pi * (i + 0.5) / 24
            r = (r_in + r_out) / 2
            add_scenery(lv, M_STEEL, cylinder(c[0] + r * math.cos(a), c[1] + r * math.sin(a), 0.28, z, top - z - 0.7, 10))
    elif kind == "TRACK":
        add_scenery(lv, M_ASPHALT, ribbon(pts, z + 0.06, 4.6, closed=True))
    elif kind == "SCREEN":
        if len(pts) >= 2:
            a, b = Vector(pts[0]), Vector(pts[-1])
            dvec = (b - a).normalized() * 0.0
            nrm = Vector((-(b - a).y, (b - a).x)).normalized() * 0.15
            quad = [a + nrm, b + nrm, b - nrm, a - nrm]
            add_scenery(lv, M_SCREEN, prism([(q.x, q.y) for q in quad], z + 1.5, max(d.get("height", 5.0) - 1.5, 2.0)))
    elif kind == "PLANTER":
        add_scenery(lv, M_WALL, prism(pts, z, 0.55))
        add_scenery(lv, M_LAWN, slab(pts, z + 0.6, 0.06))
    elif kind == "TREE":
        if pts:
            x, y = pts[0]
            r = max(d.get("radius", 2.5), 1.2)
            h = max(d.get("height", 5.0), 3.0)
            add_scenery(lv, M_TRUNK, cylinder(x, y, r * 0.12, z, h * 0.55, 8))
            crown = bmesh.new()
            bmesh.ops.create_icosphere(crown, subdivisions=2, radius=r)
            for v in crown.verts:
                v.co.z = v.co.z * 0.85 + z + h * 0.6
                v.co.x += x; v.co.y += y
            add_scenery(lv, M_FOLIAGE, crown)
    # ROOF lines and unknown kinds are 2D-only cues

for (lv, mat_name), bm in _scenery.items():
    new_object(f"SCENERY_L{lv}_{mat_name}", bm, bpy.data.materials[mat_name], levels[lv])

# interactive objects: one node per id
for o in venue["objects"]:
    lv = o["levelId"]
    z = ELEV.get(lv, 0.0) + (0.05 if lv == 1 else 0.1)
    pts = [xy(p) for p in o["footprint"]]
    h = max(float(o.get("height", 3.0)), 0.6)
    kind, shape = o["kind"], o.get("shape", "BOX")
    zone = o.get("zoneId", "")
    if kind == "SERVICE":
        mat = M_GATE if o.get("serviceType") == "ENTRANCE" else M_SERVICE
    elif kind in ("STAGE", "HALL"):
        mat = zone_material(zone, "stage")
    elif kind == "MEETING_ROOM":
        mat = zone_material(zone, "room")
    else:
        mat = zone_material(zone, "booth")
    c = centroid(pts)
    if shape == "DOME":
        r = radius_of(pts, c)
        bm = cylinder(c[0], c[1], r, z, h * 0.35)
        top = dome(c[0], c[1], r * 0.98, z + h * 0.35, h * 0.65)
        tmp = bpy.data.meshes.new("tmp"); top.to_mesh(tmp); top.free()
        drum = new_object(o["id"], bm, mat, levels[lv])
        cap_bm = bmesh.new(); cap_bm.from_mesh(tmp); bpy.data.meshes.remove(tmp)
        new_object(o["id"] + "__cap", cap_bm, M_DOME_GLASS if o["id"] == "CORE-HALL" else zone_material(zone, "stage"), drum)
    elif shape == "CYLINDER":
        r = radius_of(pts, c)
        new_object(o["id"], cylinder(c[0], c[1], r, z, h), mat, levels[lv])
    else:
        bevel = 0.12 if kind in ("BOOTH", "PAVILION") else 0.08
        new_object(o["id"], prism(pts, z, h, bevel=bevel), mat, levels[lv])

# ───────────────────────────── export ─────────────────────────────

out = Path(args.out)
out.parent.mkdir(parents=True, exist_ok=True)
bpy.ops.export_scene.gltf(
    filepath=str(out),
    export_format="GLB",
    export_yup=True,
    export_apply=True,
    export_lights=False,
    export_cameras=False,
    export_extras=False,
    export_draco_mesh_compression_enable=False,
)
tris = sum(len(p.vertices) - 2 for ob in bpy.data.objects if ob.type == "MESH" for p in ob.data.polygons)
print(f"GLB written: {out} ({out.stat().st_size / 1024:.0f} KiB), objects={len(venue['objects'])}, "
      f"meshes={sum(1 for ob in bpy.data.objects if ob.type == 'MESH')}, ~triangles={tris}")

# ───────────────────────────── optional preview render ─────────────────────────────

if args.preview:
    world = bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    bg.inputs["Color"].default_value = (0.92, 0.94, 0.97, 1)
    bg.inputs["Strength"].default_value = 0.9
    sun = bpy.data.lights.new("Sun", "SUN"); sun.energy = 3.2; sun.angle = math.radians(6)
    sun_obj = bpy.data.objects.new("Sun", sun); collection.objects.link(sun_obj)
    sun_obj.rotation_euler = (math.radians(48), math.radians(8), math.radians(-35))
    cam = bpy.data.cameras.new("Cam"); cam.lens = 38
    cam_obj = bpy.data.objects.new("Cam", cam); collection.objects.link(cam_obj)
    cam_obj.location = (-60, -110, 70) if args.close else (-150, -230, 210)
    direction = (Vector((0, 20, 0)) if args.close else Vector((0, 10, 0))) - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam_obj
    for engine in ("BLENDER_EEVEE_NEXT", "BLENDER_EEVEE", "CYCLES"):
        try:
            scene.render.engine = engine
            break
        except TypeError:
            continue
    if scene.render.engine == "CYCLES":
        scene.cycles.samples = 24
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 860
    scene.render.filepath = str(Path(args.preview).resolve())
    bpy.ops.render.render(write_still=True)
    print(f"preview: {args.preview}")
