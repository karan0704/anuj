package com.karan.anuj.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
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
import com.karan.anuj.core.domain.track.ObserveTrackedDayUseCase
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.TrackedDay
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.ui.track.TrackWrites
import com.karan.anuj.ui.track.Words
import com.karan.anuj.ui.track.worded
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private val DateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val RingSize = 92.dp
private val RingStroke = 10.dp
private const val FULL_TURN = 360f
private const val RING_STARTS_AT_TOP = -90f
private const val PERCENT = 100
private const val TILES_PER_ROW = 2

/**
 * Everything the first screen shows, read together so it is one picture of
 * the day.
 *
 * @property done how many of today's tasks are finished
 * @property left how many are still open
 * @property next the open task that comes up soonest, if any has a time
 */
data class DashboardState(
    val done: Int = 0,
    val left: Int = 0,
    val next: Task? = null,
    val tracked: List<TrackedDay> = emptyList(),
    val inbox: Int = 0,
) {
    /** How much of today's tasks is done, 0 to 1; a day with no task counts as nothing done, not as all done. */
    val share: Float get() = if (done + left == 0) 0f else done.toFloat() / (done + left)
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeToday: ObserveTodayUseCase,
    observeDay: ObserveTrackedDayUseCase,
    observeInbox: ObserveInboxUseCase,
    private val record: RecordTrackEntryUseCase,
    private val writes: TrackWrites,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    val today: LocalDate = LocalDate.now(zone)
    private val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val state: StateFlow<DashboardState> =
        combine(observeToday(today, dayStart, dayEnd), observeDay(dayStart, dayEnd), observeInbox()) { tasks, tracked, inbox ->
            val open = tasks.needsDecision + tasks.due
            DashboardState(
                done = tasks.done.size,
                left = open.size,
                next = open.map { it.task }.filter { it.dueTime != null }.minByOrNull { it.dueTime ?: LocalTime.MAX },
                tracked = tracked,
                inbox = inbox.size,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    fun add(tracker: Tracker, amount: Double) = writes.launch { record.amount(tracker, amount) }
}

/** The places the first screen leads to. One callback each, so the screen knows nothing of routes. */
class DashboardLinks(
    val tasks: () -> Unit,
    val track: () -> Unit,
    val inbox: () -> Unit,
    val notes: () -> Unit,
    val agenda: () -> Unit,
    val meditation: () -> Unit,
)

/**
 * The screen the app opens on: the day at a glance. A ring for how much of
 * today's tasks is done, then a tile for each thing that is tracked, then
 * the ways on to the rest. Every figure is a way in: tapping it opens the
 * screen it came from. Nothing is edited here except by the one-tap "+" on
 * a tile.
 */
@Composable
fun DashboardScreen(links: DashboardLinks, actions: @Composable RowScope.() -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OneHandList(title = greeting(), actions = actions) {
        item(key = "date") {
            Text(
                viewModel.today.format(DateFormat),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
        }
        item(key = "tasks") { TasksToday(state, onOpen = links.tasks) }
        state.tracked.chunked(TILES_PER_ROW).forEach { pair ->
            item(key = "tiles-${pair.first().tracker.key}") {
                Row(modifier = Modifier.padding(horizontal = 6.dp)) {
                    pair.forEach { tracked ->
                        TrackTile(tracked, onOpen = if (tracked.tracker == Tracker.Meditation) links.meditation else links.track, onAdd = { viewModel.add(tracked.tracker, it) }, modifier = Modifier.weight(1f))
                    }
                    /** An odd tile out keeps its half of the row instead of stretching across it. */
                    if (pair.size < TILES_PER_ROW) Spacer(Modifier.weight(1f))
                }
            }
        }
        item(key = "ways-on") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
            ) {
                AssistChip(onClick = links.inbox, label = { Text(stringResource(R.string.dashboard_inbox, state.inbox)) })
                AssistChip(onClick = links.notes, label = { Text(stringResource(R.string.menu_notes)) })
                AssistChip(onClick = links.agenda, label = { Text(stringResource(R.string.agenda_title)) })
            }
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

/** The ring of today's tasks, with what is left and what comes next beside it. */
@Composable
private fun TasksToday(state: DashboardState, onOpen: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = RowGap)
            .fieldCard()
            .clickable(onClick = onOpen)
            .padding(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
            Canvas(modifier = Modifier.size(RingSize)) {
                val stroke = Stroke(RingStroke.toPx(), cap = StrokeCap.Round)
                val inset = RingStroke.toPx() / 2
                val arcSize = Size(size.width - RingStroke.toPx(), size.height - RingStroke.toPx())
                drawArc(track, RING_STARTS_AT_TOP, FULL_TURN, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                drawArc(ring, RING_STARTS_AT_TOP, FULL_TURN * state.share, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
            }
            Text(stringResource(R.string.dashboard_percent, (state.share * PERCENT).toInt()), style = MaterialTheme.typography.titleLarge)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(stringResource(R.string.dashboard_tasks), style = MaterialTheme.typography.titleMedium)
            Text(
                if (state.done + state.left == 0) {
                    stringResource(R.string.dashboard_no_tasks)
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

/**
 * One tracked thing: its name, what today comes to, a bar towards the goal
 * where there is one, and a one-tap "+" for the amount most often added.
 */
@Composable
private fun TrackTile(tracked: TrackedDay, onOpen: () -> Unit, onAdd: (Double) -> Unit, modifier: Modifier = Modifier) {
    val words = Words[tracked.tracker] ?: return
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .padding(top = 6.dp)
            .fieldCard()
            .clickable(onClick = onOpen)
            .padding(14.dp),
    ) {
        Text(stringResource(words.name), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tracked.summary.worded(words), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (tracked.tracker == Tracker.Steps) {
            val steps = ((tracked.summary as? TrackSummary.Total)?.amount ?: 0.0).toInt()
            LinearProgressIndicator(
                progress = { StepFigures(steps).progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }
        /** Only where one tap is the whole act: steps are counted, sleep has times, and meditation is done on its own page. */
        tracked.tracker.quickAmounts.firstOrNull()?.takeIf { tracked.tracker == Tracker.Water }?.let { amount ->
            AssistChip(
                onClick = { onAdd(amount) },
                label = { Text(stringResource(R.string.track_add_amount, pluralStringResource(words.unit, amount.toInt(), amount.toInt().toString()))) },
            )
        }
    }
}
