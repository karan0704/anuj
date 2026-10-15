package com.karan.anuj.core.domain.note

import kotlin.math.max
import kotlin.math.min

/**
 * A piece of text being edited and where the cursor is in it. When [start]
 * and [end] differ, the characters between them are selected; [end] is the
 * side that moves.
 *
 * Every editing key is one function here that returns the text as it is
 * after the key, so the keys can be checked without a screen or a keyboard.
 */
data class TextCursor(val text: String, val start: Int, val end: Int = start) {

    private val from: Int get() = min(start, end)
    private val to: Int get() = max(start, end)
    val hasSelection: Boolean get() = start != end
    val selected: String get() = text.substring(from, to)

    private fun at(position: Int) = copy(start = position, end = position)

    /** One character back; with text selected, the cursor goes to the start of the selection instead. */
    fun left(): TextCursor = at(if (hasSelection) from else (end - 1).coerceAtLeast(0))

    fun right(): TextCursor = at(if (hasSelection) to else (end + 1).coerceAtMost(text.length))

    fun wordLeft(): TextCursor = at(wordStartBefore(from))

    fun wordRight(): TextCursor = at(wordEndAfter(to))

    /** How far along its line [position] is. */
    fun columnOf(position: Int): Int = position - (text.lastIndexOf('\n', position - 1) + 1)

    /**
     * To [goal] places along the line above, or its end when it is shorter;
     * on the first line, to the start. Keys pressed one after another pass
     * the same [goal], so going through a short line does not lose the
     * column, as in any editor.
     */
    fun up(goal: Int = columnOf(from)): TextCursor {
        val line = text.lastIndexOf('\n', from - 1) + 1
        if (line == 0) return at(0)
        val lineAbove = text.lastIndexOf('\n', line - 2) + 1
        return at(lineAbove + min(goal, line - 1 - lineAbove))
    }

    /** To [goal] places along the line below, or its end when it is shorter; on the last line, to the end. */
    fun down(goal: Int = columnOf(to)): TextCursor {
        val lineEnd = text.indexOf('\n', to)
        if (lineEnd < 0) return at(text.length)
        val lineBelow = lineEnd + 1
        val lineBelowEnd = text.indexOf('\n', lineBelow).takeIf { it >= 0 } ?: text.length
        return at(min(lineBelow + goal, lineBelowEnd))
    }

    /** To the very start of the text (Ctrl+Home). */
    fun textStart(): TextCursor = at(0)

    /** To the very end of the text (Ctrl+End). */
    fun textEnd(): TextCursor = at(text.length)

    /** The word the cursor is in or beside. */
    fun selectWord(): TextCursor {
        val wordStart = wordStartBefore(if (end < text.length && !text[end].isWhitespace()) end + 1 else end)
        return copy(start = wordStart, end = wordEndAfter(wordStart))
    }

    fun selectAll(): TextCursor = copy(start = 0, end = text.length)

    /**
     * Stretches the selection with a moving key: [start] stays where it is
     * (the anchor) and [end] goes where [move] would take a plain cursor
     * standing at [end]. This is the Select key's way of choosing several
     * words or lines.
     */
    fun extendedBy(move: (TextCursor) -> TextCursor): TextCursor = copy(end = move(TextCursor(text, end)).end)

    /** Removes the selection, or else the one character before the cursor. */
    fun deleteChar(): TextCursor = if (hasSelection) replaceSelection("") else removed(max(end - 1, 0), end)

    /** Removes the selection, or else everything back to the start of the word before the cursor. */
    fun deleteWord(): TextCursor = if (hasSelection) replaceSelection("") else removed(wordStartBefore(end), end)

    /** Puts [inserted] where the cursor is, in place of anything selected. */
    fun replaceSelection(inserted: String): TextCursor =
        TextCursor(text.substring(0, from) + inserted + text.substring(to), from + inserted.length)

    private fun removed(first: Int, last: Int) = TextCursor(text.removeRange(first, last), first)

    /** Skips back over any spaces, then over the word before them. */
    private fun wordStartBefore(position: Int): Int {
        var index = position
        while (index > 0 && text[index - 1].isWhitespace()) index--
        while (index > 0 && !text[index - 1].isWhitespace()) index--
        return index
    }

    /** Skips forward over any spaces, then over the word after them. */
    private fun wordEndAfter(position: Int): Int {
        var index = position
        while (index < text.length && text[index].isWhitespace()) index++
        while (index < text.length && !text[index].isWhitespace()) index++
        return index
    }
}
