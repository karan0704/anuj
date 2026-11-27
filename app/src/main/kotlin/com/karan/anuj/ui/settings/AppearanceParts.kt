package com.karan.anuj.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.domain.settings.ColourStyle
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.MinTouchTarget
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.theme.AnujPalette
import com.karan.anuj.icon.AppIcon

/*
 * The top of Settings › Appearance, after Discord's Appearance page: the
 * theme picked from small pictures of the app, and the home-screen icon
 * picked from the icons themselves.
 */

private val TileCorner = 14.dp

/** The gap between a chosen tile or icon and the ring around it; the ring's corner is the inner corner plus this, so the curves run side by side. */
private val RingGap = 6.dp
private val RingWidth = 3.dp
private val EdgeWidth = 1.dp
private val TickSize = 22.dp

/** A tile is a little taller than wide, like a phone. */
private const val TILE_SHAPE = 0.8f

/**
 * Three tiles, each a small picture of the app in that theme; Same as phone
 * is half light and half dark. A tap takes that theme at once.
 *
 * @param palette the chosen colour set, so the pictures are drawn in it
 */
@Composable
internal fun ThemeTiles(selected: ThemeMode, palette: AnujPalette, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val light = palette.scheme(dark = false)
    val dark = palette.scheme(dark = true)
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(RowGap)) {
        ThemeMode.entries.forEach { mode ->
            val chosen = mode == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(TileCorner + RingGap))
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(mode) }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(TILE_SHAPE)
                        .ring(chosen, TileCorner),
                ) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(TileCorner))
                            .border(EdgeWidth, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(TileCorner)),
                    ) {
                        when (mode) {
                            ThemeMode.LIGHT -> drawApp(light, lightPage = true)
                            ThemeMode.DARK -> drawApp(dark, lightPage = false)
                            ThemeMode.SYSTEM -> {
                                drawApp(light, lightPage = true)
                                val lowerRight = Path().apply {
                                    moveTo(size.width, 0f)
                                    lineTo(size.width, size.height)
                                    lineTo(0f, size.height)
                                    close()
                                }
                                clipPath(lowerRight) { drawApp(dark, lightPage = false) }
                            }
                        }
                    }
                    if (chosen) Tick(Modifier.align(Alignment.TopEnd).padding(RingGap + RowGap / 2))
                }
                Text(
                    stringResource(mode.labelRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = RowGap / 2, bottom = RowGap / 2),
                )
            }
        }
    }
}

/** The ring around what is chosen, set off from it by [RingGap]; nothing is drawn around the others, but the room is kept so nothing jumps. */
@Composable
private fun Modifier.ring(chosen: Boolean, innerCorner: Dp): Modifier =
    this
        .then(if (chosen) Modifier.border(RingWidth, MaterialTheme.colorScheme.primary, RoundedCornerShape(innerCorner + RingGap)) else Modifier)
        .padding(RingGap)

/** A small round tick in the main colour, on the chosen tile. */
@Composable
private fun Tick(modifier: Modifier) {
    Box(
        modifier.size(TickSize).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(TickSize - RingGap))
    }
}

/**
 * A small picture of an app page in [scheme]: a title, two cards with an
 * icon patch and two lines of words, and the tab bar with the chosen tab.
 * The cards are drawn as `fieldCard` draws them: white with an edge on a
 * light page, a lighter tint on a dark one.
 */
