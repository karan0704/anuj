package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.karan.anuj.core.ui.R
import com.karan.anuj.core.ui.components.PressShape
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop

private val PickShape = RoundedCornerShape(12.dp)
private val PopupShape = RoundedCornerShape(24.dp)
private val PopupShadow: Dp = 12.dp
private val PopupTallest: Dp = 420.dp
private val PickRowHeight: Dp = 48.dp
private const val PICK_TINT = 0.45f
private const val POPUP_STARTS_AT = 0.9f
private const val POPUP_ARRIVES_IN_MILLIS = 160

private val WheelRowHeight: Dp = 44.dp
private val WheelShape = RoundedCornerShape(16.dp)
private const val WHEEL_ROWS = 5

/** Lines above and below the band, so the first and last choice can rest in it. */
private const val WHEEL_SIDE_ROWS = WHEEL_ROWS / 2

/** How much each line away from the band fades and shrinks, as on a turning drum. */
private const val WHEEL_FADE_PER_ROW = 0.3f
private const val WHEEL_SHRINK_PER_ROW = 0.06f

/**
 * True inside a bottom sheet. A sheet is already the place a choice was
 * opened in, so a choice inside one is shown outright and does not open
 * a second window of its own.
 */
val LocalInSheet = staticCompositionLocalOf { false }

/** What a line shows when nothing is chosen, so the line is never blank. */
private const val NOTHING_CHOSEN = "–"

/**
 * A small window in the middle of the screen, over whatever is behind it:
 * the one shape every list of choices opens in. It grows a little as it
 * appears, so the eye is led to it.
 *
 * @param title what is being chosen; left out when the line that opened it already says so
 */
@Composable
fun AnujPopup(onDismiss: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    /**
     * The popup is laid out at its full size from the first frame and only
     * drawn smaller and fainter while it arrives. Its window is then never
     * empty, which a window that starts with nothing in it would be.
     */
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(POPUP_ARRIVES_IN_MILLIS)) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = PopupShape,
            shadowElevation = PopupShadow,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.graphicsLayer {
                val scale = POPUP_STARTS_AT + (1f - POPUP_STARTS_AT) * arrival.value
                scaleX = scale
                scaleY = scale
                alpha = arrival.value
            },
        ) {
            Column(modifier = Modifier.padding(vertical = RowGap)) {
                if (title != null) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = RowGap / 2),
                    )
                }
                Column(modifier = Modifier.heightIn(max = PopupTallest).glideScroll(), content = content)
            }
        }
    }
}

/**
 * One choice in a list of choices, drawn with the control that says what
 * kind of choice it is: a radio button where one of them is taken, a check
 * box where any number are. The whole line is what is tapped; the control
 * only shows the state.
 *
 * @param several true where any number can be chosen
 */
