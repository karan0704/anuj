package com.karan.anuj.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.note.TextCursor
import com.karan.anuj.core.ui.R

/**
 * One editing key: what is printed on it, what it is called for a screen
 * reader, and what it does to the text. A new key is a new line here.
 */
private enum class EditKey(@StringRes val face: Int, @StringRes val spoken: Int, val press: (TextCursor) -> TextCursor) {
    LINE_START(R.string.key_line_start, R.string.key_line_start_name, TextCursor::lineStart),
    WORD_LEFT(R.string.key_word_left, R.string.key_word_left_name, TextCursor::wordLeft),
    LEFT(R.string.key_left, R.string.key_left_name, TextCursor::left),
    RIGHT(R.string.key_right, R.string.key_right_name, TextCursor::right),
    WORD_RIGHT(R.string.key_word_right, R.string.key_word_right_name, TextCursor::wordRight),
    LINE_END(R.string.key_line_end, R.string.key_line_end_name, TextCursor::lineEnd),
    SELECT_WORD(R.string.key_select_word, R.string.key_select_word, TextCursor::selectWord),
    SELECT_ALL(R.string.key_select_all, R.string.key_select_all, TextCursor::selectAll),
    DELETE_CHAR(R.string.key_delete_char, R.string.key_delete_char_name, TextCursor::deleteChar),
    DELETE_WORD(R.string.key_delete_word, R.string.key_delete_word_name, TextCursor::deleteWord),
}

private fun TextFieldValue.cursor() = TextCursor(text, selection.start, selection.end)

private fun TextCursor.asValue() = TextFieldValue(text, TextRange(start, end))

/**
 * A strip of keys for moving through text and changing it without having to
 * place a finger exactly: by character, by word, to the ends of the line,
 * selecting, copying, pasting and deleting. It sits just above the keyboard
 * and scrolls sideways.
 *
 * @param extra more keys at the start of the strip, such as a microphone
 */
@Composable
fun EditKeys(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    Surface(tonalElevation = 3.dp, modifier = modifier) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            extra()
            EditKey.entries.forEach { key ->
                Key(stringResource(key.face), stringResource(key.spoken)) { onChange(key.press(value.cursor()).asValue()) }
            }
            val copyLabel = stringResource(R.string.key_copy)
            Key(copyLabel, copyLabel) {
                val cursor = value.cursor()
                if (cursor.hasSelection) clipboard.setText(AnnotatedString(cursor.selected))
            }
            val pasteLabel = stringResource(R.string.key_paste)
            Key(pasteLabel, pasteLabel) {
                clipboard.getText()?.let { onChange(value.cursor().replaceSelection(it.text).asValue()) }
            }
        }
    }
}

@Composable
private fun Key(face: String, name: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 40.dp).padding(horizontal = 10.dp)) {
            Text(face, style = MaterialTheme.typography.labelLarge)
        }
    }
}
