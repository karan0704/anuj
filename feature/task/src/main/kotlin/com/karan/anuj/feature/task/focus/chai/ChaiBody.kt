package com.karan.anuj.feature.task.focus.chai

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Chai's body plan. Everything is in room units, y going down, the floor at
 * FLOOR. The box on screen shows ROOM_WIDTH by ROOM_HEIGHT of a room that is
 * WORLD_WIDTH wide; the view glides along it to keep Chai in sight. The cat
 * is worked out facing right with x = 0 at its hip, then flipped and moved
 * as a whole.
 */

internal const val ROOM_WIDTH = 400f
internal const val ROOM_HEIGHT = 250f
internal const val WORLD_WIDTH = 800f
internal const val FLOOR = 214f

/** Where the cushion lies in the room, and how far ahead of Chai's hip its book lies. */
internal const val CUSHION_X = 150f
internal const val BOOK_AHEAD = 120f

/** How far the cat reaches in front of its hip (head and whiskers, curled up) and behind it (the tail). */
internal const val FRONT_REACH = 150f
internal const val BACK_REACH = 115f

private const val FRONT_UPPER = 31f
private const val FRONT_LOWER = 29f
private const val BACK_THIGH = 27f
private const val BACK_SHIN = 25f
private const val BACK_FOOT = 17f
private const val BODY = 70f
internal const val HIP_RADIUS = 27f
private const val CHEST_RADIUS = 25f
internal const val HEAD_SCALE = 1.32f

/**
 * Every number a position is made of. Moving from one position to the next springs each of them.
 *
 * The face: [PUPIL] from narrow (0) to wide (1); [WHISKER] back (-1) to
 * forward (1); [BROW] cross (-1) to sad (1); [SMILE] a content cat's mouth.
 * The fur: [FLUFF] puffs it up, from smooth (0) to bristling (1). [STRETCH]
 * makes the body longer (positive, in the air) or squashed (negative, on landing).
 */
internal enum class Part(val lag: Float = 1f) {
    HIP_Y, BODY_A, ARCH, SAG,
    NEAR_FRONT_X, NEAR_FRONT_H, FAR_FRONT_X, FAR_FRONT_H, NEAR_BACK_X, NEAR_BACK_H, FAR_BACK_X, FAR_BACK_H,
    HEAD_DX(0.7f), HEAD_DY(0.7f), HEAD_A(0.7f), EAR(1.4f), EYE(1.8f), HAPPY, MOUTH(1.4f),
    TAIL_BASE(0.5f), TAIL_CURL(0.5f), TAIL_WAVE(0.6f), FACE_TURN(0.8f), PAW, LIE, HOCK,
    PUPIL(1.4f), WHISKER(1.2f), BROW(1.2f), SMILE, FLUFF(1.2f), STRETCH(1.3f), GLASSES(1.5f),
    ;

    /** The parts the walk cycle moves by itself, which the springs leave alone while walking. */
    val walked: Boolean get() = this in WALKED

    private companion object {
        val WALKED = setOf(
            NEAR_FRONT_X, NEAR_FRONT_H, FAR_FRONT_X, FAR_FRONT_H, NEAR_BACK_X, NEAR_BACK_H, FAR_BACK_X, FAR_BACK_H,
            HIP_Y, BODY_A, ARCH,
        )
    }
}

internal typealias Position = Map<Part, Float>

internal object Positions {
    val STAND: Position = mapOf(
        Part.HIP_Y to 62f, Part.BODY_A to 0.04f, Part.ARCH to 3f, Part.SAG to 4f,
        Part.NEAR_FRONT_X to 6f, Part.NEAR_FRONT_H to 0f, Part.FAR_FRONT_X to -3f, Part.FAR_FRONT_H to 0f,
        Part.NEAR_BACK_X to 2f, Part.NEAR_BACK_H to 0f, Part.FAR_BACK_X to 8f, Part.FAR_BACK_H to 0f,
        Part.HEAD_DX to 8f, Part.HEAD_DY to -10f, Part.HEAD_A to 0f, Part.EAR to 0f, Part.EYE to 1f, Part.HAPPY to 0f, Part.MOUTH to 0f,
        Part.TAIL_BASE to 0.9f, Part.TAIL_CURL to 1.3f, Part.TAIL_WAVE to 0.25f, Part.FACE_TURN to 0.6f, Part.PAW to 0f, Part.LIE to 0f, Part.HOCK to 0f,
        Part.PUPIL to 0.3f, Part.WHISKER to 0f, Part.BROW to 0f, Part.SMILE to 0f, Part.FLUFF to 0f, Part.STRETCH to 0f, Part.GLASSES to 0f,
    )

