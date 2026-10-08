package com.karan.anuj.ui.track

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.CountStepsUseCase
import com.karan.anuj.core.domain.track.DeleteTrackEntryUseCase
import com.karan.anuj.core.domain.track.ObserveTrackedDayUseCase
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.RestStretch
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.StepReadingStore
import com.karan.anuj.core.domain.track.StepSource
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.TrackedDay
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.steps.PhoneRestHistory
import com.karan.anuj.steps.StepCountWorker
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where a record is written so that it is kept even if the screen is left the moment after the tap. */
@Singleton
class TrackWrites @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}

@HiltViewModel
class TrackViewModel @Inject constructor(
    observeDay: ObserveTrackedDayUseCase,
    private val record: RecordTrackEntryUseCase,
    private val deleteEntry: DeleteTrackEntryUseCase,
    private val writes: TrackWrites,
    private val countSteps: CountStepsUseCase,
    private val stepSource: StepSource,
    private val stepStore: StepReadingStore,
    private val restHistory: PhoneRestHistory,
) : ViewModel() {

    val canCountSteps: Boolean get() = stepSource.available
    val mayCountSteps: Boolean get() = stepSource.permitted

    /** Whether the user has automatic counting switched on; null until that has been read. */
    private val _counting = MutableStateFlow<Boolean?>(null)
    val counting: StateFlow<Boolean?> = _counting.asStateFlow()

    init {
        viewModelScope.launch {
            _counting.value = stepStore.isOn() && stepSource.permitted
            _sleepAsking.value = stepStore.isSleepOn()
        }
    }

    /** Whether the user wants the sleep question; null until that has been read. */
    private val _sleepAsking = MutableStateFlow<Boolean?>(null)
    val sleepAsking: StateFlow<Boolean?> = _sleepAsking.asStateFlow()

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
            _found.value = withContext(Dispatchers.IO) { restHistory.stretches(now - LOOK_BACK_MILLIS, now, SHORTEST_STRETCH_HOURS) }
        }
    }

    fun closeFound() {
        _found.value = null
    }

    fun addStretches(stretches: List<RestStretch>) = writes.launch {
        stretches.forEach { record.sleep(it.fromMillis, it.untilMillis, sleepLabel(it.fromMillis, it.untilMillis)) }
        _found.value = null
    }

    /** True while the watcher is alive, so the Steps card can say when the phone has stopped it. */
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
     * ended today; a beginning later in the day than the end began yesterday.
     */
    fun addSleep(from: LocalTime, until: LocalTime) = writes.launch {
        val ended = today.atTime(until).atZone(zone)
        val began = (if (from < until) today else today.minusDays(1)).atTime(from).atZone(zone)
        val fromMillis = began.toInstant().toEpochMilli()
        val untilMillis = ended.toInstant().toEpochMilli()
        record.sleep(fromMillis, untilMillis, sleepLabel(fromMillis, untilMillis))
    }

    /** Brings the Steps card up to date with what the phone has counted since the last reading. */
    fun readSteps() = writes.launch { countSteps() }

    /** The day is fixed when the screen opens: today, in the phone's own time zone. */
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    private fun startOf(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    val day: StateFlow<List<TrackedDay>> =
        observeDay(startOf(today), startOf(today.plusDays(1)), (DAYS_BEFORE downTo 1).map { startOf(today.minusDays(it.toLong())) }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(tracker: Tracker, amount: Double) = writes.launch { record.amount(tracker, amount) }

    fun add(tracker: Tracker, said: String) = writes.launch { record.words(tracker, said) }

    fun delete(entry: TrackEntry) = writes.launch { deleteEntry(entry.id) }

    private companion object {
        /** How many days before today each card looks back over. */
        const val DAYS_BEFORE = 6
        const val LOOK_BACK_MILLIS = 24 * 60 * 60 * 1_000L

        /** Shorter than the question's three hours on purpose: here the user picks, so a nap is offered too. */
        const val SHORTEST_STRETCH_HOURS = 1.0
    }
}

/**
 * How one tracker is worded on screen.
 *
 * @property unit the plural that puts a number with its unit ("3 glasses")
 * @property hint what the typing field asks for
 */
internal class TrackerWords(@StringRes val name: Int, val unit: Int, @StringRes val hint: Int)

internal val Words: Map<Tracker, TrackerWords> = mapOf(
    Tracker.Water to TrackerWords(R.string.track_water, R.plurals.track_glasses, R.string.track_hint_number),
    Tracker.Sleep to TrackerWords(R.string.track_sleep, R.plurals.track_hours, R.string.track_hint_hours),
    Tracker.Meditation to TrackerWords(R.string.track_meditation, R.plurals.track_minutes, R.string.track_hint_minutes),
    Tracker.Food to TrackerWords(R.string.track_food, R.plurals.track_meals, R.string.track_hint_food),
    Tracker.Weight to TrackerWords(R.string.track_weight, R.plurals.track_kilos, R.string.track_hint_weight),
    Tracker.BloodPressure to TrackerWords(R.string.track_pressure, R.plurals.track_readings, R.string.track_hint_pressure),
    Tracker.Steps to TrackerWords(R.string.track_steps, R.plurals.track_steps_count, R.string.track_hint_number),
    Tracker.Journal to TrackerWords(R.string.track_journal, R.plurals.track_lines, R.string.track_hint_journal),
)

/** Whole numbers are shown without a decimal point, and others with one place: "7" and "71.5". */
private val AmountFormat = DecimalFormat("#,##0.#")
private val EntryTimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** A day in the short row of days before: just the figure, or a mark that something or nothing was written. */
private fun TrackSummary.brief(): String = when (this) {
    TrackSummary.Nothing -> NOTHING_MARK
    is TrackSummary.Total -> if (amount == 0.0) NOTHING_MARK else AmountFormat.format(amount)
    is TrackSummary.Latest -> AmountFormat.format(amount)
    is TrackSummary.Words -> text
    is TrackSummary.Count -> if (entries == 0) NOTHING_MARK else entries.toString()
}

private const val NOTHING_MARK = "–"

@Composable
internal fun TrackSummary.worded(words: TrackerWords): String = when (this) {
    TrackSummary.Nothing -> stringResource(R.string.track_nothing_yet)
    is TrackSummary.Total -> pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount))
    is TrackSummary.Latest -> pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount))
    is TrackSummary.Words -> text
    is TrackSummary.Count -> if (entries == 0) stringResource(R.string.track_nothing_yet) else pluralStringResource(words.unit, entries, entries.toString())
}

