package com.karan.anuj.core.ui.components

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2

/*
 * The garden look: thin line drawings of leaves and flowers, drawn faintly
 * at the edges of a page and in the corner of a card, the way a botanical
 * sketch sits in the margin of a notebook. They sway a little, and a
 * flower opens when something is done. Everything is drawn in code, so
 * there are no picture files and it follows the light and dark themes.
 */

/** How strongly the lines show: a watermark that is noticed and never gets in the way of the words. */
private const val LINE_LIGHT = 0.68f
private const val LINE_DARK = 0.6f
private const val HALF_BRIGHT = 0.5f

/** How far a sprig sways either way, in degrees, and how long one sway takes. */
private const val SWAY_DEGREES = 2.5f
private const val SWAY_MILLIS = 3_600

private val Line: Dp = 1.8.dp

/** The colours of the garden: a sage leaf, a dusty rose and a butter-yellow flower, a lilac for paper birds, each softer on a dark page. */
internal class GardenInk(val leaf: Color, val rose: Color, val butter: Color, val lilac: Color, val stroke: Float)

@Composable
internal fun gardenInk(): GardenInk {
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF_BRIGHT
    val alpha = if (dark) LINE_DARK else LINE_LIGHT
    return if (dark) {
        GardenInk(Color(0xFFA9CFA4).copy(alpha = alpha), Color(0xFFEDB0C1).copy(alpha = alpha), Color(0xFFE8D48C).copy(alpha = alpha), Color(0xFFC9B8EC).copy(alpha = alpha), alpha)
    } else {
        GardenInk(Color(0xFF5E8C5A).copy(alpha = alpha), Color(0xFFC06C84).copy(alpha = alpha), Color(0xFFC9A53A).copy(alpha = alpha), Color(0xFF8E7CC3).copy(alpha = alpha), alpha)
    }
}

@Composable
internal fun swayDegrees(): Float {
    val sway = rememberInfiniteTransition(label = "garden sway")
    val degrees by sway.animateFloat(
        initialValue = -SWAY_DEGREES,
        targetValue = SWAY_DEGREES,
        animationSpec = InfiniteRepeatableSpec(tween(SWAY_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway",
    )
    return degrees
}

/** One leaf from [base], pointing at [angle] degrees (0 is to the right), with its middle vein. */
internal fun DrawScope.leaf(base: Offset, angle: Float, length: Float, colour: Color, width: Float) {
    rotate(angle, pivot = base) {
        val tip = Offset(base.x + length, base.y)
        val bulge = length * 0.32f
        val outline = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + length * 0.45f, base.y - bulge, tip.x, tip.y)
            quadraticTo(base.x + length * 0.45f, base.y + bulge, base.x, base.y)
        }
        drawPath(outline, colour, style = Stroke(width, cap = StrokeCap.Round))
        drawLine(colour, base, Offset(base.x + length * 0.82f, base.y), width * 0.8f, StrokeCap.Round)
    }
}

/** A five-petalled flower seen from above: petals as rounded loops, a small ring in the middle. */
private fun DrawScope.flower(centre: Offset, radius: Float, colour: Color, middle: Color, width: Float, open: Float = 1f) {
    if (open <= 0f) return
    val petal = radius * open
    repeat(PETALS) { index ->
        rotate(index * (360f / PETALS) - 90f, pivot = centre) {
            val path = Path().apply {
                moveTo(centre.x, centre.y)
                cubicTo(
                    centre.x + petal * 0.55f, centre.y - petal * 0.55f,
                    centre.x + petal * 1.05f, centre.y - petal * 0.25f,
                    centre.x + petal, centre.y,
                )
                cubicTo(
                    centre.x + petal * 1.05f, centre.y + petal * 0.25f,
                    centre.x + petal * 0.55f, centre.y + petal * 0.55f,
                    centre.x, centre.y,
                )
            }
            drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round))
        }
    }
    drawCircle(middle, radius = petal * 0.22f, center = centre, style = Stroke(width))
}

private const val PETALS = 5

/**
 * A stem along [path] with leaves on alternate sides, and flowers where
 * [flowersAt] says (shares of the stem's length from its base).
 */
