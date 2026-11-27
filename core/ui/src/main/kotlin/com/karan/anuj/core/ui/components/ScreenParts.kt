package com.karan.anuj.core.ui.components

import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.core.ui.theme.LocalFeature
import com.karan.anuj.core.ui.theme.LocalPalette
import com.karan.anuj.core.ui.theme.Palette
import com.karan.anuj.core.ui.theme.accentColour
import com.karan.anuj.core.ui.theme.colour
import com.karan.anuj.core.ui.theme.tint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight

/** The side padding every screen uses, so content lines up from one screen to the next. */
val ScreenPadding = 24.dp

/**
 * The title line at the top of a screen.
 *
 * @param onBack shows a back arrow when given; top-level tabs leave it out
 * @param backLabel read aloud for the back arrow
 * @param actions icon buttons at the right edge
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            /** A back arrow brings its own 12dp of inner space, so the row starts closer to the edge to keep the title aligned. */
            .padding(start = if (onBack != null) 8.dp else ScreenPadding, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel)
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBack != null) 4.dp else 0.dp),
        )
        actions()
    }
}

/**
 * The three gaps every screen is spaced with. They are different sizes on
 * purpose, so that what belongs together is seen to: the two lines of one
 * row sit closest, two rows sit further apart, and a heading stands clear
 * of the group before it.
 */
val TextGap: Dp = 2.dp
val RowGap: Dp = 12.dp
val GroupGap: Dp = 20.dp

/** How far a row's card is set in from the screen's edge; the text inside still lines up at [ScreenPadding]. */
internal val CardEdge: Dp = 12.dp
/** The shape a press ripple is clipped to on a line or row that has no card of its own, so it never shows as a rectangle. */
val PressShape = RoundedCornerShape(12.dp)

/** The corner of every card; a screen that draws its own card (a note in a grid) uses it so all cards match. */
val CardShape = RoundedCornerShape(16.dp)

/** How far a card stands in from the edge of its row, for anything that must be drawn in line with what is inside a card but outside it. */
val FieldCardInset: Dp = CardEdge
private const val CARD_TINT = 0.45f
private const val HALF_BRIGHT = 0.5f

/** The space above and below a card; enough for its shadow to show without two cards looking apart. */
internal val CardGap: Dp = 4.dp
private val CardShadow: Dp = 3.dp
private val ShadowColour = Color(0x33000000)
internal val BadgeSize: Dp = 36.dp
private val CardOutline: Dp = 1.dp
private val ProgressStroke: Dp = 3.dp
private const val PROGRESS_REST_TINT = 0.2f

/**
 * The background that makes one row read as one field: a soft rounded
 * card, with a sliver of space above and below so two fields never touch.
 * It is applied before the row's own tap handling, so the whole card is
 * the touch target.
 */
@Composable
fun Modifier.fieldCard(): Modifier {
    /**
     * On a light theme the card is the lightest surface with a soft shadow
     * under it, so it stands off the page. A shadow does not show on a dark
     * page, so there the card is a lighter tint of the page instead.
     */
    val light = MaterialTheme.colorScheme.background.luminance() > HALF_BRIGHT
    val see = LocalSeeThrough.current
    val colour = if (light) {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 1f - 0.45f * see)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f - 0.7f * see)
    }
    /** A sheet already keeps its own margin, so a card in it stands at that margin, in line with the sheet's title and button. */
    val edge = if (LocalInSheet.current) 0.dp else CardEdge
    return this
        .padding(horizontal = edge, vertical = CardGap)
        .shadow(if (light && see <= 0.01f) CardShadow else 0.dp, CardShape, ambientColor = ShadowColour, spotColor = ShadowColour)
        .clip(CardShape)
        .background(colour)
        /** The outline keeps a card apart from a page that has a light colour of its own, where white alone would not. */
        .border(CardOutline, MaterialTheme.colorScheme.outlineVariant, CardShape)
}

