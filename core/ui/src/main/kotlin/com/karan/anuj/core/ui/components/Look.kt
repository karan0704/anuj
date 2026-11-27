package com.karan.anuj.core.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/** What is drawn on the page behind the cards of the first screen. */
enum class DoodleStyle { OFF, GARDEN, SPORTS, RIDES, SCIENCE, TECH, MEDICAL, FARM, FOCUS, CUSTOM }

/** A picture the user added for the page background; a drawing from an SVG is a single shape, so it is tinted to the page's soft ink. */
class DoodlePicture(val image: ImageBitmap, val tint: Boolean)

/** How much of the page shows through a card, from 0 (none) to 1 (as much as stays readable). */
val LocalSeeThrough = staticCompositionLocalOf { 0.3f }

/** How strongly the background drawings show, from 0 (faint) to 1 (bold). */
val LocalDrawingStrength = staticCompositionLocalOf { 0.5f }

val LocalDoodleStyle = staticCompositionLocalOf { DoodleStyle.GARDEN }
val LocalCustomDoodles = staticCompositionLocalOf<List<DoodlePicture>> { emptyList() }
