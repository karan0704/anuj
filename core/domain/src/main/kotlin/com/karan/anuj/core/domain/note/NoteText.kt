package com.karan.anuj.core.domain.note

/**
 * The few marks a note's text may carry, kept as plain text so search,
 * sharing and backups read it as it is: `**bold**`, `_italic_`, `# ` for a
 * heading, `- ` for a list, `1. ` for a numbered list, and `- [ ] ` /
 * `- [x] ` for a line with a tick box. Every mark belongs to one line, so
 * a note may mix plain lines, lists and tick boxes.
 */
object NoteText {
    const val BOLD = "**"
    const val ITALIC = "_"
    const val HEADING = "# "
    const val BULLET = "- "
    private const val OPEN_BOX = "- [ ] "
    private const val TICKED_BOX = "- [x] "

    private val numbered = Regex("^(\\d+)\\. ")

    /** Whether [line] starts with a tick box, open or ticked. */
    fun isBoxLine(line: String): Boolean = line.startsWith(OPEN_BOX) || line.startsWith(TICKED_BOX)

    /** Whether [line] starts with a ticked box. */
    fun isTicked(line: String): Boolean = line.startsWith(TICKED_BOX)

    /** How many characters a tick box takes at the start of a line. */
    const val BOX_LENGTH = 6

    /**
     * Ticks the box of the line that starts at [lineStart], or clears it when
     * it is ticked. Nothing changes when that line has no box.
     */
    fun toggleBox(text: String, lineStart: Int): String {
        val line = text.substring(lineStart).substringBefore('\n')
        val replaced = when {
            line.startsWith(TICKED_BOX) -> OPEN_BOX
            line.startsWith(OPEN_BOX) -> TICKED_BOX
            else -> return text
        }
        return text.substring(0, lineStart) + replaced + text.substring(lineStart + BOX_LENGTH)
    }

    /** Where each line that starts with a tick box starts in [text], first to last. */
    fun boxLines(text: String): List<Int> {
        val starts = mutableListOf<Int>()
        var lineStart = 0
        text.split('\n').forEach { line ->
            if (isBoxLine(line)) starts += lineStart
            lineStart += line.length + 1
        }
        return starts
    }

    /**
     * Keeps a cursor out of a tick box's mark, which shows as one box: a
     * cursor that lands in it goes just after the box, or, when it was moving
     * left (from [previous]), to the end of the line above.
     */
    fun outOfBox(text: String, cursor: Int, previous: Int): Int {
        val lineStart = text.lastIndexOf('\n', cursor - 1) + 1
        if (cursor - lineStart >= BOX_LENGTH || !isBoxLine(text.substring(lineStart).substringBefore('\n'))) return cursor
        return if (cursor < previous && lineStart > 0 && previous <= lineStart + BOX_LENGTH) lineStart - 1 else lineStart + BOX_LENGTH
    }

    /**
     * A box is one thing on screen, so a single delete inside its mark takes
     * the whole box off the line, as backspace after a tick box does in every
     * notes app. Returns null when the deletion did not touch a box.
     *
     * @param before the text before the deletion
     * @param after the text with one character fewer
     * @param at where the cursor now is in [after]
     */
    fun deleteBox(before: String, after: String, at: Int): TextCursor? {
        if (after.length != before.length - 1 || at !in 0..after.length) return null
        if (before.substring(0, at) != after.substring(0, at) || before.substring(at + 1) != after.substring(at)) return null
        val lineStart = before.lastIndexOf('\n', at - 1) + 1
        val line = before.substring(lineStart).substringBefore('\n')
        if (!isBoxLine(line) || at - lineStart !in 0 until BOX_LENGTH) return null
        return TextCursor(before.substring(0, lineStart) + before.substring(lineStart + BOX_LENGTH), lineStart)
    }

    private fun withoutLineMark(line: String): String = when {
        line.startsWith(TICKED_BOX) -> line.removePrefix(TICKED_BOX)
        line.startsWith(OPEN_BOX) -> line.removePrefix(OPEN_BOX)
        line.startsWith(BULLET) -> line.removePrefix(BULLET)
        line.startsWith(HEADING) -> line.removePrefix(HEADING)
        else -> line.replaceFirst(numbered, "")
    }

    /**
     * Puts [mark] round the selection, or takes it off when it is already
     * there. With nothing selected, the pair is put in and the cursor goes
     * between them, so the next words are written in that style.
     */
    fun toggleWrap(cursor: TextCursor, mark: String): TextCursor {
        val from = minOf(cursor.start, cursor.end)
        val to = maxOf(cursor.start, cursor.end)
        val text = cursor.text
        val wrapped = from >= mark.length && to + mark.length <= text.length &&
            text.substring(from - mark.length, from) == mark && text.substring(to, to + mark.length) == mark
        if (wrapped) {
            val inner = text.substring(from, to)
            val result = text.substring(0, from - mark.length) + inner + text.substring(to + mark.length)
            return TextCursor(result, from - mark.length, to - mark.length)
        }
        val result = text.substring(0, from) + mark + text.substring(from, to) + mark + text.substring(to)
        return TextCursor(result, from + mark.length, to + mark.length)
    }

