package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

class PhysicsTest {
    private val cfg = Config()
    private val ph = Physics(cfg)

    private fun body(x: Double, y: Double, vx: Double, vy: Double) = Body().also {
        it.x = x; it.y = y; it.vx = vx; it.vy = vy; ph.prime(it)
    }

    @Test
    fun gravityPointsAtTheStarWithInverseSquareStrength() {
        val g = DoubleArray(2)
        val r = 300.0
        ph.gravityAt(cfg.cx + r, cfg.cy, g)
        assertTrue("pulls towards -x", g[0] < 0)
        assertEquals(0.0, g[1], 1e-9)
        // Far from the softening length it is plain Newton: GM / r^2 (within 1%)
        assertEquals(cfg.gm / (r * r), -g[0], cfg.gm / (r * r) * 0.01)
        // Doubling the distance quarters the pull
        val g2 = DoubleArray(2)
        ph.gravityAt(cfg.cx, cfg.cy - 2 * r / 1.5, g2) // 400 units straight up
        ph.gravityAt(cfg.cx, cfg.cy - r / 1.5, g) // 200 units straight up
        assertTrue("pulls down (+y) from above", g[1] > 0)
        assertEquals(4.0, g[1] / g2[1], 0.05)
    }

    @Test
    fun gravityStaysFiniteAtTheCentre() {
        val g = DoubleArray(2)
        ph.gravityAt(cfg.cx, cfg.cy, g)
        assertEquals(0.0, g[0], 1e-9)
        assertEquals(0.0, g[1], 1e-9)
    }

    @Test
    fun circularOrbitKeepsRadiusAndEnergyOverFiveOrbits() {
        val r = 250.0
        val v = ph.circularSpeed(r)
        val b = body(cfg.cx + r, cfg.cy, 0.0, v)
        val e0 = ph.energy(b)
        val period = 2 * PI * r / v
        val steps = (5 * period / cfg.dt).toInt()
        var maxDev = 0.0
        repeat(steps) {
            ph.step(b, cfg.dt)
            maxDev = maxOf(maxDev, abs(ph.distToStar(b.x, b.y) - r))
        }
        assertTrue("radius stays within 1% (max dev $maxDev)", maxDev < r * 0.01)
        assertEquals("energy conserved within 0.1%", e0, ph.energy(b), abs(e0) * 1e-3)
    }

    @Test
    fun eccentricOrbitConservesEnergyAndAngularMomentumWithoutThrust() {
        // Slower than circular: an ellipse that dives to ~100 units from the centre
        val b = body(cfg.cx, cfg.cy - 350.0, ph.circularSpeed(350.0) * 0.7, 0.0)
        val e0 = ph.energy(b)
        fun lz() = (b.x - cfg.cx) * b.vy - (b.y - cfg.cy) * b.vx
        val l0 = lz()
        var minR = Double.MAX_VALUE
        repeat((40.0 / cfg.dt).toInt()) { // 40 s: several orbits
            ph.step(b, cfg.dt)
            minR = minOf(minR, ph.distToStar(b.x, b.y))
        }
        assertTrue("the orbit really is eccentric (periapsis $minR)", minR < 200)
        assertEquals("energy within 2% after 40 s", e0, ph.energy(b), abs(e0) * 0.02)
        assertEquals("angular momentum within 0.1%", l0, lz(), abs(l0) * 1e-3)
    }

    @Test
    fun thrustAddsEnergy() {
        val r = 250.0
        val v = ph.circularSpeed(r)
        val b = body(cfg.cx + r, cfg.cy, 0.0, v)
        val e0 = ph.energy(b)
        repeat(60) { ph.step(b, cfg.dt, 0.0, cfg.humanShip.thrust) } // prograde burn (+y here)
        assertTrue(ph.energy(b) > e0 + 1000)
    }

    @Test
    fun bodiesWrapAtEveryEdge() {
        val right = body(cfg.width - 1.0, 100.0, 600.0, 0.0)
        ph.step(right, cfg.dt)
        assertTrue("wrapped to the left edge: x=${right.x}", right.x in 0.0..10.0)

        val left = body(1.0, 100.0, -600.0, 0.0)
        ph.step(left, cfg.dt)
        assertTrue("wrapped to the right edge: x=${left.x}", left.x in cfg.width - 10.0..cfg.width)

        val bottom = body(100.0, cfg.height - 1.0, 0.0, 600.0)
        ph.step(bottom, cfg.dt)
        assertTrue("wrapped to the top: y=${bottom.y}", bottom.y in 0.0..10.0)

        val top = body(100.0, 1.0, 0.0, -600.0)
        ph.step(top, cfg.dt)
        assertTrue("wrapped to the bottom: y=${top.y}", top.y in cfg.height - 10.0..cfg.height)

        // Wrapped bodies stay inside the arena and keep their velocity
        assertEquals(-600.0, top.vy, 1.0)
    }

    @Test
    fun wrapAwareOffsetsTakeTheShortWay() {
        assertEquals(20.0, ph.wrapDx(cfg.width - 10.0, 10.0), 1e-9)
        assertEquals(-20.0, ph.wrapDx(10.0, cfg.width - 10.0), 1e-9)
        assertEquals(30.0, ph.wrapDy(cfg.height - 10.0, 20.0), 1e-9)
        assertEquals(100.0, ph.wrapDx(100.0, 200.0), 1e-9)
    }

    @Test
    fun circularSpeedMatchesTheForce() {
        val r = 300.0
        val g = DoubleArray(2)
        ph.gravityAt(cfg.cx + r, cfg.cy, g)
        val v = ph.circularSpeed(r)
        assertEquals(sqrt(-g[0] * r), v, 1e-9)
    }
}
