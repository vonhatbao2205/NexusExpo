package com.nexus.expo.designsystem.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val visitedScreens = mutableSetOf<String>()
private const val ITEM_LIMIT = 8
private const val ITEM_DELAY_MS = 45
private const val TOTAL_MS = NexusMotion.LONG + (ITEM_LIMIT - 1) * ITEM_DELAY_MS

/** One clock per entrance, so recycling a list item never restarts its animation. */
@Stable
class Stagger internal constructor(enabled: Boolean) {
    internal var running by mutableStateOf(enabled)
        private set
    private val elapsed = Animatable(0f)

    internal suspend fun play() {
        elapsed.animateTo(TOTAL_MS.toFloat(), tween(TOTAL_MS, easing = LinearEasing))
        running = false
    }

    internal fun progress(index: Int): Float {
        val fraction = ((elapsed.value - index * ITEM_DELAY_MS) / NexusMotion.LONG).coerceIn(0f, 1f)
        return NexusMotion.EmphasizedDecelerate.transform(fraction)
    }
}

@Composable
fun rememberStagger(screen: String): Stagger {
    val reduceMotion = LocalReduceMotion.current
    val stagger = remember(screen, reduceMotion) { Stagger(!reduceMotion && screen !in visitedScreens) }
    LaunchedEffect(stagger) {
        visitedScreens.add(screen)
        if (stagger.running) stagger.play()
    }
    return stagger
}

fun Modifier.staggered(stagger: Stagger, index: Int): Modifier =
    if (!stagger.running || index !in 0 until ITEM_LIMIT) this
    else graphicsLayer {
        val progress = stagger.progress(index)
        alpha = progress
        translationY = (1f - progress) * 14.dp.toPx()
    }
