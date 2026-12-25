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

    /**
     * The sides keep their character (CEO 2026-12-22: humans light and nimble, aliens heavy and tough), now
     * across each fleet. The win-rate check of the bare one-ship-per-side duel was retired 2026-12-23: since
     * M4 every bout flies fleet ship types, and the two fleet tests below measure those.
     */
    @Test
    fun theFleetsKeepTheirCharacter() {
        val cfg = Config()
        fun avg(f: List<ShipType>, v: (ShipProfile) -> Double) = f.map { v(it.profile) }.average()
        assertTrue("humans nimbler", avg(cfg.humanFleet) { it.thrust } > avg(cfg.alienFleet) { it.thrust } &&
            avg(cfg.humanFleet) { it.turnRate } > avg(cfg.alienFleet) { it.turnRate })
        assertTrue("humans' blasters quicker", avg(cfg.humanFleet) { it.blasterPause } < avg(cfg.alienFleet) { it.blasterPause })
        assertTrue("aliens tougher", avg(cfg.alienFleet) { it.hull.toDouble() } > avg(cfg.humanFleet) { it.hull.toDouble() })
    }

    /**
     * M4 fleet battles: every human type against every alien type (16 pairings), each flying its own profile and
     * special, Ace vs Ace with swapped spawns. Neither fleet may win more bouts; per pairing results are printed.
     */
    private fun fleetBoutRate(cfg: Config, perPair: Int, seed: Long, show: Boolean = false, byType: MutableMap<String, Double>? = null): Double {
        var score = 0.0
        var n = 0
        val arenas = Arenas.all()
        // every bout is independent (own Match, own seeds): simulate them on a few threads, add up in order
        val results = InOrder.map(cfg.humanFleet.size * cfg.alienFleet.size * perPair) { k ->
            val hi = k / perPair / cfg.alienFleet.size; val ai = k / perPair % cfg.alienFleet.size; val i = k % perPair
            val ht = cfg.humanFleet[hi]; val at = cfg.alienFleet[ai]
            val base = arenas[k % arenas.size]
            val arena = if (i % 2 == 0) base else swapped(base)
            val m = Match(cfg, arena)
            for ((s, t) in listOf(m.human to ht, m.alien to at)) { s.type = t; s.profile = t.profile; s.weapon = t.special }
            m.reset()
            val h = CpuPilot(LEVEL, seed = seed * 7 + 100L + k)
            val a = CpuPilot(LEVEL, seed = seed * 7 + 500L + k)
            var t = 0.0
            while (t < ROUND_LIMIT && m.outcome == Outcome.PLAYING) { h.control(m, m.human); a.control(m, m.alien); m.step(); t += cfg.dt }
            when (m.outcome) {
                Outcome.HUMAN_WINS -> 1.0
                Outcome.ALIEN_WINS -> 0.0
                Outcome.DRAW -> 0.5
                Outcome.PLAYING -> {
                    val hf = m.human.hull.toDouble() / ht.profile.hull
                    val af = m.alien.hull.toDouble() / at.profile.hull
                    if (hf > af + 1e-9) 1.0 else if (af > hf + 1e-9) 0.0 else 0.5
                }
            }
        }
        for ((hi, ht) in cfg.humanFleet.withIndex()) for ((ai, at) in cfg.alienFleet.withIndex()) {
            var pair = 0.0
            for (i in 0 until perPair) {
                val r = results[(hi * 4 + ai) * perPair + i]
                pair += r; score += r; n++
            }
            if (show) println("  ${ht.id} vs ${at.id}: %.2f".format(pair / perPair))
            // Each type's own bout win rate (the alien's is 1 - the human's), summed over its 4 pairings
            byType?.merge(ht.id, pair / perPair / 4, Double::plus)
            byType?.merge(at.id, (1 - pair / perPair) / 4, Double::plus)
        }
        return score / n
    }

    @Test
    fun noFleetWinsMoreBoutsOverEveryTypePairing() {
        val cfg = reference()
        val byType = HashMap<String, Double>()
        val rate = (fleetBoutRate(cfg, PER_PAIR, 2026, show = true, byType = byType) + fleetBoutRate(cfg, PER_PAIR, 2027, byType = byType)) / 2
        println("fleet bouts: human win rate %.3f over ${16 * PER_PAIR * 2} Ace-vs-Ace bouts".format(rate))
        println("by type: " + byType.entries.joinToString { "%s %.2f".format(it.key, it.value / 2) })
        assertTrue("balanced fleets: human bout win rate $rate within 45-55%", rate in 0.45..0.55)
        // No dead or must-pick ship: every type wins between 35% and 65% of its bouts over all its pairings
        for ((id, sum) in byType) assertTrue("$id wins %.2f of its bouts (35-65%%)".format(sum / 2), sum / 2 in 0.35..0.65)
    }

    /**
     * Whole fleet battles, CPU vs CPU (the real match flow: bouts, carry-over, elimination). Both sides pick at
     * random ([picker] = PILOT) or both pick like the Ace; the Ace flies every bout. Returns the human match
     * score (draws half) and fills [won]/[flown] with bouts won and flown per type.
     */
    private fun fleetBattles(cfg: Config, battles: Int, seed: Long, picker: AiLevel,
                             won: MutableMap<String, Int>, flown: MutableMap<String, Int>, arenas: List<Arena> = Arenas.all()): Double {
        val rng = java.util.Random(seed)
        var score = 0.0
        var k = 0
        for (n in 0 until battles) {
            val b = FleetBattle(cfg)
            val base = arenas[n % arenas.size]
            val arena = if ((n / arenas.size) % 2 == 0) base else swapped(base)
            val m = Match(cfg, arena)
            while (b.outcome == Outcome.PLAYING) {
                // The alien picks first; the human side then picks knowing it (as the player does)
                if (b.needsPick(Side.ALIEN)) b.choose(Side.ALIEN, chooseCpuShip(picker, rng, b.alien.ships, b.humanShip?.type)!!)
                if (b.needsPick(Side.HUMAN)) b.choose(Side.HUMAN, chooseCpuShip(picker, rng, b.human.ships, b.alienShip?.type)!!)
                b.startBout(m)
                val h = CpuPilot(LEVEL, seed = seed * 7 + 100L + k)
                val a = CpuPilot(LEVEL, seed = seed * 7 + 500L + k)
                k++
                var t = 0.0
                while (t < ROUND_LIMIT && m.outcome == Outcome.PLAYING) { h.control(m, m.human); a.control(m, m.alien); m.step(); t += cfg.dt }
                if (m.outcome == Outcome.PLAYING) {
                    // Out of time: the ship with less hull left (as a fraction of its own) is lost
                    val hf = m.human.hull.toDouble() / m.human.profile.hull
                    val af = m.alien.hull.toDouble() / m.alien.profile.hull
                    val loser = if (hf < af) m.human else m.alien
                    loser.hull = 0; val p = m.arena.planets[0]; loser.x = p.x; loser.y = p.y; loser.vx = 0.0; loser.vy = 0.0
                    m.step()
                }
                val ht = m.human.type!!.id
                val at = m.alien.type!!.id
                flown.merge(ht, 1, Int::plus); flown.merge(at, 1, Int::plus)
                if (m.outcome == Outcome.HUMAN_WINS) won.merge(ht, 1, Int::plus)
                if (m.outcome == Outcome.ALIEN_WINS) won.merge(at, 1, Int::plus)
                b.endBout(m)
            }
            score += when (b.outcome) { Outcome.HUMAN_WINS -> 1.0; Outcome.DRAW -> 0.5; else -> 0.0 }
        }
        return score / battles
    }

    @Test
    fun fleetBattlesCpuVsCpuAreEven() {
        val cfg = reference()
        val won = HashMap<String, Int>()
        val flown = HashMap<String, Int>()
        val rate = fleetBattles(cfg, BATTLES, 2026, AiLevel.PILOT, won, flown)
        println("fleet battles, random picks: human match win rate %.3f over $BATTLES battles".format(rate))
        println("bouts won/flown by type: " + flown.keys.sorted().joinToString { "%s %d/%d (%.2f)".format(it, won[it] ?: 0, flown[it], (won[it] ?: 0).toDouble() / flown[it]!!) })
        if (System.getenv("GR_BALANCE_SWEEP") != null) {
            val w2 = HashMap<String, Int>(); val f2 = HashMap<String, Int>()
            println("(both sides counter-pick like the Ace: %.3f)".format(fleetBattles(cfg, BATTLES, 2027, AiLevel.ACE, w2, f2)))
        }
        // 200 battles: the same 45-55% band as the bout test
        assertTrue("fleet battles balanced: human match win rate $rate within 45-55%", rate in 0.45..0.55)
    }

    /** Tuning aid (GR_CARRY_SWEEP=1): whole-battle rate with carried bout starts on and off, over several seeds. */
    @Test
    fun carrySweep() {
        if (System.getenv("GR_CARRY_SWEEP") == null) return
        val base = reference()
        val variants = (System.getenv("GR_CARRY_VARIANTS") ?: "off,on").split(',')
        for (v in variants) {
            val cfg = when (v) {
                "off" -> base.copy(carryPositions = false)
                "noshield" -> base.copy(spawnShieldSeconds = 0.0)
                "shield3" -> base.copy(spawnShieldSeconds = 3.0)
                "sep300" -> base.copy(spawnMinSeparation = 300.0, spawnShieldRange = 900.0, spawnSearchMax = 1500.0)
                "sep1500" -> base.copy(spawnMinSeparation = 1500.0, spawnShieldRange = 2200.0, spawnSearchMax = 3000.0)
                else -> base
            }
            val rates = longArrayOf(2026, 2027, 2028).map { fleetBattles(cfg, BATTLES, it, AiLevel.PILOT, HashMap(), HashMap()) }
            println("carry $v -> battles " + rates.joinToString { "%.3f".format(it) } + " mean %.3f".format(rates.average()))
        }
    }

    /** Tuning aid (GR_FLEET_SWEEP=1): one ship type's candidate profiles against both fleet measures. */
    @Test
    fun fleetSweep() {
        if (System.getenv("GR_FLEET_SWEEP") == null) return
        val base = reference()
        for (id in (System.getenv("GR_FLEET_SWEEP_TYPE") ?: "wailbell").split(',')) {
        val cur = (base.humanFleet + base.alienFleet).first { it.id == id }.profile
        val candidates = listOf(
            cur, cur.copy(hull = cur.hull + 1), cur.copy(hull = cur.hull - 1),
            cur.copy(blasterPause = cur.blasterPause * 0.85), cur.copy(blasterPause = cur.blasterPause * 1.2),
            cur.copy(thrust = cur.thrust * 1.1, turnRate = cur.turnRate * 1.1),
        )
        for (p in candidates) {
            val cfg = base.copy(alienFleet = base.alienFleet.map { if (it.id == id) it.copy(profile = p) else it },
                humanFleet = base.humanFleet.map { if (it.id == id) it.copy(profile = p) else it })
            val byType = HashMap<String, Double>()
            val pair = fleetBoutRate(cfg, PER_PAIR, 2026, byType = byType)
            val won = HashMap<String, Int>(); val flown = HashMap<String, Int>()
            val battles = fleetBattles(cfg, BATTLES, 2026, AiLevel.PILOT, won, flown)
            println("$id $p -> pairings %.3f (min %s %.2f, max %s %.2f, $id %.2f) | battles %.3f".format(pair,
                byType.minByOrNull { it.value }!!.key, byType.values.min(), byType.maxByOrNull { it.value }!!.key, byType.values.max(), byType[id], battles))
        }
        }
    }

    @Test
    fun sweep() {
        if (System.getenv("GR_BALANCE_SWEEP") == null) return
        val base = reference()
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
        /**
         * Balance is about the ships, flown the way a skilled player flies: holding FIRE (no CPU pause between
         * shots) and using the special whenever it is lined up. Since CEO playtest 2026-12-23 every CPU level
         * deliberately waits between shots, which would hide the ships' blaster differences, so the balance
         * tests fly the Ace with those waits removed.
         */
        fun reference(base: Config = Config()) = base.copy(aiAce = base.aiAce.copy(fireInterval = 0.0, specialInterval = 1.0))

        const val ROUNDS = 96
        /** Bouts per type pairing per seed in the fleet balance test (16 pairings, 2 seeds). */
        const val PER_PAIR = 20
        /** Whole CPU-vs-CPU fleet battles in the fleet balance test. */
        const val BATTLES = 200
        private val DEBUG = System.getenv("GR_BALANCE_DEBUG") != null
        const val ROUND_LIMIT = 120.0
        /** Both ships flown by the Ace: no artificial pauses, closest to a skilled player. */
        val LEVEL = AiLevel.ACE
    }
}
