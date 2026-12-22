package com.lillywhite.gravityrun.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.lillywhite.gravityrun.R
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Ship
import com.lillywhite.gravityrun.core.Side
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a [Match] in the art bible's look (art/ART_BIBLE.md): navy space, starfield, the star, ships,
 * shots, HUD, touch buttons and the result overlay. All paints and paths are made once; nothing
 * is allocated per frame.
 */
class Renderer(private val context: Context) {
    private fun col(id: Int) = context.getColor(id)

    private val ink = col(R.color.ink)
    private val spaceBg = col(R.color.space_bg)
    private val shipHuman: Drawable = context.getDrawable(R.drawable.ship_human)!!.mutate()
    private val shipAlien: Drawable = context.getDrawable(R.drawable.ship_alien)!!.mutate()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val starPaint = Paint().apply { strokeCap = Paint.Cap.ROUND }
    private val condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = condensed; letterSpacing = 0.08f }

    private val hudHuman = context.getString(R.string.hud_human)
    private val hudAlien = context.getString(R.string.hud_alien)
    private val resultWin = context.getString(R.string.result_win)
    private val resultLose = context.getString(R.string.result_lose)
    private val resultDraw = context.getString(R.string.result_draw)
    private val resultRestart = context.getString(R.string.result_restart)

    private val flame = Path()
    private val burst = Path()
    private val arrowHead = Path()
    private val arc = RectF()

    // Starfield in world units, seeded so every frame (and every screenshot) is the same
    private val starsDim: FloatArray
    private val starsBright: FloatArray

    private var scale = 1f
    private var ox = 0f
    private var oy = 0f

    init {
        // Unit comic starburst (radius 1): 10 points alternating long/short
        for (i in 0 until 20) {
            val a = Math.PI * i / 10
            val r = if (i % 2 == 0) 1.0 else 0.5
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) burst.moveTo(x, y) else burst.lineTo(x, y)
        }
        burst.close()
        // Flame behind a ship (nose +x), in ship units where the ship radius is 1
        flame.moveTo(-0.55f, -0.35f); flame.lineTo(-1.5f, 0f); flame.lineTo(-0.55f, 0.35f); flame.close()
        arrowHead.moveTo(0f, -1f); arrowHead.lineTo(1.2f, 0f); arrowHead.lineTo(0f, 1f); arrowHead.close()

        val rng = java.util.Random(1930)
        val cfg = com.lillywhite.gravityrun.core.Config()
        fun stars(n: Int): FloatArray {
            val out = FloatArray(n * 2)
            var i = 0
            while (i < n) {
                val x = rng.nextFloat() * cfg.width.toFloat()
                val y = rng.nextFloat() * cfg.height.toFloat()
                val dx = x - cfg.cx; val dy = y - cfg.cy
                if (sqrt(dx * dx + dy * dy) < 120) continue // none over the star's glow
                out[i * 2] = x; out[i * 2 + 1] = y; i++
            }
            return out
        }
        starsDim = stars(200)
        starsBright = stars(18)
    }

    fun render(canvas: Canvas, m: Match, width: Int, height: Int, controls: TouchControls?) {
        val cfg = m.cfg
        scale = minOf(width / cfg.width.toFloat(), height / cfg.height.toFloat())
        ox = (width - cfg.width.toFloat() * scale) / 2
        oy = (height - cfg.height.toFloat() * scale) / 2
        canvas.drawColor(spaceBg)

        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(scale, scale)
        drawStarfield(canvas)
        drawStar(canvas, m)
        drawShots(canvas, m)
        drawShip(canvas, m, m.human, shipHuman)
        drawShip(canvas, m, m.alien, shipAlien)
        canvas.restore()

        drawHud(canvas, m, width)
        if (controls != null) drawButtons(canvas, controls)
        if (m.outcome != Outcome.PLAYING && m.overTime > OVERLAY_DELAY) drawResult(canvas, m, width, height)
    }

    private fun drawStarfield(c: Canvas) {
        starPaint.color = colStarfield
        starPaint.strokeWidth = 1.6f
        c.drawPoints(starsDim, starPaint)
        starPaint.color = colStarfieldBright
        starPaint.strokeWidth = 3.2f
        c.drawPoints(starsBright, starPaint)
    }

    private val colStarfield = col(R.color.starfield)
    private val colStarfieldBright = col(R.color.starfield_bright)
    private val colStarCore = col(R.color.star_core)
    private val colStarMid = col(R.color.star_mid)
    private val colStarGlow = col(R.color.star_glow)
    private val colStarGlowOuter = col(R.color.star_glow_outer)
    private val colKillRing = col(R.color.star_kill_ring)
    private val colHumanShot = col(R.color.human_shot)
    private val colAlienShot = col(R.color.alien_shot)
    private val colAlienShotCore = col(R.color.alien_shot_core)
    private val colHudText = col(R.color.hud_text)
    private val colHudHuman = col(R.color.hud_human)
    private val colHudAlien = col(R.color.hud_alien)
    private val colHullEmpty = col(R.color.hud_hull_empty)
    private val colButton = col(R.color.button_fill)
    private val colButtonPressed = col(R.color.button_fill_pressed)
    private val colButtonInk = col(R.color.button_ink)
    private val colScrim = col(R.color.overlay_scrim)
    private val colWin = col(R.color.win_text)
    private val colLose = col(R.color.lose_text)
    private val colFlame = intArrayOf(col(R.color.human_flame), col(R.color.alien_flame))
    private val colFlameCore = intArrayOf(col(R.color.human_flame_core), col(R.color.alien_flame_core))

    private fun drawStar(c: Canvas, m: Match) {
        val x = m.cfg.cx.toFloat()
        val y = m.cfg.cy.toFloat()
        val k = m.cfg.starKillRadius.toFloat()
        // Slow comic "pulse" on the outer glow
        val pulse = 1f + 0.04f * sin(m.time * 2.0).toFloat()
        fill.color = colStarGlowOuter; c.drawCircle(x, y, k * 2.4f * pulse, fill)
        fill.color = colStarGlow; c.drawCircle(x, y, k * 1.7f, fill)
        fill.color = colStarMid; c.drawCircle(x, y, k * 1.3f, fill)
        fill.color = colStarCore; c.drawCircle(x, y, k, fill)
        stroke.color = colKillRing; stroke.strokeWidth = 2.5f
        c.drawCircle(x, y, k, stroke)
    }

    private fun drawShots(c: Canvas, m: Match) {
        val r = m.cfg.shotRadius.toFloat()
        for (s in m.shots) {
            if (!s.active) continue
            val x = s.x.toFloat()
            val y = s.y.toFloat()
            if (s.owner == Side.HUMAN) {
                // Cyan capsule along the velocity
                val v = sqrt(s.vx * s.vx + s.vy * s.vy).coerceAtLeast(1e-6)
                val dx = (s.vx / v).toFloat() * r * 1.6f
                val dy = (s.vy / v).toFloat() * r * 1.6f
                stroke.color = ink; stroke.strokeWidth = r * 2.4f
                c.drawLine(x - dx, y - dy, x + dx, y + dy, stroke)
                stroke.color = colHumanShot; stroke.strokeWidth = r * 1.4f
                c.drawLine(x - dx, y - dy, x + dx, y + dy, stroke)
            } else {
                fill.color = ink; c.drawCircle(x, y, r * 1.5f, fill)
                fill.color = colAlienShot; c.drawCircle(x, y, r * 1.1f, fill)
                fill.color = colAlienShotCore; c.drawCircle(x, y, r * 0.45f, fill)
            }
        }
    }

    private fun drawShip(c: Canvas, m: Match, s: Ship, art: Drawable) {
        val x = s.x.toFloat()
        val y = s.y.toFloat()
        val rad = m.cfg.shipRadius.toFloat()
        if (!s.alive) {
            // Comic starburst where it went down, growing then fading over a second
            val t = m.overTime.toFloat()
            if (t < 1.2f) {
                c.save()
                c.translate(x, y)
                c.rotate(t * 40f)
                val size = rad * (1.2f + t * 2.5f)
                c.scale(size, size)
                fill.color = colFlame[s.side.ordinal]; fill.alpha = ((1.2f - t) / 1.2f * 255).toInt()
                c.drawPath(burst, fill)
                c.scale(0.55f, 0.55f)
                fill.color = colFlameCore[s.side.ordinal]; fill.alpha = ((1.2f - t) / 1.2f * 255).toInt()
                c.drawPath(burst, fill)
                fill.alpha = 255
                c.restore()
            }
            return
        }
        // Blink for a moment after a hit
        if (s.sinceHit < 0.4 && ((s.sinceHit * 16).toInt() % 2 == 1)) return
        c.save()
        c.translate(x, y)
        c.rotate(Math.toDegrees(s.heading).toFloat())
        if (s.thrusting) {
            val flicker = 1f + 0.15f * sin(m.time * 60.0).toFloat()
            c.save()
            c.scale(rad * flicker, rad)
            fill.color = colFlame[s.side.ordinal]; c.drawPath(flame, fill)
            c.scale(0.7f, 0.55f)
            c.translate(-0.25f, 0f)
            fill.color = colFlameCore[s.side.ordinal]; c.drawPath(flame, fill)
            c.restore()
        }
        // The vector art fills a 64-unit box whose r=28 circle is the ship; scale that to the hit radius
        val half = (32f / 28f * rad * SPRITE_SCALE).toInt()
        art.setBounds(-half, -half, half, half)
        art.draw(c)
        c.restore()
    }

    private fun drawHud(c: Canvas, m: Match, width: Int) {
        val h = 0.045f * c.height
        val pad = h * 0.8f
        text.textSize = h
        text.textAlign = Paint.Align.LEFT
        text.color = colHudHuman
        c.drawText(hudHuman, pad, pad + h, text)
        pips(c, m.human.hull, m.cfg.hull, pad, pad + h * 1.5f, h, colHudHuman, rightToLeft = false)
        text.textAlign = Paint.Align.RIGHT
        text.color = colHudAlien
        c.drawText(hudAlien, width - pad, pad + h, text)
        pips(c, m.alien.hull, m.cfg.hull, width - pad, pad + h * 1.5f, h, colHudAlien, rightToLeft = true)
    }

    private fun pips(c: Canvas, hull: Int, max: Int, x0: Float, y: Float, h: Float, color: Int, rightToLeft: Boolean) {
        val w = h * 0.9f
        val gap = h * 0.3f
        stroke.color = ink; stroke.strokeWidth = h * 0.12f
        for (i in 0 until max) {
            val left = if (rightToLeft) x0 - (i + 1) * w - i * gap else x0 + i * (w + gap)
            fill.color = if (i < hull) color else colHullEmpty
            c.drawRect(left, y, left + w, y + h * 0.6f, fill)
            c.drawRect(left, y, left + w, y + h * 0.6f, stroke)
        }
    }

    private fun drawButtons(c: Canvas, t: TouchControls) {
        val r = t.radius
        for (b in TouchControls.Button.values()) {
            val x = t.cx[b.ordinal]
            val y = t.cy[b.ordinal]
            fill.color = if (t.pressed(b)) colButtonPressed else colButton
            c.drawCircle(x, y, r, fill)
            stroke.color = colButtonInk; stroke.strokeWidth = r * 0.07f
            c.drawCircle(x, y, r, stroke)
            fill.color = colButtonInk
            when (b) {
                TouchControls.Button.LEFT, TouchControls.Button.RIGHT -> {
                    // A curved arrow: a 200-degree arc with a head at its end
                    val dir = if (b == TouchControls.Button.RIGHT) 1f else -1f
                    val a = r * 0.45f
                    arc.set(x - a, y - a, x + a, y + a)
                    stroke.strokeWidth = r * 0.12f
                    c.drawArc(arc, if (dir > 0) 160f else 20f, 200f * dir, false, stroke)
                    c.save()
                    // Head at the arc's end (angle 0 deg for clockwise, 180 for anticlockwise), pointing down/up
                    c.translate(x + a * dir, y)
                    c.rotate(90f)
                    c.scale(r * 0.16f, r * 0.16f)
                    c.drawPath(arrowHead, fill)
                    c.restore()
                }
                TouchControls.Button.THRUST -> {
                    // A bold "forward" arrow (thrust pushes along the nose)
                    c.save()
                    c.translate(x, y + r * 0.2f)
                    c.rotate(-90f)
                    c.scale(r * 0.42f, r * 0.5f)
                    c.drawPath(arrowHead, fill)
                    c.restore()
                    stroke.strokeWidth = r * 0.16f
                    c.drawLine(x, y + r * 0.2f, x, y + r * 0.55f, stroke)
                }
                TouchControls.Button.FIRE -> {
                    c.save()
                    c.translate(x, y)
                    c.scale(r * 0.5f, r * 0.5f)
                    c.drawPath(burst, fill)
                    c.restore()
                }
            }
        }
    }

    private fun drawResult(c: Canvas, m: Match, width: Int, height: Int) {
        fill.color = colScrim
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val (headline, color) = when (m.outcome) {
            Outcome.HUMAN_WINS -> resultWin to colWin
            Outcome.ALIEN_WINS -> resultLose to colLose
            else -> resultDraw to colHudText
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.16f
        // Ink offset shadow, comic style
        text.color = ink
        c.drawText(headline, width / 2f + height * 0.008f, height * 0.48f + height * 0.008f, text)
        text.color = color
        c.drawText(headline, width / 2f, height * 0.48f, text)
        text.textSize = height * 0.055f
        text.color = colHudText
        c.drawText(resultRestart, width / 2f, height * 0.62f, text)
    }

    companion object {
        /** Seconds after the round ends before the result screen (and tap-to-restart) appear. */
        const val OVERLAY_DELAY = 0.9

        /** Ships are drawn this much larger than their hit circle (a forgiving hitbox, and readable on a phone). */
        const val SPRITE_SCALE = 1.35f
    }
}
