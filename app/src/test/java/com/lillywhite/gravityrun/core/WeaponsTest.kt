package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** M3 weapons: the counter web, energy for every weapon, and each weapon's own mechanics. */
class WeaponsTest {
    private val cfg = Config(primary = WeaponKind.BOLT)
    private val w = cfg.weapons

    /** Open space: one tiny, almost massless rock far away, so gravity doesn't matter. */
    private fun space(hx: Double = 1000.0, hy: Double = 1000.0, ax: Double = 1600.0, ay: Double = 1000.0): Match {
        val rock = Planet(5000.0, 3000.0, 10.0, 1.0, PlanetLook.ROCK)
        val m = Match(cfg, Arena("SPACE", listOf(rock), SpawnSpec.At(hx, hy, 0.0, 0.0), SpawnSpec.At(ax, ay, 0.0, 0.0)))
        m.human.heading = 0.0; m.alien.heading = PI
        return m
    }

    private fun run(m: Match, seconds: Double, each: () -> Unit = {}) = repeat((seconds / cfg.dt).toInt()) { each(); m.step() }

    private fun arm(@Suppress("UNUSED_PARAMETER") m: Match, s: Ship, k: WeaponKind) { s.weapon = k; s.energy = cfg.energyMax; s.overheated = false; s.cooldown = 0.0; s.specialCooldown = 0.0; s.ammoUsed = 0 }

    @Test
    fun counterWebIsAFourCycleWithOneStrongAndOneWeakEach() {
        val ks = WeaponKind.PICKABLE
        assertEquals(4, ks.size)
        for (k in ks) {
            val strong = Counters.strongVs(k)!!
            val weak = Counters.weakVs(k)!!
            assertTrue(strong in ks && weak in ks && strong != k && weak != k && strong != weak)
            assertEquals("strong/weak pairs agree", k, Counters.weakVs(strong))
            assertEquals(weak, Counters.counterOf(k))
        }
        // Following "strong vs" visits all four and comes back
        var k = WeaponKind.BEAM
        val seen = mutableSetOf<WeaponKind>()
        repeat(4) { seen += k; k = Counters.strongVs(k)!! }
        assertEquals(WeaponKind.BEAM, k); assertEquals(4, seen.size)
        // The design table: Beam > Seeker > Burst > Glue > Beam
        assertEquals(WeaponKind.SEEKER, Counters.strongVs(WeaponKind.BEAM))
        assertEquals(WeaponKind.BURST, Counters.strongVs(WeaponKind.SEEKER))
        assertEquals(WeaponKind.GLUE, Counters.strongVs(WeaponKind.BURST))
        assertEquals(WeaponKind.BEAM, Counters.strongVs(WeaponKind.GLUE))
        assertNull(Counters.strongVs(WeaponKind.BOLT))
    }

    @Test
    fun blasterPaysItsEnergyAndPauseAndLocksOutWhenDry() {
        // Every ship's regular weapon (FIRE), whatever special it carries
        for (special in WeaponKind.PICKABLE) {
            val k = cfg.primary
            assertEquals(0, cfg.ammoOf(k))
            val m = space(ax = 4000.0) // foe far away
            arm(m, m.human, special)
            assertTrue("blaster fires", m.fire(m.human))
            assertEquals(WeaponKind.BOLT, m.shots.first { it.active }.kind)
            assertEquals("cost", cfg.energyMax - cfg.energyCost(k), m.human.energy, 1e-9)
            assertEquals("pause", cfg.cooldownOf(k), m.human.cooldown, 1e-9)
            assertEquals("the special's clip is untouched", cfg.ammoOf(special), m.ammoLeft(m.human))
            m.human.controls.fire = true
            m.step()
            assertEquals("not again before its pause", 0, m.events.count(EventType.FIRE))
            m.human.controls.fire = false
            // Keep firing (skipping the pause, clearing projectiles) until it locks out
            var n = 1
            while (!m.human.overheated && n < 20) {
                m.human.cooldown = 0.0
                m.shots.forEach { it.active = false }
                assertTrue(m.fire(m.human)); n++
            }
            assertTrue("locks out when dry", m.human.overheated)
            m.human.cooldown = 0.0
            assertFalse("locked", m.fire(m.human))
            assertEquals("shots from a full bar", (cfg.energyMax / cfg.energyCost(k)).toInt(), n)
            // ...and it reloads: the bar refills and the blaster works again
            repeat((5.0 / cfg.dt).toInt()) { m.step() }
            assertFalse(m.human.overheated)
            assertTrue("regular ammo reloads", m.fire(m.human))
        }
    }

