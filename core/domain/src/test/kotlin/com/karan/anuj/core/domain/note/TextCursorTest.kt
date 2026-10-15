package com.karan.anuj.core.domain.note

import org.junit.Assert.assertEquals
import org.junit.Test

class TextCursorTest {

    private val text = "buy milk\ncall mum"

    @Test
    fun `the arrows move one character and stop at the ends`() {
        assertEquals(3, TextCursor(text, 4).left().end)
        assertEquals(0, TextCursor(text, 0).left().end)
        assertEquals(text.length, TextCursor(text, text.length).right().end)
    }

    @Test
    fun `the word keys jump to the edges of words, over the space between`() {
        assertEquals(4, TextCursor(text, 8).wordLeft().end)
        assertEquals(0, TextCursor(text, 4).wordLeft().end)
        assertEquals(8, TextCursor(text, 3).wordRight().end)
        assertEquals(13, TextCursor(text, 8).wordRight().end)
    }

    @Test
    fun `start and end go to the ends of the whole text`() {
        assertEquals(0, TextCursor(text, 12).textStart().end)
        assertEquals(text.length, TextCursor(text, 2).textEnd().end)
    }

    @Test
    fun `up and down keep the column through a shorter line`() {
        val lines = "a long line\nab\nanother long"
        val start = TextCursor(lines, 8)
        val goal = start.columnOf(start.end)
        val onShort = start.down(goal)
        assertEquals(14, onShort.end)
        assertEquals("the column comes back on the long line", 15 + 8, onShort.down(goal).end)
    }

    @Test
    fun `up and down keep the place along the line, and stop at the first and last lines`() {
        assertEquals(2, TextCursor(text, 11).up().end)
        assertEquals(0, TextCursor(text, 5).up().end)
        assertEquals(12, TextCursor(text, 3).down().end)
        assertEquals(text.length, TextCursor(text, 12).down().end)
        assertEquals("a line can be shorter than the one left", 2, TextCursor("ab\nlonger", 8).up().end)
    }

    @Test
    fun `select word takes the word under the cursor`() {
        assertEquals("milk", TextCursor(text, 5).selectWord().selected)
        assertEquals("buy", TextCursor(text, 3).selectWord().selected)
    }

    @Test
    fun `delete removes a character, a word, or whatever is selected`() {
        assertEquals("buy mil\ncall mum", TextCursor(text, 8).deleteChar().text)
        assertEquals("buy \ncall mum", TextCursor(text, 8).deleteWord().text)
        assertEquals("milk\ncall mum", TextCursor(text, 0, 4).deleteWord().text)
        assertEquals(text, TextCursor(text, 0).deleteChar().text)
    }

    @Test
    fun `pasting replaces the selection and leaves the cursor after it`() {
        val pasted = TextCursor(text, 4, 8).replaceSelection("bread")

        assertEquals("buy bread\ncall mum", pasted.text)
        assertEquals(9, pasted.end)
    }

    @Test
    fun `a moving key stretches the selection from the anchor`() {
        val anchored = TextCursor(text, 4)
        val toLineEnd = anchored.extendedBy { it.wordRight() }
        assertEquals("milk", toLineEnd.selected)
        val nextLine = toLineEnd.extendedBy { it.down() }
        assertEquals(4, nextLine.start)
        assertEquals("milk\ncall mum", nextLine.selected)
        val back = nextLine.extendedBy { it.wordLeft() }
        assertEquals("milk\ncall ", back.selected)
    }

    @Test
    fun `stretching back past the anchor selects the other way`() {
        val back = TextCursor(text, 4).extendedBy { it.wordLeft() }
        assertEquals(4, back.start)
        assertEquals(0, back.end)
        assertEquals("buy ", back.selected)
    }
}
