package com.karan.anuj.feature.task.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.karan.anuj.core.domain.task.Attachment
import com.karan.anuj.core.domain.task.CarryOverRule
import com.karan.anuj.core.domain.task.DetailPart
import com.karan.anuj.core.domain.task.Energy
import com.karan.anuj.core.domain.task.Note
import com.karan.anuj.core.domain.task.OccurrenceOutcome
import com.karan.anuj.core.domain.task.Priority
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskDetail
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.task.TaskPreferences
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.AnujPopup
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.FieldCardInset
import com.karan.anuj.core.ui.components.FieldRow
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.components.MoreRow
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PickField
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.ThumbBar
import com.karan.anuj.core.ui.components.TypeField
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.sharedItem
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.CarryOverSheet
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.DueSheet
import com.karan.anuj.feature.task.common.LocalTaskLook
import com.karan.anuj.feature.task.common.RepeatSheet
import com.karan.anuj.feature.task.common.SwipeActions
import com.karan.anuj.feature.task.common.TagsSheet
import com.karan.anuj.feature.task.common.TextEditSheet
import com.karan.anuj.feature.task.common.TickCircle
import com.karan.anuj.feature.task.common.TickRoom
import com.karan.anuj.feature.task.common.UndoSnackbars
import com.karan.anuj.feature.task.common.carryOverLabel
import com.karan.anuj.feature.task.common.dateLabel
import com.karan.anuj.feature.task.common.dueLabel
import com.karan.anuj.feature.task.common.energyLabel
import com.karan.anuj.feature.task.common.estimateLabel
import com.karan.anuj.feature.task.common.priorityColour
import com.karan.anuj.feature.task.common.priorityLabel
import com.karan.anuj.feature.task.common.repetitionLabel
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which sheet is open over the task. */
private enum class DetailSheet { NONE, DUE, REPEAT, PRIORITY, TAGS, CARRY, ADD_NOTE, EDIT_NOTE, MOVE, HISTORY, ROUNDS }

/** How long after the last key a name or description written in place is saved. */
private const val SAVE_AFTER_MILLIS = 600L

/**
 * One task with everything that belongs to it, kept short so it does not
 * overwhelm on opening.
 *
 * The name and what the task is about are written in place, as in Google
 * Tasks: tap the words and type. Under them one line of chips says when,
 * how it repeats, its priority and its tags, each opening its sheet. Then
 * come the steps, and the notes and photos once there are any. What is set
 * less often (energy, time needed, what happens when it is not done, the
 * task it is part of) is one tap away under "More".
 *
 * Adding a note or a photo, copying, the history and deleting are in the
 * bar's ⋮ menu, so nothing floats over the page.
 *
 * @param onOpenTask opens another task: the parent, a step, or a fresh copy
 * @param onPlaySteps opens the task's steps one at a time; when null the button is not shown
 * @param extraFields rows another feature adds under "Repeat" (the reminder
 * row). This screen only leaves the place, so tasks know nothing of reminders.
 */
@Composable
fun TaskDetailScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenTask: (TaskId) -> Unit,
    onPlaySteps: ((TaskId) -> Unit)? = null,
    extraFields: @Composable (Task) -> Unit = {},
    onFocus: ((TaskId) -> Unit)? = null,
    viewModel: TaskDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose {}
    }
    UndoSnackbars(viewModel.undoable, snackbar, viewModel::undo)
    RemovedPartSnackbars(viewModel, snackbar)

    Column(modifier = Modifier.fillMaxSize()) {
        when (val current = state) {
            TaskDetailUiState.Loading -> ThumbBar(title = stringResource(R.string.detail_title), onBack = onBack)
            TaskDetailUiState.Gone -> {
                OneHandColumn(
                    title = stringResource(R.string.detail_title),
                    onBack = onBack,
                ) {
                    Text(
                        stringResource(R.string.detail_gone),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(ScreenPadding),
                    )
                }
            }
            is TaskDetailUiState.Loaded -> CompositionLocalProvider(LocalTaskLook provides current.preferences.look) {
                LoadedTask(current.detail, current.day, current.preferences, viewModel, snackbar, onBack, onOpenTask, onPlaySteps, extraFields, onFocus)
            }
        }
    }
}

@Composable
private fun RemovedPartSnackbars(viewModel: TaskDetailViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    LaunchedEffect(viewModel, snackbar) {
        viewModel.removedParts.collect { part ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(
                    message = context.getString(R.string.task_removed_message, part.label),
                    actionLabel = context.getString(R.string.task_undo),
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.restore(part)
            }
        }
    }
}

