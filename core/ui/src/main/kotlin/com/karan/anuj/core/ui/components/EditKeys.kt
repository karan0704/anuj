package com.karan.anuj.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.ui.R

private val KeyHeight: Dp = 44.dp
private val KeyGap: Dp = 6.dp
private val KeyCorner: Dp = 10.dp
private val KeyShape = RoundedCornerShape(KeyCorner)
private val PadSide: Dp = 8.dp

/**
 * The pad stands on the page like a card on its top side: round corners and
 * a shadow, so it does not melt into the note above it. Its corner is the
 * keys' corner plus the gap between them and its edge, so the two curves
 * run side by side.
 */
private val PadShape = RoundedCornerShape(topStart = KeyCorner + PadSide, topEnd = KeyCorner + PadSide)
private val PadShadow: Dp = 16.dp

/**
 * One editing key: what is printed on it, what it is called for a screen
 * reader, and what it does to the text. A new key is a new line here and a
 * place in [KeyRows].
 *
 * @property moves true for the four arrows, which are drawn in the stronger colour so the cross they form stands out
 * @property stretches true for a key that moves the cursor; while Select is on, it stretches the selection instead
 */
private enum class EditKey(
    @StringRes val face: Int,
    @StringRes val spoken: Int,
    val moves: Boolean = false,
    val stretches: Boolean = moves,
    val press: (TextCursor, ClipboardManager) -> TextCursor,
) {
    LINE_START(R.string.key_line_start, R.string.key_line_start_name, stretches = true, press = { text, _ -> text.lineStart() }),
    WORD_LEFT(R.string.key_word_left, R.string.key_word_left_name, stretches = true, press = { text, _ -> text.wordLeft() }),
    UP(R.string.key_up, R.string.key_up_name, moves = true, press = { text, _ -> text.up() }),
    WORD_RIGHT(R.string.key_word_right, R.string.key_word_right_name, stretches = true, press = { text, _ -> text.wordRight() }),
    LINE_END(R.string.key_line_end, R.string.key_line_end_name, stretches = true, press = { text, _ -> text.lineEnd() }),
    SELECT_ALL(R.string.key_select_all, R.string.key_select_all, press = { text, _ -> text.selectAll() }),
    LEFT(R.string.key_left, R.string.key_left_name, moves = true, press = { text, _ -> text.left() }),
    SELECT_WORD(R.string.key_select_word, R.string.key_select_word, press = { text, _ -> text.selectWord() }),
    RIGHT(R.string.key_right, R.string.key_right_name, moves = true, press = { text, _ -> text.right() }),
    COPY(
        R.string.key_copy,
        R.string.key_copy,
        press = { text, clipboard ->
            if (text.hasSelection) clipboard.setText(AnnotatedString(text.selected))
            text
        },
    ),
    DELETE_WORD(R.string.key_delete_word, R.string.key_delete_word_name, press = { text, _ -> text.deleteWord() }),
    DELETE_CHAR(R.string.key_delete_char, R.string.key_delete_char_name, press = { text, _ -> text.deleteChar() }),
    DOWN(R.string.key_down, R.string.key_down_name, moves = true, press = { text, _ -> text.down() }),
    PASTE(
        R.string.key_paste,
        R.string.key_paste,
        press = { text, clipboard -> clipboard.getText()?.let { text.replaceSelection(it.text) } ?: text },
    ),

    /** Fixes the anchor at the cursor. The pad handles it itself, since it changes the pad and not the text. */
    SELECT(R.string.key_select, R.string.key_select_name, press = { text, _ -> text }),

    /** Puts the pad away. Shown only where the screen can bring it back. */
    HIDE(R.string.key_hide, R.string.key_hide_name, press = { text, _ -> text }),
}

/**
 * Where the keys sit: three rows of six, with the four arrows forming a
 * cross in the third column (up, then left and right either side of
 * "Word", then down). The rest of the last row is left for the microphone.
 */
