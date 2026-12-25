package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * CEO 4c47a2b4: after a kill the next bout starts each ship where its side's ship was when the last bout ended,
 * not at the fixed arena spawns; but never inside a planet, never on a course that crashes at once, never on top
 * of the other ship, and with a short shield when the two start close together.
 */
class CarrySpawnTest {
    private val cfg = Config()

    private fun gap(m: Match, ax: Double, ay: Double, bx: Double, by: Double) =
        hypot(m.physics.wrapDx(ax, bx), m.physics.wrapDy(ay, by))

    /** Starts bout 1, parks the winner at (wx, wy) and the loser at (lx, ly), kills the loser, settles it. */
    private fun boutEndingAt(arena: Arena, wx: Double, wy: Double, lx: Double, ly: Double, c: Config = cfg): Pair<FleetBattle, Match> {
        val m = Match(c, arena); val b = FleetBattle(c)
        b.choose(Side.ALIEN, b.alien.ships[0]); b.choose(Side.HUMAN, b.human.ships[0])
        assertTrue(b.startBout(m))
        m.human.x = wx; m.human.y = wy; m.human.vx = 0.0; m.human.vy = 0.0; m.physics.prime(m.human)
        m.alien.x = lx; m.alien.y = ly; m.alien.hull = 0; m.alien.alive = false
        m.step()
        assertEquals(Outcome.HUMAN_WINS, m.outcome)
        assertTrue(b.endBout(m))
        b.choose(Side.ALIEN, b.alien.ships[1])
        return b to m
    }

    /** A spot well clear of every planet in [arena], searched on a coarse grid. */
    private fun openSpot(m: Match, skipNear: DoubleArray? = null, apart: Double = 0.0): DoubleArray {
        for (gx in 1 until 20) for (gy in 1 until 20) {
            val x = cfg.width * gx / 20; val y = cfg.height * gy / 20
            if (skipNear != null && gap(m, x, y, skipNear[0], skipNear[1]) < apart) continue
            if (m.safeSpawn(x, y, null) && m.physics.clearance(x, y) > 400) return doubleArrayOf(x, y)
        }
        error("no open spot")
    }

    @Test
    fun theNextBoutStartsWhereTheLastOneEnded() {
        for (arena in Arenas.all()) {
            val probe = Match(cfg, arena)
            val w = openSpot(probe); val l = openSpot(probe, skipNear = w, apart = cfg.spawnMinSeparation + 300)
            val (b, m) = boutEndingAt(arena, w[0], w[1], l[0], l[1])
            assertTrue(b.startBout(m))
            // the bout's last step still moves the winner a hair, so the recorded end spot is the reference
            assertEquals("${arena.name}: end spot recorded", 0.0, gap(m, w[0], w[1], b.humanEndX, b.humanEndY), 1.0)
            assertEquals("${arena.name}: winner stays put (x)", b.humanEndX, m.human.x, 1e-9)
            assertEquals("${arena.name}: winner stays put (y)", b.humanEndY, m.human.y, 1e-9)
            assertEquals("${arena.name}: newcomer where its side's ship went down", 0.0, gap(m, b.alienEndX, b.alienEndY, m.alien.x, m.alien.y), 1e-9)
            val expect = if (gap(m, m.human.x, m.human.y, m.alien.x, m.alien.y) < cfg.spawnShieldRange) cfg.spawnShieldSeconds else 0.0
            assertTrue("${arena.name}: shield only when they start close", m.human.shield == expect && m.alien.shield == expect)
            assertTrue("${arena.name}: not the arena spawn", gap(m, m.alien.x, m.alien.y, Match(cfg, arena).alien.x, Match(cfg, arena).alien.y) > 1.0)
        }
    }

