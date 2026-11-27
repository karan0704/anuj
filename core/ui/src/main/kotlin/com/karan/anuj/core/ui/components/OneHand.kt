package com.karan.anuj.core.ui.components

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.karan.anuj.core.ui.components.PressShape
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.ui.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** Which thumb the app is laid out for. */
enum class Hand(val corner: Alignment) {
    RIGHT(Alignment.BottomEnd),
    LEFT(Alignment.BottomStart),
    ;

    companion object {
        /** The saved choice arrives by name, because this module does not know the settings. */
        fun named(name: String?): Hand = entries.firstOrNull { it.name == name } ?: RIGHT
    }
}

/**
 * How the screens are arranged for use with one hand.
 *
 * @property hand which thumb controls are placed for
 * @property lowerLists whether a screen can be pulled down toward the thumb
 * @property reachFraction how far down the screen the title comes when pulled, as a share of the screen's height
 * @property glideFriction how soon a flicked list slows down; smaller runs on for longer. One is the plain rate
 * @property swipeFraction how far across the screen a row must be dragged before a swipe acts, as a share of its width
 */
data class OneHand(
    val hand: Hand = Hand.RIGHT,
    val lowerLists: Boolean = true,
    val reachFraction: Float = DEFAULT_REACH_FRACTION,
    val glideFriction: Float = DEFAULT_GLIDE_FRICTION,
    val swipeFraction: Float = DEFAULT_SWIPE_FRACTION,
)

private const val DEFAULT_REACH_FRACTION = 0.33f
private const val DEFAULT_GLIDE_FRICTION = 0.6f
private const val DEFAULT_SWIPE_FRACTION = 0.5f

/** Supplied once by the app shell, from the user's settings. */
val LocalOneHand = staticCompositionLocalOf { OneHand() }

/**
 * How many times the user has asked for the screen in front to come down
 * to the thumb without dragging it (a tap on the tab that is already
 * open). The app shell raises it; each screen's pull-down answers a rise.
 */
val LocalThumbCalls = compositionLocalOf { 0 }

/**
 * Where the screens of the app are resting: at the top, or down at the thumb.
 * It is one value for the whole app and not one per screen, so a screen
 * that opens takes the height the one before it was left at, and a tab
 * switched to is where the last tab was.
 */
@Stable
class ThumbRest {
    var lowered by mutableStateOf(false)
}

/** Supplied once by the app shell, so every screen shares the one resting place. */
val LocalThumbRest = staticCompositionLocalOf { ThumbRest() }

/**
 * The room left at the end of a list that has the round add button over it,
 * so the last row comes to rest a little above the button instead of under it.
 */
val AddButtonClearance: Dp = 96.dp

/** How far a page wants the floating add button raised, as when a bar of its own sits at the bottom (Notes while choosing). Set by the page, read by the app shell. */
val LocalAddLift = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.MutableState<Dp>?> { null }

/** Room a list leaves under its last row for a button floating over the page; 0 where nothing floats. Set by the app shell. */
val LocalBottomClearance = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** How much larger the icon of the chosen tab is drawn. */
private const val CHOSEN_TAB_ICON_SCALE = 1.15f

private val ScrollThumbWidth = 4.dp
private val ScrollThumbInset = 3.dp
private val ScrollThumbShortest = 28.dp
private const val SCROLL_THUMB_ALPHA = 0.45f

/** The bar's own side padding; the title adds the rest so it lines up with the rows at [ScreenPadding]. */
private val BarEdge = 4.dp
private val BarShape = RoundedCornerShape(16.dp)

/** The same corner as a field's card, so the bar and the fields on the page are of one family. */
private val NavBarShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val NavBarShadow = 12.dp
private val ChoiceRowShape = RoundedCornerShape(14.dp)
private val BarShadow = 3.dp
private const val SETTLE_BOUNCE = 0.62f

/**
 * What the app puts in the title bar of every tab beside the tab's own buttons, such as the
 * switch between light and dark. A pushed screen, which has a back arrow, does not show it.
 */
