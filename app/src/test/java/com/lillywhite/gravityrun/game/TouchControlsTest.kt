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
}
