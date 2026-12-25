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
import com.lillywhite.gravityrun.core.Camera
import com.lillywhite.gravityrun.core.Config
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.ParticleKind
import com.lillywhite.gravityrun.core.Particles
import com.lillywhite.gravityrun.core.PlanetLook
import com.lillywhite.gravityrun.core.Ship
import com.lillywhite.gravityrun.core.shotAlpha
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.Counters
import com.lillywhite.gravityrun.core.FleetShip
import com.lillywhite.gravityrun.core.ShipType
import com.lillywhite.gravityrun.core.Shot
import com.lillywhite.gravityrun.core.WeaponKind
import com.lillywhite.gravityrun.core.cooldownOf
import com.lillywhite.gravityrun.core.energyCost
import com.lillywhite.gravityrun.core.edgeMarker
import com.lillywhite.gravityrun.core.minimapOffset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a [GameSession] in the art bible's look (art/ART_BIBLE.md) through the player's [Camera]: navy
 * space, a parallax starfield, planets, ships, shots, effects (the world drawn once per wrapped copy that
 * shows), edge markers for the CPU ship and nearby planets, the minimap, HUD, touch buttons, the result
 * overlay, the title screen and the pause panel. Paints and paths are made once; nothing is allocated per frame.
 */
class Renderer(internal val context: Context) {
    internal fun col(id: Int) = context.getColor(id)
    internal fun str(id: Int) = context.getString(id)
    internal val density = context.resources.displayMetrics.density
    internal fun dp(v: Float) = v * density

    internal val ink = col(R.color.ink)
    internal val spaceBg = col(R.color.space_bg)
    internal val shipHuman: Drawable = context.getDrawable(R.drawable.ship_human)!!.mutate()
    internal val shipAlien: Drawable = context.getDrawable(R.drawable.ship_alien)!!.mutate()
    /**
     * Fleet ship types: art, name and role per type id (explicit resource ids, so the build can check and shrink
     * them; lint DiscouragedApi). A type without an entry falls back to its side's ship and its id in capitals.
     */
    internal val cfg0 = Config()
    internal fun typeArt(t: ShipType): Drawable {
        val id = SHIP_ART[t.side.name.lowercase() + "_" + t.id]
        return context.getDrawable(id ?: if (t.side == Side.HUMAN) R.drawable.ship_human else R.drawable.ship_alien)!!.mutate()
    }
    internal fun typeStr(prefix: String, t: ShipType): String =
        (if (prefix == "ship_") SHIP_NAME[t.id] else SHIP_ROLE[t.id])?.let { str(it) } ?: t.id.uppercase()
    internal val allTypes = cfg0.humanFleet + cfg0.alienFleet
    internal val artOf = HashMap<String, Drawable>().apply { for (t in allTypes) put(t.side.name + t.id, typeArt(t)) }
    /** A second copy of each ship's art for the menus (the world copy's alpha blinks on hits). */
    internal val menuArtOf = HashMap<String, Drawable>().apply { for (t in allTypes) put(t.side.name + t.id, typeArt(t)) }
    internal val nameOf = HashMap<String, String>().apply { for (t in allTypes) put(t.side.name + t.id, typeStr("ship_", t)) }
    internal val roleOf = HashMap<String, String>().apply { for (t in allTypes) put(t.side.name + t.id, typeStr("role_", t)) }
    internal fun shipArt(s: Ship): Drawable = s.type?.let { artOf[it.side.name + it.id] } ?: if (s.side == Side.HUMAN) shipHuman else shipAlien
    internal fun shipName(t: ShipType?, side: Side): String = t?.let { nameOf[it.side.name + it.id] } ?: if (side == Side.HUMAN) hudHuman else hudAlien

    internal val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    internal val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    internal val starPaint = Paint().apply { strokeCap = Paint.Cap.ROUND }
    private val rimPath = Path()
    private val shieldPath = Path()
    internal val condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    /** Display lettering: the bundled OFL "Bangers" (licence in assets/fonts/OFL-Bangers.txt; CEO OK 2026-12-22). */
    internal val black: Typeface = try {
        Typeface.createFromAsset(context.assets, "fonts/Bangers-Regular.ttf")
    } catch (e: RuntimeException) {
        Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    internal val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = condensed; letterSpacing = 0.05f }

    internal val hudHuman = str(R.string.hud_human)
    internal val hudAlien = str(R.string.hud_alien)
    internal val hudRecharging = str(R.string.hud_recharging)
    internal val fireHint = str(R.string.hud_fire_hint)
    internal val fuseHint = str(R.string.hud_fuse_hint)
    internal val specialHint = str(R.string.hud_special_hint)
    internal val colSpecial = col(R.color.special_ammo)

    // M3 weapons: icons, names, descriptions and pick-screen labels, indexed by WeaponKind.PICKABLE order
    internal val pickable = WeaponKind.PICKABLE
    internal fun icon(id: Int): Drawable = context.getDrawable(id)!!.mutate()
    internal val iconHuman = arrayOf(icon(R.drawable.weapon_human_glue), icon(R.drawable.weapon_human_seeker), icon(R.drawable.weapon_human_beam), icon(R.drawable.weapon_human_burst))
    internal val iconAlien = arrayOf(icon(R.drawable.weapon_alien_glue), icon(R.drawable.weapon_alien_seeker), icon(R.drawable.weapon_alien_beam), icon(R.drawable.weapon_alien_burst))
    internal val nameHuman = arrayOf(str(R.string.weapon_human_glue), str(R.string.weapon_human_seeker), str(R.string.weapon_human_beam), str(R.string.weapon_human_burst))
    internal val nameAlien = arrayOf(str(R.string.weapon_alien_glue), str(R.string.weapon_alien_seeker), str(R.string.weapon_alien_beam), str(R.string.weapon_alien_burst))
    internal val weaponDesc = arrayOf(str(R.string.weapon_desc_glue), str(R.string.weapon_desc_seeker), str(R.string.weapon_desc_beam), str(R.string.weapon_desc_burst))
        .mapIndexed { i, d -> d + " " + str(R.string.pick_ammo).format(Config().ammoOf(WeaponKind.PICKABLE[i])) }
        .toTypedArray()
    internal val hudEmpty = str(R.string.hud_empty)
    internal val pickYourShip = str(R.string.pick_your_ship)
    internal val pickLost = str(R.string.pick_lost)
    internal val pickLaunch = str(R.string.pick_launch)
    internal val pickCounter = str(R.string.pick_counter)
    /** Word-wrapped descriptions, cached per text and width (built on first draw, not per frame). */
    internal val wrapped = HashMap<String, List<String>>()
    internal val resultWin = str(R.string.result_win)
    internal val resultLose = str(R.string.result_lose)
    internal val resultDraw = str(R.string.result_draw)
    internal val resultRestart = str(R.string.result_restart)
    internal val boutWon = str(R.string.bout_won)
    internal val boutLost = str(R.string.bout_lost)
    internal val boutDraw = str(R.string.bout_draw)
    internal val boutNext = str(R.string.bout_next)
    internal val matchWin = str(R.string.match_win)
    internal val matchLose = str(R.string.match_lose)
    internal val matchDraw = str(R.string.match_draw)
    internal val titleGame = str(R.string.title_game)
    internal val titleTagline = str(R.string.title_tagline)
    internal val titleSkill = str(R.string.title_cpu_skill)
    internal val levelNames = arrayOf(str(R.string.level_cadet), str(R.string.level_pilot), str(R.string.level_ace))
    internal val buttonFly = str(R.string.button_fly)
    internal val pauseHeader = str(R.string.pause_header)
    internal val pauseResume = str(R.string.pause_resume)
    internal val pauseQuit = str(R.string.pause_quit)

