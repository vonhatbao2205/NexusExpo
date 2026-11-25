package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Pt
import com.nexus.expo.model.venue.Venue
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class VenueCentroidTest {
    @Test fun everyTopFaceSelectsItsObjectOrAVisibleOccluder() {
        val root = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .first { it.resolve("settings.gradle.kts").isFile }
        val venue = Json { ignoreUnknownKeys = true }.decodeFromString<Venue>(
            root.resolve("app/src/main/assets/venue/nexus_expo_2026.json").readText(),
        )
        val viewport = Viewport(1080f, 1920f, insetTop = 120f, insetBottom = 300f)
        val random = Random(20261210)
        var checks = 0
        val blends = listOf(0f, 0.5f, 1f)
        val cameraCount = 5
        for (level in venue.levels) {
            val model = SceneModel(venue, level.id)
            for (blend in blends) {
                val scene = ProjectedScene(model, Projection.blend(blend, model.pivotX, model.pivotY))
                val tester = HitTester(scene)
                val limits = CameraBounds.zoomLimits(scene.bounds, viewport, 2f)
                val cameras = List(cameraCount) {
                    Camera.centeredOn(
                        scene.bounds.left + random.nextFloat() * scene.bounds.width,
                        scene.bounds.top + random.nextFloat() * scene.bounds.height,
                        limits.min + random.nextFloat() * (limits.max - limits.min), viewport,
                    )
                }
                assertEquals(cameraCount, cameras.distinct().size)
                for ((index, obj) in model.objects.withIndex()) {
                    val item = requireNotNull(scene.objectItems[index])
                    val center = centroid(item.faces.single { it.role == FaceRole.TOP }.points)
                    for (camera in cameras) {
                        val hit = tester.hitTest(camera.toScreenX(center.x), camera.toScreenY(center.y), camera, 0f)
                        val context = "level=${level.id}, blend=$blend, object=${obj.id}, camera=$camera, hit=$hit"
                        if (hit != index) {
                            assertTrue(context, blend > 0f && hit != null)
                            val occluder = requireNotNull(scene.objectItems[requireNotNull(hit)])
                            assertTrue(context, occluder.depth > item.depth)
                            assertTrue(context, occluder.hitPolygons.any { HitTester.contains(it, center.x, center.y) })
                        }
                        checks++
                    }
                }
            }
        }
        assertEquals(venue.objects.size * blends.size * cameraCount, checks)
        println("Verified $checks top-face centroid taps across ${venue.levels.size} levels.")
    }

    private fun centroid(polygon: FloatArray): Pt {
        var twiceArea = 0.0
        var weightedX = 0.0
        var weightedY = 0.0
        for (i in polygon.indices step 2) {
            val j = (i + 2) % polygon.size
            val x = polygon[i].toDouble()
            val y = polygon[i + 1].toDouble()
            val nextX = polygon[j].toDouble()
            val nextY = polygon[j + 1].toDouble()
            val cross = x * nextY - nextX * y
            twiceArea += cross
            weightedX += (x + nextX) * cross
            weightedY += (y + nextY) * cross
        }
        require(twiceArea != 0.0) { "Degenerate top face" }
        return Pt((weightedX / (3 * twiceArea)).toFloat(), (weightedY / (3 * twiceArea)).toFloat())
    }
}
