package com.nexus.expo.data

import com.nexus.expo.model.user.*
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import java.io.IOException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.json.*
import javax.inject.Inject
import java.time.Instant

private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
private fun JsonObject.created() = ExpoTime.parse(string("created_at")).toEpochMilli()
private fun JsonObject.seat() = Seat(string("session_id"), string("status"), created())
private fun JsonObject.booking(): Booking {
    val slot = ExpoTime.slot(string("room_id"), string("starts_at"), string("ends_at"))
    return Booking(string("id"), slot.roomId, slot.day, slot.startMin, slot.endMin, string("title"), created())
}

internal data class Snapshot(val plans: List<SavedPlan>, val favorites: List<String>, val seats: List<Seat>, val bookings: List<Booking>)

/** PostgREST operations use an explicit owner filter in addition to backend RLS. */
internal class RemoteStore @Inject constructor(private val clients: SupabaseClientHolder) {
    private suspend fun checkOwner(owner: String) {
        val client = clients.get()
        client.auth.awaitInitialization()
        if (client.auth.sessionStatus.value is SessionStatus.RefreshFailure) throw IOException("Session refresh unavailable")
        if (client.auth.currentUserOrNull()?.id != owner) throw VisitorSessionChanged()
    }

    private suspend fun rows(table: String, column: String, id: String) = clients.get().from(table).select {
        filter { eq(column, id) }
    }.decodeList<JsonObject>()

    // Keyset paging also handles projects with a server row cap below the requested limit.
    private suspend fun pages(
        table: String, key: String, owner: String? = null, columns: Columns = Columns.ALL,
    ): List<JsonObject> = buildList {
        var cursor: String? = null
        while (true) {
            if (owner != null) checkOwner(owner)
            val page = clients.get().from(table).select(columns) {
                filter {
                    owner?.let { eq("user_id", it) }
                    cursor?.let { gt(key, it) }
                }
                order(key, Order.ASCENDING)
                limit(500)
            }.decodeList<JsonObject>()
            if (owner != null) checkOwner(owner)
            if (page.isEmpty()) break
            addAll(page)
            cursor = page.last().string(key)
        }
    }

    suspend fun counts() = pages("sessions", "id", columns = Columns.list("id", "capacity", "registered_count"))
        .associate { row ->
            val id = row.string("id")
            id to SessionLive(id, row.string("capacity").toInt(), row.string("registered_count").toInt())
        }

    suspend fun slots() = pages("room_busy_slots", "id", columns = Columns.list("id", "room_id", "during"))
        .map { ExpoTime.range(it.string("room_id"), it.string("during")) }

    suspend fun bookings(owner: String) = pages("room_bookings", "id", owner).map { it.booking() }

    suspend fun snapshot(owner: String) = Snapshot(
        pages("plan_items", "item_id", owner).map {
            SavedPlan(it.string("item_id"), it.string("item_kind"), it.string("sort_order").toInt(), it.string("note"), it.created())
        },
        pages("favorites", "object_id", owner).map { it.string("object_id") },
        pages("registrations", "session_id", owner).map { it.seat() },
        bookings(owner),
    )

    suspend fun push(owner: String, op: Pending, plan: SavedPlan?) {
        checkOwner(owner)
        val isPlan = op.collection == Collection.PLAN
        val table = if (isPlan) "plan_items" else "favorites"
        val column = if (isPlan) "item_id" else "object_id"
        if (op.remove) {
            delete(table, column, op.itemId, owner)
        } else {
            val row = buildJsonObject {
                put("user_id", owner)
                put(column, op.itemId)
                if (isPlan) {
                    requireNotNull(plan)
                    put("item_kind", plan.kind)
                    put("sort_order", plan.position)
                    put("note", plan.note)
                    put("created_at", Instant.ofEpochMilli(plan.created).toString())
                }
            }
            clients.get().from(table).upsert(row) {
                onConflict = "user_id,$column"
                ignoreDuplicates = !isPlan
            }
        }
    }

    suspend fun delete(table: String, column: String, id: String, owner: String) {
        checkOwner(owner)
        clients.get().from(table).delete { filter { eq("user_id", owner); eq(column, id) } }
        checkOwner(owner)
    }

    suspend fun register(owner: String, id: String): Seat {
        checkOwner(owner)
        return clients.get().from("registrations").insert(buildJsonObject {
            put("user_id", owner)
            put("session_id", id)
        }) { select() }.decodeSingle<JsonObject>().seat()
    }

    suspend fun book(owner: String, room: String, day: Int, start: Int, end: Int, title: String): Booking {
        checkOwner(owner)
        return clients.get().from("room_bookings").insert(buildJsonObject {
            put("user_id", owner)
            put("room_id", room)
            put("starts_at", ExpoTime.instant(day, start).toString())
            put("ends_at", ExpoTime.instant(day, end).toString())
            put("title", title)
        }) { select() }.decodeSingle<JsonObject>().booking()
    }

    suspend fun profile(id: String, email: String, changes: JsonObject? = null): UserProfile {
        checkOwner(id)
        val row = if (changes == null) rows("profiles", "id", id).single()
        else clients.get().from("profiles").update(changes) { filter { eq("id", id) }; select() }.decodeSingle<JsonObject>()
        return UserProfile(id, email, row.string("display_name"), row.string("company"), row.string("job_title"),
            row.getValue("interests").jsonArray.map { it.jsonPrimitive.content }, row.string("badge_tier"))
    }
}
