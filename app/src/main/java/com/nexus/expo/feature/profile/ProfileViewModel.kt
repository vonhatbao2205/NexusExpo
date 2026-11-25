package com.nexus.expo.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.RoomBookingRepository
import com.nexus.expo.model.repository.SettingsRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.AuthResult
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.user.RoomBooking
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.Venue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileState(
    val venue: Venue,
    val auth: AuthState,
    val settings: AppSettings,
    val registered: List<Session>,
    val waitlisted: List<Session>,
    val bookings: List<RoomBooking>,
    val planCount: Int,
    val favoriteCount: Int,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    venueRepository: VenueRepository,
    private val auth: AuthRepository,
    private val settingsRepository: SettingsRepository,
    plan: PlanRepository,
    registrations: RegistrationRepository,
    private val rooms: RoomBookingRepository,
    favorites: FavoritesRepository,
) : ViewModel() {
    private val venue = MutableStateFlow<Venue?>(null)
    private val events = Channel<String>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()
    val busy = MutableStateFlow(false)

    init { viewModelScope.launch { venue.value = venueRepository.venue() } }

    val state: StateFlow<ProfileState?> = combine(
        venue.filterNotNull(), auth.authState, settingsRepository.settings,
        combine(registrations.registrations, rooms.myBookings) { r, b -> r to b },
        combine(plan.items, favorites.favorites) { p, f -> p.size to f.size },
    ) { v, a, s, (regs, books), (planCount, favCount) ->
        val sorted = regs.values.mapNotNull { r -> v.sessionById[r.sessionId]?.let { it to r.status } }
            .sortedWith(compareBy({ it.first.day }, { it.first.startMin }))
        ProfileState(v, a, s, sorted.filter { it.second == RegistrationStatus.REGISTERED }.map { it.first },
            sorted.filter { it.second == RegistrationStatus.WAITLISTED }.map { it.first }, books.sortedWith(compareBy({ it.day }, { it.startMin })),
            planCount, favCount)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun updateSettings(t: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepository.update(t) }
    fun signOut() = viewModelScope.launch { auth.signOut() }
    fun cancelBooking(id: String) = viewModelScope.launch { rooms.cancel(id) }

    fun deleteAccount() = viewModelScope.launch {
        busy.value = true
        val r = auth.deleteAccount()
        busy.value = false
        events.send(if (r is AuthResult.Success) "deleted" else "delete_failed")
    }

    fun saveProfile(name: String, company: String, title: String, interests: List<String>) = viewModelScope.launch {
        busy.value = true
        val r = auth.updateProfile(name.trim(), company.trim(), title.trim(), interests)
        busy.value = false
        events.send(if (r.isSuccess) "saved" else "save_failed")
    }
}
