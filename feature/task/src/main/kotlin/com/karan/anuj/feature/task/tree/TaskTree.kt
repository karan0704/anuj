package com.karan.anuj.feature.task.tree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DragHandle
import com.karan.anuj.feature.task.pick.PickSheet
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.ChildProgress
import com.karan.anuj.core.domain.task.ObserveTaskTreeUseCase
import com.karan.anuj.core.domain.task.Priority
import com.karan.anuj.core.domain.task.ReorderStepsUseCase
import com.karan.anuj.core.domain.task.SwipeAction
import com.karan.anuj.core.domain.task.Tag
import com.karan.anuj.core.domain.task.TagActions
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskGroup
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskNode
import com.karan.anuj.core.domain.task.TaskPreferencesUseCase
import com.karan.anuj.core.domain.task.TaskSort
import com.karan.anuj.core.domain.task.TaskTree
import com.karan.anuj.core.domain.task.withoutUnsorted
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.MoreRow
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.ArrangeSheet
import com.karan.anuj.feature.task.common.DateSheet
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.DayClock
import com.karan.anuj.feature.task.common.TaskActions
import com.karan.anuj.feature.task.common.TaskActionsViewModel
import com.karan.anuj.feature.task.common.TaskRow
import com.karan.anuj.feature.task.common.TaskSelection
import com.karan.anuj.feature.task.common.TaskSwipes
import com.karan.anuj.feature.task.common.UndoSnackbars
import com.karan.anuj.feature.task.common.dateLabel
import com.karan.anuj.feature.task.common.priorityLabel
import com.karan.anuj.feature.task.templates.TemplateSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * @property rows the tree as the lines to draw, top to bottom
 * @property loaded false until the first read has come back, so the empty message is not flashed
 */
