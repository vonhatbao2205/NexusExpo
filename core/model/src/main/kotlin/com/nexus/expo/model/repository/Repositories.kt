package com.nexus.expo.model.repository

import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.AuthResult
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.user.BookingResult
import com.nexus.expo.model.user.BusySlot
import com.nexus.expo.model.user.PlanItem
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.RegistrationResult
import com.nexus.expo.model.user.RoomBooking
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.user.UserProfile
import com.nexus.expo.model.venue.Venue
import kotlinx.coroutines.flow.StateFlow

/** Static venue data set (mock data shipped in assets). */
interface VenueRepository {
    /** Parsed once and cached for the process lifetime. */
    suspend fun venue(): Venue
}

interface AuthRepository {
    val authState: StateFlow<AuthState>
    suspend fun signUp(email: String, password: String, displayName: String): AuthResult
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun resendConfirmation(email: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthResult
    /** True while a password-reset link has signed the visitor in and the new password is still to be chosen. */
    val passwordRecovery: StateFlow<Boolean>
    /** True after an auth link could not be used: expired, already used, or opened on another device than the request. */
    val authLinkFailed: StateFlow<Boolean>
    fun dismissAuthLinkFailure()
    /** Sets the password of the signed-in visitor and ends a pending password reset. */
    suspend fun updatePassword(password: String): AuthResult
    /** Leaves a pending password reset without a new password, by signing out. */
    suspend fun cancelPasswordRecovery()
    suspend fun continueAsGuest()
    suspend fun signOut()
    suspend fun deleteAccount(): AuthResult
    suspend fun updateProfile(displayName: String, company: String, jobTitle: String, interests: List<String>): Result<UserProfile>
    /** Hands an incoming `nexusexpo://auth/...` deep link to the auth client. Returns true if consumed. */
    fun handleDeepLink(uri: String): Boolean
}

/** Ordered personal visit plan. Offline-first: local DB is the source of truth, synced when signed in. */
interface PlanRepository {
    val items: StateFlow<List<PlanItem>>
    suspend fun add(itemId: String, kind: PlanItemKind)
    suspend fun remove(itemId: String)
    suspend fun reorder(orderedIds: List<String>)
    suspend fun setNote(itemId: String, note: String)
    suspend fun clear()
}

interface FavoritesRepository {
    val favorites: StateFlow<Set<String>>
    suspend fun toggle(objectId: String)
}

interface RegistrationRepository {
    /** Keyed by session id. */
    val registrations: StateFlow<Map<String, Registration>>
    /** Live seat counts keyed by session id (covers every session in the venue). */
    val live: StateFlow<Map<String, SessionLive>>
    suspend fun register(sessionId: String): RegistrationResult
    suspend fun cancel(sessionId: String): Result<Unit>
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

/** Mock meeting-room booking. Guests book locally; signed-in users book through Supabase. */
interface RoomBookingRepository {
    val myBookings: StateFlow<List<RoomBooking>>
    /** Busy ranges per room id (baseline + other visitors + mine), for every bookable room. */
    val busy: StateFlow<Map<String, List<BusySlot>>>
    suspend fun book(roomId: String, day: Int, startMin: Int, endMin: Int, title: String): BookingResult
    suspend fun cancel(bookingId: String): Result<Unit>
}
