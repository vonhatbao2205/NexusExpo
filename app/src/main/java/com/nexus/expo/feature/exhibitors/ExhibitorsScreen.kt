package com.nexus.expo.feature.exhibitors

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.CodeTag
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.ScreenHeader
import com.nexus.expo.designsystem.component.SearchField
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.LocalBottomChromeInset
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.venue.Exhibitor
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.Zone
import com.nexus.expo.ui.ExhibitorLogo
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DirectoryState(
    val venue: Venue, val query: String, val zone: String?, val favoritesOnly: Boolean,
    val sections: List<Pair<Char, List<Exhibitor>>>, val favorites: Set<String>, val count: Int,
)

@HiltViewModel
class ExhibitorsViewModel @Inject constructor(venueRepository: VenueRepository, private val favorites: FavoritesRepository) : ViewModel() {
    private val venue = MutableStateFlow<Venue?>(null)
    private val query = MutableStateFlow("")
    private val zone = MutableStateFlow<String?>(null)
    private val favOnly = MutableStateFlow(false)

    init { viewModelScope.launch { venue.value = venueRepository.venue() } }

    val state = combine(venue.filterNotNull(), query, zone, favOnly, favorites.favorites) { v, q, z, f, favs ->
        val needle = q.trim().lowercase()
        val list = v.exhibitors.filter { e ->
            (z == null || e.zoneId == z) && (!f || e.boothId in favs) &&
                (needle.isEmpty() || e.name.lowercase().contains(needle) || e.category.lowercase().contains(needle) ||
                    e.tags.any { it.contains(needle) } || e.products.any { it.lowercase().contains(needle) } ||
                    v.objectById[e.boothId]?.code?.lowercase() == needle)
        }.sortedBy { it.name.lowercase() }
        DirectoryState(v, q, z, f, list.groupBy { it.name.first().uppercaseChar() }.toList(), favs, list.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(q: String) { query.value = q }
    fun setZone(z: String?) { zone.update { if (it == z) null else z } }
    fun toggleFavoritesOnly() = favOnly.update { !it }
    fun toggleFavorite(boothId: String) = viewModelScope.launch { favorites.toggle(boothId) }
}

/**
 * Exhibitor directory: search, colourful district cards as the primary filter (Tabby "All stores" pattern),
 * an inset-grouped A–Z list and a letter rail for fast scrolling (HBX / Contacts pattern).
 * Tapping a row locates the booth on the map.
 */
@Composable
fun ExhibitorsScreen(onShowOnMap: (String) -> Unit, vm: ExhibitorsViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val c = NexusTheme.colors
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val zones = remember(ui.venue) { ui.venue.zones.filter { z -> ui.venue.exhibitors.any { it.zoneId == z.id } } }
    val zoneCounts = remember(ui.venue) { ui.venue.exhibitors.groupingBy { it.zoneId }.eachCount() }
    // index of each letter header inside the lazy list (header + rows per section, after the two leading items)
    val headerIndex = remember(ui.sections) {
        var i = 0
        ui.sections.associate { (letter, list) -> letter to i.also { i += 1 + list.size } }
    }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
        ScreenHeader(
            title = stringResource(R.string.exhibitors_title),
            overline = stringResource(R.string.exhibitors_overline, ui.venue.exhibitors.size),
            actions = {
                IconCircle(
                    if (ui.favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.favorites),
                    onClick = vm::toggleFavoritesOnly, size = 40.dp,
                    background = if (ui.favoritesOnly) FAV.copy(alpha = 0.14f) else c.surface, tint = if (ui.favoritesOnly) FAV else c.ink,
                    modifier = Modifier.nexusShadow(if (ui.favoritesOnly) Elevation.None else Elevation.Low, CircleShape),
                )
            },
        )
        SearchField(
            ui.query, vm::setQuery, stringResource(R.string.exhibitors_search_hint),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), clearDescription = stringResource(R.string.cd_clear_search),
        )
        Spacer(Modifier.height(14.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "all") {
                ZoneCard(null, stringResource(R.string.exhibitors_all), ui.venue.exhibitors.size, ui.zone == null) {
                    ui.zone?.let(vm::setZone)
                }
            }
            items(zones, key = { it.id }) { z ->
                ZoneCard(z, z.shortName, zoneCounts[z.id] ?: 0, ui.zone == z.id) { vm.setZone(z.id) }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (ui.count == 0) {
            EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.no_results_title), stringResource(R.string.no_results_body))
            return@Column
        }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(state = listState, contentPadding = PaddingValues(start = 20.dp, end = 34.dp, top = 6.dp, bottom = LocalBottomChromeInset.current + 20.dp)) {
                ui.sections.forEach { (letter, list) ->
                    item(key = "h$letter", contentType = "header") {
                        Text(
                            letter.toString(), style = NexusTheme.type.title, color = c.signal,
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, bottom = 8.dp).animateItem(),
                        )
                    }
                    items(list.size, key = { list[it].id }, contentType = { "row" }) { i ->
                        ExhibitorRow(
                            ui, list[i], first = i == 0, last = i == list.lastIndex,
                            onClick = { onShowOnMap(list[i].boothId) }, onFavorite = { vm.toggleFavorite(list[i].boothId) },
                            modifier = Modifier.animateItem(placementSpec = NexusMotion.itemPlacement),
                        )
                    }
                }
            }
            LetterRail(
                ui.sections.map { it.first }, Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            ) { letter -> headerIndex[letter]?.let { scope.launch { listState.scrollToItem(it) } } }
        }
    }
}