val LocalBarExtras = staticCompositionLocalOf<(@Composable RowScope.() -> Unit)?> { null }

/**
 * Opens the app's side menu. When the app gives one, every tab's bar starts with the three-line
 * button that calls it; a pushed screen has its back arrow there instead.
 */
val LocalBarMenu = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * How far a screen has been pulled down toward the thumb.
 *
 * A screen opens with its title at the top. Dragging down when it is already
 * at its start lowers the whole screen, title first, until the title is at
 * the height the user chose, and it stays there. Dragging up raises it back
 * before anything scrolls, so the last row can never be lifted off the bottom
 * edge.
 *
 * The screen rests in one of two places only, at the top or at the thumb.
 * When the finger lifts it carries on at the speed it was moving and slows
 * down the way a list does ([coasting] is the rule [rememberGlideFling]
 * gives every list), so the lowered screen and the list inside it feel like
 * one thing. A flick too
 * weak to reach either place is eased on to the nearer one.
 */
@Stable
class ThumbPull internal constructor(
    private val farthestPx: Float,
    private val coasting: DecayAnimationSpec<Float>,
    startLowered: Boolean = false,
) {
    var offsetPx by mutableFloatStateOf(if (startLowered) farthestPx else 0f)
        private set

    /** True at the thumb, false at the top, null while on the way between the two. */
    val restingLowered: Boolean? get() = when (offsetPx) {
        0f -> false
        farthestPx -> true
        else -> null
    }

    /** Counts touches, so a glide that a new touch has overtaken stops moving the screen. */
    private var touches = 0

    fun reset() {
        touches++
        offsetPx = 0f
    }

    /** Brings the screen down to the thumb, or back up if it is already down, without a drag. */
    suspend fun toggle() {
        touches++
        easeTo(if (offsetPx > 0f) 0f else farthestPx, speed = 0f)
    }

    /**
     * Lets the screen run on from [speed] as a list would, and stops it at
     * the top or at the thumb, whichever it reaches.
     */
    private suspend fun coast(speed: Float) {
        val mine = touches
        AnimationState(initialValue = offsetPx, initialVelocity = speed).animateDecay(coasting) {
            if (touches == mine) offsetPx = value.coerceIn(0f, farthestPx)
            if (touches != mine || value <= 0f || value >= farthestPx) cancelAnimation()
        }
    }

    /** Eases the screen on to [target], starting from the speed the finger left it at. */
    private suspend fun easeTo(target: Float, speed: Float) {
        val mine = touches

        /**
         * The screen arrives with a small bounce, as a list does when it
         * meets its end, so it is seen to settle and not to stop dead.
         * It may run a little past where it is going for that.
         */
        val settle = spring<Float>(dampingRatio = SETTLE_BOUNCE, stiffness = Spring.StiffnessMediumLow)
        animate(initialValue = offsetPx, targetValue = target, initialVelocity = speed, animationSpec = settle) { value, _ ->
            if (touches == mine) offsetPx = value
        }
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) touches++
            if (available.y >= 0f || offsetPx == 0f) return Offset.Zero
            val before = offsetPx
            offsetPx = (offsetPx + available.y).coerceAtLeast(0f)
            return Offset(0f, offsetPx - before)
        }

        /** Only a finger lowers the screen: a list flung back to its start must stop there, not carry on down. */
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
            val before = offsetPx
            offsetPx = (offsetPx + available.y).coerceAtMost(farthestPx)
            return Offset(0f, offsetPx - before)
        }

        /**
         * The finger has lifted with the screen lowered. Where a list
         * moving at that speed would come to rest decides what happens: far
         * enough to reach the top or the thumb, and the screen coasts there
         * exactly as a list would; short of both, and it is eased to the
         * nearer one. The speed is used up here, so the list under it does
         * not also run on.
         */
        override suspend fun onPreFling(available: Velocity): Velocity {
            if (offsetPx == 0f) return Velocity.Zero
            val landing = coasting.calculateTargetValue(offsetPx, available.y)
            if (landing >= farthestPx && offsetPx == farthestPx) return Velocity.Zero
            if (landing <= 0f || landing >= farthestPx) {
                coast(available.y)
            } else {
                easeTo(if (landing > farthestPx / 2) farthestPx else 0f, available.y)
            }
            return available
        }
    }
}

