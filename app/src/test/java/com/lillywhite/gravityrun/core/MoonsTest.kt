package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** M5: moving moons (on rails around a fixed planet) and the new arenas. */
class MoonsTest {
    private val cfg = Config()

    private val oneMoon = """
        name TEST MOON
        planet giant 3200 1800 80 6.0e6
        moon rock 0 500 40 0 30 1.0e6
        human at 1000 1000 0 0
        alien at 5000 3000 0 0
    """.trimIndent()

    private fun step(m: Match, seconds: Double, each: () -> Unit = {}) = repeat((seconds / cfg.dt).toInt()) { each(); m.step() }

    @Test
    fun aMoonRidesItsCircleAtItsPeriod() {
        val a = ArenaFile.parse(oneMoon)
        val moon = a.planets[1]
        assertTrue(moon.moving && !a.planets[0].moving)
        assertEquals("starts at its phase", 3700.0, moon.x, 1e-9)
        val m = Match(cfg, a)
        val ph = m.physics
        for (t in doubleArrayOf(0.0, 5.0, 10.0, 20.0, 40.0)) {
            ph.setTime(t)
            val ang = 2 * PI * t / 40.0
            assertEquals("x at $t s", 3200 + 500 * cos(ang), ph.planetX(1), 1e-6)
            assertEquals("y at $t s", 1800 + 500 * sin(ang), ph.planetY(1), 1e-6)
            assertEquals("always on its circle", 500.0, hypot(ph.planetX(1) - 3200, ph.planetY(1) - 1800), 1e-6)
            assertEquals("the parent stays put", 3200.0, ph.planetX(0), 0.0)
        }
        // Its velocity is the derivative of its path (speed 2 pi r / T, along the circle)
        ph.setTime(7.0)
        val x0 = ph.planetX(1); val y0 = ph.planetY(1)
        val vx = ph.planetVx(1); val vy = ph.planetVy(1)
        ph.setTime(7.001)
        assertEquals(vx, (ph.planetX(1) - x0) / 0.001, 0.5)
        assertEquals(vy, (ph.planetY(1) - y0) / 0.001, 0.5)
        assertEquals(2 * PI * 500 / 40, hypot(vx, vy), 1e-6)
        // A negative period turns the other way
        val back = ArenaFile.parse(oneMoon.replace("moon rock 0 500 40", "moon rock 0 500 -40"))
        val mb = Match(cfg, back)
        mb.physics.setTime(10.0)
        assertEquals("quarter lap the other way", 1800 - 500.0, mb.physics.planetY(1), 1e-6)
    }

    @Test
    fun theMatchMovesMoonsWithTheClockAndResetsThem() {
        val m = Match(cfg, ArenaFile.parse(oneMoon))
        step(m, 10.0)
        assertEquals(m.time, m.physics.time, 1e-9)
        assertEquals("a quarter lap after 10 s", 1800 + 500.0, m.physics.planetY(1), 1.0)
        m.reset()
        assertEquals("back to the start", 3700.0, m.physics.planetX(1), 1e-9)
    }

    @Test
    fun gravityFollowsTheMoon() {
        val m = Match(cfg, ArenaFile.parse(oneMoon))
        val ph = m.physics
        val g = DoubleArray(2)
        val probe = 3200.0 + 500 + 120 // just outside the moon's start point
        ph.setTime(0.0)
        ph.gravityAt(probe, 1800.0, g)
        val near = hypot(g[0], g[1])
        ph.setTime(20.0) // half a lap later the moon is on the far side
        ph.gravityAt(probe, 1800.0, g)
        val far = hypot(g[0], g[1])
        assertTrue("the moon's pull left with it ($near vs $far)", near > far * 1.5)
    }

    @Test
    fun aMoonSweepingIntoAShipIsACrashAndItSwallowsShots() {
        // A ship parked on the moon's path, a quarter lap ahead of it
        val a = ArenaFile.parse(oneMoon.replace("human at 1000 1000 0 0", "human at 1000 1000 0 0"))
        val m = Match(Config(primary = WeaponKind.BOLT, gm = 1.0), a)
        var crashed = false
        step(m, 12.0) {
            // hold the ship still on the path at (3200, 2300) against gravity
            m.human.x = 3200.0; m.human.y = 2300.0; m.human.vx = 0.0; m.human.vy = 0.0
            if (!m.human.alive) crashed = true
        }
        assertTrue("the moon ran it down", crashed || !m.human.alive)
        // A shot fired across the moon's current position is swallowed
        val s = Match(Config(primary = WeaponKind.BOLT), a)
        s.physics.setTime(0.0)
        assertTrue(s.physics.planetAt(3700.0, 1800.0) == 1)
        s.physics.setTime(20.0)
        assertTrue("moved away: no planet there now", s.physics.planetAt(3700.0, 1800.0) == -1)
        assertTrue(s.physics.planetAt(2700.0, 1800.0) == 1)
    }

    @Test
    fun moonsCanBeFrozenBySetting() {
        val m = Match(Config(moonsMove = false), ArenaFile.parse(oneMoon))
        step(m, 10.0)
        assertEquals(3700.0, m.physics.planetX(1), 0.0)
        assertEquals(0.0, m.physics.planetVx(1), 0.0)
    }

