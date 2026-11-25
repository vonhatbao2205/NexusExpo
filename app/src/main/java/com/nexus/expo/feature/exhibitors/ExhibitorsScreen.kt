package com.nexus.expo.feature.exhibitors

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.Monogram
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.venue.Exhibitor
import com.nexus.expo.model.venue.Venue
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

/** A–Z exhibitor directory (gamescom-style "find exhibitor → locate on hall plan"). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExhibitorsScreen(onShowOnMap: (String) -> Unit, vm: ExhibitorsViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val c = NexusTheme.colors
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
            Text(stringResource(R.string.exhibitors_overline, ui.venue.exhibitors.size).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint)
            Text(stringResource(R.string.exhibitors_title), style = NexusTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(44.dp).clip(NexusShapes.pill).background(c.surface).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = c.inkSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (ui.query.isEmpty()) Text(stringResource(R.string.exhibitors_search_hint), style = NexusTheme.type.body, color = c.inkFaint)
                    BasicTextField(ui.query, vm::setQuery, singleLine = true, textStyle = NexusTheme.type.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.signal), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(stringResource(R.string.favorites), ui.favoritesOnly, vm::toggleFavoritesOnly, icon = Icons.Rounded.Favorite) }
            items(ui.venue.zones.filter { z -> ui.venue.exhibitors.any { it.zoneId == z.id } }, key = { it.id }) { z ->
                FilterChip(z.shortName, ui.zone == z.id, { vm.setZone(z.id) }, dot = hexColor(z.color))
            }
        }
        if (ui.count == 0) {
            EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.no_results_title), stringResource(R.string.no_results_body))
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp)) {
            ui.sections.forEach { (letter, list) ->
                stickyHeader(key = "s$letter") {
                    Text(letter.toString(), style = NexusTheme.type.title, color = c.ink,
                        modifier = Modifier.fillMaxWidth().background(c.background).padding(vertical = 6.dp))
                }
                items(list, key = { it.id }) { e ->
                    val booth = ui.venue.objectById[e.boothId]
                    val zone = ui.venue.zoneById[e.zoneId]
                    val fav = e.boothId in ui.favorites
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(c.surface)
                            .clickable { onShowOnMap(e.boothId) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Monogram(e.monogram, hexColor(e.brandColor), size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.name, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(e.tagline, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                CodeTag(booth?.code ?: "—", zone?.let { hexColor(it.color) } ?: c.ink)
                                Text("${zone?.shortName.orEmpty()} · ${e.category}", style = NexusTheme.type.caption, color = c.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconCircle(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.favorite),
                            onClick = { vm.toggleFavorite(e.boothId) }, tint = if (fav) Color(0xFFFF4F7B) else c.inkSoft, size = 36.dp)
                    }
                }
            }
        }
    }
}
