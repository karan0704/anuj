package com.karan.anuj.ui.track

import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.itemsIndexed
import com.karan.anuj.core.ui.components.rememberEntrance
import com.karan.anuj.core.ui.components.riseIn
import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.core.ui.components.TourTargets
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.LocalTour
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.goalOf
import com.karan.anuj.core.domain.track.size
import com.karan.anuj.core.ui.components.ActionDock
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.DockAction
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.IconBadge
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.WeekBars
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.steps.StepCountWorker
import com.karan.anuj.steps.WatchService
import java.time.Instant
import java.time.LocalTime
import com.karan.anuj.core.ui.components.ClockDialog
import java.time.ZoneId
import com.karan.anuj.core.ui.theme.FeatureColoured
import com.karan.anuj.core.ui.theme.accentColour

/** Room left under the last entry, so the dock floating over the page never hides it. */
private val DockClearance = 112.dp

/** What is open on top of a tracker's page; one at a time, so two sheets never stack. */
private enum class Over { NOTHING, ADDING, SLEEP_TIMES, SETTINGS, HISTORY }

/**
 * One tracker's own page, the same shape for all of them: the days to look
 * at, what the picked day comes to, the week as bars, the ways of adding
 * to that day, and what was recorded on it. Putting in by typing or by
 * voice is in a sheet, and a setting is behind the gear, so the page
 * itself stays a figure and a few buttons.
 *
 * @param trackerKey the tracker's stored name, as the route carried it
 */
