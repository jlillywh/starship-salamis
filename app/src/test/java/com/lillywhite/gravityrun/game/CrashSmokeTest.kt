package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.SoundPool
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.WeaponKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v0.8.0 crashed on Jason's phone. Root cause: SoundBank's per-sound volume table still had M2's 7 entries,
 * so the first weapon sound (GLUE, SEEKER, BEAM, BURST, DUD) threw ArrayIndexOutOfBounds on the game thread.
 * These tests drive the real SoundBank (SoundPool shadowed, every sample marked loaded) and the real renderer
 * through the whole flow, so a crash anywhere on that path fails here instead of on a phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xxhdpi")
class CrashSmokeTest {
    private val ctx = RuntimeEnvironment.getApplication()

    /** The real SoundBank with every sample reported loaded, as on a phone a moment after start-up. */
    private fun loadedBank(): SoundBank {
        val bank = SoundBank(ctx)
        val pool = SoundBank::class.java.getDeclaredField("pool").apply { isAccessible = true }.get(bank) as SoundPool
        File(ctx.cacheDir, "sfx").listFiles()!!.forEach { shadowOf(pool).notifyPathLoaded(it.path, true) }
        return bank
    }

    @Test
    fun theRealSoundBankPlaysEverySound() {
        // Regression: threw ArrayIndexOutOfBounds for GLUE and every sound after it
        val bank = loadedBank()
        for (s in Sfx.values()) {
            assertTrue("$s has a mix volume", s.volume > 0f && s.volume <= 1f)
            if (s.loops) { bank.engines(s, null, 0f); bank.engines(s, s, 0.5f); bank.engines(null, s, 0.2f); bank.engines(null, null, 0f) } else bank.play(s)
        }
        bank.release()
    }

