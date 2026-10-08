package com.karan.anuj.ui.meditate

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.R
import com.karan.anuj.core.domain.meditate.BreathExercise
import com.karan.anuj.core.domain.meditate.BreathPhase
import com.karan.anuj.core.domain.meditate.BreathPlan
import com.karan.anuj.core.domain.meditate.JAPA_ROUND
import com.karan.anuj.core.domain.meditate.Level
import com.karan.anuj.core.domain.meditate.MeditationLevelStore
import com.karan.anuj.core.domain.meditate.MeditationStats
import com.karan.anuj.core.domain.meditate.ObserveMeditationUseCase
import com.karan.anuj.core.domain.meditate.SittingKind
import com.karan.anuj.core.domain.meditate.sittingMinutes
import com.karan.anuj.core.domain.track.RecordTrackEntryUseCase
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.goalOf
import com.karan.anuj.core.domain.track.size
import com.karan.anuj.core.ui.components.ActionDock
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.DockAction
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.Stepper
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.ThumbBar
import com.karan.anuj.core.ui.components.WeekBars
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.ui.track.AddSheet
import com.karan.anuj.ui.track.DayFormat
import com.karan.anuj.ui.track.EntryLine
import com.karan.anuj.ui.track.GoalField
import com.karan.anuj.ui.track.TrackViewModel
import com.karan.anuj.ui.track.TrackWrites
import com.karan.anuj.ui.track.Words
import com.karan.anuj.ui.track.worded
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val SECONDS_PER_MINUTE = 60
private const val STREAK_LOOKS_BACK_DAYS = 400L
private val MinutesFormat = DecimalFormat("0.#")
private val SessionTimeFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
private val RingSize = 240.dp
private val RingStroke = 12.dp

/** The lengths a sitting can be set to, in minutes, whatever the level first offers. */
private val SittingLengths = listOf(3, 5, 10, 15, 20, 30, 45, 60)

private val LevelNames = mapOf(
    Level.BEGINNER to R.string.meditate_level_beginner,
    Level.INTERMEDIATE to R.string.meditate_level_intermediate,
    Level.ADVANCED to R.string.meditate_level_advanced,
)
private val KindNames = mapOf(
    SittingKind.BREATH to R.string.meditate_kind_breath,
    SittingKind.BODY_SCAN to R.string.meditate_kind_body_scan,
    SittingKind.MANTRA to R.string.meditate_kind_mantra,
    SittingKind.LOVING_KINDNESS to R.string.meditate_kind_loving_kindness,
    SittingKind.VIPASSANA to R.string.meditate_kind_vipassana,
    SittingKind.WALKING to R.string.meditate_kind_walking,
)
private val ExerciseNames: Map<BreathExercise, Int> = mapOf(
    BreathExercise.AnulomVilom to R.string.breath_anulom_vilom,
    BreathExercise.Box to R.string.breath_box,
    BreathExercise.FourSevenEight to R.string.breath_four_seven_eight,
    BreathExercise.Kapalbhati to R.string.breath_kapalbhati,
)
private val BreathsIn = setOf(BreathPhase.INHALE, BreathPhase.INHALE_LEFT, BreathPhase.INHALE_RIGHT)

private val PhaseNames = mapOf(
    BreathPhase.INHALE to R.string.breath_in,
    BreathPhase.HOLD to R.string.breath_hold,
    BreathPhase.EXHALE to R.string.breath_out,
    BreathPhase.INHALE_LEFT to R.string.breath_in_left,
    BreathPhase.EXHALE_RIGHT to R.string.breath_out_right,
    BreathPhase.INHALE_RIGHT to R.string.breath_in_right,
    BreathPhase.EXHALE_LEFT to R.string.breath_out_left,
    BreathPhase.PUMP to R.string.breath_pump,
    BreathPhase.REST to R.string.breath_rest,
)

