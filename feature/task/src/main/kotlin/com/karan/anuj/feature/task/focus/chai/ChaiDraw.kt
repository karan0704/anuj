package com.karan.anuj.feature.task.focus.chai

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/** Chai's own coat; the room and the toys take the app's theme. */
private object Coat {
    val fur = Color(0xFFF0913E)
    val furLight = Color(0xFFF9B672)
    val furShade = Color(0xFFD6732A)
    val far = Color(0xFFCF6C2B)
    val stripe = Color(0xFFB5581C)
    val cream = Color(0xFFFFF2DF)
    val line = Color(0xFF6B3410)
    val pink = Color(0xFFEF8AA5)
    val earPink = Color(0xFFF6A8BC)
    val iris = Color(0xFF8FDC6A)
    val irisDeep = Color(0xFF4F9A38)
    val pupil = Color(0xFF182022)
    val mouth = Color(0xFF4A1D0C)
    val blush = Color(0x8CEF8AA5)
    val wingTop = Color(0xFFF7C948)
    val wingBottom = Color(0xFFEF8AA5)
    val bug = Color(0xFF3A2A1A)
    val leaf = Color(0xFF6FA86B)
}

/** The theme's colours the room is drawn in. */
internal class RoomColours(val wall: Color, val floor: Color, val rug: Color, val accent: Color, val dark: Boolean)

private const val DEG = (180 / PI).toFloat()

/**
 * Draws the part of the room the box shows for one frame, scaled from room
 * units to the canvas. The room is wider than the box; everything in it is
 * moved by the view's place ([Chai.camera]), so the room slides as the view
 * follows Chai.
 */
internal fun DrawScope.drawChaiRoom(chai: Chai, colours: RoomColours) {
    val k = size.width / ROOM_WIDTH
    scale(k, k, pivot = Offset.Zero) {
        drawRect(colours.wall, size = Size(ROOM_WIDTH, ROOM_HEIGHT))
        drawRect(colours.floor, topLeft = Offset(0f, FLOOR - 6), size = Size(ROOM_WIDTH, ROOM_HEIGHT - FLOOR + 6))
        translate(-chai.camera, 0f) {
            drawFurniture(colours)
            drawBall(chai, colours)
            drawCat(chai, colours)
            drawButterfly(chai)
        }
    }
}

/** A window, a rug, a cushion and a plant: enough in the room to see it slide as the view moves. */
private fun DrawScope.drawFurniture(colours: RoomColours) {
    val frame = colours.rug
    val pane = colours.floor
    drawRoundRect(frame, topLeft = Offset(WINDOW_X - 44, 40f), size = Size(88f, 92f), cornerRadius = CornerRadius(8f))
    drawRoundRect(pane, topLeft = Offset(WINDOW_X - 38, 46f), size = Size(76f, 80f), cornerRadius = CornerRadius(5f))
    drawRect(frame, topLeft = Offset(WINDOW_X - 2, 46f), size = Size(4f, 80f))
    drawRect(frame, topLeft = Offset(WINDOW_X - 38, 84f), size = Size(76f, 4f))
    oval(colours.rug, Offset(WORLD_WIDTH / 2, FLOOR + 12), 150f, 14f)
    oval(colours.rug, Offset(CUSHION_X, FLOOR - 2), 46f, 11f)
    oval(colours.accent.copy(alpha = 0.35f), Offset(CUSHION_X, FLOOR - 5), 40f, 8f)
    // A plant in a pot: three leaves over a rounded pot.
    for ((dx, angle) in listOf(-9f to -0.5f, 0f to 0f, 9f to 0.5f)) {
        turnedOval(Coat.leaf, Offset(PLANT_X + dx, FLOOR - 62), 8f, 22f, angle)
    }
    drawRoundRect(frame, topLeft = Offset(PLANT_X - 18, FLOOR - 40), size = Size(36f, 40f), cornerRadius = CornerRadius(7f))
}

private const val WINDOW_X = 250f
private const val PLANT_X = 690f

private fun DrawScope.oval(colour: Color, centre: Offset, rx: Float, ry: Float) =
    drawOval(colour, topLeft = Offset(centre.x - rx, centre.y - ry), size = Size(rx * 2, ry * 2))

