package com.karan.anuj.core.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The little pictures a doodle theme is made of. Each is a few strokes
 * drawn in one line colour, like a marker sketch, so a theme looks like a
 * page of someone's doodles and never like clip art.
 */
internal enum class DoodleIcon {
    BASKETBALL, TROPHY, DUMBBELL, TARGET,
    CAR, TRAIN, ROCKET,
    FLASK, ATOM, DNA, BULB,
    CODE, TERMINAL, BUG, BOLT,
    DROP, PULSE, PILL, CROSS,
    WHEAT, TRACTOR, SUN, APPLE,
    CLOCK, HOURGLASS,
}

/** The pictures of each theme, in the order they are placed on the page; a theme without any is drawn from the garden. */
internal fun DoodleStyle.icons(): List<DoodleIcon> = when (this) {
    DoodleStyle.SPORTS -> listOf(DoodleIcon.BASKETBALL, DoodleIcon.TROPHY, DoodleIcon.DUMBBELL, DoodleIcon.TARGET)
    DoodleStyle.RIDES -> listOf(DoodleIcon.CAR, DoodleIcon.ROCKET, DoodleIcon.TRAIN, DoodleIcon.CAR)
    DoodleStyle.SCIENCE -> listOf(DoodleIcon.FLASK, DoodleIcon.ATOM, DoodleIcon.DNA, DoodleIcon.BULB)
    DoodleStyle.TECH -> listOf(DoodleIcon.CODE, DoodleIcon.TERMINAL, DoodleIcon.BUG, DoodleIcon.BOLT)
    DoodleStyle.MEDICAL -> listOf(DoodleIcon.DROP, DoodleIcon.PULSE, DoodleIcon.PILL, DoodleIcon.CROSS)
    DoodleStyle.FARM -> listOf(DoodleIcon.WHEAT, DoodleIcon.TRACTOR, DoodleIcon.SUN, DoodleIcon.APPLE)
    DoodleStyle.FOCUS -> listOf(DoodleIcon.CLOCK, DoodleIcon.HOURGLASS, DoodleIcon.TARGET, DoodleIcon.BULB, DoodleIcon.BOLT)
    else -> emptyList()
}

