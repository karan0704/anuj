package com.karan.anuj.feature.task.common

import java.time.LocalTime

/** One task on the day's timeline: when it starts and, if known, how many minutes it takes. */
data class TimeSlot(val start: LocalTime, val minutes: Int?)

/** Where the present moment falls among the day's timed tasks. */
sealed interface NowMark {

    /** A task is under way: "now" is drawn across it, [fraction] of the way down. */
    data class Inside(val index: Int, val fraction: Float) : NowMark

    /** No task is under way: "now" is a line of its own just above the task at [index], or below the last one when it equals the count. */
    data class Before(val index: Int) : NowMark
}

private const val MINUTES_IN_HOUR = 60

private fun LocalTime.minuteOfDay(): Int = hour * MINUTES_IN_HOUR + minute

/**
 * Finds where "now" goes on a timeline whose [slots] are in time order.
 *
 * A task counts as under way from its start until its length has passed;
 * a task with no length is a moment, never under way. When two tasks
 * overlap, the later one holds the line, since that is the one just begun.
 */
fun placeNow(slots: List<TimeSlot>, now: LocalTime): NowMark {
    val at = now.minuteOfDay()
    val running = slots.indices.lastOrNull { index ->
        val slot = slots[index]
        val start = slot.start.minuteOfDay()
        val minutes = slot.minutes
        minutes != null && minutes > 0 && at >= start && at < start + minutes
    }
    if (running != null) {
        val slot = slots[running]
        return NowMark.Inside(running, (at - slot.start.minuteOfDay()).toFloat() / slot.minutes!!)
    }
    val next = slots.indexOfFirst { it.start.minuteOfDay() > at }
    return NowMark.Before(if (next == -1) slots.size else next)
}