private fun DrawScope.ovalLine(colour: Color, centre: Offset, rx: Float, ry: Float, width: Float) =
    drawOval(colour, topLeft = Offset(centre.x - rx, centre.y - ry), size = Size(rx * 2, ry * 2), style = Stroke(width))

/** An oval turned by [angle] radians about its centre. */
private fun DrawScope.turnedOval(colour: Color, centre: Offset, rx: Float, ry: Float, angle: Float) =
    rotateRad(angle, pivot = centre) { drawOval(colour, topLeft = Offset(centre.x - rx, centre.y - ry), size = Size(rx * 2, ry * 2)) }

private fun Path.arcAt(centre: Offset, r: Float, from: Float, sweep: Float) =
    arcTo(Rect(centre, r), from * DEG, sweep * DEG, forceMoveTo = false)

private fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.segment(colour: Color, a: Offset, b: Offset, width: Float) =
    drawLine(colour, a, b, width, cap = StrokeCap.Round)

/** A rounded shape from one circle to another: a limb part that tapers. */
private fun capsule(a: Offset, ra: Float, b: Offset, rb: Float): Path {
    val ang = atan2(b.y - a.y, b.x - a.x)
    return Path().apply {
        arcAt(a, ra, ang + PI.toFloat() / 2, PI.toFloat())
        lineTo(b.x + cos(ang - PI.toFloat() / 2) * rb, b.y + sin(ang - PI.toFloat() / 2) * rb)
        arcAt(b, rb, ang - PI.toFloat() / 2, PI.toFloat())
        close()
    }
}

private fun DrawScope.drawLeg(leg: Leg, radii: FloatArray, colour: Color) {
    val parts = (0 until leg.joints.size - 1).map { capsule(leg.joints[it], radii[it], leg.joints[it + 1], radii[it + 1]) }
    parts.forEach { drawPath(it, Coat.line, style = line(4.2f)) }
    parts.forEach { drawPath(it, colour) }
    // The paw: a soft oval with two toe lines.
    val paw = Offset(leg.paw.x + 2.5f, leg.paw.y - 0.5f)
    oval(colour, paw, 8f, 5.4f)
    ovalLine(Coat.line, paw, 8f, 5.4f, 2.2f)
    for (dx in floatArrayOf(1.5f, 5f)) {
        segment(Coat.line, Offset(leg.paw.x + dx + 1, leg.paw.y + 2.5f), Offset(leg.paw.x + dx + 1, leg.paw.y + 0.5f), 1.2f)
    }
}

private fun DrawScope.drawBody(g: BodyShape, p: FloatArray) {
    val an = atan2(g.up.y, g.up.x)
    val topHip = g.hip + g.up * g.hipRadius
    val topChest = g.chest + g.up * g.chestRadius
    val bottomHip = g.hip + g.up * -g.hipRadius
    val mid = mix(g.hip, g.chest, 0.5f)
    val rm = (g.hipRadius + g.chestRadius) / 2
    val backCurve = mid + g.up * (rm + p[Part.ARCH])
    val bellyCurve = mid + g.up * -(rm + p[Part.SAG])
    val body = Path().apply {
        moveTo(topHip.x, topHip.y)
        quadraticTo(backCurve.x, backCurve.y, topChest.x, topChest.y)
        arcAt(g.chest, g.chestRadius, an, PI.toFloat())
        quadraticTo(bellyCurve.x, bellyCurve.y, bottomHip.x, bottomHip.y)
        arcAt(g.hip, g.hipRadius, an + PI.toFloat(), PI.toFloat())
        close()
    }
    drawFurTufts(g, topHip, topChest, p[Part.FLUFF])
    drawPath(body, Coat.line, style = line(4.5f))
    val top = mix(topHip, topChest, 0.5f)
    val bottom = mid + g.up * -HIP_RADIUS
    drawPath(body, Brush.linearGradient(0f to Coat.furLight, 0.45f to Coat.fur, 1f to Coat.furShade, start = top, end = bottom))
    clipPath(body) {
        // Cream chest and belly.
        val chest = g.chest + g.up * (-g.chestRadius * 0.55f) + g.along * (g.chestRadius * 0.35f)
        turnedOval(Coat.cream, chest, 15f, 19f, atan2(g.along.y, g.along.x))
        // Tabby stripes across the back.
        for (t in floatArrayOf(0.12f, 0.32f, 0.52f, 0.72f)) {
            val s = mix(topHip, topChest, t)
            val a = s + g.up * 3f
            val b = s + g.up * -15f + g.along * -3f
            val stripe = Path().apply {
                moveTo(a.x, a.y)
                quadraticTo(s.x - g.along.x * 4, s.y - g.along.y * 4, b.x, b.y)
            }
            drawPath(stripe, Coat.stripe, style = line(4.2f))
        }
    }
}