/**
 * The round coloured patch an icon sits on at the start of a row, so rows can be told apart at a glance.
 *
 * @param feature whose colour the patch takes; by default the feature of the page it is on, else the main colour
 */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, feature: Feature? = LocalFeature.current) {
    val ownColour = feature?.light != null
    /** In the garden look the patch is the feature's full colour and the icon white, so rows differ at a glance; elsewhere a light wash. */
    val solid = ownColour && LocalPalette.current == Palette.GARDEN
    val patch = when {
        solid -> feature!!.colour()
        ownColour -> feature!!.tint()
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val ink = when {
        solid -> MaterialTheme.colorScheme.surface
        ownColour -> feature!!.colour()
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(BadgeSize)
            .then(if (solid) Modifier.shadow(TileShadow, RoundedCornerShape(BadgeSize / 3)) else Modifier)
            .clip(RoundedCornerShape(BadgeSize / 3))
            .then(if (solid) Modifier.foldedPaper(patch) else Modifier.background(patch)),
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(BadgeSize / 2))
    }
}

/**
 * A tile of coloured paper: the colour runs from a lighter shade at the top
 * start to a deeper one at the bottom end, and one fold crosses it, its far
 * half a touch lighter, as on a folded sheet catching the light.
 */
private fun Modifier.foldedPaper(colour: Color): Modifier = drawBehind {
    drawRect(
        Brush.linearGradient(
            listOf(lerp(colour, Color.White, PAPER_LIGHT), colour, lerp(colour, Color.Black, PAPER_DEEP)),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
    )
    val fold = Path().apply {
        moveTo(size.width * FOLD_START, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, size.height * (1f - FOLD_START))
        close()
    }
    drawPath(fold, Color.White.copy(alpha = FOLD_LIGHT))
}

private val TileShadow: Dp = 2.dp
private const val PAPER_LIGHT = 0.22f
private const val PAPER_DEEP = 0.12f
private const val FOLD_START = 0.38f
private const val FOLD_LIGHT = 0.16f

/** The small label above a group of related rows. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = accentColour(),
        modifier = modifier.padding(start = ScreenPadding, end = ScreenPadding, top = GroupGap + RowGap, bottom = TextGap),
    )
}

/**
 * One tappable setting-style row: what it is on top, its current value
 * underneath. Tapping opens whatever changes the value, usually a sheet of chips.
 *
 * @param valueFirst draws the large line on top and the small one under it,
 * for a row that names a place to go rather than a value to change
 * @param icon drawn at the start of the row, so rows of words can be told apart at a glance
 * @param role what the row is to a screen reader, when it is more than a plain thing to tap
 * @param feature whose colour the icon takes
 */
@Composable
fun FieldRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueFirst: Boolean = false,
    icon: ImageVector? = null,
    role: Role? = null,
    card: Boolean = true,
    feature: Feature? = LocalFeature.current,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (card) Modifier.fieldCard() else Modifier)
            .heightIn(min = FieldHeight)
            .clickable(role = role, onClick = onClick)
            .padding(horizontal = ScreenPadding - CardEdge, vertical = RowGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (icon != null) IconBadge(icon, feature = feature)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TextGap, Alignment.CenterVertically)) {
            if (valueFirst) Text(value, style = MaterialTheme.typography.bodyLarge)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!valueFirst) Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * The one box words are typed into, wherever in the app that is: the same
 * card as every other field, with the hint inside it and room at its end
 * for whatever is done with the words. The words are kept by whoever uses
 * it, so a sheet can read them for its own button.
 *
 * @param hint shown while nothing is typed
 * @param onDone called when the keyboard's own done key is pressed
 * @param card false where the box is a line of a card drawn round it and other lines, and so draws none itself
 * @param lines how many lines it may grow to
 * @param end what stands at the end of the box: a button for the words, or a microphone
 * @param icon set where the box stands among [FieldRow]s: it then has their icon, height and start, so the words line up with theirs
 */
