package com.nexus.expo.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    @Test fun openingARealV1DatabasePreservesTheAccountAndItsUnsentEdits() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val schema = Json.parseToJsonElement(File("schemas/com.nexus.expo.data.NexusDatabase/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        context.openOrCreateDatabase("nexus-visitor.db", Context.MODE_PRIVATE, null).use { v1 ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val sql = entity.getValue("createSql").jsonPrimitive.content
                v1.execSQL(sql.replace("\${TABLE_NAME}", entity.getValue("tableName").jsonPrimitive.content))
            }
            schema.getValue("setupQueries").jsonArray.forEach { v1.execSQL(it.jsonPrimitive.content) }
            v1.execSQL("INSERT INTO LocalAccount VALUES (0,'alice',1)")
            v1.execSQL("INSERT INTO SavedPlan VALUES ('P','room',4,'note',7)")
            v1.execSQL("INSERT INTO Pending VALUES ('PLAN','P',0,0,'rev')")
            v1.execSQL("INSERT INTO Favorite VALUES ('F')")
            v1.execSQL("INSERT INTO Seat VALUES ('S','registered',1)")
            v1.execSQL("INSERT INTO Booking VALUES ('B','R',2,100,120,'meet',9)")
            v1.version = 1
        }
        val db = DataModule.database(context)
        try {
            val dao = db.visitor()
            val migrated = dao.account()!!
            assertEquals(LocalAccount(owner = "alice", hydrated = true, generation = ""), migrated)
            assertEquals(SavedPlan("P", "room", 4, "note", 7), dao.plan("P"))
            assertEquals(Pending(Collection.PLAN, "P", false, false, "rev"), dao.pending().single())
            assertEquals(listOf("F"), dao.favorites().first())
            assertEquals(Seat("S", "registered", 1), dao.seat("S"))
            assertEquals(Booking("B", "R", 2, 100, 120, "meet", 9), dao.bookings().first().single())
            var deliveries = 0
            db.postReminder("alice", "S", null, -1) { deliveries++ }
            assertEquals(1, deliveries)
            db.switchVisitor(null)
            db.switchVisitor("alice")
            assertFalse(dao.isCurrent(migrated))
            dao.save(Seat("S", "registered", 1))
            db.postReminder("alice", "S", null, -1) { deliveries++ }
            assertEquals(1, deliveries)
        } finally { db.close() }
    }
}
