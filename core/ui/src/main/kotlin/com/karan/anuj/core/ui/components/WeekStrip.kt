package com.karan.anuj.core.ui.components

import androidx.compose.ui.graphics.SolidColor
import com.karan.anuj.core.ui.theme.accentGradient
import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.karan.anuj.core.ui.theme.accentColour

private val DayNameFormat = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val SpokenDayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val DayCircle: Dp = 36.dp
private val BarsHeight: Dp = 96.dp
private val BarWidth: Dp = 22.dp
private val EmptyBar: Dp = 4.dp
private const val OTHER_DAY_TINT = 0.35f

/** A day with very little is still drawn tall enough to be seen as a bar. */
private const val SHORTEST_BAR = 0.08f
private const val BAR_GROWS_IN_MILLIS = 450

/** The week strip and the bars under it are set in by the same amount, so a bar stands under its day. */
private val StripEdge: Dp = 12.dp

/**
 * A row of days to look at, one of them picked. It is the one way of moving
 * between days on every screen that shows a day, so a day is always changed
 * in the same place and by the same tap.
 *
 * @param days oldest first; the last is usually today
 */
@Composable
fun WeekStrip(days: List<LocalDate>, picked: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(horizontal = StripEdge, vertical = RowGap / 2)) {
        days.forEach { day ->
            val isPicked = day == picked
            val circle by animateColorAsState(
                if (isPicked) accentColour() else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = OTHER_DAY_TINT),
                label = "day circle",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TextGap, Alignment.CenterVertically),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchTarget)
                    .clip(PressShape)
                    .selectable(selected = isPicked, role = Role.Tab, onClick = { onPick(day) })
                    .semantics { contentDescription = day.format(SpokenDayFormat) },
            ) {
                Text(day.format(DayNameFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(DayCircle)
                        .clip(CircleShape)
                        .background(if (isPicked) accentGradient() else SolidColor(circle)),
                ) {
                    Text(
                        day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isPicked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * The same days as bars, each as tall as its share of the largest, so a
 * week is taken in at a glance. The bars stand on a faint baseline with two
 * guide lines, the picked day's bar is full colour with its figure above
 * it, the other days are the same bar softened, and a dashed line marks the
 * goal where there is one. A day with nothing is a small dot and not a
 * gap, so the days still count across. A tap on a bar picks its day.
 *
 * @param sizes one figure per day, oldest first, in step with the days of the strip above
 * @param pickedIndex which of them is the day being looked at
 * @param spoken read aloud in place of the bars, which say nothing to a screen reader
 * @param values the figure of each day as worded, shown above the picked day's bar
 * @param goal the day's goal in the same unit as [sizes], drawn as a dashed line
 * @param onPick called with the index of a tapped bar; without it the bars are not tappable
 */
@Composable
fun WeekBars(
    sizes: List<Double>,
    pickedIndex: Int,
    spoken: String,
    modifier: Modifier = Modifier,
    values: List<String> = emptyList(),
    goal: Double? = null,
    onPick: ((Int) -> Unit)? = null,
) {
    val accent = accentColour()
    val largest = maxOf(sizes.maxOrNull() ?: 0.0, goal ?: 0.0).takeIf { it > 0 } ?: 1.0
    val guide = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = StripEdge)
            .height(BarsHeight + LabelRoom)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Canvas(Modifier.fillMaxWidth().height(BarsHeight).align(Alignment.BottomCenter)) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            listOf(0.5f, 1f).forEach { at ->
                val y = size.height * (1f - at)
                drawLine(guide.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
            }
            drawLine(guide, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx(), StrokeCap.Round)
            if (goal != null && goal > 0) {
                val y = size.height * (1f - (goal / largest).toFloat())
                drawLine(accent.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
            }
        }
        Row(Modifier.fillMaxWidth().height(BarsHeight + LabelRoom)) {
            sizes.forEachIndexed { index, size ->
                val isPicked = index == pickedIndex

                /** A bar grows to its height when the page opens and when its figure changes, so a change is seen to happen. */
                val share by animateFloatAsState(
                    if (size > 0) (size / largest).toFloat().coerceAtLeast(SHORTEST_BAR) else 0f,
                    animationSpec = tween(BAR_GROWS_IN_MILLIS),
                    label = "bar height",
                )
                val strength by animateFloatAsState(if (isPicked) 1f else OTHER_DAY_TINT, label = "bar strength")
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (onPick != null) Modifier.clickable(interactionSource = null, indication = null) { onPick(index) } else Modifier),
                ) {
                    if (size > 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                            if (isPicked && values.getOrNull(index) != null) {
                                Text(
                                    values[index],
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.wrapContentWidth(unbounded = true).padding(bottom = 4.dp),
                                )
                            }
                            Box(
                                Modifier
                                    .width(BarWidth)
                                    .height(BarsHeight * share)
                                    .clip(RoundedCornerShape(topStart = BarWidth / 2, topEnd = BarWidth / 2, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(lerp(accent, Color.White, 0.35f).copy(alpha = strength), accent.copy(alpha = strength)),
                                        ),
                                    ),
                            )
                        }
                    } else {
                        Box(Modifier.padding(bottom = 1.dp).size(EmptyBar).clip(CircleShape).background(guide))
                    }
                }
            }
        }
    }
}

/** Room above the tallest bar for the picked day's figure. */
private val LabelRoom: Dp = 22.dp