    internal val colStarfield = col(R.color.starfield)
    internal val colStarfieldBright = col(R.color.starfield_bright)
    internal val planetColors = PlanetColors(
        ink = col(R.color.ink),
        sun = intArrayOf(col(R.color.star_core), col(R.color.star_mid), col(R.color.star_glow), col(R.color.star_glow_outer), col(R.color.star_kill_ring)),
        giant = intArrayOf(col(R.color.planet_giant_1), col(R.color.planet_giant_2), col(R.color.planet_giant_3), col(R.color.planet_giant_ring)),
        rock = intArrayOf(col(R.color.planet_rock_1), col(R.color.planet_rock_2), col(R.color.planet_rock_3)),
        ice = intArrayOf(col(R.color.planet_ice_1), col(R.color.planet_ice_2), col(R.color.planet_ice_3)),
        lava = intArrayOf(col(R.color.planet_lava_1), col(R.color.planet_lava_2), col(R.color.planet_lava_3)),
        gravityRing = col(R.color.gravity_ring),
    )
    /** Planet drawing for the current arena, rebuilt only when the arena changes. */
    internal var planetArt: PlanetArt? = null
    internal var arenaLabel = ""
    internal var arenaLabelFor: Any? = null
    internal val colHumanShot = col(R.color.human_shot)
    internal val colAlienShot = col(R.color.alien_shot)
    internal val colAlienShotCore = col(R.color.alien_shot_core)
    internal val colHumanHull = col(R.color.human_hull)
    internal val colHumanAccent = col(R.color.human_accent)
    internal val colHudText = col(R.color.hud_text)
    internal val colHudHuman = col(R.color.hud_human)
    internal val colHudAlien = col(R.color.hud_alien)
    internal val colHullEmpty = col(R.color.hud_hull_empty)
    internal val colButton = col(R.color.button_fill)
    internal val colButtonPressed = col(R.color.button_fill_pressed)
    internal val colButtonInk = col(R.color.button_ink)
    internal val colScrim = col(R.color.overlay_scrim)
    internal val colWin = col(R.color.win_text)
    internal val colLose = col(R.color.lose_text)
    internal val colFlame = intArrayOf(col(R.color.human_flame), col(R.color.alien_flame))
    internal val colFlameCore = intArrayOf(col(R.color.human_flame_core), col(R.color.alien_flame_core))
    internal val colBoomH = intArrayOf(col(R.color.explosion_human_1), col(R.color.explosion_human_2), col(R.color.explosion_human_3))
    internal val colBoomA = intArrayOf(col(R.color.explosion_alien_1), col(R.color.explosion_alien_2), col(R.color.explosion_alien_3))
    internal val colSpark = col(R.color.spark)
    internal val colFizz = col(R.color.star_fizz)
    internal val colGlue = intArrayOf(col(R.color.glue_human_1), col(R.color.glue_human_2), col(R.color.glue_alien_1), col(R.color.glue_alien_2))
    internal val colSeekerBody = intArrayOf(col(R.color.seeker_human_body), col(R.color.seeker_alien_body))
    internal val colSeekerGlow = intArrayOf(col(R.color.seeker_human_glow), col(R.color.seeker_alien_glow))
    internal val colBeamCore = intArrayOf(col(R.color.beam_human_core), col(R.color.beam_alien_core))
    internal val colBeamGlow = intArrayOf(col(R.color.beam_human_glow), col(R.color.beam_alien_glow))
    internal val colBurst = intArrayOf(col(R.color.burst_human), col(R.color.burst_alien))
    internal val colGum = col(R.color.gum_overlay)
    internal val colCounter = col(R.color.counter_badge)
    internal val colOverheat = col(R.color.energy_overheat)
    internal val colOverheatDim = col(R.color.energy_overheat_dim)
    internal val colTitle = col(R.color.title_text)
    internal val colTitleShadow = col(R.color.title_shadow)
    internal val colTagline = col(R.color.tagline_text)
    internal val colPanel = col(R.color.menu_panel)
    internal val colMenuButton = col(R.color.menu_button)
    internal val colMenuSelected = col(R.color.menu_button_selected)
    internal val colMenuText = col(R.color.menu_button_text)
    internal val colMenuTextSelected = col(R.color.menu_button_text_selected)
    internal val colPauseIcon = col(R.color.pause_icon)

    internal val flame = Path()
    /** Scratch path for per-frame weapon shapes (alien wobble edges). */
    internal val fx = Path()
    internal val burst = Path()
    internal val popHuman = Path()
    internal val popAlien = Path()
    internal val arrowHead = Path()
    internal val arc = RectF()
    internal val rect = RectF()
    internal val copies = DoubleArray(8)
    internal val marker = DoubleArray(3)

    // Parallax starfield: three seeded layers, each a tile of STAR_TILE_W x STAR_TILE_H view units repeated
    // across the screen and scrolled at a fraction of the camera's motion (far layers move least)
    internal val starLayers: Array<FloatArray>

    /** Distance labels "0.1k".."9.9k" (world units / 1000), made once so markers don't build strings per frame. */
    internal val distLabels = Array(100) { String.format(java.util.Locale.US, "%.1fk", it / 10.0) }
    internal val colMapPlanet = IntArray(PlanetLook.values().size)

    internal var scale = 1f
    /** The HUD and view size unit for this frame ([MenuLayout.uiHeight]). */
    internal var ui = 1f

    /** Tests: when on, every menu string that runs outside its card, pill or the screen is recorded in [overflows]. */
    var checkFit = false
    val overflows = LinkedHashSet<String>()
    internal var frameW = 0f
    internal var hudLayout: MenuLayout? = null
    /** Hint plates drawn this frame (left, top, right, bottom); edge markers slide clear of them. */
    internal val plates = Array(2) { FloatArray(4) }
    internal var plateCount = 0

    /** Lowers the text size until [s] fits [maxW] (never below 12 dp, the bible's floor; [fit] reports the rest). */
    internal fun shrinkToFit(s: String, maxW: Float) {
        while (text.textSize > dp(12f) && text.measureText(s) > maxW) text.textSize = maxOf(dp(12f), text.textSize * 0.95f)
    }