    /** The face and fur at rest, to come back to after an expression. */
    val CALM: Position = STAND.filterKeys { it in setOf(Part.PUPIL, Part.WHISKER, Part.BROW, Part.SMILE, Part.FLUFF, Part.HAPPY, Part.MOUTH, Part.EAR) }

    val SIT: Position = legs(24f, 0.72f, -2f, 0f, 4f, 0f, -3f, 0f, 22f, 0f, 28f, 0f) + mapOf(
        Part.HEAD_DX to 4f, Part.HEAD_DY to -14f, Part.HEAD_A to 0f, Part.TAIL_BASE to -0.15f, Part.TAIL_CURL to -1.7f,
        Part.TAIL_WAVE to 0.12f, Part.FACE_TURN to 1f, Part.HOCK to 1f, Part.LIE to 0f, Part.PAW to 0f,
    )

    val LOAF: Position = legs(22f, 0.02f, 2f, -2f, 46f, 0f, 50f, 0f, 18f, 0f, 22f, 0f) + mapOf(
        Part.HEAD_DX to 10f, Part.HEAD_DY to -6f, Part.HEAD_A to 0f, Part.TAIL_BASE to -0.1f, Part.TAIL_CURL to -2f,
        Part.TAIL_WAVE to 0.05f, Part.FACE_TURN to 1f, Part.HOCK to 1f, Part.LIE to 1f, Part.PAW to 0f,
    )

    val CURL: Position = legs(21f, 0f, -6f, -2f, 48f, 0f, 52f, 0f, 18f, 0f, 22f, 0f) + mapOf(
        Part.HEAD_DX to 22f, Part.HEAD_DY to 7f, Part.HEAD_A to 0.28f, Part.EYE to 0f, Part.EAR to 0.25f, Part.TAIL_BASE to -0.5f,
        Part.TAIL_CURL to -2.6f, Part.TAIL_WAVE to 0.03f, Part.FACE_TURN to 0.8f, Part.HOCK to 1f, Part.LIE to 1f, Part.PAW to 0f,
    )

    val CROUCH: Position = legs(40f, -0.06f, -2f, 2f, 16f, 0f, 12f, 0f, 10f, 0f, 14f, 0f) + mapOf(
        Part.HEAD_DX to 14f, Part.HEAD_DY to -4f, Part.HEAD_A to 0f, Part.TAIL_BASE to 0.2f, Part.TAIL_CURL to 0.4f,
        Part.TAIL_WAVE to 0.5f, Part.EAR to 0.3f, Part.FACE_TURN to 0.5f, Part.HOCK to 0.35f, Part.LIE to 0f, Part.PAW to 0f,
    )

    /** The play bow: chest down, bottom up. */
    val BOW: Position = legs(62f, -0.4f, -6f, 6f, 44f, 0f, 50f, 0f, 0f, 0f, 6f, 0f) + mapOf(
        Part.HEAD_DX to 18f, Part.HEAD_DY to 4f, Part.HEAD_A to 0.1f, Part.TAIL_BASE to 1.4f, Part.TAIL_CURL to 0.6f,
        Part.FACE_TURN to 0.7f, Part.HOCK to 0f, Part.LIE to 0f, Part.PAW to 0f,
    )

    /** Up on the back legs, front paws in the air. */
    val REAR: Position = legs(26f, 1.15f, 0f, 0f, 18f, 78f, 12f, 70f, 16f, 0f, 22f, 0f) + mapOf(
        Part.HEAD_DX to 6f, Part.HEAD_DY to -14f, Part.HEAD_A to -0.1f, Part.EAR to 0f, Part.FACE_TURN to 0.8f,
        Part.HOCK to 1f, Part.LIE to 0f, Part.PAW to 0f,
    )

    val LEAP: Position = legs(60f, 0.1f, 4f, 0f, 30f, 16f, 26f, 12f, -24f, 12f, -20f, 10f) + mapOf(
        Part.TAIL_BASE to 0.4f, Part.TAIL_CURL to 0.2f, Part.EAR to 0.4f, Part.LIE to 0f, Part.HOCK to 0f,
    )

