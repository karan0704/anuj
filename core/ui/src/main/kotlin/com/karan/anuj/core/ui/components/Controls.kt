package com.karan.anuj.core.ui.components

import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.ui.R

/** The smallest height of anything meant to be tapped, sized for a thumb. */
val MinTouchTarget: Dp = 56.dp

/**
 * How tall one choice is in a list of choices. Shorter than a row of a
 * page: the choices are read together as one short list, and a list of
 * tall lines with air between them reads as a page of its own.
 */
val ChoiceLineHeight: Dp = 44.dp

/** The gap between small things that sit side by side: an icon and its words, two buttons in a row. */
val ChipSpacing: Dp = 8.dp

/**
 * How tall a button is drawn. It is as wide as its words need and no wider,
 * and sits on the side of the hand in use; the touch area round it is the
 * usual size even though what is drawn is smaller.
 */
private val ButtonHeight: Dp = 44.dp
private val ButtonNarrowest: Dp = 112.dp

/** Places a button on the thumb's side of whatever row or column it is in. */
@Composable
private fun OnThumbSide(modifier: Modifier, button: @Composable () -> Unit) {
    val side = if (LocalOneHand.current.hand == Hand.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
    Box(modifier = modifier.fillMaxWidth().heightIn(min = MinTouchTarget), contentAlignment = side) { button() }
}

/** The one main action of a screen or sheet. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    OnThumbSide(modifier) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.defaultMinSize(minWidth = ButtonNarrowest, minHeight = ButtonHeight),
        ) {
            ButtonLabel(text, icon)
        }
    }
}

/** What a button says, after the icon that says the same at a glance. */
@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonIconSize))
        Spacer(Modifier.width(ButtonIconGap))
    }
    Text(text, style = MaterialTheme.typography.labelLarge)
}

private val ButtonIconSize: Dp = 18.dp
private val ButtonIconGap: Dp = 8.dp

/** The quieter alternative next to a [PrimaryButton], such as "Not now". */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    OnThumbSide(modifier) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minWidth = ButtonNarrowest, minHeight = ButtonHeight),
        ) {
            ButtonLabel(text, icon)
        }
    }
}

/**
 * The two answers at the end of a sheet or a question, side by side as in
 * standard apps: the way back or the destructive one on the left, outlined
 * with its words in the outline colour (red when it deletes), and the way
 * forward on the right, filled. Both are the same width, so neither looks
 * like an afterthought.
 *
 * @param negativeIsDanger the left button deletes or removes; it is drawn in the error colour
 */
@Composable
fun ButtonPair(
    negative: String,
    onNegative: () -> Unit,
    positive: String,
    onPositive: () -> Unit,
    modifier: Modifier = Modifier,
    negativeIcon: ImageVector? = null,
    positiveIcon: ImageVector? = null,
    negativeIsDanger: Boolean = false,
    positiveEnabled: Boolean = true,
) {
    val danger = MaterialTheme.colorScheme.error
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = MinTouchTarget),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onNegative,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight),
            colors = if (negativeIsDanger) ButtonDefaults.outlinedButtonColors(contentColor = danger) else ButtonDefaults.outlinedButtonColors(),
            border = if (negativeIsDanger) BorderStroke(1.dp, danger) else ButtonDefaults.outlinedButtonBorder(enabled = true),
        ) {
            ButtonLabel(negative, negativeIcon)
        }
        Button(
            onClick = onPositive,
            enabled = positiveEnabled,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight),
        ) {
            ButtonLabel(positive, positiveIcon)
        }
    }
}

/**
 * Something that can be done from where it stands on a page or a sheet, as
 * a short line: a small round icon and what it does. It takes the place
 * of a word in an outlined box, so a page has one kind of thing to tap for
 * an action and its icon says which kind it is before the words are read.
 */
@Composable
fun ActionLine(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Icons.Filled.Add) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RowGap))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ChoiceLineHeight)
            .padding(horizontal = RowGap),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(RowActionSize * 3 / 4).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(RowActionSize / 2))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

private val RowActionSize: Dp = 36.dp

/**
 * A thing done to a row, as a small round icon at the row's end. A row
 * with two or three of them stays one line; the same things as words in
 * outlined boxes made each row a line of buttons.
 *
 * @param label what it does, for a screen reader
 */
@Composable
fun RowAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(RowActionSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(RowActionSize / 2))
    }
}

private val SmallActionShape = RoundedCornerShape(50)

/**
 * A small thing to tap that belongs to the row above it, such as the
 * question asked of a task left over from another day. It is drawn small
 * and at the right, close under its row, so it reads as part of that row
 * and not as a row of its own.
 */
@Composable
fun SmallAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .clip(SmallActionShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = RowGap, vertical = TextGap * 2),
        )
    }
}

/**
 * One thing a page can do, as the dock draws it.
 *
 * @property label a word or two beside the icon, and what a screen reader says
 * @property primary true for the one used most, which is drawn filled
 */
class DockAction(val icon: ImageVector, val label: String, val primary: Boolean = false, val onClick: () -> Unit)

private val DockButton: Dp = 52.dp
private val DockItem: Dp = 44.dp
private val DockShadow: Dp = 6.dp
private const val DOCK_TURNS_IN_MILLIS = 180

/** The add sign turned this far reads as a cross, which is what closes the list again. */
private const val OPEN_TURN = 45f

/**
 * What a page can do, behind one round button in the corner under the
 * thumb. Tapping it opens the actions above it, each an icon with its name
 * beside it; tapping one does it and closes the list. Closed, it is one
 * button, so the page under it is not covered and nothing on it competes
 * with the page's own rows.
 *
 * A page with a single action shows that action as the button itself:
 * a list of one would only be a tap more.
 */
@Composable
fun ActionDock(actions: List<DockAction>, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    val leftHand = LocalOneHand.current.hand == Hand.LEFT
    var open by rememberSaveable { mutableStateOf(false) }
    val only = actions.singleOrNull()
    val turn by animateFloatAsState(if (open) OPEN_TURN else 0f, tween(DOCK_TURNS_IN_MILLIS), label = "dock turn")

    Column(
        horizontalAlignment = if (leftHand) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(RowGap),
        modifier = modifier,
    ) {
        if (open && only == null) {
            actions.forEach { action ->
                DockLine(action, leftHand) {
                    open = false
                    action.onClick()
                }
            }
        }
        val label = only?.label ?: stringResource(if (open) R.string.dock_close else R.string.dock_open)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(DockButton)
                .shadow(DockShadow, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(role = Role.Button, onClickLabel = label) { if (only != null) only.onClick() else open = !open },
        ) {
            Icon(
                only?.icon ?: Icons.Filled.Add,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.rotate(turn),
            )
        }
    }
}

/** One action of an open dock: its name on a small card, and its icon on the side of the hand in use. */
@Composable
private fun DockLine(action: DockAction, leftHand: Boolean, onClick: () -> Unit) {
    val name: @Composable () -> Unit = {
        Text(
            action.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier
                .shadow(DockShadow / 2, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = RowGap, vertical = RowGap / 2),
        )
    }
    val icon: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = (DockButton - DockItem) / 2)
                .size(DockItem)
                .shadow(DockShadow / 2, CircleShape)
                .clip(CircleShape)
                .background(if (action.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(action.icon, contentDescription = null, tint = if (action.primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
        modifier = Modifier.clip(PressShape).clickable(role = Role.Button, onClick = onClick),
    ) {
        if (leftHand) {
            icon()
            name()
        } else {
            name()
            icon()
        }
    }
}