@HiltViewModel
class MeditationViewModel @Inject constructor(
    observe: ObserveMeditationUseCase,
    private val record: RecordTrackEntryUseCase,
    private val writes: TrackWrites,
    private val levelStore: MeditationLevelStore,
) : ViewModel() {

    /** The level every session is offered at; set behind the page's gear and kept. */
    val level: StateFlow<Level> = levelStore.level.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Level.BEGINNER)

    fun setLevel(level: Level) = writes.launch { levelStore.set(level) }

    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    val stats: StateFlow<MeditationStats> = observe(
        today.minusDays(STREAK_LOOKS_BACK_DAYS).atStartOfDay(zone).toInstant().toEpochMilli(),
        today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        today,
        zone,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeditationStats())

    /**
     * Keeps a finished session. Time is kept to the tenth of a minute, and a
     * session too short to round to one is not kept at all.
     *
     * @param what the session as the history lists it, such as "Anulom Vilom · Beginner"
     */
    fun keep(seconds: Double, what: String) = writes.launch {
        record.session(Tracker.Meditation, (seconds / SECONDS_PER_MINUTE * 10).roundToInt() / 10.0, what)
    }
}

/** The bell and the buzz. A person sitting with eyes closed is told by these, never by the screen. */
private class Signals(context: Context) {
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val tone = ToneGenerator(AudioManager.STREAM_MUSIC, BELL_VOLUME)

    /** At the start and at the end of a session. */
    fun bell() {
        tone.startTone(ToneGenerator.TONE_PROP_ACK, BELL_MILLIS)
        buzz(LONG_BUZZ_MILLIS)
    }

    /** At each change of breath. */
    fun tick() = buzz(SHORT_BUZZ_MILLIS)

    private fun buzz(millis: Long) {
        vibrator?.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun release() = tone.release()

    private companion object {
        const val BELL_VOLUME = 70
        const val BELL_MILLIS = 600
        const val LONG_BUZZ_MILLIS = 350L
        const val SHORT_BUZZ_MILLIS = 60L
    }
}

@Composable
private fun rememberSignals(): Signals {
    val context = LocalContext.current
    val signals = remember { Signals(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { signals.release() } }
    return signals
}

/** What is being done right now, when it is not the page of choices. */
private sealed interface Session {
    data class Sitting(val kind: SittingKind, val minutes: Int) : Session
    data class Breathing(val exercise: BreathExercise, val level: Level) : Session
    data object Japa : Session
}

/**
 * Seconds that have passed while [running], counted frame by frame so the
 * figure and the circle move smoothly, and standing still while paused.
 */
@Composable
private fun elapsedSeconds(running: Boolean): Double {
    var elapsed by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            elapsed += (now - last) / NANOS_PER_SECOND
            last = now
        }
    }
    return elapsed
}

/** The screen must not dim or lock in the middle of a session. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

private fun clock(seconds: Double): String {
    val whole = seconds.toInt().coerceAtLeast(0)
    return "%d:%02d".format(whole / SECONDS_PER_MINUTE, whole % SECONDS_PER_MINUTE)
}

/** Room left under the last session, so the dock floating over the page never hides it. */
private val DockClearance = 112.dp
private val SittingMinutes = 1..180

/** What is open on top of the page; one at a time. */
private enum class Asking { NOTHING, SIT, BREATHE, MINUTES, SETTINGS }

/**
 * Meditation, on one page: the days to look at, what the picked day comes
 * to, the streak and the goal, the week as bars, then the three ways to
 * meditate as three rows, then the day's sessions. A row asks only what it
 * needs in a short sheet and starts; the level and the goal are set once
 * behind the gear.
 */
