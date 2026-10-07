package com.karan.anuj.core.domain.screentext

import kotlin.math.max
import kotlin.math.min

/** A rectangle on the screen, in the screen's own pixels. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {

    val width: Float get() = right - left
    val height: Float get() = bottom - top
    private val area: Float get() = max(width, 0f) * max(height, 0f)

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom

    /** How much of this rectangle lies inside [other], from 0 (none of it) to 1 (all of it). */
    fun shareInside(other: Box): Float {
        if (area == 0f) return 0f
        val shared = Box(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))
        return shared.area / area
    }

    /**
     * This rectangle after [corner] was dragged by ([dx], [dy]). The opposite
     * corner stays where it is, the rectangle stays inside [within], and it
     * never gets smaller than [smallest] on a side, so its corners can always
     * be taken hold of again.
     */
    fun dragged(corner: Corner, dx: Float, dy: Float, within: Box, smallest: Float): Box {
        val newLeft = if (corner.isLeft) (left + dx).coerceIn(within.left, max(within.left, right - smallest)) else left
        val newRight = if (corner.isLeft) right else (right + dx).coerceIn(min(left + smallest, within.right), within.right)
        val newTop = if (corner.isTop) (top + dy).coerceIn(within.top, max(within.top, bottom - smallest)) else top
        val newBottom = if (corner.isTop) bottom else (bottom + dy).coerceIn(min(top + smallest, within.bottom), within.bottom)
        return Box(newLeft, newTop, newRight, newBottom)
    }

    /** This rectangle moved by ([dx], [dy]) without changing size, stopped at the edges of [within]. */
    fun moved(dx: Float, dy: Float, within: Box): Box {
        val byX = dx.coerceIn(within.left - left, max(within.right - right, within.left - left))
        val byY = dy.coerceIn(within.top - top, max(within.bottom - bottom, within.top - top))
        return Box(left + byX, top + byY, right + byX, bottom + byY)
    }
}

enum class Corner(val isLeft: Boolean, val isTop: Boolean) {
    TOP_LEFT(isLeft = true, isTop = true),
    TOP_RIGHT(isLeft = false, isTop = true),
    BOTTOM_LEFT(isLeft = true, isTop = false),
    BOTTOM_RIGHT(isLeft = false, isTop = false),
}

/** One word and where on the screen it is. */
data class TextPart(val text: String, val box: Box)

/**
 * A run of text and where on the screen it is.
 *
 * @property words its words with a rectangle each, when whoever found the
 * text could tell; empty when only the rectangle of the whole run is known
 */
data class TextLine(val text: String, val box: Box, val words: List<TextPart> = emptyList()) {

    /**
     * The words with a rectangle each. When they were not given, the run's
     * rectangle is shared out along its width by how long each word is,
     * which is right for one line of text and a fair guess for more.
     */
    fun parts(): List<TextPart> {
        if (words.isNotEmpty()) return words
        val pieces = text.split(WHITESPACE).filter { it.isNotEmpty() }
        val letters = pieces.sumOf { it.length } + pieces.size - 1
        if (letters <= 0) return emptyList()
        var lettersBefore = 0
        return pieces.map { piece ->
            val left = box.left + box.width * lettersBefore / letters
            val right = box.left + box.width * (lettersBefore + piece.length) / letters
            lettersBefore += piece.length + 1
            TextPart(piece, Box(left, box.top, right, box.bottom))
        }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

/**
 * A word that can be selected.
 *
 * @property line which line of the screen it is on, counted from the top,
 * so that selected words can be put back together with their line breaks
 */
data class TextWord(val text: String, val box: Box, val line: Int)

/**
 * The text of one screen, from the two places it can come from.
 *
 * @property fromApp what the app on screen reported about itself: one
 * rectangle for a whole paragraph, and nothing for text inside an image
 * @property fromPicture what was read off the picture of the screen: every
 * word of every line with its own rectangle
 */
data class ScreenText(
    val fromApp: List<TextLine> = emptyList(),
    val fromPicture: List<TextLine> = emptyList(),
) {
    /**
     * The words inside [frame], in reading order.
     *
     * Selecting word by word needs to know where each word is, and only the
     * picture gives that, so the picture is used whenever it was read. The
     * app's own report is the fallback for a screen whose picture the phone
     * would not hand over.
     */
    fun words(frame: Box): List<TextWord> {
        val lines = fromPicture.ifEmpty { fromApp }.sortedWith(compareBy({ it.box.top }, { it.box.left }))
        return lines.flatMapIndexed { index, line ->
            line.parts().filter { it.box.shareInside(frame) >= MOSTLY }.map { TextWord(it.text, it.box, index) }
        }
    }

    private companion object {
        /** A word counts as inside a rectangle when more than this share of it is. */
        const val MOSTLY = 0.6f
    }
}

/** The words as one piece of text: a space between words of a line, a new line where the line changes. */
fun List<TextWord>.joined(): String = buildString {
    this@joined.forEachIndexed { index, word ->
        if (index > 0) append(if (word.line == this@joined[index - 1].line) ' ' else '\n')
        append(word.text)
    }
}

/**
 * Which word a finger at ([x], [y]) means: the one it is on, or failing that
 * the nearest. Being a line off counts for more than being a word off, so a
 * finger dragged along under a line stays on that line.
 *
 * @return the word's place in the list, or null when there are no words
 */
fun List<TextWord>.nearestTo(x: Float, y: Float): Int? {
    if (isEmpty()) return null
    return indices.minBy { index ->
        val box = this[index].box
        val sideways = max(max(box.left - x, x - box.right), 0f)
        val upOrDown = max(max(box.top - y, y - box.bottom), 0f)
        sideways + upOrDown * LINE_WEIGHT
    }
}

private const val LINE_WEIGHT = 4f
