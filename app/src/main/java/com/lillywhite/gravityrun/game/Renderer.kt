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
class Renderer(private val context: Context) {
    private fun col(id: Int) = context.getColor(id)
    private fun str(id: Int) = context.getString(id)
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val ink = col(R.color.ink)
    private val spaceBg = col(R.color.space_bg)
    private val shipHuman: Drawable = context.getDrawable(R.drawable.ship_human)!!.mutate()
    private val shipAlien: Drawable = context.getDrawable(R.drawable.ship_alien)!!.mutate()
    /** Fleet ship types: art `ship_<side>_<id>`, name `ship_<id>`, role `role_<id>` (falls back to the side's ship). */
    private val cfg0 = Config()
    private fun res(type: String, name: String) = context.resources.getIdentifier(name, type, context.packageName)
    private fun typeArt(t: ShipType): Drawable {
        val id = res("drawable", "ship_" + t.side.name.lowercase() + "_" + t.id)
        return if (id != 0) context.getDrawable(id)!!.mutate() else (if (t.side == Side.HUMAN) context.getDrawable(R.drawable.ship_human) else context.getDrawable(R.drawable.ship_alien))!!.mutate()
    }
    private fun typeStr(prefix: String, t: ShipType): String = res("string", prefix + t.id).let { if (it != 0) str(it) else t.id.uppercase() }
    private val allTypes = cfg0.humanFleet + cfg0.alienFleet
    private val artOf = HashMap<String, Drawable>().apply { for (t in allTypes) put(t.side.name + t.id, typeArt(t)) }
    /** A second copy of each ship's art for the menus (the world copy's alpha blinks on hits). */
    private val menuArtOf = HashMap<String, Drawable>().apply { for (t in allTypes) put(t.side.name + t.id, typeArt(t)) }
    private val nameOf = HashMap<String, String>().apply { for (t in allTypes) put(t.side.name + t.id, typeStr("ship_", t)) }
    private val roleOf = HashMap<String, String>().apply { for (t in allTypes) put(t.side.name + t.id, typeStr("role_", t)) }
    private fun shipArt(s: Ship): Drawable = s.type?.let { artOf[it.side.name + it.id] } ?: if (s.side == Side.HUMAN) shipHuman else shipAlien
    private fun shipName(t: ShipType?, side: Side): String = t?.let { nameOf[it.side.name + it.id] } ?: if (side == Side.HUMAN) hudHuman else hudAlien

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val starPaint = Paint().apply { strokeCap = Paint.Cap.ROUND }
    private val condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    /** Display lettering: the bundled OFL "Bangers" (licence in assets/fonts/OFL-Bangers.txt; CEO OK 2026-12-22). */
    private val black: Typeface = try {
        Typeface.createFromAsset(context.assets, "fonts/Bangers-Regular.ttf")
    } catch (e: RuntimeException) {
        Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = condensed; letterSpacing = 0.05f }

    private val hudHuman = str(R.string.hud_human)
    private val hudAlien = str(R.string.hud_alien)
    private val hudRecharging = str(R.string.hud_recharging)
    private val fireHint = str(R.string.hud_fire_hint)
    private val fuseHint = str(R.string.hud_fuse_hint)
    private val specialHint = str(R.string.hud_special_hint)
    private val colSpecial = col(R.color.special_ammo)

