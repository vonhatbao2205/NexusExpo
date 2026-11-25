package com.nexus.expo.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme

/** Filter chip: outlined when off, filled ink when on; optional colour dot (zone colour). */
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
    val bg by animateColorAsState(if (selected) c.ink else c.surface, label = "chipBg")
    val fg by animateColorAsState(if (selected) c.background else c.ink, label = "chipFg")
    Row(
        modifier
            .height(36.dp)
            .clip(NexusShapes.pill)
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else c.line, NexusShapes.pill)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, style = NexusTheme.type.label, color = fg, maxLines = 1)
        if (trailingCount != null) {
            Text("$trailingCount", style = NexusTheme.type.code, color = fg.copy(alpha = 0.7f))
        }
    }
}

enum class StatusTone { Positive, Caution, Negative, Neutral, Live, Info }

/** Compact status label with a leading dot (pulsing for [StatusTone.Live]). */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier, solid: Boolean = false) {
    val c = NexusTheme.colors
    val color = when (tone) {
        StatusTone.Positive -> c.success
        StatusTone.Caution -> c.warning
        StatusTone.Negative -> c.danger
        StatusTone.Neutral -> c.inkFaint
        StatusTone.Live -> c.live
        StatusTone.Info -> c.signal
    }
    Row(
        modifier
            .clip(NexusShapes.pill)
            .background(if (solid) color else color.copy(alpha = 0.12f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dotColor = if (solid) Color.White else color
        if (tone == StatusTone.Live) {
            val t = rememberInfiniteTransition(label = "live")
            val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "liveA")
            Box(Modifier.size(7.dp).scale(0.8f + a * 0.3f).alpha(a).clip(CircleShape).background(dotColor))
        } else {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
        }
        Spacer(Modifier.width(6.dp))
        Text(text, style = NexusTheme.type.caption, color = if (solid) Color.White else color, maxLines = 1)
    }
}

/** Monospaced code tag, e.g. booth "G12". */
@Composable
fun CodeTag(code: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(NexusShapes.chip)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(code, style = NexusTheme.type.code, color = color)
    }
}