@Composable
fun TrackerScreen(
    trackerKey: String,
    onBack: () -> Unit,
    onOpenMeditation: () -> Unit,
    viewModel: TrackViewModel = hiltViewModel()
) {
    val tracker = Tracker.named(trackerKey) ?: return
    val words = Words[tracker] ?: return
    val week by viewModel.week.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val counting by viewModel.counting.collectAsStateWithLifecycle()
    val sleepAsking by viewModel.sleepAsking.collectAsStateWithLifecycle()
    val watcherRunning by viewModel.watcherRunning.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    val sleepingSince by viewModel.sleepingSince.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val goal = goals.goalOf(tracker)
    val context = LocalContext.current
    var over by rememberSaveable { mutableStateOf(Over.NOTHING) }

    /** The entry being changed, by its id so the choice survives rotation. */
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    val days = week.firstOrNull { it.tracker == tracker }?.days.orEmpty()
    val pickedIndex = viewModel.days.indexOf(picked)
    val day = days.getOrNull(pickedIndex)
    val onToday = picked == viewModel.today
    val name = stringResource(words.name)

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
    val askToCount =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startCounting() }

    /** Sheets and dialogs are drawn in the tracker colour too, so a button or a clock never shows the app colour on a tracker page. */
    FeatureColoured(words.feature) {
    found?.let { stretches -> FoundSleepSheet(stretches, onAdd = viewModel::addStretches, onClose = viewModel::closeFound) }
    day?.entries?.firstOrNull { it.id == editingId }?.let { entry ->
        val done = { editingId = null }
        if (tracker == Tracker.Sleep) {
            val (slept, woke) = remember(entry) { sleepTimes(entry) }
            SleepTimesDialogs(onAdd = { from, until -> viewModel.editSleep(entry, from, until) }, onDone = done, from = slept, until = woke)
        } else {
            AddSheet(
                tracker = tracker,
                words = words,
                onAmount = {
                    viewModel.edit(entry, it)
                    done()
                },
                onSaid = {
                    viewModel.edit(entry, it)
                    done()
                },
                onClose = done,
                start = entry.amount?.let { AmountFormat.format(it).replace(",", "") } ?: entry.text,
                title = stringResource(R.string.track_edit, name),
                time = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).toLocalTime(),
                onTime = { viewModel.editTime(entry, it) },
            )
        }
    }
    when (over) {
        Over.NOTHING -> Unit
        Over.ADDING -> AddSheet(
            tracker = tracker,
            words = words,
            onAmount = {
                viewModel.add(tracker, it)
                over = Over.NOTHING
            },
            onSaid = {
                viewModel.add(tracker, it)
                over = Over.NOTHING
            },
            onClose = { over = Over.NOTHING },
        )
        Over.SLEEP_TIMES -> SleepTimesDialogs(onAdd = viewModel::addSleep, onDone = { over = Over.NOTHING })
        Over.HISTORY -> HistorySheet(tracker, words, goal, onClose = { over = Over.NOTHING })
        Over.SETTINGS -> AnujBottomSheet(onDismiss = {
            over = Over.NOTHING
        }, title = stringResource(R.string.track_settings_of, name)) {
            if (goal != null) {
                GoalField(
                    goal = goal,
                    onSave = {
                        viewModel.setGoal(tracker, it)
                        over = Over.NOTHING
                    },
                )
            }
            if (tracker == Tracker.Sleep) {
                SwitchRow(
                    label = stringResource(R.string.sleep_ask),
                    detail = stringResource(R.string.sleep_ask_detail),
                    checked = sleepAsking == true,
                    onChange = { on -> viewModel.setSleepAsking(on) { watch(steps = counting == true, sleep = on) } },
                )
            }
        }
    }

    }

    /** The gear holds the day's goal, and for Sleep its question; a tracker with neither shows no gear. */
    val gear: (@Composable RowScope.() -> Unit)? = if (goal != null || tracker == Tracker.Sleep) {
        {
            IconButton(onClick = { over = Over.SETTINGS }) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.track_settings_of, name))
            }
        }
    } else {
        null
    }

    /**
     * Everything the page can do, for its dock: one filled button for the
     * way used most, then the others. What is offered follows the tracker
     * and the day, since an earlier day cannot be counted or searched now.
     */
    val usual = tracker.quickAmounts.singleOrNull()
    val type = { over = Over.ADDING }
    val dock = buildList {
        when {
            tracker == Tracker.Steps -> {
                if (onToday && viewModel.canCountSteps) {
                    if (counting != true) {
                        add(
                            DockAction(Icons.Filled.PlayArrow, stringResource(R.string.dock_start), primary = true) {
                                /** The permission to count steps came with Android 10; before that the sensor needs none. */
                                if (viewModel.mayCountSteps || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                    startCounting()
                                } else {
                                    askToCount.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                }
                            }
                        )
                    } else {
                        add(DockAction(Icons.Filled.Refresh, stringResource(R.string.steps_refresh), primary = true, onClick = startCounting))
                        add(DockAction(Icons.Filled.Stop, stringResource(R.string.dock_stop), onClick = stopCounting))
                    }
                }
                add(DockAction(Icons.Filled.Edit, stringResource(R.string.track_add), onClick = type))
            }
            tracker == Tracker.Sleep -> {
                /** Going to sleep and waking are one button that changes its meaning; while a sleep is under way it is the only filled one. */
                if (sleepingSince == null) {
                    add(DockAction(Icons.Filled.Bedtime, stringResource(R.string.dock_sleep_now), primary = true, onClick = viewModel::sleepNow))
                } else {
                    add(DockAction(Icons.Filled.WbSunny, stringResource(R.string.dock_awake), primary = true, onClick = viewModel::awake))
                }
                add(DockAction(Icons.Filled.Schedule, stringResource(R.string.dock_times)) { over = Over.SLEEP_TIMES })
                if (onToday && viewModel.canFindSleep) add(DockAction(Icons.Filled.Search, stringResource(R.string.dock_find), onClick = viewModel::findSleep))
                add(DockAction(Icons.Filled.Edit, stringResource(R.string.dock_hours), onClick = type))
            }
            tracker == Tracker.Meditation -> {
                add(DockAction(Icons.Filled.SelfImprovement, stringResource(R.string.dock_meditate), primary = true, onClick = onOpenMeditation))
                add(DockAction(Icons.Filled.Edit, stringResource(R.string.dock_minutes), onClick = type))
            }
            usual != null -> {
                add(DockAction(Icons.Filled.LocalDrink, stringResource(R.string.dock_one_glass), primary = true) {
                    viewModel.add(tracker, usual)
                })
                add(DockAction(Icons.Filled.Edit, stringResource(R.string.dock_other), onClick = type))
            }
            else -> add(DockAction(Icons.Filled.Add, stringResource(R.string.track_add), primary = true, onClick = type))
        }
    }

    /** A tour waiting for an entry moves on when the day gains one, however it was added. */
    val tour = LocalTour.current
    val entryCount = day?.entries?.size ?: 0
    var lastCount by remember { mutableStateOf(entryCount) }
    LaunchedEffect(entryCount) {
        if (entryCount > lastCount) tour?.report(TourEvents.TRACK_ADDED)
        lastCount = entryCount
    }

    /** Everything on the page, from the picked day to the bars and the add button, is in the tracker's own colour. */
    FeatureColoured(words.feature) {
    Box(modifier = Modifier.fillMaxSize()) {
        val entrance = rememberEntrance()
        OneHandList(title = name, onBack = onBack, actions = gear, bottomSpace = DockClearance) {
            item(key = "week") { WeekStrip(viewModel.days, picked, viewModel::pick, modifier = Modifier.riseIn(0, entrance)) }
            item(key = "figure") {
                val nothing = stringResource(if (onToday) R.string.track_nothing_yet else R.string.track_nothing_that_day)
                TrackerHero(
                    icon = words.icon,
                    when_ = if (onToday) stringResource(R.string.track_hero_today) else picked.format(DayFormat),
                    figure = day?.summary?.worded(words, nothing) ?: nothing,
                    progress = goal?.takeIf { it > 0 && tracker != Tracker.Steps }?.let { ((day?.summary?.size ?: 0.0) / it).toFloat() },
                    goalText = goal?.takeIf { tracker != Tracker.Steps }?.let {
                        stringResource(R.string.track_hero_goal, pluralStringResource(words.unit, it.toInt(), AmountFormat.format(it)))
                    },
                    modifier = Modifier.riseIn(1, entrance),
                ) {
                    if (tracker == Tracker.Steps) {
                        StepsGoal(StepFigures(((day?.summary as? TrackSummary.Total)?.amount ?: 0.0).toInt(), goal = goal?.toInt() ?: StepFigures.DEFAULT_GOAL), inset = false)
                    }
                }
            }
            item(key = "bars") {
                WeekBars(
                    sizes = days.map { it.summary.size },
                    pickedIndex = pickedIndex,
                    spoken = stringResource(R.string.track_week_spoken, days.map { it.summary.worded(words) }.joinToString()),
                    values = days.map { day -> day.summary.takeIf { it.size > 0 }?.let { AmountFormat.format(it.size) } ?: "" },
                    goal = goal,
                    onPick = { viewModel.pick(viewModel.days[it]) },
                    modifier = Modifier.padding(bottom = RowGap).riseIn(2, entrance),
                )
            }
            item(key = "history") {
                ActionLine(
                    text = stringResource(R.string.track_history_open),
                    onClick = { over = Over.HISTORY },
                    icon = Icons.Filled.BarChart,
                    modifier = Modifier.padding(horizontal = RowGap).padding(bottom = GroupGap).riseIn(3, entrance),
                )
            }
            val since = sleepingSince
            if (tracker == Tracker.Sleep && since != null) {
                item(key = "sleeping") {
                    Text(
                        stringResource(R.string.sleep_since, Instant.ofEpochMilli(since).atZone(ZoneId.systemDefault()).format(EntryTimeFormat)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = accentColour(),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ScreenPadding, vertical = RowGap),
                    )
                }
            }
            if (tracker == Tracker.Steps && onToday && viewModel.canCountSteps) {
                item(key = "counting") {
                    StepsCounting(
                        when {
                            counting != true -> CountingState.OFF
                            watcherRunning -> CountingState.COUNTING
                            else -> CountingState.STOPPED_BY_PHONE
                        },
                    )
                }
            }
            item(key = "entries") {
                Box(Modifier.riseIn(4, entrance)) {
                    SectionTitle(if (onToday) stringResource(R.string.track_entries_today) else picked.format(DayFormat))
                }
            }
            if (day?.entries.isNullOrEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.track_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ScreenPadding, vertical = GroupGap)
                            .riseIn(5, entrance),
                    )
                }
            }
            itemsIndexed(day?.entries.orEmpty(), key = { _, entry ->
                entry.id
            }) { index, entry ->
                Box(Modifier.riseIn(5 + minOf(index, 4), entrance)) {
                    EntryLine(entry, words, onDelete = { viewModel.delete(entry) }, onEdit = { editingId = entry.id })
                }
            }
        }
        ActionDock(dock, modifier = Modifier.align(LocalOneHand.current.hand.corner).padding(ScreenPadding).tourTarget(TourTargets.DOCK))
    }
    }
}