@Composable
private fun PopupLine(text: String, chosen: Boolean, modifier: Modifier = Modifier, several: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ChoiceLineHeight)
            .padding(horizontal = RowGap),
    ) {
        if (several) Checkbox(checked = chosen, onCheckedChange = null) else RadioButton(selected = chosen, onClick = null)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The line a choice is shown on while its popup is closed: an icon if it
 * has one, what is being chosen, what is chosen now, and an arrow.
 */
@Composable
private fun PickLine(
    title: String?,
    icon: ImageVector?,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = modifier
            .fillMaxWidth()
            .clip(PickShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = PICK_TINT))
            .heightIn(min = PickRowHeight)
            .clickable(role = Role.DropdownList, onClick = onClick)
            .padding(horizontal = RowGap, vertical = RowGap / 2),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        if (title != null) Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            color = if (title != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = if (title != null) TextAlign.End else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A choice of exactly one among several behind an icon in a bar, for a
 * choice that changes how a page is shown (the order of a list) and so does
 * not need a line of its own on the page. The icon opens the same popup as
 * [PickOne].
 *
 * @param title what is being chosen; read out for the icon and shown on the popup
 */
@Composable
fun <T> PickOneIcon(
    icon: ImageVector,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(icon, contentDescription = title) }
    if (open) {
        AnujPopup(onDismiss = { open = false }, title = title) {
            options.forEach { option ->
                PopupLine(
                    label(option),
                    chosen = option == selected,
                    modifier = Modifier.clip(PressShape).selectable(
                        selected = option == selected,
                        role = Role.RadioButton,
                        onClick = {
                            onSelect(option)
                            open = false
                        },
                    ),
                )
            }
        }
    }
}

/**
 * A choice of exactly one among several, shown as one line that says what
 * is chosen now. Tapping it opens a popup listing every choice with a tick
 * on the current one; tapping a choice takes it and closes the popup. A
 * screen with several such choices is then a short list of lines to read,
 * and not a field of buttons.
 *
 * @param title what is being chosen, shown on the line and on the popup
 * @param icon drawn at the start of the line
 */
@Composable
fun <T> PickOne(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
) {
    if (LocalInSheet.current) {
        Column(modifier = modifier) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = RowGap / 2))
            WheelPicker(options, selected, label, onSelect)
        }
        return
    }
    var open by rememberSaveable { mutableStateOf(false) }
    PickLine(title, icon, label(selected), onClick = { open = true }, modifier = modifier)
    if (open) {
        AnujPopup(onDismiss = { open = false }, title = title) {
            options.forEach { option ->
                PopupLine(
                    label(option),
                    chosen = option == selected,
                    modifier = Modifier.clip(PressShape).selectable(
                        selected = option == selected,
                        role = Role.RadioButton,
                        onClick = {
                            onSelect(option)
                            open = false
                        },
                    ),
                )
            }
        }
    }
}

/**
 * A choice of exactly one, drawn as a field like the fields around it: what
 * is being chosen in small words, the current choice under it. It is for a
 * page made of fields, where a pick line of another height among them makes
 * the page read as uneven. Tapping it opens the same popup a pick line does.
 */
@Composable
fun <T> PickField(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    card: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FieldRow(label = title, value = label(selected), onClick = { open = true }, modifier = modifier, icon = icon, role = Role.DropdownList, card = card)
    if (open) {
        AnujPopup(onDismiss = { open = false }, title = title) {
            options.forEach { option ->
                PopupLine(
                    label(option),
                    chosen = option == selected,
                    modifier = Modifier.clip(PressShape).selectable(
                        selected = option == selected,
                        role = Role.RadioButton,
                        onClick = {
                            onSelect(option)
                            open = false
                        },
                    ),
                )
            }
        }
    }
}

/**
 * A choice of any number among several, shown as one line that names the
 * ones chosen. Its popup stays open while they are ticked on and off, and
 * is closed by its Done button or a tap outside.
 */
@Composable
fun <T> PickSeveral(
    options: List<T>,
    selected: Set<T>,
    label: @Composable (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
) {
    if (LocalInSheet.current) {
        Column(modifier = modifier) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = RowGap / 2))
            options.forEach { option ->
                PopupLine(
                    label(option),
                    chosen = option in selected,
                    modifier = Modifier.clip(PressShape).toggleable(value = option in selected, role = Role.Checkbox, onValueChange = { onToggle(option) }),
                    several = true,
                )
            }
        }
        return
    }
    var open by rememberSaveable { mutableStateOf(false) }
    val chosen = options.filter { it in selected }.map { label(it) }
    PickLine(title, icon, if (chosen.isEmpty()) NOTHING_CHOSEN else chosen.joinToString(), onClick = {
        open = true
    }, modifier = modifier)
    if (open) {
        AnujPopup(onDismiss = { open = false }, title = title) {
            options.forEach { option ->
                PopupLine(
                    label(option),
                    chosen = option in selected,
                    modifier = Modifier.clip(PressShape).toggleable(value = option in selected, role = Role.Checkbox, onValueChange = { onToggle(option) }),
                    several = true,
                )
            }
            TextButton(onClick = { open = false }, modifier = Modifier.align(Alignment.End).padding(horizontal = RowGap)) {
                Text(stringResource(R.string.done))
            }
        }
    }
}

/**
 * How a wheel comes to rest. Let go, it does not run until it stops and
 * then step to a choice: it works out where the flick would have carried
 * it, takes the choice nearest to there, and slows down onto that choice
 * in one movement. Let go without a flick, it goes to the nearest choice.
 */