private val FAV = Color(0xFFFF4F7B)

@Composable
private fun ZoneCard(zone: Zone?, label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val zc = zone?.let { hexColor(it.color) } ?: c.signal
    val stroke by animateColorAsState(if (selected) zc else Color.Transparent, tween(NexusMotion.MEDIUM), label = "zoneStroke")
    val brush = if (zone == null) c.aurora else Brush.linearGradient(listOf(zc, lerp(zc, Color.Black, 0.3f)))
    Box(
        Modifier
            .size(width = 124.dp, height = 82.dp)
            .nexusShadow(if (selected) Elevation.Medium else Elevation.Low, NexusShapes.cardSmall)
            .border(2.5.dp, stroke, NexusShapes.cardSmall)
            .padding(3.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(brush)
            .drawBehind {
                val center = Offset(size.width, 0f)
                for (i in 1..3) drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * 0.45f * i, center = center, style = Stroke(1.dp.toPx()))
            }
            .nexusClickable(pressedScale = 0.95f, haptic = true, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (zone == null) Icon(Icons.Rounded.Apps, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(18.dp))
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(label, style = NexusTheme.type.label.copy(fontWeight = NexusTheme.type.titleSmall.fontWeight), color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count", style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun ExhibitorRow(
    ui: DirectoryState,
    e: Exhibitor,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = NexusTheme.colors
    val booth = ui.venue.objectById[e.boothId]
    val zone = ui.venue.zoneById[e.zoneId]
    val fav = e.boothId in ui.favorites
    val r = 20.dp
    val shape = RoundedCornerShape(topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(c.surface)) {
        Row(
            Modifier.fillMaxWidth().nexusClickable(pressedScale = 0.985f, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExhibitorLogo(e, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(e.tagline, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CodeTag(booth?.code ?: "—", zone?.let { hexColor(it.color) } ?: c.ink)
                    Text(e.category, style = NexusTheme.type.caption, color = c.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconCircle(
                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.favorite),
                onClick = onFavorite, background = if (fav) FAV.copy(alpha = 0.12f) else Color.Transparent,
                tint = if (fav) FAV else c.inkFaint, size = 38.dp,
            )
        }
        if (!last) Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(1.dp).background(c.line))
    }
}

/** Vertical A–Z index: tap or drag to jump; the letter under the finger is highlighted. */
@Composable
private fun LetterRail(letters: List<Char>, modifier: Modifier, onLetter: (Char) -> Unit) {
    val c = NexusTheme.colors
    val haptics = LocalHapticFeedback.current
    var active by remember { mutableStateOf<Char?>(null) }
    var heightPx by remember { mutableStateOf(1) }
    fun pick(y: Float) {
        if (letters.isEmpty()) return
        val i = ((y / heightPx) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val l = letters[i]
        if (l != active) { active = l; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onLetter(l) }
    }
    Column(
        modifier
            .clip(NexusShapes.pill)
            .background(if (active != null) c.surfaceMuted else Color.Transparent)
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { pick(it.y) }, onDragEnd = { active = null }, onDragCancel = { active = null },
                ) { change, _ -> pick(change.position.y) }
            }
            .pointerInput(letters) { detectTapGestures(onPress = { pick(it.y); tryAwaitRelease(); active = null }) }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { l ->
            Text(
                l.toString(), style = NexusTheme.type.overline, color = if (l == active) c.signal else c.inkSoft,
                modifier = Modifier.width(18.dp).padding(vertical = 1.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