    @Test
    fun aCrashSiteMovesTheNewcomerToTheNearestSafeSpot() {
        var checked = 0
        for (arena in Arenas.all()) for (pi in arena.planets.indices) {
            val probe = Match(cfg, arena)
            if (arena.planets[pi].orbit != null) continue
            val p = arena.planets[pi]
            val w = openSpot(probe)
            if (gap(probe, w[0], w[1], p.x, p.y) < p.radius + cfg.spawnMinSeparation + 500) continue // keep the winner out of the search
            val (b, m) = boutEndingAt(arena, w[0], w[1], p.x, p.y) // the loser died at the planet's centre
            assertTrue(b.startBout(m))
            val a = m.alien
            assertTrue("${arena.name} planet $pi: clear of every surface", m.physics.clearance(a.x, a.y) >= cfg.spawnClearance - 1e-9)
            assertTrue("${arena.name} planet $pi: close to where it went down",
                gap(m, a.x, a.y, p.x, p.y) <= p.radius + cfg.spawnClearance + 2 * cfg.spawnSearchStep + 1e-6)
            // and no well that kills at once: coasting the safe-check time does not crash
            for (k in 0 until (cfg.spawnSafeSeconds / cfg.dt).toInt()) { m.step(); assertTrue("${arena.name} planet $pi: survives the start", a.alive) }
            checked++
        }
        assertTrue("crash sites checked: $checked", checked >= 5)
    }

    @Test
    fun shipsNeverStartOnTopOfEachOtherAndCloseStartsAreShielded() {
        val arena = Arenas.all().first()
        val probe = Match(cfg, arena)
        val w = openSpot(probe)
        val (b, m) = boutEndingAt(arena, w[0], w[1], w[0] + 10, w[1]) // the loser went down right beside the winner
        assertTrue(b.startBout(m))
        val d = gap(m, m.human.x, m.human.y, m.alien.x, m.alien.y)
        assertTrue("apart: $d", d >= cfg.spawnMinSeparation - 1e-6)
        assertTrue("close start -> both shielded", m.human.shield == cfg.spawnShieldSeconds && m.alien.shield == cfg.spawnShieldSeconds)
        // shielded: a ram does no damage; once the shield is gone damage counts again
        val hull = m.human.hull
        m.alien.x = m.human.x + cfg.shipRadius; m.alien.y = m.human.y
        m.step()
        assertEquals("no damage while shielded", hull, m.human.hull)
        val shieldSteps = (cfg.spawnShieldSeconds / cfg.dt).toInt() + 2
        repeat(shieldSteps) { m.human.x = w[0]; m.human.y = w[1]; m.human.vx = 0.0; m.human.vy = 0.0; m.alien.x = w[0] + 3000; m.alien.y = w[1]; m.step() }
        assertEquals(0.0, m.human.shield, 0.0)
        m.alien.x = m.human.x + cfg.shipRadius; m.alien.y = m.human.y; m.alien.vx = 0.0; m.alien.vy = 0.0
        m.step()
        assertTrue("shield over -> the ram hurts", m.human.hull < hull)
    }

    @Test
    fun theFirstBoutAndTheOffSwitchUseTheArenaSpawns() {
        val arena = Arenas.all().first()
        val fresh = Match(cfg, arena)
        val m = Match(cfg, arena); val b = FleetBattle(cfg)
        b.choose(Side.ALIEN, b.alien.ships[0]); b.choose(Side.HUMAN, b.human.ships[0]); b.startBout(m)
        assertEquals(fresh.human.x, m.human.x, 0.0); assertEquals(fresh.alien.y, m.alien.y, 0.0)
        val off = cfg.copy(carryPositions = false)
        val w = openSpot(fresh)
        val (b2, m2) = boutEndingAt(arena, w[0], w[1], w[0] + 2500, w[1], off)
        assertTrue(b2.startBout(m2))
        assertEquals("off: arena spawn", fresh.human.x, m2.human.x, 0.0)
        assertEquals("off: arena spawn", fresh.alien.x, m2.alien.x, 0.0)
    }

