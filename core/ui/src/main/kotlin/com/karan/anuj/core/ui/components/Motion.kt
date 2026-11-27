package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * A clock for a page's opening: it runs from 0 to [TOTAL_MILLIS] each time
 * the page is shown, and every part of the page reads it to know when its
 * own moment comes. One clock for the whole page keeps the parts in step,
 * and a part that is scrolled into view later finds it finished and simply
 * appears, so scrolling never replays the opening.
 */
@Composable
fun rememberEntrance(): Animatable<Float, *> {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(TOTAL_MILLIS, tween(TOTAL_MILLIS.toInt(), easing = LinearEasing)) }
    return clock
}

/**
 * Makes a part of the page rise into place when the page opens: it fades
 * in while sliding up from below and settles with a small overshoot, each
 * part a moment after the one before it, so the page is built in front of
 * the eyes in the order it reads.
 *
 * @param order the part's place in the page, from the top
 */
fun Modifier.riseIn(order: Int, clock: Animatable<Float, *>): Modifier = graphicsLayer {
    val local = ((clock.value - order * STAGGER_MILLIS) / RISE_MILLIS).coerceIn(0f, 1f)
    /** Ease out with a slight overshoot, so a card lands and settles and does not just stop. */
    val back = local - 1f
    val eased = 1f + OVERSHOOT_TENSION * 1.1f * back * back * back + OVERSHOOT_TENSION * back * back
    alpha = (local * FADE_SPEED).coerceIn(0f, 1f)
    translationY = (1f - eased) * RISE_DISTANCE.dp.toPx()
    val grow = 0.94f + 0.06f * eased
    scaleX = grow
    scaleY = grow
}

private const val TOTAL_MILLIS = 1_600f
private const val STAGGER_MILLIS = 90f
private const val RISE_MILLIS = 520f
private const val RISE_DISTANCE = 40
private const val FADE_SPEED = 1.8f
private const val OVERSHOOT_TENSION = 1.5f
