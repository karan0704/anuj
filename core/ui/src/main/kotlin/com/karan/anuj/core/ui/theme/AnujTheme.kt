package com.karan.anuj.core.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Every colour set is made the same way from two colours: a main colour
 * for what is tapped and chosen, and a second one that goes with it (the
 * Geofence console's blue with its green). Pages are near white with the
 * faintest wash of the main colour, cards white, so the colours stay clear
 * and never muddy. The dark form lifts both colours so they read on a
 * near-black page.
 */
private fun lightSet(main: Color, second: Color): ColorScheme {
    val paper = lerp(Color.White, main, PAGE_WASH)
    return lightColorScheme(
        primary = main,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, main, CONTAINER),
        onPrimaryContainer = lerp(Color.Black, main, ON_CONTAINER),
        inversePrimary = lerp(main, Color.White, LIFT),
        secondary = lerp(main, Slate, SECOND_MUTE),
        onSecondary = Color.White,
        secondaryContainer = lerp(Color.White, main, CONTAINER * 0.7f),
        onSecondaryContainer = lerp(Color.Black, main, ON_CONTAINER),
        tertiary = second,
        onTertiary = Color.White,
        tertiaryContainer = lerp(Color.White, second, CONTAINER),
        onTertiaryContainer = lerp(Color.Black, second, ON_CONTAINER),
        background = paper,
        onBackground = Ink,
        surface = paper,
        onSurface = Ink,
        surfaceVariant = lerp(Color(0xFFE7E9EF), main, TINT),
        onSurfaceVariant = Color(0xFF4A4F5C),
        surfaceTint = main,
        inverseSurface = Color(0xFF2E3138),
        inverseOnSurface = Color(0xFFF1F2F6),
        error = Color(0xFFD32F2F),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF7A7F8C),
        outlineVariant = lerp(Color(0xFFD6D9E1), main, TINT),
        surfaceBright = paper,
        surfaceDim = lerp(Color(0xFFDADCE2), main, TINT),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(Color(0xFFF7F8FA), main, TINT / 2),
        surfaceContainer = lerp(Color(0xFFF1F2F5), main, TINT / 2),
        surfaceContainerHigh = lerp(Color(0xFFEBECF0), main, TINT / 2),
        surfaceContainerHighest = lerp(Color(0xFFE5E7EB), main, TINT / 2),
    )
}

private fun darkSet(main: Color, second: Color): ColorScheme {
    val bright = lerp(main, Color.White, LIFT)
    val brightSecond = lerp(second, Color.White, LIFT)
    val night = lerp(Color(0xFF111318), main, NIGHT_WASH)
    return darkColorScheme(
        primary = bright,
        onPrimary = lerp(Color.Black, main, ON_CONTAINER),
        primaryContainer = lerp(Color.Black, main, DARK_CONTAINER),
        onPrimaryContainer = lerp(Color.White, main, CONTAINER),
        inversePrimary = main,
        secondary = lerp(bright, Color(0xFFC3C7D2), SECOND_MUTE),
        onSecondary = Color(0xFF1E2128),
        secondaryContainer = lerp(Color(0xFF2A2D35), main, TINT * 2),
        onSecondaryContainer = lerp(Color.White, main, CONTAINER),
        tertiary = brightSecond,
        onTertiary = lerp(Color.Black, second, ON_CONTAINER),
        tertiaryContainer = lerp(Color.Black, second, DARK_CONTAINER),
        onTertiaryContainer = lerp(Color.White, second, CONTAINER),
        background = night,
        onBackground = Color(0xFFE4E6EC),
        surface = night,
        onSurface = Color(0xFFE4E6EC),
        surfaceVariant = lerp(Color(0xFF2A2D35), main, TINT),
        onSurfaceVariant = Color(0xFFC3C7D2),
        surfaceTint = bright,
        inverseSurface = Color(0xFFE4E6EC),
        inverseOnSurface = Color(0xFF2E3138),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8D919C),
        outlineVariant = lerp(Color(0xFF3F434D), main, TINT),
        surfaceBright = lerp(Color(0xFF373A42), main, TINT),
        surfaceDim = night,
        surfaceContainerLowest = lerp(Color(0xFF0C0E12), main, TINT / 2),
        surfaceContainerLow = lerp(Color(0xFF191B21), main, TINT / 2),
        surfaceContainer = lerp(Color(0xFF1D2026), main, TINT / 2),
        surfaceContainerHigh = lerp(Color(0xFF272A31), main, TINT / 2),
        surfaceContainerHighest = lerp(Color(0xFF32353C), main, TINT / 2),
    )
}