/**
 * Little points of fur standing out along the back and at the chest, so the
 * coat reads as fur and not a smooth shell. [fluff] makes them stand up and
 * grow, as a startled or shaking cat's fur does.
 */
private fun DrawScope.drawFurTufts(g: BodyShape, topHip: Offset, topChest: Offset, fluff: Float) {
    val f = fluff.coerceIn(0f, 1f)
    val tall = 3.5f + f * 7f
    val tuft = Path()
    for (i in 0 until BACK_TUFTS) {
        val t = (i + 0.5f) / BACK_TUFTS
        val base = mix(topHip, topChest, t) + g.up * -1.5f
        val half = g.along * 4.5f
        val tip = base + g.up * (tall * (0.7f + 0.3f * ((i * 7) % 3) / 2f)) + g.along * -2f
        tuft.moveTo(base.x - half.x, base.y - half.y)
        tuft.lineTo(tip.x, tip.y)
        tuft.lineTo(base.x + half.x, base.y + half.y)
        tuft.close()
    }
    // The chest ruff, under the neck.
    val ruff = g.chest + g.along * (g.chestRadius * 0.7f) + g.up * (-g.chestRadius * 0.45f)
    val chestTuft = Path()
    for (k in -1..1) {
        val base = ruff + g.up * (k * 6f)
        val tip = base + g.along * (4f + f * 6f) + g.up * (-2f + k * 1.5f)
        chestTuft.moveTo(base.x, base.y - 3f)
        chestTuft.lineTo(tip.x, tip.y)
        chestTuft.lineTo(base.x, base.y + 3f)
        chestTuft.close()
    }
    drawPath(tuft, Coat.line, style = line(3f))
    drawPath(chestTuft, Coat.line, style = line(3f))
    drawPath(tuft, Coat.furLight)
    drawPath(chestTuft, Coat.cream)
}

private const val BACK_TUFTS = 7

private fun DrawScope.drawTail(chai: Chai, g: BodyShape, p: FloatArray) {
    val segs = 12
    val seg = 7.4f
    var pt = g.hip + g.along * (-g.hipRadius * 0.8f) + g.up * (g.hipRadius * 0.25f)
    val pts = mutableListOf(pt)
    for (i in 1..segs) {
        val k = i.toFloat() / segs
        val phi = p[Part.TAIL_BASE] + p[Part.TAIL_CURL] * k + p[Part.TAIL_WAVE] * sin(chai.time * 2.2f - i * 0.5f) * (0.3f + k)
        pt = Offset(pt.x - cos(phi) * seg, minOf(pt.y - sin(phi) * seg, FLOOR - 5))
        pts += pt
    }
    // A startled cat's tail puffs up like a bottle brush.
    val puff = p[Part.FLUFF].coerceIn(0f, 1f) * 6f
    fun width(i: Int) = 12 - i * 0.45f + puff * (0.4f + i / segs.toFloat())
    for (i in 0 until segs) segment(Coat.line, pts[i], pts[i + 1], width(i) + 4.5f)
    for (i in 0 until segs) {
        val colour = if (i >= segs - 2 || i % 3 == 2) Coat.stripe else Coat.fur
        segment(colour, pts[i], pts[i + 1], width(i))
    }
}

private class Ear(val outer: Path, val inner: Path)

private fun ear(cx: Float, side: Int, flat: Float): Ear {
    val f = flat.coerceIn(0f, 1f)
    val outer = Path().apply {
        moveTo(cx - 10, -11f)
        lineTo(cx - 1 + side * f * 10, -35 + f * 15)
        lineTo(cx + 9, -15f)
        close()
    }
    val inner = Path().apply {
        moveTo(cx - 6, -14f)
        lineTo(cx - 1 + side * f * 9, -29 + f * 13)
        lineTo(cx + 5, -16f)
        close()
    }
    return Ear(outer, inner)
}