@Composable
private fun LoadedTask(
    detail: TaskDetail,
    day: Day,
    preferences: TaskPreferences,
    viewModel: TaskDetailViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenTask: (TaskId) -> Unit,
    onPlaySteps: ((TaskId) -> Unit)?,
    extraFields: @Composable (Task) -> Unit,
    onFocus: ((TaskId) -> Unit)?,
) {
    val task = detail.task
    val today = day.date
    var sheet by rememberSaveable { mutableStateOf(DetailSheet.NONE) }
    var more by rememberSaveable { mutableStateOf(false) }

    /** The id of the photo shown large; kept as text so it survives rotation. */
    var openPhotoId by rememberSaveable { mutableStateOf<String?>(null) }

    /** The id of the note being edited. */
    var editingNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    val openMove = {
        viewModel.loadPlacesToGo()
        sheet = DetailSheet.MOVE
    }
    val closeSheet = { sheet = DetailSheet.NONE }
    val copyName = stringResource(R.string.detail_copy_name, task.name)
    val title = stringResource(if (task.repetition != null) R.string.kind_routine else R.string.detail_title)

    val photo = rememberPhotoActions(viewModel)
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    /** The task's row grows into this screen on opening, and this screen shrinks back into it on leaving. */
    Box(modifier = Modifier.fillMaxSize().sharedItem("task-${task.id.value}")) {
        OneHandList(
            title = title,
            onBack = onBack,
            actions = {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.tasks_menu))
                }
            },
        ) {
            item(key = "name") {
                NameRow(
                    task = task,
                    onToggleDone = { if (task.isOpen) viewModel.complete(task) else viewModel.reopen(task.id) },
                    onRename = { text -> viewModel.update { it.copy(name = text) } },
                )
            }

            detail.parent?.let { parent ->
                item(key = "parent") {
                    FieldRow(
                        label = stringResource(R.string.detail_part_of),
                        value = parent.name,
                        onClick = openMove,
                        icon = Icons.Filled.AccountTree,
                    )
                }
            }

            /**
             * The parts in the order set in Settings, any hidden part left out.
             * Chip parts next to each other share one line of chips.
             */
            val parts = preferences.look.parts
            val runs = mutableListOf<MutableList<DetailPart>>()
            parts.forEach { part -> if (part.isChip && runs.lastOrNull()?.firstOrNull()?.isChip == true) runs.last() += part else runs += mutableListOf(part) }
            runs.forEach { run ->
                when (val first = run.first()) {
                    DetailPart.DESCRIPTION -> item(key = "description") {
                        InPlaceText(
                            saved = task.description,
                            hint = stringResource(R.string.detail_description_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            singleLine = false,
                            onSave = { text -> viewModel.update { it.copy(description = text.trim()) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = ScreenPadding + TickRoom, end = ScreenPadding, bottom = RowGap),
                        )
                    }
                    DetailPart.REMINDER_AND_PLACE -> item(key = "reminder-place") { Column { extraFields(task) } }
                    DetailPart.STEPS -> {
                        item(key = "steps-title") {
                            StepsTitle(
                                /** Offered only while there is a step left to do. */
                                onPlay = onPlaySteps?.takeIf { detail.children.any { it.isOpen } }?.let { play -> { play(task.id) } },
                            )
                        }
                        /**
                         * The steps are one card holding a short line each, with the place to
                         * add one as its last line. They are a list to tick through and not
                         * values of the task, so they are not drawn as the fields above are.
                         */
                        item(key = "steps") {
                            StepsCard(
                                steps = detail.children,
                                detailOf = { step ->
                                    listOfNotNull(
                                        dueLabel(step.dueDate, step.dueTime, today),
                                        detail.childProgress[step.id]?.let { stringResource(R.string.task_progress, it.done, it.total) },
                                    ).joinToString(" · ")
                                },
                                onToggleDone = { step -> if (step.isOpen) viewModel.complete(step) else viewModel.reopen(step.id) },
                                onRemove = viewModel::delete,
                                onOpen = { onOpenTask(it.id) },
                                onReorder = viewModel::putStepsInOrder,
                                onAdd = viewModel::addStep,
                            )
                        }
                    }
                    else -> item(key = "chips-${first.name}") {
                        DetailChips(
                            shown = run,
                            due = dueLabel(task.dueDate, task.dueTime, today),
                            repeat = task.repetition?.let { repetitionLabel(task.repetition, task.daysOff) },
                            priority = task.priority,
                            tags = detail.allTags.filter { it.id in task.tagIds }.joinToString(", ") { it.name },
                            onDue = { sheet = DetailSheet.DUE },
                            onRepeat = { sheet = DetailSheet.REPEAT },
                            onPriority = { sheet = DetailSheet.PRIORITY },
                            onTags = { sheet = DetailSheet.TAGS },
                        )
                    }
                }
            }

            /** Notes and photos already on the task are shown; the buttons that add them are in the dock. */
            if (detail.notes.isNotEmpty()) {
                item(key = "notes-title") { SectionTitle(stringResource(R.string.detail_notes)) }
            }
            items(detail.notes, key = { "note-${it.id}" }) { note ->
                NoteRow(
                    note,
                    today = today,
                    onEdit = {
                        editingNoteId = note.id
                        sheet = DetailSheet.EDIT_NOTE
                    },
                    onRemove = { viewModel.removeNote(note) },
                )
            }
            if (detail.attachments.isNotEmpty()) {
                item(key = "photos-title") { SectionTitle(stringResource(R.string.detail_photos)) }
                item(key = "photos") {
                    PhotoStrip(photos = detail.attachments, pathOf = viewModel::photoPath, onOpen = { openPhotoId = it.id })
                }
            }

            item(key = "more-toggle") {
                MoreRow(
                    label = stringResource(R.string.task_more),
                    summary = moreSummary(detail),
                    expanded = more,
                    onToggle = { more = !more },
                )
            }

            /** Every line under "More" is the same field as the ones above it, so the page reads as one list. */
            if (more) {
                item(key = "more") {
                    Column {
                        PickField(
                            title = stringResource(R.string.detail_energy),
                            options = listOf<Energy?>(null) + Energy.entries,
                            selected = task.energy,
                            label = { if (it == null) stringResource(R.string.task_none) else energyLabel(it) },
                            onSelect = { choice -> viewModel.update { it.copy(energy = choice) } },
                            icon = Icons.Filled.Bolt,
                        )
                        PickField(
                            title = stringResource(R.string.detail_estimate),
                            /** "None" first, then the user's lengths; a length no longer offered still shows while this task has it. */
                            options = (listOf<Int?>(null) + preferences.estimateChoices + task.estimatedMinutes).distinct(),
                            selected = task.estimatedMinutes,
                            label = { if (it == null) stringResource(R.string.task_none) else estimateLabel(it) },
                            onSelect = { choice -> viewModel.update { it.copy(estimatedMinutes = choice) } },
                            icon = Icons.Filled.Timer,
                        )
                        FieldRow(
                            label = stringResource(R.string.detail_carry),
                            value = task.carryOver?.let { carryOverLabel(it, today) } ?: inheritLabel(task, hasParent = detail.parent != null),
                            onClick = { sheet = DetailSheet.CARRY },
                            icon = Icons.Filled.Update,
                        )
                        /** A task that is part of another says so at the top; one that is not is put under another from here. */
                        if (detail.parent == null) {
                            FieldRow(
                                label = stringResource(R.string.detail_part_of),
                                value = stringResource(R.string.move_none),
                                onClick = openMove,
                                icon = Icons.Filled.AccountTree,
                            )
                        }
                    }
                }
            }
        }
    }

    if (menuOpen) {
        val close = { menuOpen = false }
        val deletedMessage = stringResource(R.string.task_deleted_message, task.name)
        val shared = sharedText(detail, today)
        val undoLabel = stringResource(R.string.task_undo)
        AnujPopup(onDismiss = close) {
            onFocus?.takeIf { task.isOpen }?.let { focus ->
                ActionLine(text = stringResource(R.string.focus_on_task), icon = Icons.Filled.Timer, onClick = {
                    close()
                    focus(task.id)
                })
            }
            ActionLine(text = stringResource(R.string.dock_note), icon = Icons.AutoMirrored.Filled.NoteAdd, onClick = {
                close()
                sheet = DetailSheet.ADD_NOTE
            })
            ActionLine(text = stringResource(R.string.detail_photo), icon = Icons.Filled.PhotoCamera, onClick = {
                close()
                choosingPhoto = true
            })
            ActionLine(text = stringResource(R.string.dock_copy), icon = Icons.Filled.ContentCopy, onClick = {
                close()
                viewModel.duplicate({ copyName }, onOpenTask)
            })
            ActionLine(text = stringResource(R.string.detail_share), icon = Icons.Filled.Share, onClick = {
                close()
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, task.name).putExtra(Intent.EXTRA_TEXT, shared)
                context.startActivity(Intent.createChooser(send, null))
            })
            if (task.repetition != null) {
                ActionLine(text = stringResource(R.string.rounds_title), icon = Icons.Filled.EventRepeat, onClick = {
                    close()
                    sheet = DetailSheet.ROUNDS
                })
            }
            ActionLine(text = stringResource(R.string.detail_history), icon = Icons.Filled.History, onClick = {
                close()
                sheet = DetailSheet.HISTORY
            })
            /** The screen closes with the task; the message with Undo is shown on the screen under it. */
            ActionLine(text = stringResource(R.string.detail_delete), icon = Icons.Filled.Delete, onClick = {
                close()
                viewModel.moveToTrash(task, onDone = onBack, askUndo = {
                    snackbar.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
                })
            })
        }
    }

    if (choosingPhoto) {
        AnujPopup(onDismiss = { choosingPhoto = false }, title = stringResource(R.string.detail_photo)) {
            ChoiceRow(
                title = stringResource(R.string.detail_take_photo),
                leading = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                onClick = {
                    choosingPhoto = false
                    photo.take()
                },
            )
            ChoiceRow(
                title = stringResource(R.string.detail_choose_photo),
                leading = { Icon(Icons.Filled.Image, contentDescription = null) },
                onClick = {
                    choosingPhoto = false
                    photo.choose()
                },
            )
        }
    }

    when (sheet) {
        DetailSheet.NONE -> Unit
        DetailSheet.PRIORITY -> AnujBottomSheet(onDismiss = closeSheet, title = stringResource(R.string.detail_priority)) {
            Priority.entries.forEach { choice ->
                ChoiceRow(
                    title = priorityLabel(choice),
                    onClick = {
                        viewModel.update { it.copy(priority = choice) }
                        closeSheet()
                    },
                    /** The chosen one shows a tick in place of its flag. */
                    leading = {
                        if (choice == task.priority) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = priorityColour(choice))
                        }
                    },
                )
            }
        }
        DetailSheet.DUE -> DueSheet(
            date = task.dueDate,
            time = task.dueTime,
            today = today,
            /** A repeating task always needs a day to repeat from. */
            allowNoDate = task.repetition == null,
            /**
             * A day chosen here is a deliberate plan, so the missed mark and nothing else is cleared; the carry count stays.
             * A time picked with no day is a time today.
             */
            onSave = { date, time ->
                viewModel.update { it.copy(dueDate = date ?: today.takeIf { time != null }, dueTime = time, missedAt = if (date != it.dueDate) null else it.missedAt) }
            },
            onDismiss = closeSheet,
            dayParts = preferences.dayParts,
        )
        DetailSheet.REPEAT -> RepeatSheet(
            rule = task.repetition,
            daysOff = task.daysOff,
            anchor = task.dueDate ?: today,
            onChange = viewModel::setRepetition,
            onDismiss = closeSheet,
        )
        DetailSheet.TAGS -> TagsSheet(
            allTags = detail.allTags,
            selected = task.tagIds,
            onToggle = viewModel::toggleTag,
            onCreate = viewModel::createTag,
            onChangeTag = viewModel::changeTag,
            onRemoveTag = viewModel::removeTag,
            onDismiss = closeSheet,
        )
        DetailSheet.CARRY -> CarryOverSheet(
            title = stringResource(R.string.detail_carry),
            rule = task.carryOver,
            inheritLabel = inheritLabel(task, hasParent = detail.parent != null),
            today = today,
            onChange = { rule: CarryOverRule? -> viewModel.update { it.copy(carryOver = rule) } },
            onDismiss = closeSheet,
        )
        DetailSheet.HISTORY -> HistorySheet(viewModel, onDismiss = closeSheet)
        DetailSheet.ROUNDS -> RoundsSheet(viewModel, today, onDismiss = closeSheet)
        DetailSheet.EDIT_NOTE -> detail.notes.firstOrNull { it.id == editingNoteId }?.let { note ->
            TextEditSheet(
                title = stringResource(R.string.detail_edit_note),
                initial = note.text,
                hint = stringResource(R.string.detail_note_hint),
                singleLine = false,
                onSave = { text -> viewModel.editNote(note, text) },
                onDismiss = closeSheet,
            )
        }
        DetailSheet.MOVE -> MoveUnderSheet(
            parent = detail.parent,
            viewModel = viewModel,
            onOpenParent = onOpenTask,
            onDismiss = closeSheet,
        )
        DetailSheet.ADD_NOTE -> TextEditSheet(
            title = stringResource(R.string.detail_add_note),
            initial = "",
            hint = stringResource(R.string.detail_note_hint),
            singleLine = false,
            onSave = viewModel::addNote,
            onDismiss = closeSheet,
        )
    }

    detail.attachments.firstOrNull { it.id == openPhotoId }?.let { photo ->
        val label = stringResource(R.string.detail_photo)
        PhotoDialog(
            path = viewModel.photoPath(photo),
            onRemove = {
                viewModel.removePhoto(photo, label)
                openPhotoId = null
            },
            onDismiss = { openPhotoId = null },
        )
    }
}

