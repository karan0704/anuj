package com.karan.anuj.core.ui.components

import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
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

/** The space between an icon and the words beside it on one key, so the two never touch. */
private val IconToWords: Dp = 4.dp

/**
 * The pad stands on the page like a card on its top side: round corners and
 * a shadow, so it does not melt into the note above it. Its corner is the
 * keys' corner plus the gap between them and its edge, so the two curves
 * run side by side.
 */
private val PadShape = RoundedCornerShape(topStart = KeyCorner + PadSide, topEnd = KeyCorner + PadSide)
private val PadShadow: Dp = 16.dp

/** A held key acts once at once, then again after this wait, as a keyboard's keys do. */
private const val FIRST_REPEAT_MILLIS = 400L

/** Then this often while it stays held: about 16 steps a second. */
private const val REPEAT_EVERY_MILLIS = 60L

/** How small a key gets while pressed. */
private const val PRESSED_SCALE = 0.92f

/** How faint a key with nothing to do is drawn. */
private const val UNUSABLE_ALPHA = 0.38f

/**
 * The screen's undo and redo, handed to the pad so they sit with the other
 * editing keys. [canUndo] and [canRedo] say whether each has anything to do.
 */
class UndoKeys(val canUndo: Boolean, val canRedo: Boolean, val onUndo: () -> Unit, val onRedo: () -> Unit)

/**
 * One editing key: what is drawn on it (an icon, words, or both), what it
 * is called for a screen reader, and what it does. A new key is a new line
 * here and a place in [KeyRows].
 *
 * @property moves true for the four arrows, which are drawn in the stronger colour so the cross they form stands out
 * @property stretches true for a key that moves the cursor; while Select is on, it stretches the selection instead
 * @property repeats true for a key that keeps acting while held: every moving key and both delete keys
 * @property edit what the key does to the text, for the keys that only move or delete; the rest are handled by the pad
 */
private enum class EditKey(
    @StringRes val spoken: Int,
    val icon: ImageVector? = null,
    @StringRes val face: Int? = null,
    val moves: Boolean = false,
    val stretches: Boolean = moves,
    val repeats: Boolean = stretches,
    val edit: ((TextCursor) -> TextCursor)? = null,
) {
    TEXT_START(R.string.key_text_start_name, icon = Icons.Filled.VerticalAlignTop, stretches = true, edit = { it.textStart() }),
    WORD_LEFT(R.string.key_word_left_name, icon = Icons.Filled.KeyboardDoubleArrowLeft, stretches = true, edit = { it.wordLeft() }),
    UP(R.string.key_up_name, icon = Icons.Filled.KeyboardArrowUp, moves = true),
    WORD_RIGHT(R.string.key_word_right_name, icon = Icons.Filled.KeyboardDoubleArrowRight, stretches = true, edit = { it.wordRight() }),
    TEXT_END(R.string.key_text_end_name, icon = Icons.Filled.VerticalAlignBottom, stretches = true, edit = { it.textEnd() }),
    DELETE_CHAR(R.string.key_delete_char_name, icon = Icons.AutoMirrored.Filled.Backspace, repeats = true, edit = { it.deleteChar() }),

    SELECT_ALL(R.string.key_select_all_name, face = R.string.key_select_all),
    LEFT(R.string.key_left_name, icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft, moves = true, edit = { it.left() }),

    /** Fixes the anchor at the cursor, like holding Shift. */
    SELECT(R.string.key_select_name, face = R.string.key_select),
    RIGHT(R.string.key_right_name, icon = Icons.AutoMirrored.Filled.KeyboardArrowRight, moves = true, edit = { it.right() }),
    COPY(R.string.key_copy, face = R.string.key_copy),
    PASTE(R.string.key_paste, face = R.string.key_paste),

    DELETE_WORD(
        R.string.key_delete_word_name,
        icon = Icons.AutoMirrored.Filled.Backspace,
        face = R.string.key_word_mark,
        repeats = true,
        edit = { it.deleteWord() },
    ),
    CUT(R.string.key_cut, face = R.string.key_cut),
    DOWN(R.string.key_down_name, icon = Icons.Filled.KeyboardArrowDown, moves = true),

    /** Takes back the last change, and puts it back again. Shown only where the screen keeps a history. */
    UNDO(R.string.key_undo_name, icon = Icons.AutoMirrored.Filled.Undo),
    REDO(R.string.key_redo_name, icon = Icons.AutoMirrored.Filled.Redo),

    /** Puts the pad away. Shown only where the screen can bring it back. */
    HIDE(R.string.key_hide_name, face = R.string.key_hide),
}

