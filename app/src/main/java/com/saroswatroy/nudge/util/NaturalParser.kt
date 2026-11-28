package com.saroswatroy.nudge.util

import com.saroswatroy.nudge.data.Repeat
import java.time.DayOfWeek
import java.time.ZonedDateTime

/**
 * Pulls a date, time and repeat rule out of plain English, e.g.
 * "Call mum tomorrow at 6pm", "Stand-up every weekday at 9:30", "Pay rent in 2 hours".
 */
object NaturalParser {

    data class Result(val title: String, val dueAt: Long?, val repeat: Repeat?) {
        val found: Boolean get() = dueAt != null
    }

    private val opts = setOf(RegexOption.IGNORE_CASE)

    private val dayNames: Map<String, DayOfWeek> = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY,
        "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
    )
    private const val FULL_DAY = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
    private const val ANY_DAY = "$FULL_DAY|mon|tues|tue|wed|thurs|thur|thu|fri|sat|sun"

    private val reEvery = Regex(
        "\\bevery\\s+(day|weekday|week|month|year|morning|evening|night|$FULL_DAY)\\b|\\b(daily|weekly|monthly|yearly|annually)\\b",
        opts
    )
    private val reIn = Regex(
        "\\bin\\s+(an?|\\d{1,4})\\s*(minutes?|mins?|hours?|hrs?|h|days?|weeks?)\\b",
        opts
    )
    private val reRelDay = Regex("\\b(today|tonight|tomorrow|tmrw|tmr)\\b", opts)
    private val reWeekday = Regex("\\b(?:(on|next|this)\\s+($ANY_DAY)|($FULL_DAY))\\b", opts)
    private val reTime = Regex(
        "\\b(?:at\\s+)?(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm)\\b" +
            "|\\bat\\s+(\\d{1,2})(?:[:.](\\d{2}))?\\b" +
            "|\\b(\\d{1,2}):(\\d{2})\\b" +
            "|\\b(?:at\\s+)?(noon|midday|midnight)\\b",
        opts
    )
    private val rePartOfDay = Regex("\\b(?:in\\s+the\\s+|this\\s+)?(morning|afternoon|evening)\\b", opts)
    private val reDangling = Regex("(^|\\s)(at|on|by|for|every|this|next|in)\\s*$", opts)
    private val reLeading = Regex("^\\s*(at|on|by)\\s+", opts)

    fun parse(text: String, now: ZonedDateTime = ZonedDateTime.now()): Result {
        if (text.isBlank()) return Result(text, null, null)
        val work = StringBuilder(text)
        fun consume(m: MatchResult) {
            for (i in m.range) work.setCharAt(i, ' ')
        }

        val today = now.toLocalDate()
        var rule: Repeat? = null
        var date: java.time.LocalDate? = null
        var hour: Int? = null
        var minute = 0
        var defaultHour: Int? = null
        var absolute: ZonedDateTime? = null

        reEvery.find(work)?.let { m ->
            val word = m.groupValues[1].ifEmpty { m.groupValues[2] }.lowercase()
            rule = when (word) {
                "day", "daily" -> Repeat.DAILY
                "morning" -> { defaultHour = 9; Repeat.DAILY }
                "evening", "night" -> { defaultHour = 19; Repeat.DAILY }
                "weekday" -> Repeat.WEEKDAYS
                "week", "weekly" -> Repeat.WEEKLY
                "month", "monthly" -> Repeat.MONTHLY
                "year", "yearly", "annually" -> Repeat.YEARLY
                else -> {
                    dayNames[word]?.let { date = nextDay(today, it, includeToday = true) }
                    Repeat.WEEKLY
                }
            }
            consume(m)
        }

        reIn.find(work)?.let { m ->
            val n = m.groupValues[1].lowercase().let { if (it == "a" || it == "an") 1L else it.toLongOrNull() }
            if (n != null) {
                val unit = m.groupValues[2].lowercase()
                absolute = when {
                    unit.startsWith("m") -> now.plusMinutes(n)
                    unit.startsWith("h") -> now.plusHours(n)
                    unit.startsWith("d") -> now.plusDays(n)
                    else -> now.plusWeeks(n)
                }
                consume(m)
            }
        }

        reRelDay.find(work)?.let { m ->
            when (m.value.lowercase()) {
                "today" -> date = today
                "tonight" -> { date = today; defaultHour = 20 }
                else -> date = today.plusDays(1)
            }
            consume(m)
        }

        if (date == null) {
            reWeekday.find(work)?.let { m ->
                val prefix = m.groupValues[1].lowercase()
                val name = m.groupValues[2].ifEmpty { m.groupValues[3] }.lowercase()
                dayNames[name]?.let { dow ->
                    date = nextDay(today, dow, includeToday = prefix != "next")
                    consume(m)
                }
            }
        }

        reTime.find(work)?.let { m ->
            val g = m.groupValues
            when {
                g[3].isNotEmpty() -> {
                    var h = g[1].toInt()
                    val mi = g[2].toIntOrNull() ?: 0
                    if (h in 1..12 && mi in 0..59) {
                        val pm = g[3].equals("pm", ignoreCase = true)
                        if (pm && h != 12) h += 12
                        if (!pm && h == 12) h = 0
                        hour = h; minute = mi
                    }
                }
                g[4].isNotEmpty() -> {
                    val h = g[4].toInt()
                    val mi = g[5].toIntOrNull() ?: 0
                    if (h in 0..23 && mi in 0..59) {
                        // "at 6" almost always means the evening.
                        hour = if (h in 1..7) h + 12 else h
                        minute = mi
                    }
                }
                g[6].isNotEmpty() -> {
                    val h = g[6].toInt()
                    val mi = g[7].toInt()
                    if (h in 0..23 && mi in 0..59) {
                        hour = h; minute = mi
                    }
                }
                g[8].isNotEmpty() -> {
                    hour = if (g[8].equals("midnight", ignoreCase = true)) 0 else 12
                    minute = 0
                }
            }
            if (hour != null) consume(m)
        }

        rePartOfDay.find(work)?.let { m ->
            if (hour == null) {
                defaultHour = when (m.groupValues[1].lowercase()) {
                    "morning" -> 9
                    "afternoon" -> 14
                    else -> 18
                }
                consume(m)
            }
        }

        val due: ZonedDateTime? = absolute ?: if (date != null || hour != null || rule != null || defaultHour != null) {
            val d = date ?: today
            val h = hour ?: defaultHour ?: 9
            val mi = if (hour != null) minute else 0
            var z = d.atTime(h, mi).atZone(now.zone)
            if (date == null && !z.isAfter(now)) z = z.plusDays(1)
            if (rule == Repeat.WEEKDAYS) {
                while (z.dayOfWeek.isWeekend()) z = z.plusDays(1)
            }
            z
        } else null

        if (due == null) return Result(text, null, null)

        var title = work.toString().replace(Regex("\\s+"), " ").trim()
        repeat(3) {
            title = title.replace(reDangling, "").replace(reLeading, "").trim().trimEnd(',', '-', '·', '.').trim()
        }
        if (title.isEmpty()) title = text.trim()
        return Result(title, due.millis(), rule)
    }
}
