package com.nexus.expo.feature.map.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.model.venue.Shape

/** Scene-space reflections stay on their buildings as the camera pans. All latitudes share one reflection. */
internal class ArchitectureMaterials(scene: ProjectedScene, render: MapRenderModel, palette: MapPalette) {
    val glazing = arrayOfNulls<Brush>(scene.model.objects.size)
    val seat = Array(scene.model.objects.size) { Color.Unspecified }
    val aisle = Array(scene.model.objects.size) { Color.Unspecified }

    init {
        if (scene.projection.isTilted) for (i in scene.model.objects.indices) {
            val shape = scene.model.shapeOf(i)
            if (shape == Shape.ARENA) {
                seat[i] = lerp(render.side[i], palette.screen, 0.20f)
                aisle[i] = lerp(render.top[i], palette.glassGlint, 0.72f)
            }
            if (shape != Shape.DOME && shape != Shape.GALLERY && shape != Shape.CYLINDER) continue
            val b = requireNotNull(scene.objectItems[i]).bounds
            val body = lerp(palette.glass, render.top[i], if (shape == Shape.DOME) 0.75f else 0.20f)
            val glint = lerp(palette.glassGlint, render.top[i], 0.22f)
            val edge = lerp(palette.glass, render.side[i], 0.58f).shade(0.68f)
            glazing[i] = if (shape == Shape.DOME) {
                Brush.radialGradient(
                    0f to glint, 0.35f to lerp(glint, body, 0.48f), 0.74f to body, 1f to edge,
                    center = Offset(b.left + b.width * 0.32f, b.top + b.height * 0.24f),
                    radius = maxOf(b.width, b.height) * 0.73f,
                )
            } else {
                Brush.linearGradient(
                    0f to body, 0.34f to glint, 0.48f to body, 1f to edge,
                    start = Offset(b.left, b.top), end = Offset(b.right, b.bottom),
                )
            }
        }
    }
}
