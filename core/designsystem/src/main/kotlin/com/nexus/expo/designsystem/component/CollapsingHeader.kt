package com.nexus.expo.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.LocalReduceMotion
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusTheme
import kotlin.math.roundToInt

/** Consumes vertical drags until the header is compact or expanded, then passes the rest to the list. */
@Stable
class CollapsingHeaderState internal constructor(
    private val locked: () -> Boolean,
    private val reduceMotion: () -> Boolean,
) {
    internal var rangePx by mutableFloatStateOf(0f)
        private set
    internal var offsetPx by mutableFloatStateOf(0f)
        private set

    internal val fraction: Float get() = if (rangePx == 0f) 0f else -offsetPx / rangePx
    private var scrollRevision = 0

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (locked() || available.y == 0f) return Offset.Zero
            scrollRevision++
            val before = offsetPx
            offsetPx = (before + available.y).coerceIn(-rangePx, 0f)
            return Offset(0f, offsetPx - before)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!locked() && fraction > 0f && fraction < 1f) {
                animateTo(if (fraction < 0.5f) 0f else -rangePx)
            }
            return Velocity.Zero
        }
    }

    internal fun updateRange(height: Int) {
        if (rangePx != height.toFloat()) {
            val previousFraction = fraction
            scrollRevision++
            rangePx = height.toFloat()
            offsetPx = -previousFraction * rangePx
        }
    }

    suspend fun expand() = animateTo(0f)

    private suspend fun animateTo(target: Float) {
        val revision = ++scrollRevision
        if (reduceMotion() || offsetPx == target) {
            offsetPx = target
            return
        }
        animate(offsetPx, target, animationSpec = tween(NexusMotion.MEDIUM, easing = NexusMotion.Emphasized)) { value, _ ->
            if (revision == scrollRevision) offsetPx = value
        }
    }
}

@Composable
fun rememberCollapsingHeaderState(locked: Boolean): CollapsingHeaderState {
    val currentLock = rememberUpdatedState(locked)
    val reduceMotion = rememberUpdatedState(LocalReduceMotion.current)
    val state = remember { CollapsingHeaderState({ currentLock.value }, { reduceMotion.value }) }
    LaunchedEffect(locked) { if (locked) state.expand() }
    return state
}

/**
 * Lays its content out at full height but only reports the uncollapsed part, sliding the content up as the header
 * collapses (layout phase only: scrolling never recomposes the header).
 */
private fun Modifier.collapsible(state: CollapsingHeaderState): Modifier = this.clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
    state.updateRange(placeable.height)
    val visible = (placeable.height + state.offsetPx).roundToInt().coerceIn(0, placeable.height)
    layout(placeable.width, visible) { placeable.place(0, state.offsetPx.roundToInt()) }
}

/**
 * iOS-style navigation header. A compact bar keeps the [actions] and fades a small [title] in once the large title
 * has scrolled away; below it the overline + large title (and anything in [collapsingContent], such as a search field
 * or filter cards) collapse with the content. A hairline appears under the bar when collapsed.
 */
@Composable
fun CollapsingLargeTitle(
    title: String,
    state: CollapsingHeaderState,
    modifier: Modifier = Modifier,
    overline: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    collapsingContent: @Composable ColumnScope.() -> Unit = {},
) {
    val c = NexusTheme.colors
    val compact by remember(state) { derivedStateOf { state.fraction > 0.5f } }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (overline != null) Text(
                    overline.uppercase(), style = NexusTheme.type.overline, color = c.signal, maxLines = 1,
                    modifier = (if (compact) Modifier.clearAndSetSemantics {} else Modifier).graphicsLayer { alpha = (1f - state.fraction * 2).coerceIn(0f, 1f) },
                )
                Text(
                    title, style = NexusTheme.type.titleSmall.copy(fontFamily = NexusTheme.type.title.fontFamily), color = c.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = (if (compact) Modifier else Modifier.clearAndSetSemantics {}).graphicsLayer {
                        val opacity = ((state.fraction - 0.5f) * 2f).coerceIn(0f, 1f)
                        alpha = opacity
                        translationY = (1f - opacity) * 6.dp.toPx()
                    },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        Column(Modifier.collapsible(state)) {
            Text(
                title, style = NexusTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp).then(if (compact) Modifier.clearAndSetSemantics {} else Modifier),
            )
            collapsingContent()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).graphicsLayer { alpha = state.fraction }.background(c.line))
    }
}