/**
 * Where the keys sit: three rows of six, with the four arrows forming a
 * cross in the third column (up, then left and right either side of
 * Select, then down). The rest of the last row is left for the microphone.
 */
private val KeyRows = listOf(
    listOf(EditKey.TEXT_START, EditKey.WORD_LEFT, EditKey.UP, EditKey.WORD_RIGHT, EditKey.TEXT_END, EditKey.DELETE_CHAR),
    listOf(EditKey.SELECT_ALL, EditKey.LEFT, EditKey.SELECT, EditKey.RIGHT, EditKey.COPY, EditKey.PASTE),
    listOf(EditKey.DELETE_WORD, EditKey.CUT, EditKey.DOWN, EditKey.UNDO, EditKey.REDO, EditKey.HIDE),
)
private const val KEYS_IN_A_ROW = 6

private fun TextFieldValue.cursor() = TextCursor(text, selection.start, selection.end)

private fun TextCursor.asValue() = TextFieldValue(text, TextRange(start, end))

/**
 * A pad of keys for moving through text and changing it without having to
 * place a finger exactly, with the behaviour of a computer keyboard's keys:
 * the arrows, jumps by word and to the start and end of the text, select,
 * cut, copy, paste and delete. It sits just above the keyboard and works on
 * whichever field it is given.
 *
 * * Select works like holding Shift: it fixes an anchor at the cursor, and
 *   every moving key, or a tap in the text, then stretches the selection
 *   from that anchor. Any other key, or typing, ends it.
 * * All selects everything; pressed again, it gives back the cursor that
 *   was there before.
 * * Up and down keep the column they started in through shorter lines.
 * * A moving key or a delete key held down keeps acting.
 *
 * @param onHide puts the pad away; without it the Hide key is not shown
 * @param undo the screen's undo and redo; without it those keys are not shown
 * @param topRow keys of the screen's own put above the pad's rows, made with [PadKey] so they look and feel the same
 * @param corner what goes in the places of the last row no key takes, such as a microphone
 */
