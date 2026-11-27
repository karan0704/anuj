package com.karan.anuj.core.ui.components

import com.karan.anuj.core.ui.theme.accentGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val SheetEdge: Dp = 20.dp
private val HandleWidth: Dp = 36.dp
private val HandleHeight: Dp = 4.dp

/** A sheet let go this far down, as a share of its own height, closes; less than that and it springs back up, so a small drag never closes it by accident. */
private const val CLOSES_PAST = 0.4f

/** A pull down is followed at this share of the finger, so the sheet feels held and a tiny drag moves it only a little. */
private const val PULL_DOWN = 0.6f

/** A flick down at least this fast, in pixels a second, closes the sheet from wherever it is; a light flick only bounces it. */
private const val CLOSING_FLICK = 2_200f

/** How small a sheet starts as it rises, before it grows to its full size. */
private const val RISE_SCALE = 0.94f

/** How dark the shade behind a fully open sheet is; it lightens as the sheet goes down. */
private const val SHADE_ALPHA = 0.4f

/** How much of a pull is followed once the sheet is already fully up, so it gives a little and no more. */
private const val PULL_PAST_TOP = 0.25f

/**
 * The sheet moves on a spring that takes over the speed the finger left it
 * with, so it carries on from a flick and comes softly to rest. A movement
 * of a fixed length starts again from a standstill whatever the finger was
 * doing, which is felt as the sheet being stiff.
 */
private val SheetSpring = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium, visibilityThreshold = 1f)

/** A sheet let go before it closes comes back with a small bounce, so it is seen to be held in place. */
private val BounceSpring = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 1f)

/**
 * Going away is quick, about 150 to 200 ms, and has no bounce at the end:
 * nothing is left on the screen to bounce. A slow close is felt as the
 * whole app being slow.
 */
private val LeavingSpring = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = LEAVING_STIFFNESS, visibilityThreshold = 1f)
private const val LEAVING_STIFFNESS = 3_000f

/**
 * Where the sheet is, and the ways it moves. [down] is how far the sheet
 * sits below its resting place, in pixels: 0 when fully up, its own height
 * when out of sight, and a little below 0 while it is pulled past the top.
 */
private class SheetMotion(startDown: Float, private val scope: CoroutineScope, private val onGone: () -> Unit) {
    val down = Animatable(startDown)
    var height = 0

    /** Where the sheet rests when it has two heights: this far down shows its first part; 0 is fully up. */
    var halfway = 0f

    fun drag(delta: Float) {
        val pastTop = down.value <= 0f && delta < 0f
        val pullingDown = delta > 0f && down.value >= halfway
        scope.launch { down.snapTo(down.value + delta * if (pastTop) PULL_PAST_TOP else if (pullingDown) PULL_DOWN else 1f) }
    }

    fun release(speed: Float) {
        val closes = height > 0 && (speed > CLOSING_FLICK || down.value > halfway + (height - halfway) * CLOSES_PAST)
        /** With two heights it comes to rest at whichever is nearer, or fully up after a flick upwards. */
        val rest = if (halfway > 0f && down.value > halfway / 2 && speed > -CLOSING_FLICK) halfway else 0f
        scope.launch { if (closes) leave(speed) else down.animateTo(rest, BounceSpring, initialVelocity = speed) }
    }

    fun close() {
        scope.launch { leave(0f) }
    }

    private suspend fun leave(speed: Float) {
        down.animateTo(height.toFloat().coerceAtLeast(down.value), LeavingSpring, initialVelocity = speed)
        onGone()
    }

    /**
     * What lets a list inside the sheet and the sheet itself be moved by one
     * finger: the list scrolls while it can, and what it cannot use moves the
     * sheet. A sheet already pulled down is put back before the list scrolls.
     */
    val withContent = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (down.value <= 0f || available.y >= 0f) return Offset.Zero
            drag(available.y.coerceAtLeast(-down.value))
            return Offset(0f, available.y)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
            drag(available.y)
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (down.value == 0f) return Velocity.Zero
            release(available.y)
            return available
        }
    }
}

