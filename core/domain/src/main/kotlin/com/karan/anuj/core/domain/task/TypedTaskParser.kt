package com.karan.anuj.core.domain.task

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** A task as typed in one line, with the plain words for when it is due taken out of its name. */
data class TypedTask(
    val name: String,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val repetition: Repetition? = null,
    val daysOff: Set<DayOfWeek> = emptySet(),
    val priority: Priority = Priority.NONE,
) {
    /** Whether anything besides the name was understood. */
    val foundAny: Boolean get() = date != null || time != null || repetition != null || priority != Priority.NONE
}

/**
 * Reads plain English words for a day, a time, a repeat and a priority out
 * of a typed task: "Milk tomorrow 5pm" is "Milk", due tomorrow at 17:00;
 * "Water plants every Monday" repeats weekly on Monday. The rest of the
 * line is kept as typed, with its capitals, so a word that is not one of
 * these is never lost.
 */
object TypedTaskParser {

    /** Whole day names only: "sun" and "sat" are also ordinary words ("sun cream"). */
    private val DAYS = DayOfWeek.entries.associateBy { it.name.lowercase() }
    private val CONNECTORS = setOf("at", "on", "by", "in", "the", "for", "and", "this", "next", "every")
    private val CLOCK = Regex("^(\\d{1,2})(?::(\\d{2}))?(am|pm)?$")
    private const val LAST_AFTERNOON_HOUR = 7
    private const val HALF_DAY = 12

    fun parse(text: String, today: LocalDate, dayParts: DayParts = DayParts()): TypedTask {
        val line = Line(text)
        val priority = when {
            line.take("high", "priority") || line.take("urgent") -> Priority.HIGH
            line.take("low", "priority") -> Priority.LOW
            else -> Priority.NONE
        }
        val (repetition, daysOff, repeatDay) = takeRepeat(line, today)
        var date = takeDate(line, today) ?: repeatDay
        var time = takeTime(line, dayParts, bareDayPart = date != null)
        if (line.take("tonight")) {
            date = date ?: today
            time = time ?: dayParts.night
        }
        if ((time != null || repetition != null) && date == null) date = today
        return TypedTask(line.rest(), date, time, repetition, daysOff, priority)
    }

    private data class Repeat(val rule: Repetition?, val daysOff: Set<DayOfWeek>, val firstDay: LocalDate?)

