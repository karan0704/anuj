package com.karan.anuj.feature.task.focus.chai

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.karan.anuj.feature.task.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/** The sounds Chai can make with its voice; each is a clip in `res/raw`. */
internal enum class ChaiClip { CHIRP1, CHIRP2, CHIRP3, PURR }

/**
 * The sounds around Chai, each a real recording in `res/raw` (BigSoundBank,
 * CC0): the bell inside the yarn ball, a sniff, the small squeak at the end
 * of a yawn. A cat walks, lands and washes almost without a sound, so those
 * stay silent.
 */
internal enum class ChaiEffect { JINGLE, SNIFF, SQUEAK }

/** Where Chai's sounds go: the voice now and then, by chance; the effects whenever sounds are on. */
internal interface ChaiSounds {
    /** Plays one of [clips] with the given chance for the "Rare" and the "Normal" setting. */
    fun voice(clips: List<ChaiClip>, rare: Float, normal: Float)

    fun effect(effect: ChaiEffect)

    /** The butterfly's wings, heard for as long as it is in the room. */
    fun flutter(on: Boolean)
}

/**
 * Chai, alive: where it stands, the springs that move it from one position
 * to the next, and the small moves every activity is made of. [step] moves
 * it on by one frame; [ChaiActs] picks what it does.
 *
 * The room is wider than the box on screen; [camera] is the room's x at the
 * box's left edge. It springs after Chai and always keeps the whole cat in
 * the box, unless a finger has just moved it ([pan], [fling]).
 */
internal class Chai(val sounds: ChaiSounds) {

    /** Bumped every frame; the drawing reads it, so only the drawing runs again. */
    var frame by mutableLongStateOf(0L)
        private set

    @get:StringRes
    var doing by mutableIntStateOf(R.string.chai_doing_waking)

    val pose = FloatArray(Part.entries.size).also { start -> (Positions.STAND + Positions.SIT).forEach { (k, v) -> start[k] = v } }
    private val goal = pose.copyOf()
    private val velocity = FloatArray(Part.entries.size)
    private var stiffness = 8f

    var x = WORLD_WIDTH / 2
        private set
    var camera = (WORLD_WIDTH - ROOM_WIDTH) / 2
        private set
    var facing = 1f
    var jump = 0f
        private set

    var time = 0f
        private set
    var breath = 0f
        private set
    var blinkUntil = 0f
        private set
    var earFlick = 0f
        private set
    var sleeping = false

    /** The belly's sway, added to its sag; it jiggles after each step and landing. */
    var belly = 0f
        private set

    /** The head's small bob with each step while walking. */
    var bob = 0f
        private set

    /** What the eyes follow, if anything. */
    var look: (() -> Offset)? = null

    val ball = Ball()
    val butterfly = Butterfly()
    val book = Book()

    private var nextBlink = 2f
    private var nextEarFlick = 0f
    private var walkPhase = 0f
    private var walk: Walk? = null
    private var hopping: Hop? = null
    private var nowMillis = 0L
    private var startedMillis = -1L
    private var lookAroundUntil = 0f
    private var cameraSpeed = 0f
    private var bellySpeed = 0f

    class Ball {
        var on = false
        var x = 300f
        var speed = 0f
        var turn = 0f
    }

    class Butterfly {
        var on = false
        var leaving = false
        var x = -20f
        var y = 80f
        var centreX = 200f
        var centreY = 90f
        var drift = 0f
        var t = 0f
    }

    /** The book Chai reads: shown in front of its paws, a page turning from 0 to 1. */
    class Book {
        var on = false
        var page = 0f
    }

    val walking: Boolean get() = walk != null

    private class Walk(val x: Float, val speed: Float, val done: CompletableDeferred<Unit>)

    private class Hop(val fromX: Float, val toX: Float, val height: Float, val startMillis: Long, val millis: Long, val done: CompletableDeferred<Unit>)

    /** Moves everything on by [dt] seconds; [now] is the frame time in milliseconds. */
    fun step(dt: Float, now: Long) {
        nowMillis = now
        if (startedMillis < 0) startedMillis = now
        time += dt
        breath += dt * if (sleeping) 1.6f else 2.6f
        if (earFlick > 0) earFlick = (earFlick - dt).coerceAtLeast(0f)
        if (!sleeping && pose[Part.EYE] > 0.5f && time > nextBlink) {
            blinkUntil = time + 0.14f
            nextBlink = time + rand(2.5f, 6f)
        }
        if (time > nextEarFlick) {
            earFlick = 0.35f
            nextEarFlick = time + rand(5f, 12f)
        }
        spring(dt)
        walk?.let { stepWalk(it, dt) } ?: run { bob *= exp(-dt * 8) }
        hopping?.let { stepHop(it, now) }
        stepBelly(dt)
        stepToys(dt)
        follow(dt)
        frame++
    }

    /* ---------- The view ---------- */

