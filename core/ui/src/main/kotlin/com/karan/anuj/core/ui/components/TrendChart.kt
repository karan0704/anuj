package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** How a run of days is drawn. */
enum class TrendStyle { LINE, BARS }

/**
 * A run of days drawn as a line or as bars, the way a phone's battery
 * graph is: dates under it at the start, middle and end, and a finger held
 * or dragged on it picks a day, with a mark on the chart and a small tick
 * of the phone at each new day. A day with nothing is a gap: the line
 * breaks there instead of dropping to zero.
 *
 * @param values one per day, oldest first; null where nothing was recorded
 * @param dates the day each value belongs to, in the same order
 * @param picked the day picked, as an index into [values], or null
 * @param axis how a figure is written on the chart's guide lines
 */
@Composable
fun TrendChart(
    values: List<Double?>,
    dates: List<LocalDate>,
    goal: Double?,
    style: TrendStyle,
    picked: Int?,
    onPick: (Int) -> Unit,
    axis: (Double) -> String,
    spoken: String,
    modifier: Modifier = Modifier,
    height: Dp = TrendHeight,
) {
    val count = values.size
    if (count == 0) return
    val colour = MaterialTheme.colorScheme.primary
    val met = MaterialTheme.colorScheme.tertiary
    val guide = MaterialTheme.colorScheme.outlineVariant
    val mark = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val top = maxOf(values.filterNotNull().maxOrNull() ?: 0.0, goal ?: 0.0).takeIf { it > 0 }?.let(::roundUp) ?: 1.0
    val grow = remember(values, style) { Animatable(0f) }
    LaunchedEffect(values, style) { grow.animateTo(1f, tween(GROW_MILLIS)) }
    val haptic = LocalHapticFeedback.current
    val pick by rememberUpdatedState(onPick)
    val current by rememberUpdatedState(picked)

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = spoken }
                .pointerInput(count) {
                    awaitEachGesture {
                        fun at(x: Float) {
                            val index = (x / size.width * count).toInt().coerceIn(0, count - 1)
                            if (index != current) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pick(index)
                            }
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        at(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val held = event.changes.firstOrNull { it.pressed } ?: break
                            held.consume()
                            at(held.position.x)
                        }
                    }
                },
        ) {
            val plotTop = LabelRoom.toPx()
            val plotHeight = size.height - plotTop
            val slot = size.width / count
            fun x(index: Int) = slot * (index + 0.5f)
            fun y(value: Double) = plotTop + plotHeight - (value / top * plotHeight * grow.value).toFloat()

            // Guide lines at the top figure, half of it and zero, each named on its left.
            listOf(top, top / 2).forEach { level ->
                val at = plotTop + plotHeight - (level / top * plotHeight).toFloat()
                drawLine(guide, Offset(0f, at), Offset(size.width, at), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
            }
            drawLine(guide, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            goal?.let {
                val at = plotTop + plotHeight - (it / top * plotHeight).toFloat()
                drawLine(met, Offset(0f, at), Offset(size.width, at), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
            }

            picked?.let { drawLine(mark.copy(alpha = 0.4f), Offset(x(it), plotTop), Offset(x(it), size.height), strokeWidth = 1.5.dp.toPx()) }

            when (style) {
                TrendStyle.BARS -> bars(values, goal, picked, colour, met, slot, ::x, ::y, size.height)
                TrendStyle.LINE -> line(values, colour, ::x, ::y, size.height)
            }

            listOf(top, top / 2).forEach { level ->
                val at = plotTop + plotHeight - (level / top * plotHeight).toFloat()
                val text = measurer.measure(axis(level), labelStyle)
                val pad = 4.dp.toPx()
                val corner = Offset(0f, at - text.size.height - pad)
                drawRoundRect(
                    surface.copy(alpha = 0.92f),
                    topLeft = corner,
                    size = Size(text.size.width + pad * 2, text.size.height + pad),
                    cornerRadius = CornerRadius(pad * 2, pad * 2),
                )
                drawText(text, topLeft = corner + Offset(pad, pad / 2))
            }

            picked?.let { index ->
                values[index]?.let { value ->
                    val centre = Offset(x(index), y(value))
                    drawCircle(surface, radius = 7.dp.toPx(), center = centre)
                    drawCircle(if (goal != null && value >= goal) met else colour, radius = 5.dp.toPx(), center = centre)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val format = DateTimeFormatter.ofPattern("d MMM")
            Text(dates.first().format(format), style = labelStyle, modifier = Modifier.align(Alignment.CenterStart))
            Text(dates[count / 2].format(format), style = labelStyle, modifier = Modifier.align(Alignment.Center))
            Text(dates.last().format(format), style = labelStyle, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** One rounded bar a day, the days that met the goal in the goal's colour; with a day picked the others fade back. */
private fun DrawScope.bars(
    values: List<Double?>,
    goal: Double?,
    picked: Int?,
    colour: Color,
    met: Color,
    slot: Float,
    x: (Int) -> Float,
    y: (Double) -> Float,
    bottom: Float,
) {
    val width = (slot * BAR_SHARE).coerceAtLeast(2f)
    values.forEachIndexed { index, value ->
        if (value == null || value <= 0) return@forEachIndexed
        val tone = if (goal != null && value >= goal) met else colour
        val alpha = if (picked == null || picked == index) 1f else FADED
        val top = y(value)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(tone.copy(alpha = alpha), tone.copy(alpha = alpha * 0.55f)), startY = top, endY = bottom),
            topLeft = Offset(x(index) - width / 2, top),
            size = Size(width, bottom - top),
            cornerRadius = CornerRadius(width / 2, width / 2),
        )
    }
}

/** A line through the days with something, broken at the days with nothing, and a soft fill under each piece. */
private fun DrawScope.line(values: List<Double?>, colour: Color, x: (Int) -> Float, y: (Double) -> Float, bottom: Float) {
    val pieces = mutableListOf<List<Int>>()
    var piece = mutableListOf<Int>()
    values.forEachIndexed { index, value ->
        if (value == null) {
            if (piece.isNotEmpty()) pieces += piece
            piece = mutableListOf()
        } else {
            piece += index
        }
    }
    if (piece.isNotEmpty()) pieces += piece

    pieces.forEach { days ->
        if (days.size == 1) {
            val only = days.single()
            drawCircle(colour, radius = 3.5.dp.toPx(), center = Offset(x(only), y(values[only]!!)))
            return@forEach
        }
        val stroke = Path()
        /** A soft curve through the days: each bend eases out of one day and into the next, level at both, so it never overshoots a day's figure. */
        var last: Offset? = null
        days.forEach { index ->
            val point = Offset(x(index), y(values[index]!!))
            val before = last
            if (before == null) {
                stroke.moveTo(point.x, point.y)
            } else {
                val middle = (before.x + point.x) / 2
                stroke.cubicTo(middle, before.y, middle, point.y, point.x, point.y)
            }
            last = point
        }
        val fill = Path().apply {
            addPath(stroke)
            lineTo(x(days.last()), bottom)
            lineTo(x(days.first()), bottom)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(colour.copy(alpha = 0.32f), colour.copy(alpha = 0f)), endY = bottom))
        drawPath(stroke, colour, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The figure the top guide line stands at: the highest value rounded up to a tidy number. */
private fun roundUp(value: Double): Double {
    val step = Math.pow(10.0, Math.floor(Math.log10(value))).let { if (value / it <= 2) it / 2 else it }
    return Math.ceil(value / step) * step
}

/** How tall a trend chart is by default. */
val TrendHeight: Dp = 168.dp
private val LabelRoom = 20.dp
private const val BAR_SHARE = 0.62f
private const val FADED = 0.45f
private const val GROW_MILLIS = 700
