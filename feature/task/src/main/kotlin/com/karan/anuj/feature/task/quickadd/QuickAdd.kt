package com.karan.anuj.feature.task.quickadd

import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.core.ui.components.TourTargets
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.LocalTour
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.CreateTaskUseCase
import com.karan.anuj.core.domain.task.DayParts
import com.karan.anuj.core.domain.task.Priority
import com.karan.anuj.core.domain.task.Repetition
import com.karan.anuj.core.domain.task.SuggestTaskNamesUseCase
import com.karan.anuj.core.domain.task.TaskDraft
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.domain.task.TypedTask
import com.karan.anuj.core.domain.task.TypedTaskParser
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.FieldGroup
import com.karan.anuj.core.ui.components.IconBadge
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.PickField
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.TypeBox
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.DayField
import com.karan.anuj.feature.task.common.TimeField
import com.karan.anuj.feature.task.common.Weekend
import com.karan.anuj.feature.task.common.WriteScope
import com.karan.anuj.feature.task.common.dueLabel
import com.karan.anuj.feature.task.common.priorityLabel
import com.karan.anuj.feature.task.common.repetitionLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.karan.anuj.core.ui.theme.Feature

private const val SUGGESTIONS_SHOWN = 2
private const val MINUTES_IN_HOUR = 60

/** What the add button can make. A reminder is made on its own screen, so it is not listed here. */
enum class AddKind { TASK, ROUTINE }

/** How often a new routine comes round; anything finer is set on the routine itself. */
private enum class Rhythm(val label: Int, val repetition: Repetition, val daysOff: Set<DayOfWeek> = emptySet()) {
    DAILY(R.string.repeat_daily, Repetition.Daily()),
    WEEKDAYS(R.string.repeat_weekdays, Repetition.Daily(), Weekend),
    WEEKLY(R.string.repeat_weekly, Repetition.Weekly()),
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val createTask: CreateTaskUseCase,
    private val suggestNames: SuggestTaskNamesUseCase,
    private val writes: WriteScope,
    preferences: TaskPreferencesUseCase,
) : ViewModel() {

    /** Whether Settings says a new task starts on today. */
    val newTaskToday: StateFlow<Boolean> =
        preferences.observe().map { it.look.newTaskToday }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** The user's own clock times for "Morning" and the rest, so the time offered here means what it means on a task. */
    val dayParts: StateFlow<DayParts> =
        preferences.observe().map { it.dayParts }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayParts())

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /** Read again each time the sheet opens, so a task just added is offered straight away. */
    fun loadSuggestions() {
        viewModelScope.launch { _suggestions.value = suggestNames() }
    }

    fun add(
        name: String,
        parentId: TaskId?,
        date: LocalDate?,
        time: LocalTime?,
        priority: Priority,
        repetition: Repetition? = null,
        daysOff: Set<DayOfWeek> = emptySet(),
    ) {
        writes.launch {
            createTask(
                TaskDraft(name = name, parentId = parentId, dueDate = date, dueTime = time, priority = priority, repetition = repetition, daysOff = daysOff),
                today = Day.now().date,
            )
        }
    }

    /** A routine starts today; its first day can be changed on the routine itself. */
    fun addRoutine(name: String, repetition: Repetition, daysOff: Set<DayOfWeek>) {
        writes.launch {
            createTask(TaskDraft(name = name, repetition = repetition, daysOff = daysOff), today = Day.now().date)
        }
    }
}

/**
 * What the add button opens. It asks one thing first, in plain words: is
 * this something to do once, something that comes round again, or only a
 * nudge at a certain time. The three look alike in a list and behave
 * differently, so the choice is made here, where it is easiest to explain.
 *
 * @param onAddReminder opens the screen where a reminder is made; when null the choice is not offered
 * @param more further lines under the three, for things other features add; each is given a way to close the sheet
 */