/**
 * Today's record of the things the user keeps track of: one card for each,
 * saying what today comes to, with the quickest way to add to it. Nothing
 * here reminds or interrupts; it is only written to and read.
 */
@Composable
fun TrackScreen(onBack: () -> Unit, onOpenMeditation: () -> Unit, viewModel: TrackViewModel = hiltViewModel()) {
    val day by viewModel.day.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val counting by viewModel.counting.collectAsStateWithLifecycle()
    val sleepAsking by viewModel.sleepAsking.collectAsStateWithLifecycle()
    val watcherRunning by viewModel.watcherRunning.collectAsStateWithLifecycle()
    /** The watcher runs while either of its two jobs is switched on, and is started afresh so it takes up the change. */
    fun watch(steps: Boolean, sleep: Boolean) {
        if (steps || sleep) WatchService.restart(context) else WatchService.stop(context)
    }
    val startCounting = {
        viewModel.setCounting(true) { watch(steps = true, sleep = sleepAsking == true) }
        StepCountWorker.schedule(context)
    }
    val stopCounting = {
        viewModel.setCounting(false) { watch(steps = false, sleep = sleepAsking == true) }
        StepCountWorker.cancel(context)
    }
    val found by viewModel.found.collectAsStateWithLifecycle()
    found?.let { stretches -> FoundSleepSheet(stretches, onAdd = viewModel::addStretches, onClose = viewModel::closeFound) }
    val askToCount = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startCounting() }
    OneHandList(title = stringResource(R.string.track_title), onBack = onBack) {
        items(day, key = { it.tracker.key }) { tracked ->
            val words = Words[tracked.tracker] ?: return@items
            TrackerCard(
                tracked = tracked,
                words = words,
                onAmount = { viewModel.add(tracked.tracker, it) },
                onSaid = { viewModel.add(tracked.tracker, it) },
                onDelete = viewModel::delete,
                automatic = when {
                    tracked.tracker == Tracker.Steps && viewModel.canCountSteps -> {
                        {
                            StepsPanel(
                                figures = StepFigures(((tracked.summary as? TrackSummary.Total)?.amount ?: 0.0).toInt()),
                                state = when {
                                    counting != true -> CountingState.OFF
                                    watcherRunning -> CountingState.COUNTING
                                    else -> CountingState.STOPPED_BY_PHONE
                                },
                                onStart = { if (viewModel.mayCountSteps) startCounting() else askToCount.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                                onStop = stopCounting,
                                onRefresh = startCounting,
                            )
                        }
                    }
                    tracked.tracker == Tracker.Sleep -> {
                        {
                            SleepPanel(
                                asking = sleepAsking == true,
                                onAsking = { on -> viewModel.setSleepAsking(on) { watch(steps = counting == true, sleep = on) } },
                                onAdd = viewModel::addSleep,
                                finding = viewModel.canFindSleep,
                                onFind = viewModel::findSleep,
                            )
                        }
                    }
                    tracked.tracker == Tracker.Meditation -> {
                        { Button(onClick = onOpenMeditation) { Text(stringResource(R.string.meditate_open)) } }
                    }
                    else -> null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackerCard(
    tracked: TrackedDay,
    words: TrackerWords,
    onAmount: (Double) -> Unit,
    onSaid: (String) -> Unit,
    onDelete: (TrackEntry) -> Unit,
    automatic: (@Composable () -> Unit)? = null,
) {
    val tracker = tracked.tracker
    var typed by rememberSaveable(tracker.key) { mutableStateOf("") }
    val add = {
        onSaid(typed)
        typed = ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = GroupGap / 2)
            .fieldCard()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(stringResource(words.name), style = MaterialTheme.typography.titleMedium)
            Text(tracked.summary.worded(words), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            if (tracked.before.isNotEmpty()) {
                Text(
                    stringResource(R.string.track_days_before, tracked.before.joinToString("   ") { it.brief() }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        automatic?.invoke()
        if (tracker.quickAmounts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tracker.quickAmounts.forEach { amount ->
                    AssistChip(
                        onClick = { onAmount(amount) },
                        label = { Text(stringResource(R.string.track_add_amount, pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount)))) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(stringResource(words.hint)) },
            singleLine = !tracker.takesWords,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (tracker.takesWords) KeyboardType.Text else KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = { LocalVoiceInput.current { spoken -> onSaid(spoken) } },
            modifier = Modifier.fillMaxWidth(),
        )
        tracked.entries.forEach { entry -> EntryLine(entry, words, onDelete = { onDelete(entry) }) }
    }
}

/** One thing recorded today, with the time, and a way to take it back if it was a slip. */
@Composable
private fun EntryLine(entry: TrackEntry, words: TrackerWords, onDelete: () -> Unit) {
    val time = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).format(EntryTimeFormat)
    /** An amount that came with a note (a stretch of sleep with its two times) shows both. */
    val amount = entry.amount?.let { pluralStringResource(words.unit, it.toInt(), AmountFormat.format(it)) }
    val what = listOfNotNull(amount, entry.text.takeIf { it.isNotBlank() }).joinToString("  ·  ")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = ScreenPadding / 4)) {
        Text("$time  ·  $what", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.track_remove, what))
        }
    }
}
