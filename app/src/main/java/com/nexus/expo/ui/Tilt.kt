package com.nexus.expo.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nexus.expo.designsystem.theme.rememberShaderClock

/**
 * Phase for holographic effects: a slow drift over time plus the device's left/right tilt (gravity sensor, low-pass
 * filtered), so the foil shimmers when the visitor tilts the phone at the gate. Without a sensor only the drift runs.
 */
@Composable
fun rememberHoloPhase(): State<Float> {
    val context = LocalContext.current
    val tilt = remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val target = (e.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f) + (e.values[1] / SensorManager.GRAVITY_EARTH) * 0.3f
                tilt.floatValue += (target - tilt.floatValue) * 0.15f
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }
    val clock = rememberShaderClock(!com.nexus.expo.designsystem.theme.LocalReduceMotion.current)
    return remember { derivedStateOf { clock.value * 0.12f + tilt.floatValue * 0.8f } }
}
