package com.karan.anuj.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

/*
 * The guided tour, after the standard "feature discovery" pattern of
 * Google's apps and Discord's onboarding: the screen dims, a rounded hole
 * opens over the control being explained and springs to the next one, a
 * ring pulses round it, and a tip card bounces in with what it does. A
 * small cat on the card hops at each step, and a burst of confetti ends
 * the tour.
 */

/**
 * One stop of a tour.
 *
 * @property target the key a control was marked with ([tourTarget]); null shows the card alone, in the middle
 * @property place where the app must go before this stop (a tab, a screen); handed to the app, which knows its routes
 * @property waitFor an action the user does on the real control (see [TourEvents]); the tour moves on when the app
 *   reports it, and taps inside the highlight reach the control. Null: the card's Next moves on
 * @property picture drawn on the card above the words, for something that cannot be pointed at on the screen
 */
class TourStep(
    val title: String,
    val body: String,
    val target: String? = null,
    val place: String? = null,
    val waitFor: String? = null,
    val picture: (@Composable () -> Unit)? = null,
)

/**
 * A tour: its stops, in order.
 *
 * @property practice the name of a practice item the tour has the user make (a task, a place); the add sheets
 *   start with it typed in, and the item's row is marked so the tour can point at it
 */
class Tour(val steps: List<TourStep>, val practice: String? = null)

/** The actions a tour can wait for; the screens report them with [TourState.report]. */
object TourEvents {
    const val ADD_OPENED = "add.opened"
    const val TASK_CHOSEN = "task.chosen"
    const val NOTE_OPENED = "note.opened"
    const val WHEN_SET = "when.set"
    const val PRIORITY_SET = "priority.set"
    const val TASK_ADDED = "task.added"
    const val TASK_DONE = "task.done"
    const val TRACK_SHEET = "track.sheet"
    const val TRACK_ADDED = "track.added"
    const val PLACE_SHEET = "place.sheet"
    const val PLACE_SAVED = "place.saved"
}

/** The keys the shared screens mark their controls with, so tours in the app can point at them. */
object TourTargets {
    const val ADD = "add"
    const val ADD_TASK = "add.task"
    const val ADD_NOTE = "add.note"
    const val QUICK_NAME = "quick.name"
    const val QUICK_TIME = "quick.time"
    const val QUICK_PRIORITY = "quick.priority"
    const val QUICK_ADD = "quick.add"
    const val PRACTICE_TICK = "practice.tick"
    const val DOCK = "dock"
    const val TRACK_AMOUNT = "track.amount"
    const val TRACK_FIELD = "track.field"
    const val TRACK_SAVE = "track.save"
    const val PLACE_SAVE = "place.save"
}

/** The words of the tip card, in the user's language; handed in by the app. */
class TourLabels(
    val next: String,
    val done: String,
    val back: String,
    val notNow: String,
    val skip: String,
    val tapIt: String,
    val stepOf: (Int, Int) -> String,
)

/** Where a marked control is: the window (layer) it is drawn in, and its bounds in that window. */
internal class TourSpot(val layer: Int, val bounds: Rect)

/**
 * The tour under way, if any, and where every marked control is on the
 * screen. The app's window is layer 0; every bottom sheet is a window of
 * its own and a layer above it, so the tour draws in whichever is on top.
 */
@Stable
class TourState {
    internal val targets = mutableStateMapOf<String, TourSpot>()
    internal val layers = mutableStateListOf(0)
    private var nextLayer = 1
    internal var labels by mutableStateOf<TourLabels?>(null)

    var tour by mutableStateOf<Tour?>(null)
        private set
    var index by mutableIntStateOf(0)
        private set

    /** Counts the tours finished, so each finish sets off the confetti once. */
    var finished by mutableIntStateOf(0)
        private set

    /** The practice item's name while its tour runs; null otherwise. */
    val practice: String? get() = tour?.practice

    fun start(tour: Tour) {
        this.tour = tour
        index = 0
    }

    fun next() {
        val running = tour ?: return
        if (index < running.steps.lastIndex) {
            index++
        } else {
            tour = null
            finished++
        }
    }

