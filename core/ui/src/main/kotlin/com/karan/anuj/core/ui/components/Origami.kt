package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Folded-paper shapes for the garden look. Each is a few flat facets, a
 * light, a middle and a dark tone of one colour, the way a fold catches the
 * light; no outlines, so the edges stay sharp at any size. The shapes are
 * written in a 1 x 1 box and drawn at any size and turn.
 */

/** How light a facet is: the side of a fold towards the light, the middle, the side away from it. */
enum class Tone(val share: Float) { LIGHT(0.5f), MIDDLE(0.75f), DARK(1f) }

/** One flat face of a folded shape: its corners in the 1 x 1 box and its tone. */
class Facet(val tone: Tone, val corners: List<Offset>)

private fun f(tone: Tone, vararg xy: Float) = Facet(tone, xy.toList().chunked(2).map { Offset(it[0], it[1]) })

/** The folded shapes, each facing right with its base at the bottom. */
enum class Origami(val facets: List<Facet>) {
    CRANE(
        listOf(
            f(Tone.DARK, 0.52f, 0.52f, 0.68f, 0.50f, 0.84f, 0.06f),
            f(Tone.MIDDLE, 0.22f, 0.58f, 0.50f, 0.70f, 0.78f, 0.58f, 0.50f, 0.50f),
            f(Tone.DARK, 0.30f, 0.58f, 0.22f, 0.60f, 0.00f, 0.30f),
            f(Tone.LIGHT, 0.24f, 0.58f, 0.00f, 0.30f, 0.06f, 0.30f),
            f(Tone.LIGHT, 0.70f, 0.58f, 0.80f, 0.60f, 0.98f, 0.24f),
            f(Tone.DARK, 0.98f, 0.24f, 0.90f, 0.26f, 1.00f, 0.36f),
            f(Tone.LIGHT, 0.34f, 0.54f, 0.60f, 0.52f, 0.26f, 0.00f),
        ),
    ),
    LOTUS(
        listOf(
            f(Tone.DARK, 0.50f, 0.95f, 0.00f, 0.72f, 0.26f, 0.92f),
            f(Tone.DARK, 0.50f, 0.95f, 1.00f, 0.72f, 0.74f, 0.92f),
            f(Tone.MIDDLE, 0.50f, 0.95f, 0.16f, 0.62f, 0.06f, 0.20f),
            f(Tone.LIGHT, 0.50f, 0.95f, 0.06f, 0.20f, 0.36f, 0.48f),
            f(Tone.LIGHT, 0.50f, 0.95f, 0.84f, 0.62f, 0.94f, 0.20f),
            f(Tone.MIDDLE, 0.50f, 0.95f, 0.94f, 0.20f, 0.64f, 0.48f),
            f(Tone.LIGHT, 0.50f, 0.95f, 0.36f, 0.46f, 0.50f, 0.00f),
            f(Tone.DARK, 0.50f, 0.95f, 0.50f, 0.00f, 0.64f, 0.46f),
        ),
    ),
    LEAF(
        listOf(
            f(Tone.LIGHT, 0.00f, 0.50f, 0.45f, 0.18f, 1.00f, 0.50f),
            f(Tone.DARK, 0.00f, 0.50f, 1.00f, 0.50f, 0.45f, 0.82f),
        ),
    ),
    BOAT(
        listOf(
            f(Tone.DARK, 0.04f, 0.62f, 0.96f, 0.62f, 0.78f, 0.90f, 0.22f, 0.90f),
            f(Tone.LIGHT, 0.50f, 0.06f, 0.50f, 0.62f, 0.18f, 0.62f),
            f(Tone.MIDDLE, 0.50f, 0.06f, 0.82f, 0.62f, 0.50f, 0.62f),
        ),
    ),
    BUTTERFLY(
        listOf(
            f(Tone.LIGHT, 0.50f, 0.46f, 0.04f, 0.08f, 0.14f, 0.52f),
            f(Tone.DARK, 0.50f, 0.46f, 0.96f, 0.08f, 0.86f, 0.52f),
            f(Tone.MIDDLE, 0.50f, 0.50f, 0.14f, 0.56f, 0.26f, 0.92f),
            f(Tone.MIDDLE, 0.50f, 0.50f, 0.86f, 0.56f, 0.74f, 0.92f),
            f(Tone.DARK, 0.47f, 0.28f, 0.53f, 0.28f, 0.53f, 0.78f, 0.47f, 0.78f),
        ),
    ),
    FISH(
        listOf(
            f(Tone.LIGHT, 0.06f, 0.50f, 0.50f, 0.20f, 0.80f, 0.50f),
            f(Tone.DARK, 0.06f, 0.50f, 0.80f, 0.50f, 0.50f, 0.80f),
            f(Tone.MIDDLE, 0.80f, 0.50f, 1.00f, 0.26f, 1.00f, 0.74f),
        ),
    ),
    HEART(
        listOf(
            f(Tone.LIGHT, 0.50f, 0.92f, 0.04f, 0.44f, 0.10f, 0.16f, 0.30f, 0.08f, 0.50f, 0.28f),
            f(Tone.DARK, 0.50f, 0.92f, 0.50f, 0.28f, 0.70f, 0.08f, 0.90f, 0.16f, 0.96f, 0.44f),
        ),
    ),
    PLANE(
        listOf(
            f(Tone.LIGHT, 0.00f, 0.56f, 1.00f, 0.18f, 0.44f, 0.62f),
            f(Tone.DARK, 0.44f, 0.62f, 1.00f, 0.18f, 0.56f, 0.88f),
            f(Tone.MIDDLE, 0.44f, 0.62f, 0.56f, 0.88f, 0.42f, 0.76f),
        ),
    ),
    STAR(
        listOf(
            f(Tone.LIGHT, 0.50f, 0.50f, 0.50f, 0.00f, 0.38f, 0.38f),
            f(Tone.DARK, 0.50f, 0.50f, 0.62f, 0.38f, 0.50f, 0.00f),
            f(Tone.MIDDLE, 0.50f, 0.50f, 1.00f, 0.50f, 0.62f, 0.38f),
            f(Tone.LIGHT, 0.50f, 0.50f, 0.62f, 0.62f, 1.00f, 0.50f),
            f(Tone.DARK, 0.50f, 0.50f, 0.50f, 1.00f, 0.62f, 0.62f),
            f(Tone.MIDDLE, 0.50f, 0.50f, 0.38f, 0.62f, 0.50f, 1.00f),
            f(Tone.LIGHT, 0.50f, 0.50f, 0.00f, 0.50f, 0.38f, 0.62f),
            f(Tone.DARK, 0.50f, 0.50f, 0.38f, 0.38f, 0.00f, 0.50f),
        ),
    ),
}

