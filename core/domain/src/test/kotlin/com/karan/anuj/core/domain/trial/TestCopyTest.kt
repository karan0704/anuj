package com.karan.anuj.core.domain.trial

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TestCopyTest {

    private val lastDay = LocalDate.of(2026, 11, 6)

    @Test
    fun `a build with no day written never ends`() {
        assertFalse(TestCopy.endingOn("").hasEnded(LocalDate.of(2099, 1, 1)))
    }

    @Test
    fun `a test copy works up to and on its last day`() {
        val copy = TestCopy.endingOn("2026-11-06")

        assertFalse(copy.hasEnded(lastDay.minusDays(30)))
        assertFalse(copy.hasEnded(lastDay))
    }

    @Test
    fun `a test copy has ended from the day after its last day`() {
        assertTrue(TestCopy.endingOn("2026-11-06").hasEnded(lastDay.plusDays(1)))
    }

    @Test
    fun `a day that is not a date ends the copy at once`() {
        assertTrue(TestCopy.endingOn("next month").hasEnded(LocalDate.of(2026, 10, 6)))
    }

    @Test
    fun `the last five days of a test copy are its days of warning, and a build that never ends has none`() {
        val copy = TestCopy.endingOn("2026-11-06")

        assertTrue(copy.endsSoon(LocalDate.of(2026, 11, 2)))
        assertTrue(copy.endsSoon(LocalDate.of(2026, 11, 6)))
        assertTrue(!copy.endsSoon(LocalDate.of(2026, 11, 1)))
        assertTrue(!copy.endsSoon(LocalDate.of(2026, 11, 7)))
        assertTrue(!TestCopy.endingOn("").endsSoon(LocalDate.of(2026, 11, 6)))
    }
}
