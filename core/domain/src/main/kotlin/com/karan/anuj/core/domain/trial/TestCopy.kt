package com.karan.anuj.core.domain.trial

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * A copy of the app handed to someone to try, which stops opening after a
 * day fixed when it was built.
 *
 * The developer's own build has no such day and never ends. The day is part
 * of the build, not a setting: whoever holds the copy must not be able to
 * move it.
 *
 * @property lastDay the last day the copy works; null for a build that never ends
 */
class TestCopy(val lastDay: LocalDate?) {

    fun hasEnded(today: LocalDate): Boolean = lastDay != null && today.isAfter(lastDay)

    /** How many days the copy still opens on, today included; null for a build that never ends. */
    fun daysLeft(today: LocalDate): Long? = lastDay?.let { ChronoUnit.DAYS.between(today, it) + 1 }

    /**
     * True in the copy's last days. What has been put into a copy stays on
     * the phone when it stops opening, but cannot be reached from it, so
     * this is when its user is told to take a backup.
     */
    fun endsSoon(today: LocalDate): Boolean = daysLeft(today)?.let { it in 1..DAYS_OF_WARNING } == true

    companion object {
        /** How many days before the end the user is told to take a backup. */
        const val DAYS_OF_WARNING = 5L

        /**
         * @param text the day as written in the build, such as "2026-11-06".
         * Empty means the build never ends. Text that is not a date ends the
         * copy at once, so a mistyped day cannot quietly produce a build
         * that lasts for ever.
         */
        fun endingOn(text: String): TestCopy {
            if (text.isBlank()) return TestCopy(lastDay = null)
            return try {
                TestCopy(LocalDate.parse(text.trim()))
            } catch (notADate: DateTimeParseException) {
                TestCopy(LocalDate.MIN)
            }
        }
    }
}
