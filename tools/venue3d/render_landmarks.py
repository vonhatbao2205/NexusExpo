"""Render the map's landmark portraits with Blender, from the immersive venue model."""

from __future__ import annotations

import argparse
import json
import math
import sys
import tempfile
from pathlib import Path

import bmesh
import bpy
from mathutils import Vector

ASSETS = Path("app/src/main/assets")
parser = argparse.ArgumentParser()
parser.add_argument("--venue", type=Path, default=ASSETS / "venue/nexus_expo_2026.json")
parser.add_argument("--out", type=Path, default=ASSETS / "landmarks")
options = parser.parse_args(sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else [])
# The GLB builder also exports at import time. Keep that intermediate in a temporary directory.
with tempfile.TemporaryDirectory() as scratch:
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    sys.argv = [sys.argv[0], "--", "--venue", str(options.venue), "--out", str(Path(scratch) / "venue.glb")]
    import build_glb as model

scene = model.scene
venue = model.venue
INK = model.material("Enamel", model.hex_rgb("#203645"), rough=0.25, coat=0.4)
GLASS = model.material("Glazing", model.hex_rgb("#345E73"), rough=0.15, metal=0.55, coat=0.6)
CREAM = model.material("Porcelain", model.hex_rgb("#F5EDCF"), rough=0.36, coat=0.25)
BRASS = model.material("Champagne", model.hex_rgb("#DBAA66"), rough=0.29, metal=0.55)
CONTEXT = model.material("Surroundings", model.hex_rgb("#C9CAC7"), rough=0.82)
ROBOT = model.material("Safety orange", model.hex_rgb("#F08226"), rough=0.29, metal=0.22)
SOLAR = model.material("Solar array", model.hex_rgb("#193D72"), rough=0.23, metal=0.48)
LEAVES = model.material("Tree canopy", model.hex_rgb("#528B4F"), rough=0.9)
LEDS = [
    model.material("LED " + h, model.hex_rgb(h), emission=model.hex_rgb(h), emission_strength=1.35)
    for h in ("#7AF7F1", "#FF69BA", "#8F81F5")
]


def add_mesh(mesh, mat):
    return model.new_object("Exhibit detail", mesh, mat)


def beam(a, b, radius, mat, radius_end=None):
    """Tapered tube between two world-space points."""
    delta = b - a
    mesh = bmesh.new()
    bmesh.ops.create_cone(
        mesh,
        cap_ends=True,
        segments=16,
        radius1=radius,
        radius2=radius if radius_end is None else radius_end,
        depth=delta.length,
    )
    obj = add_mesh(mesh, mat)
    obj.location = (a + b) / 2
    obj.rotation_euler = delta.to_track_quat("Z", "Y").to_euler()
    for face in obj.data.polygons:
        face.use_smooth = len(face.vertices) <= 4
    return obj


def bead(p, radius, mat, scale=(1, 1, 1)):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, radius=radius, location=p)
    obj = bpy.context.object
    obj.scale = scale
    obj.data.materials.append(mat)


def panel(points, mat):
    mesh = bpy.data.meshes.new("Panel")
    mesh.from_pydata(points, [], [tuple(range(len(points)))])
    obj = bpy.data.objects.new("Panel", mesh)
    scene.collection.objects.link(obj)
    mesh.materials.append(mat)
    return obj


def printed_sign(image_file):
    """Use the actual exhibitor illustration as a printed panel in the miniature."""
    mat = model.material("Print " + image_file.stem, (1, 1, 1), rough=0.58)
    nodes = mat.node_tree.nodes
    texture = nodes.new("ShaderNodeTexImage")
    texture.image = bpy.data.images.load(str(image_file.resolve()), check_existing=True)
    mat.node_tree.links.new(
        texture.outputs["Color"], next(n for n in nodes if n.type == "BSDF_PRINCIPLED").inputs["Base Color"]
    )
    return mat


