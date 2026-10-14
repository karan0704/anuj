package com.karan.anuj.core.domain.track

import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StepsTest {

    private val saved = mutableMapOf<String, TrackEntry>()
    private val entries = object : TrackRepository {
        override fun observeBetween(
            fromMillis: Long,
            untilMillis: Long
        ): Flow<List<TrackEntry>> = flowOf(saved.values.toList())
        override suspend fun get(id: String): TrackEntry? = saved[id]
        override suspend fun save(entry: TrackEntry) {
            saved[entry.id] = entry
        }
    }
    private var phoneTotal: Long? = 0
    private var allowed = true
    private val phone = object : StepSource {
        override val available = true
        override val permitted get() = allowed
        override suspend fun totalSinceBoot(): Long? = phoneTotal
    }
    private var remembered: Long? = null
    private val store = object : StepReadingStore {
        override suspend fun last(): Long? = remembered
        override suspend fun save(total: Long) {
            remembered = total
        }

        override suspend fun isOn() = true
        override suspend fun setOn(on: Boolean) = Unit
        override suspend fun isSleepOn() = true
        override suspend fun setSleepOn(on: Boolean) = Unit
    }
    private var now = MILLIS_PER_DAY * 10 + 1_000
    private val count = CountStepsUseCase(phone, store, entries, { now }, { ZoneOffset.UTC })

    private fun stepsOn(day: Long) = saved[CountStepsUseCase.AUTOMATIC_ID_PREFIX + day]?.amount

    @Test
    fun `the first reading only sets the starting point`() = runTest {
        phoneTotal = 4_000
        count()

        assertNull(stepsOn(10))
        assertEquals(4_000L, remembered)
    }

    @Test
    fun `steps between readings add up in one entry for the day`() = runTest {
        phoneTotal = 4_000
        count()
        phoneTotal = 4_300
        count()
        phoneTotal = 5_000
        count()

        assertEquals(1_000.0, stepsOn(10))
        assertEquals(1, saved.size)
    }

    @Test
    fun `after a restart the phone counts from nothing, and all of it was walked`() = runTest {
        phoneTotal = 4_000
        count()
        phoneTotal = 120
        count()

        assertEquals(120.0, stepsOn(10))
    }

    @Test
    fun `a new day gets its own entry`() = runTest {
        phoneTotal = 100
        count()
        phoneTotal = 600
        count()
        now += MILLIS_PER_DAY
        phoneTotal = 900
        count()

        assertEquals(500.0, stepsOn(10))
        assertEquals(300.0, stepsOn(11))
    }

    @Test
    fun `nothing is read without permission, and an unreadable sensor changes nothing`() = runTest {
        allowed = false
        phoneTotal = 500
        count()
        assertNull(remembered)

        allowed = true
        phoneTotal = null
        count()
        assertNull(remembered)
    }

    @Test
    fun `a stretch with the phone untouched is asked about only when it is long enough, to the nearest quarter hour`() {
        val hour = 3_600_000L

        assertEquals(null, restedHours(0, 2 * hour, minimumHours = 3.0))
        assertEquals(7.25, restedHours(0, 7 * hour + 16 * 60_000, minimumHours = 3.0))
        assertEquals(3.0, restedHours(hour, 4 * hour, minimumHours = 3.0))
    }

    @Test
    fun `a day's steps are measured against the goal and never show more than a full bar`() {
        assertEquals(0.5f, StepFigures(3_000, goal = 6_000).progress)
        assertEquals(1f, StepFigures(9_000, goal = 6_000).progress)
        assertEquals(3.0, StepFigures(4_000).kilometres, 0.001)
        assertEquals(160.0, StepFigures(4_000).kilocalories, 0.001)
    }

    @Test
    fun `long stretches with the screen off are picked out, newest first, short ones left`() {
        val hour = 3_600_000L
        val changes = listOf(
            ScreenChange(1 * hour, on = true),
            ScreenChange(2 * hour, on = false),
            ScreenChange(9 * hour, on = true),
            ScreenChange(10 * hour, on = false),
            ScreenChange(10 * hour + 1, on = false),
            ScreenChange(10 * hour + hour / 2, on = true),
            ScreenChange(14 * hour, on = false),
        )

        val found = restStretches(changes, fromMillis = 0, untilMillis = 24 * hour, minimumHours = 1.0)

        assertEquals(
            listOf(RestStretch(14 * hour, 24 * hour), RestStretch(2 * hour, 9 * hour), RestStretch(0, 1 * hour)),
            found,
        )
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L
    }

    @Test
    fun `a glance at the clock in the night does not end a sleep`() {
        val hour = 3_600_000L
        val changes = listOf(
            ScreenChange(0, on = false),
            ScreenChange(6 * hour, on = true),
            ScreenChange(6 * hour + 2_000, on = false),
            ScreenChange(6 * hour + 10 * 60_000, on = true),
        )

        val nights = restStretches(changes, fromMillis = 0, untilMillis = 7 * hour, minimumHours = 3.0)

        assertEquals(listOf(RestStretch(0, 6 * hour + 10 * 60_000)), nights)
    }
}
