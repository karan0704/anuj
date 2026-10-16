package com.karan.anuj.core.domain.task

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RoundsSoFarTest {

    private fun round(day: Int, outcome: OccurrenceOutcome) =
        TaskOccurrence("r$day", TaskId("t"), LocalDate.of(2026, 10, day), outcome, at = day.toLong())

    @Test
    fun `the streak counts the rounds done in a row up to the latest`() {
        val rounds = RoundsSoFar(
            listOf(
                round(16, OccurrenceOutcome.DONE),
                round(15, OccurrenceOutcome.DONE),
                round(14, OccurrenceOutcome.MISSED),
                round(13, OccurrenceOutcome.DONE),
            ),
        )
        assertEquals(2, rounds.streak)
        assertEquals(3, rounds.done)
    }

    @Test
    fun `a missed latest round ends the streak`() {
        assertEquals(0, RoundsSoFar(listOf(round(16, OccurrenceOutcome.MISSED), round(15, OccurrenceOutcome.DONE))).streak)
    }
}
