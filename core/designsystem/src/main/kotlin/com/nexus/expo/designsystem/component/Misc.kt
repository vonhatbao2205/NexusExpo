package com.nexus.expo.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme

/** Exhibitor "logo": brand-coloured rounded square with a monogram. */
@Composable
fun Monogram(text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.take(2), color = Color.White,
            style = NexusTheme.type.title.copy(fontSize = NexusTheme.type.title.fontSize * (size.value / 48f)),
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), style = NexusTheme.type.overline, color = NexusTheme.colors.inkFaint, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action, style = NexusTheme.type.label, color = NexusTheme.colors.signal,
                modifier = Modifier.clip(NexusShapes.pill).clickable(role = Role.Button, onClick = onAction).padding(6.dp),
            )
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(NexusTheme.colors.surfaceMuted), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = NexusTheme.colors.inkSoft, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = NexusTheme.type.titleSmall, color = NexusTheme.colors.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = NexusTheme.type.body, color = NexusTheme.colors.inkSoft, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/** iOS-style segmented control (Pangea / Wanderlog pattern). */
@Composable
fun SegmentedTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NexusTheme.colors
    Row(
        modifier.clip(NexusShapes.pill).background(c.surfaceMuted).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val alpha by animateFloatAsState(if (on) 1f else 0f, label = "seg")
            Box(
                Modifier
                    .weight(1f)
                    .clip(NexusShapes.pill)
                    .background(c.surface.copy(alpha = alpha))
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = NexusTheme.type.label, color = if (on) c.ink else c.inkSoft, maxLines = 1)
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

/** Rounded surface card. */
@Composable
fun NexusCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(NexusShapes.card)
            .background(NexusTheme.colors.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
    ) { content() }
}
