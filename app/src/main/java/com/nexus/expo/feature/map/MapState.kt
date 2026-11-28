package com.nexus.expo.feature.map

import com.nexus.expo.model.routing.TourPlan
import com.nexus.expo.model.user.BusySlot
import com.nexus.expo.model.user.PlanItem
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.RoomBooking
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.VenueObject
import kotlinx.serialization.Serializable

/** 2D plan or 2.5D architectural model. */
@Serializable
enum class ViewMode { PLAN, MODEL }

@Serializable
enum class KindFilter { BOOTHS, STAGES, ROOMS, SERVICES;

    fun matches(kind: ObjectKind): Boolean = when (this) {
        BOOTHS -> kind == ObjectKind.BOOTH || kind == ObjectKind.PAVILION
        STAGES -> kind == ObjectKind.HALL || kind == ObjectKind.STAGE
        ROOMS -> kind == ObjectKind.MEETING_ROOM
        SERVICES -> kind == ObjectKind.SERVICE
    }
}

@Serializable
enum class StatusFilter { AVAILABLE, LIMITED, FULL, CLOSED, LIVE_NOW, IN_PLAN, FAVORITES }

/** Everything the visitor can filter by. Groups are AND-ed, values inside a group are OR-ed. */
@Serializable
data class MapFilter(
    val query: String = "",
    val zones: Set<String> = emptySet(),
    val kinds: Set<KindFilter> = emptySet(),
    val statuses: Set<StatusFilter> = emptySet(),
) {
    val isActive: Boolean get() = query.isNotBlank() || zones.isNotEmpty() || kinds.isNotEmpty() || statuses.isNotEmpty()
    val conditionCount: Int get() = (if (query.isNotBlank()) 1 else 0) + zones.size + kinds.size + statuses.size
}

@Serializable
enum class SheetTab { EXPLORE, DETAILS, PLAN }

/** Operating state shown on the map (≥ 3 visual states, see Legend). */
enum class ObjectStatus { OPEN, LIMITED, FULL, CLOSED }

/** Per-object facts the renderer and the sheet need, derived from venue data + user state + expo clock. */
data class ObjectFacts(
    val status: ObjectStatus,
    val live: Session?,          // session happening right now in this room
    val next: Session?,          // next session today
    val seatsLeft: Int?,         // for the live/next session or room capacity
    val planOrder: Int?,         // 1-based position in the visit plan
    val favorite: Boolean,
    val registered: Boolean,     // visitor registered for a session here today
    val matches: Boolean,        // passes the current filter
)

/** Saved across rotation/process death through SavedStateHandle. */
@Serializable
data class MapSavedState(
    val levelId: Int = 1,
    val selectedId: String? = null,
    val filter: MapFilter = MapFilter(),
    val viewMode: ViewMode = ViewMode.MODEL,
    val sheetTab: SheetTab = SheetTab.EXPLORE,
    val showRoute: Boolean = true,
    /** Camera stored resolution-independently: world centre + dp per metre. */
    val cameraCenterX: Float? = null,
    val cameraCenterY: Float? = null,
    val cameraDpPerMetre: Float? = null,
    /** The summary (plan, search or welcome) is folded into a one-line bar so the map gets the room back. */
    val summaryCollapsed: Boolean = false,
)

data class PlanEntry(
    val item: PlanItem,
    val order: Int,
    val obj: VenueObject?,
    val session: Session?,
    val title: String,
    val subtitle: String,
    val arrivalMin: Int?,
    val walkMinFromPrevious: Float?,
    val issue: String?,
)

data class MapUiState(
    val venue: Venue,
    val saved: MapSavedState,
    val facts: Map<String, ObjectFacts>,
    val resultIds: List<String>,          // objects on any level matching the active filter, ranked
    val plan: List<PlanEntry>,
    val tour: TourPlan?,
    val conflicts: List<Pair<String, String>>,
    val isNight: Boolean,
    val clockLabel: String,
    val dayLabel: String,
    val simulatedClock: Boolean,
    val day: Int,
    val minute: Int,
    val registrations: Map<String, Registration>,
    val seats: Map<String, SessionLive>,
    val busy: Map<String, List<BusySlot>>,
    val myBookings: List<RoomBooking>,
) {
    val selected: VenueObject? get() = saved.selectedId?.let { venue.objectById[it] }
}

sealed interface MapEvent {
    data class FlyTo(val objectId: String, val zoomIn: Boolean = true) : MapEvent
    data object ResetView : MapEvent
    data class Message(val text: String) : MapEvent
}