/**
 * How a flicked thing slows down, the same for a list and for a lowered
 * screen. It is the one place that decides how far a flick carries.
 */
@Composable
fun rememberGlide(): DecayAnimationSpec<Float> {
    val friction = LocalOneHand.current.glideFriction
    return remember(friction) { exponentialDecay(frictionMultiplier = friction) }
}

/** What a list does when the finger lifts: runs on by [glide] until it stops or meets its end. */
private class GlideFling(private val glide: DecayAnimationSpec<Float>) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (abs(initialVelocity) < SLOWEST_FLING) return initialVelocity
        var travelled = 0f
        var speedLeft = initialVelocity
        AnimationState(initialValue = 0f, initialVelocity = initialVelocity).animateDecay(glide) {
            val step = value - travelled
            val moved = scrollBy(step)
            travelled = value
            speedLeft = velocity
            /** The list has met its end; the speed left over is handed back for whoever is above to use. */
            if (abs(step - moved) > HALF_A_PIXEL) cancelAnimation()
        }
        return speedLeft
    }
}

private const val SLOWEST_FLING = 1f
private const val HALF_A_PIXEL = 0.5f

/** The fling every scrolling list and column in the app uses, so they all carry a flick equally far. */
@Composable
fun rememberGlideFling(): FlingBehavior {
    val glide = rememberGlide()
    return remember(glide) { GlideFling(glide) }
}

/**
 * Scrolling up and down for anything that is not one of the two screen
 * frames: a sheet, a dialog, a screen shown before the app is set up. It
 * carries a flick exactly as far as the frames do, so nothing in the app
 * scrolls with a different feel.
 */
@Composable
fun Modifier.glideScroll(): Modifier = verticalScroll(rememberScrollState(), flingBehavior = rememberGlideFling())

/**
 * The pull-down for one screen, sized from the user's reach setting. With the
 * keyboard open the screen goes back to the top, so the field being typed in
 * is not pushed under the keyboard.
 */
@Composable
fun rememberThumbPull(): ThumbPull {
    val oneHand = LocalOneHand.current
    val density = LocalDensity.current
    val reach = LocalConfiguration.current.screenHeightDp.dp * oneHand.reachFraction
    val farthestPx = if (oneHand.lowerLists) with(density) { reach.toPx() } else 0f
    val coasting = rememberGlide()
    val rest = LocalThumbRest.current
    val pull =
        remember(farthestPx, coasting) { ThumbPull(farthestPx, coasting, startLowered = rest.lowered && farthestPx > 0f) }
    /** Each time this screen comes to rest, that becomes where the next screen opens. */
    LaunchedEffect(pull) {
        snapshotFlow { pull.restingLowered }.collect { lowered -> if (lowered != null) rest.lowered = lowered }
    }

    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0
    LaunchedEffect(keyboardOpen) { if (keyboardOpen) pull.reset() }

    /** Only a call made while this screen is showing counts; the ones made before it appeared were for other screens. */
    val calls = LocalThumbCalls.current
    val callsOnArrival = remember { calls }
    LaunchedEffect(calls) { if (calls != callsOnArrival) pull.toggle() }
    return pull
}

/**
 * Keeps a sheet's scrolling content no taller than the part of the screen
 * below the thumb line. Inside a sheet it is always kept so: the sheet
 * itself scrolls, and a list with no height of its own inside it could not
 * be measured.
 */
@Composable
fun Modifier.withinThumbReach(): Modifier {
    val oneHand = LocalOneHand.current
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val thumbHeight = LocalConfiguration.current.screenHeightDp.dp * (1f - oneHand.reachFraction)
    if (LocalInSheet.current) return heightIn(max = thumbHeight)
    /** With the keyboard open there is too little room left to give any of it away. */
    if (!oneHand.lowerLists || keyboardOpen) return this
    return heightIn(max = thumbHeight)
}

