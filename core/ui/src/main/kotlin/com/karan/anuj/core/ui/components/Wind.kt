package com.karan.anuj.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.launch

/**
 * The air a scroll stirs up, as a lean in degrees: while a page moves the
 * garden's leaves and flowers bend against the movement, the way grass
 * bends beside a passing train, and when it stops they spring back and
 * wobble to rest. Read it only while drawing, so the bending redraws the
 * decoration and not the page.
 */
class ScrollWind internal constructor(private val lean: Animatable<Float, *>?) {
    /** The lean now, in degrees; 0 when nothing moves. */
    val degrees: Float get() = lean?.value ?: 0f

    companion object {
        /** No air at all, for a page that does not scroll. */
        val Still = ScrollWind(null)
    }
}

/** The wind of the page being drawn; still where no scrolling page provides one. */
val LocalScrollWind = staticCompositionLocalOf { ScrollWind.Still }

/** The most a scroll can bend the garden, either way. */
private const val MOST_LEAN = 14f

/** How many degrees of lean one pixel of scroll in one step gives. */
private const val LEAN_PER_PIXEL = 0.35f

/**
 * A scroll watcher for a page: it passes every scroll on untouched and turns
 * the speed of it into [ScrollWind].
 *
 * @return the connection to add to the page's scroll chain, and the wind it makes
 */
@Composable
internal fun rememberScrollWind(): Pair<NestedScrollConnection, ScrollWind> {
    val scope = rememberCoroutineScope()
    return remember {
        val lean = Animatable(0f)
        val connection = object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val push = (consumed.y * LEAN_PER_PIXEL).coerceIn(-MOST_LEAN, MOST_LEAN)
                if (push != 0f) {
                    scope.launch {
                        /** Each step of the scroll sets the lean afresh; the last one, left alone, springs back with a wobble. */
                        lean.animateTo(push, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
                        lean.animateTo(0f, spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessVeryLow))
                    }
                }
                return Offset.Zero
            }
        }
        connection to ScrollWind(lean)
    }
}