class Exhibit:
    """Local metres follow the long axis of the real footprint, including the curved Summit wings."""

    def __init__(self, obj):
        self.data = obj
        self.pts = [Vector(model.xy(p)) for p in obj["footprint"]]
        self.c = sum(self.pts, Vector((0, 0))) / len(self.pts)
        rel = [p - self.c for p in self.pts]
        angle = 0.5 * math.atan2(2 * sum(p.x * p.y for p in rel), sum(p.x**2 - p.y**2 for p in rel))
        self.u = Vector((math.cos(angle), math.sin(angle)))
        self.v = Vector((-self.u.y, self.u.x))
        self.width, self.depth = [max(p.dot(a) for p in rel) - min(p.dot(a) for p in rel) for a in (self.u, self.v)]
        self.z = model.ELEV[obj["levelId"]] + (0.05 if obj["levelId"] == 1 else 0.1)
        self.h = obj["height"]
        self.accent = model.zone_material(obj["zoneId"], "stage")

    def point(self, x, y, z):
        p = self.c + self.u * x + self.v * y
        return Vector((p.x, p.y, self.z + z))

    def box(self, x, y, z, w, d, h, mat):
        pts = [self.point(x + a * w / 2, y + b * d / 2, 0).xy for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        add_mesh(model.prism(pts, self.z + z, h, min(w, d, h) * 0.07), mat)

    def tube(self, a, b, r, mat, end=None):
        beam(self.point(*a), self.point(*b), r, mat, end)

    def envelope(self):
        # A continuous window ribbon follows even the curved corridor-facing walls.
        pts = self.pts
        h = self.h
        if self.data["shape"] == "DOME":
            rad = model.radius_of(pts, self.c)
            pts = [self.c + Vector((math.cos(a * math.tau / 40), math.sin(a * math.tau / 40))) * rad for a in range(40)]
            h *= 0.35
        for i, a in enumerate(pts):
            b = pts[(i + 1) % len(pts)]
            length = (b - a).length
            normal = Vector((-(b - a).y, (b - a).x)).normalized() * 0.035
            # The venue generator uses both polygon windings.
            if normal.dot((a + b) / 2 - self.c) < 0:
                normal.negate()
            a = a + normal
            b = b + normal
            count = max(1, round(length / max(1.3, h * 0.52)))
            for j in range(count):
                left = a.lerp(b, (j + 0.06) / count)
                right = a.lerp(b, (j + 0.94) / count)
                panel(
                    [
                        (left.x, left.y, self.z + 0.17 * h),
                        (right.x, right.y, self.z + 0.17 * h),
                        (right.x, right.y, self.z + 0.75 * h),
                        (left.x, left.y, self.z + 0.75 * h),
                    ],
                    GLASS,
                )

    def robot_arm(self, x, size, flip=1):
        def at(p):
            return self.point(x + flip * size * p[0], 0, self.h + size * p[1])

        joints = [(0, 0.10), (-0.23, 0.56), (0.25, 0.9), (0.38, 0.65)]
        beam(at((0, 0)), at((0, 0.13)), 0.18 * size, INK, 0.15 * size)
        for a, b in zip(joints, joints[1:]):
            beam(at(a), at(b), 0.092 * size, ROBOT, 0.067 * size)
        for p in joints:
            bead(at(p), 0.106 * size, INK)
        for sign in (-1, 1):
            beam(at(joints[-1]), at((0.38 + sign * 0.075, 0.56)), 0.029 * size, CREAM)

    def marquee(self, file):
        s = min(self.width * 0.5, self.depth * 0.67, self.h * 1.1)
        x = -0.16 * self.width
        y = -0.18 * self.depth
        self.box(x, y, self.h, s * 0.15, s * 0.18, s * 0.30, INK)
        self.box(x, y, self.h + s * 0.15, s, s * 0.12, s, BRASS)
        y -= s * 0.065
        p = self.h + s * 0.65
        ob = panel(
            [self.point(x + a * s * 0.46, y, p + b * s * 0.46) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))],
            printed_sign(file),
        )
        uv = ob.data.uv_layers.new()
        for i, coord in enumerate(((0, 0), (1, 0), (1, 1), (0, 1))):
            uv.data[i].uv = coord

    def dome(self):
        radius = model.radius_of(self.pts, self.c) * 0.98
        cap = bpy.data.objects[self.data["id"] + "__cap"]
        if self.data["id"] == "CORE-HALL":
            cap.data.materials[0] = GLASS
        if self.data["id"] == "ART-STAGE":
            for suffix, color in enumerate(("#7E4FEA", "#487CBE", "#D26BB7", "#7447BC")):
                cap.data.materials.append(
                    model.material("Prism facet " + str(suffix), model.hex_rgb(color), metal=0.4, rough=0.21, coat=0.35)
                )
            for face in cap.data.polygons:
                v = face.center
                lon = math.atan2(v.y - self.c.y, v.x - self.c.x) / math.tau
                face.material_index = 1 + (math.floor(lon * 8) + int(v.z / self.h * 3)) % 4
        else:
            for face in cap.data.polygons:
                face.use_smooth = True

        def on_cap(t, a):
            r = radius * math.cos(t)
            return self.point(r * math.cos(a), r * math.sin(a), self.h * (0.35 + 0.65 * math.sin(t)) + 0.035)

        core = self.data["id"] == "CORE-HALL"
        ribs = 16 if core else 10
        for i in range(ribs):
            a = math.tau * i / ribs
            for j in range(7):
                # At the Core, the spiralling mullions cross three horizontal glazing rings.
                lead = 0.11 if core else 0
                beam(
                    on_cap(j * math.pi / 14, a + j * lead),
                    on_cap((j + 1) * math.pi / 14, a + (j + 1) * lead),
                    radius * 0.012,
                    BRASS if core else CREAM,
                )
        circles = (1, 3, 5) if core else (2,) if self.data["id"] == "SPC-31" else ()
        for j in circles:
            for i in range(40):
                beam(
                    on_cap(j * math.pi / 14, i * math.tau / 40),
                    on_cap(j * math.pi / 14, (i + 1) * math.tau / 40),
                    radius * 0.011,
                    CREAM,
                )
        beam(self.point(0, 0, self.h - 0.01), self.point(0, 0, self.h + 0.04 * radius), radius * 0.14, BRASS)
        beam(self.point(0, 0, self.h + 0.04 * radius), self.point(0, 0, self.h + 0.05 * radius), radius * 0.11, GLASS)

    def satellite(self):
        s = self.width * 0.34
        x, y, z = -0.14 * self.width, -0.46 * self.depth, self.h * 0.90
        self.tube((x, y, 0), (x, y, z), s * 0.06, BRASS)
        self.box(x, y, z, s * 0.42, s * 0.46, s * 0.5, BRASS)
        for side in (-1, 1):
            self.box(x + side * s * 0.57, y, z + s * 0.22, s * 0.67, s * 0.52, s * 0.07, SOLAR)
            for i in range(3):
                self.box(x + side * s * (0.3 + i * 0.22), y, z + s * 0.29, s * 0.018, s * 0.50, s * 0.018, CREAM)

    def rocket(self):
        s = self.width * 0.85
        x, y = -0.40 * self.width, -0.37 * self.depth
        self.tube((x, y, 0), (x, y, s * 0.13), s * 0.21, INK)
        self.tube((x, y, s * 0.13), (x, y, s * 0.75), s * 0.095, CREAM)
        self.tube((x, y, s * 0.75), (x, y, s), s * 0.096, ROBOT, 0)
        for a in (0, 2.1, 4.2):
            dx, dy = math.cos(a), math.sin(a)
            panel(
                [
                    self.point(x + dx * r * s, y + dy * r * s, h * s)
                    for r, h in ((0.08, 0.20), (0.22, 0.13), (0.19, 0.29), (0.08, 0.48))
                ],
                ROBOT,
            )
        bead(self.point(x, y - 0.085 * s, 0.63 * s), s * 0.052, GLASS)

    def display(self, x, w, height):
        bottom = self.h + height * 0.15
        self.box(x, 0, self.h, w * 0.12, 0.5, height * 0.4, BRASS)
        self.box(x, 0, bottom, w, 0.5, height, INK)
        # Sweeping ribbons stand in for motion graphics on the LED wall.
        for j in range(3):
            path = []
            for i in range(17):
                t = i / 16
                y = bottom + height * (0.22 + 0.20 * j + 0.13 * math.sin(t * math.tau + j * 0.65))
                path.append((x + w * (t - 0.5) * 0.94, y))
            for a, b in zip(path, path[1:]):
                panel(
                    [
                        self.point(xx, -0.27, zz)
                        for xx, zz in (a, b, (b[0], b[1] + height * 0.065), (a[0], a[1] + height * 0.065))
                    ],
                    LEDS[j],
                )

    def amphitheatre(self):
        # The two arcs of seats share the centre and sweep of the venue footprint.
        half = len(self.pts) // 2
        inner = self.pts[:half]
        outer = self.pts[half:][::-1]
        for i in range(5):
            pts = [a.lerp(b, i / 5) for a, b in zip(inner, outer)] + [
                a.lerp(b, (i + 1) / 5) for a, b in zip(reversed(inner), reversed(outer))
            ]
            add_mesh(model.prism(pts, self.z + self.h, 0.24 + i * 0.53), BRASS if i % 2 == 0 else CREAM)
        for i in (2, 8, 15):
            p = outer[i].lerp(inner[i], -0.15)
            beam(Vector((*p, self.z)), Vector((*p, self.z + 3.6)), 0.24, BRASS)
            bead(Vector((*p, self.z + 4.4)), 1.7, LEAVES, (0.89, 0.89, 1.2))

    def dress(self):
        o = self.data
        self.envelope()
        if o["shape"] == "DOME":
            self.dome()
        if o["id"] == "SPC-STAGE":
            self.rocket()
        elif o["id"] == "SPC-32":
            self.satellite()
        elif o["id"] == "ROB-STAGE":
            self.box(0, 0, self.h, self.width * 0.9, self.depth * 0.8, 0.15, INK)
            self.robot_arm(-0.21 * self.width, self.width * 0.44)
            self.robot_arm(0.22 * self.width, self.width * 0.28, -1)
        elif o["id"] == "GAM-STAGE":
            self.display(0, self.width * 0.68, self.width * 0.36)
            for x in (-0.39 * self.width, 0.39 * self.width):
                self.box(x, 0, self.h, self.width * 0.06, 1.4, self.width * 0.31, INK)
                for i in range(3):
                    self.box(x, -0.72, self.h + self.width * (0.05 + i * 0.10), self.width * 0.042, 0.08, 0.13, LEDS[0])
            for i in range(3):
                self.box(
                    0,
                    -self.depth * (0.12 + i * 0.085),
                    self.h,
                    self.width * 0.52,
                    self.depth * 0.08,
                    (3 - i) * 0.55,
                    CREAM,
                )
        elif o["id"] == "GRN-STAGE":
            self.amphitheatre()
        elif o["id"] == "MOB-STAGE":
            for i in range(4):
                self.box(
                    0,
                    self.depth * (i * 0.21 - 0.33),
                    self.h,
                    self.width * 0.95,
                    self.depth * 0.21,
                    (i + 1) * 0.50,
                    CREAM,
                )
            for x in (-0.43 * self.width, 0.43 * self.width):
                self.tube((x, 2, self.h), (x, 2, self.h + 5), 0.2, BRASS)
            self.box(0, self.depth * 0.29, self.h + 5, self.width * 0.98, self.depth * 0.51, 0.45, self.accent)
        elif o["kind"] == "PAVILION":
            if o["shape"] != "DOME":
                self.marquee(ASSETS / "logos" / (o["exhibitorId"] + ".webp"))
            if o["zoneId"] == "ROBOTICS":
                self.robot_arm(self.width * 0.22, self.width * 0.37, -1)
            elif o["zoneId"] == "GREEN":
                for i in range(3):
                    p = self.point(self.width * 0.22, self.depth * (i - 1) * 0.22, self.h + 0.65)
                    bead(p, self.depth * 0.12, LEAVES, (1, 1, 1.25))
            elif o["zoneId"] == "MOBILITY":
                x, w = self.width * 0.20, self.width * 0.28
                if o["id"] == "MOB-22":
                    for i in range(4):
                        self.box(x, self.depth * (i - 1.5) * 0.11, self.h, w, 0.21, 0.05, CREAM)
                else:
                    self.box(x, 0, self.h, w * 0.8, self.depth * 0.5, 0.26, INK)
                    self.box(x, 0, self.h + 0.26, w, self.depth * 0.51, 0.85, CREAM)
                    self.box(x, 0, self.h + 0.75, w * 1.02, self.depth * 0.48, 0.36, GLASS)
                    self.box(x, 0, self.h + 1.1, w * 0.94, self.depth * 0.45, 0.10, BRASS)
            elif o["zoneId"] in ("DIGITAL_ARTS", "GAMING"):
                for i in range(4):
                    self.box(
                        self.width * 0.20,
                        (i - 1.5) * self.depth * 0.17,
                        self.h,
                        self.width * 0.26,
                        0.33,
                        self.h * (0.27 + 0.12 * i),
                        LEDS[i % 3],
                    )
        elif o["kind"] in ("MEETING_ROOM", "HALL") and o["shape"] != "DOME":
            if o["kind"] == "MEETING_ROOM":
                self.box(0, 0, self.h, self.width * 0.50, self.depth * 0.28, 0.65, BRASS)
                for x in (-0.16 * self.width, 0.16 * self.width):
                    for y in (-0.23 * self.depth, 0.23 * self.depth):
                        self.box(x, y, self.h, 1.1, 0.95, 0.62, INK)
                        self.box(x, y + math.copysign(0.37, y), self.h + 0.6, 1.1, 0.19, 0.74, GLASS)
            elif o["id"] == "SUM-HALL":
                for i in range(6):
                    x = (i - 2.5) * self.width * 0.13
                    self.box(x, 0, self.h, self.width * 0.1, self.depth * 0.48, 1.1, GLASS)
                    for y in (-self.depth * 0.19, self.depth * 0.19):
                        self.tube((x, y, self.h + 1.1), (x, y, self.h + 3.2), 0.11, BRASS)
                    self.box(x, 0, self.h + 3.2, self.width * 0.12, self.depth * 0.55, 0.25, CREAM)
            else:
                for i in range(5):
                    self.box(
                        (i - 2) * self.width * 0.14,
                        0,
                        self.h,
                        self.width * 0.09,
                        self.depth * 0.43,
                        0.55 + 0.2 * (2 - abs(i - 2)),
                        GLASS,
                    )
                if o["id"].startswith("CNF-W"):
                    font = bpy.data.curves.new("Studio number", "FONT")
                    font.body = str(int(o["id"][-2:]))
                    font.align_x, font.align_y = "CENTER", "CENTER"
                    font.size, font.extrude = self.h * 1.65, 0.19
                    sign = bpy.data.objects.new("Studio number", font)
                    scene.collection.objects.link(sign)
                    sign.location = self.point(0, -self.depth * 0.29, self.h + font.size * 0.36)
                    sign.rotation_euler = (math.pi / 2, 0, math.atan2(self.u.y, self.u.x))
                    font.materials.append(CREAM)