/**
 * Draws [shape] in a square of [size] whose top left is [at], turned by
 * [turn] degrees about its centre, in tones of [colour]. [open] from 0 to 1
 * unfolds it from its base, for a shape that grows in.
 */
internal fun DrawScope.origami(shape: Origami, at: Offset, size: Float, colour: Color, turn: Float = 0f, mirror: Boolean = false, open: Float = 1f) {
    if (open <= 0f) return
    val centre = Offset(at.x + size / 2, at.y + size / 2)
    rotate(turn, pivot = centre) {
        shape.facets.forEach { facet ->
            val path = Path()
            facet.corners.forEachIndexed { index, corner ->
                val x = if (mirror) 1f - corner.x else corner.x
                /** Unfolding grows each corner out from the bottom middle. */
                val px = at.x + size * (0.5f + (x - 0.5f) * open)
                val py = at.y + size * (1f - (1f - corner.y) * open)
                if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, colour.copy(alpha = colour.alpha * facet.tone.share))
        }
    }
}

/** How far a floating shape rises and falls, and how long one float takes. */
private val FloatRise: Dp = 3.dp
private const val FLOAT_MILLIS = 2_800
private val DRIFT_PER_DEGREE: Dp = 0.8.dp

/**
 * A folded piece that floats a little up and down, for a quiet corner of a
 * page such as beside a heading: a paper crane unless another shape is given.
 *
 * @param colour its paper; the garden's lilac when not given
 */
@Composable
fun FloatingOrigami(modifier: Modifier = Modifier, shape: Origami = Origami.CRANE, size: Dp = 40.dp, colour: Color? = null) {
    val ink = gardenInk()
    val float = rememberInfiniteTransition(label = "origami float")
    val rise by float.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = InfiniteRepeatableSpec(tween(FLOAT_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rise",
    )
    val wind = LocalScrollWind.current
    Canvas(modifier.size(size)) {
        /** A scroll blows it a little aside and tips it, then it drifts back. */
        val drift = wind.degrees * DRIFT_PER_DEGREE.toPx()
        origami(shape, Offset(drift, -FloatRise.toPx() * rise), this.size.width, colour ?: ink.lilac, turn = -6f + 6f * rise + wind.degrees * 2f)
    }
}

