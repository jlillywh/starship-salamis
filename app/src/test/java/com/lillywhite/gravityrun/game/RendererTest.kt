package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.shotAlpha
import com.lillywhite.gravityrun.core.WeaponKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders real frames with Android's graphics on the JVM: every screen must draw. With GR_PREVIEW=1 it
 * also saves previews/latest.png (mid-duel with an explosion), previews/title.png, previews/pause.png and
 * app/build/gallery/ (result, wrap, both explosions).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xxhdpi")
class RendererTest {
    private val w = 2400
    private val h = 1080
    private val save = System.getenv("GR_PREVIEW") != null
    private val app = File(System.getProperty("user.dir")!!).let { if (it.name == "app") it else File(it, "app") }
    private val root = app.parentFile!!
    private val renderer by lazy { Renderer(RuntimeEnvironment.getApplication()) }
    private val input = TouchControls().apply { layout(w, h) }

    private fun session() = GameSession(seed = 4, arenas = Arenas.all()).apply {
        layout = MenuLayout(w, h, RuntimeEnvironment.getApplication().resources.displayMetrics.density)
    }

    private fun frame(s: GameSession, file: File?): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        renderer.render(Canvas(bmp), s, w, h, input)
        if (file != null && save) {
            file.parentFile?.mkdirs()
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bmp
    }

    /** Pixels per world unit at the camera's current (speed) zoom, as the renderer draws it. */
    private fun scale(s: GameSession) = (h / (s.match.cfg.viewHeight * s.camera.zoom)).toFloat()
    private val spaceBg by lazy { RuntimeEnvironment.getApplication().getColor(com.lillywhite.gravityrun.R.color.space_bg) }
    /** Screen position of a world point through the session's camera (no shake). */
    private fun sx(s: GameSession, x: Double) = (w / 2 + s.camera.offsetX(x) * scale(s)).toInt()
    private fun sy(s: GameSession, y: Double) = (h / 2 + s.camera.offsetY(y) * scale(s)).toInt()

    private fun play(s: GameSession, seconds: Double) = repeat((seconds / s.match.cfg.dt).toInt()) { s.tick(input) }

    /** The sun's warm disc is fully clear of the title menu band on screen (artist 1.14). */
    private fun sunClear(s: GameSession): Boolean {
        val m = s.match
        val i = m.arena.planets.indexOfFirst { it.look == com.lillywhite.gravityrun.core.PlanetLook.SUN }
        if (i < 0) return true
        val x = sx(s, m.physics.planetX(i)); val y = sy(s, m.physics.planetY(i))
        val r = m.arena.planets[i].radius * GameSession.SUN_DISC * scale(s)
        val b = s.layout!!.titleBand
        return x + r <= b[0] || x - r >= b[2] || y + r <= b[1] || y - r >= b[3]
    }

    /** Plays the attract duel on until a frame with the sun clear, so stills don't catch the camera mid-slide. */
    private fun waitForSunClear(s: GameSession) {
        var waited = 0.0
        while (!sunClear(s) && waited < 20.0) { play(s, 0.1); waited += 0.1 }
        assertTrue("a title frame with the sun clear of the menu within 20 s", sunClear(s))
    }

    @Test
    fun titleScreenDraws() {
        val s = session()
        play(s, 3.0) // the attract duel behind it
        // the preview shows a frame with the sun's warm disc fully clear of the menu (artist 1.14), not one of the
        // catching-up frames the 10% budget allows
        waitForSunClear(s)
        val bmp = frame(s, File(root, "previews/title.png"))
        val fly = s.layout!!.fly
        // The FLY! pill is drawn in its bright fill
        assertNotEquals(bmp.getPixel(10, h / 2), bmp.getPixel(((fly[0] + fly[2]) / 2 - fly[2] * 0.0f).toInt() - 200, ((fly[1] + fly[3]) / 2).toInt()))
    }

    @Test
    fun everyArenaDrawsItsPlanets() {
        val s = session()
        for (i in s.arenas.indices) {
            s.selectArena(i)
            s.startRound()
            play(s, 1.5)
            frame(s, File(app, "build/gallery/arena_${i + 1}.png"))
            // Fly the camera to each planet in turn: its centre is drawn (not plain space)
            for (j in s.match.arena.planets.indices) {
                val p = s.match.arena.planets[j]
                // (a moon is wherever it has got to by now)
                val px = s.match.physics.planetX(j); val py = s.match.physics.planetY(j)
                s.match.human.x = px + p.radius + 150; s.match.human.y = py
                s.match.human.vx = 0.0; s.match.human.vy = 0.0
                s.camera.snap(s.match.human)
                val bmp = frame(s, null)
                assertTrue("${s.match.arena.name}: planet at $px,$py drawn", bmp.getPixel(sx(s, px), sy(s, py)) != spaceBg)
            }
        }
    }

