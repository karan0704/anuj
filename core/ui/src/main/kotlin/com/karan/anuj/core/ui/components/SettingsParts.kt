package com.karan.anuj.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow

/*
 * The parts every settings page is built from, after the way Discord lays
 * out its settings: a small grey header, the rows of that group in one
 * rounded card with a thin rule between them, and an optional grey note
 * under the card. Nothing on a settings page opens a sheet to make a
 * choice: the options of a choice are rows of the card, each with a radio
 * button at its end. A ">" row is kept for the few settings that need a
 * page or a picker of their own (a date, a time).
 */

private val InsideCard = ScreenPadding - FieldCardInset
private val RuleStart = ScreenPadding - FieldCardInset
private const val SWITCH_SIZE = 0.85f

/**
 * One group of settings: [title] above, [content] inside one card, [note] under it.
 * Rows inside are separated with [SettingsRule].
 */
@Composable
fun SettingsGroup(title: String?, modifier: Modifier = Modifier, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(bottom = RowGap)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = RowGap, bottom = TextGap),
            )
        }
        Column(Modifier.fillMaxWidth().fieldCard(), content = content)
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = TextGap),
            )
        }
    }
}

/** The thin rule between two rows of one card. */
@Composable
fun SettingsRule() {
    HorizontalDivider(modifier = Modifier.padding(start = RuleStart), color = MaterialTheme.colorScheme.outlineVariant)
}

/** A row's words: the label, and a grey line under it when there is one. */
@Composable
private fun RowWords(label: String, detail: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(TextGap)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The modifier every settings row shares: full width, at least a thumb high, the card's inner margin. */
private fun Modifier.settingsRow(): Modifier = fillMaxWidth().heightIn(min = MinTouchTarget).padding(horizontal = InsideCard, vertical = RowGap)

/**
 * A choice of exactly one, every option shown as a row with a radio button
 * at its end. A tap anywhere on a row takes that option.
 *
 * @param detail an optional grey line under an option, saying what it does
 */
@Composable
fun <T> SettingsRadioRows(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    detail: @Composable (T) -> String? = { null },
) {
    options.forEachIndexed { index, option ->
        if (index > 0) SettingsRule()
        Row(
            modifier = Modifier
                .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
                .settingsRow(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            RowWords(label(option), detail(option), Modifier.weight(1f))
            /** The row handles the tap; the button only shows which is chosen. */
            RadioButton(selected = option == selected, onClick = null)
        }
    }
}

/** Any number of options, each a row with a tick box at its end. */
@Composable
fun <T> SettingsCheckRows(options: List<T>, chosen: Set<T>, label: @Composable (T) -> String, onToggle: (T) -> Unit) {
    options.forEachIndexed { index, option ->
        if (index > 0) SettingsRule()
        Row(
            modifier = Modifier
                .toggleable(value = option in chosen, role = Role.Checkbox, onValueChange = { onToggle(option) })
                .settingsRow(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            RowWords(label(option), null, Modifier.weight(1f))
            Checkbox(checked = option in chosen, onCheckedChange = null)
        }
    }
}

/** A switch at the end of a row, with an optional grey line under the label. */
@Composable
fun SettingsSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit, detail: String? = null) {
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        RowWords(label, detail, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, modifier = Modifier.scale(SWITCH_SIZE))
    }
}

/**
 * A row that opens a page or a picker of its own, with what is set now at
 * its end and a ">" after it. Kept for settings a row of options cannot
 * hold, such as a time or a date.
 */
@Composable
fun SettingsLink(label: String, value: String?, onClick: () -> Unit, detail: String? = null) {
    Row(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        RowWords(label, detail, Modifier.weight(1f))
        if (value != null) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
