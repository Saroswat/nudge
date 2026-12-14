package com.saroswatroy.nudge

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.saroswatroy.nudge.data.MIGRATION_2_3
import com.saroswatroy.nudge.data.NudgeDb
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.Step
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpgradeTest {
    @Test fun upgradeV2KeepsTheExistingReminder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "upgrade-test.db"
        context.deleteDatabase(name)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                old.execSQL("""CREATE TABLE lists (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL,
                    color INTEGER NOT NULL, emoji TEXT NOT NULL, position INTEGER NOT NULL)""")
                old.execSQL("""CREATE TABLE items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL,
                    notes TEXT NOT NULL, listId INTEGER, dueAt INTEGER, repeat TEXT NOT NULL,
                    priority INTEGER NOT NULL, done INTEGER NOT NULL, completedAt INTEGER,
                    createdAt INTEGER NOT NULL, repeatInterval INTEGER NOT NULL DEFAULT 1,
                    repeatDays INTEGER NOT NULL DEFAULT 0, checklist TEXT NOT NULL DEFAULT '',
                    streak INTEGER NOT NULL DEFAULT 0)""")
                old.execSQL("CREATE INDEX index_items_listId ON items(listId)")
                old.execSQL("CREATE INDEX index_items_dueAt ON items(dueAt)")
                old.execSQL("INSERT INTO lists VALUES (1, 'Work', 10, 'W', 0)")
                old.execSQL("""INSERT INTO items VALUES
                    (9,'Train','Platform 2',1,1800000000000,'DAILY',1,0,NULL,1700000000000,
                    1,0,'[{"t":"Ticket","d":true}]',7)""")
                old.version = 2
            }
            val db = Room.databaseBuilder(context, NudgeDb::class.java, name)
                .addMigrations(MIGRATION_2_3).build()
            try {
                runBlocking {
                    val item = requireNotNull(db.dao().item(9))
                    assertEquals("Train", item.title)
                    assertEquals(1800000000000L, item.dueAt)
                    assertEquals(Repeat.DAILY, item.repeat)
                    assertEquals(7, item.streak)
                    assertEquals(listOf(Step("Ticket", true)), item.checklist)
                    assertEquals("Work", db.dao().list(1)?.name)
                    assertNull(item.anchorAt)
                    assertNull(item.occurrenceAt)
                    db.dao().update(item.copy(anchorAt = item.dueAt, occurrenceAt = item.dueAt))
                    assertEquals(item.dueAt, db.dao().item(9)?.anchorAt)
                }
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
