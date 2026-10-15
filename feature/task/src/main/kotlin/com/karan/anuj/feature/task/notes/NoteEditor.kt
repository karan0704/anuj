package com.karan.anuj.feature.task.notes

import java.time.ZoneId
import java.time.LocalTime
import java.time.LocalDateTime
import com.karan.anuj.core.ui.components.LocalUnlock
import com.karan.anuj.core.domain.reminder.Reminder
import com.karan.anuj.core.domain.place.PlaceActions
import com.karan.anuj.core.domain.place.Place
import com.karan.anuj.core.domain.place.NotePlace
import com.karan.anuj.core.domain.note.NoteVersionsUseCase
import com.karan.anuj.core.domain.note.NoteVersion
import com.karan.anuj.core.domain.note.NoteRemindersUseCase
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Alarm
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import java.io.File
import com.karan.anuj.core.domain.note.NoteFileKind
import com.karan.anuj.core.domain.note.NoteAttachmentsUseCase
import com.karan.anuj.core.domain.note.NoteAttachment
import androidx.compose.material.icons.filled.AttachFile
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.graphics.Bitmap
import android.content.ActivityNotFoundException
import com.karan.anuj.core.ui.components.PadKey
import com.karan.anuj.core.domain.note.NoteText
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import kotlin.math.abs
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.core.ui.components.UndoKeys
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.domain.note.findAll
import com.karan.anuj.core.domain.note.TextCount
import com.karan.anuj.core.domain.note.EditHistory
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import android.util.Patterns
import android.net.Uri
import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.ChangeNotesUseCase
import com.karan.anuj.core.domain.note.GetNoteUseCase
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.MakeTaskFromNoteUseCase
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.SaveNoteUseCase
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.AnujPopup
import com.karan.anuj.core.ui.components.EditKeys
import com.karan.anuj.core.ui.components.LocalVoiceInput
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    val colorIndex: Int? = null,
    val labels: Set<TagId> = emptySet(),
    val archived: Boolean = false,
    val locked: Boolean = false,
    val editedAt: Long? = null,
    /** Goes up when the words are replaced from outside the typing (an earlier version brought back), so the fields start again from them. */
    val revision: Int = 0,
)

/**
 * One note being written. It is saved while it is typed, a moment after the
 * typing stops, and again on leaving, so a phone that stops the app loses
 * at most the last second of writing.
 *
 * A new note can be pinned, coloured and labelled before it has any words;
 * those are stored with its first save.
 */
