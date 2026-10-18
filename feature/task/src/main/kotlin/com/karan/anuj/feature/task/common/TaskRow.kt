package com.karan.anuj.feature.task.common

import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.core.ui.components.TourTargets
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.LocalTour
import android.view.SoundEffectConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.task.ChildProgress
import com.karan.anuj.core.domain.task.Priority
import com.karan.anuj.core.domain.task.Tag
import com.karan.anuj.core.domain.task.TagId
import com.karan.anuj.core.domain.task.Task
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.FieldCardInset
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.core.ui.components.sharedItem
import com.karan.anuj.feature.task.R
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far each level of the tree is pushed in. */
private val IndentStep: Dp = 20.dp

/** A step's line is shorter than a task's card, so a task with its steps under it reads as one block. */
private val StepRowHeight: Dp = 44.dp
private val StepRule: Dp = 2.dp
private const val STEP_RULE_TINT = 0.4f

/** The repeat mark in front of a routine's details, sized to sit in a line of small text. */
private val KindMarkSize: Dp = 14.dp

/**
 * Where a row stands on the day's timeline, which decides how much of the
 * line is drawn through it: none above the first, none below the last.
 */
data class TimelineSpot(
    val first: Boolean,
    val last: Boolean,
    /** How long the task takes; the row is drawn taller the longer it is. */
    val minutes: Int? = null,
    /** Set while the task is under way: how far down the row "now" is drawn. */
    val nowAt: Float? = null,
)

private val TimelineMark: Dp = 14.dp
private val TimelineStroke: Dp = 2.dp
private val NowDot: Dp = 4.dp
private val NowRowHeight: Dp = 28.dp

/** A minute of a task's length on the timeline, and the tallest a row may grow, so a long task does not fill the screen. */
private val TimelineMinute: Dp = 1.5.dp
private val TimelineTallest: Dp = 240.dp

private fun lengthHeight(minutes: Int?): Dp =
    if (minutes == null) MinTouchTarget else (TimelineMinute * minutes).coerceIn(MinTouchTarget, TimelineTallest)

/** The tick box and the timeline mark take the same room, so a name starts at the same place in either kind of row. */
internal val TickRoom: Dp = 48.dp

