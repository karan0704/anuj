package com.karan.anuj.feature.task.notes

import androidx.compose.foundation.selection.selectable
import com.karan.anuj.core.ui.components.PopupLine
import com.karan.anuj.core.ui.components.LocalAddLift
import androidx.compose.runtime.DisposableEffect
import com.karan.anuj.core.ui.components.PressShape
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.note.ChangeNotesUseCase
import com.karan.anuj.core.domain.note.KeptNote
import com.karan.anuj.core.domain.note.NoteFilter
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.note.NoteOrder
import com.karan.anuj.core.domain.note.NoteText
import com.karan.anuj.core.domain.note.NotePreferences
import com.karan.anuj.core.domain.note.NotePreferencesUseCase
import com.karan.anuj.core.domain.note.ObserveNotesUseCase
import com.karan.anuj.core.domain.note.arranged
import com.karan.anuj.core.domain.task.Tag
import com.karan.anuj.core.domain.task.TagActions
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.ui.components.AnujPopup
import com.karan.anuj.core.ui.components.BarSearch
import com.karan.anuj.core.ui.components.CardShape
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.OneHandList
import com.karan.anuj.core.ui.components.RowAction
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.TagPalette
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** How a note card looks in the grid and in the list: the lines of text shown before it is cut. */
private const val GRID_LINES = 8
private const val LIST_LINES = 3

/** The gap between the two columns of the grid, and between a card and the screen's edge. */
private val GridGap: Dp = 8.dp
private val GridEdge: Dp = 12.dp
private val CardInside: Dp = 12.dp
private val CardShadow: Dp = 3.dp
private val CardOutline: Dp = 1.dp
private val ChosenOutline: Dp = 2.dp
private val SelectionBarShape = RoundedCornerShape(50)
private val SelectionBarLift: Dp = 6.dp
private val ColourDot: Dp = 16.dp
private const val HALF_BRIGHT = 0.5f

/**
 * @property notes the notes to show, already searched, filtered and ordered
 * @property allNotes every note that is not deleted, for "select all" and the counts
 * @property labels every label there is, for the filter and for naming a note's labels
 * @property query what is typed in the title bar's search; null while the search is closed
 * @property selected the notes chosen by holding one; empty when no selection is under way
 */
data class NotesUiState(
    val notes: List<KeptNote> = emptyList(),
    val labels: List<Tag> = emptyList(),
    val query: String? = null,
    val preferences: NotePreferences = NotePreferences(),
    val filter: NoteFilter = NoteFilter(),
    val selected: Set<NoteId> = emptySet(),
)

/** What the screen keeps of its own: the search, the filter and the selection. Order and grid live in the preferences. */
private data class NotesView(val query: String? = null, val filter: NoteFilter = NoteFilter(), val selected: Set<NoteId> = emptySet())

