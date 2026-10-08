package com.karan.anuj.core.domain.track

import kotlin.math.roundToInt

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
