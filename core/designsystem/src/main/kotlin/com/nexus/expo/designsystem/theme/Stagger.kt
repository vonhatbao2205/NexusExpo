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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Which visit of a screen this is. The app shell bumps it every time the visitor opens another tab, so the opened
 * tab plays its entrance again. It stays the same across rotation and coming back from a detail screen, where the
 * content should simply be there. 0 outside the shell (each screen then plays once per process).
 */
val LocalScreenEntrance = compositionLocalOf { 0 }

/** Screen → the entrance generation it last played for. */
private val playedFor = mutableMapOf<String, Int>()
private const val ITEM_LIMIT = 8
private const val ITEM_DELAY_MS = 45
private const val TOTAL_MS = NexusMotion.LONG + (ITEM_LIMIT - 1) * ITEM_DELAY_MS

/** One clock per entrance, so recycling a list item never restarts its animation. */
@Stable
class Stagger internal constructor(enabled: Boolean, internal val generation: Int) {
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
    // Only the value at creation counts: a tab that is fading out while the next one opens must not restart its entrance.
    val generation = LocalScreenEntrance.current
    val stagger = remember(screen, reduceMotion) { Stagger(!reduceMotion && playedFor[screen] != generation, generation) }
    LaunchedEffect(stagger) {
        playedFor[screen] = stagger.generation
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