private val KeyRows = listOf(
    listOf(EditKey.LINE_START, EditKey.WORD_LEFT, EditKey.UP, EditKey.WORD_RIGHT, EditKey.LINE_END, EditKey.DELETE_CHAR),
    listOf(EditKey.SELECT_ALL, EditKey.LEFT, EditKey.SELECT_WORD, EditKey.RIGHT, EditKey.COPY, EditKey.PASTE),
    listOf(EditKey.DELETE_WORD, EditKey.SELECT, EditKey.DOWN, EditKey.HIDE),
)
private const val KEYS_IN_A_ROW = 6

private fun TextFieldValue.cursor() = TextCursor(text, selection.start, selection.end)

private fun TextCursor.asValue() = TextFieldValue(text, TextRange(start, end))

/**
 * A pad of keys for moving through text and changing it without having to
 * place a finger exactly: the four arrows, jumps by word and to the ends of
 * the line, selecting, copying, pasting and deleting. It sits just above
 * the keyboard and works on whichever field it is given.
 *
 * Select works like holding Shift: it fixes an anchor at the cursor, and
 * from then on every moving key, and a tap in the text, stretches the
 * selection from that anchor. Any other key, or typing, ends it.
 *
 * @param onHide puts the pad away; without it the Hide key is not shown
 * @param corner what goes in the last place of the pad, such as a microphone
 */
@Composable
fun EditKeys(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
    corner: @Composable () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current

    /** Where Select was tapped; null while Select is off. */
    var anchor by rememberSaveable { mutableStateOf<Int?>(null) }

    /** The text as the pad last saw it, so a tap that only moves the cursor can be told from typing. */
    var seenText by remember { mutableStateOf(value.text) }
    LaunchedEffect(value) {
        val fixed = anchor
        when {
            fixed == null -> Unit
            value.text != seenText || fixed > value.text.length -> anchor = null
            value.selection.collapsed && value.selection.start != fixed ->
                onChange(value.copy(selection = TextRange(fixed, value.selection.start)))
        }
        seenText = value.text
    }

    val press: (EditKey) -> Unit = { key ->
        val fixed = anchor
        when {
            key == EditKey.SELECT -> anchor = if (fixed == null) value.selection.end else null
            key == EditKey.HIDE -> {
                anchor = null
                onHide?.invoke()
            }
            fixed != null && key.stretches ->
                onChange(TextCursor(value.text, fixed, value.selection.end).extendedBy { key.press(it, clipboard) }.asValue())
            else -> {
                anchor = null
                onChange(key.press(value.cursor(), clipboard).asValue())
            }
        }
    }

    Surface(shape = PadShape, tonalElevation = 3.dp, shadowElevation = PadShadow, modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = PadSide, vertical = KeyGap),
            verticalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            KeyRows.forEachIndexed { index, row ->
                val shown = row.filter { it != EditKey.HIDE || onHide != null }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    shown.forEach { key -> Key(key, on = key == EditKey.SELECT && anchor != null) { press(key) } }
                    if (index == KeyRows.lastIndex) {
                        Box(
                            modifier = Modifier.weight((KEYS_IN_A_ROW - shown.size).toFloat()).height(KeyHeight),
                            contentAlignment = Alignment.Center,
                        ) { corner() }
                    }
                }
            }
        }
    }
}

/** @param on true for the Select key while it is on: it is drawn in the strong colour, so it is seen that moving now selects */
@Composable
private fun RowScope.Key(key: EditKey, on: Boolean, onClick: () -> Unit) {
    val spoken = stringResource(if (on) R.string.key_select_on_name else key.spoken)
    Surface(
        shape = KeyShape,
        color = when {
            on -> MaterialTheme.colorScheme.primary
            key.moves -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier
            .weight(1f)
            .height(KeyHeight)
            .clip(KeyShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                stringResource(key.face),
                style = if (key.moves) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}
