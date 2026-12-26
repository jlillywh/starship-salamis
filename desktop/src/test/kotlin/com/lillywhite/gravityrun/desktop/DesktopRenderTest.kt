package com.lillywhite.gravityrun.desktop

import android.content.Context
import com.lillywhite.gravityrun.R
import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.MenuLayout
import com.lillywhite.gravityrun.game.Renderer
import com.lillywhite.gravityrun.game.Screen
import com.lillywhite.gravityrun.game.Settings
import com.lillywhite.gravityrun.game.TouchControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** The shared renderer drawing through the Java2D stand-in, at desktop window sizes, every screen. */
class DesktopRenderTest {
    private val sizes = listOf(1280 to 720, 1920 to 1080, 2560 to 1440, 800 to 600, 1366 to 768, 1080 to 1350)

    private fun frame(s: GameSession, w: Int, h: Int, touch: Boolean = false, save: String? = null): BufferedImage {
        val d = densityFor(w, h)
        val controls = TouchControls().apply { layout(w, h, d) }
        s.layout = MenuLayout(w, h, d)
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val r = Renderer(Context(d)).apply { checkFit = true }
        r.render(android.graphics.Canvas(g, w, h), s, w, h, if (touch) controls else null)
        // every menu string inside its box, no edge marker on the minimap or a hint plate (artist, bible 1.10)
        assertEquals("${w}x$h ${s.screen}", emptyList<String>(), r.overflows.toList())
        DesktopHints().draw(g, w, h, s, DesktopSettings(), false)
        g.dispose()
        if (save != null) File(save).apply { parentFile.mkdirs(); ImageIO.write(img, "png", this) }
        return img
    }

    private fun colours(img: BufferedImage): Int {
        val seen = HashSet<Int>()
        for (y in 0 until img.height step 7) for (x in 0 until img.width step 7) seen += img.getRGB(x, y) and 0xF0F0F0
        return seen.size
    }

    private fun count(img: BufferedImage, argb: Int): Int {
        var n = 0
        for (y in 0 until img.height step 2) for (x in 0 until img.width step 2) if (img.getRGB(x, y) == argb) n++
        return n
    }

    private fun session() = GameSession(Settings(), seed = 3, arenas = loadArenas())

    @Test
    fun theDesktopLoadsTheGamesArenasArtAndStrings() {
        assertEquals(listOf("LONE STAR", "GIANT'S WAKE", "MOON FIELD", "CLOCKWORK", "TIDE RACE"), loadArenas().map { it.name })
        val ctx = Context()
        val xml = File("app/src/main/res/values/art_colors.xml").readText()
        val inkHex = Regex("name=\"ink\">#([0-9A-Fa-f]+)<").find(xml)!!.groupValues[1]
        assertEquals("R baked from the app's colours", (0xFF000000L or inkHex.takeLast(6).toLong(16)).toInt(), ctx.getColor(R.color.ink))
        assertEquals("Android escapes undone", "Sticky blobs that gum up the target's thrust", ctx.getString(R.string.weapon_desc_glue))
        assertTrue(ctx.getString(R.string.pick_ammo).format(3).startsWith("3 SHOTS"))
        for (n in R.values.drawableNames) assertTrue("drawable $n parses", ctx.getDrawable(ctx.resources.getIdentifier(n, "drawable", ctx.packageName)) != null)
        assertEquals(0, ctx.resources.getIdentifier("no_such_ship", "drawable", ctx.packageName))
    }

    @Test
    fun everyScreenDrawsAtEveryWindowSize() {
        val bg = Context().getColor(R.color.space_bg)
        for ((w, h) in sizes) {
            val s = session()
            repeat(60) { s.tick(TouchControls()) }
            val title = frame(s, w, h)
            assertTrue("title at ${w}x$h has art (${colours(title)} colours)", colours(title) > 30)
            s.openPick()
            assertEquals(Screen.PICK, s.screen)
            assertTrue("pick at ${w}x$h", colours(frame(s, w, h)) > 30)
            s.lockIn()
            repeat(120) { s.tick(TouchControls()) }
            assertEquals(Screen.PLAYING, s.screen)
            val play = frame(s, w, h, save = if (w == 1920) "previews/desktop.png" else "desktop/build/gallery/desktop_${w}x$h.png")
            assertTrue("mostly space", count(play, bg) > (w * h / 4) * 0.4)
            // The player's ship is drawn near the middle of the window
            var shipPixels = 0
            for (y in h / 2 - h / 8 until h / 2 + h / 8) for (x in w / 2 - h / 8 until w / 2 + h / 8) if (play.getRGB(x, y) != bg) shipPixels++
            assertTrue("ship in the middle at ${w}x$h", shipPixels > 50)
            s.requestPause(); s.tick(TouchControls())
            assertEquals(Screen.PAUSED, s.screen)
            assertTrue(colours(frame(s, w, h)) > 10)
        }
    }

    @Test
    fun touchButtonsCanBeShownForTouchScreens() {
        val s = session()
        s.openPick(); s.lockIn(); repeat(30) { s.tick(TouchControls()) }
        val bg = Context().getColor(R.color.space_bg)
        val with = frame(s, 1280, 720, touch = true, save = "desktop/build/gallery/desktop_touch.png")
        val without = frame(s, 1280, 720)
        val corner = { img: BufferedImage -> var n = 0; for (y in 560 until 720) for (x in 0 until 300) if (img.getRGB(x, y) != bg) n++; n }
        assertTrue("rotate buttons drawn bottom left", corner(with) > corner(without) + 2000)
    }