    @Test
    fun specialsHaveAFixedClipWithNoReloadAndNoEnergyCost() {
        // CEO 2026-12-22: "regular ammo reloads, big-weapon ammo doesn't"
        for (k in WeaponKind.PICKABLE) {
            val m = space(ax = 4000.0)
            arm(m, m.human, k)
            val n = cfg.ammoOf(k)
            assertTrue("$k has a sensible count", n in 3..8)
            assertEquals(n, m.ammoLeft(m.human))
            for (i in 1..n) {
                m.human.specialCooldown = 0.0
                m.shots.forEach { it.active = false }
                assertTrue("$k shot $i fires", m.fireSpecial(m.human))
                assertEquals("$k count goes down", n - i, m.ammoLeft(m.human))
                assertEquals("$k costs no energy", cfg.energyMax, m.human.energy, 1e-9)
                assertEquals("$k keeps its own pause", cfg.cooldownOf(k), m.human.specialCooldown, 1e-9)
                assertEquals("$k leaves the blaster ready", 0.0, m.human.cooldown, 1e-9)
            }
            m.human.specialCooldown = 0.0
            assertFalse("$k: empty", m.fireSpecial(m.human))
            assertTrue(m.specialBlocked(m.human))
            assertFalse("the blaster still works", m.fireBlocked(m.human))
            // No reload: a long wait brings nothing back
            repeat((20.0 / cfg.dt).toInt()) { m.step() }
            assertEquals("$k: no reload", 0, m.ammoLeft(m.human))
            // A new round refills it
            m.reset()
            assertEquals("$k: refilled each round", n, m.ammoLeft(m.human))
        }
    }

    @Test
    fun specialFiresOncePerPressAndRemembersAPressDuringItsPause() {
        val m = space(ax = 4000.0)
        arm(m, m.human, WeaponKind.BEAM)
        m.human.controls.special = true
        m.human.controls.fire = true
        var bolts = 0
        repeat((3.0 / cfg.dt).toInt()) { m.step(); bolts += m.events.count(EventType.FIRE) }
        assertEquals("holding SPECIAL spends one round, not the clip", cfg.beamAmmo - 1, m.ammoLeft(m.human))
        assertTrue("FIRE held alongside keeps the blaster going ($bolts)", bolts >= 3)
        m.human.controls.fire = false
        // Release, then press again inside the pause: it fires as soon as the pause ends
        m.human.controls.special = false; m.step()
        m.human.controls.special = true; m.step() // fires (pause long over)
        assertEquals(cfg.beamAmmo - 2, m.ammoLeft(m.human))
        m.human.controls.special = false; m.step()
        m.human.controls.special = true; m.step() // pressed during the pause
        assertEquals(cfg.beamAmmo - 2, m.ammoLeft(m.human))
        repeat((cfg.cooldownOf(WeaponKind.BEAM) / cfg.dt).toInt() + 2) { m.step() }
        assertEquals("the remembered press fires when the pause ends", cfg.beamAmmo - 3, m.ammoLeft(m.human))
    }

    @Test
    fun glueGumsTheTargetsThrustForAWhile() {
        val m = space(ax = 1300.0) // 300 u ahead
        arm(m, m.human, WeaponKind.GLUE)
        assertTrue(m.fireSpecial(m.human))
        var hits = 0
        var t = 0.0
        while (hits == 0 && t < 3.0) { m.step(); t += cfg.dt; hits += m.events.count(EventType.HIT) }
        assertEquals(1, hits)
        assertEquals(cfg.alienShip.hull - w.glueDamage, m.alien.hull)
        assertTrue("gummed", m.alien.gummed > w.gumTime - 0.05)
        // Gummed thrust: 40% of the normal push
        fun push(gummed: Boolean): Double {
            val p = space(ax = 4000.0)
            p.human.gummed = if (gummed) 10.0 else 0.0
            p.human.controls.thrust = true
            run(p, 0.5)
            return p.human.vx
        }
        assertEquals(w.gumThrust, push(true) / push(false), 0.02)
        // ...and it wears off
        run(m, w.gumTime + 0.1)
        assertEquals(0.0, m.alien.gummed, 0.0)
    }

