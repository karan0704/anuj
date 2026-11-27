package com.karan.anuj.core.ui.components

import com.karan.anuj.core.ui.theme.accentGradient
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.ui.theme.accentColour

/**
 * The on and off switch, drawn by the app so it looks raised and moves with
 * life: the track fills with the page's colour as a gradient when on, the
 * round knob rides across with a small bounce and a soft shadow under it,
 * and a tick shows in the knob once it is on. With no [onChange] it only
 * shows the state, for a row that is itself the thing tapped.
 */
@Composable
fun AnujSwitch(checked: Boolean, modifier: Modifier = Modifier, onChange: ((Boolean) -> Unit)? = null) {
    val accent = accentColour()
    val gradient = accentGradient()
    val off = MaterialTheme.colorScheme.outlineVariant
    val outline = MaterialTheme.colorScheme.outline
    val move by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "switch knob",
    )
    val fill = move.coerceIn(0f, 1f)
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(TrackWidth, TrackHeight)
            .then(if (onChange != null) Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange) else Modifier)
            .clip(shape)
            .drawBehind {
                drawRect(off.copy(alpha = 0.55f))
                drawRect(gradient, alpha = fill)
                /** A faint darker edge along the top, as if the track were a groove the knob sits in. */
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent), endY = size.height * 0.5f))
            }
            .border(1.dp, lerp(outline, accent, fill), shape),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = Edge + Travel * move)
                .size(Knob)
                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.4f))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE8EAF0)))),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp).alpha(fill))
        }
    }
}

private val TrackWidth = 44.dp
private val TrackHeight = 26.dp
private val Knob = 20.dp
private val Edge = 3.dp
private val Travel = TrackWidth - Knob - Edge * 2
