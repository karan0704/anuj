package com.karan.anuj.core.domain.track

import kotlin.math.roundToInt

/** The screen going on or off, at a moment. */
data class ScreenChange(val at: Long, val on: Boolean)

/** A stretch in which the phone was not touched. */
data class RestStretch(val fromMillis: Long, val untilMillis: Long)

/**
 * Picks out, from the screen's goings on and off, the stretches of
 * [minimumHours] or more in which it stayed off. A screen that was
 * already off when the record begins is taken to have been off since
 * [fromMillis]; one still off at the end is taken to be off until
 * [untilMillis]. With no change recorded at all, the screen was off throughout.
 * The newest stretch comes first.
 *
 * A glance does not end a stretch: the screen coming on and going off
 * again within [glanceMillis], as when the clock is looked at in the
 * night, is passed over. A screen that comes on and stays on ends it.
 */
fun restStretches(
    changes: List<ScreenChange>,
    fromMillis: Long,
    untilMillis: Long,
    minimumHours: Double,
    glanceMillis: Long = GLANCE_MILLIS,
): List<RestStretch> {
    val found = mutableListOf<RestStretch>()
    var offSince: Long? = null
    var first = true
    withoutGlances(changes.sortedBy { it.at }, glanceMillis).forEach { change ->
        /** Only a record that opens with the screen coming on tells us it was off before the record began. */
        val since = offSince ?: fromMillis.takeIf { first && change.on }
        first = false
        if (change.on) {
            if (since != null && restedHours(since, change.at, minimumHours) != null) found += RestStretch(since, change.at)
            offSince = null
        } else if (since == null) {
            offSince = change.at
        }
    }
    if (first) offSince = fromMillis
    offSince?.let { if (restedHours(it, untilMillis, minimumHours) != null) found += RestStretch(it, untilMillis) }
    return found.sortedByDescending { it.fromMillis }
}

/** The longest the screen can be on and still count as a glance at it, not as getting up. */
const val GLANCE_MILLIS = 2 * 60_000L

/**
 * Leaves out each glance: a coming on and the going off that follows it
 * soon after. The first change is kept even when it is a glance, since a
 * record that opens with the screen coming on is what says the screen was
 * off before it.
 */
private fun withoutGlances(sorted: List<ScreenChange>, glanceMillis: Long): List<ScreenChange> {
    val kept = mutableListOf<ScreenChange>()
    var index = 0
    while (index < sorted.size) {
        val change = sorted[index]
        val next = sorted.getOrNull(index + 1)
        val glance = index > 0 && change.on && next != null && !next.on && next.at - change.at < glanceMillis
        if (glance) {
            index += 2
        } else {
            kept += change
            index++
        }
    }
    return kept
}

private const val MILLIS_PER_HOUR = 3_600_000.0
private const val QUARTERS_PER_HOUR = 4

/**
 * How long the phone lay untouched, when that is long enough to have been
 * sleep and so worth asking about.
 *
 * @param minimumHours a stretch shorter than this is not asked about
 * @return the hours, to the nearest quarter, or null for a stretch too short to ask about
 */
fun restedHours(fromMillis: Long, untilMillis: Long, minimumHours: Double): Double? {
    val hours = (untilMillis - fromMillis) / MILLIS_PER_HOUR
    if (hours < minimumHours) return null
    return (hours * QUARTERS_PER_HOUR).roundToInt() / QUARTERS_PER_HOUR.toDouble()
}