private class WheelSettle(
    private val scroll: ScrollState,
    private val rowPx: Float,
    private val lastIndex: Int,
    private val decay: DecayAnimationSpec<Float>,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val carriedTo = scroll.value + decay.calculateTargetValue(0f, initialVelocity)
        val rest = (carriedTo / rowPx).roundToInt().coerceIn(0, lastIndex.coerceAtLeast(0)) * rowPx
        var gone = 0f
        animate(0f, rest - scroll.value, initialVelocity, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)) { value, _ ->
            scrollBy(value - gone)
            gone = value
        }
        /** The wheel has used the whole flick; none of it is passed on to move whatever the wheel sits in. */
        return 0f
    }
}

/**
 * A choice of one among several as a wheel: the choices run up and down
 * behind a band in the middle, and the one resting in the band is the one
 * chosen. While it turns, the line in the band is drawn as the chosen one
 * and each line passing the band gives a light tick, so the wheel follows
 * the finger; the lines away from the band fade, as on a drum. Letting go
 * takes the choice it settles on; tapping a choice turns the wheel to it.
 */
@Composable
fun <T> WheelPicker(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val rowPx = with(LocalDensity.current) { WheelRowHeight.toPx() }
    val chosen = options.indexOf(selected).coerceAtLeast(0)
    val scroll = rememberScrollState(initial = (chosen * rowPx).roundToInt())
    val current by rememberUpdatedState(selected)
    val pick by rememberUpdatedState(onSelect)

    /** When the wheel comes to rest it is eased on to the nearest choice, and that choice is taken. */
    LaunchedEffect(scroll, options) {
        snapshotFlow { scroll.isScrollInProgress }.collect { turning ->
            if (!turning) {
                val index = (scroll.value / rowPx).roundToInt().coerceIn(options.indices)
                val rest = (index * rowPx).roundToInt()
                if (scroll.value != rest) scroll.animateScrollTo(rest) else if (options[index] != current) pick(options[index])
            }
        }
    }
    /** A choice made by a tap, or from elsewhere, turns the wheel to it. */
    LaunchedEffect(chosen) {
        val rest = (chosen * rowPx).roundToInt()
        if (!scroll.isScrollInProgress && scroll.value != rest) scroll.animateScrollTo(rest)
    }

    val decay = rememberSplineBasedDecay<Float>()
    val settle = remember(scroll, rowPx, options.size, decay) { WheelSettle(scroll, rowPx, options.lastIndex, decay) }

    /** The line in the band right now, which changes as the finger turns the wheel. */
    val inBand by remember(options.size) { derivedStateOf { (scroll.value / rowPx).roundToInt().coerceIn(options.indices) } }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(scroll, options.size) {
        snapshotFlow { inBand }.drop(1).collect { if (scroll.isScrollInProgress) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    val band = MaterialTheme.colorScheme.primaryContainer
    /** A border and a light ground round the whole wheel, so it is plain where the finger can turn it. */
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WheelRowHeight * WHEEL_ROWS)
            .clip(WheelShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, WheelShape)
            .drawBehind {
                drawRoundRect(band, topLeft = Offset(0f, rowPx * WHEEL_SIDE_ROWS), size = Size(size.width, rowPx), cornerRadius = CornerRadius(rowPx / 3))
            },
    ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(scroll, flingBehavior = settle)) {
            Spacer(Modifier.height(WheelRowHeight * WHEEL_SIDE_ROWS))
            options.forEachIndexed { index, option ->
                val isChosen = index == inBand
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WheelRowHeight)
                        .graphicsLayer {
                            val away = abs(index - scroll.value / rowPx)
                            alpha = (1f - away * WHEEL_FADE_PER_ROW).coerceAtLeast(0f)
                            val shrink = 1f - away * WHEEL_SHRINK_PER_ROW
                            scaleX = shrink
                            scaleY = shrink
                        }
                        .clip(PressShape)
                        .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) }),
                ) {
                    Text(
                        label(option),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isChosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(WheelRowHeight * WHEEL_SIDE_ROWS))
        }
    }
}
