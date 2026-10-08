package com.karan.anuj.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/** How strongly the main colour tints the top of the page, and how far down the tint runs before it is gone. */
private const val WASH_STRENGTH = 0.10f
private val WashHeight = 320.dp

/**
 * The frame every full screen sits in.
 *
 * It draws behind the status and navigation bars and keeps content clear of
 * them, and it lifts the content above the keyboard when the keyboard opens,
 * so a focused field and the button under it are never covered. The bottom
 * bar does not ride up with the keyboard; it stays underneath it, the way a
 * tab bar behaves in a chat app.
 *
 * The inner padding is marked as consumed before [imePadding] is applied, so
 * the keyboard only adds the space the bottom bar has not already taken.
 */
@Composable
fun AnujScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = topBar,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
    ) { inner ->
        val wash = MaterialTheme.colorScheme.primary.copy(alpha = WASH_STRENGTH)
        val page = MaterialTheme.colorScheme.background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Brush.verticalGradient(listOf(wash, page), endY = WashHeight.toPx())) }
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding(),
            content = content,
        )
    }
}
