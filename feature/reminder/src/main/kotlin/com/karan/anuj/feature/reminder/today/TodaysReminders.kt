package com.karan.anuj.feature.reminder.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.reminder.AnswerReminderUseCase
import com.karan.anuj.core.domain.reminder.ObserveTodaysRemindersUseCase
import com.karan.anuj.core.domain.reminder.ReminderId
import com.karan.anuj.core.domain.reminder.TodayReminder
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.clockLabel
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.core.ui.components.rememberNow
import com.karan.anuj.feature.reminder.R
import com.karan.anuj.feature.reminder.platform.ReminderRunner
import com.karan.anuj.feature.reminder.platform.ReminderToOpen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodaysRemindersViewModel @Inject constructor(
    observeToday: ObserveTodaysRemindersUseCase,
    private val answer: AnswerReminderUseCase,
    private val runner: ReminderRunner,
    private val toOpen: ReminderToOpen,
) : ViewModel() {

    /** Raised when the screen comes back, so a list read yesterday is read again for today. */
    private val looks = MutableStateFlow(0)

    val today: StateFlow<List<TodayReminder>> =
        looks.flatMapLatest { observeToday() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun lookAgain() = looks.update { it + 1 }

    fun done(id: ReminderId) {
        runner.launch { answer.done(id) }
    }

    /** Asks the reminders screen to open this one; the screen takes it up when it is next shown. */
    fun open(id: ReminderId) {
        runner.launch { toOpen.ids.send(id) }
    }
}

/**
 * Today's regular reminders, as rows for the Tasks screen's list. The task
 * feature does not know reminders exist; the app hands these rows to it.
 */
class TodaysReminders internal constructor(
    private val today: List<TodayReminder>,
    private val onDone: (ReminderId) -> Unit,
    private val onOpen: (ReminderId) -> Unit,
) {
    val isEmpty: Boolean get() = today.isEmpty()

    fun rows(scope: LazyListScope) = with(scope) {
        if (today.isEmpty()) return@with
        item(key = "reminders-today-title") { SectionTitle(stringResource(R.string.today_reminders_title)) }
        items(today, key = { "reminder-today-${it.reminder.id.value}" }) { item -> TodayReminderRow(item, onDone, onOpen) }
    }
}

/** @param onOpen takes the user to the reminders screen, where the reminder that was tapped is opened */
@Composable
fun rememberTodaysReminders(onOpen: () -> Unit, viewModel: TodaysRemindersViewModel = hiltViewModel()): TodaysReminders {
    val today by viewModel.today.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.lookAgain()
        onPauseOrDispose {}
    }
    /** The app can stay open past midnight; the list is read again for the new day. */
    val date = rememberNow().toLocalDate()
    LaunchedEffect(date) { viewModel.lookAgain() }
    return TodaysReminders(today, viewModel::done) {
        viewModel.open(it)
        onOpen()
    }
}

/**
 * One reminder in today's list: its name, its times today, and a box that
 * can be ticked while it is waiting for an answer. Ticking it is the same as
 * "Done" on its notification; tapping the row itself opens the reminder,
 * as tapping a task opens the task.
 */
@Composable
private fun TodayReminderRow(item: TodayReminder, onDone: (ReminderId) -> Unit, onOpen: (ReminderId) -> Unit) {
    val tickLabel = stringResource(R.string.today_reminder_tick, item.reminder.title)
    val times = item.times.map { clockLabel(it) }.joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .heightIn(min = MinTouchTarget)
            .clickable { onOpen(item.reminder.id) }
            .padding(end = RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = false,
            onCheckedChange = { onDone(item.reminder.id) },
            enabled = item.waiting,
            modifier = Modifier.semantics { contentDescription = tickLabel },
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(item.reminder.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = when {
                    item.skippedToday -> stringResource(R.string.today_reminder_skipped)
                    item.waiting -> stringResource(R.string.today_reminder_waiting, times)
                    else -> times
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (item.waiting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
