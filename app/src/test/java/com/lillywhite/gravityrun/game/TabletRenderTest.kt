package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import com.lillywhite.gravityrun.core.Arenas
import org.junit.Assert.assertEquals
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
 * Screenshot checks at tablet and portrait sizes (night item 3, 2026-12-23): every screen draws, the flight
 * buttons are painted where the layout puts them, and the menus stay inside the screen. With GR_PREVIEW=1 it
 * saves previews/tablet_*.png and app/build/gallery/tablet_*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletRenderTest {
    private val save = System.getenv("GR_PREVIEW") != null
    private val app = File(System.getProperty("user.dir")!!).let { if (it.name == "app") it else File(it, "app") }

    private fun shoot(name: String, preview: Boolean, large: Boolean = false) {
        val ctx = RuntimeEnvironment.getApplication()
        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val renderer = Renderer(ctx).apply { checkFit = true }
        val input = TouchControls().apply { layout(w, h, dm.density) }
        val s = GameSession(seed = 4, arenas = Arenas.all()).apply { layout = MenuLayout(w, h, dm.density) }
        val lay = s.layout!!
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bg = ctx.getColor(com.lillywhite.gravityrun.R.color.space_bg)
        fun frame(tag: String) {
            bmp.eraseColor(0)
            renderer.render(Canvas(bmp), s, w, h, input)
            if (save) {
                val f = if (preview && !large && tag == "play") File(app.parentFile, "previews/tablet_$name.png")
                    else File(app, "build/gallery/tablet_${name}${if (large) "_large" else ""}_$tag.png")
                f.parentFile?.mkdirs()
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        repeat(30) { s.tick(input) }
        if (large) {
            // Large text is switched on with the title's top-left toggle (CEO bd936afb Q4) and relayouts at once
            input.tap(lay.titleLargeX, lay.titleLargeY); s.tick(input)
            assertTrue("$name: Large text on", s.settings.largeText)
            assertEquals(GameSession.LARGE_TEXT_SCALE, s.layout!!.textScale, 1e-6f)
            assertTrue("$name: caption showing", s.largeTextCaption > 0)
        }
        frame("title")
        val lay2 = s.layout!!
        input.tap((lay2.fly[0] + lay2.fly[2]) / 2, (lay2.fly[1] + lay2.fly[3]) / 2); repeat(30) { s.tick(input) }
        assertEquals(Screen.PICK, s.screen)
        frame("pick")
        // the cards' small text (role, special, STRONG/WEAK) keeps the bible's 12 dp label floor (CEO bd936afb Q3)
        val floor = if (large) 12f * GameSession.LARGE_TEXT_SCALE else 12f
        assertTrue("$name: card text ${renderer.cardSmallText / dm.density} dp", renderer.cardSmallText / dm.density >= floor - 1e-3f)
        input.tap((lay2.lockIn[0] + lay2.lockIn[2]) / 2, (lay2.lockIn[1] + lay2.lockIn[3]) / 2); s.tick(input)
        assertEquals(Screen.PLAYING, s.screen)
        repeat(120) { s.tick(input) }
        frame("play")
        // FIRE is painted at its laid-out centre (not plain space)
        val f = TouchControls.Button.FIRE.ordinal
        assertNotEquals("$name: FIRE drawn", bg, bmp.getPixel(input.cx[f].toInt(), (input.cy[f] + input.rad[f] * 0.9f).toInt()))
        s.requestPause(); s.tick(input)
        assertEquals(Screen.PAUSED, s.screen)
        frame("pause")
        // back to the bout, the alien flies into the sun: the bout result with both fleet rows
        s.requestBack(); s.tick(input)
        assertEquals(Screen.PLAYING, s.screen)
        val m = s.match
        val sun = m.arena.planets[0]
        m.alien.vx = 0.0; m.alien.vy = 0.0
        m.alien.x = sun.x + sun.radius + 30; m.alien.y = sun.y
        m.physics.prime(m.alien)
        var guard = 0
        while (!s.resultShowing() && guard++ < 4000) s.tick(input)
        assertTrue("$name: bout result showing", s.resultShowing())
        frame("result")
        // every menu string (real fonts) stays inside its card, pill or the screen
        assertEquals("$name: text running out of its box", emptyList<String>(), renderer.overflows.toList())
    }

    @Test @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tenInchLandscape() = shoot("landscape", preview = true)

    @Test @Config(sdk = [34], qualifiers = "w800dp-h1280dp-port-xhdpi")
    fun tenInchPortrait() = shoot("portrait", preview = true)

    @Test @Config(sdk = [34], qualifiers = "w1024dp-h600dp-land-hdpi")
    fun sevenInchLandscape() = shoot("7in_landscape", preview = false)

    @Test @Config(sdk = [34], qualifiers = "w600dp-h1024dp-port-hdpi")
    fun sevenInchPortrait() = shoot("7in_portrait", preview = false)

    @Test @Config(sdk = [34], qualifiers = "w1024dp-h1366dp-port-xhdpi")
    fun twelveInchSquarePortrait() = shoot("12in_portrait", preview = false)

    @Test @Config(sdk = [34], qualifiers = "w1366dp-h1024dp-land-xhdpi")
    fun twelveInchSquareLandscape() = shoot("12in_landscape", preview = false)

    @Test @Config(sdk = [34], qualifiers = "w393dp-h873dp-port-xxhdpi")
    fun phonePortrait() = shoot("phone_portrait", preview = false)

    /** The main target: a landscape phone (2400x1080 at 2.75); its cards are compact, with 12 dp small text (CEO bd936afb Q3). */
    @Test @Config(sdk = [34], qualifiers = "w873dp-h393dp-land-xxhdpi")
    fun phoneLandscape() = shoot("phone_landscape", preview = false)

    // Large text (bible 1.15): the same screens and text-fit checks at L = 1.25 on all eight sizes
    @Test @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tenInchLandscapeLarge() = shoot("landscape", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w800dp-h1280dp-port-xhdpi")
    fun tenInchPortraitLarge() = shoot("portrait", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w1024dp-h600dp-land-hdpi")
    fun sevenInchLandscapeLarge() = shoot("7in_landscape", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w600dp-h1024dp-port-hdpi")
    fun sevenInchPortraitLarge() = shoot("7in_portrait", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w1024dp-h1366dp-port-xhdpi")
    fun twelveInchSquarePortraitLarge() = shoot("12in_portrait", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w1366dp-h1024dp-land-xhdpi")
    fun twelveInchSquareLandscapeLarge() = shoot("12in_landscape", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w393dp-h873dp-port-xxhdpi")
    fun phonePortraitLarge() = shoot("phone_portrait", preview = false, large = true)

    @Test @Config(sdk = [34], qualifiers = "w873dp-h393dp-land-xxhdpi")
    fun phoneLandscapeLarge() = shoot("phone_landscape", preview = false, large = true)
}
