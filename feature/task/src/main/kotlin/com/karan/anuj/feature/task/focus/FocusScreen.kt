package com.karan.anuj.feature.task.focus

import kotlinx.coroutines.flow.flowOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.foundation.layout.width
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.karan.anuj.core.domain.task.FocusSound
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.hilt.navigation.compose.hiltViewModel
import com.karan.anuj.core.domain.task.FocusPhase
import com.karan.anuj.core.domain.task.FocusSettings
import com.karan.anuj.core.domain.task.ObserveTaskDetailUseCase
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.Stepper
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import com.karan.anuj.feature.task.focus.chai.ChaiRoom
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class FocusViewModel @Inject constructor(
    savedState: SavedStateHandle,
    observeDetail: ObserveTaskDetailUseCase,
    private val preferences: TaskPreferencesUseCase,
    private val timer: FocusTimer,
    private val writes: WriteScope,
) : ViewModel() {

    private val taskId = TaskId(checkNotNull(savedState.get<String>(TASK_ID_ARG)) { "Focus opened without a task id" })

    /** A session without a task has no name; the screen and the notification call it "Focus" then. */
    val taskName: StateFlow<String> =
        (if (taskId.value == FocusRun.FREE_FOCUS) flowOf("") else observeDetail(taskId).map { it?.task?.name.orEmpty() })
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val settings: StateFlow<FocusSettings> =
        preferences.observe().map { it.focus }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusSettings())

    /** The session that is on, whichever task it belongs to. */
    val running: StateFlow<FocusRun?> = timer.run

    /** This task's session; before one is started, a first focus round waiting to begin. */
    val session: StateFlow<FocusRun> = combine(timer.run, settings, taskName) { run, chosen, name ->
        run?.takeIf { it.taskId == taskId.value } ?: FocusRun(taskId.value, name, leftMillis = chosen.focusMinutes * MILLIS_PER_MINUTE)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusRun(taskId.value, "", leftMillis = FocusSettings().focusMinutes * MILLIS_PER_MINUTE))

    fun start(now: Long) {
        writes.launch { timer.start(taskId.value, taskName.value, now) }
    }

    fun startWarmUp(now: Long) = timer.startWarmUp(taskId.value, taskName.value, now)

    fun pause(now: Long) = timer.pause(now)

    fun skip(now: Long) {
        writes.launch { timer.skip(now) }
    }

    fun stop() = timer.stop()

    fun notificationsAllowed(): Boolean = timer.notificationsAllowed()

    /** The screen saw the time run out; the timer sounds and moves on, unless its alarm already did. */
    fun finishIfDue(now: Long) {
        writes.launch { timer.finishIfDue(now) }
    }

    /** New lengths apply at once to a stretch that has not started; a started one keeps its own. */
    fun save(changed: FocusSettings) {
        writes.launch { preferences.setFocus(changed) }
        timer.settingsChanged(changed)
    }

    companion object {
        const val TASK_ID_ARG = "taskId"
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}

/**
 * Focus on one task for a set time, then rest, as in the Pomodoro way of
 * working: focus rounds and short breaks, and a long break after every few
 * rounds. Every length, the number of rounds, the sound, the vibration and
 * whether the next stretch starts by itself are the user's to change behind
 * the gear. The session lives in [FocusTimer], so it keeps running, or stays
 * paused, after this screen is left. The screen stays on while the time runs.
 */
