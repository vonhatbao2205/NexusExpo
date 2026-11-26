package com.nexus.expo.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.nexusClickable

/**
 * Filter chip. Off: white surface with a hairline. On: brand tint with a check mark that slides in, so the state is
 * readable without relying on colour alone. An optional colour [dot] identifies a zone.
 */
@Composable
fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    icon: ImageVector? = null,
    trailingCount: Int? = null,
) {
    val c = NexusTheme.colors
    val bg by animateColorAsState(if (selected) c.signalSoft else c.surface, tween(NexusMotion.MEDIUM), label = "chipBg")
    val fg by animateColorAsState(if (selected) c.signal else c.ink, tween(NexusMotion.MEDIUM), label = "chipFg")
    val stroke by animateColorAsState(if (selected) c.signal.copy(alpha = 0.35f) else c.line, tween(NexusMotion.MEDIUM), label = "chipLine")
    Row(
        modifier
            .height(36.dp)
            .semantics { this.selected = selected }
            .clip(NexusShapes.pill)
            .background(bg)
            .border(1.dp, stroke, NexusShapes.pill)
            .nexusClickable(role = Role.Checkbox, pressedScale = 0.94f, haptic = true, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AnimatedVisibility(
            visible = selected && icon == null,
            enter = fadeIn(tween(NexusMotion.SHORT)) + expandHorizontally(NexusMotion.layoutSpring()),
            exit = fadeOut(tween(NexusMotion.SHORT)) + shrinkHorizontally(NexusMotion.layoutSpring()),
        ) {
            Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(16.dp))
        }
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, style = NexusTheme.type.label, color = fg, maxLines = 1)
        if (trailingCount != null) {
            Box(
                Modifier.height(18.dp).clip(NexusShapes.pill).background(if (selected) c.signal else c.surfaceMuted)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$trailingCount", style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.overline.fontSize),
                    color = if (selected) c.onSignal else c.inkSoft)
            }
        }
    }
}

enum class StatusTone { Positive, Caution, Negative, Neutral, Live, Info }

@Composable
fun statusColor(tone: StatusTone): Color {
    val c = NexusTheme.colors
    return when (tone) {
        StatusTone.Positive -> c.success
        StatusTone.Caution -> c.warning
        StatusTone.Negative -> c.danger
        StatusTone.Neutral -> c.inkFaint
        StatusTone.Live -> c.live
        StatusTone.Info -> c.signal
    }
}

/** Compact status label with a leading dot; the dot of [StatusTone.Live] radiates a soft pulse. */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier, solid: Boolean = false) {
    val color = statusColor(tone)
    Row(
        modifier
            .clip(NexusShapes.pill)
            .background(if (solid) color else color.copy(alpha = if (NexusTheme.colors.isDark) 0.18f else 0.11f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dotColor = if (solid) Color.White else color
        if (tone == StatusTone.Live) LiveDot(dotColor) else Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(6.dp))
        Text(text, style = NexusTheme.type.caption.copy(fontWeight = NexusTheme.type.label.fontWeight), color = if (solid) Color.White else color, maxLines = 1)
    }
}

/** A dot with an expanding halo (draw phase only, no recomposition per frame). */
@Composable
fun LiveDot(color: Color, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "live")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = NexusMotion.EmphasizedDecelerate), RepeatMode.Restart), label = "liveP")
    Box(
        modifier.size(6.dp).drawBehind {
            val r = size.minDimension / 2f
            drawCircle(color.copy(alpha = 0.45f * (1f - p)), radius = r * (1f + 1.6f * p))
            drawCircle(color, radius = r)
        },
    )
}

/** Monospaced code tag, e.g. booth "G12". */
@Composable
fun CodeTag(code: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(NexusShapes.chip)
            .background(color.copy(alpha = if (NexusTheme.colors.isDark) 0.22f else 0.12f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(code, style = NexusTheme.type.code, color = color)
    }
}