@Composable
fun AddSheet(
    defaultDate: LocalDate?,
    onDismiss: () -> Unit,
    onAddReminder: (() -> Unit)? = null,
    more: @Composable (close: () -> Unit) -> Unit = {},
) {
    var kind by rememberSaveable { mutableStateOf<AddKind?>(null) }
    val chosen = kind
    val tour = LocalTour.current
    if (chosen != null) {
        QuickAddSheet(parentId = null, defaultDate = defaultDate, onDismiss = onDismiss, kind = chosen)
        return
    }
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.add_kind_title)) {
        ChoiceRow(
            title = stringResource(R.string.kind_task),
            detail = stringResource(R.string.add_kind_task_detail),
            leading = { IconBadge(Icons.Filled.Check, feature = Feature.TASKS) },
            onClick = {
                kind = AddKind.TASK
                tour?.report(TourEvents.TASK_CHOSEN)
            },
            modifier = Modifier.tourTarget(TourTargets.ADD_TASK),
        )
        ChoiceRow(
            title = stringResource(R.string.kind_routine),
            detail = stringResource(R.string.add_kind_routine_detail),
            leading = { IconBadge(Icons.Filled.Refresh, feature = Feature.AGENDA) },
            onClick = { kind = AddKind.ROUTINE },
        )
        if (onAddReminder != null) {
            ChoiceRow(
                title = stringResource(R.string.kind_reminder),
                detail = stringResource(R.string.add_kind_reminder_detail),
                leading = { IconBadge(Icons.Filled.Notifications, feature = Feature.REMINDERS) },
                onClick = {
                    onDismiss()
                    onAddReminder()
                },
            )
        }
        more(onDismiss)
    }
}

/**
 * The fastest way to get a task in: a name, a day, done. Everything else can
 * be set later from the task itself.
 *
 * Names used before are offered as lines; tapping one adds that task at
 * once, so something done regularly takes two taps and no typing.
 *
 * @param parentId set to add a step under an existing task
 * @param defaultDate the day chip that starts selected; null for "No date"
 * @param kind a routine is asked how often it comes round instead of which day
 */