@Composable
fun FocusScreen(onBack: () -> Unit, viewModel: FocusViewModel = hiltViewModel()) {
    val name by viewModel.taskName.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    var switching by rememberSaveable { mutableStateOf(false) }

    /** What Switch in the "switch focus?" question starts: a full round, or just 2 minutes. */
    var switchingToWarmUp by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current

    /** Read again on coming back, so turning notifications on in the phone's settings clears the warning. */
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(running) {
        blocked = !viewModel.notificationsAllowed()
        onPauseOrDispose {}
    }

    /** Ticks while running; at the end the timer sounds and buzzes as set, then moves on. */
    LaunchedEffect(session.endsAt) {
        val ends = session.endsAt ?: return@LaunchedEffect
        while (System.currentTimeMillis() < ends) {
            now = System.currentTimeMillis()
            delay(TICK_MILLIS)
        }
        now = System.currentTimeMillis()
        viewModel.finishIfDue(now)
    }

    val view = LocalView.current
    DisposableEffect(session.running) {
        view.keepScreenOn = session.running
        onDispose { view.keepScreenOn = false }
    }

    val left = session.leftAt(now)
    val mine = running?.taskId == session.taskId
    val total = (if (session.warmUp) FocusTimer.WARM_UP_MINUTES else settings.minutesOf(session.phase)) * MILLIS_PER_MINUTE

    OneHandColumn(
        title = stringResource(R.string.focus_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = { choosing = true }) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.focus_settings))
            }
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScreenPadding),
        ) {
            Text(shownName(name), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(RowGap))
            Text(
                if (session.warmUp) stringResource(R.string.focus_warm_up) else stringResource(phaseName(session.phase)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (settings.companion) {
                Spacer(Modifier.height(RowGap))
                ChaiRoom(sound = settings.companionSound)
            }
            Spacer(Modifier.height(GroupGap))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
                CircularProgressIndicator(
                    progress = { (left.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    strokeWidth = RingStroke,
                    modifier = Modifier.size(RingSize),
                )
                Text(clockOf(left), style = MaterialTheme.typography.displayMedium)
            }
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(R.string.focus_round, session.roundsDone % settings.roundsBeforeLongBreak + if (session.phase == FocusPhase.FOCUS) 1 else 0, settings.roundsBeforeLongBreak),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(GroupGap))
            /** Skip, Pause and Stop share one row evenly, as a phone's own timer has them. */
            Row(
                horizontalArrangement = Arrangement.spacedBy(RowGap),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                /** Skipping and stopping mean something only once this task's session is on. */
                if (mine) {
                    SecondaryButton(
                        text = stringResource(R.string.focus_skip),
                        icon = Icons.Filled.SkipNext,
                        onClick = { viewModel.skip(System.currentTimeMillis()) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (session.running) {
                    PrimaryButton(text = stringResource(R.string.focus_pause), icon = Icons.Filled.Pause, onClick = {
                        viewModel.pause(System.currentTimeMillis())
                    }, modifier = Modifier.weight(1f))
                } else {
                    PrimaryButton(text = stringResource(if (mine && !session.fresh) R.string.focus_resume else R.string.focus_start), icon = Icons.Filled.PlayArrow, onClick = {
                        /** Another task's session would end: ask first. */
                        if (running != null && !mine) {
                            switchingToWarmUp = false
                            switching = true
                        } else {
                            now = System.currentTimeMillis()
                            viewModel.start(now)
                        }
                    }, modifier = Modifier.weight(1f))
                }
                if (mine) {
                    SecondaryButton(
                        text = stringResource(R.string.focus_stop),
                        icon = Icons.Filled.Stop,
                        onClick = viewModel::stop,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            /** The hardest part is starting: two minutes at once, then a full round if it goes well. */
            if (!session.running && session.fresh && session.phase == FocusPhase.FOCUS) {
                Spacer(Modifier.height(RowGap))
                TextButton(onClick = {
                    if (running != null && !mine) {
                        switchingToWarmUp = true
                        switching = true
                    } else {
                        now = System.currentTimeMillis()
                        viewModel.startWarmUp(now)
                    }
                }) {
                    Icon(Icons.Filled.Timer, contentDescription = null)
                    Spacer(Modifier.width(RowGap / 2))
                    Text(stringResource(R.string.focus_just_two))
                }
            }
            if (blocked) {
                Spacer(Modifier.height(RowGap))
                Text(
                    stringResource(R.string.focus_notifications_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }) { Text(stringResource(R.string.focus_notifications_turn_on)) }
            }
            running?.takeIf { !mine }?.let { other ->
                Spacer(Modifier.height(RowGap))
                Text(
                    stringResource(R.string.focus_other_running, shownName(other.taskName)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(R.string.focus_stay_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (choosing) {
        FocusSettingsSheet(settings = settings, onChange = viewModel::save, onDismiss = { choosing = false })
    }

    val other = running?.takeIf { !mine }
    if (switching && other != null) {
        AlertDialog(
            onDismissRequest = { switching = false },
            title = { Text(stringResource(R.string.focus_switch_title)) },
            text = { Text(stringResource(R.string.focus_switch_body, shownName(other.taskName))) },
            confirmButton = {
                TextButton(onClick = {
                    switching = false
                    now = System.currentTimeMillis()
                    if (switchingToWarmUp) viewModel.startWarmUp(now) else viewModel.start(now)
                }) { Text(stringResource(R.string.focus_switch)) }
            },
            dismissButton = {
                TextButton(onClick = { switching = false }) { Text(stringResource(R.string.focus_switch_cancel)) }
            },
        )
    }
}

/** Every part of a focus session that can be changed, each saved as it is changed. */
@Composable
private fun FocusSettingsSheet(settings: FocusSettings, onChange: (FocusSettings) -> Unit, onDismiss: () -> Unit) {
    val less = stringResource(R.string.focus_less)
    val more = stringResource(R.string.focus_more)
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.focus_settings)) {
        Column(modifier = Modifier.withinThumbReach().glideScroll(), verticalArrangement = Arrangement.spacedBy(RowGap)) {
            LengthLine(stringResource(R.string.focus_length_focus), settings.focusMinutes, less, more) { onChange(settings.copy(focusMinutes = it)) }
            LengthLine(stringResource(R.string.focus_length_short), settings.shortBreakMinutes, less, more) { onChange(settings.copy(shortBreakMinutes = it)) }
            LengthLine(stringResource(R.string.focus_length_long), settings.longBreakMinutes, less, more) { onChange(settings.copy(longBreakMinutes = it)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RowGap)) {
                Text(stringResource(R.string.focus_rounds), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Stepper(
                    value = settings.roundsBeforeLongBreak,
                    onChange = { onChange(settings.copy(roundsBeforeLongBreak = it)) },
                    range = 1..FocusSettings.MOST_ROUNDS,
                    lessLabel = less,
                    moreLabel = more,
                )
            }
            Text(stringResource(R.string.focus_noise), style = MaterialTheme.typography.bodyLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                FocusSound.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = settings.focusSound == option,
                        onClick = { onChange(settings.copy(focusSound = option)) },
                        shape = SegmentedButtonDefaults.itemShape(index, FocusSound.entries.size),
                    ) {
                        Text(
                            stringResource(
                                when (option) {
                                    FocusSound.OFF -> R.string.focus_noise_off
                                    FocusSound.WHITE -> R.string.focus_noise_white
                                    FocusSound.PINK -> R.string.focus_noise_pink
                                    FocusSound.BROWN -> R.string.focus_noise_brown
                                },
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
            SwitchRow(stringResource(R.string.focus_sound), settings.sound, { onChange(settings.copy(sound = it)) })
            SwitchRow(stringResource(R.string.focus_vibrate), settings.vibrate, { onChange(settings.copy(vibrate = it)) })
            SwitchRow(stringResource(R.string.focus_breaks_start), settings.breaksStartThemselves, { onChange(settings.copy(breaksStartThemselves = it)) })
            SwitchRow(stringResource(R.string.focus_focus_starts), settings.focusStartsItself, { onChange(settings.copy(focusStartsItself = it)) })
        }
    }
}

@Composable
private fun LengthLine(label: String, minutes: Int, less: String, more: String, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RowGap)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Stepper(
            value = minutes,
            onChange = onChange,
            range = 1..FocusSettings.MOST_MINUTES,
            lessLabel = less,
            moreLabel = more,
            valueText = stringResource(R.string.focus_minutes, minutes),
        )
    }
}

private const val TICK_MILLIS = 250L
private const val MILLIS_PER_MINUTE = 60_000L
private val RingSize = 240.dp
private val RingStroke = 8.dp

/** A session's name as shown: a session without a task has none, and is called "Focus time". */
@Composable
private fun shownName(name: String): String = name.ifBlank { stringResource(R.string.focus_free_name) }
