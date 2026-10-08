package com.karan.anuj.core.domain.meditate

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.Tracker
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeditationTest {

    private val today = LocalDate.of(2026, 10, 8)

    private fun session(daysAgo: Long, minutes: Double, hour: Int = 7) = TrackEntry(
        id = "s$daysAgo-$hour",
        tracker = Tracker.Meditation,
        amount = minutes,
        at = today.minusDays(daysAgo).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
        stamps = RecordStamps.created(0),
    )

    @Test
    fun `a beginner's alternate-nostril round has no hold, and the steps follow one another`() {
        val plan = BreathExercise.AnulomVilom.plan(Level.BEGINNER)

        assertEquals(
            listOf(BreathPhase.INHALE_LEFT, BreathPhase.EXHALE_RIGHT, BreathPhase.INHALE_RIGHT, BreathPhase.EXHALE_LEFT),
            plan.steps.map { it.phase },
        )
        assertEquals(6 * 20, plan.totalSeconds)
        assertEquals(BreathPhase.INHALE_LEFT, plan.at(0.0)!!.step.phase)
        assertEquals(BreathPhase.EXHALE_RIGHT, plan.at(4.0)!!.step.phase)
        assertEquals(BreathPhase.INHALE_RIGHT, plan.at(10.5)!!.step.phase)
    }

    @Test
    fun `the advanced alternate-nostril round is one to four to two`() {
        val steps = BreathExercise.AnulomVilom.plan(Level.ADVANCED).steps

        assertEquals(listOf(4, 16, 8, 4, 16, 8), steps.map { it.seconds })
    }

    @Test
    fun `an exercise knows its round, how far into a step it is, and when it is over`() {
        val plan = BreathExercise.Box.plan(Level.INTERMEDIATE)
        val moment = plan.at(16.0 + 6.0)!!

        assertEquals(2, moment.round)
        assertEquals(BreathPhase.HOLD, moment.step.phase)
        assertEquals(2, moment.secondsIntoStep)
        assertEquals(0.5f, moment.shareOfStep)
        assertEquals(5, moment.stepNumber)
        assertNull(plan.at(plan.totalSeconds.toDouble()))
    }

    @Test
    fun `four-seven-eight keeps its counts at every level and only adds rounds`() {
        Level.entries.forEach { level ->
            assertEquals(listOf(4, 7, 8), BreathExercise.FourSevenEight.plan(level).steps.map { it.seconds })
        }
        assertEquals(listOf(4, 6, 8), Level.entries.map { BreathExercise.FourSevenEight.plan(it).rounds })
    }

    @Test
    fun `today's minutes and sessions are summed, and a streak counts days in a row`() {
        val stats = meditationStats(
            listOf(session(0, 10.0), session(0, 5.0, hour = 20), session(1, 10.0), session(2, 5.0), session(4, 20.0)),
            today,
            ZoneOffset.UTC,
        )

        assertEquals(15.0, stats.minutesToday, 0.0)
        assertEquals(2, stats.sessionsToday)
        assertEquals(3, stats.streakDays)
        assertEquals("the newest session is listed first", 5.0, stats.sessions.first().amount)
    }

    @Test
    fun `a streak is still alive before today's sitting, and gone after a missed day`() {
        assertEquals(2, meditationStats(listOf(session(1, 10.0), session(2, 10.0)), today, ZoneOffset.UTC).streakDays)
        assertEquals(0, meditationStats(listOf(session(2, 10.0), session(3, 10.0)), today, ZoneOffset.UTC).streakDays)
        assertEquals(0, meditationStats(emptyList(), today, ZoneOffset.UTC).streakDays)
    }
}