    /**
     * One stop back, or further: a stop whose control was in a sheet that has
     * since closed cannot be shown again, so Back goes on to the last stop
     * that can (one that opens its own screen, points at nothing, or whose
     * control is still on the screen), which brings that screen back.
     */
    fun back() {
        val running = tour ?: return
        var to = index - 1
        while (to > 0) {
            val stop = running.steps[to]
            if (stop.target == null || stop.place != null || targets.containsKey(stop.target)) break
            to--
        }
        if (to >= 0) index = to
    }

    fun stop() {
        tour = null
    }

    /** An action happened on a real control; the stop waiting for it moves on. */
    fun report(event: String) {
        val running = tour ?: return
        if (running.steps.getOrNull(index)?.waitFor == event) next()
    }

    internal fun openLayer(): Int = nextLayer++.also { layers.add(it) }

    internal fun closeLayer(layer: Int) {
        layers.remove(layer)
        targets.entries.removeAll { it.value.layer == layer }
    }
}

/** The app's one tour, handed down so any screen can mark its controls. */
val LocalTour = staticCompositionLocalOf<TourState?> { null }

/** The window a composable is drawn in, for the tour: 0 for the app, another number inside each sheet. */
val LocalTourLayer = staticCompositionLocalOf { 0 }

/** Marks a control so a tour can point at it by [key]. Does nothing where no tour is provided. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed this
    val layer = LocalTourLayer.current
    DisposableEffect(tour, key) { onDispose { if (tour.targets[key]?.layer == layer) tour.targets.remove(key) } }
    onGloballyPositioned { tour.targets[key] = TourSpot(layer, it.boundsInWindow()) }
}

/**
 * A sheet's own layer of the tour: [content] is drawn with its controls
 * marked in this layer, and the tour draws over it while the sheet is the
 * window on top.
 */
@Composable
fun TourSheetLayer(content: @Composable () -> Unit) {
    val tour = LocalTour.current
    if (tour == null) {
        content()
        return
    }
    val layer = remember { tour.openLayer() }
    DisposableEffect(layer) { onDispose { tour.closeLayer(layer) } }
    CompositionLocalProvider(LocalTourLayer provides layer) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            TourLayer(tour, layer)
        }
    }
}

private val HolePadding = 8.dp
private val HoleCorner = 16.dp
private val CardWidest = 420.dp
private val CardCorner = 24.dp
private val CatSize = 44.dp
private val DotSize = 8.dp
private val DotWide = 22.dp
private const val SCRIM_ALPHA = 0.62f
private const val PULSE_MILLIS = 1100
private const val TARGET_WAIT_MILLIS = 1500L

/** The hole's spring: a little bounce as it lands, as Discord's highlights do. */
private val HoleSpring = spring<Rect>(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)

/**
 * Draws the tour over the app's own window. Sits last in the app's root
 * box so it covers the bars and the side menu too; while no tour runs it
 * draws only the confetti of the last finish.
 *
 * @param onPlace goes where a stop asks before pointing at its control
 */
@Composable
fun TourOverlay(state: TourState, labels: TourLabels, onPlace: (String) -> Unit) {
    SideEffect { state.labels = labels }
    Confetti(state.finished)
    val tour = state.tour ?: return
    val step = tour.steps[state.index.coerceIn(tour.steps.indices)]
    LaunchedEffect(tour, state.index) { step.place?.let(onPlace) }
    TourLayer(state, layer = 0)
}

/**
 * The tour in one window: drawn only while that window is the one on top.
 * The shade has a hole over the stop's control, with a pulsing ring; the
 * card sits in the half of the window the hole is not in. Outside the hole
 * every touch is held; inside it, a stop that waits for an action lets the
 * touch reach the control, and any other stop moves on.
 */
