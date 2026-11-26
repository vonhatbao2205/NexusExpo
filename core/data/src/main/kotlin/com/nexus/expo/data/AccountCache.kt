package com.nexus.expo.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

internal suspend fun VisitorDao.requireAccount(owner: String): LocalAccount =
    account()?.takeIf { it.owner == owner } ?: throw VisitorSessionChanged()

internal suspend fun VisitorDao.isCurrent(account: LocalAccount): Boolean {
    val current = account()
    return current?.owner == account.owner && current.generation == account.generation
}

internal suspend fun VisitorDao.requireCurrent(account: LocalAccount) {
    if (!isCurrent(account)) throw VisitorSessionChanged()
}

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

/** Called within the same transaction as the account check. */
internal suspend fun VisitorDao.replaceBookings(incoming: List<Booking>) {
    val cached = bookings().first().associateBy { it.id }
    val ids = incoming.mapTo(hashSetOf()) { it.id }
    for (id in cached.keys - ids) removeBooking(id)
    for (row in incoming) if (cached[row.id] != row) save(row)
}

/** Local edits made while the snapshot was in flight take precedence until acknowledged. */
internal suspend fun NexusDatabase.applySnapshot(account: LocalAccount, snapshot: Snapshot): List<Seat>? = withTransaction {
    val dao = visitor()
    if (!dao.isCurrent(account)) return@withTransaction null
    val pending = dao.pending().groupBy { it.collection }
    val plans = pending[Collection.PLAN].orEmpty().mapTo(hashSetOf()) { it.itemId }
    val favorites = pending[Collection.FAVORITE].orEmpty().mapTo(hashSetOf()) { it.itemId }
    val cachedPlans = dao.plans().first().associateBy { it.itemId }
    val incomingPlans = snapshot.plans.mapTo(hashSetOf()) { it.itemId }
    for (id in cachedPlans.keys - incomingPlans - plans) dao.removePlan(id)
    for (row in snapshot.plans) if (row.itemId !in plans && cachedPlans[row.itemId] != row) dao.save(row)
    val cachedFavorites = dao.favorites().first().toSet()
    val incomingFavorites = snapshot.favorites.toSet()
    for (id in cachedFavorites - incomingFavorites - favorites) dao.removeFavorite(id)
    for (id in incomingFavorites - cachedFavorites - favorites) dao.save(Favorite(id))
    val old = dao.seats().first().associateBy { it.sessionId }
    val incoming = snapshot.seats.mapTo(hashSetOf()) { it.sessionId }
    for (id in old.keys - incoming) dao.removeSeat(id)
    for (row in snapshot.seats) {
        val previous = old[row.sessionId]
        val merged = row.copy(reminded = previous?.created == row.created && previous.reminded)
        if (merged != previous) dao.save(merged)
    }
    dao.replaceBookings(snapshot.bookings)
    if (dao.hydrated() != true) dao.setAccount(account.copy(hydrated = true))
    old.values.toList()
}
