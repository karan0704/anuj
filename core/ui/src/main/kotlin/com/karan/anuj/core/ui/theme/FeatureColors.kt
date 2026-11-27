package com.karan.anuj.core.ui.theme

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Each part of the app has a colour of its own, so a row, a page or a
 * notification is known by its colour before its words are read: Water is
 * aqua wherever it shows, Steps green. The colour goes on icons, rings,
 * bars and figures; pages and cards keep the calm colours of the chosen
 * colour set. Tasks have no colour of their own and take the colour set's
 * main colour.
 *
 * @property light the colour on a light page, dark enough for an icon to read on white
 * @property dark the colour on a dark page, light enough to read on near-black
 * @property gardenLight the softer colour of the [Palette.GARDEN] look on a light page, at home on the cream paper
 * @property gardenDark the same on a dark page
 */
enum class Feature(val light: Color?, val dark: Color?, val gardenLight: Color?, val gardenDark: Color?) {
    TASKS(null, null, null, null),
    STEPS(Color(0xFF1E9E5A), Color(0xFF6FDDA0), Color(0xFF3C9A63), Color(0xFFA6DCBC)),
    WATER(Color(0xFF0098B9), Color(0xFF5CD6EE), Color(0xFF2A9DB5), Color(0xFF9FD8E4)),
    SLEEP(Color(0xFF4F55D1), Color(0xFFA9ADFF), Color(0xFF5E4BDB), Color(0xFFBAB8F2)),
    MEDITATION(Color(0xFF9160D0), Color(0xFFD1B3FF), Color(0xFF9C3FD9), Color(0xFFD9BDF0)),
    FOOD(Color(0xFF6E9400), Color(0xFFB9DB5C), Color(0xFF6BA81E), Color(0xFFBBD3A2)),
    WEIGHT(Color(0xFF8A6648), Color(0xFFD8B898), Color(0xFFA1662F), Color(0xFFD9C0AA)),
    PRESSURE(Color(0xFFD1345E), Color(0xFFFF97B0), Color(0xFFE0306A), Color(0xFFEDB0C1)),
    JOURNAL(Color(0xFF4F7493), Color(0xFFA2C3E0), Color(0xFF3D6E99), Color(0xFFB6C6D3)),
    FOCUS(Color(0xFFDD4146), Color(0xFFFF9A96), Color(0xFFE53935), Color(0xFFF5A9A4)),
    REMINDERS(Color(0xFFC07D00), Color(0xFFFFC857), Color(0xFFF08400), Color(0xFFF5C88C)),
    NOTES(Color(0xFFA08A00), Color(0xFFF0D85A), Color(0xFFE09400), Color(0xFFF0D48C)),
    INBOX(Color(0xFF3F6FD8), Color(0xFF9DB9FF), Color(0xFF2F6FE0), Color(0xFFA9C4EC)),
    AGENDA(Color(0xFF2E8F8A), Color(0xFF7FD6CF), Color(0xFF0E9F8E), Color(0xFF9BD8CD)),
    TRACK(Color(0xFFD9583B), Color(0xFFFFA58F), Color(0xFFE8505B), Color(0xFFF2B0B0)),
    SCREEN_TEXT(Color(0xFF0E8A7D), Color(0xFF6ED9C9), Color(0xFF00A090), Color(0xFF9FD3C9)),
    PLACES(Color(0xFF2B9348), Color(0xFF85D99A), Color(0xFF22A04B), Color(0xFFA9D9A6)),
    PHONE_USE(Color(0xFFB83C8C), Color(0xFFF59AD2), Color(0xFFD63A9A), Color(0xFFDDB0CF)),
    COMPANION(Color(0xFFD9822B), Color(0xFFFFC48A), Color(0xFFEF7F1A), Color(0xFFEEC49C)),
    VOICE(Color(0xFF6A5ACD), Color(0xFFBDB2FF), Color(0xFF6A52E0), Color(0xFFC2C0EC)),
    DISPLAY(Color(0xFFC2457A), Color(0xFFFF9FC6), Color(0xFFE04F8C), Color(0xFFE6B3C8)),
    LOCK(Color(0xFF5B6B7A), Color(0xFFB8C6D4), Color(0xFF50677D), Color(0xFFBCC7D1)),
    BACKUP(Color(0xFF1E88A8), Color(0xFF86D3EC), Color(0xFF1590C0), Color(0xFFA6CEDB)),
    TRASH(Color(0xFF7A6F69), Color(0xFFC9BDB6), Color(0xFF7D6E66), Color(0xFFCBC1BA)),
    PRIVACY(Color(0xFF2E7D5B), Color(0xFF8FD9B6), Color(0xFF1E9C66), Color(0xFFA7D3BC)),
}

