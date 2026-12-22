package com.lillywhite.gravityrun.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CEO 2026-12-22: the two ships have different performance profiles but neither side may win more often.
 * The same CPU flies both ships for many rounds over every arena with random specials; spawns are swapped
 * every other round so the arena layout favours nobody. A round that runs out of time goes to the side
 * with more hull left (as a fraction of its own maximum), or counts half each.
 */
class BalanceTest {
    private fun swapped(a: Arena) = Arena(a.name, a.planets, a.alien, a.human)

    /** Human win rate (draws count half) over [rounds] CPU-vs-CPU rounds. */
    private fun humanWinRate(cfg: Config, rounds: Int, level: AiLevel = AiLevel.PILOT, seed: Long = 2026): Double {
        val rng = java.util.Random(seed)
        var score = 0.0
        val arenas = Arenas.all()
        for (i in 0 until rounds) {
            val base = arenas[i % arenas.size]
            val arena = if ((i / arenas.size) % 2 == 0) base else swapped(base)
            val m = Match(cfg, arena)
            m.human.weapon = WeaponKind.PICKABLE[rng.nextInt(4)]
            m.alien.weapon = WeaponKind.PICKABLE[rng.nextInt(4)]
            m.reset()
            val h = CpuPilot(level, seed = seed * 7 + 100L + i)
            val a = CpuPilot(level, seed = seed * 7 + 500L + i)
            var t = 0.0
            while (t < ROUND_LIMIT && m.outcome == Outcome.PLAYING) {
                h.control(m, m.human); a.control(m, m.alien); m.step(); t += cfg.dt
            }
            if (DEBUG) println("round $i ${arena.name} ${m.human.weapon} vs ${m.alien.weapon}: ${m.outcome} at %.1f s hull ${m.human.hull}/${m.alien.hull} alive ${m.human.alive}/${m.alien.alive}".format(t))
            score += when (m.outcome) {
                Outcome.HUMAN_WINS -> 1.0
                Outcome.ALIEN_WINS -> 0.0
                Outcome.DRAW -> 0.5
                Outcome.PLAYING -> {
                    val hf = m.human.hull.toDouble() / cfg.humanShip.hull
                    val af = m.alien.hull.toDouble() / cfg.alienShip.hull
                    if (hf > af + 1e-9) 1.0 else if (af > hf + 1e-9) 0.0 else 0.5
                }
            }
        }
        return score / rounds
    }

    @Test
    fun theShipsDifferButNeitherSideWinsMoreOften() {
        val cfg = Config()
        assertTrue("the profiles really differ", cfg.humanShip != cfg.alienShip)
        assertTrue("humans nimbler", cfg.humanShip.thrust > cfg.alienShip.thrust && cfg.humanShip.turnRate > cfg.alienShip.turnRate && cfg.humanShip.blasterPause < cfg.alienShip.blasterPause)
        assertTrue("aliens tougher", cfg.alienShip.hull > cfg.humanShip.hull)
        val rate = (humanWinRate(cfg, ROUNDS, LEVEL, 2026) + humanWinRate(cfg, ROUNDS, LEVEL, 2027)) / 2
        println("human win rate %.3f over ${ROUNDS * 2} Ace-vs-Ace rounds".format(rate))
        println("(Pilot vs Pilot, for information: %.3f)".format(humanWinRate(cfg, ROUNDS, AiLevel.PILOT)))
        assertTrue("balanced: human win rate $rate within 45-55%", rate in 0.45..0.55)
    }

    @Test
    fun sweep() {
        if (System.getenv("GR_BALANCE_SWEEP") == null) return
        val base = Config()
        val same = base.copy(alienShip = base.humanShip)
        println("identical ships (baseline) -> %.3f".format(humanWinRate(same, ROUNDS, LEVEL)))
        for (pause in doubleArrayOf(0.40, 0.42, 0.45)) for (turn in doubleArrayOf(2.8, 3.2)) for (thr in doubleArrayOf(180.0, 200.0)) {
            val cfg = base.copy(
                humanShip = base.humanShip.copy(blasterPause = pause),
                alienShip = base.alienShip.copy(turnRate = turn, thrust = thr),
            )
            println("human pause $pause | alien turn $turn thrust $thr -> %.3f".format(humanWinRate(cfg, ROUNDS, LEVEL)))
        }
    }

    companion object {
        const val ROUNDS = 96
        private val DEBUG = System.getenv("GR_BALANCE_DEBUG") != null
        const val ROUND_LIMIT = 120.0
        /** Both ships flown by the Ace: no artificial pauses, closest to a skilled player. */
        val LEVEL = AiLevel.ACE
    }
}