private fun DrawScope.vine(path: Path, ink: GardenInk, width: Float, leafLength: Float, leaves: Int, flowersAt: List<Float>) {
    drawPath(path, ink.leaf, style = Stroke(width, cap = StrokeCap.Round))
    val measure = PathMeasure().apply { setPath(path, false) }
    val length = measure.length
    for (i in 1..leaves) {
        val at = length * i / (leaves + 1)
        val point = measure.getPosition(at)
        val ahead = measure.getTangent(at)
        val heading = atan2(ahead.y, ahead.x) * 180f / PI.toFloat()
        val side = if (i % 2 == 0) LEAF_ANGLE else -LEAF_ANGLE
        leaf(point, heading + side, leafLength * (0.75f + 0.25f * (i % 3) / 2f), ink.leaf, width)
    }
    flowersAt.forEachIndexed { index, share ->
        val point = measure.getPosition(length * share)
        flower(point, leafLength * 0.62f, if (index % 2 == 0) ink.rose else ink.butter, ink.butter, width)
    }
}

private const val LEAF_ANGLE = 48f

/**
 * A low bed of the garden that closes a page's list: a stem that runs
 * across with line leaves, folded-paper lotuses and leaves along it and a
 * paper boat at its end. It sits on the
 * page itself, under the last row, where no card hides it, and sways a
 * little from its left root.
 */
@Composable
fun GardenBed(modifier: Modifier = Modifier) {
    val ink = gardenInk()
    val sway = swayDegrees()
    val wind = LocalScrollWind.current
    Canvas(modifier.fillMaxWidth().height(BedHeight)) {
        val width = Line.toPx()
        val leafLength = 16.dp.toPx()
        val paper = 30.dp.toPx()
        val root = Offset(ScreenPadding.toPx(), size.height * 0.72f)
        val end = Offset(size.width * 0.74f, size.height * 0.62f)
        rotate(sway * 0.5f + wind.degrees * 0.6f, pivot = root) {
            val stem = Path().apply {
                moveTo(root.x, root.y)
                cubicTo(size.width * 0.24f, size.height * 0.40f, size.width * 0.50f, size.height * 0.98f, end.x, end.y)
            }
            vine(stem, ink, width, leafLength, leaves = 6, flowersAt = emptyList())
            val measure = PathMeasure().apply { setPath(stem, false) }
            listOf(0.30f to ink.rose, 0.70f to ink.butter).forEach { (share, colour) ->
                val point = measure.getPosition(measure.length * share)
                /** Each flower bends on its own stalk, more than the stem it grows on. */
                rotate(wind.degrees * 1.6f, pivot = point) {
                    origami(Origami.LOTUS, Offset(point.x - paper / 2, point.y - paper * 0.92f), paper, colour)
                }
            }
            origami(Origami.LEAF, Offset(end.x - paper * 0.1f, end.y - paper * 0.7f), paper * 0.8f, ink.leaf, turn = -30f)
            origami(Origami.LEAF, Offset(root.x + paper * 0.6f, root.y - paper * 0.2f), paper * 0.7f, ink.leaf, turn = 25f, mirror = true)
        }
        /** The boat rocks on its own, against the stem's sway. */
        val boat = Offset(size.width - ScreenPadding.toPx() - paper * 1.1f, size.height - paper * 1.05f)
        origami(Origami.BOAT, boat, paper * 1.1f, ink.lilac, turn = -sway * 1.6f - wind.degrees)
    }
}

private val BedHeight: Dp = 80.dp

/**
 * A folded-paper lotus with two paper leaves and a line sprig in a card's
 * top end corner, over the card's own colour and under its words.
 */
@Composable
fun Modifier.cornerSprig(): Modifier {
    val ink = gardenInk()
    val sway = swayDegrees()
    val wind = LocalScrollWind.current
    return drawWithContent {
        val width = Line.toPx()
        val leafLength = 14.dp.toPx()
        val paper = 26.dp.toPx()
        val root = Offset(size.width - 12.dp.toPx(), 12.dp.toPx())
        rotate(sway * 1.4f + wind.degrees * 1.5f, pivot = root) {
            leaf(root, 160f, leafLength, ink.leaf, width)
            origami(Origami.LEAF, Offset(root.x - paper * 1.25f, root.y + paper * 0.05f), paper * 0.75f, ink.leaf, turn = 20f, mirror = true)
            origami(Origami.LEAF, Offset(root.x - paper * 0.55f, root.y + paper * 0.95f), paper * 0.6f, ink.leaf, turn = 70f)
            origami(Origami.LOTUS, Offset(root.x - paper * 0.95f, root.y + paper * 0.2f), paper, ink.rose)
        }
        drawContent()
    }
}

