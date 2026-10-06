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
        val newLeft = if (corner.isLeft) (left + dx).coerceIn(within.left, right - smallest) else left
        val newRight = if (corner.isLeft) right else (right + dx).coerceIn(left + smallest, within.right)
        val newTop = if (corner.isTop) (top + dy).coerceIn(within.top, bottom - smallest) else top
        val newBottom = if (corner.isTop) bottom else (bottom + dy).coerceIn(top + smallest, within.bottom)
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

/** A piece of text and where on the screen it is. */
data class TextLine(val text: String, val box: Box)

/**
 * The text of one screen, from the two places it can come from.
 *
 * @property fromApp what the app on screen reported about itself: the exact
 * characters, but one rectangle for a whole paragraph
 * @property fromPicture what was read off the picture of the screen: one
 * rectangle per line, and the only source for text inside an image
 */
data class ScreenText(
    val fromApp: List<TextLine> = emptyList(),
    val fromPicture: List<TextLine> = emptyList(),
) {
    /**
     * The text inside [frame], top to bottom.
     *
     * A piece the app reported is used when most of it is inside, because
     * its characters are exact. Everything else comes from the picture: text
     * inside an image, and the lines of a paragraph the frame cuts through.
     */
    fun inside(frame: Box): List<TextLine> {
        val exact = fromApp.filter { it.box.shareInside(frame) >= MOSTLY }
        val read = fromPicture.filter { line ->
            line.box.shareInside(frame) >= MOSTLY && exact.none { line.box.shareInside(it.box) >= MOSTLY }
        }
        return (exact + read).sortedWith(compareBy({ it.box.top }, { it.box.left }))
    }

    private companion object {
        /** A piece counts as inside a rectangle when more than this share of it is. */
        const val MOSTLY = 0.6f
    }
}
