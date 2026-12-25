package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.PlanetLook
import com.lillywhite.gravityrun.core.wrapDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Title backdrop (artist NICE 9): the attract duel's sun stays out from behind the centred menu block. */
class TitleFramingTest {
    // a landscape menu block on a 2000 x 1000 screen, and a portrait one on 1000 x 2000
    private val band = floatArrayOf(400f, 100f, 1600f, 900f)
    private val tall = floatArrayOf(60f, 600f, 940f, 1400f)
    private val out = FloatArray(3)
    private val clear = 120f * (1 + TITLE_SUN_PAD)

    @Test
    fun aSunBehindTheMenuSlidesOutTheShortestWayAndKeepsIt() {
        // sun left of the ship: left is the short way, until the disc is a pad clear of the band's left edge
        titleSunShift(900f, 500f, 120f, 1300f, 500f, band, 2000f, 1000f, 0, out)
        assertEquals(400f - clear - 900f, out[0], 1e-3f); assertEquals(0f, out[1]); assertEquals(1f, out[2])
        // drifting a little right of the ship: left still clears (capped by the ship's margin, 160 - 1000 px, which
        // leaves the disc at 330 < 400), so it keeps left (no flick)
        titleSunShift(1050f, 500f, 120f, 1000f, 500f, band, 2000f, 1000f, 1, out)
        assertEquals(1f, out[2]); assertEquals(2000f * TITLE_SHIP_MARGIN - 1000f, out[0], 1e-3f)
        // a fresh sun right of the ship goes right
        titleSunShift(1100f, 500f, 120f, 1000f, 500f, band, 2000f, 1000f, 0, out)
        assertEquals(2f, out[2]); assertEquals(1600f + clear - 1100f, out[0], 1e-3f)
    }

    @Test
    fun portraitSlidesItAboveOrBelowTheMenu() {
        // the band spans nearly the whole width: sideways can't clear it with the ship kept on screen, so the
        // sun goes up (it is above the ship)
        titleSunShift(500f, 800f, 120f, 500f, 1100f, tall, 1000f, 2000f, 0, out)
        assertEquals(0f, out[0]); assertEquals(600f - clear - 800f, out[1], 1e-3f); assertEquals(3f, out[2])
    }

    @Test
    fun sidewaysWinsOverUpOrDownWhenItCanClear() {
        // above the ship, a short way up would clear it, but sideways can too: landscape slides sideways only
        titleSunShift(900f, 150f, 120f, 1300f, 500f, band, 2000f, 1000f, 0, out)
        assertEquals(1f, out[2]); assertEquals(0f, out[1])
    }

    @Test
    fun clearSunsAreLeftAloneAndTheShipStaysOnScreen() {
        titleSunShift(200f, 500f, 100f, 1000f, 500f, band, 2000f, 1000f, 1, out)
        assertEquals("already clear", 0f, out[0], 0f); assertEquals("direction forgotten", 0f, out[2])
        titleSunShift(1000f, 1100f, 100f, 1000f, 500f, band, 2000f, 1000f, 0, out)
        assertEquals("below the band", 0f, out[1], 0f)
        // nothing clears (ship pinned near the sun, screen too small): the slide still stops at the ship margin
        val small = floatArrayOf(100f, 0f, 1900f, 1000f)
        titleSunShift(900f, 500f, 120f, 1000f, 500f, small, 2000f, 1000f, 0, out)
        assertEquals(1f, out[2]); assertEquals(2000f * TITLE_SHIP_MARGIN - 1000f, out[0], 1e-3f)
    }

    /** Fraction of title frames (60 s of the attract duel per arena) with the sun's disc behind the menu block. */
    private fun behindFraction(w: Int, h: Int, density: Float, framing: Boolean = true, margin: Float = TITLE_SHIP_MARGIN): Map<String, Double> {
        val res = LinkedHashMap<String, Double>()
        val session = GameSession(seed = 11, arenas = com.lillywhite.gravityrun.core.Arenas.all()).apply { layout = MenuLayout(w, h, density); titleFraming = framing; titleShipMargin = margin }
        val lay = session.layout!!
        val input = TouchControls().apply { layout(w, h) }
        for (i in session.arenas.indices) {
            session.selectArena(i)
            val m = session.match
            val sun = m.arena.planets.indexOfFirst { it.look == PlanetLook.SUN }
            if (sun < 0) continue
            var behind = 0; var frames = 0
            repeat((60.0 / m.cfg.dt).toInt()) {
                session.tick(input)
                val cam = session.camera
                val scale = lay.ui / (m.cfg.viewHeight * cam.zoom)
                val sx = w / 2.0 + wrapDelta(m.physics.planetX(sun) - cam.x, m.cfg.width) * scale
                val sy = h / 2.0 + wrapDelta(m.physics.planetY(sun) - cam.y, m.cfg.height) * scale
                val r = m.arena.planets[sun].radius * GameSession.SUN_DISC * scale
                val b = lay.titleBand
                if (sx + r > b[0] && sx - r < b[2] && sy + r > b[1] && sy - r < b[3]) behind++
                        frames++
            }
            res[m.arena.name] = behind.toDouble() / frames
        }
        return res
    }

    @Test
    fun theAttractSunRarelySitsBehindTheMenu() {
        for ((w, h, d) in listOf(Triple(2400, 1080, 2.75f), Triple(2560, 1600, 2f), Triple(1080, 2400, 2.75f))) {
            val f = behindFraction(w, h, d)
            println("title sun behind the menu, ${w}x$h: " + f.entries.joinToString { "%s %.3f".format(it.key, it.value) })
            for ((name, v) in f) assertTrue("$name ${w}x$h: sun behind the menu ${"%.3f".format(v)} of the time", v <= MAX_BEHIND)
        }
    }

    @Test
    fun sweep() {
        if (System.getenv("GR_TITLE_SWEEP") == null) return
        for ((label, fr, mg) in listOf(Triple("off", false, 0f), Triple("m0.08", true, 0.08f), Triple("m0", true, 0f)))
            println("sweep $label (2400x1080): " + behindFraction(2400, 1080, 2.75f, fr, mg).entries.joinToString { "%s %.3f".format(it.key, it.value) })
    }

    companion object {
        /**
         * Bible 1.13: at most 10% of attract time per arena. Measured 2026-12-24 (seed 11, 60 s per arena, the sun's
         * warm disc of 1.7 radii, menu block plus 20 dp): without the framing the sun sat behind the menu 0.497 of
         * the time on LONE STAR and 0.271 on MOON FIELD.
         */
        const val MAX_BEHIND = 0.10
    }
}
