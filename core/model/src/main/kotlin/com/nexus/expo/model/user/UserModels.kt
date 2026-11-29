package com.nexus.expo.model.user

/** What the visitor saved into their personal plan. Mirrors `public.plan_items.item_kind`. */
enum class PlanItemKind(val wire: String) {
    BOOTH("booth"), SESSION("session"), ROOM("room"), HALL("hall");

    companion object {
        fun fromWire(value: String): PlanItemKind = entries.first { it.wire == value }
    }
}

data class PlanItem(
    val itemId: String,       // VenueObject.id for booths/rooms/halls, Session.id for sessions
    val kind: PlanItemKind,
    val sortOrder: Int,
    val note: String = "",
    val addedAtEpochMs: Long,
)

enum class RegistrationStatus(val wire: String) {
    REGISTERED("registered"), WAITLISTED("waitlisted");

    companion object {
        fun fromWire(value: String): RegistrationStatus = entries.first { it.wire == value }
    }
}

data class Registration(
    val sessionId: String,
    val status: RegistrationStatus,
    val createdAtEpochMs: Long,
)

/** Live seat count of a session (Supabase Realtime when signed in, simulated for guests). */
data class SessionLive(val sessionId: String, val capacity: Int, val registered: Int) {
    val seatsLeft: Int get() = (capacity - registered).coerceAtLeast(0)
    val isFull: Boolean get() = registered >= capacity
}

sealed interface RegistrationResult {
    data class Registered(val sessionId: String) : RegistrationResult
    data class Waitlisted(val sessionId: String) : RegistrationResult
    data class Failed(val reason: RegistrationFailure, val message: String? = null) : RegistrationResult
}

enum class RegistrationFailure { NOT_SIGNED_IN, OFFLINE, SESSION_ENDED, ALREADY_REGISTERED, UNKNOWN }

data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val company: String = "",
    val jobTitle: String = "",
    val interests: List<String> = emptyList(),
    val badgeTier: String = "visitor",
)

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    /** Browsing without an account: plan + registrations are simulated locally. */
    data object Guest : AuthState
    data class SignedIn(val profile: UserProfile) : AuthState
}

sealed interface AuthResult {
    data object Success : AuthResult
    /** Sign-up accepted, the user must confirm the e-mail before signing in. */
    data class NeedsEmailConfirmation(val email: String) : AuthResult
    data class Failure(val error: AuthError, val message: String? = null) : AuthResult
}

enum class AuthError { INVALID_CREDENTIALS, EMAIL_NOT_CONFIRMED, EMAIL_TAKEN, WEAK_PASSWORD, SAME_PASSWORD, INVALID_EMAIL, RATE_LIMITED, SIGNUP_UNAVAILABLE, NETWORK, UNKNOWN }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingDone: Boolean = false,
    val remindersEnabled: Boolean = true,
    val reminderLeadMin: Int = 10,
    val stepFreeRoutes: Boolean = false,
    val walkingSpeedMPerMin: Float = 72f,
    val reduceMotion: Boolean = false,
)

/** A meeting-room booking made by the current visitor. */
data class RoomBooking(
    val id: String,
    val roomId: String,
    val day: Int,
    val startMin: Int,
    val endMin: Int,
    val title: String,
    val createdAtEpochMs: Long,
)

/** A time range in which a room is not available (baseline mock data, other visitors, or mine). */
data class BusySlot(val roomId: String, val day: Int, val startMin: Int, val endMin: Int, val mine: Boolean)

sealed interface BookingResult {
    data class Booked(val booking: RoomBooking) : BookingResult
    data class Failed(val reason: BookingFailure, val message: String? = null) : BookingResult
}

enum class BookingFailure { SLOT_TAKEN, LIMIT_REACHED, OFFLINE, INVALID_RANGE, UNKNOWN }
