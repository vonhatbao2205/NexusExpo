"""Cinematic opener for the showcase video: the real venue model at blue hour.

Imports the same GLB the app ships, lights it for dusk (cool sky, warm pools of
light, glowing stages and screens) and flies a camera from the main gate side
down towards the Nexus Ring.

    blender -b --factory-startup --python tools/showcase/blender/opener.py -- \
        --out /path/frames/opener_ --res 2560x1440 --frames 1-540 [--still 270]
"""
import argparse
import math
import sys
from pathlib import Path

import bpy
from mathutils import Vector

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument("--glb", default=str(Path(__file__).resolve().parents[3] / "app/src/main/assets/venue3d/nexus_venue.glb"))
ap.add_argument("--out", required=True)
ap.add_argument("--res", default="960x540")
ap.add_argument("--frames", default="1-540")
ap.add_argument("--still", type=int, default=None)
ap.add_argument("--samples", type=int, default=48)
ap.add_argument("--shot", default="opener", choices=["opener", "outro"])
a = ap.parse_args(argv)

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
bpy.ops.import_scene.gltf(filepath=a.glb)


def srgb(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c] + [1.0]


def bsdf(mat):
    return next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")


# ---------------------------------------------------------------- materials
for mat in bpy.data.materials:
    if not mat.use_nodes:
        continue
    p = bsdf(mat)
    base = list(p.inputs["Base Color"].default_value)
    name = mat.name
    p.inputs["Roughness"].default_value = 0.55
    if name.startswith("Booth_"):
        p.inputs["Emission Color"].default_value = base
        p.inputs["Emission Strength"].default_value = 0.22
    elif name.startswith("Stage_"):
        p.inputs["Emission Color"].default_value = base
        p.inputs["Emission Strength"].default_value = 0.9
    elif name == "Screen":
        p.inputs["Emission Color"].default_value = srgb("#9fb4ff")
        p.inputs["Emission Strength"].default_value = 6.0
    elif name in ("Glass", "DomeGlass"):
        p.inputs["Transmission Weight"].default_value = 0.85
        p.inputs["Roughness"].default_value = 0.08
        p.inputs["Emission Color"].default_value = srgb("#ffd7a1")
        p.inputs["Emission Strength"].default_value = 0.9
    elif name == "Timber":
        p.inputs["Emission Color"].default_value = srgb("#ffb35c")
        p.inputs["Emission Strength"].default_value = 0.45
    elif name in ("Paving", "Site", "Deck"):
        p.inputs["Roughness"].default_value = 0.32  # damp evening paving catches the lights
        p.inputs["Base Color"].default_value = [c * 0.45 for c in base[:3]] + [1.0]
    elif name == "Water":
        p.inputs["Roughness"].default_value = 0.03

# ground beyond the site
bpy.ops.mesh.primitive_plane_add(size=4000, location=(0, 0, -0.7))
ground = bpy.context.object
gm = bpy.data.materials.new("Ground")
gm.use_nodes = True
gp = bsdf(gm)
gp.inputs["Base Color"].default_value = srgb("#0b0e1c")
gp.inputs["Roughness"].default_value = 0.25
ground.data.materials.append(gm)

# ---------------------------------------------------------------- world: blue-hour gradient
world = bpy.data.worlds.new("Dusk")
scene.world = world
world.use_nodes = True
nt = world.node_tree
nt.nodes.clear()
tc = nt.nodes.new("ShaderNodeTexCoord")
sep = nt.nodes.new("ShaderNodeSeparateXYZ")
ramp = nt.nodes.new("ShaderNodeValToRGB")
bg = nt.nodes.new("ShaderNodeBackground")
out = nt.nodes.new("ShaderNodeOutputWorld")
nt.links.new(tc.outputs["Generated"], sep.inputs[0])
nt.links.new(sep.outputs["Z"], ramp.inputs["Fac"])
nt.links.new(ramp.outputs["Color"], bg.inputs["Color"])
nt.links.new(bg.outputs[0], out.inputs[0])
cr = ramp.color_ramp
cr.elements[0].position = 0.0
cr.elements[0].color = srgb("#a35d86")
cr.elements[1].position = 0.24
cr.elements[1].color = srgb("#3a2f78")
e = cr.elements.new(0.45)
e.color = srgb("#121a46")
e = cr.elements.new(1.0)
e.color = srgb("#060818")
bg.inputs["Strength"].default_value = 1.0

# ---------------------------------------------------------------- lights
bpy.ops.object.light_add(type="SUN", rotation=(math.radians(62), 0, math.radians(-140)))
moon = bpy.context.object
moon.data.energy = 0.9
moon.data.color = srgb("#9fb3ff")[:3]
moon.data.angle = math.radians(1.5)

bpy.ops.object.light_add(type="SUN", rotation=(math.radians(84), 0, math.radians(35)))
dusk = bpy.context.object
dusk.data.energy = 1.6
dusk.data.color = srgb("#ff9a76")[:3]

# warm pools of light around the ring and in each district
for i in range(12):
    ang = i / 12 * math.tau
    bpy.ops.object.light_add(type="POINT", location=(math.cos(ang) * 58, math.sin(ang) * 58, 9))
    l = bpy.context.object
    l.data.energy = 7000
    l.data.color = srgb("#ffbf7a")[:3]
    l.data.shadow_soft_size = 4
    l.data.use_shadow = False  # pools of light only: 19 shadow casters overflow EEVEE's shadow pool and flicker
