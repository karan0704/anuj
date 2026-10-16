package com.karan.anuj.feature.reminder.timer

import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.settings.AppSettings
import com.karan.anuj.core.domain.settings.ObserveSettingsUseCase
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.reminder.R
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class TimerViewModel @Inject constructor(
    observeSettings: ObserveSettingsUseCase,
    val timer: ReminderTimer,
) : ViewModel() {
    val app: StateFlow<AppSettings> = observeSettings().stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
}

/**
 * The timer of a reminder on the whole screen, opened by tapping its
 * countdown: the name, the time left in large figures and a ring that
 * empties. It shows over the lock screen, like a reminder's own screen,
 * and closes by itself when the time is up.
 */
@AndroidEntryPoint
class TimerActivity : ComponentActivity() {

    private val viewModel: TimerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) setShowWhenLocked(true)
        val running = viewModel.timer.running()
        if (running == null) {
            finish()
            return
        }
        setContent {
            val app by viewModel.app.collectAsStateWithLifecycle()
            val dark = when (app.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            AnujTheme(darkTheme = dark, palette = AnujPalette.named(app.colourStyle.name), textScaleFactor = app.textScale.factor) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TimerScreen(
                        timer = running,
                        onStop = {
                            viewModel.timer.stop()
                            finish()
                        },
                        onOver = ::finish,
                    )
                }
            }
        }
    }
}

/**
 * A timer counting down: its name, the time left in large figures and a
 * ring that empties, with Stop. Used on its own screen and inside the
 * reminder's ringing screen.
 *
 * @param onOver called a moment after the time is up
 * @param overActions what is offered once the time is up, such as Close; nothing by default
 */
@Composable
internal fun TimerScreen(timer: RunningTimer, onStop: () -> Unit, onOver: () -> Unit, overActions: @Composable () -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val left = (timer.endsAt - now).coerceAtLeast(0)
    val total = (timer.seconds * ReminderTimer.MILLIS_PER_SECOND).coerceAtLeast(1)
    LaunchedEffect(timer) {
        while (System.currentTimeMillis() < timer.endsAt) {
            delay(TICK_MILLIS)
            now = System.currentTimeMillis()
        }
        now = System.currentTimeMillis()
        delay(OVER_SHOWN_MILLIS)
        onOver()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(timer.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(GroupGap))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
            CircularProgressIndicator(
                progress = { left.toFloat() / total },
                strokeWidth = RingStroke,
                modifier = Modifier.size(RingSize),
            )
            Text(
                if (left == 0L) stringResource(R.string.timer_over) else clockOf(left),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(GroupGap))
        if (left > 0) SecondaryButton(text = stringResource(R.string.timer_stop), icon = Icons.Filled.Stop, onClick = onStop) else overActions()
        Spacer(Modifier.height(RowGap))
    }
}

/** "0:30", "12:05", "1:02:05": the time left as a clock shows it. */
private fun clockOf(millis: Long): String {
    val seconds = (millis + ReminderTimer.MILLIS_PER_SECOND - 1) / ReminderTimer.MILLIS_PER_SECOND
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** "30 s", "1 min 30 s", "1 h 5 min": a timer's length in words. */
fun timerText(resources: Resources, seconds: Int): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    return listOfNotNull(
        h.takeIf { it > 0 }?.let { resources.getString(R.string.timer_hours, it) },
        m.takeIf { it > 0 }?.let { resources.getString(R.string.timer_minutes, it) },
        s.takeIf { it > 0 }?.let { resources.getString(R.string.timer_seconds, it) },
    ).joinToString(" ")
}

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val TICK_MILLIS = 200L
private const val OVER_SHOWN_MILLIS = 1_500L
private val RingSize = 240.dp
private val RingStroke = 8.dp
