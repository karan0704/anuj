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
import kotlin.math.hypot

/** Where a new frame sits on the screen, as shares of its width and height: wide, and around the middle. */
private const val FRAME_SIDE = 0.08f
private const val FRAME_TOP = 0.3f
private const val FRAME_BOTTOM = 0.6f

/** What a finger that has come down on the frame is holding. */
private sealed interface Hold {
    fun apply(frame: Box, dx: Float, dy: Float, screen: Box, smallest: Float): Box

    data class OfCorner(val corner: Corner) : Hold {
        override fun apply(frame: Box, dx: Float, dy: Float, screen: Box, smallest: Float) =
            frame.dragged(corner, dx, dy, screen, smallest)
    }

    data object OfWhole : Hold {
        override fun apply(frame: Box, dx: Float, dy: Float, screen: Box, smallest: Float) = frame.moved(dx, dy, screen)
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

    private var text by mutableStateOf(ScreenText())
    private var source = ClipSource()
    private var leftOut by mutableStateOf(emptySet<TextLine>())
    private var hold: Hold? = null

    /** Every piece of text inside the frame, top to bottom. */
    val lines: List<TextLine> by derivedStateOf { text.inside(frame) }

    /** The pieces that will be taken: those inside the frame the user has not tapped away. */
    val chosen: List<TextLine> by derivedStateOf { lines.filterNot { it in leftOut } }

    fun isChosen(line: TextLine): Boolean = line !in leftOut

    fun taken(): TakenText = TakenText(chosen.joinToString("\n") { it.text }, source)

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
        leftOut = emptySet()
        hold = null
        awaited = 0
    }

    fun frameWholeScreen() {
        frame = screen
    }

    /** A tap on a piece of text leaves it out, and a second tap takes it back in. */
    fun toggleAt(x: Float, y: Float) {
        val line = lines.lastOrNull { it.box.contains(x, y) } ?: return
        leftOut = if (line in leftOut) leftOut - line else leftOut + line
    }

    /**
     * A finger came down at ([x], [y]). It takes hold of the nearest corner
     * when one is within [reach]; otherwise of the whole frame when it is
     * inside it; otherwise of nothing.
     */
    fun grab(x: Float, y: Float, reach: Float) {
        val nearest = Corner.entries.minBy { it.distanceTo(x, y) }
        hold = when {
            nearest.distanceTo(x, y) <= reach -> Hold.OfCorner(nearest)
            frame.contains(x, y) -> Hold.OfWhole
            else -> null
        }
    }

    fun drag(dx: Float, dy: Float, smallest: Float) {
        frame = hold?.apply(frame, dx, dy, screen, smallest) ?: return
    }

    fun release() {
        hold = null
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
