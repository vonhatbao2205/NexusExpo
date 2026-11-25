package com.nexus.expo.data

import androidx.room.*
import com.nexus.expo.model.user.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

internal const val GUEST = "guest"

@Entity
internal data class LocalAccount(@PrimaryKey val slot: Int = 0, val owner: String, val hydrated: Boolean = false)

@Entity
internal data class SavedPlan(@PrimaryKey val itemId: String, val kind: String, val position: Int, val note: String, val created: Long) {
    fun domain() = PlanItem(itemId, PlanItemKind.fromWire(kind), position, note, created)
}

@Entity
internal data class Favorite(@PrimaryKey val id: String)

@Entity
internal data class Seat(@PrimaryKey val sessionId: String, val status: String, val created: Long) {
    fun domain() = Registration(sessionId, RegistrationStatus.fromWire(status), created)
}

@Entity
internal data class Booking(
    @PrimaryKey val id: String, val roomId: String, val day: Int, val startMin: Int,
    val endMin: Int, val title: String, val created: Long,
) {
    fun domain() = RoomBooking(id, roomId, day, startMin, endMin, title, created)
    fun slot() = BusySlot(roomId, day, startMin, endMin, true)
}

internal enum class Collection { PLAN, FAVORITE }

/** The revision protects a newer local edit from an older HTTP acknowledgement. */
@Entity(primaryKeys = ["collection", "itemId"])
internal data class Pending(
    val collection: Collection, val itemId: String, val remove: Boolean,
    val knownAbsent: Boolean, val revision: String = UUID.randomUUID().toString(),
)

@Dao
internal abstract class VisitorDao {
    @Query("SELECT owner FROM LocalAccount WHERE slot = 0") abstract suspend fun owner(): String?
    @Query("SELECT hydrated FROM LocalAccount WHERE slot = 0") abstract suspend fun hydrated(): Boolean?
    @Upsert abstract suspend fun setAccount(account: LocalAccount)
    @Query("DELETE FROM LocalAccount") abstract suspend fun forgetAccount()

    @Query("SELECT * FROM SavedPlan ORDER BY position, created, itemId") abstract fun plans(): Flow<List<SavedPlan>>
    @Query("SELECT * FROM SavedPlan WHERE itemId = :id") abstract suspend fun plan(id: String): SavedPlan?
    @Upsert abstract suspend fun save(row: SavedPlan)
    @Query("DELETE FROM SavedPlan WHERE itemId = :id") abstract suspend fun removePlan(id: String)
    @Query("DELETE FROM SavedPlan") abstract suspend fun clearPlans()

    @Query("SELECT id FROM Favorite ORDER BY id") abstract fun favorites(): Flow<List<String>>
    @Query("SELECT EXISTS(SELECT 1 FROM Favorite WHERE id = :id)") abstract suspend fun favorite(id: String): Boolean
    @Upsert abstract suspend fun save(row: Favorite)
    @Query("DELETE FROM Favorite WHERE id = :id") abstract suspend fun removeFavorite(id: String)
    @Query("DELETE FROM Favorite") abstract suspend fun clearFavorites()

    @Query("SELECT * FROM Seat ORDER BY created, sessionId") abstract fun seats(): Flow<List<Seat>>
    @Query("SELECT * FROM Seat WHERE sessionId = :id") abstract suspend fun seat(id: String): Seat?
    @Upsert abstract suspend fun save(row: Seat)
    @Query("DELETE FROM Seat WHERE sessionId = :id") abstract suspend fun removeSeat(id: String)
    @Query("DELETE FROM Seat") abstract suspend fun clearSeats()

    @Query("SELECT * FROM Booking ORDER BY day, startMin, id") abstract fun bookings(): Flow<List<Booking>>
    @Upsert abstract suspend fun save(row: Booking)
    @Query("DELETE FROM Booking WHERE id = :id") abstract suspend fun removeBooking(id: String)
    @Query("DELETE FROM Booking") abstract suspend fun clearBookings()

    @Query("SELECT * FROM Pending ORDER BY rowid") abstract suspend fun pending(): List<Pending>
    @Query("SELECT * FROM Pending WHERE collection = :collection AND itemId = :id")
    abstract suspend fun pending(collection: Collection, id: String): Pending?
    @Upsert abstract suspend fun save(row: Pending)
    @Query("DELETE FROM Pending WHERE revision = :revision") abstract suspend fun acknowledge(revision: String)
    @Query("DELETE FROM Pending") abstract suspend fun clearPending()

    @Transaction
    open suspend fun enqueue(collection: Collection, id: String, remove: Boolean, newItem: Boolean = false) {
        val old = pending(collection, id)
        val absent = old?.knownAbsent ?: newItem
        if (remove && absent && old != null) acknowledge(old.revision)
        else save(Pending(collection, id, remove, absent))
    }

    suspend fun clearVisitor() {
        clearPlans()
        clearFavorites()
        clearSeats()
        clearBookings()
        clearPending()
        forgetAccount()
    }
}

/** Local source of truth for the active visitor and their pending edits. */
@Database(entities = [LocalAccount::class, SavedPlan::class, Favorite::class, Seat::class, Booking::class, Pending::class], version = 1)
abstract class NexusDatabase : RoomDatabase() {
    internal abstract fun visitor(): VisitorDao
}
