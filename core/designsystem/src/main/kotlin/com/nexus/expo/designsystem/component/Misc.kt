package com.nexus.expo.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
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

/** Exhibitor "logo": brand-coloured rounded square with a monogram. */
@Composable
fun Monogram(text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.78f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.take(2), color = Color.White,
            style = NexusTheme.type.title.copy(fontSize = NexusTheme.type.title.fontSize * (size.value / 48f)),
        )
    }
}

/** Section title: small uppercase overline (default) or a bold title-sized heading when [large]. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    large: Boolean = false,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (large) {
            Text(title, style = NexusTheme.type.title, color = NexusTheme.colors.ink, modifier = Modifier.weight(1f))
        } else {
            Text(title.uppercase(), style = NexusTheme.type.overline, color = NexusTheme.colors.inkFaint, modifier = Modifier.weight(1f))
        }
        if (action != null && onAction != null) TextAction(action, onAction)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val c = NexusTheme.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.signalSoft, c.surfaceMuted))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = c.signal, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = NexusTheme.type.title, color = c.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = NexusTheme.type.body, color = c.inkSoft, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

/**
 * Segmented control with a sliding thumb (spring), equal-width segments. The thumb moves in the layout phase only,
 * so switching never re-measures the labels.
 */
@Composable
fun SegmentedTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NexusTheme.colors
    BoxWithConstraints(modifier.clip(NexusShapes.pill).background(c.surfaceMuted).padding(3.dp)) {
        val segment = maxWidth / options.size.coerceAtLeast(1)
        val thumbX by animateDpAsState(segment * selected, NexusMotion.layoutSpring(), label = "thumb")
        Box(
            Modifier
                .offset(x = thumbX)
                .width(segment)
                .height(36.dp)
                .nexusShadow(Elevation.Low, NexusShapes.pill)
                .clip(NexusShapes.pill)
                .background(if (c.isDark) c.surfaceRaised else c.surface),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                val fg by animateColorAsState(if (on) c.ink else c.inkSoft, tween(NexusMotion.MEDIUM), label = "segFg")
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp)
                        .semantics { this.selected = on }
                        .clip(NexusShapes.pill)
                        .nexusClickable(role = Role.Tab, pressedScale = 0.96f, haptic = !on) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = NexusTheme.type.label, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Key figure used in stat rows (Apple Maps place-card pattern). */
@Composable
fun StatCell(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = NexusTheme.colors.ink) {
    Column(modifier) {
        Text(label, style = NexusTheme.type.caption, color = NexusTheme.colors.inkFaint, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = NexusTheme.type.titleSmall, color = valueColor, maxLines = 1)
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(NexusTheme.colors.line))
}

/** Rounded surface card. [elevation] lifts it with a soft shadow in light mode (hairline in dark mode). */
@Composable
fun NexusCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    elevation: Elevation = Elevation.None,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .nexusShadow(elevation, NexusShapes.card)
            .clip(NexusShapes.card)
            .background(NexusTheme.colors.surface)
            .then(if (onClick != null) Modifier.nexusClickable(pressedScale = 0.98f, onClick = onClick) else Modifier)
            .padding(padding),
    ) { content() }
}

/** Initials avatar on a colour disc. */
@Composable
fun Avatar(name: String, color: Color, modifier: Modifier = Modifier, size: Dp = 28.dp, ring: Color? = null) {
    val initials = name.split(' ').filter { it.isNotBlank() }.mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
    Box(
        modifier
            .size(size)
            .then(if (ring != null) Modifier.border(2.dp, ring, CircleShape) else Modifier)
            .padding(if (ring != null) 2.dp else 0.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.75f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.caption.fontSize * (size.value / 30f)), color = Color.White, maxLines = 1)
    }
}