@Suppress("LongMethod")
private fun DrawScope.drawHead(chai: Chai, g: BodyShape, p: FloatArray, look: Offset?, dark: Boolean) {
    val h = g.head
    translate(h.x, h.y) {
        rotateRad(p[Part.HEAD_A], pivot = Offset.Zero) {
            // A big round head reads as cute.
            scale(HEAD_SCALE, HEAD_SCALE, pivot = Offset.Zero) {
                val fs = p[Part.FACE_TURN] * 6
                val flick = if (chai.earFlick > 0) sin(chai.earFlick * 30) * 0.35f else 0f

                // Ears, then the head and cheek tufts as one shape: outline first, then fill.
                val ears = listOf(ear(fs * 0.5f - 12, -1, p[Part.EAR] + flick), ear(fs * 0.5f + 12, 1, p[Part.EAR]))
                val head = Path().apply { addOval(Rect(-25f, -20.5f, 25f, 20.5f)) }
                val puff = 1 + p[Part.FLUFF].coerceIn(0f, 1f) * 0.45f
                val tufts = Path().apply {
                    moveTo(-20f, 1f); lineTo(-20f - 9f * puff, 13f * puff); lineTo(-13f, 14f); close()
                    moveTo(20f, 1f); lineTo(20f + 9f * puff, 13f * puff); lineTo(13f, 14f); close()
                    // A small tuft on the crown.
                    moveTo(-5f, -19f); lineTo(fs * 0.3f, -24f - 4f * (puff - 1) * 2); lineTo(5f, -19f); close()
                }
                ears.forEach { drawPath(it.outer, Coat.line, style = line(4.5f)) }
                drawPath(head, Coat.line, style = line(4.5f))
                drawPath(tufts, Coat.line, style = line(4.5f))
                ears.forEach { drawPath(it.outer, Coat.fur) }
                ears.forEach { drawPath(it.inner, Coat.earPink) }
                val furBrush = Brush.verticalGradient(0f to Coat.furLight, 0.55f to Coat.fur, 1f to Coat.furShade, startY = -20f, endY = 20f)
                drawPath(tufts, furBrush)
                drawPath(head, furBrush)

                // Tabby "M" on the forehead.
                floatArrayOf(-6f, 0f, 6f).forEachIndexed { i, dx ->
                    segment(Coat.stripe, Offset(fs * 0.5f + dx, -19f), Offset(fs * 0.5f + dx * 0.8f, if (i == 1) -11f else -13f), 3f)
                }
                // Cheek stripes.
                for (y in floatArrayOf(-3f, 2f)) {
                    segment(Coat.stripe, Offset(-23f, y), Offset(-17f, y + 0.5f), 3f)
                    segment(Coat.stripe, Offset(23f, y), Offset(17f, y + 0.5f), 3f)
                }

                // Cream muzzle and chin.
                drawCircle(Coat.cream, 6.6f, Offset(fs - 4.8f, 7.5f))
                drawCircle(Coat.cream, 6.6f, Offset(fs + 4.8f, 7.5f))
                oval(Coat.cream, Offset(fs, 12f), 5.5f, 4f)

                // Eyes.
                val open = p[Part.EYE] * if (chai.time < chai.blinkUntil) 0f else 1f
                for (ex in floatArrayOf(-9.5f, 9.5f)) {
                    val x = fs + ex
                    val y = -3f
                    when {
                        p[Part.HAPPY] > 0.5f -> drawArc(
                            Coat.line, 1.1f * 180, 0.8f * 180, false,
                            topLeft = Offset(x - 4.6f, y + 2 - 4.6f), size = Size(9.2f, 9.2f), style = line(2.4f),
                        )
                        open < 0.18f -> drawArc(
                            Coat.line, 0.2f * 180, 0.6f * 180, false,
                            topLeft = Offset(x - 5, y - 2.5f - 5), size = Size(10f, 10f), style = line(2.4f),
                        )
                        else -> {
                            val ry = 6.6f * open
                            val eye = Path().apply { addOval(Rect(x - 5.8f, y - ry, x + 5.8f, y + ry)) }
                            drawPath(eye, Brush.radialGradient(listOf(Coat.iris, Coat.irisDeep), center = Offset(x, y - 1.5f), radius = 7f))
                            clipPath(eye) {
                                // The pupil turns toward what Chai is looking at.
                                var ox = 1.2f
                                var oy = 0.4f
                                if (look != null) {
                                    val dx = look.x - (h.x + x)
                                    val dy = look.y - (h.y + y)
                                    val d = hypot(dx, dy).takeIf { it > 0 } ?: 1f
                                    ox = dx / d * 1.9f
                                    oy = dy / d * 1.9f
                                }
                                oval(Coat.pupil, Offset(x + ox, y + oy), 1.8f + 2f * p[Part.PUPIL].coerceIn(0f, 1f), 5.4f * open)
                                drawCircle(Color.White, 1.8f, Offset(x - 1.8f + ox * 0.3f, y - 2.6f))
                                drawCircle(Color.White, 0.9f, Offset(x + 1.6f + ox * 0.3f, y + 2.2f))
                            }
                            drawPath(eye, Coat.line, style = Stroke(1.8f))
                        }
                    }
                }

                // Brows: shown only with feeling; raised at the middle when sad, lowered when cross.
                val brow = p[Part.BROW].coerceIn(-1f, 1f)
                if (abs(brow) > 0.08f) {
                    for (ex in floatArrayOf(-9.5f, 9.5f)) {
                        val inner = fs + ex - sign(ex) * 4.5f
                        val outer = fs + ex + sign(ex) * 4.5f
                        segment(Coat.stripe.copy(alpha = abs(brow)), Offset(inner, -11.5f - brow * 3.5f), Offset(outer, -11.5f + brow * 1.5f), 2.2f)
                    }
                }

                // Nose, mouth (a dark opening when yawning, never a tongue), whiskers.
                val nose = Path().apply {
                    moveTo(fs - 3.2f, 3.2f); lineTo(fs + 3.2f, 3.2f); lineTo(fs, 6.4f); close()
                }
                drawPath(nose, Coat.pink)
                drawPath(nose, Coat.line, style = line(1.2f))
                if (p[Part.MOUTH] > 0.05f) {
                    oval(Coat.mouth, Offset(fs, 11.5f), 3.8f, 5 * p[Part.MOUTH])
                } else {
                    // A content cat's mouth curls up at the corners.
                    val smile = p[Part.SMILE].coerceIn(0f, 1f)
                    val mouth = Path().apply {
                        moveTo(fs, 6.4f); lineTo(fs, 8.4f)
                        quadraticTo(fs - 2.4f, 11f + smile * 1.2f, fs - 5 - smile, 9.2f - smile * 2f)
                        moveTo(fs, 8.4f)
                        quadraticTo(fs + 2.4f, 11f + smile * 1.2f, fs + 5 + smile, 9.2f - smile * 2f)
                    }
                    drawPath(mouth, Coat.line, style = line(1.5f))
                }
                val glasses = p[Part.GLASSES].coerceIn(0f, 1f)
                if (glasses > 0.05f) {
                    val rim = Coat.line.copy(alpha = glasses)
                    for (ex in floatArrayOf(-9.5f, 9.5f)) drawCircle(rim, 7.6f, Offset(fs + ex, -3f), style = Stroke(1.6f))
                    segment(rim, Offset(fs - 2f, -4f), Offset(fs + 2f, -4f), 1.6f)
                    segment(rim, Offset(fs - 17f, -4f), Offset(fs - 23f, -7f), 1.4f)
                    segment(rim, Offset(fs + 17f, -4f), Offset(fs + 23f, -7f), 1.4f)
                }
                if (p[Part.HAPPY] > 0.5f) {
                    oval(Coat.blush, Offset(fs - 15, 6f), 4f, 2.2f)
                    oval(Coat.blush, Offset(fs + 15, 6f), 4f, 2.2f)
                }
                val whisker = if (dark) Color(0xD9FFF7EC) else Color(0xBF6E503C)
                for (side in intArrayOf(-1, 1)) {
                    for (y in floatArrayOf(5f, 9f)) {
                        val w = Path().apply {
                            moveTo(fs + side * 9, y + 1)
                            val forward = p[Part.WHISKER].coerceIn(-1f, 1f)
                            quadraticTo(fs + side * 20, y - 1 - forward * 2, fs + side * (30 - forward * 3), y + (y - 7) * 0.6f - forward * 5)
                        }
                        drawPath(w, whisker, style = Stroke(1f))
                    }
                }
            }
        }
    }
}

