package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

class PlanetsTest {
    private val cfg = Config()

    private fun arena(vararg planets: Planet) =
        Arena("TEST", planets.toList(), SpawnSpec.At(100.0, 100.0, 0.0, 0.0), SpawnSpec.At(1500.0, 800.0, 0.0, 0.0))

    private val big = Planet(500.0, 450.0, 80.0, 6e6, PlanetLook.GIANT)
    private val small = Planet(1150.0, 300.0, 30.0, 1.2e6, PlanetLook.ROCK)

    @Test
    fun gravityOfSeveralPlanetsIsTheSumOfEach() {
        val both = Physics(cfg, arena(big, small))
        val onlyBig = Physics(cfg, arena(big))
        val onlySmall = Physics(cfg, arena(small))
        val g = DoubleArray(2); val a = DoubleArray(2); val b = DoubleArray(2)
        for ((x, y) in listOf(800.0 to 450.0, 1000.0 to 600.0, 200.0 to 100.0, 1400.0 to 300.0)) {
            both.gravityAt(x, y, g); onlyBig.gravityAt(x, y, a); onlySmall.gravityAt(x, y, b)
            assertEquals(a[0] + b[0], g[0], 1e-9)
            assertEquals(a[1] + b[1], g[1], 1e-9)
        }
        // Midway between two identical planets the pulls cancel
        val twins = Physics(cfg, arena(Planet(500.0, 450.0, 40.0, 3e6, PlanetLook.ROCK), Planet(1100.0, 450.0, 40.0, 3e6, PlanetLook.ROCK)))
        twins.gravityAt(800.0, 450.0, g)
        assertEquals(0.0, g[0], 1e-9); assertEquals(0.0, g[1], 1e-9)
    }

    @Test
    fun theCloserTheHarderItPullsAndHeavierPlanetsPullHarder() {
        val ph = Physics(cfg, arena(big, small))
        assertEquals("inverse square far from the surface", 4.0, ph.pullAt(0, 300.0) / ph.pullAt(0, 600.0), 0.1)
        var last = 0.0
        for (d in listOf(700.0, 500.0, 300.0, 150.0, 100.0)) {
            val p = ph.pullAt(0, d)
            assertTrue("pull grows as you close in ($d: $p)", p > last)
            last = p
        }
        assertTrue("the giant outweighs the rock at the same distance", ph.pullAt(0, 200.0) > ph.pullAt(1, 200.0) * 4)
    }

    @Test
    fun aTinyDensePlanetIsCappedSoItStaysPlayable() {
        val ph = Physics(cfg, arena(Planet(800.0, 450.0, 20.0, 5e7, PlanetLook.ROCK)))
        val g = DoubleArray(2)
        ph.gravityAt(800.0 + 30.0, 450.0, g)
        assertEquals(cfg.maxGravity, hypot(g[0], g[1]), 1e-6)
    }

    @Test
    fun stableOrbitAroundOnePlanetHoldsEnergyWithoutThrust() {
        val ph = Physics(cfg, arena(big))
        val b = Body()
        ph.spawn(SpawnSpec.Orbit(0, 200.0, 90.0), b)
        val e0 = ph.energy(b)
        val period = 2 * PI * 200.0 / ph.circularSpeed(200.0, 0)
        var maxDev = 0.0
        repeat((5 * period / cfg.dt).toInt()) {
            ph.step(b, cfg.dt)
            maxDev = maxOf(maxDev, abs(ph.distTo(0, b.x, b.y) - 200.0))
        }
        assertTrue("radius within 1% over 5 orbits (max dev $maxDev)", maxDev < 2.0)
        assertEquals("energy within 0.1%", e0, ph.energy(b), abs(e0) * 1e-3)
    }

    @Test
    fun energyIsAlsoConservedAmongSeveralPlanets() {
        // A spawn orbit in the Moon Field: the moons perturb it, but the total energy stays put
        val a = Arenas.named("MOON FIELD")
        val ph = Physics(cfg, a)
        val b = Body()
        ph.spawn(a.human, b)
        val e0 = ph.energy(b)
        var minClear = Double.MAX_VALUE
        repeat((20.0 / cfg.dt).toInt()) { ph.step(b, cfg.dt); minClear = minOf(minClear, ph.clearance(b.x, b.y)) }
        assertTrue("never touched a surface (closest $minClear)", minClear > 0)
        assertEquals("energy within 1% after 20 s", e0, ph.energy(b), abs(e0) * 0.01)
    }

