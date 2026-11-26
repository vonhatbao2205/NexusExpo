package com.nexus.expo.routing

import android.os.Build
import android.os.Looper
import android.util.Log
import com.nexus.expo.model.routing.*
import com.nexus.expo.model.venue.NavGraphData
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

/** Selects the native engine or its Kotlin fallback when a venue is first supplied. */
object RouteEngineFactory {
    /**
     * Safe to construct and load on the UI thread. Run synchronous queries on a worker
     * so they can wait for a submitted venue. A pending query on the UI thread fails fast.
     */
    fun create(): RouteEngine = VenueEngine()

    private fun select(): RouteEngine = try {
        System.loadLibrary("nexus_core")
        RustRouteEngine()
    } catch (error: LinkageError) {
        fallback(error)
    } catch (error: Exception) {
        fallback(error)
    }

    private fun fallback(reason: Throwable): RouteEngine {
        // Local JVM tests have Android stubs whose Log methods throw.
        runCatching { Log.w("NexusRouting", "Using Kotlin routing because native initialization failed", reason) }
        return KotlinRouteEngine()
    }

    // The synchronous query API is consumed on Dispatchers.Default. Each query captures
    // the latest submitted snapshot. A concurrent reload cannot modify an in-flight engine.
    private class VenueEngine : RouteEngine {
        private var submitted: NavGraphData? = null
        private var attempt = CompletableFuture.completedFuture<RouteEngine>(KotlinRouteEngine())
        @Volatile private var available = attempt

        override fun load(graph: NavGraphData) {
            val onMain = isMainThread()
            val next = submit(graph, onMain)
            // Worker callers retain the synchronous validation/error contract.
            if (!onMain) resolve(next)
        }

        @Synchronized
        private fun submit(graph: NavGraphData, onMain: Boolean): CompletableFuture<RouteEngine> {
            if (graph === submitted && !attempt.isCompletedExceptionally) return attempt
            val previous = available
            val next = CompletableFuture.supplyAsync { select().apply { load(graph) } }
            // Queries submitted after a failed reload still see the last valid venue,
            // even if another load was pending when this one was requested.
            available = next.handle { engine, error ->
                if (error == null) CompletableFuture.completedFuture(engine)
                else {
                    if (onMain) Log.e("NexusRouting", "Unable to prepare venue routing graph", error)
                    previous
                }
            }.thenCompose { it }
            submitted = graph
            attempt = next
            return next
        }

        private fun snapshot(): RouteEngine {
            val current = available
            check(current.isDone || !isMainThread()) {
                "Route graph is loading. Run synchronous routing queries on a worker thread."
            }
            return resolve(current)
        }

        private fun resolve(future: CompletableFuture<RouteEngine>): RouteEngine = try {
            future.join()
        } catch (error: CompletionException) {
            throw error.cause ?: error
        }

        // The host JVM's Android stubs have no looper and report SDK_INT zero.
        private fun isMainThread() = Build.VERSION.SDK_INT != 0 && Looper.myLooper() === Looper.getMainLooper()

        override fun nearestNode(x: Float, y: Float, levelId: Int) = snapshot().nearestNode(x, y, levelId)
        override fun shortestPath(fromNode: Int, toNode: Int, options: RouteOptions) =
            snapshot().shortestPath(fromNode, toNode, options)
        override fun planTour(request: TourRequest) = snapshot().planTour(request)
        override fun detectConflicts(items: List<TimedItem>, walkSpeedMPerMin: Float, minTransferMin: Int) =
            snapshot().detectConflicts(items, walkSpeedMPerMin, minTransferMin)
    }
}
