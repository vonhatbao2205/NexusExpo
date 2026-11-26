package com.nexus.expo.feature.agenda

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.SessionKind
import com.nexus.expo.model.venue.Venue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AgendaFilter(
    val day: Int? = null,
    val tracks: Set<String> = emptySet(),
    val kinds: Set<SessionKind> = emptySet(),
    val query: String = "",
    val mineOnly: Boolean = false,
)

data class AgendaUiState(
    val venue: Venue,
    val filter: AgendaFilter,
    val day: Int,
    val nowDay: Int,
    val nowMinute: Int,
    val groups: List<Pair<Int, List<Session>>>,   // start minute → sessions
    val registrations: Map<String, Registration>,
    val planned: Set<String>,
    val seats: Map<String, SessionLive>,
    /** Number of sessions on each day (unfiltered), for the day strip. */
    val dayCounts: Map<Int, Int> = emptyMap(),
    /** Sessions on the selected day that the visitor registered for or saved. */
    val mineCount: Int = 0,
) {
    /** Number of active track/format filters (the search query and "mine" are shown separately). */
    val filterCount: Int get() = filter.tracks.size + filter.kinds.size
    val isToday: Boolean get() = day == nowDay
}

@HiltViewModel
class AgendaViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    venueRepository: VenueRepository,
    private val plan: PlanRepository,
    private val registrations: RegistrationRepository,
    clock: ExpoClock,
) : ViewModel() {
    private val venue = MutableStateFlow<Venue?>(null)
    private val filter = MutableStateFlow(AgendaFilter(day = handle.get<Int>("day"), mineOnly = handle.get<Boolean>("mine") ?: false))

    init {
        viewModelScope.launch { venue.value = venueRepository.venue() }
        viewModelScope.launch { filter.collect { handle["day"] = it.day; handle["mine"] = it.mineOnly } }
    }

    val state: StateFlow<AgendaUiState?> = combine(
        venue.filterNotNull(), filter, clock.time, combine(registrations.registrations, registrations.live, plan.items) { r, l, p -> Triple(r, l, p) },
    ) { v, f, time, (regs, seats, planItems) ->
        val day = f.day ?: time.day
        val plannedIds = planItems.map { it.itemId }.toSet()
        val q = f.query.trim().lowercase()
        val list = v.sessions.filter { s ->
            s.day == day &&
                (f.tracks.isEmpty() || s.zoneId in f.tracks) &&
                (f.kinds.isEmpty() || s.kind in f.kinds) &&
                (!f.mineOnly || s.id in regs || s.id in plannedIds) &&
                (q.isEmpty() || s.title.lowercase().contains(q) || s.tags.any { it.contains(q) } ||
                    s.speakerIds.any { v.speakerById[it]?.name?.lowercase()?.contains(q) == true } ||
                    v.objectById[s.objectId]?.name?.lowercase()?.contains(q) == true)
        }.sortedWith(compareBy({ it.startMin }, { it.objectId }))
        val dayCounts = v.sessions.groupingBy { it.day }.eachCount()
        val mineCount = v.sessions.count { it.day == day && (it.id in regs || it.id in plannedIds) }
        AgendaUiState(v, f, day, time.day, time.minute, list.groupBy { it.startMin }.toList(), regs, plannedIds, seats, dayCounts, mineCount)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDay(d: Int) = filter.update { it.copy(day = d) }
    fun toggleTrack(id: String) = filter.update { it.copy(tracks = if (id in it.tracks) it.tracks - id else it.tracks + id) }
    fun toggleKind(k: SessionKind) = filter.update { it.copy(kinds = if (k in it.kinds) it.kinds - k else it.kinds + k) }
    fun setQuery(q: String) = filter.update { it.copy(query = q) }
    fun setMineOnly(v: Boolean) = filter.update { it.copy(mineOnly = v) }
    fun clear() = filter.update { AgendaFilter(day = it.day) }
    fun clearTracksAndKinds() = filter.update { it.copy(tracks = emptySet(), kinds = emptySet()) }

    fun togglePlan(sessionId: String) = viewModelScope.launch {
        if (plan.items.value.any { it.itemId == sessionId }) plan.remove(sessionId) else plan.add(sessionId, PlanItemKind.SESSION)
    }
}
