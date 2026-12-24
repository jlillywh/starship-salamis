package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

class CpuPilotTest {
    companion object {
        /** Easy's targets against a passive player (per minute; the player's hull is 5). */
        const val EASY_MAX_SHOTS = 25.0
        const val EASY_MAX_HITS = 4.0
        const val EASY_MAX_RATE = 0.25
    }

    private fun put(m: Match, s: Ship, x: Double, y: Double, vx: Double, vy: Double, heading: Double) {
        s.x = x; s.y = y; s.vx = vx; s.vy = vy; s.heading = heading; m.physics.prime(s)
    }

    @Test
    fun interceptTimeLeadsAMovingTarget() {
        // Target 400 ahead on +x, crossing at 100/s on +y, shots at 400/s
        val t = CpuPilot.interceptTime(400.0, 0.0, 0.0, 100.0, 400.0)
        assertNotNull(t)
        val tt = t!!
        // The shot covers 400*t = distance to the target's future spot
        assertEquals(400.0 * tt, kotlin.math.hypot(400.0, 100.0 * tt), 1e-6)
        // A target running away faster than the shot can't be caught
        assertNull(CpuPilot.interceptTime(400.0, 0.0, 500.0, 0.0, 400.0))
    }

    @Test
    fun attacksByAimingAheadOfACrossingFoe() {
        val m = Match()
        val ai = CpuPilot(AiLevel.ACE, seed = 7)
        // A safe high orbit, foe 300 units to the right moving down (+y) relative to us
        val v = m.physics.circularSpeed(350.0)
        put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, 0.0)
        put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 120.0, 0.0)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.ATTACK, ai.mode)
        val direct = atan2(0.0, 300.0)
        assertTrue("leads below the foe (heading ${ai.targetHeading})", ai.targetHeading > direct + 0.1)
    }

    @Test
    fun turnsTowardsTheTargetAndFiresOnlyWhenAligned() {
        val m = Match()
        val ai = CpuPilot(AiLevel.ACE, seed = 3)
        val v = m.physics.circularSpeed(350.0)
        // Foe dead ahead on the same orbit line, same velocity: the aim is straight at it (heading 0)
        put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, PI / 2) // nose pointing 90 deg off
        put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 0.0, 0.0)
        ai.control(m, m.alien)
        val c = m.alien.controls
        assertEquals("turns anticlockwise towards heading 0", -1, c.turn)
        assertFalse("doesn't fire while misaligned", c.fire)
        m.alien.heading = ai.targetHeading
        ai.control(m, m.alien)
        assertTrue("fires when aligned", c.fire)
        m.alien.cooldown = 0.2
        ai.control(m, m.alien)
        assertFalse("respects the cooldown", c.fire)
    }

    @Test
    fun evadesWhenItsPathHitsTheStar() {
        val m = Match()
        val ai = CpuPilot(AiLevel.PILOT)
        // Falling straight at the star from 200 units out, foe right there to tempt it
        put(m, m.alien, m.cfg.cx + 200, m.cfg.cy, -150.0, 0.0, PI)
        put(m, m.human, m.cfg.cx + 200, m.cfg.cy - 150, 0.0, 0.0, 0.0)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.EVADE, ai.mode)
        // Target heading points away from the star (has a +x, outward component)
        assertTrue("heads outward: ${ai.targetHeading}", abs(ai.targetHeading) < PI / 2)
        m.alien.heading = ai.targetHeading
        ai.control(m, m.alien)
        assertTrue(m.alien.controls.thrust)
        assertFalse(m.alien.controls.fire)
    }

    @Test
    fun evadesTheMoonItIsAboutToHit() {
        val a = Arenas.named("MOON FIELD")
        val m = Match(arena = a)
        val ai = CpuPilot(AiLevel.PILOT)
        val moon = a.planets[2] // ice, top right
        // Diving straight at the moon from 120 u above it
        put(m, m.alien, moon.x, moon.y - 120, 0.0, 150.0, PI / 2)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.EVADE, ai.mode)
        assertEquals("it knows which planet is the threat", 2, ai.threat)
        // Heads away from the moon (upward, -y), not towards the sun
        assertTrue("climbs away: ${ai.targetHeading}", kotlin.math.sin(ai.targetHeading) < -0.3)
    }

    /**
     * A giant planet between the CPU (left) and a target (right, 110 u below the axis), 700 u apart: the
     * straight line passes 55 u from the centre of the 90 u giant (blocked); a shot round its far side can reach.
     */
    private fun blockedShot(): Match {
        // Target within one shot's reach (shotLife 1.5 s ~ 630 u); geometry and mass scaled by 0.643 from the
        // 3 s-shot version so the curved paths keep the same shape (GM ~ length at equal speed)
        val giant = Planet(800.0, 450.0, 58.0, 1.93e6, PlanetLook.GIANT)
        // (the alien flies the reference ship here: a parked, slow-turning bloom this close to the giant would
        // rightly decide to get clear first, which isn't what these aiming tests are about)
        val cfg = Config(primary = WeaponKind.BOLT).let { it.copy(alienShip = it.alienShip.copy(turnRate = CpuPilot.REF_TURN, thrust = CpuPilot.REF_THRUST)) }
        val m = Match(cfg, Arena("BLOCK", listOf(giant), SpawnSpec.At(1025.0, 520.7, 0.0, 0.0), SpawnSpec.At(575.0, 450.0, 0.0, 0.0)))
        m.alien.heading = 0.0
        return m
    }

    @Test
    fun pilotHoldsFireWhenAPlanetIsInTheWay() {
        val m = blockedShot()
        val ai = CpuPilot(AiLevel.PILOT, seed = 1)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.ATTACK, ai.mode)
        assertEquals(CpuPilot.BLOCKED, ai.predictedMiss, 0.0)
        m.alien.heading = ai.targetHeading
        ai.control(m, m.alien)
        assertFalse("doesn't waste shots on the planet", m.alien.controls.fire)
    }

    @Test
    fun aceBendsItsShotAroundThePlanet() {
        val m = blockedShot()
        val ai = CpuPilot(AiLevel.ACE, seed = 1)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.ATTACK, ai.mode)
        val straight = kotlin.math.atan2(70.7, 450.0)
        assertTrue("aims off the straight line (${ai.targetHeading} vs $straight)", abs(ai.targetHeading - straight) > 0.08)
        assertTrue("predicts a hit (miss ${ai.predictedMiss})", ai.predictedMiss < m.cfg.shipRadius + m.cfg.shotRadius)
        // Fire it for real: the shot curves round the giant and passes close to the target
        m.alien.heading = ai.targetHeading
        m.fire(m.alien)
        val shot = m.shots.first { it.active }
        var closest = Double.MAX_VALUE
        repeat((3.0 / m.cfg.dt).toInt()) {
            if (shot.active) closest = minOf(closest, kotlin.math.hypot(shot.x - m.human.x, shot.y - m.human.y))
            m.step()
        }
        assertTrue("real shot passes within 1.5 hit radii (closest $closest)", closest < (m.cfg.shipRadius + m.cfg.shotRadius) * 1.5)
    }

    @Test
    fun cpuSurvivesAndScoresAgainstASittingDuck() {
        // Integration: the human never touches the controls; the CPU must not fall into the star
        // and should land hits within 60 s (Easy, deliberately weak since playtest 0.6.0: within 120 s).
        for (arena in Arenas.all()) for (level in AiLevel.values()) {
            val m = Match(arena = arena)
            val ai = CpuPilot(level, seed = 11)
            val limit = if (level == AiLevel.CADET) 120.0 else 60.0
            var t = 0.0
            while (t < limit && m.outcome == Outcome.PLAYING) {
                ai.control(m, m.alien)
                m.step()
                t += m.cfg.dt
            }
            assertTrue("$level stays alive in ${arena.name}", m.alien.alive)
            assertTrue("$level hits the passive human in ${arena.name} (hull ${m.human.hull})", m.human.hull < m.cfg.humanShip.hull || !m.human.alive)
        }
    }

    @Test
    fun cpuVsCpuNeverBreaksTheSimulation() = Arenas.all().forEach { arena ->
        val m = Match(arena = arena)
        val a = CpuPilot(AiLevel.PILOT, seed = 1)
        val b = CpuPilot(AiLevel.PILOT, seed = 2)
        repeat((90.0 / m.cfg.dt).toInt()) {
            a.control(m, m.human)
            b.control(m, m.alien)
            m.step()
            for (s in arrayOf(m.human, m.alien)) {
                assertTrue(s.x.isFinite() && s.y.isFinite())
                assertTrue(s.x in 0.0..m.cfg.width && s.y in 0.0..m.cfg.height)
            }
        }
    }

    @Test
    fun cpuBrakesWhenItIsFlyingTooFast() {
        // Regression: in MOON FIELD the Pilot gained speed from slingshots and evasive burns until it was
        // too fast to dodge a moon. Far from any planet at 900 u/s it must brake back under the cap.
        val rock = Planet(800.0, 450.0, 30.0, 1.0e6, PlanetLook.ROCK)
        val m = Match(arena = Arena("FAST", listOf(rock), SpawnSpec.At(1400.0, 800.0, 0.0, 0.0), SpawnSpec.At(200.0, 100.0, 900.0, 0.0)))
        m.alien.heading = 0.0
        val ai = CpuPilot(AiLevel.PILOT, seed = 1)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.CRUISE, ai.mode)
        assertEquals("points retrograde", Math.PI, abs(ai.targetHeading), 0.05)
        repeat((6.0 / m.cfg.dt).toInt()) { ai.control(m, m.alien); m.step() }
        assertTrue("alive", m.alien.alive)
        assertTrue("braked under the cap (${CpuPilot.speedOf(m.alien)})", CpuPilot.speedOf(m.alien) < CpuPilot.MAX_SPEED + 20)
    }

    @Test
    fun cpuHuntsAFoeScreensAway() {
        // The world is several screens across: a far-off foe is hunted, not ignored
        val rock = Planet(3200.0, 1800.0, 30.0, 1.0e6, PlanetLook.ROCK)
        val m = Match(arena = Arena("FAR", listOf(rock), SpawnSpec.At(5600.0, 600.0, 0.0, 0.0), SpawnSpec.At(800.0, 2900.0, 0.0, 0.0)))
        val ai = CpuPilot(AiLevel.PILOT, seed = 3)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.HUNT, ai.mode)
        fun gap() = kotlin.math.hypot(m.physics.wrapDx(m.alien.x, m.human.x), m.physics.wrapDy(m.alien.y, m.human.y))
        val start = gap()
        var t = 0.0
        while (t < 20.0 && ai.mode != AiMode.ATTACK) {
            m.human.vx = 0.0; m.human.vy = 0.0 // a parked target
            ai.control(m, m.alien); m.step(); t += m.cfg.dt
        }
        assertTrue("closes in and attacks within 20 s (gap ${gap()} from $start, t $t)", ai.mode == AiMode.ATTACK)
        assertTrue(m.alien.alive)
        assertTrue("never faster than the governor allows", CpuPilot.speedOf(m.alien) < CpuPilot.MAX_SPEED + 30)
    }

    @Test
    fun cpuObeysTheEnergyRuleAndSavesItsLastShot() {
        fun setup(): Pair<Match, CpuPilot> {
            val m = Match(Config(primary = WeaponKind.BOLT))
            val v = m.physics.circularSpeed(350.0)
            put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, 0.0)
            put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 0.0, 0.0)
            val ai = CpuPilot(AiLevel.PILOT, seed = 5)
            ai.control(m, m.alien) // first decision
            assertEquals(AiMode.ATTACK, ai.mode)
            return m to ai
        }
        // Locked out with a perfect aim: no fire (and Match would refuse it anyway)
        var (m, ai) = setup()
        m.alien.energy = m.cfg.energyMax * 0.9; m.alien.overheated = true
        assertFalse("never fires while locked out", holdAim(m, ai, 0.0))

        // Full bar, aim a little off but inside its tolerance: fires
        setup().let { (mm, a) -> m = mm; ai = a }
        val slightlyOff = Config().aiPilot.fireTolerance * 0.7
        assertTrue("fires on a decent aim with energy to spare (after its reaction time)", holdAim(m, ai, slightlyOff))

        // Same aim, but this shot would lock it out: holds it
        setup().let { (mm, a) -> m = mm; ai = a }
        m.alien.energy = m.cfg.shotEnergy * 1.5
        assertTrue(m.lastShot(m.alien))
        assertFalse("saves its last shot", holdAim(m, ai, slightlyOff))
        // ...and takes it with a near-perfect aim
        assertTrue("last shot on a near-certain aim", holdAim(m, ai, 0.0))
    }

    /** Holds the CPU's nose [offset] off its aim for up to [seconds] (no physics): did it fire? */
    private fun holdAim(m: Match, ai: CpuPilot, offset: Double, seconds: Double = 0.6): Boolean {
        var t = 0.0
        while (t < seconds) {
            m.alien.heading = ai.targetHeading + offset
            ai.control(m, m.alien)
            if (m.alien.controls.fire) return true
            t += m.cfg.dt
        }
        return false
    }

    @Test
    fun cadetSpendsLazily() {
        // Easy (playtest 0.6.0): with energy for only 1.5 shots it holds fire, even lined up and with no lockout
        val m = Match()
        val v = m.physics.circularSpeed(350.0)
        put(m, m.alien, m.cfg.cx - 150, m.cfg.cy - 350, v, 0.0, 0.0)
        put(m, m.human, m.cfg.cx + 150, m.cfg.cy - 350, v, 0.0, 0.0)
        val ai = CpuPilot(AiLevel.CADET, seed = 5)
        ai.control(m, m.alien)
        m.alien.energy = m.cfg.shotEnergy * 1.5
        assertFalse("Easy keeps a reserve", holdAim(m, ai, 0.0, 2.0))
    }

    /** A 60 s duel against a passive player (no input, hull topped up so the duel lasts): CPU shots and hits. */
    /** Shots, hits on the player (rams included) and rams, over 60 s against a player who does nothing. */
    private fun passiveDuel(level: AiLevel, arena: Arena, seed: Long): Triple<Int, Int, Int> {
        val m = Match(arena = arena)
        val ai = CpuPilot(level, seed)
        var shots = 0
        var hits = 0
        var rams = 0
        var t = 0.0
        while (t < 60.0) {
            m.human.hull = m.cfg.humanShip.hull
            ai.control(m, m.alien)
            m.step()
            for (i in 0 until m.events.count) {
                if (m.events.type[i] == EventType.FIRE && m.events.side[i] == Side.ALIEN) shots++
                if (m.events.type[i] == EventType.HIT && m.events.side[i] == Side.HUMAN) hits++
                if (m.events.type[i] == EventType.RAM) rams++
            }
            if (!m.alien.alive) break
            t += m.cfg.dt
        }
        return Triple(shots, hits, rams)
    }

    @Test
    fun easyIsBeginnerFriendlyAndHardStaysSharp() {
        // Playtest 0.6.0: Easy fired too fast and aimed too well. Measured per minute over every arena and
        // a few seeds against a player who does nothing
        val per = HashMap<AiLevel, Pair<Double, Double>>()
        var easyRate = 0.0
        for (level in AiLevel.values()) {
            var shots = 0; var hits = 0; var rams = 0; var runs = 0
            // 6 seeds per arena: since 2026-12-23 Easy fires ~5 shots/min, so fewer runs made the rate noisy
            for (arena in Arenas.all()) for (seed in 1L..6L) {
                val (s, h, r) = passiveDuel(level, arena, seed); shots += s; hits += h; rams += r; runs++
            }
            // Hit rate = weapon hits per shot: a ram (counted in hits/min above) is not a shot (2026-12-23, M5 arenas)
            val rate = (hits - rams).toDouble() / shots.coerceAtLeast(1)
            if (level == AiLevel.CADET) easyRate = rate
            per[level] = shots.toDouble() / runs to hits.toDouble() / runs
            println("$level: ${"%.1f".format(shots.toDouble() / runs)} shots/min, ${"%.1f".format(hits.toDouble() / runs)} hits/min, rams ${"%.1f".format(rams.toDouble() / runs)}/min, hit rate ${"%.2f".format(rate)}")
        }
        val (easyShots, easyHits) = per.getValue(AiLevel.CADET)
        val normalHits = per.getValue(AiLevel.PILOT).second
        val (hardShots, hardHits) = per.getValue(AiLevel.ACE)
        assertTrue("Easy fires at most ${EASY_MAX_SHOTS} shots/min (got $easyShots)", easyShots <= EASY_MAX_SHOTS)
        assertTrue("Easy lands at most ${EASY_MAX_HITS} hits/min (got $easyHits)", easyHits <= EASY_MAX_HITS)
        assertTrue("Easy hit rate at most $EASY_MAX_RATE (got $easyRate)", easyRate <= EASY_MAX_RATE)
        assertTrue("Easy still fights (got $easyShots shots/min)", easyShots >= 3)
        assertTrue("Normal sits between Easy and Hard", normalHits > easyHits && normalHits < hardHits)
        assertTrue("Hard fires more than Easy", hardShots > easyShots)
        assertTrue("Hard hits more than Easy", hardHits > easyHits * 2)
    }

    @Test
    fun cpuSpendsItsSpecialClipAndNeverFiresItEmpty() {
        // CEO 2026-12-22: the alien has the same blaster + fixed-clip special. Over 90 s it never uses more
        // specials than its clip, never asks for one when empty, and keeps fighting with the blaster after
        for (k in WeaponKind.PICKABLE) for (level in AiLevel.values()) {
            val m = Match(arena = Arenas.all()[0])
            m.alien.weapon = k
            m.reset()
            val ai = CpuPilot(level, seed = 3)
            var specials = 0
            var bolts = 0
            var t = 0.0
            while (t < 90.0 && m.alien.alive) {
                m.human.hull = m.cfg.humanShip.hull
                ai.control(m, m.alien)
                if (m.ammoLeft(m.alien) == 0) assertFalse("$level $k: no special when empty", m.alien.controls.special)
                m.step()
                specials += (0 until m.events.count).count { m.events.type[it] == EventType.SPECIAL && m.events.side[it] == Side.ALIEN }
                bolts += (0 until m.events.count).count { m.events.type[it] == EventType.FIRE && m.events.side[it] == Side.ALIEN }
                t += m.cfg.dt
            }
            assertTrue("$level $k: at most its clip ($specials)", specials <= m.cfg.ammoOf(k))
            assertEquals("$level $k: the clip count matches", m.cfg.ammoOf(k) - specials, m.ammoLeft(m.alien))
            if (level != AiLevel.CADET) assertTrue("$level $k: uses its special ($specials)", specials > 0)
            if (level != AiLevel.CADET) assertTrue("$level $k: fights with the blaster too ($bolts)", bolts > 0)
        }
    }

    @Test
    fun cpuFightsWithEveryWeaponOnEveryArena() {
        // Integration: with each M3 weapon the Pilot survives 60 s against a passive human and lands hits
        for (k in WeaponKind.PICKABLE) for (arena in Arenas.all()) {
            val m = Match(arena = arena)
            m.alien.weapon = k
            m.reset()
            val ai = CpuPilot(AiLevel.PILOT, seed = 11)
            var t = 0.0
            while (t < 60.0 && m.outcome == Outcome.PLAYING) {
                ai.control(m, m.alien)
                m.step()
                t += m.cfg.dt
            }
            assertTrue("$k: alive in ${arena.name}", m.alien.alive)
            assertTrue("$k: hits the passive human in ${arena.name} (hull ${m.human.hull})", m.human.hull < m.cfg.humanShip.hull || !m.human.alive)
        }
    }

    @Test
    fun burstCpuPopsIncomingGlueEvenWhenTheFoeIsFar() {
        val rock = Planet(5000.0, 3000.0, 10.0, 1.0, PlanetLook.ROCK)
        val m = Match(arena = Arena("SPACE", listOf(rock), SpawnSpec.At(2600.0, 1000.0, 0.0, 0.0), SpawnSpec.At(1000.0, 1000.0, 0.0, 0.0)))
        m.alien.weapon = WeaponKind.BURST
        m.human.weapon = WeaponKind.GLUE
        m.human.heading = PI
        m.fireSpecial(m.human)
        val blob = m.shots.first { it.active }
        blob.x = 1150.0; blob.y = 1000.0; blob.vx = -260.0; blob.vy = 0.0
        val ai = CpuPilot(AiLevel.PILOT, seed = 2)
        ai.control(m, m.alien)
        assertTrue("fires the ring at the blob", m.alien.controls.special)
        m.step()
        assertFalse("popped", blob.active)
    }

    @Test
    fun huntingRoutesAroundAPlanetInsteadOfThroughIt() {
        // Regression: a Cadet hunting a foe on the far side of LONE STAR's heavy sun flew straight into it
        val sun = Planet(3200.0, 1800.0, 60.0, 1.4e7, PlanetLook.SUN)
        val m = Match(arena = Arena("BEHIND", listOf(sun), SpawnSpec.At(4600.0, 1800.0, 0.0, 0.0), SpawnSpec.At(1800.0, 1800.0, 0.0, 0.0)))
        val ai = CpuPilot(AiLevel.CADET, seed = 1)
        ai.decide(m, m.alien, m.human)
        assertEquals(AiMode.HUNT, ai.mode)
        assertTrue("steers off the line through the sun (${ai.targetHeading})", abs(ai.targetHeading) > 0.1)
        var t = 0.0
        while (t < 20.0 && m.alien.alive) {
            m.human.vx = 0.0; m.human.vy = 0.0
            ai.control(m, m.alien); m.step(); t += m.cfg.dt
        }
        assertTrue("got round the sun alive", m.alien.alive)
        assertTrue("and reached the far side (x ${m.alien.x})", m.alien.x > 3400.0)
    }
}
