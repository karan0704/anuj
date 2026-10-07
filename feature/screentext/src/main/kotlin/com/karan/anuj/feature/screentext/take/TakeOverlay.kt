package com.karan.anuj.feature.screentext.take

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.core.domain.screentext.Box as ScreenBox
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.Corner
import com.karan.anuj.core.domain.screentext.TextWord
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.screentext.R
import com.karan.anuj.feature.screentext.platform.TakeDesk
import kotlin.math.roundToInt

/** How close to a corner a finger must come down to take hold of it: generous, since the corner itself is small. */
private val CornerReach = 44.dp

/** The frame is never made smaller than this on a side, so two corners never end up under one finger. */
private val SmallestFrame = 64.dp
private val CornerArm = 26.dp
private val CornerBend = 14.dp
private val CornerStroke = 5.dp
private val WordRounding = 4.dp

/** A handle is a thin stem down the side of its word and a round knob under it, big enough to see past a thumb. */
private val HandleKnob = 9.dp
private val HandleStem = 2.dp

/** How much of the screen height the frame's lower edge may reach before the panel moves out of its way to the top. */
private const val PANEL_MOVES_UP_AT = 0.7f
private const val SCRIM = 0.55f
private const val NO_PICTURE_BACKGROUND = 0.85f
private const val CHOSEN_FILL = 0.35f
private const val PREVIEW_LINES = 3

/**
 * The frame over another app's screen, and the panel of buttons for the
 * text inside it. It is drawn in the app's own colours and text size, so it
 * looks like the app although it sits over a different one.
 */
@Composable
internal fun TakeOverlay(state: TakeState, desk: TakeDesk, onRun: (ClipAction) -> Unit, onClose: () -> Unit) {
    val settings by remember { desk.settings() }.collectAsStateWithLifecycle(initialValue = null)
    val actions by remember { desk.actions.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val dark = when (settings?.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM, null -> isSystemInDarkTheme()
    }

    AnujTheme(
        darkTheme = dark,
        palette = AnujPalette.named(settings?.colourStyle?.name),
        textScaleFactor = settings?.textScale?.factor ?: 1f,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            FramedScreen(state)
            val panelUp = state.frame.bottom > state.screen.height * PANEL_MOVES_UP_AT
            Box(
                modifier = Modifier
                    .align(if (panelUp) Alignment.TopCenter else Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp),
            ) {
                Panel(
                    state = state,
                    buttons = actions.filter { it.enabled }.mapNotNull { action -> desk.buttons.of(action.kind)?.let { PanelButton(action, it.label, it.icon) } },
                    onRun = onRun,
                    onClose = onClose,
                )
            }
        }
    }
}

/**
 * The picture of the screen with everything outside the frame dimmed, the
 * selected words marked, the four corners to drag, and, once a word has
 * been tapped, the two handles that mark where the selected part ends.
 *
 * The window this is drawn in may start below the status bar, so everything
 * is shifted by where the window really is: the picture then lies exactly
 * over the screen it was taken of, and a finger's position can be compared
 * with the positions of the text.
 */
@Composable
private fun FramedScreen(state: TakeState) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val reach = with(density) { CornerReach.toPx() }
    val smallest = with(density) { SmallestFrame.toPx() }
    val handleDrop = with(density) { HandleKnob.toPx() }
    val accent = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionOnScreen() }
            .pointerInput(Unit) {
                detectTapGestures { at -> state.tapAt(at.x + origin.x, at.y + origin.y) }
            }
            .pointerInput(reach, smallest, handleDrop) {
                detectDragGestures(
                    onDragStart = { at -> state.grab(at.x + origin.x, at.y + origin.y, reach, handleDrop) },
                    onDragEnd = state::release,
                    onDragCancel = state::release,
                ) { change, by ->
                    change.consume()
                    state.drag(by.x, by.y, smallest)
                }
            },
    ) {
        translate(-origin.x, -origin.y) {
            val screen = state.screen
            val picture = state.picture
            if (picture != null) {
                drawImage(picture, dstOffset = IntOffset.Zero, dstSize = IntSize(screen.width.roundToInt(), screen.height.roundToInt()))
            } else {
                drawRect(Color.Black.copy(alpha = NO_PICTURE_BACKGROUND), size = Size(screen.width, screen.height))
            }
            drawScrimAround(state.frame, screen)
            drawChosen(state.chosen, accent)
            drawFrame(state.frame)
            Handle.entries.forEach { handle ->
                state.footOf(handle)?.let { (x, y) -> drawHandle(Offset(x, y), state.chosen.heightAt(handle), accent) }
            }
        }
    }
}