/**
 * Draws the thin position mark down the edge of a scrolling area.
 *
 * @param shown how much of the content fits in the area, 0 to 1
 * @param progress how far the content has been scrolled, 0 to 1
 * @param atStart draws on the leading edge, for the left hand
 */
private fun ContentDrawScope.drawScrollThumb(shown: Float, progress: Float, color: Color, atStart: Boolean) {
    val thumbHeight = (size.height * shown).coerceAtLeast(ScrollThumbShortest.toPx()).coerceAtMost(size.height)
    val width = ScrollThumbWidth.toPx()
    val inset = ScrollThumbInset.toPx()
    drawRoundRect(
        color = color.copy(alpha = SCROLL_THUMB_ALPHA),
        topLeft = Offset(if (atStart) inset else size.width - width - inset, (size.height - thumbHeight) * progress),
        size = Size(width, thumbHeight),
        cornerRadius = CornerRadius(width / 2, width / 2),
    )
}

/**
 * The position mark for a lazy list. A lazy list does not know its full
 * height, so it is estimated from the rows on screen; that is steady enough
 * for the mark to move smoothly with the finger.
 */
fun Modifier.drawThumbScrollbar(state: LazyListState, color: Color, atStart: Boolean): Modifier = drawWithContent {
    drawContent()
    val layout = state.layoutInfo
    val visible = layout.visibleItemsInfo
    val canScroll = state.canScrollForward || state.canScrollBackward
    if (visible.isEmpty() || !canScroll) return@drawWithContent

    val averageRow = visible.sumOf { it.size }.toFloat() / visible.size
    val viewport = (layout.viewportEndOffset - layout.viewportStartOffset).toFloat()
    val total = (averageRow * layout.totalItemsCount).coerceAtLeast(viewport)
    val scrolled = state.firstVisibleItemIndex * averageRow + state.firstVisibleItemScrollOffset
    val farthest = (total - viewport).coerceAtLeast(1f)
    drawScrollThumb(viewport / total, (scrolled / farthest).coerceIn(0f, 1f), color, atStart)
}

/** The position mark for an ordinary scrolling column, whose full height is known exactly. */
fun Modifier.drawThumbScrollbar(state: ScrollState, color: Color, atStart: Boolean): Modifier = drawWithContent {
    drawContent()
    if (state.maxValue == 0) return@drawWithContent
    val viewport = size.height
    drawScrollThumb(
        shown = viewport / (state.maxValue + viewport),
        progress = state.value.toFloat() / state.maxValue,
        color = color,
        atStart = atStart,
    )
}

/**
 * A search that is done in the title bar itself: its button stands first
 * among the bar's buttons, and while it is open the title gives way to the
 * words being typed. The screen under the bar shows what is found, so
 * searching never leaves the screen it was started on.
 *
 * @property query what is typed; null while the search is closed
 * @property onChange receives each change, and null when the search is closed
 * @property hint shown in the bar until something is typed
 */
class BarSearch(
    val query: String?,
    val onChange: (String?) -> Unit,
    val hint: String,
    val openLabel: String,
    val closeLabel: String
)

/**
 * The bar at the head of every screen: the title, the back arrow on a pushed
 * screen, and the screen's buttons on the side of the chosen hand. The title
 * starts at [ScreenPadding], in line with the rows under it.
 */
