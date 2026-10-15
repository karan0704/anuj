package com.karan.anuj.feature.task.notes

import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.DeleteNoteUseCase
import com.karan.anuj.core.domain.note.GetNoteUseCase
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.MakeTaskFromNoteUseCase
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.ObserveNotesUseCase
import com.karan.anuj.core.domain.note.PinNoteUseCase
import com.karan.anuj.core.domain.note.RestoreNoteUseCase
import com.karan.anuj.core.domain.note.SaveNoteUseCase
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.domain.note.arranged
import com.karan.anuj.core.ui.components.AddButtonClearance
import com.karan.anuj.core.ui.components.BarSearch
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.EditKeys
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.PickOneIcon
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SwipeBack
import com.karan.anuj.core.ui.components.ThumbBar
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * @property query what is typed in the title bar's search; null while the search is closed, and then every note shows
 * @property order how the notes under the pinned ones are arranged
 */
data class NotesUiState(
    val notes: List<KeptNote> = emptyList(),
    val query: String? = null,
    val order: NoteOrder = NoteOrder.NEWEST,
)

@HiltViewModel
class NotesViewModel @Inject constructor(observeNotes: ObserveNotesUseCase) : ViewModel() {

    private val view = MutableStateFlow(NotesUiState())

    val state: StateFlow<NotesUiState> =
        combine(observeNotes(), view) { notes, chosen -> chosen.copy(notes = notes.arranged(chosen.query.orEmpty(), chosen.order)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun search(query: String?) = view.update { it.copy(query = query) }

    fun order(by: NoteOrder) = view.update { it.copy(order = by) }
}

/**
 * The Notes tab: search, the order, and the list of notes. A note opens on a
 * screen of its own through [onOpen]; null there means a new note.
 *
 * @param actions the buttons of the tab's bar that belong to the whole app
 */
@Composable
fun NotesScreen(
    onOpen: (NoteId?) -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        OneHandList(
            title = stringResource(R.string.notes_title),
            search = BarSearch(
                query = state.query,
                onChange = viewModel::search,
                hint = stringResource(R.string.notes_search),
                openLabel = stringResource(R.string.notes_search),
                closeLabel = stringResource(R.string.search_close),
            ),
            actions = {
                PickOneIcon(
                    icon = Icons.AutoMirrored.Filled.Sort,
                    title = stringResource(R.string.notes_order),
                    options = NoteOrder.entries,
                    selected = state.order,
                    label = { stringResource(if (it == NoteOrder.NEWEST) R.string.notes_order_newest else R.string.notes_order_name) },
                    onSelect = viewModel::order,
                )
                actions?.invoke(this)
            },
            bottomSpace = AddButtonClearance,
        ) {
            if (state.notes.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(if (state.query.isNullOrBlank()) R.string.notes_empty else R.string.notes_none_found),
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
                            Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.notes_pinned), tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        null
                    },
                    onClick = { onOpen(note.id) },
                    modifier = Modifier.padding(horizontal = ScreenPadding),
                )
            }
        }
        FloatingActionButton(
            onClick = { onOpen(null) },
            modifier = Modifier
                .align(LocalOneHand.current.hand.corner)
                .padding(ScreenPadding),
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notes_add))
        }
    }
}

/**
 * What the editor shows besides the typing.
 *
 * @property ready false until the note has been read, so the fields never open empty and then fill
 * @property editedAt when the note was last stored; null for a new note not yet saved
 */
data class NoteEditorState(
    val loaded: KeptNote? = null,
    val ready: Boolean = false,
    val pinned: Boolean = false,
    val editedAt: Long? = null,
)

/**
 * One note being written. It is saved while it is typed, a moment after the
 * typing stops, and again on leaving, so a phone that stops the app loses
 * at most the last second of writing.
 */
