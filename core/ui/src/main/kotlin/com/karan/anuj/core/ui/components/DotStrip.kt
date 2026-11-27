package com.karan.anuj.core.ui.components

import androidx.compose.ui.graphics.Brush
import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A strip holds this many dots at most, so each keeps a touch target a thumb can hit. */
const val MOST_DOTS_ON_A_STRIP = 6

private val DotArea = 32.dp
private val DotChosen = 20.dp
private val DotOther = 12.dp
private val StripLine = 2.dp

/**
 * One value picked from a few that have an order (smaller to larger, shorter
 * to longer): a line with a dot for each, its name under it. The chosen dot
 * is the large one.
 *
 * Choices without an order, and lists where several can be on at once, stay
 * chips ([PickOne], [PickSeveral]).
 *
 * @param options in order, at most [MOST_DOTS_ON_A_STRIP]
 */
@Composable
fun <T> DotStrip(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .drawBehind {
                /** The line runs from the first dot's centre to the last one's, at the dots' height. */
                val halfCell = size.width / options.size / 2
                val y = DotArea.toPx() / 2
                drawLine(lineColor, Offset(halfCell, y), Offset(size.width - halfCell, y), strokeWidth = StripLine.toPx())
            },
    ) {
        options.forEach { option ->
            val chosen = option == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchTarget)
                    .clip(PressShape)
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(option) }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.height(DotArea), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(if (chosen) DotChosen else DotOther)
                            .background(
                                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            ),
                    )
                }
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

private val SwatchSize = 36.dp
private val SwatchRing = 3.dp

/**
 * One set of colours picked by its colour: a dot for each, drawn in the
 * set's [swatch] (a gradient or a plain colour), with the name of the chosen
 * one underneath. A dot says its name to a screen reader.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ColourDots(
    options: List<T>,
    selected: T,
    swatch: (T) -> Brush,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
            verticalArrangement = Arrangement.spacedBy(ChipSpacing),
        ) {
            options.forEach { option ->
                val chosen = option == selected
                val name = label(option)
                Box(
                    modifier = Modifier
                        .size(MinTouchTarget)
                        .clip(CircleShape)
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(option) })
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(SwatchSize)
                            .then(if (chosen) Modifier.border(SwatchRing, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .padding(if (chosen) SwatchRing * 2 else 0.dp)
                            .background(swatch(option), CircleShape),
                    )
                }
            }
        }
        Text(
            text = label(selected),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
