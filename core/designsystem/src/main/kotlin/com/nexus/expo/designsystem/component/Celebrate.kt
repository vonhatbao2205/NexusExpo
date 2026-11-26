package com.nexus.expo.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Confirmation burst: a disc pops in on a spring, a check mark draws itself and twelve confetti dots fly out and fade.
 * Plays once each time [trigger] changes to a positive value (0 = idle) and draws nothing when idle.
 */
@Composable
fun SuccessBurst(trigger: Int, modifier: Modifier = Modifier, size: Dp = 132.dp, color: Color = NexusTheme.colors.success) {
    val c = NexusTheme.colors
    val haptics = LocalHapticFeedback.current
    val disc = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        disc.snapTo(0f); check.snapTo(0f); burst.snapTo(0f); fade.snapTo(1f)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        disc.animateTo(1f, NexusMotion.pressSpring())
        check.animateTo(1f, tween(320, easing = NexusMotion.EmphasizedDecelerate))
        burst.animateTo(1f, tween(520, easing = NexusMotion.EmphasizedDecelerate))
        fade.animateTo(0f, tween(360, delayMillis = 380))
    }
    val confetti = remember { listOf(c.auroraStart, c.auroraMid, c.auroraEnd, c.gold, color, c.signal) }
    val path = remember { Path() }
    val segment = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(size)) {
        val a = fade.value
        if (a <= 0f) return@Canvas
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.28f
        // confetti
        val b = burst.value
        if (b > 0f) for (i in 0 until 12) {
            val ang = Math.toRadians(i * 30.0 + 15.0)
            val dist = r * (1.15f + 0.85f * b)
            drawCircle(
                confetti[i % confetti.size].copy(alpha = a * (1f - b * 0.7f)),
                radius = (if (i % 2 == 0) 4.5f else 3f) * density * (1f - b * 0.4f),
                center = Offset(cx + dist * cos(ang).toFloat(), cy + dist * sin(ang).toFloat()),
            )
        }
        // halo + disc
        drawCircle(color.copy(alpha = 0.18f * a * disc.value), r * (1.25f + 0.25f * b), Offset(cx, cy))
        drawCircle(color.copy(alpha = a), r * disc.value, Offset(cx, cy))
        // check mark drawn progressively
        path.reset()
        path.moveTo(cx - r * 0.42f, cy + r * 0.02f)
        path.lineTo(cx - r * 0.1f, cy + r * 0.34f)
        path.lineTo(cx + r * 0.46f, cy - r * 0.3f)
        measure.setPath(path, false)
        segment.reset()
        measure.getSegment(0f, measure.length * check.value, segment, true)
        drawPath(segment, Color.White.copy(alpha = a), style = Stroke(r * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
