package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.record.RecordStamps
import com.karan.anuj.core.domain.task.TagId
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteArrangeTest {

    private val health = TagId("health")
    private val ideas = TagId("ideas")

    private fun note(id: String, created: Long, edited: Long, labels: Set<TagId> = emptySet(), colour: Int? = null, archived: Boolean = false, pinned: Boolean = false) =
        KeptNote(
            id = NoteId(id),
            title = id,
            text = "",
            pinned = pinned,
            colorIndex = colour,
            archivedAt = if (archived) edited else null,
            labels = labels,
            stamps = RecordStamps(createdAt = created, updatedAt = edited),
        )

    private val notes = listOf(
        note("banana", created = 1, edited = 30, setOf(health), colour = 2),
        note("apple", created = 3, edited = 10, setOf(ideas)),
        note("cherry", created = 2, edited = 20, setOf(health, ideas), colour = 5),
        note("date", created = 4, edited = 40, archived = true),
    )

    private fun List<KeptNote>.names() = map { it.id.value }

    @Test
    fun `the three orders, with archived notes left out`() {
        assertEquals(listOf("banana", "cherry", "apple"), notes.arranged("", NoteOrder.EDITED).names())
        assertEquals(listOf("apple", "cherry", "banana"), notes.arranged("", NoteOrder.CREATED).names())
        assertEquals(listOf("apple", "banana", "cherry"), notes.arranged("", NoteOrder.NAME).names())
    }

    @Test
    fun `a pinned note comes first in every order`() {
        val withPin = notes + note("zebra", created = 0, edited = 0, pinned = true)
        assertEquals("zebra", withPin.arranged("", NoteOrder.NAME).first().id.value)
        assertEquals("zebra", withPin.arranged("", NoteOrder.EDITED).first().id.value)
    }

    @Test
    fun `a filter keeps notes with any chosen label and any chosen colour`() {
        assertEquals(listOf("apple", "cherry"), notes.arranged("", NoteOrder.NAME, NoteFilter(labels = setOf(ideas))).names())
        assertEquals(listOf("cherry"), notes.arranged("", NoteOrder.NAME, NoteFilter(labels = setOf(health), colours = setOf(5))).names())
        assertEquals(listOf("banana", "cherry"), notes.arranged("", NoteOrder.NAME, NoteFilter(colours = setOf(2, 5))).names())
    }

    @Test
    fun `the archive shows only archived notes`() {
        assertEquals(listOf("date"), notes.arranged("", NoteOrder.NAME, NoteFilter(archived = true)).names())
    }
}