@Composable
fun ThumbBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    search: BarSearch? = null,
) {
    val rightHand = LocalOneHand.current.hand == Hand.RIGHT
    val searching = search?.query != null
    val back: @Composable () -> Unit = {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        }
    }
    val extras = LocalBarExtras.current
    val buttons: @Composable RowScope.() -> Unit = {
        if (search != null && searching) {
            /** While searching the bar holds only the words and the way out, so the words have the room. */
            IconButton(onClick = { search.onChange(null) }) { Icon(Icons.Filled.Close, contentDescription = search.closeLabel) }
        } else {
            if (search != null) {
                IconButton(onClick = { search.onChange("") }) { Icon(Icons.Filled.Search, contentDescription = search.openLabel) }
            }
            if (onBack == null) extras?.invoke(this)
            actions?.invoke(this)
        }
    }

    /** Whatever sits before the title brings its own inner space, so the title only keeps a small gap from it. */
    val openMenu = LocalBarMenu.current.takeIf { onBack == null }
    val somethingBeforeTitle = openMenu != null || if (rightHand) onBack != null else actions != null

    /**
     * The bar is a rounded shape of its own that stops short of the screen's
     * edges, with the page showing round it, and not a strip from side to side.
     */
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RowGap, vertical = RowGap / 2)
            .shadow(BarShadow, BarShape)
            .clip(BarShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, BarShape),
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides MinTouchTarget) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .padding(horizontal = BarEdge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                /** The side menu's button is always first, on the left, whichever hand the rest is laid out for. */
                if (openMenu != null) {
                    IconButton(onClick = openMenu) { Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.side_menu_open)) }
                }
                if (rightHand) back() else buttons()
                val titleSpace = Modifier
                    .weight(1f)
                    .padding(start = if (somethingBeforeTitle) BarEdge else ScreenPadding - BarEdge, end = BarEdge)
                if (search != null && searching) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    BasicTextField(
                        value = search.query.orEmpty(),
                        onValueChange = { search.onChange(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = titleSpace.focusRequester(focus),
                        decorationBox = { field ->
                            if (search.query.isNullOrEmpty()) {
                                Text(search.hint, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            field()
                        },
                    )
                } else {
                    Text(
                        text = title.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = titleSpace,
                    )
                }
                if (rightHand) buttons() else back()
            }
        }
    }
}

/**
 * The frame of every screen that is a list.
 *
 * The screen opens with its bar at the top. The bar stays there while the
 * rows pass under it, the last row stops at the bottom edge, and the whole
 * screen can be pulled down so the bar and the first rows come to the thumb
 * (see [ThumbPull]).
 *
 * @param top drawn above the bar and scrolled away with the rows, as the clock is on the home screen
 * @param search a search done in the bar itself; see [BarSearch]
 * @param bottomSpace room after the last row; [AddButtonClearance] on a screen with the add button
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OneHandList(
    modifier: Modifier = Modifier,
    top: (@Composable () -> Unit)? = null,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    search: BarSearch? = null,
    bottomSpace: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val pull = rememberThumbPull()
    val leftHand = LocalOneHand.current.hand == Hand.LEFT
    val markColor = MaterialTheme.colorScheme.primary
    val (windWatch, wind) = rememberScrollWind()

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(pull.connection)
            .nestedScroll(windWatch),
    ) {
        /** The rows feel the air the scroll stirs up; only the garden's drawings use it. */
        CompositionLocalProvider(LocalScrollWind provides wind) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pull.offsetPx.roundToInt()) }
                .drawThumbScrollbar(listState, markColor, atStart = leftHand),
            contentPadding = PaddingValues(bottom = bottomSpace + LocalBottomClearance.current),
            flingBehavior = rememberGlideFling(),
        ) {
            if (top != null) item(key = "one-hand-top") { top() }
            stickyHeader(key = "one-hand-bar") { ThumbBar(title = title, onBack = onBack, actions = actions, search = search) }
            content()
        }
        }
    }
}

/**
 * The frame of every screen that is a fixed set of rows (a settings branch,
 * a form). It behaves as [OneHandList] does: the bar on top, the rows
 * scrolling under it, the whole screen able to come down to the thumb.
 */
@Composable
fun OneHandColumn(
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pull = rememberThumbPull()
    val scroll = rememberScrollState()
    val leftHand = LocalOneHand.current.hand == Hand.LEFT
    val markColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(pull.connection),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pull.offsetPx.roundToInt()) },
        ) {
            ThumbBar(title = title, onBack = onBack, actions = actions)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .drawThumbScrollbar(scroll, markColor, atStart = leftHand)
                    .verticalScroll(scroll, flingBehavior = rememberGlideFling()),
                content = content,
            )
        }
    }
}

