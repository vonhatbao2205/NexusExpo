package com.nexus.expo.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme

enum class ButtonTone { Primary, Signal, Secondary, Ghost, Danger }

/** Pill-shaped button with a gentle press scale. */
@Composable
fun NexusButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val c = NexusTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 900f), label = "press")
    val (bg, fg, border) = when (tone) {
        ButtonTone.Primary -> Triple(c.ink, c.background, null)
        ButtonTone.Signal -> Triple(c.signal, c.onSignal, null)
        ButtonTone.Secondary -> Triple(c.surface, c.ink, BorderStroke(1.dp, c.line))
        ButtonTone.Ghost -> Triple(Color.Transparent, c.ink, null)
        ButtonTone.Danger -> Triple(c.danger.copy(alpha = 0.12f), c.danger, null)
    }
    val bgAnimated by animateColorAsState(if (enabled) bg else c.surfaceMuted, label = "bg")
    Row(
        modifier = modifier
            .scale(scale)
            .clip(NexusShapes.pill)
            .background(bgAnimated)
            .then(if (border != null) Modifier.border(border, NexusShapes.pill) else Modifier)
            .clickable(interaction, indication = null, enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = if (compact) 38.dp else 50.dp)
            .padding(PaddingValues(horizontal = if (compact) 14.dp else 22.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val content = if (enabled) fg else c.inkFaint
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = content, strokeWidth = 2.dp)
        } else {
            if (icon != null) {
                Icon(icon, null, tint = content, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = NexusTheme.type.label, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Round floating control used on top of the map (shadowed, 44 dp touch target). */
@Composable
fun MapControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 44.dp,
) {
    val c = NexusTheme.colors
    val bg by animateColorAsState(if (active) c.ink else c.surface, label = "ctrlBg")
    val fg by animateColorAsState(if (active) c.background else c.ink, label = "ctrlFg")
    Box(
        modifier
            .size(size)
            .shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.22f))
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = fg, modifier = Modifier.size(20.dp))
    }
}

/** Small circular icon button without shadow (toolbars, list rows). */
@Composable
fun IconCircle(
    icon: ImageVector,
    contentDescription: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    background: Color = NexusTheme.colors.surfaceMuted,
    tint: Color = NexusTheme.colors.ink,
    size: Dp = 36.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
