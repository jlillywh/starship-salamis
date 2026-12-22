package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

class CpuPilotTest {
    private fun put(m: Match, s: Ship, x: Double, y: Double, vx: Double, vy: Double, heading: Double) {
        s.x = x; s.y = y; s.vx = vx; s.vy = vy; s.heading = heading; m.physics.prime(s)
    }

    @Test
    fun interceptTimeLeadsAMovingTarget() {
        // Target 400 ahead on +x, crossing at 100/s on +y, shots at 400/s
        val t = CpuPilot.interceptTime(400.0, 0.0, 0.0, 100.0, 400.0)
        assertNotNull(t)
        val tt = t!!
        // The shot covers 400*t = distance to the target's future spot
        assertEquals(400.0 * tt, kotlin.math.hypot(400.0, 100.0 * tt), 1e-6)
        // A target running away faster than the shot can't be caught
        assertNull(CpuPilot.interceptTime(400.0, 0.0, 500.0, 0.0, 400.0))
    }

    @Test
    fun attacksByAimingAheadOfACrossingFoe() {
        val m = Match()
        val ai = CpuPilot(AiLevel.ACE, seed = 7)
        // A safe high orbit, foe 300 units to the right moving down (+y) relative to us
        val v = m.physics.circularSpeed(350.0)
        put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, 0.0)
        put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 120.0, 0.0)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.ATTACK, ai.mode)
        val direct = atan2(0.0, 300.0)
        assertTrue("leads below the foe (heading ${ai.targetHeading})", ai.targetHeading > direct + 0.1)
    }

    @Test
    fun turnsTowardsTheTargetAndFiresOnlyWhenAligned() {
        val m = Match()
        val ai = CpuPilot(AiLevel.ACE, seed = 3)
        val v = m.physics.circularSpeed(350.0)
        // Foe dead ahead on the same orbit line, same velocity: the aim is straight at it (heading 0)
        put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, PI / 2) // nose pointing 90 deg off
        put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 0.0, 0.0)
        ai.control(m, m.alien)
        val c = m.alien.controls
        assertEquals("turns anticlockwise towards heading 0", -1, c.turn)
        assertFalse("doesn't fire while misaligned", c.fire)
        m.alien.heading = ai.targetHeading
        ai.control(m, m.alien)
        assertTrue("fires when aligned", c.fire)
        m.alien.cooldown = 0.2
        ai.control(m, m.alien)
        assertFalse("respects the cooldown", c.fire)
    }

    @Test
    fun evadesWhenItsPathHitsTheStar() {
        val m = Match()
        val ai = CpuPilot(AiLevel.PILOT)
        // Falling straight at the star from 200 units out, foe right there to tempt it
        put(m, m.alien, m.cfg.cx + 200, m.cfg.cy, -150.0, 0.0, PI)
        put(m, m.human, m.cfg.cx + 200, m.cfg.cy - 150, 0.0, 0.0, 0.0)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.EVADE, ai.mode)
        // Target heading points away from the star (has a +x, outward component)
        assertTrue("heads outward: ${ai.targetHeading}", abs(ai.targetHeading) < PI / 2)
        m.alien.heading = ai.targetHeading
        ai.control(m, m.alien)
        assertTrue(m.alien.controls.thrust)
        assertFalse(m.alien.controls.fire)
    }

    @Test
    fun cpuSurvivesAndScoresAgainstASittingDuck() {
        // Integration: the human never touches the controls; the CPU must not fall into the star
        // and should land hits within 60 s.
        for (level in AiLevel.values()) {
            val m = Match()
            val ai = CpuPilot(level, seed = 11)
            var t = 0.0
            while (t < 60.0 && m.outcome == Outcome.PLAYING) {
                ai.control(m, m.alien)
                m.step()
                t += m.cfg.dt
            }
            assertTrue("$level stays alive", m.alien.alive)
            assertTrue("$level hits the passive human (hull ${m.human.hull})", m.human.hull < m.cfg.hull)
        }
    }

    @Test
    fun cpuVsCpuNeverBreaksTheSimulation() {
        val m = Match()
        val a = CpuPilot(AiLevel.PILOT, seed = 1)
        val b = CpuPilot(AiLevel.PILOT, seed = 2)
        repeat((90.0 / m.cfg.dt).toInt()) {
            a.control(m, m.human)
            b.control(m, m.alien)
            m.step()
            for (s in arrayOf(m.human, m.alien)) {
                assertTrue(s.x.isFinite() && s.y.isFinite())
                assertTrue(s.x in 0.0..m.cfg.width && s.y in 0.0..m.cfg.height)
            }
        }
    }
}
