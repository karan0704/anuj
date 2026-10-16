package com.karan.anuj.feature.task.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.karan.anuj.core.domain.task.SwipeAction
import com.karan.anuj.core.domain.task.TaskLook
import com.karan.anuj.feature.task.R

/**
 * How the Tasks screens look and behave, as set in Settings. Provided by
 * the screens that read the settings; anywhere else the usual look applies.
 */
val LocalTaskLook = compositionLocalOf { TaskLook() }

/** The words shown behind a row for a swipe, and read out for it. */
@Composable
fun swipeLabel(action: SwipeAction): String? = when (action) {
    SwipeAction.DONE -> stringResource(R.string.task_swipe_done)
    SwipeAction.TOMORROW -> stringResource(R.string.task_swipe_tomorrow)
    SwipeAction.PICK_DAY -> stringResource(R.string.swipe_pick_day)
    SwipeAction.DELETE -> stringResource(R.string.swipe_delete)
    SwipeAction.NOTHING -> null
}

/**
 * A task row that can be swiped either way, each way doing what Settings
 * says ([LocalTaskLook]). A way set to nothing does not swipe.
 *
 * @param onAction called with the action of the swipe made
 */
@Composable
fun TaskSwipes(onAction: (SwipeAction) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val look = LocalTaskLook.current
    val right = look.swipeRight.takeIf { it != SwipeAction.NOTHING }
    val left = look.swipeLeft.takeIf { it != SwipeAction.NOTHING }
    if (right == null && left == null) {
        content()
        return
    }
    SwipeActions(
        rightLabel = right?.let { swipeLabel(it) },
        onSwipeRight = right?.let { { onAction(it) } },
        leftLabel = left?.let { swipeLabel(it) },
        onSwipeLeft = left?.let { { onAction(it) } },
        modifier = modifier,
        content = content,
    )
}
