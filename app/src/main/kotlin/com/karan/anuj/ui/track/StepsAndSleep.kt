package com.karan.anuj.ui.track

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.karan.anuj.core.ui.components.SecondaryButton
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
fun StepsGoal(figures: StepFigures, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap / 2), modifier = modifier.padding(horizontal = ScreenPadding)) {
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
 * What the automatic counting is doing, and the buttons that start and
 * stop it. Shown for today only: an earlier day cannot be counted now.
 *
 * @param onRefresh starts the counting afresh, for when the phone has stopped it
 */
@Composable
fun StepsCounting(state: CountingState, onStart: () -> Unit, onStop: () -> Unit, onRefresh: () -> Unit) {
    Column {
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
        if (state == CountingState.OFF) {
            PrimaryButton(text = stringResource(R.string.steps_start), onClick = onStart, modifier = Modifier.padding(horizontal = ScreenPadding))
        } else {
            PrimaryButton(text = stringResource(R.string.steps_refresh), onClick = onRefresh, modifier = Modifier.padding(horizontal = ScreenPadding))
            SecondaryButton(text = stringResource(R.string.steps_stop), onClick = onStop, modifier = Modifier.padding(horizontal = ScreenPadding))
        }
    }
}

/**
 * The two clocks a stretch of sleep is put in by: when it began, then when
 * it ended. Shown only while a stretch is being put in.
 *
 * @param onAdd receives when sleep began and when it ended; an end earlier than the beginning means the sleep ran over midnight
 * @param onDone called when the picking is over, whether a stretch was added or not
 */
@Composable
fun SleepTimesDialogs(onAdd: (from: LocalTime, until: LocalTime) -> Unit, onDone: () -> Unit) {
    /** Null until the first clock has been answered; then the second clock is the one showing. */
    var fellAsleep by rememberSaveable { mutableStateOf<Int?>(null) }
    val began = fellAsleep
    if (began == null) {
        ClockDialog(
            initial = LocalTime.of(23, 0),
            okLabel = stringResource(R.string.sleep_pick_next),
            cancelLabel = stringResource(R.string.sleep_pick_cancel),
            onPicked = { fellAsleep = it.toSecondOfDay() },
            /** The dialog also reports itself closed after a time is picked; by then the second clock is wanted, so only a real cancel ends the picking. */
            onDismiss = { if (fellAsleep == null) onDone() },
        )
    } else {
        ClockDialog(
            initial = LocalTime.of(7, 0),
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
    var picked by remember(stretches) { mutableStateOf(emptySet<RestStretch>()) }
    AnujBottomSheet(onDismiss = onClose, title = stringResource(R.string.sleep_found_title)) {
        if (stretches.isEmpty()) {
            Text(stringResource(R.string.sleep_found_none), style = MaterialTheme.typography.bodyLarge)
        }
        stretches.forEach { stretch ->
            SwitchRow(
                label = sleepLabel(stretch.fromMillis, stretch.untilMillis),
                detail = stringResource(
                    R.string.sleep_found_hours,
                    StretchHours.format(restedHours(stretch.fromMillis, stretch.untilMillis, minimumHours = 0.0) ?: 0.0),
                ),
                checked = stretch in picked,
                onChange = { on -> picked = if (on) picked + stretch else picked - stretch },
            )
        }
        if (stretches.isNotEmpty()) {
            PrimaryButton(
                text = stringResource(R.string.sleep_found_add),
                enabled = picked.isNotEmpty(),
                onClick = { onAdd(stretches.filter { it in picked }) },
            )
        }
    }
}