/** Three small z's drifting up while Chai sleeps, drawn as strokes so no font is needed. */
private fun DrawScope.drawZ(chai: Chai, g: BodyShape, dark: Boolean) {
    if (!chai.sleeping) return
    val ink = if (dark) Color(0xFFECE6DC) else Color(0xFF1F2B2C)
    for (i in 0 until 3) {
        val k = (chai.time * 0.35f + i / 3f) % 1f
        val x = g.head.x + 18 + k * 16
        val y = g.head.y - 34 - k * 30
        val z = Path().apply {
            moveTo(x, y - 8); lineTo(x + 7, y - 8); lineTo(x, y); lineTo(x + 7, y)
        }
        drawPath(z, ink.copy(alpha = (1 - k) * if (dark) 0.7f else 0.55f), style = line(1.8f))
    }
}

private val BACK = floatArrayOf(13f, 7.2f, 5.4f, 5f)
private val BACK_FAR = floatArrayOf(11f, 6.4f, 5f, 4.8f)
private val FRONT = floatArrayOf(8.6f, 6.4f, 5.6f)
private val FRONT_FAR = floatArrayOf(7.6f, 5.8f, 5.2f)

private fun DrawScope.drawCat(chai: Chai, colours: RoomColours) {
    val p = chai.pose.copyOf()
    p[Part.SAG] = p[Part.SAG] + chai.belly
    p[Part.HEAD_DY] = p[Part.HEAD_DY] + chai.bob
    val g = solve(p, chai.time, chai.breath, chai.sleeping, chai.jump)
    val look = chai.look?.invoke()?.let { Offset((it.x - chai.x) * chai.facing, it.y) }
    // Soft shadow on the floor.
    oval(Color.Black.copy(alpha = 0.13f), Offset(chai.x + chai.facing * 30, FLOOR + 3), 62 * (1 - chai.jump / 140), 6f)
    translate(chai.x, 0f) {
        scale(chai.facing, 1f, pivot = Offset.Zero) {
            drawLeg(g.farBack, BACK_FAR, Coat.far)
            drawLeg(g.farFront, FRONT_FAR, Coat.far)
            drawTail(chai, g, p)
            val tucked = p[Part.LIE] > 0.5f
            if (tucked) {
                drawLeg(g.nearBack, BACK, Coat.fur)
                drawLeg(g.nearFront, FRONT, Coat.fur)
            }
            drawBody(g, p)
            if (!tucked) {
                // The near haunch: the round thigh muscle a sitting cat shows.
                drawLeg(g.nearBack, BACK, Coat.fur)
                val hip = g.nearBack.joints[0]
                val knee = g.nearBack.joints[1]
                val centre = Offset(hip.x * 0.55f + knee.x * 0.45f, hip.y * 0.55f + knee.y * 0.45f)
                rotateRad(atan2(knee.y - hip.y, knee.x - hip.x), pivot = centre) {
                    val haunch = Path().apply { addOval(Rect(centre.x - 23, centre.y - 16, centre.x + 23, centre.y + 16)) }
                    drawPath(haunch, Coat.line, style = Stroke(4.2f))
                    drawPath(haunch, Brush.verticalGradient(listOf(Coat.furLight, Coat.furShade), startY = centre.y - 16, endY = centre.y + 16))
                }
            }
            if (!tucked || p[Part.PAW] > 0.3f) drawLeg(g.nearFront, FRONT, Coat.fur)
            drawHead(chai, g, p, look, colours.dark)
            drawZ(chai, g, colours.dark)
            if (chai.book.on) drawBook(chai.book.page, colours)
        }
    }
}