    @Test
    fun touchingAnyPlanetSurfaceIsACrash() {
        val a = Arenas.named("MOON FIELD")
        val m = Match(Config(primary = WeaponKind.BOLT), a)
        val moon = a.planets[4] // the small rock, bottom right
        // Park the human, at rest, just above the moon's surface; the alien far away
        m.human.x = moon.x; m.human.y = moon.y - moon.radius - m.cfg.shipRadius
        m.human.vx = 0.0; m.human.vy = 0.0
        m.physics.prime(m.human)
        var guard = 0
        while (m.human.alive && guard++ < 240) m.step()
        assertFalse("crashed into the moon", m.human.alive)
        assertEquals(Outcome.ALIEN_WINS, m.outcome)
        assertEquals(1, (0 until a.planets.size).count { m.physics.distTo(it, m.human.x, m.human.y) < a.planets[it].radius + m.cfg.shipRadius })
    }

    @Test
    fun flyingPastAPlanetCloseUpIsFine() {
        val ph = Physics(cfg, arena(big))
        assertEquals(-1, ph.planetAt(big.x + big.radius + 20, big.y, cfg.shipRadius * 0.5))
        assertEquals(0, ph.planetAt(big.x + big.radius + 10, big.y, cfg.shipRadius * 0.5))
        assertEquals(20.0, ph.clearance(big.x + big.radius + 20, big.y), 1e-9)
    }

    @Test
    fun shotsCurveAroundPlanetsAndPlanetsSwallowShots() {
        val m = Match(Config(primary = WeaponKind.BOLT), arena(big))
        val s = m.human
        // Fire straight along +x, passing 150 u above the giant
        s.x = 200.0; s.y = big.y - 150; s.vx = 0.0; s.vy = 0.0; s.heading = 0.0
        m.physics.prime(s)
        m.alien.alive = false
        assertTrue(m.fire(s))
        val shot = m.shots.first { it.active }
        var maxDrop = 0.0
        repeat(120) { m.step(); if (shot.active) maxDrop = maxOf(maxDrop, shot.y - (big.y - 150)) }
        assertTrue("bent down towards the giant by ${"%.0f".format(maxDrop)} u", maxDrop > 30)

        // Aimed straight at it: swallowed at the surface
        val m2 = Match(Config(primary = WeaponKind.BOLT), arena(big))
        m2.human.x = 200.0; m2.human.y = big.y; m2.human.vx = 0.0; m2.human.vy = 0.0; m2.human.heading = 0.0
        m2.physics.prime(m2.human)
        m2.fire(m2.human)
        var absorbed = 0
        repeat(120) { m2.step(); absorbed += m2.events.count(EventType.ABSORBED) }
        assertEquals(1, absorbed)
    }

    @Test
    fun gravityIsSmoothAcrossTheWrappedEdge() {
        // A planet near the left edge pulls a body just inside the right edge towards the edge (+x)
        val ph = Physics(cfg, arena(Planet(120.0, 450.0, 40.0, 3e6, PlanetLook.ICE)))
        val g = DoubleArray(2)
        ph.gravityAt(cfg.width - 1.0, 450.0, g)
        assertTrue("pulled across the edge, not back across the arena", g[0] > 0)
        // Either side of the seam (0.002 u apart) the pull is the same
        val a = DoubleArray(2); val b = DoubleArray(2)
        ph.gravityAt(cfg.width - 0.001, 450.0, a)
        ph.gravityAt(0.001, 450.0, b)
        assertEquals("continuous at the seam", a[0], b[0], abs(a[0]) * 1e-4)
    }

    @Test
    fun gravityRingIsWherePullEqualsThrust() {
        val ph = Physics(cfg, arena(big, small))
        val r = ph.holdRadius(0, cfg.humanShip.thrust)
        assertEquals(cfg.humanShip.thrust, ph.pullAt(0, r), 0.5)
        assertTrue(r > big.radius)
        assertTrue("further out than the ring the pull is weaker", ph.pullAt(0, r + 10) < cfg.humanShip.thrust)
        val weak = Physics(cfg, arena(Planet(800.0, 450.0, 40.0, 1e5, PlanetLook.ROCK)))
        assertEquals("too light for a ring", 0.0, weak.holdRadius(0, cfg.humanShip.thrust), 0.0)
    }

    @Test
    fun slingshotPastAPlanetChangesSpeedAndDirection() {
        // A fly-by of a planet that isn't fixed in the frame isn't possible here (planets are static), but
        // a close pass still bends the path hard: a "gravity assist" turn of more than 30 degrees
        val ph = Physics(cfg, arena(big))
        val b = Body()
        b.x = 150.0; b.y = big.y - 160; b.vx = 300.0; b.vy = 0.0
        ph.prime(b)
        var minClear = Double.MAX_VALUE
        repeat((2.5 / cfg.dt).toInt()) { ph.step(b, cfg.dt); minClear = minOf(minClear, ph.clearance(b.x, b.y)) }
        val turn = Math.toDegrees(kotlin.math.atan2(b.vy, b.vx))
        assertTrue("didn't crash (closest $minClear)", minClear > 0)
        assertTrue("turned ${"%.0f".format(turn)} degrees", abs(turn) > 30)
    }
}
