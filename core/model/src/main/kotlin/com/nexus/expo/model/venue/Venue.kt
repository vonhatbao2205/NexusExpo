package com.nexus.expo.model.venue

import kotlinx.serialization.Serializable

/**
 * The complete, immutable description of one expo edition. It is loaded once from
 * `assets/venue/nexus_expo_2026.json` and never mutated: everything that changes at
 * runtime (selection, plan, registrations, live seat counts) lives in separate state.
 */
@Serializable
data class Venue(
    val id: String,
    val name: String,
    val edition: String,
    val tagline: String,
    val city: String,
    val address: String,
    val timezone: String,
    val days: List<ExpoDay>,
    val levels: List<Level>,
    val zones: List<Zone>,
    val objects: List<VenueObject>,
    val exhibitors: List<Exhibitor>,
    val sessions: List<Session>,
    val speakers: List<Speaker>,
    val decor: List<Decor>,
    val nav: NavGraphData,
    /** Meeting-room slots already taken in the mock data set. */
    val roomBaselineBusy: List<BaselineBusy> = emptyList(),
) {
    val zoneById: Map<String, Zone> by lazy { zones.associateBy { it.id } }
    val objectById: Map<String, VenueObject> by lazy { objects.associateBy { it.id } }
    val exhibitorById: Map<String, Exhibitor> by lazy { exhibitors.associateBy { it.id } }
    val sessionById: Map<String, Session> by lazy { sessions.associateBy { it.id } }
    val speakerById: Map<String, Speaker> by lazy { speakers.associateBy { it.id } }
    val sessionsByObject: Map<String, List<Session>> by lazy {
        sessions.groupBy { it.objectId }.mapValues { (_, v) -> v.sortedWith(compareBy({ it.day }, { it.startMin })) }
    }
    fun objectsOnLevel(levelId: Int): List<VenueObject> = objects.filter { it.levelId == levelId }
}

@Serializable
data class ExpoDay(
    val index: Int,          // 1-based
    val dateIso: String,     // 2026-12-10
    val label: String,       // "Thu 10 Dec"
    val opensMin: Int,       // minutes since 00:00
    val closesMin: Int,
)

@Serializable
data class Level(
    val id: Int,
    val name: String,
    val shortName: String,   // "L1"
    val elevation: Float,    // metres, used by the 3D view
    val bounds: WorldRect,
)

@Serializable
enum class ZoneTheme { CORE, SPACE, ROBOTICS, GAMING, DIGITAL_ARTS, MOBILITY, GREEN, CONFERENCE, LAUNCHPAD }

/** A real-world exhibition that inspired a district's layout and wayfinding. */
@Serializable
data class Inspiration(
    val event: String,
    val city: String,
    val venue: String,
    val borrowed: String,    // what NEXUS borrowed from it (layout / wayfinding idea)
)

@Serializable
data class Zone(
    val id: String,
    val name: String,
    val shortName: String,
    val theme: ZoneTheme,
    val levelId: Int,
    val color: String,       // "#RRGGBB" — the district's identity colour
    val tagline: String,
    val description: String,
    val boundary: List<Pt>,
    val labelAnchor: Pt,
    val inspiredBy: List<Inspiration> = emptyList(),
)

@Serializable
enum class ObjectKind { BOOTH, PAVILION, HALL, STAGE, MEETING_ROOM, SERVICE }

@Serializable
enum class ServiceType { INFO, FOOD, LOUNGE, RESTROOM, FIRST_AID, ENTRANCE, CHARGING, ELEVATOR, ESCALATOR, CLOAKROOM }

/** Baseline operating state shipped with the data set; live data may override it. */
@Serializable
enum class Availability { OPEN, LIMITED, FULL, CLOSED }

/** Rendering hint for the 2.5D/3D extrusion. */
@Serializable
enum class Shape { BOX, DOME, CYLINDER, ARENA, GALLERY, PODIUM }