/**
 * Sleek, compact bottom navigation bar with minimal vertical height.
 */
@Composable
fun CompactNavigationBar(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    content: @Composable RowScope.() -> Unit,
) {
    /** The bar's top corners are rounded and it throws a shadow up the page, so it reads as a thing resting on the page and not as the page's last strip. */
    Surface(
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 2.dp,
        shadowElevation = NavBarShadow,
        shape = NavBarShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .height(NavBarHeight)
                .selectableGroup()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * One tab of the bottom bar. Choosing it makes its icon spring up a little
 * and its pill fade in; a tap shows no flash of its own, since the tab
 * changing is the answer to the tap.
 */
@Composable
fun RowScope.CompactNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val contentColor = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()

    /** The chosen tab's bubble rises and its icon springs; a finger on any tab presses it in. */
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tab lift",
    )
    val squish by animateFloatAsState(
        targetValue = if (pressed) PRESSED_TAB_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "tab squish",
    )
    val bubble = RoundedCornerShape(50)
    Column(
        modifier = modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(PressShape)
            .selectable(selected = selected, interactionSource = press, indication = null, role = Role.Tab, onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val grow = 1f + 0.06f * lift
                        scaleX = grow * squish
                        scaleY = grow * squish
                    }
                    .clip(bubble)
                    .drawBehind {
                        /** A flat pill of the main colour, faint, that widens from the middle as the tab is chosen. */
                        val shown = lift.coerceIn(0f, 1f)
                        if (shown > 0.01f) {
                            val width = size.width * (0.5f + 0.5f * shown)
                            drawRoundRect(
                                primary.copy(alpha = 0.16f * shown),
                                topLeft = Offset((size.width - width) / 2, 0f),
                                size = Size(width, size.height),
                                cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                            )
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                val tone = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                /** A soft, blurred copy of the icon under the chosen one, a little lower, as its glow and shadow. */
                if (selected && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    Box(
                        Modifier
                            .offset(y = 2.dp)
                            .blur(4.dp, BlurredEdgeTreatment.Unbounded)
                            .graphicsLayer { alpha = 0.55f * lift.coerceIn(0f, 1f) },
                    ) {
                        CompositionLocalProvider(LocalContentColor provides lerp(primary, Color.Black, 0.2f)) { icon() }
                    }
                }
                Box(Modifier.iconGradient(lerp(tone, Color.White, if (selected) 0.4f else 0.25f), lerp(tone, Color.Black, if (selected) 0.25f else 0.1f))) {
                    icon()
                }
            }
            Spacer(Modifier.height(2.dp))
            ProvideTextStyle(
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            ) {
                label()
            }
        }
    }
}

private const val PRESSED_TAB_SCALE = 0.88f

/** A little taller than a touch target, so the raised bubble, its shadow and the label all have room under the bar's top edge. */
private val NavBarHeight = 64.dp

/**
 * The line that opens and closes the less-used part of a screen, so a
 * screen can open with a handful of controls and keep the rest one tap away.
 *
 * @param summary what is already set among the hidden things, or what they are
 */
@Composable
fun MoreRow(
    label: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clip(PressShape)
            .clickable(onClick = onToggle)
            .padding(horizontal = ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (!expanded && summary.isNotEmpty()) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * One line of a menu-like sheet: what it does on top, a plain sentence about
 * it underneath. Used where a choice is made between a few named things.
 */
@Composable
fun ChoiceRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = TextGap)
            .clip(ChoiceRowShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, ChoiceRowShape)
            .heightIn(min = MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = RowGap, vertical = RowGap / 2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        leading?.invoke()
        /** The two lines belong to one thing, so nothing is put between them beyond what the letters bring. */
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Paints whatever is drawn inside (an icon) in a top-to-bottom gradient, lit from above, so a flat icon reads as raised. */
private fun Modifier.iconGradient(top: Color, bottom: Color): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(top, bottom)), blendMode = BlendMode.SrcIn)
    }
