package com.nexus.expo.testing

import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.RoomBookingRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.BusySlot
import com.nexus.expo.model.user.PlanItem
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.RegistrationResult
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.user.RoomBooking
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.venue.Venue
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json

internal object VenueFixture : VenueRepository {
    private val json = Json { ignoreUnknownKeys = true }
    val dataset: Venue by lazy {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { it.resolve("settings.gradle.kts").isFile }
        json.decodeFromString<Venue>(root.resolve("app/src/main/assets/venue/nexus_expo_2026.json").readText())
    }

    override suspend fun venue() = dataset
}

internal class MemoryPlan : PlanRepository {
    override val items = MutableStateFlow(emptyList<PlanItem>())

    override suspend fun add(itemId: String, kind: PlanItemKind) {
        if (items.value.none { it.itemId == itemId }) {
            items.value += PlanItem(itemId, kind, items.value.size, addedAtEpochMs = 0)
        }
    }

    override suspend fun remove(itemId: String) {
        reorder(items.value.map { it.itemId }.filterNot { it == itemId })
    }

    override suspend fun reorder(orderedIds: List<String>) {
        val byId = items.value.associateBy { it.itemId }
        items.value = orderedIds.mapIndexed { index, id -> byId.getValue(id).copy(sortOrder = index) }
    }

    override suspend fun setNote(itemId: String, note: String) {
        items.value = items.value.map { if (it.itemId == itemId) it.copy(note = note) else it }
    }

    override suspend fun clear() { items.value = emptyList() }
}

internal class MemoryFavorites : FavoritesRepository {
    override val favorites = MutableStateFlow(emptySet<String>())

    override suspend fun toggle(objectId: String) {
        val ids = favorites.value
        favorites.value = if (objectId in ids) ids - objectId else ids + objectId
    }
}

internal class MemoryRegistrations : RegistrationRepository {
    override val registrations = MutableStateFlow(emptyMap<String, Registration>())
    override val live = MutableStateFlow(VenueFixture.dataset.sessions.associate {
        it.id to SessionLive(it.id, it.capacity, it.registeredBase)
    })

    override suspend fun register(sessionId: String): RegistrationResult {
        registrations.value += sessionId to Registration(sessionId, RegistrationStatus.REGISTERED, 0)
        return RegistrationResult.Registered(sessionId)
    }

    override suspend fun cancel(sessionId: String): Result<Unit> {
        registrations.value -= sessionId
        return Result.success(Unit)
    }
}

internal class BaselineRooms : RoomBookingRepository {
    override val busy = MutableStateFlow(VenueFixture.dataset.roomBaselineBusy.map {
        BusySlot(it.roomId, it.day, it.startMin, it.endMin, mine = false)
    }.groupBy { it.roomId })
    override val myBookings = MutableStateFlow(emptyList<RoomBooking>())

    override suspend fun book(roomId: String, day: Int, startMin: Int, endMin: Int, title: String) =
        error("This fixture only exposes the shipped room schedule")

    override suspend fun cancel(bookingId: String) = error("No personal bookings in this fixture")
}