/**
 * Where a task belongs: under another task as one of its steps, or on its
 * own. The task it is under now can be opened from the top of the list.
 */
@Composable
private fun MoveUnderSheet(parent: Task?, viewModel: TaskDetailViewModel, onOpenParent: (TaskId) -> Unit, onDismiss: () -> Unit) {
    val choices by viewModel.placesToGo.collectAsStateWithLifecycle()
    val put = { under: TaskId? ->
        viewModel.putUnder(under)
        onDismiss()
    }
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.move_title)) {
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            if (parent != null) {
                ActionLine(
                    text = stringResource(R.string.move_open, parent.name),
                    onClick = {
                        onDismiss()
                        onOpenParent(parent.id)
                    },
                    icon = Icons.Filled.AccountTree,
                )
                ChoiceRow(title = stringResource(R.string.move_none), onClick = { put(null) })
            }
            choices.filter { it.id != parent?.id }.forEach { task ->
                ChoiceRow(title = task.name, onClick = { put(task.id) })
            }
        }
    }
}

/** What has been changed on this task and when, to read only. */
/**
 * A routine's past rounds: its streak and how many were done at the top,
 * then each round, latest first, with its day and whether it was done.
 */
@Composable
private fun RoundsSheet(viewModel: TaskDetailViewModel, today: LocalDate, onDismiss: () -> Unit) {
    val rounds by viewModel.rounds.collectAsStateWithLifecycle()
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.rounds_title), twoHeights = true) {
        if (rounds.rounds.isEmpty()) {
            Text(stringResource(R.string.rounds_empty), style = MaterialTheme.typography.bodyLarge)
            return@AnujBottomSheet
        }
        Text(
            pluralStringResource(R.plurals.rounds_streak, rounds.streak, rounds.streak) + " · " +
                stringResource(R.string.rounds_done_of, rounds.done, rounds.rounds.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = RowGap),
        )
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            rounds.rounds.forEach { round ->
                val done = round.outcome == OccurrenceOutcome.DONE
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RowGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ChoiceLineHeight),
                ) {
                    Icon(
                        if (done) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                    Text(dateLabel(round.date, today), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(if (done) R.string.rounds_done else R.string.rounds_missed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistorySheet(viewModel: TaskDetailViewModel, onDismiss: () -> Unit) {
    val lines by viewModel.history.collectAsStateWithLifecycle()
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.detail_history), twoHeights = true) {
        if (lines.isEmpty()) {
            Text(stringResource(R.string.detail_history_empty), style = MaterialTheme.typography.bodyLarge)
        }
        /** The newest few are enough on a sheet; the full log is in Settings. */
        lines.take(HISTORY_LINES_SHOWN).forEach { line ->
            Text(line.what, style = MaterialTheme.typography.bodyLarge)
            Text(
                viewModel.historyMoment(line),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = RowGap / 2),
            )
        }
    }
}

private const val HISTORY_LINES_SHOWN = 20

/** What is already set among the things under "More", so nothing set is ever out of sight. */
@Composable
private fun moreSummary(detail: TaskDetail): String {
    val task = detail.task
    /** Priority and tags are chips at the top now, so the line names only what is under it. */
    val set = buildList {
        task.energy?.let { add(energyLabel(it)) }
        task.estimatedMinutes?.let { add(estimateLabel(it)) }
    }
    return set.joinToString(" · ").ifEmpty { stringResource(R.string.detail_more_hint) }
}

/** What "no rule of its own" means for this task, in words. */
@Composable
private fun inheritLabel(task: Task, hasParent: Boolean): String = stringResource(
    when {
        task.repetition != null -> R.string.carry_repeating_default
        hasParent -> R.string.carry_inherit
        else -> R.string.carry_inherit_default
    },
)

/**
 * The task as plain text for another app: its name, what it is about, when
 * and how often, its steps with a box each (ticked when done) and its notes.
 */
@Composable
private fun sharedText(detail: TaskDetail, today: LocalDate): String {
    val task = detail.task
    val due = dueLabel(task.dueDate, task.dueTime, today)
    val repeat = task.repetition?.let { repetitionLabel(it, task.daysOff) }
    return listOfNotNull(
        task.name,
        task.description.takeIf { it.isNotBlank() },
        listOfNotNull(due, repeat).joinToString(" · ").takeIf { it.isNotEmpty() },
        detail.children.takeIf { it.isNotEmpty() }?.joinToString(NEW_LINE) { (if (it.isDone) TICKED else OPEN) + it.name },
        detail.notes.takeIf { it.isNotEmpty() }?.joinToString(NEW_LINE) { it.text },
    ).joinToString(NEW_LINE + NEW_LINE)
}

private const val NEW_LINE = "\n"
private const val OPEN = "\u2610 "
private const val TICKED = "\u2611 "

@Composable
private fun NameRow(task: Task, onToggleDone: () -> Unit, onRename: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .padding(start = ScreenPadding - (TickRoom - TickInRoom) / 2, end = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TickCircle(done = task.isDone, priority = task.priority, label = stringResource(R.string.task_mark_done, task.name), onToggle = onToggleDone)
        InPlaceText(
            saved = task.name,
            hint = stringResource(R.string.quick_add_name),
            style = MaterialTheme.typography.headlineSmall.copy(textDecoration = if (task.isDone) TextDecoration.LineThrough else null),
            singleLine = false,
            /** A task keeps a name: clearing it all is not saved. */
            onSave = { text -> text.trim().takeIf { it.isNotEmpty() }?.let(onRename) },
            modifier = Modifier
                .weight(1f)
                .padding(vertical = RowGap / 2),
        )
    }
}

/** How wide the tick circle itself is inside its touch room, so the name row lines up with the page. */
private val TickInRoom = 22.dp

/**
 * Words written in place, with no box and no sheet: the field saves a short
 * moment after the last key and again when the screen is left, and it takes
 * up any change saved elsewhere while it is not being written in.
 */
@Composable
private fun InPlaceText(saved: String, hint: String, style: TextStyle, singleLine: Boolean, onSave: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf(saved) }
    var writing by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(text)
    val stored by rememberUpdatedState(saved)
    val save by rememberUpdatedState(onSave)
    LaunchedEffect(saved) { if (!writing) text = saved }
    LaunchedEffect(text) {
        if (text == saved) return@LaunchedEffect
        delay(SAVE_AFTER_MILLIS)
        save(text)
    }
    DisposableEffect(Unit) { onDispose { if (latest != stored) save(latest) } }
    BasicTextField(
        value = text,
        onValueChange = { text = it },
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.onFocusChanged {
            writing = it.isFocused
            if (!it.isFocused && text != saved) save(text)
        },
        decorationBox = { field ->
            Box {
                if (text.isEmpty()) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
}

/**
 * The task's values set most often, as one line of chips: when, how it
 * repeats, its priority and its tags. A chip with nothing set says what it
 * is for; each one opens its sheet.
 */
@Composable
private fun DetailChips(
    shown: List<DetailPart>,
    due: String?,
    repeat: String?,
    priority: Priority,
    tags: String,
    onDue: () -> Unit,
    onRepeat: () -> Unit,
    onPriority: () -> Unit,
    onTags: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding),
    ) {
        shown.forEach { part ->
            when (part) {
                DetailPart.WHEN -> DetailChip(due ?: stringResource(R.string.task_no_date), Icons.Filled.Event, set = due != null, onClick = onDue)
                DetailPart.REPEAT -> DetailChip(repeat ?: stringResource(R.string.detail_repeat), Icons.Filled.Repeat, set = repeat != null, onClick = onRepeat)
                DetailPart.PRIORITY -> DetailChip(
                    if (priority == Priority.NONE) stringResource(R.string.detail_priority) else priorityLabel(priority),
                    Icons.Filled.Flag,
                    set = priority != Priority.NONE,
                    tint = priorityColour(priority).takeIf { priority != Priority.NONE },
                    onClick = onPriority,
                )
                DetailPart.TAGS -> DetailChip(tags.ifEmpty { stringResource(R.string.detail_tags) }, Icons.AutoMirrored.Filled.Label, set = tags.isNotEmpty(), onClick = onTags)
                else -> Unit
            }
        }
    }
}

@Composable
private fun DetailChip(text: String, icon: ImageVector, set: Boolean, onClick: () -> Unit, tint: Color? = null) {
    AssistChip(
        onClick = onClick,
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize), tint = tint ?: LocalContentColor.current) },
        colors = if (set) AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else AssistChipDefaults.assistChipColors(),
    )
}