/**
 * One task in any list.
 *
 * The tick box completes the task; tapping anywhere else opens it. Under the
 * name is one quiet line of whatever is set: when it is due, how it repeats,
 * step progress, priority, how often it has been carried. A routine says so
 * at the start of that line, with the repeat mark, so it is never mistaken
 * for a task that is done once.
 *
 * @param tags all tags by id, for drawing this task's coloured dots; null hides them
 * @param depth 0 for a top-level task; pushes the row in for the tree
 * @param trailing extra control at the right edge, such as the tree's expand arrow
 * @param selected drawn as one of the rows picked for a shared action
 * @param onHold called when the row has been held long enough to start a selection; null means it cannot be held
 * @param timeline set for a task with a time, listed in time order: the row then shows a mark on a line and its time at the right
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskRow(
    task: Task,
    today: LocalDate,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tags: Map<TagId, Tag>? = null,
    progress: ChildProgress? = null,
    depth: Int = 0,
    trailing: @Composable (() -> Unit)? = null,
    selected: Boolean = false,
    onHold: (() -> Unit)? = null,
    timeline: TimelineSpot? = null,
) {
    /** Only this row waits longer than usual for a hold; everything else on the phone keeps its normal timing. */
    val usual = LocalViewConfiguration.current
    val patient = remember(usual) {
        object : ViewConfiguration by usual {
            override val longPressTimeoutMillis: Long get() = HOLD_TO_SELECT_MILLIS
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides patient) {
        HeldRow(task, today, onToggleDone, onClick, modifier, tags, progress, depth, trailing, selected, onHold, timeline)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeldRow(
    task: Task,
    today: LocalDate,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier,
    tags: Map<TagId, Tag>?,
    progress: ChildProgress?,
    depth: Int,
    trailing: @Composable (() -> Unit)?,
    selected: Boolean,
    onHold: (() -> Unit)?,
    timeline: TimelineSpot?,
) {
    val checkLabel = stringResource(R.string.task_mark_done, task.name)
    val overdue = task.isOpen && task.dueDate != null && task.dueDate!! < today

    /** "Now" glides down the task under way as the minutes pass, instead of jumping each minute. */
    val nowAt by animateFloatAsState(timeline?.nowAt ?: -1f, animationSpec = tween(NOW_GLIDE_MILLIS), label = "now")

    /** The card is set in from the screen's edge by as much as a tick box keeps round itself, so the box still lines up with the page. */
    val start = IndentStep * depth
    val line = MaterialTheme.colorScheme.outlineVariant
    val mark = MaterialTheme.colorScheme.primary

    /**
     * A step is drawn as a plain short line hanging from a rule at its left,
     * and not as a card: a card is a task of its own on the page, and a step
     * is a part of the task above it. The two are then told apart at a
     * glance, without reading how far in each one stands.
     */
    val isStep = depth > 0
    val rule = MaterialTheme.colorScheme.primary.copy(alpha = STEP_RULE_TINT)

    Row(
        modifier = modifier
            .sharedItem("task-${task.id.value}")
            .fillMaxWidth()
            .drawBehind {
                /**
                 * The timeline's line is drawn here as well as inside the card. The card only
                 * draws within itself, and cards stand a little apart, so without this the
                 * line would stop at each card's edge and show as a row of pieces.
                 */
                if (timeline != null) {
                    val x = (FieldCardInset + start + TickRoom / 2).toPx()
                    if (!timeline.first) drawLine(line, Offset(x, 0f), Offset(x, size.height / 2), TimelineStroke.toPx())
                    if (!timeline.last) drawLine(line, Offset(x, size.height / 2), Offset(x, size.height), TimelineStroke.toPx())
                }
            }
            .then(
                if (isStep) {
                    Modifier
                        .padding(start = FieldCardInset + start, end = FieldCardInset)
                        .drawBehind { drawLine(rule, Offset(0f, 0f), Offset(0f, size.height), StepRule.toPx()) }
                } else {
                    Modifier.fieldCard()
                },
            )
            .heightIn(min = if (isStep) StepRowHeight else lengthHeight(timeline?.minutes))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onHold)
            .drawBehind {
                /** The line runs through the middle of the mark, from the row above to the row below. */
                if (timeline != null) {
                    val x = (start + TickRoom / 2).toPx()
                    val gap = TimelineMark.toPx()
                    if (!timeline.first) drawLine(line, Offset(x, 0f), Offset(x, size.height / 2 - gap), TimelineStroke.toPx())
                    if (!timeline.last) drawLine(line, Offset(x, size.height / 2 + gap), Offset(x, size.height), TimelineStroke.toPx())
                    /** While the task is under way, "now" crosses it at the point the day has reached. */
                    nowAt.takeIf { timeline.nowAt != null && it >= 0f }?.let { fraction ->
                        val y = size.height * fraction
                        drawLine(mark, Offset(x, y), Offset(size.width, y), TimelineStroke.toPx())
                        drawCircle(mark, radius = NowDot.toPx(), center = Offset(x, y))
                    }
                }
            }
            .padding(start = if (isStep) 0.dp else start, end = ChipSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (timeline == null) {
            /** The practice task of a tour has its circle marked, and ticking it tells the tour. */
            val tour = LocalTour.current
            val practice = tour != null && task.name == tour.practice
            TickCircle(
                done = task.isDone,
                priority = task.priority,
                label = checkLabel,
                onToggle = {
                    onToggleDone()
                    if (practice && task.isOpen) tour?.report(TourEvents.TASK_DONE)
                },
                modifier = if (practice) Modifier.tourTarget(TourTargets.PRACTICE_TICK) else Modifier,
            )
        } else {
            /** The mark is the tick box of a timeline row: a ring while the task is open, filled once it is done. */
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(TickRoom)
                    .clip(CircleShape)
                    .toggleable(value = task.isDone, role = Role.Checkbox, onValueChange = { onToggleDone() })
                    .semantics { contentDescription = checkLabel },
            ) {
                Canvas(Modifier.size(TimelineMark)) {
                    if (task.isDone) drawCircle(mark) else drawCircle(mark, radius = (size.minDimension - TimelineStroke.toPx()) / 2, style = Stroke(TimelineStroke.toPx()))
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = if (LocalTaskLook.current.compact) TextGap else RowGap / 2),
            verticalArrangement = Arrangement.spacedBy(TextGap),
        ) {
            Text(
                text = task.name,
                style = if (isStep) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = if (task.isOpen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            /** What the task is about comes straight under its name, before the facts about it. */
            /** Compact rows leave the description to the task's own screen. */
            if (task.description.isNotBlank() && !LocalTaskLook.current.compact) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val details = taskDetailsLine(task, today, progress, withDay = timeline == null)
            if (details.isNotEmpty()) {
                val detailColor = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.repetition != null) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = detailColor,
                            modifier = Modifier
                                .padding(end = TextGap)
                                .size(KindMarkSize),
                        )
                    }
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = detailColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val taskTags = tags?.let { all -> task.tagIds.mapNotNull(all::get) }.orEmpty()
            if (taskTags.isNotEmpty()) TagDots(taskTags)
            /** How far its steps have come, as a thin line under the words. */
            progress?.takeIf { it.total > 0 }?.let { steps ->
                LinearProgressIndicator(
                    progress = { steps.done.toFloat() / steps.total },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth(STEP_BAR_SHARE)
                        .height(StepBarHeight)
                        .clip(CircleShape),
                )
            }
        }
        /** On the timeline the time stands at the right, where the eye runs down the times of the day. */
        val time = task.dueTime
        if (timeline != null && time != null) {
            /** With a length, the end time sits under the start, so the row reads as a block of the day. */
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = ChipSpacing)) {
                Text(timeLabel(time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                timeline.minutes?.let { minutes ->
                    Text(timeLabel(time.plusMinutes(minutes.toLong())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        trailing?.invoke()
    }
}

/**
 * The round tick box of a task, ringed in the colour of its priority. A tap
 * fills it with a tick that springs in, and only then is the task marked
 * done, so the tick is seen before the row moves away. Taking a tick off
 * happens at once.
 */
@Composable
fun TickCircle(done: Boolean, priority: Priority, label: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    var ticking by remember(done) { mutableStateOf(false) }
    val filled = done || ticking
    val fill by animateFloatAsState(if (filled) 1f else 0f, animationSpec = spring(dampingRatio = TICK_BOUNCE, stiffness = Spring.StiffnessMediumLow), label = "tick")
    val ring = priorityColour(priority)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val look = LocalTaskLook.current
    val view = LocalView.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TickRoom)
            .clip(CircleShape)
            .toggleable(value = filled, role = Role.Checkbox, onValueChange = {
                if (done) {
                    onToggle()
                } else if (!ticking) {
                    ticking = true
                    if (look.tickVibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (look.tickSound) view.playSoundEffect(SoundEffectConstants.CLICK)
                    scope.launch {
                        delay(TICK_SHOWN_MILLIS)
                        onToggle()
                    }
                }
            })
            .semantics { contentDescription = label },
    ) {
        Canvas(Modifier.size(TickCircleSize)) {
            val stroke = TickStroke.toPx()
            drawCircle(ring, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            if (fill > 0f) drawCircle(ring, radius = size.minDimension / 2 * fill.coerceAtMost(1f))
        }
        if (fill > 0f) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(TickMarkSize)
                    .graphicsLayer {
                        scaleX = fill
                        scaleY = fill
                    },
            )
        }
    }
}

/** The colour a task's priority is shown in: red for high, amber for medium, the main colour for low, grey for none. */
@Composable
fun priorityColour(priority: Priority): Color = when (priority) {
    Priority.HIGH -> MaterialTheme.colorScheme.error
    Priority.MEDIUM -> MediumPriority
    Priority.LOW -> MaterialTheme.colorScheme.primary
    Priority.NONE -> MaterialTheme.colorScheme.outline
}

private val MediumPriority = Color(0xFFE8A317)
private val TickCircleSize = 22.dp
private val TickMarkSize = 16.dp
private val TickStroke = 2.dp
private const val TICK_BOUNCE = 0.55f

private const val NOW_GLIDE_MILLIS = 1_000
private const val STEP_BAR_SHARE = 0.5f
private val StepBarHeight = 3.dp

/** How long the filled tick is shown before the task is marked done and its row moves away. */
private const val TICK_SHOWN_MILLIS = 280L

/**
 * "Now" as a line of its own on the timeline, between the task just past
 * and the next one. It hangs on the same line as the rows' marks, so the
 * eye reads it as a point on the day.
 */
@Composable
fun TimelineNow(time: LocalTime, first: Boolean, last: Boolean, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val now = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = NowRowHeight)
            .drawBehind {
                val x = (FieldCardInset + TickRoom / 2).toPx()
                val y = size.height / 2
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, y), TimelineStroke.toPx())
                if (!last) drawLine(line, Offset(x, y), Offset(x, size.height), TimelineStroke.toPx())
                drawCircle(now, radius = NowDot.toPx(), center = Offset(x, y))
            }
            .padding(start = FieldCardInset + TickRoom, end = FieldCardInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.timeline_now, timeLabel(time)), style = MaterialTheme.typography.labelMedium, color = now)
        Spacer(Modifier.width(ChipSpacing))
        Box(
            Modifier
                .weight(1f)
                .height(TimelineStroke)
                .background(now),
        )
    }
}