/**
 * A paper lotus that unfolds and fades when [blooms] goes up: the small
 * thanks for ticking something off. It stays folded the first time it is
 * drawn, so opening the screen does not set it off.
 */
@Composable
fun Modifier.bloomOn(blooms: Int, at: (Size) -> Offset): Modifier {
    val ink = gardenInk()
    val open = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val seen = remember { intArrayOf(blooms) }
    LaunchedEffect(blooms) {
        if (blooms > seen[0]) {
            fade.snapTo(1f)
            open.snapTo(0f)
            open.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            fade.animateTo(0f, tween(BLOOM_FADE_MILLIS))
        }
        seen[0] = blooms
    }
    return drawWithContent {
        drawContent()
        if (fade.value > 0f) {
            val centre = at(size)
            val paper = BloomSize.toPx()
            val strength = (fade.value / ink.stroke).coerceAtMost(1f / ink.stroke)
            origami(Origami.LOTUS, Offset(centre.x - paper / 2, centre.y - paper / 2), paper, ink.rose.copy(alpha = (ink.rose.alpha * strength).coerceAtMost(1f)), open = open.value)
        }
    }
}

private const val BLOOM_FADE_MILLIS = 900
private val BloomSize: Dp = 40.dp

/**
 * A wall of hand-drawn doodles behind a page, like marker graffiti in soft
 * colours: leaves, flowers, sparkles, squiggles, spirals and dots, scattered
 * and turned every which way. They are faint so cards and text stay clear,
 * and they sway a little with the air.
 */
@Composable
fun Modifier.doodleWall(): Modifier {
    val style = LocalDoodleStyle.current
    if (style == DoodleStyle.OFF) return this
    val icons = style.icons()
    val pictures = LocalCustomDoodles.current
    val doodleAlpha = 0.12f + 0.55f * LocalDrawingStrength.current
    val pictureAlpha = 0.15f + 0.6f * LocalDrawingStrength.current
    val ink = gardenInk()
    val sway = swayDegrees()
    val colours = listOf(ink.leaf, ink.rose, ink.butter, ink.lilac)
    return drawBehind {
        val unit = size.width / DOODLE_GRID
        val line = unit * 0.07f
        var slot = 0
        DoodleSpots.forEachIndexed { index, spot ->
            val colour = colours[index % colours.size].copy(alpha = doodleAlpha)
            val at = Offset(size.width * spot.x, size.height * spot.y)
            val scale = unit * spot.size
            rotate(spot.turn + sway * (if (index % 2 == 0) 1f else -1f), pivot = at) {
                when (spot.kind) {
                    Doodle.LEAF, Doodle.FLOWER -> {
                        /** These spots carry the theme: its own pictures, the user's own, or the garden's leaves and flowers. */
                        val k = slot++
                        when {
                            icons.isNotEmpty() -> doodleIcon(icons[k % icons.size], at, scale * 0.85f, colour, line)
                            style == DoodleStyle.CUSTOM && pictures.isNotEmpty() -> {
                                val picture = pictures[k % pictures.size]
                                val side = (scale * 2f).toInt()
                                drawImage(
                                    picture.image,
                                    dstOffset = IntOffset((at.x - scale).toInt(), (at.y - scale).toInt()),
                                    dstSize = IntSize(side, side),
                                    alpha = pictureAlpha,
                                    colorFilter = if (picture.tint) ColorFilter.tint(colours[index % colours.size].copy(alpha = 1f)) else null,
                                )
                            }
                            spot.kind == Doodle.LEAF -> {
                                leaf(at, 0f, scale * 1.6f, colour, line)
                                leaf(at, 70f, scale, colour, line)
                            }
                            else -> flower(at, scale, colour, colours[(index + 2) % colours.size].copy(alpha = doodleAlpha), line)
                        }
                    }
                    Doodle.SPARKLE -> {
                        val arm = scale * 0.8f
                        drawLine(colour, Offset(at.x, at.y - arm), Offset(at.x, at.y + arm), line, StrokeCap.Round)
                        drawLine(colour, Offset(at.x - arm, at.y), Offset(at.x + arm, at.y), line, StrokeCap.Round)
                        drawLine(colour, Offset(at.x - arm * 0.45f, at.y - arm * 0.45f), Offset(at.x + arm * 0.45f, at.y + arm * 0.45f), line, StrokeCap.Round)
                    }
                    Doodle.SQUIGGLE -> {
                        val path = Path().apply {
                            moveTo(at.x - scale, at.y)
                            for (wave in 0 until 3) {
                                val x = at.x - scale + wave * scale * 0.7f
                                quadraticTo(x + scale * 0.175f, at.y - scale * 0.5f, x + scale * 0.35f, at.y)
                                quadraticTo(x + scale * 0.525f, at.y + scale * 0.5f, x + scale * 0.7f, at.y)
                            }
                        }
                        drawPath(path, colour, style = Stroke(line, cap = StrokeCap.Round))
                    }
                    Doodle.SPIRAL -> {
                        val path = Path().apply {
                            moveTo(at.x, at.y)
                            var angle = 0.0
                            while (angle < SPIRAL_TURNS * 2 * PI) {
                                val r = scale * 0.9f * (angle / (SPIRAL_TURNS * 2 * PI)).toFloat()
                                lineTo(at.x + r * kotlin.math.cos(angle).toFloat(), at.y + r * kotlin.math.sin(angle).toFloat())
                                angle += 0.25
                            }
                        }
                        drawPath(path, colour, style = Stroke(line, cap = StrokeCap.Round))
                    }
                    Doodle.DOTS -> {
                        drawCircle(colour, line * 1.4f, at)
                        drawCircle(colour, line * 1.4f, Offset(at.x + scale * 0.5f, at.y + scale * 0.2f))
                        drawCircle(colour, line * 1.4f, Offset(at.x + scale * 0.2f, at.y + scale * 0.6f))
                    }
                    Doodle.RING -> drawCircle(colour, scale * 0.45f, at, style = Stroke(line))
                }
            }
        }
    }
}

