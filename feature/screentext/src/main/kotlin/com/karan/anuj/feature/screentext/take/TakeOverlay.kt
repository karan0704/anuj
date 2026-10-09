package com.karan.anuj.feature.screentext.take

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.core.domain.screentext.Box as ScreenBox
import com.karan.anuj.core.domain.screentext.ClipAction
import com.karan.anuj.core.domain.screentext.Corner
import com.karan.anuj.core.domain.screentext.TextWord
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.core.ui.theme.AnujTheme
import com.karan.anuj.feature.screentext.R
import com.karan.anuj.feature.screentext.platform.TakeDesk
import kotlin.math.roundToInt

/** How close to a corner or a handle a finger must come down to take hold of it: generous, since both are small. */
private val GrabReach = 44.dp

/** A drawn box that is being reshaped is never made smaller than this on a side, so two corners never end up under one finger. */
private val SmallestBox = 48.dp
private val CornerArm = 24.dp
private val CornerBend = 14.dp
private val CornerStroke = 4.dp
private val WordRounding = 4.dp

/** A handle is a thin stem down the side of its word and a round knob under it, big enough to see past a thumb. */
private val HandleKnob = 9.dp
private val HandleStem = 2.dp

/** The menu is kept this far from the selection, and from the edges of the screen. */
private val MenuGap = 12.dp
private val MenuButton = 48.dp

/** How dark the picture goes: lightly all over while nothing is boxed, and more outside a drawn box. */
private const val SCRIM_LIGHT = 0.5f
private const val SCRIM_OUTSIDE_BOX = 0.65f
private const val NO_PICTURE_BACKGROUND = 0.85f
private const val CHOSEN_FILL = 0.4f

