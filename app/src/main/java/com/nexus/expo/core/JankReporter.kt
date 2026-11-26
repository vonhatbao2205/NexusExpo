package com.nexus.expo.core

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Logs slow frames with the active navigation gate while the debug activity is visible. */
internal object JankReporter {
    fun <T : Enum<T>> install(activity: ComponentActivity, screen: StateFlow<T>) {
        val holder = PerformanceMetricsState.getHolderForHierarchy(activity.window.decorView)
        val stats = JankStats.createAndTrack(activity.window) { frame ->
            if (frame.isJank) Log.d("NexusJank", "durationMs=${frame.frameDurationUiNanos / 1_000_000.0} ${frame.states}")
        }
        stats.isTrackingEnabled = false
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                stats.isTrackingEnabled = true
                try {
                    screen.collect { holder.state?.putState("Screen", it.name) }
                } finally {
                    stats.isTrackingEnabled = false
                }
            }
        }
    }
}
