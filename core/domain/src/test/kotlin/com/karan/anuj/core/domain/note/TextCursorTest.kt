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
    fun `start and end stay on the line the cursor is on`() {
        assertEquals(9, TextCursor(text, 12).lineStart().end)
        assertEquals(8, TextCursor(text, 2).lineEnd().end)
        assertEquals(text.length, TextCursor(text, 12).lineEnd().end)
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
}