@Composable
private fun StepsTitle(onPlay: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().padding(end = FieldCardInset)) {
        SectionTitle(stringResource(R.string.detail_steps), modifier = Modifier.weight(1f))
        if (onPlay != null) {
            val label = stringResource(R.string.detail_play_steps)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TextGap * 2),
                modifier = Modifier
                    .padding(bottom = TextGap * 2)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(role = Role.Button, onClick = onPlay)
                    .semantics(mergeDescendants = true) { contentDescription = label }
                    .padding(start = ChipSpacing, end = RowGap, top = TextGap * 2, bottom = TextGap * 2),
            ) {
                Icon(
                    Icons.Filled.PlayCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(PlayIcon),
                )
                Text(stringResource(R.string.detail_play_short), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

/** How far in a step's words begin: past the tick box, so the lines between steps start under the words. */
private val StepTextInset = 48.dp
private val PlayIcon = 18.dp
private val StepLineHeight = 48.dp

/** A step held by its handle is drawn a little larger and above the others, so it reads as lifted off the list. */
private const val LIFTED_SCALE = 1.02f

/**
 * The steps of a task: one card holding a short line each, with the place
 * to add one as its last line. They are a list to tick through and not
 * values of the task, so they are not drawn as the fields above are.
 *
 * A step is moved by dragging the handle at its end. While it is dragged
 * the order is kept here and the lines change places as it passes them;
 * the new order is saved once it is let go, so a drag is one change and
 * not one for every line passed.
 *
 * @param detailOf the small words under a step's name; empty for none
 * @param onReorder given the ids of the steps in their new order
 */
@Composable
private fun StepsCard(
    steps: List<Task>,
    detailOf: @Composable (Task) -> String,
    onToggleDone: (Task) -> Unit,
    onRemove: (Task) -> Unit,
    onOpen: (Task) -> Unit,
    onReorder: (List<TaskId>) -> Unit,
    onAdd: (String) -> Unit,
) {
    val byId = steps.associateBy { it.id }
    val stored = steps.map { it.id }
    var order by remember(stored) { mutableStateOf(stored) }
    var lifted by remember { mutableStateOf<TaskId?>(null) }
    var carried by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<TaskId, Int>() }

    /** Moves the step one place and reports whether it could. */
    fun shift(id: TaskId, by: Int): Boolean {
        val from = order.indexOf(id)
        val to = from + by
        if (from < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    /** As the lifted step is carried past half of the line next to it, the two change places. */
    fun carry(id: TaskId, amount: Float) {
        carried += amount
        val at = order.indexOf(id)
        val below = order.getOrNull(at + 1)?.let(heights::get) ?: 0
        val above = order.getOrNull(at - 1)?.let(heights::get) ?: 0
        if (below > 0 && carried > below / 2f && shift(id, 1)) carried -= below
        if (above > 0 && carried < -above / 2f && shift(id, -1)) carried += above
    }

    fun drop() {
        lifted = null
        carried = 0f
        if (order != stored) onReorder(order)
    }

    val moveUp = stringResource(R.string.step_move_up)
    val moveDown = stringResource(R.string.step_move_down)

    Column(modifier = Modifier.fillMaxWidth().fieldCard()) {
        order.mapNotNull(byId::get).forEach { step ->
            key(step.id.value) {
                val isLifted = lifted == step.id
                Column(
                    modifier = Modifier
                        .onSizeChanged { heights[step.id] = it.height }
                        .zIndex(if (isLifted) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isLifted) carried else 0f
                            scaleX = if (isLifted) LIFTED_SCALE else 1f
                            scaleY = if (isLifted) LIFTED_SCALE else 1f
                            shadowElevation = if (isLifted) LiftedShadow.toPx() else 0f
                        },
                ) {
                    SwipeActions(
                        rightLabel = stringResource(R.string.task_swipe_done),
                        onSwipeRight = { onToggleDone(step) },
                        leftLabel = stringResource(R.string.task_remove),
                        onSwipeLeft = { onRemove(step) },
                    ) {
                        StepLine(
                            step = step,
                            detail = detailOf(step),
                            onToggleDone = { onToggleDone(step) },
                            onClick = { onOpen(step) },
                            handle = Modifier
                                .pointerInput(step.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            lifted = step.id
                                            carried = 0f
                                        },
                                        onDragEnd = { drop() },
                                        onDragCancel = { drop() },
                                    ) { change, amount ->
                                        change.consume()
                                        carry(step.id, amount.y)
                                    }
                                }
                                /** The same move for someone who cannot drag: one place up or down at a time. */
                                .semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction(moveUp) { shift(step.id, -1).also { if (it) drop() } },
                                        CustomAccessibilityAction(moveDown) { shift(step.id, 1).also { if (it) drop() } },
                                    )
                                },
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = StepTextInset))
                }
            }
        }
        TypeField(
            hint = stringResource(R.string.detail_add_step),
            actionIcon = Icons.Filled.Add,
            actionLabel = stringResource(R.string.task_add),
            onAction = onAdd,
            card = false,
        )
    }
}