@Composable
fun TypeBox(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    card: Boolean = true,
    lines: Int = 1,
    icon: ImageVector? = null,
    end: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (card) Modifier.fieldCard() else Modifier)
            .heightIn(min = if (icon != null) FieldHeight else MinTouchTarget)
            .padding(start = if (icon != null) ScreenPadding - CardEdge else 0.dp, end = RowGap / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) IconBadge(icon)
        /** The field draws no outline or fill of its own: the card round it is its outline. */
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(hint) },
            singleLine = lines == 1,
            maxLines = lines,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            /** The field keeps a margin of its own inside; it is taken back so the words start where a field row's do. */
            modifier = Modifier
                .weight(1f)
                .then(if (icon != null) Modifier.offset(x = RowGap - TextFieldInnerStart) else Modifier),
        )
        end()
    }
}

/** The height of a [FieldRow] with its name and value, which a [TypeBox] among them takes too. */
private val FieldHeight: Dp = 64.dp

/** How far a text field sets its words in from its own edge. */
private val TextFieldInnerStart: Dp = 16.dp

/**
 * A [TypeBox] that keeps its own words and has the one thing done with
 * them at its end. The box is emptied afterwards and keeps the keyboard,
 * so several can be entered in a row.
 *
 * @param actionIcon the thing done with the words; it is off while the box is empty
 * @param actionLabel what the action is, for a screen reader
 * @param onAction given the words
 */
@Composable
fun TypeField(
    hint: String,
    actionIcon: ImageVector,
    actionLabel: String,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    card: Boolean = true,
    lines: Int = 1,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val act = {
        if (text.isNotBlank()) {
            onAction(text)
            text = ""
        }
    }
    TypeBox(value = text, onValueChange = { text = it }, hint = hint, onDone = act, modifier = modifier, card = card, lines = lines) {
        IconButton(onClick = act, enabled = text.isNotBlank()) {
            Icon(actionIcon, contentDescription = actionLabel)
        }
    }
}

/**
 * One line that names a thing and says what it comes to, and opens the
 * thing's own page when tapped: the name on the left, the figure on the
 * right, an arrow to say there is more behind it. A page that lists
 * several things is made of these and nothing else, so it stays a list to
 * read and not a page of controls.
 *
 * @param valueIcons small icons drawn after the figure, for what words would say at more length
 * @param progress how far the thing has come towards its goal, from 0 to 1, drawn as a line along the bottom
 * of the row: the part reached in the row's colour, the rest in a light tint of it; null for a thing with no goal
 * @param feature whose colour the icon, figure and line take; by default the page's, else the main colour
 * @param liquid draws the line as a glass tube filling with moving water, for a thing that is drunk
 */
