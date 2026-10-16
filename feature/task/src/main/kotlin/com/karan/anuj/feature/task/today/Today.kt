package com.karan.anuj.feature.task.today

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.DoneEntry
import com.karan.anuj.core.domain.task.ObserveTodayUseCase
import com.karan.anuj.core.domain.task.SwipeAction
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskLook
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.domain.task.TasksSection
import com.karan.anuj.core.domain.task.TodayItem
import com.karan.anuj.core.domain.task.TodayLook
import com.karan.anuj.core.domain.task.TodayTasks
import com.karan.anuj.core.ui.components.AddButtonClearance
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.BarSearch
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SmallAction
import com.karan.anuj.core.ui.components.rememberNow
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.DateSheet
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.DayClock
import com.karan.anuj.feature.task.common.LocalTaskLook
import com.karan.anuj.feature.task.common.NowMark
import com.karan.anuj.feature.task.common.SelectionBar
import com.karan.anuj.feature.task.common.TaskActions
import com.karan.anuj.feature.task.common.TaskActionsViewModel
import com.karan.anuj.feature.task.common.TaskRow
import com.karan.anuj.feature.task.common.TaskSelection
import com.karan.anuj.feature.task.common.TaskSwipes
import com.karan.anuj.feature.task.common.TimeSlot
import com.karan.anuj.feature.task.common.TimelineNow
import com.karan.anuj.feature.task.common.TimelineSpot
import com.karan.anuj.feature.task.common.UndoSnackbars
import com.karan.anuj.feature.task.common.placeNow
import com.karan.anuj.feature.task.quickadd.QuickAddSheet
import com.karan.anuj.feature.task.search.SearchViewModel
import com.karan.anuj.feature.task.tree.rememberLaterTasks
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** @property tasks null while the first read is still under way, so the empty message is not flashed */
data class TodayUiState(
    val day: Day,
    val tasks: TodayTasks?,
    val look: TodayLook = TodayLook.TIMELINE,
    val taskLook: TaskLook = TaskLook(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    observeToday: ObserveTodayUseCase,
    preferences: TaskPreferencesUseCase,
    actions: TaskActions,
) : TaskActionsViewModel(actions) {

    private val clock = DayClock(viewModelScope)

    val state: StateFlow<TodayUiState> = clock.day
        .flatMapLatest { day ->
            observeToday(day.date, day.startMillis, day.endMillis).map { TodayUiState(day, it) }
        }
        .combine(preferences.observe()) { state, prefs -> state.copy(look = prefs.todayLook, taskLook = prefs.look) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState(clock.day.value, null))

    fun refreshDay() = clock.refresh()
}

private val EmptyPictureSize = 96.dp
private val TitleDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** Which sheet or dialog is open over the list. Task ids are kept as text so the choice survives rotation. */
private enum class TodayOverlay { NONE, DECIDE, STUCK, ADD_STEP, RESCHEDULE }

/**
 * The Tasks screen, the one the app opens on. It is a single list: what was
 * left undone and needs a decision, what is due today, every other task as a
 * tree under "Later", and what has been finished today. A task is shown once:
 * one that is due today is left out of the tree.
 *
 * @param header read-only, drawn above the bar and scrolled away with the rows
 * @param menuLines the lines the app adds to the menu under the screen's own, such as Settings
 * @param todayRows rows another feature adds under today's tasks, such as today's reminders
 * @param todayRowsEmpty whether those rows are none, so the empty message knows
 */
@Composable
fun TasksScreen(
    snackbar: SnackbarHostState,
    onOpenTask: (TaskId) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    menuLines: @Composable (close: () -> Unit) -> Unit = {},
    todayRows: LazyListScope.() -> Unit = {},
    todayRowsEmpty: Boolean = true,
    viewModel: TodayViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel(),
) {
    /** Rows picked by holding one, across today's part and the later part alike. */
    val selection = remember { TaskSelection() }
    val later = rememberLaterTasks(snackbar, onOpenTask, selection)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = state.day.date
    val now = rememberNow().toLocalTime()
    var overlay by rememberSaveable { mutableStateOf(TodayOverlay.NONE) }
    var overlayTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose {}
    }
    UndoSnackbars(viewModel.undoable, snackbar, viewModel::undo)
    UndoSnackbars(searchViewModel.undoable, snackbar, searchViewModel::undo)

    /** What is typed in the bar's search; null while the search is closed and the list is the usual one. */
    var searchText by rememberSaveable { mutableStateOf<String?>(null) }
    val found by searchViewModel.results.collectAsStateWithLifecycle()
    LaunchedEffect(searchText) { searchViewModel.setQuery(searchText.orEmpty()) }
    /** The back button leaves the search before it leaves the screen. */
    BackHandler(enabled = searchText != null) { searchText = null }

    val tasks = state.tasks
    val overlayTask: Task? = tasks?.let { all ->
        (all.due + all.needsDecision).firstOrNull { it.task.id.value == overlayTaskId }?.task
    }
    val closeOverlay = {
        overlay = TodayOverlay.NONE
        overlayTaskId = null
    }

    /** A tap opens a task, except while rows are being selected, when it adds the row or takes it out. */
    val tapped: (TaskId) -> Unit = { id -> if (selection.isActive) selection.toggle(id) else onOpenTask(id) }

    val hidden = state.taskLook.hiddenSections

    /** The last task of the day ticked: a short celebration. Only a change seen on this screen counts, not opening it on a finished day. */
    var celebrating by remember { mutableStateOf(false) }
    var dueBefore by remember { mutableStateOf<Int?>(null) }
    val dueNow = tasks?.due?.size
    LaunchedEffect(dueNow) {
        val before = dueBefore
        if (before != null && before > 0 && dueNow == 0 && tasks.done.isNotEmpty()) celebrating = true
        dueBefore = dueNow
    }
    CompositionLocalProvider(LocalTaskLook provides state.taskLook) {
    Box(modifier = modifier.fillMaxSize()) {
        val todayTasks = tasks?.let { all -> (all.needsDecision + all.due).map { it.task } }.orEmpty()
        val shownToday = todayTasks.map { it.id }.toSet()
        OneHandList(
            top = header,
            /** The title says how many are overdue, so they are seen without scrolling to them. */
            title = listOfNotNull(
                stringResource(R.string.tasks_title_today, today.format(TitleDay)),
                tasks?.needsDecision?.size?.takeIf { it > 0 }?.let { stringResource(R.string.tasks_title_overdue, it) },
            ).joinToString(" · "),
            search = BarSearch(
                query = searchText,
                onChange = { searchText = it },
                hint = stringResource(R.string.search_title),
                openLabel = stringResource(R.string.tasks_search),
                closeLabel = stringResource(R.string.search_close),
            ),
            actions = {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.tasks_menu))
                }
            },
            bottomSpace = AddButtonClearance,
        ) {
            /** While the search is open the list is what was found, and nothing else. */
            val asked = searchText
            if (asked != null) {
                if (asked.isNotBlank() && found.isEmpty()) {
                    item(key = "search-empty") {
                        Text(
                            stringResource(R.string.search_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(ScreenPadding),
                        )
                    }
                }
                if (asked.isNotBlank()) {
                    /** Found tasks are held to select, like the rows of the usual list. */
                    items(found, key = { "found-${it.id.value}" }) { task ->
                        TaskRow(
                            task = task,
                            today = today,
                            onToggleDone = { searchViewModel.toggleDone(task) },
                            onClick = { tapped(task.id) },
                            selected = task.id in selection,
                            onHold = { selection.toggle(task.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                return@OneHandList
            }

            if (tasks != null && shownToday.isEmpty() && tasks.done.isEmpty() && later.isEmpty && todayRowsEmpty) {
                item(key = "empty") { EmptyToday() }
            }

            /** Tasks whose day has passed: one heading with their count and one "Reschedule" for them all, not a prompt under every row. */
            if (tasks != null && tasks.needsDecision.isNotEmpty() && TasksSection.OVERDUE !in hidden) {
                item(key = "decide-title") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.animateItem()) {
                        SectionTitle(stringResource(R.string.today_overdue_title, tasks.needsDecision.size), modifier = Modifier.weight(1f))
                        SmallAction(
                            text = stringResource(R.string.today_overdue_all),
                            onClick = { overlay = TodayOverlay.DECIDE },
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(end = ScreenPadding),
                        )
                    }
                }
                items(tasks.needsDecision, key = { "decide-${it.task.id.value}" }) { item ->
                    TaskRow(
                        task = item.task,
                        today = today,
                        progress = item.progress,
                        onToggleDone = { viewModel.complete(item.task) },
                        onClick = { tapped(item.task.id) },
                        selected = item.task.id in selection,
                        onHold = { selection.toggle(item.task.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            if (tasks != null && tasks.due.isNotEmpty()) {
                item(key = "due-title") { SectionTitle(stringResource(R.string.today_due_title_left, tasks.due.size), modifier = Modifier.animateItem()) }
                /** Tasks with a time run down a timeline in the order of the day; the rest follow under their own heading. */
                val asTimeline = state.look == TodayLook.TIMELINE
                val timed = if (asTimeline) tasks.due.filter { it.task.dueTime != null }.sortedBy { it.task.dueTime } else emptyList()

                /** As a plain list every task is here, in the order it has always had. */
                val anyTime = if (asTimeline) tasks.due.filter { it.task.dueTime == null } else tasks.due
                val dueRow: LazyListScope.(TodayItem, TimelineSpot?) -> Unit = { item, spot ->
                    item(key = "due-${item.task.id.value}") {
                        DueRow(
                            modifier = Modifier.animateItem(),
                            item = item,
                            today = today,
                            stepsArrow = later.stepsArrow(item.task.id),
                            onDone = { viewModel.complete(item.task) },
                            onTomorrow = { viewModel.moveTo(item.task, today.plusDays(1), countsAsCarry = true) },
                            onPickDay = {
                                overlayTaskId = item.task.id.value
                                overlay = TodayOverlay.RESCHEDULE
                            },
                            onDelete = { viewModel.delete(item.task) },
                            onOpen = { tapped(item.task.id) },
                            selected = item.task.id in selection,
                            selecting = selection.isActive,
                            onHold = { selection.toggle(item.task.id) },
                            onStuck = {
                                overlayTaskId = item.task.id.value
                                overlay = TodayOverlay.STUCK
                            },
                            timeline = spot,
                        )
                    }
                    later.stepsOf(this, item.task.id, shownToday)
                }
                /** "Now" crosses the task under way, or stands as its own line between the tasks before and after it. */
                val nowMark = placeNow(timed.map { TimeSlot(it.task.dueTime!!, it.task.estimatedMinutes) }, now)
                val nowBefore = (nowMark as? NowMark.Before)?.index
                val nowInside = nowMark as? NowMark.Inside
                val nowLine: LazyListScope.() -> Unit = {
                    item(key = "now") { TimelineNow(now, first = nowBefore == 0, last = nowBefore == timed.size, modifier = Modifier.animateItem()) }
                }
                timed.forEachIndexed { index, item ->
                    if (index == nowBefore) nowLine()
                    val spot = TimelineSpot(
                        first = index == 0 && nowBefore != 0,
                        last = index == timed.lastIndex && nowBefore != timed.size,
                        minutes = item.task.estimatedMinutes,
                        nowAt = nowInside?.takeIf { it.index == index }?.fraction,
                    )
                    dueRow(item, spot)
                }
                if (timed.isNotEmpty() && nowBefore == timed.size) nowLine()
                if (timed.isNotEmpty() && anyTime.isNotEmpty()) {
                    item(key = "any-time-title") { SectionTitle(stringResource(R.string.today_any_time), modifier = Modifier.animateItem()) }
                }
                anyTime.forEach { item -> dueRow(item, null) }
            }

            todayRows()
            if (TasksSection.LATER !in hidden) later.rows(this, shownAbove = shownToday)

            if (tasks != null && tasks.done.isNotEmpty() && TasksSection.DONE !in hidden) {
                item(key = "done-title") {
                    DoneHeader(count = tasks.done.size, expanded = showDone, onToggle = { showDone = !showDone }, modifier = Modifier.animateItem())
                }
                if (showDone) {
                    items(tasks.done, key = { "done-${it.key}" }) { entry ->
                        DoneRow(entry, onReopen = { entry.taskId?.let(viewModel::reopen) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }

        if (celebrating) {
            Celebration(onOver = { celebrating = false }, modifier = Modifier.align(Alignment.Center))
        }

        /** While rows are selected their bar takes the place of the add button, so the two never sit on each other. */
        if (selection.isActive) {
            val everyTask = (if (searchText != null) found else todayTasks + later.tasks).distinctBy { it.id }
            SelectionBar(
                selection = selection,
                onSelectAll = { selection.take(everyTask.map { it.id }) },
                onDone = {
                    viewModel.completeAll(everyTask.filter { it.id in selection && it.isOpen })
                    selection.clear()
                },
                onDelete = {
                    viewModel.deleteAll(everyTask.filter { it.id in selection })
                    selection.clear()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(ScreenPadding),
            )
        }
    }
    }

    later.Sheets()
    if (menuOpen) {
        val closeMenu = { menuOpen = false }
        AnujBottomSheet(onDismiss = closeMenu, title = stringResource(R.string.tasks_menu)) {
            later.MenuLines(closeMenu)
            menuLines(closeMenu)
        }
    }

    when (overlay) {
        TodayOverlay.NONE -> Unit
        TodayOverlay.DECIDE -> {
            val overdue = tasks?.needsDecision?.map { it.task }.orEmpty()
            val move = { date: LocalDate ->
                viewModel.moveAll(overdue, date)
                closeOverlay()
            }
            DecideSheet(
                count = overdue.size,
                onToday = { move(today) },
                onTomorrow = { move(today.plusDays(1)) },
                onNextWeek = { move(today.plusWeeks(1)) },
                onDrop = {
                    viewModel.deleteAll(overdue)
                    closeOverlay()
                },
                onDismiss = closeOverlay,
            )
        }
        TodayOverlay.ADD_STEP -> QuickAddSheet(
            parentId = overlayTaskId?.let(::TaskId),
            defaultDate = null,
            onDismiss = closeOverlay,
        )
        TodayOverlay.STUCK -> if (overlayTask != null) {
            StuckSheet(
                task = overlayTask,
                onBreakDown = { overlay = TodayOverlay.ADD_STEP },
                onReschedule = { overlay = TodayOverlay.RESCHEDULE },
                onDrop = {
                    viewModel.delete(overlayTask)
                    closeOverlay()
                },
                onDismiss = closeOverlay,
            )
        }
        TodayOverlay.RESCHEDULE -> if (overlayTask != null) {
            DateSheet(
                title = stringResource(R.string.today_stuck_reschedule),
                initial = today.plusDays(1),
                /** A day the user picks on purpose is a fresh start, so the carry count is not raised. */
                onPicked = { viewModel.moveTo(overlayTask, it, countsAsCarry = false) },
                onDismiss = closeOverlay,
            )
        }
    }

    /** If the task a sheet was opened for has left today's list (done elsewhere, moved), the sheet has nothing to act on. */
    val needsTask = overlay == TodayOverlay.STUCK || overlay == TodayOverlay.RESCHEDULE
    LaunchedEffect(needsTask, overlayTask == null, tasks == null) {
        if (needsTask && overlayTask == null && tasks != null) closeOverlay()
    }
}

@Composable
private fun EmptyToday() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = GroupGap * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        /** A picture first, so an empty day reads as a good thing and not as something missing. */
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(EmptyPictureSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(
                Icons.Filled.WbSunny,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(EmptyPictureSize / 2),
            )
        }
        Spacer(Modifier.height(RowGap))
        Text(stringResource(R.string.today_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(RowGap))
        Text(
            stringResource(R.string.today_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DueRow(
    item: TodayItem,
    today: LocalDate,
    onDone: () -> Unit,
    onTomorrow: () -> Unit,
    onPickDay: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    onStuck: () -> Unit,
    selected: Boolean,
    selecting: Boolean,
    onHold: () -> Unit,
    stepsArrow: (@Composable () -> Unit)? = null,
    timeline: TimelineSpot? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        val row: @Composable () -> Unit = {
            TaskRow(
                task = item.task,
                today = today,
                progress = item.progress,
                onToggleDone = onDone,
                onClick = onOpen,
                trailing = stepsArrow,
                selected = selected,
                onHold = onHold,
                timeline = timeline,
            )
        }
        /** While rows are being selected nothing is swiped, so a drag cannot finish a task by accident. */
        if (selecting) {
            row()
        } else {
            TaskSwipes(
                onAction = { action ->
                    when (action) {
                        SwipeAction.DONE -> onDone()
                        SwipeAction.TOMORROW -> onTomorrow()
                        SwipeAction.PICK_DAY -> onPickDay()
                        SwipeAction.DELETE -> onDelete()
                        SwipeAction.NOTHING -> Unit
                    }
                },
                content = row,
            )
        }
        if (item.stuck) {
            SmallAction(
                text = stringResource(R.string.today_stuck, item.task.carryCount),
                onClick = onStuck,
                modifier = Modifier.padding(end = ScreenPadding, bottom = RowGap),
            )
        }
    }
}

/** The answers for every task whose day has passed, given once for them all. They are kept off the list, where a prompt under each row was too much to look at. */
@Composable
private fun DecideSheet(
    count: Int,
    onToday: () -> Unit,
    onTomorrow: () -> Unit,
    onNextWeek: () -> Unit,
    onDrop: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnujBottomSheet(onDismiss = onDismiss, title = pluralStringResource(R.plurals.today_overdue_sheet, count, count)) {
        Text(
            stringResource(R.string.today_decide_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RowGap))
        /** Four answers of equal standing, so four rows alike, each with its icon, one under the other. */
        ChoiceRow(title = stringResource(R.string.task_today), onClick = onToday, leading = {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
        })
        ChoiceRow(title = stringResource(R.string.task_tomorrow), onClick = onTomorrow, leading = {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        })
        ChoiceRow(title = stringResource(R.string.task_next_week), onClick = onNextWeek, leading = {
            Icon(Icons.Filled.DateRange, contentDescription = null)
        })
        ChoiceRow(title = stringResource(R.string.today_decide_drop), onClick = onDrop, leading = {
            Icon(Icons.Filled.Delete, contentDescription = null)
        })
    }
}

@Composable
private fun DoneHeader(count: Int, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clip(PressShape)
            .clickable(onClick = onToggle)
            .padding(horizontal = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.today_done_title, count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun DoneRow(entry: DoneEntry, onReopen: () -> Unit, modifier: Modifier = Modifier) {
    val reopenLabel = stringResource(R.string.today_reopen)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (entry.taskId != null) Modifier.clip(PressShape).clickable(onClickLabel = reopenLabel, onClick = onReopen) else Modifier)
            .padding(horizontal = ScreenPadding + 36.dp, vertical = RowGap / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            entry.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textDecoration = TextDecoration.LineThrough,
        )
    }
}

@Composable
private fun StuckSheet(
    task: Task,
    onBreakDown: () -> Unit,
    onReschedule: () -> Unit,
    onDrop: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnujBottomSheet(onDismiss = onDismiss, title = task.name) {
        Text(
            stringResource(R.string.today_stuck, task.carryCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RowGap))
        PrimaryButton(text = stringResource(R.string.today_stuck_break), icon = Icons.AutoMirrored.Filled.List, onClick = onBreakDown)
        Spacer(Modifier.height(RowGap))
        SecondaryButton(text = stringResource(R.string.today_stuck_reschedule), icon = Icons.Filled.Event, onClick = onReschedule)
        Spacer(Modifier.height(RowGap))
        SecondaryButton(text = stringResource(R.string.today_stuck_drop), icon = Icons.Filled.Delete, onClick = onDrop)
    }
}
