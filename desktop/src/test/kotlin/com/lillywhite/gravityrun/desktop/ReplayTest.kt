package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.Settings
import com.lillywhite.gravityrun.game.TouchControls
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.PrintStream

/** `--replay`: a crash report's moment plays on headless from the PC build, on the PC's own arena files. */
class ReplayTest {
    private fun run(report: String): Pair<Boolean, String> {
        val buf = ByteArrayOutputStream()
        val ok = Replay.run(report, loadArenas(), 3.0, PrintStream(buf, true))
        return ok to buf.toString()
    }

    @Test
    fun aReportReplaysHeadlessOnTheBundledArenas() {
        val arenas = loadArenas()
        assertTrue("the arena files are bundled", arenas.size >= 5)
        val s = GameSession(Settings(), seed = 8, arenas = arenas)
        s.selectArena(2)
        val input = TouchControls().apply { layout(1280, 720) }
        repeat(200) { s.tick(input) }
        val (ok, log) = run("Starship Salamis crash report\n\ngame:\n" + s.crashState())
        assertTrue(log, ok)
        assertTrue(log, "replay: ${arenas[2].name}" in log)
        assertTrue(log, "t 1 s: human" in log || "round over" in log)
    }

    @Test
    fun aReportWithoutASnapshotSaysSo() {
        val (ok, log) = run("Starship Salamis crash report\nno game\n")
        assertFalse(ok)
        assertTrue(log, "no game snapshot" in log)
    }
}