data class TaskTreeUiState(
    val day: Day,
    val rows: List<TaskNode> = emptyList(),
    val progress: Map<TaskId, ChildProgress> = emptyMap(),
    val tags: List<Tag> = emptyList(),
    val tagFilter: TagId? = null,
    val showFinished: Boolean = false,
    val loaded: Boolean = false,
    val group: TaskGroup = TaskGroup.NONE,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaskTreeViewModel @Inject constructor(
    observeTree: ObserveTaskTreeUseCase,
    tagActions: TagActions,
    private val actions: TaskActions,
    private val preferences: TaskPreferencesUseCase,
    private val reorder: ReorderStepsUseCase,
) : TaskActionsViewModel(actions) {

    /** What the user has chosen about how the tree is shown. */
    private data class ViewChoices(
        val expanded: Set<TaskId> = emptySet(),
        val tagFilter: TagId? = null,
        val showFinished: Boolean = false,
    )

    private val clock = DayClock(viewModelScope)
    private val choices = MutableStateFlow(ViewChoices())

    val state: StateFlow<TaskTreeUiState> =
        combine(
            choices.flatMapLatest { observeTree(includeFinished = it.showFinished) },
            tagActions.observe(),
            choices,
            clock.day,
            preferences.observe(),
        ) { tree, tags, chosen, day, prefs ->
            /**
             * With a tag picked, only tasks carrying it are kept. Their
             * parents usually do not carry it, and the tree layout then
             * shows such tasks at the top level instead of hiding them.
             */
            val sorted = tree.tasks.withoutUnsorted()
            val visible = chosen.tagFilter?.let { tag -> sorted.filter { tag in it.tagIds } } ?: sorted
            TaskTreeUiState(
                day = day,
                rows = TaskTree.flatten(visible, chosen.expanded, TaskTree.orderOf(prefs.sort)),
                progress = tree.progress,
                tags = tags,
                tagFilter = chosen.tagFilter?.takeIf { tag -> tags.any { it.id == tag } },
                showFinished = chosen.showFinished,
                loaded = true,
                group = prefs.look.group,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskTreeUiState(clock.day.value))

    fun toggleExpanded(id: TaskId) = choices.update {
        it.copy(expanded = if (id in it.expanded) it.expanded - id else it.expanded + id)
    }

    fun setTagFilter(tag: TagId?) = choices.update { it.copy(tagFilter = tag) }

    fun setShowFinished(show: Boolean) = choices.update { it.copy(showFinished = show) }

    fun refreshDay() = clock.refresh()

    /**
     * Keeps the order the tasks were dragged into. The hand order shows in
     * the usual order of the list, so that order is chosen if another was.
     */
    fun putInOrder(inOrder: List<TaskId>) {
        actions.writes.launch {
            reorder(inOrder)
            if (preferences.observe().first().sort != TaskSort.PRIORITY) preferences.setSort(TaskSort.PRIORITY)
        }
    }
}

/** Which sheet is open over the tree. */
internal enum class TreeOverlay { NONE, TEMPLATES, TAG_FILTER, ARRANGE, PICK }

/**
 * Every task as a tree, for the part of the Tasks screen under "Later".
 *
 * The Tasks screen is one list: what needs doing today on top, drawn by the
 * today part, and everything else under it, drawn from here. This holds the
 * tree's rows, its lines for the menu and its sheets, so the screen can put
 * each where it belongs.
 */
class LaterTasks internal constructor(
    private val state: TaskTreeUiState,
    private val viewModel: TaskTreeViewModel,
    private val onOpenTask: (TaskId) -> Unit,
    private val overlay: TreeOverlay,
    private val show: (TreeOverlay) -> Unit,
    private val selection: TaskSelection,
    private val open: Boolean,
    private val setOpen: (Boolean) -> Unit,
    private val pickingDay: TaskId?,
    private val pickDay: (TaskId?) -> Unit,
) {
    private val today get() = state.day.date
    private val tagsById = state.tags.associateBy { it.id }

    /** Tag groups come in the order of their names. */
    private val tagOrder = state.tags.sortedBy { it.name.lowercase() }.map { it.id }

    /**
     * Every task in the tree that can be seen, for doing one thing to several
     * of them. While "Later" is closed there are none: "select all" must not
     * take tasks that are out of sight.
     */
    val tasks: List<Task> get() = if (open || state.tagFilter != null) state.rows.map { it.task } else emptyList()

    /** True once the tree has been read and holds no task at all. */
    val isEmpty: Boolean get() = state.loaded && state.rows.isEmpty()

    /**
     * The rows under "Later": every task that is not already shown above.
     * A task shown above takes its steps with it, so nothing appears twice.
     *
     * They are behind one line that says how many there are, closed until
     * it is tapped: the page is for today, and tasks of other days listed
     * under today's read as more to do today. A tag picked to narrow the
     * list opens them, since the list is then what was asked for.
     */
    fun rows(scope: LazyListScope, shownAbove: Set<TaskId>) = with(scope) {
        val rows = state.rows.without(shownAbove)
        val filter = state.tags.firstOrNull { it.id == state.tagFilter }
        val shown = open || filter != null
        if (rows.isNotEmpty() || filter != null) {
            item(key = "later-title") {
                val count = rows.count { it.depth == 0 }
                MoreRow(
                    modifier = Modifier.animateItem(),
                    label = stringResource(R.string.tasks_later),
                    summary = pluralStringResource(R.plurals.tasks_later_count, count, count),
                    expanded = shown,
                    onToggle = { setOpen(!shown) },
                )
            }
        }
        if (!shown) return@with
        /** A chosen tag is shown as the one thing narrowing the list, with its own way out. */
        if (filter != null) {
            item(key = "tag-filter") {
                FieldRow(
                    label = stringResource(R.string.tasks_filter_tag),
                    value = filter.name,
                    onClick = { viewModel.setTagFilter(null) },
                    icon = Icons.Filled.Close,
                )
            }
        }
        val group = state.group
        if (group == TaskGroup.NONE) {
            items(rows, key = { it.task.id.value }) { node -> TaskLine(node, Modifier.animateItem()) }
            return@with
        }
        /** Each task stays with its steps; the blocks are gathered under a heading per group, in the groups' own order. */
        val blocks = mutableListOf<MutableList<TaskNode>>()
        rows.forEach { node -> if (node.depth == 0 || blocks.isEmpty()) blocks += mutableListOf(node) else blocks.last() += node }
        blocks.groupBy { groupKey(it.first().task, group) }.toSortedMap(compareBy { it.order }).forEach { (key, inGroup) ->
            item(key = "group-${key.id}") { GroupHeading(key, Modifier.animateItem()) }
            items(inGroup.flatten(), key = { it.task.id.value }) { node -> TaskLine(node, Modifier.animateItem()) }
        }
    }

    /** Where a top-level task is gathered, and in what order the groups come. */
    private data class GroupKey(val id: String, val order: Int, val day: LocalDate? = null, val priority: Priority? = null, val tag: String? = null)

    private fun groupKey(task: Task, group: TaskGroup): GroupKey = when (group) {
        TaskGroup.DAY -> task.dueDate?.let { GroupKey("day-$it", it.toEpochDay().toInt(), day = it) } ?: GroupKey("day-none", Int.MAX_VALUE)
        TaskGroup.PRIORITY -> GroupKey("priority-${task.priority}", -task.priority.ordinal, priority = task.priority)
        TaskGroup.TAG -> task.tagIds.mapNotNull(tagsById::get).minByOrNull { it.name.lowercase() }
            ?.let { tag -> GroupKey("tag-${tag.id.value}", tagOrder.indexOf(tag.id), tag = tag.name) } ?: GroupKey("tag-none", Int.MAX_VALUE)
        TaskGroup.NONE -> GroupKey("all", 0)
    }

    @Composable
    private fun GroupHeading(key: GroupKey, modifier: Modifier) {
        SectionTitle(
            text = when {
                key.day != null -> dateLabel(key.day, today)
                key.priority != null -> if (key.priority == Priority.NONE) stringResource(R.string.group_no_priority) else priorityLabel(key.priority)
                key.tag != null -> key.tag
                key.id == "day-none" -> stringResource(R.string.task_no_date)
                else -> stringResource(R.string.group_no_tag)
            },
            modifier = modifier,
        )
    }

    /** The steps of a task shown above, when its arrow has been opened there. */
    /** @param shownAbove tasks already in today's list; a step among them is not drawn a second time under its task */
    fun stepsOf(scope: LazyListScope, id: TaskId, shownAbove: Set<TaskId>) = with(scope) {
        items(state.rows.under(id).without(shownAbove), key = { it.task.id.value }) { node -> TaskLine(node, Modifier.animateItem()) }
    }

    /** The arrow that opens a task's steps, for a task shown above; null when it has none. */
    fun stepsArrow(id: TaskId): (@Composable () -> Unit)? {
        val node = state.rows.firstOrNull { it.task.id == id && it.hasChildren } ?: return null
        return { ExpandArrow(node) { viewModel.toggleExpanded(id) } }
    }

    @Composable
    private fun TaskLine(node: TaskNode, modifier: Modifier = Modifier) {
        TreeRow(
            modifier = modifier,
            node = node,
            state = state,
            tagsById = tagsById,
            onToggleDone = { if (node.task.isOpen) viewModel.complete(node.task) else viewModel.reopen(node.task.id) },
            onTomorrow = { viewModel.moveTo(node.task, today.plusDays(1), countsAsCarry = true) },
            onPickDay = { pickDay(node.task.id) },
            onDelete = { viewModel.delete(node.task) },
            onOpen = { if (selection.isActive) selection.toggle(node.task.id) else onOpenTask(node.task.id) },
            onToggleExpanded = { viewModel.toggleExpanded(node.task.id) },
            selected = node.task.id in selection,
            selecting = selection.isActive,
            onHold = { selection.toggle(node.task.id) },
        )
    }

    /**
     * The tree's lines of the menu: ready-made routines, the tag filter and
     * finished tasks.
     *
     * @param close closes the menu the lines are in
     */
    @Composable
    fun MenuLines(close: () -> Unit) {
        ChoiceRow(
            title = stringResource(R.string.pick_title),
            leading = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
            onClick = {
                close()
                show(TreeOverlay.PICK)
            },
        )
        ChoiceRow(
            title = stringResource(R.string.arrange_title),
            leading = { Icon(Icons.Filled.DragHandle, contentDescription = null) },
            onClick = {
                close()
                show(TreeOverlay.ARRANGE)
            },
        )
        ChoiceRow(
            title = stringResource(R.string.tasks_templates),
            leading = { Icon(Icons.Filled.Star, contentDescription = null) },
            onClick = {
                close()
                show(TreeOverlay.TEMPLATES)
            },
        )
        if (state.tags.isNotEmpty()) {
            ChoiceRow(
                title = stringResource(R.string.tasks_filter_tag),
                leading = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                onClick = {
                    close()
                    show(TreeOverlay.TAG_FILTER)
                },
            )
        }
        ChoiceRow(
            title = stringResource(R.string.tasks_show_finished),
            detail = stringResource(if (state.showFinished) R.string.tasks_shown else R.string.tasks_hidden),
            leading = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
            onClick = {
                close()
                viewModel.setShowFinished(!state.showFinished)
            },
        )
    }

    @Composable
    fun Sheets() {
        val closeSheet = { show(TreeOverlay.NONE) }
        pickingDay?.let { id -> state.rows.firstOrNull { it.task.id == id }?.task }?.let { task ->
            DateSheet(
                title = stringResource(R.string.swipe_pick_day),
                initial = task.dueDate ?: today.plusDays(1),
                /** A day picked on purpose is a fresh start, so the carry count is not raised. */
                onPicked = { viewModel.moveTo(task, it, countsAsCarry = false) },
                onDismiss = { pickDay(null) },
            )
        }
        when (overlay) {
            TreeOverlay.NONE -> Unit
            TreeOverlay.TEMPLATES -> TemplateSheet(onDismiss = closeSheet)
            TreeOverlay.PICK -> PickSheet(
                onOpen = { id ->
                    closeSheet()
                    onOpenTask(id)
                },
                onDismiss = closeSheet,
            )
            TreeOverlay.ARRANGE -> ArrangeSheet(
                title = stringResource(R.string.arrange_title),
                tasks = state.rows.filter { it.depth == 0 && it.task.isOpen }.map { it.task },
                onSave = viewModel::putInOrder,
                onDismiss = closeSheet,
            )
            TreeOverlay.TAG_FILTER -> AnujBottomSheet(onDismiss = closeSheet, title = stringResource(R.string.tasks_filter_tag)) {
                PickOne(
                    options = listOf<Tag?>(null) + state.tags,
                    selected = state.tags.firstOrNull { it.id == state.tagFilter },
                    label = { it?.name ?: stringResource(R.string.tasks_all_tags) },
                    onSelect = {
                        viewModel.setTagFilter(it?.id)
                        closeSheet()
                    },
                )
            }
        }
    }
}

/** The rows left once the tasks in [hidden] and everything under them are taken out. */
private fun List<TaskNode>.without(hidden: Set<TaskId>): List<TaskNode> {
    val kept = mutableListOf<TaskNode>()
    var hiddenDepth: Int? = null
    forEach { node ->
        val underHidden = hiddenDepth?.let { node.depth > it } ?: false
        if (!underHidden) {
            hiddenDepth = if (node.task.id in hidden) node.depth else null
            if (hiddenDepth == null) kept += node
        }
    }
    return kept
}

/** The rows drawn under the task [id]: its steps, and theirs, as far as they are opened. */
private fun List<TaskNode>.under(id: TaskId): List<TaskNode> {
    val start = indexOfFirst { it.task.id == id }
    if (start < 0) return emptyList()
    val depth = this[start].depth
    return drop(start + 1).takeWhile { it.depth > depth }
}

/** Reads the tree for the Tasks screen and keeps its day and its "Undo" messages going. */
@Composable
fun rememberLaterTasks(
    snackbar: SnackbarHostState,
    onOpenTask: (TaskId) -> Unit,
    selection: TaskSelection,
    viewModel: TaskTreeViewModel = hiltViewModel(),
): LaterTasks {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var overlay by rememberSaveable { mutableStateOf(TreeOverlay.NONE) }
    var laterOpen by rememberSaveable { mutableStateOf(false) }
    var pickingDay by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose {}
    }
    UndoSnackbars(viewModel.undoable, snackbar, viewModel::undo)

    return LaterTasks(state, viewModel, onOpenTask, overlay, { overlay = it }, selection, laterOpen, { laterOpen = it }, pickingDay?.let(::TaskId)) {
        pickingDay = it?.value
    }
}

@Composable
private fun ExpandArrow(node: TaskNode, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            if (node.expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(if (node.expanded) R.string.tasks_collapse else R.string.tasks_expand, node.task.name),
        )
    }
}

