package com.karan.anuj.feature.task.notes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.DeleteNoteUseCase
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.MakeTaskFromNoteUseCase
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.ObserveNotesUseCase
import com.karan.anuj.core.domain.note.PinNoteUseCase
import com.karan.anuj.core.domain.note.SaveNoteUseCase
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.domain.note.arranged
import com.karan.anuj.core.ui.components.AddButtonClearance
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.EditKeys
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.ThumbBar
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @property query what is typed in the search field; empty shows every note
 * @property order how the notes under the pinned ones are arranged
 */
data class NotesUiState(
    val notes: List<KeptNote> = emptyList(),
    val query: String = "",
    val order: NoteOrder = NoteOrder.NEWEST,
)

@HiltViewModel
class NotesViewModel @Inject constructor(
    observeNotes: ObserveNotesUseCase,
    private val saveNote: SaveNoteUseCase,
    private val deleteNote: DeleteNoteUseCase,
    private val pinNote: PinNoteUseCase,
    private val makeTask: MakeTaskFromNoteUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    private val view = MutableStateFlow(NotesUiState())

    val state: StateFlow<NotesUiState> =
        combine(observeNotes(), view) { notes, chosen -> chosen.copy(notes = notes.arranged(chosen.query, chosen.order)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun search(query: String) = view.update { it.copy(query = query) }

    fun order(by: NoteOrder) = view.update { it.copy(order = by) }

    fun save(id: NoteId?, title: String, text: String) {
        writes.launch { saveNote(id, title, text) }
    }

    fun delete(id: NoteId) {
        writes.launch { deleteNote(id) }
    }

    fun setPinned(id: NoteId, pinned: Boolean) {
        writes.launch { pinNote(id, pinned) }
    }

    /** Saves what is in the editor first, so the task is made from what is on screen and not from an older copy. */
    fun saveAndMakeTask(id: NoteId?, title: String, text: String, onMade: () -> Unit) {
        writes.launch {
            val saved = saveNote(id, title, text) ?: return@launch
            if (makeTask(saved, LocalDate.now()) != null) onMade()
        }
    }
}

/** What the editor is open on: an existing note, or a new one that has no id until it is first saved. */
private data class Editing(val note: KeptNote?)

/**
 * Notes that stand on their own: the list of them, and the editor one opens
 * into. Going back from the editor saves; there is no save button to forget.
 */
@Composable
fun NotesScreen(snackbar: SnackbarHostState, onBack: () -> Unit, viewModel: NotesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Editing?>(null) }
    val scope = rememberCoroutineScope()
    val madeTask = stringResource(R.string.notes_task_made)

    val open = editing
    if (open != null) {
        NoteEditor(
            note = open.note,
            onSave = { title, text -> viewModel.save(open.note?.id, title, text) },
            onDelete = { open.note?.id?.let(viewModel::delete) },
            onPin = { pinned -> open.note?.id?.let { viewModel.setPinned(it, pinned) } },
            onMakeTask = { title, text ->
                viewModel.saveAndMakeTask(open.note?.id, title, text) { scope.launch { snackbar.showSnackbar(madeTask) } }
            },
            onClose = { editing = null },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OneHandList(title = stringResource(R.string.notes_title), onBack = onBack, bottomSpace = AddButtonClearance) {
            item(key = "search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::search,
                    label = { Text(stringResource(R.string.notes_search)) },
                    singleLine = true,
                    trailingIcon = { LocalVoiceInput.current { spoken -> viewModel.search(spoken) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenPadding),
                )
            }
            item(key = "order") {
                PickOne(
                    options = NoteOrder.entries,
                    selected = state.order,
                    label = { stringResource(if (it == NoteOrder.NEWEST) R.string.notes_order_newest else R.string.notes_order_name) },
                    onSelect = viewModel::order,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap / 2),
                )
            }
            if (state.notes.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(if (state.query.isBlank()) R.string.notes_empty else R.string.notes_none_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
                    )
                }
            }
            items(state.notes, key = { it.id.value }) { note ->
                ChoiceRow(
                    title = note.heading.ifEmpty { stringResource(R.string.notes_untitled) },
                    detail = note.text.lineSequence().firstOrNull { it.isNotBlank() && it.trim() != note.heading },
                    leading = if (note.pinned) {
                        {
                            Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.notes_pinned), tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        null
                    },
                    onClick = { editing = Editing(note) },
                    modifier = Modifier.padding(horizontal = ScreenPadding),
                )
            }
        }
        FloatingActionButton(
            onClick = { editing = Editing(null) },
            modifier = Modifier
                .align(LocalOneHand.current.hand.corner)
                .padding(ScreenPadding),
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notes_add))
        }
    }
}

