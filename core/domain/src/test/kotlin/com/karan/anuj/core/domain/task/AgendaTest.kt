package com.karan.anuj.core.domain.task

import com.karan.anuj.core.domain.record.RecordStamps
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AgendaTest {

    private val today = LocalDate.of(2026, 10, 8)

    private fun task(name: String, day: LocalDate?, time: LocalTime? = null) =
        Task(id = TaskId(name), name = name, dueDate = day, dueTime = time, stamps = RecordStamps.created(0))

    @Test
    fun `tasks are laid out by day, the nearest first, and a task with no day is left out`() {
        val agenda = agendaOf(
            listOf(task("later", today.plusDays(3)), task("now", today), task("someday", null), task("next", today.plusDays(1))),
            today,
        )

        assertEquals(listOf(today, today.plusDays(1), today.plusDays(3)), agenda.map { it.date })
        assertEquals(listOf("now", "next", "later"), agenda.flatMap { it.tasks }.map { it.name })
    }

    @Test
    fun `within a day timed tasks come first in time order, then the untimed by name`() {
        val agenda = agendaOf(
            listOf(
                task("walk", today),
                task("tablet", today, LocalTime.of(21, 0)),
                task("Bank", today),
                task("call", today, LocalTime.of(9, 30)),
            ),
            today,
        )

        assertEquals(listOf("call", "tablet", "Bank", "walk"), agenda.single().tasks.map { it.name })
    }

    @Test
    fun `everything whose day has passed is gathered in one group at the top, oldest first`() {
        val agenda =
            agendaOf(listOf(task("today", today), task("yesterday", today.minusDays(1)), task("last week", today.minusDays(7))), today)

        assertEquals(listOf(null, today), agenda.map { it.date })
        assertEquals(listOf("last week", "yesterday"), agenda.first().tasks.map { it.name })
    }
}
