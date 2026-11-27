package com.karan.anuj.feature.task.pick

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.Energy
import com.karan.anuj.core.domain.task.PickForMeUseCase
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPicker
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ButtonPair
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.focus.FocusTimer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the last pick came back with: nothing asked yet, a task, or nothing that fits. */
sealed interface Picked {
    data object NotYet : Picked
    data class One(val task: Task) : Picked
    data object NoneFits : Picked
}

@HiltViewModel
class PickViewModel @Inject constructor(
    private val pickForMe: PickForMeUseCase,
    private val timer: FocusTimer,
) : ViewModel() {
    private val _picked = MutableStateFlow<Picked>(Picked.NotYet)
    val picked: StateFlow<Picked> = _picked.asStateFlow()
    private val skipped = mutableSetOf<TaskId>()

    fun pick(minutes: Int, energy: Energy, another: Boolean) {
        if (!another) skipped.clear()
        (picked.value as? Picked.One)?.let { if (another) skipped += it.task.id }
        viewModelScope.launch {
            _picked.value = pickForMe(LocalDate.now(), minutes, energy, skipped)?.let(Picked::One) ?: Picked.NoneFits
        }
    }

    /** Starts "just 2 minutes" on the picked task: the hardest part is starting. */
    fun startTwo(task: Task) = timer.startWarmUp(task.id.value, task.name, System.currentTimeMillis())
}

/**
 * Pick for me: two questions (how much time, how the user feels), each a
 * row of segmented buttons, then one task, with "Another" and "Start for 2
 * minutes" side by side. No list to weigh up.
 */
@Composable
internal fun PickSheet(onOpen: (TaskId) -> Unit, onDismiss: () -> Unit, viewModel: PickViewModel = hiltViewModel()) {
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(TaskPicker.MINUTE_CHOICES[1]) }
    var energy by rememberSaveable { mutableStateOf(Energy.MEDIUM) }
    var started by rememberSaveable { mutableStateOf(false) }

    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.pick_title)) {
        Text(stringResource(R.string.pick_time), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(RowGap / 2))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            TaskPicker.MINUTE_CHOICES.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = minutes == option,
                    onClick = { minutes = option },
                    shape = SegmentedButtonDefaults.itemShape(index, TaskPicker.MINUTE_CHOICES.size),
                ) { Text(stringResource(R.string.pick_minutes, option), maxLines = 1) }
            }
        }
        Spacer(Modifier.height(RowGap))
        Text(stringResource(R.string.pick_energy), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(RowGap / 2))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            Energy.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = energy == option,
                    onClick = { energy = option },
                    shape = SegmentedButtonDefaults.itemShape(index, Energy.entries.size),
                ) {
                    Text(
                        stringResource(
                            when (option) {
                                Energy.LOW -> R.string.pick_energy_low
                                Energy.MEDIUM -> R.string.pick_energy_medium
                                Energy.HIGH -> R.string.pick_energy_high
                            },
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(RowGap))
        when (val now = picked) {
            Picked.NotYet -> PrimaryButton(
                text = stringResource(R.string.pick_go),
                icon = Icons.Filled.AutoAwesome,
                onClick = { viewModel.pick(minutes, energy, another = false) },
                modifier = Modifier.fillMaxWidth(),
            )
            Picked.NoneFits -> {
                Text(stringResource(R.string.pick_none), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(RowGap))
                PrimaryButton(
                    text = stringResource(R.string.pick_go),
                    icon = Icons.Filled.AutoAwesome,
                    onClick = { viewModel.pick(minutes, energy, another = false) },
                )
            }
            is Picked.One -> {
                SettingsGroup(stringResource(R.string.pick_this)) {
                    SettingsLink(
                        label = now.task.name,
                        value = now.task.estimatedMinutes?.let { stringResource(R.string.pick_minutes, it) },
                        onClick = { onOpen(now.task.id) },
                        detail = stringResource(R.string.pick_open),
                    )
                }
                if (started) {
                    Text(stringResource(R.string.pick_started), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(RowGap))
                }
                ButtonPair(
                    negative = stringResource(R.string.pick_another),
                    onNegative = {
                        started = false
                        viewModel.pick(minutes, energy, another = true)
                    },
                    positive = stringResource(R.string.pick_start),
                    onPositive = {
                        viewModel.startTwo(now.task)
                        started = true
                    },
                    negativeIcon = Icons.Filled.Refresh,
                    positiveIcon = Icons.Filled.Timer,
                )
                TextButton(onClick = { onOpen(now.task.id) }) { Text(stringResource(R.string.pick_open)) }
            }
        }
    }
}
