package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.CpuPilot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draw-time guard (ROADMAP Next 4, beside TickCostTest): ms per rendered gameplay frame on every arena at
 * phone (2400x1080) and big-tablet (2560x1600) size, drawn by the real renderer into a CPU (software Skia)
 * bitmap. That is slower than a phone's GPU-backed canvas, so the budget is a whole 60 fps frame on this
 * software path: a renderer change that makes it blow through that (an allocation storm, an unbounded loop
 * over stars or shots) fails here long before a phone would show it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DrawCostTest {
    private val ctx = RuntimeEnvironment.getApplication()

    @Test
    fun aGameplayFrameDrawsWithinOneFrameBudget() {
        val renderer = Renderer(ctx)
        val arenas = Arenas.all()
        var worst = 0.0
        val report = StringBuilder()
        for ((w, h) in listOf(2400 to 1080, 2560 to 1600)) {
            val canvas = Canvas(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888))
            for ((ai, arena) in arenas.withIndex()) {
                val input = TouchControls().apply { layout(w, h) }
                val s = GameSession(Settings(level = AiLevel.ACE), seed = 70L + ai, arenas = arenas).apply {
                    layout = MenuLayout(w, h, ctx.resources.displayMetrics.density)
                    autopilot = CpuPilot(AiLevel.ACE, seed = 700L + ai)
                }
                s.selectArena(ai)
                val lay = s.layout!!
                fun tap(r: FloatArray) { input.tap((r[0] + r[2]) / 2, (r[1] + r[3]) / 2); s.tick(input) }
                repeat(30) { s.tick(input) }
                tap(lay.fly); repeat(30) { s.tick(input) }
                tap(lay.lockIn)
                assertEquals("${arena.name}: in play", Screen.PLAYING, s.screen)
                repeat(WARM) { s.tick(input); renderer.render(canvas, s, w, h, input) }
                val ms = DoubleArray(FRAMES)
                for (i in 0 until FRAMES) {
                    s.tick(input)
                    val t0 = System.nanoTime()
                    renderer.render(canvas, s, w, h, input)
                    ms[i] = (System.nanoTime() - t0) / 1e6
                }
                ms.sort()
                val p50 = ms[FRAMES / 2]; val p95 = ms[FRAMES * 95 / 100]
                report.append("  ${w}x$h ${arena.name}: p50 %.2f ms, p95 %.2f ms\n".format(p50, p95))
                worst = maxOf(worst, p95)
            }
        }
        print("draw cost per gameplay frame (software canvas):\n$report")
        assertTrue("worst p95 draw %.2f ms within %.1f ms".format(worst, BUDGET_MS), worst <= BUDGET_MS)
    }

    private companion object {
        const val WARM = 60
        const val FRAMES = 240
        /** One 60 fps frame. */
        const val BUDGET_MS = 16.7
    }
}
