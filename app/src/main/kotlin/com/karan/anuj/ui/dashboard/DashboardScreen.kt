package com.karan.anuj.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.R
import com.karan.anuj.core.domain.task.ObserveInboxUseCase
import com.karan.anuj.core.domain.task.ObserveTodayUseCase
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.track.ObserveTrackedDaysUseCase
import com.karan.anuj.core.domain.track.TrackedSpan
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.ValueRow
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.ui.track.DayFormat
import com.karan.anuj.ui.track.LastWeek
import com.karan.anuj.ui.track.Words
import com.karan.anuj.ui.track.worded
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val RingSize = 92.dp
private val RingStroke = 10.dp
private const val FULL_TURN = 360f
private const val RING_STARTS_AT_TOP = -90f
private const val PERCENT = 100
private const val RING_FILLS_IN_MILLIS = 600

/**
 * The trackers shown on the first screen: the ones looked at through the
 * day. Food, weight, blood pressure and the journal are written to now and
 * then, so they are kept on the Track page and off the day's glance.
 */
private val OnHome = setOf(Tracker.Steps, Tracker.Sleep, Tracker.Water, Tracker.Meditation)

/**
 * Everything the first screen shows, read together so it is one picture of
 * the day being looked at.
 *
 * @property done how many of the day's tasks are finished
 * @property left how many are still open
 * @property next the open task that comes up soonest, if any has a time; only given for today
 * @property week every tracker over the days of the strip
 */
data class DashboardState(
    val done: Int = 0,
    val left: Int = 0,
    val next: Task? = null,
    val week: List<TrackedSpan> = emptyList(),
    val inbox: Int = 0,
) {
    /** How much of the day's tasks is done, 0 to 1; a day with no task counts as nothing done, not as all done. */
    val share: Float get() = if (done + left == 0) 0f else done.toFloat() / (done + left)
}

