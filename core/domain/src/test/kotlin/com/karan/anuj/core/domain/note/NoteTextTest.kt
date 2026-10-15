package com.karan.anuj.core.domain.note

import com.karan.anuj.core.domain.note.NoteText.CheckItem
import com.karan.anuj.core.domain.note.NoteText.LinePrefix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {

    @Test
    fun `a checklist is read, and written with the ticked items last`() {
        val text = "- [x] milk\n- [ ] bread\n- [ ] eggs"
        assertTrue(NoteText.isChecklist(text))
        assertEquals(listOf(CheckItem("milk", true), CheckItem("bread", false), CheckItem("eggs", false)), NoteText.items(text))
        assertEquals("- [ ] bread\n- [ ] eggs\n- [x] milk", NoteText.write(NoteText.items(text)))
        assertFalse(NoteText.isChecklist("milk\n- [ ] bread"))
    }

    @Test
    fun `turning a note into a checklist and back keeps the words`() {
        val list = NoteText.toChecklist("milk\n\n- bread\n2. eggs")
        assertEquals("- [ ] milk\n- [ ] bread\n- [ ] eggs", list)
        assertEquals("milk\nbread\neggs", NoteText.fromChecklist(list))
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
