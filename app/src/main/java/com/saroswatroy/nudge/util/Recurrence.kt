package com.saroswatroy.nudge.util

import com.saroswatroy.nudge.data.Repeat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

object Recurrence {
    /** The first occurrence after [after], stepping from [from] by [repeat]. */
    fun next(from: Long, repeat: Repeat, after: Long): Long {
        if (repeat == Repeat.NONE) return from
        var t = ZonedDateTime.ofInstant(Instant.ofEpochMilli(from), ZoneId.systemDefault())
        var guard = 0
        do {
            t = step(t, repeat)
            guard++
        } while (t.toInstant().toEpochMilli() <= after && guard < 5000)
        return t.toInstant().toEpochMilli()
    }

    private fun step(t: ZonedDateTime, repeat: Repeat): ZonedDateTime = when (repeat) {
        Repeat.DAILY -> t.plusDays(1)
        Repeat.WEEKDAYS -> {
            var n = t.plusDays(1)
            while (n.dayOfWeek.isWeekend()) n = n.plusDays(1)
            n
        }
        Repeat.WEEKLY -> t.plusWeeks(1)
        Repeat.MONTHLY -> t.plusMonths(1)
        Repeat.YEARLY -> t.plusYears(1)
        Repeat.NONE -> t
    }
}

fun DayOfWeek.isWeekend() = this == DayOfWeek.SATURDAY || this == DayOfWeek.SUNDAY

fun nextDay(from: LocalDate, day: DayOfWeek, includeToday: Boolean): LocalDate {
    var d = if (includeToday) from else from.plusDays(1)
    while (d.dayOfWeek != day) d = d.plusDays(1)
    return d
}

fun ZonedDateTime.millis(): Long = toInstant().toEpochMilli()
