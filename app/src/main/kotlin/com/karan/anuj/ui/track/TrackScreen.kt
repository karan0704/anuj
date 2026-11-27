package com.karan.anuj.ui.track

import com.karan.anuj.screens.area
import com.karan.anuj.screens.LocalScreens
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.Modifier
import com.karan.anuj.R
import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.core.domain.reminder.SyncRemindersUseCase
import com.karan.anuj.core.domain.track.DeleteTrackEntryUseCase
import com.karan.anuj.core.domain.track.EditTrackEntryUseCase
import com.karan.anuj.core.domain.track.ObserveTrackedDaysUseCase
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.RestStretch
import com.karan.anuj.core.domain.track.SleepNowStore
import com.karan.anuj.core.domain.track.StepReadingStore
import com.karan.anuj.core.domain.track.StepSource
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackGoalStore
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.TrackedSpan
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.goalOf
import com.karan.anuj.core.domain.track.shareOf
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.ValueRow
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.steps.PhoneRestHistory
import com.karan.anuj.steps.WatchService
import com.karan.anuj.steps.sleepLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.karan.anuj.core.ui.theme.Feature

/** Where a record is written so that it is kept even if the screen is left the moment after the tap. */
@Singleton
class TrackWrites @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}

/**
 * The days a screen can look at: today and the six before it, fixed when
 * the screen opens. Home, the Track list and each tracker's page all take
 * their days from here, so the week strip shows the same days on all three.
 */
class LastWeek(private val zone: ZoneId = ZoneId.systemDefault()) {
    val today: LocalDate = LocalDate.now(zone)

    /** Oldest first, so today is at the end of the strip. */
    val days: List<LocalDate> = (DAYS - 1 downTo 0).map { today.minusDays(it.toLong()) }

    /** The instant each day begins and, last, the instant today ends. */
    val edges: List<Long> = (days + today.plusDays(1)).map(::startOf)

    fun startOf(day: LocalDate): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** The day a screen was opened on, as its route carried it; today when it carried none or one outside the week. */
    fun dayFrom(epochDay: Long?): LocalDate = epochDay?.let(LocalDate::ofEpochDay)?.takeIf { it in days } ?: today

    /**
     * The moment something put in on [day] belongs to: now for today, shown
     * as null, and the same time of day for an earlier day, so the entries
     * of that day stay in the order they were put in.
     */
    fun momentOn(day: LocalDate): Long? =
        day.takeIf { it != today }?.atTime(LocalTime.now(zone))?.atZone(zone)?.toInstant()?.toEpochMilli()

    fun millisOf(day: LocalDate, time: LocalTime): Long = day.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private companion object {
        const val DAYS = 7
    }
}

/**
 * Behind both the Track list and one tracker's page: the week of every
 * tracker, the day being looked at, and everything that can be put in.
 */
