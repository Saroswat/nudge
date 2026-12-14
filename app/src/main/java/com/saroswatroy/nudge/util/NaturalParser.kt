package com.saroswatroy.nudge.util

import com.saroswatroy.nudge.data.Repeat
import java.time.DayOfWeek
import java.time.ZonedDateTime

/**
 * Pulls a date, time and repeat rule out of plain English, e.g.
 * "Call mum tomorrow at 6pm", "Stand-up every weekday at 9:30", "Pay rent in 2 hours".
 */
object NaturalParser {

    data class Result(
        val title: String,
        val dueAt: Long?,
        val repeat: Repeat?,
        val interval: Int = 1,
        val days: Int = 0,
        val warning: String? = null,
    ) {
        val found: Boolean get() = dueAt != null
        val rule: Rule? get() = repeat?.let { Rule(it, interval, days) }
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
    private const val DAY_LIST = "(?:$ANY_DAY)s?(?:(?:\\s*,\\s*and\\s+|\\s*,\\s*|\\s*&\\s*|\\s+and\\s+)(?:$ANY_DAY)s?)*"

    private val reOnDays = Regex("\\bon\\s+($DAY_LIST)\\b", opts)
    private val monthNames = java.time.Month.values().flatMap { m ->
        listOf(m.name.lowercase(), m.name.take(3).lowercase()).map { it to m.value }
    }.toMap() + ("sept" to 9)
    private val reDate = Regex(
        "\\b(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\s+(" + monthNames.keys.joinToString("|") +
            ")(?:,?\\s+(\\d{4}))?\\b", opts
    )

    private val reLastDay = Regex(
        "\\b(?:on\\s+)?(?:the\\s+)?last\\s+day\\s+of\\s+(?:every|each|the)\\s+month\\b|\\bevery\\s+month\\s+on\\s+the\\s+last\\s+day\\b",
        opts
    )
    private val reEvery = Regex(
        "\\bevery\\s+(?:(other)\\s+|(\\d{1,2})\\s+)?(days?|weekdays?|weeks?|months?|years?|mornings?|evenings?|nights?|$DAY_LIST)\\b" +
            "|\\b(daily|weekly|monthly|yearly|annually|fortnightly)\\b",
        opts
    )
    private val reDayWord = Regex("($ANY_DAY)s?\\b", opts)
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
        fun invalid(reason: String) = Result(text, null, null, warning = reason)

        reDate.find(work)?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = monthNames.getValue(m.groupValues[2].lowercase())
            val year = m.groupValues[3].toIntOrNull()
            val years = if (year != null) year..year else today.year..(today.year + 8)
            date = years.firstNotNullOfOrNull { y ->
                runCatching { java.time.LocalDate.of(y, month, day) }.getOrNull()
                    ?.takeIf { year != null || !it.isBefore(today) }
            } ?: return invalid("Check the calendar date or pick a time.")
            consume(m)
        }

        var interval = 1
        var days = 0

        reLastDay.find(work)?.let { m ->
            rule = Repeat.MONTHLY_LAST
            date = today.with(java.time.temporal.TemporalAdjusters.lastDayOfMonth())
            consume(m)
        }

        if (rule == null) reEvery.find(work)?.let { m ->
            val n = when {
                m.groupValues[1].isNotEmpty() -> 2
                m.groupValues[2].isNotEmpty() -> m.groupValues[2].toInt().coerceIn(1, 99)
                else -> 1
            }
            val word = m.groupValues[3].ifEmpty { m.groupValues[4] }.lowercase()
            val unit = word.removeSuffix("s")
            var matched = true
            when (unit) {
                "day", "daily" -> rule = Repeat.DAILY
                "morning" -> { defaultHour = 9; rule = Repeat.DAILY }
                "evening", "night" -> { defaultHour = 19; rule = Repeat.DAILY }
                "weekday" -> rule = Repeat.WEEKDAYS
                "week", "weekly" -> rule = Repeat.WEEKLY
                "fortnightly" -> { rule = Repeat.WEEKLY; interval = 2 }
                "month", "monthly" -> rule = Repeat.MONTHLY
                "year", "yearly", "annually" -> rule = Repeat.YEARLY
                else -> {
                    val found = reDayWord.findAll(word).mapNotNull { dayNames[it.groupValues[1].lowercase()] }.distinct().toList()
                    if (found.isEmpty()) {
                        matched = false
                    } else {
                        rule = Repeat.WEEKLY
                        if (found.size > 1) days = found.fold(0) { acc, d -> acc or dayBit(d) }
                        date = found.map { nextDay(today, it, includeToday = true) }.minOrNull()
                    }
                }
            }
            if (matched) {
                if (unit != "fortnightly") interval = n
                consume(m)
            }
        }

        if (rule == Repeat.WEEKLY && days == 0) {
            reOnDays.find(work)?.let { m ->
                val selected = reDayWord.findAll(m.groupValues[1])
                    .mapNotNull { dayNames[it.groupValues[1].lowercase()] }.distinct().toList()
                if (selected.isNotEmpty()) {
                    days = selected.fold(0) { mask, day -> mask or dayBit(day) }
                    date = selected.minOf { nextDay(today, it, includeToday = true) }
                    consume(m)
                }
            }
        }
        reIn.find(work)?.let { m ->
            val n = m.groupValues[1].lowercase().let { if (it == "a" || it == "an") 1L else it.toLongOrNull() }
            if (n != null) {
                val unit = m.groupValues[2].lowercase()
                if (n == 0L) return invalid("Choose a time in the future.")
                when {
                    unit.startsWith("m") -> absolute = now.plusMinutes(n)
                    unit.startsWith("h") -> absolute = now.plusHours(n)
                    else -> {
                        date = if (unit.startsWith("d")) today.plusDays(n) else today.plusWeeks(n)
                        defaultHour = now.hour
                        minute = now.minute
                    }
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

        val part = rePartOfDay.find(work)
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
                        // Only an unqualified, bare hour uses the evening shortcut.
                        hour = when {
                            part != null && h in 1..12 ->
                                h % 12 + if (part.groupValues[1].equals("morning", true)) 0 else 12
                            g[5].isEmpty() && g[4].length == 1 && h in 1..7 -> h + 12
                            else -> h
                        }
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
            if (hour == null) return invalid("Check the time or choose it manually.")
            if (absolute != null) return invalid("Choose a clock time or a delay.")
            consume(m)
        }

        part?.let { m ->
            if (hour == null) {
                minute = 0
                defaultHour = when (m.groupValues[1].lowercase()) {
                    "morning" -> 9
                    "afternoon" -> 14
                    else -> 18
                }
            }
            consume(m)
        }

        val due: ZonedDateTime? = absolute ?: if (date != null || hour != null || rule != null || defaultHour != null) {
            val d = date ?: today
            val h = hour ?: defaultHour ?: 9
            val mi = minute
            var z = d.atTime(h, mi).atZone(now.zone)
            val r = rule
            if (!z.isAfter(now)) {
                if (r != null && date != null) {
                    z = java.time.Instant.ofEpochMilli(
                        Recurrence.nextWithSteps(z.millis(), Rule(r, interval, days), now.millis(), zone = now.zone).first
                    ).atZone(now.zone)
                } else if (date == null) {
                    z = z.plusDays(1)
                }
            }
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
        return Result(title, due.millis(), rule, interval, days)
    }
}
