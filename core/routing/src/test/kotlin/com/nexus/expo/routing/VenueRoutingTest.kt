package com.nexus.expo.routing

import com.nexus.expo.model.routing.RouteOptions
import com.nexus.expo.model.routing.TourRequest
import com.nexus.expo.model.routing.TourStop
import com.nexus.expo.model.venue.NavNodeKind
import com.nexus.expo.model.venue.Venue
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.system.measureNanoTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class VenueRoutingTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { it.resolve("settings.gradle.kts").isFile }
    private val asset = root.resolve("app/src/main/assets/venue/nexus_expo_2026.json")
    private val venue = Json { ignoreUnknownKeys = true }.decodeFromString<Venue>(asset.readText())
    private val engine = KotlinRouteEngine().apply { load(venue.nav) }
    private val ids = venue.nav.nodes.map { it.id }
    private val random = Random(20261210)
    private val pairs = List(200) { ids.random(random) to ids.random(random) }
    private val tour = TourRequest(ids.first(), venue.objects.shuffled(random).take(10).map {
        TourStop(it.id, it.navNodeId, 5)
    }, 540, optimizeOrder = true)
    private var sink: Any? = null

    private fun batch() = pairs.mapIndexed { i, (from, to) ->
        engine.shortestPath(from, to, RouteOptions(stepFree = i % 2 == 0))
    }

    @Test fun realVenueRoutesAndTour() {
        // Bind the golden to the asset revision. A regenerated venue still exercises every query.
        val paths = batch()
        val plan = engine.planTour(tour)
        assertEquals(tour.stops.map { it.id }.sorted(), plan.orderedStopIds.sorted())
        for ((i, path) in paths.withIndex()) {
            if (path != null) assertEquals(pairs[i], path.nodeIds.first() to path.nodeIds.last())
        }
        val signature = sha256((paths.toString() + plan.toString()).toByteArray())
        if (sha256(asset.readBytes()) == "9f300bdb81292bc4cf1fec35e3de2f25de7cfa2c12660e4336ddab3d73f63417") {
            assertEquals("96fe924fb86f019a7d317f7eab15c4dffbb250c4de59a642f2acbf2acee6fafa", signature)
        }
        println("venue=${sha256(asset.readBytes())} routes-and-tour=$signature")
    }

    @Test fun concurrentSearchesMatchSerialResults() {
        val expected = batch()
        val workers = Executors.newFixedThreadPool(2)
        try {
            val results = List(2) { workers.submit { assertEquals(expected, batch()) } }
            results.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            workers.shutdownNow()
        }
    }

    // An independent all-pairs oracle also covers regenerated venues where the exact
    // (tie-broken) path and tour fixture above no longer applies.
    @Test fun shortestDistancesMatchFloydWarshall() {
        val nodes = venue.nav.nodes
        val index = ids.withIndex().associate { it.value to it.index }
        for (stepFree in listOf(false, true)) {
            val distances = Array(ids.size) { i ->
                DoubleArray(ids.size) { j -> if (i == j) 0.0 else Double.POSITIVE_INFINITY }
            }
            for (edge in venue.nav.edges) {
                if (stepFree && !edge.stepFree) continue
                val i = index.getValue(edge.a)
                val j = index.getValue(edge.b)
                val a = nodes[i]
                val b = nodes[j]
                val cost = when {
                    a.levelId == b.levelId -> hypot(a.x.toDouble() - b.x, a.y.toDouble() - b.y)
                    a.kind == NavNodeKind.ELEVATOR || b.kind == NavNodeKind.ELEVATOR -> 25.0
                    a.kind == NavNodeKind.ESCALATOR || b.kind == NavNodeKind.ESCALATOR -> 15.0
                    else -> 20.0
                }
                distances[i][j] = minOf(cost, distances[i][j])
                distances[j][i] = distances[i][j]
            }
            for (k in ids.indices) {
                for (row in distances) {
                    val via = row[k]
                    if (via.isFinite()) for (j in ids.indices) row[j] = minOf(row[j], via + distances[k][j])
                }
            }
            for ((from, to) in pairs) {
                val expected = distances[index.getValue(from)][index.getValue(to)]
                val path = engine.shortestPath(from, to, RouteOptions(stepFree))
                assertEquals(expected.toFloat().takeIf { it.isFinite() }, path?.lengthM)
            }
        }
    }

    @Test fun profileWarmVenue() {
        fun measure(name: String, iterations: Int, block: () -> Any?) {
            fun sample() = measureNanoTime { repeat(iterations) { sink = block() } } / iterations
            repeat(6) { sample() }
            val median = List(11) { sample() }.sorted()[5]
            println("$name median $median ns")
        }
        measure("single route", 128) { engine.shortestPath(ids.first(), ids.last()) }
        measure("10-stop tour", 8) { engine.planTour(tour) }
        measure("200 routes", 1) { batch() }
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
}
