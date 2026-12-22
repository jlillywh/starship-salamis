package com.lillywhite.gravityrun.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.lillywhite.gravityrun.R
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Config
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.ParticleKind
import com.lillywhite.gravityrun.core.Particles
import com.lillywhite.gravityrun.core.Ship
import com.lillywhite.gravityrun.core.shotAlpha
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.wrapGhosts
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a [GameSession] in the art bible's look (art/ART_BIBLE.md): navy space, starfield, the star,
 * ships (twice when crossing an edge), shots, effects, HUD, touch buttons, the result overlay, the title
 * screen and the pause panel. All paints and paths are made once; nothing is allocated per frame.
 */
class Renderer(private val context: Context) {
    private fun col(id: Int) = context.getColor(id)
    private fun str(id: Int) = context.getString(id)
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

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
    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = condensed; letterSpacing = 0.05f }

    private val hudHuman = str(R.string.hud_human)
    private val hudAlien = str(R.string.hud_alien)
    private val resultWin = str(R.string.result_win)
    private val resultLose = str(R.string.result_lose)
    private val resultDraw = str(R.string.result_draw)
    private val resultRestart = str(R.string.result_restart)
    private val titleGame = str(R.string.title_game)
    private val titleTagline = str(R.string.title_tagline)
    private val titleSkill = str(R.string.title_cpu_skill)
    private val levelNames = arrayOf(str(R.string.level_cadet), str(R.string.level_pilot), str(R.string.level_ace))
    private val buttonFly = str(R.string.button_fly)
    private val pauseHeader = str(R.string.pause_header)
    private val pauseResume = str(R.string.pause_resume)
    private val pauseQuit = str(R.string.pause_quit)

    private val colStarfield = col(R.color.starfield)
    private val colStarfieldBright = col(R.color.starfield_bright)
    private val planetColors = PlanetColors(
        ink = col(R.color.ink),
        sun = intArrayOf(col(R.color.star_core), col(R.color.star_mid), col(R.color.star_glow), col(R.color.star_glow_outer), col(R.color.star_kill_ring)),
        giant = intArrayOf(col(R.color.planet_giant_1), col(R.color.planet_giant_2), col(R.color.planet_giant_3), col(R.color.planet_giant_ring)),
        rock = intArrayOf(col(R.color.planet_rock_1), col(R.color.planet_rock_2), col(R.color.planet_rock_3)),
        ice = intArrayOf(col(R.color.planet_ice_1), col(R.color.planet_ice_2), col(R.color.planet_ice_3)),
        lava = intArrayOf(col(R.color.planet_lava_1), col(R.color.planet_lava_2), col(R.color.planet_lava_3)),
        gravityRing = col(R.color.gravity_ring),
    )
    /** Planet drawing for the current arena, rebuilt only when the arena changes. */
    private var planetArt: PlanetArt? = null
    private var arenaLabel = ""
    private var arenaLabelFor: Any? = null
    private val colHumanShot = col(R.color.human_shot)
    private val colAlienShot = col(R.color.alien_shot)
    private val colAlienShotCore = col(R.color.alien_shot_core)
    private val colHumanHull = col(R.color.human_hull)
    private val colHumanAccent = col(R.color.human_accent)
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
    private val colBoomH = intArrayOf(col(R.color.explosion_human_1), col(R.color.explosion_human_2), col(R.color.explosion_human_3))
    private val colBoomA = intArrayOf(col(R.color.explosion_alien_1), col(R.color.explosion_alien_2), col(R.color.explosion_alien_3))
    private val colSpark = col(R.color.spark)
    private val colFizz = col(R.color.star_fizz)
    private val colTitle = col(R.color.title_text)
    private val colTitleShadow = col(R.color.title_shadow)
    private val colTagline = col(R.color.tagline_text)
    private val colPanel = col(R.color.menu_panel)
    private val colMenuButton = col(R.color.menu_button)
    private val colMenuSelected = col(R.color.menu_button_selected)
    private val colMenuText = col(R.color.menu_button_text)
    private val colMenuTextSelected = col(R.color.menu_button_text_selected)
    private val colPauseIcon = col(R.color.pause_icon)

    private val flame = Path()
    private val burst = Path()
    private val popHuman = Path()
    private val popAlien = Path()
    private val arrowHead = Path()
    private val arc = RectF()
    private val rect = RectF()
    private val ghost = DoubleArray(6)

    // Starfield in world units, seeded so every frame (and every screenshot) is the same
    private val starsDim: FloatArray
    private val starsBright: FloatArray

    private var scale = 1f
    private var ox = 0f
    private var oy = 0f

    init {
        star(burst, 10, 1f, 0.5f)
        star(popHuman, 11, 1f, 38f / 70f)
        // Lumpy, lopsided alien blob (radius about 1)
        for (i in 0..72) {
            val a = Math.PI * 2 * i / 72
            val r = 0.82 + 0.12 * cos(5 * a) + 0.06 * cos(3 * a + 1.1)
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) popAlien.moveTo(x, y) else popAlien.lineTo(x, y)
        }
        popAlien.close()
        // Flame behind a ship (nose +x), in ship units where the ship radius is 1
        flame.moveTo(-0.55f, -0.35f); flame.lineTo(-1.5f, 0f); flame.lineTo(-0.55f, 0.35f); flame.close()
        arrowHead.moveTo(0f, -1f); arrowHead.lineTo(1.2f, 0f); arrowHead.lineTo(0f, 1f); arrowHead.close()

        val rng = java.util.Random(1930)
        val cfg = Config()
        fun stars(n: Int): FloatArray {
            val out = FloatArray(n * 2)
            var i = 0
            while (i < n) {
                val x = rng.nextFloat() * cfg.width.toFloat()
                val y = rng.nextFloat() * cfg.height.toFloat()
                out[i * 2] = x; out[i * 2 + 1] = y; i++
            }
            return out
        }
        starsDim = stars(200)
        starsBright = stars(18)
    }

    private fun star(p: Path, points: Int, outer: Float, inner: Float) {
        for (i in 0 until points * 2) {
            val a = Math.PI * i / points
            val r = if (i % 2 == 0) outer else inner
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    fun render(canvas: Canvas, s: GameSession, width: Int, height: Int, controls: TouchControls?) {
        val m = s.match
        val cfg = m.cfg
        scale = minOf(width / cfg.width.toFloat(), height / cfg.height.toFloat())
        ox = (width - cfg.width.toFloat() * scale) / 2
        oy = (height - cfg.height.toFloat() * scale) / 2
        // Letterbox bars in ink, the arena in deep space with a thin rim, so its edges (where ships wrap)
        // are visible on screens wider than 16:9
        canvas.drawColor(ink)
        val aw = cfg.width.toFloat() * scale
        val ah = cfg.height.toFloat() * scale
        fill.color = spaceBg
        canvas.drawRect(ox, oy, ox + aw, oy + ah, fill)

        // World layer (the only layer that shakes), clipped to the arena
        canvas.save()
        canvas.clipRect(ox, oy, ox + aw, oy + ah)
        canvas.translate(ox + (s.shakeX * scale).toFloat(), oy + (s.shakeY * scale).toFloat())
        canvas.scale(scale, scale)
        drawStarfield(canvas)
        val art = planetArt.let { if (it != null && it.arena === m.arena) it else PlanetArt(m.arena, m.physics, cfg.thrust, planetColors).also { a -> planetArt = a } }
        art.drawRings(canvas)
        art.draw(canvas, m.time)
        drawShots(canvas, m)
        drawShip(canvas, m, m.human, shipHuman)
        drawShip(canvas, m, m.alien, shipAlien)
        drawParticles(canvas, s.particles)
        canvas.restore()
        stroke.color = colHullEmpty; stroke.strokeWidth = dp(2f)
        canvas.drawRect(ox, oy, ox + aw, oy + ah, stroke)

        val lay = s.layout
        when (s.screen) {
            Screen.TITLE -> {
                fill.color = colScrim
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                if (lay != null) drawTitle(canvas, s, lay)
            }
            Screen.PLAYING -> {
                drawHud(canvas, m, width)
                if (controls != null) drawButtons(canvas, controls)
                if (s.resultShowing()) drawResult(canvas, m, width, height)
                else if (lay != null) drawPauseButton(canvas, lay)
            }
            Screen.PAUSED -> {
                drawHud(canvas, m, width)
                fill.color = colScrim
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                if (lay != null) drawPausePanel(canvas, s, lay)
            }
        }
    }

    private fun drawStarfield(c: Canvas) {
        starPaint.color = colStarfield
        starPaint.strokeWidth = 1.6f
        c.drawPoints(starsDim, starPaint)
        starPaint.color = colStarfieldBright
        starPaint.strokeWidth = 3.2f
        c.drawPoints(starsBright, starPaint)
    }

    private fun drawShots(c: Canvas, m: Match) {
        val r = m.cfg.shotRadius
        for (s in m.shots) {
            if (!s.active) continue
            val a = (shotAlpha(s.life, m.cfg) * 255).toInt()
            if (a <= 0) continue
            shotAlphaByte = a
            drawShot(c, s.x.toFloat(), s.y.toFloat(), s.vx, s.vy, s.owner, r.toFloat())
            val n = wrapGhosts(s.x, s.y, r * 3, m.cfg.width, m.cfg.height, ghost)
            for (g in 0 until n) {
                drawShot(c, (s.x + ghost[g * 2]).toFloat(), (s.y + ghost[g * 2 + 1]).toFloat(), s.vx, s.vy, s.owner, r.toFloat())
            }
        }
        shotAlphaByte = 255
    }

    /** Opacity applied to every paint in [drawShot] (fade-out at the end of a shot's life). */
    private var shotAlphaByte = 255

    private fun drawShot(c: Canvas, x: Float, y: Float, svx: Double, svy: Double, owner: Side, r: Float) {
        if (owner == Side.HUMAN) {
            // Cyan capsule along the velocity
            val v = sqrt(svx * svx + svy * svy).coerceAtLeast(1e-6)
            val dx = (svx / v).toFloat() * r * 1.6f
            val dy = (svy / v).toFloat() * r * 1.6f
            stroke.color = ink; stroke.alpha = shotAlphaByte; stroke.strokeWidth = r * 2.4f
            c.drawLine(x - dx, y - dy, x + dx, y + dy, stroke)
            stroke.color = colHumanShot; stroke.alpha = shotAlphaByte; stroke.strokeWidth = r * 1.4f
            c.drawLine(x - dx, y - dy, x + dx, y + dy, stroke)
            stroke.alpha = 255
        } else {
            fill.color = ink; fill.alpha = shotAlphaByte; c.drawCircle(x, y, r * 1.5f, fill)
            fill.color = colAlienShot; fill.alpha = shotAlphaByte; c.drawCircle(x, y, r * 1.1f, fill)
            fill.color = colAlienShotCore; fill.alpha = shotAlphaByte; c.drawCircle(x, y, r * 0.45f, fill)
            fill.alpha = 255
        }
    }

    private fun drawShip(c: Canvas, m: Match, s: Ship, art: Drawable) {
        if (!s.alive) return // its explosion is in the particles
        val rad = m.cfg.shipRadius
        // Bible: the hit ship blinks to 40% alpha twice in 0.2 s
        val blink = s.sinceHit < 0.2 && (s.sinceHit * 20).toInt() % 2 == 0
        art.alpha = if (blink) 102 else 255
        shipAt(c, m, s, art, s.x.toFloat(), s.y.toFloat())
        // Drawn again at the opposite edge while crossing it (same sprite, full opacity)
        val n = wrapGhosts(s.x, s.y, rad * SPRITE_SCALE * 1.5, m.cfg.width, m.cfg.height, ghost)
        for (g in 0 until n) shipAt(c, m, s, art, (s.x + ghost[g * 2]).toFloat(), (s.y + ghost[g * 2 + 1]).toFloat())
    }

    private fun shipAt(c: Canvas, m: Match, s: Ship, art: Drawable, x: Float, y: Float) {
        val rad = m.cfg.shipRadius.toFloat()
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

    private fun drawParticles(c: Canvas, p: Particles) {
        for (i in 0 until p.capacity) {
            if (!p.alive(i)) continue
            val k = p.kind[i] ?: continue
            val x = p.x[i]
            val y = p.y[i]
            val f = (p.life[i] / p.maxLife[i]).coerceIn(0f, 1f) // 1 = new, 0 = gone
            val alpha = (f * 255).toInt()
            val sz = p.size[i]
            when (k) {
                ParticleKind.POP_HUMAN, ParticleKind.POP_ALIEN -> {
                    c.save()
                    c.translate(x, y)
                    c.scale(sz, sz)
                    val path = if (k == ParticleKind.POP_HUMAN) popHuman else popAlien
                    fill.color = if (k == ParticleKind.POP_HUMAN) colBoomH[0] else colBoomA[1]
                    c.drawPath(path, fill)
                    stroke.color = ink; stroke.strokeWidth = 4f / sz
                    c.drawPath(path, stroke)
                    c.restore()
                }
                ParticleKind.SHARD, ParticleKind.SPARK, ParticleKind.BIT_HUMAN -> {
                    val v = sqrt(p.vx[i] * p.vx[i] + p.vy[i] * p.vy[i]).coerceAtLeast(1e-3f)
                    val hx = p.vx[i] / v * sz / 2
                    val hy = p.vy[i] / v * sz / 2
                    stroke.color = when (k) {
                        ParticleKind.SHARD -> if (f > 0.66f) colBoomH[0] else if (f > 0.33f) colBoomH[1] else colBoomH[2]
                        ParticleKind.SPARK -> colSpark
                        else -> colHumanShot
                    }
                    stroke.alpha = alpha
                    stroke.strokeWidth = if (k == ParticleKind.SHARD) 3f else 2f
                    c.drawLine(x - hx, y - hy, x + hx, y + hy, stroke)
                    stroke.alpha = 255
                }
                ParticleKind.CHUNK -> {
                    c.save()
                    c.translate(x, y)
                    c.rotate((1f - f) * 720f * (if (p.variant[i] == 0) 1f else -1f))
                    fill.color = if (p.variant[i] == 0) colHumanHull else colHumanAccent
                    fill.alpha = alpha
                    c.drawRect(-sz / 2, -sz / 3, sz / 2, sz / 3, fill)
                    fill.alpha = 255
                    c.restore()
                }
                ParticleKind.DROP, ParticleKind.BIT_ALIEN -> {
                    fill.color = if (k == ParticleKind.BIT_ALIEN || p.variant[i] == 0) colBoomA[0] else colBoomA[1]
                    fill.alpha = alpha
                    c.drawCircle(x, y, sz, fill)
                    fill.alpha = 255
                }
                ParticleKind.RING -> {
                    stroke.color = colBoomA[2]; stroke.alpha = alpha; stroke.strokeWidth = 4f
                    c.drawCircle(x, y, sz * (1f - f) + 6f, stroke)
                    stroke.alpha = 255
                }
                ParticleKind.FIZZ_RING -> {
                    stroke.color = colFizz; stroke.strokeWidth = 2f
                    stroke.alpha = (alpha * 0.8f).toInt()
                    c.drawCircle(x, y, 4f + (sz - 4f) * (1f - f), stroke)
                    stroke.alpha = 255
                }
                ParticleKind.FIZZ_DOT -> {
                    fill.color = colFizz; fill.alpha = (alpha * 0.8f).toInt()
                    c.drawCircle(x, y, sz, fill)
                    fill.alpha = 255
                }
            }
        }
    }

    private fun drawHud(c: Canvas, m: Match, width: Int) {
        val h = 0.045f * c.height
        val pad = h * 0.8f
        text.typeface = condensed; text.textSkewX = 0f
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
        // Narrow enough to stay inside a 20:9 letterbox bar. Human pips are squares, alien pips round dots:
        // a shape cue that doesn't depend on colour (bible)
        val w = h * 0.6f
        val gap = h * 0.2f
        stroke.color = ink; stroke.strokeWidth = h * 0.12f
        for (i in 0 until max) {
            val left = if (rightToLeft) x0 - (i + 1) * w - i * gap else x0 + i * (w + gap)
            fill.color = if (i < hull) color else colHullEmpty
            if (rightToLeft) {
                val cx = left + w / 2
                val cy = y + h * 0.3f
                c.drawCircle(cx, cy, h * 0.3f, fill)
                c.drawCircle(cx, cy, h * 0.3f, stroke)
            } else {
                c.drawRect(left, y, left + w, y + h * 0.6f, fill)
                c.drawRect(left, y, left + w, y + h * 0.6f, stroke)
            }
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
        val headline: String
        val color: Int
        when (m.outcome) {
            Outcome.HUMAN_WINS -> { headline = resultWin; color = colWin }
            Outcome.ALIEN_WINS -> { headline = resultLose; color = colLose }
            else -> { headline = resultDraw; color = colHudText }
        }
        titleText(c, headline, width / 2f, height * 0.48f, height * 0.16f, color)
        text.typeface = condensed; text.textSkewX = 0f
        text.textSize = height * 0.055f
        text.color = colHudText
        c.drawText(resultRestart, width / 2f, height * 0.62f, text)
    }

    /** Pulp title lettering: ink offset shadow, ink outline, then the fill (bible "Screens"). */
    private fun titleText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        text.typeface = black
        text.textSkewX = -0.2f
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        text.color = colTitleShadow
        c.drawText(s, x + dp(6f), y + dp(6f), text)
        text.style = Paint.Style.STROKE
        text.strokeJoin = Paint.Join.ROUND
        text.strokeWidth = dp(6f)
        c.drawText(s, x, y, text)
        text.style = Paint.Style.FILL
        text.color = color
        c.drawText(s, x, y, text)
        text.textSkewX = 0f
        text.typeface = condensed
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        text.typeface = condensed; text.textSkewX = 0f
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        text.color = color
        c.drawText(s, x, y, text)
    }

    /** A pill button; selected = yellow fill, ink outline and offset shadow (reads without colour). */
    private fun pill(c: Canvas, r: FloatArray, s: String, selected: Boolean, big: Boolean, pressed: Boolean = false) {
        if (pressed) {
            // Pressed "into the page": no shadow, shifted by the shadow offset
            val off = dp(4f)
            c.save(); c.translate(off, off)
            pill(c, r, s, selected, big, pressed = false, shadow = false)
            c.restore()
            return
        }
        pill(c, r, s, selected, big, pressed = false, shadow = selected)
    }

    private fun pill(c: Canvas, r: FloatArray, s: String, selected: Boolean, big: Boolean, pressed: Boolean, shadow: Boolean) {
        val radius = (r[3] - r[1]) / 2
        if (shadow && !pressed) {
            val off = dp(if (big) 6f else 4f)
            rect.set(r[0] + off, r[1] + off, r[2] + off, r[3] + off)
            fill.color = ink
            c.drawRoundRect(rect, radius, radius, fill)
        }
        rect.set(r[0], r[1], r[2], r[3])
        fill.color = if (selected) colMenuSelected else colMenuButton
        c.drawRoundRect(rect, radius, radius, fill)
        stroke.color = if (selected) ink else colTagline
        stroke.strokeWidth = dp(if (big) 5f else if (selected) 4f else 3f)
        c.drawRoundRect(rect, radius, radius, stroke)
        val h = r[3] - r[1]
        val cx = (r[0] + r[2]) / 2
        if (big) {
            text.typeface = black; text.textSkewX = -0.2f
            text.textAlign = Paint.Align.CENTER
            text.textSize = h * 0.55f
            text.color = ink
            c.drawText(s, cx, r[1] + h * 0.7f, text)
            text.textSkewX = 0f; text.typeface = condensed
        } else {
            label(c, s, cx, r[1] + h * 0.66f, h * 0.45f, if (selected) colMenuTextSelected else colMenuText)
        }
    }

    private fun soundToggle(c: Canvas, x: Float, y: Float, r: Float, on: Boolean) {
        fill.color = colButton
        c.drawCircle(x, y, r, fill)
        stroke.color = colButtonInk; stroke.strokeWidth = dp(3f)
        c.drawCircle(x, y, r, stroke)
        // Speaker: a small square and a triangle
        val u = r * 0.18f
        fill.color = colButtonInk
        c.drawRect(x - u * 3f, y - u, x - u * 1.8f, y + u, fill)
        c.save()
        c.translate(x - u * 0.4f, y)
        c.scale(-u * 1.6f, u * 2.2f)
        c.drawPath(arrowHead, fill)
        c.restore()
        stroke.strokeWidth = dp(2.5f)
        if (on) {
            arc.set(x - u * 0.6f, y - u * 1.8f, x + u * 1.4f, y + u * 1.8f)
            c.drawArc(arc, -50f, 100f, false, stroke)
            arc.set(x - u * 0.6f, y - u * 3f, x + u * 3f, y + u * 3f)
            c.drawArc(arc, -50f, 100f, false, stroke)
        } else {
            stroke.strokeWidth = dp(4f)
            c.drawLine(x - u * 3.2f, y + u * 3.2f, x + u * 3.2f, y - u * 3.2f, stroke)
        }
    }

    private fun drawTitle(c: Canvas, s: GameSession, lay: MenuLayout) {
        val h = lay.height.toFloat()
        val w = lay.width.toFloat()
        titleText(c, titleGame, w / 2, lay.titleY, h * 0.11f, colTitle)
        label(c, titleTagline, w / 2, lay.taglineY, h * 0.04f, colTagline)
        label(c, titleSkill, w / 2, lay.skillLabelY, h * 0.04f, colTagline)
        for (i in 0 until 3) pill(c, lay.levels[i], levelNames[i], s.settings.level == AiLevel.values()[i], big = false)
        // Formatted only when the arena changes (no per-frame string building)
        if (arenaLabelFor !== s.match.arena) { arenaLabel = s.match.arena.name; arenaLabelFor = s.match.arena }
        pill(c, lay.arena, arenaLabel, selected = false, big = false)
        // Outward arrows at both ends: it's a "cycle through" control, not a fourth skill option
        fill.color = colTagline
        val ay = (lay.arena[1] + lay.arena[3]) / 2
        for (dir in intArrayOf(-1, 1)) {
            c.save()
            c.translate(if (dir < 0) lay.arena[0] + dp(28f) else lay.arena[2] - dp(28f), ay)
            c.scale(dir * dp(14f) / 1.2f, dp(14f) / 2f)
            c.translate(-0.6f, 0f)
            c.drawPath(arrowHead, fill)
            c.restore()
        }
        pill(c, lay.fly, buttonFly, selected = true, big = true, pressed = s.flyPress > 0)
        soundToggle(c, lay.titleSoundX, lay.titleSoundY, lay.soundR, s.settings.sound)
    }

    private fun drawPauseButton(c: Canvas, lay: MenuLayout) {
        fill.color = colButton
        c.drawCircle(lay.pauseX, lay.pauseY, lay.pauseR, fill)
        stroke.color = colPauseIcon; stroke.strokeWidth = dp(2f)
        c.drawCircle(lay.pauseX, lay.pauseY, lay.pauseR, stroke)
        fill.color = colPauseIcon
        val bw = dp(6f); val bh = dp(18f); val gap = dp(6f)
        c.drawRect(lay.pauseX - gap / 2 - bw, lay.pauseY - bh / 2, lay.pauseX - gap / 2, lay.pauseY + bh / 2, fill)
        c.drawRect(lay.pauseX + gap / 2, lay.pauseY - bh / 2, lay.pauseX + gap / 2 + bw, lay.pauseY + bh / 2, fill)
    }

    private fun drawPausePanel(c: Canvas, s: GameSession, lay: MenuLayout) {
        val p = lay.panel
        val corner = dp(16f)
        rect.set(p[0], p[1], p[2], p[3])
        fill.color = colPanel
        c.drawRoundRect(rect, corner, corner, fill)
        // Double comic border: ink outside, cream inside
        stroke.color = ink; stroke.strokeWidth = dp(4f)
        c.drawRoundRect(rect, corner, corner, stroke)
        rect.inset(dp(4f), dp(4f))
        stroke.color = colTagline
        c.drawRoundRect(rect, corner, corner, stroke)
        titleText(c, pauseHeader, (p[0] + p[2]) / 2, lay.panelHeaderY, lay.height * 0.08f, colTitle)
        pill(c, lay.resume, pauseResume, selected = true, big = false)
        pill(c, lay.quit, pauseQuit, selected = false, big = false)
        soundToggle(c, lay.panelSoundX, lay.panelSoundY, lay.soundR, s.settings.sound)
    }

    companion object {
        /** Seconds after the round ends before the result screen (and tap-to-restart) appear. */
        const val OVERLAY_DELAY = 0.9

        /** Ships are drawn this much larger than their hit circle (a forgiving hitbox, and readable on a phone). */
        const val SPRITE_SCALE = 1.35
    }
}