@HiltViewModel
class TrackViewModel @Inject constructor(
    savedState: SavedStateHandle,
    observeDays: ObserveTrackedDaysUseCase,
    private val record: RecordTrackEntryUseCase,
    private val deleteEntry: DeleteTrackEntryUseCase,
    private val editEntry: EditTrackEntryUseCase,
    private val writes: TrackWrites,
    private val stepSource: StepSource,
    private val stepStore: StepReadingStore,
    private val restHistory: PhoneRestHistory,
    private val goalStore: TrackGoalStore,
    private val sleepNow: SleepNowStore,
    private val syncReminders: SyncRemindersUseCase,
) : ViewModel() {

    private val lastWeek = LastWeek()
    val today: LocalDate get() = lastWeek.today
    val days: List<LocalDate> get() = lastWeek.days

    private val _picked = MutableStateFlow(lastWeek.dayFrom(savedState.get<Long>(DAY_ARG)?.takeIf { it >= 0 }))
    val picked: StateFlow<LocalDate> = _picked.asStateFlow()

    fun pick(day: LocalDate) {
        _picked.value = day
    }

    val week: StateFlow<List<TrackedSpan>> =
        observeDays(lastWeek.edges).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** When the sleep under way began, if the user has said they are going to sleep and not yet that they are awake. */
    val sleepingSince: StateFlow<Long?> = sleepNow.since.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "I am going to sleep now": the moment is kept, and nothing is recorded until waking. Reminders are held from now. */
    fun sleepNow() = writes.launch {
        sleepNow.begin(System.currentTimeMillis())
        syncReminders()
    }

    /** "I am awake": the stretch from going to sleep until now becomes one entry of sleep, and the moment is let go. */
    fun awake() = writes.launch {
        val from = sleepNow.since.first() ?: return@launch
        val until = System.currentTimeMillis()
        record.sleep(from, until, sleepLabel(from, until))
        sleepNow.end()
        /** What was held back while asleep is shown now, in one summary. */
        syncReminders(releaseHeld = true)
    }

    /** The goals the user has set; a tracker not in it is measured against its usual goal. */
    val goals: StateFlow<Map<Tracker, Double>> = goalStore.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Takes a goal as it was typed; anything that is not a number above zero is ignored. */
    fun setGoal(tracker: Tracker, typed: String) {
        val goal = typed.trim().replace(',', '.').toDoubleOrNull() ?: return
        writes.launch { goalStore.set(tracker, goal) }
    }

    val canCountSteps: Boolean get() = stepSource.available
    val mayCountSteps: Boolean get() = stepSource.permitted

    /** Whether the user has automatic counting switched on; null until that has been read. */
    private val _counting = MutableStateFlow<Boolean?>(null)
    val counting: StateFlow<Boolean?> = _counting.asStateFlow()

    /** Whether the user wants the sleep question; null until that has been read. */
    private val _sleepAsking = MutableStateFlow<Boolean?>(null)
    val sleepAsking: StateFlow<Boolean?> = _sleepAsking.asStateFlow()

    init {
        viewModelScope.launch {
            _counting.value = stepStore.isOn() && stepSource.permitted
            _sleepAsking.value = stepStore.isSleepOn()
        }
    }

    val canFindSleep: Boolean get() = restHistory.supported

    /** The stretches found in the phone's own record of the last day, for the user to pick from; null while none have been looked for. */
    private val _found = MutableStateFlow<List<RestStretch>?>(null)
    val found: StateFlow<List<RestStretch>?> = _found.asStateFlow()

    /**
     * Looks through the last twenty-four hours for stretches with the screen
     * off. If the phone has not been told to let the app see that, its
     * screen for allowing it is opened instead.
     */
    fun findSleep() {
        if (!restHistory.allowed) {
            restHistory.askToAllow()
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            _found.value = withContext(Dispatchers.IO) {
                restHistory.stretches(now - LOOK_BACK_MILLIS, now, SHORTEST_STRETCH_HOURS)
            }
        }
    }

    fun closeFound() {
        _found.value = null
    }

    fun addStretches(stretches: List<RestStretch>) = writes.launch {
        stretches.forEach { record.sleep(it.fromMillis, it.untilMillis, sleepLabel(it.fromMillis, it.untilMillis)) }
        _found.value = null
    }

    /** True while the watcher is alive, so the Steps page can say when the phone has stopped it. */
    val watcherRunning: StateFlow<Boolean> = WatchService.running

    /**
     * Each switch is written before [then] runs, because the watcher reads
     * what is switched on as it starts.
     */
    fun setCounting(on: Boolean, then: () -> Unit) {
        _counting.value = on
        writes.launch {
            stepStore.setOn(on)
            then()
        }
    }

    fun setSleepAsking(on: Boolean, then: () -> Unit) {
        _sleepAsking.value = on
        writes.launch {
            stepStore.setSleepOn(on)
            then()
        }
    }

    /**
     * Records a stretch of sleep from its two clock times. It is taken to have
     * ended on the day being looked at; a beginning later in the day than the
     * end began the day before. On an earlier day it is filed at the moment
     * of waking, so it lands on that day and not on today.
     */
    fun addSleep(from: LocalTime, until: LocalTime) {
        val day = _picked.value
        val untilMillis = lastWeek.millisOf(day, until)
        val fromMillis = lastWeek.millisOf(if (from < until) day else day.minusDays(1), from)
        val at = untilMillis.takeIf { day != today }
        writes.launch { record.sleep(fromMillis, untilMillis, sleepLabel(fromMillis, untilMillis), at) }
    }

    /** The day is read before the write is started, so a tap lands on the day it was made on even if another is picked the moment after. */
    fun add(tracker: Tracker, amount: Double) {
        val at = lastWeek.momentOn(_picked.value)
        writes.launch { record.amount(tracker, amount, at) }
    }

    fun add(tracker: Tracker, said: String) {
        val at = lastWeek.momentOn(_picked.value)
        writes.launch { record.words(tracker, said, at) }
    }

    fun delete(entry: TrackEntry) = writes.launch { deleteEntry(entry.id) }

    fun edit(entry: TrackEntry, amount: Double) = writes.launch { editEntry.amount(entry.id, amount) }

    fun edit(entry: TrackEntry, said: String) = writes.launch { editEntry.words(entry.id, said) }

    /** The same entry at another time of its own day. */
    fun editTime(entry: TrackEntry, time: LocalTime) {
        val day = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).toLocalDate()
        writes.launch { editEntry.moment(entry.id, lastWeek.millisOf(day, time)) }
    }

    /** New times for a stretch of sleep, read on the day it was filed under, as [addSleep] reads them. */
    fun editSleep(entry: TrackEntry, from: LocalTime, until: LocalTime) {
        val day = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).toLocalDate()
        val untilMillis = lastWeek.millisOf(day, until)
        val fromMillis = lastWeek.millisOf(if (from < until) day else day.minusDays(1), from)
        writes.launch { editEntry.sleep(entry.id, fromMillis, untilMillis, sleepLabel(fromMillis, untilMillis)) }
    }

    companion object {
        /** The day a screen opens on, as days since 1970; left out of a route for today. */
        const val DAY_ARG = "day"
        const val NO_DAY = -1L
        private const val LOOK_BACK_MILLIS = 24 * 60 * 60 * 1_000L

        /** Shorter than the question's three hours on purpose: here the user picks, so a nap is offered too. */
        private const val SHORTEST_STRETCH_HOURS = 1.0
    }
}