@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val getNote: GetNoteUseCase,
    private val saveNote: SaveNoteUseCase,
    private val change: ChangeNotesUseCase,
    private val makeTaskFromNote: MakeTaskFromNoteUseCase,
    private val files: NoteAttachmentsUseCase,
    private val noteReminders: NoteRemindersUseCase,
    private val versions: NoteVersionsUseCase,
    placeActions: PlaceActions,
    private val writes: WriteScope,
) : ViewModel() {

    /** The note's id once it has one; a new note gets it on its first save. */
    private var id: NoteId? = savedState.get<String>(NOTE_ID_ARG)?.takeIf { it.isNotEmpty() }?.let(::NoteId)
    private val storedId = MutableStateFlow(id)

    /** The note's photos, drawings and recordings; none until the note is stored. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val attachments: StateFlow<List<NoteAttachment>> = storedId
        .flatMapLatest { stored -> stored?.let(files::observe) ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun pathOf(fileName: String): String = files.pathOf(fileName)

    /** The note's time reminders, its place, its earlier versions, and the saved places to choose from. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val reminderTimes: StateFlow<List<Reminder>> = storedId
        .flatMapLatest { stored -> stored?.let(noteReminders::observeTimes) ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val notePlace: StateFlow<NotePlace?> = storedId
        .flatMapLatest { stored -> stored?.let(noteReminders::observePlace) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val versionList: StateFlow<List<NoteVersion>> = storedId
        .flatMapLatest { stored -> stored?.let(versions::observe) ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val places: StateFlow<List<Place>> = placeActions.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The words as they were when the note was opened, kept as a version on leaving if they changed. */
    private var openedTitle = ""
    private var openedText = ""
    private var openedAt = 0L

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
            openedTitle = title
            openedText = text
            openedAt = note?.stamps?.updatedAt ?: 0L
            _state.value = NoteEditorState(
                loaded = note,
                ready = true,
                pinned = note?.pinned ?: false,
                colorIndex = note?.colorIndex,
                labels = note?.labels.orEmpty(),
                archived = note?.isArchived ?: false,
                locked = note?.locked ?: false,
                editedAt = note?.stamps?.updatedAt,
            )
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

    /** @param keepEmpty true to store a note with no words yet, because a file is being kept with it */
    private suspend fun save(keepEmpty: Boolean = false): NoteId? = saving.withLock {
        val saved = saveNote(id, title, text, keepEmpty) ?: return@withLock id
        val firstSave = id == null
        id = saved
        storedId.value = saved
        if (firstSave) {
            val chosen = _state.value
            val ids = listOf(saved)
            if (chosen.pinned) change.pin(ids, pinned = true)
            if (chosen.colorIndex != null) change.colour(ids, chosen.colorIndex)
            chosen.labels.forEach { change.label(ids, it, on = true) }
        }
        _state.update { it.copy(editedAt = getNote(saved)?.stamps?.updatedAt) }
        saved
    }

    /** Applies [action] to the note now when it is stored, or leaves it to the first save when it is not yet. */
    private fun onStored(action: suspend (List<NoteId>) -> Unit) {
        id?.let { stored -> writes.launch { action(listOf(stored)) } }
    }

    fun togglePin() {
        val pinned = !_state.value.pinned
        _state.update { it.copy(pinned = pinned) }
        onStored { change.pin(it, pinned) }
    }

    fun colour(colorIndex: Int?) {
        _state.update { it.copy(colorIndex = colorIndex) }
        onStored { change.colour(it, colorIndex) }
    }

    fun label(tag: TagId, on: Boolean) {
        _state.update { it.copy(labels = if (on) it.labels + tag else it.labels - tag) }
        onStored { change.label(it, tag, on) }
    }

    /** Saves first, so the task is made from what is on screen and not from an older copy. */
    fun makeTask(onMade: suspend () -> Unit) = saveNow { saved ->
        if (saved != null && makeTaskFromNote(saved, LocalDate.now()) != null) onMade()
    }

    /**
     * Archives the note, or brings it back from the archive, then [askUndo]
     * shows the Undo message. Its answer is waited for here, outside the
     * screen, which has closed by then.
     */
    fun archive(askUndo: suspend (archived: Boolean) -> Boolean) {
        val archived = !_state.value.archived
        saveNow { saved ->
            val ids = listOfNotNull(saved)
            if (ids.isEmpty()) return@saveNow
            change.archive(ids, archived)
            if (askUndo(archived)) change.archive(ids, !archived)
        }
    }

    /** Deletes the note, then [askUndo] shows the Undo message, as for archiving. */
    fun delete(askUndo: suspend () -> Boolean) {
        pending?.cancel()
        writes.launch {
            val gone = saving.withLock { id } ?: return@launch
            change.delete(listOf(gone))
            if (askUndo()) change.restore(listOf(gone))
        }
    }

    /**
     * Saves on leaving, and keeps the words the note had when it was opened
     * as an earlier version when they have changed since.
     */
    fun leave() = saveNow { saved ->
        if (saved != null && openedAt > 0 && (openedTitle != title || openedText != text)) {
            versions.keep(saved, openedTitle, openedText, openedAt)
        }
    }

    /** A heading for a reminder or a place notice: the title, or the first line that says something. */
    private fun heading(): String = title.ifBlank { text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }.trim()

    fun remindAt(day: LocalDate, time: LocalTime) {
        val at = LocalDateTime.of(day, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        writes.launch { save(keepEmpty = true)?.let { noteReminders.remindAt(it, heading(), at) } }
    }

    fun cancelReminder(reminder: Reminder) {
        writes.launch { noteReminders.cancel(reminder) }
    }

    /** Ties the note to a place, or unties it with null. */
    fun tiePlace(tie: NotePlace?) {
        writes.launch { save(keepEmpty = true)?.let { stored -> noteReminders.tiePlace(stored, tie?.copy(noteId = stored)) } }
    }

    fun toggleLock() {
        val locked = !_state.value.locked
        _state.update { it.copy(locked = locked) }
        writes.launch { save(keepEmpty = true)?.let { change.lock(listOf(it), locked) } }
    }

    /** Puts an earlier version's words back; the words now are kept as a version first, so nothing is lost. */
    fun bringBack(version: NoteVersion) {
        saveNow { saved ->
            if (saved == null) return@saveNow
            versions.bringBack(version)
            val note = getNote(saved) ?: return@saveNow
            title = note.title
            text = note.text
            openedTitle = note.title
            openedText = note.text
            openedAt = note.stamps.updatedAt
            _state.update { it.copy(loaded = note, editedAt = note.stamps.updatedAt, revision = it.revision + 1) }
        }
    }

    /** Keeps a picked picture with the note, storing the note first if it is new. */
    fun addPicked(uri: String) {
        writes.launch { save(keepEmpty = true)?.let { files.addPicked(it, uri) } }
    }

    /**
     * Makes the empty file a camera or the recorder will fill, and hands over
     * its name and address. The name is kept in the saved state, so a phone
     * that stops the app while the camera is open still finds it after.
     */
    fun reserve(kind: NoteFileKind, then: (fileName: String, uri: String) -> Unit) {
        writes.launch {
            val (fileName, uri) = files.reserve(kind)
            savedState[PENDING_FILE] = fileName
            then(fileName, uri)
        }
    }

    /** The camera or recorder is done: the file is kept with the note, or thrown away when nothing was made. */
    fun finish(kind: NoteFileKind, kept: Boolean, lengthMillis: Long? = null) {
        val fileName = savedState.get<String>(PENDING_FILE) ?: return
        savedState[PENDING_FILE] = null
        writes.launch {
            val note = if (kept) save(keepEmpty = true) else id
            if (note != null) files.finish(note, kind, fileName, kept, lengthMillis) else files.finish(NoteId(""), kind, fileName, kept = false)
        }
    }

    /** Keeps a drawing: a new one with the note, or one drawn on again in place of the old. */
    fun keepDrawing(picture: Bitmap, redrawing: NoteAttachment?) {
        writes.launch {
            val (fileName, _) = files.reserve(NoteFileKind.DRAWING)
            withContext(Dispatchers.IO) {
                File(files.pathOf(fileName)).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, FULL_QUALITY, it) }
            }
            picture.recycle()
            if (redrawing != null) {
                files.redrawn(redrawing, fileName)
            } else {
                save(keepEmpty = true)?.let { files.finish(it, NoteFileKind.DRAWING, fileName, kept = true) }
            }
        }
    }

    /** Takes a file off the note, then [askUndo] shows the Undo message. */
    fun removeAttachment(attachment: NoteAttachment, askUndo: suspend () -> Boolean) {
        writes.launch {
            files.remove(attachment)
            if (askUndo()) files.restore(attachment)
        }
    }

    /** Makes a copy of the note, saving it first so the copy has every word, and hands over the copy's id. */
    fun duplicate(onMade: (NoteId) -> Unit) = saveNow { saved ->
        val copy = saved?.let { change.duplicate(it) } ?: return@saveNow
        onMade(copy)
    }

    companion object {
        const val NOTE_ID_ARG = "noteId"
        private const val SAVE_AFTER_MS = 800L
        private const val PENDING_FILE = "pendingFile"
        private const val FULL_QUALITY = 100
    }
}

