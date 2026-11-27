package com.karan.anuj.feature.task.notes

import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButton
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.feature.task.R
import com.karan.anuj.feature.task.common.TagPalette

/** What the note's ⋮ sheet shows about the note: what is already set, so it can be read without opening anything. */
internal class NoteMenuState(
    val colour: Int?,
    val labels: List<String>,
    val remind: String?,
    val locked: Boolean,
    val versions: Int,
    val archived: Boolean,
)

/** The four ways to add to a note: a photo taken now, a photo chosen, a drawing, a recording. */
internal class AddChoices(
    val onTakePhoto: () -> Unit,
    val onChoosePhoto: () -> Unit,
    val onDraw: () -> Unit,
    val onRecord: () -> Unit,
)

/** What each part of the note's ⋮ sheet does. Each one closes the sheet first, except a colour, which shows on the note at once. */
internal class NoteMenuActions(
    val onColour: (Int?) -> Unit,
    val onLabels: () -> Unit,
    val onRemind: () -> Unit,
    val onShare: () -> Unit,
    val onLock: () -> Unit,
    val onVersions: () -> Unit,
    val add: AddChoices,
    val onCopy: () -> Unit,
    val onMakeTask: () -> Unit,
    val onArchive: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * The note's ⋮ menu as a bottom sheet, near the thumb: a row of colour dots
 * to tap at once, four tiles for what is used most (labels, remind, share,
 * lock), then the rest as short lines, with Delete in red on its own at
 * the end. Add to note opens its choices inside the same sheet, with a
 * back arrow. Where something is already set (a reminder, labels, the lock,
 * saved versions) it says so in small words.
 */
@Composable
internal fun NoteMenuSheet(state: NoteMenuState, actions: NoteMenuActions, onDismiss: () -> Unit) {
    val then: (() -> Unit) -> () -> Unit = { action -> { onDismiss(); action() } }
    /** True while the choices of Add to note are shown, inside this same sheet. */
    var adding by remember { mutableStateOf(false) }
    AnujBottomSheet(onDismiss = onDismiss) {
        BackHandler(enabled = adding) { adding = false }
        AnimatedContent(
            targetState = adding,
            transitionSpec = {
                val way = if (targetState) 1 else -1
                (slideInHorizontally { it * way / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it * way / 3 } + fadeOut())
            },
            label = "menu page",
        ) { inside ->
            Column {
                if (inside) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = RowGap / 2)) {
                        IconButton(onClick = { adding = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.notes_menu_back))
                        }
                        Text(stringResource(R.string.notes_menu_add), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    MenuLine(Icons.Filled.AddAPhoto, stringResource(R.string.notes_take_photo), null, then(actions.add.onTakePhoto))
                    MenuLine(Icons.Filled.PhotoLibrary, stringResource(R.string.notes_choose_photo), null, then(actions.add.onChoosePhoto))
                    MenuLine(Icons.Filled.Draw, stringResource(R.string.notes_drawing), null, then(actions.add.onDraw))
                    MenuLine(Icons.Filled.Mic, stringResource(R.string.notes_recording), null, then(actions.add.onRecord))
                } else {
                    MainPage(state, actions, then, onAdd = { adding = true })
                }
            }
        }
    }
}

/** The first page of the sheet: colours, the four tiles, then the lines. */
@Composable
private fun MainPage(state: NoteMenuState, actions: NoteMenuActions, then: (() -> Unit) -> () -> Unit, onAdd: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(DotGap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = RowGap / 2),
    ) {
        Swatch(
            colour = MaterialTheme.colorScheme.surfaceContainerLowest,
            chosen = state.colour == null,
            label = stringResource(R.string.notes_colour_none),
            onClick = { actions.onColour(null) },
        ) {
            Icon(Icons.Filled.FormatColorReset, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TagPalette.colors.forEachIndexed { index, colour ->
            Swatch(
                colour = colour,
                chosen = state.colour == index,
                label = stringResource(R.string.notes_colour_number, index + 1),
                onClick = { actions.onColour(index) },
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RowGap), modifier = Modifier.fillMaxWidth().padding(vertical = RowGap)) {
        Tile(Icons.AutoMirrored.Filled.Label, stringResource(R.string.notes_labels), state.labels.joinToString(", ").ifEmpty { null }, then(actions.onLabels))
        Tile(Icons.Filled.Alarm, stringResource(R.string.notes_menu_remind), state.remind, then(actions.onRemind))
        Tile(Icons.Filled.Share, stringResource(R.string.notes_menu_share), null, then(actions.onShare))
        Tile(
            if (state.locked) Icons.Filled.LockOpen else Icons.Filled.Lock,
            stringResource(if (state.locked) R.string.notes_menu_unlock else R.string.notes_menu_lock),
            if (state.locked) stringResource(R.string.notes_menu_locked) else null,
            then(actions.onLock),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    MenuLine(Icons.Filled.AttachFile, stringResource(R.string.notes_menu_add), null, onAdd, opens = true)
    MenuLine(
        Icons.Filled.History,
        stringResource(R.string.notes_versions),
        if (state.versions > 0) stringResource(R.string.notes_menu_saved, state.versions) else null,
        then(actions.onVersions),
    )
    MenuLine(Icons.Filled.ContentCopy, stringResource(R.string.notes_copy), null, then(actions.onCopy))
    MenuLine(Icons.Filled.Check, stringResource(R.string.notes_menu_task), null, then(actions.onMakeTask))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = RowGap / 2))
    MenuLine(
        if (state.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
        stringResource(if (state.archived) R.string.notes_menu_unarchive else R.string.notes_archive),
        null,
        then(actions.onArchive),
    )
    MenuLine(Icons.Filled.Delete, stringResource(R.string.notes_menu_delete), null, then(actions.onDelete), danger = true)
}

/** One of the four big tiles: an icon over a short name, and, when something is set, a small line saying what. */
@Composable
private fun RowScope.Tile(icon: ImageVector, name: String, detail: String?, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .weight(1f)
            .clip(TileShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = TILE_TINT))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TileHeight)
            .padding(horizontal = 4.dp, vertical = RowGap),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        detail?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A short line of the sheet: an icon in a soft circle, its name in the text colour, and what is set at the end. Delete is drawn in red. */
@Composable
private fun MenuLine(icon: ImageVector, name: String, detail: String?, onClick: () -> Unit, danger: Boolean = false, opens: Boolean = false) {
    val tone: Color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap + 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RowGap))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = LineHeight)
            .padding(horizontal = RowGap / 2),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(IconCircle)
                .clip(CircleShape)
                .background(if (danger) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary.copy(alpha = TILE_TINT)),
        ) {
            Icon(icon, contentDescription = null, tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, color = tone, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        detail?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (opens) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val DotGap: Dp = 10.dp
private val TileShape = RoundedCornerShape(16.dp)
private val TileHeight: Dp = 72.dp
private val LineHeight: Dp = 48.dp
private val IconCircle: Dp = 32.dp
private const val TILE_TINT = 0.1f
