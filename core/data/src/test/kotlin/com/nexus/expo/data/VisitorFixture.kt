package com.nexus.expo.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

internal class VisitorFixture : AutoCloseable {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = Room.inMemoryDatabaseBuilder(context, NexusDatabase::class.java).build()
    val dao = db.visitor()
    private val file = File(context.filesDir, "${UUID.randomUUID()}.preferences_pb")
    val prefs = PreferenceDataStoreFactory.create(scope = scope) { file }
    val settings = VisitorSettings(prefs, scope)
    val venue = AssetVenueRepository { File("../../app/src/main/assets/venue/nexus_expo_2026.json").inputStream() }
    val reminders = SessionReminderScheduler(context, venue, settings, db)

    override fun close() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        db.close()
    }
}
