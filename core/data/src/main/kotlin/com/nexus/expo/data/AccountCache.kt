package com.nexus.expo.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

/** Guest reservations never cross the account boundary. Guest plan edits do, including their notes and order. */
internal suspend fun NexusDatabase.switchVisitor(owner: String?) = withTransaction {
    val dao = visitor()
    val previous = dao.owner()
    if (previous == owner) return@withTransaction
    if (previous == GUEST && owner != null) {
        dao.clearSeats()
        dao.clearBookings()
        dao.plans().first().forEach { dao.enqueue(Collection.PLAN, it.itemId, false) }
        dao.favorites().first().forEach { dao.enqueue(Collection.FAVORITE, it, false) }
    } else dao.clearVisitor()
    if (owner != null) dao.setAccount(LocalAccount(owner = owner))
}

/** Local edits made while the snapshot was in flight take precedence until acknowledged. */
internal suspend fun NexusDatabase.applySnapshot(owner: String, snapshot: Snapshot): List<Seat>? = withTransaction {
    val dao = visitor()
    if (dao.owner() != owner) return@withTransaction null
    val pending = dao.pending().groupBy { it.collection }
    val plans = pending[Collection.PLAN].orEmpty().mapTo(hashSetOf()) { it.itemId }
    val favorites = pending[Collection.FAVORITE].orEmpty().mapTo(hashSetOf()) { it.itemId }
    dao.plans().first().filterNot { it.itemId in plans }.forEach { dao.removePlan(it.itemId) }
    snapshot.plans.filterNot { it.itemId in plans }.forEach { dao.save(it) }
    dao.favorites().first().filterNot(favorites::contains).forEach { dao.removeFavorite(it) }
    snapshot.favorites.filterNot(favorites::contains).forEach { dao.save(Favorite(it)) }
    val old = dao.seats().first()
    dao.clearSeats()
    snapshot.seats.forEach { dao.save(it) }
    dao.clearBookings()
    snapshot.bookings.forEach { dao.save(it) }
    dao.setAccount(LocalAccount(owner = owner, hydrated = true))
    old
}
