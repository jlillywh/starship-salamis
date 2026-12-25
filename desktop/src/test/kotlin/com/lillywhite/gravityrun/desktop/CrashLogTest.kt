package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.Settings
import com.lillywhite.gravityrun.game.TouchControls
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** The PC crash report carries the stack trace and the same game snapshot as the phone's. */
class CrashLogTest {
    @Test
    fun theReportHasTheTraceAndTheGameSnapshotAndSurvivesABrokenSnapshot() {
        val dir = Files.createTempDirectory("ss-crash").toFile()
        try {
            val s = GameSession(Settings(), seed = 4)
            val input = TouchControls().apply { layout(1280, 720) }
            repeat(60) { s.tick(input) }
            val text = CrashLog.write(IllegalStateException("boom"), { s.crashState() }, dir).readText()
            assertTrue("trace", "IllegalStateException: boom" in text)
            for (key in listOf("game:", "arena: ${s.match.arena.name}", "human ship: ", "alien ship: "))
                assertTrue("report has '$key'", key in text)
            val broken = CrashLog.write(IllegalStateException("boom"), { error("no") }, dir).readText()
            assertTrue("crash still reported", "IllegalStateException: boom" in broken)
            assertTrue("failure noted", "(snapshot failed: IllegalStateException)" in broken)
            val told = CrashLog.message(java.io.File(dir, "crash-1.txt"))
            for (part in listOf("crash-1.txt", "error", "versions", "game's own numbers")) assertTrue("message names '$part'", part in told)
        } finally {
            dir.deleteRecursively()
        }
    }
}
