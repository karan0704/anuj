package com.karan.anuj.ui.dashboard

import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import com.karan.anuj.core.ui.components.riseIn
import com.karan.anuj.core.ui.components.rememberEntrance
import com.karan.anuj.screens.area
import com.karan.anuj.screens.LocalScreens
import com.karan.anuj.screens.Area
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
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackGoalStore
import com.karan.anuj.core.domain.track.TrackedDay
import com.karan.anuj.core.domain.track.TrackedSpan
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.goalOf
import com.karan.anuj.core.domain.track.shareOf
import com.karan.anuj.core.domain.track.size
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.ValueRow
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.ui.track.DayFormat
import com.karan.anuj.ui.track.LastWeek
import com.karan.anuj.ui.track.NOTHING_MARK
import com.karan.anuj.ui.track.TrackerWords
import com.karan.anuj.ui.track.Words
import com.karan.anuj.ui.track.worded
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DecimalFormat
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
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.core.ui.theme.colour
import com.karan.anuj.core.ui.theme.LocalPalette
import com.karan.anuj.core.ui.components.doodleWall
import com.karan.anuj.core.ui.theme.Palette
import com.karan.anuj.core.ui.components.GardenBed
import com.karan.anuj.core.ui.components.cornerSprig
import com.karan.anuj.core.ui.components.bloomOn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import com.karan.anuj.core.ui.components.FloatingOrigami
import com.karan.anuj.core.ui.components.ScreenPadding

private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val RingSize = 92.dp
private val RingStroke = 10.dp
private const val FULL_TURN = 360f
private const val RING_STARTS_AT_TOP = -90f
private const val PERCENT = 100
private const val RING_FILLS_IN_MILLIS = 600
private const val LONGEST_SHOWN_IN_MINUTES = 10.0
private const val MINUTES_PER_HOUR = 60.0
private val WholeFormat = DecimalFormat("#,##0")
private val OnePlaceFormat = DecimalFormat("0.0")
private val SittingNames = listOf(
    R.string.meditate_kind_breath,
    R.string.meditate_kind_body_scan,
    R.string.meditate_kind_mantra,
    R.string.meditate_kind_loving_kindness,
    R.string.meditate_kind_vipassana,
    R.string.meditate_kind_walking,
)
private val ExerciseNames =
    listOf(R.string.breath_anulom_vilom, R.string.breath_box, R.string.breath_four_seven_eight, R.string.breath_kapalbhati)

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
 * @property goals the goals the user has set; a tracker not in it has its usual goal
 */
