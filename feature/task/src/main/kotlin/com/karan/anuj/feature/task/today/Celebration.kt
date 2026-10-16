package com.karan.anuj.feature.task.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.feature.task.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A short burst of colour and "All done for today" when the last task of
 * the day is ticked. It plays once, takes no taps, and goes by itself.
 */
@Composable
fun Celebration(onOver: () -> Unit, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val colours = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
    )
    /** Each bit flies out at its own angle and speed; fixed once, so the burst does not change as it plays. */
    val bits = remember { List(BITS) { Bit(angle = Random.nextFloat() * FULL_TURN, speed = MIN_SPEED + Random.nextFloat() * (1f - MIN_SPEED), colour = it % 4) } }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(BURST_MILLIS, easing = FastOutSlowInEasing))
        onOver()
    }
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxWidth().height(BurstHeight)) {
        Canvas(Modifier.fillMaxWidth().height(BurstHeight)) {
            val t = progress.value
            val reach = size.minDimension / 2
            bits.forEach { bit ->
                val distance = reach * bit.speed * t
                val centre = Offset(size.width / 2 + cos(bit.angle) * distance, size.height / 2 + sin(bit.angle) * distance + GRAVITY * t * t * reach)
                drawCircle(colours[bit.colour].copy(alpha = 1f - t), radius = BIT_RADIUS * density, center = centre)
            }
        }
        Text(
            stringResource(R.string.today_all_done),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .graphicsLayer { alpha = (1f - progress.value * progress.value).coerceIn(0f, 1f) }
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50))
                .padding(horizontal = RowGap * 2, vertical = RowGap),
        )
    }
}

private class Bit(val angle: Float, val speed: Float, val colour: Int)

private const val BITS = 28
private const val FULL_TURN = (2 * Math.PI).toFloat()
private const val MIN_SPEED = 0.45f
private const val GRAVITY = 0.35f
private const val BIT_RADIUS = 4f
private const val BURST_MILLIS = 1_600
private val BurstHeight = 220.dp
