package com.karan.anuj.core.domain.task

import com.karan.anuj.core.domain.record.RecordStamps
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskPickerTest {
    private val today = LocalDate.of(2026, 10, 22)

    private fun task(
        id: String,
        day: LocalDate? = null,
        priority: Priority = Priority.NONE,
        minutes: Int? = null,
        energy: Energy? = null,
    ) = Task(TaskId(id), name = id, dueDate = day, priority = priority, estimatedMinutes = minutes, energy = energy, stamps = RecordStamps.created(0))

    @Test
    fun `overdue comes before today, today before no day, and a later day is never offered`() {
        val tasks = listOf(task("none"), task("today", today), task("late", today.minusDays(2)), task("future", today.plusDays(1)))

        assertEquals("late", TaskPicker.pick(tasks, today, 30, Energy.HIGH)?.name)
        assertEquals("today", TaskPicker.pick(tasks, today, 30, Energy.HIGH, skipped = setOf(TaskId("late")))?.name)
        assertNull(TaskPicker.pick(listOf(task("future", today.plusDays(1))), today, 30, Energy.HIGH))
    }

    @Test
    fun `a task longer than the time there is, or harder than the energy there is, is passed over`() {
        val tasks = listOf(task("long", minutes = 60, priority = Priority.HIGH), task("hard", energy = Energy.HIGH, priority = Priority.HIGH), task("easy", minutes = 5))

        assertEquals("easy", TaskPicker.pick(tasks, today, 15, Energy.LOW)?.name)
        assertEquals("long", TaskPicker.pick(tasks, today, 60, Energy.MEDIUM)?.name)
    }

    @Test
    fun `among equals the higher priority wins, then the shorter`() {
        val tasks = listOf(task("low", priority = Priority.LOW, minutes = 5), task("high-long", priority = Priority.HIGH, minutes = 30), task("high-short", priority = Priority.HIGH, minutes = 10))

        assertEquals("high-short", TaskPicker.pick(tasks, today, 30, Energy.HIGH)?.name)
    }
}
