package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

/** How far in from the left edge a swipe must begin to count as going back; further in, a swipe belongs to the row under it. */
private val EdgeWidth: Dp = 28.dp

/** How much of the screen's width the finger must cross for letting go to mean "go back". */
private const val GO_BACK_AT = 0.3f

/** How small the screen gets, and how far it slides, at a full swipe: the look Android gives a back that is still being decided. */
private const val SHRINK = 0.1f
private const val SLIDE = 0.12f
private val PreviewCorner: Dp = 28.dp
private val BackMark: Dp = 44.dp

/**
 * Going back by a swipe from the left edge, with a preview. While the
 * finger moves, the screen in front shrinks a little, slides after the
 * finger and rounds its corners, and a back arrow comes in at the edge, so
 * it is seen that letting go will leave this screen. Letting go past
 * [GO_BACK_AT] goes back; letting go sooner puts the screen back as it was.
 *
 * The swipe is taken before anything inside the screen sees it, but only
 * when it begins at the very edge, so a row that is swiped to finish a
 * task still gets every swipe that begins on the row.
 *
 * @param enabled false on a screen that has nowhere to go back to, such as a tab
 * @param fromAnywhere true on a screen with nothing of its own to swipe sideways, such as a note: a swipe
 * right that begins anywhere goes back, after the screen's own parts (a text selection handle) have had
 * the chance to take it
 */
@Composable
fun SwipeBack(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    fromAnywhere: Boolean = false,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val back by rememberUpdatedState(onBack)

    /** From the edge the swipe is taken before anything inside sees it; from anywhere, only what nothing inside took. */
    val pass = if (fromAnywhere) PointerEventPass.Main else PointerEventPass.Initial

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(enabled, fromAnywhere) {
                if (!enabled) return@pointerInput
                val edge = EdgeWidth.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
                    if (!fromAnywhere && down.position.x > edge) return@awaitEachGesture
                    var dragged = 0f
                    var taken = false
                    while (true) {
                        val change = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!taken && change.isConsumed) break
                        val moved = change.positionChange()
                        dragged += moved.x
                        /** It becomes a back swipe once it has clearly moved sideways; an up-and-down drag at the edge is still a scroll. */
                        if (!taken && dragged > viewConfiguration.touchSlop && abs(moved.x) > abs(moved.y)) taken = true
                        if (taken) {
                            change.consume()
                            val share = (dragged / size.width).coerceIn(0f, 1f)
                            scope.launch { progress.snapTo(share) }
                        }
                    }
                    if (taken) {
                        scope.launch {
                            if (progress.value >= GO_BACK_AT) {
                                back()
                                progress.snapTo(0f)
                            } else {
                                progress.animateTo(0f, spring())
                            }
                        }
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val share = progress.value
                    val scale = 1f - SHRINK * share
                    scaleX = scale
                    scaleY = scale
                    translationX = share * size.width * SLIDE
                    shape = RoundedCornerShape(PreviewCorner * share)
                    clip = share > 0f
                },
        ) { content() }
        /** The arrow grows in with the swipe and is full once letting go would go back. */
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = ChipSpacing)
                .graphicsLayer {
                    val shown = (progress.value / GO_BACK_AT).coerceIn(0f, 1f)
                    alpha = shown
                    scaleX = shown
                    scaleY = shown
                }
                .size(BackMark)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