for i in range(6):
    ang = (i + 0.5) / 6 * math.tau
    bpy.ops.object.light_add(type="POINT", location=(math.cos(ang) * 105, math.sin(ang) * 105, 14))
    l = bpy.context.object
    l.data.energy = 16000
    l.data.color = srgb("#cfd8ff")[:3]
    l.data.shadow_soft_size = 10
    l.data.use_shadow = False
bpy.ops.object.light_add(type="POINT", location=(0, 0, 22))
core = bpy.context.object
core.data.energy = 14000
core.data.color = srgb("#ffd59a")[:3]
core.data.use_shadow = False

# ---------------------------------------------------------------- camera
bpy.ops.object.camera_add()
cam = bpy.context.object
scene.camera = cam
cam.data.lens = 32
cam.data.sensor_width = 36
bpy.ops.object.empty_add(location=(0, 6, 4))
target = bpy.context.object
con = cam.constraints.new("TRACK_TO")
con.target = target
con.track_axis = "TRACK_NEGATIVE_Z"
con.up_axis = "UP_Y"
cam.data.dof.use_dof = True
cam.data.dof.focus_object = target
cam.data.dof.aperture_fstop = 5.6

f0, f1 = (int(x) for x in a.frames.split("-"))
scene.frame_start, scene.frame_end = f0, f1
scene.render.fps = 60


def key(obj, frame, loc):
    obj.location = loc
    obj.keyframe_insert("location", frame=frame)


if a.shot == "opener":
    # high over the main gate, sweeping round and down towards the ring
    path = [(1, 230, (-90, -330, 190)), (270, 160, (-40, -250, 120)), (540, 95, (25, -165, 62))]
    for fr, _, loc in path:
        key(cam, fr, loc)
    key(target, 1, (0, -20, 0))
    key(target, 540, (0, 10, 6))
else:
    # slow orbit at a three-quarter view for the outro
    for i, fr in enumerate(range(1, 541, 60)):
        ang = math.radians(-120 + i * 6)
        key(cam, fr, (math.cos(ang) * 260, math.sin(ang) * 260, 150))
    key(target, 1, (0, 0, 2))
    key(target, 540, (0, 0, 2))

for obj in (cam, target):
    if obj.animation_data and obj.animation_data.action:
        try:
            for fc in obj.animation_data.action.fcurves:
                for kp in fc.keyframe_points:
                    kp.interpolation = "BEZIER"
                    kp.easing = "AUTO"
        except AttributeError:
            pass  # layered actions in newer Blender: default bezier is fine

# ---------------------------------------------------------------- render settings
w, h = (int(x) for x in a.res.split("x"))
r = scene.render
r.resolution_x, r.resolution_y = w, h
r.resolution_percentage = 100
try:
    r.engine = "BLENDER_EEVEE"
except TypeError:
    r.engine = "BLENDER_EEVEE_NEXT"
ee = scene.eevee
for attr, val in (("taa_render_samples", a.samples), ("use_raytracing", True), ("use_shadows", True),
                  ("use_volumetric_shadows", False), ("shadow_ray_count", 2), ("shadow_step_count", 8),
                  ("shadow_pool_size", "1024")):
    if hasattr(ee, attr):
        setattr(ee, attr, val)
if hasattr(ee, "ray_tracing_options"):
    ee.ray_tracing_options.resolution_scale = "2"
scene.view_settings.view_transform = "AgX"
try:
    scene.view_settings.look = "AgX - Medium High Contrast"
except TypeError:
    pass
scene.view_settings.exposure = -0.2

# bloom via the compositor
scene.use_nodes = True
ct = scene.node_tree if hasattr(scene, "node_tree") and scene.node_tree else None
if ct is None and hasattr(scene, "compositing_node_group"):
    ct = bpy.data.node_groups.new("Comp", "CompositorNodeTree")
    scene.compositing_node_group = ct
if ct is not None:
    ct.nodes.clear()
    rl = ct.nodes.new("CompositorNodeRLayers")
    gl = ct.nodes.new("CompositorNodeGlare")
    for attr, val in (("glare_type", "FOG_GLOW"), ("quality", "HIGH"), ("size", 8), ("threshold", 0.9), ("mix", 0.0)):
        try:
            setattr(gl, attr, val)
        except (AttributeError, TypeError):
            pass
    for name, val in (("Type", "Fog Glow"), ("Threshold", 0.9), ("Strength", 0.35), ("Size", 0.6)):
        if name in gl.inputs:
            try:
                gl.inputs[name].default_value = val
            except (TypeError, AttributeError):
                pass
    try:
        comp = ct.nodes.new("CompositorNodeComposite")
        ct.links.new(gl.outputs[0], comp.inputs[0])
    except RuntimeError:
        comp = ct.nodes.new("NodeGroupOutput")
        ct.interface.new_socket("Image", in_out="OUTPUT", socket_type="NodeSocketColor")
        ct.links.new(gl.outputs[0], comp.inputs[0])
    ct.links.new(rl.outputs["Image"], gl.inputs[0])

r.image_settings.file_format = "PNG"
r.image_settings.color_mode = "RGB"
r.filepath = a.out
if a.still is not None:
    scene.frame_set(a.still)
    r.filepath = f"{a.out}{a.still:04d}.png"
    bpy.ops.render.render(write_still=True)
else:
    bpy.ops.render.render(animation=True)
