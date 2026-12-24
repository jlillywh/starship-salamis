package com.lillywhite.gravityrun.game

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.Physics
import com.lillywhite.gravityrun.core.Planet
import com.lillywhite.gravityrun.core.PlanetLook
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The planet palette, read from art_colors.xml by the [Renderer]. */
class PlanetColors(
    val ink: Int,
    val sun: IntArray, // core, mid, glow, glow outer, kill ring
    val giant: IntArray, // 1, 2, 3, ring
    val rock: IntArray,
    val ice: IntArray,
    val lava: IntArray,
    val gravityRing: Int,
)

/**
 * Pre-built drawing of one arena's planets (art bible "Planets"): every path and detail is made once,
 * when the arena is chosen, seeded per planet so nothing flickers; [drawRings] and [draw] allocate nothing.
 */
class PlanetArt(val arena: Arena, physics: Physics, thrust: Double, private val c: PlanetColors) {
    private class One(val p: Planet, val holdR: Float) {
        val disc = Path()
        val shadow = Path()
        /** Filled detail shapes and their colours (bands, crater rims/floors, caps, plates). */
        val fills = ArrayList<Path>()
        val fillColors = ArrayList<Int>()
        /** Stroked detail lines (cracks) and their colour/width. */
        val lines = ArrayList<Path>()
        var lineColor = 0
        var lineWidth = 1f
        val ring = RectF()
    }

    private val planets = arena.planets.mapIndexed { i, p -> build(i, p, physics.holdRadius(i, thrust).toFloat()) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    private val dotted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 1.5f
        pathEffect = DashPathEffect(floatArrayOf(2f, 8f), 0f)
        color = c.gravityRing
    }

