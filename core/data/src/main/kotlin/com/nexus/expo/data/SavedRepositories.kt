package com.nexus.expo.data

import androidx.room.withTransaction
import com.nexus.expo.model.repository.*
import com.nexus.expo.model.user.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> AuthRepository.observe(empty: T, query: () -> Flow<T>) =
    authState.map { it.owner() }.distinctUntilChanged().flatMapLatest { owner ->
        if (owner == null) flowOf(empty) else query()
    }

internal suspend fun AuthRepository.currentOwner() = authState.first { it != AuthState.Loading }.owner()

/** Couples the local edit and its durable outbox entry in the same transaction. */
internal class SavedEdits @Inject constructor(
    private val db: NexusDatabase, private val auth: AuthRepository, private val work: SyncQueue,
) {
    suspend fun edit(block: suspend VisitorDao.(owner: String) -> Unit) {
        val owner = checkNotNull(auth.currentOwner()) { "A guest or account is required" }
        val dao = db.visitor()
        db.withTransaction {
            check(dao.owner() == owner)
            dao.block(owner)
        }
        if (owner != GUEST) work.schedule(owner)
    }
}

@Singleton
internal class VisitPlan @Inject constructor(
    db: NexusDatabase, auth: AuthRepository, private val edits: SavedEdits, @ApplicationScope scope: CoroutineScope,
) : PlanRepository {
    override val items = auth.observe(emptyList<PlanItem>()) { db.visitor().plans().map { rows -> rows.map(SavedPlan::domain) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override suspend fun add(itemId: String, kind: PlanItemKind) = edits.edit { owner ->
        require(itemId.length in 1..40)
        if (plan(itemId) == null) {
            val position = (plans().first().maxOfOrNull { it.position } ?: -1) + 1
            save(SavedPlan(itemId, kind.wire, position, "", System.currentTimeMillis()))
            if (owner != GUEST) enqueue(Collection.PLAN, itemId, false, newItem = hydrated() == true)
        }
    }

    override suspend fun remove(itemId: String) = edits.edit { owner ->
        if (plan(itemId) != null) {
            removePlan(itemId)
            if (owner != GUEST) enqueue(Collection.PLAN, itemId, true)
        }
    }

    override suspend fun reorder(orderedIds: List<String>) = edits.edit { owner ->
        val existing = plans().first().associateBy { it.itemId }
        (orderedIds + existing.keys).distinct().mapNotNull(existing::get).forEachIndexed { index, item ->
            if (item.position != index) {
                save(item.copy(position = index))
                if (owner != GUEST) enqueue(Collection.PLAN, item.itemId, false)
            }
        }
    }

    override suspend fun setNote(itemId: String, note: String) = edits.edit { owner ->
        require(note.length <= 280)
        plan(itemId)?.let { item ->
            save(item.copy(note = note))
            if (owner != GUEST) enqueue(Collection.PLAN, itemId, false)
        }
    }

    override suspend fun clear() = edits.edit { owner ->
        if (owner != GUEST) plans().first().forEach { enqueue(Collection.PLAN, it.itemId, true) }
        clearPlans()
    }
}

@Singleton
internal class VisitorFavorites @Inject constructor(
    db: NexusDatabase, auth: AuthRepository, private val edits: SavedEdits, @ApplicationScope scope: CoroutineScope,
) : FavoritesRepository {
    override val favorites = auth.observe(emptySet<String>()) { db.visitor().favorites().map { it.toSet() } }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    override suspend fun toggle(objectId: String) = edits.edit { owner ->
        require(objectId.length in 1..40)
        val remove = favorite(objectId)
        if (remove) removeFavorite(objectId) else save(Favorite(objectId))
        if (owner != GUEST) enqueue(Collection.FAVORITE, objectId, remove, newItem = !remove && hydrated() == true)
    }
}