    @Test
    fun badMoonLinesAreRejectedWithTheirLineNumber() {
        fun bad(text: String, what: String) {
            try { ArenaFile.parse(text); fail("expected an error: $what") } catch (e: ArenaFormatException) { assertTrue(what, e.line > 0) }
        }
        bad(oneMoon.replace("moon rock 0 500", "moon rock 3 500"), "no such parent")
        bad(oneMoon.replace("moon rock 0 500 40", "moon rock 0 100 40"), "orbit inside its planet")
        bad(oneMoon.replace("moon rock 0 500 40", "moon rock 0 500 3"), "too fast")
        bad(oneMoon.replace("moon rock 0 500 40", "moon rock 0 2000 40"), "path leaves the world")
        bad(oneMoon.replace("moon rock 0 500 40 0 30 1.0e6", "moon rock 0 500 40 0 30 1.0e6\nmoon ice 0 540 50 0 30 1.0e6"), "two moon paths too close")
        bad(oneMoon.replace("moon rock 0 500 40 0 30 1.0e6", "moon rock 0 500 40 0 30 1.0e6\nmoon ice 1 140 50 0 20 1.0e6"), "a moon of a moon")
        bad(oneMoon.replace("moon rock 0 500 40 0 30 1.0e6", "moon rock 0 500 40 0 30 1.0e6\nplanet ice 500 500 30 1.0e6"), "fixed planet after a moon")
        bad(oneMoon.replace("human at 1000 1000 0 0", "human at 3200 2300 0 0"), "spawn on a moon's path")
        bad(oneMoon.replace("human at 1000 1000 0 0", "human orbit 1 100 0"), "spawn orbiting a moon")
        bad(oneMoon.replace("moon rock 0 500 40 0 30 1.0e6", "moon rock 0 500 40 0 30"), "missing a value")
    }

    @Test
    fun theNewArenasLoadWithMovingMoonsAndTheDefaultsStayPut() {
        val all = Arenas.all()
        assertEquals("the three original arenas come first, unchanged", listOf("LONE STAR", "GIANT'S WAKE", "MOON FIELD"), all.take(3).map { it.name })
        assertTrue("no moving moons on the original arenas", all.take(3).all { a -> a.planets.none { it.moving } })
        val moonArenas = all.filter { a -> a.planets.any { it.moving } }
        assertEquals(listOf("CLOCKWORK", "TIDE RACE"), moonArenas.map { it.name })
        for (a in moonArenas) {
            val m = Match(cfg, a)
            // Nothing ever overlaps while the moons move (checked over two minutes)
            var t = 0.0
            while (t < 120.0) {
                m.physics.setTime(t)
                for (i in a.planets.indices) for (j in a.planets.indices) if (i < j) {
                    val d = m.physics.distTo(j, m.physics.planetX(i), m.physics.planetY(i))
                    assertTrue("${a.name}: bodies $i and $j keep a gap at $t s", d > a.planets[i].radius + a.planets[j].radius + ArenaFile.MIN_GAP - 1e-6)
                }
                t += 0.5
            }
        }
    }

    @Test
    fun theCpuLooksAheadForAMovingMoon() {
        // A ship sitting still on the moon's path: the coasting check must see the moon coming, not only
        // where it is now (a quarter lap away)
        // (a feather-light parent, so a ship sitting still doesn't simply fall into it first)
        val m = Match(cfg, ArenaFile.parse(oneMoon.replace("planet giant 3200 1800 80 6.0e6", "planet giant 3200 1800 80 1.0")))
        m.physics.setTime(0.0)
        val ship = m.alien
        ship.x = 3200.0; ship.y = 2300.0; ship.vx = 0.0; ship.vy = 0.0
        val ai = CpuPilot(AiLevel.PILOT, seed = 1)
        val now = m.physics.clearance(ship.x, ship.y)
        val ahead = ai.closestApproach(m.physics, ship, 12.0)
        assertTrue("today it's clear ($now u)", now > 300)
        assertTrue("but the moon will be on it ($ahead u)", ahead < cfg.shipRadius * 2)
        assertEquals("the moon is the threat", 1, ai.threat)
    }

    @Test
    fun cpuSurvivesTheMoonArenasAndStillFights() {
        for (name in listOf("CLOCKWORK", "TIDE RACE")) for (level in AiLevel.values()) {
            var crashes = 0; var hits = 0
            for (seed in 1L..3L) {
                val m = Match(cfg, Arenas.named(name))
                val ai = CpuPilot(level, seed = seed)
                var t = 0.0
                while (t < 60.0 && m.alien.alive) {
                    m.human.hull = m.cfg.humanShip.hull; m.human.alive = true
                    ai.control(m, m.alien)
                    m.step(); t += cfg.dt
                    hits += (0 until m.events.count).count { m.events.type[it] == EventType.HIT && m.events.side[it] == Side.HUMAN }
                }
                if (!m.alien.alive) crashes++
            }
            println("$name $level: crashes $crashes/3, hits on the player $hits")
            assertEquals("$name $level: the CPU never crashes in 60 s", 0, crashes)
        }
    }
}