@Composable
fun MeditationScreen(onBack: () -> Unit, viewModel: MeditationViewModel = hiltViewModel(), track: TrackViewModel = hiltViewModel()) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val level by viewModel.level.collectAsStateWithLifecycle()
    val week by track.week.collectAsStateWithLifecycle()
    val picked by track.picked.collectAsStateWithLifecycle()
    val goals by track.goals.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(SittingKind.BREATH) }
    var minutes by rememberSaveable(level) { mutableIntStateOf(level.sittingMinutes()) }
    /** Kept by its stored name, since an exercise is an object and cannot be saved across rotation as it is. */
    var exerciseKey by rememberSaveable { mutableStateOf(BreathExercise.all.first().key) }
    val exercise = BreathExercise.all.firstOrNull { it.key == exerciseKey } ?: BreathExercise.all.first()
    var asking by rememberSaveable { mutableStateOf(Asking.NOTHING) }
    var session by remember { mutableStateOf<Session?>(null) }
    val levelName = stringResource(LevelNames.getValue(level))

    when (val now = session) {
        is Session.Sitting -> {
            val what = stringResource(KindNames.getValue(now.kind))
            SittingRun(now, onDone = { seconds ->
                viewModel.keep(seconds, what)
                session = null
            })
            return
        }
        is Session.Breathing -> {
            val what = stringResource(R.string.meditate_session_with_level, stringResource(ExerciseNames.getValue(now.exercise)), levelName)
            BreathingRun(now.exercise.plan(now.level), stringResource(ExerciseNames.getValue(now.exercise)), onDone = { seconds ->
                viewModel.keep(seconds, what)
                session = null
            })
            return
        }
        Session.Japa -> {
            val japa = stringResource(R.string.japa_title)
            JapaRun(onDone = { seconds, counts ->
                viewModel.keep(seconds, "$japa · $counts")
                session = null
            })
            return
        }
        null -> Unit
    }

    val tracker = Tracker.Meditation
    val words = Words.getValue(tracker)
    val name = stringResource(words.name)
    val days = week.firstOrNull { it.tracker == tracker }?.days.orEmpty()
    val pickedIndex = track.days.indexOf(picked)
    val day = days.getOrNull(pickedIndex)
    val onToday = picked == track.today
    val goal = goals.goalOf(tracker)
    val close = { asking = Asking.NOTHING }

    when (asking) {
        Asking.NOTHING -> Unit
        Asking.SIT -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.meditate_sit_short)) {
            Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
                PickOne(
                    options = SittingKind.entries,
                    selected = kind,
                    label = { stringResource(KindNames.getValue(it)) },
                    onSelect = { kind = it },
                    title = stringResource(R.string.meditate_kind),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.meditate_minutes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    Stepper(
                        value = minutes,
                        onChange = { minutes = it },
                        range = SittingMinutes,
                        lessLabel = stringResource(R.string.meditate_less),
                        moreLabel = stringResource(R.string.meditate_more),
                        valueText = pluralStringResource(R.plurals.track_minutes, minutes, minutes.toString()),
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.meditate_start),
                    onClick = {
                        close()
                        session = Session.Sitting(kind, minutes)
                    },
                )
            }
        }
        Asking.BREATHE -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.meditate_breathe)) {
            Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
                PickOne(
                    options = BreathExercise.all,
                    selected = exercise,
                    label = { stringResource(ExerciseNames.getValue(it)) },
                    onSelect = { exerciseKey = it.key },
                    title = stringResource(R.string.meditate_exercise),
                )
                /** What the chosen exercise asks at the level set: its counts, its rounds and how long it takes. */
                val plan = exercise.plan(level)
                Text(
                    stringResource(R.string.breath_plan, plan.steps.joinToString(" · ") { it.seconds.toString() }, plan.rounds, clock(plan.totalSeconds.toDouble())),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryButton(
                    text = stringResource(R.string.meditate_start),
                    onClick = {
                        close()
                        session = Session.Breathing(exercise, level)
                    },
                )
            }
        }
        Asking.MINUTES -> AddSheet(
            tracker = tracker,
            words = words,
            onAmount = {
                track.add(tracker, it)
                close()
            },
            onSaid = {
                track.add(tracker, it)
                close()
            },
            onClose = close,
        )
        Asking.SETTINGS -> AnujBottomSheet(onDismiss = close, title = stringResource(R.string.track_settings_of, name)) {
            Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                PickOne(
                    options = Level.entries,
                    selected = level,
                    label = { stringResource(LevelNames.getValue(it)) },
                    onSelect = viewModel::setLevel,
                    title = stringResource(R.string.meditate_level),
                )
                if (goal != null) {
                    GoalField(
                        goal = goal,
                        onSave = {
                            track.setGoal(tracker, it)
                            close()
                        },
                    )
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OneHandList(
            title = name,
            onBack = onBack,
            actions = {
                IconButton(onClick = { asking = Asking.SETTINGS }) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.track_settings_of, name))
                }
            },
            bottomSpace = DockClearance,
        ) {
            item(key = "week") { WeekStrip(track.days, picked, track::pick) }
            item(key = "figure") {
                val nothing = stringResource(if (onToday) R.string.track_nothing_yet else R.string.track_nothing_that_day)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TextGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenPadding, vertical = GroupGap),
                ) {
                    Text(day?.summary?.worded(words, nothing) ?: nothing, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (goal != null) {
                            stringResource(R.string.meditate_streak_goal, stats.streakDays, pluralStringResource(R.plurals.track_minutes, goal.toInt(), MinutesFormat.format(goal)))
                        } else {
                            stringResource(R.string.meditate_streak, stats.streakDays)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "bars") {
                WeekBars(
                    sizes = days.map { it.summary.size },
                    pickedIndex = pickedIndex,
                    spoken = stringResource(R.string.track_week_spoken, days.map { it.summary.worded(words) }.joinToString()),
                    modifier = Modifier.padding(bottom = GroupGap),
                )
            }
            item(key = "sit") {
                FieldRow(
                    label = stringResource(R.string.meditate_sit_detail),
                    value = stringResource(R.string.meditate_sit_short),
                    onClick = { asking = Asking.SIT },
                    valueFirst = true,
                    icon = Icons.Filled.SelfImprovement,
                )
            }
            item(key = "breathe") {
                FieldRow(
                    label = stringResource(R.string.meditate_breathe_detail),
                    value = stringResource(R.string.meditate_breathe),
                    onClick = { asking = Asking.BREATHE },
                    valueFirst = true,
                    icon = Icons.Filled.Air,
                )
            }
            item(key = "japa") {
                FieldRow(
                    label = stringResource(R.string.japa_detail, JAPA_ROUND),
                    value = stringResource(R.string.japa_title),
                    onClick = { session = Session.Japa },
                    valueFirst = true,
                    icon = Icons.Filled.Spa,
                )
            }
            item(key = "entries") {
                SectionTitle(if (onToday) stringResource(R.string.track_entries_today) else picked.format(DayFormat))
            }
            items(day?.entries.orEmpty(), key = { it.id }) { entry -> EntryLine(entry, words, onDelete = { track.delete(entry) }) }
        }
        /** Minutes sat away from the phone are put in from the dock, under the thumb. */
        ActionDock(
            listOf(DockAction(Icons.Filled.Edit, stringResource(R.string.dock_minutes)) { asking = Asking.MINUTES }),
            modifier = Modifier.align(LocalOneHand.current.hand.corner).padding(ScreenPadding),
        )
    }
}