private enum class Doodle { LEAF, FLOWER, SPARKLE, SQUIGGLE, SPIRAL, DOTS, RING }

private class DoodleSpot(val x: Float, val y: Float, val kind: Doodle, val size: Float, val turn: Float)

private const val DOODLE_GRID = 18f
private const val DOODLE_ALPHA = 0.4f
private const val PICTURE_ALPHA = 0.4f
private const val SPIRAL_TURNS = 2.2

private val DoodleSpots = listOf(
    DoodleSpot(0.08f, 0.05f, Doodle.FLOWER, 1.6f, 10f), DoodleSpot(0.55f, 0.04f, Doodle.SPARKLE, 1.4f, 0f),
    DoodleSpot(0.90f, 0.08f, Doodle.LEAF, 1.8f, -30f),
    DoodleSpot(0.94f, 0.19f, Doodle.SPIRAL, 1.8f, 20f), DoodleSpot(0.05f, 0.21f, Doodle.LEAF, 2.0f, 200f),
    DoodleSpot(0.50f, 0.25f, Doodle.DOTS, 1.8f, 0f), DoodleSpot(0.92f, 0.33f, Doodle.FLOWER, 1.4f, 30f),
    DoodleSpot(0.04f, 0.37f, Doodle.SPARKLE, 1.5f, 15f), DoodleSpot(0.60f, 0.40f, Doodle.RING, 1.6f, 0f),
    DoodleSpot(0.20f, 0.45f, Doodle.SQUIGGLE, 1.6f, 12f), DoodleSpot(0.95f, 0.50f, Doodle.LEAF, 1.8f, 160f),
    DoodleSpot(0.06f, 0.55f, Doodle.FLOWER, 1.7f, -15f), DoodleSpot(0.45f, 0.58f, Doodle.SPARKLE, 1.3f, 0f),
    DoodleSpot(0.90f, 0.64f, Doodle.SPIRAL, 1.6f, -20f), DoodleSpot(0.12f, 0.70f, Doodle.DOTS, 1.8f, 30f),
    DoodleSpot(0.58f, 0.73f, Doodle.LEAF, 1.8f, -50f), DoodleSpot(0.93f, 0.79f, Doodle.SPARKLE, 1.5f, 10f),
    DoodleSpot(0.05f, 0.84f, Doodle.SQUIGGLE, 1.7f, -25f), DoodleSpot(0.38f, 0.88f, Doodle.FLOWER, 1.5f, 5f),
    DoodleSpot(0.80f, 0.92f, Doodle.RING, 1.5f, 0f), DoodleSpot(0.15f, 0.96f, Doodle.LEAF, 1.8f, -10f),
)
