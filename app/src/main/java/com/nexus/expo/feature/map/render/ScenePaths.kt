package com.nexus.expo.feature.map.render

import androidx.compose.ui.graphics.Path
import com.nexus.expo.mapengine.Face
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.ProjectedScene

/**
 * Reusable [Path] objects. Rebuilding the scene (new projection / heights) rewinds and refills the same
 * Path instances instead of allocating new ones, so tilt and selection animations create no garbage.
 */
class PathPool {
    private val paths = ArrayList<Path>(1600)
    private var used = 0

    fun reset() { used = 0 }

    fun obtain(): Path {
        val p = if (used < paths.size) paths[used].also { it.rewind() } else Path().also { paths += it }
        used++
        return p
    }
}

fun Path.setPolygon(points: FloatArray) {
    if (points.size < 4) return
    moveTo(points[0], points[1])
    var k = 2
    while (k < points.size - 1) { lineTo(points[k], points[k + 1]); k += 2 }
    close()
}

fun Path.setPolyline(points: FloatArray) {
    if (points.size < 4) return
    moveTo(points[0], points[1])
    var k = 2
    while (k < points.size - 1) { lineTo(points[k], points[k + 1]); k += 2 }
}

/** Paths for every face of a [ProjectedScene], parallel to its lists. */
class ScenePaths(scene: ProjectedScene, pool: PathPool, routeScene: List<FloatArray>) {
    val ground: Array<Path>
    val ghost: Array<Path>
    val overlays: Array<Path>
    val faces: Array<Array<Path?>>
    val route: Array<Path>

    init {
        pool.reset()
        ground = Array(scene.ground.size) { i -> pool.obtain().apply { setPolygon(scene.ground[i].second) } }
        ghost = Array(scene.ghost.size) { i -> pool.obtain().apply { setPolygon(scene.ghost[i].second) } }
        overlays = Array(scene.overlays.size) { i ->
            val (d, pts) = scene.overlays[i]
            pool.obtain().apply { if (d.kind == com.nexus.expo.model.venue.DecorKind.TRACK) setPolygon(pts) else setPolyline(pts) }
        }
        faces = Array(scene.items.size) { i ->
            val item = scene.items[i]
            Array(item.faces.size) { f ->
                val face: Face = item.faces[f]
                if (item.decor?.kind == com.nexus.expo.model.venue.DecorKind.TREE) null
                else pool.obtain().apply { setPolygon(face.points) }
            }
        }
        route = Array(routeScene.size) { i -> pool.obtain().apply { setPolyline(routeScene[i]) } }
    }

    companion object {
        fun isShadow(face: Face) = face.role == FaceRole.SHADOW
    }
}