/** An open book on the floor in front of Chai's paws, in the cat's own frame; [page] turns one page over. */
private fun DrawScope.drawBook(page: Float, colours: RoomColours) {
    val cx = BOOK_AHEAD
    val y = FLOOR - 3
    oval(Color.Black.copy(alpha = 0.12f), Offset(cx, FLOOR + 2), 26f, 3f)
    val cover = Path().apply {
        moveTo(cx - 26, y); lineTo(cx - 22, y - 9); lineTo(cx + 22, y - 9); lineTo(cx + 26, y); close()
    }
    drawPath(cover, colours.accent)
    drawPath(cover, Coat.line, style = line(1.6f))
    val pageColour = Color(0xFFFFFBF2)
    val left = Path().apply { moveTo(cx - 23, y - 2); lineTo(cx - 19, y - 10); lineTo(cx, y - 8); lineTo(cx, y - 1); close() }
    val right = Path().apply { moveTo(cx, y - 1); lineTo(cx, y - 8); lineTo(cx + 19, y - 10); lineTo(cx + 23, y - 2); close() }
    drawPath(left, pageColour)
    drawPath(right, pageColour)
    for (k in 1..3) {
        segment(Coat.line.copy(alpha = 0.3f), Offset(cx - 18 + k, y - 8 + k * 1.6f), Offset(cx - 4, y - 7 + k * 1.6f), 0.7f)
        segment(Coat.line.copy(alpha = 0.3f), Offset(cx + 4, y - 7 + k * 1.6f), Offset(cx + 18 - k, y - 8 + k * 1.6f), 0.7f)
    }
    if (page in 0.01f..0.99f) {
        // The turning page lifts and falls over the spine.
        val tipX = cx + 20 - 40 * page
        val tipY = y - 9 - sin(page * PI.toFloat()) * 14
        val turning = Path().apply { moveTo(cx, y - 1); lineTo(cx, y - 8); lineTo(tipX, tipY); lineTo(tipX + 2, tipY + 7); close() }
        drawPath(turning, pageColour)
        drawPath(turning, Coat.line.copy(alpha = 0.5f), style = line(0.8f))
    }
    segment(Coat.line.copy(alpha = 0.5f), Offset(cx, y - 1), Offset(cx, y - 8), 0.9f)
}