    /** Making biscuits: low at the front, the front paws taking turns to press. */
    val KNEAD: Position = legs(54f, -0.12f, 1f, 3f, 14f, 0f, 8f, 0f, 4f, 0f, 10f, 0f) + mapOf(
        Part.HEAD_DX to 12f, Part.HEAD_DY to -6f, Part.HEAD_A to 0.12f, Part.EYE to 0.35f, Part.SMILE to 0.8f, Part.WHISKER to -0.4f,
        Part.TAIL_BASE to 1f, Part.TAIL_CURL to 1.5f, Part.TAIL_WAVE to 0.15f, Part.FACE_TURN to 0.8f, Part.HOCK to 0.2f, Part.LIE to 0f, Part.PAW to 0f,
    )

    /** Sitting, one back paw brought up to scratch behind the ear. */
    val SCRATCH: Position = legs(22f, 0.68f, -2f, 0f, 4f, 0f, -3f, 0f, 46f, 50f, 28f, 0f) + mapOf(
        Part.HEAD_DX to 0f, Part.HEAD_DY to -10f, Part.HEAD_A to 0.4f, Part.EYE to 0.15f, Part.EAR to 0.3f, Part.SMILE to 0.4f,
        Part.TAIL_BASE to -0.15f, Part.TAIL_CURL to -1.7f, Part.FACE_TURN to 1f, Part.HOCK to 0f, Part.LIE to 0f, Part.PAW to 0f,
    )

    /** Where the feet go when a walk ends, standing. */
    val STANDING_LEGS: Position = STAND.filterKeys { it.walked }

    @Suppress("LongParameterList")
    private fun legs(
        hipY: Float, bodyA: Float, arch: Float, sag: Float,
        fnx: Float, fnh: Float, ffx: Float, ffh: Float, bnx: Float, bnh: Float, bfx: Float, bfh: Float,
    ): Position = mapOf(
        Part.HIP_Y to hipY, Part.BODY_A to bodyA, Part.ARCH to arch, Part.SAG to sag,
        Part.NEAR_FRONT_X to fnx, Part.NEAR_FRONT_H to fnh, Part.FAR_FRONT_X to ffx, Part.FAR_FRONT_H to ffh,
        Part.NEAR_BACK_X to bnx, Part.NEAR_BACK_H to bnh, Part.FAR_BACK_X to bfx, Part.FAR_BACK_H to bfh,
    )
}

/** A leg's joints from the body down, and where its paw is. */
internal class Leg(val joints: List<Offset>, val paw: Offset)

/** Where every part of the cat is for one frame, in the cat's own frame. */
internal class BodyShape(
    val hip: Offset,
    val chest: Offset,
    /** Along the body, toward the head. */
    val along: Offset,
    /** Square to the body, toward the back. */
    val up: Offset,
    val hipRadius: Float,
    val chestRadius: Float,
    val head: Offset,
    val nearFront: Leg,
    val farFront: Leg,
    val nearBack: Leg,
    val farBack: Leg,
)

internal operator fun Offset.times(k: Float) = Offset(x * k, y * k)