/** The two things a note is made of. Whichever was touched last is the one the keys and the microphone work on. */
private enum class NotePart { TITLE, TEXT }

private fun TextFieldValue.withSpoken(spoken: String): TextFieldValue {
    val after = TextCursor(text, selection.start, selection.end).replaceSelection(spoken)
    return TextFieldValue(after.text, TextRange(after.end))
}

private fun fieldValue(text: String) = TextFieldValue(text, TextRange(text.length))

/**
 * One note being written.
 *
 * There is one pad of keys and one microphone for the title and the text
 * alike; they act on the part that was tapped last. While the text is being
 * written the title folds down to a single line, so the text has the room;
 * tapping that line opens the title again.
 */
@Composable
private fun NoteEditor(
    note: KeptNote?,
    onSave: (title: String, text: String) -> Unit,
    onDelete: () -> Unit,
    onPin: (Boolean) -> Unit,
    onMakeTask: (title: String, text: String) -> Unit,
    onClose: () -> Unit,
) {
    val noteKey = note?.id?.value
    var title by rememberSaveable(noteKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(fieldValue(note?.title.orEmpty()))
    }
    var body by rememberSaveable(noteKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(fieldValue(note?.text.orEmpty()))
    }
    var pinned by rememberSaveable(noteKey) { mutableStateOf(note?.pinned ?: false) }
    var part by rememberSaveable(noteKey) { mutableStateOf(NotePart.TEXT) }
    val titleFocus = remember { FocusRequester() }

    /** Asked for when the folded title is tapped: the field does not exist until it has been unfolded, so the focus waits for it. */
    var titleWanted by remember { mutableStateOf(false) }

    val saveAndClose = {
        onSave(title.text, body.text)
        onClose()
    }
    BackHandler(onBack = saveAndClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ThumbBar(
            title = stringResource(R.string.notes_one),
            onBack = saveAndClose,
            actions = {
                if (note != null) {
                    IconButton(
                        onClick = {
                            pinned = !pinned
                            onPin(pinned)
                        },
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = stringResource(if (pinned) R.string.notes_unpin else R.string.notes_pin),
                            tint = if (pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onMakeTask(title.text, body.text)
                        onClose()
                    },
                ) {
                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.notes_to_task))
                }
                IconButton(
                    onClick = {
                        onDelete()
                        onClose()
                    },
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notes_delete))
                }
            },
        )
        AnimatedContent(targetState = part == NotePart.TITLE || titleWanted, label = "title") { unfolded ->
            if (unfolded) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.notes_field_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenPadding)
                        .focusRequester(titleFocus)
                        .onFocusChanged {
                            if (it.isFocused) {
                                part = NotePart.TITLE
                                titleWanted = false
                            }
                        },
                )
                LaunchedEffect(Unit) { if (titleWanted) titleFocus.requestFocus() }
            } else {
                Text(
                    text = title.text.ifBlank { stringResource(R.string.notes_field_title) },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { titleWanted = true }
                        .padding(horizontal = ScreenPadding, vertical = RowGap),
                )
            }
        }
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(stringResource(R.string.notes_field_text)) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = ScreenPadding, vertical = RowGap / 2)
                .onFocusChanged { if (it.isFocused) part = NotePart.TEXT },
        )
        EditKeys(
            value = if (part == NotePart.TITLE) title else body,
            onChange = { if (part == NotePart.TITLE) title = it else body = it },
            modifier = Modifier.fillMaxWidth(),
            corner = {
                LocalVoiceInput.current { spoken ->
                    if (part == NotePart.TITLE) title = title.withSpoken(spoken) else body = body.withSpoken("$spoken ")
                }
            },
        )
    }
}