@Composable
private fun TourLayer(state: TourState, layer: Int) {
    val tour = state.tour ?: return
    val labels = state.labels ?: return
    if (state.layers.lastOrNull() != layer) return
    val step = tour.steps[state.index.coerceIn(tour.steps.indices)]

    var origin by remember { mutableStateOf(Offset.Zero) }
    var waited by remember(tour, state.index) { mutableStateOf(false) }
    LaunchedEffect(tour, state.index) {
        delay(TARGET_WAIT_MILLIS)
        waited = true
    }

    val padPx = with(LocalDensity.current) { HolePadding.toPx() }
    val spot = step.target?.let { state.targets[it] }?.takeIf { it.layer == layer }
    val found = spot?.bounds?.translate(-origin)?.inflate(padPx)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val middle = Rect(Offset(width / 2f, height / 2f), Size.Zero)
        val hole = remember { Animatable(found ?: middle, Rect.VectorConverter) }
        LaunchedEffect(found) { hole.animateTo(found ?: middle, HoleSpring) }

        val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
            label = "pulse",
        )
        val ring = MaterialTheme.colorScheme.primary
        val cornerPx = with(LocalDensity.current) { HoleCorner.toPx() }
        val ringWidth = with(LocalDensity.current) { 3.dp.toPx() }
        val ringGrow = with(LocalDensity.current) { 14.dp.toPx() }

        /** The shade itself takes no touch; the blockers round the hole do. */
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawBehind {
                    drawRect(Color.Black.copy(alpha = SCRIM_ALPHA))
                    val shown = hole.value
                    if (shown.width > 1f) {
                        drawRoundRect(Color.Black, shown.topLeft, shown.size, CornerRadius(cornerPx), blendMode = BlendMode.Clear)
                        val grown = shown.inflate(ringGrow * pulse)
                        drawRoundRect(
                            ring.copy(alpha = 1f - pulse),
                            grown.topLeft,
                            grown.size,
                            CornerRadius(cornerPx + ringGrow * pulse),
                            style = Stroke(ringWidth),
                        )
                        drawRoundRect(ring, shown.topLeft, shown.size, CornerRadius(cornerPx), style = Stroke(ringWidth))
                    }
                },
        )
        val shown = hole.value
        if (shown.width > 1f) {
            Blocker(Rect(0f, 0f, width, shown.top))
            Blocker(Rect(0f, shown.bottom, width, height))
            Blocker(Rect(0f, shown.top, shown.left, shown.bottom))
            Blocker(Rect(shown.right, shown.top, width, shown.bottom))
            if (step.waitFor == null) Blocker(shown, onTap = state::next)
        } else {
            Blocker(Rect(0f, 0f, width, height))
        }

        if (found == null && step.target != null && !waited) return@BoxWithConstraints
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val safe = WindowInsets.safeDrawing
        val edge = with(density) { ScreenPadding.toPx() }
        val room = Rect(
            safe.getLeft(density, direction) + edge,
            safe.getTop(density) + edge,
            width - safe.getRight(density, direction) - edge,
            height - safe.getBottom(density) - edge,
        )
        val gap = with(density) { RowGap.toPx() }
        val widest = with(density) { CardWidest.roundToPx() }

        /**
         * The card never covers the highlighted control: it goes under it if
         * it fits there, else over it, else beside it on the wider side (the
         * phone held sideways), and scrolls inside when even that is short.
         */
        Layout(
            content = { AnimatedContent(
                targetState = state.index,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.8f) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(120), targetScale = 0.95f) + fadeOut(tween(120)))
                },
                label = "tip",
            ) { index ->
                val shownStep = tour.steps[index.coerceIn(tour.steps.indices)]
                val waits = shownStep.waitFor != null
                TipCard(
                    step = shownStep,
                    index = index,
                    count = tour.steps.size,
                    stepOf = labels.stepOf,
                    skipLabel = labels.skip,
                    onSkip = state::stop,
                    negative = if (index == 0) labels.notNow else labels.back,
                    onNegative = { if (index == 0) state.stop() else state.back() },
                    positive = when {
                        waits -> labels.tapIt
                        index == tour.steps.lastIndex -> labels.done
                        else -> labels.next
                    },
                    onPositive = state::next,
                    positiveEnabled = !waits,
                )
            } },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, _ ->
            val card = measurables.first()
            val roomWidth = room.width.roundToInt().coerceAtLeast(0)
            val roomHeight = room.height.roundToInt().coerceAtLeast(0)
            fun measure(maxWidth: Int, maxHeight: Int) =
                card.measure(Constraints(maxWidth = maxWidth.coerceIn(0, widest), maxHeight = maxHeight.coerceAtLeast(0)))
            val hole = found
            val (placeable, at) = if (hole == null) {
                val c = measure(roomWidth, roomHeight)
                c to IntOffset((room.center.x - c.width / 2f).roundToInt(), (room.center.y - c.height / 2f).roundToInt())
            } else {
                val below = (room.bottom - hole.bottom - gap).roundToInt()
                val above = (hole.top - gap - room.top).roundToInt()
                val right = (room.right - hole.right - gap).roundToInt()
                val left = (hole.left - gap - room.left).roundToInt()
                val full = measure(roomWidth, roomHeight)
                fun xUnder(w: Int) = (hole.center.x - w / 2f).coerceIn(room.left, (room.right - w).coerceAtLeast(room.left)).roundToInt()
                fun yBeside(h: Int) = (hole.center.y - h / 2f).coerceIn(room.top, (room.bottom - h).coerceAtLeast(room.top)).roundToInt()
                when {
                    full.height <= below -> full to IntOffset(xUnder(full.width), (hole.bottom + gap).roundToInt())
                    full.height <= above -> full to IntOffset(xUnder(full.width), (hole.top - gap).roundToInt() - full.height)
                    maxOf(right, left) >= roomWidth / 3 -> {
                        val onRight = right >= left
                        val c = measure(if (onRight) right else left, roomHeight)
                        val x = if (onRight) (hole.right + gap).roundToInt() else (hole.left - gap).roundToInt() - c.width
                        c to IntOffset(x, yBeside(c.height))
                    }
                    below >= above -> measure(roomWidth, below).let { it to IntOffset(xUnder(it.width), (hole.bottom + gap).roundToInt()) }
                    else -> measure(roomWidth, above).let { it to IntOffset(xUnder(it.width), (hole.top - gap).roundToInt() - it.height) }
                }
            }
            layout(width.roundToInt(), height.roundToInt()) { placeable.place(at) }
        }
    }
}

