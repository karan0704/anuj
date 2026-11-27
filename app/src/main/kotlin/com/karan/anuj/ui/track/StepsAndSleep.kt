package com.karan.anuj.ui.track

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import java.time.ZoneId
import java.time.Instant
import com.karan.anuj.steps.ClockFormat
import com.karan.anuj.core.domain.track.TrackEntry
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.RestStretch
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.restedHours
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ClockDialog
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.steps.sleepLabel
import java.text.DecimalFormat
import java.time.LocalTime

private val WholeFormat = DecimalFormat("#,##0")
private val OnePlaceFormat = DecimalFormat("0.0")

/** What the automatic counting is doing, as the Steps page words it. */
enum class CountingState { OFF, COUNTING, STOPPED_BY_PHONE }

/**
 * What the day's steps amount to: how far towards the goal, and roughly
 * what that is in distance and energy. Shown under the figure on any day.
 */
@Composable
fun StepsGoal(figures: StepFigures, modifier: Modifier = Modifier, inset: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap / 2), modifier = modifier.padding(horizontal = if (inset) ScreenPadding else 0.dp)) {
        LinearProgressIndicator(
            progress = { figures.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Text(
            stringResource(
                R.string.steps_figures,
                WholeFormat.format(figures.goal),
                OnePlaceFormat.format(figures.kilometres),
                WholeFormat.format(figures.kilocalories),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * What the automatic counting is doing, in a line. Shown for today only: an
 * earlier day cannot be counted now. Starting and stopping are in the
 * page's dock.
 */
@Composable
fun StepsCounting(state: CountingState) {
    Text(
        stringResource(
            when (state) {
                CountingState.OFF -> R.string.steps_state_off
                CountingState.COUNTING -> R.string.steps_state_counting
                CountingState.STOPPED_BY_PHONE -> R.string.steps_state_stopped
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = if (state == CountingState.STOPPED_BY_PHONE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = ScreenPadding),
    )
}

/**
 * The two clocks a stretch of sleep is put in by: when it began, then when
 * it ended. Shown only while a stretch is being put in.
 *
 * @param onAdd receives when sleep began and when it ended; an end earlier than the beginning means the sleep ran over midnight
 * @param onDone called when the picking is over, whether a stretch was added or not
 * @param from where the first clock opens; a stretch being changed opens at its own times
 * @param until where the second clock opens
 */
@Composable
fun SleepTimesDialogs(
    onAdd: (from: LocalTime, until: LocalTime) -> Unit,
    onDone: () -> Unit,
    from: LocalTime = LocalTime.of(23, 0),
    until: LocalTime = LocalTime.of(7, 0),
) {
    /** Null until the first clock has been answered; then the second clock is the one showing. */
    var fellAsleep by rememberSaveable { mutableStateOf<Int?>(null) }
    val began = fellAsleep
    if (began == null) {
        ClockDialog(
            initial = from,
            okLabel = stringResource(R.string.sleep_pick_next),
            cancelLabel = stringResource(R.string.sleep_pick_cancel),
            onPicked = { fellAsleep = it.toSecondOfDay() },
            /** The dialog also reports itself closed after a time is picked; by then the second clock is wanted, so only a real cancel ends the picking. */
            onDismiss = { if (fellAsleep == null) onDone() },
        )
    } else {
        ClockDialog(
            initial = until,
            okLabel = stringResource(R.string.sleep_pick_save),
            cancelLabel = stringResource(R.string.sleep_pick_cancel),
            onPicked = {
                onAdd(LocalTime.ofSecondOfDay(began.toLong()), it)
                onDone()
            },
            onDismiss = onDone,
        )
    }
}

private val StretchHours = DecimalFormat("0.##")

/**
 * The stretches the phone lay untouched in the last day, for picking the
 * ones that were sleep. None is picked to begin with: the phone lying
 * still is not proof of sleep, so each one is the user's to say.
 */
@Composable
fun FoundSleepSheet(stretches: List<RestStretch>, onAdd: (List<RestStretch>) -> Unit, onClose: () -> Unit) {
    /**
     * The phone only knows when its screen was off, which is not always when
     * the user slept, so each stretch found can be changed before it is
     * added: the pencil opens the two clocks at the times found, and the
     * changed stretch is ticked to be added.
     */
    var shown by remember(stretches) { mutableStateOf(stretches) }
    var picked by remember(stretches) { mutableStateOf(emptySet<Int>()) }
    var changing by remember(stretches) { mutableStateOf<Int?>(null) }
    val zone = ZoneId.systemDefault()
    AnujBottomSheet(onDismiss = onClose, title = stringResource(R.string.sleep_found_title)) {
        if (shown.isEmpty()) {
            Text(stringResource(R.string.sleep_found_none), style = MaterialTheme.typography.bodyLarge)
        }
        shown.forEachIndexed { index, stretch ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = RowGap / 2)) {
                SwitchRow(
                    label = sleepLabel(stretch.fromMillis, stretch.untilMillis),
                    detail = stringResource(
                        R.string.sleep_found_hours,
                        StretchHours.format(restedHours(stretch.fromMillis, stretch.untilMillis, minimumHours = 0.0) ?: 0.0),
                    ),
                    checked = index in picked,
                    onChange = { on -> picked = if (on) picked + index else picked - index },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { changing = index }) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.sleep_found_change, sleepLabel(stretch.fromMillis, stretch.untilMillis)))
                }
            }
        }
        if (shown.isNotEmpty()) {
            PrimaryButton(
                text = stringResource(R.string.sleep_found_add), icon = Icons.Filled.Add,
                enabled = picked.isNotEmpty(),
                onClick = { onAdd(shown.filterIndexed { index, _ -> index in picked }) },
            )
        }
    }
    changing?.let { index ->
        val stretch = shown[index]
        val woke = Instant.ofEpochMilli(stretch.untilMillis).atZone(zone)
        SleepTimesDialogs(
            from = Instant.ofEpochMilli(stretch.fromMillis).atZone(zone).toLocalTime().withSecond(0).withNano(0),
            until = woke.toLocalTime().withSecond(0).withNano(0),
            onAdd = { from, until ->
                /** The day it ended stays; a start later than the end is taken as the evening before. */
                val day = woke.toLocalDate()
                val untilMillis = day.atTime(until).atZone(zone).toInstant().toEpochMilli()
                val fromMillis = (if (from < until) day else day.minusDays(1)).atTime(from).atZone(zone).toInstant().toEpochMilli()
                shown = shown.toMutableList().also { it[index] = RestStretch(fromMillis, untilMillis) }
                picked = picked + index
            },
            onDone = { changing = null },
        )
    }
}

/**
 * The times a recorded stretch of sleep ran, so changing it opens the
 * clocks where it already stands. They are read from its line ("11:00 PM –
 * 7:00 AM"); a stretch without one is taken to end when it was filed and
 * to start its hours before.
 */
fun sleepTimes(entry: TrackEntry): Pair<LocalTime, LocalTime> {
    val parts = entry.text.split(" – ")
    if (parts.size == 2) {
        runCatching { return LocalTime.parse(parts[0].trim(), ClockFormat) to LocalTime.parse(parts[1].trim(), ClockFormat) }
    }
    val woke = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0)
    val slept = woke.minusMinutes(((entry.amount ?: 0.0) * 60).toLong())
    return slept to woke
}
