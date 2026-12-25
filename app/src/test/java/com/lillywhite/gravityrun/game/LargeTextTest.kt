package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.Arenas
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Large text (CEO bd936afb Q4, bible 1.15): the first-start rule, the toggles and the relayout. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LargeTextTest {
    @Test
    fun firstStartFollowsTheSystemFontSize() {
        // nothing saved yet: on at Android font scale 1.3 or more, off below
        assertFalse(MainActivity.largeTextAtStart(null, 1.0f))
        assertFalse(MainActivity.largeTextAtStart(null, 1.15f))
        assertTrue(MainActivity.largeTextAtStart(null, 1.3f))
        assertTrue(MainActivity.largeTextAtStart(null, 2.0f))
        // after that the player's own choice wins either way
        assertFalse(MainActivity.largeTextAtStart(false, 2.0f))
        assertTrue(MainActivity.largeTextAtStart(true, 1.0f))
    }

    @Test
    fun titleToggleSwitchesAndRelayouts() {
        val s = GameSession(seed = 1, arenas = Arenas.all()).apply { layout = MenuLayout(2400, 1080, 2.75f) }
        val normal = s.layout!!
        assertEquals(1f, normal.textScale, 0f)
        val bar = normal.playerBar.copyOf()
        val t = TouchControls().apply { layout(2400, 1080, 2.75f) }
        t.tap(normal.titleLargeX, normal.titleLargeY); s.tick(t)
        assertTrue(s.settings.largeText)
        val large = s.layout!!
        assertEquals(GameSession.LARGE_TEXT_SCALE, large.textScale, 0f)
        // the energy bar and pause button move down under the bigger pips; nothing else moves
        assertTrue(large.playerBar[1] > bar[1])
        assertTrue(large.pauseY > normal.pauseY)
        assertArrayEquals(normal.fly, large.fly, 0f)
        assertTrue(s.largeTextCaption > 0)
        // a resize keeps the scale
        s.layout = MenuLayout(1080, 2400, 2.75f)
        assertEquals(GameSession.LARGE_TEXT_SCALE, s.layout!!.textScale, 0f)
        // and the caption runs out after 1.5 s
        repeat(200) { s.tick(t) }
        assertEquals(0.0, s.largeTextCaption, 0.0)
        // tapping again switches it back to the Normal layout
        val back = s.layout!!
        t.tap(back.titleLargeX, back.titleLargeY); s.tick(t)
        assertFalse(s.settings.largeText)
        assertEquals(1f, s.layout!!.textScale, 0f)
    }

    @Test
    fun pausePanelToggleWorksToo() {
        val s = GameSession(seed = 2, arenas = Arenas.all()).apply { layout = MenuLayout(2400, 1080, 2.75f) }
        val t = TouchControls().apply { layout(2400, 1080, 2.75f) }
        val lay = s.layout!!
        t.tap((lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2); repeat(30) { s.tick(t) }
        t.tap((lay.lockIn[0] + lay.lockIn[2]) / 2, (lay.lockIn[1] + lay.lockIn[3]) / 2); s.tick(t)
        assertEquals(Screen.PLAYING, s.screen)
        s.requestPause(); s.tick(t)
        assertEquals(Screen.PAUSED, s.screen)
        t.tap(lay.panelLargeX, lay.panelLargeY); s.tick(t)
        assertTrue(s.settings.largeText)
        // it doesn't resume or quit: still paused
        assertEquals(Screen.PAUSED, s.screen)
    }

    @Test
    fun theTogglesSitTopLeftMirroringSound() {
        val lay = MenuLayout(2400, 1080, 2.75f)
        assertEquals(lay.titleSoundY, lay.titleLargeY, 0f)
        assertTrue(lay.titleLargeX < 2400 / 2f && lay.titleSoundX > 2400 / 2f)
        assertEquals(lay.titleLargeX, 2400 - lay.titleSoundX, 1f)
        assertTrue(lay.panelLargeX < lay.panelSoundX)
        // 48 dp target
        assertTrue(lay.soundR * 2 >= 48 * 2.75f - 1)
    }
}
