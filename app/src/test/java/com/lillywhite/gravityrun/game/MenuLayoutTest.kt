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
        assertEquals(MenuHit.SOUND, lay.hitTitle(lay.titleSoundX, lay.titleSoundY))
        assertNull("the title lettering is not a button", lay.hitTitle(1200f, lay.titleY))
    }

    @Test
    fun pickerPillsSitInARowWithoutOverlapAboveFly() {
        for (i in 0 until 2) assertTrue(lay.levels[i][2] < lay.levels[i + 1][0])
        assertTrue(lay.levels[0][3] < lay.fly[1])
        assertTrue(lay.taglineY < lay.skillLabelY && lay.skillLabelY < lay.levels[0][1])
        for (r in lay.levels + arrayOf(lay.fly, lay.panel)) {
            assertTrue(r[0] >= 0 && r[2] <= 2400 && r[1] >= 0 && r[3] <= 1080)
        }
    }

    @Test
    fun pauseButtonAndPanel() {
        assertTrue(lay.hitPauseButton(1200f, lay.pauseY))
        assertFalse(lay.hitPauseButton(1200f, 540f))
        // 48 dp minimum touch target even though the button is drawn 44 dp wide
        assertTrue(lay.hitPauseButton(1200f + 23.5f * density, lay.pauseY))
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
    fun pauseButtonDoesNotOverlapTheFlightButtons() {
        val t = TouchControls().apply { layout(2400, 1080) }
        assertEquals(0, t.hit(lay.pauseX, lay.pauseY))
    }
}