    private fun build(index: Int, p: Planet, holdR: Float): One {
        val o = One(p, holdR)
        val x = p.x.toFloat()
        val y = p.y.toFloat()
        val r = p.radius.toFloat()
        val rng = java.util.Random(index * 7919L + p.look.ordinal * 31L + (p.radius * 10).toLong())
        o.disc.addCircle(x, y, r, Path.Direction.CW)
        // Shared top-left light: the shadow is the disc minus a slightly larger circle shifted to the light
        val lit = Path().apply { addCircle(x - 0.25f * r, y - 0.25f * r, 1.05f * r, Path.Direction.CW) }
        o.shadow.op(o.disc, lit, Path.Op.DIFFERENCE)
        fun rnd(lo: Float, hi: Float) = lo + (hi - lo) * rng.nextFloat()
        fun jagged(cx: Float, cy: Float, len: Float, segs: Int): Path {
            val path = Path()
            var px = cx; var py = cy
            var a = rnd(0f, 6.2832f)
            path.moveTo(px, py)
            repeat(segs) {
                a += rnd(-1.1f, 1.1f)
                px += cos(a) * len / segs; py += sin(a) * len / segs
                path.lineTo(px, py)
            }
            return path
        }
        when (p.look) {
            PlanetLook.SUN -> {}
            PlanetLook.GIANT -> {
                // Bands, tilted -15 degrees with the ring, alternating rust and sand, uneven spacing
                val bands = if (r < 50) 3 else 5
                var top = -0.85f * r
                for (b in 0 until bands) {
                    val hgt = rnd(0.12f, 0.22f) * r
                    val band = Path().apply { addRect(x - 1.2f * r, y + top, x + 1.2f * r, y + top + hgt, Path.Direction.CW) }
                    val m = android.graphics.Matrix().apply { setRotate(-15f, x, y) }
                    band.transform(m)
                    o.fills += band; o.fillColors += if (b % 2 == 0) c.giant[1] else c.giant[2]
                    top += hgt + rnd(0.08f, 0.2f) * r
                }
                o.ring.set(x - 1.6f * r, y - 0.42f * r, x + 1.6f * r, y + 0.42f * r)
            }
            PlanetLook.ROCK -> {
                val n = 3 + floor(r / 20f).toInt()
                repeat(n) {
                    val cr = maxOf(rnd(0.12f, 0.28f) * r, 4f)
                    val a = rnd(0f, 6.2832f)
                    val d = rnd(0.15f, 0.85f) * r
                    val cx = x + cos(a) * d
                    val cy = y + sin(a) * d
                    o.fills += Path().apply { addCircle(cx, cy, cr, Path.Direction.CW) }; o.fillColors += c.rock[2]
                    // Floor shifted toward the light, so the lit rim shows lower-right
                    o.fills += Path().apply { addCircle(cx - 0.15f * cr, cy - 0.15f * cr, cr * 0.8f, Path.Direction.CW) }
                    o.fillColors += c.rock[1]
                }
            }
            PlanetLook.ICE -> {
                // Polar caps with a wavy edge (3 shallow bumps)
                for (north in booleanArrayOf(true, false)) {
                    val edge = if (north) y - 0.6f * r else y + 0.7f * r
                    val far = if (north) y - 1.2f * r else y + 1.2f * r
                    val cap = Path()
                    cap.moveTo(x - 1.1f * r, far)
                    cap.lineTo(x - 1.1f * r, edge)
                    val bump = 0.12f * r * (if (north) 1f else -1f)
                    for (k in 0 until 3) {
                        val x0 = x - 1.1f * r + k * (2.2f * r / 3)
                        cap.quadTo(x0 + 2.2f * r / 6, edge + bump, x0 + 2.2f * r / 3, edge)
                    }
                    cap.lineTo(x + 1.1f * r, far)
                    cap.close()
                    o.fills += cap; o.fillColors += c.ice[2]
                }
                repeat(3 + floor(r / 30f).toInt()) {
                    o.lines += jagged(x + rnd(-0.6f, 0.6f) * r, y + rnd(-0.35f, 0.4f) * r, rnd(0.5f, 0.9f) * r, 3 + rng.nextInt(2))
                }
                o.lineColor = c.ice[1]; o.lineWidth = maxOf(1.5f, 0.03f * r)
            }
            PlanetLook.LAVA -> {
                repeat(3 + rng.nextInt(3)) {
                    val pr = rnd(0.3f, 0.5f) * r
                    val a0 = rnd(0f, 6.2832f)
                    val d = rnd(0.1f, 0.7f) * r
                    val cx = x + cos(a0) * d
                    val cy = y + sin(a0) * d
                    val sides = 5 + rng.nextInt(3)
                    val plate = Path()
                    for (k in 0 until sides) {
                        val a = 6.2832f * k / sides + rnd(-0.2f, 0.2f)
                        val rr = pr * rnd(0.75f, 1f)
                        if (k == 0) plate.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else plate.lineTo(cx + cos(a) * rr, cy + sin(a) * rr)
                    }
                    plate.close()
                    o.fills += plate; o.fillColors += c.lava[1]
                }
                repeat(4 + floor(r / 25f).toInt()) {
                    o.lines += jagged(x + rnd(-0.6f, 0.6f) * r, y + rnd(-0.6f, 0.6f) * r, rnd(0.5f, 0.9f) * r, 3 + rng.nextInt(2))
                }
                o.lineColor = c.lava[2]; o.lineWidth = maxOf(2f, 0.045f * r)
            }
        }
        return o
    }

    /** The faint dotted "can't just thrust out" circles, drawn under everything else. */
    fun drawRings(canvas: Canvas, ph: Physics) {
        for (i in planets.indices) {
            val o = planets[i]
            if (o.holdR >= 1.15f * o.p.radius.toFloat()) canvas.drawCircle(ph.planetX(i).toFloat(), ph.planetY(i).toFloat(), o.holdR, dotted)
        }
    }

    /**
     * Every planet where [ph] has it now: the paths are built at each planet's start point, so a moving moon
     * (M5) is drawn shifted along its path (the light stays top-left, like every other world).
     */
    fun draw(canvas: Canvas, time: Double, ph: Physics) {
        for (i in planets.indices) {
            val o = planets[i]
            val moved = o.p.moving
            if (moved) { canvas.save(); canvas.translate((ph.planetX(i) - o.p.x).toFloat(), (ph.planetY(i) - o.p.y).toFloat()) }
            if (o.p.look == PlanetLook.SUN) drawSun(canvas, o, time) else drawPlanet(canvas, o, time)
            if (moved) canvas.restore()
        }
    }

