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
        assertEquals(listOf("LONE STAR", "GIANT'S WAKE", "MOON FIELD"), all.map { it.name })
        assertTrue("the hand-made ones have several planets", all.drop(1).all { it.planets.size >= 3 })
        assertTrue("and several looks", all.flatMap { a -> a.planets.map { it.look } }.toSet().size == PlanetLook.values().size)
    }

    @Test
    fun loneStarFileIsTheClassicDuel() {
        val file = Arenas.named("LONE STAR")
        val classic = Arena.classic()
        val ph1 = Physics(Config(), file)
        val ph2 = Physics(Config(), classic)
        val a = Body(); val b = Body()
        for ((s1, s2) in listOf(file.human to classic.human, file.alien to classic.alien)) {
            ph1.spawn(s1, a); ph2.spawn(s2, b)
            assertEquals(b.x, a.x, 1e-9); assertEquals(b.y, a.y, 1e-9)
            assertEquals(b.vx, a.vx, 1e-9); assertEquals(b.vy, a.vy, 1e-9)
        }
        assertEquals(classic.planets[0].gm, file.planets[0].gm, 0.0)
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
