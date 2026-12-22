package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchTest {
    private fun run(m: Match, seconds: Double) = repeat((seconds / m.cfg.dt).toInt()) { m.step() }

    @Test
    fun startsWithBothShipsInOrbitOppositeEachOther() {
        val m = Match()
        assertEquals(Outcome.PLAYING, m.outcome)
        assertEquals(m.cfg.hull, m.human.hull)
        assertTrue(m.human.x < m.cfg.cx && m.alien.x > m.cfg.cx)
        run(m, 10.0) // no input: both just orbit
        assertEquals(Outcome.PLAYING, m.outcome)
        assertEquals(m.cfg.spawnRadius, m.physics.distToStar(m.human.x, m.human.y), 5.0)
    }

    @Test
    fun shotsInheritShipVelocityAndCurveTowardsTheStar() {
        val m = Match()
        val s = m.human
        // Point the nose straight along +y (tangential at the spawn point, left of the star)
        s.heading = Math.PI / 2
        val vy0 = s.vy
        assertTrue(m.fire(s))
        val shot = m.shots.first { it.active }
        assertEquals(vy0 + m.cfg.muzzleSpeed, shot.vy, 1e-9)
        assertEquals(s.vx, shot.vx, 1e-9)
        val x0 = shot.x
        s.controls.clear()
        run(m, 0.5)
        // The star is at +x from the shot, so gravity bends it to +x
        assertTrue("shot bent towards the star: dx=${shot.x - x0}", shot.x - x0 > 5)
    }

    @Test
    fun shotsExpireAndAreAbsorbedByTheStar() {
        val m = Match()
        m.human.heading = 0.0 // straight at the star
        m.human.vx = 0.0; m.human.vy = 0.0
        m.fire(m.human)
        val shot = m.shots.first { it.active }
        run(m, 1.0)
        assertFalse("absorbed by the star", shot.active)

        val m2 = Match()
        m2.human.heading = Math.PI // away from the star
        m2.fire(m2.human)
        val shot2 = m2.shots.first { it.active }
        run(m2, m2.cfg.shotLife + 0.1)
        assertFalse("expired", shot2.active)
    }

    @Test
    fun cooldownAndShotLimitHold() {
        val m = Match()
        assertTrue(m.fire(m.human))
        assertTrue(m.human.cooldown > 0)
        m.human.controls.fire = true
        m.step() // still cooling down
        assertEquals(1, m.shots.count { it.active && it.owner == Side.HUMAN })
        repeat(m.cfg.maxShotsPerShip + 3) { m.human.cooldown = 0.0; m.fire(m.human) }
        assertEquals(m.cfg.maxShotsPerShip, m.shots.count { it.active && it.owner == Side.HUMAN })
    }

    @Test
    fun hitsCostHullAndTheLastHitWins() {
        val m = Match()
        val a = m.alien
        repeat(m.cfg.hull) { i ->
            // Park a human shot right on the alien
            val shot = m.shots.first { !it.active }
            shot.active = true; shot.owner = Side.HUMAN; shot.life = 1.0
            shot.x = a.x; shot.y = a.y; shot.vx = a.vx; shot.vy = a.vy
            m.physics.prime(shot)
            m.step()
            assertEquals(m.cfg.hull - i - 1, a.hull)
        }
        assertFalse(a.alive)
        assertEquals(Outcome.HUMAN_WINS, m.outcome)
    }

    @Test
    fun ownShotsDoNotHurt() {
        val m = Match()
        val shot = m.shots[0]
        shot.active = true; shot.owner = Side.HUMAN; shot.life = 1.0
        shot.x = m.human.x; shot.y = m.human.y; shot.vx = m.human.vx; shot.vy = m.human.vy
        m.physics.prime(shot)
        m.step()
        assertEquals(m.cfg.hull, m.human.hull)
    }

    @Test
    fun fallingIntoTheStarLosesTheRound() {
        val m = Match()
        m.human.vx = 0.0; m.human.vy = 0.0 // stop dead: straight drop
        run(m, 5.0)
        assertFalse(m.human.alive)
        assertEquals(Outcome.ALIEN_WINS, m.outcome)
    }

    @Test
    fun bothLostTogetherIsADraw() {
        val m = Match()
        m.human.vx = 0.0; m.human.vy = 0.0
        m.alien.vx = 0.0; m.alien.vy = 0.0
        run(m, 5.0)
        assertEquals(Outcome.DRAW, m.outcome)
    }

    @Test
    fun rammingHurtsBothAndBouncesThemApart() {
        val m = Match()
        m.human.x = 500.0; m.human.y = 100.0; m.human.vx = 100.0; m.human.vy = 0.0
        m.alien.x = 530.0; m.alien.y = 100.0; m.alien.vx = -100.0; m.alien.vy = 0.0
        m.physics.prime(m.human); m.physics.prime(m.alien)
        m.step()
        assertEquals(m.cfg.hull - 1, m.human.hull)
        assertEquals(m.cfg.hull - 1, m.alien.hull)
        assertTrue("bounced", m.human.vx < 0 && m.alien.vx > 0)
        m.step() // ram cooldown: no double damage
        assertEquals(m.cfg.hull - 1, m.human.hull)
    }

    @Test
    fun resetRestoresAFreshRound() {
        val m = Match()
        m.human.vx = 0.0; m.human.vy = 0.0
        run(m, 5.0)
        m.reset()
        assertEquals(Outcome.PLAYING, m.outcome)
        assertTrue(m.human.alive && m.alien.alive)
        assertEquals(m.cfg.hull, m.human.hull)
        assertTrue(m.shots.none { it.active })
    }

    @Test
    fun turningAndThrustFollowTheControls() {
        val m = Match()
        val h0 = m.human.heading
        m.human.controls.turn = 1
        m.step()
        assertEquals(h0 + m.cfg.turnRate * m.cfg.dt, m.human.heading, 1e-9)
        m.human.controls.turn = 0
        m.human.controls.thrust = true
        val e0 = m.physics.energy(m.human)
        repeat(30) { m.step() }
        assertTrue(m.human.thrusting)
        assertTrue("prograde thrust adds energy", m.physics.energy(m.human) > e0)
    }

    @Test
    fun shotLivesItsTunedLifetimeAndNoLonger() {
        val cfg = Config()
        // Playtest 0.2.0: shots must fade before they can loop the arena (about half the old 3 s).
        assertEquals(1.5, cfg.shotLife, 1e-9)
        assertTrue("range under half the arena width", cfg.muzzleSpeed * cfg.shotLife < cfg.width / 2)
        val m = Match()
        m.human.heading = Math.PI // away from the star
        assertTrue(m.fire(m.human))
        val shot = m.shots.first { it.active }
        run(m, cfg.shotLife * 0.9)
        assertTrue("still alive at 90% of its life", shot.active)
        run(m, cfg.shotLife * 0.1 + 2 * cfg.dt)
        assertFalse("gone just after its life", shot.active)
    }

    @Test
    fun shotsFadeOnlyInTheLastFifteenPercent() {
        val cfg = Config()
        assertEquals(0.15, cfg.shotFadeFraction, 1e-9)
        assertEquals(1.0, shotAlpha(cfg.shotLife, cfg), 1e-9)
        assertEquals(1.0, shotAlpha(cfg.shotLife * 0.16, cfg), 1e-9)
        assertEquals(0.5, shotAlpha(cfg.shotLife * 0.075, cfg), 1e-9)
        assertTrue(shotAlpha(cfg.shotLife * 0.01, cfg) < shotAlpha(cfg.shotLife * 0.1, cfg))
        assertEquals(0.0, shotAlpha(0.0, cfg), 1e-9)
        assertEquals(1.0, shotAlpha(0.5, Config(shotFadeFraction = 0.0)), 1e-9)
    }

    @Test
    fun capOfFourLiveShotsPerShipFreesUpWhenOneExpires() {
        val m = Match()
        assertEquals(4, m.cfg.maxShotsPerShip)
        m.human.heading = Math.PI
        repeat(4) { m.human.cooldown = 0.0; assertTrue(m.fire(m.human)) }
        m.human.cooldown = 0.0
        assertFalse("fifth shot refused", m.fire(m.human))
        assertTrue("the alien's own cap is separate", m.fire(m.alien))
        m.shots.first { it.active && it.owner == Side.HUMAN }.life = 0.0
        m.step()
        m.human.cooldown = 0.0
        assertTrue("a slot frees when a shot expires", m.fire(m.human))
        val custom = Match(Config(maxShotsPerShip = 2))
        repeat(5) { custom.human.cooldown = 0.0; custom.fire(custom.human) }
        assertEquals(2, custom.shots.count { it.active && it.owner == Side.HUMAN })
    }
}