def stage():
    scene.render.engine = "CYCLES"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.18
    scene.cycles.samples = 24
    scene.cycles.use_denoising = True
    scene.render.resolution_x = scene.render.resolution_y = 256
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "WEBP"
    scene.render.image_settings.quality = 82
    scene.render.image_settings.color_mode = "RGB"
    bloom = bpy.data.node_groups.new("Highlight bloom", "CompositorNodeTree")
    bloom.interface.new_socket(name="Image", in_out="OUTPUT", socket_type="NodeSocketColor")
    source = bloom.nodes.new("CompositorNodeRLayers")
    glare = bloom.nodes.new("CompositorNodeGlare")
    glare.inputs["Type"].default_value = "Fog Glow"
    glare.inputs["Threshold"].default_value = 2.8
    glare.inputs["Strength"].default_value = 0.1
    bloom.links.new(source.outputs["Image"], glare.inputs["Image"])
    bloom.links.new(glare.outputs["Image"], bloom.nodes.new("NodeGroupOutput").inputs["Image"])
    scene.compositing_node_group = bloom
    world = bpy.data.worlds.new("Sky fill")
    scene.world = world
    world.use_nodes = True
    bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    bg.inputs["Color"].default_value = (0.77, 0.86, 1, 1)
    bg.inputs["Strength"].default_value = 0.46
    bpy.ops.object.light_add(type="SUN")
    sun = bpy.context.object
    sun.data.energy, sun.data.angle, sun.data.color = 3.1, math.radians(12), (1, 0.88, 0.72)
    bpy.ops.object.camera_add()
    camera = bpy.context.object
    camera.data.type, camera.data.clip_end = "ORTHO", 800
    scene.camera = camera
    bpy.ops.mesh.primitive_plane_add(size=800, location=(0, 0, -1))
    bpy.context.object.data.materials.append(CONTEXT)
    bpy.ops.object.light_add(type="AREA")
    softbox = bpy.context.object
    softbox.data.shape = "RECTANGLE"
    return camera, sun, softbox


