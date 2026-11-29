package com.nexus.expo.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.nexus.expo.core.rememberLandmarkStore
import com.nexus.expo.feature.map.render.BoothDressing
import com.nexus.expo.feature.map.render.SoftShadows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.nexus.expo.feature.map.render.Landmark
import com.nexus.expo.feature.map.render.LevelFrame
import com.nexus.expo.feature.map.render.MapLabels
import com.nexus.expo.feature.map.render.MapLighting
import com.nexus.expo.feature.map.render.MapPalette
import com.nexus.expo.feature.map.render.MapRenderModel
import com.nexus.expo.feature.map.render.PathPool
import com.nexus.expo.feature.map.render.ScenePaths
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.mapengine.Projection
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.model.routing.RoutePoint
import com.nexus.expo.ui.rememberLogoStore

/** Metres the selected object rises in 2.5D. */
private const val SELECTION_LIFT_M = 2.8f

/**
 * Builds (and caches) everything needed to draw [levelId] for the current state. Each piece is keyed on
 * exactly what it depends on, so panning never rebuilds anything and a selection only rebuilds the colours
 * and the projected geometry, reusing the [PathPool] of the level.
 */
@Composable
internal fun rememberLevelFrame(ui: MapUiState, levelId: Int, tilt: Float, lift: Float, nightStep: Float): LevelFrame {
    val density = LocalDensity.current
    val venue = ui.venue
    val model = remember(venue, levelId) { SceneModel(venue, levelId) }
    val selectedIndex = ui.saved.selectedId?.let { model.indexById[it] } ?: -1
    val route = remember(ui.tour, ui.saved.showRoute, levelId) { routeOnLevel(ui, levelId) }
    val render = remember(model, ui.facts, selectedIndex, ui.saved.filter, nightStep, route) {
        MapRenderModel(model, ui.facts, selectedIndex, ui.saved.filter.isActive, nightStep, route)
    }
    val scene = remember(model, tilt, render, lift) {
        ProjectedScene(
            model, Projection.blend(tilt, model.pivotX, model.pivotY),
            liftOf = { if (it == selectedIndex) SELECTION_LIFT_M * lift else 0f },
            heightScaleOf = { render.heightFactor[it] },
        )
    }
    val pool = remember(model) { PathPool() }
    val routeScene = remember(scene, route) {
        route.map { seg ->
            FloatArray(seg.size * 2).also { arr ->
                seg.forEachIndexed { i, p ->
                    arr[i * 2] = scene.projection.sceneX(p.x, p.y)
                    arr[i * 2 + 1] = scene.projection.sceneY(p.x, p.y, 0.1f)
                }
            }
        }
    }
    val paths = remember(scene, routeScene) { ScenePaths(scene, pool, routeScene) }
    val dressingPool = remember(model) { PathPool() }
    val dressing = remember(scene) { BoothDressing(scene, dressingPool) }
    val routeMarks = remember(routeScene) { routeMarks(routeScene) }
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val labels = remember(model, measurer) { MapLabels(model, measurer, density) }
    // exhibitor logos for this level, decoded in the background at 96 px and drawn at the detail zoom level
    val logoStore = rememberLogoStore()
    val logos = remember(model) { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(model) {
        model.objects.forEachIndexed { i, o ->
            val ex = o.exhibitorId ?: return@forEachIndexed
            logoStore.load(ex, maxPx = 96)?.let { logos[i] = it }
        }
    }
    val lighting = remember(scene, render) { MapLighting(scene, render, MapPalette.blend(nightStep)) }
    // Soft shadows are rasterised in the background once the view stops tilting; they ignore the selection's lift,
    // so selecting a stand does not rasterise them again on every frame of the lift.
    var shadows by remember(model) { mutableStateOf<SoftShadows?>(null) }
    val settledTilt = tilt <= 0f || tilt >= 1f
    LaunchedEffect(model, render.heightFactor.contentHashCode(), render.alpha.contentHashCode(), tilt, settledTilt) {
        if (!settledTilt) { shadows = null; return@LaunchedEffect }
        shadows = withContext(Dispatchers.Default) {
            val flat = ProjectedScene(model, Projection.blend(tilt, model.pivotX, model.pivotY), heightScaleOf = { render.heightFactor[it] })
            SoftShadows.build(flat, render.alpha)
        }
    }
    val landmarkStore = rememberLandmarkStore()
    var landmarks by remember(model) { mutableStateOf(emptyMap<String, ImageBitmap>()) }
    val landmarkPixels = with(density) { 56.dp.roundToPx() }
    LaunchedEffect(model, landmarkStore, landmarkPixels) { landmarks = landmarkStore.forLevel(model.objects, landmarkPixels) }
    val markers = remember(model, ui.facts, measurer, density) { Landmark.forLevel(model, ui.facts, measurer, density) }
    return remember(scene, paths, render, labels, logos, routeMarks, dressing, landmarks, markers, lighting, shadows) {
        LevelFrame(scene, paths, render, labels, logos, routeMarks, dressing, landmarks, markers, lighting, shadows)
    }
}

/** Points every [step] scene units along each route segment with the walking direction, for the chevrons. */
private fun routeMarks(segments: List<FloatArray>, step: Float = 2.5f): FloatArray {
    val out = ArrayList<Float>()
    for (pts in segments) {
        var carry = step
        var k = 0
        while (k + 3 < pts.size) {
            val ax = pts[k]; val ay = pts[k + 1]; val bx = pts[k + 2]; val by = pts[k + 3]
            val len = kotlin.math.hypot(bx - ax, by - ay)
            val angle = Math.toDegrees(kotlin.math.atan2((by - ay).toDouble(), (bx - ax).toDouble())).toFloat()
            var d = carry
            while (d < len) {
                out += ax + (bx - ax) * d / len; out += ay + (by - ay) * d / len; out += angle
                d += step
            }
            carry = d - len
            k += 2
        }
    }
    return out.toFloatArray()
}

/** The visitor's route cut at level changes, so a leg through a lift never draws a line across the floor. */
private fun routeOnLevel(ui: MapUiState, levelId: Int): List<List<RoutePoint>> {
    val tour = ui.tour
    if (!ui.saved.showRoute || tour == null) return emptyList()
    return tour.legs.flatMap { leg ->
        val segments = ArrayList<List<RoutePoint>>()
        var current = ArrayList<RoutePoint>()
        for (pt in leg.path.points) {
            if (pt.levelId == levelId) current.add(pt)
            else if (current.isNotEmpty()) { if (current.size > 1) segments += current; current = ArrayList() }
        }
        if (current.size > 1) segments += current
        segments
    }
}
