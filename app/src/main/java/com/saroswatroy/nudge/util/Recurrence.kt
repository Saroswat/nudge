package com.saroswatroy.nudge.util

import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** A repeat rule: kind, every-N interval, and (for weekly) a set of weekdays. */
data class Rule(val repeat: Repeat, val interval: Int = 1, val days: Int = 0) {
    val repeats: Boolean get() = repeat != Repeat.NONE
}

val Item.rule: Rule get() = Rule(repeat, repeatInterval.coerceAtLeast(1), repeatDays)

/** Advance one series without moving its usual time to the last snooze. */
fun Item.advanceOccurrence(now: Long, completed: Boolean, zone: ZoneId = ZoneId.systemDefault()): Item {
    val scheduled = requireNotNull(occurrenceAt ?: dueAt)
    require(rule.repeats)
    val anchor = anchorAt ?: scheduled
    val (next, steps) = Recurrence.nextWithSteps(scheduled, rule, now, anchor, zone)
    return copy(
        dueAt = next, anchorAt = anchor, occurrenceAt = null,
        streak = when {
            !completed -> 0
            steps > 1 -> 1
            else -> streak + 1
        },
        checklist = checklist.map { it.copy(done = false) }
    )
}

fun Item.snoozedUntil(at: Long): Item = copy(
    dueAt = at,
    occurrenceAt = if (rule.repeats) occurrenceAt ?: dueAt else null,
    done = false,
    completedAt = null
)

object Recurrence {
    /** The first occurrence after [after], stepping from [from]. */
    fun next(from: Long, repeat: Repeat, after: Long): Long = next(from, Rule(repeat), after)

    fun next(from: Long, rule: Rule, after: Long): Long = nextWithSteps(from, rule, after).first

    /** The next occurrence after [after], and how many occurrences were stepped over to reach it. */
    fun nextWithSteps(
        from: Long, rule: Rule, after: Long, anchor: Long = from,
        zone: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Int> {
        if (!rule.repeats) return from to 0
        val original = Instant.ofEpochMilli(anchor).atZone(zone)
        var t = Instant.ofEpochMilli(from).atZone(zone)
        var steps = 0
        do {
            var date = step(t, rule).toLocalDate()
            if (rule.repeat == Repeat.MONTHLY || rule.repeat == Repeat.YEARLY) {
                date = date.withDayOfMonth(minOf(original.dayOfMonth, date.lengthOfMonth()))
            }
            // A short month or a skipped clock hour affects only this occurrence.
            t = date.atTime(original.toLocalTime()).atZone(zone)
            steps++
        } while (t.millis() <= after)
        return t.millis() to steps
    }

    private fun step(t: ZonedDateTime, rule: Rule): ZonedDateTime {
        val n = rule.interval.coerceAtLeast(1).toLong()
        return when (rule.repeat) {
            Repeat.DAILY -> t.plusDays(n)
            Repeat.WEEKDAYS -> {
                var x = t
                repeat(n.toInt()) {
                    do { x = x.plusDays(1) } while (x.dayOfWeek.isWeekend())
                }
                x
            }
            Repeat.WEEKLY -> if (rule.days == 0) t.plusWeeks(n) else {
                var x = t
                var guard = 0
                do {
                    x = x.plusDays(1)
                    // Crossing into a new week: skip the weeks in between for "every 2 weeks".
                    if (x.dayOfWeek == DayOfWeek.MONDAY && n > 1) x = x.plusWeeks(n - 1)
                    guard++
                } while (!rule.days.has(x.dayOfWeek) && guard < 400)
                x
            }
            Repeat.MONTHLY -> t.plusMonths(n)
            Repeat.MONTHLY_LAST -> t.plusMonths(n).with(TemporalAdjusters.lastDayOfMonth())
            Repeat.YEARLY -> t.plusYears(n)
            Repeat.NONE -> t
        }
    }

    /** "Every 2 weeks on Mon, Fri", "Weekdays", "Last day of month"... */
    fun describe(rule: Rule): String {
        val n = rule.interval.coerceAtLeast(1)
        return when (rule.repeat) {
            Repeat.NONE -> "Once"
            Repeat.WEEKDAYS -> if (n == 1) "Weekdays" else "Every $n weekdays"
            Repeat.DAILY -> if (n == 1) "Daily" else "Every $n days"
            Repeat.WEEKLY -> {
                val base = if (n == 1) "Weekly" else "Every $n weeks"
                if (rule.days == 0) base else "$base on ${dayNames(rule.days)}"
            }
            Repeat.MONTHLY -> if (n == 1) "Monthly" else "Every $n months"
            Repeat.MONTHLY_LAST -> if (n == 1) "Last day of month" else "Last day, every $n months"
            Repeat.YEARLY -> if (n == 1) "Yearly" else "Every $n years"
        }
    }

    private fun dayNames(mask: Int): String =
        DayOfWeek.values().filter { mask.has(it) }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

fun Int.has(day: DayOfWeek): Boolean = this and (1 shl (day.value - 1)) != 0
fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

fun DayOfWeek.isWeekend() = this == DayOfWeek.SATURDAY || this == DayOfWeek.SUNDAY

fun nextDay(from: LocalDate, day: DayOfWeek, includeToday: Boolean): LocalDate {
    var d = if (includeToday) from else from.plusDays(1)
    while (d.dayOfWeek != day) d = d.plusDays(1)
    return d
}

fun ZonedDateTime.millis(): Long = toInstant().toEpochMilli()