    @Test
    fun theHintsTellDesktopPlayersTheirKeysAndPad() {
        val s = session()
        val h = DesktopHints()
        val ds = DesktopSettings()
        assertTrue(h.lines(s, ds, false).joinToString().contains("ENTER: FLY"))
        assertTrue(h.lines(s, ds, true).joinToString().contains("A: FLY"))
        s.openPick(); s.lockIn(); s.tick(TouchControls())
        // FIRE's hint follows the ship's own ammo (CEO f3fff019): a bolt ship holds to fire, a gunship lets go to blow
        s.match.human.fly(s.match.cfg.humanFleet.first { it.ammo.kind == com.lillywhite.gravityrun.core.WeaponKind.BOLT })
        val bolt = h.lines(s, ds, false).joinToString()
        assertTrue(bolt, bolt.contains("HOLD SPACE: FIRE") && !bolt.contains("FUSE") && bolt.contains("W: THRUST"))
        s.match.human.fly(s.match.cfg.humanFleet.first { it.ammo.kind == com.lillywhite.gravityrun.core.WeaponKind.FUSE })
        val keys = h.lines(s, ds, false).joinToString()
        assertTrue(keys, keys.contains("HOLD SPACE: FUSE SHELL") && keys.contains("W: THRUST"))
        ds.bind(Action.FIRE, 0, java.awt.event.KeyEvent.VK_L)
        assertTrue("rebinding shows up in the hint", h.lines(s, ds, false).joinToString().contains("HOLD L: FUSE SHELL"))
        repeat((DesktopHints.HINT_TIME / s.match.cfg.dt).toInt() + 5) { s.tick(TouchControls()) }
        assertTrue("then it gets out of the way", h.lines(s, ds, false).isEmpty() || s.resultShowing())
    }

    @Test
    fun densityKeepsThePhonesProportions() {
        assertEquals(1080 / PHONE_DP_HEIGHT, densityFor(1920, 1080), 1e-4f)
        assertEquals("portrait windows use the short side", densityFor(1080, 1920), densityFor(1920, 1080), 1e-6f)
        assertTrue(densityFor(320, 200) >= 0.75f)
    }

    @Test
    fun withoutTouchButtonsTheCpuMarkerReachesTheScreenEdge() {
        // Desktop play: no buttons at the bottom, so the CPU arrow can sit near the bottom edge, not mid-screen
        val s = session()
        s.openPick(); s.lockIn(); repeat(5) { s.tick(TouchControls()) }
        val m = s.match
        m.alien.x = m.human.x; m.alien.y = (m.human.y + 1500) % m.cfg.height
        m.human.vx = 0.0; m.human.vy = 0.0
        s.camera.snap(m.human)
        val lime = Context().getColor(R.color.hud_alien)
        fun lowestLime(img: BufferedImage): Int {
            var best = -1
            for (y in 0 until img.height) for (x in img.width / 3 until img.width * 2 / 3) if (img.getRGB(x, y) == lime) best = y
            return best
        }
        val free = lowestLime(frame(s, 1280, 720))
        val touch = lowestLime(frame(s, 1280, 720, touch = true))
        assertTrue("found the arrow ($free, $touch)", free > 0 && touch > 0)
        assertTrue("desktop arrow lower than the touch-layout one ($free vs $touch)", free > touch + 40)
        assertTrue("near the bottom edge ($free)", free > 720 * 0.7)
    }

    @Test
    fun theKeyBarFitsNarrowWindowsAndHidesBehindTouchButtons() {
        // artist large-screen pass: at 1080x1350 the flight hint ran off both sides
        val s = session()
        s.openPick(); s.lockIn(); s.tick(TouchControls())
        val hints = DesktopHints()
        val ds = DesktopSettings()
        val raw = hints.lines(s, ds, false)
        val img = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        for (scale in floatArrayOf(1f, 1.25f)) for ((w, h) in listOf(1080 to 1350, 800 to 600, 640 to 480, 1920 to 1080)) {
            val ls = hints.fitted(raw, w, h, scale) { size -> g.getFontMetrics(java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, size)) }
            val fm = g.getFontMetrics(java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, hintsSize(hints)))
            val avail = w - 2 * (minOf(w, h) * 0.03f)
            for (l in ls) assertTrue("${w}x$h: '$l' fits", fm.stringWidth(l) + hintsSize(hints) <= avail)
            assertTrue("${w}x$h: every hint kept", ls.joinToString("   ").replace("   ", " ") == raw.joinToString("   ").replace("   ", " "))
        }
        // Large text (bible 1.15): the key bar starts 1.25 x bigger where it has room
        val title = hints.lines(session(), ds, false)
        hints.fitted(title, 1280, 720, 1f) { size -> g.getFontMetrics(java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, size)) }
        val normal = hintsSize(hints)
        hints.fitted(title, 1280, 720, 1.25f) { size -> g.getFontMetrics(java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, size)) }
        assertEquals("Large key bar at 1280x720", (normal * 1.25f).toDouble(), hintsSize(hints).toDouble(), 1.0)
        // with the touch buttons on, nothing is drawn in flight
        val shot = BufferedImage(1280, 720, BufferedImage.TYPE_INT_ARGB)
        val sg = shot.createGraphics()
        hints.draw(sg, 1280, 720, s, DesktopSettings().apply { touchButtons = true }, false)
        var n = 0
        for (y in 0 until 720 step 4) for (x in 0 until 1280 step 4) if (shot.getRGB(x, y) != 0) n++
        assertEquals("no key bar over the touch buttons", 0, n)
    }

    private fun hintsSize(h: DesktopHints): Int {
        val f = DesktopHints::class.java.getDeclaredField("fontH"); f.isAccessible = true; return f.getInt(h)
    }
}
