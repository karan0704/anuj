package com.karan.anuj.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The smallest height of anything meant to be tapped, sized for a thumb. */
val MinTouchTarget: Dp = 56.dp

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
