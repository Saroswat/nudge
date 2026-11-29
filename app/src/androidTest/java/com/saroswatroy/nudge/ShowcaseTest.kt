package com.saroswatroy.nudge

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.saroswatroy.nudge.alarm.EXTRA_ID
import com.saroswatroy.nudge.data.Step
import com.saroswatroy.nudge.ui.SnoozeActivity
import com.saroswatroy.nudge.util.dayBit
import com.saroswatroy.nudge.util.has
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
            repo.save(Item(title = "Leg day", notes = "Squats, lunges, 20 min bike", listId = fitness, dueAt = laterToday(4), priority = 0))
            repo.save(Item(title = "Morning run", listId = fitness, done = true, completedAt = nowMs - 6 * 3_600_000L))
            repo.save(Item(title = "Pay council tax", listId = personal, done = true, completedAt = nowMs - 3 * 3_600_000L))

            repo.save(Item(title = "Stand-up", listId = work, dueAt = at(nextWeekday(today.plusDays(1)), 9, 30), repeat = Repeat.WEEKDAYS, streak = 12))
            val gymDays = dayBit(java.time.DayOfWeek.MONDAY) or dayBit(java.time.DayOfWeek.WEDNESDAY) or dayBit(java.time.DayOfWeek.FRIDAY)
            var gymDay = today.plusDays(1)
            while (!gymDays.has(gymDay.dayOfWeek)) gymDay = gymDay.plusDays(1)
            repo.save(Item(title = "Gym", listId = fitness, dueAt = at(gymDay, 7, 0), repeat = Repeat.WEEKLY, repeatDays = gymDays, streak = 9))
            repo.save(
                Item(
                    title = "Pack for Lisbon", listId = travel, dueAt = at(today.plusDays(3), 20, 0),
                    checklist = listOf(Step("Passport", true), Step("Chargers", true), Step("Boarding passes"), Step("Sunscreen")),
                )
            )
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
        rule.onNode(hasSetTextAction()).performTextInput("Gym every mon, wed and fri at 7am")
        shot("02_natural_language")
        device.pressBack()
        rule.waitForIdle()
        device.pressBack()
        rule.waitForIdle()

        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Pack for Lisbon"))
        rule.onNodeWithText("Pack for Lisbon", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        shot("03_checklist")
        rule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNode(hasScrollToNodeAction()).performScrollToIndex(0)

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
        rule.onNode(hasContentDescription("Search")).performClick()
        rule.waitForIdle()
        Thread.sleep(800)
        rule.onNode(hasSetTextAction()).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("lis")
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Pack for Lisbon"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("09_search")
        device.pressBack()
        rule.waitForIdle()
        device.pressBack()
        rule.waitForIdle()

        Notifications.show(instrumentation.targetContext, expense, "💼  Work")
        device.openNotification()
        Thread.sleep(2500)
        shot("07_notification")
        device.pressBack()
        Thread.sleep(800)

        instrumentation.targetContext.startActivity(
            Intent(instrumentation.targetContext, SnoozeActivity::class.java)
                .putExtra(EXTRA_ID, expense.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        Thread.sleep(2500)
        shot("08_snooze")
        device.pressBack()
    }
}