@Composable
fun ValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    valueIcons: List<ImageVector> = emptyList(),
    progress: Float? = null,
    feature: Feature? = LocalFeature.current,
    liquid: Boolean = false,
) {
    val reached = feature?.colour() ?: MaterialTheme.colorScheme.primary
    val wave = if (liquid) rememberWave() else null

    /** The line grows to its length, so a figure that has just gone up is seen to. */
    /** A row opens empty and fills to its share, so the progress is seen to happen each time the page opens. */
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }
    val share by animateFloatAsState(if (opened) progress ?: 0f else 0f, tween(FILL_MILLIS, delayMillis = FILL_DELAY_MILLIS), label = "row progress")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fieldCard()
            .drawBehind {
                if (progress != null) {
                    /**
                     * The line starts under the name, which is as far in as the row's
                     * own edge and its icon take it, and stops twice that far from the
                     * other end, so it sits under the name's side of the row.
                     */
                    val inset = (ScreenPadding - CardEdge + if (icon != null) BadgeSize + RowGap else 0.dp).toPx()
                    val y = size.height - ProgressStroke.toPx() * 4
                    val end = size.width - inset * 2
                    if (wave != null) {
                        waterTube(inset, end, y, share, reached, wave.value)
                    } else {
                        drawLine(reached.copy(alpha = PROGRESS_REST_TINT), Offset(inset, y), Offset(end, y), ProgressStroke.toPx(), StrokeCap.Round)
                        if (share > 0f) drawLine(reached, Offset(inset, y), Offset(inset + (end - inset) * share, y), ProgressStroke.toPx(), StrokeCap.Round)
                    }
                }
            }
            .heightIn(min = MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(start = ScreenPadding - CardEdge, end = RowGap, top = RowGap, bottom = RowGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (icon != null) IconBadge(icon, feature = feature)
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = EVEN_DIGITS),
            color = reached,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        valueIcons.forEach { RaisedIcon(it, reached) }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Figures drawn with every digit the same width, so a number that changes does not shift. */
private const val EVEN_DIGITS = "tnum"

/**
 * A small icon that looks raised, like the coloured tiles: its colour runs
 * from light at the top start to deep at the bottom end, and a soft shadow
 * sits just under it.
 */
@Composable
private fun RaisedIcon(icon: ImageVector, colour: Color) {
    val size = BadgeSize / 2 + RaisedGrow
    Box(contentAlignment = Alignment.Center) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color.Black.copy(alpha = RAISED_SHADOW),
            modifier = Modifier.size(size).offset(x = RaisedDrop / 2, y = RaisedDrop),
        )
        Icon(
            icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(size)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val paint = Brush.linearGradient(
                        listOf(lerp(colour, Color.White, PAPER_LIGHT * 1.4f), colour, lerp(colour, Color.Black, PAPER_DEEP * 2)),
                        start = Offset.Zero,
                        end = Offset(this.size.width, this.size.height),
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(paint, blendMode = BlendMode.SrcIn)
                    }
                },
        )
    }
}

private val RaisedGrow: Dp = 4.dp
private val RaisedDrop: Dp = 1.5.dp
private const val RAISED_SHADOW = 0.16f

/** How far the waves have travelled, as an angle that runs round and round. */
@Composable
private fun rememberWave(): State<Float> = rememberInfiniteTransition(label = "water").animateFloat(
    initialValue = 0f,
    targetValue = (2 * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(WAVE_MILLIS, easing = LinearEasing)),
    label = "wave",
)

/**
 * A glass tube from [start] to [end] around [middle], filled to [share]
 * with water that moves: a deeper colour at the bottom and a lighter one at
 * the top for depth, two waves on its surface running at different speeds,
 * a rounded front that rises and falls, a few bubbles drifting along, and a
 * shine along the glass. Drawn in [colour], the tracker's own.
 */
private fun DrawScope.waterTube(start: Float, end: Float, middle: Float, share: Float, colour: Color, phase: Float) {
    val height = TubeHeight.toPx()
    val top = middle - height / 2
    val tube = RoundRect(start, top, end, top + height, CornerRadius(height / 2))
    val glass = Path().apply { addRoundRect(tube) }

    /** The empty glass: a light wash of the colour, darker along its top edge as if the tube were round. */
    drawPath(glass, colour.copy(alpha = GLASS_TINT))
    drawPath(glass, Brush.verticalGradient(listOf(Color.Black.copy(alpha = GLASS_SHADE), Color.Transparent), startY = top, endY = top + height * 0.6f))

    if (share > 0f) {
        val front = start + (end - start) * share
        val amplitude = height * WAVE_HEIGHT
        clipPath(glass) {
            /** The back wave, lighter and slower, shows behind the front one. */
            drawPath(water(start, front, top, height, amplitude, phase * 0.7f + 1.3f, WAVE_LENGTH * 1.4f), colour.copy(alpha = BACK_WAVE))
            drawPath(
                water(start, front, top, height, amplitude, phase, WAVE_LENGTH),
                Brush.verticalGradient(
                    listOf(lerp(colour, Color.White, WATER_LIGHT), colour, lerp(colour, Color.Black, WATER_DEEP)),
                    startY = top,
                    endY = top + height,
                ),
            )
            /** Bubbles rise as they drift along, each at its own pace, and are not drawn past the front. */
            repeat(BUBBLES) { index ->
                val travel = ((phase / (2 * PI).toFloat()) * (1f + index * 0.37f) + index * 0.29f) % 1f
                val x = start + (front - start) * travel
                val y = top + height * (0.8f - 0.45f * travel)
                if (x < front - height / 2) drawCircle(Color.White.copy(alpha = BUBBLE_ALPHA), radius = height * (0.09f + 0.04f * (index % 2)), center = Offset(x, y))
            }
        }
    }
    /** The shine on the glass: a thin light line near its top, over the water. */
    drawLine(Color.White.copy(alpha = SHINE), Offset(start + height / 2, top + height * 0.28f), Offset(end - height / 2, top + height * 0.28f), height * 0.14f, StrokeCap.Round)
}