/** The two things a note is made of. Whichever was touched last is the one the keys and the microphone work on. */
private enum class NotePart { TITLE, TEXT }

private fun TextFieldValue.withSpoken(spoken: String): TextFieldValue {
    val after = TextCursor(text, selection.start, selection.end).replaceSelection(spoken)
    return TextFieldValue(after.text, TextRange(after.end))
}

/** How faint the marks of formatting are drawn, so the words read first. */
private const val FAINT_MARK = 0.45f

/** Room kept around the cursor's line when it is brought into view: a line above and below, so it never sits at the very edge. */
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
    look: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = singleLine,
        visualTransformation = look,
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

/** What the ⋮ menu of a note offers; kept together so the screen hands them down as one. */
private class NoteMenu(
    val archived: Boolean,
    val onArchive: () -> Unit,
    val onCopy: () -> Unit,
    val onShare: (title: String, text: String) -> Unit,
    val onMakeTask: () -> Unit,
    val onDelete: () -> Unit,
)

/** A web address, email address or phone number found in a note, and what opening it means. */
private class FoundLink(val range: IntRange, val target: Uri)

/** Fewer digits than this is a number in the text (a year, an amount), not a phone number. */
private const val PHONE_DIGITS = 7

/**
 * The links in [text]: email addresses first, then web addresses and phone
 * numbers that do not overlap one already found, as Android's own linking does.
 */
private fun findLinks(text: String): List<FoundLink> {
    val found = mutableListOf<FoundLink>()
    fun take(pattern: java.util.regex.Pattern, target: (String) -> Uri?) {
        val matcher = pattern.matcher(text)
        while (matcher.find()) {
            val range = matcher.start() until matcher.end()
            if (found.any { it.range.first <= range.last && range.first <= it.range.last }) continue
            target(matcher.group())?.let { found += FoundLink(range, it) }
        }
    }
    take(Patterns.EMAIL_ADDRESS) { Uri.parse("mailto:$it") }
    take(Patterns.WEB_URL) { if (it.contains("://")) Uri.parse(it) else Uri.parse("https://$it") }
    take(Patterns.PHONE) { number -> if (number.count(Char::isDigit) >= PHONE_DIGITS) Uri.parse("tel:" + number.filter { it.isDigit() || it == '+' }) else null }
    return found.sortedBy { it.range.first }
}

/** What a stretch of the text is drawn as: bold, italic, a heading, or a mark that is shown faint. */
private enum class MarkKind { BOLD, ITALIC, HEADING, MARK }

private class Marked(val range: IntRange, val kind: MarkKind)

private val BoldPattern = Regex("\\*\\*(.+?)\\*\\*")
private val ItalicPattern = Regex("(?<![\\w*])_(.+?)_(?![\\w])")
private val HEADING_SIZE = 1.3.em

/** The styled stretches of [text]: the words between the marks get the style, the marks themselves are drawn faint. */
private fun findMarks(text: String): List<Marked> {
    val found = mutableListOf<Marked>()
    fun wrapped(pattern: Regex, kind: MarkKind, mark: Int) = pattern.findAll(text).forEach { m ->
        found += Marked(m.range.first until m.range.first + mark, MarkKind.MARK)
        found += Marked(m.range.first + mark..m.range.last - mark, kind)
        found += Marked(m.range.last - mark + 1..m.range.last, MarkKind.MARK)
    }
    wrapped(BoldPattern, MarkKind.BOLD, NoteText.BOLD.length)
    wrapped(ItalicPattern, MarkKind.ITALIC, NoteText.ITALIC.length)
    var lineStart = 0
    text.split('\n').forEach { line ->
        if (line.startsWith(NoteText.HEADING) && line.length > NoteText.HEADING.length) {
            found += Marked(lineStart until lineStart + NoteText.HEADING.length, MarkKind.MARK)
            found += Marked(lineStart + NoteText.HEADING.length until lineStart + line.length, MarkKind.HEADING)
        }
        lineStart += line.length + 1
    }
    return found.filter { !it.range.isEmpty() }
}

