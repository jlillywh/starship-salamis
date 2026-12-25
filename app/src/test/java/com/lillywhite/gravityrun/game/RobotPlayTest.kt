package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robot play (night 2026-12-24 item 8): on every arena, a robot pilot flies the player's ship through the real
 * game flow (title > pick > bouts with carried starts > results > match result > a new battle) against the
 * CPU, with frames drawn along the way: nothing throws, every bout ends, no battle waits on a pick it can't
 * make, and every battle ends in at most 7 bouts. (Balance per arena and overall is ArenaBalanceTest.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RobotPlayTest {
    private val ctx = RuntimeEnvironment.getApplication()

    @Test
    fun aRobotPlaysWholeBattlesOnEveryArena() {
        val w = 2400; val h = 1080
        val renderer = Renderer(ctx)
        val canvas = Canvas(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888))
        val arenas = Arenas.all()
        var humanBattles = 0; var battles = 0
        for ((ai, arena) in arenas.withIndex()) for (level in listOf(AiLevel.PILOT, AiLevel.ACE)) {
            val input = TouchControls().apply { layout(w, h) }
            val s = GameSession(Settings(level = level), seed = 40L + ai, arenas = arenas).apply {
                layout = MenuLayout(w, h, ctx.resources.displayMetrics.density)
                autopilot = CpuPilot(AiLevel.ACE, seed = 900L + ai)
            }
            s.selectArena(ai)
            val lay = s.layout!!
            var ticks = 0
            fun tick() { s.tick(input); if (++ticks % 30 == 0) renderer.render(canvas, s, w, h, input) }
            fun tap(r: FloatArray) { input.tap((r[0] + r[2]) / 2, (r[1] + r[3]) / 2); tick() }
            repeat(30) { tick() }
            tap(lay.fly); repeat(30) { tick() }
            assertEquals("${arena.name}: pick screen", Screen.PICK, s.screen)
            var bouts = 0
            while (true) {
                tap(lay.lockIn)
                assertEquals("${arena.name} bout ${bouts + 1}: launched", Screen.PLAYING, s.screen)
                assertEquals("${arena.name}: on its own arena", arena.name, s.match.arena.name)
                var t = 0.0
                while (!s.resultShowing() && t < 180.0) { tick(); t += s.match.cfg.dt }
                assertTrue("${arena.name} $level bout ${bouts + 1} ends (${s.match.outcome})", s.resultShowing())
                bouts++
                assertTrue("${arena.name}: at most 7 bouts", bouts <= 7)
                val over = s.battle.outcome != Outcome.PLAYING
                if (over) {
                    battles++
                    if (s.battle.outcome == Outcome.HUMAN_WINS) humanBattles++
                }
                repeat(10) { tick() }
                input.tap(w / 2f, h / 2f); tick()
                assertEquals("${arena.name}: back to a pick", Screen.PICK, s.screen)
                if (over) break
            }
        }
        println("robot play: ${arenas.size} arenas x 2 CPU levels, robot (Ace) won $humanBattles of $battles battles")
        assertEquals(arenas.size * 2, battles)
    }
}
