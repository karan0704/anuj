package com.karan.anuj.ui.track

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.R
import com.karan.anuj.core.domain.track.StepFigures
import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackSummary
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.track.goalOf
import com.karan.anuj.core.domain.track.size
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.components.WeekBars
import com.karan.anuj.core.ui.components.WeekStrip
import com.karan.anuj.steps.StepCountWorker
import com.karan.anuj.steps.WatchService
import java.time.Instant
import java.time.ZoneId

/** What is open on top of a tracker's page; one at a time, so two sheets never stack. */
private enum class Over { NOTHING, ADDING, SLEEP_TIMES, SETTINGS }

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
fun TrackerScreen(trackerKey: String, onBack: () -> Unit, onOpenMeditation: () -> Unit, viewModel: TrackViewModel = hiltViewModel()) {
    val tracker = Tracker.named(trackerKey) ?: return
    val words = Words[tracker] ?: return
    val week by viewModel.week.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val counting by viewModel.counting.collectAsStateWithLifecycle()
    val sleepAsking by viewModel.sleepAsking.collectAsStateWithLifecycle()
    val watcherRunning by viewModel.watcherRunning.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val goal = goals.goalOf(tracker)
    val context = LocalContext.current
    var over by rememberSaveable { mutableStateOf(Over.NOTHING) }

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
    val askToCount = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startCounting() }

    found?.let { stretches -> FoundSleepSheet(stretches, onAdd = viewModel::addStretches, onClose = viewModel::closeFound) }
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
        Over.SETTINGS -> AnujBottomSheet(onDismiss = { over = Over.NOTHING }, title = stringResource(R.string.track_settings_of, name)) {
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

    OneHandList(title = name, onBack = onBack, actions = gear) {
        item(key = "week") { WeekStrip(viewModel.days, picked, viewModel::pick) }
        item(key = "figure") {
            val nothing = stringResource(if (onToday) R.string.track_nothing_yet else R.string.track_nothing_that_day)
            Text(
                day?.summary?.worded(words, nothing) ?: nothing,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenPadding, vertical = GroupGap),
            )
        }
        if (tracker == Tracker.Steps) {
            item(key = "goal") {
                StepsGoal(
                    StepFigures(((day?.summary as? TrackSummary.Total)?.amount ?: 0.0).toInt(), goal = goal?.toInt() ?: StepFigures.DEFAULT_GOAL),
                    modifier = Modifier.padding(bottom = GroupGap),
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
        if (tracker == Tracker.Steps && onToday && viewModel.canCountSteps) {
            item(key = "counting") {
                StepsCounting(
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
        item(key = "add") {
            AddButtons(
                tracker = tracker,
                words = words,
                findSleep = onToday && viewModel.canFindSleep,
                onAmount = { viewModel.add(tracker, it) },
                onType = { over = Over.ADDING },
                onSleepTimes = { over = Over.SLEEP_TIMES },
                onFindSleep = viewModel::findSleep,
                onOpenMeditation = onOpenMeditation,
            )
        }
        item(key = "entries") {
            SectionTitle(if (onToday) stringResource(R.string.track_entries_today) else picked.format(DayFormat))
        }
        items(day?.entries.orEmpty(), key = { it.id }) { entry -> EntryLine(entry, words, onDelete = { viewModel.delete(entry) }) }
    }
}

/**
 * The ways of adding to the day, as buttons: at most one filled button for
 * the way used most, and outlined ones for the rest. A tracker with a
 * single usual amount (a glass of water) adds it in one tap; anything
 * typed or said opens a sheet.
 *
 * @param findSleep whether looking through the phone's record is offered; only for today, on a phone that keeps one
 */
@Composable
private fun AddButtons(
    tracker: Tracker,
    words: TrackerWords,
    findSleep: Boolean,
    onAmount: (Double) -> Unit,
    onType: () -> Unit,
    onSleepTimes: () -> Unit,
    onFindSleep: () -> Unit,
    onOpenMeditation: () -> Unit,
) {
    val edge = Modifier.padding(horizontal = ScreenPadding)
    val usual = tracker.quickAmounts.singleOrNull()
    Column {
        when {
            tracker == Tracker.Sleep -> {
                PrimaryButton(text = stringResource(R.string.sleep_add), onClick = onSleepTimes, modifier = edge)
                if (findSleep) SecondaryButton(text = stringResource(R.string.sleep_find), onClick = onFindSleep, modifier = edge)
                SecondaryButton(text = stringResource(R.string.track_other_amount), onClick = onType, modifier = edge)
            }
            tracker == Tracker.Meditation -> {
                PrimaryButton(text = stringResource(R.string.meditate_open), onClick = onOpenMeditation, modifier = edge)
                SecondaryButton(text = stringResource(R.string.track_other_amount), onClick = onType, modifier = edge)
            }
            tracker == Tracker.Steps -> SecondaryButton(text = stringResource(R.string.track_add_by_hand), onClick = onType, modifier = edge)
            usual != null -> {
                PrimaryButton(
                    text = stringResource(R.string.track_add_amount, pluralStringResource(words.unit, usual.toInt(), AmountFormat.format(usual))),
                    onClick = { onAmount(usual) },
                    modifier = edge,
                )
                SecondaryButton(text = stringResource(R.string.track_other_amount), onClick = onType, modifier = edge)
            }
            else -> PrimaryButton(text = stringResource(R.string.track_add), onClick = onType, modifier = edge)
        }
    }
}

/**
 * Where an amount or a line is typed or said. It opens with the keyboard
 * up and the cursor in the field, and closes as soon as something is put in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSheet(tracker: Tracker, words: TrackerWords, onAmount: (Double) -> Unit, onSaid: (String) -> Unit, onClose: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AnujBottomSheet(onDismiss = onClose, title = stringResource(words.name)) {
        Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
            if (tracker.quickAmounts.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(ChipSpacing)) {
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
                keyboardActions = KeyboardActions(onDone = { onSaid(typed) }),
                trailingIcon = { LocalVoiceInput.current { spoken -> onSaid(spoken) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
            PrimaryButton(text = stringResource(R.string.track_save), onClick = { onSaid(typed) }, enabled = typed.isNotBlank())
        }
    }
}

/**
 * Where the day's goal is read and changed: the number the bar on Home and
 * on Track fills towards. It is in the tracker's own unit.
 */
@Composable
private fun GoalField(goal: Double, onSave: (String) -> Unit) {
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
        PrimaryButton(text = stringResource(R.string.track_save), onClick = { onSave(typed) }, enabled = typed.isNotBlank())
    }
}

/** One thing recorded on the day, with the time, and a way to take it back if it was a slip. */
@Composable
private fun EntryLine(entry: TrackEntry, words: TrackerWords, onDelete: () -> Unit) {
    val time = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).format(EntryTimeFormat)
    /** An amount that came with a note (a stretch of sleep with its two times) shows both. */
    val amount = entry.amount?.let { pluralStringResource(words.unit, it.toInt(), AmountFormat.format(it)) }
    val what = listOfNotNull(amount, entry.text.takeIf { it.isNotBlank() }).joinToString("  ·  ")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = ScreenPadding, end = RowGap)) {
        Text("$time  ·  $what", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.track_remove, what))
        }
    }
}
