package com.karan.anuj.feature.task.notes

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.DeleteNoteUseCase
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.MakeTaskFromNoteUseCase
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.ObserveNotesUseCase
import com.karan.anuj.core.domain.note.SaveNoteUseCase
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.ui.components.AddButtonClearance
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.EditKeys
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.ThumbBar
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class NotesViewModel @Inject constructor(
    observeNotes: ObserveNotesUseCase,
    private val saveNote: SaveNoteUseCase,
    private val deleteNote: DeleteNoteUseCase,
    private val makeTask: MakeTaskFromNoteUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    val notes: StateFlow<List<KeptNote>> =
        observeNotes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(id: NoteId?, title: String, text: String) {
        writes.launch { saveNote(id, title, text) }
    }

    fun delete(id: NoteId) {
        writes.launch { deleteNote(id) }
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
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Editing?>(null) }
    val scope = rememberCoroutineScope()
    val madeTask = stringResource(R.string.notes_task_made)

    val open = editing
    if (open != null) {
        NoteEditor(
            note = open.note,
            onSave = { title, text -> viewModel.save(open.note?.id, title, text) },
            onDelete = { open.note?.id?.let(viewModel::delete) },
            onMakeTask = { title, text ->
                viewModel.saveAndMakeTask(open.note?.id, title, text) { scope.launch { snackbar.showSnackbar(madeTask) } }
            },
            onClose = { editing = null },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OneHandList(title = stringResource(R.string.notes_title), onBack = onBack, bottomSpace = AddButtonClearance) {
            if (notes.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.notes_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
                    )
                }
            }
            items(notes, key = { it.id.value }) { note ->
                ChoiceRow(
                    title = note.heading.ifEmpty { stringResource(R.string.notes_untitled) },
                    detail = note.text.lineSequence().firstOrNull { it.isNotBlank() && it.trim() != note.heading },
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

/**
 * One note being written. The strip of editing keys rides just above the
 * keyboard, with the microphone as its first key: what is said goes in
 * where the cursor is.
 */
@Composable
private fun NoteEditor(
    note: KeptNote?,
    onSave: (title: String, text: String) -> Unit,
    onDelete: () -> Unit,
    onMakeTask: (title: String, text: String) -> Unit,
    onClose: () -> Unit,
) {
    var title by rememberSaveable(note?.id?.value) { mutableStateOf(note?.title.orEmpty()) }
    var body by rememberSaveable(note?.id?.value, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(note?.text.orEmpty(), TextRange(note?.text.orEmpty().length)))
    }
    val saveAndClose = {
        onSave(title, body.text)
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
                IconButton(
                    onClick = {
                        onMakeTask(title, body.text)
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
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.notes_field_title)) },
            singleLine = true,
            trailingIcon = { LocalVoiceInput.current { spoken -> title = spoken } },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenPadding),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(stringResource(R.string.notes_field_text)) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = ScreenPadding, vertical = 12.dp),
        )
        EditKeys(
            value = body,
            onChange = { body = it },
            modifier = Modifier.fillMaxWidth(),
            extra = {
                LocalVoiceInput.current { spoken ->
                    val after = TextCursor(body.text, body.selection.start, body.selection.end).replaceSelection(spoken)
                    body = TextFieldValue(after.text, TextRange(after.end))
                }
            },
        )
    }
}
