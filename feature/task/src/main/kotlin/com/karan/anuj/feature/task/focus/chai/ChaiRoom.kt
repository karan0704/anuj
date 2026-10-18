package com.karan.anuj.feature.task.focus.chai

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.task.CompanionSound
import com.karan.anuj.feature.task.R
import kotlin.random.Random

/**
 * Chai, the orange cartoon cat, in a small room of its own: a body double
 * for focus. It keeps itself busy, gets calmer and sleepier as the focus time
 * goes on, and never asks for attention. Its sounds are soft and follow
 * [sound]: Off keeps it silent, Rare plays its steps and play sounds quietly
 * and its voice seldom. The room is wider than the box and follows Chai; a
 * sideways drag looks around.
 */
@Composable
fun ChaiRoom(sound: CompanionSound, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val currentSound by rememberUpdatedState(sound)
    val voice = remember { ChaiVoice(context) }
    DisposableEffect(voice) { onDispose { voice.release() } }
    val chai = remember {
        Chai(
            object : ChaiSounds {
                override fun voice(clips: List<ChaiClip>, rare: Float, normal: Float) {
                    val chance = when (currentSound) {
                        CompanionSound.OFF -> 0f
                        CompanionSound.RARE -> rare
                        CompanionSound.NORMAL -> normal
                    }
                    if (Random.nextFloat() < chance) voice.play(clips.random())
                }

                override fun effect(effect: ChaiEffect) {
                    when (currentSound) {
                        CompanionSound.OFF -> Unit
                        CompanionSound.RARE -> voice.play(effect, quiet = true)
                        CompanionSound.NORMAL -> voice.play(effect, quiet = false)
                    }
                }

                override fun flutter(on: Boolean) {
                    voice.flutter(on && currentSound != CompanionSound.OFF, quiet = currentSound == CompanionSound.RARE)
                }
            },
        )
    }

    LaunchedEffect(chai) { ChaiActs(chai).live() }
    LaunchedEffect(chai) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            chai.step(((now - last) / NANOS_PER_SECOND).coerceAtMost(LONGEST_STEP), now / NANOS_PER_MILLI)
            last = now
        }
    }

    val scheme = MaterialTheme.colorScheme
    val colours = RoomColours(
        wall = scheme.surfaceContainerLow,
        floor = scheme.surfaceContainerHigh,
        rug = scheme.surfaceContainerHighest,
        accent = scheme.primary,
        dark = scheme.surface.luminance() < HALF,
    )
    val shape = RoundedCornerShape(RoomCorner)
    val description = stringResource(R.string.chai_description, stringResource(chai.doing))
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ROOM_WIDTH / ROOM_HEIGHT)
            .clip(shape)
            .border(1.5.dp, scheme.outlineVariant, shape)
            .pointerInput(chai) {
                // A drag moves the room under the finger; let go moving and it glides on and slows.
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = { chai.fling(tracker.calculateVelocity().x * ROOM_WIDTH / size.width) },
                ) { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    chai.pan(dragAmount * ROOM_WIDTH / size.width)
                }
            }
            .semantics { contentDescription = description },
    ) {
        chai.frame
        drawChaiRoom(chai, colours)
    }
}

/** Chai's clips, loaded once into a [SoundPool] and played soft. */
private class ChaiVoice(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()

    private val ids = ChaiClip.entries.associateWith { clip ->
        val raw = when (clip) {
            ChaiClip.CHIRP1 -> R.raw.chai_chirp1
            ChaiClip.CHIRP2 -> R.raw.chai_chirp2
            ChaiClip.CHIRP3 -> R.raw.chai_chirp3
            ChaiClip.PURR -> R.raw.chai_purr
        }
        pool.load(context, raw, 1)
    }

    private val effects = ChaiEffect.entries.associateWith { effect ->
        when (effect) {
            ChaiEffect.STEP -> listOf(R.raw.chai_step1, R.raw.chai_step2, R.raw.chai_step3)
            ChaiEffect.LAND -> listOf(R.raw.chai_land)
            ChaiEffect.BAT -> listOf(R.raw.chai_bat)
            ChaiEffect.ROLL -> listOf(R.raw.chai_roll)
            ChaiEffect.SWISH -> listOf(R.raw.chai_swish)
            ChaiEffect.YAWN -> listOf(R.raw.chai_yawn)
            ChaiEffect.LICK -> listOf(R.raw.chai_lick1, R.raw.chai_lick2)
            ChaiEffect.SNIFF -> listOf(R.raw.chai_sniff)
        }.map { pool.load(context, it, 1) }
    }

    private val wings = pool.load(context, R.raw.chai_flutter, 1)
    private var wingsPlaying = 0

    fun play(clip: ChaiClip) {
        ids[clip]?.let { pool.play(it, VOLUME, VOLUME, 1, 0, 1f) }
    }

    /** An effect, a little different each time: one of its takes, its pitch varied slightly. */
    fun play(effect: ChaiEffect, quiet: Boolean) {
        val take = effects[effect]?.randomOrNull() ?: return
        val loud = (if (effect == ChaiEffect.STEP) STEP_VOLUME else EFFECT_VOLUME) * if (quiet) QUIET else 1f
        pool.play(take, loud, loud, 0, 0, Random.nextDouble(LOWEST_PITCH, HIGHEST_PITCH).toFloat())
    }

    /** The butterfly's wings: a soft loop, started and stopped with the butterfly. */
    fun flutter(on: Boolean, quiet: Boolean) {
        if (wingsPlaying != 0) pool.stop(wingsPlaying)
        wingsPlaying = 0
        if (on) {
            val loud = WINGS_VOLUME * if (quiet) QUIET else 1f
            wingsPlaying = pool.play(wings, loud, loud, 0, -1, 1f)
        }
    }

    fun release() = pool.release()

    private companion object {
        const val MAX_STREAMS = 4
        const val VOLUME = 0.35f
        const val STEP_VOLUME = 0.22f
        const val EFFECT_VOLUME = 0.4f
        const val WINGS_VOLUME = 0.18f
        const val QUIET = 0.6f
        const val LOWEST_PITCH = 0.92
        const val HIGHEST_PITCH = 1.08
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000f
private const val NANOS_PER_MILLI = 1_000_000L
private const val LONGEST_STEP = 0.05f
private const val HALF = 0.5f
private val RoomCorner = 22.dp
