package com.karan.anuj.ui.guide

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import com.karan.anuj.R
import com.karan.anuj.core.ui.components.Tour
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.TourPictureHeight
import com.karan.anuj.core.ui.components.TourStep
import com.karan.anuj.core.ui.components.TourTargets

/** The tours the guide offers, each a short walk through one part of the app. */
enum class TourKey(@StringRes val title: Int) {
    TASKS(R.string.tour_tasks),
    NOTES(R.string.tour_notes),
    ADD_TASK(R.string.tour_add_task),
    PLACES(R.string.tour_places),
    STEPS(R.string.tour_steps),
    SLEEP(R.string.tour_sleep),
    WATER(R.string.tour_water),
    SCREEN_TEXT(R.string.tour_screen_text),
}

/*
 * The places a stop can ask the app to go to before it points; the app
 * turns them into its routes (AnujApp). The targets are the keys the
 * screens mark their controls with (TourTargets, and the Places and Track
 * keys below).
 */
const val TOUR_PLACE_TASKS = "tab.HOME"
const val TOUR_PLACE_NOTES = "tab.NOTES"
const val TOUR_PLACE_PLACES = "places"
const val TOUR_PLACE_TRACK = "track"
const val TOUR_PLACE_TRACKER = "tracker."

@Composable
private fun step(
    @StringRes title: Int,
    @StringRes body: Int,
    target: String? = null,
    place: String? = null,
    waitFor: String? = null,
    picture: (@Composable () -> Unit)? = null,
) = TourStep(stringResource(title), stringResource(body), target, place, waitFor, picture)

/**
 * Making a practice task by hand: the plus button, Task, the name already
 * typed, a time, a priority, Add task. Each stop waits for the tap.
 */
@Composable
private fun makeTask() = listOf(
    step(R.string.tour_make_1_title, R.string.tour_make_1_body, target = TourTargets.ADD, place = TOUR_PLACE_TASKS, waitFor = TourEvents.ADD_OPENED),
    step(R.string.tour_make_2_title, R.string.tour_make_2_body, target = TourTargets.ADD_TASK, waitFor = TourEvents.TASK_CHOSEN),
    step(R.string.tour_make_3_title, R.string.tour_make_3_body, target = TourTargets.QUICK_NAME),
    step(R.string.tour_make_4_title, R.string.tour_make_4_body, target = TourTargets.QUICK_TIME, waitFor = TourEvents.WHEN_SET),
    step(R.string.tour_make_5_title, R.string.tour_make_5_body, target = TourTargets.QUICK_PRIORITY, waitFor = TourEvents.PRIORITY_SET),
    step(R.string.tour_make_6_title, R.string.tour_make_6_body, target = TourTargets.QUICK_ADD, waitFor = TourEvents.TASK_ADDED),
)

/** Every tour, with its words in the user's language. Most are practice: the user does each step on the real controls. */
@Composable
fun rememberTours(): Map<TourKey, Tour> {
    val practiceTask = stringResource(R.string.tour_practice_task)
    val tasks = makeTask() + listOf(
        step(R.string.tour_tick_title, R.string.tour_tick_body, target = TourTargets.PRACTICE_TICK, place = TOUR_PLACE_TASKS, waitFor = TourEvents.TASK_DONE),
        step(R.string.tour_tasks_end_title, R.string.tour_tasks_end_body),
    )
    val add = makeTask() + step(R.string.tour_add_end_title, R.string.tour_add_end_body)
    val notes = listOf(
        step(R.string.tour_make_1_title, R.string.tour_notes_1_body, target = TourTargets.ADD, place = TOUR_PLACE_NOTES, waitFor = TourEvents.ADD_OPENED),
        step(R.string.tour_notes_2_title, R.string.tour_notes_2_body, target = TourTargets.ADD_NOTE, waitFor = TourEvents.NOTE_OPENED),
        step(R.string.tour_notes_3_title, R.string.tour_notes_3_body),
        step(R.string.tour_notes_4_title, R.string.tour_notes_4_body),
    )
    val places = listOf(
        step(R.string.tour_places_1_title, R.string.tour_places_1_body, target = "places.map", place = TOUR_PLACE_PLACES),
        step(R.string.tour_places_2_title, R.string.tour_places_2_body, target = "places.save", waitFor = TourEvents.PLACE_SHEET),
        step(R.string.tour_places_3_title, R.string.tour_places_3_body, target = TourTargets.PLACE_SAVE, waitFor = TourEvents.PLACE_SAVED),
        step(R.string.tour_places_4_title, R.string.tour_places_4_body, target = "places.gear"),
    )
    val steps = listOf(
        step(R.string.tour_steps_1_title, R.string.tour_steps_1_body, target = "track.STEPS", place = TOUR_PLACE_TRACK),
        step(R.string.tour_steps_2_title, R.string.tour_steps_2_body, target = TourTargets.DOCK, place = TOUR_PLACE_TRACKER + "STEPS", waitFor = TourEvents.TRACK_SHEET),
        step(R.string.tour_steps_3_title, R.string.tour_steps_3_body, target = TourTargets.TRACK_FIELD),
        step(R.string.tour_steps_4_title, R.string.tour_steps_4_body, target = TourTargets.TRACK_SAVE, waitFor = TourEvents.TRACK_ADDED),
        step(R.string.tour_entry_end_title, R.string.tour_entry_end_body),
    )
    val sleep = listOf(
        step(R.string.tour_sleep_1_title, R.string.tour_sleep_1_body, target = "track.SLEEP", place = TOUR_PLACE_TRACK),
        step(R.string.tour_sleep_2_title, R.string.tour_sleep_2_body, target = TourTargets.DOCK, place = TOUR_PLACE_TRACKER + "SLEEP", waitFor = TourEvents.TRACK_SHEET),
        step(R.string.tour_sleep_3_title, R.string.tour_sleep_3_body, target = TourTargets.TRACK_AMOUNT, waitFor = TourEvents.TRACK_ADDED),
        step(R.string.tour_entry_end_title, R.string.tour_entry_end_body),
    )
    val water = listOf(
        step(R.string.tour_water_1_title, R.string.tour_water_1_body, target = "track.WATER", place = TOUR_PLACE_TRACK),
        step(R.string.tour_water_2_title, R.string.tour_water_2_body, target = TourTargets.DOCK, place = TOUR_PLACE_TRACKER + "WATER", waitFor = TourEvents.TRACK_ADDED),
        step(R.string.tour_entry_end_title, R.string.tour_entry_end_body),
    )
    val screenText = listOf(
        step(R.string.tour_text_1_title, R.string.tour_text_1_body, picture = { ScreenTextDemo(phase = 0) }),
        step(R.string.tour_text_2_title, R.string.tour_text_2_body, picture = { ScreenTextDemo(phase = 1) }),
        step(R.string.tour_text_3_title, R.string.tour_text_3_body, picture = { ScreenTextDemo(phase = 2) }),
        step(R.string.tour_text_4_title, R.string.tour_text_4_body),
    )
    return mapOf(
        TourKey.TASKS to Tour(tasks, practice = practiceTask),
        TourKey.NOTES to Tour(notes),
        TourKey.ADD_TASK to Tour(add, practice = practiceTask),
        TourKey.PLACES to Tour(places, practice = stringResource(R.string.tour_practice_place)),
        TourKey.STEPS to Tour(steps),
        TourKey.SLEEP to Tour(sleep),
        TourKey.WATER to Tour(water),
        TourKey.SCREEN_TEXT to Tour(screenText),
    )
}

