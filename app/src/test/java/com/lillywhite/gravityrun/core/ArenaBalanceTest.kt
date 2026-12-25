package com.lillywhite.gravityrun.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M5 polish (night 2026-12-23): every arena, moving moons included, stays fair. Ace flies both ships over
 * all 16 ship-type pairings from both spawn points. Per arena: the human fleet's bout win rate, the win rate
 * of whoever starts at the arena's first spawn point (a layout that favours one spawn is unfair even when the
 * sides are swapped), how many ships fly into a planet or moon, and how many bouts run out of time.
 */
class ArenaBalanceTest {
    data class Stats(val human: Double, val firstSpawn: Double, val crashesPerBout: Double, val timeouts: Double, val meanLen: Double)

    /** One bout's result: human score, whether flipped, crashes, timed out, length (s). */
    private class Bout(val r: Double, val flip: Boolean, val crashes: Int, val timeout: Boolean, val len: Double)

    private fun measure(cfg: Config, base: Arena, perOrientation: Int, seed: Long): Stats {
        var human = 0.0; var first = 0.0; var crashes = 0; var timeouts = 0; var len = 0.0; var n = 0
        val types = cfg.alienFleet.size
        // every bout is independent (own Match, own seeds): simulate them on a few threads, add up in order
        val bouts = InOrder.map(cfg.humanFleet.size * types * 2 * perOrientation) { k ->
            val hi = k / (2 * perOrientation) / types; val ai = k / (2 * perOrientation) % types; val o = k % (2 * perOrientation)
            val ht = cfg.humanFleet[hi]; val at = cfg.alienFleet[ai]
            val flip = o % 2 == 1
            val arena = if (flip) Arena(base.name, base.planets, base.alien, base.human) else base
            val m = Match(cfg, arena)
            for ((s, t) in listOf(m.human to ht, m.alien to at)) { s.type = t; s.profile = t.profile; s.weapon = t.special }
            m.reset()
            val h = CpuPilot(AiLevel.ACE, seed = seed * 7 + 100L + k)
            val a = CpuPilot(AiLevel.ACE, seed = seed * 7 + 500L + k)
            var t = 0.0
            var crashed = 0
            val wasAlive = booleanArrayOf(true, true)
            while (t < LIMIT && m.outcome == Outcome.PLAYING) {
                h.control(m, m.human); a.control(m, m.alien); m.step(); t += cfg.dt
                for ((j, s) in listOf(m.human, m.alien).withIndex()) {
                    if (wasAlive[j] && !s.alive && m.physics.planetAt(s.x, s.y, cfg.shipRadius * 0.5) >= 0) crashed++
                    wasAlive[j] = s.alive
                }
            }
            val r = when (m.outcome) {
                Outcome.HUMAN_WINS -> 1.0
                Outcome.ALIEN_WINS -> 0.0
                Outcome.DRAW -> 0.5
                Outcome.PLAYING -> {
                    val hf = m.human.hull.toDouble() / ht.profile.hull
                    val af = m.alien.hull.toDouble() / at.profile.hull
                    if (hf > af + 1e-9) 1.0 else if (af > hf + 1e-9) 0.0 else 0.5
                }
            }
            Bout(r, flip, crashed, m.outcome == Outcome.PLAYING, t)
        }
        for (b in bouts) {
            if (b.timeout) timeouts++
            crashes += b.crashes
            human += b.r
            first += if (b.flip) 1 - b.r else b.r // the human starts at the first spawn unless flipped
            len += b.len; n++
        }
        return Stats(human / n, first / n, crashes.toDouble() / n, timeouts.toDouble() / n, len / n)
    }

    @Test
    fun everyArenaIsFairToBothFleetsAndBothSpawns() {
        val cfg = Config()
        var all = 0.0; var count = 0
        for (arena in Arenas.all()) {
            val s = measure(cfg, arena, perOrientation = 2, seed = 2026)
            all += s.human; count++
            println("${arena.name}: human %.3f, first spawn %.3f, crashes/bout %.2f, timeouts %.2f, mean %.0f s"
                .format(s.human, s.firstSpawn, s.crashesPerBout, s.timeouts, s.meanLen))
            // 64 bouts per arena: one standard error is about 0.06, so 0.30-0.70 is a clear unfairness, not luck
            assertTrue("${arena.name}: human fleet ${s.human}", s.human in 0.30..0.70)
            assertTrue("${arena.name}: first spawn ${s.firstSpawn}", s.firstSpawn in 0.30..0.70)
            // the Ace should win by fighting, not by the other ship flying into a world
            assertTrue("${arena.name}: crashes ${s.crashesPerBout}", s.crashesPerBout <= 0.25)
            assertTrue("${arena.name}: timeouts ${s.timeouts}", s.timeouts <= 0.25)
        }
        // night 2026-12-24 item 8: over every arena together (320 bouts) the fleets stay within 45-55%
        val overall = all / count
        println("all arenas: human %.3f".format(overall))
        assertTrue("all arenas: human fleet $overall within 45-55%", overall in 0.45..0.55)
    }

    /**
     * Tuning aid (GR_SPAWN_SWEEP=1): candidate first-bout spawns for CLOCKWORK and TIDE RACE that start >= the
     * carried-start gap apart (CEO bd936afb Q2), each measured like the test above on 256 bouts.
     */
    @Test
    fun spawnSweep() {
        if (System.getenv("GR_SPAWN_SWEEP") == null) return
        val cfg = Config()
        for (base in Arenas.all().filter { it.name == "CLOCKWORK" || it.name == "TIDE RACE" }) {
            val h0 = base.human as SpawnSpec.Orbit; val a0 = base.alien as SpawnSpec.Orbit
            for (hr in listOf(230.0, 330.0)) for (ar in listOf(230.0, 330.0)) for (ha in 0 until 360 step 45) for (aa in 0 until 360 step 45) {
                val arena = Arena(base.name, base.planets, SpawnSpec.Orbit(h0.planet, hr, ha.toDouble()), SpawnSpec.Orbit(a0.planet, ar, aa.toDouble()))
                val m = Match(cfg, arena); m.reset()
                val gap = kotlin.math.hypot(m.physics.wrapDx(m.human.x, m.alien.x), m.physics.wrapDy(m.human.y, m.alien.y))
                if (gap < cfg.spawnMinSeparation) continue
                if (m.physics.clearance(m.human.x, m.human.y) < cfg.spawnClearance || m.physics.clearance(m.alien.x, m.alien.y) < cfg.spawnClearance) continue
                val st = measure(cfg, arena, 8, 2026)
                // and MoonsTest's rule: each CPU level, alone against a passive player, survives 60 s from this start
                // (the first TIDE RACE pick passed the balance and failed this for CADET)
                var lost = 0
                for (level in AiLevel.values()) for (seed in 1L..3L) {
                    val mm = Match(cfg, arena)
                    val ai = CpuPilot(level, seed = seed)
                    var t = 0.0
                    while (t < 60.0 && mm.alien.alive) {
                        mm.human.hull = cfg.humanShip.hull; mm.human.alive = true
                        ai.control(mm, mm.alien); mm.step(); t += cfg.dt
                    }
                    if (!mm.alien.alive) lost++
                }
                println("SWEEP ${base.name} human r$hr a$ha alien r$ar a$aa gap %.0f: human %.3f first %.3f crashes %.2f cpuLost %d".format(gap, st.human, st.firstSpawn, st.crashesPerBout, lost))
            }
        }
    }

    companion object { const val LIMIT = 120.0 }
}