/** The tasks of one day as the ring needs them: how many are done, and which are still open. */
private class DayTasks(val done: Int, val open: List<Task>, val onToday: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeToday: ObserveTodayUseCase,
    observeDays: ObserveTrackedDaysUseCase,
    observeInbox: ObserveInboxUseCase,
) : ViewModel() {

    private val lastWeek = LastWeek()
    val today: LocalDate get() = lastWeek.today
    val days: List<LocalDate> get() = lastWeek.days

    private val _picked = MutableStateFlow(lastWeek.today)
    val picked: StateFlow<LocalDate> = _picked.asStateFlow()

    fun pick(day: LocalDate) {
        _picked.value = day
    }

    /**
     * The tasks of the day being looked at. For today the open ones include
     * those left over from before, since they are still today's to do; for
     * an earlier day they are only the ones that were due on it and are
     * still open, so the ring says how that day went.
     */
    private val tasks = _picked.flatMapLatest { day ->
        val onToday = day == lastWeek.today
        observeToday(day, lastWeek.startOf(day), lastWeek.startOf(day.plusDays(1))).map { found ->
            DayTasks(found.done.size, (if (onToday) found.needsDecision + found.due else found.due).map { it.task }, onToday)
        }
    }

    val state: StateFlow<DashboardState> =
        combine(tasks, observeDays(lastWeek.edges), observeInbox()) { day, week, inbox ->
            DashboardState(
                done = day.done,
                left = day.open.size,
                next = day.open.takeIf { day.onToday }?.filter { it.dueTime != null }?.minByOrNull { it.dueTime ?: LocalTime.MAX },
                week = week,
                inbox = inbox.size,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())
}

/** The places the first screen leads to. One callback each, so the screen knows nothing of routes. */
class DashboardLinks(
    val tasks: () -> Unit,
    val tracker: (Tracker, LocalDate) -> Unit,
    val track: () -> Unit,
    val inbox: () -> Unit,
    val notes: () -> Unit,
    val agenda: () -> Unit,
)

/**
 * The screen the app opens on: a day at a glance. The days to look at, a
 * ring for how much of the day's tasks is done, then a line for each thing
 * tracked through the day, then the ways on to the rest. Nothing is put in here;
 * every line is a way in to the page it came from, opened on the same day.
 */
@Composable
fun DashboardScreen(links: DashboardLinks, actions: @Composable RowScope.() -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val index = viewModel.days.indexOf(picked)
    val onToday = picked == viewModel.today
    OneHandList(title = greeting(), actions = actions) {
        item(key = "week") { WeekStrip(viewModel.days, picked, viewModel::pick) }
        item(key = "tasks") {
            TasksOfDay(
                state = state,
                title = if (onToday) stringResource(R.string.dashboard_tasks) else picked.format(DayFormat),
                nothing = stringResource(if (onToday) R.string.dashboard_no_tasks else R.string.dashboard_no_tasks_that_day),
                onOpen = links.tasks,
            )
        }
        items(state.week.filter { it.tracker in OnHome }, key = { it.tracker.key }) { span ->
            val words = Words[span.tracker] ?: return@items
            val day = span.days.getOrNull(index) ?: return@items
            ValueRow(label = stringResource(words.name), value = day.summary.worded(words), onClick = { links.tracker(span.tracker, picked) }, icon = words.icon)
        }
        item(key = "all-tracking") {
            ValueRow(label = stringResource(R.string.dashboard_all_tracking), value = "", onClick = links.track, icon = Icons.Filled.Insights)
        }
        item(key = "more") { SectionTitle(stringResource(R.string.dashboard_more)) }
        item(key = "inbox") {
            ValueRow(label = stringResource(R.string.nav_inbox), value = state.inbox.toString(), onClick = links.inbox, icon = Icons.Filled.Inbox)
        }
        item(key = "notes") {
            ValueRow(label = stringResource(R.string.menu_notes), value = "", onClick = links.notes, icon = Icons.AutoMirrored.Filled.StickyNote2)
        }
        item(key = "agenda") {
            ValueRow(label = stringResource(R.string.agenda_title), value = "", onClick = links.agenda, icon = Icons.Filled.Event)
        }
    }
}

@Composable
private fun greeting(): String = stringResource(
    when (LocalTime.now().hour) {
        in 5..11 -> R.string.dashboard_morning
        in 12..16 -> R.string.dashboard_afternoon
        in 17..20 -> R.string.dashboard_evening
        else -> R.string.dashboard_night
    },
)

/** The ring of the day's tasks, with what is left and, for today, what comes next beside it. */
@Composable
private fun TasksOfDay(state: DashboardState, title: String, nothing: String, onOpen: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    /** The ring fills to its share when the screen opens and when a task is ticked, so progress is seen to happen. */
    val share by animateFloatAsState(state.share, animationSpec = tween(RING_FILLS_IN_MILLIS), label = "tasks ring")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .clickable(onClick = onOpen)
            .padding(RowGap),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
            Canvas(modifier = Modifier.size(RingSize)) {
                val stroke = Stroke(RingStroke.toPx(), cap = StrokeCap.Round)
                val inset = RingStroke.toPx() / 2
                val arcSize = Size(size.width - RingStroke.toPx(), size.height - RingStroke.toPx())
                drawArc(track, RING_STARTS_AT_TOP, FULL_TURN, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                drawArc(ring, RING_STARTS_AT_TOP, FULL_TURN * share, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
            }
            Text(stringResource(R.string.dashboard_percent, (state.share * PERCENT).toInt()), style = MaterialTheme.typography.titleLarge)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                if (state.done + state.left == 0) {
                    nothing
                } else {
                    stringResource(R.string.dashboard_tasks_done, state.done, state.done + state.left)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            state.next?.let { next ->
                Text(
                    stringResource(R.string.dashboard_next, next.dueTime?.format(TimeFormat).orEmpty(), next.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
