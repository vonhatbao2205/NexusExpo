package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Venue
import java.io.File
import kotlin.system.measureNanoTime
import kotlinx.serialization.json.Json
import org.junit.Test

/** Warm JVM medians for construction and an object-centre tap on the shipped venue. */
class VenueMapProfileTest {
    @Volatile private var sink: Any? = null

    @Test fun profileEachLevel() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { it.resolve("settings.gradle.kts").isFile }
        val asset = root.resolve("app/src/main/assets/venue/nexus_expo_2026.json")
        val venue = Json { ignoreUnknownKeys = true }.decodeFromString<Venue>(asset.readText())
        for (level in venue.levels) {
            val model = SceneModel(venue, level.id)
            val projection = Projection(50f, 20f, model.pivotX, model.pivotY)
            val scene = ProjectedScene(model, projection)
            val tester = HitTester(scene)
            val targets = scene.objectItems.filterNotNull()
            var next = 0
            fun measure(label: String, iterations: Int, run: () -> Any?) {
                fun sample() = measureNanoTime { repeat(iterations) { sink = run() } } / iterations
                repeat(5) { sample() }
                println("${level.shortName} $label median ${List(11) { sample() }.sorted()[5]} ns")
            }
            measure("SceneModel", 4) { SceneModel(venue, level.id) }
            measure("ProjectedScene", 4) { ProjectedScene(model, projection) }
            measure("HitTester", targets.size * 8) {
                val target = targets[next++ % targets.size]
                tester.hitTestScene(target.anchorX, target.anchorY, 1.5f)
            }
        }
    }
}