/**
 * How the note's text is drawn while it is written: links underlined in the
 * main colour, and the words being looked for marked, the current one more
 * strongly. The words themselves are not changed, so the cursor keeps its place.
 */
private class NoteLook(
    private val links: List<FoundLink>,
    private val matches: List<IntRange>,
    private val current: Int,
    private val link: SpanStyle,
    private val match: SpanStyle,
    private val currentMatch: SpanStyle,
    private val faint: SpanStyle,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = AnnotatedString.Builder(text)
        findMarks(text.text).forEach { marked ->
            val style = when (marked.kind) {
                MarkKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                MarkKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                MarkKind.HEADING -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = HEADING_SIZE)
                MarkKind.MARK -> faint
            }
            styled.addStyle(style, marked.range.first, marked.range.last + 1)
        }
        links.filter { it.range.last < text.length }.forEach { styled.addStyle(link, it.range.first, it.range.last + 1) }
        matches.forEachIndexed { index, range ->
            if (range.last < text.length) styled.addStyle(if (index == current) currentMatch else match, range.first, range.last + 1)
        }
        return TransformedText(styled.toAnnotatedString(), OffsetMapping.Identity)
    }
}

/**
 * The screen of one note. There is no save button to forget: it saves while
 * it is typed and on leaving.
 *
 * @param snackbar the app's one message host, for the Undo after archiving or deleting
 * @param onOpenCopy opens the copy just made, in place of this note
 */
@Composable
fun NoteEditorScreen(
    snackbar: SnackbarHostState,
    onClose: () -> Unit,
    onOpenCopy: (NoteId) -> Unit,
    viewModel: NoteEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.ready) return
    val context = LocalContext.current
    val madeTask = stringResource(R.string.notes_task_made)
    val deleted = stringResource(R.string.notes_deleted)
    val archivedMessage = stringResource(R.string.notes_archived_one)
    val unarchivedMessage = stringResource(R.string.notes_unarchived_one)
    val undo = stringResource(R.string.notes_undo)
    var choosingColour by rememberSaveable { mutableStateOf(false) }
    var choosingLabels by rememberSaveable { mutableStateOf(false) }
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val reminderTimes by viewModel.reminderTimes.collectAsStateWithLifecycle()
    val notePlace by viewModel.notePlace.collectAsStateWithLifecycle()
    val versionList by viewModel.versionList.collectAsStateWithLifecycle()
    val places by viewModel.places.collectAsStateWithLifecycle()
    var reminding by rememberSaveable { mutableStateOf(false) }
    var showingVersions by rememberSaveable { mutableStateOf(false) }
    var versionId by rememberSaveable { mutableStateOf<String?>(null) }
    val unlocker = LocalUnlock.current
    val noLockMessage = stringResource(R.string.notes_lock_needs_screen_lock)
    val scope = rememberCoroutineScope()

    /** A locked note shows its words only after the phone's lock; a phone with no lock any more opens it, so a note is never lost behind it. */
    var unlocked by rememberSaveable { mutableStateOf(!state.locked || unlocker?.available != true) }
    val askUnlock = { unlocker?.ask?.invoke { granted -> if (granted) unlocked = true } }
    LaunchedEffect(Unit) { if (!unlocked) askUnlock() }
    if (!unlocked) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ThumbBar(onBack = onClose)
            LockedNote(onUnlock = { askUnlock() })
        }
        return
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    var recordingInto by rememberSaveable { mutableStateOf<String?>(null) }
    var drawing by rememberSaveable { mutableStateOf(false) }
    var redrawingId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    val removedMessage = stringResource(R.string.notes_file_removed)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { viewModel.addPicked(it.toString()) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> viewModel.finish(NoteFileKind.PHOTO, taken) }
    val removeFile: (NoteAttachment) -> Unit = { attachment ->
        viewingId = null
        viewModel.removeAttachment(attachment) {
            snackbar.showSnackbar(removedMessage, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
        }
    }

    key(state.revision) {
    NoteEditor(
        note = state.loaded,
        state = state,
        extras = NoteExtras(
            reminders = { NoteReminderLines(reminderTimes, notePlace, places, viewModel::cancelReminder) { viewModel.tiePlace(null) } },
            onRemind = { reminding = true },
            onLock = {
                if (unlocker?.available == true) viewModel.toggleLock() else scope.launch { snackbar.showSnackbar(noLockMessage) }
            },
            onVersions = { showingVersions = true },
        ),
        files = NoteFiles(
            attachments = attachments,
            pathOf = viewModel::pathOf,
            onAdd = { adding = true },
            onOpen = { viewingId = it.id },
            onRemove = removeFile,
        ),
        onEdit = viewModel::edit,
        onPin = viewModel::togglePin,
        onColour = { choosingColour = true },
        onLabels = { choosingLabels = true },
        menu = NoteMenu(
            archived = state.archived,
            onArchive = {
                viewModel.archive { archived ->
                    snackbar.showSnackbar(if (archived) archivedMessage else unarchivedMessage, undo, duration = SnackbarDuration.Short) ==
                        SnackbarResult.ActionPerformed
                }
                onClose()
            },
            onCopy = { viewModel.duplicate(onOpenCopy) },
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
        ),
        onClose = {
            viewModel.leave()
            onClose()
        },
    )
    }
    if (reminding) {
        NoteReminderSheet(
            places = places,
            current = notePlace,
            onTime = viewModel::remindAt,
            onPlace = viewModel::tiePlace,
            onDismiss = { reminding = false },
        )
    }
    if (showingVersions) {
        NoteVersionsSheet(versions = versionList, onOpen = {
            showingVersions = false
            versionId = it.id
        }, onDismiss = { showingVersions = false })
    }
    versionList.firstOrNull { it.id == versionId }?.let { version ->
        NoteVersionView(version = version, onBringBack = { viewModel.bringBack(version) }, onDismiss = { versionId = null })
    }
    if (adding) {
        AddToNoteSheet(
            onTakePhoto = {
                viewModel.reserve(NoteFileKind.PHOTO) { _, uri ->
                    try {
                        camera.launch(Uri.parse(uri))
                    } catch (noCameraApp: ActivityNotFoundException) {
                        /** No app can take a photo on this phone; the reserved file is given back. */
                        viewModel.finish(NoteFileKind.PHOTO, kept = false)
                    }
                }
            },
            onChoosePhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onDraw = {
                redrawingId = null
                drawing = true
            },
            onRecord = { viewModel.reserve(NoteFileKind.RECORDING) { fileName, _ -> recordingInto = viewModel.pathOf(fileName) } },
            onDismiss = { adding = false },
        )
    }
    recordingInto?.let { path ->
        RecorderSheet(path = path) { kept, length ->
            recordingInto = null
            viewModel.finish(NoteFileKind.RECORDING, kept, length)
        }
    }
    attachments.firstOrNull { it.id == viewingId }?.let { picture ->
        PictureView(
            picture = picture,
            path = viewModel.pathOf(picture.fileName),
            onRedraw = {
                viewingId = null
                redrawingId = picture.id
                drawing = true
            },
            onRemove = { removeFile(picture) },
            onDismiss = { viewingId = null },
        )
    }
    if (drawing) {
        val redrawing = attachments.firstOrNull { it.id == redrawingId }
        DrawingPad(under = redrawing?.let { viewModel.pathOf(it.fileName) }) { picture ->
            drawing = false
            redrawingId = null
            picture?.let { viewModel.keepDrawing(it, redrawing) }
        }
    }
    if (choosingColour) NoteColourSheet(selected = state.colorIndex, onPick = viewModel::colour, onDismiss = { choosingColour = false })
    if (choosingLabels) NoteLabelsSheet(selected = state.labels, onToggle = viewModel::label, onDismiss = { choosingLabels = false })
}