    // M3 weapons: icons, names, descriptions and pick-screen labels, indexed by WeaponKind.PICKABLE order
    private val pickable = WeaponKind.PICKABLE
    private fun icon(id: Int): Drawable = context.getDrawable(id)!!.mutate()
    private val iconHuman = arrayOf(icon(R.drawable.weapon_human_glue), icon(R.drawable.weapon_human_seeker), icon(R.drawable.weapon_human_beam), icon(R.drawable.weapon_human_burst))
    private val iconAlien = arrayOf(icon(R.drawable.weapon_alien_glue), icon(R.drawable.weapon_alien_seeker), icon(R.drawable.weapon_alien_beam), icon(R.drawable.weapon_alien_burst))
    private val nameHuman = arrayOf(str(R.string.weapon_human_glue), str(R.string.weapon_human_seeker), str(R.string.weapon_human_beam), str(R.string.weapon_human_burst))
    private val nameAlien = arrayOf(str(R.string.weapon_alien_glue), str(R.string.weapon_alien_seeker), str(R.string.weapon_alien_beam), str(R.string.weapon_alien_burst))
    private val weaponDesc = arrayOf(str(R.string.weapon_desc_glue), str(R.string.weapon_desc_seeker), str(R.string.weapon_desc_beam), str(R.string.weapon_desc_burst))
        .mapIndexed { i, d -> d + " " + str(R.string.pick_ammo).format(Config().ammoOf(WeaponKind.PICKABLE[i])) }
        .toTypedArray()
    private val hudEmpty = str(R.string.hud_empty)
    private val pickYourShip = str(R.string.pick_your_ship)
    private val pickLost = str(R.string.pick_lost)
    private val pickLaunch = str(R.string.pick_launch)
    private val pickCounter = str(R.string.pick_counter)
    /** Word-wrapped descriptions, cached per text and width (built on first draw, not per frame). */
    private val wrapped = HashMap<String, List<String>>()
    private val resultWin = str(R.string.result_win)
    private val resultLose = str(R.string.result_lose)
    private val resultDraw = str(R.string.result_draw)
    private val resultRestart = str(R.string.result_restart)
    private val boutWon = str(R.string.bout_won)
    private val boutLost = str(R.string.bout_lost)
    private val boutDraw = str(R.string.bout_draw)
    private val boutNext = str(R.string.bout_next)
    private val matchWin = str(R.string.match_win)
    private val matchLose = str(R.string.match_lose)
    private val matchDraw = str(R.string.match_draw)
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
    private val colGlue = intArrayOf(col(R.color.glue_human_1), col(R.color.glue_human_2), col(R.color.glue_alien_1), col(R.color.glue_alien_2))
    private val colSeekerBody = intArrayOf(col(R.color.seeker_human_body), col(R.color.seeker_alien_body))
    private val colSeekerGlow = intArrayOf(col(R.color.seeker_human_glow), col(R.color.seeker_alien_glow))
    private val colBeamCore = intArrayOf(col(R.color.beam_human_core), col(R.color.beam_alien_core))
    private val colBeamGlow = intArrayOf(col(R.color.beam_human_glow), col(R.color.beam_alien_glow))
    private val colBurst = intArrayOf(col(R.color.burst_human), col(R.color.burst_alien))
    private val colGum = col(R.color.gum_overlay)
    private val colCounter = col(R.color.counter_badge)
    private val colOverheat = col(R.color.energy_overheat)
    private val colOverheatDim = col(R.color.energy_overheat_dim)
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
    /** Scratch path for per-frame weapon shapes (alien wobble edges). */
    private val fx = Path()
    private val burst = Path()
    private val popHuman = Path()
    private val popAlien = Path()
    private val arrowHead = Path()
    private val arc = RectF()
    private val rect = RectF()
    private val copies = DoubleArray(8)
    private val marker = DoubleArray(3)

    // Parallax starfield: three seeded layers, each a tile of STAR_TILE_W x STAR_TILE_H view units repeated
    // across the screen and scrolled at a fraction of the camera's motion (far layers move least)
    private val starLayers: Array<FloatArray>

    /** Distance labels "0.1k".."9.9k" (world units / 1000), made once so markers don't build strings per frame. */
    private val distLabels = Array(100) { String.format(java.util.Locale.US, "%.1fk", it / 10.0) }
    private val colMapPlanet = IntArray(PlanetLook.values().size)

    private var scale = 1f
    /** The HUD and view size unit for this frame ([MenuLayout.uiHeight]). */
    private var ui = 1f

    /** Tests: when on, every menu string that runs outside its card, pill or the screen is recorded in [overflows]. */
    var checkFit = false
    val overflows = LinkedHashSet<String>()
    private var frameW = 0f
    private var hudLayout: MenuLayout? = null
    /** Hint plates drawn this frame (left, top, right, bottom); edge markers slide clear of them. */
    private val plates = Array(2) { FloatArray(4) }
    private var plateCount = 0

    /** Lowers the text size until [s] fits [maxW] (never below 12 dp, the bible's floor; [fit] reports the rest). */
    private fun shrinkToFit(s: String, maxW: Float) {
        while (text.textSize > dp(12f) && text.measureText(s) > maxW) text.textSize = maxOf(dp(12f), text.textSize * 0.95f)
    }

