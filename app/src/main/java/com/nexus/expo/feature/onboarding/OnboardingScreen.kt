package com.nexus.expo.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.auroraBackground
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.theme.NexusTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private val ZONES = listOf(Color(0xFFF26B1D), Color(0xFF8A5CF6), Color(0xFF2E9E5B), Color(0xFF0BA5A0), Color(0xFFE0218A), Color(0xFF4C6FFF))

/**
 * Three-page intro. Art and text move with the pager at different speeds (parallax), the page indicator stretches
 * with a spring, and an aurora glow drifts behind everything.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val c = NexusTheme.colors
    val t = rememberInfiniteTransition(label = "onb")
    val spin = t.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "spin")
    val dash = t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "dash")
    Column(
        Modifier.fillMaxSize()
            .auroraBackground(c.background, c.auroraStart.copy(alpha = 0.24f), c.auroraEnd.copy(alpha = 0.16f), c.accent.copy(alpha = 0.16f), c.auroraMid.copy(alpha = 0.6f))
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
            NexusButton(stringResource(R.string.skip), onDone, tone = ButtonTone.Ghost, compact = true)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Canvas(
                    Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f).graphicsLayer {
                        val off = pager.getOffsetDistanceInPages(page)
                        translationX = off * size.width * 0.45f
                        val s = 1f - 0.12f * kotlin.math.abs(off).coerceAtMost(1f)
                        scaleX = s; scaleY = s
                        alpha = 1f - 0.7f * kotlin.math.abs(off).coerceAtMost(1f)
                    },
                ) {
                    when (page) {
                        0 -> drawRingArt(spin.value, c.ink, c.gold)
                        1 -> drawRouteArt(dash.value, c.ink, c.signal)
                        else -> drawNightArt(spin.value, c.gold)
                    }
                }
                Spacer(Modifier.height(28.dp))
                val (title, body) = when (page) {
                    0 -> R.string.onb_1_title to R.string.onb_1_body
                    1 -> R.string.onb_2_title to R.string.onb_2_body
                    else -> R.string.onb_3_title to R.string.onb_3_body
                }
                Column(Modifier.fillMaxWidth().graphicsLayer {
                    val off = pager.getOffsetDistanceInPages(page)
                    translationX = -off * size.width * 0.15f
                    alpha = 1f - kotlin.math.abs(off).coerceAtMost(1f)
                }) {
                    Text(stringResource(title), style = NexusTheme.type.display, color = c.ink)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(body), style = NexusTheme.type.body, color = c.inkSoft)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                val on = i == pager.currentPage
                val w by animateDpAsState(if (on) 26.dp else 6.dp, NexusMotion.layoutSpring(), label = "dot")
                val col by animateColorAsState(if (on) c.signal else c.lineStrong, label = "dotColor")
                Box(Modifier.height(6.dp).width(w).clip(CircleShape).background(col))
            }
        }
        Spacer(Modifier.height(22.dp))
        NexusButton(
            stringResource(if (pager.currentPage == 2) R.string.get_started else R.string.next),
            { if (pager.currentPage == 2) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            tone = ButtonTone.Signal,
            icon = if (pager.currentPage == 2) Icons.AutoMirrored.Rounded.ArrowForward else null,
            modifier = Modifier.padding(horizontal = 28.dp).fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
    }
}

/** Six districts orbiting the Ring (page 1). */
private fun DrawScope.drawRingArt(spin: Float, ink: Color, gold: Color) {
    val cx = size.width / 2; val cy = size.height / 2; val r = size.minDimension * 0.36f
    drawCircle(gold.copy(alpha = 0.18f), r * 0.42f, Offset(cx, cy))
    drawCircle(gold, r * 0.42f, Offset(cx, cy), style = Stroke(size.minDimension * 0.03f))
    drawCircle(ink, r * 0.2f, Offset(cx, cy))
    rotate(spin, Offset(cx, cy)) {
        ZONES.forEachIndexed { i, col ->
            val a = Math.toRadians(i * 60.0 - 90)
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            drawLine(ink.copy(alpha = 0.15f), Offset(cx, cy), Offset(x, y), size.minDimension * 0.02f)
            rotate(i * 60f, Offset(x, y)) {
                drawRoundRect(col, Offset(x - r * 0.26f, y - r * 0.18f), Size(r * 0.52f, r * 0.36f), androidx.compose.ui.geometry.CornerRadius(r * 0.06f))
            }
        }
    }
}

/** A dashed walking route through numbered stops (page 2). */
private fun DrawScope.drawRouteArt(dash: Float, ink: Color, signal: Color) {
    val w = size.width; val h = size.height
    val stops = listOf(Offset(w * 0.18f, h * 0.78f), Offset(w * 0.34f, h * 0.36f), Offset(w * 0.62f, h * 0.6f), Offset(w * 0.82f, h * 0.22f))
    for (i in 0 until 6) for (j in 0 until 6) {
        drawRoundRect(ZONES[(i + j) % ZONES.size].copy(alpha = 0.16f), Offset(w * (0.06f + i * 0.15f), h * (0.06f + j * 0.15f)), Size(w * 0.11f, h * 0.11f),
            androidx.compose.ui.geometry.CornerRadius(w * 0.02f))
    }
    val p = Path().apply { moveTo(stops[0].x, stops[0].y); stops.drop(1).forEach { lineTo(it.x, it.y) } }
    drawPath(p, Color.White, style = Stroke(w * 0.035f))
    drawPath(p, signal, style = Stroke(w * 0.02f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.04f, w * 0.025f), -dash * w * 0.065f)))
    stops.forEach { s ->
        drawCircle(Color.White, w * 0.05f, s)
        drawCircle(signal, w * 0.04f, s)
    }
    drawCircle(ink, w * 0.015f, stops.last())
}

/** The ring glowing at night (page 3). */
private fun DrawScope.drawNightArt(spin: Float, gold: Color) {
    val cx = size.width / 2; val cy = size.height / 2; val r = size.minDimension * 0.4f
    drawCircle(Color(0xFF0B0E16), r * 1.18f, Offset(cx, cy))
    for (k in 0 until 40) {
        val a = Math.toRadians((k * 137.5 + spin) % 360)
        val rr = r * (0.2f + (k % 7) / 7f)
        drawCircle(Color.White.copy(alpha = 0.5f), size.minDimension * 0.006f, Offset(cx + rr * cos(a).toFloat(), cy + rr * sin(a).toFloat()))
    }
    drawCircle(gold, r * 0.55f, Offset(cx, cy), style = Stroke(size.minDimension * 0.035f))
    drawCircle(gold.copy(alpha = 0.25f), r * 0.65f, Offset(cx, cy), style = Stroke(size.minDimension * 0.08f))
    drawCircle(Color(0xFFFF2E57), size.minDimension * 0.03f, Offset(cx, cy))
}
