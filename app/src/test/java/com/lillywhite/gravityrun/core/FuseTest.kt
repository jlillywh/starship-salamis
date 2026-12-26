package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.hypot

/** CEO 2026-12-23: the press-and-hold fuse missile on FIRE: hold to fly it, let go to detonate it there. */
class FuseTest {
    private val cfg = Config(primary = WeaponKind.FUSE)
    private val w = cfg.weapons

    /** Open space: one tiny, almost massless rock far away, so gravity doesn't matter. */
    private fun space(hx: Double = 1000.0, ax: Double = 1600.0, y: Double = 1000.0): Match {
        val rock = Planet(5000.0, 3000.0, 10.0, 1.0, PlanetLook.ROCK)
        val m = Match(cfg, Arena("SPACE", listOf(rock), SpawnSpec.At(hx, y, 0.0, 0.0), SpawnSpec.At(ax, y, 0.0, 0.0)))
        m.human.heading = 0.0; m.alien.heading = PI
        return m
    }

    private fun hold(m: Match, s: Ship, seconds: Double, down: Boolean = true) =
        repeat((seconds / cfg.dt).toInt()) { s.controls.fire = down; m.step() }

    private fun lastBlast(m: Match): Pair<Double, Double> {
        assertTrue("a blast was recorded", m.blastCount > 0)
        var best = 0
        for (i in 0 until m.blastCount) if (m.blastAge[i] < m.blastAge[best]) best = i
        return m.blastX[best] to m.blastY[best]
    }

    @Test
    fun fuseIsTheDefaultFireWeaponAndEverythingIsTunable() {
        assertEquals(WeaponKind.FUSE, Config().primary)
        assertTrue(w.fuseBlastRadius > cfg.shipRadius * 2 && w.fuseCoreFraction in 0.1..0.9)
        assertTrue(w.fuseDamage > w.fuseSplashDamage && w.fuseSplashDamage > 0)
        assertEquals(1, cfg.maxLive(WeaponKind.FUSE))
    }

    @Test
    fun pressLaunchesHoldingFliesItReleasingDetonatesItAtThatDistance() {
        val m = space(ax = 4000.0)
        m.human.controls.fire = true; m.step()
        val f = m.liveFuse(m.human)
        assertNotNull("a press launches the missile", f)
        assertEquals(1, m.events.count(EventType.FIRE))
        val x0 = m.human.x
        hold(m, m.human, 0.5)
        assertNotNull("still flying while held", m.liveFuse(m.human))
        val before = m.human.energy
        m.human.controls.fire = false; m.step()
        assertNull("release detonates it", m.liveFuse(m.human))
        assertEquals(1, m.events.count(EventType.BLAST))
        val (bx, _) = lastBlast(m)
        assertEquals("it goes off as far out as it got in 0.5 s", w.fuseSpeed * 0.5, bx - x0, 40.0)
        // A longer hold sends it further: the hold time picks the distance
        hold(m, m.human, 2.0, down = false)
        m.human.energy = cfg.energyMax; m.human.overheated = false
        m.human.controls.fire = true; m.step()
        val x1 = m.human.x
        hold(m, m.human, 1.2)
        m.human.controls.fire = false; m.step()
        assertTrue("held longer, went further", lastBlast(m).first - x1 > w.fuseSpeed * 1.0)
        assertTrue(before <= cfg.energyMax)
    }

    @Test
    fun oneMissileAtATimeAndHoldingDoesNotAutoFire() {
        val m = space(ax = 4000.0)
        var launches = 0
        repeat((w.fuseLife * 2.5 / cfg.dt).toInt()) {
            m.human.controls.fire = true; m.step()
            launches += m.events.count(EventType.FIRE)
            assertTrue(m.shots.count { it.active && it.owner == Side.HUMAN } <= 1)
        }
        assertEquals("held through a timeout: one launch, no auto-fire", 1, launches)
        assertNull("a missile held to the end detonates by itself", m.liveFuse(m.human))
        assertTrue(m.blastCount == 1)
    }

    @Test
    fun aPressDuringThePauseIsRememberedAndAReleaseCancelsIt() {
        val m = space(ax = 4000.0)
        m.human.controls.fire = true; m.step()
        m.human.controls.fire = false; m.step() // instant detonation
        assertTrue(m.human.cooldown > 0.0)
        m.human.controls.fire = true; m.step()
        assertNull("still in the pause", m.liveFuse(m.human))
        hold(m, m.human, m.cfg.cooldownOf(WeaponKind.FUSE, m.human.profile) * m.human.ammo.pauseScale + 0.1)
        assertNotNull("the held press launched when the pause ended", m.liveFuse(m.human))
        // A tap that is released before the pause ends launches nothing later
        m.human.controls.fire = false; m.step()
        m.human.controls.fire = true; m.step()
        m.human.controls.fire = false; m.step()
        hold(m, m.human, m.cfg.cooldownOf(WeaponKind.FUSE, m.human.profile) * m.human.ammo.pauseScale + 0.1, down = false)
        assertNull(m.liveFuse(m.human))
    }

