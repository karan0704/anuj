package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.note.NoteText.LinePrefix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {

    @Test
    fun `the tick-box key boxes only the cursor's line and takes the box off again`() {
        val text = "shopping\nmilk\nbread"
        val on = NoteText.toggleLines(TextCursor(text, 11), LinePrefix.BOX_LINE)
        assertEquals("shopping\n- [ ] milk\nbread", on.text)
        assertEquals(17, on.end)
        assertEquals(text, NoteText.toggleLines(on, LinePrefix.BOX_LINE).text)
    }

    @Test
    fun `the tick-box key boxes each selected line and swaps a list mark for the box`() {
        val text = "a\n- b\nc\nd"
        val on = NoteText.toggleLines(TextCursor(text, 2, 7), LinePrefix.BOX_LINE)
        assertEquals("a\n- [ ] b\n- [ ] c\nd", on.text)
    }

    @Test
    fun `a tap ticks one box and a second tap clears it`() {
        val text = "list\n- [ ] milk\n- [ ] bread"
        val ticked = NoteText.toggleBox(text, 16)
        assertEquals("list\n- [ ] milk\n- [x] bread", ticked)
        assertTrue(NoteText.isTicked("- [x] bread"))
        assertEquals(text, NoteText.toggleBox(ticked, 16))
        assertEquals(text, NoteText.toggleBox(text, 0))
    }

    @Test
    fun `enter on a box line starts a new box, and on an empty box ends the list`() {
        val before = "- [x] milk"
        val next = NoteText.continueList(before, "$before\n", before.length + 1)
        assertEquals("- [x] milk\n- [ ] ", next?.text)
        val ended = NoteText.continueList("- [x] milk\n- [ ] ", "- [x] milk\n- [ ] \n", 18)
        assertEquals("- [x] milk\n", ended?.text)
    }

    @Test
    fun `backspace just after a box takes the whole box off`() {
        val before = "a\n- [ ] milk"
        val after = "a\n- [ ]milk"
        val result = NoteText.deleteBox(before, after, 7)
        assertEquals("a\nmilk", result?.text)
        assertEquals(2, result?.end)
        assertNull(NoteText.deleteBox("a\n- [ ] milk", "a\n- [ ] mil", 11))
    }

    @Test
    fun `the cursor never rests inside a box's mark`() {
        val text = "a\n- [ ] milk"
        assertEquals(listOf(2), NoteText.boxLines(text))
        assertEquals(8, NoteText.outOfBox(text, 2, previous = 0))
        assertEquals(1, NoteText.outOfBox(text, 7, previous = 8))
        assertEquals(10, NoteText.outOfBox(text, 10, previous = 9))
        assertEquals(6, NoteText.outOfBox("- [ ] milk", 5, previous = 6))
    }

    @Test
    fun `bold goes round the selection and comes off again`() {
        val on = NoteText.toggleWrap(TextCursor("buy milk", 4, 8), NoteText.BOLD)
        assertEquals("buy **milk**", on.text)
        assertEquals("milk", on.selected)
        assertEquals("buy milk", NoteText.toggleWrap(on, NoteText.BOLD).text)
        val empty = NoteText.toggleWrap(TextCursor("ab", 1), NoteText.ITALIC)
        assertEquals("a__b", empty.text)
        assertEquals(2, empty.end)
    }

    @Test
    fun `a list mark goes on every selected line and comes off them all`() {
        val text = "milk\nbread"
        val bullets = NoteText.toggleLines(TextCursor(text, 0, text.length), LinePrefix.BULLET_LINE)
        assertEquals("- milk\n- bread", bullets.text)
        val numbered = NoteText.toggleLines(bullets, LinePrefix.NUMBERED_LINE)
        assertEquals("1. milk\n2. bread", numbered.text)
        assertEquals("milk\nbread", NoteText.toggleLines(numbered, LinePrefix.NUMBERED_LINE).text)
        assertEquals("# milk\nbread", NoteText.toggleLines(TextCursor(text, 2), LinePrefix.HEADING_LINE).text)
    }

    @Test
    fun `enter goes on with a list, and ends it on an empty item`() {
        val next = NoteText.continueList("- milk", "- milk\n", newLineAt = 7)
        assertEquals("- milk\n- ", next!!.text)
        assertEquals(9, next.end)
        assertEquals("1. a\n2. ", NoteText.continueList("1. a", "1. a\n", 5)!!.text)
        val ended = NoteText.continueList("- milk\n- ", "- milk\n- \n", 10)
        assertEquals("- milk\n", ended!!.text)
        assertNull(NoteText.continueList("plain", "plain\n", 6))
    }

    @Test
    fun `a card shows the words without the marks`() {
        assertEquals("☐ milk\n☑ bread", NoteText.preview("- [ ] milk\n- [x] bread"))
        assertEquals("Shop\n• **x**".replace("**", ""), NoteText.preview("# Shop\n- **x**"))
        assertEquals("a very good day", NoteText.preview("a _very_ good day"))
    }
}
