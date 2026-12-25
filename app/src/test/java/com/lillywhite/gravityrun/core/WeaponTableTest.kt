package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every weapon has a complete number table (night 2026-12-24 coverage: several branches had no test). */
class WeaponTableTest {
    private val cfg = Config()

    @Test
    fun everyWeaponHasItsNumbers() {
        for (k in WeaponKind.values()) {
            assertTrue("$k costs energy", cfg.energyCost(k) > 0)
            assertTrue("$k has a pause", cfg.cooldownOf(k) > 0)
            assertTrue("$k does damage", cfg.damageOf(k) > 0)
            val flies = k in setOf(WeaponKind.BOLT, WeaponKind.FUSE, WeaponKind.GLUE, WeaponKind.SEEKER)
            assertEquals("$k flies: speed", flies, cfg.projectileSpeed(k) > 0)
            assertEquals("$k flies: life", flies, cfg.projectileLife(k) > 0)
            assertEquals("$k flies: radius", flies, cfg.projectileRadius(k) > 0)
            assertEquals("$k flies: live cap", flies, cfg.maxLive(k) > 0)
        }
        // the blaster's pause is per ship; the fuse shell shares the blaster's
        val slow = cfg.humanShip.copy(blasterPause = cfg.humanShip.blasterPause * 2)
        assertEquals(cfg.cooldownOf(WeaponKind.BOLT) * 2, cfg.cooldownOf(WeaponKind.BOLT, slow), 1e-12)
        assertEquals(cfg.cooldownOf(WeaponKind.BOLT, slow), cfg.cooldownOf(WeaponKind.FUSE, slow), 0.0)
        assertEquals("one fuse shell at a time", 1, cfg.maxLive(WeaponKind.FUSE))
    }
}
