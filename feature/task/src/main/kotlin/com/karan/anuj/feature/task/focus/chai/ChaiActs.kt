package com.karan.anuj.feature.task.focus.chai

import androidx.compose.ui.geometry.Offset
import com.karan.anuj.feature.task.R
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The things Chai does by itself, one after another, for as long as it is on
 * screen. Each shows on its face too: eager before a pounce, curious at a
 * butterfly, content while kneading, a short sulk when the butterfly leaves.
 * It picks at random by weight, never one of the last two, and gets calmer
 * as focus time goes on: more reading, loafing and napping, fewer zoomies.
 */
internal class ChaiActs(private val chai: Chai) {

    private val sounds get() = chai.sounds

    private class Act(val run: suspend () -> Unit, val weight: () -> Float)

    private val acts: Map<String, Act> = mapOf(
        "look" to Act(::lookAround) { 3f },
        "wander" to Act(::wander) { 3f },
        "sniff" to Act(::sniffAround) { 2f },
        "ball" to Act(::playBall) { maxOf(0.6f, 3 - chai.minutes() * 0.05f) },
        "groom" to Act(::groom) { 2f },
        "scratch" to Act(::scratchEar) { 1.4f },
        "stretch" to Act(::stretch) { 2f },
        "knead" to Act(::knead) { 1.5f },
        "read" to Act(::read) { 1.5f + chai.minutes() * 0.05f },
        "loaf" to Act(::loaf) { 2 + chai.minutes() * 0.04f },
        "nap" to Act(::nap) { 0.8f + chai.minutes() * 0.06f },
        "butterfly" to Act(::watchButterfly) { maxOf(0.5f, 2 - chai.minutes() * 0.03f) },
        "tail" to Act(::chaseTail) { maxOf(0.3f, 1.4f - chai.minutes() * 0.03f) },
        "zoomies" to Act(::zoomies) { maxOf(0.2f, 1.2f - chai.minutes() * 0.04f) },
    )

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
            chai.to(Positions.CALM, 400)
            if (name != "ball" && chai.ball.on && Random.nextFloat() < 0.3f) chai.ball.on = false
        }
    }

    private fun rand(from: Float, until: Float) = chai.rand(from, until)

    /* ---------- Small expressions, used inside the activities ---------- */

    /** Wide eyes, ears up, fur puffed for a moment, a little jump: something new appeared. */
    private suspend fun startle() {
        chai.to(mapOf(Part.FLUFF to 1f, Part.PUPIL to 1f, Part.EYE to 1.2f, Part.EAR to 0f, Part.WHISKER to 1f), 140)
        chai.hop(chai.x, 8f, 200)
        chai.to(mapOf(Part.FLUFF to 0.2f, Part.EYE to 1f), 600)
    }

    /** A quick shake from the head down; the fur fluffs out and settles. */
    private suspend fun shake() {
        chai.to(mapOf(Part.FLUFF to 0.9f, Part.EYE to 0.2f, Part.EAR to 0.4f), 120)
        repeat(6) { i -> chai.to(mapOf(Part.HEAD_A to if (i % 2 == 0) 0.32f else -0.32f, Part.HEAD_DX to if (i % 2 == 0) 7f else 1f), 70) }
        chai.to(mapOf(Part.HEAD_A to 0f, Part.FLUFF to 0f, Part.EYE to 1f, Part.EAR to 0f), 300)
    }

    /* ---------- Things Chai does by itself ---------- */

    private suspend fun lookAround() {
        chai.doing = R.string.chai_doing_looking
        chai.to(Positions.SIT, 700)
        repeat(2 + Random.nextInt(3)) {
            val spot = Offset(chai.camera + rand(20f, ROOM_WIDTH - 20), rand(30f, 160f))
            chai.look = { spot }
            // A curious tilt now and then, whiskers forward.
            val curious = Random.nextFloat() < 0.4f
            chai.to(
                mapOf(
                    Part.HEAD_A to if (curious) rand(-0.35f, 0.35f) else rand(-0.15f, 0.15f),
                    Part.FACE_TURN to rand(0.4f, 1f),
                    Part.WHISKER to if (curious) 0.8f else 0f,
                    Part.PUPIL to if (curious) 0.8f else 0.3f,
                ),
                500,
            )
            if (curious) sounds.effect(ChaiEffect.SNIFF)
            chai.waitFor(1200, 2600)
        }
        chai.look = null
        sounds.voice(listOf(ChaiClip.CHIRP1, ChaiClip.CHIRP2), 0.15f, 0.4f)
    }

    private suspend fun wander() {
        chai.doing = R.string.chai_doing_wandering
        chai.to(Positions.STAND, 500)
        chai.walkTo(farFrom(chai.x), rand(0.8f, 1.2f))
        chai.to(if (Random.nextFloat() < 0.6f) Positions.SIT else Positions.STAND, 700)
        chai.waitFor(800, 1800)
    }

    /** A place to walk to that is a good way from [x]. */
    private fun farFrom(x: Float): Float {
        var target = rand(FRONT_REACH, WORLD_WIDTH - FRONT_REACH)
        if (abs(target - x) < 120) target = if (x > WORLD_WIDTH / 2) x - rand(150f, 300f) else x + rand(150f, 300f)
        return target
    }

    /** Nose down, a slow walk, sniffing the floor. */
    private suspend fun sniffAround() {
        chai.doing = R.string.chai_doing_sniffing
        chai.to(Positions.STAND + mapOf(Part.HEAD_DY to 6f, Part.HEAD_DX to 18f, Part.HEAD_A to 0.2f, Part.WHISKER to 0.9f, Part.EAR to 0.15f), 500)
        repeat(2 + Random.nextInt(2)) {
            chai.walkTo(chai.x + chai.facing * rand(40f, 90f) * if (Random.nextFloat() < 0.3f) -1 else 1, 0.5f)
            sounds.effect(ChaiEffect.SNIFF)
            chai.to(mapOf(Part.HEAD_DY to 9f, Part.HEAD_A to 0.28f), 300)
            chai.waitFor(500, 900)
            chai.to(mapOf(Part.HEAD_DY to 5f, Part.HEAD_A to 0.18f), 300)
        }
        chai.to(Positions.SIT, 700)
    }

    private suspend fun playBall() {
        chai.doing = R.string.chai_doing_ball
        val ball = chai.ball
        if (!ball.on) {
            // The ball comes in from the side with more room, rolling toward Chai.
            val side = if (chai.x < WORLD_WIDTH / 2) 1f else -1f
            ball.on = true
            ball.x = chai.x + side * BALL_START
            ball.speed = -side * 3.2f
            sounds.effect(ChaiEffect.ROLL)
            chai.look = { Offset(ball.x, FLOOR - 10) }
            chai.faceToward(ball.x)
            startle()
        }
        chai.look = { Offset(ball.x, FLOOR - 10) }
        chai.to(Positions.SIT, 500)
        delay(900)
        repeat(2 + Random.nextInt(2)) {
            chai.faceToward(ball.x)
            // Eager: low, pupils wide, whiskers forward, ears half back.
            chai.to(Positions.CROUCH + mapOf(Part.PUPIL to 1f, Part.WHISKER to 1f), 400)
            repeat(3) {
                // The bottom wiggle before a pounce.
                chai.to(mapOf(Part.HIP_Y to 36f, Part.BODY_A to -0.1f, Part.TAIL_WAVE to 0.9f), 130)
                chai.to(mapOf(Part.HIP_Y to 41f, Part.BODY_A to -0.04f), 130)
            }
            chai.faceToward(ball.x)
            val landing = ball.x - chai.facing * 74
            coroutineScope {
                val leap = async { chai.to(Positions.LEAP, 180) }
                chai.hop(landing, 36f, 520)
                leap.await()
            }
            chai.to(Positions.CROUCH, 160)
            ball.speed = chai.facing * rand(2.5f, 5f)
            sounds.effect(ChaiEffect.BAT)
            sounds.effect(ChaiEffect.ROLL)
            sounds.voice(listOf(ChaiClip.CHIRP1, ChaiClip.CHIRP3), 0.2f, 0.5f)
            chai.waitFor(300, 600)
            // A couple of paw bats while chasing it.
            chai.faceToward(ball.x)
            chai.to(Positions.STAND, 220)
            chai.walkTo(ball.x - chai.facing * 74, 2.2f)
            chai.to(Positions.CROUCH, 160)
            chai.to(mapOf(Part.NEAR_FRONT_X to 36f, Part.NEAR_FRONT_H to 30f, Part.EAR to 0.35f), 140)
            chai.to(mapOf(Part.NEAR_FRONT_X to 32f, Part.NEAR_FRONT_H to 0f), 110)
            ball.speed = chai.facing * rand(1.5f, 3.5f)
            sounds.effect(ChaiEffect.BAT)
            sounds.effect(ChaiEffect.ROLL)
            delay(400)
            // Now and then it rolls too far: a short cross look, ears back, a flick of the tail.
            if (Random.nextFloat() < 0.3f) {
                chai.to(Positions.SIT + mapOf(Part.BROW to -0.9f, Part.EAR to 0.6f, Part.TAIL_WAVE to 0.9f, Part.EYE to 0.7f), 300)
                delay(900)
                chai.to(mapOf(Part.BROW to 0f, Part.EAR to 0f, Part.EYE to 1f), 300)
            }
        }
        chai.to(Positions.SIT + mapOf(Part.HAPPY to 1f, Part.SMILE to 1f), 700)
        delay(1200)
        chai.to(mapOf(Part.HAPPY to 0f, Part.SMILE to 0f), 200)
        chai.look = null
    }

    private suspend fun groom() {
        chai.doing = R.string.chai_doing_washing
        chai.to(Positions.SIT, 600)
        chai.to(mapOf(Part.PAW to 1f, Part.HEAD_DY to -12f, Part.HEAD_A to 0.18f, Part.EYE to 0.35f, Part.SMILE to 0.4f), 500)
        repeat(4 + Random.nextInt(4)) {
            chai.to(mapOf(Part.HEAD_A to 0.28f, Part.HEAD_DY to -10f), 170)
            sounds.effect(ChaiEffect.LICK)
            chai.to(mapOf(Part.HEAD_A to 0.14f, Part.HEAD_DY to -13f), 170)
        }
        // A wipe over the ear.
        chai.to(mapOf(Part.HEAD_A to -0.2f, Part.HEAD_DX to 8f, Part.EAR to 0.4f), 350)
        chai.to(mapOf(Part.HEAD_A to 0.1f, Part.HEAD_DX to 4f, Part.EAR to 0f), 350)
        chai.to(mapOf(Part.PAW to 0f, Part.EYE to 1f, Part.HEAD_A to 0f, Part.SMILE to 0f), 450)
        if (Random.nextFloat() < 0.4f) shake()
        chai.waitFor(700, 1500)
    }

    /** Sitting, a back paw scratching quickly behind the ear, eyes shut with pleasure. */
    private suspend fun scratchEar() {
        chai.doing = R.string.chai_doing_scratching
        chai.to(Positions.SIT, 600)
        chai.to(Positions.SCRATCH, 500)
        repeat(8 + Random.nextInt(6)) { i ->
            chai.to(mapOf(Part.NEAR_BACK_H to if (i % 2 == 0) 56f else 46f, Part.NEAR_BACK_X to if (i % 2 == 0) 48f else 42f), 60)
            if (i % 2 == 0) sounds.effect(ChaiEffect.STEP)
        }
        chai.to(Positions.SIT + mapOf(Part.EYE to 1f, Part.SMILE to 0f), 500)
        shake()
    }

    private suspend fun stretch() {
        chai.doing = R.string.chai_doing_stretching
        chai.to(Positions.STAND, 500)
        chai.to(Positions.BOW + mapOf(Part.STRETCH to 0.35f), 1000)
        yawn()
        chai.to(Positions.STAND + mapOf(Part.STRETCH to 0f), 700)
        chai.to(mapOf(Part.NEAR_BACK_X to -30f, Part.NEAR_BACK_H to 6f, Part.TAIL_BASE to 1.2f, Part.STRETCH to 0.25f), 500)
        chai.to(mapOf(Part.NEAR_BACK_X to 2f, Part.NEAR_BACK_H to 0f, Part.TAIL_BASE to 0.9f, Part.STRETCH to 0f), 500)
        chai.to(Positions.SIT, 700)
    }

    /** A big yawn: mouth wide, eyes shut, ears back, then a little smack. */
    private suspend fun yawn() {
        sounds.effect(ChaiEffect.YAWN)
        chai.to(mapOf(Part.MOUTH to 1f, Part.EYE to 0f, Part.EAR to 0.5f, Part.WHISKER to -0.6f, Part.HEAD_A to -0.12f), 500)
        delay(900)
        chai.to(mapOf(Part.MOUTH to 0f, Part.EYE to 1f, Part.EAR to 0f, Part.WHISKER to 0f, Part.HEAD_A to 0f), 400)
    }

    /** Making biscuits on the cushion, eyes half shut, purring. */
    private suspend fun knead() {
        chai.doing = R.string.chai_doing_kneading
        chai.to(Positions.STAND, 400)
        chai.walkTo(CUSHION_X + 40f, 1f)
        chai.faceToward(CUSHION_X)
        chai.to(Positions.KNEAD, 600)
        sounds.voice(listOf(ChaiClip.PURR), 0.4f, 0.8f)
        repeat(8 + Random.nextInt(6)) { i ->
            val near = i % 2 == 0
            chai.to(
                mapOf(
                    Part.NEAR_FRONT_H to if (near) 7f else 0f,
                    Part.FAR_FRONT_H to if (near) 0f else 7f,
                    Part.HEAD_DY to if (near) -5f else -7f,
                ),
                220,
            )
        }
        chai.to(Positions.LOAF + mapOf(Part.SMILE to 0.6f, Part.EYE to 0.4f), 900)
        chai.waitFor(2000, 4000)
        chai.to(Positions.SIT + mapOf(Part.SMILE to 0f, Part.EYE to 1f), 800)
    }

    /** Study time next to its person: glasses on, a book in front of its paws, a page turned now and then. */
    private suspend fun read() {
        chai.doing = R.string.chai_doing_reading
        chai.to(Positions.SIT, 500)
        chai.to(Positions.LOAF, 900)
        chai.book.on = true
        chai.book.page = 0f
        chai.look = { Offset(chai.x + chai.facing * BOOK_AHEAD, FLOOR - 8) }
        chai.to(mapOf(Part.GLASSES to 1f, Part.HEAD_DY to -2f, Part.HEAD_A to 0.16f, Part.EYE to 0.75f, Part.EAR to 0.1f), 700)
        repeat(2 + Random.nextInt(3)) {
            chai.waitFor(3500, 7000)
            // A paw turns the page.
            chai.to(mapOf(Part.PAW to 0.35f), 300)
            for (step in 1..10) {
                chai.book.page = step / 10f
                delay(40)
            }
            chai.book.page = 0f
            chai.to(mapOf(Part.PAW to 0f), 300)
        }
        chai.to(mapOf(Part.GLASSES to 0f, Part.HEAD_A to 0f, Part.EYE to 1f), 600)
        chai.book.on = false
        chai.look = null
        chai.to(Positions.SIT, 800)
    }

    private suspend fun loaf() {
        chai.doing = R.string.chai_doing_loafing
        chai.to(Positions.SIT, 600)
        chai.to(Positions.LOAF + mapOf(Part.SMILE to 0.5f, Part.WHISKER to -0.3f), 1000)
        if (Random.nextFloat() < 0.5f) sounds.voice(listOf(ChaiClip.PURR), 0.3f, 0.6f)
        repeat(2 + Random.nextInt(3)) {
            chai.waitFor(1500, 3000)
            // A slow, trusting blink.
            chai.to(mapOf(Part.EYE to 0.08f), 600)
            delay(500)
            chai.to(mapOf(Part.EYE to 1f), 600)
        }
        chai.to(Positions.SIT + mapOf(Part.SMILE to 0f, Part.WHISKER to 0f), 900)
    }

    /** A nap, often on the cushion; waking with a yawn and a shake. */
    private suspend fun nap() {
        chai.doing = R.string.chai_doing_napping
        if (Random.nextFloat() < 0.5f) {
            chai.to(Positions.STAND, 400)
            chai.walkTo(CUSHION_X, 0.9f)
        }
        chai.to(Positions.SIT, 600)
        chai.to(Positions.LOAF, 900)
        chai.to(Positions.CURL + mapOf(Part.SMILE to 0.4f), 1300)
        chai.sleeping = true
        sounds.voice(listOf(ChaiClip.PURR), 0.3f, 0.6f)
        try {
            val longer = (chai.minutes() * 600).toLong().coerceAtMost(20_000)
            chai.waitFor(12_000 + longer, 22_000 + longer)
        } finally {
            chai.sleeping = false
        }
        chai.to(mapOf(Part.EYE to 1f, Part.EAR to 0f, Part.HEAD_DY to -6f, Part.HEAD_DX to 12f, Part.HEAD_A to 0f, Part.SMILE to 0f), 900)
        yawn()
        chai.to(Positions.SIT, 900)
        if (Random.nextFloat() < 0.5f) shake()
    }

    private suspend fun watchButterfly() {
        chai.doing = R.string.chai_doing_butterfly
        chai.to(Positions.SIT, 500)
        val fly = chai.butterfly
        fly.on = true
        fly.leaving = false
        fly.t = 0f
        fly.x = if (chai.x < chai.camera + ROOM_WIDTH / 2) chai.camera + ROOM_WIDTH + 10 else chai.camera - 10
        fly.y = 40f
        fly.centreX = chai.x + chai.facing * 40
        fly.centreY = 80f
        sounds.flutter(true)
        chai.look = { Offset(fly.x, fly.y) }
        // Curious: ears up, pupils wide, whiskers forward, head tilting as it follows the wings.
        chai.to(mapOf(Part.EAR to 0f, Part.FACE_TURN to 1f, Part.PUPIL to 1f, Part.WHISKER to 1f, Part.HEAD_A to -0.2f), 300)
        chai.waitFor(1500, 2200)
        chai.to(mapOf(Part.HEAD_A to 0.22f), 500)
        chai.waitFor(1500, 2200)
        repeat(1 + Random.nextInt(2)) {
            chai.faceToward(fly.x)
            chai.to(Positions.REAR, 280)
            sounds.effect(ChaiEffect.SWISH)
            chai.to(mapOf(Part.NEAR_FRONT_H to 64f, Part.NEAR_FRONT_X to 26f), 140)
            chai.to(Positions.SIT, 380)
            chai.waitFor(900, 1600)
        }
        fly.leaving = true
        fly.drift = rand(-1.5f, 1.5f)
        delay(1200)
        // A short sulk as it flies off: brows up, ears down. Then it is over.
        chai.to(mapOf(Part.BROW to 0.9f, Part.EAR to 0.45f, Part.PUPIL to 0.6f, Part.HEAD_DY to -10f, Part.WHISKER to -0.5f), 500)
        delay(1300)
        chai.look = null
        chai.to(mapOf(Part.BROW to 0f, Part.EAR to 0f, Part.WHISKER to 0f), 500)
        if (fly.on) {
            fly.on = false
            sounds.flutter(false)
        }
        sounds.voice(listOf(ChaiClip.CHIRP2), 0.15f, 0.4f)
    }

    private suspend fun chaseTail() {
        chai.doing = R.string.chai_doing_tail
        chai.to(Positions.STAND, 400)
        chai.to(mapOf(Part.FACE_TURN to -1f, Part.HEAD_DX to -4f, Part.HEAD_A to -0.2f, Part.EAR to 0.3f, Part.PUPIL to 1f), 300)
        repeat(3 + Random.nextInt(2)) {
            coroutineScope {
                launch {
                    delay(130)
                    chai.facing = -chai.facing
                }
                chai.hop(chai.x, 12f, 260)
            }
        }
        // A little dizzy.
        chai.to(Positions.SIT + mapOf(Part.HAPPY to 1f, Part.SMILE to 1f, Part.FACE_TURN to 1f, Part.HEAD_A to 0.1f), 600)
        repeat(3) { i -> chai.to(mapOf(Part.HEAD_A to if (i % 2 == 0) 0.25f else -0.05f), 250) }
        delay(800)
        chai.to(mapOf(Part.HAPPY to 0f, Part.SMILE to 0f, Part.HEAD_A to 0f, Part.PUPIL to 0.3f), 300)
    }

    /** A sudden dash across the room and back, ears back, fur up, then sitting as if nothing happened. */
    private suspend fun zoomies() {
        chai.doing = R.string.chai_doing_zoomies
        chai.to(Positions.CROUCH + mapOf(Part.PUPIL to 1f, Part.FLUFF to 0.6f, Part.EAR to 0.6f), 300)
        repeat(2) {
            chai.to(Positions.STAND + mapOf(Part.EAR to 0.6f, Part.TAIL_BASE to 1.5f, Part.TAIL_CURL to 0.3f, Part.STRETCH to 0.3f), 150)
            chai.walkTo(farFrom(chai.x), 3.6f)
        }
        chai.hop(chai.x + chai.facing * 30, 22f, 380)
        chai.to(Positions.SIT + mapOf(Part.FLUFF to 0f, Part.EAR to 0f, Part.STRETCH to 0f, Part.PUPIL to 0.5f), 600)
        chai.waitFor(600, 1200)
        if (Random.nextFloat() < 0.5f) groom()
    }

    private companion object {
        const val BALL_START = 170f
    }
}