private fun DrawScope.drawBall(chai: Chai, colours: RoomColours) {
    val ball = chai.ball
    if (!ball.on) return
    val r = 10f
    val y = FLOOR - r + 1
    oval(Color.Black.copy(alpha = 0.12f), Offset(ball.x, FLOOR + 3), 11f, 3f)
    translate(ball.x, y) {
        rotateRad(ball.turn, pivot = Offset.Zero) {
            drawCircle(colours.accent, r, Offset.Zero)
            drawCircle(Coat.line, r, Offset.Zero, style = Stroke(2.2f))
            for ((dx, k) in listOf(-4f to 0.9f, 0f to 1.1f, 4f to 0.9f)) {
                rotateRad(0.5f, pivot = Offset(dx, 0f)) { ovalLine(Color.White.copy(alpha = 0.55f), Offset(dx, 0f), 3.5f * k, r - 1.5f, 1.4f) }
            }
        }
    }
    // The loose end of the yarn.
    val end = Path().apply {
        moveTo(ball.x, FLOOR - 2)
        quadraticTo(ball.x - 14 - sin(ball.turn) * 6, FLOOR + 2, ball.x - 26, FLOOR - 1)
    }
    drawPath(end, colours.accent, style = Stroke(1.6f))
}

private fun DrawScope.drawButterfly(chai: Chai) {
    val fly = chai.butterfly
    if (!fly.on) return
    val flap = abs(sin(chai.time * 18))
    translate(fly.x, fly.y) {
        turnedOval(Coat.wingTop, Offset(-4 * flap, -3f), 6 * flap + 1, 5f, -0.4f)
        turnedOval(Coat.wingTop, Offset(4 * flap, -3f), 6 * flap + 1, 5f, 0.4f)
        turnedOval(Coat.wingBottom, Offset(-3 * flap, 3f), 4 * flap + 1, 3.5f, 0.3f)
        turnedOval(Coat.wingBottom, Offset(3 * flap, 3f), 4 * flap + 1, 3.5f, -0.3f)
        oval(Coat.bug, Offset.Zero, 1.4f, 5f)
    }
}