@Composable
fun EditKeys(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
    undo: UndoKeys? = null,
    topRow: (@Composable RowScope.() -> Unit)? = null,
    corner: @Composable () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copiedMessage = stringResource(R.string.key_copied)

    /** Where Select was tapped; null while Select is off. */
    var anchor by rememberSaveable { mutableStateOf<Int?>(null) }

    /** The column up and down aim for while they are pressed one after another; null once anything else happens. */
    var goal by remember { mutableStateOf<Int?>(null) }

    /** The cursor before All, given back by pressing All again. */
    var beforeAll by remember { mutableStateOf<TextRange?>(null) }

    /** The value the pad last handed out, so a change made by a tap or by typing can be told from the pad's own. */
    var handedOut by remember { mutableStateOf<TextFieldValue?>(null) }
    var seenText by remember { mutableStateOf(value.text) }
    LaunchedEffect(value) {
        if (value != handedOut) {
            goal = null
            beforeAll = null
        }
        val fixed = anchor
        when {
            fixed == null -> Unit
            value.text != seenText || fixed > value.text.length -> anchor = null
            value.selection.collapsed && value.selection.start != fixed ->
                onChange(value.copy(selection = TextRange(fixed, value.selection.start)))
        }
        seenText = value.text
    }

    val hand: (TextCursor) -> Unit = { cursor ->
        val next = cursor.asValue()
        handedOut = next
        onChange(next)
    }

    /** Before Android 13 the phone says nothing when something is copied, so the pad says it. */
    val copy: (String) -> Unit = { words ->
        clipboard.setText(AnnotatedString(words))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
    }

    val press: (EditKey) -> Unit = press@{ key ->
        val now = value.cursor()
        val fixed = anchor
        if (key != EditKey.UP && key != EditKey.DOWN) goal = null
        if (key != EditKey.SELECT_ALL) beforeAll = null
        if (key == EditKey.UP || key == EditKey.DOWN) {
            val column = goal ?: now.columnOf(if (fixed != null || key == EditKey.DOWN) now.end else now.start)
            goal = column
            val step: (TextCursor) -> TextCursor = { if (key == EditKey.UP) it.up(column) else it.down(column) }
            hand(if (fixed != null) TextCursor(value.text, fixed, now.end).extendedBy(step) else step(now))
            return@press
        }
        val edit = key.edit
        if (fixed != null && key.stretches && edit != null) {
            hand(TextCursor(value.text, fixed, now.end).extendedBy(edit))
            return@press
        }
        if (key != EditKey.SELECT) anchor = null
        when (key) {
            EditKey.SELECT -> anchor = if (fixed == null) now.end else null
            EditKey.HIDE -> onHide?.invoke()
            EditKey.UNDO -> undo?.onUndo?.invoke()
            EditKey.REDO -> undo?.onRedo?.invoke()
            EditKey.SELECT_ALL -> {
                val all = value.text.isNotEmpty() && minOf(now.start, now.end) == 0 && maxOf(now.start, now.end) == value.text.length
                val back = beforeAll
                when {
                    all && back != null -> {
                        beforeAll = null
                        hand(TextCursor(value.text, back.start, back.end))
                    }
                    all -> hand(TextCursor(value.text, value.text.length))
                    else -> {
                        beforeAll = value.selection
                        hand(now.selectAll())
                    }
                }
            }
            EditKey.COPY -> if (now.hasSelection) copy(now.selected)
            EditKey.CUT -> if (now.hasSelection) {
                copy(now.selected)
                hand(now.replaceSelection(""))
            }
            EditKey.PASTE -> clipboard.getText()?.let { hand(now.replaceSelection(it.text)) }
            else -> edit?.let { hand(it(now)) }
        }
    }

    Surface(shape = PadShape, tonalElevation = 3.dp, shadowElevation = PadShadow, modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = PadSide, vertical = KeyGap),
            verticalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            topRow?.let { keys -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap), content = keys) }
            KeyRows.forEachIndexed { index, row ->
                val shown = row.filter {
                    when (it) {
                        EditKey.HIDE -> onHide != null
                        EditKey.UNDO, EditKey.REDO -> undo != null
                        else -> true
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    shown.forEach { key ->
                        val usable = when (key) {
                            EditKey.UNDO -> undo?.canUndo == true
                            EditKey.REDO -> undo?.canRedo == true
                            else -> true
                        }
                        val on = key == EditKey.SELECT && anchor != null
                        KeyFace(
                            icon = key.icon,
                            face = key.face?.let { stringResource(it) },
                            spoken = stringResource(if (on) R.string.key_select_on_name else key.spoken),
                            strong = key.moves,
                            repeats = key.repeats,
                            on = on,
                            usable = usable,
                        ) { press(key) }
                    }
                    if (index == KeyRows.lastIndex && shown.size < KEYS_IN_A_ROW) {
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

/**
 * A key of the screen's own, in the pad's row above its editing keys: the
 * same size, colour, press feedback and feel as every other key.
 *
 * @param on true while what the key turns on is on (bold under the cursor, a checklist): drawn in the strong colour
 */
@Composable
fun RowScope.PadKey(icon: ImageVector, label: String, on: Boolean = false, onPress: () -> Unit) {
    KeyFace(icon = icon, face = null, spoken = label, strong = false, repeats = false, on = on, usable = true, onPress = onPress)
}

/**
 * One key. It acts the moment it is pressed, with a light tap felt in the
 * hand; a key that [repeats] keeps acting while held.
 *
 * @param strong true for the arrows, drawn in the stronger colour so the cross they form stands out
 * @param on true for a key that is on (Select while selecting): it is drawn in the strong colour
 * @param usable false for a key with nothing to do now (Undo with nothing to undo): it is drawn faint and does nothing
 */
@Composable
private fun RowScope.KeyFace(
    icon: ImageVector?,
    face: String?,
    spoken: String,
    strong: Boolean,
    repeats: Boolean,
    on: Boolean,
    usable: Boolean,
    onPress: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val act by rememberUpdatedState {
        if (usable) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPress()
        }
    }

    /** A pressed key shows a ripple and sinks a little, as a keyboard key does, and stays sunk while it repeats. */
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "key press")
    Surface(
        shape = KeyShape,
        color = when {
            on -> MaterialTheme.colorScheme.primary
            strong -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier
            .weight(1f)
            .height(KeyHeight)
            .graphicsLayer {
                scaleX = sink
                scaleY = sink
                alpha = if (usable) 1f else UNUSABLE_ALPHA
            }
            .clip(KeyShape)
            .indication(presses, ripple())
            .pointerInput(repeats) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val press = PressInteraction.Press(down.position)
                    presses.tryEmit(press)
                    act()
                    if (!repeats) {
                        val up = waitForUpOrCancellation()
                        presses.tryEmit(if (up != null) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                        return@awaitEachGesture
                    }
                    var wait = FIRST_REPEAT_MILLIS
                    while (withTimeoutOrNull(wait) { waitForUpOrCancellation(); true } == null) {
                        act()
                        wait = REPEAT_EVERY_MILLIS
                    }
                    presses.tryEmit(PressInteraction.Release(press))
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = spoken
                onClick {
                    act()
                    true
                }
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(IconToWords, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null) }
            face?.let {
                Text(
                    it,
                    style = if (icon != null) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}
