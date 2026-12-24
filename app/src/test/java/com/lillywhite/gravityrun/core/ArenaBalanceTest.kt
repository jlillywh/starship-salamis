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

    private fun measure(cfg: Config, base: Arena, perOrientation: Int, seed: Long): Stats {
        var human = 0.0; var first = 0.0; var crashes = 0; var timeouts = 0; var len = 0.0; var n = 0
        for ((hi, ht) in cfg.humanFleet.withIndex()) for ((ai, at) in cfg.alienFleet.withIndex()) {
            for (o in 0 until 2 * perOrientation) {
                val flip = o % 2 == 1
                val arena = if (flip) Arena(base.name, base.planets, base.alien, base.human) else base
                val m = Match(cfg, arena)
                for ((s, t) in listOf(m.human to ht, m.alien to at)) { s.type = t; s.profile = t.profile; s.weapon = t.special }
                m.reset()
                val k = (hi * 4 + ai) * 2 * perOrientation + o
                val h = CpuPilot(AiLevel.ACE, seed = seed * 7 + 100L + k)
                val a = CpuPilot(AiLevel.ACE, seed = seed * 7 + 500L + k)
                var t = 0.0
                val wasAlive = booleanArrayOf(true, true)
                while (t < LIMIT && m.outcome == Outcome.PLAYING) {
                    h.control(m, m.human); a.control(m, m.alien); m.step(); t += cfg.dt
                    for ((j, s) in listOf(m.human, m.alien).withIndex()) {
                        if (wasAlive[j] && !s.alive && m.physics.planetAt(s.x, s.y, cfg.shipRadius * 0.5) >= 0) crashes++
                        wasAlive[j] = s.alive
                    }
                }
                val r = when (m.outcome) {
                    Outcome.HUMAN_WINS -> 1.0
                    Outcome.ALIEN_WINS -> 0.0
                    Outcome.DRAW -> 0.5
                    Outcome.PLAYING -> {
                        timeouts++
                        val hf = m.human.hull.toDouble() / ht.profile.hull
                        val af = m.alien.hull.toDouble() / at.profile.hull
                        if (hf > af + 1e-9) 1.0 else if (af > hf + 1e-9) 0.0 else 0.5
                    }
                }
                human += r
                first += if (flip) 1 - r else r // the human starts at the first spawn unless flipped
                len += t; n++
            }
        }
        return Stats(human / n, first / n, crashes.toDouble() / n, timeouts.toDouble() / n, len / n)
    }

    @Test
    fun everyArenaIsFairToBothFleetsAndBothSpawns() {
        val cfg = Config()
        for (arena in Arenas.all()) {
            val s = measure(cfg, arena, perOrientation = 2, seed = 2026)
            println("${arena.name}: human %.3f, first spawn %.3f, crashes/bout %.2f, timeouts %.2f, mean %.0f s"
                .format(s.human, s.firstSpawn, s.crashesPerBout, s.timeouts, s.meanLen))
            // 64 bouts per arena: one standard error is about 0.06, so 0.30-0.70 is a clear unfairness, not luck
            assertTrue("${arena.name}: human fleet ${s.human}", s.human in 0.30..0.70)
            assertTrue("${arena.name}: first spawn ${s.firstSpawn}", s.firstSpawn in 0.30..0.70)
            // the Ace should win by fighting, not by the other ship flying into a world
            assertTrue("${arena.name}: crashes ${s.crashesPerBout}", s.crashesPerBout <= 0.25)
            assertTrue("${arena.name}: timeouts ${s.timeouts}", s.timeouts <= 0.25)
        }
    }

    companion object { const val LIMIT = 120.0 }
}
