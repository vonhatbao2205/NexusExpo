package com.nexus.expo.venue3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.google.android.filament.MaterialInstance
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.Shape
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.VenueObject
import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.FrameRatePolicy
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMaterialLoader
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Immersive 3D model of the venue rendered by Filament (through SceneView). Built from exactly the
 * same venue data as the 2D/2.5D canvas: every object becomes an oriented box / cylinder / dome,
 * hall floors become flat shapes, and the Nexus Ring a torus. The Filament engine only exists while
 * this composable is on screen (created on demand, released on dispose).
 */
@Composable
fun Venue3DView(
    venue: Venue,
    highlightId: String?,
    exploded: Boolean,
    night: Boolean,
    modifier: Modifier = Modifier,
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val l1 = venue.levels.first { it.id == 1 }
    val cx = l1.bounds.centerX
    val cy = l1.bounds.centerY
    val home = Float3(-20f, 34f, 40f)
    val cameraNode = rememberCameraNode(engine) {
        near = 0.1f
        far = 400f
        position = home
        lookAt(Float3(0f, 0f, 0f))
    }
    val manipulator = rememberCameraManipulator(orbitHomePosition = home, targetPosition = Float3(0f, 0f, 0f))
    val palette = remember(materialLoader, night) { Materials(materialLoader, night) }
    val model = remember(venue) { Model3D.build(venue, cx, cy) }

    SceneView(
        modifier = modifier,
        autoFitContent = false,
        autoCenterContent = false,
        surfaceType = SurfaceType.TextureSurface,
        frameRatePolicy = FrameRatePolicy.Continuous(null),
        engine = engine,
        materialLoader = materialLoader,
        environmentLoader = environmentLoader,
        cameraNode = cameraNode,
        cameraManipulator = manipulator,
        // transparent surface: the screen's own background (paper by day, ink by night) shows as the sky
        isOpaque = false,
    ) {
      Node(scale = Float3(WORLD_SCALE, WORLD_SCALE, WORLD_SCALE)) {
        // ground
        model.site?.let { ShapeNode(polygonPath = it, normal = Float3(0f, 0f, 1f), materialInstance = palette.of(if (night) Color(0xFF0D121D) else Color(0xFFE8E2D4)), rotation = FLAT, position = Float3(0f, -0.05f, 0f)) }
        for (g in model.ground) {
            ShapeNode(polygonPath = g.path, normal = Float3(0f, 0f, 1f), materialInstance = palette.of(g.color), rotation = FLAT,
                position = Float3(0f, g.y + if (g.level == 2 && exploded) EXPLODE else 0f, 0f))
        }
        // the Nexus Ring canopy + The Core
        TorusNode(majorRadius = 44f, minorRadius = 2.8f, materialInstance = palette.of(Color(0xFFC08A3E)), position = Float3(0f, 8.5f, 0f))
        // objects
        for (o in model.objects) {
            val y = (if (o.level == 2) (if (exploded) EXPLODE + 8f else 8f) else 0f)
            val highlight = o.id == highlightId
            val color = if (highlight) Color(0xFF3B4BFF) else o.color
            val mat = palette.of(color)
            when (o.shape) {
                Shape.DOME -> {
                    CylinderNode(radius = o.radius, height = o.height * 0.4f, center = Float3(0f, o.height * 0.2f, 0f), materialInstance = mat, position = Float3(o.x, y, o.z))
                    SphereNode(radius = o.radius, materialInstance = palette.of(lerp(color, Color.White, 0.25f)), position = Float3(o.x, y + o.height * 0.4f, o.z),
                        scale = Float3(1f, (o.height * 0.6f / o.radius).coerceAtMost(1f), 1f))
                }
                Shape.CYLINDER -> CylinderNode(radius = o.radius, height = o.height, center = Float3(0f, o.height / 2f, 0f), materialInstance = mat, position = Float3(o.x, y, o.z))
                else -> CubeNode(size = Float3(o.width, o.height, o.depth), center = Float3(0f, o.height / 2f, 0f), materialInstance = mat,
                    position = Float3(o.x, y, o.z), rotation = Float3(0f, o.yawDeg, 0f))
            }
            if (highlight) {
                SphereNode(radius = 2.4f, materialInstance = palette.of(Color(0xFF3B4BFF)), position = Float3(o.x, y + o.height + 9f, o.z))
                CylinderNode(radius = 0.35f, height = 9f, center = Float3(0f, 4.5f, 0f), materialInstance = palette.of(Color(0xFF3B4BFF)), position = Float3(o.x, y + o.height, o.z))
            }
        }
        // trees
        for (t in model.trees) {
            SphereNode(radius = t.radius, materialInstance = palette.of(if (night) Color(0xFF1F4A33) else Color(0xFF6FA866)), position = Float3(t.x, t.height, t.z), stacks = 8, slices = 10)
        }
      }
    }
}

/** 1 scene unit = 10 m keeps the whole venue well inside the camera's depth range. */
private const val WORLD_SCALE = 0.1f

