package com.karan.anuj.feature.screentext.take

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.karan.anuj.core.domain.screentext.Box
import com.karan.anuj.core.domain.screentext.ClipSource
import com.karan.anuj.core.domain.screentext.Corner
import com.karan.anuj.core.domain.screentext.ScreenText
import com.karan.anuj.core.domain.screentext.TakenText
import com.karan.anuj.core.domain.screentext.TextLine
import com.karan.anuj.core.domain.screentext.TextWord
import com.karan.anuj.core.domain.screentext.joined
import com.karan.anuj.core.domain.screentext.nearestTo
import kotlin.math.hypot

/** Where a new frame sits on the screen, as shares of its width and height: wide, and around the middle. */
private const val FRAME_SIDE = 0.08f
private const val FRAME_TOP = 0.3f
private const val FRAME_BOTTOM = 0.6f

/** One of the two handles that mark where the selected part starts and where it ends. */
internal enum class Handle { START, END }

/** What a finger that has come down is holding, and what moving it does. */
private sealed interface Hold {
    fun TakeState.move(dx: Float, dy: Float, smallest: Float)

    data class OfCorner(val corner: Corner) : Hold {
        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) = reframe(frame.dragged(corner, dx, dy, screen, smallest))
    }

    data object OfWhole : Hold {
        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) = reframe(frame.moved(dx, dy, screen))
    }

    /**
     * A handle hangs under its word, so the finger on it is below the text.
     * [x] and [y] follow the point on the text the handle stands for, not
     * the finger, so the word picked is the one the handle is seen to be at.
     */
    class OfHandle(val handle: Handle, var x: Float, var y: Float) : Hold {
        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) {
            x += dx
            y += dy
            stretch(handle, x, y)
        }
    }
}

/**
 * Everything the frame over another app's screen is showing, from the moment
 * the assistant is called until it closes. All positions are in the screen's
 * own pixels.
 */
@Stable
internal class TakeState {

    var picture by mutableStateOf<ImageBitmap?>(null)
        private set
    var screen by mutableStateOf(Box(0f, 0f, 0f, 0f))
        private set
    var frame by mutableStateOf(Box(0f, 0f, 0f, 0f))
        private set

    /** How many of the phone's two answers (the app's own text, the picture) are still on their way. */
    private var awaited by mutableStateOf(0)
    val reading: Boolean get() = awaited > 0

    /** False when the phone gave neither text nor a picture, which is what a protected screen looks like. */
    var shared by mutableStateOf(true)
        private set

    /** What the last button pressed has to say ("Copied"), until it is cleared. */
    var said by mutableStateOf<Int?>(null)

    private var text by mutableStateOf(ScreenText())
    private var source = ClipSource()
    private var hold: Hold? = null

    /** Every word inside the frame, in reading order. */
    val words: List<TextWord> by derivedStateOf { text.words(frame) }

    /**
     * The part of [words] the user has narrowed the selection to, as places
     * in that list. Null until a word is tapped: everything inside the frame
     * is selected then.
     */
    var part by mutableStateOf<IntRange?>(null)
        private set

    /** The words that will be taken. */
    val chosen: List<TextWord> by derivedStateOf {
        val range = part
        if (range == null) words else words.subList(range.first.coerceAtMost(words.size), (range.last + 1).coerceAtMost(words.size))
    }

    fun taken(): TakenText = TakenText(chosen.joined(), source)

    /** A fresh start for a new call of the assistant. */
    fun begin(screen: Box, answersExpected: Int) {
        clear()
        this.screen = screen
        frame = startingFrame(screen)
        awaited = answersExpected
        shared = answersExpected > 0
    }

    fun appAnswered(lines: List<TextLine>, from: ClipSource) {
        text = text.copy(fromApp = lines)
        source = from
        answered()
    }

    /** @param height how tall the picture is once scaled to the screen's width, which is the true height of the screen */
    fun pictureArrived(picture: ImageBitmap, height: Float) {
        this.picture = picture
        screen = screen.copy(bottom = height)
    }