private fun DrawScope.drawScrimAround(frame: ScreenBox, screen: ScreenBox) {
    val scrim = Color.Black.copy(alpha = SCRIM)
    drawRect(scrim, Offset.Zero, Size(screen.width, frame.top))
    drawRect(scrim, Offset(0f, frame.bottom), Size(screen.width, screen.height - frame.bottom))
    drawRect(scrim, Offset(0f, frame.top), Size(frame.left, frame.height))
    drawRect(scrim, Offset(frame.right, frame.top), Size(screen.width - frame.right, frame.height))
}

/** How tall the word a handle stands beside is, which is how long its stem is drawn. */
private fun List<TextWord>.heightAt(handle: Handle): Float =
    (if (handle == Handle.START) firstOrNull() else lastOrNull())?.box?.height ?: 0f

/**
 * The selected words, marked a line at a time: the words of one line that
 * follow each other are covered by one band, so a selection reads as a
 * run of text and not as a row of separate boxes.
 */
private fun DrawScope.drawChosen(chosen: List<TextWord>, accent: Color) {
    val rounding = CornerRadius(WordRounding.toPx())
    chosen.groupBy { it.line }.values.forEach { line ->
        val left = line.minOf { it.box.left }
        val top = line.minOf { it.box.top }
        val right = line.maxOf { it.box.right }
        val bottom = line.maxOf { it.box.bottom }
        drawRoundRect(accent.copy(alpha = CHOSEN_FILL), Offset(left, top), Size(right - left, bottom - top), rounding)
    }
}

/**
 * Four corner marks and nothing between them. Each is two arms that run
 * along the frame's edges and meet in a bend, drawn thick with round ends,
 * so it reads as something to take hold of.
 */
private fun DrawScope.drawFrame(frame: ScreenBox) {
    val arm = CornerArm.toPx()
    val bend = CornerBend.toPx()
    val stroke = Stroke(CornerStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    Corner.entries.forEach { corner ->
        val tip = Offset(if (corner.isLeft) frame.left else frame.right, if (corner.isTop) frame.top else frame.bottom)
        val along = if (corner.isLeft) 1f else -1f
        val down = if (corner.isTop) 1f else -1f
        val mark = Path().apply {
            moveTo(tip.x, tip.y + down * arm)
            lineTo(tip.x, tip.y + down * bend)
            quadraticTo(tip.x, tip.y, tip.x + along * bend, tip.y)
            lineTo(tip.x + along * arm, tip.y)
        }
        drawPath(mark, Color.White, style = stroke)
    }
}

/** @param foot where the stem meets the foot of the text; the knob hangs under it */
private fun DrawScope.drawHandle(foot: Offset, wordHeight: Float, accent: Color) {
    val knob = HandleKnob.toPx()
    drawLine(accent, foot.copy(y = foot.y - wordHeight), foot, HandleStem.toPx())
    drawCircle(accent, knob, foot.copy(y = foot.y + knob))
    drawCircle(Color.White, knob, foot.copy(y = foot.y + knob), style = Stroke(HandleStem.toPx()))
}

/** One button of the panel: the stored row it runs, and how it is drawn. */
internal class PanelButton(
    val action: ClipAction,
    val label: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
private fun Panel(state: TakeState, buttons: List<PanelButton>, onRun: (ClipAction) -> Unit, onClose: () -> Unit) {
    val chosen = state.chosen
    Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        state.said != null -> stringResource(state.said ?: R.string.take_reading)
                        state.reading -> stringResource(R.string.take_reading)
                        !state.shared -> stringResource(R.string.take_nothing_shared)
                        chosen.isEmpty() -> stringResource(R.string.take_no_text)
                        else -> pluralStringResource(R.plurals.take_lines, chosen.size, chosen.size)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = state::frameWholeScreen) { Text(stringResource(R.string.take_all_screen)) }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.take_close))
                }
            }
            Text(
                text = if (chosen.isEmpty()) stringResource(R.string.take_hint) else chosen.joinToString(" ") { it.text },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = PREVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp, bottom = 4.dp),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                buttons.forEach { button ->
                    PanelAction(button, enabled = chosen.isNotEmpty(), onClick = { onRun(button.action) })
                }
            }
        }
    }
}

@Composable
private fun PanelAction(button: PanelButton, enabled: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(button.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(button.label), style = MaterialTheme.typography.labelMedium)
    }
}
