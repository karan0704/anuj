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
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The sounds Chai can make with its voice; each is a clip in `res/raw`. */
internal enum class ChaiClip { CHIRP1, CHIRP2, CHIRP3, PURR }

/** The sounds of Chai moving and playing; each is a clip in `res/raw`, made in code. */
internal enum class ChaiEffect { STEP, LAND, BAT, ROLL, SWISH }

/** Where Chai's sounds go: the voice now and then, by chance; the effects whenever sounds are on. */
internal interface ChaiSounds {
    /** Plays one of [clips] with the given chance for the "Rare" and the "Normal" setting. */
    fun voice(clips: List<ChaiClip>, rare: Float, normal: Float)

    fun effect(effect: ChaiEffect)
}

/**
 * Chai, alive: where it stands, what it is doing, and the springs that move
 * it from one position to the next. [step] moves it on by one frame; [live]
 * runs for as long as Chai is on screen and picks one thing to do after
 * another, by itself, never asking for attention.
 *
 * The room is wider than the box on screen; [camera] is the room's x at the
 * box's left edge, and it glides to keep Chai in sight, unless a finger has
 * just moved it ([pan]).
 */
internal class Chai(private val sounds: ChaiSounds) {

    /** Bumped every frame; the drawing reads it, so only the drawing runs again. */
    var frame by mutableLongStateOf(0L)
        private set

    @get:StringRes
    var doing by mutableIntStateOf(R.string.chai_doing_waking)
        private set

    val pose = FloatArray(Part.entries.size).also { start -> (Positions.STAND + Positions.SIT).forEach { (k, v) -> start[k] = v } }
    private val goal = pose.copyOf()
    private val velocity = FloatArray(Part.entries.size)
    private var stiffness = 8f

    var x = WORLD_WIDTH / 2
        private set
    var camera = (WORLD_WIDTH - ROOM_WIDTH) / 2
        private set
    var facing = 1f
        private set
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
        private set

    /** What the eyes follow, if anything. */
    var look: (() -> Offset)? = null
        private set

    val ball = Ball()
    val butterfly = Butterfly()

