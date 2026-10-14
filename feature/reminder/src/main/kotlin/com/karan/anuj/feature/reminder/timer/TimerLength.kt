package com.karan.anuj.feature.reminder.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.WheelPicker
import com.karan.anuj.feature.reminder.R

/**
 * The "How long" line of a reminder: empty for a reminder that is only a
 * nudge, or the length of the timer its notification can start.
 */
@Composable
fun TimerLengthField(seconds: Int?, onChange: (Int?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val resources = LocalContext.current.resources
    FieldRow(
        label = stringResource(R.string.timer_length),
        value = seconds?.let { timerText(resources, it) } ?: stringResource(R.string.timer_none),
        onClick = { open = true },
        icon = Icons.Filled.Timer,
    )
    if (open) {
        TimerLengthSheet(
            seconds = seconds,
            onPick = { picked ->
                onChange(picked)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

/** Three wheels, hours, minutes and seconds, side by side; all at nought is "no timer". */
@Composable
private fun TimerLengthSheet(seconds: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val start = seconds ?: 0
    var hours by rememberSaveable { mutableIntStateOf(start / SECONDS_PER_HOUR) }
    var minutes by rememberSaveable { mutableIntStateOf(start % SECONDS_PER_HOUR / SECONDS_PER_MINUTE) }
    var secs by rememberSaveable { mutableIntStateOf(start % SECONDS_PER_MINUTE) }
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.timer_length)) {
        Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Wheel(stringResource(R.string.timer_wheel_hours), (0 until MAX_HOURS).toList(), hours, { hours = it }, Modifier.weight(1f))
                Wheel(stringResource(R.string.timer_wheel_minutes), (0 until SECONDS_PER_MINUTE).toList(), minutes, { minutes = it }, Modifier.weight(1f))
                Wheel(stringResource(R.string.timer_wheel_seconds), (0 until SECONDS_PER_MINUTE).toList(), secs, { secs = it }, Modifier.weight(1f))
            }
            val total = hours * SECONDS_PER_HOUR + minutes * SECONDS_PER_MINUTE + secs
            PrimaryButton(
                text = stringResource(R.string.reminder_ok),
                icon = Icons.Filled.Check,
                onClick = { onPick(total.takeIf { it > 0 }) },
            )
            if (seconds != null) SecondaryButton(text = stringResource(R.string.timer_none), icon = Icons.Filled.Close, onClick = { onPick(null) })
        }
    }
}

@Composable
private fun Wheel(name: String, options: List<Int>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WheelPicker(options = options, selected = selected, label = { it.toString() }, onSelect = onSelect)
    }
}

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val MAX_HOURS = 24