    /**
     * The view springs toward the middle of the cat, a little ahead of it
     * while it walks, and never lets its head or tail leave the box. After a
     * finger moved it, it glides on and slows for a few seconds first.
     */
    private fun follow(dt: Float) {
        val far = WORLD_WIDTH - ROOM_WIDTH
        if (time < lookAroundUntil) {
            camera += cameraSpeed * dt
            cameraSpeed *= exp(-dt * FLING_SLOWING)
            if (camera < 0f || camera > far) cameraSpeed = 0f
            camera = camera.coerceIn(0f, far)
            return
        }
        val nose = x + facing * FRONT_REACH
        val tail = x - facing * BACK_REACH
        val left = min(nose, tail) - VIEW_MARGIN
        val right = max(nose, tail) + VIEW_MARGIN
        val ahead = if (walking) facing * LOOK_AHEAD else 0f
        val target = ((left + right) / 2 + ahead - ROOM_WIDTH / 2)
            .coerceIn(right - ROOM_WIDTH, left)
            .coerceIn(0f, far)
        // A critically damped spring: quick, smooth, no overshoot.
        cameraSpeed += (CAMERA_PULL * (target - camera) - 2 * sqrt(CAMERA_PULL) * cameraSpeed) * dt
        camera += cameraSpeed * dt
        // Last guard: whatever the spring is doing, the whole cat stays in the box.
        camera = camera.coerceIn(min(right - ROOM_WIDTH + VIEW_MARGIN, left - VIEW_MARGIN), left - VIEW_MARGIN).coerceIn(0f, far)
    }

    /** A finger dragged the room by [by] room units. */
    fun pan(by: Float) {
        camera = (camera - by).coerceIn(0f, WORLD_WIDTH - ROOM_WIDTH)
        cameraSpeed = 0f
        lookAroundUntil = time + LOOK_AROUND_SECONDS
    }

    /** The finger let go moving at [speed] room units a second; the room glides on and slows. */
    fun fling(speed: Float) {
        cameraSpeed = -speed
        lookAroundUntil = time + LOOK_AROUND_SECONDS
    }

    /* ---------- The body ---------- */

    /** Each part springs toward its goal, with a slight overshoot and settle. */
    private fun spring(dt: Float) {
        val damping = 0.74f
        val subs = (stiffness * 1.8f * dt / 0.25f).toInt().coerceAtLeast(1)
        val h = dt / subs
        repeat(subs) {
            for (part in Part.entries) {
                if (walk != null && part.walked) continue
                val i = part.ordinal
                val w = stiffness * part.lag
                velocity[i] += (w * w * (goal[i] - pose[i]) - 2 * damping * w * velocity[i]) * h
                pose[i] += velocity[i] * h
            }
        }
    }

    /** The belly is a soft spring of its own: a footfall or a landing sets it swaying. */
    private fun stepBelly(dt: Float) {
        bellySpeed += (-BELLY_PULL * belly - BELLY_DAMPING * bellySpeed) * dt
        belly = (belly + bellySpeed * dt).coerceIn(-BELLY_MOST, BELLY_MOST)
    }

    private fun jolt(by: Float) {
        bellySpeed += by
    }

    /** Paws stay planted while the body passes over them, then lift in an arc. */
    private fun stepWalk(w: Walk, dt: Float) {
        val dx = w.x - x
        val v = w.speed * 55 * dt
        val stride = 30f
        val stance = 0.62f
        val before = walkPhase
        walkPhase += minOf(abs(dx), v) * stance / stride
        val s = walkPhase
        // A small sway of the belly each time a foot comes down, which is where its cycle starts again.
        if (floatArrayOf(0.75f, 0.25f, 0.5f, 0f).any { (before + it).toInt() != (s + it).toInt() }) jolt(STEP_JOLT * w.speed)
        fun legAt(offset: Float, base: Float): Pair<Float, Float> {
            val ph = (s + offset) % 1f
            if (ph < stance) return base + stride * (0.5f - ph / stance) to 0f
            val k = (ph - stance) / (1 - stance)
            return base + stride * (-0.5f + k) to sin(k * PI.toFloat()) * 8
        }
        val (fnx, fnh) = legAt(0.75f, 8f)
        val (ffx, ffh) = legAt(0.25f, 8f)
        val (bnx, bnh) = legAt(0.5f, 2f)
        val (bfx, bfh) = legAt(0f, 2f)
        val wave = sin(s * PI.toFloat() * 4)
        bob = sin(s * PI.toFloat() * 4 + 0.6f) * 1.4f
        setNow(
            mapOf(
                Part.NEAR_FRONT_X to fnx, Part.NEAR_FRONT_H to fnh, Part.FAR_FRONT_X to ffx, Part.FAR_FRONT_H to ffh,
                Part.NEAR_BACK_X to bnx, Part.NEAR_BACK_H to bnh, Part.FAR_BACK_X to bfx, Part.FAR_BACK_H to bfh,
                // The shoulders dip as a front paw takes the weight, the hips as a back one does.
                Part.HIP_Y to 62 + wave * 1.6f, Part.BODY_A to 0.04f + sin(s * PI.toFloat() * 4 + 1) * 0.03f, Part.ARCH to 3 + wave * 2,
            ),
        )
        if (abs(dx) <= v) {
            x = w.x
            walk = null
            setNow(Positions.STANDING_LEGS)
            w.done.complete(Unit)
        } else {
            x += sign(dx) * v
        }
    }

