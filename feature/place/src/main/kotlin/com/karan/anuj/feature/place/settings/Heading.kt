package com.karan.anuj.feature.place.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** How far the heading must turn, in degrees, before the map is told; smaller turns are the hand shaking. */
private const val HEADING_STEP = 3f

/** How much of each new reading is taken in, so the beam turns smoothly instead of jittering. */
private const val SMOOTHING = 0.2f

/**
 * Which way the phone points, and whether its compass is sure of it.
 *
 * @property degrees from north: 0 north, 90 east
 * @property unsure the phone reports its compass as poorly set (near metal,
 *   or not yet moved in a figure of eight); the beam is then drawn wider, as
 *   map apps draw it
 */
internal data class CompassReading(val degrees: Float, val unsure: Boolean)

/**
 * Which way the top of the phone points, read from the phone's rotation
 * sensor while the map is shown, as map apps do for the beam on the blue
 * dot. Null on a phone without the sensor, or until the first reading.
 * Nothing is stored.
 */
@Composable
internal fun rememberHeading(): CompassReading? {
    val context = LocalContext.current
    var heading by remember { mutableStateOf<CompassReading?>(null) }
    DisposableEffect(context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val matrix = FloatArray(9)
        val angles = FloatArray(3)
        var smooth: Float? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, angles)
                val reading = (Math.toDegrees(angles[0].toDouble()).toFloat() + FULL) % FULL
                val last = smooth
                /** Smoothing goes the short way round, so 359° to 1° is a turn of 2°, not 358°. */
                val next = if (last == null) reading else (last + SMOOTHING * shortTurn(last, reading) + FULL) % FULL
                smooth = next
                val unsure = event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
                val shown = heading
                if (shown == null || shown.unsure != unsure || abs(shortTurn(shown.degrees, next)) >= HEADING_STEP) {
                    heading = CompassReading(next, unsure)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotation != null) sensors.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors?.unregisterListener(listener) }
    }
    return heading
}

private const val FULL = 360f

/** The turn from [from] to [to] the short way round, from -180 to 180 degrees. */
private fun shortTurn(from: Float, to: Float): Float = ((to - from + FULL * 1.5f) % FULL) - FULL / 2

/**
 * The beam that shows which way the phone faces: a wedge that fades out
 * from the blue dot, pointing up in the picture and turned on the map.
 *
 * @param wide drawn wider while the compass is unsure, as map apps do
 */
internal fun headingBeam(context: Context, colour: Int, wide: Boolean): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (BEAM_DP * density).roundToInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val middle = size / 2f
    val half = if (wide) BEAM_HALF_WIDTH_UNSURE else BEAM_HALF_WIDTH
    val wedge = Path().apply {
        moveTo(middle, middle)
        lineTo(middle - size * half, 0f)
        quadTo(middle, -size * BEAM_ROUND, middle + size * half, 0f)
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            middle,
            middle,
            middle,
            intArrayOf(withAlpha(colour, BEAM_NEAR), withAlpha(colour, 0)),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    Canvas(bitmap).drawPath(wedge, paint)
    return bitmap
}

private fun withAlpha(colour: Int, alpha: Int) = (colour and 0x00FFFFFF) or (alpha shl 24)

private const val BEAM_DP = 96
private const val BEAM_HALF_WIDTH = 0.26f
private const val BEAM_HALF_WIDTH_UNSURE = 0.46f
private const val BEAM_ROUND = 0.08f
private const val BEAM_NEAR = 0xAA
