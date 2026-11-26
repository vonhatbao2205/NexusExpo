package com.nexus.expo.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nexus.expo.model.user.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.UUID

internal const val GUEST = "guest"

@Entity
internal data class LocalAccount(@PrimaryKey val slot: Int = 0, val owner: String, val hydrated: Boolean = false,
    @ColumnInfo(defaultValue = "''") val generation: String = UUID.randomUUID().toString(),
)

@Entity(indices = [Index("position", "created", "itemId")])
internal data class SavedPlan(@PrimaryKey val itemId: String, val kind: String, val position: Int, val note: String, val created: Long) {
    fun domain() = PlanItem(itemId, PlanItemKind.fromWire(kind), position, note, created)
}

@Entity
internal data class Favorite(@PrimaryKey val id: String)

@Entity(indices = [Index("created", "sessionId")])
internal data class Seat(
    @PrimaryKey val sessionId: String, val status: String, val created: Long,
    @ColumnInfo(defaultValue = "0") val reminded: Boolean = false,
) {
    fun domain() = Registration(sessionId, RegistrationStatus.fromWire(status), created)
}

@Entity(indices = [Index("day", "startMin", "id")])
internal data class Booking(
    @PrimaryKey val id: String, val roomId: String, val day: Int, val startMin: Int,
    val endMin: Int, val title: String, val created: Long,
) {
    fun domain() = RoomBooking(id, roomId, day, startMin, endMin, title, created)
    fun slot() = BusySlot(roomId, day, startMin, endMin, true)
}

internal enum class Collection { PLAN, FAVORITE }

/** The revision protects a newer local edit from an older HTTP acknowledgement. */
@Entity(primaryKeys = ["collection", "itemId"], indices = [Index("revision")])
internal data class Pending(
    val collection: Collection, val itemId: String, val remove: Boolean,
    val knownAbsent: Boolean, val revision: String = UUID.randomUUID().toString(),
)

@Dao
internal abstract class VisitorDao {
    @Query("SELECT owner FROM LocalAccount WHERE slot = 0") abstract suspend fun owner(): String?
    @Query("SELECT * FROM LocalAccount WHERE slot = 0") abstract suspend fun account(): LocalAccount?
    @Query("SELECT * FROM LocalAccount WHERE slot = 0") abstract fun observeAccount(): Flow<LocalAccount?>
    @Query("SELECT hydrated FROM LocalAccount WHERE slot = 0") abstract suspend fun hydrated(): Boolean?
    @Upsert abstract suspend fun setAccount(account: LocalAccount)
    @Query("DELETE FROM LocalAccount") abstract suspend fun forgetAccount()

    @Query("SELECT * FROM SavedPlan ORDER BY position, created, itemId") protected abstract fun plansRows(): Flow<List<SavedPlan>>
    fun plans() = plansRows().distinctUntilChanged()
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM SavedPlan") abstract suspend fun nextPlanPosition(): Int
    @Query("SELECT * FROM SavedPlan WHERE itemId = :id") abstract suspend fun plan(id: String): SavedPlan?
    @Upsert abstract suspend fun save(row: SavedPlan)
    @Query("DELETE FROM SavedPlan WHERE itemId = :id") abstract suspend fun removePlan(id: String)
    @Query("DELETE FROM SavedPlan") abstract suspend fun clearPlans()

    @Query("SELECT id FROM Favorite ORDER BY id") protected abstract fun favoritesRows(): Flow<List<String>>
    fun favorites() = favoritesRows().distinctUntilChanged()
    @Query("SELECT EXISTS(SELECT 1 FROM Favorite WHERE id = :id)") abstract suspend fun favorite(id: String): Boolean
    @Upsert abstract suspend fun save(row: Favorite)
    @Query("DELETE FROM Favorite WHERE id = :id") abstract suspend fun removeFavorite(id: String)
    @Query("DELETE FROM Favorite") abstract suspend fun clearFavorites()

    @Query("SELECT * FROM Seat ORDER BY created, sessionId") protected abstract fun seatsRows(): Flow<List<Seat>>
    fun seats() = seatsRows().distinctUntilChanged()
    @Query("SELECT * FROM Seat WHERE sessionId = :id") abstract suspend fun seat(id: String): Seat?
    @Upsert abstract suspend fun save(row: Seat)
    @Query("DELETE FROM Seat WHERE sessionId = :id") abstract suspend fun removeSeat(id: String)
    @Query("DELETE FROM Seat") abstract suspend fun clearSeats()

    @Query("SELECT * FROM Booking ORDER BY day, startMin, id") protected abstract fun bookingsRows(): Flow<List<Booking>>
    fun bookings() = bookingsRows().distinctUntilChanged()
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

// Adding indexes in place avoids copying the four existing visitor tables.
internal val migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE LocalAccount ADD COLUMN generation TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE Seat ADD COLUMN reminded INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE INDEX index_SavedPlan_position_created_itemId ON SavedPlan(position, created, itemId)")
        db.execSQL("CREATE INDEX index_Seat_created_sessionId ON Seat(created, sessionId)")
        db.execSQL("CREATE INDEX index_Booking_day_startMin_id ON Booking(day, startMin, id)")
        db.execSQL("CREATE INDEX index_Pending_revision ON Pending(revision)")
    }
}

/** Local source of truth for the active visitor and their pending edits. */
@Database(entities = [LocalAccount::class, SavedPlan::class, Favorite::class, Seat::class, Booking::class, Pending::class], version = 2)
abstract class NexusDatabase : RoomDatabase() {
    internal abstract fun visitor(): VisitorDao
}
