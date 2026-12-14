package com.saroswatroy.nudge

import com.saroswatroy.nudge.data.Backup
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.Step
import com.saroswatroy.nudge.data.TaskList
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val lists = listOf(TaskList(1, "Personal", 10, "⭐"))
    private val item = Item(id = 2, title = "Train", listId = 1, repeat = Repeat.DAILY,
        dueAt = 3000L, anchorAt = 1000L, occurrenceAt = 2000L, checklist = listOf(Step("Ticket", true)))

    @Test fun roundTripAndLegacy() {
        val text = Backup.toJson(lists, listOf(item))
        assertEquals(lists to listOf(item), Backup.fromJson(text))
        val legacy = JSONObject(text).put("version", 1)
        val saved = legacy.getJSONArray("items").getJSONObject(0)
        saved.remove("anchorAt")
        saved.remove("occurrenceAt")
        assertEquals(item.copy(anchorAt = null, occurrenceAt = null), Backup.fromJson(legacy.toString()).second.single())
    }

    @Test fun rejectInvalidData() {
        val valid = Backup.toJson(lists, listOf(item))
        for (text in listOf(
            JSONObject(valid).put("version", 99).toString(),
            Backup.toJson(lists, listOf(item, item)),
            Backup.toJson(emptyList(), listOf(item)),
            Backup.toJson(lists, listOf(item.copy(repeatInterval = 0)))
        )) assertTrue(runCatching { Backup.fromJson(text) }.isFailure)
    }
}