/**
 * The frame of every session: a bar with the way out, the thing itself in
 * the middle, and the controls at the foot where the thumb is. Leaving by
 * the back button counts as finishing, so time already sat is never lost.
 */
@Composable
private fun RunFrame(title: String, running: Boolean, onPause: () -> Unit, onFinish: () -> Unit, middle: @Composable () -> Unit) {
    KeepScreenOn()
    BackHandler(onBack = onFinish)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ThumbBar(title = title, onBack = onFinish)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) { middle() }
        Row(horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.padding(ScreenPadding)) {
            OutlinedButton(onClick = onPause) { Text(stringResource(if (running) R.string.meditate_pause else R.string.meditate_resume)) }
            Button(onClick = onFinish) { Text(stringResource(R.string.meditate_finish)) }
        }
    }
}

/** A ring that fills as [share] goes from 0 to 1, with [middle] inside it. */
@Composable
private fun Ring(share: Float, middle: @Composable () -> Unit) {
    val filled = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
        Canvas(modifier = Modifier.size(RingSize)) {
            val stroke = Stroke(RingStroke.toPx(), cap = StrokeCap.Round)
            val inset = RingStroke.toPx() / 2
            val arc = Size(size.width - RingStroke.toPx(), size.height - RingStroke.toPx())
            drawArc(empty, -90f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arc, style = stroke)
            drawArc(filled, -90f, 360f * share.coerceIn(0f, 1f), useCenter = false, topLeft = Offset(inset, inset), size = arc, style = stroke)
        }
        middle()
    }
}

/** A silent sitting: a bell, the time counting down, a bell. */
@Composable
private fun SittingRun(sitting: Session.Sitting, onDone: (seconds: Double) -> Unit) {
    val signals = rememberSignals()
    var running by remember { mutableStateOf(true) }
    val elapsed = elapsedSeconds(running)
    val total = sitting.minutes * SECONDS_PER_MINUTE
    LaunchedEffect(Unit) { signals.bell() }
    LaunchedEffect(elapsed >= total) {
        if (elapsed >= total) {
            signals.bell()
            onDone(total.toDouble())
        }
    }
    RunFrame(stringResource(KindNames.getValue(sitting.kind)), running, onPause = { running = !running }, onFinish = { onDone(elapsed) }) {
        Ring(share = (elapsed / total).toFloat()) {
            Text(clock(total - elapsed), style = MaterialTheme.typography.displayLarge)
        }
    }
}

