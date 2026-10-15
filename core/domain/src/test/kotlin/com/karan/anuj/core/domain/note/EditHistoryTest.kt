package com.karan.anuj.core.domain.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {

    @Test
    fun `quick typing is undone as one step, a pause starts another`() {
        val history = EditHistory<String>(joinWithinMillis = 1_000)
        history.record("", now = 0)
        history.record("h", now = 200)
        history.record("hi", now = 400)
        history.record("hi ", now = 3_000)
        assertEquals("hi ", history.undo("hi there"))
        assertEquals("", history.undo("hi "))
        assertNull(history.undo(""))
    }

    @Test
    fun `redo walks forward again, and a new change clears it`() {
        val history = EditHistory<String>()
        history.record("a", now = 0)
        assertEquals("a", history.undo("ab"))
        assertTrue(history.canRedo)
        assertEquals("ab", history.redo("a"))
        history.undo("ab")
        history.record("a", now = 10_000)
        assertFalse(history.canRedo)
    }

    @Test
    fun `a break starts a new step even when quick`() {
        val history = EditHistory<String>()
        history.record("a", now = 0)
        history.record("ab", now = 10, breaks = true)
        assertEquals("ab", history.undo("abc"))
        assertEquals("a", history.undo("ab"))
    }

    @Test
    fun `counts and finds`() {
        assertEquals(TextCount(words = 3, characters = 15), TextCount.of("buy  milk\nnow  "))
        assertEquals(listOf(0..2, 8..10), findAll("Tea and tea", "tea"))
        assertEquals(2, findAll("Tea and tea", "TEA").size)
        assertTrue(findAll("anything", " ").isEmpty())
    }
}