/** Overlapping avatars (max [max]) with a "+n" counter. */
@Composable
fun AvatarStack(people: List<Pair<String, Color>>, modifier: Modifier = Modifier, size: Dp = 24.dp, max: Int = 3) {
    val c = NexusTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(-(size * 0.3f))) {
        people.take(max).forEach { (name, color) -> Avatar(name, color, size = size + 4.dp, ring = c.surface) }
        if (people.size > max) {
            Box(
                Modifier.size(size + 4.dp).border(2.dp, c.surface, CircleShape).padding(2.dp).clip(CircleShape).background(c.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Text("+${people.size - max}", style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.overline.fontSize), color = c.inkSoft)
            }
        }
    }
}

/**
 * Search field: muted pill with a leading magnifier, animated clear button and an optional trailing slot.
 * [elevated] adds a soft shadow for use on top of maps or images.
 */
@Composable
fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    clearDescription: String? = null,
    onSubmit: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = NexusTheme.colors
    val focus = LocalFocusManager.current
    val field = rememberQueryFieldState(query)
    var focused by remember { mutableStateOf(false) }
    val stroke by animateColorAsState(if (focused) c.signal.copy(alpha = 0.6f) else Color.Transparent, tween(NexusMotion.MEDIUM), label = "searchStroke")
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (elevated) Modifier.nexusShadow(Elevation.Medium, NexusShapes.pill) else Modifier)
            .clip(NexusShapes.pill)
            .background(if (elevated) c.surface else c.surfaceMuted)
            .border(1.5.dp, stroke, NexusShapes.pill)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = if (focused) c.signal else c.inkSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (field.value.text.isEmpty()) Text(hint, style = NexusTheme.type.body, color = c.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = field.value, onValueChange = { field.onEdit(it, onQuery) }, singleLine = true,
                textStyle = NexusTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.signal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit?.invoke() }),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            )
        }
        AnimatedVisibility(field.value.text.isNotEmpty(), enter = fadeIn() + scaleIn(initialScale = 0.6f), exit = fadeOut() + scaleOut(targetScale = 0.6f)) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).nexusClickable(pressedScale = 0.85f) { onQuery(""); focus.clearFocus() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Cancel, clearDescription, tint = c.inkFaint, modifier = Modifier.size(18.dp))
            }
        }
        trailing?.invoke(this)
        if (trailing == null) Spacer(Modifier.width(6.dp))
    }
}

/** Settings/list row: leading icon tile, title, optional subtitle and trailing content (chevron by default). */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = NexusTheme.colors.ink,
    iconBackground: Color = NexusTheme.colors.surfaceMuted,
    subtitle: String? = null,
    titleColor: Color = NexusTheme.colors.ink,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = NexusTheme.colors.inkFaint) },
) {
    val c = NexusTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.nexusClickable(pressedScale = 0.98f, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(iconBackground), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = NexusTheme.type.bodyStrong, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Grouped list container (iOS inset-grouped style) with hairlines between children. */
@Composable
fun GroupedList(modifier: Modifier = Modifier, content: @Composable GroupScope.() -> Unit) {
    Column(modifier.fillMaxWidth().nexusShadow(Elevation.Low, NexusShapes.card).clip(NexusShapes.card).background(NexusTheme.colors.surface)) {
        GroupScope.content()
    }
}

object GroupScope {
    @Composable
    fun Divider(inset: Dp = 66.dp) {
        Box(Modifier.padding(start = inset).fillMaxWidth().height(1.dp).background(NexusTheme.colors.line))
    }
}

/** Thin rounded progress bar; [progress] is animated. */
@Composable
fun ProgressLine(progress: Float, color: Color, modifier: Modifier = Modifier, track: Color = NexusTheme.colors.surfaceMuted, height: Dp = 4.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), NexusMotion.enterTween(NexusMotion.LONG), label = "progress")
    Box(modifier.fillMaxWidth().height(height).clip(NexusShapes.pill).background(track)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth().graphicsLayer {
                scaleX = p
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            }.clip(NexusShapes.pill).background(color),
        )
    }
}

/** Large-title screen header: overline, bold title and a trailing action slot. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            if (overline != null) Text(overline.uppercase(), style = NexusTheme.type.overline, color = NexusTheme.colors.signal, maxLines = 1)
            Text(title, style = NexusTheme.type.headline, color = NexusTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}
