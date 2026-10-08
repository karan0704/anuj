package com.karan.anuj.ui.track

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.RestStretch
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.restedHours
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ClockDialog
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.steps.sleepLabel
import java.text.DecimalFormat
import java.time.LocalTime

private val WholeFormat = DecimalFormat("#,##0")
private val OnePlaceFormat = DecimalFormat("0.0")

/** What the automatic counting is doing, as the Steps card words it. */
enum class CountingState { OFF, COUNTING, STOPPED_BY_PHONE }

/**
 * The top of the Steps card: today's steps as a large figure, how far that
 * is towards the day's goal, what it comes to in distance and energy, and
 * the controls of the automatic counting.
 *
 * @param onRefresh starts the counting afresh, for when the phone has stopped it
 */
@Composable
fun StepsPanel(figures: StepFigures, state: CountingState, onStart: () -> Unit, onStop: () -> Unit, onRefresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(WholeFormat.format(figures.steps), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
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
        Text(
            stringResource(
                when (state) {
                    CountingState.OFF -> R.string.steps_state_off
                    CountingState.COUNTING -> R.string.steps_state_counting
                    CountingState.STOPPED_BY_PHONE -> R.string.steps_state_stopped
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = if (state == CountingState.STOPPED_BY_PHONE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state == CountingState.OFF) {
                Button(onClick = onStart) { Text(stringResource(R.string.steps_start)) }
            } else {
                OutlinedButton(onClick = onStop) { Text(stringResource(R.string.steps_stop)) }
                Button(onClick = onRefresh) { Text(stringResource(R.string.steps_refresh)) }
            }
        }
    }
}

/** Which of the two times of a stretch of sleep is being picked. */
private enum class SleepPick { NONE, FELL_ASLEEP, WOKE_UP }

/**
 * The top of the Sleep card: the switch for being asked after the phone has
 * lain untouched for a long stretch, and a way to put a stretch in by its
 * two times. A day can hold several stretches; they add up.
 *
 * @param finding false on a phone too old to keep a record of its screen
 * @param onFind looks through the phone's record of the last day for stretches to pick from
 * @param onAdd receives when sleep began and when it ended; an end earlier than the beginning means the sleep ran over midnight
 */
@Composable
fun SleepPanel(
    asking: Boolean,
    onAsking: (Boolean) -> Unit,
    onAdd: (from: LocalTime, until: LocalTime) -> Unit,
    finding: Boolean,
    onFind: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(SleepPick.NONE) }
    var fellAsleep by rememberSaveable { mutableStateOf(LocalTime.of(23, 0).toSecondOfDay()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = asking, role = Role.Switch, onValueChange = onAsking),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.sleep_ask), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.sleep_ask_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = asking, onCheckedChange = null, modifier = Modifier.scale(0.8f))
        }
        if (finding) Button(onClick = onFind) { Text(stringResource(R.string.sleep_find)) }
        OutlinedButton(onClick = { picking = SleepPick.FELL_ASLEEP }) { Text(stringResource(R.string.sleep_add)) }
    }

    when (picking) {
        SleepPick.NONE -> Unit
        SleepPick.FELL_ASLEEP -> ClockDialog(
            initial = LocalTime.ofSecondOfDay(fellAsleep.toLong()),
            okLabel = stringResource(R.string.sleep_pick_next),
            cancelLabel = stringResource(R.string.sleep_pick_cancel),
            onPicked = {
                fellAsleep = it.toSecondOfDay()
                picking = SleepPick.WOKE_UP
            },
            /** The dialog also reports itself closed after a time is picked; by then the second clock is wanted, so only a real cancel ends the picking. */
            onDismiss = { if (picking == SleepPick.FELL_ASLEEP) picking = SleepPick.NONE },
        )
        SleepPick.WOKE_UP -> ClockDialog(
            initial = LocalTime.of(7, 0),
            okLabel = stringResource(R.string.sleep_pick_save),
            cancelLabel = stringResource(R.string.sleep_pick_cancel),
            onPicked = {
                onAdd(LocalTime.ofSecondOfDay(fellAsleep.toLong()), it)
                picking = SleepPick.NONE
            },
            onDismiss = { picking = SleepPick.NONE },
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
