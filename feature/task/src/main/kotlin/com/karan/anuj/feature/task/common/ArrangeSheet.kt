package com.karan.anuj.feature.task.common

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.withinThumbReach
import com.karan.anuj.feature.task.R

/**
 * Tasks put in an order by hand: each line is dragged by the handle at its
 * end, and the lines change places as it passes them. The new order is
 * saved once the line is let go, so one drag is one change. Lists that keep
 * a hand order (the steps of a task, the tasks under "Later") read it
 * from the tasks' places.
 *
 * @param onSave given every task's id in the new order
 */
@Composable
fun ArrangeSheet(title: String, tasks: List<Task>, onSave: (List<TaskId>) -> Unit, onDismiss: () -> Unit) {
    val byId = tasks.associateBy { it.id }
    val stored = tasks.map { it.id }
    var order by remember(stored) { mutableStateOf(stored) }
    var lifted by remember { mutableStateOf<TaskId?>(null) }
    var carried by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<TaskId, Int>() }

    fun shift(id: TaskId, by: Int): Boolean {
        val from = order.indexOf(id)
        val to = from + by
        if (from < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    /** As the lifted line is carried past half of the line next to it, the two change places. */
    fun carry(id: TaskId, amount: Float) {
        carried += amount
        val at = order.indexOf(id)
        val below = order.getOrNull(at + 1)?.let(heights::get) ?: 0
        val above = order.getOrNull(at - 1)?.let(heights::get) ?: 0
        if (below > 0 && carried > below / 2f && shift(id, 1)) carried -= below
        if (above > 0 && carried < -above / 2f && shift(id, -1)) carried += above
    }

    fun drop() {
        lifted = null
        carried = 0f
        if (order != stored) onSave(order)
    }

    val moveUp = stringResource(R.string.step_move_up)
    val moveDown = stringResource(R.string.step_move_down)

    AnujBottomSheet(onDismiss = onDismiss, title = title, twoHeights = true) {
        Text(
            stringResource(R.string.arrange_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = RowGap),
        )
        Column(modifier = Modifier.withinThumbReach().glideScroll()) {
            order.mapNotNull(byId::get).forEach { task ->
                key(task.id.value) {
                    val isLifted = lifted == task.id
                    Column(
                        modifier = Modifier
                            .onSizeChanged { heights[task.id] = it.height }
                            .zIndex(if (isLifted) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isLifted) carried else 0f
                                scaleX = if (isLifted) LIFTED_SCALE else 1f
                                scaleY = if (isLifted) LIFTED_SCALE else 1f
                                shadowElevation = if (isLifted) LiftedShadow.toPx() else 0f
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RowGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = ChoiceLineHeight),
                        ) {
                            Text(
                                task.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.Filled.DragHandle,
                                contentDescription = stringResource(R.string.arrange_handle, task.name),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(RowGap)
                                    .pointerInput(task.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                lifted = task.id
                                                carried = 0f
                                            },
                                            onDragEnd = { drop() },
                                            onDragCancel = { drop() },
                                        ) { change, amount ->
                                            change.consume()
                                            carry(task.id, amount.y)
                                        }
                                    }
                                    /** The same move for someone who cannot drag: one place up or down at a time. */
                                    .semantics {
                                        customActions = listOf(
                                            CustomAccessibilityAction(moveUp) { shift(task.id, -1).also { if (it) drop() } },
                                            CustomAccessibilityAction(moveDown) { shift(task.id, 1).also { if (it) drop() } },
                                        )
                                    },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

private const val LIFTED_SCALE = 1.03f
private val LiftedShadow = 8.dp
