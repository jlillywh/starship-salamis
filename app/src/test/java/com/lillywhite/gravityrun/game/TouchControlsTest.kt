package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.Controls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchControlsTest {
    private val t = TouchControls().apply { layout(2400, 1080) }

    @Test
    fun buttonsSitInTheBottomCornersWithoutOverlapping() {
        for (b in TouchControls.Button.values()) if (b != TouchControls.Button.SPECIAL) assertTrue(t.cy[b.ordinal] > 1080 * 0.7f)
        // SPECIAL: smaller, right above FIRE, its ring clear of FIRE's ring
        val f = TouchControls.Button.FIRE.ordinal
        val s = TouchControls.Button.SPECIAL.ordinal
        assertEquals(t.cx[f], t.cx[s], 0.01f)
        assertTrue(t.cy[s] > 1080 * 0.45f && t.rad[s] < t.rad[f])
        assertTrue("rings clear", t.cy[s] + t.rad[s] * 1.25f < t.cy[f] - t.rad[f] * 1.25f)
        assertTrue(t.cx[TouchControls.Button.LEFT.ordinal] < t.cx[TouchControls.Button.RIGHT.ordinal])
        assertTrue(t.cx[TouchControls.Button.RIGHT.ordinal] < 1200)
        assertTrue(t.cx[TouchControls.Button.THRUST.ordinal] > 1200)
        assertTrue(t.cx[TouchControls.Button.THRUST.ordinal] < t.cx[TouchControls.Button.FIRE.ordinal])
        // Hit areas don't overlap: every centre hits only its own button
        for (b in TouchControls.Button.values()) assertEquals(1 shl b.ordinal, t.hit(t.cx[b.ordinal], t.cy[b.ordinal]))
        assertEquals("the middle of the screen is no button", 0, t.hit(1200f, 540f))
    }

    @Test
    fun heldButtonsBecomeShipControls() {
        val c = Controls()
        t.setKey(TouchControls.Button.LEFT, true)
        t.setKey(TouchControls.Button.FIRE, true)
        t.read(c)
        assertEquals(-1, c.turn)
        assertTrue(c.fire)
        assertFalse(c.thrust)
        t.setKey(TouchControls.Button.RIGHT, true) // both rotate buttons cancel out
        t.read(c)
        assertEquals(0, c.turn)
        t.setKey(TouchControls.Button.LEFT, false)
        t.setKey(TouchControls.Button.THRUST, true)
        t.read(c)
        assertEquals(1, c.turn)
        assertTrue(c.thrust)
        assertFalse(c.special)
        t.setKey(TouchControls.Button.SPECIAL, true)
        t.read(c)
        assertTrue("SPECIAL and FIRE together", c.special && c.fire)
    }

    @Test
    fun theFireRingKeepsClearOfTheScreenEdges() {
        // Artist HUD pass: the FIRE energy ring (1.17 r) used to sit ~12 px from the right and bottom edges
        val f = TouchControls.Button.FIRE.ordinal
        val ring = t.rad[f] * 1.17f
        assertTrue("right edge clear", 2400 - (t.cx[f] + ring) >= 1080 * 0.04f)
        assertTrue("bottom edge clear", 1080 - (t.cy[f] + ring) >= 1080 * 0.04f)
    }

    @Test
    fun edgeMarkersSlideClearOfTheButtonsAndThePauseButton() {
        // Artist HUD pass: the CPU arrow sat on the SPECIAL ring with its distance label hidden under the button
        val out = FloatArray(2)
        val s = TouchControls.Button.SPECIAL.ordinal
        val px = 2300f; val py = 330f; val pr = 66f
        val reach = 60f
        // A marker on the right edge right where SPECIAL is, label pointing back into the screen
        t.clearMarker(2360f, t.cy[s], reach, -100f, 0f, 60f, 1200f, 540f, px, py, pr, out)
        assertFalse("arrow clear", t.covers(out[0], out[1], reach, px, py, pr))
        assertFalse("label clear", t.covers(out[0] - 100f, out[1], 60f, px, py, pr))
        assertTrue("it slid towards the middle, staying near the edge", out[1] < t.cy[s] && out[0] > 1800f)
        // One already clear doesn't move
        t.clearMarker(1200f, 120f, reach, 0f, 80f, 40f, 1200f, 540f, px, py, pr, out)
        assertEquals(1200f, out[0], 0f); assertEquals(120f, out[1], 0f)
        // Bottom-right corner, under every button: still ends somewhere visible and clear
        t.clearMarker(2360f, 1040f, reach, -70f, -70f, 60f, 1200f, 540f, px, py, pr, out)
        assertFalse(t.covers(out[0], out[1], reach, px, py, pr))
        assertTrue(out[0] in 0f..2400f && out[1] in 0f..1080f)
    }
}
