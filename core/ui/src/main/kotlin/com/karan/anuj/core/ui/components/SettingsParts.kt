package com.karan.anuj.core.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.karan.anuj.core.ui.theme.accentColour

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

/** A list with more options than this scrolls inside its card instead of making the page very long. */
private const val LONG_LIST = 6

/** How tall a long list's window is: five and a half rows, so the half row shows there is more below. */
private val LongListHeight = MinTouchTarget * 5.5f

/**
 * The rows of one list. A long one sits in a window of its own that scrolls
 * inside the card with the same glide as the app's lists; the page scrolls
 * on once the list reaches its end.
 */
@Composable
private fun ListRows(count: Int, content: @Composable ColumnScope.() -> Unit) {
    if (count <= LONG_LIST) {
        Column(content = content)
    } else {
        Column(Modifier.heightIn(max = LongListHeight).glideScroll(), content = content)
    }
}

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

/**
 * The thin rule between two rows of one card.
 *
 * @param underIcon true between rows that start with an [IconBadge]: the rule then starts where their words start
 */
@Composable
fun SettingsRule(underIcon: Boolean = false) {
    HorizontalDivider(
        modifier = Modifier.padding(start = if (underIcon) RuleStart + BadgeSize + RowGap else RuleStart),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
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
    ListRows(options.size) {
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
}

/** Any number of options, each a row with a tick box at its end. */
@Composable
fun <T> SettingsCheckRows(options: List<T>, chosen: Set<T>, label: @Composable (T) -> String, onToggle: (T) -> Unit) {
    ListRows(options.size) {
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
}

/** A switch at the end of a row, with an optional grey line under the label and an [icon] before it, as on [SettingsLink]. */
@Composable
fun SettingsSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit, detail: String? = null, icon: ImageVector? = null) {
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = accentColour())
        RowWords(label, detail, Modifier.weight(1f))
        AnujSwitch(checked = checked)
    }
}

/**
 * A row that opens a page or a picker of its own, with what is set now at
 * its end and a ">" after it, and an [icon] before the label when one helps
 * tell rows apart. Kept for settings a row of options cannot
 * hold, such as a time or a date.
 *
 * @param leading drawn in place of [icon] when the picture is not an icon (an app's own icon)
 */
@Composable
fun SettingsLink(
    label: String,
    value: String?,
    onClick: () -> Unit,
    detail: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        when {
            leading != null -> leading()
            icon != null -> Icon(icon, contentDescription = null, tint = accentColour())
        }
        RowWords(label, detail, Modifier.weight(1f))
        /** The value takes only its own width (at most a set share), so the arrow always stands at the row's end, in line with every other row. */
        if (value != null) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = accentColour(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = LinkValueWidest),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A line that states a fact and changes nothing, such as one point of the
 * privacy promise: an icon in the page's colour, the words, a grey line under.
 */
@Composable
fun SettingsFact(label: String, icon: ImageVector, detail: String? = null) {
    Row(
        modifier = Modifier.settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        Icon(icon, contentDescription = null, tint = accentColour())
        RowWords(label, detail, Modifier.weight(1f))
    }
}

/** The widest a link row's value may be, so the row's name keeps the room. */
private val LinkValueWidest = 140.dp