    /** In the air the body stretches; it lands squashed and springs back, the belly swaying. */
    private fun stepHop(hop: Hop, now: Long) {
        val k = ((now - hop.startMillis).toFloat() / hop.millis).coerceIn(0f, 1f)
        x = hop.fromX + (hop.toX - hop.fromX) * k
        jump = 4 * hop.height * k * (1 - k)
        goal[Part.STRETCH.ordinal] = sin(k * PI.toFloat()) * (hop.height / 40f).coerceAtMost(0.7f)
        if (k >= 1) {
            jump = 0f
            hopping = null
            setNow(mapOf(Part.STRETCH to -(hop.height / 50f).coerceIn(0.15f, 0.6f)))
            goal[Part.STRETCH.ordinal] = 0f
            jolt(LAND_JOLT * (hop.height / 30f).coerceIn(0.4f, 1.5f))
            hop.done.complete(Unit)
        }
    }

    private fun stepToys(dt: Float) {
        if (ball.on) {
            ball.x += ball.speed * dt * 60
            ball.speed *= 0.975f.pow(dt * 60)
            ball.turn += ball.speed * dt * 60 / 10
            if (ball.x < 16) {
                ball.x = 16f
                ball.speed = abs(ball.speed) * 0.6f
            }
            if (ball.x > WORLD_WIDTH - 16) {
                ball.x = WORLD_WIDTH - 16
                ball.speed = -abs(ball.speed) * 0.6f
            }
        }
        val fly = butterfly
        if (fly.on) {
            fly.t += dt
            if (!fly.leaving) {
                fly.x += (fly.centreX + sin(fly.t * 1.3f) * 34 - fly.x) * minOf(1f, dt * 2.5f)
                fly.y += (fly.centreY + sin(fly.t * 2.3f) * 16 - fly.y) * minOf(1f, dt * 2.5f)
            } else {
                fly.x += fly.drift * dt * 60
                fly.y -= dt * 55
                if (fly.y < -20) {
                    fly.on = false
                    sounds.flutter(false)
                }
            }
        }
    }

    /** Puts parts somewhere straight away, with no spring (used by the walk cycle). */
    private fun setNow(values: Position) {
        values.forEach { (k, v) ->
            pose[k] = v
            goal[k] = v
            velocity[k] = 0f
        }
    }

    /* ---------- Moves an activity is made of ---------- */

    /** Springs toward a new position and returns when it has mostly arrived. */
    suspend fun to(target: Position, millis: Long) {
        target.forEach { (k, v) -> goal[k] = v }
        stiffness = 5.4f / maxOf(0.08f, millis / 1000f) * rand(0.9f, 1.1f)
        delay((millis * 0.85f).toLong())
    }

    suspend fun walkTo(target: Float, speed: Float) {
        val tx = fit(target)
        facing = if (tx >= x) 1f else -1f
        val done = CompletableDeferred<Unit>()
        walk = Walk(tx, speed, done)
        done.await()
    }

    /** A hop; a high one is set up with a short crouch first, as a cat gathers itself before it jumps. */
    suspend fun hop(target: Float, height: Float, millis: Long) {
        if (height >= GATHER_FROM) {
            goal[Part.STRETCH.ordinal] = -0.35f
            delay(GATHER_MILLIS)
        }
        val done = CompletableDeferred<Unit>()
        hopping = Hop(x, fit(target), height, nowMillis, millis, done)
        done.await()
    }

    suspend fun waitFor(from: Long, until: Long = from) = delay(if (until > from) Random.nextLong(from, until) else from)

    fun minutes(): Float = if (startedMillis < 0) 0f else (nowMillis - startedMillis) / 60_000f

    fun faceToward(targetX: Float) {
        facing = if (targetX >= x) 1f else -1f
    }

    /**
     * The nearest place to [target] where Chai fits in the room, head and
     * tail, whichever way it faces: it turns on the spot (chasing its tail),
     * so it must fit both ways round.
     */
    fun fit(target: Float): Float = target.coerceIn(FRONT_REACH + EDGE, WORLD_WIDTH - FRONT_REACH - EDGE)

    fun rand(from: Float, until: Float) = from + Random.nextFloat() * (until - from)

    private companion object {
        const val VIEW_MARGIN = 10f
        const val LOOK_AHEAD = 40f
        const val CAMERA_PULL = 9f
        const val FLING_SLOWING = 2.5f
        const val LOOK_AROUND_SECONDS = 4f
        const val EDGE = 8f
        const val BELLY_PULL = 160f
        const val BELLY_DAMPING = 7f
        const val BELLY_MOST = 7f
        const val STEP_JOLT = 14f
        const val LAND_JOLT = 70f
        const val GATHER_FROM = 20f
        const val GATHER_MILLIS = 120L
    }
}
