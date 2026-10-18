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
import androidx.compose.foundation.gestures.detectTapGestures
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
 * @property picture drawn on the card above the words, for something that cannot be pointed at on the screen
 */
class TourStep(
    val title: String,
    val body: String,
    val target: String? = null,
    val place: String? = null,
    val picture: (@Composable () -> Unit)? = null,
)

/** A tour: its stops, in order. */
class Tour(val steps: List<TourStep>)

/** The tour under way, if any, and where every marked control is on the screen. */
@Stable
class TourState {
    internal val targets = mutableStateMapOf<String, Rect>()
    var tour by mutableStateOf<Tour?>(null)
        private set
    var index by mutableIntStateOf(0)
        private set

    /** Counts the tours finished, so each finish sets off the confetti once. */
    var finished by mutableIntStateOf(0)
        private set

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

    fun back() {
        if (index > 0) index--
    }

    fun stop() {
        tour = null
    }
}

/** The app's one tour, handed down so any screen can mark its controls. */
val LocalTour = staticCompositionLocalOf<TourState?> { null }

/** Marks a control so a tour can point at it by [key]. Does nothing where no tour is provided. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed this
    DisposableEffect(tour, key) { onDispose { tour.targets.remove(key) } }
    onGloballyPositioned { tour.targets[key] = it.boundsInWindow() }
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
 * Draws the tour over the whole app. Sits last in the app's root box so it
 * covers everything; while no tour runs it draws only the confetti of the
 * last finish.
 *
 * @param onPlace goes where a stop asks before pointing at its control
 * @param backLabel the card's way back; on the first stop it reads [notNowLabel] and ends the tour
 */
@Composable
fun TourOverlay(
    state: TourState,
    onPlace: (String) -> Unit,
    nextLabel: String,
    doneLabel: String,
    backLabel: String,
    notNowLabel: String,
    skipLabel: String,
    stepOf: (Int, Int) -> String,
) {
    Confetti(state.finished)
    val tour = state.tour ?: return
    val step = tour.steps[state.index.coerceIn(tour.steps.indices)]

    var origin by remember { mutableStateOf(Offset.Zero) }
    var waited by remember(tour, state.index) { mutableStateOf(false) }
    LaunchedEffect(tour, state.index) {
        step.place?.let(onPlace)
        delay(TARGET_WAIT_MILLIS)
        waited = true
    }

    val padPx = with(LocalDensity.current) { HolePadding.toPx() }
    val found = step.target?.let { state.targets[it] }?.translate(-origin)?.inflate(padPx)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        val middle = Rect(Offset(constraints.maxWidth / 2f, constraints.maxHeight / 2f), Size.Zero)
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

        /** The shade with its hole; a tap in the hole moves on, a tap elsewhere is held so nothing under it reacts. */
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
                }
                .pointerInput(Unit) {
                    detectTapGestures { tap -> if (hole.value.width > 1f && hole.value.contains(tap)) state.next() }
                },
        )

        /** The card goes to the half of the screen the hole is not in. */
        val holeInTop = found != null && found.center.y < constraints.maxHeight / 2f
        Box(
            contentAlignment = when {
                found == null -> Alignment.Center
                holeInTop -> Alignment.BottomCenter
                else -> Alignment.TopCenter
            },
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(ScreenPadding),
        ) {
            if (found == null && step.target != null && !waited) return@Box
            AnimatedContent(
                targetState = state.index,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.8f) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(120), targetScale = 0.95f) + fadeOut(tween(120)))
                },
                label = "tip",
            ) { index ->
                val shownStep = tour.steps[index.coerceIn(tour.steps.indices)]
                TipCard(
                    step = shownStep,
                    index = index,
                    count = tour.steps.size,
                    stepOf = stepOf,
                    skipLabel = skipLabel,
                    onSkip = state::stop,
                    negative = if (index == 0) notNowLabel else backLabel,
                    onNegative = { if (index == 0) state.stop() else state.back() },
                    positive = if (index == tour.steps.lastIndex) doneLabel else nextLabel,
                    onPositive = state::next,
                )
            }
        }
    }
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
) {
    Surface(
        shape = RoundedCornerShape(CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
        modifier = Modifier.widthIn(max = CardWidest).fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(RowGap)) {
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
            ButtonPair(negative = negative, onNegative = onNegative, positive = positive, onPositive = onPositive)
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
