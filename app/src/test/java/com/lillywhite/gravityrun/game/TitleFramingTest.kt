package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.PlanetLook
import com.lillywhite.gravityrun.core.wrapDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Title backdrop (artist NICE 9): the attract duel's sun stays out from behind the centred menu block. */
class TitleFramingTest {
    private val band = floatArrayOf(400f, 100f, 1600f, 900f)
    private val out = FloatArray(2)

    @Test
    fun aSunBehindTheMenuIsSlidOutAndKeepsItsSide() {
        // sun left of the ship, behind the band: pushed left until its disc is a radius clear of the band's left edge
        titleSunShift(900f, 500f, 120f, 1000f, band, 2000f, 0, out)
        assertEquals(400f - 240f - 900f, out[0], 1e-3f); assertEquals(-1f, out[1])
        // a little right of the ship but not yet 2 radii across: it keeps its side (no flicker)
        titleSunShift(1100f, 500f, 120f, 1000f, band, 2000f, -1, out)
        assertEquals(-1f, out[1])
        // clearly across the ship: it goes out on the right
        titleSunShift(1300f, 500f, 120f, 1000f, band, 2000f, -1, out)
        assertEquals(1600f + 240f - 1300f, out[0], 1e-3f); assertEquals(1f, out[1])
        // a fresh sun right of the ship goes right
        titleSunShift(1100f, 500f, 120f, 1000f, band, 2000f, 0, out)
        assertEquals(1600f + 240f - 1100f, out[0], 1e-3f); assertEquals(1f, out[1])
    }

    @Test
    fun clearSunsAreLeftAloneAndTheShipStaysOnScreen() {
        titleSunShift(200f, 500f, 100f, 1000f, band, 2000f, -1, out)
        assertEquals("already clear", 0f, out[0], 0f); assertEquals("side forgotten", 0f, out[1])
        titleSunShift(1000f, 1100f, 100f, 1000f, band, 2000f, 0, out)
        assertEquals("below the band", 0f, out[0], 0f)
        // the followed ship may only slide to the 8% margin (1840 px here), even if the sun stays partly behind
        // (sun just left of the ship, still kept on the right side: wants 840 px, gets 740)
        titleSunShift(1000f, 500f, 120f, 1100f, band, 2000f, 1, out)
        assertEquals(2000f * (1 - TITLE_SHIP_MARGIN) - 1100f, out[0], 1e-3f)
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
         * Measured 2026-12-24 (seed 11, 60 s per arena, the sun's warm disc of 1.7 radii): without the framing the
         * sun sat behind the menu 0.497 of the time on LONE STAR and 0.271 on MOON FIELD; with it 0.076-0.134 and
         * 0 on phone, tablet and portrait. What is left is the camera catching up when the ship whips round the sun.
         */
        const val MAX_BEHIND = 0.2
    }
}