    private fun takeRepeat(line: Line, today: LocalDate): Repeat {
        /** Only "every ..." and "daily" are read as repeats: "Weekly report" is a name. */
        if (line.take("every", "weekday") || line.take("every", "weekdays")) {
            return Repeat(Repetition.Daily(), setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), null)
        }
        if (line.take("every", "day") || line.take("daily") || line.take("everyday")) return Repeat(Repetition.Daily(), emptySet(), null)
        if (line.take("every", "week")) return Repeat(Repetition.Weekly(days = setOf(today.dayOfWeek)), emptySet(), null)
        if (line.take("every", "month")) return Repeat(Repetition.Monthly(dayOfMonth = today.dayOfMonth), emptySet(), null)
        if (line.take("every", "year")) {
            return Repeat(Repetition.Yearly(month = today.monthValue, dayOfMonth = today.dayOfMonth), emptySet(), null)
        }
        val at = line.indexOf("every") ?: return Repeat(null, emptySet(), null)
        val day = line.lower.getOrNull(at + 1)?.let(DAYS::get) ?: return Repeat(null, emptySet(), null)
        line.removeAt(at, 2)
        return Repeat(Repetition.Weekly(days = setOf(day)), emptySet(), today.with(TemporalAdjusters.nextOrSame(day)))
    }

    private fun takeDate(line: Line, today: LocalDate): LocalDate? {
        if (line.take("day", "after", "tomorrow")) return today.plusDays(2)
        if (line.take("tomorrow") || line.take("tmrw") || line.take("tmr")) return today.plusDays(1)
        if (line.take("today")) return today
        if (line.take("next", "week")) return today.plusWeeks(1)
        if (line.take("next", "month")) return today.plusMonths(1)
        line.lower.indices.firstOrNull { line.lower[it] == "in" && line.lower.getOrNull(it + 1)?.toIntOrNull() != null }?.let { at ->
            val count = line.lower[at + 1].toLong()
            val date = when (line.lower.getOrNull(at + 2)) {
                "day", "days" -> today.plusDays(count)
                "week", "weeks" -> today.plusWeeks(count)
                "month", "months" -> today.plusMonths(count)
                else -> null
            }
            if (date != null) {
                line.removeAt(at, 3)
                return date
            }
        }
        val at = line.lower.indexOfFirst { it in DAYS }.takeIf { it >= 0 } ?: return null
        val day = DAYS.getValue(line.lower[at])
        line.removeAt(at, 1)
        if (at > 0 && line.lower.getOrNull(at - 1) in setOf("on", "next", "this")) line.removeAt(at - 1, 1)
        return today.with(TemporalAdjusters.next(day))
    }

    /** "5pm", "5:30 pm", "17:00", "at 5" (an hour from 1 to 7 without am or pm is the afternoon), or a part of the day. */
    /** @param bareDayPart a lone "evening" counts only after a day ("tomorrow evening"); otherwise "Night shift" would lose its word */
    private fun takeTime(line: Line, parts: DayParts, bareDayPart: Boolean): LocalTime? {
        if (line.take("noon") || line.take("midday")) return LocalTime.NOON
        if (line.take("midnight")) return LocalTime.MIDNIGHT
        for (at in line.lower.indices) {
            val word = line.lower[at]
            val next = line.lower.getOrNull(at + 1)
            val withMark = if (next == "am" || next == "pm") word + next else word
            val match = CLOCK.matchEntire(withMark) ?: continue
            val hour = match.groupValues[1].toInt()
            val minute = match.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
            val mark = match.groupValues[3]
            val afterAt = at > 0 && line.lower[at - 1] == "at"
            /** A bare number is a time only after "at", or with a colon: "buy 2 eggs" keeps its 2. */
            if (mark.isEmpty() && !afterAt && match.groupValues[2].isEmpty()) continue
            if (hour > 23 || minute > 59) continue
            val hourOfDay = when {
                mark == "pm" && hour < HALF_DAY -> hour + HALF_DAY
                mark == "am" && hour == HALF_DAY -> 0
                mark.isEmpty() && match.groupValues[2].isEmpty() && hour in 1..LAST_AFTERNOON_HOUR -> hour + HALF_DAY
                else -> hour
            }
            line.removeAt(at, if (withMark != word) 2 else 1)
            if (afterAt) line.removeAt(at - 1, 1)
            return LocalTime.of(hourOfDay, minute)
        }
        listOf("morning" to parts.morning, "afternoon" to parts.afternoon, "evening" to parts.evening, "night" to parts.night).forEach { (word, time) ->
            if (line.take("in", "the", word) || line.take("this", word) || (bareDayPart && line.take(word))) return time
        }
        return null
    }

    /** The typed words, and the same words in small letters without their punctuation, kept in step. */
    private class Line(text: String) {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
        val lower = words.map { it.lowercase().trim(',', '.', '!', '?', ';') }.toMutableList()

        fun indexOf(word: String): Int? = lower.indexOf(word).takeIf { it >= 0 }

        fun take(vararg phrase: String): Boolean {
            val at = (0..lower.size - phrase.size).firstOrNull { lower.subList(it, it + phrase.size) == phrase.toList() } ?: return false
            removeAt(at, phrase.size)
            return true
        }

        fun removeAt(at: Int, count: Int) {
            repeat(count) {
                words.removeAt(at)
                lower.removeAt(at)
            }
        }

        /** What is left, without a joining word stranded at either end. */
        fun rest(): String {
            while (lower.isNotEmpty() && lower.last() in CONNECTORS) removeAt(lower.lastIndex, 1)
            while (lower.isNotEmpty() && lower.first() in CONNECTORS) removeAt(0, 1)
            return words.joinToString(" ").trimEnd(',', ';')
        }
    }
}
