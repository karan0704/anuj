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
private val KeyShape = RoundedCornerShape(10.dp)

/**
 * One editing key: what is printed on it, what it is called for a screen
 * reader, and what it does to the text. A new key is a new line here and a
 * place in [KeyRows].
 *
 * @property moves true for the four arrows, which are drawn in the stronger colour so the cross they form stands out
 */
private enum class EditKey(
    @StringRes val face: Int,
    @StringRes val spoken: Int,
    val moves: Boolean = false,
    val press: (TextCursor, ClipboardManager) -> TextCursor,
) {
    LINE_START(R.string.key_line_start, R.string.key_line_start_name, press = { text, _ -> text.lineStart() }),
    WORD_LEFT(R.string.key_word_left, R.string.key_word_left_name, press = { text, _ -> text.wordLeft() }),
    UP(R.string.key_up, R.string.key_up_name, moves = true, press = { text, _ -> text.up() }),
    WORD_RIGHT(R.string.key_word_right, R.string.key_word_right_name, press = { text, _ -> text.wordRight() }),
    LINE_END(R.string.key_line_end, R.string.key_line_end_name, press = { text, _ -> text.lineEnd() }),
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
}

/**
 * Where the keys sit: three rows of five, with the four arrows forming a
 * cross in the middle (up, then left and right either side of "Word", then
 * down). The last place of the last row is left for the microphone.
 */
private val KeyRows = listOf(
    listOf(EditKey.LINE_START, EditKey.WORD_LEFT, EditKey.UP, EditKey.WORD_RIGHT, EditKey.LINE_END),
    listOf(EditKey.SELECT_ALL, EditKey.LEFT, EditKey.SELECT_WORD, EditKey.RIGHT, EditKey.COPY),
    listOf(EditKey.DELETE_WORD, EditKey.DELETE_CHAR, EditKey.DOWN, EditKey.PASTE),
)

private fun TextFieldValue.cursor() = TextCursor(text, selection.start, selection.end)

private fun TextCursor.asValue() = TextFieldValue(text, TextRange(start, end))

/**
 * A pad of keys for moving through text and changing it without having to
 * place a finger exactly: the four arrows, jumps by word and to the ends of
 * the line, selecting, copying, pasting and deleting. It sits just above
 * the keyboard and works on whichever field it is given.
 *
 * @param corner what goes in the last place of the pad, such as a microphone
 */
@Composable
fun EditKeys(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    corner: @Composable () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    Surface(tonalElevation = 3.dp, modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = KeyGap),
            verticalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            KeyRows.forEachIndexed { index, row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    row.forEach { key -> Key(key) { onChange(key.press(value.cursor(), clipboard).asValue()) } }
                    if (index == KeyRows.lastIndex) {
                        Box(modifier = Modifier.weight(1f).height(KeyHeight), contentAlignment = Alignment.Center) { corner() }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Key(key: EditKey, onClick: () -> Unit) {
    val spoken = stringResource(key.spoken)
    Surface(
        shape = KeyShape,
        color = if (key.moves) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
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