internal fun mix(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

/** Two bones from a joint toward a target; the knee bends forward (knee > 0) or back. */
private fun reach(joint: Offset, target: Offset, upper: Float, lower: Float, knee: Int): Pair<Offset, Offset> {
    val toward = target - joint
    val d = hypot(toward.x, toward.y).coerceIn(abs(upper - lower) + 2f, upper + lower - 0.5f)
    val th = atan2(toward.y, toward.x)
    val a = acos(((upper * upper + d * d - lower * lower) / (2 * upper * d)).coerceIn(-1f, 1f))
    val k1 = joint + Offset(cos(th + a) * upper, sin(th + a) * upper)
    val k2 = joint + Offset(cos(th - a) * upper, sin(th - a) * upper)
    var k = if (knee > 0) (if (k1.x > k2.x) k1 else k2) else (if (k1.x < k2.x) k1 else k2)
    // Lying down, the elbow goes up rather than through the floor.
    if (k.y > FLOOR - 4) k = if (k1.y < k2.y) k1 else k2
    return k to joint + Offset(cos(th) * d, sin(th) * d)
}

private fun frontLeg(joint: Offset, target: Offset): Leg {
    val (knee, end) = reach(joint, target, FRONT_UPPER, FRONT_LOWER, -1)
    return Leg(listOf(joint, knee, end), end)
}

/** The long back foot stands up behind the toes, or lies flat on the floor when sitting. */
private fun backLeg(joint: Offset, target: Offset, hock: Float): Leg {
    val foot = mix(Offset(-5f, -BACK_FOOT), Offset(-BACK_FOOT, -2.5f), hock.coerceIn(0f, 1f))
    val (knee, end) = reach(joint, target + foot, BACK_THIGH, BACK_SHIN, 1)
    val toes = end - foot
    return Leg(listOf(joint, knee, end, toes), toes)
}

/**
 * Works out where every part is from a position, with the small sway,
 * breathing and weight shifts of a living cat laid on top.
 *
 * @param p a copy of the pose for this frame; its body and head angles are given the sway
 * @param t seconds since Chai appeared
 * @param breath the breathing cycle, in radians
 * @param jump how high off the floor a hop has carried it
 */
internal fun solve(p: FloatArray, t: Float, breath: Float, sleeping: Boolean, jump: Float): BodyShape {
    val still = if (sleeping) 0.2f else 1f
    val bodyA = p[Part.BODY_A] + (sin(t * 0.83f) * 0.012f + sin(t * 1.37f + 2) * 0.008f) * still
    val stretch = p[Part.STRETCH].coerceIn(-1f, 1f)
    val headA = p[Part.HEAD_A] + (sin(t * 0.61f + 1) * 0.05f + sin(t * 1.9f) * 0.018f) * still
    val headDY = p[Part.HEAD_DY] + sin(t * 1.13f) * 0.9f * still
    val headDX = p[Part.HEAD_DX] + sin(t * 0.77f + 3) * 0.8f * still
    val breathe = 1 + sin(breath) * (if (sleeping) 0.035f else 0.02f)
    // Squashed, the body is shorter and a little rounder; stretched, longer and slimmer.
    val rH = HIP_RADIUS * breathe * (1 - stretch * 0.08f)
    val rC = CHEST_RADIUS * breathe * (1 - stretch * 0.08f)
    val u = Offset(cos(bodyA), -sin(bodyA))
    val n = Offset(-sin(bodyA), -cos(bodyA))
    val hip = Offset(0f, FLOOR - p[Part.HIP_Y] - jump)
    val chest = hip + u * (BODY * (1 + stretch * 0.16f))
    val hipJoint = hip + n * (-rH * 0.25f) + u * (-rH * 0.05f)
    val shoulder = chest + n * (-rC * 0.35f) + u * (rC * 0.1f)
    val neck = chest + u * (rC * 0.55f) + n * (rC * 0.75f)
    val head = Offset(neck.x + headDX, neck.y + headDY - 5 - sin(breath) * 0.6f)
    val lift = jump * 0.9f
    fun target(joint: Offset, dx: Float, h: Float) = Offset(joint.x + dx, FLOOR - h - lift)
    // A paw brought up to the mouth while washing.
    val fs = p[Part.FACE_TURN] * 6
    val mouth = head + Offset(cos(headA) * (fs + 2) - sin(headA) * 12, sin(headA) * (fs + 2) + cos(headA) * 12) * HEAD_SCALE
    val nearFrontTarget = mix(target(shoulder, p[Part.NEAR_FRONT_X], p[Part.NEAR_FRONT_H]), mouth, p[Part.PAW].coerceIn(0f, 1f))
    p[Part.BODY_A] = bodyA
    p[Part.HEAD_A] = headA
    return BodyShape(
        hip = hip,
        chest = chest,
        along = u,
        up = n,
        hipRadius = rH,
        chestRadius = rC,
        head = head,
        nearFront = frontLeg(shoulder + Offset(3f, 0f), nearFrontTarget),
        farFront = frontLeg(shoulder + Offset(-4f, -2f), target(shoulder, p[Part.FAR_FRONT_X], p[Part.FAR_FRONT_H])),
        nearBack = backLeg(hipJoint + Offset(2f, 0f), target(hipJoint, p[Part.NEAR_BACK_X], p[Part.NEAR_BACK_H]), p[Part.HOCK]),
        farBack = backLeg(hipJoint + Offset(-5f, -2f), target(hipJoint, p[Part.FAR_BACK_X], p[Part.FAR_BACK_H]), p[Part.HOCK]),
    )
}

internal operator fun FloatArray.get(part: Part): Float = this[part.ordinal]

internal operator fun FloatArray.set(part: Part, value: Float) {
    this[part.ordinal] = value
}
