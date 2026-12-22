package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsTest {
    @Test
    fun matchReportsFireHitDeathAndFizz() {
        val m = Match()
        m.human.heading = 0.0 // at the star, from a standstill so the shot flies straight in
        m.human.vx = 0.0; m.human.vy = 0.0
        m.human.controls.fire = true
        m.step()
        assertEquals(1, m.events.count(EventType.FIRE))
        m.human.controls.fire = false
        var fizz = 0
        repeat(60) { m.step(); fizz += m.events.count(EventType.STAR_FIZZ) } // 0.5 s: before the ship falls in too
        assertEquals("the shot fizzled in the star", 1, fizz)

        val m2 = Match()
        repeat(m2.cfg.hull) {
            val shot = m2.shots.first { !it.active }
            shot.active = true; shot.owner = Side.HUMAN; shot.life = 1.0
            shot.x = m2.alien.x; shot.y = m2.alien.y; shot.vx = m2.alien.vx; shot.vy = m2.alien.vy
            m2.physics.prime(shot)
            m2.step()
            assertEquals(1, m2.events.count(EventType.HIT))
        }
        assertEquals("the last hit also reports the death", 1, m2.events.count(EventType.DEATH))
        m2.step()
        assertEquals("events are per step", 0, m2.events.count)
    }

    @Test
    fun humanExplodesInShardsAlienInDropletsAndRings() {
        val p = Particles(Config())
        p.humanExplosion(400.0, 300.0, 0.0, 0.0)
        assertEquals(1, p.count(ParticleKind.POP_HUMAN))
        assertTrue(p.count(ParticleKind.SHARD) in 18..24)
        assertTrue(p.count(ParticleKind.CHUNK) in 3..5)
        assertEquals("never droplets on the human side", 0, p.count(ParticleKind.DROP))
        p.clear()
        p.alienExplosion(400.0, 300.0, 0.0, 0.0)
        assertEquals(1, p.count(ParticleKind.POP_ALIEN))
        assertTrue(p.count(ParticleKind.DROP) in 16..20)
        assertEquals(2, p.count(ParticleKind.RING))
        assertEquals("never shards on the alien side", 0, p.count(ParticleKind.SHARD))
    }

    @Test
    fun hitBitsTakeTheShootersColourAndEverythingFades() {
        val p = Particles(Config())
        p.hitSparks(100.0, 100.0, victim = Side.ALIEN)
        assertTrue(p.count(ParticleKind.SPARK) in 6..8)
        assertEquals("human shot hit the alien: cyan bits", 3, p.count(ParticleKind.BIT_HUMAN))
        p.humanExplosion(500.0, 500.0, 100.0, 0.0)
        p.alienExplosion(900.0, 500.0, 0.0, 0.0)
        repeat(90) { p.step(1f / 60f) } // 1.5 s: longer than any particle's life
        assertEquals(0, p.liveCount())
    }

    @Test
    fun poolIsCappedAndParticlesWrapAndSlow() {
        val cfg = Config()
        val p = Particles(cfg)
        repeat(20) { p.alienExplosion(800.0, 450.0, 0.0, 0.0) }
        assertEquals(Particles.CAP, p.liveCount())
        p.clear()
        p.spawn(ParticleKind.SPARK, 1, cfg.width - 1, 100.0, 600.0, 0.0, 0f, 0f, 1f, 1f, 5f, 5f)
        val i = (0 until p.capacity).first { p.alive(it) }
        val v0 = p.vx[i]
        p.step(1f / 60f)
        assertTrue("wrapped: x=${p.x[i]}", p.x[i] < 20f)
        assertEquals("2% drag per 60 fps frame", v0 * 0.98f, p.vx[i], 0.5f)
    }

    @Test
    fun matchEventsTurnIntoEffects() {
        val m = Match()
        val p = Particles(m.cfg)
        m.human.vx = 0.0; m.human.vy = 0.0 // falls into the star
        var guard = 0
        while (m.human.alive && guard++ < 1000) { m.step(); p.react(m) }
        assertEquals(1, p.count(ParticleKind.POP_HUMAN))
    }

    @Test
    fun wrapGhostsCoverEdgesAndCorners() {
        val out = DoubleArray(6)
        assertEquals("middle: no copies", 0, wrapGhosts(800.0, 450.0, 40.0, 1600.0, 900.0, out))
        assertEquals(1, wrapGhosts(10.0, 450.0, 40.0, 1600.0, 900.0, out))
        assertEquals("near the left edge: a copy one width to the right", 1600.0, out[0], 0.0)
        assertEquals(1, wrapGhosts(800.0, 890.0, 40.0, 1600.0, 900.0, out))
        assertEquals("near the bottom: a copy one height up", -900.0, out[1], 0.0)
        assertEquals("corner: 3 copies (4 drawn in all)", 3, wrapGhosts(1590.0, 5.0, 40.0, 1600.0, 900.0, out))
        assertEquals(-1600.0, out[0], 0.0); assertEquals(0.0, out[1], 0.0)
        assertEquals(0.0, out[2], 0.0); assertEquals(900.0, out[3], 0.0)
        assertEquals(-1600.0, out[4], 0.0); assertEquals(900.0, out[5], 0.0)
    }
}