    private fun drawSun(cv: Canvas, o: One, time: Double) {
        val x = o.p.x.toFloat()
        val y = o.p.y.toFloat()
        val k = o.p.radius.toFloat()
        val pulse = 1f + 0.04f * sin(time * 2.0).toFloat()
        fill.color = c.sun[3]; cv.drawCircle(x, y, k * 2.4f * pulse, fill)
        fill.color = c.sun[2]; cv.drawCircle(x, y, k * 1.7f, fill)
        fill.color = c.sun[1]; cv.drawCircle(x, y, k * 1.3f, fill)
        fill.color = c.sun[0]; cv.drawCircle(x, y, k, fill)
        stroke.color = c.sun[4]; stroke.strokeWidth = 2.5f
        cv.drawCircle(x, y, k, stroke)
    }

    private fun base(look: PlanetLook) = when (look) {
        PlanetLook.GIANT -> c.giant[0]
        PlanetLook.ROCK -> c.rock[0]
        PlanetLook.ICE -> c.ice[0]
        else -> c.lava[0]
    }

    private fun drawPlanet(cv: Canvas, o: One, time: Double) {
        val x = o.p.x.toFloat()
        val y = o.p.y.toFloat()
        val r = o.p.radius.toFloat()
        val outline = (0.06f * r).coerceIn(2.5f, 4f)
        val giant = o.p.look == PlanetLook.GIANT
        if (giant) ringHalf(cv, o, back = true)
        fill.color = base(o.p.look)
        cv.drawPath(o.disc, fill)
        cv.save()
        cv.clipPath(o.disc)
        for (i in o.fills.indices) { fill.color = o.fillColors[i]; cv.drawPath(o.fills[i], fill) }
        if (o.lines.isNotEmpty()) {
            stroke.color = o.lineColor; stroke.strokeWidth = o.lineWidth
            // Lava cracks pulse slowly (alpha 75-100%, 1.5 s)
            if (o.p.look == PlanetLook.LAVA) stroke.alpha = (255 * (0.875f + 0.125f * sin(time * 6.2832 / 1.5).toFloat())).toInt()
            for (l in o.lines) cv.drawPath(l, stroke)
            stroke.alpha = 255
        }
        val lava = o.p.look == PlanetLook.LAVA
        // 35% ink shadow; 20% on lava, whose dark crust would otherwise vanish into space
        fill.color = c.ink; fill.alpha = if (lava) 51 else 89
        cv.drawPath(o.shadow, fill)
        fill.alpha = 255
        cv.restore()
        if (lava) {
            // Hot rim just inside the outline, so the dark world reads against navy (bible v1.4)
            stroke.color = c.lava[2]; stroke.alpha = 140; stroke.strokeWidth = maxOf(2f, 0.05f * r)
            cv.drawCircle(x, y, r - 0.5f * outline, stroke)
            stroke.alpha = 255
        }
        stroke.color = c.ink; stroke.strokeWidth = outline
        cv.drawCircle(x, y, r, stroke)
        if (giant) ringHalf(cv, o, back = false)
    }

    /** The giant's ring: the far (upper) half under the disc, the near (lower) half over it. */
    private fun ringHalf(cv: Canvas, o: One, back: Boolean) {
        val r = o.p.radius.toFloat()
        cv.save()
        cv.rotate(-15f, o.p.x.toFloat(), o.p.y.toFloat())
        val start = if (back) 180f else 0f
        // Butt caps: round caps left ink seams across the band where the halves meet
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = c.ink; stroke.strokeWidth = 0.14f * r + 3f
        cv.drawArc(o.ring, start, 180f, false, stroke)
        stroke.color = c.giant[3]; stroke.strokeWidth = 0.14f * r
        // The front half's slate runs 2 degrees past each tip to cover the back half's ink ends
        if (back) cv.drawArc(o.ring, start, 180f, false, stroke) else cv.drawArc(o.ring, -2f, 184f, false, stroke)
        stroke.strokeCap = Paint.Cap.ROUND
        cv.restore()
    }
}
