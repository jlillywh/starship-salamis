package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** Each ship type's own main ammunition (CEO f3fff019 / bd936afb Q5): speed, rate, damage and range as fired. */
class AmmoTest {
    private val cfg = Config()

    /** A match in empty space (no gravity) with the human flying [t], still, facing +x, the alien far away. */
    private fun duel(t: ShipType): Match {
        val m = Match(cfg, Arena("EMPTY", emptyList(), SpawnSpec.At(1000.0, 1800.0, 0.0, 0.0), SpawnSpec.At(5000.0, 1800.0, 0.0, 0.0)))
        m.human.fly(t)
        m.reset()
        for (s in arrayOf(m.human, m.alien)) { s.vx = 0.0; s.vy = 0.0; s.heading = 0.0; m.physics.prime(s) }
        return m
    }

    private fun press(m: Match, steps: Int = 1) { repeat(steps) { m.human.controls.fire = true; m.step() } }

    @Test
    fun everyTypeFiresItsOwnAmmo() {
        for (t in cfg.humanFleet + cfg.alienFleet) {
            val m = duel(t)
            press(m)
            val shot = m.shots.first { it.active && it.owner == Side.HUMAN }
            assertEquals("${t.id}: kind", t.ammo.kind, shot.kind)
            assertEquals("${t.id}: look", t.ammo.id, shot.ammoId)
            assertEquals("${t.id}: damage", t.ammo.damage, shot.damage)
            assertEquals("${t.id}: radius", t.ammo.radius, shot.radius, 0.0)
            // launch speed relative to the (still) ship, before gravity (none here)
            assertEquals("${t.id}: speed", t.ammo.speed, hypot(shot.vx, shot.vy), 1.0)
            // energy per shot
            assertEquals("${t.id}: energy", cfg.energyMax - t.ammo.energy, m.human.energy, t.profile.recharge * cfg.dt * 2)
        }
    }

    @Test
    fun rangeIsSpeedTimesLifeAndTheShotFadesOut() {
        for (t in (cfg.humanFleet + cfg.alienFleet).filter { it.ammo.kind == WeaponKind.BOLT }) {
            val m = duel(t)
            press(m)
            m.human.controls.fire = false
            val shot = m.shots.first { it.active && it.owner == Side.HUMAN }
            val x0 = shot.x
            var steps = 0
            while (shot.active && steps < 10_000) { m.step(); steps++ }
            val flown = (steps + 1) * cfg.dt
            assertEquals("${t.id}: life", t.ammo.life, flown, cfg.dt * 2)
            assertTrue("${t.id}: travelled about its range", kotlin.math.abs(m.physics.wrapDx(x0, shot.x) - t.ammo.range) < t.ammo.speed * cfg.dt * 3)
        }
    }

    @Test
    fun rateIsTheShipsPauseTimesTheAmmosScale() {
        for (t in (cfg.humanFleet + cfg.alienFleet).filter { it.ammo.kind == WeaponKind.BOLT }) {
            val m = duel(t)
            press(m)
            val want = t.profile.blasterPause * cfg.blasterPauseScale * t.ammo.pauseScale
            assertEquals("${t.id}: pause", want, m.human.cooldown + cfg.dt, cfg.dt * 1.5)
            // held: the next shot comes when the pause ends, not before
            val shotsBefore = m.liveShots(m.human, WeaponKind.BOLT)
            press(m, (want / cfg.dt).toInt() - 2)
            assertEquals("${t.id}: no shot inside the pause", shotsBefore, m.liveShots(m.human, WeaponKind.BOLT))
        }
    }

    @Test
    fun aHitDoesTheAmmosDamage() {
        for (t in (cfg.humanFleet + cfg.alienFleet).filter { it.ammo.kind == WeaponKind.BOLT }) {
            val m = duel(t)
            m.alien.x = m.human.x + 200; m.physics.prime(m.alien)
            val hull = m.alien.hull
            press(m)
            m.human.controls.fire = false
            var guard = 0
            while (m.alien.hull == hull && guard++ < 200) m.step()
            assertEquals("${t.id}: damage", hull - t.ammo.damage, m.alien.hull)
        }
    }

    @Test
    fun rolesDifferAndTheGunshipsKeepTheFuse() {
        val byId = (cfg.humanFleet + cfg.alienFleet).associateBy { it.id }
        // the long ships keep the press-and-hold missile (CEO 5574395a, bd936afb Q5)
        assertEquals(WeaponKind.FUSE, byId.getValue("lancer").ammo.kind)
        assertEquals(WeaponKind.FUSE, byId.getValue("blinker").ammo.kind)
        // role pairs share numbers (balance), every role differs from the others
        for ((h, a) in listOf("dart" to "sporeling", "courser" to "leechmaw", "lancer" to "blinker", "bulwark" to "wailbell"))
            assertEquals("$h / $a share ammo", byId.getValue(h).ammo, byId.getValue(a).ammo)
        val needle = byId.getValue("dart").ammo; val bolt = byId.getValue("courser").ammo; val slug = byId.getValue("bulwark").ammo
        assertTrue("needle fastest", needle.speed > bolt.speed && bolt.speed > slug.speed)
        assertTrue("needle out-reached by the bolt", needle.range < bolt.range)
        assertTrue("slug hits hardest", slug.damage > bolt.damage && bolt.damage == needle.damage)
        assertTrue("slug slowest to fire", slug.pauseScale > 1 && needle.pauseScale < 1)
        assertNotEquals(needle.id, bolt.id); assertNotEquals(bolt.id, slug.id)
    }

    @Test
    fun theFuseShipStillLaunchesOnPressAndBlowsOnRelease() {
        val m = duel(cfg.humanFleet.first { it.id == "lancer" })
        press(m, 30)
        assertTrue("fuse shell flying while held", m.liveFuse(m.human) != null)
        m.human.controls.fire = false; m.step()
        assertFalse("let go: it blew", m.liveFuse(m.human) != null)
    }
}