@Composable
private fun taskDetailsLine(task: Task, today: LocalDate, progress: ChildProgress?, withDay: Boolean): String {
    val parts = buildList {
        if (task.repetition != null) add(stringResource(R.string.kind_routine))
        if (task.isMissed) add(stringResource(R.string.task_missed))
        /** A timeline row is under today's heading with its time at the right, so saying the day and time again would only be noise. */
        if (withDay) dueLabel(task.dueDate, task.dueTime, today)?.let(::add)
        if (task.repetition != null) add(repetitionLabel(task.repetition, task.daysOff))
        if (progress != null && progress.total > 0) add(stringResource(R.string.task_progress, progress.done, progress.total))
        if (task.priority != Priority.NONE) add(priorityLabel(task.priority))
        /** On the timeline the length already shows as the row's height and its end time. */
        if (withDay) task.estimatedMinutes?.let { add(estimateLabel(it)) }
        if (task.carryCount > 0) add(stringResource(R.string.task_carried, task.carryCount))
    }
    return parts.joinToString(" · ")
}

@Composable
private fun TagDots(tags: List<Tag>) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TagDot(tag.colorIndex)
                Spacer(Modifier.size(4.dp))
                Text(tag.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun TagDot(colorIndex: Int, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(TagPalette.colorOf(colorIndex)),
    )
}