private const val EXPLODE = 26f
private val FLAT = Float3(-90f, 0f, 0f)

private class Materials(private val loader: MaterialLoader, private val night: Boolean) {
    private val cache = HashMap<Color, MaterialInstance>()
    fun of(color: Color): MaterialInstance = cache.getOrPut(color) {
        loader.createColorInstance(color = if (night) lerp(color, Color(0xFF101626), 0.35f) else color, metallic = 0f, roughness = 0.75f, reflectance = 0.25f)
    }
}

/** Venue converted to 3D primitives (x = east, y = up, z = south; metres, centred on the venue). */
internal class Model3D(
    val site: List<Float2>?,
    val ground: List<Ground>,
    val objects: List<Obj>,
    val trees: List<Tree>,
) {
    class Ground(val path: List<Float2>, val color: Color, val y: Float, val level: Int)
    class Obj(val id: String, val level: Int, val x: Float, val z: Float, val width: Float, val depth: Float, val height: Float,
              val yawDeg: Float, val radius: Float, val shape: Shape, val color: Color)
    class Tree(val x: Float, val z: Float, val radius: Float, val height: Float)

    companion object {
        fun build(venue: Venue, cx: Float, cy: Float): Model3D {
            val zones = venue.zones.associate { it.id to hexColor(it.color) }
            fun path(points: List<com.nexus.expo.model.venue.Pt>) = points.map { Float2(it.x - cx, -(it.y - cy)) }
            var site: List<Float2>? = null
            val ground = ArrayList<Ground>()
            val trees = ArrayList<Tree>()
            for (d in venue.decor) {
                val y = if (d.levelId == 2) 8.0f else 0f
                when (d.kind) {
                    DecorKind.SITE -> site = path(d.points)
                    DecorKind.LAWN -> ground += Ground(path(d.points), Color(0xFFCFE2B9), y + 0.02f, d.levelId)
                    DecorKind.WATER -> ground += Ground(path(d.points), Color(0xFF8FC1E3), y + 0.03f, d.levelId)
                    DecorKind.PLAZA, DecorKind.CORRIDOR -> ground += Ground(path(d.points), Color(0xFFDDD5C5), y + 0.04f, d.levelId)
                    DecorKind.FLOOR, DecorKind.BRIDGE -> {
                        val z = d.zoneId?.let { zones[it] } ?: Color.Gray
                        val base = if (d.zoneId == "GAMING") Color(0xFF24203A) else lerp(Color(0xFFF7F4EC), z, 0.12f)
                        ground += Ground(path(d.points), base, y + 0.06f, d.levelId)
                    }
                    DecorKind.TREE -> d.points.firstOrNull()?.let { trees += Tree(it.x - cx, it.y - cy, d.radius, d.height) }
                    else -> Unit
                }
            }
            val objects = venue.objects.map { o -> toObj(o, cx, cy, zones[o.zoneId] ?: Color.Gray) }
            return Model3D(site, ground, objects, trees)
        }

        private fun toObj(o: VenueObject, cx: Float, cy: Float, zone: Color): Obj {
            val pts = o.footprint
            // orientation = direction of the longest edge; size = bounding box in that rotated frame
            var best = 0f; var angle = 0f
            for (i in pts.indices) {
                val a = pts[i]; val b = pts[(i + 1) % pts.size]
                val len = hypot(b.x - a.x, b.y - a.y)
                if (len > best) { best = len; angle = atan2(b.y - a.y, b.x - a.x) }
            }
            val c = cos(-angle); val s = sin(-angle)
            var minU = Float.MAX_VALUE; var maxU = -Float.MAX_VALUE; var minV = Float.MAX_VALUE; var maxV = -Float.MAX_VALUE
            for (p in pts) {
                val u = p.x * c - p.y * s; val v = p.x * s + p.y * c
                minU = min(minU, u); maxU = max(maxU, u); minV = min(minV, v); maxV = max(maxV, v)
            }
            val cu = (minU + maxU) / 2f; val cv = (minV + maxV) / 2f
            // back to world
            val wx = cu * cos(angle) - cv * sin(angle)
            val wy = cu * sin(angle) + cv * cos(angle)
            val color = when (o.kind) {
                ObjectKind.SERVICE -> Color(0xFF39404E)
                ObjectKind.HALL, ObjectKind.STAGE -> zone
                else -> lerp(zone, Color.White, 0.22f)
            }
            val circular = o.shape == Shape.DOME || (o.shape == Shape.CYLINDER)
            return Obj(
                id = o.id, level = o.levelId, x = wx - cx, z = wy - cy,
                width = (maxU - minU).coerceAtLeast(0.5f), depth = (maxV - minV).coerceAtLeast(0.5f), height = o.height.coerceAtLeast(0.6f),
                yawDeg = -Math.toDegrees(angle.toDouble()).toFloat(),
                radius = if (circular) (maxU - minU) / 2f else 0f, shape = o.shape, color = color,
            )
        }
    }
}
