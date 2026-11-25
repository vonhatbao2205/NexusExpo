package com.nexus.expo.data

import com.nexus.expo.model.user.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import java.io.IOException
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.*
import javax.inject.Inject
import java.time.Instant

@Serializable
internal data class CountRow(val id: String, @SerialName("registered_count") val registered: Int)
@Serializable
internal data class RangeRow(val id: String, @SerialName("room_id") val room: String, val during: String)

private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
private fun JsonObject.created() = ExpoTime.parse(string("created_at")).toEpochMilli()
private fun JsonObject.seat() = Seat(string("session_id"), string("status"), created())
private fun JsonObject.booking(): Booking {
    val slot = ExpoTime.slot(string("room_id"), string("starts_at"), string("ends_at"))
    return Booking(string("id"), slot.roomId, slot.day, slot.startMin, slot.endMin, string("title"), created())
}

internal data class Snapshot(val plans: List<SavedPlan>, val favorites: List<String>, val seats: List<Seat>, val bookings: List<Booking>)

/** PostgREST operations use an explicit owner filter in addition to backend RLS. */
internal class RemoteStore @Inject constructor(private val client: SupabaseClient) {
    private fun checkOwner(owner: String) {
        if (client.auth.sessionStatus.value is SessionStatus.RefreshFailure) throw IOException("Session refresh unavailable")
        check(client.auth.currentUserOrNull()?.id == owner) { "Session changed" }
    }

    private suspend fun rows(table: String, column: String, id: String) = client.from(table).select {
        filter { eq(column, id) }
    }.decodeList<JsonObject>()

    suspend fun snapshot(owner: String): Snapshot {
        checkOwner(owner)
        return Snapshot(
            rows("plan_items", "user_id", owner).map {
                SavedPlan(it.string("item_id"), it.string("item_kind"), it.string("sort_order").toInt(), it.string("note"), it.created())
            },
            rows("favorites", "user_id", owner).map { it.string("object_id") },
            rows("registrations", "user_id", owner).map { it.seat() },
            rows("room_bookings", "user_id", owner).map { it.booking() },
        )
    }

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
            client.from(table).upsert(row) {
                onConflict = "user_id,$column"
                ignoreDuplicates = !isPlan
            }
        }
    }

    suspend fun delete(table: String, column: String, id: String, owner: String) {
        checkOwner(owner)
        client.from(table).delete { filter { eq("user_id", owner); eq(column, id) } }
    }

    suspend fun register(owner: String, id: String): Seat {
        checkOwner(owner)
        return client.from("registrations").insert(buildJsonObject {
            put("user_id", owner)
            put("session_id", id)
        }) { select() }.decodeSingle<JsonObject>().seat()
    }

    suspend fun book(owner: String, room: String, day: Int, start: Int, end: Int, title: String): Booking {
        checkOwner(owner)
        return client.from("room_bookings").insert(buildJsonObject {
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
        else client.from("profiles").update(changes) { filter { eq("id", id) }; select() }.decodeSingle<JsonObject>()
        return UserProfile(id, email, row.string("display_name"), row.string("company"), row.string("job_title"),
            row.getValue("interests").jsonArray.map { it.jsonPrimitive.content }, row.string("badge_tier"))
    }
}
