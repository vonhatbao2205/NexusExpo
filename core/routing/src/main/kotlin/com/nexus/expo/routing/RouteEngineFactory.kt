package com.nexus.expo.routing

import android.util.Log
import com.nexus.expo.model.routing.RouteEngine

/** Selects a routing engine for the current runtime. */
object RouteEngineFactory {
    /** Loads the packaged native library and verifies its bindings by constructing the core. */
    fun create(): RouteEngine = try {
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
}
