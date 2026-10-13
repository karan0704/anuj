package com.karan.anuj.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    enabled: Boolean = true,
) {
    OnThumbSide(modifier) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.defaultMinSize(minWidth = ButtonNarrowest, minHeight = ButtonHeight),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The quieter alternative next to a [PrimaryButton], such as "Not now". */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnThumbSide(modifier) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minWidth = ButtonNarrowest, minHeight = ButtonHeight),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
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
 * @property label a word or two under the icon, and what a screen reader says
 * @property primary true for the one used most, which is drawn filled
 */
class DockAction(val icon: ImageVector, val label: String, val primary: Boolean = false, val onClick: () -> Unit)

private val DockShape = RoundedCornerShape(28.dp)
private val DockButton: Dp = 44.dp
private val DockShadow: Dp = 6.dp

/**
 * What a page can do, as a short row of round icon buttons that floats over
 * the page. The page puts it in the bottom corner on the side of the hand
 * in use, so every action is under the thumb wherever the page is scrolled
 * to, and none of them takes a line of the page for itself.
 */
@Composable
fun ActionDock(actions: List<DockAction>, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(TextGap * 2),
        modifier = modifier
            .shadow(DockShadow, DockShape)
            .clip(DockShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, DockShape)
            .padding(horizontal = ChipSpacing, vertical = TextGap * 3),
    ) {
        actions.forEach { action ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TextGap),
                modifier = Modifier
                    .clip(RoundedCornerShape(DockButton / 2))
                    .clickable(role = Role.Button, onClick = action.onClick)
                    .padding(horizontal = ChipSpacing, vertical = TextGap)
                    .defaultMinSize(minWidth = DockButton),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(DockButton)
                        .clip(CircleShape)
                        .background(if (action.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(action.icon, contentDescription = null, tint = if (action.primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(action.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