    @Test
    fun midDuelWithAnExplosionAndSavesThePreview() {
        val s = session()
        s.selectArena(1) // GIANT'S WAKE: the preview shows the giant
        s.startRound()
        play(s, 2.5)
        assertTrue("both ships still flying for the preview", s.match.human.alive && s.match.alien.alive)
        // Blow up an alien-coloured burst and a human-coloured burst near the player for the shot
        s.particles.alienExplosion(s.match.human.x + 260, s.match.human.y - 120, 0.0, 0.0)
        s.particles.hitSparks(s.match.human.x, s.match.human.y, Side.HUMAN)
        repeat(12) { s.particles.step(1f / 120f) }
        val bmp = frame(s, File(root, "previews/latest.png"))
        // The camera keeps the player's ship near the centre, and it is drawn there
        assertTrue(kotlin.math.abs(sx(s, s.match.human.x) - w / 2) < w / 4 && kotlin.math.abs(sy(s, s.match.human.y) - h / 2) < h / 4)
        assertTrue(bmp.getPixel(sx(s, s.match.human.x), sy(s, s.match.human.y)) != spaceBg)
    }

    @Test
    fun momentsNoStillHasCaughtYet() {
        // FLY! pressed, sound off on the title
        val s = session()
        val lay = s.layout!!
        waitForSunClear(s) // artist re-check 2026-12-25: this still caught the sun mid-slide behind ACE
        input.tap(lay.titleSoundX, lay.titleSoundY); s.tick(input)
        input.tap((lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2); s.tick(input)
        assertTrue(s.flyPress > 0 && !s.settings.sound)
        frame(s, File(app, "build/gallery/title_fly_pressed_sound_off.png"))

        // The human's starburst pop at 0.05 s, and the DEFEAT screen
        val d = session()
        d.startRound()
        d.match.human.vx = 0.0; d.match.human.vy = 0.0
        var guard = 0
        while (d.match.human.alive && guard++ < 2000) d.tick(input)
        play(d, 0.05)
        frame(d, File(app, "build/gallery/human_pop.png"))
        play(d, 1.2)
        assertTrue(d.resultShowing() && d.match.outcome == Outcome.ALIEN_WINS)
        frame(d, File(app, "build/gallery/defeat.png"))
    }

    @Test
    fun pausePanelDraws() {
        val s = session()
        s.startRound()
        play(s, 1.0)
        s.requestPause()
        s.tick(input)
        assertTrue(s.screen == Screen.PAUSED)
        frame(s, File(root, "previews/pause.png"))
    }

    @Test
    fun explosionsResultWrapAndCpuMarkerDraw() {
        val s = session()
        s.startRound()
        val m = s.match
        s.particles.humanExplosion(m.human.x - 300, m.human.y, 0.0, 0.0)
        s.particles.alienExplosion(m.human.x + 300, m.human.y, 0.0, 0.0)
        repeat(18) { s.particles.step(1f / 120f) }
        frame(s, File(app, "build/gallery/explosions.png"))

        // Across the world's seam: the player just right of x = 0, the alien just left of x = width.
        // The camera shows both, side by side
        m.human.x = 8.0; m.human.y = 300.0; m.human.vx = 0.0; m.human.vy = 0.0
        m.alien.x = m.cfg.width - 90; m.alien.y = 300.0
        s.camera.snap(m.human)
        var bmp = frame(s, File(app, "build/gallery/wrap.png"))
        assertTrue("alien drawn left of the player across the seam", sx(s, m.alien.x) < sx(s, m.human.x))
        assertTrue(bmp.getPixel(sx(s, m.alien.x), sy(s, m.alien.y)) != spaceBg)
        assertTrue(bmp.getPixel(sx(s, m.human.x), sy(s, m.human.y)) != spaceBg)

        // The CPU far off to the right: an alien-coloured arrow on the right edge, at the player's height
        // (once the round-start hint plates are gone: during them the marker slides clear of the plates)
        while (m.time <= Renderer.FIRE_HINT_TIME) m.step()
        m.human.x = 8.0; m.human.y = 300.0; m.human.vx = 0.0; m.human.vy = 0.0; m.human.hull = m.human.profile.hull
        m.alien.x = m.human.x + 2500; m.alien.y = m.human.y
        s.camera.snap(m.human)
        bmp = frame(s, File(app, "build/gallery/cpu_marker.png"))
        val alienCol = RuntimeEnvironment.getApplication().getColor(com.lillywhite.gravityrun.R.color.hud_alien)
        val y = h / 2 + (s.camera.offsetY(m.alien.y) * scale(s)).toInt()
        assertTrue("marker near the right edge", (w * 3 / 4 until w).any { bmp.getPixel(it, y) == alienCol })

        // Round start: the SPECIAL hint plate sits left of SPECIAL; a marker that would touch it slides up
        // clear of it (artist large-screen pass, bible 1.10), still on the right edge
        s.startRound()
        val m2 = s.match
        m2.human.x = 8.0; m2.human.y = 300.0; m2.human.vx = 0.0; m2.human.vy = 0.0
        m2.alien.x = m2.human.x + 2500; m2.alien.y = m2.human.y
        s.camera.snap(m2.human)
        bmp = frame(s, File(app, "build/gallery/cpu_marker_plates.png"))
        val sp = TouchControls.Button.SPECIAL.ordinal
        val plateTop = (input.cy[sp] - input.radius * 0.3f * 1.05f).toInt()
        var lowest = -1
        for (yy in 0 until plateTop) if ((w * 3 / 4 until w).any { bmp.getPixel(it, yy) == alienCol }) lowest = yy
        assertTrue("marker still drawn on the right", lowest >= 0)
        assertTrue("arrow above the plate ($lowest vs $plateTop)", lowest < plateTop)

        // No two edge markers overlap: here a planet's marker used to sit under the CPU's (night 2026-12-23);
        // the CPU's is placed first and a clashing planet marker is left out
        assertTrue("CPU marker placed", renderer.placedCount >= 1)
        val pl = renderer.placed
        for (i in 0 until renderer.placedCount) for (j in i + 1 until renderer.placedCount) for (q in 0..1) for (r in 0..1) {
            val a = i * 6 + q * 3; val b = j * 6 + r * 3
            val d = Math.hypot((pl[a] - pl[b]).toDouble(), (pl[a + 1] - pl[b + 1]).toDouble())
            assertTrue("markers $i and $j apart", d >= pl[a + 2] + pl[b + 2])
        }

        m.alien.vx = 0.0; m.alien.vy = 0.0
        m.alien.x = m.arena.planets[0].x + m.arena.planets[0].radius + 30; m.alien.y = m.arena.planets[0].y
        m.physics.prime(m.alien)
        var guard = 0
        while (m.outcome == Outcome.PLAYING && guard++ < 2000) s.tick(input)
        play(s, 1.2)
        assertTrue(s.resultShowing())
        frame(s, File(app, "build/gallery/result.png"))
    }

    @Test
    fun fireButtonWearsTheEnergyRingAndShowsRecharging() {
        // Playtest 0.7.1: firing must be obvious, and the energy linked to the FIRE button itself
        val s = session()
        s.startRound(com.lillywhite.gravityrun.core.WeaponKind.GLUE)
        val m = s.match
        val ctx = RuntimeEnvironment.getApplication()
        val cyan = ctx.getColor(com.lillywhite.gravityrun.R.color.human_shot)
        val hot = ctx.getColor(com.lillywhite.gravityrun.R.color.energy_overheat)
        val hotDim = ctx.getColor(com.lillywhite.gravityrun.R.color.energy_overheat_dim)
        val fx = input.cx[TouchControls.Button.FIRE.ordinal].toInt()
        val top = (input.cy[TouchControls.Button.FIRE.ordinal] - input.radius * 1.17f).toInt()
        fun near(b: Bitmap, c: Int) = (-3..3).any { dx -> (-3..3).any { dy -> b.getPixel(fx + 6 + dx, top + dy) == c } }
        // Ready and full: the ring starts at 12 o'clock in the player's shot colour; the hint names the weapon
        var bmp = frame(s, File(app, "build/gallery/fire_ready.png"))
        assertTrue("full ring in the shot colour", near(bmp, cyan))
        // Locked out: the ring turns hazard orange and RECHARGING sits on the button
        m.human.energy = 0.3; m.human.overheated = true
        bmp = frame(s, File(app, "build/gallery/fire_locked.png"))
        assertFalse("no ready colour while locked", near(bmp, cyan))
        val ringY = (input.cy[TouchControls.Button.FIRE.ordinal] - input.radius * 1.17f * 0.7f).toInt()
        val ringX = (fx + input.radius * 1.17f * 0.71f).toInt()
        assertTrue("hazard orange on the ring", (-4..4).any { d -> bmp.getPixel(ringX + d, ringY + d).let { it == hot || it == hotDim } })
        // SPECIAL (Ray Lance): one gold segment per shot left in its clip; EMPTY when spent
        s.startRound(com.lillywhite.gravityrun.core.WeaponKind.BEAM)
        val mm = s.match
        mm.human.ammoUsed = 2
        val gold = ctx.getColor(com.lillywhite.gravityrun.R.color.special_ammo)
        val sp = TouchControls.Button.SPECIAL.ordinal
        val sx0 = input.cx[sp].toInt()
        val sr = input.rad[sp] * 1.17f
        bmp = frame(s, File(app, "build/gallery/fire_ammo.png"))
        // first segment (just clockwise of 12 o'clock) used; the one at 6 o'clock still lit
        val usedA = Math.toRadians(-90.0 + 360.0 / mm.cfg.beamAmmo * 0.5)
        val ux = (sx0 + sr * kotlin.math.cos(usedA)).toInt(); val uy = (input.cy[sp] + sr * kotlin.math.sin(usedA)).toInt()
        assertTrue("used segment dark", (-3..3).none { d -> bmp.getPixel(ux + d, uy) == gold })
        val lowY = (input.cy[sp] + sr).toInt()
        assertTrue("unused shots lit gold", (-4..4).any { d -> bmp.getPixel(sx0 + d, lowY + d / 2) == gold || bmp.getPixel(sx0 + 12 + d, lowY) == gold })
        // ...while FIRE still shows the blaster's energy
        assertTrue("blaster ring", near(bmp, cyan))
        if (save) frame(s, File(root, "previews/fire_button.png"))
        mm.human.ammoUsed = mm.cfg.beamAmmo
        frame(s, File(app, "build/gallery/fire_empty.png"))
    }

    @Test
    fun energyBarsShowReadyLockedOutAndTheReadyFlash() {
        val s = session()
        s.startRound()
        play(s, 0.5)
        val m = s.match
        val lay = s.layout!!
        val ctx = RuntimeEnvironment.getApplication()
        val cyan = ctx.getColor(com.lillywhite.gravityrun.R.color.human_shot)
        val hot = ctx.getColor(com.lillywhite.gravityrun.R.color.energy_overheat)
        val hotDim = ctx.getColor(com.lillywhite.gravityrun.R.color.energy_overheat_dim)
        val p = lay.playerBar
        val midY = ((p[1] + p[3]) / 2).toInt()
        // Ready, 60% full: the player's shot colour in the filled part, empty track beyond it
        m.human.energy = 0.6; m.human.overheated = false
        var bmp = frame(s, File(app, "build/gallery/energy_ready.png"))
        assertTrue((p[0].toInt() + 6 until (p[0] + (p[2] - p[0]) * 0.55f).toInt()).any { bmp.getPixel(it, midY) == cyan })
        assertTrue((p[0] + (p[2] - p[0]) * 0.65f).toInt().let { bmp.getPixel(it, midY) } != cyan)
        // Locked out: hot orange (blinking) with ink stripes, never the ready colour; the CPU's bar too
        m.human.energy = 0.45; m.human.overheated = true
        m.alien.energy = 0.3; m.alien.overheated = true
        bmp = frame(s, File(app, "build/gallery/energy_locked.png"))
        val xs = (p[0].toInt() + 6 until (p[0] + (p[2] - p[0]) * 0.4f).toInt())
        assertTrue(xs.any { bmp.getPixel(it, midY) == hot || bmp.getPixel(it, midY) == hotDim })
        assertTrue(xs.none { bmp.getPixel(it, midY) == cyan })
        // Just back from a lockout: the cream flash around the bar
        m.human.energy = 1.0; m.human.overheated = false; m.human.sinceReady = 0.05
        m.alien.overheated = false
        frame(s, File(app, "build/gallery/energy_ready_flash.png"))
    }

    @Test
    fun pickScreenAndEveryWeaponDraw() {
        // The pick screen: alien weapon revealed, a selected card, the COUNTER badge
        val s = session()
        s.openPick()
        val counter = com.lillywhite.gravityrun.core.Counters.counterOf(s.alienPick)!!
        s.pickWeapon(counter)
        val bmp = frame(s, File(root, "previews/pick.png"))
        val lay = s.layout!!
        val i = com.lillywhite.gravityrun.core.WeaponKind.PICKABLE.indexOf(counter)
        val gold = RuntimeEnvironment.getApplication().getColor(com.lillywhite.gravityrun.R.color.counter_badge)
        val r = lay.cards[i]
        var found = false
        for (x in (r[2] - (r[2] - r[0]) * 0.3f).toInt() until minOf(w, (r[2] + 40).toInt())) for (y in maxOf(0, (r[1] - 60).toInt()) until (r[1] + 80).toInt()) if (bmp.getPixel(x, y) == gold) found = true
        assertTrue("COUNTER badge on the counter card", found)

        // Each weapon in action, both sides, for the artist's check
        for (k in com.lillywhite.gravityrun.core.WeaponKind.PICKABLE) {
            val g = session()
            g.startRound(k)
            val m = g.match
            m.alien.weapon = k
            // Put the alien 330 u ahead of the player, both nose to nose, and let both fire once
            m.human.vx = 0.0; m.human.vy = 0.0; m.alien.vx = 0.0; m.alien.vy = 0.0
            m.human.x = 1000.0; m.human.y = 2600.0 // open space in LONE STAR
            m.alien.x = m.human.x + 330; m.alien.y = m.human.y
            m.human.heading = 0.0; m.alien.heading = Math.PI
            m.physics.prime(m.human); m.physics.prime(m.alien)
            g.camera.snap(m.human)
            m.fireSpecial(m.human); m.fireSpecial(m.alien)
            val wait = when (k) {
                com.lillywhite.gravityrun.core.WeaponKind.BEAM -> 0.04
                com.lillywhite.gravityrun.core.WeaponKind.BURST -> 0.1
                else -> 0.35
            }
            repeat((wait / m.cfg.dt).toInt()) { m.step(); g.camera.follow(m.human, m.cfg.dt) }
            if (k == com.lillywhite.gravityrun.core.WeaponKind.GLUE) { m.alien.gummed = 2.0; m.human.gummed = 2.0 }
            frame(g, File(app, "build/gallery/weapon_${k.name.lowercase()}.png"))
        }
    }

    @Test
    fun fleetScreensAndEveryShipTypeDraw() {
        // M4: a pick screen mid-battle (a lost ship, a carried-over winner), bout and match results, and every
        // ship type in flight (each human type nose to nose with its alien pair), for the artist's HUD pass
        val s = session()
        fun crash(ship: com.lillywhite.gravityrun.core.Ship) {
            val p = s.match.arena.planets[0]; ship.x = p.x; ship.y = p.y; ship.vx = 0.0; ship.vy = 0.0
            s.tick(input)
        }
        s.startGame(); s.pickShip(0); s.lockIn()
        crash(s.match.human) // the DART is lost
        play(s, Renderer.OVERLAY_DELAY + 0.1)
        frame(s, File(app, "build/gallery/bout_lost.png"))
        s.openPick(); s.pickShip(1); s.lockIn()
        s.match.human.hull -= 2; s.match.human.ammoUsed = 1
        crash(s.match.alien) // the COURSER wins, damaged
        play(s, Renderer.OVERLAY_DELAY + 0.1)
        frame(s, File(app, "build/gallery/bout_won.png"))
        s.openPick()
        assertTrue("the COURSER fights on", s.battle.humanShip === s.battle.human.ships[1])
        assertTrue(!s.battle.human.ships[0].alive)
        frame(s, File(root, "previews/pick_fleet.png"))
        // Match result: finish the alien fleet off
        while (s.battle.outcome == com.lillywhite.gravityrun.core.Outcome.PLAYING) {
            s.openPick(); s.lockIn(); crash(s.match.alien); play(s, 0.05)
        }
        play(s, Renderer.OVERLAY_DELAY + 0.1)
        frame(s, File(app, "build/gallery/match_won.png"))

        val cfg = s.match.cfg
        for (i in 0 until 4) {
            val g = session()
            g.startGame()
            val m = g.match
            g.pickShip(i); g.lockIn()
            for ((ship, t) in listOf(m.human to cfg.humanFleet[i], m.alien to cfg.alienFleet[i])) { ship.fly(t) }
            m.human.vx = 0.0; m.human.vy = 0.0; m.alien.vx = 0.0; m.alien.vy = 0.0
            m.human.x = 1000.0; m.human.y = 2600.0
            m.alien.x = m.human.x + 260; m.alien.y = m.human.y - 60
            m.human.heading = -0.3; m.alien.heading = Math.PI + 0.4
            m.physics.prime(m.human); m.physics.prime(m.alien)
            m.human.controls.thrust = true
            g.camera.snap(m.human)
            m.step()
            frame(g, File(app, "build/gallery/fleet_pair_${cfg.humanFleet[i].id}_${cfg.alienFleet[i].id}.png"))
        }
    }

    @Test
    fun theFireHintNamesTheShipsOwnAmmo() {
        // Artist check (bible 1.17): "HOLD: BLASTER" was shown for every bolt ship; it names the ship's ammo
        val r = Renderer(RuntimeEnvironment.getApplication())
        val ctx = RuntimeEnvironment.getApplication()
        val ship = com.lillywhite.gravityrun.core.Ship(Side.HUMAN)
        val names = mapOf("needle" to com.lillywhite.gravityrun.R.string.ammo_human_needle, "bolt" to com.lillywhite.gravityrun.R.string.ammo_human_bolt,
            "slug" to com.lillywhite.gravityrun.R.string.ammo_human_slug)
        for (t in com.lillywhite.gravityrun.core.Config().humanFleet) {
            ship.fly(t)
            val hint = r.fireHintFor(ship)
            if (t.ammo.kind == WeaponKind.FUSE) assertTrue(hint, hint.contains("LET GO"))
            else assertEquals("HOLD: " + ctx.getString(names.getValue(t.ammo.id)), hint)
        }
    }

    @Test
    fun everyShipTypesAmmoDrawsAndTheLooksDiffer() {
        // Art bible 1.16: each type's main ammo has its own look; fire one of each, both sides, and check each
        // is painted and no two looks are the same (gallery: build/gallery/ammo_all.png for the artist)
        val g = session()
        g.startRound()
        val m = g.match
        // (one ship per side fires them all: the smallest live caps first, so none is stopped by the others' shots)
        val types = (m.cfg.humanFleet + m.cfg.alienFleet).sortedBy { it.ammo.maxLive }
        val crops = ArrayList<IntArray>()
        for ((i, t) in types.withIndex()) {
            val ship = if (t.side == Side.HUMAN) m.human else m.alien
            ship.fly(t); ship.cooldown = 0.0; ship.energy = m.cfg.energyMax; ship.overheated = false
            ship.x = 900.0 + (i % 4) * 160; ship.y = 2500.0 + (i / 4) * 160; ship.vx = 0.0; ship.vy = 0.0; ship.heading = 0.0
            m.physics.prime(ship)
            assertTrue("${t.id} fires", m.fire(ship))
        }
        val shots = m.shots.filter { it.active }
        assertEquals(8, shots.size)
        // pull the shots onto a row in open space, all flying +x, half-way through life (no fade)
        for ((i, sh) in shots.withIndex()) {
            sh.x = 1000.0 + (i % 4) * 90; sh.y = 2500.0 + (i / 4) * 90; sh.vx = 400.0; sh.vy = 0.0; sh.life = sh.maxLife * 0.5
        }
        m.human.x = 1100.0; m.human.y = 2700.0; m.alien.x = 4000.0; m.alien.y = 600.0
        g.camera.snap(m.human)
        val bmp = frame(g, File(app, "build/gallery/ammo_all.png"))
        for (sh in shots) {
            val cx = sx(g, sh.x); val cy = sy(g, sh.y)
            val crop = IntArray(29 * 29)
            var painted = 0
            for (dy in -14..14) for (dx in -14..14) {
                val p = bmp.getPixel((cx + dx).coerceIn(0, bmp.width - 1), (cy + dy).coerceIn(0, bmp.height - 1))
                crop[(dy + 14) * 29 + dx + 14] = p
                if (p != spaceBg) painted++
            }
            assertTrue("${sh.owner} ${sh.ammoId} drawn", painted > 20)
            crops += crop
        }
        // the six bolt looks plus the two fuse shells: no two crops alike
        for (a in crops.indices) for (b in a + 1 until crops.size)
            assertFalse("${shots[a].owner} ${shots[a].ammoId} vs ${shots[b].owner} ${shots[b].ammoId} look the same", crops[a].contentEquals(crops[b]))
    }

    @Test
    fun mainAmmoInFlightBothSidesFiringNearTheFade() {
        // Artist (bible 1.17/1.18): each role pair's main ammo in a real exchange, both sides holding FIRE, the camera
        // between the ships, and each side's oldest shot set into its fade at 30% and at 10% opacity
        // (build/gallery/ammo_flight_<type>_30.png / _10.png, 2400x1080). Every checked shot must be on screen and
        // still paint: the fade must never hide a live threat early
        for (i in 0 until 4) {
            val g = session()
            g.startRound()
            val m = g.match
            val ht = m.cfg.humanFleet[i]
            val at = m.cfg.alienFleet[i]
            m.human.fly(ht); m.alien.fly(at)
            fun hold() {
                m.human.x = 1000.0; m.human.y = 2600.0; m.human.vx = 0.0; m.human.vy = 0.0; m.human.heading = 0.0
                m.alien.x = 1520.0; m.alien.y = 2530.0; m.alien.vx = 0.0; m.alien.vy = 0.0; m.alien.heading = Math.PI
            }
            hold() // open space in LONE STAR; the streams pass ~70 u apart
            m.physics.prime(m.human); m.physics.prime(m.alien)
            fun live(side: Side) = m.shots.filter { it.active && it.owner == side }
            var steps = 0
            // fly until each side has two shots out (the gunships: their one shell well on its way)
            while (steps < (4.0 / m.cfg.dt).toInt()) {
                val hs = live(Side.HUMAN); val al = live(Side.ALIEN)
                val ready = { l: List<com.lillywhite.gravityrun.core.Shot> -> l.size >= 2 || (l.size == 1 && l[0].kind == WeaponKind.FUSE && l[0].life < l[0].maxLife * 0.55) }
                if (ready(hs) && ready(al)) break
                m.human.controls.fire = true; m.alien.controls.fire = true
                hold(); m.step(); steps++
            }
            // (ships at rest: no look-ahead, so the bias puts the camera half-way between them)
            g.camera.snap(m.human, (m.alien.x - m.human.x) / 2, (m.alien.y - m.human.y) / 2)
            // each side's oldest shot that is in the clear middle of the screen, away from every HUD plate and
            // button (artist re-check: a bolt under the "TAP:" hint plate couldn't be judged)
            fun clear(sh: com.lillywhite.gravityrun.core.Shot) = sx(g, sh.x) in (w * 0.2).toInt()..(w * 0.62).toInt() &&
                sy(g, sh.y) in (h * 0.2).toInt()..(h * 0.62).toInt()
            val oldest = listOf(Side.HUMAN, Side.ALIEN).map { side ->
                val pick = live(side).filter { clear(it) }.minByOrNull { it.life }
                assertTrue("${ht.id}/${at.id}: a $side shot in the clear middle of the screen", pick != null)
                pick!!
            }
            for ((pct, minPaint) in listOf(30 to 12, 10 to 4)) {
                for (sh in oldest) sh.life = sh.maxLife * m.cfg.shotFadeFraction * pct / 100.0
                val bmp = frame(g, File(app, "build/gallery/ammo_flight_${ht.id}_$pct.png"))
                for (sh in oldest) {
                    if (sh.kind == WeaponKind.FUSE) continue // the fuse shell doesn't fade: it bursts
                    val cx = sx(g, sh.x); val cy = sy(g, sh.y)
                    var painted = 0
                    for (dy in -10..10) for (dx in -10..10) if (bmp.getPixel(cx + dx, cy + dy) != spaceBg) painted++
                    assertTrue("${sh.owner} ${sh.ammoId} at $pct% still shows ($painted px)", painted > minPaint)
                }
            }
        }
    }

    @Test
    fun aFadingShotFadesAsOnePicture() {
        // Artist MUST (bible 1.18): SPITTLE's three overlapping blobs came apart into "grapes" as it faded, because
        // each blob was blended on its own; now a fading shot is drawn into one layer and faded as a whole, so
        // inside its body there is one colour, not lighter seams where the blobs overlap
        val g = session()
        g.startRound()
        val m = g.match
        m.alien.fly(m.cfg.alienFleet.first { it.ammo.id == "needle" })
        m.alien.x = 1000.0; m.alien.y = 2600.0; m.alien.vx = 0.0; m.alien.vy = 0.0; m.alien.heading = 0.0
        m.alien.cooldown = 0.0; m.alien.energy = m.cfg.energyMax; m.alien.overheated = false
        m.physics.prime(m.alien)
        assertTrue(m.fire(m.alien))
        val sh = m.shots.first { it.active }
        sh.x = 1300.0; sh.y = 2600.0; sh.vx = 400.0; sh.vy = 0.0
        m.human.x = 1300.0; m.human.y = 2900.0; m.human.vx = 0.0; m.human.vy = 0.0
        g.camera.snap(m.human, 0.0, -300.0)
        sh.life = sh.maxLife * m.cfg.shotFadeFraction * 0.6
        val bmp = frame(g, File(app, "build/gallery/spittle_fade.png"))
        val cx = sx(g, sh.x); val cy = sy(g, sh.y)
        // the acid colour across the body: distinct shades along the shot's axis (one layer: one shade, plus edge AA)
        val greens = HashSet<Int>()
        val reach = (sh.radius * scale(g) * 1.6).toInt().coerceAtLeast(4)
        for (dx in -reach..reach) {
            val p = bmp.getPixel(cx + dx, cy)
            val gr = (p shr 8) and 0xFF
            if (gr > 120) greens += gr / 12
        }
        assertTrue("acid body drawn", greens.isNotEmpty())
        assertTrue("one even body, not seams (${greens.size} shade bands: $greens)", greens.size <= 2)
    }

    @Test
    fun fuseShellsAndTheirBlastsDrawForBothSides() {
        // Artist re-check 2026-12-23: the fuse shell in flight and its blast, both sides, for the gallery
        val g = session()
        g.startRound()
        val m = g.match
        // the gunships fire the fuse shell (CEO f3fff019: every other type has its own bolt)
        m.human.fly(m.cfg.humanFleet.first { it.ammo.kind == WeaponKind.FUSE })
        m.alien.fly(m.cfg.alienFleet.first { it.ammo.kind == WeaponKind.FUSE })
        m.human.vx = 0.0; m.human.vy = 0.0; m.alien.vx = 0.0; m.alien.vy = 0.0
        m.human.x = 1000.0; m.human.y = 2600.0 // open space in LONE STAR
        m.alien.x = m.human.x + 700; m.alien.y = m.human.y - 60
        m.human.heading = 0.0; m.alien.heading = Math.PI
        m.physics.prime(m.human); m.physics.prime(m.alien)
        g.camera.snap(m.human)
        m.human.controls.fire = true; m.alien.controls.fire = true
        repeat((0.5 / m.cfg.dt).toInt()) { m.step(); g.camera.follow(m.human, m.cfg.dt) }
        assertTrue("both shells flying", m.liveFuse(m.human) != null && m.liveFuse(m.alien) != null)
        val flight = frame(g, File(app, "build/gallery/fuse_flight.png"))
        val hs = m.liveFuse(m.human)!!
        assertTrue("the shell is drawn", flight.getPixel(sx(g, hs.x), sy(g, hs.y)) != spaceBg)
        m.human.controls.fire = false; m.alien.controls.fire = false
        m.step()
        assertEquals(2, m.blastCount)
        val show = m.cfg.weapons.fuseShow
        var done = 0.0
        for (f in doubleArrayOf(0.1, 0.3, 0.6)) {
            repeat(((f * show - done) / m.cfg.dt).toInt()) { m.step() }
            done = f * show
            val bmp = frame(g, File(app, "build/gallery/fuse_blast_${(f * 10).toInt()}.png"))
            if (f == 0.3) {
                // The rims tell the sides apart without colour (artist Next 8): the human ring is unbroken, the
                // alien one has gaps between its lumps. Brightest pixel across the rim band, every 5 degrees
                for (k in 0 until m.blastCount) {
                    val age = m.blastAge[k] / show
                    val rw = (m.cfg.weapons.fuseBlastRadius + m.cfg.shipRadius) * (0.35 + 0.65 * (1 - (1 - age) * (1 - age)))
                    val cx = sx(g, m.blastX[k]); val cy = sy(g, m.blastY[k])
                    val rp = rw * scale(g)
                    var lit = 0
                    for (d in 0 until 72) {
                        val ang = d * 5.0 * Math.PI / 180
                        var best = 0
                        var rr = rp * 0.9
                        while (rr <= rp * 1.08) {
                            val px = (cx + Math.cos(ang) * rr).toInt(); val py = (cy + Math.sin(ang) * rr).toInt()
                            if (px in 0 until w && py in 0 until h) {
                                val c = bmp.getPixel(px, py)
                                best = maxOf(best, (android.graphics.Color.red(c) * 30 + android.graphics.Color.green(c) * 59 + android.graphics.Color.blue(c) * 11) / 100)
                            }
                            rr += 1.0
                        }
                        if (best > 110) lit++
                    }
                    val share = lit / 72.0
                    if (m.blastOwner[k] == Side.HUMAN) assertTrue("human rim unbroken ($share)", share > 0.9)
                    else assertTrue("alien rim in lumps with gaps ($share)", share in 0.4..0.85)
                }
            }
        }
    }

    @Test
    fun theSpawnShieldsDrawPerSideAndBlinkOut() {
        // CEO 4c47a2b4: ships that start a bout close together are shielded. Artist 1.13: human = flat-topped
        // octagon, alien = lumpy ring, both world-fixed, so the sides read apart without colour
        val g = session()
        g.startRound()
        val m = g.match
        m.human.x = 1000.0; m.human.y = 2600.0; m.human.vx = 0.0; m.human.vy = 0.0; m.human.heading = 0.7
        m.alien.x = 1450.0; m.alien.y = 2600.0; m.alien.vx = 0.0; m.alien.vy = 0.0; m.alien.heading = 2.0
        m.physics.prime(m.human); m.physics.prime(m.alien)
        g.camera.snap(m.human)
        val rr = m.cfg.shipRadius * Renderer.SPRITE_SCALE * 1.2 * scale(g)
        val bareBmp = frame(g, null)
        /** Outermost pixel changed from the shield-less frame along each of 72 rays, out to 1.25 x the shield radius. */
        fun profile(bmp: Bitmap, x: Double, y: Double): DoubleArray = DoubleArray(72) { d ->
            val a = d * 5.0 * Math.PI / 180
            var out = 0.0
            var r = rr * 0.8
            while (r <= rr * 1.25) {
                val px = (sx(g, x) + Math.cos(a) * r).toInt(); val py = (sy(g, y) + Math.sin(a) * r).toInt()
                if (px in 0 until w && py in 0 until h && bmp.getPixel(px, py) != bareBmp.getPixel(px, py)) out = r
                r += 0.5
            }
            out
        }
        m.human.shield = m.cfg.spawnShieldSeconds; m.alien.shield = m.cfg.spawnShieldSeconds
        val on = frame(g, File(app, "build/gallery/spawn_shield.png"))
        val hp = profile(on, m.human.x, m.human.y); val ap = profile(on, m.alien.x, m.alien.y)
        assertTrue("human shield drawn all round", hp.all { it > 0 })
        assertTrue("alien shield drawn all round", ap.all { it > 0 })
        // the octagon repeats every 45 degrees; the lumpy ring doesn't
        fun mismatch(p: DoubleArray) = (0 until 72).maxOf { kotlin.math.abs(p[it] - p[(it + 9) % 72]) }
        assertTrue("human shield is a regular octagon (${mismatch(hp)} px)", mismatch(hp) <= 3.0)
        assertTrue("alien shield is lumpy, not regular (${mismatch(ap)} px)", mismatch(ap) >= 8.0)
        // world-fixed: turning the ship doesn't turn the octagon
        m.human.heading = 2.4
        val turned = profile(frame(g, null), m.human.x, m.human.y)
        // (the turned sprite changes pixels inside the shield, so only its outer edge is compared)
        assertTrue("octagon fixed to the world", (0 until 72).all { kotlin.math.abs(turned[it] - hp[it]) <= 3.0 })
        // in its last half-second it blinks: an "on" beat (0.25 s left) shows it, an "off" beat doesn't
        m.human.heading = 0.7
        m.human.shield = 0.25; m.alien.shield = 0.25 // (0.25 x 16 = 4, even: on)
        assertTrue("blink on", profile(frame(g, File(app, "build/gallery/spawn_shield_blink.png")), m.human.x, m.human.y).all { it > 0 })
        m.human.shield = 0.49; m.alien.shield = 0.49 // (0.49 x 16 = 7, odd: off)
        val off = profile(frame(g, null), m.human.x, m.human.y)
        assertTrue("blink off: no shield", off.all { it == 0.0 })
    }

    @Test
    fun aSporeGobLooksTheSameEveryRun() {
        // Regression (night 2026-12-24): a gob's lump phase came from its object's identity hash, so the same
        // frame drew differently from run to run (and from session to session). Two fresh sessions, same frame.
        fun gobFrame(): IntArray {
            val g = session()
            g.startRound(com.lillywhite.gravityrun.core.WeaponKind.GLUE)
            val m = g.match
            m.alien.weapon = com.lillywhite.gravityrun.core.WeaponKind.GLUE
            m.human.vx = 0.0; m.human.vy = 0.0; m.alien.vx = 0.0; m.alien.vy = 0.0
            m.human.x = 1000.0; m.human.y = 2600.0; m.alien.x = 1330.0; m.alien.y = 2600.0
            m.human.heading = 0.0; m.alien.heading = Math.PI
            m.physics.prime(m.human); m.physics.prime(m.alien)
            g.camera.snap(m.human)
            m.fireSpecial(m.alien)
            repeat((0.2 / m.cfg.dt).toInt()) { m.step() }
            g.camera.snap(m.human)
            val bmp = frame(g, null)
            return IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        }
        val a = gobFrame(); val b = gobFrame()
        var minX = w; var minY = h; var maxX = -1; var maxY = -1; var n = 0
        for (i in a.indices) if (a[i] != b[i]) { n++; val x = i % w; val y = i / w; minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y) }
        assertTrue("the same gob frame draws the same pixels ($n differ in $minX..$maxX x $minY..$maxY)", n == 0)
    }
}