    @Test
    fun coreHitsHardSplashHitsLightAndOutsideIsSafe() {
        assertEquals(w.fuseDamage, Match(cfg).blastDamage(0.0))
        assertEquals(w.fuseDamage, Match(cfg).blastDamage(w.fuseBlastRadius * w.fuseCoreFraction - 1))
        assertEquals(w.fuseSplashDamage, Match(cfg).blastDamage(w.fuseBlastRadius * w.fuseCoreFraction + 1))
        assertEquals(w.fuseSplashDamage, Match(cfg).blastDamage(w.fuseBlastRadius - 1))
        assertEquals(0, Match(cfg).blastDamage(w.fuseBlastRadius + 1))
        // In flight: released short of the foe, so the foe sits in the splash ring, not the core
        val gap = w.fuseSpeed * 0.5 + w.fuseBlastRadius * 0.7 + cfg.shipRadius * 2
        val m = space(ax = 1000.0 + gap)
        val hull = m.alien.hull
        m.human.controls.fire = true; m.step()
        hold(m, m.human, 0.5)
        m.human.controls.fire = false; m.step()
        val (bx, by) = lastBlast(m)
        val d = hypot(bx - m.alien.x, by - m.alien.y) - cfg.shipRadius
        assertEquals(hull - m.blastDamage(d), m.alien.hull)
        assertEquals("a splash, not a core hit", hull - w.fuseSplashDamage, m.alien.hull)
    }

    @Test
    fun itDetonatesOnContactAndOnAPlanetAndNeverHurtsItsOwner() {
        val m = space(ax = 1250.0)
        val hull = m.alien.hull
        val own = m.human.hull
        hold(m, m.human, 1.0)
        assertTrue("reaching the hull set it off", m.blastCount >= 1)
        assertEquals("contact is a core hit", hull - w.fuseDamage, m.alien.hull)
        assertEquals("no self-damage", own, m.human.hull)
        // A planet in the way sets it off too
        val rock = Planet(1300.0, 1000.0, 40.0, 1.0, PlanetLook.ROCK)
        val p = Match(cfg, Arena("ROCK", listOf(rock), SpawnSpec.At(1000.0, 1000.0, 0.0, 0.0), SpawnSpec.At(4000.0, 1000.0, 0.0, 0.0)))
        p.human.heading = 0.0
        hold(p, p.human, 1.0)
        assertNull(p.liveFuse(p.human))
        assertTrue("hit the rock and went off", p.blastCount == 1 && lastBlast(p).first < 1300.0)
    }

    @Test
    fun theBlastPopsEnemyShots() {
        val m = space(ax = 1700.0)
        m.alien.controls.fire = true; m.step() // the alien's own missile, heading our way
        assertNotNull(m.liveFuse(m.alien))
        m.human.controls.fire = true
        repeat(8) { m.alien.controls.fire = true; m.human.controls.fire = true; m.step() }
        m.human.controls.fire = false; m.alien.controls.fire = true
        val near = m.liveFuse(m.alien)!!
        val ours = m.liveFuse(m.human)!!
        assertTrue(hypot(near.x - ours.x, near.y - ours.y) > w.fuseBlastRadius) // too far yet
        // Fly them closer, then let ours go
        while (hypot(near.x - ours.x, near.y - ours.y) > w.fuseBlastRadius * 0.6) {
            m.human.controls.fire = true; m.alien.controls.fire = true; m.step()
        }
        m.human.controls.fire = false; m.step()
        assertFalse("the alien missile in our blast is gone", near.active)
    }

    @Test
    fun theCpuHoldsItAndLetsGoNearItsTarget() {
        for (level in AiLevel.values()) {
            var blasts = 0; var near = 0
            for (seed in 1L..4L) {
                val m = Match(cfg, Arenas.all()[0])
                val ai = CpuPilot(level, seed = seed)
                var t = 0.0
                while (t < 60.0 && m.outcome == Outcome.PLAYING) {
                    m.human.hull = m.cfg.humanShip.hull
                    ai.control(m, m.alien)
                    m.step(); t += cfg.dt
                    for (i in 0 until m.events.count) if (m.events.type[i] == EventType.BLAST && m.events.side[i] == Side.ALIEN) {
                        blasts++
                        val d = hypot(m.physics.wrapDx(m.events.x[i], m.human.x), m.physics.wrapDy(m.events.y[i], m.human.y))
                        if (d < w.fuseBlastRadius + cfg.shipRadius) near++
                    }
                }
            }
            println("$level: $blasts fuse blasts, $near in reach")
            assertTrue("$level uses the fuse missile", blasts > 0)
            if (level == AiLevel.ACE) assertTrue("the Ace mostly lets go in reach ($near of $blasts)", near * 2 >= blasts)
        }
    }