@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val getNote: GetNoteUseCase,
    private val saveNote: SaveNoteUseCase,
    private val deleteNote: DeleteNoteUseCase,
    private val restoreNote: RestoreNoteUseCase,
    private val pinNote: PinNoteUseCase,
    private val makeTaskFromNote: MakeTaskFromNoteUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    /** The note's id once it has one; a new note gets it on its first save. */
    private var id: NoteId? = savedState.get<String>(NOTE_ID_ARG)?.takeIf { it.isNotEmpty() }?.let(::NoteId)

    private val _state = MutableStateFlow(NoteEditorState())
    val state: StateFlow<NoteEditorState> = _state.asStateFlow()

    private var title = ""
    private var text = ""
    private var pending: Job? = null

    /** One save at a time, so a new note is never created twice by two saves that overlap. */
    private val saving = Mutex()

    init {
        viewModelScope.launch {
            val note = id?.let { getNote(it) }
            title = note?.title.orEmpty()
            text = note?.text.orEmpty()
            _state.value = NoteEditorState(loaded = note, ready = true, pinned = note?.pinned ?: false, editedAt = note?.stamps?.updatedAt)
        }
    }

    /** Called on every change of the title or text; the save follows once typing has paused. */
    fun edit(title: String, text: String) {
        this.title = title
        this.text = text
        pending?.cancel()
        pending = viewModelScope.launch {
            delay(SAVE_AFTER_MS)
            save()
        }
    }

    /** Saves now, in the scope that outlives the screen, so leaving never drops the last words. */
    fun saveNow(then: suspend (NoteId?) -> Unit = {}) {
        pending?.cancel()
        writes.launch { then(save()) }
    }

    private suspend fun save(): NoteId? = saving.withLock {
        val saved = saveNote(id, title, text) ?: return@withLock id
        val firstSave = id == null
        id = saved
        if (firstSave && _state.value.pinned) pinNote(saved, pinned = true)
        _state.update { it.copy(editedAt = getNote(saved)?.stamps?.updatedAt) }
        saved
    }

    /** A new note can be pinned before it has any words; the pin is stored with its first save. */
    fun togglePin() {
        val pinned = !_state.value.pinned
        _state.update { it.copy(pinned = pinned) }
        id?.let { writes.launch { pinNote(it, pinned) } }
    }

    /** Saves first, so the task is made from what is on screen and not from an older copy. */
    fun makeTask(onMade: suspend () -> Unit) = saveNow { saved ->
        if (saved != null && makeTaskFromNote(saved, LocalDate.now()) != null) onMade()
    }

    /**
     * Deletes the note, then [askUndo] shows the Undo message. Its answer is
     * waited for here, outside the screen, which has closed by then.
     */
    fun delete(askUndo: suspend () -> Boolean) {
        pending?.cancel()
        writes.launch {
            val gone = saving.withLock { id } ?: return@launch
            deleteNote(gone)
            if (askUndo()) restoreNote(gone)
        }
    }

    companion object {
        const val NOTE_ID_ARG = "noteId"
        private const val SAVE_AFTER_MS = 800L
    }
}

/** The two things a note is made of. Whichever was touched last is the one the keys and the microphone work on. */
private enum class NotePart { TITLE, TEXT }

private fun TextFieldValue.withSpoken(spoken: String): TextFieldValue {
    val after = TextCursor(text, selection.start, selection.end).replaceSelection(spoken)
    return TextFieldValue(after.text, TextRange(after.end))
}

/** Room kept around the cursor's line when it is brought into view: the box's own inner margin and label, and a little more. */
private val CursorRoom = 48.dp

/** The text box is at least this tall, so a short note still offers a large place to tap. */
private val TextBoxLeast = 240.dp

/**
 * A place to write with nothing drawn around it: no box and no line, even
 * while it is being written in, as in a notes app. [hint] shows in grey
 * while it is empty.
 */
@Composable
private fun PlainField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = singleLine,
        onTextLayout = onTextLayout,
        modifier = modifier,
        decorationBox = { field ->
            Box {
                if (value.text.isEmpty()) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
}

private fun fieldValue(text: String) = TextFieldValue(text, TextRange(text.length))

/**
 * The screen of one note. There is no save button to forget: it saves while
 * it is typed and on leaving.
 *
 * @param snackbar the app's one message host, for the Undo after a delete
 */
@Composable
fun NoteEditorScreen(snackbar: SnackbarHostState, onClose: () -> Unit, viewModel: NoteEditorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.ready) return
    val context = LocalContext.current
    val madeTask = stringResource(R.string.notes_task_made)
    val deleted = stringResource(R.string.notes_deleted)
    val undo = stringResource(R.string.notes_undo)
    NoteEditor(
        note = state.loaded,
        pinned = state.pinned,
        editedAt = state.editedAt,
        onEdit = viewModel::edit,
        onPin = viewModel::togglePin,
        onShare = { title, text ->
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, title)
                .putExtra(Intent.EXTRA_TEXT, listOf(title, text).filter { it.isNotBlank() }.joinToString("\n\n"))
            context.startActivity(Intent.createChooser(send, null))
        },
        onMakeTask = {
            viewModel.makeTask { snackbar.showSnackbar(madeTask) }
            onClose()
        },
        onDelete = {
            viewModel.delete { snackbar.showSnackbar(deleted, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed }
            onClose()
        },
        onClose = {
            viewModel.saveNow()
            onClose()
        },
    )
}