    fun pictureAnswered(lines: List<TextLine>) {
        text = text.copy(fromPicture = lines)
        part = null
        answered()
    }

    private fun answered() {
        awaited = (awaited - 1).coerceAtLeast(0)
        if (awaited == 0) shared = picture != null || text.fromApp.isNotEmpty()
    }

    fun clear() {
        picture = null
        text = ScreenText()
        source = ClipSource()
        part = null
        hold = null
        said = null
        awaited = 0
    }

    fun frameWholeScreen() = reframe(screen)

    /** A changed frame holds different words, so a part picked in the old one means nothing in the new. */
    fun reframe(to: Box) {
        frame = to
        part = null
    }

    /**
     * A tap on a word narrows the selection to that word and brings up the
     * two handles. A tap anywhere else goes back to everything in the frame.
     */
    fun tapAt(x: Float, y: Float) {
        val index = words.indexOfLast { it.box.contains(x, y) }
        part = if (index >= 0) index..index else null
    }

    /** Where a handle's stem meets the text: the outer edge of the first or last selected word, at its foot. */
    fun footOf(handle: Handle): Pair<Float, Float>? {
        if (part == null) return null
        val word = (if (handle == Handle.START) chosen.firstOrNull() else chosen.lastOrNull()) ?: return null
        return (if (handle == Handle.START) word.box.left else word.box.right) to word.box.bottom
    }

    /**
     * A finger came down at ([x], [y]). It takes hold of a handle when one
     * is within [reach], since they are the smallest things to hit; then of
     * the nearest corner; then, when inside the frame, of the whole frame.
     *
     * @param handleDrop how far under the text the middle of a handle's knob is drawn
     */
    fun grab(x: Float, y: Float, reach: Float, handleDrop: Float) {
        val handle = Handle.entries
            .mapNotNull { handle -> footOf(handle)?.let { (footX, footY) -> Triple(handle, footX, footY) } }
            .minByOrNull { (_, footX, footY) -> hypot(x - footX, y - (footY + handleDrop)) }
            ?.takeIf { (_, footX, footY) -> hypot(x - footX, y - (footY + handleDrop)) <= reach }
        val nearest = Corner.entries.minBy { it.distanceTo(x, y) }
        hold = when {
            handle != null -> Hold.OfHandle(handle.first, handle.second, handle.third - middleOfWordAbove(handle.first))
            nearest.distanceTo(x, y) <= reach -> Hold.OfCorner(nearest)
            frame.contains(x, y) -> Hold.OfWhole
            else -> null
        }
    }

    fun drag(dx: Float, dy: Float, smallest: Float) {
        hold?.run { move(dx, dy, smallest) }
    }

    fun release() {
        hold = null
    }

    /** Moves one end of the selected part to the word at ([x], [y]); an end cannot pass the other one. */
    fun stretch(handle: Handle, x: Float, y: Float) {
        val range = part ?: return
        val index = words.nearestTo(x, y) ?: return
        part = when (handle) {
            Handle.START -> index.coerceAtMost(range.last)..range.last
            Handle.END -> range.first..index.coerceAtLeast(range.first)
        }
    }

    private fun middleOfWordAbove(handle: Handle): Float {
        val word = (if (handle == Handle.START) chosen.firstOrNull() else chosen.lastOrNull()) ?: return 0f
        return word.box.height / 2
    }

    private fun Corner.distanceTo(x: Float, y: Float): Float =
        hypot(x - if (isLeft) frame.left else frame.right, y - if (isTop) frame.top else frame.bottom)

    private fun startingFrame(screen: Box) = Box(
        left = screen.width * FRAME_SIDE,
        top = screen.height * FRAME_TOP,
        right = screen.width * (1 - FRAME_SIDE),
        bottom = screen.height * FRAME_BOTTOM,
    )
}