def photograph(ex, cam, sun, softbox, out):
    # Frame the hero and its props in camera space, ignoring neighbouring parcels in the crop.
    originals = set(scene.objects)
    hero = bpy.data.objects[ex.data["id"]]
    ex.dress()
    props = set(scene.objects) - originals
    azimuth = 0.95 if ex.width > ex.depth * 2.5 else 0.42
    direction = (ex.point(azimuth, -1, 0.84) - ex.point(0, 0, 0)).normalized()
    rotation = (-direction).to_track_quat("-Z", "Y")
    cam.rotation_euler = rotation.to_euler()
    sun.rotation_euler = (ex.point(1, 0.35, -1.6) - ex.point(0, 0, 0)).to_track_quat("-Z", "Y").to_euler()
    bpy.context.view_layer.update()
    points = []
    for ob in [hero, *hero.children, *props]:
        if ob.type == "MESH":
            points.extend(rotation.inverted() @ (ob.matrix_world @ v.co) for v in ob.data.vertices)
        else:
            points.extend(rotation.inverted() @ (ob.matrix_world @ Vector(p)) for p in ob.bound_box)
    lo = Vector([min(p[i] for p in points) for i in range(3)])
    hi = Vector([max(p[i] for p in points) for i in range(3)])
    cam.data.ortho_scale = max(hi.x - lo.x, hi.y - lo.y) * 1.24
    cam.location = rotation @ ((hi + lo) / 2) + direction * 200
    # A broad studio light catches the glaze and gives the glass a readable reflection at 28 dp.
    span = cam.data.ortho_scale
    softbox.location = ex.point(-span * 0.34, span * 0.36, span * 0.97)
    softbox.rotation_euler = (ex.point(0, 0, ex.h) - softbox.location).to_track_quat("-Z", "Y").to_euler()
    softbox.data.energy = span * span * 38
    softbox.data.size, softbox.data.size_y = span * 0.78, span * 0.29
    level = ex.data["levelId"]
    for ob in originals:
        if ob.type != "MESH" or ob.parent is None:
            continue
        root = ob.parent
        while root.parent is not None:
            root = root.parent
        ob.hide_render = root != model.levels[level]
        if ex.data["id"] == "CORE-HALL" and ob != hero and ob.parent != hero:
            ob.hide_render = True
        elif ob.name.startswith("SCENERY"):
            # The ring canopy and glass curtain walls would otherwise occlude several roofs.
            ob.hide_render |= any(s in ob.name for s in ("_Glass", "_Timber", "_Steel", "_Screen"))
        elif ob != hero and ob.parent != hero:
            p = sum((Vector(v) for v in ob.bound_box), Vector()) / 8
            displacement = p.xy - ex.c
            ob.hide_render |= (
                displacement.length > cam.data.ortho_scale * 1.8 or displacement.dot(direction.xy) > -span * 0.35
            )
            ob.material_slots[0].link = "OBJECT"
            ob.material_slots[0].material = CONTEXT
    if ex.data["id"] == "CORE-HALL":
        # The circular arrival court smooths over overlapping plaza strips in the imported plan.
        radius = model.radius_of(ex.pts, ex.c)
        podium = add_mesh(model.cylinder(*ex.c, radius * 2.1, ex.z + 0.015, 0.08, 96), CONTEXT)
        props.add(podium)
        for scale in (1.12, 1.16):
            circle = [
                (
                    ex.c.x + radius * scale * math.cos(i * math.tau / 96),
                    ex.c.y + radius * scale * math.sin(i * math.tau / 96),
                )
                for i in range(96)
            ]
            props.add(add_mesh(model.ribbon(circle, ex.z + 0.10, radius * 0.008, True), BRASS))
    scene.render.filepath = str(out.resolve())
    bpy.ops.render.render(write_still=True)
    for ob in originals:
        if ob.type == "MESH" and ob.material_slots and ob.material_slots[0].link == "OBJECT":
            ob.material_slots[0].link = "DATA"
    bpy.data.batch_remove([*props, *(ob.data for ob in props)])


def main():
    options.out.mkdir(exist_ok=True, parents=True)
    cam, sun, softbox = stage()
    index = {}
    for obj in venue["objects"]:
        if obj["kind"] not in ("PAVILION", "HALL", "STAGE", "MEETING_ROOM"):
            continue
        name = ("meeting-room" if obj["kind"] == "MEETING_ROOM" else obj["id"]) + ".webp"
        if name not in index.values():
            photograph(Exhibit(obj), cam, sun, softbox, options.out / name)
        index[obj["id"]] = name
    (options.out / "index.json").write_text(json.dumps(index, indent=2, sort_keys=True) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
