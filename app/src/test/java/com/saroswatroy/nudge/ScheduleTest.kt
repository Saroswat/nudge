package com.saroswatroy.nudge

import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.Step
import com.saroswatroy.nudge.util.NaturalParser
import com.saroswatroy.nudge.util.Recurrence
import com.saroswatroy.nudge.util.Rule
import com.saroswatroy.nudge.util.advanceOccurrence
import com.saroswatroy.nudge.util.millis
import com.saroswatroy.nudge.util.snoozedUntil
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    private val zone = ZoneId.of("Europe/London")
    private val now = LocalDateTime.parse("2026-12-14T15:30").atZone(zone)
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).millis()

    @Test fun everyMinuteOfTheDay() {
        for (minute in 0 until 1440) {
            val time = java.time.LocalTime.ofSecondOfDay(minute * 60L).toString()
            val expected = at("2026-12-15T$time")
            for (prefix in listOf("at ", "")) {
                val result = NaturalParser.parse("Train tomorrow $prefix$time", now)
                assertEquals(expected, result.dueAt)
                assertEquals("Train", result.title)
            }
        }
    }

    @Test fun namedDatesAndTimeQualifiers() {
        for ((text, expected) in listOf(
            "Call mum tomorrow at 7 in the morning" to "2026-12-15T07:00",
            "Coffee in 2 days at 9am" to "2026-12-16T09:00",
            "Rent on 25 December at 9am" to "2026-12-25T09:00",
            "Return 3rd Jan at noon" to "2027-01-03T12:00",
            "Train on 29 February 2028 at 06:30" to "2028-02-29T06:30"
        )) assertEquals(at(expected), NaturalParser.parse(text, now).dueAt)
        for (text in listOf("Train tomorrow at 25:00", "Trip on 31 April", "Gym at 6:78am")) {
            val result = NaturalParser.parse(text, now)
            assertTrue(!result.found && result.warning != null)
        }
    }

    @Test fun multipleWeekdays() {
        val r = NaturalParser.parse("Call mum every 2 weeks on Monday and Thursday at 9am", now)
        assertEquals("Call mum", r.title)
        assertEquals(Rule(Repeat.WEEKLY, 2, 9), r.rule)
        assertEquals(at("2026-12-17T09:00"), r.dueAt)
        assertEquals(at("2026-12-28T09:00"),
            Recurrence.nextWithSteps(r.dueAt!!, r.rule!!, r.dueAt!!, zone = zone).first)
        val alternate = NaturalParser.parse("Stand-up every other weekday at 9am", now)
        assertEquals(at("2026-12-17T09:00"),
            Recurrence.nextWithSteps(alternate.dueAt!!, alternate.rule!!, alternate.dueAt!!, zone = zone).first)
    }

    @Test fun recoverOriginalTime() {
        fun series(repeat: Repeat, vararg dates: String) {
            var item = Item(title = "Task", repeat = repeat, dueAt = at(dates.first()))
            for (date in dates.drop(1)) {
                item = item.advanceOccurrence(requireNotNull(item.dueAt), true, zone)
                assertEquals(at(date), item.dueAt)
            }
        }
        series(Repeat.MONTHLY, "2027-01-31T09:00", "2027-02-28T09:00", "2027-03-31T09:00")
        series(Repeat.DAILY, "2027-03-27T01:30", "2027-03-28T02:30", "2027-03-29T01:30")
        series(Repeat.YEARLY, "2024-02-29T08:00", "2025-02-28T08:00", "2026-02-28T08:00",
            "2027-02-28T08:00", "2028-02-29T08:00")
    }

    @Test fun repeatedSnoozeAndSkip() {
        val item = Item(title = "Train", dueAt = at("2026-12-14T09:00"), repeat = Repeat.DAILY,
            streak = 4, checklist = listOf(Step("Ticket", true)))
        val delayed = item.snoozedUntil(at("2026-12-14T09:10")).snoozedUntil(at("2026-12-14T10:00"))
        val next = delayed.advanceOccurrence(now.millis(), true, zone)
        assertEquals(at("2026-12-15T09:00"), next.dueAt)
        assertEquals(5, next.streak)
        assertEquals(null, next.occurrenceAt)
        assertEquals(false, next.checklist.single().done)
        val skipped = delayed.advanceOccurrence(now.millis(), false, zone)
        assertEquals(next.dueAt, skipped.dueAt)
        assertEquals(0, skipped.streak)
    }
}
