package com.nexus.expo.feature.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.core.ExpoTime
import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.RoomBookingRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.routing.RouteEngine
import com.nexus.expo.model.routing.TimedItem
import com.nexus.expo.model.routing.TourPlan
import com.nexus.expo.model.routing.TourRequest
import com.nexus.expo.model.routing.TourStop
import com.nexus.expo.model.user.BookingResult
import com.nexus.expo.model.user.BusySlot
import com.nexus.expo.model.user.PlanItem
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.RegistrationResult
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.venue.Availability
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.ServiceType
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.VenueObject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Single source of truth for the Explore screen. The canvas, the filter bar and the bottom sheet all
 * render from [state]; every user action goes through a method here, so selection, plan and filter
 * can never disagree between the map and the sheet.
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val venueRepository: VenueRepository,
    private val planRepository: PlanRepository,
    private val favoritesRepository: FavoritesRepository,
    private val registrationRepository: RegistrationRepository,
    private val roomBookingRepository: RoomBookingRepository,
    private val routeEngine: RouteEngine,
    private val clock: ExpoClock,
    private val focusBus: com.nexus.expo.core.MapFocusBus,
    private val settingsRepository: com.nexus.expo.model.repository.SettingsRepository,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val saved = MutableStateFlow(
        savedStateHandle.get<String>(KEY)?.let { runCatching { json.decodeFromString<MapSavedState>(it) }.getOrNull() }
            ?: MapSavedState(),
    )
    private val venueFlow = MutableStateFlow<Venue?>(null)

    /**
     * Every change of the saved controls goes through here and reaches the [SavedStateHandle] before the call
     * returns. Writing from a collector instead left a window in which the model could be destroyed after the screen
     * showed a change but before the handle held it, so a recreated model came back with older controls.
     */
    private inline fun updateSaved(transform: (MapSavedState) -> MapSavedState) {
        saved.update(transform)
        savedStateHandle[KEY] = json.encodeToString(MapSavedState.serializer(), saved.value)
    }
    private val events = Channel<MapEvent>(Channel.BUFFERED)
    val eventFlow: Flow<MapEvent> = events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val venue = venueRepository.venue()
            routeEngine.load(venue.nav)
            clock.attach(venue.days)
            venueFlow.value = venue
        }
        viewModelScope.launch {
            combine(focusBus.request, venueFlow) { id, v -> if (v != null) id else null }.collect { id ->
                if (id != null) {
                    // a request may name an object or a session (then its room is shown)
                    val objectId = venueFlow.value?.sessionById?.get(id)?.objectId ?: id
                    focus(objectId)
                    focusBus.consume()
                }
            }
        }
    }

    private data class UserInputs(
        val plan: List<PlanItem>,
        val favorites: Set<String>,
        val registrations: Map<String, Registration>,
        val live: Map<String, SessionLive>,
        val busy: Map<String, List<BusySlot>>,
        val bookings: List<com.nexus.expo.model.user.RoomBooking>,
    )

    private val roomInputs = combine(roomBookingRepository.busy, roomBookingRepository.myBookings) { b, m -> b to m }

    private val userInputs: Flow<UserInputs> = combine(
        planRepository.items, favoritesRepository.favorites, registrationRepository.registrations,
        registrationRepository.live, roomInputs,
    ) { plan, fav, reg, live, rooms -> UserInputs(plan, fav, reg, live, rooms.first, rooms.second) }

    /** Tour plan recomputed (off the main thread) only when the plan, the day or the venue changes. */
    private val tourFlow: Flow<TourPlan?> = combine(venueFlow.filterNotNull(), planRepository.items,
        clock.time.map { it.day }.distinctUntilChanged(),
        settingsRepository.settings.map { it.stepFreeRoutes to it.walkingSpeedMPerMin }.distinctUntilChanged(),
    ) { v, plan, day, _ -> Triple(v, plan, day) }
        .flatMapLatest { (v, plan, day) -> flow { emit(planTour(v, plan, day)) }.flowOn(Dispatchers.Default) }

    val state: StateFlow<MapUiState?> = combine(venueFlow.filterNotNull(), saved, userInputs, clock.time, tourFlow) { venue, s, user, time, tour ->
        buildState(venue, s, user, time, tour)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // ───────────────────────── actions ─────────────────────────

    /** Tap on the canvas: select, or deselect when tapping the selected object / empty space. */
    fun onCanvasTap(objectId: String?) = updateSaved { s ->
        when {
            objectId == null -> s.copy(selectedId = null, sheetTab = if (s.sheetTab == SheetTab.DETAILS) SheetTab.EXPLORE else s.sheetTab)
            objectId == s.selectedId -> s.copy(selectedId = null, sheetTab = SheetTab.EXPLORE)
            else -> s.copy(selectedId = objectId, sheetTab = SheetTab.DETAILS)
        }
    }

    /** Long-press on the canvas toggles the object in the visit plan (multi-selection). */
    fun onCanvasLongPress(objectId: String) {
        val obj = venueFlow.value?.objectById?.get(objectId) ?: return
        viewModelScope.launch { togglePlanObject(obj, announce = true) }
    }

    /** Selecting from the sheet (results, plan rows…) also moves the camera to the object. */
    fun focus(objectId: String, openDetails: Boolean = true) {
        val venue = venueFlow.value ?: return
        val obj = venue.objectById[objectId] ?: return
        updateSaved {
            val sameLevel = it.levelId == obj.levelId
            it.copy(selectedId = objectId, levelId = obj.levelId, sheetTab = if (openDetails) SheetTab.DETAILS else it.sheetTab,
                cameraCenterX = if (sameLevel) it.cameraCenterX else null, cameraCenterY = if (sameLevel) it.cameraCenterY else null,
                cameraDpPerMetre = if (sameLevel) it.cameraDpPerMetre else null)
        }
        events.trySend(MapEvent.FlyTo(objectId))
    }

    fun clearSelection() = updateSaved { it.copy(selectedId = null, sheetTab = SheetTab.EXPLORE) }

    fun setLevel(levelId: Int) = updateSaved { s ->
        val keep = s.selectedId?.let { venueFlow.value?.objectById?.get(it)?.levelId == levelId } ?: false
        // a different level starts from its own "fit whole level" view, so the saved camera is dropped
        s.copy(levelId = levelId, selectedId = if (keep) s.selectedId else null,
            sheetTab = if (!keep && s.sheetTab == SheetTab.DETAILS) SheetTab.EXPLORE else s.sheetTab,
            cameraCenterX = if (levelId == s.levelId) s.cameraCenterX else null,
            cameraCenterY = if (levelId == s.levelId) s.cameraCenterY else null,
            cameraDpPerMetre = if (levelId == s.levelId) s.cameraDpPerMetre else null)
    }

    fun setViewMode(mode: ViewMode) = updateSaved { it.copy(viewMode = mode) }
    fun setSheetTab(tab: SheetTab) = updateSaved { it.copy(sheetTab = tab) }
    fun setSummaryCollapsed(collapsed: Boolean) = updateSaved { it.copy(summaryCollapsed = collapsed) }
    fun setShowRoute(show: Boolean) = updateSaved { it.copy(showRoute = show) }
    fun resetView() { events.trySend(MapEvent.ResetView) }

    fun setQuery(q: String) = updateSaved { it.copy(filter = it.filter.copy(query = q), sheetTab = SheetTab.EXPLORE) }
    fun toggleZone(id: String) = updateFilter { it.copy(zones = it.zones.toggle(id)) }
    fun toggleKind(k: KindFilter) = updateFilter { it.copy(kinds = it.kinds.toggle(k)) }
    fun toggleStatus(st: StatusFilter) = updateFilter { it.copy(statuses = it.statuses.toggle(st)) }
    fun clearFilter() = updateSaved { it.copy(filter = MapFilter()) }
    private fun updateFilter(f: (MapFilter) -> MapFilter) = updateSaved { it.copy(filter = f(it.filter), sheetTab = SheetTab.EXPLORE) }

    fun saveCamera(centerX: Float, centerY: Float, dpPerMetre: Float) =
        updateSaved { it.copy(cameraCenterX = centerX, cameraCenterY = centerY, cameraDpPerMetre = dpPerMetre) }

    fun setTime(day: Int, minute: Int) = clock.setSimulated(day, minute)
    fun resumeLiveClock() = clock.resumeLive()

    fun togglePlan(objectId: String) {
        val obj = venueFlow.value?.objectById?.get(objectId) ?: return
        viewModelScope.launch { togglePlanObject(obj, announce = false) }
    }

    fun togglePlanSession(sessionId: String) = viewModelScope.launch {
        if (planRepository.items.value.any { it.itemId == sessionId }) planRepository.remove(sessionId)
        else planRepository.add(sessionId, PlanItemKind.SESSION)
    }

    fun removePlanItem(itemId: String) = viewModelScope.launch { planRepository.remove(itemId) }
    fun clearPlan() = viewModelScope.launch { planRepository.clear() }

    /** Applies the optimiser's order (walking-optimal, time windows respected) to the saved plan. */
    fun optimizePlan() = viewModelScope.launch {
        val venue = venueFlow.value ?: return@launch
        val items = planRepository.items.value
        // Ask the routing core to reorder the stops (sessions stay anchored to their time slots).
        val tour = kotlinx.coroutines.withContext(Dispatchers.Default) {
            planTour(venue, items, clock.time.value.day, optimize = true)
        } ?: return@launch
        val current = items.map { it.itemId }
        val ordered = tour.orderedStopIds + current.filterNot { it in tour.orderedStopIds }
        planRepository.reorder(ordered)
        events.trySend(MapEvent.Message("route_optimized"))
    }

    fun movePlanItem(from: Int, to: Int) = viewModelScope.launch {
        val ids = planRepository.items.value.map { it.itemId }.toMutableList()
        if (from !in ids.indices || to !in ids.indices) return@launch
        ids.add(to, ids.removeAt(from))
        planRepository.reorder(ids)
    }

    fun toggleFavorite(objectId: String) = viewModelScope.launch { favoritesRepository.toggle(objectId) }

    fun register(sessionId: String) = viewModelScope.launch {
        when (val r = registrationRepository.register(sessionId)) {
            is RegistrationResult.Registered -> {
                if (planRepository.items.value.none { it.itemId == sessionId }) planRepository.add(sessionId, PlanItemKind.SESSION)
                events.trySend(MapEvent.Message("registered"))
            }
            is RegistrationResult.Waitlisted -> events.trySend(MapEvent.Message("waitlisted"))
            is RegistrationResult.Failed -> events.trySend(MapEvent.Message("registration_failed:${r.reason.name}"))
        }
    }

    fun cancelRegistration(sessionId: String) = viewModelScope.launch {
        registrationRepository.cancel(sessionId)
            .onSuccess { events.trySend(MapEvent.Message("registration_cancelled")) }
            .onFailure { events.trySend(MapEvent.Message("registration_failed:UNKNOWN")) }
    }

    fun bookRoom(roomId: String, day: Int, startMin: Int, endMin: Int) = viewModelScope.launch {
        when (val r = roomBookingRepository.book(roomId, day, startMin, endMin, "Meeting")) {
            is BookingResult.Booked -> events.trySend(MapEvent.Message("room_booked"))
            is BookingResult.Failed -> events.trySend(MapEvent.Message("booking_failed:${r.reason.name}"))
        }
    }

    fun cancelBooking(bookingId: String) = viewModelScope.launch { roomBookingRepository.cancel(bookingId) }
    val myBookings get() = roomBookingRepository.myBookings

    private suspend fun togglePlanObject(obj: VenueObject, announce: Boolean) {
        val inPlan = planRepository.items.value.any { it.itemId == obj.id }
        if (inPlan) planRepository.remove(obj.id) else planRepository.add(obj.id, planKindOf(obj))
        if (announce) events.trySend(MapEvent.Message(if (inPlan) "plan_removed:${obj.code}" else "plan_added:${obj.code}"))
    }

    // ───────────────────────── derivation ─────────────────────────

    private fun buildState(venue: Venue, s: MapSavedState, user: UserInputs, time: ExpoTime, tour: TourPlan?): MapUiState {
        val planIndex = user.plan.withIndex().associate { (i, p) -> p.itemId to i + 1 }
        val today = venue.sessions.filter { it.day == time.day }
        val todayByObject = today.groupBy { it.objectId }
        val registeredHere = user.registrations.values.filter { it.status == RegistrationStatus.REGISTERED }
            .mapNotNull { venue.sessionById[it.sessionId] }.filter { it.day == time.day }.map { it.objectId }.toSet()
        val facts = HashMap<String, ObjectFacts>(venue.objects.size)
        for (o in venue.objects) {
            val sessions = todayByObject[o.id].orEmpty()
            val live = sessions.firstOrNull { time.minute in it.startMin until it.endMin }
            val next = sessions.firstOrNull { it.startMin >= time.minute }
            val status = statusOf(o, live, next, time, user, venue)
            val focusSession = live ?: next
            val seats = focusSession?.let { user.live[it.id]?.seatsLeft ?: (it.capacity - it.registeredBase) }
            // plan order: booths directly, sessions through their room
            val order = planIndex[o.id] ?: sessions.firstNotNullOfOrNull { planIndex[it.id] }
            val f0 = ObjectFacts(status, live, next, seats, order, o.id in user.favorites, o.id in registeredHere, true)
            facts[o.id] = f0
        }
        val filter = s.filter
        val results = ArrayList<Pair<String, Int>>()
        for (o in venue.objects) {
            val f = facts.getValue(o.id)
            val score = if (filter.isActive) matchScore(venue, o, f, filter, todayByObject[o.id].orEmpty()) else 0
            val matches = !filter.isActive || score > 0
            if (!matches) facts[o.id] = f.copy(matches = false)
            else if (filter.isActive) results += o.id to score
        }
        results.sortWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { venue.objectById.getValue(it.first).code })
        val plan = buildPlanEntries(venue, user.plan, tour, time)
        val conflicts = detectConflicts(venue, user, time)
        val day = venue.days.firstOrNull { it.index == time.day }
        return MapUiState(
            venue = venue, saved = s, facts = facts, resultIds = results.map { it.first }, plan = plan, tour = tour,
            conflicts = conflicts, isNight = time.isEvening, clockLabel = time.label, dayLabel = day?.label ?: "",
            simulatedClock = time.simulated, day = time.day, minute = time.minute,
            registrations = user.registrations, seats = user.live, busy = user.busy, myBookings = user.bookings,
        )
    }

    private fun statusOf(o: VenueObject, live: Session?, next: Session?, time: ExpoTime, user: UserInputs, venue: Venue): ObjectStatus {
        val day = venue.days.firstOrNull { it.index == time.day }
        val beforeOpen = day != null && time.minute < day.opensMin
        return when (o.kind) {
            ObjectKind.BOOTH, ObjectKind.PAVILION -> when {
                beforeOpen || time.minute >= ExpoTime.FLOOR_CLOSES_MIN -> ObjectStatus.CLOSED
                else -> o.availability.toStatus()
            }
            ObjectKind.HALL, ObjectKind.STAGE -> {
                val s = live ?: next ?: return ObjectStatus.CLOSED
                val l = user.live[s.id]
                val cap = l?.capacity ?: s.capacity
                val reg = l?.registered ?: s.registeredBase
                when {
                    reg >= cap -> ObjectStatus.FULL
                    reg >= cap * 0.85 -> ObjectStatus.LIMITED
                    else -> ObjectStatus.OPEN
                }
            }
            ObjectKind.MEETING_ROOM -> {
                val slots = user.busy[o.id].orEmpty().filter { it.day == time.day }
                when {
                    beforeOpen || time.minute >= 18 * 60 -> ObjectStatus.CLOSED
                    slots.any { time.minute in it.startMin until it.endMin } -> ObjectStatus.FULL
                    slots.any { it.startMin in time.minute until time.minute + 30 } -> ObjectStatus.LIMITED
                    else -> ObjectStatus.OPEN
                }
            }
            ObjectKind.SERVICE -> when {
                o.serviceType in ALWAYS_OPEN -> ObjectStatus.OPEN
                beforeOpen || time.minute >= 21 * 60 -> ObjectStatus.CLOSED
                o.availability != Availability.OPEN -> o.availability.toStatus()
                else -> ObjectStatus.OPEN
            }
        }
    }

    private fun matchScore(venue: Venue, o: VenueObject, f: ObjectFacts, filter: MapFilter, sessions: List<Session>): Int {
        if (filter.zones.isNotEmpty() && o.zoneId !in filter.zones) return 0
        if (filter.kinds.isNotEmpty() && filter.kinds.none { it.matches(o.kind) }) return 0
        if (filter.statuses.isNotEmpty() && filter.statuses.none { statusMatches(it, f) }) return 0
        val q = filter.query.trim().lowercase()
        if (q.isEmpty()) return 1
        val ex = o.exhibitorId?.let { venue.exhibitorById[it] }
        return when {
            o.code.lowercase() == q -> 100
            o.name.lowercase().startsWith(q) || ex?.name?.lowercase()?.startsWith(q) == true -> 60
            o.name.lowercase().contains(q) || ex?.name?.lowercase()?.contains(q) == true -> 40
            ex != null && (ex.category.lowercase().contains(q) || ex.tagline.lowercase().contains(q)) -> 25
            ex != null && (ex.tags.any { it.contains(q) } || ex.products.any { it.lowercase().contains(q) }) -> 20
            o.tags.any { it.lowercase().contains(q) } -> 15
            sessions.any { it.title.lowercase().contains(q) } -> 12
            venue.zoneById[o.zoneId]?.name?.lowercase()?.contains(q) == true -> 8
            o.serviceType?.name?.lowercase()?.replace('_', ' ')?.contains(q) == true -> 8
            else -> 0
        }
    }

    private fun statusMatches(s: StatusFilter, f: ObjectFacts) = when (s) {
        StatusFilter.AVAILABLE -> f.status == ObjectStatus.OPEN
        StatusFilter.LIMITED -> f.status == ObjectStatus.LIMITED
        StatusFilter.FULL -> f.status == ObjectStatus.FULL
        StatusFilter.CLOSED -> f.status == ObjectStatus.CLOSED
        StatusFilter.LIVE_NOW -> f.live != null
        StatusFilter.IN_PLAN -> f.planOrder != null
        StatusFilter.FAVORITES -> f.favorite
    }

    private fun buildPlanEntries(venue: Venue, plan: List<PlanItem>, tour: TourPlan?, time: ExpoTime): List<PlanEntry> {
        val legByTarget = tour?.legs?.associateBy { it.toId }.orEmpty()
        val issues = tour?.issues?.associateBy { it.stopId }.orEmpty()
        return plan.mapIndexed { i, item ->
            val session = venue.sessionById[item.itemId]
            val obj = venue.objectById[session?.objectId ?: item.itemId]
            val title = session?.title ?: obj?.name ?: item.itemId
            val subtitle = buildString {
                if (obj != null) append(obj.code).append(" · ").append(venue.zoneById[obj.zoneId]?.shortName ?: "")
                if (session != null) {
                    val d = venue.days.firstOrNull { it.index == session.day }?.label ?: ""
                    append(" · ").append(d).append(' ').append(fmt(session.startMin)).append('–').append(fmt(session.endMin))
                }
            }
            PlanEntry(
                item = item, order = i + 1, obj = obj, session = session, title = title, subtitle = subtitle,
                arrivalMin = tour?.arrivalMin?.get(item.itemId),
                walkMinFromPrevious = legByTarget[item.itemId]?.walkMin,
                issue = issues[item.itemId]?.let { "${it.kind.name}:${it.minutes}" }
                    ?: if (session != null && session.day != time.day) "OTHER_DAY:${session.day}" else null,
            )
        }
    }

    private fun planTour(venue: Venue, plan: List<PlanItem>, day: Int, optimize: Boolean = false): TourPlan? {
        if (plan.isEmpty()) return null
        val gate = venue.objects.firstOrNull { it.serviceType == ServiceType.ENTRANCE && it.name == "Main Gate" } ?: return null
        val stops = plan.mapNotNull { item ->
            val session = venue.sessionById[item.itemId]
            if (session != null) {
                if (session.day != day) return@mapNotNull null
                val room = venue.objectById[session.objectId] ?: return@mapNotNull null
                TourStop(item.itemId, room.navNodeId, session.durationMin, session.startMin, session.endMin)
            } else {
                val o = venue.objectById[item.itemId] ?: return@mapNotNull null
                TourStop(item.itemId, o.navNodeId, dwellMin = if (o.kind == ObjectKind.PAVILION) 20 else 12)
            }
        }
        if (stops.isEmpty()) return null
        val start = venue.days.firstOrNull { it.index == day }?.opensMin ?: 540
        return runCatching {
            val prefs = settingsRepository.settings.value
            routeEngine.planTour(
                TourRequest(
                    gate.navNodeId, stops, start, walkSpeedMPerMin = prefs.walkingSpeedMPerMin, optimizeOrder = optimize,
                    options = com.nexus.expo.model.routing.RouteOptions(stepFree = prefs.stepFreeRoutes),
                ),
            )
        }.getOrNull()
    }

    private fun detectConflicts(venue: Venue, user: UserInputs, time: ExpoTime): List<Pair<String, String>> {
        val ids = (user.plan.map { it.itemId } + user.registrations.keys).toSet()
        val items = ids.mapNotNull { venue.sessionById[it] }.filter { it.day == time.day }
            .map { TimedItem(it.id, it.startMin, it.endMin, venue.objectById[it.objectId]?.navNodeId) }
        if (items.size < 2) return emptyList()
        return runCatching { routeEngine.detectConflicts(items) }.getOrDefault(emptyList())
            .filter { it.kind == com.nexus.expo.model.routing.ConflictKind.OVERLAP }
            .map { it.firstId to it.secondId }
    }

    companion object {
        private const val KEY = "map_state"
        private val ALWAYS_OPEN = setOf(ServiceType.ENTRANCE, ServiceType.FIRST_AID, ServiceType.ELEVATOR, ServiceType.ESCALATOR, ServiceType.RESTROOM)

        fun planKindOf(o: VenueObject) = when (o.kind) {
            ObjectKind.MEETING_ROOM -> PlanItemKind.ROOM
            ObjectKind.HALL, ObjectKind.STAGE -> PlanItemKind.HALL
            else -> PlanItemKind.BOOTH
        }

        fun fmt(min: Int) = "%02d:%02d".format(min / 60, min % 60)

        private fun Availability.toStatus() = when (this) {
            Availability.OPEN -> ObjectStatus.OPEN
            Availability.LIMITED -> ObjectStatus.LIMITED
            Availability.FULL -> ObjectStatus.FULL
            Availability.CLOSED -> ObjectStatus.CLOSED
        }

        private fun <T> Set<T>.toggle(v: T): Set<T> = if (v in this) this - v else this + v
    }
}