    @Test
    fun aWholeGameWithEveryWeaponRunsAndDrawsWithoutCrashing() {
        // Title > pick > round 1 > result > pick > round 2 > result, for each special, with sound on through
        // the real SoundBank, random thumbs on all five buttons (both weapons), a pause, and frames drawn
        val w = 2400
        val h = 1080
        val bank = loadedBank()
        val renderer = Renderer(ctx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rng = java.util.Random(81)
        for (k in WeaponKind.PICKABLE) {
            val input = TouchControls().apply { layout(w, h) }
            val s = GameSession(Settings(level = AiLevel.ACE), seed = 9, arenas = Arenas.all()).apply {
                layout = MenuLayout(w, h, ctx.resources.displayMetrics.density)
                sfx = bank
            }
            val lay = s.layout!!
            var ticks = 0
            fun tick() { s.tick(input); if (++ticks % 12 == 0) renderer.render(canvas, s, w, h, input) }
            fun tap(r: FloatArray) { input.tap((r[0] + r[2]) / 2, (r[1] + r[3]) / 2); tick() }
            repeat(60) { tick() }
            tap(lay.fly); repeat(30) { tick() }
            assertEquals(Screen.PICK, s.screen)
            for (round in 1..2) {
                tap(lay.cards[WeaponKind.PICKABLE.indexOf(k)]); tick()
                tap(lay.lockIn)
                assertEquals("$k round $round", Screen.PLAYING, s.screen)
                var t = 0.0
                var paused = false
                while (!s.resultShowing() && t < 150.0) {
                    if (ticks % 30 == 0) for (b in TouchControls.Button.values()) input.setKey(b, rng.nextInt(3) == 0)
                    if (!paused && t > 3.0) { paused = true; s.requestBack(); repeat(20) { tick() }; s.requestBack() }
                    tick(); t += s.match.cfg.dt
                }
                for (b in TouchControls.Button.values()) input.setKey(b, false)
                assertTrue("$k round $round reaches its result (outcome ${s.match.outcome})", s.resultShowing())
                assertTrue(s.match.outcome != Outcome.PLAYING)
                repeat(10) { tick() }
                input.tap(w / 2f, h / 2f); tick() // tap to fly again
                assertEquals(Screen.PICK, s.screen)
            }
        }
        bank.release()
    }

    @Test
    fun aWholeFleetBattleRunsToItsEndAndANewOneStarts() {
        // M4: bout after bout (the CPU's random thumbs on the player's ship) until one fleet is gone; every bout
        // has a pick, a launch and a result, no bout waits on a pick that can't be made, at most 7 bouts
        val w = 2400
        val h = 1080
        val renderer = Renderer(ctx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rng = java.util.Random(5)
        val input = TouchControls().apply { layout(w, h) }
        val s = GameSession(Settings(level = AiLevel.PILOT), seed = 17, arenas = Arenas.all()).apply {
            layout = MenuLayout(w, h, ctx.resources.displayMetrics.density)
        }
        val lay = s.layout!!
        var ticks = 0
        fun tick() { s.tick(input); if (++ticks % 24 == 0) renderer.render(canvas, s, w, h, input) }
        fun tap(r: FloatArray) { input.tap((r[0] + r[2]) / 2, (r[1] + r[3]) / 2); tick() }
        tap(lay.fly); repeat(30) { tick() }
        var bouts = 0
        while (s.battle.outcome == Outcome.PLAYING) {
            assertEquals("bout ${bouts + 1} pick", Screen.PICK, s.screen)
            renderer.render(canvas, s, w, h, input)
            tap(lay.cards[rng.nextInt(4)]) // a lost ship's card does nothing; a carried winner flies anyway
            tap(lay.lockIn)
            assertEquals("bout ${bouts + 1} launches", Screen.PLAYING, s.screen)
            bouts++
            assertTrue("a fleet battle takes at most 7 bouts", bouts <= 7)
            var t = 0.0
            while (!s.resultShowing() && t < 150.0) {
                if (ticks % 30 == 0) for (b in TouchControls.Button.values()) input.setKey(b, rng.nextInt(3) == 0)
                tick(); t += s.match.cfg.dt
            }
            for (b in TouchControls.Button.values()) input.setKey(b, false)
            assertTrue("bout $bouts ends", s.resultShowing())
            assertFalse("settled", s.battle.inBout)
            renderer.render(canvas, s, w, h, input)
            if (s.battle.outcome != Outcome.PLAYING) break
            input.tap(w / 2f, h / 2f); tick()
        }
        assertTrue("one whole fleet is gone", s.battle.human.defeated || s.battle.alien.defeated)
        assertEquals(bouts, s.battle.bout)
        input.tap(w / 2f, h / 2f); tick() // tap: a fresh battle
        assertEquals(Screen.PICK, s.screen)
        assertEquals(0, s.battle.bout)
        assertEquals(4, s.battle.human.remaining().size)
    }

    @Test
    fun aCrashLeavesAReportThatCanBeSentAndCleared() {
        CrashReports.clear(ctx)
        assertNull(CrashReports.pending(ctx))
        val boom = try { intArrayOf(1, 2)[listOf(5).first()] } catch (e: ArrayIndexOutOfBoundsException) { e }
        CrashReports.write(ctx, boom as Throwable, "starship-salamis-loop")
        val report = CrashReports.pending(ctx)!!
        assertTrue(report.startsWith("Starship Salamis crash report"))
        assertTrue("names the error", "ArrayIndexOutOfBoundsException" in report)
        assertTrue("has the stack trace", "at com.lillywhite.gravityrun.game.CrashSmokeTest" in report)
        assertTrue("names the thread", "thread: starship-salamis-loop" in report)
        assertTrue("app version", "app: " in report)
        CrashReports.clear(ctx)
        assertNull(CrashReports.pending(ctx))
    }

    @Test
    fun aCrashReportCarriesTheGameStateAndAFailingSnapshotStillLeavesTheTrace() {
        // ROADMAP Next 3: the report names the moment (arena, bout, both ships' numbers) so it can be set up
        // again headless
        val s = GameSession(Settings(level = AiLevel.ACE), seed = 3, arenas = Arenas.all())
        val input = TouchControls().apply { layout(2400, 1080) }
        repeat(150) { s.tick(input) }
        val boom = IllegalStateException("boom")
        try {
            CrashReports.state = { s.crashState() }
            CrashReports.write(ctx, boom, "starship-salamis-loop")
            val report = CrashReports.pending(ctx)!!
            assertTrue("trace first", report.indexOf("IllegalStateException: boom") in 0 until report.indexOf("\ngame:\n"))
            for (key in listOf("screen: TITLE", "arena: ${s.match.arena.name}", "cpu: ACE", "bout: ", "human fleet: ",
                "alien fleet: ", "human ship: ", "alien ship: ", "shots active: ")) assertTrue("report has '$key'", key in report)
            // the numbers are the session's own, to 0.1 u
            val at = Regex("human ship: \\S+ at (-?[0-9.]+) (-?[0-9.]+)").find(report)!!.groupValues
            assertEquals(s.match.human.x, at[1].toDouble(), 0.051)
            assertEquals(s.match.human.y, at[2].toDouble(), 0.051)

            CrashReports.state = { error("snapshot broke too") }
            CrashReports.write(ctx, boom, "starship-salamis-loop")
            val second = CrashReports.pending(ctx)!!
            assertTrue("the crash itself is still reported", "IllegalStateException: boom" in second)
            assertTrue("the snapshot failure is noted", "(snapshot failed: IllegalStateException)" in second)
        } finally {
            CrashReports.state = null
            CrashReports.clear(ctx)
        }
    }

    @Test
    fun theInstalledGuardSavesTheReportThenPassesTheCrashOn() {
        // v0.8.1 crash guard, the path a real crash takes: the default handler is wrapped once, writes the
        // report, then hands the crash to the system's handler (so the app still closes as Android expects)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        var passedOn: Throwable? = null
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, e -> passedOn = e }
            CrashReports.clear(ctx)
            CrashReports.install(ctx)
            val guard = Thread.getDefaultUncaughtExceptionHandler()!!
            CrashReports.install(ctx)
            assertTrue("installing twice doesn't wrap twice", Thread.getDefaultUncaughtExceptionHandler() === guard)
            val boom = IllegalStateException("guard test")
            guard.uncaughtException(Thread.currentThread(), boom)
            assertTrue("the system handler still gets the crash", passedOn === boom)
            val report = CrashReports.pending(ctx)!!
            assertTrue("report names the app and the error", report.contains(ctx.packageName) && report.contains("guard test"))
            CrashReports.clear(ctx)
            assertNull(CrashReports.pending(ctx))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }
}
