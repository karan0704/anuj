package com.karan.anuj.ui.track

import androidx.compose.foundation.layout.width
import com.karan.anuj.core.ui.components.GradientSegments
import androidx.compose.ui.Alignment
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Info
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.karan.anuj.core.ui.components.TrendChart
import com.karan.anuj.core.ui.components.TrendStyle
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.ObserveTrackedDaysUseCase
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.TrackedSpan
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.size
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.RowGap
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@HiltViewModel
class TrackHistoryViewModel @Inject constructor(private val observeDays: ObserveTrackedDaysUseCase) : ViewModel() {
    /** [tracker] over the last [days] days, today last. */
    fun span(tracker: Tracker, days: Int): Flow<TrackedSpan?> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val edges = (days - 1 downTo -1).map { today.minusDays(it.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() }
        return observeDays(edges).map { spans -> spans.firstOrNull { it.tracker == tracker } }
    }
}

/**
 * What one tracker came to over a longer run than the week on its page,
 * as a health app shows it: 30 or 90 days as a line or as bars, with the
 * goal as a dashed line and dates under it. Holding or dragging a finger
 * on the chart shows that day's date and figure above it, as a phone's
 * battery graph does. Under the chart, the average, the best day, the days
 * with something, the days the goal was met and the days in a row it has
 * been met up to today stand as tiles. Trackers of words (blood pressure)
 * have no chart, only how many days have something.
 */
@Composable
internal fun HistorySheet(tracker: Tracker, words: TrackerWords, goal: Double?, onClose: () -> Unit, viewModel: TrackHistoryViewModel = hiltViewModel()) {
    var days by rememberSaveable { mutableIntStateOf(RUNS.first()) }
    var style by rememberSaveable { mutableStateOf(TrendStyle.LINE) }
    var picked by rememberSaveable(days) { mutableStateOf<Int?>(null) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    val flow = remember(tracker, days) { viewModel.span(tracker, days) }
    val span by flow.collectAsState(initial = null)
    val values = span?.days?.map { day -> day.summary.takeIf { it != TrackSummary.Nothing }?.size }.orEmpty()
    val sizes = values.map { it ?: 0.0 }
    val filled = values.filterNotNull()
    val chartable = !tracker.takesWords || tracker == Tracker.Journal || tracker == Tracker.Food
    val today = remember { LocalDate.now() }
    val dates = remember(days, today) { (days - 1 downTo 0).map { today.minusDays(it.toLong()) } }

    @Composable
    fun amount(value: Double) = pluralStringResource(words.unit, value.toInt(), AmountFormat.format(value))

    AnujBottomSheet(onDismiss = onClose, title = stringResource(R.string.track_history_title, stringResource(words.name))) {
        Row(horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.fillMaxWidth()) {
            GradientSegments(
                options = RUNS,
                selected = days,
                label = { stringResource(R.string.track_history_days, it) },
                onSelect = { days = it },
                modifier = Modifier.weight(1f),
            )
            if (chartable) {
                GradientSegments(
                    options = TrendStyle.entries,
                    selected = style,
                    label = { stringResource(if (it == TrendStyle.LINE) R.string.track_history_line else R.string.track_history_bars) },
                    onSelect = { style = it },
                    icon = { if (it == TrendStyle.LINE) Icons.AutoMirrored.Filled.ShowChart else Icons.Filled.BarChart },
                    words = false,
                    modifier = Modifier.width(HistoryStyleWidth),
                )
            }
        }
        Spacer(Modifier.height(RowGap))
        if (chartable && values.size == dates.size && values.isNotEmpty()) {
            // The readout: the day picked and its figure, or the average and a hint to touch.
            val day = picked?.takeIf { it in values.indices }
            val headline = when {
                day != null -> values[day]?.let { amount(it) } ?: stringResource(R.string.track_history_nothing)
                filled.isNotEmpty() -> amount(average(filled)) + " " + stringResource(R.string.track_history_a_day)
                else -> stringResource(R.string.track_history_nothing)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        day?.let { dates[it].format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) } ?: stringResource(R.string.track_history_touch),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { explaining = !explaining }) {
                    Icon(
                        if (explaining) Icons.Filled.Info else Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.track_info_open),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            AnimatedVisibility(visible = explaining) { Explanation(goal != null) }
            Spacer(Modifier.height(RowGap))
            TrendChart(
                values = values,
                dates = dates,
                goal = goal,
                style = style,
                picked = day,
                onPick = { picked = it },
                axis = { AmountFormat.format(it) },
                spoken = stringResource(R.string.track_history_spoken, days),
            )
            Spacer(Modifier.height(RowGap * 2))
        }
        val tiles = buildList {
            if (chartable && filled.isNotEmpty()) {
                add(amount(average(filled)) to stringResource(R.string.track_history_average))
                add(amount(filled.max()) to stringResource(R.string.track_history_best))
            }
            add(stringResource(R.string.track_history_of, filled.size, days) to stringResource(R.string.track_history_filled))
            if (goal != null && chartable) {
                add(stringResource(R.string.track_history_of, sizes.count { it >= goal }, days) to stringResource(R.string.track_history_goal_met))
                add(stringResource(R.string.track_history_streak_days, sizes.reversed().takeWhile { it >= goal }.size) to stringResource(R.string.track_history_streak))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
            tiles.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (figure, label) -> StatTile(figure, label, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** What each figure on the sheet means, in plain words, opened from the "i". */
@Composable
private fun Explanation(withGoal: Boolean) {
    val lines = buildList {
        add(R.string.track_info_headline)
        add(R.string.track_info_chart)
        add(R.string.track_info_average)
        add(R.string.track_info_best)
        add(R.string.track_info_filled)
        if (withGoal) {
            add(R.string.track_info_goal)
            add(R.string.track_info_streak)
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = RowGap / 2)
            .clip(RoundedCornerShape(TileCorner))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(RowGap),
    ) {
        Text(stringResource(R.string.track_info_open), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        lines.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A figure and what it is, on a small tinted card: read at a glance, nothing to tap. */
@Composable
private fun StatTile(figure: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(TileCorner))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            .padding(RowGap),
    ) {
        Text(figure, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

private val RUNS = listOf(30, 90)
private val TileCorner = 16.dp

/** The average of the days with something; past 100 it is a whole number, since "2,600.4 steps" says no more than "2,600 steps". */
private fun average(values: List<Double>): Double {
    val mean = values.sum() / values.size
    return if (mean >= 100) Math.round(mean).toDouble() else Math.round(mean * 10) / 10.0
}

/** The Line/Bars choice is two icons wide. */
private val HistoryStyleWidth = 112.dp
