package com.karan.anuj.feature.task.focus

import android.media.RingtoneManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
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
import com.karan.anuj.core.domain.task.FocusPlan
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Where a focus session stands.
 *
 * @property endsAt when the running stretch ends; null while it waits to be started or is paused
 * @property leftMillis how long the stretch has left while it is not running
 */
data class FocusSession(
    val phase: FocusPhase = FocusPhase.FOCUS,
    val roundsDone: Int = 0,
    val endsAt: Long? = null,
    val leftMillis: Long = 0,
) {
    val running: Boolean get() = endsAt != null
}

@HiltViewModel
class FocusViewModel @Inject constructor(
    savedState: SavedStateHandle,
    observeDetail: ObserveTaskDetailUseCase,
    private val preferences: TaskPreferencesUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    private val taskId = TaskId(checkNotNull(savedState.get<String>(TASK_ID_ARG)) { "Focus opened without a task id" })

    val taskName: StateFlow<String> =
        observeDetail(taskId).map { it?.task?.name.orEmpty() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val settings: StateFlow<FocusSettings> =
        preferences.observe().map { it.focus }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusSettings())

    private val _session = MutableStateFlow(FocusSession(leftMillis = minutes(FocusSettings().focusMinutes)))
    val session: StateFlow<FocusSession> = _session.asStateFlow()

    fun start(now: Long) {
        val current = _session.value
        if (!current.running) _session.value = current.copy(endsAt = now + current.leftMillis)
    }

    fun pause(now: Long) {
        val current = _session.value
        val ends = current.endsAt ?: return
        _session.value = current.copy(endsAt = null, leftMillis = (ends - now).coerceAtLeast(0))
    }

    /**
     * The running stretch is over, or skipped: the next one is set up and,
     * where the settings say so, started at once.
     */
    fun next(now: Long) {
        val current = _session.value
        val chosen = settings.value
        val (phase, rounds) = FocusPlan.after(current.phase, current.roundsDone, chosen)
        val length = minutes(chosen.minutesOf(phase))
        _session.value = FocusSession(phase, rounds, endsAt = if (chosen.nextStartsItself(current.phase)) now + length else null, leftMillis = length)
    }

    /** New lengths apply at once to a stretch that has not started; a running one keeps its own. */
    fun save(changed: FocusSettings) {
        writes.launch { preferences.setFocus(changed) }
        val current = _session.value
        if (!current.running) _session.value = current.copy(leftMillis = minutes(changed.minutesOf(current.phase)))
    }

    /** The settings are read from storage after the screen opens, so a waiting first stretch takes their length. */
    fun settle(loaded: FocusSettings) {
        val current = _session.value
        if (!current.running && current.roundsDone == 0 && current.phase == FocusPhase.FOCUS) {
            _session.value = current.copy(leftMillis = minutes(loaded.focusMinutes))
        }
    }

    private fun minutes(count: Int): Long = count * MILLIS_PER_MINUTE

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
 * the gear. The screen stays on while the time runs.
 */
@Composable
fun FocusScreen(onBack: () -> Unit, viewModel: FocusViewModel = hiltViewModel()) {
    val name by viewModel.taskName.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current

    LaunchedEffect(settings) { viewModel.settle(settings) }

    /** Ticks while running; at the end it sounds and buzzes as set, then moves on. */
    LaunchedEffect(session.endsAt) {
        val ends = session.endsAt ?: return@LaunchedEffect
        while (System.currentTimeMillis() < ends) {
            now = System.currentTimeMillis()
            delay(TICK_MILLIS)
        }
        now = System.currentTimeMillis()
        if (settings.sound) runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
        if (settings.vibrate) {
            runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(BUZZ_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
        viewModel.next(now)
    }

    val view = LocalView.current
    DisposableEffect(session.running) {
        view.keepScreenOn = session.running
        onDispose { view.keepScreenOn = false }
    }

    val left = session.endsAt?.let { (it - now).coerceAtLeast(0) } ?: session.leftMillis
    val total = settings.minutesOf(session.phase) * MILLIS_PER_MINUTE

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
            Text(name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(RowGap))
            Text(
                stringResource(
                    when (session.phase) {
                        FocusPhase.FOCUS -> R.string.focus_phase_focus
                        FocusPhase.SHORT_BREAK -> R.string.focus_phase_short
                        FocusPhase.LONG_BREAK -> R.string.focus_phase_long
                    },
                ),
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
            Row(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton(
                    text = stringResource(R.string.focus_skip),
                    icon = Icons.Filled.SkipNext,
                    onClick = { viewModel.next(System.currentTimeMillis()) },
                    modifier = Modifier.weight(1f),
                )
                if (session.running) {
                    PrimaryButton(text = stringResource(R.string.focus_pause), icon = Icons.Filled.Pause, onClick = {
                        viewModel.pause(System.currentTimeMillis())
                    }, modifier = Modifier.weight(1f))
                } else {
                    PrimaryButton(text = stringResource(R.string.focus_start), icon = Icons.Filled.PlayArrow, onClick = {
                        now = System.currentTimeMillis()
                        viewModel.start(now)
                    }, modifier = Modifier.weight(1f))
                }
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

/** "25:00", "4:59": the time left as a clock shows it. */
private fun clockOf(millis: Long): String {
    val seconds = (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

private const val TICK_MILLIS = 250L
private const val BUZZ_MILLIS = 600L
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val SECONDS_PER_MINUTE = 60
private val RingSize = 240.dp
private val RingStroke = 8.dp