/** Draws [icon] in a box of half-width [r] around [c]. */
internal fun DrawScope.doodleIcon(icon: DoodleIcon, c: Offset, r: Float, colour: Color, w: Float) {
    val line = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(c.x + x * r, c.y + y * r)
    fun seg(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(colour, p(x1, y1), p(x2, y2), w, StrokeCap.Round)
    fun ring(x: Float, y: Float, radius: Float) = drawCircle(colour, radius * r, p(x, y), style = line)
    fun poly(vararg pts: Float, close: Boolean = false) {
        val path = Path().apply {
            moveTo(p(pts[0], pts[1]).x, p(pts[0], pts[1]).y)
            for (i in 2 until pts.size step 2) lineTo(p(pts[i], pts[i + 1]).x, p(pts[i], pts[i + 1]).y)
            if (close) close()
        }
        drawPath(path, colour, style = line)
    }
    fun box(x1: Float, y1: Float, x2: Float, y2: Float, corner: Float) =
        drawRoundRect(colour, p(x1, y1), Size((x2 - x1) * r, (y2 - y1) * r), CornerRadius(corner * r), style = line)

    when (icon) {
        DoodleIcon.BASKETBALL -> {
            ring(0f, 0f, 0.9f)
            seg(0f, -0.9f, 0f, 0.9f)
            seg(-0.9f, 0f, 0.9f, 0f)
            drawArc(colour, -45f, 90f, false, p(-2.0f, -0.85f), Size(1.7f * r, 1.7f * r), style = line)
            drawArc(colour, 135f, 90f, false, p(0.3f, -0.85f), Size(1.7f * r, 1.7f * r), style = line)
        }
        DoodleIcon.TROPHY -> {
            poly(-0.6f, -0.8f, 0.6f, -0.8f, 0.5f, -0.1f, 0.2f, 0.3f, -0.2f, 0.3f, -0.5f, -0.1f, close = true)
            ring(-0.75f, -0.5f, 0.25f)
            ring(0.75f, -0.5f, 0.25f)
            seg(0f, 0.3f, 0f, 0.65f)
            seg(-0.45f, 0.75f, 0.45f, 0.75f)
        }
        DoodleIcon.DUMBBELL -> {
            seg(-0.7f, 0f, 0.7f, 0f)
            box(-0.9f, -0.5f, -0.6f, 0.5f, 0.1f)
            box(0.6f, -0.5f, 0.9f, 0.5f, 0.1f)
            seg(-1f, -0.25f, -1f, 0.25f)
            seg(1f, -0.25f, 1f, 0.25f)
        }
        DoodleIcon.TARGET -> {
            ring(0f, 0f, 0.9f); ring(0f, 0f, 0.55f); ring(0f, 0f, 0.2f)
            seg(0.05f, -0.05f, 0.95f, -0.95f)
            seg(0.95f, -0.95f, 0.7f, -0.95f); seg(0.95f, -0.95f, 0.95f, -0.7f)
        }
        DoodleIcon.CAR -> {
            box(-1f, -0.1f, 1f, 0.5f, 0.2f)
            poly(-0.55f, -0.1f, -0.35f, -0.55f, 0.4f, -0.55f, 0.65f, -0.1f)
            seg(0f, -0.55f, 0f, -0.1f)
            ring(-0.55f, 0.55f, 0.22f); ring(0.55f, 0.55f, 0.22f)
            seg(0.75f, 0.1f, 0.9f, 0.1f)
        }
        DoodleIcon.TRAIN -> {
            box(-0.7f, -0.85f, 0.7f, 0.4f, 0.25f)
            box(-0.5f, -0.6f, -0.1f, -0.2f, 0.06f); box(0.1f, -0.6f, 0.5f, -0.2f, 0.06f)
            ring(0f, 0.15f, 0.08f)
            ring(-0.4f, 0.6f, 0.15f); ring(0.4f, 0.6f, 0.15f)
            seg(-1f, 0.85f, 1f, 0.85f)
        }
        DoodleIcon.ROCKET -> {
            val body = Path().apply {
                moveTo(p(0f, -1f).x, p(0f, -1f).y)
                quadraticTo(p(0.5f, -0.4f).x, p(0.5f, -0.4f).y, p(0.35f, 0.35f).x, p(0.35f, 0.35f).y)
                lineTo(p(-0.35f, 0.35f).x, p(-0.35f, 0.35f).y)
                quadraticTo(p(-0.5f, -0.4f).x, p(-0.5f, -0.4f).y, p(0f, -1f).x, p(0f, -1f).y)
            }
            drawPath(body, colour, style = line)
            ring(0f, -0.3f, 0.18f)
            poly(-0.35f, 0.05f, -0.7f, 0.6f, -0.35f, 0.35f)
            poly(0.35f, 0.05f, 0.7f, 0.6f, 0.35f, 0.35f)
            poly(-0.2f, 0.45f, 0f, 0.95f, 0.2f, 0.45f)
        }
        DoodleIcon.FLASK -> {
            poly(-0.25f, -0.9f, -0.25f, -0.2f, -0.75f, 0.6f, -0.6f, 0.85f, 0.6f, 0.85f, 0.75f, 0.6f, 0.25f, -0.2f, 0.25f, -0.9f)
            seg(-0.4f, -0.9f, 0.4f, -0.9f)
            seg(-0.55f, 0.3f, 0.55f, 0.3f)
            ring(-0.1f, 0.58f, 0.1f); ring(0.2f, 0.5f, 0.07f)
        }
        DoodleIcon.ATOM -> {
            listOf(0f, 60f, 120f).forEach { a ->
                rotate(a, pivot = c) { drawOval(colour, p(-1f, -0.38f), Size(2f * r, 0.76f * r), style = line) }
            }
            drawCircle(colour, 0.14f * r, c, style = Fill)
        }
        DoodleIcon.DNA -> {
            val up = Path()
            val down = Path()
            val steps = 24
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = -0.9f + 1.8f * t
                val y = 0.5f * sin(t * 3f * PI.toFloat())
                if (i == 0) { up.moveTo(p(x, y).x, p(x, y).y); down.moveTo(p(x, -y).x, p(x, -y).y) } else { up.lineTo(p(x, y).x, p(x, y).y); down.lineTo(p(x, -y).x, p(x, -y).y) }
            }
            drawPath(up, colour, style = line)
            drawPath(down, colour, style = line)
            listOf(0.09f, 0.25f, 0.42f, 0.58f, 0.75f, 0.91f).forEach { t ->
                val x = -0.9f + 1.8f * t
                val y = 0.5f * sin(t * 3f * PI.toFloat())
                seg(x, y, x, -y)
            }
        }
        DoodleIcon.BULB -> {
            ring(0f, -0.2f, 0.55f)
            seg(-0.25f, 0.45f, 0.25f, 0.45f); seg(-0.2f, 0.65f, 0.2f, 0.65f); seg(-0.1f, 0.85f, 0.1f, 0.85f)
            poly(-0.2f, 0f, 0f, -0.25f, 0.2f, 0f)
            seg(0f, -1.05f, 0f, -1.3f); seg(-0.75f, -0.75f, -0.95f, -0.95f); seg(0.75f, -0.75f, 0.95f, -0.95f)
        }
        DoodleIcon.CODE -> {
            poly(-0.4f, -0.55f, -0.95f, 0f, -0.4f, 0.55f)
            poly(0.4f, -0.55f, 0.95f, 0f, 0.4f, 0.55f)
            seg(0.15f, -0.65f, -0.15f, 0.65f)
        }
        DoodleIcon.TERMINAL -> {
            box(-1f, -0.7f, 1f, 0.7f, 0.15f)
            poly(-0.7f, -0.3f, -0.4f, 0f, -0.7f, 0.3f)
            seg(-0.2f, 0.3f, 0.35f, 0.3f)
        }
        DoodleIcon.BUG -> {
            drawOval(colour, p(-0.4f, -0.25f), Size(0.8f * r, 1.1f * r), style = line)
            ring(0f, -0.45f, 0.2f)
            seg(0f, -0.25f, 0f, 0.85f)
            listOf(-0.05f, 0.25f, 0.55f).forEach { y -> seg(-0.4f, y, -0.85f, y - 0.15f); seg(0.4f, y, 0.85f, y - 0.15f) }
            seg(-0.1f, -0.62f, -0.3f, -0.9f); seg(0.1f, -0.62f, 0.3f, -0.9f)
        }
        DoodleIcon.BOLT -> poly(0.2f, -1f, -0.5f, 0.15f, -0.05f, 0.15f, -0.2f, 1f, 0.5f, -0.2f, 0.05f, -0.2f, close = true)
        DoodleIcon.DROP -> {
            val path = Path().apply {
                moveTo(p(0f, -0.95f).x, p(0f, -0.95f).y)
                cubicTo(p(0.1f, -0.55f).x, p(0.1f, -0.55f).y, p(0.65f, -0.15f).x, p(0.65f, -0.15f).y, p(0.65f, 0.35f).x, p(0.65f, 0.35f).y)
                cubicTo(p(0.65f, 0.75f).x, p(0.65f, 0.75f).y, p(0.35f, 0.95f).x, p(0.35f, 0.95f).y, p(0f, 0.95f).x, p(0f, 0.95f).y)
                cubicTo(p(-0.35f, 0.95f).x, p(-0.35f, 0.95f).y, p(-0.65f, 0.75f).x, p(-0.65f, 0.75f).y, p(-0.65f, 0.35f).x, p(-0.65f, 0.35f).y)
                cubicTo(p(-0.65f, -0.15f).x, p(-0.65f, -0.15f).y, p(-0.1f, -0.55f).x, p(-0.1f, -0.55f).y, p(0f, -0.95f).x, p(0f, -0.95f).y)
            }
            drawPath(path, colour, style = line)
            seg(-0.35f, 0.25f, -0.3f, 0.55f)
        }
        DoodleIcon.PULSE -> poly(-1f, 0f, -0.5f, 0f, -0.3f, -0.6f, 0f, 0.7f, 0.25f, -0.3f, 0.4f, 0f, 1f, 0f)
        DoodleIcon.PILL -> rotate(-35f, pivot = c) {
            box(-0.9f, -0.35f, 0.9f, 0.35f, 0.35f)
            seg(0f, -0.35f, 0f, 0.35f)
        }
        DoodleIcon.CROSS -> poly(
            -0.25f, -0.8f, 0.25f, -0.8f, 0.25f, -0.25f, 0.8f, -0.25f, 0.8f, 0.25f, 0.25f, 0.25f,
            0.25f, 0.8f, -0.25f, 0.8f, -0.25f, 0.25f, -0.8f, 0.25f, -0.8f, -0.25f, -0.25f, -0.25f, close = true,
        )
        DoodleIcon.WHEAT -> {
            seg(0f, 0.95f, 0f, -0.8f)
            listOf(-0.6f, -0.25f, 0.1f, 0.45f).forEach { y ->
                leaf(p(0f, y), -50f - 90f, 0.55f * r, colour, w)
                leaf(p(0f, y), -50f, 0.55f * r, colour, w)
            }
            leaf(p(0f, -0.8f), -90f, 0.35f * r, colour, w)
        }
        DoodleIcon.TRACTOR -> {
            box(-0.9f, -0.1f, -0.1f, 0.35f, 0.08f)
            box(-0.1f, -0.55f, 0.6f, 0.35f, 0.08f)
            ring(0.35f, 0.5f, 0.4f); ring(-0.6f, 0.6f, 0.25f)
            seg(-0.7f, -0.1f, -0.7f, -0.55f)
        }
        DoodleIcon.SUN -> {
            ring(0f, 0f, 0.4f)
            repeat(8) { i ->
                val a = i * PI.toFloat() / 4f
                seg(cos(a) * 0.65f, sin(a) * 0.65f, cos(a) * 0.95f, sin(a) * 0.95f)
            }
        }
        DoodleIcon.APPLE -> {
            ring(-0.25f, 0.1f, 0.55f); ring(0.25f, 0.1f, 0.55f)
            seg(0f, -0.4f, 0.1f, -0.85f)
            leaf(p(0.1f, -0.75f), -20f, 0.5f * r, colour, w)
        }
        DoodleIcon.CLOCK -> {
            ring(0f, 0f, 0.9f)
            seg(0f, 0f, 0f, -0.55f); seg(0f, 0f, 0.4f, 0.2f)
            seg(0f, -0.9f, 0f, -0.75f); seg(0.9f, 0f, 0.75f, 0f); seg(0f, 0.9f, 0f, 0.75f); seg(-0.9f, 0f, -0.75f, 0f)
        }
        DoodleIcon.HOURGLASS -> {
            seg(-0.6f, -0.9f, 0.6f, -0.9f); seg(-0.6f, 0.9f, 0.6f, 0.9f)
            poly(-0.5f, -0.9f, -0.5f, -0.6f, 0f, 0f, -0.5f, 0.6f, -0.5f, 0.9f)
            poly(0.5f, -0.9f, 0.5f, -0.6f, 0f, 0f, 0.5f, 0.6f, 0.5f, 0.9f)
            seg(-0.25f, 0.65f, 0.25f, 0.65f)
        }
    }
}
