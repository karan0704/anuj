package com.karan.anuj.feature.task.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import com.karan.anuj.core.domain.note.NoteText
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.PressShape
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.feature.task.R

/** How faint a ticked item is drawn, so the open ones read first. */
private const val TICKED_ALPHA = 0.55f

/**
 * A checklist note, written as one row per item: a tick box, the words,
 * and a cross on the row being written to take it out. Enter in a row
 * starts a new item below it. The ticked items move under the open ones,
 * behind a line that folds them away, as in the notes apps.
 *
 * @param items every item, the open ones first, as the note's text keeps them
 * @param focused the item being written, or null
 * @param focusedValue the words and cursor of that item
 * @param focusWanted an item to put the cursor in once it is drawn, or null
 */
@Composable
fun ChecklistRows(
    items: List<NoteText.CheckItem>,
    focused: Int?,
    focusedValue: TextFieldValue,
    focusWanted: Int?,
    onFocusDone: () -> Unit,
    onFocus: (Int) -> Unit,
    onChange: (Int, TextFieldValue) -> Unit,
    onToggle: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val requesters = remember(items.size) { List(items.size) { FocusRequester() } }
    LaunchedEffect(focusWanted, items.size) {
        val wanted = focusWanted ?: return@LaunchedEffect
        requesters.getOrNull(wanted)?.requestFocus()
        onFocusDone()
    }
    var tickedOpen by rememberSaveable { mutableStateOf(true) }
    val open = items.count { !it.done }

    Column(modifier = Modifier.padding(vertical = RowGap / 2)) {
        items.forEachIndexed { index, item ->
            if (index < open) {
                ItemRow(item, index, focused, focusedValue, requesters[index], onFocus, onChange, onToggle, onRemove)
            }
        }
        ActionLine(
            text = stringResource(R.string.notes_add_item),
            icon = Icons.Filled.Add,
            onClick = onAdd,
            modifier = Modifier.padding(horizontal = RowGap),
        )
        if (open < items.size) {
            val ticked = items.size - open
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RowGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RowGap)
                    .clip(PressShape)
                    .clickable(role = Role.Button) { tickedOpen = !tickedOpen }
                    .heightIn(min = ChoiceLineHeight)
                    .padding(horizontal = RowGap),
            ) {
                Icon(if (tickedOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
                Text(pluralStringResource(R.plurals.notes_ticked, ticked, ticked), style = MaterialTheme.typography.labelLarge)
            }
            if (tickedOpen) {
                items.forEachIndexed { index, item ->
                    if (index >= open) {
                        ItemRow(item, index, focused, focusedValue, requesters[index], onFocus, onChange, onToggle, onRemove)
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: NoteText.CheckItem,
    index: Int,
    focused: Int?,
    focusedValue: TextFieldValue,
    requester: FocusRequester,
    onFocus: (Int) -> Unit,
    onChange: (Int, TextFieldValue) -> Unit,
    onToggle: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val writing = focused == index
    val colour = MaterialTheme.colorScheme.onSurface.let { if (item.done) it.copy(alpha = TICKED_ALPHA) else it }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding - RowGap, end = RowGap / 2),
    ) {
        Checkbox(checked = item.done, onCheckedChange = { onToggle(index) })
        BasicTextField(
            value = if (writing) focusedValue else TextFieldValue(item.text),
            onValueChange = { onChange(index, it) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = colour,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .weight(1f)
                .focusRequester(requester)
                .onFocusChanged { if (it.isFocused && !writing) onFocus(index) },
            decorationBox = { field ->
                Box {
                    if (item.text.isEmpty() && !(writing && focusedValue.text.isNotEmpty())) {
                        Text(stringResource(R.string.notes_item_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    field()
                }
            },
        )
        if (writing) {
            IconButton(onClick = { onRemove(index) }) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notes_remove_item))
            }
        }
    }
}