/** A part of the window that holds every touch while a tour runs, so only the highlighted control can be used. */
@Composable
private fun Blocker(area: Rect, onTap: (() -> Unit)? = null) {
    if (area.width <= 0f || area.height <= 0f) return
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .offset { IntOffset(area.left.roundToInt(), area.top.roundToInt()) }
            .size(with(density) { area.width.toDp() }, with(density) { area.height.toDp() })
            .pointerInput(onTap) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (onTap != null && event.changes.any { it.changedToUp() }) onTap()
                    }
                }
            },
    )
}

@Composable
private fun TipCard(
    step: TourStep,
    index: Int,
    count: Int,
    stepOf: (Int, Int) -> String,
    skipLabel: String,
    onSkip: () -> Unit,
    negative: String,
    onNegative: () -> Unit,
    positive: String,
    onPositive: () -> Unit,
    positiveEnabled: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
        modifier = Modifier.widthIn(max = CardWidest).fillMaxWidth(),
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(RowGap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TourCat(hops = index)
                Spacer(Modifier.width(RowGap))
                Text(
                    stepOf(index + 1, count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSkip) { Text(skipLabel) }
            }
            step.picture?.invoke()
            Text(step.title, style = MaterialTheme.typography.titleLarge)
            Text(step.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Dots(index, count)
            ButtonPair(negative = negative, onNegative = onNegative, positive = positive, onPositive = onPositive, positiveEnabled = positiveEnabled)
        }
    }
}