/**
 * The sheet that slides up from the bottom for any short input or choice,
 * used instead of a full-screen form so the action stays under the thumb.
 *
 * Every sheet is at least as tall as the thumb reaches (Display > Thumb
 * reach: its top sits where lists start), so short sheets all open to the
 * same height and the thumb finds their parts in the same place. A sheet
 * with two heights opens at that height and is pulled up for the rest.
 *
 * Its content scrolls when it is taller than the room there is, as with
 * the phone held sideways, so the last line can always be reached; a list
 * of its own inside it keeps to the thumb height and scrolls first.
 *
 * It opens fully in one motion (no half-open stop), closes on a swipe down,
 * a tap outside or the back button, and its content moves up with the
 * keyboard. It is the app's own and not the library's, because the
 * library's moves at a fixed pace that cannot be changed.
 */
@Composable
fun AnujBottomSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    twoHeights: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val screenPx = with(LocalDensity.current) { screen.toPx() }
    val thumbHeight = screen * (1f - LocalOneHand.current.reachFraction)
    val thumbPx = with(LocalDensity.current) { thumbHeight.toPx() }
    val motion = remember { SheetMotion(startDown = screenPx, scope = scope, onGone = onDismiss) }
    var measured by remember { mutableIntStateOf(0) }
    val colour = MaterialTheme.colorScheme.surfaceContainerLow

    /**
     * It rises once its height is known, from just out of sight and not from
     * the far end of the screen. The rise is started once only: a sheet whose
     * height changes while it is on its way up (the keyboard, a line that
     * appears) must finish rising, and starting again here would stop it
     * where it was, out of sight.
     */
    LaunchedEffect(Unit) {
        val first = snapshotFlow { measured }.first { it > 0 }
        /** A long sheet with two heights opens showing its first part, and is pulled up for the rest. */
        motion.halfway = if (twoHeights) (first - thumbPx).coerceAtLeast(0f) else 0f
        motion.down.snapTo(first.toFloat())
        motion.down.animateTo(motion.halfway, SheetSpring)
    }

    val shade = MaterialTheme.colorScheme.scrim
    Dialog(
        onDismissRequest = motion::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        /** The window's own shade cannot follow the sheet, so it is turned off and the sheet draws its own. */
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        /** The sheet is a window of its own, so a running tour draws over it from inside. */
        TourSheetLayer {
        Box(modifier = Modifier.fillMaxSize()) {
            /** Everything round the sheet closes it when tapped. Its shade lightens as the sheet is pulled down and goes with it. */
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val height = motion.height.takeIf { it > 0 } ?: return@drawBehind
                        val shown = (1f - motion.down.value / height).coerceIn(0f, 1f)
                        drawRect(shade.copy(alpha = SHADE_ALPHA * shown))
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = motion::close),
            )
            Surface(
                color = colour,
                shape = SheetShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .onSizeChanged {
                        measured = it.height
                        motion.height = it.height
                    }
                    .offset { IntOffset(0, motion.down.value.roundToInt()) }
                    /** While it rises it grows a little from the bottom middle, where the add button is, so it is seen to come from there. */
                    .graphicsLayer {
                        val height = motion.height.takeIf { it > 0 } ?: return@graphicsLayer
                        val risen = (1f - motion.down.value / height).coerceIn(0f, 1f)
                        val grow = RISE_SCALE + (1f - RISE_SCALE) * risen
                        scaleX = grow
                        scaleY = grow
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    /** Pulled past the top, the sheet would show a strip of the page under it; the strip is filled with the sheet's own colour. */
                    .drawBehind { drawRect(colour, topLeft = Offset(0f, size.height - 1f), size = Size(size.width, size.height)) }
                    .nestedScroll(motion.withContent)
                    .draggable(
                        state = rememberDraggableState(motion::drag),
                        orientation = Orientation.Vertical,
                        onDragStopped = { speed -> motion.release(speed) },
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState(), flingBehavior = rememberGlideFling())
                        .padding(horizontal = SheetEdge)
                        .padding(bottom = ScreenPadding),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = RowGap)
                            .size(HandleWidth, HandleHeight)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    /** A titled sheet opens with its title on a band of the app's gradient, as VanRakshak's sheets do. */
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = RowGap)
                                .clip(TitleBandShape)
                                .background(accentGradient())
                                .padding(horizontal = RowGap + TextGap, vertical = RowGap),
                        )
                    }
                    CompositionLocalProvider(LocalInSheet provides true) { content() }
                }
            }
        }
        }
    }
}

/** The rounded band a sheet's title sits on. */
private val TitleBandShape = RoundedCornerShape(16.dp)
