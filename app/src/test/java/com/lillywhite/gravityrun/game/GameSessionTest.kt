package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    private val input = TouchControls().apply { layout(2400, 1080) }
    private val session = GameSession(cpu = CpuPilot(AiLevel.PILOT, seed = 5))
    private val m = session.match

    private fun ticks(seconds: Double) = repeat((seconds / m.cfg.dt).toInt()) { session.tick(input) }

    /** End the round fast: the human stops dead and drops into the star. */
    private fun loseRound() {
        m.human.vx = 0.0; m.human.vy = 0.0
        var guard = 0
        while (m.outcome == Outcome.PLAYING && guard++ < 2000) session.tick(input)
        assertTrue(m.outcome != Outcome.PLAYING)
    }

    @Test
    fun buttonsFlyTheHumanShip() {
        input.setKey(TouchControls.Button.RIGHT, true)
        input.setKey(TouchControls.Button.THRUST, true)
        val h0 = m.human.heading
        session.tick(input)
        assertEquals(1, m.human.controls.turn)
        assertTrue(m.human.thrusting)
        assertTrue(m.human.heading > h0)
    }

    @Test
    fun tapsDuringPlayDoNothing() {
        input.tapped = true
        session.tick(input)
        assertFalse("the tap is consumed", input.tapped)
        assertEquals(1, session.round)
    }

    @Test
    fun tapRestartsOnlyOnceTheResultScreenIsUp() {
        loseRound()
        // A tap right as the round ends (before the overlay) is ignored, and doesn't linger
        input.tapped = true
        session.tick(input)
        assertTrue(m.outcome != Outcome.PLAYING)
        ticks(Renderer.OVERLAY_DELAY + 0.1)
        assertTrue("the earlier tap did not restart later", m.outcome != Outcome.PLAYING)
        // A tap on the result screen starts round 2 with full hull
        input.tapped = true
        session.tick(input)
        assertEquals(Outcome.PLAYING, m.outcome)
        assertEquals(2, session.round)
        assertTrue(m.human.alive && m.alien.alive)
        assertEquals(m.cfg.hull, m.human.hull)
    }
}