    /**
     * Gives every line the selection touches the mark [prefix] (a heading, a
     * list), or takes it off them all when they all have it. A numbered list
     * is numbered 1, 2, 3 down the lines. The cursor keeps its place in the words.
     */
    fun toggleLines(cursor: TextCursor, prefix: LinePrefix): TextCursor {
        val text = cursor.text
        val from = minOf(cursor.start, cursor.end)
        val to = maxOf(cursor.start, cursor.end)
        val firstLine = text.lastIndexOf('\n', from - 1) + 1
        val lastLineEnd = text.indexOf('\n', to).takeIf { it >= 0 } ?: text.length
        val lines = text.substring(firstLine, lastLineEnd).split('\n')
        val allHave = lines.all { prefix.on(it) }
        val changed = lines.mapIndexed { index, line ->
            val bare = if (prefix.on(line)) prefix.off(line) else withoutLineMark(line)
            if (allHave) bare else prefix.mark(index) + bare
        }
        val block = changed.joinToString("\n")
        val result = text.substring(0, firstLine) + block + text.substring(lastLineEnd)
        val shift = block.length - (lastLineEnd - firstLine)
        val firstShift = changed.first().length - lines.first().length
        return TextCursor(result, (from + firstShift).coerceIn(firstLine, result.length), (to + shift).coerceIn(firstLine, result.length))
    }

    /** A mark that starts a line. */
    enum class LinePrefix {
        HEADING_LINE, BULLET_LINE, NUMBERED_LINE, BOX_LINE;

        fun mark(index: Int): String = when (this) {
            HEADING_LINE -> HEADING
            BULLET_LINE -> BULLET
            NUMBERED_LINE -> "${index + 1}. "
            BOX_LINE -> OPEN_BOX
        }

        fun on(line: String): Boolean = when (this) {
            HEADING_LINE -> line.startsWith(HEADING)
            BULLET_LINE -> line.startsWith(BULLET) && !line.startsWith(OPEN_BOX) && !line.startsWith(TICKED_BOX)
            NUMBERED_LINE -> numbered.containsMatchIn(line)
            BOX_LINE -> isBoxLine(line)
        }

        fun off(line: String): String = when (this) {
            HEADING_LINE -> line.removePrefix(HEADING)
            BULLET_LINE -> line.removePrefix(BULLET)
            NUMBERED_LINE -> line.replaceFirst(numbered, "")
            BOX_LINE -> withoutLineMark(line)
        }
    }

    /**
     * What a new line should begin with after Enter, as in every editor: a
     * list goes on with its mark (and the next number); pressing Enter on a
     * list line with no words ends the list instead.
     *
     * @param before the text just before Enter was pressed
     * @param after the text with the new line in it
     * @param newLineAt where the new line's first character now is
     * @return the text to use, or null when nothing needs changing
     */
    fun continueList(before: String, after: String, newLineAt: Int): TextCursor? {
        if (after.length != before.length + 1 || newLineAt < 1 || after[newLineAt - 1] != '\n') return null
        val lineStart = after.lastIndexOf('\n', newLineAt - 2) + 1
        val line = after.substring(lineStart, newLineAt - 1)
        val mark = when {
            isBoxLine(line) -> OPEN_BOX
            line.startsWith(BULLET) && !line.startsWith(OPEN_BOX) && !line.startsWith(TICKED_BOX) -> BULLET
            numbered.containsMatchIn(line) -> numbered.find(line)!!.groupValues[1].toInt().let { "${it + 1}. " }
            else -> return null
        }
        val emptyItem = line == BULLET || line == OPEN_BOX || line == TICKED_BOX || numbered.find(line)?.value == line
        return if (emptyItem) {
            val result = after.substring(0, lineStart) + after.substring(newLineAt)
            TextCursor(result, lineStart)
        } else {
            val result = after.substring(0, newLineAt) + mark + after.substring(newLineAt)
            TextCursor(result, newLineAt + mark.length)
        }
    }

    /**
     * The note's words as a card shows them: the marks taken out, a tick
     * box shown as a box, so the card reads as written.
     */
    fun preview(text: String): String = text.lines().joinToString("\n") { line ->
        when {
            line.startsWith(TICKED_BOX) -> "☑ " + line.removePrefix(TICKED_BOX)
            line.startsWith(OPEN_BOX) -> "☐ " + line.removePrefix(OPEN_BOX)
            line.startsWith(HEADING) -> line.removePrefix(HEADING)
            line.startsWith(BULLET) -> "• " + line.removePrefix(BULLET)
            else -> line
        }.replace(BOLD, "").replace(Regex("(?<![\\w])_(.+?)_(?![\\w])"), "$1")
    }
}