@Composable
fun QuickAddSheet(
    parentId: TaskId?,
    defaultDate: LocalDate?,
    onDismiss: () -> Unit,
    kind: AddKind = AddKind.TASK,
    viewModel: QuickAddViewModel = hiltViewModel(),
) {
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val today = remember { Day.now().date }

    /** During a practice tour the practice task's name is typed in already, so the tour can go straight to the fields. */
    val tour = LocalTour.current
    val practice = tour?.practice?.takeIf { parentId == null && kind == AddKind.TASK }
    var name by rememberSaveable { mutableStateOf(practice.orEmpty()) }

    /** Stored as a day number because a LocalDate cannot be saved across rotation as it is. */
    var dateDay by rememberSaveable { mutableStateOf(defaultDate?.toEpochDay()) }
    val date = dateDay?.let(LocalDate::ofEpochDay)
    var rhythm by rememberSaveable { mutableStateOf(Rhythm.DAILY) }

    /** Stored as minutes of the day, for the same reason the day is stored as a number. */
    var timeMinute by rememberSaveable { mutableStateOf<Int?>(null) }
    val time = timeMinute?.let { LocalTime.of(it / MINUTES_IN_HOUR, it % MINUTES_IN_HOUR) }
    var priority by rememberSaveable { mutableStateOf(Priority.NONE) }
    val dayParts by viewModel.dayParts.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }

    /**
     * Plain words for when, typed with the name ("Milk tomorrow 5pm"), are
     * read as it is typed; what was understood is shown under the name and
     * used over the fields below, which stay for picking by hand.
     */
    val typed = remember(name, today, dayParts) { TypedTaskParser.parse(name, today, dayParts) }
    val add = { taskName: String ->
        if (taskName.isNotBlank()) {
            when (kind) {
                AddKind.TASK -> {
                    val read = if (taskName == name) typed else TypedTaskParser.parse(taskName, today, dayParts)
                    tour?.report(TourEvents.TASK_ADDED)
                    viewModel.add(
                        name = read.name.ifBlank { taskName },
                        parentId = parentId,
                        date = read.date ?: date,
                        time = read.time ?: time,
                        priority = if (read.priority != Priority.NONE) read.priority else priority,
                        repetition = read.repetition,
                        daysOff = read.daysOff,
                    )
                }
                AddKind.ROUTINE -> viewModel.addRoutine(taskName, rhythm.repetition, rhythm.daysOff)
            }
            onDismiss()
        }
    }

    LaunchedEffect(Unit) { viewModel.loadSuggestions() }

    /** A plain new task, with no day handed in, starts on today when Settings says so; the day can still be changed. */
    val startToday by viewModel.newTaskToday.collectAsStateWithLifecycle()
    var dayChosen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startToday) {
        if (startToday && !dayChosen && defaultDate == null && parentId == null && kind == AddKind.TASK) dateDay = today.toEpochDay()
    }

    AnujBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(
            when {
                parentId != null -> R.string.quick_add_subtask_title
                kind == AddKind.ROUTINE -> R.string.quick_add_routine_title
                else -> R.string.quick_add_title
            },
        ),
    ) {
        TypeBox(
            value = name,
            onValueChange = { name = it },
            hint = stringResource(R.string.quick_add_name),
            onDone = { add(name) },
            modifier = Modifier.focusRequester(focus).tourTarget(TourTargets.QUICK_NAME),
            icon = Icons.Filled.Edit,
            /** Say the name instead of typing it. */
            end = { LocalVoiceInput.current { spoken -> name = spoken } },
        )
        if (kind == AddKind.TASK && typed.foundAny) {
            Text(
                understoodLabel(typed, today),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = SuggestionStart, vertical = TextGap),
            )
        }
        /** The name and the fields under it are cards of one width and one gap, so the sheet reads as one form. */
        when (kind) {
            /**
             * Three fields, each opening a short list: the day, the time and the
             * priority are what a task is most often given as it is made, and as
             * fields they fit above the keyboard where wheels would not.
             */
            AddKind.TASK -> FieldGroup(
                lines = listOf(
                    {
                        DayField(date = date, today = today, onChange = {
                            dayChosen = true
                            dateDay = it?.toEpochDay()
                            tour?.report(TourEvents.WHEN_SET)
                        }, card = false)
                    },
                    {
                        Box(Modifier.tourTarget(TourTargets.QUICK_TIME)) {
                            TimeField(
                                time = time,
                                onChange = { picked ->
                                    timeMinute = picked?.let { it.hour * MINUTES_IN_HOUR + it.minute }
                                    tour?.report(TourEvents.WHEN_SET)
                                },
                                parts = dayParts,
                                card = false,
                            )
                        }
                    },
                    {
                        Box(Modifier.tourTarget(TourTargets.QUICK_PRIORITY)) {
                            PickField(
                                title = stringResource(R.string.detail_priority),
                                options = Priority.entries,
                                selected = priority,
                                label = { priorityLabel(it) },
                                onSelect = {
                                    priority = it
                                    tour?.report(TourEvents.PRIORITY_SET)
                                },
                                icon = Icons.Filled.Flag,
                                card = false,
                            )
                        }
                    },
                ),
            )
            AddKind.ROUTINE -> PickField(
                title = stringResource(R.string.detail_repeat),
                options = Rhythm.entries,
                selected = rhythm,
                label = { stringResource(it.label) },
                onSelect = { rhythm = it },
                icon = Icons.Filled.Refresh,
            )
        }

        /** A name used before is a one-off task being added again, so it is not offered for a routine. */
        if (suggestions.isNotEmpty() && kind == AddKind.TASK) {
            /** The newest few only, as lines of one card under the fields: a long list would push the button under the keyboard. */
            Column(Modifier.fillMaxWidth().fieldCard()) {
                Text(
                    stringResource(R.string.quick_add_suggestions),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = SuggestionStart, top = RowGap),
                )
                suggestions.take(SUGGESTIONS_SHOWN).forEach { suggestion ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RowGap),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = ChoiceLineHeight)
                            .clip(PressShape)
                            .clickable(role = Role.Button) { add(suggestion) }
                            .padding(horizontal = SuggestionStart),
                    ) {
                        IconBadge(Icons.Filled.History)
                        Text(suggestion, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Spacer(Modifier.height(RowGap))
        PrimaryButton(
            text = stringResource(if (kind == AddKind.ROUTINE) R.string.quick_add_routine_button else R.string.quick_add_button), icon = Icons.Filled.Add,
            onClick = { add(name) },
            enabled = name.isNotBlank(),
            modifier = Modifier.tourTarget(TourTargets.QUICK_ADD),
        )

        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

/** What was read from the typed words, as one line: "Tomorrow · 5:00 pm · Every day · High". */
@Composable
private fun understoodLabel(typed: TypedTask, today: LocalDate): String = listOfNotNull(
    dueLabel(typed.date, typed.time, today),
    typed.repetition?.let { repetitionLabel(it, typed.daysOff) },
    typed.priority.takeIf { it != Priority.NONE }?.let { priorityLabel(it) },
).joinToString(" · ").let { stringResource(R.string.quick_add_understood, it) }

/** Where a field row's icon starts inside its card, so a suggestion's icon stands under theirs. */
private val SuggestionStart: Dp = 12.dp