/**
 * What is drawn over another app's screen: its picture, the selection on
 * it, a small menu beside the selection, and a note at the foot. It is in
 * the app's own colours and text size, so it looks like the app although it
 * sits over a different one.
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

    /** Where this window's top left corner is on the screen; the window may start below the status bar. */
    var origin by remember { mutableStateOf(Offset.Zero) }

    AnujTheme(
        darkTheme = dark,
        palette = AnujPalette.named(settings?.colourStyle?.name),
        textScaleFactor = settings?.textScale?.factor ?: 1f,
    ) {
        Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }) {
            MarkedScreen(state, origin)
            SelectionMenu(
                state = state,
                origin = origin,
                buttons = actions.filter { it.enabled }.mapNotNull { action ->
                    desk.buttons.of(action.kind)?.let { MenuItem(stringResource(it.label), it.icon) { onRun(action) } }
                },
            )
            Foot(state = state, onClose = onClose, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/**
 * The picture of the screen and everything marked on it. Everything is
 * shifted by where the window really is, so the picture lies exactly over
 * the screen it was taken of and a finger's position can be compared with
 * the positions of the words.
 */
@Composable
private fun MarkedScreen(state: TakeState, origin: Offset) {
    val density = LocalDensity.current
    val reach = with(density) { GrabReach.toPx() }
    val smallest = with(density) { SmallestBox.toPx() }
    val handleDrop = with(density) { HandleKnob.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    val boxed = state.picked is Picked.Framed
    val outside by animateFloatAsState(if (boxed) SCRIM_OUTSIDE_BOX else SCRIM_LIGHT, label = "scrim")
    val currentOrigin by rememberUpdatedState(origin)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { at -> state.tapAt(at.x + currentOrigin.x, at.y + currentOrigin.y) }
            }
            .pointerInput(reach, smallest, handleDrop) {
                detectDragGestures(
                    onDragStart = { at -> state.grab(at.x + currentOrigin.x, at.y + currentOrigin.y, reach, handleDrop) },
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
            val box = (state.picked as? Picked.Framed)?.box
            drawScrim(screen, clear = box, darkness = outside)
            drawChosen(state.chosen, accent)
            if (box != null) drawCorners(box)
            Handle.entries.forEach { handle ->
                state.footOf(handle)?.let { (x, y) -> drawHandle(Offset(x, y), state.heightAt(handle), accent) }
            }
        }
    }
}

/** Darkens the whole picture, or all of it but [clear] when a box has been drawn. */
private fun DrawScope.drawScrim(screen: ScreenBox, clear: ScreenBox?, darkness: Float) {
    val scrim = Color.Black.copy(alpha = darkness)
    if (clear == null) {
        drawRect(scrim, Offset.Zero, Size(screen.width, screen.height))
        return
    }
    drawRect(scrim, Offset.Zero, Size(screen.width, clear.top))
    drawRect(scrim, Offset(0f, clear.bottom), Size(screen.width, screen.height - clear.bottom))
    drawRect(scrim, Offset(0f, clear.top), Size(clear.left, clear.height))
    drawRect(scrim, Offset(clear.right, clear.top), Size(screen.width - clear.right, clear.height))
}

/**
 * The selected words, marked a line at a time: the words of one line are
 * covered by one band, so a selection reads as a run of text and not as a
 * row of separate boxes.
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
 * along the box's edges and meet in a bend, drawn thick with round ends, so
 * it reads as something to take hold of. On a small box the arms shorten so
 * that two marks never run into each other.
 */
private fun DrawScope.drawCorners(box: ScreenBox) {
    val arm = minOf(CornerArm.toPx(), box.width / 2, box.height / 2)
    val bend = minOf(CornerBend.toPx(), arm)
    val stroke = Stroke(CornerStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    Corner.entries.forEach { corner ->
        val tip = Offset(if (corner.isLeft) box.left else box.right, if (corner.isTop) box.top else box.bottom)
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

/** One button of the small menu. */
private class MenuItem(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * The small menu that appears beside the selection: just above it, or just
 * under it when there is no room above. It steps aside while a finger is
 * moving the selection, and comes back where the selection ends up.
 */
@Composable
private fun SelectionMenu(state: TakeState, origin: Offset, buttons: List<MenuItem>) {
    val density = LocalDensity.current
    val gap = with(density) { MenuGap.toPx() }
    val underHandles = with(density) { (HandleKnob * 2 + MenuGap).toPx() }
    var size by remember { mutableStateOf(IntSize.Zero) }

    /** The last place the menu had, kept so it fades out where it was and not at the corner of the screen. */
    var place by remember { mutableStateOf(IntOffset.Zero) }

    val bounds = state.selectionBounds
    val shown = bounds != null && state.chosen.isNotEmpty() && !state.dragging
    if (bounds != null && size != IntSize.Zero) {
        val screen = state.screen
        val x = ((bounds.left + bounds.right - size.width) / 2).coerceIn(gap, (screen.width - size.width - gap).coerceAtLeast(gap))
        val above = bounds.top - size.height - gap
        val below = bounds.bottom + underHandles
        val fitsBelow = below + size.height <= screen.height - gap
        val y = when {
            above >= origin.y + gap -> above
            fitsBelow -> below
            else -> (bounds.top + gap).coerceAtLeast(origin.y + gap)
        }
        place = IntOffset((x - origin.x).roundToInt(), (y - origin.y).roundToInt())
    }

    Box(modifier = Modifier.offset { place }.onSizeChanged { size = it }) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn() + scaleIn(spring(dampingRatio = 0.7f), initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
        ) {
            Surface(shape = RoundedCornerShape(MenuButton / 2), tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Row(modifier = Modifier.padding(horizontal = 6.dp)) {
                    buttons.forEach { button -> MenuButton(button) }
                }
            }
        }
    }
}

@Composable
private fun MenuButton(button: MenuItem) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(width = MenuButton + 8.dp, height = MenuButton)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = button.onClick),
    ) {
        Icon(button.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(button.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/**
 * The foot of the screen: one short line saying what to do or what just
 * happened, "All" to take every word on the screen, and the way out.
 */
@Composable
private fun Foot(state: TakeState, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val said = state.said
    val note = when {
        said != null -> stringResource(said)
        state.reading -> stringResource(R.string.take_reading)
        !state.shared -> stringResource(R.string.take_nothing_shared)
        state.picked is Picked.Nothing -> stringResource(R.string.take_hint)
        state.chosen.isEmpty() -> stringResource(R.string.take_no_text)
        else -> null
    }
    Row(
        modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = note != null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.weight(1f, fill = false)) {
            /** Kept while fading out, so the pill does not go blank before it has gone. */
            var lastNote by remember { mutableStateOf("") }
            if (note != null) lastNote = note
            FootPill {
                Text(lastNote, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
        FootPill(onClick = state::pickEverything) {
            Text(stringResource(R.string.take_all_screen), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }
        FootPill(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.take_close), modifier = Modifier.padding(10.dp).size(20.dp))
        }
    }
}

@Composable
private fun FootPill(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        modifier = if (onClick != null) Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick) else Modifier,
        content = content,
    )
}
