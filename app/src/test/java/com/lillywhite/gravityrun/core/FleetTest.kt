package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** M4 fleet battles: ship types, bouts, carry-over, elimination, the CPU's choice and no softlocks. */
class FleetTest {
    private val cfg = Config()

    /** Ends the running bout: [loser] (or both, if null) destroyed after [hits] hits on the winner. */
    private fun finish(m: Match, loser: Side?, winnerHits: Int = 0, winnerShots: Int = 0) {
        val winner = when (loser) { Side.HUMAN -> m.alien; Side.ALIEN -> m.human; null -> null }
        if (winner != null) { winner.hull -= winnerHits; winner.ammoUsed += winnerShots }
        // A planet crash is the simplest decided ending: park the loser(s) inside the first planet
        val p = m.arena.planets[0]
        for (s in arrayOf(m.human, m.alien)) if (loser == null || s.side == loser) { s.x = p.x; s.y = p.y; s.vx = 0.0; s.vy = 0.0 }
        m.step()
        assertTrue("bout decided", m.outcome != Outcome.PLAYING)
    }

    private fun pickBoth(b: FleetBattle, h: Int, a: Int) {
        if (b.needsPick(Side.ALIEN)) assertTrue(b.choose(Side.ALIEN, b.alien.ships[a]))
        if (b.needsPick(Side.HUMAN)) assertTrue(b.choose(Side.HUMAN, b.human.ships[h]))
    }

    @Test
    fun eachSideHasFourOriginalTypesWithTheirOwnSpecialAndProfile() {
        for (side in Side.values()) {
            val types = cfg.fleet(side)
            assertEquals(4, types.size)
            assertEquals("one type per special", WeaponKind.PICKABLE.toSet(), types.map { it.special }.toSet())
            assertEquals("distinct profiles", 4, types.map { it.profile }.toSet().size)
            assertTrue(types.all { it.side == side })
        }
        assertEquals(8, (cfg.humanFleet + cfg.alienFleet).map { it.id }.toSet().size)
    }

