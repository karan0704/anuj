package com.karan.anuj.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.R
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.core.ui.theme.colour
import com.karan.anuj.core.ui.theme.tint
import kotlinx.coroutines.delay

/** One part of the app on the first page: its colour, its icon, its name. */
private class Part(val feature: Feature, val icon: ImageVector, @StringRes val name: Int)

private val Parts = listOf(
    Part(Feature.TASKS, Icons.Filled.CheckCircle, R.string.intro_part_tasks),
    Part(Feature.REMINDERS, Icons.Filled.Notifications, R.string.intro_part_reminders),
    Part(Feature.NOTES, Icons.AutoMirrored.Filled.StickyNote2, R.string.intro_part_notes),
    Part(Feature.STEPS, Icons.AutoMirrored.Filled.DirectionsWalk, R.string.intro_part_steps),
    Part(Feature.WATER, Icons.Filled.WaterDrop, R.string.intro_part_water),
    Part(Feature.SLEEP, Icons.Filled.Bedtime, R.string.intro_part_sleep),
    Part(Feature.FOCUS, Icons.Filled.Timer, R.string.intro_part_focus),
    Part(Feature.PLACES, Icons.Filled.Place, R.string.intro_part_places),
    Part(Feature.SCREEN_TEXT, Icons.Filled.DocumentScanner, R.string.intro_part_screen_text),
)

private const val PARTS_PER_ROW = 3
private const val POP_EVERY_MILLIS = 70L
private const val POPPED_FROM = 0.6f
private val TileSize: Dp = 64.dp
private val TileCorner: Dp = 20.dp
private val TileIcon: Dp = 30.dp
private val BigBadge: Dp = 96.dp
private val LineBadge: Dp = 44.dp
private val Dot: Dp = 8.dp
private val WideDot: Dp = 22.dp

/**
 * The pages that say what Anuj is before anything is asked: everything in
 * one place, private by design, made for an ADHD brain. Each comes in with
 * its parts springing up one after another, so the first look is lively
 * and not a wall of words.
 *
 * @param page which of the three pages, from 0
 * @param pages how many pages the walk-through has in all, for the dots
 * @param index this page's place among all of them
 */
@Composable
internal fun IntroPage(page: Int, pages: Int, index: Int, onNext: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(ScreenPadding)) {
        Column(
            modifier = Modifier.weight(1f).glideScroll(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (page) {
                0 -> EverythingPage()
                1 -> PrivatePage()
                else -> MadeForPage()
            }
        }
        PageDots(pages, index, Modifier.align(Alignment.CenterHorizontally).padding(vertical = RowGap))
        PrimaryButton(text = stringResource(R.string.intro_next), icon = Icons.AutoMirrored.Filled.ArrowForward, onClick = onNext)
    }
}

/** A part springs up from small and see-through after [order] others, so the parts arrive one by one. */
@Composable
private fun Modifier.popIn(order: Int): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(order * POP_EVERY_MILLIS)
        shown = true
    }
    val share by animateFloatAsState(
        if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "pop in",
    )
    return graphicsLayer {
        val scale = POPPED_FROM + (1 - POPPED_FROM) * share
        scaleX = scale
        scaleY = scale
        alpha = share.coerceIn(0f, 1f)
    }
}

@Composable
private fun Heading(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(RowGap))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Spacer(Modifier.height(GroupGap))
}

/** Page one: a grid of the parts of the app, each in its own colour. */
@Composable
private fun EverythingPage() {
    Heading(stringResource(R.string.intro_everything_title), stringResource(R.string.intro_everything_body))
    Parts.chunked(PARTS_PER_ROW).forEachIndexed { row, parts ->
        Row(horizontalArrangement = Arrangement.spacedBy(GroupGap), modifier = Modifier.padding(bottom = RowGap)) {
            parts.forEachIndexed { column, part ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TextGap),
                    modifier = Modifier.width(TileSize + RowGap).popIn(row * PARTS_PER_ROW + column),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(TileSize).clip(RoundedCornerShape(TileCorner)).background(part.feature.tint()),
                    ) {
                        Icon(part.icon, contentDescription = null, tint = part.feature.colour(), modifier = Modifier.size(TileIcon))
                    }
                    Text(stringResource(part.name), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

/** Page two: the privacy promise, each point a line of its own. */
@Composable
private fun PrivatePage() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(BigBadge).popIn(0).clip(CircleShape).background(Feature.PRIVACY.tint()),
    ) {
        Icon(Icons.Filled.Shield, contentDescription = null, tint = Feature.PRIVACY.colour(), modifier = Modifier.size(BigBadge / 2))
    }
    Spacer(Modifier.height(GroupGap))
    Heading(stringResource(R.string.intro_private_title), stringResource(R.string.intro_private_body))
    PointLine(Feature.PRIVACY, Icons.Filled.PersonOff, R.string.data_no_account, R.string.intro_private_account, 1)
    PointLine(Feature.PRIVACY, Icons.Filled.CloudOff, R.string.data_no_server, R.string.intro_private_server, 2)
    PointLine(Feature.PRIVACY, Icons.Filled.Block, R.string.data_no_reports, R.string.intro_private_reports, 3)
    Spacer(Modifier.height(RowGap))
    Text(
        stringResource(R.string.intro_private_map),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.popIn(4),
    )
}

/** Page three: what makes the app fit a mind that wanders. */
@Composable
private fun MadeForPage() {
    Heading(stringResource(R.string.intro_made_title), stringResource(R.string.intro_made_body))
    PointLine(Feature.TASKS, Icons.Filled.TouchApp, R.string.intro_made_thumb, R.string.intro_made_thumb_detail, 0)
    PointLine(Feature.REMINDERS, Icons.Filled.Notifications, R.string.intro_made_gentle, R.string.intro_made_gentle_detail, 1)
    PointLine(Feature.FOCUS, Icons.Filled.Timer, R.string.intro_made_start, R.string.intro_made_start_detail, 2)
    PointLine(Feature.COMPANION, Icons.Filled.Pets, R.string.intro_made_chai, R.string.intro_made_chai_detail, 3)
}

/** One point: a coloured icon, a short line, a grey line under it. */
@Composable
private fun PointLine(feature: Feature, icon: ImageVector, @StringRes title: Int, @StringRes detail: Int, order: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier.fillMaxWidth().padding(vertical = TextGap * 2).popIn(order),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(LineBadge).clip(RoundedCornerShape(LineBadge / 3)).background(feature.tint()),
        ) {
            Icon(icon, contentDescription = null, tint = feature.colour(), modifier = Modifier.size(LineBadge / 2))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TextGap)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Where the walk-through is: a dot per page, the current one long and in the main colour. */
@Composable
internal fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(TextGap * 2), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        repeat(count) { at ->
            val width by animateFloatAsState(if (at == current) WideDot.value else Dot.value, label = "dot width")
            Box(
                Modifier
                    .size(width = width.dp, height = Dot)
                    .clip(CircleShape)
                    .background(if (at == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}
