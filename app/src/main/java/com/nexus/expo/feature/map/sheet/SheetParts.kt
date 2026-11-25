package com.nexus.expo.feature.map.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.CodeTag
import com.nexus.expo.designsystem.component.Monogram
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.ObjectFacts
import com.nexus.expo.feature.map.ObjectStatus
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.VenueObject

/** Status label that reads naturally for the kind of object (open / filling up / full / closed / live). */
@Composable
fun StatusChip(kind: ObjectKind, facts: ObjectFacts) {
    if (facts.live != null) {
        StatusPill(stringResource(R.string.status_live), StatusTone.Live, solid = true)
        return
    }
    val room = kind == ObjectKind.HALL || kind == ObjectKind.STAGE || kind == ObjectKind.MEETING_ROOM
    val (text, tone) = when (facts.status) {
        ObjectStatus.OPEN -> stringResource(if (room) R.string.status_seats_available else R.string.status_open) to StatusTone.Positive
        ObjectStatus.LIMITED -> stringResource(if (room) R.string.status_filling_up else R.string.status_busy) to StatusTone.Caution
        ObjectStatus.FULL -> stringResource(if (kind == ObjectKind.MEETING_ROOM) R.string.status_occupied else R.string.status_full) to StatusTone.Negative
        ObjectStatus.CLOSED -> stringResource(R.string.status_closed) to StatusTone.Neutral
    }
    StatusPill(text, tone)
}

/** One row in result lists: logo/code, name, zone and status. */
@Composable
fun ObjectRow(ui: MapUiState, o: VenueObject, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val c = NexusTheme.colors
    val zone = ui.venue.zoneById[o.zoneId]
    val zc = zone?.let { hexColor(it.color) } ?: c.ink
    val ex = o.exhibitorId?.let { ui.venue.exhibitorById[it] }
    val facts = ui.facts[o.id]
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ex != null) Monogram(ex.monogram, hexColor(ex.brandColor), size = 42.dp)
        else Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(zc.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Text(o.code.take(3), style = NexusTheme.type.code, color = zc)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(ex?.name ?: o.name, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CodeTag(o.code, zc)
                Text(ex?.category ?: zone?.shortName.orEmpty(), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing()
        else if (facts != null) StatusChip(o.kind, facts)
        Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint, modifier = Modifier.size(18.dp))
    }
}

fun fmtMin(min: Int) = "%02d:%02d".format(min / 60, min % 60)