/** The first tour, offered once: a welcome, then the practice task, then where the other tours are. */
@Composable
fun rememberWelcomeTour(tours: Map<TourKey, Tour>): Tour {
    val hello = step(R.string.tour_welcome_title, R.string.tour_welcome_body)
    val more = step(R.string.tour_more_title, R.string.tour_more_body)
    val tasks = tours.getValue(TourKey.TASKS)
    return Tour(listOf(hello) + tasks.steps + more, practice = tasks.practice)
}

/**
 * A small phone that acts out taking text from the screen, which starts
 * from the power button outside the app and so cannot be pointed at.
 * [phase] 0: the power button is held; 1: the frame opens over the text and
 * its corner is dragged; 2: To Inbox and Copy are offered.
 */
@Composable
private fun ScreenTextDemo(phase: Int) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val body = MaterialTheme.colorScheme.surface
    val pulse by rememberInfiniteTransition(label = "demo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(DEMO_PULSE_MILLIS, easing = LinearEasing), RepeatMode.Reverse),
        label = "demo",
    )
    val frame = remember(phase) { Animatable(0f) }
    LaunchedEffect(phase) { if (phase >= 1) frame.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }

    Canvas(modifier = Modifier.fillMaxWidth().height(TourPictureHeight)) {
        val phoneW = size.height * 0.62f
        val left = (size.width - phoneW) / 2
        val phone = Size(phoneW, size.height)
        drawRoundRect(body, Offset(left, 0f), phone, CornerRadius(16f))
        drawRoundRect(ink, Offset(left, 0f), phone, CornerRadius(16f), style = Stroke(3f))
        /** Lines of text on the phone's screen. */
        repeat(DEMO_LINES) { line ->
            val y = size.height * (0.18f + line * 0.12f)
            val width = phoneW * if (line % 2 == 0) 0.7f else 0.55f
            drawLine(ink.copy(alpha = 0.5f), Offset(left + phoneW * 0.12f, y), Offset(left + phoneW * 0.12f + width, y), strokeWidth = 5f)
        }
        when (phase) {
            0 -> drawRoundRect(
                accent.copy(alpha = 0.4f + 0.6f * pulse),
                Offset(left + phoneW - 2f, size.height * 0.3f),
                Size(8f, size.height * 0.16f),
                CornerRadius(4f),
            )
            else -> {
                val grow = frame.value
                val top = size.height * 0.3f
                val frameH = size.height * 0.12f + size.height * 0.2f * grow
                val frameLeft = left + phoneW * 0.08f
                val frameW = phoneW * (0.5f + 0.34f * grow)
                drawRoundRect(accent.copy(alpha = 0.15f), Offset(frameLeft, top), Size(frameW, frameH), CornerRadius(8f))
                drawRoundRect(accent, Offset(frameLeft, top), Size(frameW, frameH), CornerRadius(8f), style = Stroke(3f))
                drawCircle(accent, radius = 7f, center = Offset(frameLeft + frameW, top + frameH))
                if (phase >= 2) {
                    val barY = size.height * 0.82f
                    drawRoundRect(ink.copy(alpha = 0.25f), Offset(left + phoneW * 0.1f, barY), Size(phoneW * 0.36f, size.height * 0.1f), CornerRadius(10f))
                    drawRoundRect(
                        accent.copy(alpha = 0.5f + 0.5f * pulse),
                        Offset(left + phoneW * 0.54f, barY),
                        Size(phoneW * 0.36f, size.height * 0.1f),
                        CornerRadius(10f),
                    )
                }
            }
        }
    }
}

private const val DEMO_PULSE_MILLIS = 700
private const val DEMO_LINES = 6
