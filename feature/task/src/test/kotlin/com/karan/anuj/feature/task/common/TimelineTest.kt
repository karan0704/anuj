package com.karan.anuj.feature.task.common

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineTest {

    private val day = listOf(
        TimeSlot(LocalTime.of(9, 0), 60),
        TimeSlot(LocalTime.of(11, 0), null),
        TimeSlot(LocalTime.of(14, 0), 30),
    )

    @Test
    fun `now inside a task is drawn across it`() {
        assertEquals(NowMark.Inside(0, 0.5f), placeNow(day, LocalTime.of(9, 30)))
    }

    @Test
    fun `now between tasks sits above the next one`() {
        assertEquals(NowMark.Before(1), placeNow(day, LocalTime.of(10, 15)))
    }

    @Test
    fun `a task with no length is never under way`() {
        assertEquals(NowMark.Before(2), placeNow(day, LocalTime.of(11, 0)))
    }

    @Test
    fun `before the first and after the last`() {
        assertEquals(NowMark.Before(0), placeNow(day, LocalTime.of(7, 0)))
        assertEquals(NowMark.Before(3), placeNow(day, LocalTime.of(14, 30)))
    }
}
