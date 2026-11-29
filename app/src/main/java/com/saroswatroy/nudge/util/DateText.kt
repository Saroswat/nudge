package com.saroswatroy.nudge.util

import android.content.Context
import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateText {
    private fun zone(): ZoneId = ZoneId.systemDefault()

    fun time(context: Context, millis: Long): String {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
            .format(Instant.ofEpochMilli(millis).atZone(zone()))
    }

    /** "Today · 6:00 PM", "Tomorrow · 09:00", "Fri · 9:00 AM", "3 Dec · 9:00 AM" */
    fun due(context: Context, millis: Long, now: Long = System.currentTimeMillis()): String =
        "${day(millis, now)} · ${time(context, millis)}"

    fun day(millis: Long, now: Long = System.currentTimeMillis()): String {
        val z = zone()
        val d = Instant.ofEpochMilli(millis).atZone(z).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(z).toLocalDate()
        val diff = ChronoUnit.DAYS.between(today, d)
        val locale = Locale.getDefault()
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Tomorrow"
            diff == -1L -> "Yesterday"
            diff in 2..6 -> DateTimeFormatter.ofPattern("EEEE", locale).format(d)
            d.year == today.year -> DateTimeFormatter.ofPattern("EEE d MMM", locale).format(d)
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(d)
        }
    }

    fun headerDate(now: Long): String =
        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())
            .format(Instant.ofEpochMilli(now).atZone(zone()))
            .uppercase(Locale.getDefault())

    fun greeting(now: Long): String = when (Instant.ofEpochMilli(now).atZone(zone()).hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still up?"
    }
}

data class QuickTime(val label: String, val at: Long)

fun quickTimes(now: ZonedDateTime = ZonedDateTime.now()): List<QuickTime> {
    val out = mutableListOf<QuickTime>()
    val clean = now.withSecond(0).withNano(0)
    if (now.hour < 21) out += QuickTime("Later today", clean.plusHours(3).withMinute(0).millis())
    if (now.hour < 17) out += QuickTime("This evening", clean.withHour(18).withMinute(0).millis())
    out += QuickTime("Tomorrow", clean.plusDays(1).withHour(9).withMinute(0).millis())
    if (!now.dayOfWeek.isWeekend()) {
        val sat = nextDay(now.toLocalDate(), DayOfWeek.SATURDAY, includeToday = false)
        out += QuickTime("This weekend", sat.atTime(10, 0).atZone(now.zone).millis())
    }
    val mon = nextDay(now.toLocalDate(), DayOfWeek.MONDAY, includeToday = false)
    if (mon != now.toLocalDate().plusDays(1)) {
        out += QuickTime("Next week", mon.atTime(9, 0).atZone(now.zone).millis())
    }
    return out
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