@Composable
private fun TreeRow(
    node: TaskNode,
    state: TaskTreeUiState,
    tagsById: Map<TagId, Tag>,
    onToggleDone: () -> Unit,
    onTomorrow: () -> Unit,
    onPickDay: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    onToggleExpanded: () -> Unit,
    selected: Boolean,
    selecting: Boolean,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expandArrow: @Composable () -> Unit = { ExpandArrow(node, onToggleExpanded) }
    val row: @Composable () -> Unit = {
        TaskRow(
            task = node.task,
            today = state.day.date,
            tags = tagsById,
            progress = state.progress[node.task.id],
            depth = node.depth,
            onToggleDone = onToggleDone,
            onClick = onOpen,
            trailing = if (node.hasChildren) expandArrow else null,
            selected = selected,
            onHold = onHold,
        )
    }
    /**
     * Only an open task can be swiped; a finished one has nothing left to finish or postpone.
     * While rows are being selected nothing is swiped, so a drag cannot finish a task by accident.
     */
    Box(modifier = modifier) {
        if (node.task.isOpen && !selecting) {
            TaskSwipes(
                onAction = { action ->
                    when (action) {
                        SwipeAction.DONE -> onToggleDone()
                        SwipeAction.TOMORROW -> onTomorrow()
                        SwipeAction.PICK_DAY -> onPickDay()
                        SwipeAction.DELETE -> onDelete()
                        SwipeAction.NOTHING -> Unit
                    }
                },
                content = row,
            )
        } else {
            row()
        }
    }
}