/**
 * Which set of feature colours is in use. VIVID is the first, strong set;
 * GARDEN is soft and muted, made to sit with the flowers and leaves.
 * Assumption pending confirmation: GARDEN is tried on Home only.
 */
enum class Palette { VIVID, GARDEN }

/** The set of feature colours for what is drawn inside. */
val LocalPalette = compositionLocalOf { Palette.VIVID }

/** How strongly a feature's colour shows behind its icon: a wash that tells the colour without shouting. */
private const val TINT_LIGHT = 0.14f
private const val TINT_DARK = 0.22f
private const val HALF_BRIGHT = 0.5f

/** The feature's own colour, in the shade that reads on the page shown now. */
@Composable
fun Feature.colour(): Color {
    val darkPage = MaterialTheme.colorScheme.background.luminance() < HALF_BRIGHT
    val garden = LocalPalette.current == Palette.GARDEN
    val own = when {
        garden && darkPage -> gardenDark
        garden -> gardenLight
        darkPage -> dark
        else -> light
    }
    return own ?: MaterialTheme.colorScheme.primary
}

/** A soft wash of the feature's colour, for the patch behind its icon and the unreached part of a bar. */
@Composable
fun Feature.tint(): Color {
    val darkPage = MaterialTheme.colorScheme.background.luminance() < HALF_BRIGHT
    if (light == null) return MaterialTheme.colorScheme.primaryContainer
    return colour().copy(alpha = if (darkPage) TINT_DARK else TINT_LIGHT)
}

/** The feature a page belongs to; the shared parts inside it (badges, bars, figures) take its colour. */
val LocalFeature = compositionLocalOf<Feature?> { null }

/** Everything inside belongs to [feature] and is drawn in its colour. */
@Composable
fun FeatureColoured(feature: Feature, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFeature provides feature) {
        /** Buttons, progress, switches, pickers and sheets read the theme's main colour, so it becomes the feature's colour too and nothing on the page is left in another one. */
        if (feature.light == null) {
            content()
        } else {
            val colour = feature.colour()
            val tint = feature.tint()
            val on = if (colour.luminance() > 0.5f) Color(0xFF1B1D23) else Color.White
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    primary = colour,
                    onPrimary = on,
                    primaryContainer = tint,
                    onPrimaryContainer = colour,
                    secondaryContainer = tint,
                    onSecondaryContainer = colour,
                    surfaceTint = colour,
                    inversePrimary = colour,
                ),
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes,
                content = content,
            )
        }
    }
}

/** The colour of the page's feature, or the main colour where the page has none. */
@Composable
fun accentColour(): Color = LocalFeature.current?.colour() ?: MaterialTheme.colorScheme.primary

/** The soft patch behind an icon on a page of a feature, or the main colour's light container where the page has none. */
@Composable
fun accentPatch(): Color = LocalFeature.current?.tint() ?: MaterialTheme.colorScheme.primaryContainer

/** An icon drawn on [accentPatch]. */
@Composable
fun onAccentPatch(): Color = LocalFeature.current?.takeIf { it.light != null }?.colour() ?: MaterialTheme.colorScheme.onPrimaryContainer

/**
 * The app's gradient for whatever is chosen or is the main thing to tap:
 * the chosen part of a segmented choice, a main button, the + button, a
 * switch that is on, the chosen day, the band at the top of a sheet. It
 * runs corner to corner from a deep shade of the main colour, through the
 * main colour, towards the colour set's second colour, as in VanRakshak's
 * admin screens. On a page of a feature it runs within the feature's own
 * colour, so the page keeps one colour.
 */
@Composable
fun accentGradient(): Brush {
    val main = accentColour()
    val second = if (LocalFeature.current?.light != null) lerp(main, Color.White, FEATURE_GRADIENT_LIGHT) else MaterialTheme.colorScheme.tertiary
    return gradientOf(main, second)
}

/** The same gradient from any two colours: deep main, main, then most of the way to [second]. */
fun gradientOf(main: Color, second: Color): Brush = Brush.linearGradient(
    0f to lerp(main, Color.Black, GRADIENT_DEEP),
    GRADIENT_MIDDLE to main,
    1f to lerp(main, second, GRADIENT_END),
)

/** How much darker the gradient starts than the main colour. */
private const val GRADIENT_DEEP = 0.3f

/** Where along the gradient the main colour stands. */
private const val GRADIENT_MIDDLE = 0.55f

/** How far towards the second colour the gradient ends. */
private const val GRADIENT_END = 0.56f

/** On a feature's page the gradient ends in a lighter shade of the feature's colour. */
private const val FEATURE_GRADIENT_LIGHT = 0.3f
