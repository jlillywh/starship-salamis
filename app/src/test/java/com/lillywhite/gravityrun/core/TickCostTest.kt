package com.lillywhite.gravityrun.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Frame-time guard (night 2026-12-24, M8 60 fps): the game simulates 120 ticks a second, so a 60 fps frame
 * runs two ticks (physics plus the CPU's thinking) before drawing. The Ace's bent-shot search is the heaviest
 * part. Measured here on the JVM with both ships flown by the Ace on every arena (the worst case: the phone
 * only has one CPU pilot). A mid-range phone runs this kind of code roughly 3x slower than this laptop, so a
 * 99th-percentile tick under [P99_BUDGET_MS] here is about 3 ms a tick there with two Aces (half that with the
 * game's one), leaving most of a 16.7 ms frame for drawing.
 * Measured 2026-12-24: worst arena p99 1.82 ms before the shared foe path (bestBentShot stepped the foe again
 * for every heading), 0.68 ms after (GIANT'S WAKE 0.51, LONE STAR 0.68).
 */
class TickCostTest {
    @Test
    fun aceVsAceTicksFitTheFrameBudgetOnEveryArena() {
        val cfg = Config()
        val report = StringBuilder()
        var worst = 0.0
        for ((ai, arena) in Arenas.all().withIndex()) {
            val times = ArrayList<Long>()
            for (b in 0 until 6) {
                val m = Match(cfg, arena)
                val ht = cfg.humanFleet[b % 4]; val at = cfg.alienFleet[(b + ai) % 4]
                for ((s, t) in listOf(m.human to ht, m.alien to at)) { s.type = t; s.profile = t.profile; s.weapon = t.special }
                m.reset()
                val h = CpuPilot(AiLevel.ACE, seed = 70L + b); val a = CpuPilot(AiLevel.ACE, seed = 90L + b)
                var t = 0.0
                while (t < 30.0 && m.outcome == Outcome.PLAYING) {
                    val t0 = System.nanoTime()
                    h.control(m, m.human); a.control(m, m.alien); m.step()
                    times += System.nanoTime() - t0
                    t += cfg.dt
                }
            }
            // the first bouts warm the JIT up; measure the rest
            val warm = times.drop(times.size / 3).sorted()
            val p50 = warm[warm.size / 2] / 1e6; val p99 = warm[(warm.size * 99) / 100] / 1e6
            worst = maxOf(worst, p99)
            report.append("%s: p50 %.3f ms, p99 %.3f ms over %d ticks\n".format(arena.name, p50, p99, warm.size))
        }
        print("tick cost (Ace flying both ships):\n$report")
        assertTrue("p99 tick ${"%.3f".format(worst)} ms within $P99_BUDGET_MS ms", worst <= P99_BUDGET_MS)
    }

    companion object { const val P99_BUDGET_MS = 1.0 }
}
