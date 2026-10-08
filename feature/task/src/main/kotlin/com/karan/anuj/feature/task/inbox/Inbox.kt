package com.karan.anuj.feature.task.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.CreateTaskUseCase
import com.karan.anuj.core.domain.task.ObserveInboxUseCase
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskDraft
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.Day
import com.karan.anuj.feature.task.common.SwipeActions
import com.karan.anuj.feature.task.common.TaskActions
import com.karan.anuj.feature.task.common.TaskActionsViewModel
import com.karan.anuj.feature.task.common.TaskRow
import com.karan.anuj.feature.task.common.UndoSnackbars
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class InboxViewModel @Inject constructor(
    observeInbox: ObserveInboxUseCase,
    private val createTask: CreateTaskUseCase,
    private val actions: TaskActions,
) : TaskActionsViewModel(actions) {

    /** Null until the first read has come back, so the empty message is not flashed. */
    val thoughts: StateFlow<List<Task>?> =
        observeInbox().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun capture(text: String) {
        actions.writes.launch { createTask(TaskDraft(name = text), today = Day.now().date) }
    }
}

/**
 * Laid out like a chat: thoughts listed above, a text box pinned to the
 * bottom that rides up with the keyboard. The box keeps the focus after
 * each thought, so several can be caught one after another.
 */
@Composable
fun InboxScreen(
    snackbar: SnackbarHostState,
    onOpenTask: (TaskId) -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    onRemind: ((String) -> Unit)? = null,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val thoughts by viewModel.thoughts.collectAsStateWithLifecycle()
    val today = Day.now().date

    UndoSnackbars(viewModel.undoable, snackbar, viewModel::undo)

    Column(modifier = Modifier.fillMaxSize()) {
        val list = thoughts
        OneHandList(
            title = stringResource(R.string.inbox_title),
            actions = actions,
            /** The thought box is under the list, not over it, so no room has to be left for it. */
            modifier = Modifier.weight(1f),
        ) {
            /** The empty message is a row of the same list, so the screen comes down to the thumb whether or not it holds anything. */
            if (list != null && list.isEmpty()) item(key = "empty") { EmptyInbox() }
            items(list.orEmpty(), key = { it.id.value }) { task ->
                SwipeActions(
                    rightLabel = stringResource(R.string.task_swipe_done),
                    onSwipeRight = { viewModel.complete(task) },
                    leftLabel = stringResource(R.string.task_swipe_tomorrow),
                    onSwipeLeft = { viewModel.moveTo(task, today.plusDays(1), countsAsCarry = false) },
                ) {
                    TaskRow(
                        task = task,
                        today = today,
                        onToggleDone = { viewModel.complete(task) },
                        onClick = { onOpenTask(task.id) },
                        /** Giving a thought a day is what sorts it, so "Today" is one tap away on every row. */
                        trailing = {
                            /** A thought that is really "ring at a time" becomes a reminder and leaves the inbox. */
                            if (onRemind != null) {
                                AssistChip(
                                    onClick = {
                                        onRemind(task.name)
                                        viewModel.delete(task)
                                    },
                                    label = { Text(stringResource(R.string.inbox_remind)) },
                                    modifier = Modifier.padding(end = ChipSpacing),
                                )
                            }
                            AssistChip(
                                onClick = { viewModel.moveTo(task, today, countsAsCarry = false) },
                                label = { Text(stringResource(R.string.task_today)) },
                                modifier = Modifier.padding(end = ChipSpacing),
                            )
                        },
                    )
                }
            }
        }

        ThoughtBox(onCapture = viewModel::capture)
    }
}

private val ThoughtBoxShape = RoundedCornerShape(16.dp)
private val SendSize = 40.dp

@Composable
private fun ThoughtBox(onCapture: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = {
        if (text.isNotBlank()) {
            onCapture(text)
            text = ""
        }
    }

    /**
     * The box is a white outlined field floating above the bottom bar, in the
     * look of every other field. Drawn in the bar's own colour it ran into the
     * bar and the two read as one block.
     */
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = ThoughtBoxShape,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(horizontal = RowGap, vertical = RowGap / 2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = ChipSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            /** The field draws no outline or fill of its own: the box round it is its outline. */
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.inbox_hint)) },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(ChipSpacing))
            FilledIconButton(
                onClick = send,
                enabled = text.isNotBlank(),
                modifier = Modifier.size(SendSize),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.inbox_send))
            }
        }
    }
}

@Composable
private fun EmptyInbox(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = GroupGap * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.inbox_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(RowGap))
        Text(
            stringResource(R.string.inbox_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