/**
 * Where an amount or a line is typed or said. It opens with the keyboard
 * up and the cursor in the field, and closes as soon as something is put in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSheet(
    tracker: Tracker,
    words: TrackerWords,
    onAmount: (Double) -> Unit,
    onSaid: (String) -> Unit,
    onClose: () -> Unit,
    start: String = "",
    title: String = stringResource(words.name),
    time: LocalTime? = null,
    onTime: ((LocalTime) -> Unit)? = null,
) {
    var clock by rememberSaveable { mutableStateOf(false) }
    var moment by rememberSaveable { mutableStateOf(time?.toSecondOfDay()) }
    var typed by rememberSaveable { mutableStateOf(start) }
    val focus = remember { FocusRequester() }
    val tour = LocalTour.current
    LaunchedEffect(Unit) {
        tour?.report(TourEvents.TRACK_SHEET)
        focus.requestFocus()
    }
    AnujBottomSheet(onDismiss = onClose, title = title) {
        Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
            if (tracker.quickAmounts.size > 1) {
                Column {
                    tracker.quickAmounts.forEachIndexed { index, amount ->
                        ActionLine(
                            text = stringResource(R.string.track_add_amount, pluralStringResource(words.unit, amount.toInt(), AmountFormat.format(amount))),
                            onClick = { onAmount(amount) },
                            modifier = if (index == tracker.quickAmounts.size / 2) Modifier.tourTarget(TourTargets.TRACK_AMOUNT) else Modifier,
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
                keyboardActions = KeyboardActions(onDone = { onSaid(typed) }),
                trailingIcon = { LocalVoiceInput.current { spoken -> onSaid(spoken) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .tourTarget(TourTargets.TRACK_FIELD),
            )
            moment?.let { seconds ->
                val shown = LocalTime.ofSecondOfDay(seconds.toLong())
                ActionLine(
                    text = stringResource(R.string.track_time_at, shown.format(EntryTimeFormat)),
                    onClick = { clock = true },
                    icon = Icons.Filled.Schedule,
                )
                if (clock) {
                    ClockDialog(
                        initial = shown,
                        okLabel = stringResource(R.string.sleep_pick_save),
                        cancelLabel = stringResource(R.string.sleep_pick_cancel),
                        onPicked = {
                            moment = it.toSecondOfDay()
                            onTime?.invoke(it)
                        },
                        onDismiss = { clock = false },
                    )
                }
            }
            PrimaryButton(
                text = stringResource(R.string.track_save),
                icon = Icons.Filled.Check,
                onClick = { onSaid(typed) },
                enabled = typed.isNotBlank(),
                modifier = Modifier.tourTarget(TourTargets.TRACK_SAVE),
            )
        }
    }
}

/**
 * Where the day's goal is read and changed: the number the bar on Home and
 * on Track fills towards. It is in the tracker's own unit.
 */
