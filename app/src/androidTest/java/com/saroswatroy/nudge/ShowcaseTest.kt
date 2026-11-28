package com.saroswatroy.nudge

import android.graphics.Bitmap
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.saroswatroy.nudge.alarm.Notifications
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.ListColors
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.TaskList
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Fills Nudge with realistic data and captures full-resolution store screenshots. */
@RunWith(AndroidJUnit4::class)
class ShowcaseTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1200)
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(instrumentation.targetContext.filesDir, "showcase").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun seed(): Item {
        val repo = instrumentation.targetContext.app.repo
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val today = LocalDate.now(zone)
        fun at(date: LocalDate, h: Int, m: Int = 0) = date.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        fun laterToday(hours: Long, minutes: Long = 0): Long {
            val t = now.plusHours(hours).plusMinutes(minutes).withSecond(0).withNano(0)
            val capped = if (t.toLocalDate() != today) today.atTime(LocalTime.of(23, 30)).atZone(zone) else t
            return capped.toInstant().toEpochMilli()
        }
        val nowMs = System.currentTimeMillis()

        return runBlocking {
            val personal = 1L
            val work = 2L
            val groceries = 3L
            val fitness = repo.saveList(TaskList(name = "Fitness", color = ListColors[4], emoji = "💪", position = 3))
            val travel = repo.saveList(TaskList(name = "Travel", color = ListColors[2], emoji = "✈️", position = 4))

            repo.save(Item(title = "Reply to the landlord about the boiler", listId = personal, dueAt = nowMs - 95 * 60_000L))
            val expense = Item(
                title = "Submit expense report", notes = "Receipts are in the shared drive",
                listId = work, dueAt = laterToday(1, 15), priority = 1
            )
            val expenseId = repo.save(expense)
            repo.save(Item(title = "Call mum", listId = personal, dueAt = laterToday(2, 30)))
            repo.save(Item(title = "Leg day", notes = "Squats, lunges, 20 min bike", listId = fitness, dueAt = laterToday(4)))
            repo.save(Item(title = "Morning run", listId = fitness, done = true, completedAt = nowMs - 6 * 3_600_000L))
            repo.save(Item(title = "Pay council tax", listId = personal, done = true, completedAt = nowMs - 3 * 3_600_000L))

            repo.save(Item(title = "Stand-up", listId = work, dueAt = at(nextWeekday(today.plusDays(1)), 9, 30), repeat = Repeat.WEEKDAYS))
            repo.save(Item(title = "Dentist check-up", notes = "Bring the new insurance card", listId = personal, dueAt = at(today.plusDays(1), 11, 0)))
            repo.save(Item(title = "Book flights to Lisbon", listId = travel, dueAt = at(today.plusDays(3), 19, 0), priority = 1))
            repo.save(Item(title = "Q1 planning deck", listId = work, dueAt = at(today.plusDays(5), 10, 0)))
            repo.save(Item(title = "Water the plants", listId = personal, dueAt = at(today.plusDays(2), 8, 0), repeat = Repeat.WEEKLY))

            repo.save(Item(title = "Oat milk", listId = groceries))
            repo.save(Item(title = "Coffee beans", listId = groceries))
            repo.save(Item(title = "Sourdough", listId = groceries))
            repo.save(Item(title = "Renew passport", listId = travel))

            expense.copy(id = expenseId)
        }
    }

    private fun nextWeekday(d: LocalDate): LocalDate {
        var x = d
        while (x.dayOfWeek.value >= 6) x = x.plusDays(1)
        return x
    }

    @Test
    fun capture() {
        val expense = seed()
        rule.waitForIdle()
        Thread.sleep(1500)
        shot("01_today")

        rule.onNodeWithText("New nudge", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Pick up Ella from football Friday at 5pm")
        shot("02_natural_language")
        device.pressBack()
        rule.waitForIdle()
        device.pressBack()
        rule.waitForIdle()

        rule.onNodeWithText("Submit expense report", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        shot("03_edit")
        rule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Lists", useUnmergedTree = true).performClick()
        shot("04_lists")

        rule.onNodeWithText("Work", useUnmergedTree = true).performClick()
        shot("05_list_detail")
        device.pressBack()
        rule.waitForIdle()

        rule.onNodeWithText("Settings", useUnmergedTree = true).performClick()
        shot("06_settings")

        rule.onNodeWithText("Today", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        Notifications.show(instrumentation.targetContext, expense, "💼  Work")
        device.openNotification()
        Thread.sleep(2500)
        shot("07_notification")
        device.pressBack()
    }
}