    @Test
    fun afterADrawBothNewcomersStartSafelyApartNearWhereTheyWentDown() {
        // both ships went down together inside the same planet (a mutual crash): nobody carries over, both
        // newcomers are placed from the crash site, and neither may start in the planet, on a doomed course or
        // on top of the other
        var checked = 0
        for (arena in Arenas.all()) for (pi in arena.planets.indices) {
            val p = arena.planets[pi]
            if (p.orbit != null) continue
            val m = Match(cfg, arena); val b = FleetBattle(cfg)
            b.choose(Side.ALIEN, b.alien.ships[0]); b.choose(Side.HUMAN, b.human.ships[0])
            assertTrue(b.startBout(m))
            for (s in arrayOf(m.human, m.alien)) { s.x = p.x; s.y = p.y; s.hull = 0; s.alive = false }
            m.step()
            assertEquals("${arena.name} planet $pi: a draw", Outcome.DRAW, m.outcome)
            assertTrue(b.endBout(m))
            assertTrue("both ships lost", !b.human.ships[0].alive && !b.alien.ships[0].alive)
            b.choose(Side.ALIEN, b.alien.ships[1]); b.choose(Side.HUMAN, b.human.ships[1])
            assertTrue(b.startBout(m))
            val h = m.human; val a = m.alien
            for (s in arrayOf(h, a)) assertTrue("${arena.name} planet $pi: clear of every surface",
                m.physics.clearance(s.x, s.y) >= cfg.spawnClearance - 1e-9)
            assertTrue("${arena.name} planet $pi: the player's newcomer starts near the crash site",
                gap(m, h.x, h.y, p.x, p.y) <= p.radius + cfg.spawnClearance + 2 * cfg.spawnSearchStep + 1e-6)
            assertTrue("${arena.name} planet $pi: apart", gap(m, h.x, h.y, a.x, a.y) >= cfg.spawnMinSeparation - 1e-6)
            assertTrue("${arena.name} planet $pi: full hulls for both newcomers",
                h.hull == b.human.ships[1].type.profile.hull && a.hull == b.alien.ships[1].type.profile.hull)
            for (k in 0 until (cfg.spawnSafeSeconds / cfg.dt).toInt()) {
                m.step(); assertTrue("${arena.name} planet $pi: both survive the start", h.alive && a.alive)
            }
            checked++
        }
        assertTrue("crash sites checked: $checked", checked >= 5)
    }

    @Test
    fun everyArenasFixedSpawnsMeetTheSameSafetyRulesAsCarriedStarts() {
        // the first bout uses the arena file's spawns: they must be as safe as a carried start (clear of every
        // surface, the minimum gap apart, and a hands-off coast through the safe-check time does not crash),
        // with moons moving and on either fleet's ships
        for (arena in Arenas.all()) for (t in 0 until 2) {
            val m = Match(cfg, arena)
            for ((s, f) in listOf(m.human to cfg.humanFleet, m.alien to cfg.alienFleet)) {
                val type = f[t * (f.size - 1)]; s.type = type; s.profile = type.profile; s.weapon = type.special
            }
            m.reset()
            val h = m.human; val a = m.alien
            for (s in arrayOf(h, a)) assertTrue("${arena.name}: ${s.side} spawn clear of every surface " +
                "(${m.physics.clearance(s.x, s.y)})", m.physics.clearance(s.x, s.y) >= cfg.spawnClearance)
            // the arena files place their ships by design (CLOCKWORK 1.8k and TIDE RACE 1.35k apart, under the
            // 2000 u carried-start gap; see ROADMAP Open CEO Questions); they must still start beyond twice a
            // blaster shot's reach, so neither can hit the other from where it starts
            val d = gap(m, h.x, h.y, a.x, a.y)
            if (t == 0) println("${arena.name}: arena spawns %.0f u apart".format(d))
            assertTrue("${arena.name}: spawns apart ($d)", d >= 2 * cfg.muzzleSpeed * cfg.shotLife)
            for (k in 0 until (cfg.spawnSafeSeconds / cfg.dt).toInt()) {
                m.step(); assertTrue("${arena.name}: both survive a hands-off start", h.alive && a.alive)
            }
        }
    }
}