    @Test
    fun eachShellPaysItsEnergyAndAnEmptyBarLocksItOut() {
        val m = space(ax = 5000.0)
        val cost = cfg.energyCost(WeaponKind.FUSE)
        assertEquals(w.fuseEnergy, cost, 0.0)
        var launches = 0
        repeat(12) {
            m.human.cooldown = 0.0
            m.human.controls.fire = true; m.step()
            if (m.events.count(EventType.FIRE) > 0) launches++
            m.human.controls.fire = false; m.step()
        }
        assertEquals("a full bar buys this many shells back to back", (cfg.energyMax / cost).toInt(), launches)
        assertTrue("then it's locked out", m.human.overheated)
    }

    @Test
    fun shellsBendInGravityAndCrossTheWorldEdge() {
        // Bent: a shell fired past a heavy planet curves towards it
        val giant = Planet(1400.0, 1150.0, 40.0, 4.0e6, PlanetLook.GIANT)
        val m = Match(cfg, Arena("BEND", listOf(giant), SpawnSpec.At(1000.0, 1000.0, 0.0, 0.0), SpawnSpec.At(5000.0, 3000.0, 0.0, 0.0)))
        m.human.heading = 0.0
        hold(m, m.human, 0.05)
        hold(m, m.human, 0.9)
        val f = m.liveFuse(m.human)
        if (f != null) assertTrue("pulled towards the giant (y ${f.y})", f.y > 1000.0 + 5)
        else assertTrue("or swallowed by it", m.blastCount > 0)
        // Wrapped: launched just left of the seam, it comes out on the other side
        val e = space(hx = cfg.width - 80, ax = 3000.0)
        hold(e, e.human, 0.6)
        val g = e.liveFuse(e.human)!!
        assertTrue("came out on the left (x ${g.x})", g.x < 400.0)
    }

    @Test
    fun easierPilotsLetGoEarlierAndLaunchRarer() {
        // Same shot, every level: Easy blows it further short of the target
        fun releaseGap(level: AiLevel, seed: Long): Double {
            val m = space(hx = 1000.0, ax = 1700.0)
            m.alien.heading = PI
            val ai = CpuPilot(level, seed)
            m.alien.controls.fire = true; m.step() // launched at the player 700 u away
            var t = 0.0
            while (t < w.fuseLife && m.blastCount == 0) {
                m.human.hull = m.cfg.humanShip.hull
                ai.control(m, m.alien)
                // (keep the CPU from moving off the line; only its FIRE choice matters here)
                m.alien.controls.thrust = false; m.alien.controls.turn = 0; m.alien.controls.special = false
                m.step(); t += cfg.dt
            }
            val (bx, _) = lastBlast(m)
            return bx - m.human.x // how far short of the player it went off (the shell flies towards -x)
        }
        val ace = (1L..4L).map { releaseGap(AiLevel.ACE, it) }
        val cadet = (1L..4L).map { releaseGap(AiLevel.CADET, it) }
        println("release gap, ace $ace, cadet $cadet")
        assertTrue("the Ace lets go with the player inside the blast core", ace.all { kotlin.math.abs(it) < w.fuseBlastRadius * w.fuseCoreFraction + cfg.shipRadius })
        assertTrue("Easy is nervous: lets go further short on average", cadet.average() > ace.average() + 30)
        // Rarer: the easier levels keep their fuse pause between launches
        assertTrue(cfg.aiCadet.fuseInterval > cfg.aiCadet.fireInterval && cfg.aiPilot.fuseInterval > cfg.aiPilot.fireInterval)
        assertEquals(0.0, cfg.aiAce.fuseEarly, 0.0)
        assertTrue(cfg.aiCadet.fuseEarly > cfg.aiPilot.fuseEarly)
    }

    @Test
    fun theCpuNeverLaunchesFasterThanItsLevelAllows() {
        for (level in AiLevel.values()) {
            val sk = cfg.skill(level)
            val least = maxOf(sk.fireInterval, sk.fuseInterval, cfg.cooldownOf(WeaponKind.FUSE, cfg.alienShip))
            for (arena in Arenas.all()) {
                val m = Match(cfg, arena)
                val ai = CpuPilot(level, seed = 2)
                var last = -1e9
                var t = 0.0
                while (t < 60.0 && m.alien.alive) {
                    m.human.hull = m.cfg.humanShip.hull
                    ai.control(m, m.alien)
                    m.step(); t += cfg.dt
                    for (i in 0 until m.events.count) if (m.events.type[i] == EventType.FIRE && m.events.side[i] == Side.ALIEN) {
                        assertTrue("$level on ${arena.name}: launches ${t - last} s apart, at least $least", t - last >= least - 2 * cfg.dt)
                        last = t
                    }
                }
            }
        }
    }
}