/** The water's shape: flat along the bottom, a wave along the top, and a rounded front that bulges and sways. */
private fun water(start: Float, front: Float, top: Float, height: Float, amplitude: Float, phase: Float, length: Float): Path = Path().apply {
    val bottom = top + height
    val level = top + height * WATER_LEVEL
    moveTo(start, bottom)
    lineTo(start, level)
    var x = start
    while (x < front) {
        lineTo(x, level + amplitude * sin(x / length + phase))
        x += WAVE_STEP
    }
    val sway = amplitude * sin(phase * 1.5f)
    quadraticTo(front + height * 0.45f, (level + bottom) / 2 + sway, front, bottom)
    close()
}

private val TubeHeight: Dp = 7.dp
private const val WAVE_MILLIS = 2_200
private const val WAVE_HEIGHT = 0.12f
private const val WAVE_LENGTH = 9f
private const val WAVE_STEP = 2f
private const val WATER_LEVEL = 0.22f
private const val GLASS_TINT = 0.13f
private const val GLASS_SHADE = 0.08f
private const val BACK_WAVE = 0.35f
private const val WATER_LIGHT = 0.35f
private const val WATER_DEEP = 0.18f
private const val BUBBLES = 4
private const val BUBBLE_ALPHA = 0.55f
private const val SHINE = 0.45f

/** A switch is drawn smaller than the stock one, to sit with the text beside it; the row around it is what is touched. */
const val SWITCH_SCALE = 0.8f

/**
 * A setting that is either on or off. The whole row is the touch target,
 * so the switch does not have to be hit exactly.
 *
 * @param detail one line under the label saying what "on" means
 * @param icon drawn at the start of the row
 * @param feature whose colour the icon takes
 */
@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    icon: ImageVector? = null,
    feature: Feature? = LocalFeature.current,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fieldCard()
            .heightIn(min = MinTouchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = ScreenPadding - CardEdge, vertical = RowGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (icon != null) IconBadge(icon, feature = feature)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        /** The row handles the tap, so the switch only shows the state and is not a second thing to focus. */
        AnujSwitch(checked = checked)
    }
}

/**
 * Several [FieldRow]s as lines of one card, with a thin rule between them
 * that starts where their words start. Fields that belong together (a
 * day, a time, a priority) then read as one block instead of a stack.
 * Each line is drawn with `card = false`.
 */
@Composable
fun FieldGroup(modifier: Modifier = Modifier, lines: List<@Composable () -> Unit>) {
    Column(modifier.fillMaxWidth().fieldCard()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(modifier = Modifier.padding(start = GroupRuleStart), color = MaterialTheme.colorScheme.outlineVariant)
            line()
        }
    }
}

/** Where the words of a field line start: its padding, its icon and the gap after it. */
private val GroupRuleStart: Dp = ScreenPadding - CardEdge + BadgeSize + RowGap

private const val FILL_MILLIS = 1_100
private const val FILL_DELAY_MILLIS = 450