private val LiftedShadow = 8.dp

/**
 * One step, as a line of the steps card: a box to tick, its name, in small
 * words what else there is to know about it, and at its end the handle it
 * is dragged by.
 *
 * @param detail its day and how many of its own steps are done; empty when there is neither
 * @param handle what makes the handle draggable; the card it sits in knows the order, so the dragging is its to do
 */
@Composable
private fun StepLine(step: Task, detail: String, onToggleDone: () -> Unit, onClick: () -> Unit, handle: Modifier) {
    val checkLabel = stringResource(R.string.task_mark_done, step.name)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .heightIn(min = StepLineHeight)
            .clip(PressShape)
            .clickable(onClick = onClick),
    ) {
        Checkbox(
            checked = step.isDone,
            onCheckedChange = { onToggleDone() },
            modifier = Modifier.semantics { contentDescription = checkLabel },
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(
                step.name,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (step.isDone) TextDecoration.LineThrough else null,
                color = if (step.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(contentAlignment = Alignment.Center, modifier = handle.size(StepLineHeight)) {
            Icon(
                Icons.Filled.DragHandle,
                contentDescription = stringResource(R.string.step_move, step.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NoteRow(note: Note, today: LocalDate, onEdit: () -> Unit, onRemove: () -> Unit) {
    val written = Instant.ofEpochMilli(note.stamps.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .clickable(onClick = onEdit)
            .padding(start = ScreenPadding - FieldCardInset, end = ChipSpacing, top = RowGap / 2, bottom = RowGap / 2),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
            Text(dateLabel(written, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.detail_note_remove))
        }
    }
}

@Composable
private fun PhotoStrip(photos: List<Attachment>, pathOf: (Attachment) -> String, onOpen: (Attachment) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
    ) {
        items(photos, key = { it.id }) { photo ->
            AsyncImage(
                model = File(pathOf(photo)),
                contentDescription = stringResource(R.string.detail_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen(photo) },
            )
        }
    }
}

/** The two ways a photo gets onto a task, ready to be started from wherever the page offers them. */
private class PhotoActions(val take: () -> Unit, val choose: () -> Unit)

@Composable
private fun rememberPhotoActions(viewModel: TaskDetailViewModel): PhotoActions {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.addPickedPhoto(it.toString()) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), viewModel::onCameraResult)
    return PhotoActions(
        take = {
            viewModel.prepareCamera { uri ->
                try {
                    camera.launch(Uri.parse(uri))
                } catch (noCameraApp: ActivityNotFoundException) {
                    /** No app can take a photo on this phone; the reserved file is given back. */
                    viewModel.onCameraResult(photoTaken = false)
                }
            }
        },
        choose = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
}

@Composable
private fun PhotoDialog(path: String, onRemove: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.detail_photo_close)) }
        },
        dismissButton = {
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.task_remove)) }
        },
        text = {
            AsyncImage(
                model = File(path),
                contentDescription = stringResource(R.string.detail_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp)),
            )
        },
    )
}
