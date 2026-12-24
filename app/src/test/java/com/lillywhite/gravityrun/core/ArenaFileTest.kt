package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ArenaFileTest {
    @Test
    fun theShippedArenasAllParse() {
        val all = Arenas.all()
        assertTrue("2-3 hand-made layouts plus the classic", all.size >= 3)
        assertEquals(listOf("LONE STAR", "GIANT'S WAKE", "MOON FIELD", "CLOCKWORK", "TIDE RACE"), all.map { it.name })
        assertTrue("the hand-made ones have several planets", all.drop(1).all { it.planets.size >= 3 })
        assertTrue("and several looks", all.flatMap { a -> a.planets.map { it.look } }.toSet().size == PlanetLook.values().size)
    }

    @Test
    fun loneStarHasItsStarInTheMiddleOfTheBigWorld() {
        // The big-world LONE STAR: the heaviest body is a sun at the world's centre (like the code's classic
        // arena), the player starts in orbit around it and the CPU starts out of sight, screens away
        val cfg = Config()
        val file = Arenas.named("LONE STAR")
        val star = file.planets[0]
        assertEquals(PlanetLook.SUN, star.look)
        assertEquals(cfg.cx, star.x, 0.0); assertEquals(cfg.cy, star.y, 0.0)
        assertTrue(file.planets.all { it.gm <= star.gm })
        assertEquals(0, (file.human as SpawnSpec.Orbit).planet)
        val ph = Physics(cfg, file)
        val a = Body(); val b = Body()
        ph.spawn(file.human, a); ph.spawn(file.alien, b)
        assertTrue("CPU starts off screen", kotlin.math.hypot(ph.wrapDx(a.x, b.x), ph.wrapDy(a.y, b.y)) > cfg.viewWidth)
    }

    @Test
    fun parsesBothSpawnKindsCommentsAndBlankLines() {
        val a = ArenaFile.parse(
            """
            # a comment
            name TEST FIELD
            planet lava 400 450 50 2e6   # trailing comment

            planet ICE 1100 450 40 1.5e6
            human at 100 100 10 -20
            alien orbit 1 150 270
            """.trimIndent()
        )
        assertEquals("TEST FIELD", a.name)
        assertEquals(PlanetLook.ICE, a.planets[1].look)
        val at = a.human as SpawnSpec.At
        assertEquals(-20.0, at.vy, 0.0)
        assertEquals(1, (a.alien as SpawnSpec.Orbit).planet)
    }

    private fun expectError(text: String, line: Int, words: String) {
        try {
            ArenaFile.parse(text.trimIndent())
            fail("should have rejected: $words")
        } catch (e: ArenaFormatException) {
            assertEquals("line of: ${e.message}", line, e.line)
            assertTrue("'${e.message}' mentions '$words'", e.message!!.contains(words))
        }
    }

    @Test
    fun badFilesAreRejectedWithTheLineNumber() {
        val ok = "human orbit 0 200 0\nalien orbit 0 200 180"
        expectError("name X\nplanet moon 800 450 40 1e6\n$ok", 2, "unknown planet look")
        expectError("name X\nplanet rock 800 450 40 lots\n$ok", 2, "expected a number")
        expectError("name X\nplanet rock 20 450 40 1e6\n$ok", 2, "sticks out")
        expectError("name X\nplanet rock 800 450 40 1e6\nplanet ice 880 450 30 1e6\n$ok", 3, "too close")
        expectError("planet rock 800 450 40 1e6\n$ok", 3, "missing 'name'")
        expectError("name X\nplanet rock 800 450 40 1e6\nhuman orbit 0 50 0\nalien orbit 0 200 180", 3, "too close to a planet")
        expectError("name X\nplanet rock 800 450 40 1e6\nhuman orbit 3 200 0\nalien orbit 0 200 180", 3, "no planet 3")
        expectError("name X\nplanet rock 800 450 40 1e6\nhuman fly 1 2\nalien orbit 0 200 180", 3, "'orbit' or 'at'")
        expectError("name X\nwormhole 1 2 3\n$ok", 2, "unknown command")
    }
}