    @Test
    fun seekerHomesOnAFoeOffToTheSideAndHitsHard() {
        val m = space(ax = 1700.0, ay = 1500.0) // foe ahead-right, well off the nose line
        arm(m, m.human, WeaponKind.SEEKER)
        m.human.heading = -PI / 2 // nose pointing away (up)
        assertTrue(m.fireSpecial(m.human))
        val seeker = m.shots.first { it.active }
        assertEquals(WeaponKind.SEEKER, seeker.kind)
        var t = 0.0
        while (m.alien.hull == cfg.alienShip.hull && t < w.seekerLife) { m.step(); t += cfg.dt }
        assertEquals("2 damage", cfg.alienShip.hull - w.seekerDamage, m.alien.hull)
        assertTrue("took a while to swing round ($t s)", t > 0.5)
        assertTrue("never faster than its top speed", hypot(seeker.vx, seeker.vy) <= w.seekerMaxSpeed + 1e-6)
    }

    @Test
    fun seekersAreBentByGravity() {
        // No live target: the seeker just flies its nose line; a heavy planet beside the path bends it
        fun flight(withPlanet: Boolean): Pair<Double, Double> {
            val planets = listOf(
                if (withPlanet) Planet(1500.0, 1150.0, 40.0, 2.0e7, PlanetLook.SUN) else Planet(5000.0, 3000.0, 10.0, 1.0, PlanetLook.ROCK),
            )
            val m = Match(cfg, Arena("G", planets, SpawnSpec.At(1000.0, 1000.0, 0.0, 0.0), SpawnSpec.At(5800.0, 3300.0, 0.0, 0.0)))
            m.alien.alive = false
            arm(m, m.human, WeaponKind.SEEKER)
            m.human.heading = 0.0
            m.fireSpecial(m.human)
            val s = m.shots.first { it.active }
            run(m, 1.6)
            return s.x to s.y
        }
        val (_, y0) = flight(false)
        val (_, y1) = flight(true)
        assertEquals("straight without a planet", 1000.0, y0, 1.0)
        assertTrue("pulled towards the planet ($y1)", y1 > y0 + 20)
    }

    @Test
    fun beamHitsInstantlyInRangeButNotBeyondOrThroughAPlanet() {
        val m = space(ax = 1000.0 + w.beamRange - 50)
        arm(m, m.human, WeaponKind.BEAM)
        assertTrue(m.fireSpecial(m.human))
        assertEquals("instant: hit this very step", cfg.alienShip.hull - w.beamDamage, m.alien.hull)
        assertTrue("drawn up to the hull", m.human.beamLength < w.beamRange && m.human.beamShow > 0)

        val far = space(ax = 1000.0 + w.beamRange + 80)
        arm(far, far.human, WeaponKind.BEAM)
        far.fireSpecial(far.human)
        assertEquals("out of range", cfg.alienShip.hull, far.alien.hull)

        val rock = Planet(1200.0, 1000.0, 40.0, 1.0, PlanetLook.ROCK)
        val blocked = Match(cfg, Arena("B", listOf(rock), SpawnSpec.At(1000.0, 1000.0, 0.0, 0.0), SpawnSpec.At(1350.0, 1000.0, 0.0, 0.0)))
        blocked.human.heading = 0.0
        arm(blocked, blocked.human, WeaponKind.BEAM)
        blocked.fireSpecial(blocked.human)
        assertEquals("a planet stops the beam", cfg.alienShip.hull, blocked.alien.hull)
        assertEquals(1200.0 - 40.0 - 1000.0, blocked.human.beamLength, 7.0)
    }

    @Test
    fun beamBurnsEnemySeekersInItsPath() {
        val m = space(ax = 3000.0)
        arm(m, m.alien, WeaponKind.SEEKER)
        m.alien.heading = PI
        m.fireSpecial(m.alien)
        val seeker = m.shots.first { it.active }
        // Put the incoming seeker on the human's beam line, 250 u ahead
        seeker.x = 1250.0; seeker.y = 1000.0
        arm(m, m.human, WeaponKind.BEAM)
        m.fireSpecial(m.human)
        assertFalse("seeker burned", seeker.active)
        assertEquals(1, m.events.count(EventType.ABSORBED))
    }

    @Test
    fun burstShovesAndDamagesAFoeInsideTheRingOnly() {
        val m = space(ax = 1000.0 + w.burstRadius - 40)
        arm(m, m.human, WeaponKind.BURST)
        assertTrue(m.fireSpecial(m.human))
        assertEquals(cfg.alienShip.hull - w.burstDamage, m.alien.hull)
        assertTrue("shoved straight away (${m.alien.vx})", m.alien.vx >= w.burstPush - 1e-6 && abs(m.alien.vy) < 1e-6)

        val out = space(ax = 1000.0 + w.burstRadius + cfg.shipRadius + 30)
        arm(out, out.human, WeaponKind.BURST)
        out.fireSpecial(out.human)
        assertEquals("outside the ring: untouched", cfg.alienShip.hull, out.alien.hull)
        assertEquals(0.0, out.alien.vx, 0.0)
    }

