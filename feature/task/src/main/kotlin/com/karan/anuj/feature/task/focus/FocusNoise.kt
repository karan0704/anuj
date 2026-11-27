package com.karan.anuj.feature.task.focus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.karan.anuj.core.domain.task.FocusSound
import kotlin.random.Random

/**
 * Plays a steady noise made in code, with nothing to download: white (every
 * pitch alike), pink (softer at the top, like rain) or brown (deep, like a
 * waterfall). It plays as media, so the media volume sets how loud it is.
 */
internal class FocusNoise {
    private var track: AudioTrack? = null
    private var maker: Thread? = null
    private var playing: FocusSound = FocusSound.OFF

    /** Plays [sound], or stops when it is [FocusSound.OFF]; the same sound already playing goes on. */
    @Synchronized
    fun play(sound: FocusSound) {
        if (sound == playing) return
        stop()
        if (sound == FocusSound.OFF) return
        playing = sound
        val size = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2
        val out = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(size)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = out
        out.play()
        maker = Thread {
            val shape = Shaper(sound)
            val buffer = ShortArray(size / 2)
            while (!Thread.currentThread().isInterrupted && track === out) {
                for (i in buffer.indices) buffer[i] = (shape.next() * LOUDNESS * Short.MAX_VALUE).toInt().coerceIn(-Short.MAX_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                if (out.write(buffer, 0, buffer.size) < 0) break
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun stop() {
        playing = FocusSound.OFF
        maker?.interrupt()
        maker = null
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }

    /** Turns random numbers into the chosen colour of noise, each sample between -1 and 1. */
    private class Shaper(private val sound: FocusSound) {
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var brown = 0.0

        fun next(): Double {
            val white = Random.nextDouble(-1.0, 1.0)
            return when (sound) {
                FocusSound.WHITE, FocusSound.OFF -> white * WHITE_GAIN
                FocusSound.PINK -> {
                    // Paul Kellet's economy filter: three poles give pink noise within a decibel.
                    b0 = 0.99765 * b0 + white * 0.0990460
                    b1 = 0.96300 * b1 + white * 0.2965164
                    b2 = 0.57000 * b2 + white * 1.0526913
                    (b0 + b1 + b2 + white * 0.1848) * PINK_GAIN
                }
                FocusSound.BROWN -> {
                    brown = (brown + white * 0.02) / 1.02
                    brown * BROWN_GAIN
                }
            }
        }
    }

    private companion object {
        const val RATE = 22_050
        const val LOUDNESS = 0.5
        const val WHITE_GAIN = 0.3
        const val PINK_GAIN = 0.11
        const val BROWN_GAIN = 3.5
    }
}
