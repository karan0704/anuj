package com.karan.anuj.core.ui.components

import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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

private val DayNameFormat = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val SpokenDayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val DayCircle: Dp = 36.dp
private val BarsHeight: Dp = 72.dp
private val BarWidth: Dp = 14.dp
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
                if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = OTHER_DAY_TINT),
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
                        .background(circle),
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
 * week is taken in at a glance. A day with nothing is a small mark and not
 * a gap, so the days still count across.
 *
 * @param sizes one figure per day, oldest first, in step with the days of the strip above
 * @param pickedIndex which of them is the day being looked at
 * @param spoken read aloud in place of the bars, which say nothing to a screen reader
 */
@Composable
fun WeekBars(sizes: List<Double>, pickedIndex: Int, spoken: String, modifier: Modifier = Modifier) {
    val largest = sizes.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = StripEdge)
            .height(BarsHeight)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        sizes.forEachIndexed { index, size ->
            val colour by animateColorAsState(MaterialTheme.colorScheme.primary.copy(alpha = if (index == pickedIndex) 1f else OTHER_DAY_TINT), label = "bar colour")

            /** A bar grows to its height when the page opens and when its figure changes, so a change is seen to happen. */
            val share by animateFloatAsState(if (size > 0) (size / largest).toFloat().coerceAtLeast(SHORTEST_BAR) else 0f, animationSpec = tween(BAR_GROWS_IN_MILLIS), label = "bar height")
            Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (size > 0) {
                    Box(
                        Modifier
                            .width(BarWidth)
                            .fillMaxHeight(share)
                            .clip(RoundedCornerShape(BarWidth / 2))
                            .background(colour),
                    )
                } else {
                    Box(Modifier.size(EmptyBar).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                }
            }
        }
    }
}