    @Test
    fun burstPopsGlueAndFlingsSeekersThatThenTurnBack() {
        val m = space(ax = 2400.0)
        arm(m, m.alien, WeaponKind.GLUE)
        m.alien.heading = PI
        m.fireSpecial(m.alien)
        val blob = m.shots.first { it.active }
        blob.x = 1150.0; blob.y = 1000.0 // inside the human's ring
        arm(m, m.alien, WeaponKind.SEEKER)
        m.fireSpecial(m.alien)
        val seeker = m.shots.first { it.active && it.kind == WeaponKind.SEEKER }
        seeker.x = 1100.0; seeker.y = 1100.0; seeker.vx = -300.0; seeker.vy = -300.0; seeker.heading = atan2(-1.0, -1.0)
        arm(m, m.human, WeaponKind.BURST)
        m.fireSpecial(m.human)
        assertFalse("glue popped", blob.active)
        assertTrue("seeker survives", seeker.active)
        val away = (seeker.vx * 100 + seeker.vy * 100) / hypot(100.0, 100.0)
        assertEquals("flung straight away", w.burstPush, away, 1e-6)
        // It turns back towards the human within its fuel
        var closest = Double.MAX_VALUE
        var t = 0.0
        while (seeker.active && t < 4.0) {
            m.step(); t += cfg.dt
            closest = minOf(closest, hypot(seeker.x - m.human.x, seeker.y - m.human.y))
        }
        assertTrue("came back for another try (closest $closest)", closest < cfg.shipRadius + w.seekerRadius + 5 || m.human.hull < cfg.humanShip.hull)
    }

    @Test
    fun cpuWeaponChoiceIsRandomExceptTheAceWhoCounters() {
        val rng = java.util.Random(1)
        val seen = (1..40).map { chooseCpuWeapon(AiLevel.PILOT, rng, WeaponKind.BEAM) }.toSet()
        assertEquals("Pilot: all four over 40 rounds", 4, seen.size)
        for (k in WeaponKind.PICKABLE) {
            assertEquals("Ace counters $k", Counters.counterOf(k), chooseCpuWeapon(AiLevel.ACE, rng, k))
        }
        assertTrue(chooseCpuWeapon(AiLevel.ACE, rng, null) in WeaponKind.PICKABLE)
    }

    @Test
    fun combatIsSlowerEachWeaponAtItsOwnRateHeaviesSlowest() {
        // CEO playtest 2026-12-23: "slow combat so Jason survives longer"
        val cfg = Config()
        val blaster = cfg.humanFleet.map { cfg.cooldownOf(WeaponKind.BOLT, it.profile) }
        assertTrue("every blaster at least 0.6 s between shots: $blaster", blaster.all { it >= 0.6 })
        val glue = cfg.cooldownOf(WeaponKind.GLUE)
        assertTrue("the light special is slower than any blaster", glue > blaster.max())
        for (k in listOf(WeaponKind.SEEKER, WeaponKind.BEAM, WeaponKind.BURST)) {
            assertTrue("$k is a heavy: noticeably slower than the gum", cfg.cooldownOf(k) >= 1.5 * glue)
        }
        assertEquals("each weapon type has its own rate", 4, WeaponKind.PICKABLE.map { cfg.cooldownOf(it) }.toSet().size)
    }

    @Test
    fun theCpuWaitsLongerBetweenShotsOnEveryLevel() {
        // CEO playtest 2026-12-23: the enemy fires much less often, starting on Easy
        val cfg = Config()
        assertTrue(cfg.aiCadet.fireInterval >= 7.0 && cfg.aiCadet.specialInterval >= 16.0)
        assertTrue(cfg.aiPilot.fireInterval >= 3.5 && cfg.aiPilot.specialInterval >= 7.0)
        assertTrue("even the Ace pauses now", cfg.aiAce.fireInterval >= 1.4 && cfg.aiAce.specialInterval >= 3.5)
        assertTrue(cfg.aiCadet.fireInterval > cfg.aiPilot.fireInterval && cfg.aiPilot.fireInterval > cfg.aiAce.fireInterval)
    }
}
