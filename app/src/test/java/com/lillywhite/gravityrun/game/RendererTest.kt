package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Side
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
 * Renders real frames with Android's graphics on the JVM: every screen must draw. With GR_PREVIEW=1 it
 * also saves previews/latest.png (mid-duel with an explosion), previews/title.png, previews/pause.png and
 * app/build/gallery/ (result, wrap, both explosions).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xxhdpi")
class RendererTest {
    private val w = 2400
    private val h = 1080
    private val save = System.getenv("GR_PREVIEW") != null
    private val app = File(System.getProperty("user.dir")!!).let { if (it.name == "app") it else File(it, "app") }
    private val root = app.parentFile!!
    private val renderer by lazy { Renderer(RuntimeEnvironment.getApplication()) }
    private val input = TouchControls().apply { layout(w, h) }

    private fun session() = GameSession(seed = 4, arenas = Arenas.all()).apply {
        layout = MenuLayout(w, h, RuntimeEnvironment.getApplication().resources.displayMetrics.density)
    }

    private fun frame(s: GameSession, file: File?): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        renderer.render(Canvas(bmp), s, w, h, input)
        if (file != null && save) {
            file.parentFile?.mkdirs()
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bmp
    }

    private fun play(s: GameSession, seconds: Double) = repeat((seconds / s.match.cfg.dt).toInt()) { s.tick(input) }

    @Test
    fun titleScreenDraws() {
        val s = session()
        play(s, 3.0) // the attract duel behind it
        val bmp = frame(s, File(root, "previews/title.png"))
        val fly = s.layout!!.fly
        // The FLY! pill is drawn in its bright fill
        assertNotEquals(bmp.getPixel(10, h / 2), bmp.getPixel(((fly[0] + fly[2]) / 2 - fly[2] * 0.0f).toInt() - 200, ((fly[1] + fly[3]) / 2).toInt()))
    }

    @Test
    fun everyArenaDrawsItsPlanets() {
        val s = session()
        for (i in s.arenas.indices) {
            s.selectArena(i)
            s.startGame()
            play(s, 1.5)
            val bmp = frame(s, File(app, "build/gallery/arena_${i + 1}.png"))
            // Each planet's centre is drawn (not plain space)
            val scale = h / 900f
            val ox = (w - 1600 * scale) / 2
            val bg = bmp.getPixel((ox + 5).toInt(), h / 2)
            for (p in s.match.arena.planets) {
                val px = bmp.getPixel((ox + p.x * scale).toInt(), (p.y * scale).toInt())
                assertTrue("${s.match.arena.name}: planet at ${p.x},${p.y} drawn", px != bg)
            }
        }
    }

    @Test
    fun midDuelWithAnExplosionAndSavesThePreview() {
        val s = session()
        s.selectArena(1) // GIANT'S WAKE: the preview shows planets
        s.startGame()
        play(s, 2.5)
        assertTrue("both ships still flying for the preview", s.match.human.alive && s.match.alien.alive)
        // Blow up an alien-coloured burst and a human-coloured burst near the ships for the shot
        s.particles.alienExplosion(s.match.alien.x + 120, s.match.alien.y, 0.0, 0.0)
        s.particles.hitSparks(s.match.human.x, s.match.human.y, Side.HUMAN)
        repeat(12) { s.particles.step(1f / 120f) }
        val bmp = frame(s, File(root, "previews/latest.png"))
        // The giant is drawn where it sits (not plain space)
        val scale = h / 900f
        val giant = s.match.arena.planets[0]
        val ox = (w - 1600 * scale) / 2
        assertNotEquals(bmp.getPixel((ox + giant.x * scale).toInt(), (giant.y * scale).toInt()), bmp.getPixel(w / 2, 5))
    }

    @Test
    fun momentsNoStillHasCaughtYet() {
        // FLY! pressed, sound off on the title
        val s = session()
        val lay = s.layout!!
        input.tap(lay.titleSoundX, lay.titleSoundY); s.tick(input)
        input.tap((lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2); s.tick(input)
        assertTrue(s.flyPress > 0 && !s.settings.sound)
        frame(s, File(app, "build/gallery/title_fly_pressed_sound_off.png"))

        // The human's starburst pop at 0.05 s, and the DEFEAT screen
        val d = session()
        d.startGame()
        d.match.human.vx = 0.0; d.match.human.vy = 0.0
        var guard = 0
        while (d.match.human.alive && guard++ < 2000) d.tick(input)
        play(d, 0.05)
        frame(d, File(app, "build/gallery/human_pop.png"))
        play(d, 1.2)
        assertTrue(d.resultShowing() && d.match.outcome == Outcome.ALIEN_WINS)
        frame(d, File(app, "build/gallery/defeat.png"))
    }

    @Test
    fun pausePanelDraws() {
        val s = session()
        s.startGame()
        play(s, 1.0)
        s.requestPause()
        s.tick(input)
        assertTrue(s.screen == Screen.PAUSED)
        frame(s, File(root, "previews/pause.png"))
    }

    @Test
    fun explosionsResultAndWrapDraw() {
        val s = session()
        s.startGame()
        s.particles.humanExplosion(500.0, 450.0, 0.0, 0.0)
        s.particles.alienExplosion(1100.0, 450.0, 0.0, 0.0)
        repeat(18) { s.particles.step(1f / 120f) }
        frame(s, File(app, "build/gallery/explosions.png"))

        // Ships across edges: drawn on both sides
        val m = s.match
        m.human.x = 8.0; m.human.y = 300.0
        m.alien.x = 1595.0; m.alien.y = 895.0
        val bmp = frame(s, File(app, "build/gallery/wrap.png"))
        // Pixels near the opposite edges hold ship art, not plain space
        val scale = h / 900f
        val ox = (w - 1600 * scale) / 2
        // The human sits 8 u right of the left edge; its copy must show just inside the right edge
        val arenaRight = (ox + 1600 * scale).toInt()
        val y = (300 * scale).toInt()
        val bg = bmp.getPixel(arenaRight - 60, y - 60)
        assertTrue("human copy at the right edge", (arenaRight - 20 until arenaRight - 3).any { bmp.getPixel(it, y) != bg })
        assertTrue("nothing drawn in the letterbox bar", (arenaRight + 5 until arenaRight + 40).all { bmp.getPixel(it, y) == bmp.getPixel(w - 2, y) })

        m.alien.vx = 0.0; m.alien.vy = 0.0
        m.alien.x = 1000.0; m.alien.y = 450.0
        m.physics.prime(m.alien)
        var guard = 0
        while (m.outcome == Outcome.PLAYING && guard++ < 2000) s.tick(input)
        play(s, 1.2)
        assertTrue(s.resultShowing())
        frame(s, File(app, "build/gallery/result.png"))
    }
}