/**
 * One note being written.
 *
 * There is one pad of keys and one microphone for the title and the text
 * alike; they act on the part that was tapped last. While the text is being
 * written the title folds down to a single line, so the text has the room;
 * tapping that line opens the title again.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteEditor(
    note: KeptNote?,
    pinned: Boolean,
    editedAt: Long?,
    onEdit: (title: String, text: String) -> Unit,
    onPin: () -> Unit,
    onShare: (title: String, text: String) -> Unit,
    onMakeTask: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var title by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldValue(note?.title.orEmpty())) }
    var body by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldValue(note?.text.orEmpty())) }
    var part by rememberSaveable { mutableStateOf(NotePart.TEXT) }
    val titleFocus = remember { FocusRequester() }

    /** Asked for when the folded title is tapped: the field does not exist until it has been unfolded, so the focus waits for it. */
    var titleWanted by remember { mutableStateOf(false) }

    /** Moving the cursor is not an edit; only a change of the words starts a save. */
    val setTitle: (TextFieldValue) -> Unit = {
        if (it.text != title.text) onEdit(it.text, body.text)
        title = it
    }
    val setBody: (TextFieldValue) -> Unit = {
        if (it.text != body.text) onEdit(title.text, it.text)
        body = it
    }
    /** Whether the pad of editing keys is out. Back puts it away before it leaves the note; the keyboard closes before either, by Android itself. */
    var keysShown by rememberSaveable { mutableStateOf(true) }
    BackHandler { if (keysShown) keysShown = false else onClose() }
    val speak: (String) -> Unit = { spoken ->
        if (part == NotePart.TITLE) setTitle(title.withSpoken(spoken)) else setBody(body.withSpoken("$spoken "))
    }

    /**
     * The title and text scroll together, and the text box grows with its
     * words. Whenever the cursor moves, or the keyboard or the pad takes room,
     * the cursor's line is brought into view, so it is never left behind them.
     */
    val scroll = rememberScrollState()
    val cursorView = remember { BringIntoViewRequester() }
    var bodyLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime.getBottom(density)
    LaunchedEffect(body.selection, keyboard, keysShown, bodyLayout, part) {
        val layout = bodyLayout ?: return@LaunchedEffect
        if (part != NotePart.TEXT) return@LaunchedEffect
        val end = body.selection.end.coerceIn(0, layout.layoutInput.text.length)
        cursorView.bringIntoView(layout.getCursorRect(end).inflate(with(density) { CursorRoom.toPx() }))
    }

    /** A swipe right anywhere on the note goes back to the list, unless the text took it (a selection handle). */
    SwipeBack(enabled = true, onBack = onClose, fromAnywhere = true) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ThumbBar(
            title = stringResource(R.string.notes_one),
            onBack = onClose,
            actions = {
                if (!keysShown) {
                    LocalVoiceInput.current(speak)
                    IconButton(onClick = { keysShown = true }) {
                        Icon(Icons.Filled.Keyboard, contentDescription = stringResource(R.string.notes_show_keys))
                    }
                }
                IconButton(onClick = onPin) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = stringResource(if (pinned) R.string.notes_unpin else R.string.notes_pin),
                        tint = if (pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
                IconButton(onClick = { onShare(title.text, body.text) }) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.notes_share))
                }
                IconButton(onClick = onMakeTask) {
                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.notes_to_task))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notes_delete))
                }
            },
        )
        Column(modifier = Modifier.weight(1f).verticalScroll(scroll)) {
        AnimatedContent(targetState = part == NotePart.TITLE || titleWanted, label = "title") { unfolded ->
            if (unfolded) {
                PlainField(
                    value = title,
                    onValueChange = setTitle,
                    hint = stringResource(R.string.notes_field_title),
                    style = MaterialTheme.typography.titleLarge,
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
        PlainField(
            value = body,
            onValueChange = setBody,
            hint = stringResource(R.string.notes_field_text),
            style = MaterialTheme.typography.bodyLarge,
            onTextLayout = { bodyLayout = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TextBoxLeast)
                .padding(horizontal = ScreenPadding, vertical = RowGap / 2)
                .bringIntoViewRequester(cursorView)
                .onFocusChanged { if (it.isFocused) part = NotePart.TEXT },
        )
        }
        if (editedAt != null) {
            Text(
                text = stringResource(
                    R.string.notes_edited,
                    DateUtils.formatDateTime(context, editedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
        }
        if (keysShown) {
            EditKeys(
                value = if (part == NotePart.TITLE) title else body,
                onChange = { if (part == NotePart.TITLE) setTitle(it) else setBody(it) },
                modifier = Modifier.fillMaxWidth(),
                onHide = { keysShown = false },
                corner = { LocalVoiceInput.current(speak) },
            )
        }
    }
    }
}
