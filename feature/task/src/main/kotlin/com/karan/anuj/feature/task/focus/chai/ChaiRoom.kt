package com.karan.anuj.feature.task.focus.chai

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
 * [sound]; Off keeps it silent.
 */
@Composable
fun ChaiRoom(sound: CompanionSound, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val currentSound by rememberUpdatedState(sound)
    val voice = remember { ChaiVoice(context) }
    DisposableEffect(voice) { onDispose { voice.release() } }
    val chai = remember {
        Chai { clips, rare, normal ->
            val chance = when (currentSound) {
                CompanionSound.OFF -> 0f
                CompanionSound.RARE -> rare
                CompanionSound.NORMAL -> normal
            }
            if (Random.nextFloat() < chance) voice.play(clips.random())
        }
    }

    LaunchedEffect(chai) { chai.live() }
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
            .semantics { contentDescription = description },
    ) {
        chai.frame
        drawChaiRoom(chai, colours)
    }
}

/** Chai's clips, loaded once into a [SoundPool] and played soft. */
private class ChaiVoice(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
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

    fun play(clip: ChaiClip) {
        ids[clip]?.let { pool.play(it, VOLUME, VOLUME, 1, 0, 1f) }
    }

    fun release() = pool.release()

    private companion object {
        const val VOLUME = 0.35f
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000f
private const val NANOS_PER_MILLI = 1_000_000L
private const val LONGEST_STEP = 0.05f
private const val HALF = 0.5f
private val RoomCorner = 22.dp
