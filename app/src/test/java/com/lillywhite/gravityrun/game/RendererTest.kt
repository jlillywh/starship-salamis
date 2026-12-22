package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders real frames with Android's graphics on the JVM. Always checks that every state draws;
 * with GR_PREVIEW=1 it also saves previews/latest.png (mid-duel) and app/build/gallery/result.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RendererTest {
    private val w = 2400
    private val h = 1080
    private val save = System.getenv("GR_PREVIEW") != null

    /** Two CPU pilots fight for a few seconds so there are shots in the air. */
    private fun midDuel(seconds: Double): Match {
        val m = Match()
        val a = CpuPilot(AiLevel.ACE, seed = 4)
        val b = CpuPilot(AiLevel.PILOT, seed = 9)
        fun step() { a.control(m, m.human); b.control(m, m.alien); m.step() }
        repeat((seconds / m.cfg.dt).toInt()) { step() }
        // Then the first moment with both ships visible (not blinking from a hit) and shots in the air
        var guard = 0
        while (guard++ < 2400 && m.outcome == Outcome.PLAYING &&
            (m.human.sinceHit < 0.5 || m.alien.sinceHit < 0.5 || m.shots.count { it.active } < 3)) step()
        return m
    }

    private fun frame(m: Match, file: File?): Bitmap {
        val r = Renderer(RuntimeEnvironment.getApplication())
        val controls = TouchControls().apply { layout(w, h); setKey(TouchControls.Button.THRUST, true) }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        r.render(Canvas(bmp), m, w, h, controls)
        if (file != null) {
            file.parentFile?.mkdirs()
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bmp
    }

    @Test
    fun midDuelFrameDrawsTheSceneAndSavesThePreview() {
        val m = midDuel(3.2)
        assertTrue(m.outcome == Outcome.PLAYING)
        val root = File(System.getProperty("user.dir")!!).let { if (it.name == "app") it.parentFile!! else it }
        val bmp = frame(m, if (save) File(root, "previews/latest.png") else null)
        // The star's core is drawn at the centre and differs from the space background in the corner
        assertNotEquals(bmp.getPixel(w / 2, h / 2), bmp.getPixel(w / 2, 5))
    }

    @Test
    fun resultScreenDraws() {
        val m = Match()
        m.alien.vx = 0.0; m.alien.vy = 0.0 // alien drops into the star: the human wins
        repeat((6.0 / m.cfg.dt).toInt()) { m.step() }
        assertTrue(m.outcome == Outcome.HUMAN_WINS)
        val root = File(System.getProperty("user.dir")!!)
        frame(m, if (save) File(root, "build/gallery/result.png") else null)
    }
}