/** Where the tour is: one dot per stop, the current one stretched into a pill. */
@Composable
private fun Dots(index: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(TextGap), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { dot ->
            val width by animateDpAsState(if (dot == index) DotWide else DotSize, spring(dampingRatio = 0.6f), label = "dot")
            Box(
                Modifier
                    .size(width = width, height = DotSize)
                    .clip(CircleShape)
                    .background(if (dot <= index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/** A small cat's head that hops each time [hops] changes and blinks now and then: the tour's guide. */
@Composable
private fun TourCat(hops: Int) {
    val lift = remember { Animatable(0f) }
    LaunchedEffect(hops) {
        lift.animateTo(-1f, tween(140))
        lift.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
    }
    val blink by rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BLINK_EVERY_MILLIS, easing = LinearEasing)),
        label = "blink",
    )
    val fur = MaterialTheme.colorScheme.tertiary
    val ink = MaterialTheme.colorScheme.onTertiary
    val hopPx = with(LocalDensity.current) { 8.dp.toPx() }
    Canvas(modifier = Modifier.size(CatSize).offset { IntOffset(0, (lift.value * hopPx).roundToInt()) }) {
        val w = size.width
        val h = size.height
        val ears = Path().apply {
            moveTo(w * 0.14f, h * 0.42f); lineTo(w * 0.22f, h * 0.06f); lineTo(w * 0.44f, h * 0.28f); close()
            moveTo(w * 0.86f, h * 0.42f); lineTo(w * 0.78f, h * 0.06f); lineTo(w * 0.56f, h * 0.28f); close()
        }
        drawPath(ears, fur)
        drawCircle(fur, radius = w * 0.4f, center = Offset(w / 2, h * 0.58f))
        val closed = blink > BLINK_START
        listOf(0.36f, 0.64f).forEach { x ->
            if (closed) {
                drawLine(ink, Offset(w * (x - 0.06f), h * 0.54f), Offset(w * (x + 0.06f), h * 0.54f), strokeWidth = w * 0.04f)
            } else {
                drawCircle(ink, radius = w * 0.055f, center = Offset(w * x, h * 0.54f))
            }
        }
        drawCircle(ink, radius = w * 0.03f, center = Offset(w / 2, h * 0.66f))
        listOf(-1f, 1f).forEach { side ->
            drawLine(ink, Offset(w / 2 + side * w * 0.1f, h * 0.68f), Offset(w / 2 + side * w * 0.36f, h * 0.62f), strokeWidth = w * 0.02f)
            drawLine(ink, Offset(w / 2 + side * w * 0.1f, h * 0.71f), Offset(w / 2 + side * w * 0.36f, h * 0.74f), strokeWidth = w * 0.02f)
        }
    }
}

private const val BLINK_EVERY_MILLIS = 3200
private const val BLINK_START = 0.95f

/** One piece of confetti: where it starts, how it flies, its colour and spin. */
private class Bit(val x: Float, val speedX: Float, val speedY: Float, val spin: Float, val colour: Color, val wide: Boolean)

/** A short burst of confetti from the top whenever [bursts] goes up; it never takes a touch. */
@Composable
private fun Confetti(bursts: Int) {
    if (bursts == 0) return
    val time = remember(bursts) { Animatable(0f) }
    val colours = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        Color(CONFETTI_GOLD),
        Color(CONFETTI_PINK),
    )
    val bits = remember(bursts) {
        List(CONFETTI_COUNT) {
            Bit(
                x = Random.nextFloat(),
                speedX = Random.nextFloat() * 2f - 1f,
                speedY = 0.4f + Random.nextFloat() * 0.6f,
                spin = Random.nextFloat() * 720f - 360f,
                colour = colours[it % colours.size],
                wide = it % 2 == 0,
            )
        }
    }
    LaunchedEffect(bursts) { time.animateTo(1f, tween(CONFETTI_MILLIS, easing = LinearEasing)) }
    if (time.value >= 1f) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = time.value
        val fade = (1f - t).coerceIn(0f, 1f)
        bits.forEach { bit ->
            val x = size.width * (bit.x + bit.speedX * t * 0.3f)
            val y = -20f + size.height * (bit.speedY * t + GRAVITY * t * t)
            rotate(bit.spin * t, Offset(x, y)) {
                val piece = if (bit.wide) Size(18f, 8f) else Size(10f, 10f)
                drawRect(bit.colour.copy(alpha = fade), topLeft = Offset(x, y), size = piece)
            }
        }
    }
}

private const val CONFETTI_COUNT = 70
private const val CONFETTI_MILLIS = 1800
private const val GRAVITY = 0.6f
private const val CONFETTI_GOLD = 0xFFFFC94D
private const val CONFETTI_PINK = 0xFFFF6FA8

/** How tall a picture drawn on a tour card is. */
val TourPictureHeight = 120.dp
