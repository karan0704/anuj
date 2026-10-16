package com.karan.anuj.core.domain.task

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TypedTaskParserTest {

    /** A Friday. */
    private val today = LocalDate.of(2026, 10, 16)

    @Test
    fun `a day and a time come out of the name, which keeps its capitals`() {
        val typed = TypedTaskParser.parse("Call Mum tomorrow 5pm", today)
        assertEquals("Call Mum", typed.name)
        assertEquals(today.plusDays(1), typed.date)
        assertEquals(LocalTime.of(17, 0), typed.time)
    }

    @Test
    fun `times are read in their usual forms`() {
        assertEquals(LocalTime.of(17, 30), TypedTaskParser.parse("Gym 5:30 pm", today).time)
        assertEquals(LocalTime.of(9, 15), TypedTaskParser.parse("Standup at 9:15", today).time)
        assertEquals(LocalTime.of(15, 0), TypedTaskParser.parse("Tea at 3", today).time)
        assertEquals(LocalTime.of(21, 0), TypedTaskParser.parse("Read 21:00", today).time)
    }

    @Test
    fun `a bare number stays in the name`() {
        val typed = TypedTaskParser.parse("Buy 2 eggs", today)
        assertEquals("Buy 2 eggs", typed.name)
        assertNull(typed.time)
        assertFalse(typed.foundAny)
    }

    @Test
    fun `weekdays, next week and in a few days are days`() {
        assertEquals(LocalDate.of(2026, 10, 19), TypedTaskParser.parse("Bank on Monday", today).date)
        assertEquals("Bank", TypedTaskParser.parse("Bank on Monday", today).name)
        assertEquals(today.plusWeeks(1), TypedTaskParser.parse("Report next week", today).date)
        assertEquals(today.plusDays(3), TypedTaskParser.parse("Call back in 3 days", today).date)
    }

    @Test
    fun `repeats are read and start on their first day`() {
        val daily = TypedTaskParser.parse("Water plants every day", today)
        assertEquals("Water plants", daily.name)
        assertEquals(Repetition.Daily(), daily.repetition)
        assertEquals(today, daily.date)

        val monday = TypedTaskParser.parse("Yoga every Monday 7am", today)
        assertEquals("Yoga", monday.name)
        assertEquals(Repetition.Weekly(days = setOf(DayOfWeek.MONDAY)), monday.repetition)
        assertEquals(LocalDate.of(2026, 10, 19), monday.date)
        assertEquals(LocalTime.of(7, 0), monday.time)

        val weekdays = TypedTaskParser.parse("Standup every weekday", today)
        assertEquals(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), weekdays.daysOff)
    }

    @Test
    fun `ordinary words that look like dates stay in the name`() {
        assertEquals("Buy sun cream", TypedTaskParser.parse("Buy sun cream", today).name)
        assertEquals("Weekly report", TypedTaskParser.parse("Weekly report", today).name)
        assertEquals("Night shift notes", TypedTaskParser.parse("Night shift notes", today).name)
        assertEquals(DayParts().evening, TypedTaskParser.parse("Walk tomorrow evening", today).time)
    }

    @Test
    fun `tonight and urgent are understood`() {
        val typed = TypedTaskParser.parse("Pay rent tonight urgent", today, DayParts())
        assertEquals("Pay rent", typed.name)
        assertEquals(today, typed.date)
        assertEquals(DayParts().night, typed.time)
        assertEquals(Priority.HIGH, typed.priority)
    }
}
