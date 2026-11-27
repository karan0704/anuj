package com.karan.anuj.feature.task.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.task.Tag
import com.karan.anuj.core.domain.task.TagActions
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.TagPalette
import com.karan.anuj.feature.task.common.TagsSheet
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val HALF_BRIGHT = 0.5f

/** How much of a note's colour is laid over the card: enough to tell notes apart, little enough that the words stay easy to read. */
private const val TINT_ON_LIGHT = 0.22f
private const val TINT_ON_DARK = 0.32f

private val SwatchSize: Dp = 44.dp
private val SwatchRing: Dp = 3.dp

/** The clear gap between a chosen dot and its ring. */
private val SwatchGap: Dp = 3.dp

/**
 * The background of a note of colour [colorIndex]: the card's own colour
 * with the palette colour laid softly over it. [base] is returned for a
 * note with no colour.
 */
@Composable
fun noteTint(colorIndex: Int?, base: Color): Color {
    if (colorIndex == null) return base
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF_BRIGHT
    return lerp(base, TagPalette.colorOf(colorIndex), if (dark) TINT_ON_DARK else TINT_ON_LIGHT)
}

/**
 * The colour a note is drawn on when sent as a picture: always the light
 * form, since the picture is read in other apps on any background.
 */
fun notePictureColour(colorIndex: Int?): Int =
    if (colorIndex == null) Color.White.toArgb() else lerp(Color.White, TagPalette.colorOf(colorIndex), TINT_ON_LIGHT).toArgb()

/**
 * The choice of a note's colour: "no colour" first, then the palette, as
 * round swatches with the chosen one ringed and ticked.
 *
 * @param selected the colour now on the note, or null; for several notes with different colours, null
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteColourSheet(selected: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.notes_colour)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
            verticalArrangement = Arrangement.spacedBy(ChipSpacing),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Swatch(colour = MaterialTheme.colorScheme.surfaceContainerLowest, chosen = selected == null, label = stringResource(R.string.notes_colour_none), onClick = {
                onPick(null)
                onDismiss()
            }) {
                Icon(Icons.Filled.FormatColorReset, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TagPalette.colors.forEachIndexed { index, colour ->
                Swatch(colour = colour, chosen = selected == index, label = stringResource(R.string.notes_colour_number, index + 1), onClick = {
                    onPick(index)
                    onDismiss()
                })
            }
        }
    }
}

@Composable
internal fun Swatch(colour: Color, chosen: Boolean, label: String, onClick: () -> Unit, inside: @Composable () -> Unit = {}) {
    /** No outline on a dot: the colour alone. The chosen one has a ring of the main colour around it, with a small gap, and a tick. */
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(SwatchSize)
            .clip(CircleShape)
            .then(if (chosen) Modifier.border(SwatchRing, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = chosen
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (chosen) SwatchSize - (SwatchRing + SwatchGap) * 2 else SwatchSize)
                .clip(CircleShape)
                .background(colour),
        ) {
            if (chosen) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface) else inside()
        }
    }
}

/** The labels to pick from, and the making, renaming and removing of them. Labels are the tags of tasks, so both share one list. */
@HiltViewModel
class NoteLabelsViewModel @Inject constructor(
    private val tags: TagActions,
    private val writes: WriteScope,
) : ViewModel() {
    val all: StateFlow<List<Tag>> = tags.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(name: String, colorIndex: Int, then: (Tag) -> Unit) {
        writes.launch { tags.create(name, colorIndex)?.let(then) }
    }

    fun change(tag: Tag, name: String, colorIndex: Int) {
        writes.launch { tags.change(tag, name, colorIndex) }
    }

    fun remove(tag: Tag) {
        writes.launch { tags.remove(tag) }
    }
}

/** The names of the labels [ids], in the order of the label list, for showing under a note. */
@Composable
fun noteLabelNames(ids: Set<TagId>, viewModel: NoteLabelsViewModel = hiltViewModel()): List<String> {
    val all by viewModel.all.collectAsStateWithLifecycle()
    return all.filter { it.id in ids }.map { it.name }
}

/**
 * The labels of one note or of several selected notes, as tick lines. A
 * label is ticked when every one of the notes carries it; a tap puts it on
 * all of them, or takes it off all of them. A new label is put on at once.
 */
@Composable
fun NoteLabelsSheet(
    selected: Set<TagId>,
    onToggle: (TagId, on: Boolean) -> Unit,
    onDismiss: () -> Unit,
    viewModel: NoteLabelsViewModel = hiltViewModel(),
) {
    val all by viewModel.all.collectAsStateWithLifecycle()
    TagsSheet(
        allTags = all,
        selected = selected,
        onToggle = { id -> onToggle(id, id !in selected) },
        onCreate = { name, colour -> viewModel.create(name, colour) { onToggle(it.id, true) } },
        onChangeTag = viewModel::change,
        onRemoveTag = viewModel::remove,
        onDismiss = onDismiss,
        title = stringResource(R.string.notes_labels),
    )
}