private val Ink = Color(0xFF1B1D23)
private val Slate = Color(0xFF5A5F6E)
private const val PAGE_WASH = 0.03f
private const val NIGHT_WASH = 0.05f
private const val CONTAINER = 0.16f
private const val DARK_CONTAINER = 0.45f
private const val ON_CONTAINER = 0.32f
private const val LIFT = 0.38f
private const val SECOND_MUTE = 0.45f
private const val TINT = 0.07f

/**
 * A named set of colours with a light and a dark form. The names of the
 * entries are kept from the first sets, because the choice is saved by
 * name; what each is called on screen is in the app's strings.
 */
enum class AnujPalette(private val main: Color, private val second: Color) {
    /** Ocean blue with sea green. */
    TEAL(Color(0xFF105AAA), Color(0xFF1B8755)),

    /** Deep indigo with coral. */
    IVORY(Color(0xFF3F51E0), Color(0xFFFF6B57)),

    /** Raspberry with violet. */
    CHAMPAGNE_ROSE(Color(0xFFD6336C), Color(0xFF7B4FE0)),

    /** Forest green with amber. */
    SAGE_STONE(Color(0xFF1E8E4E), Color(0xFFE09A00)),

    /** Violet with pink. */
    SOFT_LAVENDER(Color(0xFF6C3FE0), Color(0xFFE0479E)),

    /** Sunset orange with magenta. */
    WARM_MOCHA(Color(0xFFE8590C), Color(0xFFC2185B)),

    /** Sky blue with mint. */
    MISTY_BLUE(Color(0xFF0288D1), Color(0xFF00A887)),

    /** Coral with teal. */
    PEACH_DUSK(Color(0xFFE8473A), Color(0xFF12A4A0)),
    ;

    internal val light: ColorScheme by lazy { lightSet(main, second) }
    internal val dark: ColorScheme by lazy { darkSet(main, second) }

    /** The colour this set is known by. */
    fun accent(dark: Boolean): Color = (if (dark) this.dark else light).primary

    /** Every colour of the light or dark form, for a small picture of the app drawn in it. */
    fun scheme(dark: Boolean): ColorScheme = if (dark) this.dark else light

    /** This set's gradient, for its dot and its app icon: deep main colour, main colour, towards the second colour. */
    fun swatch(dark: Boolean): Brush = (if (dark) this.dark else light).let { gradientOf(it.primary, it.tertiary) }

    companion object {
        /**
         * The saved choice arrives by name, because this module does not know
         * the settings. A name it does not recognise, or none yet, is [TEAL].
         */
        fun named(name: String?): AnujPalette = entries.firstOrNull { it.name == name } ?: TEAL
    }
}

/**
 * @param textScaleFactor multiplied onto the phone's own font size setting, so
 * the app's text-size choice stacks with the system one instead of replacing it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnujTheme(
    darkTheme: Boolean,
    palette: AnujPalette = AnujPalette.TEAL,
    textScaleFactor: Float = 1f,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scaledDensity = Density(
        density = density.density,
        fontScale = density.fontScale * textScaleFactor,
    )
    /** Every tap shows Material's own press feedback, a ripple; each tappable part clips it to its rounded shape. */
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = if (darkTheme) palette.dark else palette.light,
            shapes = SoftShapes,
            content = content,
        )
    }
}

/**
 * No square corners anywhere. Material's own corners start at 4 dp (text
 * boxes, the message at the bottom, drop-down menus), which reads as a
 * square; every size here is soft, in steps up to the large sheets.
 */
private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