@HiltViewModel
class NotesViewModel @Inject constructor(
    observeNotes: ObserveNotesUseCase,
    tags: TagActions,
    private val preferences: NotePreferencesUseCase,
    private val change: ChangeNotesUseCase,
    private val writes: WriteScope,
) : ViewModel() {

    private val view = MutableStateFlow(NotesView())

    val state: StateFlow<NotesUiState> =
        combine(observeNotes(), tags.observe(), preferences.observe(), view) { notes, labels, prefs, chosen ->
            /** A selected note that has gone (deleted elsewhere) drops out of the selection. */
            val present = notes.map { it.id }.toSet()
            NotesUiState(
                notes = notes.arranged(chosen.query.orEmpty(), prefs.order, chosen.filter),
                labels = labels,
                query = chosen.query,
                preferences = prefs,
                filter = chosen.filter.copy(labels = chosen.filter.labels.filter { id -> labels.any { it.id == id } }.toSet()),
                selected = chosen.selected.filter { it in present }.toSet(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun search(query: String?) = view.update { it.copy(query = query) }

    fun order(by: NoteOrder) {
        writes.launch { preferences.setOrder(by) }
    }

    fun toggleGrid() {
        val grid = !state.value.preferences.grid
        writes.launch { preferences.setGrid(grid) }
    }

    fun filter(filter: NoteFilter) = view.update { it.copy(filter = filter, selected = emptySet()) }

    fun toggleSelected(id: NoteId) = view.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) }

    fun selectAllShown() = view.update { it.copy(selected = state.value.notes.map { note -> note.id }.toSet()) }

    fun clearSelection() = view.update { it.copy(selected = emptySet()) }

    private fun chosen(): Set<NoteId> = state.value.selected

    /** Pins every chosen note, or unpins them all when every one is pinned already. */
    fun pinChosen() {
        val ids = chosen()
        val allPinned = state.value.notes.filter { it.id in ids }.all { it.pinned }
        writes.launch { change.pin(ids, pinned = !allPinned) }
        clearSelection()
    }

    fun colourChosen(colorIndex: Int?) {
        val ids = chosen()
        writes.launch { change.colour(ids, colorIndex) }
    }

    fun labelChosen(tag: TagId, on: Boolean) {
        val ids = chosen()
        writes.launch { change.label(ids, tag, on) }
    }

    /**
     * Archives the chosen notes (or brings them back, when the archive is
     * being shown), then [askUndo] shows the Undo message.
     */
    fun archiveChosen(askUndo: suspend (count: Int, archived: Boolean) -> Boolean) {
        val ids = chosen()
        val archived = !state.value.filter.archived
        clearSelection()
        writes.launch {
            change.archive(ids, archived)
            if (askUndo(ids.size, archived)) change.archive(ids, !archived)
        }
    }

    fun deleteChosen(askUndo: suspend (count: Int) -> Boolean) {
        val ids = chosen()
        clearSelection()
        writes.launch {
            change.delete(ids)
            if (askUndo(ids.size)) change.restore(ids)
        }
    }
}

/**
 * The Notes tab: notes as cards in a grid or rows in a list, searched from
 * the title bar, ordered and filtered by bar icons. Holding a note starts a
 * selection, acted on from a bar at the foot of the screen. A note opens on
 * a screen of its own through [onOpen]; null there means a new note.
 *
 * @param snackbar the app's one message host, for the Undo after archiving or deleting
 * @param actions the buttons of the tab's bar that belong to the whole app
 */
@Composable
fun NotesScreen(
    snackbar: SnackbarHostState,
    onOpen: (NoteId?) -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val undo = stringResource(R.string.notes_undo)
    var filtering by rememberSaveable { mutableStateOf(false) }
    var viewing by rememberSaveable { mutableStateOf(false) }
    var choosingColour by rememberSaveable { mutableStateOf(false) }
    var choosingLabels by rememberSaveable { mutableStateOf(false) }
    val selecting = state.selected.isNotEmpty()
    /** While notes are chosen their bar sits at the bottom, so the app's add button moves up above it. */
    val addLift = LocalAddLift.current
    DisposableEffect(selecting, addLift) {
        addLift?.value = if (selecting) AddAboveBar else 0.dp
        onDispose { addLift?.value = 0.dp }
    }
    val labelNames = state.labels.associate { it.id to it.name }

    /** Back ends a selection before it leaves the tab. */
    BackHandler(enabled = selecting, onBack = viewModel::clearSelection)

    val tap: (KeptNote) -> Unit = { note -> if (selecting) viewModel.toggleSelected(note.id) else onOpen(note.id) }
    val hold: (KeptNote) -> Unit = { note -> viewModel.toggleSelected(note.id) }

    Box(modifier = Modifier.fillMaxSize()) {
        OneHandList(
            title = if (selecting) {
                pluralStringResource(R.plurals.notes_selected, state.selected.size, state.selected.size)
            } else {
                stringResource(if (state.filter.archived) R.string.notes_archive_title else R.string.notes_title)
            },
            search = BarSearch(
                query = state.query,
                onChange = viewModel::search,
                hint = stringResource(R.string.notes_search),
                openLabel = stringResource(R.string.notes_search),
                closeLabel = stringResource(R.string.search_close),
            ),
            actions = {
                /** One View button holds both how the notes are laid out and their order, so the bar keeps fewer buttons. */
                IconButton(onClick = { viewing = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.notes_view))
                }
                IconButton(onClick = { filtering = true }) {
                    Icon(
                        Icons.Filled.FilterList,
                        contentDescription = stringResource(R.string.notes_filter),
                        tint = if (state.filter.isEmpty) LocalContentColor.current else MaterialTheme.colorScheme.primary,
                    )
                }
                actions?.invoke(this)
            },
        ) {
            if (!state.filter.isEmpty) {
                item(key = "filter") {
                    FilterLine(filter = state.filter, labelNames = labelNames, onClear = { viewModel.filter(NoteFilter()) })
                }
            }
            if (state.notes.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(
                            when {
                                !state.query.isNullOrBlank() -> R.string.notes_none_found
                                state.filter.archived -> R.string.notes_archive_empty
                                !state.filter.isEmpty -> R.string.notes_none_filtered
                                else -> R.string.notes_empty
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
                    )
                }
            }
            if (state.preferences.grid) {
                if (state.notes.isNotEmpty()) {
                    item(key = "grid") {
                        NoteGrid(state.notes, labelNames, state.selected, tap, hold)
                    }
                }
            } else {
                items(state.notes, key = { it.id.value }) { note ->
                    NoteCard(
                        note = note,
                        labelNames = note.labels.mapNotNull(labelNames::get),
                        lines = LIST_LINES,
                        chosen = note.id in state.selected,
                        onTap = { tap(note) },
                        onHold = { hold(note) },
                        modifier = Modifier.padding(horizontal = GridEdge, vertical = GridGap / 2),
                    )
                }
            }
        }
        if (selecting) {
            NoteSelectionBar(
                archive = state.filter.archived,
                onClose = viewModel::clearSelection,
                onSelectAll = viewModel::selectAllShown,
                onPin = viewModel::pinChosen,
                onColour = { choosingColour = true },
                onLabels = { choosingLabels = true },
                onArchive = {
                    viewModel.archiveChosen { count, archived ->
                        val message = context.resources.getQuantityString(
                            if (archived) R.plurals.notes_archived else R.plurals.notes_unarchived,
                            count,
                            count,
                        )
                        snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
                    }
                },
                onDelete = {
                    viewModel.deleteChosen { count ->
                        val message = context.resources.getQuantityString(R.plurals.notes_deleted_many, count, count)
                        snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(ScreenPadding),
            )
        }
    }

    if (viewing) {
        val close = { viewing = false }
        AnujPopup(onDismiss = close, title = stringResource(R.string.notes_view)) {
            ViewHeading(stringResource(R.string.notes_view_show_as))
            listOf(true, false).forEach { grid ->
                PopupLine(
                    stringResource(if (grid) R.string.notes_as_grid else R.string.notes_as_list),
                    chosen = state.preferences.grid == grid,
                    modifier = Modifier.clip(PressShape).selectable(selected = state.preferences.grid == grid, role = Role.RadioButton) {
                        if (state.preferences.grid != grid) viewModel.toggleGrid()
                        close()
                    },
                )
            }
            ViewHeading(stringResource(R.string.notes_order))
            NoteOrder.entries.forEach { order ->
                PopupLine(
                    stringResource(orderName(order)),
                    chosen = state.preferences.order == order,
                    modifier = Modifier.clip(PressShape).selectable(selected = state.preferences.order == order, role = Role.RadioButton) {
                        viewModel.order(order)
                        close()
                    },
                )
            }
        }
    }
    if (filtering) {
        NoteFilterPopup(filter = state.filter, labels = state.labels, onChange = viewModel::filter, onDismiss = { filtering = false })
    }
    if (choosingColour) {
        val colours = state.notes.filter { it.id in state.selected }.map { it.colorIndex }.toSet()
        NoteColourSheet(selected = colours.singleOrNull(), onPick = viewModel::colourChosen, onDismiss = { choosingColour = false })
    }
    if (choosingLabels) {
        val chosenNotes = state.notes.filter { it.id in state.selected }
        /** A label is ticked when every chosen note carries it. */
        val onAll = chosenNotes.map { it.labels }.reduceOrNull { shared, labels -> shared intersect labels }.orEmpty()
        NoteLabelsSheet(selected = onAll, onToggle = viewModel::labelChosen, onDismiss = { choosingLabels = false })
    }
}

internal fun orderName(order: NoteOrder): Int = when (order) {
    NoteOrder.EDITED -> R.string.notes_order_edited
    NoteOrder.CREATED -> R.string.notes_order_created
    NoteOrder.NAME -> R.string.notes_order_name
}

/**
 * Two columns of cards, each as long as its notes need, like the notes
 * apps. Each note goes to the column that is shorter so far, judged by its
 * lines, so the two stay about even. The grid is one row of the list, so
 * the screen still comes down to the thumb as one.
 */
@Composable
private fun NoteGrid(
    notes: List<KeptNote>,
    labelNames: Map<TagId, String>,
    selected: Set<NoteId>,
    onTap: (KeptNote) -> Unit,
    onHold: (KeptNote) -> Unit,
) {
    val columns = listOf(mutableListOf<KeptNote>(), mutableListOf())
    val heights = intArrayOf(0, 0)
    notes.forEach { note ->
        val shorter = if (heights[0] <= heights[1]) 0 else 1
        columns[shorter] += note
        heights[shorter] += cardWeight(note)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(GridGap),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GridEdge),
    ) {
        columns.forEach { column ->
            Column(verticalArrangement = Arrangement.spacedBy(GridGap), modifier = Modifier.weight(1f)) {
                column.forEach { note ->
                    NoteCard(
                        note = note,
                        labelNames = note.labels.mapNotNull(labelNames::get),
                        lines = GRID_LINES,
                        chosen = note.id in selected,
                        onTap = { onTap(note) },
                        onHold = { onHold(note) },
                    )
                }
            }
        }
    }
}

/** About how tall a card will be, in lines: its title, its text up to the grid's limit, and a line of labels. */
private fun cardWeight(note: KeptNote): Int {
    val textLines = note.text.lines().count { it.isNotBlank() }.coerceAtMost(GRID_LINES)
    return 1 + textLines + (if (note.labels.isEmpty()) 0 else 1)
}

/**
 * One note as a card: its colour behind it, a pin when pinned, the title,
 * the first lines of the text, and its labels. A chosen card has a strong
 * outline.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(
    note: KeptNote,
    labelNames: List<String>,
    lines: Int,
    chosen: Boolean,
    onTap: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val light = MaterialTheme.colorScheme.background.luminance() > HALF_BRIGHT
    val base = if (light) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerHigh
    /** The card shows the words as written, without the marks of formatting; with no title, the first line is the heading and is not shown twice. */
    val body = when {
        /** A locked note's words stay hidden in the list, as on its own screen. */
        note.locked -> stringResource(R.string.notes_locked_title)
        else -> NoteText.preview(note.text.trim()).let { text -> if (note.title.isBlank()) text.lines().drop(1).joinToString("\n").trim() else text }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(TextGap),
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (light) CardShadow else 0.dp, CardShape)
            .clip(CardShape)
            .background(noteTint(note.colorIndex, base))
            .border(
                if (chosen) ChosenOutline else CardOutline,
                if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                CardShape,
            )
            .combinedClickable(role = Role.Button, onClick = onTap, onLongClick = onHold)
            .padding(CardInside),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                note.heading.ifEmpty { stringResource(R.string.notes_untitled) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (note.pinned) {
                Icon(
                    Icons.Filled.PushPin,
                    contentDescription = stringResource(R.string.notes_pinned),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(ColourDot),
                )
            }
        }
        if (body.isNotEmpty()) {
            Text(body, style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
        if (labelNames.isNotEmpty()) {
            Text(
                labelNames.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** What the filter is limited to, in words, with a way to clear it. */
@Composable
private fun FilterLine(filter: NoteFilter, labelNames: Map<TagId, String>, onClear: () -> Unit) {
    val parts = buildList {
        if (filter.archived) add(stringResource(R.string.notes_archived_filter))
        addAll(filter.labels.mapNotNull(labelNames::get))
        addAll(filter.colours.sorted().map { stringResource(R.string.notes_colour_number, it + 1) })
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = RowGap, bottom = TextGap),
    ) {
        Text(
            stringResource(R.string.notes_showing, parts.joinToString(", ")),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        RowAction(icon = Icons.Filled.Close, label = stringResource(R.string.notes_filter_clear), onClick = onClear)
    }
}

/**
 * The choice of which notes are shown, as tick lines: the archive, then
 * each label, then each colour. Every tick shows at once behind the popup.
 */
@Composable
private fun NoteFilterPopup(filter: NoteFilter, labels: List<Tag>, onChange: (NoteFilter) -> Unit, onDismiss: () -> Unit) {
    AnujPopup(onDismiss = onDismiss, title = stringResource(R.string.notes_filter)) {
        TickLine(
            text = stringResource(R.string.notes_archived_filter),
            ticked = filter.archived,
            leading = { Icon(Icons.Filled.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            onClick = { onChange(filter.copy(archived = !filter.archived)) },
        )
        if (labels.isNotEmpty()) {
            SectionTitle(stringResource(R.string.notes_labels))
            labels.forEach { label ->
                TickLine(
                    text = label.name,
                    ticked = label.id in filter.labels,
                    leading = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, tint = TagPalette.colorOf(label.colorIndex)) },
                    onClick = { onChange(filter.copy(labels = if (label.id in filter.labels) filter.labels - label.id else filter.labels + label.id)) },
                )
            }
        }
        SectionTitle(stringResource(R.string.notes_colour))
        TagPalette.colors.forEachIndexed { index, colour ->
            TickLine(
                text = stringResource(R.string.notes_colour_number, index + 1),
                ticked = index in filter.colours,
                leading = { Box(modifier = Modifier.size(ColourDot).clip(CircleShape).background(colour)) },
                onClick = { onChange(filter.copy(colours = if (index in filter.colours) filter.colours - index else filter.colours + index)) },
            )
        }
    }
}

@Composable
private fun TickLine(text: String, ticked: Boolean, leading: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ChoiceLineHeight)
            .clip(PressShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = RowGap),
    ) {
        Checkbox(checked = ticked, onCheckedChange = null)
        leading()
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/**
 * The bar at the foot of the screen while notes are chosen: close, select
 * all, pin, colour, labels, archive (or bring back, in the archive) and
 * delete. How many are chosen is in the title bar.
 */
@Composable
private fun NoteSelectionBar(
    archive: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onPin: () -> Unit,
    onColour: () -> Unit,
    onLabels: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = SelectionBarShape, tonalElevation = SelectionBarLift, shadowElevation = SelectionBarLift, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Icons.Filled.Close, stringResource(R.string.notes_selection_close), onClose)
            BarIcon(Icons.Filled.SelectAll, stringResource(R.string.notes_select_all), onSelectAll)
            BarIcon(Icons.Filled.PushPin, stringResource(R.string.notes_pin), onPin)
            BarIcon(Icons.Filled.Palette, stringResource(R.string.notes_colour), onColour)
            BarIcon(Icons.AutoMirrored.Filled.Label, stringResource(R.string.notes_labels), onLabels)
            BarIcon(
                if (archive) Icons.Filled.Unarchive else Icons.Filled.Archive,
                stringResource(if (archive) R.string.notes_unarchive else R.string.notes_archive),
                onArchive,
            )
            BarIcon(Icons.Filled.Delete, stringResource(R.string.notes_delete), onDelete)
        }
    }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label) }
}

/** How far the add button rises while the selection bar shows: the bar's height and a gap. */
private val AddAboveBar = 84.dp

/** A small heading over a group of choices in the View popup. */
@Composable
private fun ViewHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = RowGap, top = RowGap, bottom = RowGap / 4),
    )
}
