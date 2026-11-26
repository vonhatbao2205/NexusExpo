package com.nexus.expo.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.designsystem.theme.pressScale

/**
 * Button tones. [Primary] is the high-contrast neutral CTA (ink), [Signal] the brand CTA, [Secondary] a filled
 * muted surface, [Ghost] text-only, [Danger] a tinted destructive action.
 */
enum class ButtonTone { Primary, Signal, Secondary, Ghost, Danger }

/** Pill-shaped button with spring press feedback and a cross-fade into its loading state. */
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
    val haptics = LocalHapticFeedback.current
    val (bg, fg, border) = when (tone) {
        ButtonTone.Primary -> Triple(c.ink, c.onInk, null)
        ButtonTone.Signal -> Triple(c.signal, c.onSignal, null)
        ButtonTone.Secondary -> Triple(c.surfaceMuted, c.ink, null)
        ButtonTone.Ghost -> Triple(Color.Transparent, c.signal, null)
        ButtonTone.Danger -> Triple(c.danger.copy(alpha = 0.12f), c.danger, null as BorderStroke?)
    }
    val bgAnimated by animateColorAsState(if (enabled) bg else c.surfaceMuted, tween(NexusMotion.MEDIUM), label = "bg")
    val content = if (enabled) fg else c.inkFaint
    Row(
        modifier = modifier
            .pressScale(interaction, if (compact) 0.95f else 0.97f)
            .clip(NexusShapes.pill)
            .background(bgAnimated)
            .then(if (border != null) Modifier.border(border, NexusShapes.pill) else Modifier)
            .clickable(interaction, indication = null, enabled = enabled && !loading, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .defaultMinSize(minHeight = if (compact) 38.dp else 52.dp)
            .padding(PaddingValues(horizontal = if (compact) 14.dp else 22.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            loading,
            transitionSpec = { fadeIn(tween(NexusMotion.SHORT)) togetherWith fadeOut(tween(NexusMotion.SHORT)) },
            contentAlignment = Alignment.Center,
            label = "btnLoading",
        ) { isLoading ->
            if (isLoading) {
                Box(Modifier.height(if (compact) 18.dp else 22.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = content, strokeWidth = 2.dp)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Icon(icon, null, tint = content, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text, style = if (compact) NexusTheme.type.label else NexusTheme.type.titleSmall.copy(fontSize = NexusTheme.type.body.fontSize),
                        color = content, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Round floating control used on top of the map (soft shadow, 44 dp touch target). */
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
    val bg by animateColorAsState(if (active) c.signal else c.surface, label = "ctrlBg")
    val fg by animateColorAsState(if (active) c.onSignal else c.ink, label = "ctrlFg")
    Box(
        modifier
            .size(size)
            .nexusShadow(Elevation.Medium, CircleShape)
            .clip(CircleShape)
            .background(bg)
            .nexusClickable(pressedScale = 0.92f, onClick = onClick),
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
    val bg by animateColorAsState(background, tween(NexusMotion.MEDIUM), label = "icBg")
    val fg by animateColorAsState(tint, tween(NexusMotion.MEDIUM), label = "icFg")
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .then(if (onClick != null) Modifier.nexusClickable(pressedScale = 0.88f, haptic = true, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(icon, transitionSpec = { NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut }, label = "icon") { ic ->
            Icon(ic, contentDescription, tint = fg, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/**
 * Vertical action tile: tinted circle with an icon over a short label (Google Maps / Apple Maps place-card action row).
 * [primary] fills the circle with the brand colour for the single most important action.
 */
@Composable
fun ActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val c = NexusTheme.colors
    val bg by animateColorAsState(
        when {
            primary -> c.signal
            selected -> c.signalSoft
            else -> c.surfaceMuted
        }, label = "tileBg",
    )
    val fg by animateColorAsState(
        when {
            !enabled -> c.inkFaint
            primary -> c.onSignal
            selected -> c.signal
            else -> c.ink
        }, label = "tileFg",
    )
    Column(
        modifier.clip(NexusShapes.cardSmall).nexusClickable(enabled = enabled, pressedScale = 0.94f, haptic = true, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            AnimatedContent(icon, transitionSpec = { NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut }, label = "tileIcon") { ic ->
                Icon(ic, null, tint = fg, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label, style = NexusTheme.type.caption, color = if (enabled) c.ink else c.inkFaint, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** Plain text button in the brand colour (secondary links such as "See all"). */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = NexusTheme.colors.signal) {
    Text(
        text, style = NexusTheme.type.label, color = color, maxLines = 1,
        modifier = modifier.clip(NexusShapes.pill).nexusClickable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}