/** The note's reminders, lock and versions, handed to the screen as one. */
private class NoteExtras(
    val reminders: @Composable () -> Unit,
    val onRemind: () -> Unit,
    val onLock: () -> Unit,
    val onVersions: () -> Unit,
)

/** The note's photos, drawings and recordings, and what can be done with them, handed to the screen as one. */
private class NoteFiles(
    val attachments: List<NoteAttachment>,
    val pathOf: (String) -> String,
    val onAdd: () -> Unit,
    val onOpen: (NoteAttachment) -> Unit,
    val onRemove: (NoteAttachment) -> Unit,
)

/** The two parts of a note, held together as one step of the undo history. */
private typealias NoteWords = Pair<TextFieldValue, TextFieldValue>

/**
 * One note being written, on the note's own colour.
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
    state: NoteEditorState,
    extras: NoteExtras,
    files: NoteFiles,
    onEdit: (title: String, text: String) -> Unit,
    onPin: () -> Unit,
    onColour: () -> Unit,
    onLabels: () -> Unit,
    menu: NoteMenu,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var title by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldValue(note?.title.orEmpty())) }
    var body by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldValue(note?.text.orEmpty())) }
    var part by rememberSaveable { mutableStateOf(NotePart.TEXT) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val labelNames = noteLabelNames(state.labels)

    /** Asked for when the folded title is tapped: the field does not exist until it has been unfolded, so the focus waits for it. */
    var titleWanted by remember { mutableStateOf(false) }

    /**
     * Undo and redo for the title and text together. [historyTurn] changes
     * with every step, so the Undo and Redo keys are drawn again with it.
     */
    val history = remember { EditHistory<NoteWords>() }
    var historyTurn by remember { mutableIntStateOf(0) }
    fun step(before: NoteWords, changedBy: Int, endsLine: Boolean) {
        history.record(before, System.currentTimeMillis(), breaks = endsLine || abs(changedBy) > 1)
        historyTurn++
    }

    /** Moving the cursor is not an edit; only a change of the words starts a save and a step of the history. */
    val setTitle: (TextFieldValue) -> Unit = {
        if (it.text != title.text) {
            step(title to body, it.text.length - title.text.length, endsLine = false)
            onEdit(it.text, body.text)
        }
        title = it
    }
    val setBody: (TextFieldValue) -> Unit = { typed ->
        /** Enter on a list line goes on with the list, or ends it on an empty item, as in every editor. */
        val continued = if (typed.selection.collapsed && typed.text.length == body.text.length + 1) {
            NoteText.continueList(body.text, typed.text, typed.selection.start)?.let { TextFieldValue(it.text, TextRange(it.end)) }
        } else {
            null
        }
        val it = continued ?: typed
        if (it.text != body.text) {
            step(title to body, it.text.length - body.text.length, endsLine = it.text.count { c -> c == '\n' } != body.text.count { c -> c == '\n' })
            onEdit(title.text, it.text)
        }
        body = it
    }
    val goTo: (NoteWords?) -> Unit = { words ->
        words?.let { (oldTitle, oldBody) ->
            title = oldTitle
            body = oldBody
            onEdit(oldTitle.text, oldBody.text)
            historyTurn++
        }
    }
    val undoKeys = historyTurn.let {
        UndoKeys(
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            onUndo = { goTo(history.undo(title to body)) },
            onRedo = { goTo(history.redo(title to body)) },
        )
    }

    /** Find in the note: the words looked for, where they are, and which one is shown. Null while find is closed. */
    var finding by rememberSaveable { mutableStateOf<String?>(null) }
    var findAt by rememberSaveable { mutableIntStateOf(0) }
    val matches = remember(body.text, finding) { findAll(body.text, finding.orEmpty()) }
    val findFocus = remember { FocusRequester() }
    val showMatch: (Int) -> Unit = { index ->
        if (matches.isNotEmpty()) {
            findAt = index.mod(matches.size)
            val range = matches[findAt]
            part = NotePart.TEXT
            body = body.copy(selection = TextRange(range.first, range.last + 1))
        }
    }

    val links = remember(body.text) { findLinks(body.text) }
    val linkHere = links.firstOrNull { body.selection.collapsed && body.selection.start in it.range.first..it.range.last + 1 }
    val count = remember(body.text) { TextCount.of(body.text) }

    /**
     * A checklist note shows one row per item. The item being written keeps
     * its own cursor in [itemValue]; the others are drawn from the text.
     * Every change is written back to the note's text, which stays the one record.
     */
    val checklist = NoteText.isChecklist(body.text)
    val items = if (checklist) NoteText.items(body.text) else emptyList()
    var item by remember { mutableStateOf<Int?>(null) }
    var itemValue by remember { mutableStateOf(TextFieldValue()) }
    var itemWanted by remember { mutableStateOf<Int?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val setItems: (List<NoteText.CheckItem>, Int?) -> Unit = { list, focus ->
        setBody(fieldValue(NoteText.write(list)))
        if (focus == null) item = null else itemWanted = focus
    }

    /** Enter in an item splits it, the words after the cursor going to a new item below. */
    val changeItem: (Int, TextFieldValue) -> Unit = { index, value ->
        val current = items.getOrNull(index)
        if (current != null) {
            if ('\n' in value.text) {
                val before = value.text.substringBefore('\n')
                val after = value.text.substringAfter('\n').replace('\n', ' ')
                val list = items.toMutableList()
                list[index] = current.copy(text = before)
                list.add(index + 1, NoteText.CheckItem(after, current.done))
                itemValue = TextFieldValue(after, TextRange(0))
                setItems(list, index + 1)
            } else {
                itemValue = value
                if (value.text != current.text) {
                    setBody(fieldValue(NoteText.write(items.mapIndexed { i, it -> if (i == index) it.copy(text = value.text) else it })))
                }
            }
        }
    }

    /** Whether the pad of editing keys is out. Back closes find, then puts the pad away, before it leaves the note; the keyboard closes before any of these, by Android itself. */
    var keysShown by rememberSaveable { mutableStateOf(true) }
    BackHandler {
        when {
            finding != null -> finding = null
            keysShown -> keysShown = false
            else -> onClose()
        }
    }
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

    val look = NoteLook(
        links = links,
        matches = matches,
        current = findAt,
        link = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline),
        match = SpanStyle(background = MaterialTheme.colorScheme.tertiaryContainer),
        currentMatch = SpanStyle(background = MaterialTheme.colorScheme.tertiary, color = MaterialTheme.colorScheme.onTertiary),
        faint = SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = FAINT_MARK)),
    )

    /** A swipe right anywhere on the note goes back to the list, unless the text took it (a selection handle). */
    SwipeBack(enabled = true, onBack = onClose, fromAnywhere = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(noteTint(state.colorIndex, MaterialTheme.colorScheme.background))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            ThumbBar(
                onBack = onClose,
                actions = {
                    if (!keysShown) {
                        IconButton(onClick = { keysShown = true }) {
                            Icon(Icons.Filled.Keyboard, contentDescription = stringResource(R.string.notes_show_keys))
                        }
                    }
                    LocalVoiceInput.current(speak)
                    IconButton(onClick = onPin) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = stringResource(if (state.pinned) R.string.notes_unpin else R.string.notes_pin),
                            tint = if (state.pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = onColour) {
                        Icon(Icons.Filled.Palette, contentDescription = stringResource(R.string.notes_colour))
                    }
                    IconButton(onClick = onLabels) {
                        Icon(Icons.AutoMirrored.Filled.Label, contentDescription = stringResource(R.string.notes_labels))
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.notes_more))
                    }
                },
            )
            finding?.let { query ->
                FindBar(
                    query = query,
                    found = matches.size,
                    at = findAt,
                    focus = findFocus,
                    onQuery = {
                        finding = it
                        findAt = 0
                    },
                    onPrevious = { showMatch(findAt - 1) },
                    onNext = { showMatch(findAt + 1) },
                    onClose = { finding = null },
                )
                LaunchedEffect(Unit) { findFocus.requestFocus() }
            }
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
                                        item = null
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
                                .clip(PressShape)
                                .clickable { titleWanted = true }
                                .padding(horizontal = ScreenPadding, vertical = RowGap),
                        )
                    }
                }
                if (files.attachments.isNotEmpty()) {
                    NoteAttachmentStrip(attachments = files.attachments, pathOf = files.pathOf, onOpenPicture = files.onOpen, onRemove = files.onRemove)
                }
                if (checklist) {
                    ChecklistRows(
                        items = items,
                        focused = item,
                        focusedValue = itemValue,
                        focusWanted = itemWanted,
                        onFocusDone = { itemWanted = null },
                        onFocus = { index ->
                            part = NotePart.TEXT
                            item = index
                            itemValue = fieldValue(items[index].text)
                        },
                        onChange = changeItem,
                        onToggle = { index -> setItems(items.mapIndexed { i, it -> if (i == index) it.copy(done = !it.done) else it }, null) },
                        onRemove = { index ->
                            val left = items.filterIndexed { i, _ -> i != index }.ifEmpty { listOf(NoteText.CheckItem("", false)) }
                            setItems(left, (index - 1).coerceAtLeast(0))
                        },
                        onAdd = {
                            val open = items.count { !it.done }
                            setItems(items + NoteText.CheckItem("", false), open)
                        },
                    )
                } else {
                    PlainField(
                        value = body,
                        onValueChange = setBody,
                        hint = stringResource(R.string.notes_field_text),
                        style = MaterialTheme.typography.bodyLarge,
                        look = look,
                        onTextLayout = { bodyLayout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = TextBoxLeast)
                            .padding(horizontal = ScreenPadding, vertical = RowGap / 2)
                            .bringIntoViewRequester(cursorView)
                            .onFocusChanged { if (it.isFocused) part = NotePart.TEXT },
                    )
                }
            }
            if (labelNames.isNotEmpty()) {
                Text(
                    text = labelNames.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(horizontal = RowGap)
                        .clip(PressShape)
                        .clickable(onClick = onLabels)
                        .padding(horizontal = ScreenPadding - RowGap, vertical = RowGap / 2),
                )
            }
            extras.reminders()
            val counted = pluralStringResource(R.plurals.notes_words, count.words, count.words) + " · " +
                pluralStringResource(R.plurals.notes_characters, count.characters, count.characters)
            Text(
                text = state.editedAt?.let { editedAt ->
                    stringResource(
                        R.string.notes_edited,
                        DateUtils.formatDateTime(context, editedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH),
                    ) + " · " + counted
                } ?: counted,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = TextGap),
            )
            linkHere?.let { link ->
                LinkLine(text = body.text.substring(link.range.first, link.range.last + 1), onOpen = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, link.target)) }
                })
            }
            if (keysShown) {
                val onItem = checklist && part == NotePart.TEXT && item != null
                val padValue = when {
                    part == NotePart.TITLE -> title
                    onItem -> itemValue
                    else -> body
                }
                val padChange: (TextFieldValue) -> Unit = { value ->
                    val index = item
                    when {
                        part == NotePart.TITLE -> setTitle(value)
                        onItem && index != null -> changeItem(index, value)
                        else -> setBody(value)
                    }
                }
                val format: (TextCursor.() -> TextCursor) -> Unit = { change ->
                    val after = TextCursor(padValue.text, padValue.selection.start, padValue.selection.end).change()
                    padChange(TextFieldValue(after.text, TextRange(after.start, after.end)))
                }
                EditKeys(
                    value = padValue,
                    onChange = padChange,
                    modifier = Modifier.fillMaxWidth(),
                    onHide = { keysShown = false },
                    undo = undoKeys,
                    topRow = if (part == NotePart.TITLE) {
                        null
                    } else {
                        {
                            PadKey(Icons.Filled.FormatBold, stringResource(R.string.notes_bold)) { format { NoteText.toggleWrap(this, NoteText.BOLD) } }
                            PadKey(Icons.Filled.FormatItalic, stringResource(R.string.notes_italic)) { format { NoteText.toggleWrap(this, NoteText.ITALIC) } }
                            if (!checklist) {
                                PadKey(Icons.Filled.Title, stringResource(R.string.notes_heading)) {
                                    format { NoteText.toggleLines(this, NoteText.LinePrefix.HEADING_LINE) }
                                }
                                PadKey(Icons.AutoMirrored.Filled.FormatListBulleted, stringResource(R.string.notes_bullets)) {
                                    format { NoteText.toggleLines(this, NoteText.LinePrefix.BULLET_LINE) }
                                }
                                PadKey(Icons.Filled.FormatListNumbered, stringResource(R.string.notes_numbers)) {
                                    format { NoteText.toggleLines(this, NoteText.LinePrefix.NUMBERED_LINE) }
                                }
                            }
                            PadKey(Icons.Filled.AttachFile, stringResource(R.string.notes_add_to)) { files.onAdd() }
                            PadKey(
                                Icons.Filled.CheckBox,
                                stringResource(if (checklist) R.string.notes_checklist_off else R.string.notes_checklist_on),
                                on = checklist,
                            ) {
                                item = null
                                val next = if (checklist) NoteText.fromChecklist(body.text) else NoteText.toChecklist(body.text)
                                setBody(fieldValue(next))
                                if (!checklist) itemWanted = 0
                            }
                        }
                    },
                )
            }
        }
    }

    if (sharing) {
        val close = { sharing = false }
        val pictureColour = notePictureColour(state.colorIndex)
        AnujPopup(onDismiss = close, title = stringResource(R.string.notes_share)) {
            ActionLine(text = stringResource(R.string.notes_share_text), icon = Icons.Filled.Share, onClick = {
                close()
                menu.onShare(title.text, body.text)
            })
            ActionLine(text = stringResource(R.string.notes_share_picture), icon = Icons.Filled.Image, onClick = {
                close()
                NoteExport.sharePicture(context, title.text, body.text, pictureColour)
            })
            ActionLine(text = stringResource(R.string.notes_share_pdf), icon = Icons.Filled.PictureAsPdf, onClick = {
                close()
                NoteExport.sharePdf(context, title.text, body.text)
            })
        }
    }

    if (menuOpen) {
        val close = { menuOpen = false }
        AnujPopup(onDismiss = close) {
            ActionLine(text = stringResource(R.string.notes_add_to), icon = Icons.Filled.AttachFile, onClick = {
                close()
                files.onAdd()
            })
            ActionLine(text = stringResource(R.string.notes_remind), icon = Icons.Filled.Alarm, onClick = {
                close()
                extras.onRemind()
            })
            ActionLine(
                text = stringResource(if (state.locked) R.string.notes_unlock_note else R.string.notes_lock_note),
                icon = if (state.locked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                onClick = {
                    close()
                    extras.onLock()
                },
            )
            ActionLine(text = stringResource(R.string.notes_versions), icon = Icons.Filled.History, onClick = {
                close()
                extras.onVersions()
            })
            ActionLine(text = stringResource(R.string.notes_find), icon = Icons.Filled.Search, onClick = {
                close()
                finding = ""
                findAt = 0
            })
            ActionLine(text = stringResource(R.string.notes_copy), icon = Icons.Filled.ContentCopy, onClick = {
                close()
                menu.onCopy()
            })
            ActionLine(
                text = stringResource(if (menu.archived) R.string.notes_unarchive else R.string.notes_archive),
                icon = if (menu.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                onClick = {
                    close()
                    menu.onArchive()
                },
            )
            ActionLine(text = stringResource(R.string.notes_share), icon = Icons.Filled.Share, onClick = {
                close()
                sharing = true
            })
            ActionLine(text = stringResource(R.string.notes_to_task), icon = Icons.Filled.Check, onClick = {
                close()
                menu.onMakeTask()
            })
            ActionLine(text = stringResource(R.string.notes_delete), icon = Icons.Filled.Delete, onClick = {
                close()
                menu.onDelete()
            })
        }
    }
}

/**
 * The bar of find in a note: the words looked for, how many are found and
 * which one is shown, the way to the one before and the one after, and close.
 */
@Composable
private fun FindBar(
    query: String,
    found: Int,
    at: Int,
    focus: FocusRequester,
    onQuery: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .padding(start = RowGap),
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onNext() }),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = RowGap)
                .focusRequester(focus),
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) Text(stringResource(R.string.notes_find_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                }
            },
        )
        if (query.isNotBlank()) {
            Text(
                if (found == 0) stringResource(R.string.notes_find_none) else stringResource(R.string.notes_find_at, at + 1, found),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onPrevious, enabled = found > 0) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.notes_find_previous))
        }
        IconButton(onClick = onNext, enabled = found > 0) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.notes_find_next))
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notes_find_close))
        }
    }
}

/** Shown while the cursor sits in a link: what the link is, and the way to open it. */
@Composable
private fun LinkLine(text: String, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .fieldCard()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = ChoiceLineHeight)
            .padding(horizontal = RowGap),
    ) {
        Icon(Icons.Filled.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = stringResource(R.string.notes_open_link), tint = MaterialTheme.colorScheme.primary)
    }
}
