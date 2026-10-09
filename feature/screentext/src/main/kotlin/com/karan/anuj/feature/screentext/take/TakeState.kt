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
import kotlin.math.max
import kotlin.math.min

/** One of the two handles that mark where a run of selected words starts and where it ends. */
internal enum class Handle { START, END }

/** What is selected on the screen picture. */
internal sealed interface Picked {
    /** Nothing yet: the picture is shown and waits for a tap or a drag. */
    data object Nothing : Picked

    /** A box the user drew; the words inside it are taken. */
    data class Framed(val box: Box) : Picked

    /** A run of words in reading order, between two handles, as places in the list of every word on the screen. */
    data class Run(val range: IntRange) : Picked
}

/** What a finger that has come down is holding, and what moving it does. */
private sealed interface Hold {
    fun TakeState.move(dx: Float, dy: Float, smallest: Float)

    data class OfCorner(val corner: Corner) : Hold {
        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) = reshape {
            it.dragged(corner, dx, dy, screen, smallest)
        }
    }

    data object OfWhole : Hold {
        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) = reshape { it.moved(dx, dy, screen) }
    }

    /** A new box being drawn: it runs from where the finger came down to where it is now. */
    class Drawing(private val fromX: Float, private val fromY: Float) : Hold {
        private var toX = fromX
        private var toY = fromY

        override fun TakeState.move(dx: Float, dy: Float, smallest: Float) {
            toX = (toX + dx).coerceIn(screen.left, screen.right)
            toY = (toY + dy).coerceIn(screen.top, screen.bottom)
            pick(Picked.Framed(Box(min(fromX, toX), min(fromY, toY), max(fromX, toX), max(fromY, toY))))
        }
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
 * Everything shown over another app's screen, from the moment the assistant
 * is called until it closes. All positions are in the screen's own pixels.
 */
@Stable
internal class TakeState {

    var picture by mutableStateOf<ImageBitmap?>(null)
        private set
    var screen by mutableStateOf(Box(0f, 0f, 0f, 0f))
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
    private var hold by mutableStateOf<Hold?>(null)

    /** True while a finger is moving a box or a handle; the small menu steps aside for that long. */
    val dragging: Boolean get() = hold != null

    var picked by mutableStateOf<Picked>(Picked.Nothing)
        private set

    /** Every word on the screen, in reading order. Any of them can be tapped. */
    val words: List<TextWord> by derivedStateOf { text.words(screen) }

    /** The words that will be taken. */
    val chosen: List<TextWord> by derivedStateOf {
        when (val now = picked) {
            Picked.Nothing -> emptyList()
            is Picked.Framed -> text.words(now.box)
            is Picked.Run -> words.subList(now.range.first.coerceAtMost(words.size), (now.range.last + 1).coerceAtMost(words.size))
        }
    }

    /** The box round whatever is selected, for placing the menu beside it. Null when nothing is. */
    val selectionBounds: Box? by derivedStateOf {
        when (val now = picked) {
            Picked.Nothing -> null
            is Picked.Framed -> now.box
            is Picked.Run -> chosen.takeIf { it.isNotEmpty() }?.let { run ->
                Box(run.minOf { it.box.left }, run.minOf { it.box.top }, run.maxOf { it.box.right }, run.maxOf { it.box.bottom })
            }
        }
    }

    fun taken(): TakenText = TakenText(chosen.joined(), source)

    /** A fresh start for a new call of the assistant. */
    fun begin(screen: Box, answersExpected: Int) {
        clear()
        this.screen = screen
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

    /** The words are a different list once the picture has been read, so a run picked in the old list means nothing now. */
    fun pictureAnswered(lines: List<TextLine>) {
        text = text.copy(fromPicture = lines)
        if (picked is Picked.Run) picked = Picked.Nothing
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
        picked = Picked.Nothing
        hold = null
        said = null
        awaited = 0
    }

    fun pick(what: Picked) {
        picked = what
    }

    fun pickEverything() = pick(Picked.Framed(screen))

    /** Changes the drawn box, when there is one. */
    fun reshape(change: (Box) -> Box) {
        val framed = picked as? Picked.Framed ?: return
        picked = Picked.Framed(change(framed.box))
    }

    /**
     * A tap on a word, anywhere on the screen, selects that word and brings
     * up the two handles. A tap on anything else lets go of the selection.
     */
    fun tapAt(x: Float, y: Float) {
        val index = words.indexOfLast { it.box.contains(x, y) }
        picked = if (index >= 0) Picked.Run(index..index) else Picked.Nothing
    }

    /** Where a handle's stem meets the text: the outer edge of the first or last word of the run, at its foot. */
    fun footOf(handle: Handle): Pair<Float, Float>? {
        if (picked !is Picked.Run) return null
        val word = endWord(handle) ?: return null
        return (if (handle == Handle.START) word.box.left else word.box.right) to word.box.bottom
    }

    fun heightAt(handle: Handle): Float = endWord(handle)?.box?.height ?: 0f

    private fun endWord(handle: Handle): TextWord? = if (handle == Handle.START) chosen.firstOrNull() else chosen.lastOrNull()

    /**
     * A finger came down at ([x], [y]) and started to move. It takes hold
     * of a handle when one is within [reach], since they are the smallest
     * things to hit; then of a corner of the drawn box; then of the box
     * itself when inside it. Anywhere else it starts drawing a new box.
     *
     * @param handleDrop how far under the text the middle of a handle's knob is drawn
     */
    fun grab(x: Float, y: Float, reach: Float, handleDrop: Float) {
        val handle = Handle.entries
            .mapNotNull { handle -> footOf(handle)?.let { (footX, footY) -> Triple(handle, footX, footY) } }
            .minByOrNull { (_, footX, footY) -> hypot(x - footX, y - (footY + handleDrop)) }
            ?.takeIf { (_, footX, footY) -> hypot(x - footX, y - (footY + handleDrop)) <= reach }
        val box = (picked as? Picked.Framed)?.box
        val corner = box?.let { framed -> Corner.entries.minBy {
            framed.distanceTo(it, x, y)
        }.takeIf { framed.distanceTo(it, x, y) <= reach } }
        hold = when {
            handle != null -> Hold.OfHandle(handle.first, handle.second, handle.third - heightAt(handle.first) / 2)
            corner != null -> Hold.OfCorner(corner)
            box != null && box.contains(x, y) -> Hold.OfWhole
            else -> Hold.Drawing(x, y)
        }
    }

    fun drag(dx: Float, dy: Float, smallest: Float) {
        hold?.run { move(dx, dy, smallest) }
    }

    fun release() {
        hold = null
    }

    /** Moves one end of the run to the word at ([x], [y]); an end cannot pass the other one. */
    fun stretch(handle: Handle, x: Float, y: Float) {
        val range = (picked as? Picked.Run)?.range ?: return
        val index = words.nearestTo(x, y) ?: return
        picked = Picked.Run(
            when (handle) {
                Handle.START -> index.coerceAtMost(range.last)..range.last
                Handle.END -> range.first..index.coerceAtLeast(range.first)
            },
        )
    }

    private fun Box.distanceTo(corner: Corner, x: Float, y: Float): Float =
        hypot(x - if (corner.isLeft) left else right, y - if (corner.isTop) top else bottom)
}