    @Test
    fun aBoutFliesTheChosenTypesNumbers() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        pickBoth(b, 0, 3)
        assertTrue(b.startBout(m))
        val dart = cfg.humanFleet[0]
        val bell = cfg.alienFleet[3]
        assertEquals(dart, m.human.type); assertEquals(dart.profile, m.human.profile); assertEquals(dart.special, m.human.weapon)
        assertEquals(dart.profile.hull, m.human.hull)
        assertEquals(bell.profile.hull, m.alien.hull)
        // Thrust uses the type's profile: one step of thrust from rest changes speed by thrust * dt (plus gravity)
        val m2 = Match(cfg); val b2 = FleetBattle(cfg); pickBoth(b2, 3, 0); b2.startBout(m2)
        assertEquals(cfg.humanFleet[3].profile.turnRate, m2.human.profile.turnRate, 0.0)
        val h0 = m2.human.heading
        m2.human.controls.turn = 1; m2.step()
        assertEquals(cfg.humanFleet[3].profile.turnRate * cfg.dt, m2.human.heading - h0, 1e-9)
    }

    @Test
    fun theWinnerCarriesItsHullAndClipIntoTheNextBout() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        pickBoth(b, 1, 1)
        b.startBout(m)
        finish(m, loser = Side.ALIEN, winnerHits = 2, winnerShots = 1)
        assertTrue(b.endBout(m))
        val courser = b.human.ships[1]
        assertTrue(courser.alive)
        assertEquals(cfg.humanFleet[1].profile.hull - 2, courser.hull)
        assertEquals(1, courser.ammoUsed)
        assertFalse("the alien's ship is lost", b.alien.ships[1].alive)
        assertEquals("the winner stays in", courser, b.humanShip)
        assertFalse("the winner doesn't pick again", b.needsPick(Side.HUMAN))
        assertTrue("the loser picks a new ship", b.needsPick(Side.ALIEN))
        assertFalse("a lost ship can't be sent again", b.choose(Side.ALIEN, b.alien.ships[1]))
        assertTrue(b.choose(Side.ALIEN, b.alien.ships[2]))
        assertTrue(b.startBout(m))
        assertEquals("carried hull", cfg.humanFleet[1].profile.hull - 2, m.human.hull)
        assertEquals("carried clip", cfg.ammoOf(WeaponKind.SEEKER) - 1, m.ammoLeft(m.human))
        assertEquals("the fresh alien is full", cfg.alienFleet[2].profile.hull, m.alien.hull)
        assertEquals(cfg.ammoOf(WeaponKind.BEAM), m.ammoLeft(m.alien))
        assertEquals(2, b.bout)
    }

    @Test
    fun destroyingTheLastShipWinsTheMatch() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        for (i in 0 until 4) {
            assertEquals(Outcome.PLAYING, b.outcome)
            pickBoth(b, 0, i)
            assertTrue(b.startBout(m))
            finish(m, loser = Side.ALIEN)
            b.endBout(m)
        }
        assertEquals(Outcome.HUMAN_WINS, b.outcome)
        assertTrue(b.alien.defeated)
        assertFalse("no more bouts", b.needsPick(Side.ALIEN))
        assertFalse(b.startBout(m))
        assertEquals("the DART fought every bout and survived", b.human.ships[0], b.humanShip)
        assertEquals(4, b.human.remaining().size)
    }

    @Test
    fun theAlienWinsByEliminatingTheHumanFleet() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        for (i in 0 until 4) { pickBoth(b, i, 2); b.startBout(m); finish(m, loser = Side.HUMAN); b.endBout(m) }
        assertEquals(Outcome.ALIEN_WINS, b.outcome)
        assertEquals("the BLINKER won every bout", 4, b.alien.remaining().size)
    }

    @Test
    fun bothShipsDyingLosesBothAndNeverSoftlocks() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        pickBoth(b, 0, 0)
        b.startBout(m)
        finish(m, loser = null)
        assertEquals(Outcome.DRAW, m.outcome)
        b.endBout(m)
        assertFalse(b.human.ships[0].alive); assertFalse(b.alien.ships[0].alive)
        assertNull(b.humanShip); assertNull(b.alienShip)
        assertTrue("both pick again", b.needsPick(Side.HUMAN) && b.needsPick(Side.ALIEN))
        // Three more double knockouts empty both fleets at once: a drawn match, nothing left to wait for
        for (i in 1 until 4) { pickBoth(b, i, i); assertTrue(b.startBout(m)); finish(m, loser = null); b.endBout(m) }
        assertEquals(Outcome.DRAW, b.outcome)
        assertFalse(b.needsPick(Side.HUMAN) || b.needsPick(Side.ALIEN))
        assertFalse(b.ready())
    }

    @Test
    fun aDoubleKnockoutOnTheLastShipsEndsWithAWinnerIfOneSideHasMore() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        pickBoth(b, 0, 0); b.startBout(m); finish(m, Side.ALIEN); b.endBout(m) // alien down to 3
        for (i in 1 until 4) {
            assertEquals(Outcome.PLAYING, b.outcome)
            pickBoth(b, i - 1, i); assertTrue(b.startBout(m)); finish(m, null); b.endBout(m) // both die every bout
        }
        assertEquals("the human's spare ship wins it", Outcome.HUMAN_WINS, b.outcome)
        assertEquals(listOf(b.human.ships[3]), b.human.remaining())
    }

    @Test
    fun endBoutIsSafeToCallTwiceOrEarly() {
        val b = FleetBattle(cfg)
        val m = Match(cfg)
        assertFalse("no bout yet", b.endBout(m))
        pickBoth(b, 0, 0); b.startBout(m)
        assertFalse("not decided yet", b.endBout(m))
        finish(m, Side.ALIEN)
        assertTrue(b.endBout(m))
        assertFalse("already settled", b.endBout(m))
        assertEquals(3, b.alien.remaining().size)
    }

    @Test
    fun theCpuPicksOnlyLivingShipsAndTheAceCountersAKnownShip() {
        val b = FleetBattle(cfg)
        val rng = java.util.Random(4)
        val m = Match(cfg); pickBoth(b, 0, 0); b.startBout(m); finish(m, Side.ALIEN); b.endBout(m)
        repeat(50) {
            val f = chooseCpuShip(AiLevel.PILOT, rng, b.alien.ships, null)!!
            assertTrue(f.alive)
        }
        val seen = (1..60).map { chooseCpuShip(AiLevel.CADET, rng, b.alien.ships, null) }.toSet()
        assertEquals("random among the 3 living", 3, seen.size)
        for (h in cfg.humanFleet) {
            val pick = chooseCpuShip(AiLevel.ACE, rng, FleetBattle(cfg).alien.ships, h)!!
            assertEquals("Ace counters ${h.id}", Counters.counterOf(h.special), pick.type.special)
        }
        // Its counter already lost: it still sends a living ship
        val lostCounter = Counters.counterOf(WeaponKind.GLUE)
        val left = FleetBattle(cfg).alien.ships
        left.first { it.type.special == lostCounter }.let { it.alive = false }
        val pick = chooseCpuShip(AiLevel.ACE, rng, left, cfg.humanFleet[0])!!
        assertTrue(pick.alive)
        assertNull(chooseCpuShip(AiLevel.ACE, rng, left.onEach { it.alive = false }, null))
    }
}