    /** Records [s] (drawn at [x] with the text paint's current size and alignment) if it leaves [left]..[right]. */
    internal fun fit(s: String, x: Float, left: Float, right: Float) {
        if (!checkFit) return
        val tw = text.measureText(s)
        val l = when (text.textAlign) { Paint.Align.LEFT -> x; Paint.Align.RIGHT -> x - tw; else -> x - tw / 2 }
        if (l < left - 0.5f || l + tw > right + 0.5f) overflows.add("$s (${l.toInt()}..${(l + tw).toInt()} not in ${left.toInt()}..${right.toInt()})")
    }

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
        fun stars(n: Int) = FloatArray(n * 2) { i -> rng.nextFloat() * (if (i % 2 == 0) STAR_TILE_W else STAR_TILE_H) }
        starLayers = arrayOf(stars(170), stars(60), stars(14))
        colMapPlanet[PlanetLook.SUN.ordinal] = col(R.color.star_mid)
        colMapPlanet[PlanetLook.GIANT.ordinal] = col(R.color.planet_giant_1)
        colMapPlanet[PlanetLook.ROCK.ordinal] = col(R.color.planet_rock_1)
        colMapPlanet[PlanetLook.ICE.ordinal] = col(R.color.planet_ice_1)
        colMapPlanet[PlanetLook.LAVA.ordinal] = col(R.color.planet_lava_3)
    }

    internal fun star(p: Path, points: Int, outer: Float, inner: Float) {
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
        val cam = s.camera
        // Speed zoom: the screen spans viewHeight x camera zoom world units top to bottom; wider phones
        // simply see more to the sides
        ui = MenuLayout.uiHeight(width, height, density)
        frameW = width.toFloat()
        hudLayout = s.layout
        plateCount = 0
        scale = (ui / (cfg.viewHeight * cam.zoom)).toFloat()
        val halfW = width / 2.0 / scale
        val halfH = height / 2.0 / scale
        canvas.drawColor(spaceBg)
        drawStarfield(canvas, cam, width, height)

        // World layer (the only layer that shakes): camera centre at the screen centre
        canvas.save()
        canvas.translate(width / 2f + (s.shakeX * scale).toFloat(), height / 2f + (s.shakeY * scale).toFloat())
        canvas.scale(scale, scale)
        canvas.translate(-cam.x.toFloat(), -cam.y.toFloat())
        val art = planetArt.let { if (it != null && it.arena === m.arena) it else PlanetArt(m.arena, m.physics, cfg.humanShip.thrust, planetColors).also { a -> planetArt = a } }
        // The world wraps: draw it once per copy that overlaps the view (2-4 copies near a seam), with a margin
        // for gravity rings and big planets
        val n = cam.worldCopies(halfW + WORLD_MARGIN, halfH + WORLD_MARGIN, copies)
        for (k in 0 until n) {
            canvas.save()
            canvas.translate(copies[k * 2].toFloat(), copies[k * 2 + 1].toFloat())
            art.drawRings(canvas, m.physics)
            art.draw(canvas, m.time, m.physics)
            drawBursts(canvas, m)
            drawBlasts(canvas, m)
            drawShots(canvas, m)
            drawBeams(canvas, m)
            drawShip(canvas, m, m.human, shipArt(m.human))
            drawShip(canvas, m, m.alien, shipArt(m.alien))
            drawParticles(canvas, s.particles)
            canvas.restore()
        }
        canvas.restore()

        val lay = s.layout
        when (s.screen) {
            Screen.TITLE -> {
                fill.color = colScrim
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                if (lay != null) drawTitle(canvas, s, lay)
            }
            Screen.PICK -> {
                // Opaque: the ships waiting behind the pick screen stay hidden (CEO, 2026-12-22)
                fill.color = spaceBg
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                if (lay != null) drawPick(canvas, s, lay)
            }
            Screen.PLAYING -> {
                if (lay != null) drawMinimap(canvas, m, cam, lay, width, height)
                drawHud(canvas, m, width)
                if (lay != null) drawEnergy(canvas, m, lay)
                if (controls != null) drawButtons(canvas, controls, s)
                // Markers over the buttons' hint plates, so a plate never hides one (artist re-check, bible 1.9)
                drawMarkers(canvas, m, cam, width, height, controls, lay)
                if (s.resultShowing()) drawResult(canvas, s, width, height)
                else if (lay != null) drawPauseButton(canvas, lay)
            }
            Screen.PAUSED -> {
                // (no minimap while paused: the panel would overlap its corner)
                drawHud(canvas, m, width)
                if (lay != null) drawEnergy(canvas, m, lay)
                fill.color = colScrim
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                if (lay != null) drawPausePanel(canvas, s, lay)
            }
        }
    }

    internal fun drawStarfield(c: Canvas, cam: Camera, width: Int, height: Int) {
        val vw = width / scale
        val vh = height / scale
        c.save()
        c.scale(scale, scale)
        for (l in starLayers.indices) {
            val f = PARALLAX[l]
            starPaint.color = if (l == 2) colStarfieldBright else colStarfield
            starPaint.strokeWidth = STAR_SIZE[l]
            // Scroll by a fraction of the camera's (unwrapped) travel; repeat the tile to cover the screen
            val ox = -posMod(cam.travelX * f, STAR_TILE_W.toDouble()).toFloat()
            val oy = -posMod(cam.travelY * f, STAR_TILE_H.toDouble()).toFloat()
            var ty = oy
            while (ty < vh) {
                var tx = ox
                while (tx < vw) {
                    c.save(); c.translate(tx, ty); c.drawPoints(starLayers[l], starPaint); c.restore()
                    tx += STAR_TILE_W
                }
                ty += STAR_TILE_H
            }
        }
        c.restore()
    }

    internal fun posMod(v: Double, m: Double) = v - m * kotlin.math.floor(v / m)

    /** Edge-of-screen arrows: a big one (with distance) for the CPU ship, small ones for nearby planets. */
    internal fun drawMarkers(c: Canvas, m: Match, cam: Camera, width: Int, height: Int, t: TouchControls?, lay: MenuLayout?) {
        val hw = width / 2.0
        val hh = height / 2.0
        val insetX = dp(34f).toDouble()
        // Markers stay in the band between the HUD/minimap at the top and the flight buttons at the bottom;
        // with no on-screen buttons (desktop keyboard / pad play) they only need to clear the HUD
        val insetY = ui / 2.0 * (if (t == null) MARKER_INSET_Y_FREE else MARKER_INSET_Y) // (UI units: HUD and buttons)
        // The CPU's marker first: it always shows; a planet marker that would sit on it, or on a nearer planet's
        // marker, is left out (the minimap still shows every world)
        placedCount = 0
        val a = m.alien
        var cpuShown = false
        var cpuX = 0f; var cpuY = 0f; var cpuAngle = 0.0; var cpuDist = 0.0
        if (a.alive) {
            val dx = cam.offsetX(a.x)
            val dy = cam.offsetY(a.y)
            val pad = m.cfg.shipRadius * scale
            if (edgeMarker(dx * scale, dy * scale, hw + pad, hh + pad, insetX, insetY, marker)) {
                clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(15f), dp(14f), width, height)
                cpuX = markerAt[0]; cpuY = markerAt[1]; cpuAngle = marker[2]; cpuDist = sqrt(dx * dx + dy * dy)
                cpuShown = true
                place(cpuX, cpuY, cpuAngle, dp(15f), dp(14f))
            }
        }
        // nearest worlds first
        val n = m.arena.planets.size
        for (i in 0 until n) { order[i] = i; orderKey[i] = surfaceOf(m, cam, i) }
        for (i in 1 until n) { var j = i; while (j > 0 && orderKey[order[j - 1]] > orderKey[order[j]]) { val tmp = order[j]; order[j] = order[j - 1]; order[j - 1] = tmp; j-- } }
        for (k in 0 until n) {
            val i = order[k]
            val p = m.arena.planets[i]
            val dx = cam.offsetX(m.physics.planetX(i))
            val dy = cam.offsetY(m.physics.planetY(i))
            val surface = orderKey[i]
            val r = p.radius * scale
            if (surface > NEAR_PLANET) continue
            if (!edgeMarker(dx * scale, dy * scale, hw + r, hh + r, insetX, insetY, marker)) continue
            clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(8f), dp(11f), width, height)
            if (onPlaced(markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f))) continue
            place(markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f))
            arrow(c, markerAt[0], markerAt[1], marker[2], dp(8f), colMapPlanet[p.look.ordinal])
            distance(c, surface, markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f))
        }
        if (cpuShown) {
            arrow(c, cpuX, cpuY, cpuAngle, dp(15f), colHudAlien)
            distance(c, cpuDist, cpuX, cpuY, cpuAngle, dp(15f), dp(14f))
        }
    }

    private fun surfaceOf(m: Match, cam: Camera, i: Int): Double {
        val dx = cam.offsetX(m.physics.planetX(i))
        val dy = cam.offsetY(m.physics.planetY(i))
        return sqrt(dx * dx + dy * dy) - m.arena.planets[i].radius
    }

    private fun discs(ax: Float, ay: Float, ar: Float, bx: Float, by: Float, br: Float): Boolean {
        val d = ar + br + dp(2f)
        return (ax - bx) * (ax - bx) + (ay - by) * (ay - by) < d * d
    }

    private val order = IntArray(64)
    private val orderKey = DoubleArray(64)
    /** Markers placed this frame: arrow x, y, radius, label x, y, radius. */
    internal val placed = FloatArray(6 * 65)
    internal var placedCount = 0

    private fun place(x: Float, y: Float, angle: Double, size: Float, textSize: Float) {
        if (placedCount >= 65) return
        val o = placedCount++ * 6
        val back = size * 2.2f
        placed[o] = x; placed[o + 1] = y; placed[o + 2] = size
        placed[o + 3] = x - cos(angle).toFloat() * back; placed[o + 4] = y - sin(angle).toFloat() * back; placed[o + 5] = textSize * 1.3f
    }

    /** True if a marker at (x, y) (arrow and label) would touch one already placed this frame (2 dp apart). */
    internal fun onPlaced(x: Float, y: Float, angle: Double, size: Float, textSize: Float): Boolean {
        val back = size * 2.2f
        val lx = x - cos(angle).toFloat() * back
        val ly = y - sin(angle).toFloat() * back
        val lr = textSize * 1.3f
        for (k in 0 until placedCount) {
            val o = k * 6
            for (q in 0..1) {
                val bx = placed[o + q * 3]; val by = placed[o + q * 3 + 1]; val br = placed[o + q * 3 + 2]
                if (discs(x, y, size, bx, by, br) || discs(lx, ly, lr, bx, by, br)) return true
            }
        }
        return false
    }

    internal val markerAt = FloatArray(2)

    /** Where an edge marker goes once slid clear of the buttons and the pause button (into [markerAt]). */
    internal fun clear(t: TouchControls?, lay: MenuLayout?, x: Float, y: Float, angle: Double, size: Float, textSize: Float, width: Int, height: Int) {
        val back = size * 2.2f
        val lx = -cos(angle).toFloat() * back
        val ly = -sin(angle).toFloat() * back
        val reach = size + dp(16f)
        val labelReach = textSize * 1.3f + dp(8f)
        markerAt[0] = x; markerAt[1] = y
        t?.clearMarker(x, y, reach, lx, ly, labelReach,
            width / 2f, height / 2f, lay?.pauseX ?: 0f, lay?.pauseY ?: 0f, lay?.pauseR ?: 0f, markerAt)
        val px = markerAt[0]
        var py = markerAt[1]
        val gap = dp(6f)
        val ty = ly + textSize * 0.35f
        val tr = textSize * 0.8f + gap
        var moved = false
        var n = 0
        // The round-start hint plates sit beside the right-hand buttons: a marker touching one moves up along
        // the edge until it keeps 6 dp clear (artist large-screen pass, bible 1.10)
        while (n++ < 2000 && py > 0f && (onPlate(px, py, size + gap) || onPlate(px + lx, py + ty, tr))) { py -= dp(2f); moved = true }
        // Narrow screens put the minimap under the player's HUD block: a marker touching it moves down
        val map = lay?.minimap
        if (map != null) {
            n = 0
            while (n++ < 2000 && py < height && (onRect(map, px, py, size + gap) || onRect(map, px + lx, py + ty, tr))) { py += dp(2f); moved = true }
        }
        markerAt[1] = py
        if (moved && t != null) t.clearMarker(px, py, reach, lx, ly, labelReach,
            width / 2f, height / 2f, lay?.pauseX ?: 0f, lay?.pauseY ?: 0f, lay?.pauseR ?: 0f, markerAt)
        if (checkFit) {
            val mx = markerAt[0]; val my = markerAt[1]
            if (map != null && (onRect(map, mx, my, size) || onRect(map, mx + lx, my + ty, textSize * 0.8f))) overflows.add("edge marker on the minimap at ${mx.toInt()},${my.toInt()}")
            if (onPlate(mx, my, size) || onPlate(mx + lx, my + ty, textSize * 0.8f)) overflows.add("edge marker on a hint plate at ${mx.toInt()},${my.toInt()}")
        }
    }

    internal fun onRect(p: FloatArray, x: Float, y: Float, reach: Float): Boolean {
        val nx = x.coerceIn(p[0], p[2]); val ny = y.coerceIn(p[1], p[3])
        val dx = x - nx; val dy = y - ny
        return dx * dx + dy * dy < reach * reach
    }

    /** True if a disc at (x, y) of radius [reach] touches one of this frame's hint plates. */
    internal fun onPlate(x: Float, y: Float, reach: Float): Boolean {
        for (i in 0 until plateCount) if (onRect(plates[i], x, y, reach)) return true
        return false
    }

    /** A pulp arrowhead with an ink outline, pointing along [angle]. */
    internal fun arrow(c: Canvas, x: Float, y: Float, angle: Double, size: Float, color: Int) {
        c.save()
        c.translate(x, y)
        c.rotate(Math.toDegrees(angle).toFloat())
        c.scale(size, size * 0.8f)
        c.translate(-0.6f, 0f)
        fill.color = color
        c.drawPath(arrowHead, fill)
        stroke.color = ink; stroke.strokeWidth = 2.5f / size
        c.drawPath(arrowHead, stroke)
        c.restore()
        stroke.strokeWidth = 1f
    }

    /** "1.8k"-style distance label just behind an arrow (towards the screen centre). */
    internal fun distance(c: Canvas, d: Double, x: Float, y: Float, angle: Double, size: Float, textSize: Float) {
        val k = (d / 100).toInt().coerceIn(0, distLabels.size - 1)
        val back = size * 2.2f
        text.typeface = condensed; text.textSkewX = 0f
        text.textAlign = Paint.Align.CENTER
        text.textSize = textSize
        val tx = x - cos(angle).toFloat() * back
        val ty = y - sin(angle).toFloat() * back + textSize * 0.35f
        // Ink outline first, so the label reads over bright planets too
        text.color = ink
        text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = textSize * 0.22f
        c.drawText(distLabels[k], tx, ty, text)
        text.style = Paint.Style.FILL
        text.color = colHudText
        c.drawText(distLabels[k], tx, ty, text)
    }

    /** The whole world in the top-left box beside the player's HUD, centred on the camera (so the player is always in the middle). */
    internal fun drawMinimap(c: Canvas, m: Match, cam: Camera, lay: MenuLayout, width: Int, height: Int) {
        val r = lay.minimap
        val mw = r[2] - r[0]
        val mh = r[3] - r[1]
        val cx = (r[0] + r[2]) / 2
        val cy = (r[1] + r[3]) / 2
        val cfg = m.cfg
        rect.set(r[0], r[1], r[2], r[3])
        // Semi-transparent (Jason's 2026-12-22 list): the world shows through the panel, the marks stay clear
        fill.color = colPanel; fill.alpha = MINIMAP_PANEL_ALPHA
        c.drawRoundRect(rect, dp(6f), dp(6f), fill)
        fill.alpha = 255
        c.save()
        c.clipRect(rect)
        // The part of the world on screen right now
        val vw = (width / scale / cfg.width * mw).toFloat()
        val vh = (height / scale / cfg.height * mh).toFloat()
        stroke.color = colHullEmpty; stroke.strokeWidth = dp(1f)
        c.drawRect(cx - vw / 2, cy - vh / 2, cx + vw / 2, cy + vh / 2, stroke)
        for (i in m.arena.planets.indices) {
            val p = m.arena.planets[i]
            val x = cx + minimapOffset(cam.offsetX(m.physics.planetX(i)), cfg.width, mw.toDouble()).toFloat()
            val y = cy + minimapOffset(cam.offsetY(m.physics.planetY(i)), cfg.height, mh.toDouble()).toFloat()
            fill.color = colMapPlanet[p.look.ordinal]
            c.drawCircle(x, y, maxOf(dp(2f), (p.radius / cfg.width * mw).toFloat()), fill)
        }
        // Ships keep the HUD's shape cue: human square, alien dot
        val u = dp(3f)
        if (m.human.alive) {
            val x = cx + minimapOffset(cam.offsetX(m.human.x), cfg.width, mw.toDouble()).toFloat()
            val y = cy + minimapOffset(cam.offsetY(m.human.y), cfg.height, mh.toDouble()).toFloat()
            fill.color = colHudHuman; c.drawRect(x - u, y - u, x + u, y + u, fill)
        }
        if (m.alien.alive) {
            val x = cx + minimapOffset(cam.offsetX(m.alien.x), cfg.width, mw.toDouble()).toFloat()
            val y = cy + minimapOffset(cam.offsetY(m.alien.y), cfg.height, mh.toDouble()).toFloat()
            fill.color = colHudAlien; c.drawCircle(x, y, u * 1.1f, fill)
        }
        c.restore()
        stroke.color = colTagline; stroke.strokeWidth = dp(1.5f); stroke.alpha = MINIMAP_EDGE_ALPHA
        c.drawRoundRect(rect, dp(6f), dp(6f), stroke)
        stroke.alpha = 255
    }

    internal fun drawShots(c: Canvas, m: Match) {
        val r = m.cfg.shotRadius
        for (s in m.shots) {
            if (!s.active) continue
            val a = (shotAlpha(s, m.cfg) * 255).toInt()
            if (a <= 0) continue
            shotAlphaByte = a
            glueTime = m.time.toFloat()
            when (s.kind) {
                WeaponKind.GLUE -> drawGlue(c, s, m.cfg.weapons.glueRadius.toFloat())
                WeaponKind.SEEKER -> drawSeeker(c, s, m)
                WeaponKind.FUSE -> drawFuse(c, s, m)
                else -> drawShot(c, s.x.toFloat(), s.y.toFloat(), s.vx, s.vy, s.owner, r.toFloat())
            }
        }
        shotAlphaByte = 255
    }

    /**
     * A fuse missile in flight: a fat shot with a blinking fuse spark; the player's own also shows a faint dashed
     * ring of its blast reach, so letting go at the right moment is a visible choice.
     */
    internal fun drawFuse(c: Canvas, s: Shot, m: Match) {
        val w = m.cfg.weapons
        val x = s.x.toFloat(); val y = s.y.toFloat()
        shotAlphaByte = 255
        drawShot(c, x, y, s.vx, s.vy, s.owner, w.fuseRadius.toFloat())
        val blink = ((m.time * 8).toInt() % 2 == 0)
        // (side colours only: the bible keeps orange out of every weapon effect)
        fill.color = if (s.owner == Side.HUMAN) { if (blink) colTagline else colHumanShot } else { if (blink) colAlienShotCore else colAlienShot }
        c.drawCircle(x, y, w.fuseRadius.toFloat() * 0.45f, fill)
        if (s.owner == Side.HUMAN) {
            stroke.color = colHumanShot; stroke.alpha = 90; stroke.strokeWidth = 2.5f
            stroke.pathEffect = fuseDash
            c.drawCircle(x, y, (w.fuseBlastRadius + m.cfg.shipRadius).toFloat(), stroke)
            stroke.pathEffect = null; stroke.alpha = 255
        }
    }
    internal val fuseDash = android.graphics.DashPathEffect(floatArrayOf(14f, 12f), 0f)

    /** Fuse blasts: a hot flash filling the blast, then an expanding ring in the owner's shot colour, ink-edged. */
    internal fun drawBlasts(c: Canvas, m: Match) {
        val w = m.cfg.weapons
        for (i in 0 until m.blastCount) {
            val age = m.blastAge[i]
            if (age >= w.fuseShow) continue
            val f = (age / w.fuseShow).toFloat()
            val r = ((w.fuseBlastRadius + m.cfg.shipRadius) * (0.35 + 0.65 * (1 - (1 - f) * (1 - f)))).toFloat()
            val x = m.blastX[i].toFloat(); val y = m.blastY[i].toFloat()
            val a = ((1f - f) * 255).toInt()
            val human = m.blastOwner[i] == Side.HUMAN
            // A faint wash of the side's shot colour over the reach, then a small hot core that shrinks fast
            // (a wide half-opaque disc read as a muddy planet on navy; no orange, bible 1.9)
            fill.color = if (human) colHumanShot else colAlienShot; fill.alpha = (a * BLAST_WASH).toInt()
            c.drawCircle(x, y, r, fill)
            fill.color = if (human) colBoomH[0] else colAlienShot; fill.alpha = a
            c.drawCircle(x, y, r * 0.42f * (1f - f) * (1f - f), fill)
            fill.alpha = 255
            // The rim tells the sides apart even in greyscale (artist, Next 8): human = a clean ring with eight
            // short ticks pointing out; alien = a lumpy ring of six uneven segments with gaps
            val col = if (human) colHumanShot else colAlienShot
            // One path per rim, so ring and ticks (or fused segments) don't double up their alpha as it fades
            // (artist 1.13); human ticks get butt caps, round caps belong to the alien side
            rimPath.reset()
            if (human) {
                rimPath.addCircle(x, y, r, Path.Direction.CW)
                for (k in 0 until BLAST_TICKS) {
                    val ang = (k * 2 * PI / BLAST_TICKS).toFloat()
                    val cx = cos(ang); val cy = sin(ang)
                    rimPath.moveTo(x + cx * r, y + cy * r); rimPath.lineTo(x + cx * r * 1.14f, y + cy * r * 1.14f)
                }
            } else {
                var start = -90f
                for (k in 0 until BLAST_LUMPS) {
                    val rr = r * LUMP_RADII[k]
                    rect.set(x - rr, y - rr, x + rr, y + rr)
                    rimPath.arcTo(rect, start, LUMP_SWEEPS[k], true)
                    start += LUMP_SWEEPS[k] + LUMP_GAPS[k]
                }
            }
            if (human) stroke.strokeCap = Paint.Cap.BUTT
            for (pass in 0..1) {
                stroke.color = if (pass == 0) ink else col
                stroke.strokeWidth = if (pass == 0) 12f * (1f - f) + 4f else 7f * (1f - f) + 2f
                stroke.alpha = a
                c.drawPath(rimPath, stroke)
            }
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.alpha = 255
        }
    }

    /** Opacity applied to every paint in [drawShot] (fade-out at the end of a shot's life). */
    internal var shotAlphaByte = 255

    internal fun drawShot(c: Canvas, x: Float, y: Float, svx: Double, svy: Double, owner: Side, r: Float) {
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

    /** Glue: a tar ball with a glossy highlight (human) or a violet spore with acid flecks (alien), ink-outlined. */
    internal fun drawGlue(c: Canvas, s: Shot, r: Float) {
        val x = s.x.toFloat()
        val y = s.y.toFloat()
        val k = if (s.owner == Side.HUMAN) 0 else 2
        if (s.owner == Side.HUMAN) {
            fill.color = ink; fill.alpha = shotAlphaByte; c.drawCircle(x, y, r * 1.35f, fill)
            fill.color = colGlue[k]; fill.alpha = shotAlphaByte; c.drawCircle(x, y, r, fill)
        } else {
            // Bible: spore gobs are lumpy, never round; the lumps slowly churn
            val p = System.identityHashCode(s) % 100 * 1.7f + glueTime * PI.toFloat()
            gobPath(x, y, r * 1.35f, p)
            fill.color = ink; fill.alpha = shotAlphaByte; c.drawPath(fx, fill)
            gobPath(x, y, r, p)
            fill.color = colGlue[k]; fill.alpha = shotAlphaByte; c.drawPath(fx, fill)
        }
        fill.color = colGlue[k + 1]; fill.alpha = shotAlphaByte
        if (s.owner == Side.HUMAN) c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.3f, fill)
        else { c.drawCircle(x + r * 0.3f, y - r * 0.2f, r * 0.22f, fill); c.drawCircle(x - r * 0.35f, y + r * 0.3f, r * 0.18f, fill) }
        fill.alpha = 255
    }

    internal var glueTime = 0f

    internal fun gobPath(x: Float, y: Float, r: Float, p: Float) {
        fx.rewind()
        for (i in 0..36) {
            val a = i * (2 * PI / 36).toFloat()
            val rr = r * (1f + 0.22f * cos(3 * a + p) + 0.08f * cos(5 * a))
            if (i == 0) fx.moveTo(x + rr * cos(a), y + rr * sin(a)) else fx.lineTo(x + rr * cos(a), y + rr * sin(a))
        }
        fx.close()
    }

    /** Seeker: a nose-first body with a flickering glow tail (human: finned dart; alien: segmented larva). */
    internal fun drawSeeker(c: Canvas, s: Shot, m: Match) {
        val r = m.cfg.weapons.seekerRadius.toFloat()
        val side = s.owner.ordinal
        c.save()
        c.translate(s.x.toFloat(), s.y.toFloat())
        c.rotate(Math.toDegrees(s.heading).toFloat())
        val flicker = 1f + 0.25f * sin(m.time * 50.0 + s.life * 7).toFloat()
        if (s.owner == Side.HUMAN) {
            fill.color = colSeekerGlow[side]; fill.alpha = shotAlphaByte
            c.save(); c.scale(r * 1.6f * flicker, r * 0.9f); c.translate(-0.6f, 0f); c.drawPath(flame, fill); c.restore()
            // Cobalt swept fins and nose cone, ink-outlined (bible: reads as a missile, not a pill)
            for (sg in floatArrayOf(-1f, 1f)) {
                fx.rewind(); fx.moveTo(-r * 1.3f, sg * r * 0.55f); fx.lineTo(-r * 1.6f, sg * r * 1.0f); fx.lineTo(-r * 0.7f, sg * r * 0.55f); fx.close()
                fill.color = colHumanAccent; fill.alpha = shotAlphaByte; c.drawPath(fx, fill)
                stroke.color = ink; stroke.alpha = shotAlphaByte; stroke.strokeWidth = 2f; c.drawPath(fx, stroke)
            }
            rect.set(-r * 1.3f, -r * 0.55f, r * 1.3f, r * 0.55f)
            fill.color = ink; fill.alpha = shotAlphaByte
            c.drawRoundRect(rect.left - 3f, rect.top - 3f, rect.right + 3f, rect.bottom + 3f, r, r, fill)
            fill.color = colSeekerBody[side]; fill.alpha = shotAlphaByte
            c.drawRoundRect(rect, r * 0.55f, r * 0.55f, fill)
            fill.color = colSeekerGlow[side]; fill.alpha = shotAlphaByte
            c.drawCircle(r * 0.75f, 0f, r * 0.28f, fill)
            fx.rewind(); fx.moveTo(r * 1.3f, 0f); fx.lineTo(r * 0.8f, -r * 0.55f); fx.lineTo(r * 0.8f, r * 0.55f); fx.close()
            fill.color = colHumanAccent; fill.alpha = shotAlphaByte; c.drawPath(fx, fill)
            stroke.color = ink; stroke.alpha = shotAlphaByte; stroke.strokeWidth = 2f; c.drawPath(fx, stroke)
            stroke.alpha = 255
        } else {
            // Bible: no pointed exhaust on alien things; a soft glow puff trails the larva instead
            fill.color = colSeekerGlow[side]; fill.alpha = shotAlphaByte / 2
            c.drawCircle(-r * 1.6f, 0f, r * 0.5f * flicker, fill)
            for (i in 2 downTo 0) {
                val cx = r * (0.9f - i * 0.85f)
                val rr = r * (0.75f - i * 0.15f)
                fill.color = ink; fill.alpha = shotAlphaByte; c.drawCircle(cx, 0f, rr + 3f, fill)
                fill.color = colSeekerBody[side]; fill.alpha = shotAlphaByte; c.drawCircle(cx, 0f, rr, fill)
            }
            fill.color = colSeekerGlow[side]; fill.alpha = shotAlphaByte; c.drawCircle(r * 1.05f, 0f, r * 0.25f, fill)
        }
        fill.alpha = 255
        c.restore()
    }

    /** Beams: an ink-edged glowing line with a white-hot core, fading over its short life. */
    internal fun drawBeams(c: Canvas, m: Match) {
        for (s in arrayOf(m.human, m.alien)) {
            if (s.beamShow <= 0) continue
            val a = (s.beamShow / m.cfg.weapons.beamShow).toFloat().coerceIn(0f, 1f)
            val hx = cos(s.beamHeading).toFloat()
            val hy = sin(s.beamHeading).toFloat()
            val r0 = m.cfg.shipRadius.toFloat()
            val x0 = s.beamX.toFloat() + hx * r0
            val y0 = s.beamY.toFloat() + hy * r0
            val x1 = s.beamX.toFloat() + hx * s.beamLength.toFloat()
            val y1 = s.beamY.toFloat() + hy * s.beamLength.toFloat()
            val side = s.side.ordinal
            if (s.side == Side.ALIEN) { alienBeam(c, m, x0, y0, x1, y1, hx, hy, a); continue }
            stroke.alpha = 255
            stroke.color = ink; stroke.strokeWidth = 18f * a + 4f; stroke.alpha = (a * 255).toInt(); c.drawLine(x0, y0, x1, y1, stroke)
            stroke.color = colBeamGlow[side]; stroke.strokeWidth = 12f * a + 3f; stroke.alpha = (a * 255).toInt(); c.drawLine(x0, y0, x1, y1, stroke)
            stroke.color = colBeamCore[side]; stroke.strokeWidth = 4f * a + 1f; stroke.alpha = (a * 255).toInt(); c.drawLine(x0, y0, x1, y1, stroke)
            stroke.alpha = 255
        }
    }

    /** Alien beam: a widening, wavering wedge (bible: alien shapes never have straight edges). */
    internal fun alienBeam(c: Canvas, m: Match, x0: Float, y0: Float, x1: Float, y1: Float, hx: Float, hy: Float, a: Float) {
        val len = hypot(x1 - x0, y1 - y0)
        val n = (len / 8f).toInt().coerceAtLeast(2)
        val t = m.time.toFloat()
        fun wedge(scale: Float, extra: Float) {
            fx.rewind()
            for (sg in intArrayOf(1, -1)) {
                for (j in 0..n) {
                    val i = if (sg == 1) j else n - j
                    val d = len * i / n
                    val hw = ((3f + 15f * i / n) + extra) * scale * (0.4f + 0.6f * a) + sg * 3f * sin(d / 25f * 2 * PI.toFloat() + t * 30f)
                    val px = x0 + hx * d - hy * hw * sg
                    val py = y0 + hy * d + hx * hw * sg
                    if (j == 0 && sg == 1) fx.moveTo(px, py) else fx.lineTo(px, py)
                }
            }
            fx.close()
        }
        val al = (a * 255).toInt()
        wedge(1f, 3f); fill.color = ink; fill.alpha = al; c.drawPath(fx, fill)
        wedge(1f, 0f); fill.color = colBeamGlow[1]; fill.alpha = (al * 0.85f).toInt(); c.drawPath(fx, fill)
        wedge(0.4f, 0f); fill.color = colBeamCore[1]; fill.alpha = al; c.drawPath(fx, fill)
        fill.alpha = 255
    }

    /** Bursts: a ring racing out from the hull to the burst radius, thinning and fading as it goes. */
    internal fun drawBursts(c: Canvas, m: Match) {
        val w = m.cfg.weapons
        for (s in arrayOf(m.human, m.alien)) {
            if (s.sinceBurst >= w.burstShow) continue
            val f = (s.sinceBurst / w.burstShow).toFloat()
            val ease = 1f - (1f - f) * (1f - f)
            val r0 = m.cfg.shipRadius.toFloat()
            val r = r0 + (w.burstRadius.toFloat() - r0) * ease
            val a = ((1f - f) * 255).toInt()
            val x = s.x.toFloat()
            val y = s.y.toFloat()
            if (s.side == Side.HUMAN) {
                stroke.color = ink; stroke.strokeWidth = 14f * (1f - f) + 5f; stroke.alpha = a
                c.drawCircle(x, y, r, stroke)
                stroke.color = colBurst[0]; stroke.strokeWidth = 9f * (1f - f) + 2f; stroke.alpha = a
                c.drawCircle(x, y, r, stroke)
                // Bible: the human ring carries 8 crisp radial ticks
                stroke.strokeWidth = 3f
                for (i in 0 until 8) {
                    val q = i * PI.toFloat() / 4
                    c.drawLine(x + cos(q) * r, y + sin(q) * r, x + cos(q) * (r + 6f), y + sin(q) * (r + 6f), stroke)
                }
            } else {
                // Alien: a wobbling, broken ring with 2-3 gaps seeded per burst
                val seed = ((m.time - s.sinceBurst) * 7.0).toInt()
                val rng = java.util.Random(seed.toLong())
                val gaps = 2 + rng.nextInt(2)
                val gapAt = FloatArray(gaps) { (it + rng.nextFloat() * 0.6f) * 360f / gaps }
                val gapW = FloatArray(gaps) { 20f + rng.nextFloat() * 30f }
                val t = m.time.toFloat()
                fx.rewind()
                var pen = false
                var deg = 0f
                while (deg <= 360f) {
                    val inGap = (0 until gaps).any { g -> val d = ((deg - gapAt[g]) % 360f + 360f) % 360f; d < gapW[g] }
                    if (inGap) pen = false else {
                        val th = Math.toRadians(deg.toDouble()).toFloat()
                        val rr = r * (1f + 0.04f * sin(5 * th + 10 * t))
                        if (pen) fx.lineTo(x + rr * cos(th), y + rr * sin(th)) else { fx.moveTo(x + rr * cos(th), y + rr * sin(th)); pen = true }
                    }
                    deg += 4f
                }
                stroke.color = ink; stroke.strokeWidth = 14f * (1f - f) + 5f; stroke.alpha = a
                c.drawPath(fx, stroke)
                stroke.color = colBurst[1]; stroke.strokeWidth = 9f * (1f - f) + 2f; stroke.alpha = a
                c.drawPath(fx, stroke)
            }
            stroke.alpha = 255
        }
    }

    internal fun drawShip(c: Canvas, m: Match, s: Ship, art: Drawable) {
        if (!s.alive) return // its explosion is in the particles
        // Bible: the hit ship blinks to 40% alpha twice in 0.2 s
        val blink = s.sinceHit < 0.2 && (s.sinceHit * 20).toInt() % 2 == 0
        art.alpha = if (blink) 102 else 255
        shipAt(c, m, s, art, s.x.toFloat(), s.y.toFloat())
    }

    internal fun shipAt(c: Canvas, m: Match, s: Ship, art: Drawable, x: Float, y: Float) {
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
        if (s.gummed > 0) {
            // Gummed: dark tar/spore splats stuck on the hull
            // (kept off the alien eye and the human porthole; ink-rimmed so they read as gum, not smoke)
            val blobs = floatArrayOf(-0.1f, -0.45f, 0.32f, -0.4f, 0.25f, 0.38f, -0.05f, 0.5f, 0.22f)
            val dot = if (s.side == Side.ALIEN) colGlue[1] else colGlue[3] // the shooter's glue colour
            for (i in 0 until 3) {
                val bx = rad * blobs[i * 3]; val by = rad * blobs[i * 3 + 1]; val br = rad * blobs[i * 3 + 2]
                fill.color = colGum; c.drawCircle(bx, by, br, fill)
                stroke.color = ink; stroke.strokeWidth = 1.5f; c.drawCircle(bx, by, br, stroke)
                fill.color = dot; c.drawCircle(bx + br * 0.3f, by - br * 0.3f, 1.5f, fill)
            }
        }
        if (s.shield > 0) {
            // Spawn shield (CEO 4c47a2b4; artist 1.13): human = a flat-topped octagon with mitred corners, alien =
            // a closed lumpy ring with round joins, both fixed to the world (not turning with the ship), so the
            // sides read apart without colour; ink-backed, in the side's flame-core colour; it blinks in its last
            // half-second. Never dashed (the fuse reach ring is) and no ticks (the human blast rim has them).
            val on = s.shield > 0.5 || (s.shield * 16).toInt() % 2 == 0
            if (on) {
                c.save()
                c.rotate(-Math.toDegrees(s.heading).toFloat())
                val sr = (rad * SPRITE_SCALE * 1.2).toFloat()
                shieldPath.reset()
                if (s.side == Side.HUMAN) {
                    for (k in 0 until 8) {
                        val a = (PI / 8 + k * PI / 4).toFloat() - (PI / 2).toFloat()
                        if (k == 0) shieldPath.moveTo(cos(a) * sr, sin(a) * sr) else shieldPath.lineTo(cos(a) * sr, sin(a) * sr)
                    }
                    shieldPath.close()
                    stroke.strokeJoin = Paint.Join.MITER
                } else {
                    for (k in 0 until 72) {
                        val a = (k * 2 * PI / 72)
                        val rr = sr * (1 + 0.08 * cos(5 * a) + 0.05 * cos(3 * a + 1.1)).toFloat()
                        val px = cos(a).toFloat() * rr; val py = sin(a).toFloat() * rr
                        if (k == 0) shieldPath.moveTo(px, py) else shieldPath.lineTo(px, py)
                    }
                    shieldPath.close()
                }
                // widths in world units: 9 px ink, 5 px colour at 2400x1080, zoom 1 (1.2 px per unit)
                stroke.color = ink; stroke.strokeWidth = SHIELD_INK; c.drawPath(shieldPath, stroke)
                stroke.color = colFlameCore[s.side.ordinal]; stroke.strokeWidth = SHIELD_LINE; c.drawPath(shieldPath, stroke)
                stroke.strokeJoin = Paint.Join.ROUND
                c.restore()
            }
        }
        c.restore()
    }

    internal fun drawParticles(c: Canvas, p: Particles) {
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

    internal fun drawHud(c: Canvas, m: Match, width: Int) {
        val h = 0.042f * ui
        val pad = ui * MenuLayout.HUD_PAD
        text.typeface = condensed; text.textSkewX = 0f
        text.textSize = h
        text.textAlign = Paint.Align.LEFT
        text.color = colHudHuman
        c.drawText(shipName(m.human.type, Side.HUMAN), pad, pad + h, text)
        pips(c, m.human.hull, m.human.profile.hull, pad, pad + h * 1.5f, h, colHudHuman, rightToLeft = false)
        text.textAlign = Paint.Align.RIGHT
        text.color = colHudAlien
        c.drawText(shipName(m.alien.type, Side.ALIEN), width - pad, pad + h, text)
        pips(c, m.alien.hull, m.alien.profile.hull, width - pad, pad + h * 1.5f, h, colHudAlien, rightToLeft = true)
        // Each side's locked-in weapon, as its icon beside the hull pips
        val sz = (h * 1.7f).toInt()
        val top = pad.toInt()
        text.textSize = h
        val hx = (pad + text.measureText(shipName(m.human.type, Side.HUMAN)) + h * 0.5f).toInt()
        weaponIcon(m.human.weapon, Side.HUMAN)?.let { it.setBounds(hx, top, hx + sz, top + sz); it.draw(c) }
        val ax = (width - pad - text.measureText(shipName(m.alien.type, Side.ALIEN)) - h * 0.5f).toInt() - sz
        weaponIcon(m.alien.weapon, Side.ALIEN)?.let { it.setBounds(ax, top, ax + sz, top + sz); it.draw(c) }
        // ...with the special shots left in its clip
        text.textSize = h * 0.8f
        text.textAlign = Paint.Align.LEFT
        text.color = if (m.ammoLeft(m.human) > 0) colHudHuman else colOverheat
        outlined(c, ammoText(m.ammoLeft(m.human)), (hx + sz).toFloat() + h * 0.15f, top + sz * 0.85f)
        text.textAlign = Paint.Align.RIGHT
        text.color = if (m.ammoLeft(m.alien) > 0) colHudAlien else colOverheat
        val ammoA = ammoText(m.ammoLeft(m.alien))
        outlined(c, ammoA, ax.toFloat() - h * 0.15f, top + sz * 0.85f)
        if (checkFit) {
            // The minimap keeps 0.04 U clear of both corner blocks (artist large-screen pass, bible 1.10)
            val lay = hudLayout
            if (lay != null) {
                val alienLeft = ax - h * 0.15f - text.measureText(ammoA)
                val playerRight = hx + sz + h * 0.15f + text.measureText(ammoText(m.ammoLeft(m.human)))
                val gap = ui * 0.04f
                val mapTop = lay.minimap[1] < pad + h * 1.5f + h // minimap level with the name row
                if (mapTop && (lay.minimap[2] + gap > alienLeft || lay.minimap[0] - gap < playerRight))
                    overflows.add("minimap ${lay.minimap[0].toInt()}..${lay.minimap[2].toInt()} vs HUD blocks ${playerRight.toInt()}/${alienLeft.toInt()}")
            }
        }
    }

    /** HUD text with a thin ink outline (reads over the bright sun; artist large-screen pass). */
    internal fun outlined(c: Canvas, s: String, x: Float, y: Float) {
        val col = text.color
        text.color = ink
        text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = dp(1.5f) * 2
        c.drawText(s, x, y, text)
        text.style = Paint.Style.FILL
        text.color = col
        c.drawText(s, x, y, text)
    }

    internal val ammoTexts = Array(16) { "×$it" }
    internal fun ammoText(n: Int) = if (n in ammoTexts.indices) ammoTexts[n] else "×$n"

    internal fun weaponIcon(k: WeaponKind, side: Side): Drawable? {
        val i = pickable.indexOf(k)
        if (i < 0) return null
        return (if (side == Side.HUMAN) iconHuman else iconAlien)[i]
    }

    /**
     * Weapon-energy bars (our own "blaster battery"): a segmented gauge, one notch per shot's worth. Ready =
     * the side's shot colour; locked out = hot orange with ink hazard stripes, blinking, plus RECHARGING by
     * the player's bar; back from a lockout = a short cream flash around the bar.
     */
    internal fun drawEnergy(c: Canvas, m: Match, lay: MenuLayout) {
        energyBar(c, m, m.human, lay.playerBar, colHumanShot, big = true)
        energyBar(c, m, m.alien, lay.cpuBar, colAlienShot, big = false)
    }

    internal fun energyBar(c: Canvas, m: Match, s: Ship, r: FloatArray, ready: Int, big: Boolean) {
        val cfg = m.cfg
        val bh = r[3] - r[1]
        val corner = bh / 2
        rect.set(r[0], r[1], r[2], r[3])
        fill.color = colHullEmpty
        c.drawRoundRect(rect, corner, corner, fill)
        val f = (s.energy / cfg.energyMax).toFloat().coerceIn(0f, 1f)
        val right = r[0] + (r[2] - r[0]) * f
        c.save()
        c.clipRect(r[0], r[1], right, r[3])
        if (s.overheated) {
            val blink = ((m.time * 4).toInt() % 2 == 0)
            fill.color = if (blink) colOverheat else colOverheatDim
            c.drawRoundRect(rect, corner, corner, fill)
            // Diagonal ink hazard stripes
            stroke.color = ink; stroke.strokeWidth = bh * 0.28f
            var x = r[0] - bh
            while (x < r[2]) { c.drawLine(x, r[3], x + bh, r[1], stroke); x += bh * 0.9f }
        } else {
            fill.color = ready
            c.drawRoundRect(rect, corner, corner, fill)
        }
        c.restore()
        // One notch per shot's worth of energy (big bar only): you can count the shots left
        if (big) {
            stroke.color = ink; stroke.strokeWidth = maxOf(1f, bh * 0.12f)
            val cost = cfg.energyCost(cfg.primary)
            var e = cost
            while (e < cfg.energyMax - 1e-9) {
                val x = r[0] + (r[2] - r[0]) * (e / cfg.energyMax).toFloat()
                c.drawLine(x, r[1], x, r[3], stroke)
                e += cost
            }
        }
        stroke.color = ink; stroke.strokeWidth = maxOf(1.5f, bh * (if (big) 0.16f else 0.22f))
        c.drawRoundRect(rect, corner, corner, stroke)
        if (s.sinceReady < READY_FLASH) {
            val a = (1 - s.sinceReady / READY_FLASH).toFloat()
            stroke.color = colTagline; stroke.alpha = (a * 255).toInt(); stroke.strokeWidth = dp(3f)
            rect.inset(-dp(3f), -dp(3f))
            c.drawRoundRect(rect, corner + dp(3f), corner + dp(3f), stroke)
            stroke.alpha = 255
        }
        if (big && s.overheated && s.alive) {
            text.typeface = condensed; text.textSkewX = 0f
            text.textAlign = Paint.Align.LEFT
            text.textSize = bh * 0.95f
            text.color = colOverheat
            c.drawText(hudRecharging, r[2] + bh * 0.6f, r[3] - bh * 0.12f, text)
        }
    }

    internal fun pips(c: Canvas, hull: Int, max: Int, x0: Float, y: Float, h: Float, color: Int, rightToLeft: Boolean) {
        // Compact so they stay in the corner. Human pips are squares, alien pips round dots:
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

    internal fun drawButtons(c: Canvas, t: TouchControls, s: GameSession) {
        val r = t.radius
        for (b in TouchControls.Button.values()) {
            if (b == TouchControls.Button.FIRE || b == TouchControls.Button.SPECIAL) { actionButton(c, t, s, b); continue }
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
                TouchControls.Button.FIRE, TouchControls.Button.SPECIAL -> {} // drawn by actionButton
            }
        }
    }

    /**
     * FIRE and SPECIAL (playtest 0.7.1: "I press shoot and it doesn't seem to fire"; CEO 2026-12-22: a
     * blaster that recharges plus a special with a fixed clip). FIRE wears the blaster's energy as a ring
     * (one notch per shot): locked out = hazard orange, dimmed and RECHARGING. SPECIAL carries the picked
     * weapon's icon and one ring segment per shot left: spent = EMPTY. Both sink when pressed, pulse on a
     * shot, and flash orange and shake on a press that can't fire. For the first seconds of a round a label
     * says what each does.
     */
    internal fun actionButton(c: Canvas, t: TouchControls, s: GameSession, b: TouchControls.Button) {
        val m = s.match
        val h = m.human
        val cfg = m.cfg
        val special = b == TouchControls.Button.SPECIAL
        val r = t.rad[b.ordinal]
        val pressed = t.pressed(b)
        val dud = if (special) s.specialDudFlash else s.dudFlash
        val shakeX = if (dud > 0) (sin(m.time * 90.0) * r * 0.07 * dud / GameSession.DUD_FLASH).toFloat() else 0f
        val x = t.cx[b.ordinal] + shakeX
        val y = t.cy[b.ordinal]
        val br = if (pressed) r * 0.93f else r
        val empty = special && m.ammoLeft(h) == 0
        val locked = !special && h.overheated
        // The ring: blaster energy, or one segment per special shot left
        val ringR = r * 1.17f
        val ringW = r * 0.15f
        arc.set(x - ringR, y - ringR, x + ringR, y + ringR)
        stroke.color = ink; stroke.strokeWidth = ringW + r * 0.08f
        c.drawCircle(x, y, ringR, stroke)
        stroke.color = colHullEmpty; stroke.strokeWidth = ringW
        c.drawCircle(x, y, ringR, stroke)
        if (special) {
            val ammo = cfg.ammoOf(h.weapon)
            val left = m.ammoLeft(h)
            val seg = 360f / ammo.coerceAtLeast(1)
            for (i in 0 until ammo) {
                stroke.color = if (i >= ammo - left) colSpecial else colHullEmpty
                c.drawArc(arc, -90f + i * seg + 5f, seg - 10f, false, stroke)
            }
        } else {
            val f = (h.energy / cfg.energyMax).toFloat().coerceIn(0f, 1f)
            stroke.color = if (locked) (if ((m.time * 4).toInt() % 2 == 0) colOverheat else colOverheatDim) else colHumanShot
            c.drawArc(arc, -90f, 360f * f, false, stroke)
            // One notch per shot's worth (count your shots without looking at the HUD)
            stroke.color = ink; stroke.strokeWidth = maxOf(1.5f, r * 0.04f)
            val cost = cfg.energyCost(cfg.primary)
            var e = cost
            while (e < cfg.energyMax - 1e-9) {
                val a = (-PI / 2 + 2 * PI * e / cfg.energyMax).toFloat()
                c.drawLine(x + cos(a) * (ringR - ringW / 2), y + sin(a) * (ringR - ringW / 2), x + cos(a) * (ringR + ringW / 2), y + sin(a) * (ringR + ringW / 2), stroke)
                e += cost
            }
        }
        // The button itself: the blaster's starburst, or the special's icon
        fill.color = if (pressed) colButtonPressed else colButton
        c.drawCircle(x, y, br, fill)
        stroke.color = colButtonInk; stroke.strokeWidth = r * 0.07f
        c.drawCircle(x, y, br, stroke)
        val icon = if (special) weaponIcon(h.weapon, Side.HUMAN) else null
        if (icon != null) {
            val half = (br * 0.66f).toInt()
            icon.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
            icon.alpha = if (empty) 90 else 255
            icon.draw(c)
            icon.alpha = 255
        } else {
            fill.color = colButtonInk
            if (locked) fill.alpha = 90
            c.save(); c.translate(x, y); c.scale(br * 0.5f, br * 0.5f); c.drawPath(burst, fill); c.restore()
            fill.alpha = 255
        }
        // Just fired: a cream pulse racing outwards
        val cd = if (special) h.specialCooldown else h.cooldown
        val since = cfg.cooldownOf(if (special) h.weapon else cfg.primary) - cd
        if (cd > 0 && since < SHOT_PULSE) {
            val k = (since / SHOT_PULSE).toFloat()
            stroke.color = colTagline; stroke.alpha = ((1 - k) * 255).toInt(); stroke.strokeWidth = r * 0.1f
            c.drawCircle(x, y, ringR + r * 0.1f + r * 0.35f * k, stroke)
            stroke.alpha = 255
        }
        // Blaster ready again after a lockout: the same pulse, slower
        if (!special && h.sinceReady < READY_FLASH) {
            val k = (h.sinceReady / READY_FLASH).toFloat()
            stroke.color = colTagline; stroke.alpha = ((1 - k) * 255).toInt(); stroke.strokeWidth = r * 0.12f
            c.drawCircle(x, y, ringR + r * 0.45f * k, stroke)
            stroke.alpha = 255
        }
        // A press that couldn't fire: an orange flash on the ring
        if (dud > 0) {
            stroke.color = colOverheat; stroke.alpha = (255 * dud / GameSession.DUD_FLASH).toInt(); stroke.strokeWidth = ringW * 1.3f
            c.drawCircle(x, y, ringR, stroke)
            stroke.alpha = 255
        }
        if ((locked || empty) && h.alive) {
            // RECHARGING / EMPTY on an ink plate across the button
            val word = if (empty) hudEmpty else hudRecharging
            text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.CENTER
            text.textSize = minOf(r * 0.3f, t.radius * 0.26f)
            val tw = text.measureText(word)
            rect.set(x - tw / 2 - r * 0.1f, y - text.textSize * 0.7f, x + tw / 2 + r * 0.1f, y + text.textSize * 0.7f)
            fill.color = ink; c.drawRoundRect(rect, r * 0.08f, r * 0.08f, fill)
            text.color = colOverheat
            c.drawText(word, x, y + text.textSize * 0.35f, text)
        }
        // Round start: say what the button does, to its left
        if (m.time < FIRE_HINT_TIME && m.outcome == Outcome.PLAYING) {
            val hint = if (special) {
                val i = WeaponKind.PICKABLE.indexOf(h.weapon)
                specialHint.format(if (i >= 0) nameHuman[i] else "", cfg.ammoOf(h.weapon))
            } else if (cfg.primary == WeaponKind.FUSE) fuseHint else fireHint
            val a = (255 * (1 - ((m.time - (FIRE_HINT_TIME - 1)).coerceAtLeast(0.0)))).toInt().coerceIn(0, 255)
            text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.RIGHT
            text.textSize = t.radius * 0.3f
            // FIRE's label goes above THRUST (FIRE has THRUST beside it); SPECIAL's to its left
            val tx = if (special) t.cx[b.ordinal] - ringR - t.radius * 0.25f else t.cx[TouchControls.Button.THRUST.ordinal] + t.radius
            val ty = if (special) y + text.textSize * 0.35f else t.cy[TouchControls.Button.THRUST.ordinal] - t.radius * 1.45f
            val tw = text.measureText(hint)
            rect.set(tx - tw - r * 0.15f, ty - text.textSize * 1.05f, tx + r * 0.15f, ty + text.textSize * 0.38f)
            if (plateCount < plates.size) { val p = plates[plateCount++]; p[0] = rect.left; p[1] = rect.top; p[2] = rect.right; p[3] = rect.bottom }
            fill.color = ink; fill.alpha = a * 200 / 255; c.drawRoundRect(rect, r * 0.1f, r * 0.1f, fill); fill.alpha = 255
            text.color = colTagline; text.alpha = a
            c.drawText(hint, tx, ty, text)
            text.alpha = 255
        }
    }

    companion object {
        /** Seconds after the round ends before the result screen (and tap-to-restart) appear. */
        const val OVERLAY_DELAY = 0.9

        /** Ships are drawn this much larger than their hit circle (a forgiving hitbox, and readable on a phone). */
        const val SPRITE_SCALE = 1.8
        val SHIP_ART = mapOf(
            "human_dart" to R.drawable.ship_human_dart, "human_courser" to R.drawable.ship_human_courser,
            "human_lancer" to R.drawable.ship_human_lancer, "human_bulwark" to R.drawable.ship_human_bulwark,
            "alien_sporeling" to R.drawable.ship_alien_sporeling, "alien_leechmaw" to R.drawable.ship_alien_leechmaw,
            "alien_blinker" to R.drawable.ship_alien_blinker, "alien_wailbell" to R.drawable.ship_alien_wailbell,
        )
        val SHIP_NAME = mapOf(
            "dart" to R.string.ship_dart, "courser" to R.string.ship_courser, "lancer" to R.string.ship_lancer,
            "bulwark" to R.string.ship_bulwark, "sporeling" to R.string.ship_sporeling, "leechmaw" to R.string.ship_leechmaw,
            "blinker" to R.string.ship_blinker, "wailbell" to R.string.ship_wailbell,
        )
        val SHIP_ROLE = mapOf(
            "dart" to R.string.role_dart, "courser" to R.string.role_courser, "lancer" to R.string.role_lancer,
            "bulwark" to R.string.role_bulwark, "sporeling" to R.string.role_sporeling, "leechmaw" to R.string.role_leechmaw,
            "blinker" to R.string.role_blinker, "wailbell" to R.string.role_wailbell,
        )
        /** Spawn-shield strokes in world units (9 px and 5 px at 1.2 px per unit). */
        const val SHIELD_INK = 7.5f
        const val SHIELD_LINE = 4.2f
        /** Alien blast rim (artist 1.13): truly uneven segments, sweeps and gaps in degrees (one fused seam). */
        val LUMP_SWEEPS = floatArrayOf(50f, 38f, 46f, 34f, 52f, 40f)
        val LUMP_GAPS = floatArrayOf(24f, 16f, 22f, -4f, 26f, 16f)
        val LUMP_RADII = floatArrayOf(1.04f, 0.95f, 1.01f, 0.97f, 1.05f, 0.93f)
        /** Minimap panel and rim opacity (0-255). */
        const val MINIMAP_PANEL_ALPHA = 105
        const val MINIMAP_EDGE_ALPHA = 150

        /** World units around the view still drawn (gravity rings and big planets reach in from off screen). */
        const val WORLD_MARGIN = 450.0
        /** Parallax: how much of the camera's motion each star layer follows (far, middle, near), and dot sizes. */
        val PARALLAX = floatArrayOf(0.15f, 0.35f, 0.6f)
        val STAR_SIZE = floatArrayOf(1.6f, 2.2f, 3.2f)
        const val STAR_TILE_W = 1800f
        const val STAR_TILE_H = 1000f
        /** Planets whose surface is within this many world units get a small edge marker when off screen. */
        const val NEAR_PLANET = 2400.0
        /** Seconds the energy bar flashes when the blaster is ready again after a lockout. */
        const val READY_FLASH = 0.45
        /** The FIRE button's pulse after a shot (s). */
        const val SHOT_PULSE = 0.18
        /** How long a round shows which weapon FIRE uses (s; the last second fades). */
        const val FIRE_HINT_TIME = 3.0
        /** Opacity of the blast's colour wash over its reach (0-1). */
        const val BLAST_WASH = 0.16f
        /** Blast rims: ticks on the human ring, uneven segments on the alien one. */
        const val BLAST_TICKS = 8
        const val BLAST_LUMPS = 6
        /** Edge markers are kept this fraction of the half UI unit ([MenuLayout.uiHeight]; the half-height on phones) away from the top and bottom edges. */
        const val MARKER_INSET_Y = 0.65
        /** Pick card: the special line's and hull pips' heights (fractions of the card), below two role lines. */
        const val CARD_SPECIAL_Y = 0.685f
        const val CARD_PIPS_Y = 0.73f
        /** The same without on-screen buttons: just below the HUD (HUD_BOTTOM 0.2 H = 0.4 of the half height). */
        const val MARKER_INSET_Y_FREE = 0.48
    }
}