@Composable
internal fun GoalField(goal: Double, onSave: (String) -> Unit) {
    var typed by rememberSaveable { mutableStateOf(AmountFormat.format(goal).replace(",", "")) }
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(stringResource(R.string.track_goal)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(typed) }),
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryButton(text = stringResource(R.string.track_save), icon = Icons.Filled.Check, onClick = { onSave(typed) }, enabled = typed.isNotBlank())
    }
}

/**
 * One thing recorded on the day, as a card: the tracker's icon, what was
 * recorded in large type, and when under it, with a way to take it back if
 * it was a slip. A tap changes it (new amount, words, or for sleep new
 * times). A stretch of sleep carries its two times as its note, and those
 * stand under the hours in place of the moment it was saved.
 */
@Composable
internal fun EntryLine(entry: TrackEntry, words: TrackerWords, onDelete: () -> Unit, onEdit: (() -> Unit)? = null) {
    val time = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).format(EntryTimeFormat)
    val amount = entry.amount?.let { pluralStringResource(words.unit, it.toInt(), AmountFormat.format(it)) }
    val note = entry.text.takeIf { it.isNotBlank() }
    val main = amount ?: note.orEmpty()
    val detail = if (amount != null && note != null) note else if (onEdit != null) stringResource(R.string.track_tap_to_change) else null
    /**
     * One record: its icon, the amount in bold with a note or a hint under
     * it, and the time on a small pill at the end, so the two things that
     * can be changed read apart. Removing is a quiet bin, not a cross that
     * looks like closing.
     */
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .then(if (onEdit != null) Modifier.clickable(onClick = onEdit) else Modifier)
            .heightIn(min = EntryHeight)
            .padding(start = EntryInset),
    ) {
        IconBadge(words.icon)
        Column(modifier = Modifier.weight(1f).padding(vertical = RowGap), verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(main, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Text(time, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.track_remove, listOfNotNull(amount, note).joinToString(", ")),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A record card is the height of a field card, and its icon stands where a field's does. */
private val EntryHeight = 64.dp
private val EntryInset = 12.dp

/**
 * The top of a tracker's page, so it is plain at a glance which tracker it
 * is: a card tinted in the tracker's colour, with its icon raised on a
 * round badge, the same icon large and faint in the corner, the day's
 * figure, and how far towards the goal it is. [extra] sits at the bottom,
 * for what one tracker adds (the steps' distance and energy).
 */
@Composable
private fun TrackerHero(
    icon: ImageVector,
    when_: String,
    figure: String,
    progress: Float?,
    goalText: String?,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {},
) {
    val colour = MaterialTheme.colorScheme.primary
    val fill = remember { Animatable(0f) }
    LaunchedEffect(progress) { fill.animateTo((progress ?: 0f).coerceIn(0f, 1f), tween(HERO_FILL_MILLIS, delayMillis = HERO_FILL_DELAY)) }
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = HeroEdge)
            .padding(bottom = RowGap)
            .clip(RoundedCornerShape(HeroCorner))
            .background(Brush.linearGradient(listOf(colour.copy(alpha = 0.22f), colour.copy(alpha = 0.06f)))),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = colour.copy(alpha = 0.1f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 28.dp, y = (-20).dp)
                .size(HeroWatermark)
                .rotate(-12f),
        )
        Column(Modifier.padding(HeroInset), verticalArrangement = Arrangement.spacedBy(HeroGap)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RowGap)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(HeroBadge)
                        .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.3f))
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(lerp(colour, Color.White, 0.25f), colour))),
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                }
                Column {
                    Text(when_, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(figure, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colour)
                }
            }
            if (progress != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(HeroTube)
                        .clip(CircleShape)
                        .background(colour.copy(alpha = 0.15f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fill.value)
                            .height(HeroTube)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(lerp(colour, Color.White, 0.3f), colour))),
                    )
                }
            }
            if (goalText != null) {
                Text(
                    if (progress != null) stringResource(R.string.track_hero_progress, (progress * 100).toInt().coerceAtLeast(0), goalText) else goalText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            extra()
        }
    }
}

/** The card lines up with the entry cards under it. */
private val HeroEdge = 12.dp
private val HeroGap = 10.dp
private val HeroCorner = 24.dp
private val HeroInset = 16.dp
private val HeroBadge = 48.dp
private val HeroWatermark = 112.dp
private val HeroTube = 8.dp
private const val HERO_FILL_MILLIS = 1_000
private const val HERO_FILL_DELAY = 350