/** One interactive object on the map: everything the visitor can tap. */
@Serializable
data class VenueObject(
    val id: String,              // stable key, e.g. "GAM-B12"
    val code: String,            // short code printed on the map, e.g. "G12"
    val kind: ObjectKind,
    val levelId: Int,
    val zoneId: String,
    val name: String,
    val footprint: List<Pt>,     // closed polygon (world metres), clockwise
    val height: Float,           // extrusion height in metres
    val shape: Shape = Shape.BOX,
    val exhibitorId: String? = null,
    val capacity: Int = 0,
    val serviceType: ServiceType? = null,
    val availability: Availability = Availability.OPEN,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val entrance: Pt,            // where routes arrive
    val navNodeId: Int,          // nav-graph node nearest to the entrance
) {
    val bounds: WorldRect by lazy { WorldRect.of(footprint) }
    val center: Pt by lazy { Pt(bounds.centerX, bounds.centerY) }
    val isBookable: Boolean get() = kind == ObjectKind.HALL || kind == ObjectKind.STAGE || kind == ObjectKind.MEETING_ROOM
}

@Serializable
data class DemoSlot(
    val day: Int,
    val startMin: Int,
    val durationMin: Int,
    val title: String,
    val capacity: Int,
    val booked: Int,
)

@Serializable
data class Exhibitor(
    val id: String,
    val name: String,
    val tagline: String,
    val description: String,
    val zoneId: String,
    val boothId: String,
    val category: String,
    val country: String,          // ISO-3166 alpha-2
    val brandColor: String,       // "#RRGGBB"
    val monogram: String,         // 1–2 letters drawn as the logo
    val products: List<String>,
    val tags: List<String>,
    val demoSlots: List<DemoSlot> = emptyList(),
    val website: String = "",
)

@Serializable
enum class SessionKind { KEYNOTE, TALK, WORKSHOP, PANEL, DEMO, SHOW }

@Serializable
data class Session(
    val id: String,
    val title: String,
    val kind: SessionKind,
    val objectId: String,         // hall / stage / room where it happens
    val zoneId: String,           // track
    val day: Int,
    val startMin: Int,
    val endMin: Int,
    val capacity: Int,
    val registeredBase: Int,      // seats already taken in the mock data set
    val speakerIds: List<String>,
    val description: String,
    val level: String,            // Beginner / Intermediate / Advanced / All levels
    val language: String,         // "EN", "VI"
    val tags: List<String> = emptyList(),
) {
    val durationMin: Int get() = endMin - startMin
    fun overlaps(other: Session): Boolean = day == other.day && startMin < other.endMin && other.startMin < endMin
}

@Serializable
data class Speaker(
    val id: String,
    val name: String,
    val title: String,
    val company: String,
    val bio: String,
    val avatarColor: String,
)

@Serializable
data class BaselineBusy(val roomId: String, val day: Int, val startMin: Int, val endMin: Int)

@Serializable
enum class DecorKind {
    SITE, FLOOR, WALL, CORRIDOR, PLAZA, WATER, LAWN, TREE, RING, ROOF, TRACK, SCREEN, BRIDGE,

    /** Low planter box (Main Avenue); the only greenery outside Green Future's garden. */
    PLANTER,
}

/** Non-interactive scenery that gives the map its architecture (never hit-tested). */
@Serializable
data class Decor(
    val kind: DecorKind,
    val levelId: Int,
    val points: List<Pt>,
    val height: Float = 0f,
    val radius: Float = 0f,
    val zoneId: String? = null,
    val label: String? = null,
)

@Serializable
enum class NavNodeKind { WALKWAY, DOOR, ELEVATOR, ESCALATOR, STAIRS }

@Serializable
data class NavNode(val id: Int, val x: Float, val y: Float, val levelId: Int, val kind: NavNodeKind = NavNodeKind.WALKWAY)

/** Undirected corridor segment. Edges between levels are vertical connectors. */
@Serializable
data class NavEdge(val a: Int, val b: Int, val stepFree: Boolean = true)

@Serializable
data class NavGraphData(val nodes: List<NavNode>, val edges: List<NavEdge>)
