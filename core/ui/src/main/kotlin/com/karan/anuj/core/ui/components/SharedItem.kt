package com.karan.anuj.core.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** The app shell's shared-transition frame, around every screen; null where there is none (previews, tests). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The coming and going of the screen this is drawn on, provided by its route. */
val LocalRouteScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Marks something that is the same item on two screens, such as a task's
 * row and the task's own screen: on opening, the row grows into the screen,
 * and on going back the screen shrinks into the row (a container
 * transform). Without the frame around it, it does nothing.
 *
 * @param key the same on both screens and different for every item
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedItem(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val route = LocalRouteScope.current ?: return this
    return with(shared) {
        this@sharedItem.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = route,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