data class DashboardState(
    val done: Int = 0,
    val left: Int = 0,
    val next: Task? = null,
    val week: List<TrackedSpan> = emptyList(),
    val inbox: Int = 0,
    val goals: Map<Tracker, Double> = emptyMap(),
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
    goalStore: TrackGoalStore,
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
        combine(tasks, observeDays(lastWeek.edges), observeInbox(), goalStore.goals) { day, week, inbox, goals ->
            DashboardState(
                done = day.done,
                left = day.open.size,
                next = day.open.takeIf { day.onToday }?.filter { it.dueTime != null }?.minByOrNull { it.dueTime ?: LocalTime.MAX },
                week = week,
                inbox = inbox.size,
                goals = goals,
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
    /** Opens Focus with no task, to start work at once. */
    val focus: () -> Unit,
)

/**
 * The screen the app opens on: a day at a glance. The days to look at, a
 * ring for how much of the day's tasks is done, then a line for each thing
 * tracked through the day, then the ways on to the rest. Nothing is put in here;
 * every line is a way in to the page it came from, opened on the same day.
 */
@Composable
fun DashboardScreen(
    links: DashboardLinks,
    actions: @Composable RowScope.() -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val index = viewModel.days.indexOf(picked)
    val onToday = picked == viewModel.today
    /**
     * Home wears the garden look: soft colours, a sprig on the day's card,
     * a bed of leaves and flowers under the last row. Assumption pending confirmation:
     * tried on Home only before it spreads to other screens.
     */
    val screens = LocalScreens.current
    /** The page builds itself in front of the eyes each time it opens: every part rises into place a moment after the one above. */
    val entrance = rememberEntrance()
    CompositionLocalProvider(LocalPalette provides Palette.GARDEN) {
    OneHandList(title = greeting(), actions = actions, modifier = Modifier.doodleWall()) {
        item(key = "week") { WeekStrip(viewModel.days, picked, viewModel::pick, modifier = Modifier.riseIn(0, entrance)) }
        item(key = "tasks") {
            Box(Modifier.riseIn(1, entrance)) {
            TasksOfDay(
                state = state,
                title = if (onToday) stringResource(R.string.dashboard_tasks) else picked.format(DayFormat),
                nothing = stringResource(if (onToday) R.string.dashboard_no_tasks else R.string.dashboard_no_tasks_that_day),
                onOpen = links.tasks,
            )
            }
        }
        items(state.week.filter { it.tracker in OnHome && it.tracker.area() in screens }, key = { it.tracker.key }) { span ->
            val words = Words[span.tracker] ?: return@items
            val day = span.days.getOrNull(index) ?: return@items
            val shown = homeValue(day, words)
            ValueRow(
                modifier = Modifier.riseIn(2 + Tracker.all.indexOf(span.tracker), entrance),
                label = stringResource(words.name),
                value = shown.text,
                onClick = { links.tracker(span.tracker, picked) },
                icon = words.icon,
                feature = words.feature,
                liquid = span.tracker == Tracker.Water,
                valueIcons = shown.icons,
                progress = day.summary.shareOf(state.goals.goalOf(span.tracker)),
            )
        }
        if (Tracker.all.any { it.area() in screens }) item(key = "all-tracking") {
            ValueRow(
                modifier = Modifier.riseIn(6, entrance),
                label = stringResource(R.string.dashboard_all_tracking), value = "", onClick = links.track, icon = Icons.Filled.Insights, feature = Feature.TRACK)
        }
        item(key = "more") {
            /** A paper crane floats at the end of the heading, in the open space the words leave. */
            Box(modifier = Modifier.fillMaxWidth().riseIn(7, entrance)) {
                SectionTitle(stringResource(R.string.dashboard_more))
                FloatingOrigami(modifier = Modifier.align(Alignment.BottomEnd).padding(end = ScreenPadding, bottom = TextGap))
            }
        }
        if (Area.INBOX in screens) item(key = "inbox") {
            ValueRow(
                modifier = Modifier.riseIn(8, entrance),
                label = stringResource(R.string.nav_inbox), value = state.inbox.toString(), onClick = links.inbox, icon = Icons.Filled.Inbox, feature = Feature.INBOX)
        }
        item(key = "notes") {
            ValueRow(
                modifier = Modifier.riseIn(9, entrance),
                label = stringResource(R.string.menu_notes), value = "", onClick = links.notes, icon = Icons.AutoMirrored.Filled.StickyNote2, feature = Feature.NOTES)
        }
        item(key = "focus") {
            ValueRow(
                modifier = Modifier.riseIn(10, entrance),
                label = stringResource(R.string.dashboard_focus), value = "", onClick = links.focus, icon = Icons.Filled.Timer, feature = Feature.FOCUS)
        }
        if (Area.AGENDA in screens) item(key = "agenda") {
            ValueRow(
                modifier = Modifier.riseIn(10, entrance),
                label = stringResource(R.string.agenda_title), value = "", onClick = links.agenda, icon = Icons.Filled.Event, feature = Feature.AGENDA)
        }
        item(key = "garden") { GardenBed(modifier = Modifier.padding(top = RowGap).riseIn(11, entrance)) }
    }
    }
}

/** What a tracker's row says on the first screen: a short figure, and icons where an icon says it quicker than a word. */
private class HomeValue(val text: String, val icons: List<ImageVector> = emptyList())

/**
 * The day's figure for one tracker, worded for a glance: steps with the
 * distance they come to, sleep in hours, water as a number and a glass,
 * meditation as its time and an icon for each kind sat.
 */
@Composable
private fun homeValue(day: TrackedDay, words: TrackerWords): HomeValue {
    val amount = day.summary.size
    if (amount <= 0.0) return HomeValue(NOTHING_MARK)
    return when (day.tracker) {
        Tracker.Steps -> HomeValue(
            stringResource(R.string.dashboard_steps_value, WholeFormat.format(amount), OnePlaceFormat.format(StepFigures(amount.toInt()).kilometres)),
        )
        Tracker.Sleep -> HomeValue(stringResource(R.string.dashboard_hours, OnePlaceFormat.format(amount)))
        Tracker.Water -> HomeValue(WholeFormat.format(amount))
        Tracker.Meditation -> {
            /** A short sitting reads best in minutes; a longer one in hours, as sleep is. */
            val time = if (amount <= LONGEST_SHOWN_IN_MINUTES) {
                stringResource(R.string.dashboard_minutes, WholeFormat.format(amount))
            } else {
                stringResource(R.string.dashboard_hours, OnePlaceFormat.format(amount / MINUTES_PER_HOUR))
            }
            val kinds = meditationKinds(day.entries)
            HomeValue(if (kinds.isEmpty()) time else stringResource(R.string.dashboard_then_icons, time), kinds)
        }
        else -> HomeValue(day.summary.worded(words))
    }
}

/**
 * An icon for each kind of meditation among the day's sessions: a sitting,
 * a breathing exercise, japa. A session is told by the name it was kept
 * under; minutes typed in by hand have no name and so no icon.
 */
@Composable
private fun meditationKinds(entries: List<TrackEntry>): List<ImageVector> {
    val sittings = SittingNames.map { stringResource(it) }
    val exercises = ExerciseNames.map { stringResource(it) }
    val japa = stringResource(R.string.japa_title)
    return buildList {
        if (entries.any { entry -> sittings.any { entry.text.startsWith(it) } }) add(Icons.Filled.SelfImprovement)
        if (entries.any { entry -> exercises.any { entry.text.startsWith(it) } }) add(Icons.Filled.Air)
        if (entries.any { it.text.startsWith(japa) }) add(Icons.Filled.Spa)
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

private const val RING_REST_TINT = 0.18f
private const val BLOOM_ACROSS = 0.86f
private const val BLOOM_DOWN = 0.14f

/** The ring of the day's tasks, with what is left and, for today, what comes next beside it. */
@Composable
private fun TasksOfDay(state: DashboardState, title: String, nothing: String, onOpen: () -> Unit) {
    val ring = Feature.TASKS.colour()
    /** The rest of the ring is a wash of its colour, so even an empty day shows a ring waiting to fill and not a grey gap. */
    val track = ring.copy(alpha = RING_REST_TINT)

    /** The ring fills to its share when the screen opens and when a task is ticked, so progress is seen to happen. */
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }
    val share by animateFloatAsState(if (opened) state.share else 0f, animationSpec = tween(RING_FILLS_IN_MILLIS, delayMillis = 250), label = "tasks ring")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .cornerSprig()
            .clickable(onClick = onOpen)
            .padding(RowGap),
    ) {
        /** A flower opens at the ring's shoulder each time a task of the day is ticked. */
        val bloomAt = with(LocalDensity.current) { Offset((RingSize * BLOOM_ACROSS).toPx(), (RingSize * BLOOM_DOWN).toPx()) }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize).bloomOn(state.done) { bloomAt }) {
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