    private var nextBlink = 2f
    private var nextEarFlick = 0f
    private var walkPhase = 0f
    private var walk: Walk? = null
    private var hopping: Hop? = null
    private var nowMillis = 0L
    private var startedMillis = -1L
    private var lookAroundUntil = 0f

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
        walk?.let { stepWalk(it, dt) }
        hopping?.let { stepHop(it, now) }
        stepToys(dt)
        follow(dt)
        frame++
    }

    /** The view glides after Chai once it walks out of the middle of the box; a finger's drag holds it for a while. */
    private fun follow(dt: Float) {
        if (time < lookAroundUntil) return
        val middle = x + facing * (FRONT_REACH - BACK_REACH) / 2
        val off = middle - (camera + ROOM_WIDTH / 2)
        val target = if (abs(off) > FOLLOW_SLACK) camera + off - sign(off) * FOLLOW_SLACK else camera
        camera += (target - camera) * minOf(1f, dt * FOLLOW_SPEED)
        camera = camera.coerceIn(0f, WORLD_WIDTH - ROOM_WIDTH)
    }

    /** A finger dragged the room by [by] room units; the view stays where it was put for a few seconds. */
    fun pan(by: Float) {
        camera = (camera - by).coerceIn(0f, WORLD_WIDTH - ROOM_WIDTH)
        lookAroundUntil = time + LOOK_AROUND_SECONDS
    }

    /**
     * The nearest place to [target] where Chai fits in the room, head and
     * tail, whichever way it faces: it turns on the spot (chasing its tail),
     * so it must fit both ways round.
     */
    private fun fit(target: Float): Float = target.coerceIn(FRONT_REACH + EDGE, WORLD_WIDTH - FRONT_REACH - EDGE)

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

    /** Paws stay planted while the body passes over them, then lift in an arc. */
    private fun stepWalk(w: Walk, dt: Float) {
        val dx = w.x - x
        val v = w.speed * 55 * dt
        val stride = 30f
        val stance = 0.62f
        val before = walkPhase
        walkPhase += minOf(abs(dx), v) * stance / stride
        val s = walkPhase
        // A paw sound each time a foot comes down, which is where its cycle starts again.
        if (floatArrayOf(0.75f, 0.25f, 0.5f, 0f).any { (before + it).toInt() != (s + it).toInt() }) sounds.effect(ChaiEffect.STEP)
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
        setNow(
            mapOf(
                Part.NEAR_FRONT_X to fnx, Part.NEAR_FRONT_H to fnh, Part.FAR_FRONT_X to ffx, Part.FAR_FRONT_H to ffh,
                Part.NEAR_BACK_X to bnx, Part.NEAR_BACK_H to bnh, Part.FAR_BACK_X to bfx, Part.FAR_BACK_H to bfh,
                Part.HIP_Y to 62 + wave * 1.6f, Part.BODY_A to 0.04f + sin(s * PI.toFloat() * 4 + 1) * 0.02f, Part.ARCH to 3 + wave * 2,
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

    private fun stepHop(hop: Hop, now: Long) {
        val k = ((now - hop.startMillis).toFloat() / hop.millis).coerceIn(0f, 1f)
        x = hop.fromX + (hop.toX - hop.fromX) * k
        jump = 4 * hop.height * k * (1 - k)
        if (k >= 1) {
            jump = 0f
            hopping = null
            sounds.effect(ChaiEffect.LAND)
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
                if (fly.y < -20) fly.on = false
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
    private suspend fun to(target: Position, millis: Long) {
        target.forEach { (k, v) -> goal[k] = v }
        stiffness = 5.4f / maxOf(0.08f, millis / 1000f) * rand(0.9f, 1.1f)
        delay((millis * 0.85f).toLong())
    }

    private suspend fun walkTo(target: Float, speed: Float) {
        val tx = fit(target)
        facing = if (tx >= x) 1f else -1f
        val done = CompletableDeferred<Unit>()
        walk = Walk(tx, speed, done)
        done.await()
    }

    private suspend fun hop(target: Float, height: Float, millis: Long) {
        val done = CompletableDeferred<Unit>()
        hopping = Hop(x, fit(target), height, nowMillis, millis, done)
        done.await()
    }

    private suspend fun waitFor(from: Long, until: Long = from) = delay(if (until > from) Random.nextLong(from, until) else from)

    private fun minutes(): Float = if (startedMillis < 0) 0f else (nowMillis - startedMillis) / 60_000f

    private fun faceToward(targetX: Float) {
        facing = if (targetX >= x) 1f else -1f
    }

    /* ---------- Things Chai does by itself ---------- */

    private suspend fun lookAround() {
        doing = R.string.chai_doing_looking
        to(Positions.SIT, 700)
        repeat(2 + Random.nextInt(3)) {
            val spot = Offset(camera + rand(20f, ROOM_WIDTH - 20), rand(30f, 160f))
            look = { spot }
            to(mapOf(Part.HEAD_A to rand(-0.15f, 0.15f), Part.FACE_TURN to rand(0.4f, 1f)), 500)
            waitFor(1200, 2600)
        }
        look = null
        sounds.voice(listOf(ChaiClip.CHIRP1, ChaiClip.CHIRP2), 0.15f, 0.4f)
    }

    private suspend fun wander() {
        doing = R.string.chai_doing_wandering
        to(Positions.STAND, 500)
        var target = rand(FRONT_REACH, WORLD_WIDTH - FRONT_REACH)
        if (abs(target - x) < 120) target = if (x > WORLD_WIDTH / 2) x - rand(150f, 300f) else x + rand(150f, 300f)
        walkTo(target, rand(0.8f, 1.2f))
        to(if (Random.nextFloat() < 0.6f) Positions.SIT else Positions.STAND, 700)
        waitFor(800, 1800)
    }

    private suspend fun playBall() {
        doing = R.string.chai_doing_ball
        if (!ball.on) {
            // The ball comes in from the side with more room, rolling toward Chai.
            val side = if (x < WORLD_WIDTH / 2) 1f else -1f
            ball.on = true
            ball.x = x + side * BALL_START
            ball.speed = -side * 3.2f
            sounds.effect(ChaiEffect.ROLL)
        }
        look = { Offset(ball.x, FLOOR - 10) }
        to(Positions.SIT, 500)
        delay(900)
        repeat(2 + Random.nextInt(2)) {
            faceToward(ball.x)
            to(Positions.CROUCH, 400)
            repeat(3) {
                // The bottom wiggle before a pounce.
                to(mapOf(Part.HIP_Y to 36f, Part.BODY_A to -0.1f, Part.TAIL_WAVE to 0.9f), 130)
                to(mapOf(Part.HIP_Y to 41f, Part.BODY_A to -0.04f), 130)
            }
            faceToward(ball.x)
            val landing = ball.x - facing * 74
            coroutineScope {
                val leap = async { to(Positions.LEAP, 180) }
                hop(landing, 36f, 520)
                leap.await()
            }
            to(Positions.CROUCH, 160)
            ball.speed = facing * rand(2.5f, 5f)
            sounds.effect(ChaiEffect.BAT)
            sounds.effect(ChaiEffect.ROLL)
            sounds.voice(listOf(ChaiClip.CHIRP1, ChaiClip.CHIRP3), 0.2f, 0.5f)
            waitFor(300, 600)
            // A couple of paw bats while chasing it.
            faceToward(ball.x)
            to(Positions.STAND, 220)
            walkTo(ball.x - facing * 74, 2.2f)
            to(Positions.CROUCH, 160)
            to(mapOf(Part.NEAR_FRONT_X to 36f, Part.NEAR_FRONT_H to 30f, Part.EAR to 0.35f), 140)
            to(mapOf(Part.NEAR_FRONT_X to 32f, Part.NEAR_FRONT_H to 0f), 110)
            ball.speed = facing * rand(1.5f, 3.5f)
            sounds.effect(ChaiEffect.BAT)
            sounds.effect(ChaiEffect.ROLL)
            delay(400)
        }
        to(Positions.SIT + (Part.HAPPY to 1f), 700)
        delay(1200)
        to(mapOf(Part.HAPPY to 0f), 200)
        look = null
    }

    private suspend fun groom() {
        doing = R.string.chai_doing_washing
        to(Positions.SIT, 600)
        to(mapOf(Part.PAW to 1f, Part.HEAD_DY to -12f, Part.HEAD_A to 0.18f, Part.EYE to 0.35f), 500)
        repeat(4 + Random.nextInt(4)) {
            to(mapOf(Part.HEAD_A to 0.28f, Part.HEAD_DY to -10f), 170)
            to(mapOf(Part.HEAD_A to 0.14f, Part.HEAD_DY to -13f), 170)
        }
        // A wipe over the ear.
        to(mapOf(Part.HEAD_A to -0.2f, Part.HEAD_DX to 8f), 350)
        to(mapOf(Part.HEAD_A to 0.1f, Part.HEAD_DX to 4f), 350)
        to(mapOf(Part.PAW to 0f, Part.EYE to 1f, Part.HEAD_A to 0f), 450)
        waitFor(700, 1500)
    }

    private suspend fun stretch() {
        doing = R.string.chai_doing_stretching
        to(Positions.STAND, 500)
        to(Positions.BOW, 1000)
        to(mapOf(Part.MOUTH to 1f, Part.EYE to 0f, Part.EAR to 0.5f), 500)
        delay(900)
        to(mapOf(Part.MOUTH to 0f, Part.EYE to 1f, Part.EAR to 0f), 400)
        to(Positions.STAND, 700)
        to(mapOf(Part.NEAR_BACK_X to -30f, Part.NEAR_BACK_H to 6f, Part.TAIL_BASE to 1.2f), 500)
        to(mapOf(Part.NEAR_BACK_X to 2f, Part.NEAR_BACK_H to 0f, Part.TAIL_BASE to 0.9f), 500)
        to(Positions.SIT, 700)
    }

    private suspend fun loaf() {
        doing = R.string.chai_doing_loafing
        to(Positions.SIT, 600)
        to(Positions.LOAF, 1000)
        repeat(2 + Random.nextInt(3)) {
            waitFor(1500, 3000)
            // A slow, trusting blink.
            to(mapOf(Part.EYE to 0.08f), 600)
            delay(500)
            to(mapOf(Part.EYE to 1f), 600)
        }
        to(Positions.SIT, 900)
    }

    private suspend fun nap() {
        doing = R.string.chai_doing_napping
        to(Positions.SIT, 600)
        to(Positions.LOAF, 900)
        to(Positions.CURL, 1300)
        sleeping = true
        sounds.voice(listOf(ChaiClip.PURR), 0.3f, 0.6f)
        try {
            waitFor(12_000 + (minutes() * 600).toLong().coerceAtMost(20_000), 22_000 + (minutes() * 600).toLong().coerceAtMost(20_000))
        } finally {
            sleeping = false
        }
        to(mapOf(Part.EYE to 1f, Part.EAR to 0f, Part.HEAD_DY to -6f, Part.HEAD_DX to 12f, Part.HEAD_A to 0f), 900)
        to(mapOf(Part.MOUTH to 1f, Part.EYE to 0f), 500)
        delay(700)
        to(mapOf(Part.MOUTH to 0f, Part.EYE to 1f), 400)
        to(Positions.SIT, 900)
    }

    private suspend fun watchButterfly() {
        doing = R.string.chai_doing_butterfly
        to(Positions.SIT, 500)
        butterfly.apply {
            on = true
            leaving = false
            t = 0f
            this.x = if (this@Chai.x < camera + ROOM_WIDTH / 2) camera + ROOM_WIDTH + 10 else camera - 10
            y = 40f
            centreX = this@Chai.x + facing * 40
            centreY = 80f
        }
        look = { Offset(butterfly.x, butterfly.y) }
        to(mapOf(Part.EAR to 0f, Part.FACE_TURN to 1f), 300)
        waitFor(3000, 4500)
        repeat(1 + Random.nextInt(2)) {
            faceToward(butterfly.x)
            to(Positions.REAR, 280)
            sounds.effect(ChaiEffect.SWISH)
            to(mapOf(Part.NEAR_FRONT_H to 64f, Part.NEAR_FRONT_X to 26f), 140)
            to(Positions.SIT, 380)
            waitFor(900, 1600)
        }
        butterfly.leaving = true
        butterfly.drift = rand(-1.5f, 1.5f)
        delay(1800)
        look = null
        butterfly.on = false
        sounds.voice(listOf(ChaiClip.CHIRP2), 0.15f, 0.4f)
    }

    private suspend fun chaseTail() {
        doing = R.string.chai_doing_tail
        to(Positions.STAND, 400)
        to(mapOf(Part.FACE_TURN to -1f, Part.HEAD_DX to -4f, Part.HEAD_A to -0.2f, Part.EAR to 0.3f), 300)
        repeat(3 + Random.nextInt(2)) {
            coroutineScope {
                launch {
                    delay(130)
                    facing = -facing
                }
                hop(x, 12f, 260)
            }
        }
        // A little dizzy.
        to(Positions.SIT + mapOf(Part.HAPPY to 1f, Part.FACE_TURN to 1f, Part.HEAD_A to 0.1f), 600)
        delay(1400)
        to(mapOf(Part.HAPPY to 0f, Part.HEAD_A to 0f), 300)
    }

    private class Act(val run: suspend () -> Unit, val weight: () -> Float)

    private val acts: Map<String, Act> = mapOf(
        "look" to Act(::lookAround) { 3f },
        "wander" to Act(::wander) { 3f },
        "ball" to Act(::playBall) { maxOf(0.6f, 3 - minutes() * 0.05f) },
        "groom" to Act(::groom) { 2f },
        "stretch" to Act(::stretch) { 2f },
        "loaf" to Act(::loaf) { 2 + minutes() * 0.04f },
        "nap" to Act(::nap) { 0.8f + minutes() * 0.06f },
        "butterfly" to Act(::watchButterfly) { maxOf(0.5f, 2 - minutes() * 0.03f) },
        "tail" to Act(::chaseTail) { maxOf(0.3f, 1.4f - minutes() * 0.03f) },
    )

    /** Picks the next thing at random by weight, never one of the last two. It gets calmer as focus time goes on. */
    private fun pickNext(recent: List<String>): String {
        val names = acts.keys.filter { it !in recent }
        val weights = names.map { acts.getValue(it).weight() }
        var r = Random.nextFloat() * weights.sum()
        names.forEachIndexed { i, name ->
            r -= weights[i]
            if (r <= 0) return name
        }
        return names.last()
    }

    /** One thing after another, for as long as Chai is on screen. */
    suspend fun live() {
        delay(600)
        val recent = ArrayDeque<String>()
        while (true) {
            val name = pickNext(recent)
            recent.addLast(name)
            if (recent.size > 2) recent.removeFirst()
            acts.getValue(name).run()
            if (name != "ball" && ball.on && Random.nextFloat() < 0.3f) ball.on = false
        }
    }

    private fun rand(from: Float, until: Float) = from + Random.nextFloat() * (until - from)

    private companion object {
        /** How far Chai may walk from the middle of the box before the view follows. */
        const val FOLLOW_SLACK = 90f
        const val FOLLOW_SPEED = 2.2f
        const val LOOK_AROUND_SECONDS = 4f
        const val EDGE = 8f
        const val BALL_START = 170f
    }
}
