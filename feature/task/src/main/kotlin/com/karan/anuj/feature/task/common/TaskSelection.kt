package com.karan.anuj.feature.task.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.task.R

/**
 * How long a row must be held before it starts a selection. Longer than the
 * phone's usual long press on purpose: a list that is scrolled and swiped
 * all day should not start selecting from a thumb that rested a moment.
 */
const val HOLD_TO_SELECT_MILLIS = 800L

/**
 * The tasks picked for doing one thing to all of them. It starts when a row
 * is held; from then on a tap on a row adds it or takes it out, and the
 * selection ends by itself when the last one is taken out.
 */
@Stable
class TaskSelection {
    var ids by mutableStateOf(emptySet<TaskId>())
        private set

    val isActive: Boolean get() = ids.isNotEmpty()

    operator fun contains(id: TaskId): Boolean = id in ids

    fun toggle(id: TaskId) {
        ids = if (id in ids) ids - id else ids + id
    }

    fun take(all: Collection<TaskId>) {
        ids = all.toSet()
    }

    fun clear() {
        ids = emptySet()
    }
}

/**
 * What is shown at the foot of a list while tasks are selected: how many,
 * a way to take every row, the two things done to them (finish, trash), and the way out. The back button
 * also ends the selection instead of leaving the screen.
 */
@Composable
fun SelectionBar(
    selection: TaskSelection,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = selection.isActive, onBack = selection::clear)
    Surface(shape = RoundedCornerShape(50), tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = ScreenPadding, end = TextGap)) {
            Text(
                pluralStringResource(R.plurals.tasks_selected, selection.ids.size, selection.ids.size),
                style = MaterialTheme.typography.labelLarge,
            )
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.tasks_select_all))
            }
            IconButton(onClick = onDone) {
                Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.tasks_done_selected))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.tasks_delete_selected))
            }
            IconButton(onClick = selection::clear) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.tasks_selection_close))
            }
        }
    }
}
