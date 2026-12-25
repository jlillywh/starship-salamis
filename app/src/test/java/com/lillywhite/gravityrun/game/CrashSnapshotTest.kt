package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.CrashSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.hypot

/** A crash report's game snapshot sets the same moment up again headless (moons, ships and all). */
class CrashSnapshotTest {
    @Test
    fun aSnapshotRestoresTheMomentAndItPlaysOnTheSame() {
        val arenas = Arenas.all()
        val s = GameSession(Settings(), seed = 11, arenas = arenas)
        s.selectArena(arenas.indexOfFirst { it.name == "CLOCKWORK" }) // moving moons: the clock matters
        val input = TouchControls().apply { layout(2400, 1080) }
        repeat(400) { s.tick(input) }
        val report = "Starship Salamis crash report\n...\n\ngame:\n" + s.crashState()
        val r = CrashSnapshot.restore(report, arenas)
        assertNotNull(r); r!!
        val m = s.match
        assertEquals("CLOCKWORK", r.arena.name)
        assertEquals(m.time, r.time, 0.005)
        for ((a, b) in listOf(m.human to r.human, m.alien to r.alien)) {
            assertEquals(a.type, b.type)
            assertEquals(a.x, b.x, 0.051); assertEquals(a.y, b.y, 0.051)
            assertEquals(a.vx, b.vx, 0.0051); assertEquals(a.vy, b.vy, 0.0051)
            assertEquals(a.heading, b.heading, 0.00006)
            assertEquals(a.hull, b.hull); assertEquals(a.alive, b.alive); assertEquals(a.ammoUsed, b.ammoUsed)
            assertEquals(a.energy, b.energy, 0.0006)
            assertEquals(a.fireWasDown, b.fireWasDown); assertEquals(a.fuseArmed, b.fuseArmed); assertEquals(a.overheated, b.overheated)
            assertEquals(a.cooldown, b.cooldown, 0.0006); assertEquals(a.specialCooldown, b.specialCooldown, 0.0006)
        }
        val live = m.shots.filter { it.active }
        org.junit.Assert.assertTrue("the moment has shots in flight", live.isNotEmpty())
        assertEquals("shots in flight restored", live.size, r.shots.count { it.active })
        for (sh in live) assertEquals("a ${sh.kind} at its spot", 1, r.shots.count {
            it.active && it.kind == sh.kind && it.owner == sh.owner && hypot(it.x - sh.x, it.y - sh.y) < 0.1 && kotlin.math.abs(it.life - sh.life) < 0.001 })
        // hands off, the original and the replay coast the same way through the same moving gravity
        for (sh in arrayOf(m.human, m.alien, r.human, r.alien)) sh.controls.clear()
        repeat(60) {
            for (sh in arrayOf(m.human, m.alien)) sh.controls.clear()
            m.step(); r.step()
        }
        for ((a, b) in listOf(m.human to r.human, m.alien to r.alien))
            if (a.alive && b.alive) assertEquals("coasts the same: ${a.side}", 0.0, hypot(m.physics.wrapDx(a.x, b.x), m.physics.wrapDy(a.y, b.y)), 2.0)
    }

    @Test
    fun aReportWithoutAGameSectionRestoresNothing() {
        assertNull(CrashSnapshot.restore("Starship Salamis crash report\nno game here\n", Arenas.all()))
    }
}
