package com.karan.anuj.feature.task.common

import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.task.Tag
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.ui.components.ActionLine
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SecondaryButton
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.task.R

/**
 * Tags are picked by tapping chips. Making a new one is the only part that
 * needs words, and its colour is chosen from swatches.
 *
 * @param onCreate makes a tag and puts it on the task
 * @param title what the sheet is headed; notes call the same tags labels
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsSheet(
    allTags: List<Tag>,
    selected: Set<TagId>,
    onToggle: (TagId) -> Unit,
    onCreate: (name: String, colorIndex: Int) -> Unit,
    onChangeTag: (tag: Tag, name: String, colorIndex: Int) -> Unit,
    onRemoveTag: (Tag) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.tags_title),
) {
    var removing by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newColor by rememberSaveable { mutableIntStateOf(0) }
    /** The tag whose name and colour are in the box below, being changed; null while the box makes a new one. */
    var changingId by rememberSaveable { mutableStateOf<String?>(null) }
    val changing = allTags.firstOrNull { it.id.value == changingId }
    val create = {
        if (newName.isNotBlank()) {
            if (changing != null) onChangeTag(changing, newName, newColor) else onCreate(newName, newColor)
            newName = ""
            changingId = null
        }
    }

    AnujBottomSheet(onDismiss = onDismiss, title = title) {
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            /** A line per tag: its colour, its name, and a box to tick it on the task, or a cross while tags are being removed. */
            allTags.forEach { tag ->
                val on = tag.id in selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RowGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ChoiceLineHeight)
                        .then(
                            if (removing) Modifier else Modifier.clip(PressShape).toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(tag.id) }),
                        ),
                ) {
                    TagDot(tag.colorIndex)
                    Text(tag.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (removing) {
                        /** Its name and colour go into the box below, where they are changed and saved. */
                        IconButton(
                            onClick = {
                                changingId = tag.id.value
                                newName = tag.name
                                newColor = tag.colorIndex
                            },
                        ) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.tags_change, tag.name)) }
                        IconButton(onClick = { onRemoveTag(tag) }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.tags_remove, tag.name))
                        }
                    } else {
                        Checkbox(checked = on, onCheckedChange = null)
                    }
                }
            }
            if (allTags.isNotEmpty()) {
                ActionLine(
                    text = stringResource(if (removing) R.string.tags_manage_done else R.string.tags_manage),
                    onClick = { removing = !removing },
                    icon = if (removing) Icons.Filled.Check else Icons.Filled.Edit,
                )
            }

            Spacer(Modifier.height(RowGap))
            Text(
                if (changing != null) stringResource(R.string.tags_change, changing.name) else stringResource(R.string.tags_new),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(RowGap))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = { Text(stringResource(R.string.tags_new_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { create() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(RowGap))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalArrangement = Arrangement.spacedBy(RowGap)) {
                TagPalette.colors.forEachIndexed { index, _ ->
                    val label = stringResource(R.string.tags_color, index + 1)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .then(
                                if (index == newColor) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { newColor = index }
                            .semantics { contentDescription = label },
                    ) {
                        TagDot(index, size = 28.dp)
                    }
                }
            }
            Spacer(Modifier.height(RowGap))
            SecondaryButton(text = stringResource(if (changing != null) R.string.task_save else R.string.task_add), icon = Icons.Filled.Check, onClick = create)
            Spacer(Modifier.height(RowGap))
            PrimaryButton(text = stringResource(R.string.task_ok), icon = Icons.Filled.Check, onClick = onDismiss)
        }
    }
}