/**
 * Wraps a row so it can be swiped: to the right for [onSwipeRight], to the
 * left for [onSwipeLeft]. The swipe only acts once the row has been dragged
 * the share of the screen the user chose in Settings; a short drag or a
 * quick flick lets it slide back, so a row is not finished by a brush of
 * the thumb. The row always slides back into place; it leaves
 * the list when the data behind it changes, which keeps a swipe and its
 * "Undo" from fighting over the row.
 *
 * @param onSwipeLeft null switches the left swipe off
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeActions(
    rightLabel: String?,
    onSwipeRight: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leftLabel: String? = null,
    onSwipeLeft: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    /** The swipe state outlives recompositions, so it reads the callbacks through these to always call the latest ones. */
    val currentRight by rememberUpdatedState(onSwipeRight)
    val currentLeft by rememberUpdatedState(onSwipeLeft)

    val farEnough = LocalOneHand.current.swipeFraction

    /** The state is asked how far the row has come from inside its own callback, so it is reached through this. */
    val swipe = remember { arrayOfNulls<SwipeToDismissBoxState>(1) }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            /** A flick asks for the action however short the drag was; only the distance counts here. */
            val dragged = swipe[0]?.progress ?: 1f
            if (dragged >= farEnough) {
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> currentRight?.invoke()
                    SwipeToDismissBoxValue.EndToStart -> currentLeft?.invoke()
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
            false
        },
        positionalThreshold = { width -> width * farEnough },
    )
    swipe[0] = state
    /**
     * For someone using a screen reader a swipe is not discoverable, so the
     * same two actions are offered as named actions on the row, and the
     * labels painted behind the row are kept out of what is read aloud.
     */
    val rowActions = buildList {
        if (rightLabel != null && onSwipeRight != null) {
            add(CustomAccessibilityAction(rightLabel) {
                currentRight?.invoke();
                true
            })
        }
        if (leftLabel != null && onSwipeLeft != null) {
            add(CustomAccessibilityAction(leftLabel) {
                currentLeft?.invoke();
                true
            })
        }
    }

    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics { customActions = rowActions },
        enableDismissFromStartToEnd = onSwipeRight != null,
        enableDismissFromEndToStart = onSwipeLeft != null,
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(SwipeShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = ScreenPadding)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(rightLabel.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(leftLabel.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        },
    ) {
        Surface(color = MaterialTheme.colorScheme.background, shape = SwipeShape) { content() }
    }
}

/** What shows behind a row while it is swiped, and the row sliding over it, have the soft corners of a card, never a square. */
private val SwipeShape = RoundedCornerShape(16.dp)
