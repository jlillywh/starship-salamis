package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.Controls
import com.lillywhite.gravityrun.game.TouchControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Main.kt's mouse routing and loop timing (Next 5): only faults a player would notice. */
class MouseAndClockTest {
    private val controls = TouchControls().apply { layout(1280, 720) }
    private val mouse = MouseRouter(controls)
    private val fire = TouchControls.Button.FIRE.ordinal
    private val thrust = TouchControls.Button.THRUST.ordinal

    @Test
    fun altTabbingAwayWithTheMouseOnFireLetsGo() {
        // Regression: the release went to the other window, so FIRE (or THRUST) stayed held after Alt+Tab or
        // minimising: the fuse shell never detonated and the ship kept firing
        mouse.press(controls.cx[fire], controls.cy[fire])
        val c = Controls()
        controls.read(c)
        assertTrue("held while the button is down", c.fire)
        mouse.cancel() // focus lost
        controls.read(c)
        assertFalse("let go", c.fire)
        for (b in TouchControls.Button.values()) assertFalse("$b", controls.pressed(b))
        assertFalse(mouse.down)
        mouse.cancel() // a second focus event is harmless
        // the next click works as usual
        mouse.press(controls.cx[thrust], controls.cy[thrust])
        assertTrue(controls.pressed(TouchControls.Button.THRUST))
        mouse.release(controls.cx[thrust], controls.cy[thrust])
        assertFalse(controls.pressed(TouchControls.Button.THRUST))
    }

    @Test
    fun aDragOrReleaseWithoutAPressDoesNothing() {
        // a press that started outside the canvas (title bar, another window) then dragged in must not fire
        mouse.drag(controls.cx[fire], controls.cy[fire])
        mouse.release(controls.cx[fire], controls.cy[fire])
        for (b in TouchControls.Button.values()) assertFalse("$b", controls.pressed(b))
    }

    @Test
    fun theLoopRunsAtTrueSpeed() {
        // 60 fps frames with jitter: 10 s of frames gives 10 s of game, within one step
        val dt = 1.0 / 120
        val clock = FrameClock(dt)
        var t = 0L
        clock.steps(t)
        var steps = 0
        val rng = java.util.Random(3)
        repeat(600) {
            t += (16_666_667 + (rng.nextGaussian() * 2_000_000).toLong())
            steps += clock.steps(t)
        }
        assertEquals(t / 1e9 / dt, steps.toDouble(), 1.0)
    }

    @Test
    fun aStallDoesNotFastForwardTheGame() {
        // a 3 s freeze (window drag, a slow machine) must not run 3 s of unseen play in one burst
        val dt = 1.0 / 120
        val clock = FrameClock(dt)
        clock.steps(0L)
        val n = clock.steps(3_000_000_000L)
        assertTrue("caught up at most 0.1 s ($n steps)", n <= 12)
        // and a clock that goes backwards (it can, across a suspend) runs nothing rather than crashing
        assertEquals(0, clock.steps(1_000_000_000L))
        assertTrue("then carries on", clock.steps(1_020_000_000L) in 1..3)
    }

    @Test
    fun aSlowFrameDoesNotSleep() {
        assertEquals(16L, FrameClock.sleepMs(1000.0 / 60, 0.4))
        assertEquals("over budget: no sleep", 0L, FrameClock.sleepMs(1000.0 / 60, 25.0))
    }
}