    /** Records [s] (drawn at [x] with the text paint's current size and alignment) if it leaves [left]..[right]. */
    private fun fit(s: String, x: Float, left: Float, right: Float) {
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

    private fun drawStarfield(c: Canvas, cam: Camera, width: Int, height: Int) {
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

    private fun posMod(v: Double, m: Double) = v - m * kotlin.math.floor(v / m)

    /** Edge-of-screen arrows: a big one (with distance) for the CPU ship, small ones for nearby planets. */
    private fun drawMarkers(c: Canvas, m: Match, cam: Camera, width: Int, height: Int, t: TouchControls?, lay: MenuLayout?) {
        val hw = width / 2.0
        val hh = height / 2.0
        val insetX = dp(34f).toDouble()
        // Markers stay in the band between the HUD/minimap at the top and the flight buttons at the bottom;
        // with no on-screen buttons (desktop keyboard / pad play) they only need to clear the HUD
        val insetY = ui / 2.0 * (if (t == null) MARKER_INSET_Y_FREE else MARKER_INSET_Y) // (UI units: HUD and buttons)
        for (i in m.arena.planets.indices) {
            val p = m.arena.planets[i]
            val dx = cam.offsetX(m.physics.planetX(i))
            val dy = cam.offsetY(m.physics.planetY(i))
            val surface = sqrt(dx * dx + dy * dy) - p.radius
            val r = p.radius * scale
            if (surface > NEAR_PLANET) continue
            if (!edgeMarker(dx * scale, dy * scale, hw + r, hh + r, insetX, insetY, marker)) continue
            clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(8f), dp(11f), width, height)
            arrow(c, markerAt[0], markerAt[1], marker[2], dp(8f), colMapPlanet[p.look.ordinal])
            distance(c, surface, markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f))
        }
        val a = m.alien
        if (!a.alive) return
        val dx = cam.offsetX(a.x)
        val dy = cam.offsetY(a.y)
        val pad = m.cfg.shipRadius * scale
        if (!edgeMarker(dx * scale, dy * scale, hw + pad, hh + pad, insetX, insetY, marker)) return
        clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(15f), dp(14f), width, height)
        val x = markerAt[0]
        val y = markerAt[1]
        arrow(c, x, y, marker[2], dp(15f), colHudAlien)
        distance(c, sqrt(dx * dx + dy * dy), x, y, marker[2], dp(15f), dp(14f))
    }

    private val markerAt = FloatArray(2)

    /** Where an edge marker goes once slid clear of the buttons and the pause button (into [markerAt]). */
    private fun clear(t: TouchControls?, lay: MenuLayout?, x: Float, y: Float, angle: Double, size: Float, textSize: Float, width: Int, height: Int) {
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

    private fun onRect(p: FloatArray, x: Float, y: Float, reach: Float): Boolean {
        val nx = x.coerceIn(p[0], p[2]); val ny = y.coerceIn(p[1], p[3])
        val dx = x - nx; val dy = y - ny
        return dx * dx + dy * dy < reach * reach
    }

    /** True if a disc at (x, y) of radius [reach] touches one of this frame's hint plates. */
    private fun onPlate(x: Float, y: Float, reach: Float): Boolean {
        for (i in 0 until plateCount) if (onRect(plates[i], x, y, reach)) return true
        return false
    }

    /** A pulp arrowhead with an ink outline, pointing along [angle]. */
    private fun arrow(c: Canvas, x: Float, y: Float, angle: Double, size: Float, color: Int) {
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
    private fun distance(c: Canvas, d: Double, x: Float, y: Float, angle: Double, size: Float, textSize: Float) {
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
    private fun drawMinimap(c: Canvas, m: Match, cam: Camera, lay: MenuLayout, width: Int, height: Int) {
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

    private fun drawShots(c: Canvas, m: Match) {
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
    private fun drawFuse(c: Canvas, s: Shot, m: Match) {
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
    private val fuseDash = android.graphics.DashPathEffect(floatArrayOf(14f, 12f), 0f)

    /** Fuse blasts: a hot flash filling the blast, then an expanding ring in the owner's shot colour, ink-edged. */
    private fun drawBlasts(c: Canvas, m: Match) {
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
            stroke.color = ink; stroke.strokeWidth = 12f * (1f - f) + 4f; stroke.alpha = a
            c.drawCircle(x, y, r, stroke)
            stroke.color = if (m.blastOwner[i] == Side.HUMAN) colHumanShot else colAlienShot
            stroke.strokeWidth = 7f * (1f - f) + 2f; stroke.alpha = a
            c.drawCircle(x, y, r, stroke)
            stroke.alpha = 255
        }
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

    /** Glue: a tar ball with a glossy highlight (human) or a violet spore with acid flecks (alien), ink-outlined. */
    private fun drawGlue(c: Canvas, s: Shot, r: Float) {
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

    private var glueTime = 0f

    private fun gobPath(x: Float, y: Float, r: Float, p: Float) {
        fx.rewind()
        for (i in 0..36) {
            val a = i * (2 * PI / 36).toFloat()
            val rr = r * (1f + 0.22f * cos(3 * a + p) + 0.08f * cos(5 * a))
            if (i == 0) fx.moveTo(x + rr * cos(a), y + rr * sin(a)) else fx.lineTo(x + rr * cos(a), y + rr * sin(a))
        }
        fx.close()
    }

    /** Seeker: a nose-first body with a flickering glow tail (human: finned dart; alien: segmented larva). */
    private fun drawSeeker(c: Canvas, s: Shot, m: Match) {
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
    private fun drawBeams(c: Canvas, m: Match) {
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
    private fun alienBeam(c: Canvas, m: Match, x0: Float, y0: Float, x1: Float, y1: Float, hx: Float, hy: Float, a: Float) {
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
    private fun drawBursts(c: Canvas, m: Match) {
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

    private fun drawShip(c: Canvas, m: Match, s: Ship, art: Drawable) {
        if (!s.alive) return // its explosion is in the particles
        // Bible: the hit ship blinks to 40% alpha twice in 0.2 s
        val blink = s.sinceHit < 0.2 && (s.sinceHit * 20).toInt() % 2 == 0
        art.alpha = if (blink) 102 else 255
        shipAt(c, m, s, art, s.x.toFloat(), s.y.toFloat())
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
    private fun outlined(c: Canvas, s: String, x: Float, y: Float) {
        val col = text.color
        text.color = ink
        text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = dp(1.5f) * 2
        c.drawText(s, x, y, text)
        text.style = Paint.Style.FILL
        text.color = col
        c.drawText(s, x, y, text)
    }

    private val ammoTexts = Array(16) { "×$it" }
    private fun ammoText(n: Int) = if (n in ammoTexts.indices) ammoTexts[n] else "×$n"

    private fun weaponIcon(k: WeaponKind, side: Side): Drawable? {
        val i = pickable.indexOf(k)
        if (i < 0) return null
        return (if (side == Side.HUMAN) iconHuman else iconAlien)[i]
    }

    /**
     * Fleet pick screen (M4): the alien's ship for this bout revealed at the top (art, name, special, hull), the
     * player's four ships below. Lost ships are greyed and stamped LOST; a carried-over winner shows its hull and
     * clip as left and is the only one that can fly; the ship whose special beats the alien's gets COUNTER!.
     */
    private fun drawPick(c: Canvas, s: GameSession, lay: MenuLayout) {
        val h = lay.frameH
        val w = lay.width.toFloat()
        val b = s.battle
        val foe = b.alienShip
        label(c, context.getString(R.string.pick_alien_sends, b.bout + 1), w / 2, lay.pickHeaderY, h * 0.04f, colTagline)
        val ac = lay.alienCard
        card(c, ac, colHudAlien, selected = false)
        val ch = ac[3] - ac[1]
        if (foe != null) {
            val key = foe.type.side.name + foe.type.id
            val isz = ch * 0.84f
            val icx = ac[0] + ch * 0.12f + isz / 2
            val icy = (ac[1] + ac[3]) / 2
            shipIcon(c, menuArtOf[key]!!, icx, icy, isz, faceLeft = true)
            val tx = ac[0] + ch * 0.24f + isz
            text.typeface = black; text.textSkewX = -0.12f; text.textAlign = Paint.Align.LEFT
            text.textSize = ch * 0.27f; text.color = colHudAlien
            val acRight = ac[2] - dp(6f)
            shrinkToFit(nameOf[key]!!, acRight - tx)
            fit(nameOf[key]!!, tx, tx, acRight)
            c.drawText(nameOf[key]!!, tx, ac[1] + ch * 0.34f, text)
            text.typeface = condensed; text.textSkewX = 0f
            text.textSize = ch * 0.15f; text.color = colHudText
            shrinkToFit(roleOf[key]!!, acRight - tx)
            fit(roleOf[key]!!, tx, tx, acRight)
            c.drawText(roleOf[key]!!, tx, ac[1] + ch * 0.55f, text)
            val ai = pickable.indexOf(foe.type.special)
            text.color = colHudAlien
            val spec = context.getString(R.string.pick_special, nameAlien[ai], s.match.cfg.ammoOf(foe.type.special) - foe.ammoUsed)
            shrinkToFit(spec, acRight - tx)
            fit(spec, tx, tx, acRight)
            c.drawText(spec, tx, ac[1] + ch * 0.74f, text)
            pips(c, foe.hull, foe.type.profile.hull, ac[2] - ch * 0.12f, ac[1] + ch * 0.8f, ch * 0.12f, colHudAlien, rightToLeft = true)
        }
        text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.RIGHT
        text.textSize = ch * 0.13f; text.color = colHudAlien
        c.drawText(context.getString(R.string.pick_fleet_left, b.alien.remaining().size, b.alien.ships.size), ac[2] - ch * 0.12f, ac[1] + ch * 0.25f, text)

        val carried = b.humanShip
        val header = if (carried != null) context.getString(R.string.pick_fights_on, nameOf[carried.type.side.name + carried.type.id]) else pickYourShip
        label(c, header, w / 2, lay.pickLabelY, h * 0.04f, colTagline)
        for (i in 0 until minOf(4, b.human.ships.size)) {
            val f = b.human.ships[i]
            val key = f.type.side.name + f.type.id
            val r = lay.cards[i]
            val sel = f === s.humanChoice && f.alive
            val usable = f.alive && (carried == null || carried === f)
            card(c, r, if (usable) colHudHuman else colHullEmpty, selected = sel)
            val cw = r[2] - r[0]
            val cardH = r[3] - r[1]
            val cx = (r[0] + r[2]) / 2
            // Benched (alive, waiting behind a carried-over winner) reads half-lit; LOST is dim all over (bible 1.8)
            val dim = if (usable) 255 else if (f.alive) 150 else 90
            val art = menuArtOf[key]!!
            art.alpha = dim
            shipIcon(c, art, cx, r[1] + cardH * 0.20f, cardH * 0.36f, faceLeft = false)
            art.alpha = 255
            text.typeface = black; text.textSkewX = -0.12f; text.textAlign = Paint.Align.CENTER
            text.textSize = cardH * 0.085f
            text.color = if (sel) colMenuSelected else colHudHuman
            text.alpha = dim
            val inL = r[0] + dp(6f)
            val inR = r[2] - dp(6f)
            fit(nameOf[key]!!, cx, inL, inR)
            c.drawText(nameOf[key]!!, cx, r[1] + cardH * 0.45f, text)
            text.typeface = condensed; text.textSkewX = 0f
            text.textSize = cardH * 0.056f; text.color = colHudText; text.alpha = dim
            var y = r[1] + cardH * 0.525f
            val roleLines = wrap(roleOf[key]!!, cw * 0.9f)
            // two role lines are reserved, so every card's special line sits at the same height (bible 1.10)
            if (checkFit && roleLines.size > 2) overflows.add("${roleOf[key]} wraps to ${roleLines.size} lines")
            for (line in roleLines) { fit(line, cx, inL, inR); c.drawText(line, cx, y, text); y += text.textSize * 1.12f }
            if (checkFit && y - text.textSize * 1.12f + text.textSize * 0.25f > r[1] + cardH * CARD_SPECIAL_Y - text.textSize * 0.8f)
                overflows.add("${roleOf[key]} runs into the special line")
            val wi = pickable.indexOf(f.type.special)
            val isz = (cardH * 0.075f).toInt()
            text.textSize = cardH * 0.056f; text.color = colHudHuman
            val special = nameHuman[wi] + " ×" + (s.match.cfg.ammoOf(f.type.special) - f.ammoUsed)
            val sw = text.measureText(special)
            val il = (cx - (sw + isz * 1.2f) / 2).toInt()
            val iy = (r[1] + cardH * CARD_SPECIAL_Y - isz * 0.8f).toInt()
            iconHuman[wi].alpha = dim
            iconHuman[wi].setBounds(il, iy, il + isz, iy + isz); iconHuman[wi].draw(c)
            iconHuman[wi].alpha = 255
            text.textAlign = Paint.Align.LEFT; text.alpha = dim
            if (checkFit && (il < inL || il + isz * 1.2f + sw > inR)) overflows.add("$special (card ${f.type.id})")
            c.drawText(special, il + isz * 1.2f, r[1] + cardH * CARD_SPECIAL_Y, text)
            text.textAlign = Paint.Align.CENTER
            val ph = cardH * 0.055f
            val pw = f.type.profile.hull * ph * 0.8f - ph * 0.2f
            if (f.alive) pips(c, f.hull, f.type.profile.hull, cx - pw / 2, r[1] + cardH * CARD_PIPS_Y, ph, colHudHuman, rightToLeft = false)
            else pips(c, 0, f.type.profile.hull, cx - pw / 2, r[1] + cardH * CARD_PIPS_Y, ph, colHudHuman, rightToLeft = false)
            text.typeface = condensed; text.textSize = cardH * 0.052f
            if (foe != null) {
                strongWeak(f.type.special)?.let { (strong, weak) ->
                    fit(strong, cx, inL, inR); fit(weak, cx, inL, inR)
                    text.color = colWin; text.alpha = dim; c.drawText(strong, cx, r[1] + cardH * 0.86f, text)
                    text.color = colLose; text.alpha = dim; c.drawText(weak, cx, r[1] + cardH * 0.94f, text)
                }
                text.alpha = 255
                if (usable && Counters.strongVs(f.type.special) == foe.type.special) {
                    // Anchored inside its card: right edge 6 dp in, poking 0.4 of its height above (bible 1.10)
                    val bs = cardH * 0.08f
                    text.typeface = black; text.textSize = bs
                    val half = text.measureText(pickCounter) / 2 + bs * 0.5f
                    text.typeface = condensed
                    badge(c, r[2] - dp(6f) - half, r[1] + bs * 0.23f, bs)
                }
            }
            text.alpha = 255
            if (!f.alive) stamp(c, pickLost, cx, r[1] + cardH * 0.25f, cardH * 0.12f)
        }
        pill(c, lay.lockIn, pickLaunch, selected = true, big = true)
    }

    /** "STRONG vs <alien ship>" / "WEAK vs <alien ship>" for a human special, by the alien ship carrying the matching special. */
    private fun strongWeak(k: WeaponKind): Pair<String, String>? {
        val strong = Counters.strongVs(k) ?: return null
        val weak = Counters.weakVs(k) ?: return null
        fun alienNamed(w: WeaponKind) = cfg0.alienFleet.firstOrNull { it.special == w }?.let { nameOf[it.side.name + it.id] } ?: ""
        val key = k.name
        return strongWeakCache.getOrPut(key) {
            context.getString(R.string.pick_strong, alienNamed(strong)) to context.getString(R.string.pick_weak, alienNamed(weak))
        }
    }
    private val strongWeakCache = HashMap<String, Pair<String, String>>()

    /** A ship's art centred at (x, y) in a box [size] wide, nose right (human) or left (alien, facing the player). */
    private fun shipIcon(c: Canvas, art: Drawable, x: Float, y: Float, size: Float, faceLeft: Boolean) {
        c.save()
        c.translate(x, y)
        if (faceLeft) c.rotate(180f)
        val half = (size / 2).toInt()
        art.setBounds(-half, -half, half, half)
        art.draw(c)
        c.restore()
    }

    /** A tilted ink-and-red rubber stamp over a card (LOST). */
    private fun stamp(c: Canvas, word: String, x: Float, y: Float, size: Float) {
        c.save()
        c.translate(x, y)
        c.rotate(-12f)
        text.typeface = black; text.textSkewX = -0.1f; text.textAlign = Paint.Align.CENTER; text.textSize = size
        val tw = text.measureText(word)
        rect.set(-tw / 2 - size * 0.4f, -size * 0.85f, tw / 2 + size * 0.4f, size * 0.35f)
        fill.color = ink; c.drawRoundRect(rect, size * 0.2f, size * 0.2f, fill)
        stroke.color = colLose; stroke.strokeWidth = dp(3f); c.drawRoundRect(rect, size * 0.2f, size * 0.2f, stroke)
        text.color = colLose; c.drawText(word, 0f, 0f, text)
        text.typeface = condensed; text.textSkewX = 0f
        c.restore()
    }

    /** A pick-screen card: panel fill, ink outline, a side-coloured inner rule; selected = yellow outline + shadow. */
    private fun card(c: Canvas, r: FloatArray, accent: Int, selected: Boolean) {
        val corner = dp(12f)
        if (selected) {
            val off = dp(6f)
            rect.set(r[0] + off, r[1] + off, r[2] + off, r[3] + off)
            fill.color = ink; c.drawRoundRect(rect, corner, corner, fill)
        }
        rect.set(r[0], r[1], r[2], r[3])
        fill.color = colPanel; c.drawRoundRect(rect, corner, corner, fill)
        stroke.color = ink; stroke.strokeWidth = dp(4f); c.drawRoundRect(rect, corner, corner, stroke)
        rect.inset(dp(4f), dp(4f))
        stroke.color = if (selected) colMenuSelected else accent
        stroke.strokeWidth = dp(if (selected) 4f else 2f)
        c.drawRoundRect(rect, corner, corner, stroke)
    }

    private fun badge(c: Canvas, x: Float, y: Float, size: Float) {
        c.save()
        c.translate(x, y)
        c.rotate(8f)
        text.typeface = black; text.textSkewX = -0.15f; text.textAlign = Paint.Align.CENTER; text.textSize = size
        val tw = text.measureText(pickCounter)
        rect.set(-tw / 2 - size * 0.5f, -size * 0.75f, tw / 2 + size * 0.5f, size * 0.55f)
        fill.color = ink; c.drawRoundRect(rect.left + dp(3f), rect.top + dp(3f), rect.right + dp(3f), rect.bottom + dp(3f), size * 0.3f, size * 0.3f, fill)
        fill.color = colCounter; c.drawRoundRect(rect, size * 0.3f, size * 0.3f, fill)
        stroke.color = ink; stroke.strokeWidth = dp(2.5f); c.drawRoundRect(rect, size * 0.3f, size * 0.3f, stroke)
        text.color = ink; c.drawText(pickCounter, 0f, size * 0.32f, text)
        text.typeface = condensed; text.textSkewX = 0f
        c.restore()
    }

    /** Greedy word wrap with the current text paint; cached by text and width. */
    private fun wrap(s: String, maxW: Float): List<String> {
        val key = s + "|" + maxW.toInt() + "|" + text.textSize.toInt()
        wrapped[key]?.let { return it }
        val out = ArrayList<String>()
        var line = ""
        for (word in s.split(' ')) {
            val tryLine = if (line.isEmpty()) word else "$line $word"
            if (text.measureText(tryLine) <= maxW || line.isEmpty()) line = tryLine else { out += line; line = word }
        }
        if (line.isNotEmpty()) out += line
        wrapped[key] = out
        return out
    }

    /**
     * Weapon-energy bars (our own "blaster battery"): a segmented gauge, one notch per shot's worth. Ready =
     * the side's shot colour; locked out = hot orange with ink hazard stripes, blinking, plus RECHARGING by
     * the player's bar; back from a lockout = a short cream flash around the bar.
     */
    private fun drawEnergy(c: Canvas, m: Match, lay: MenuLayout) {
        energyBar(c, m, m.human, lay.playerBar, colHumanShot, big = true)
        energyBar(c, m, m.alien, lay.cpuBar, colAlienShot, big = false)
    }

    private fun energyBar(c: Canvas, m: Match, s: Ship, r: FloatArray, ready: Int, big: Boolean) {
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

    private fun pips(c: Canvas, hull: Int, max: Int, x0: Float, y: Float, h: Float, color: Int, rightToLeft: Boolean) {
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

    private fun drawButtons(c: Canvas, t: TouchControls, s: GameSession) {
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
    private fun actionButton(c: Canvas, t: TouchControls, s: GameSession, b: TouchControls.Button) {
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

    /** Bout result (BOUT WON / SHIP LOST / BOTH DESTROYED), or the match result once a fleet is gone, plus fleets left. */
    private fun drawResult(c: Canvas, s: GameSession, width: Int, height: Int) {
        val m = s.match
        val b = s.battle
        val fh = minOf(height.toFloat(), width * MenuLayout.FRAME_ASPECT) // the menus' centred band (portrait)
        val top = (height - fh) / 2
        fill.color = colScrim
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val over = b.bout > 0 && b.outcome != Outcome.PLAYING
        val outcome = if (over) b.outcome else m.outcome
        val headline: String
        val color: Int
        when (outcome) {
            Outcome.HUMAN_WINS -> { headline = if (over) matchWin else if (b.bout > 0) boutWon else resultWin; color = colWin }
            Outcome.ALIEN_WINS -> { headline = if (over) matchLose else if (b.bout > 0) boutLost else resultLose; color = colLose }
            else -> { headline = if (over) matchDraw else if (b.bout > 0) boutDraw else resultDraw; color = colHudText }
        }
        titleText(c, headline, width / 2f, top + fh * 0.45f, fh * (if (over) 0.13f else 0.15f), color)
        text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.CENTER
        if (b.bout > 0) {
            // Both fleets at a glance: human ships nose right left of centre, alien ships facing them; lost ships
            // dim with a red slash (bible 1.8)
            val box = dp(40f)
            val gap = dp(8f)
            val ry = top + fh * 0.545f
            for ((side, fleet) in listOf(Side.HUMAN to b.human, Side.ALIEN to b.alien)) {
                for ((i, f) in fleet.ships.withIndex()) {
                    val k = if (side == Side.HUMAN) fleet.ships.size - 1 - i else i
                    val off = dp(24f) + box / 2 + k * (box + gap)
                    val x = if (side == Side.HUMAN) width / 2f - off else width / 2f + off
                    val art = menuArtOf[f.type.side.name + f.type.id]!!
                    art.alpha = if (f.alive) 255 else 90
                    shipIcon(c, art, x, ry, box, faceLeft = side == Side.ALIEN)
                    art.alpha = 255
                    if (!f.alive) {
                        stroke.color = colLose; stroke.strokeWidth = dp(3f)
                        c.drawLine(x - box * 0.4f, ry + box * 0.4f, x + box * 0.4f, ry - box * 0.4f, stroke)
                    }
                }
            }
            text.textSize = fh * 0.045f
            text.color = colTagline
            c.drawText(context.getString(R.string.bout_fleets, b.human.remaining().size, b.alien.remaining().size), width / 2f, top + fh * 0.635f, text)
        }
        text.textSize = fh * 0.055f
        text.color = colHudText
        c.drawText(if (b.bout > 0 && !over) boutNext else resultRestart, width / 2f, top + fh * (if (b.bout > 0) 0.72f else 0.66f), text)
    }

    /** Pulp title lettering: ink offset shadow, ink outline, then the fill (bible "Screens"). */
    private fun titleText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        text.typeface = black
        text.textSkewX = -0.2f
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        text.color = colTitleShadow
        c.drawText(s, x + dp(6f), y + dp(6f), text)
        text.color = ink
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
        fit(s, x, 0f, frameW)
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
            fit(s, cx, r[0] + radius * 0.4f, r[2] - radius * 0.4f)
            c.drawText(s, cx, r[1] + h * 0.7f, text)
            text.textSkewX = 0f; text.typeface = condensed
        } else {
            label(c, s, cx, r[1] + h * 0.66f, h * 0.45f, if (selected) colMenuTextSelected else colMenuText)
            fit(s, cx, r[0] + radius * 0.4f, r[2] - radius * 0.4f)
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
        val h = lay.frameH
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
        titleText(c, pauseHeader, (p[0] + p[2]) / 2, lay.panelHeaderY, lay.frameH * 0.08f, colTitle)
        pill(c, lay.resume, pauseResume, selected = true, big = false)
        pill(c, lay.quit, pauseQuit, selected = false, big = false)
        soundToggle(c, lay.panelSoundX, lay.panelSoundY, lay.soundR, s.settings.sound)
    }

    companion object {
        /** Seconds after the round ends before the result screen (and tap-to-restart) appear. */
        const val OVERLAY_DELAY = 0.9

        /** Ships are drawn this much larger than their hit circle (a forgiving hitbox, and readable on a phone). */
        const val SPRITE_SCALE = 1.8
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
        /** Edge markers are kept this fraction of the half UI unit ([MenuLayout.uiHeight]; the half-height on phones) away from the top and bottom edges. */
        const val MARKER_INSET_Y = 0.65
        /** Pick card: the special line's and hull pips' heights (fractions of the card), below two role lines. */
        const val CARD_SPECIAL_Y = 0.685f
        const val CARD_PIPS_Y = 0.73f
        /** The same without on-screen buttons: just below the HUD (HUD_BOTTOM 0.2 H = 0.4 of the half height). */
        const val MARKER_INSET_Y_FREE = 0.48
    }
}