/**
 * How one tracker is worded on screen.
 *
 * @property unit the plural that puts a number with its unit ("3 glasses")
 * @property hint what the typing field asks for
 * @property icon drawn beside its name wherever it is listed
 * @property feature whose colour its icon, figure, bars and progress take
 */
internal class TrackerWords(@StringRes val name: Int, val unit: Int, @StringRes val hint: Int, val icon: ImageVector, val feature: Feature)

internal val Words: Map<Tracker, TrackerWords> = mapOf(
    Tracker.Water to TrackerWords(R.string.track_water, R.plurals.track_glasses, R.string.track_hint_number, Icons.Filled.WaterDrop, Feature.WATER),
    Tracker.Sleep to TrackerWords(R.string.track_sleep, R.plurals.track_hours, R.string.track_hint_hours, Icons.Filled.Bedtime, Feature.SLEEP),
    Tracker.Meditation to TrackerWords(R.string.track_meditation, R.plurals.track_minutes, R.string.track_hint_minutes, Icons.Filled.SelfImprovement, Feature.MEDITATION),
    Tracker.Food to TrackerWords(R.string.track_food, R.plurals.track_meals, R.string.track_hint_food, Icons.Filled.Restaurant, Feature.FOOD),
    Tracker.Weight to TrackerWords(R.string.track_weight, R.plurals.track_kilos, R.string.track_hint_weight, Icons.Filled.MonitorWeight, Feature.WEIGHT),
    Tracker.BloodPressure to TrackerWords(R.string.track_pressure, R.plurals.track_readings, R.string.track_hint_pressure, Icons.Filled.MonitorHeart, Feature.PRESSURE),
    Tracker.Steps to TrackerWords(R.string.track_steps, R.plurals.track_steps_count, R.string.track_hint_number, Icons.AutoMirrored.Filled.DirectionsWalk, Feature.STEPS),
    Tracker.Journal to TrackerWords(R.string.track_journal, R.plurals.track_lines, R.string.track_hint_journal, Icons.AutoMirrored.Filled.MenuBook, Feature.JOURNAL),
)

/** Whole numbers are shown without a decimal point, and others with one place: "7" and "71.5". */
internal val AmountFormat = DecimalFormat("#,##0.#")
internal val EntryTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
internal val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

/** What a row shows for a day with nothing on it: a mark, so the column of figures stays a column. */
internal const val NOTHING_MARK = "–"

/**
 * What a day comes to, in words.
 *
 * @param nothing what to say for a day with nothing recorded
 */
@Composable
internal fun TrackSummary.worded(words: TrackerWords, nothing: String = NOTHING_MARK): String = when (this) {
    TrackSummary.Nothing -> nothing
    is TrackSummary.Total -> if (amount == 0.0) nothing else pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount))
    is TrackSummary.Latest -> pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount))
    is TrackSummary.Words -> text
    is TrackSummary.Count -> if (entries == 0) nothing else pluralStringResource(words.unit, entries, entries.toString())
}

/**
 * Everything that is tracked, a line each: its name and what the day being
 * looked at comes to. Nothing is put in here; a line opens that tracker's
 * own page, where the ways of adding and the day's entries are.
 *
 * @param onOpen receives the tracker and the day being looked at, so its page opens on the same day
 */
@Composable
fun TrackScreen(onBack: () -> Unit, onOpen: (Tracker, LocalDate) -> Unit, viewModel: TrackViewModel = hiltViewModel()) {
    val week by viewModel.week.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val index = viewModel.days.indexOf(picked)
    val screens = LocalScreens.current
    OneHandList(title = stringResource(R.string.track_title), onBack = onBack) {
        item(key = "week") { WeekStrip(viewModel.days, picked, viewModel::pick) }
        items(week.filter { it.tracker.area() in screens }, key = { it.tracker.key }) { span ->
            val words = Words[span.tracker] ?: return@items
            val day = span.days.getOrNull(index) ?: return@items
            ValueRow(
                label = stringResource(words.name),
                value = day.summary.worded(words),
                onClick = { onOpen(span.tracker, picked) },
                icon = words.icon,
                feature = words.feature,
                progress = day.summary.shareOf(goals.goalOf(span.tracker)),
                modifier = Modifier.tourTarget("track.${span.tracker.key}"),
            )
        }
    }
}