/**
 * A breathing exercise, led. The circle grows on the breath in and shrinks
 * on the breath out; the words under it say what to do and for how long.
 * Each change of breath is a short buzz, so it can be followed with the
 * eyes closed. In the quick-breath exercise the buzz is once a second, one
 * for each breath.
 */
@Composable
private fun BreathingRun(plan: BreathPlan, title: String, onDone: (seconds: Double) -> Unit) {
    val signals = rememberSignals()
    var running by remember { mutableStateOf(true) }
    val elapsed = elapsedSeconds(running)
    val moment = plan.at(elapsed)
    LaunchedEffect(Unit) { signals.bell() }
    LaunchedEffect(moment == null) {
        if (moment == null) {
            signals.bell()
            onDone(plan.totalSeconds.toDouble())
        }
    }
    LaunchedEffect(moment?.stepNumber) { if (moment != null && moment.stepNumber > 0) signals.tick() }
    LaunchedEffect(moment?.secondsIntoStep) { if (moment?.step?.phase == BreathPhase.PUMP) signals.tick() }

    RunFrame(title, running, onPause = { running = !running }, onFinish = { onDone(elapsed) }) {
        if (moment == null) return@RunFrame
        val phase = moment.step.phase
        /** How full the circle is: growing while breathing in, shrinking while breathing out, and holding where it was otherwise. */
        val fullness = when (phase) {
            BreathPhase.INHALE, BreathPhase.INHALE_LEFT, BreathPhase.INHALE_RIGHT -> moment.shareOfStep
            BreathPhase.EXHALE, BreathPhase.EXHALE_LEFT, BreathPhase.EXHALE_RIGHT -> 1f - moment.shareOfStep
            BreathPhase.HOLD -> {
                /** A hold keeps the circle where the breath before it left it: full after a breath in, empty after a breath out. */
                val before = plan.steps[(moment.stepNumber + plan.steps.size - 1) % plan.steps.size].phase
                if (before in BreathsIn) 1f else 0f
            }
            BreathPhase.PUMP -> if (moment.shareOfStep * moment.step.seconds % 1f < 0.5f) 0.3f else 0.7f
            BreathPhase.REST -> 0.5f
        }
        val colour = MaterialTheme.colorScheme.primary
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RingSize)) {
                Canvas(modifier = Modifier.size(RingSize)) {
                    val smallest = size.minDimension * 0.18f
                    val largest = size.minDimension * 0.5f
                    drawCircle(colour.copy(alpha = 0.15f), largest)
                    drawCircle(colour.copy(alpha = 0.85f), smallest + (largest - smallest) * fullness)
                }
                Text(
                    (if (phase == BreathPhase.PUMP) moment.secondsIntoStep + 1 else moment.step.seconds - moment.secondsIntoStep).toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Text(stringResource(PhaseNames.getValue(phase)), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.breath_round, moment.round, plan.rounds, clock(plan.totalSeconds - elapsed)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A counter for a mantra: the whole circle is the button, so it is tapped
 * without looking. Every tap is a short buzz and every full round a bell.
 */
@Composable
private fun JapaRun(onDone: (seconds: Double, counts: Int) -> Unit) {
    val signals = rememberSignals()
    var running by remember { mutableStateOf(true) }
    val elapsed = elapsedSeconds(running)
    var counts by rememberSaveable { mutableIntStateOf(0) }
    RunFrame(stringResource(R.string.japa_title), running, onPause = { running = !running }, onFinish = { onDone(elapsed, counts) }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(RingSize)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        counts++
                        if (counts % JAPA_ROUND == 0) signals.bell() else signals.tick()
                    },
            ) {
                Ring(share = (counts % JAPA_ROUND) / JAPA_ROUND.toFloat()) {
                    Text((counts % JAPA_ROUND).toString(), style = MaterialTheme.typography.displayLarge)
                }
            }
            Text(
                stringResource(R.string.japa_rounds, counts / JAPA_ROUND, counts, clock(elapsed)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
