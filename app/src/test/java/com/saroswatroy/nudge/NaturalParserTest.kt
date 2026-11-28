package com.saroswatroy.nudge

import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.util.NaturalParser
import com.saroswatroy.nudge.util.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

class NaturalParserTest {
    private val zone = ZoneId.of("Europe/London")

    // Saturday 28 November 2026, 15:30
    private val now = ZonedDateTime.of(2026, 11, 28, 15, 30, 0, 0, zone)

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun tomorrowAtTime() {
        val r = NaturalParser.parse("Call mum tomorrow at 6pm", now)
        assertEquals("Call mum", r.title)
        assertEquals(at(2026, 11, 29, 18), r.dueAt)
        assertNull(r.repeat)
    }

    @Test fun everyWeekday() {
        val r = NaturalParser.parse("Stand-up every weekday at 9:30", now)
        assertEquals("Stand-up", r.title)
        assertEquals(Repeat.WEEKDAYS, r.repeat)
        assertEquals(at(2026, 11, 30, 9, 30), r.dueAt) // Monday
    }

    @Test fun relativeHours() {
        val r = NaturalParser.parse("Pay rent in 2 hours", now)
        assertEquals("Pay rent", r.title)
        assertEquals(now.plusHours(2).toInstant().toEpochMilli(), r.dueAt)
    }

    @Test fun plainTextHasNoDate() {
        val r = NaturalParser.parse("Buy milk", now)
        assertEquals("Buy milk", r.title)
        assertNull(r.dueAt)
    }

    @Test fun weekdayName() {
        val r = NaturalParser.parse("Dentist on friday at 10am", now)
        assertEquals("Dentist", r.title)
        assertEquals(at(2026, 12, 4, 10), r.dueAt)
    }

    @Test fun tonight() {
        val r = NaturalParser.parse("Gym tonight", now)
        assertEquals("Gym", r.title)
        assertEquals(at(2026, 11, 28, 20), r.dueAt)
    }

    @Test fun everyDayDefaultsToNextMorning() {
        val r = NaturalParser.parse("Water plants every day", now)
        assertEquals("Water plants", r.title)
        assertEquals(Repeat.DAILY, r.repeat)
        assertEquals(at(2026, 11, 29, 9), r.dueAt)
    }

    @Test fun pastTimeTodayRollsToTomorrow() {
        val r = NaturalParser.parse("Meeting at 14:30", now)
        assertEquals("Meeting", r.title)
        assertEquals(at(2026, 11, 29, 14, 30), r.dueAt)
    }

    @Test fun monthlyRecurrenceClampsToMonthEnd() {
        val previous = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        try {
            val jan31 = LocalDateTime.of(2026, 1, 31, 9, 0).atZone(zone).toInstant().toEpochMilli()
            val next = Recurrence.next(jan31, Repeat.MONTHLY, jan31)
            assertEquals(LocalDateTime.of(2026, 2, 28, 9, 0), Instant.ofEpochMilli(next).atZone(zone).toLocalDateTime())
        } finally {
            TimeZone.setDefault(previous)
        }
    }
}
