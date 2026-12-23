package com.lillywhite.gravityrun.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuLayoutTest {
    private val density = 2.75f
    private val lay = MenuLayout(2400, 1080, density)

    private fun cx(r: FloatArray) = (r[0] + r[2]) / 2
    private fun cy(r: FloatArray) = (r[1] + r[3]) / 2

    @Test
    fun everyTitleControlIsHitAtItsCentre() {
        for (i in 0 until 3) assertEquals(MenuHit.values()[i], lay.hitTitle(cx(lay.levels[i]), cy(lay.levels[i])))
        assertEquals(MenuHit.FLY, lay.hitTitle(cx(lay.fly), cy(lay.fly)))
        assertEquals(MenuHit.ARENA, lay.hitTitle(cx(lay.arena), cy(lay.arena)))
        assertEquals(MenuHit.SOUND, lay.hitTitle(lay.titleSoundX, lay.titleSoundY))
        assertNull("the title lettering is not a button", lay.hitTitle(1200f, lay.titleY))
    }

    @Test
    fun pickerPillsSitInARowWithoutOverlapAboveFly() {
        for (i in 0 until 2) assertTrue(lay.levels[i][2] < lay.levels[i + 1][0])
        assertTrue("skill row, then arena, then FLY!", lay.levels[0][3] < lay.arena[1] && lay.arena[3] < lay.fly[1])
        assertTrue(lay.taglineY < lay.skillLabelY && lay.skillLabelY < lay.levels[0][1])
        for (r in lay.levels + arrayOf(lay.arena, lay.fly, lay.panel)) {
            assertTrue(r[0] >= 0 && r[2] <= 2400 && r[1] >= 0 && r[3] <= 1080)
        }
    }

    @Test
    fun pauseButtonAndPanel() {
        assertTrue(lay.hitPauseButton(lay.pauseX, lay.pauseY))
        assertFalse(lay.hitPauseButton(1200f, 540f))
        // 48 dp minimum touch target even though the button is drawn 44 dp wide
        assertTrue(lay.hitPauseButton(lay.pauseX, lay.pauseY + 23.5f * density))
        assertEquals(MenuHit.RESUME, lay.hitPausePanel(cx(lay.resume), cy(lay.resume)))
        assertEquals(MenuHit.QUIT, lay.hitPausePanel(cx(lay.quit), cy(lay.quit)))
        assertEquals(MenuHit.SOUND, lay.hitPausePanel(lay.panelSoundX, lay.panelSoundY))
        assertNull(lay.hitPausePanel(10f, 10f))
        // Everything sits inside the panel, header above the buttons
        for (r in arrayOf(lay.resume, lay.quit)) assertTrue(r[0] > lay.panel[0] && r[2] < lay.panel[2] && r[3] < lay.panel[3])
        assertTrue(lay.panelHeaderY < lay.resume[1])
        assertTrue(lay.resume[3] < lay.quit[1])
    }

    @Test
    fun pauseButtonUnderTheAlienHudAndMinimapOffToTheLeft() {
        for (l in arrayOf(lay, MenuLayout(1920, 1080, 2f))) {
            // Right edge, below the HUD's hull pips
            assertTrue(l.pauseX + l.pauseR <= l.width)
            assertTrue(l.pauseX > l.width * 0.85f)
            assertTrue(l.pauseY - l.pauseR > l.height * MenuLayout.HUD_BOTTOM)
            // Minimap (Jason's 2026-12-22 list): off centre, on the left beside the player's HUD, in the world's
            // 16:9 aspect, clear of the player's energy bar, the screen centre and the pause button
            val m = l.minimap
            assertTrue("left of centre", m[2] < l.width / 2f)
            assertTrue("beside the player's HUD", m[0] > l.playerBar[2])
            assertEquals(16f / 9f, (m[2] - m[0]) / (m[3] - m[1]), 0.01f)
            assertTrue(m[3] < l.height * 0.3f)
            assertTrue(m[2] < l.pauseX - l.pauseR)
        }
    }

    @Test
    fun pauseButtonDoesNotOverlapTheFlightButtons() {
        val t = TouchControls().apply { layout(2400, 1080) }
        assertEquals(0, t.hit(lay.pauseX, lay.pauseY))
        // ...not even its touch target's edge reaches a flight button
        val fire = TouchControls.Button.FIRE.ordinal
        assertTrue(t.cy[fire] - t.radius * 1.3f > lay.pauseY + 24f * density * 1.15f)
    }

    @Test
    fun edgeMarkersStayBetweenTheMinimapAndTheFlightButtons() {
        val t = TouchControls().apply { layout(2400, 1080) }
        val hh = 540f
        val band = hh * (1 - Renderer.MARKER_INSET_Y.toFloat())
        val arrow = 15f * density // the CPU marker's size
        assertTrue("above the buttons", hh + band + arrow < t.cy[0] - t.radius)
        assertTrue("below the minimap", hh - band - arrow > lay.minimap[3])
    }

    @Test
    fun energyBarsSitUnderTheHullPipsPlayersProminent() {
        for (l in arrayOf(lay, MenuLayout(1920, 1080, 2f))) {
            val p = l.playerBar
            val c = l.cpuBar
            // Under the pips (which end at 13% of the height), inside the HUD band, left and right corners
            for (r in arrayOf(p, c)) assertTrue(r[1] > l.height * 0.13f && r[3] <= l.height * MenuLayout.HUD_BOTTOM)
            assertTrue(p[0] < l.width * 0.1f && c[2] > l.width * 0.9f)
            // The player's bar is clearly bigger than the CPU's
            assertTrue((p[2] - p[0]) > 1.5f * (c[2] - c[0]))
            assertTrue((p[3] - p[1]) > 1.8f * (c[3] - c[1]))
            // Clear of the minimap and above the pause button
            assertTrue(p[2] < l.minimap[0] && c[0] > l.minimap[2])
            assertTrue(c[3] < l.pauseY - l.pauseR)
        }
    }
}