private fun DrawScope.drawApp(scheme: ColorScheme, lightPage: Boolean) {
    val w = size.width
    val h = size.height
    val card = if (lightPage) scheme.surfaceContainerLowest else scheme.surfaceVariant
    val words = scheme.onSurfaceVariant.copy(alpha = WORDS_ALPHA)
    val round = CornerRadius(w * CARD_ROUND)
    drawRect(scheme.background)
    drawRoundRect(scheme.onSurface.copy(alpha = TITLE_ALPHA), Offset(w * SIDE, h * 0.08f), Size(w * 0.45f, h * 0.05f), CornerRadius(h))
    listOf(0.2f, 0.45f).forEach { top ->
        val cardTop = h * top
        val cardHeight = h * 0.2f
        drawRoundRect(card, Offset(w * SIDE, cardTop), Size(w * (1 - 2 * SIDE), cardHeight), round)
        if (lightPage) drawRoundRect(scheme.outlineVariant, Offset(w * SIDE, cardTop), Size(w * (1 - 2 * SIDE), cardHeight), round, style = Stroke(1f))
        val badge = cardHeight * 0.22f
        drawCircle(scheme.primary.copy(alpha = BADGE_ALPHA), badge, Offset(w * 0.24f, cardTop + cardHeight / 2))
        drawRoundRect(words, Offset(w * 0.38f, cardTop + cardHeight * 0.3f), Size(w * 0.42f, cardHeight * 0.14f), CornerRadius(h))
        drawRoundRect(words, Offset(w * 0.38f, cardTop + cardHeight * 0.56f), Size(w * 0.28f, cardHeight * 0.14f), CornerRadius(h))
    }
    val barTop = h * 0.8f
    val barHeight = h * 0.12f
    drawRoundRect(card, Offset(w * SIDE, barTop), Size(w * (1 - 2 * SIDE), barHeight), CornerRadius(barHeight / 2))
    listOf(0.28f, 0.5f, 0.72f).forEachIndexed { index, x ->
        val tab = Offset(w * x, barTop + barHeight / 2)
        if (index == 0) {
            drawRoundRect(scheme.primary.copy(alpha = CHOSEN_TAB_ALPHA), Offset(tab.x - barHeight * 0.7f, tab.y - barHeight * 0.3f), Size(barHeight * 1.4f, barHeight * 0.6f), CornerRadius(barHeight))
        }
        drawCircle(if (index == 0) scheme.primary else words, barHeight * 0.14f, tab)
    }
}

/** How far the picture's cards stand in from its sides, as a share of its width. */
private const val SIDE = 0.1f
private const val CARD_ROUND = 0.06f
private const val TITLE_ALPHA = 0.7f
private const val WORDS_ALPHA = 0.45f
private const val BADGE_ALPHA = 0.8f
private const val CHOSEN_TAB_ALPHA = 0.22f

private val IconCorner = 14.dp

/** The adaptive icon's picture is 108 units across, of which the launcher shows the middle 72. */
private const val ICON_BLEED = 108f / 72f

/**
 * The home-screen icons to pick from: the first one, and one on each colour
 * set's gradient, each drawn as the launcher draws it. The chosen one's name
 * stands under the row, as under the colour dots.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppIconRow(selected: AppIcon, onSelect: (AppIcon) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
            verticalArrangement = Arrangement.spacedBy(ChipSpacing),
        ) {
            AppIcon.entries.forEach { icon ->
                val chosen = icon == selected
                val name = stringResource(R.string.app_icon_named, icon.label())
                Box(
                    modifier = Modifier
                        .size(MinTouchTarget)
                        .clip(RoundedCornerShape(IconCorner + RingGap))
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(icon) })
                        .semantics { contentDescription = name }
                        .ring(chosen, IconCorner),
                    contentAlignment = Alignment.Center,
                ) {
                    val shape = RoundedCornerShape(IconCorner)
                    Box(
                        Modifier.fillMaxSize().clip(shape).background(icon.backdrop()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.requiredSize((MinTouchTarget - RingGap * 2) * ICON_BLEED),
                        )
                    }
                }
            }
        }
        Text(
            text = selected.label(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** What an icon is called: the first one is Classic, the others take their colour set's name. */
@Composable
private fun AppIcon.label(): String =
    palette?.let { stringResource(ColourStyle.valueOf(it.name).labelRes()) } ?: stringResource(R.string.app_icon_classic)

/** The icon's background as the launcher shows it: the first icon's plain colour, or the colour set's gradient in its light form. */
@Composable
private fun AppIcon.backdrop(): Brush =
    palette?.swatch(dark = false) ?: SolidColor(colorResource(R.color.launcher_background))
