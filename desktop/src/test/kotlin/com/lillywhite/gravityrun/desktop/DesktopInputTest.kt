package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.Controls
import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.MenuLayout
import com.lillywhite.gravityrun.game.Screen
import com.lillywhite.gravityrun.game.Settings
import com.lillywhite.gravityrun.game.TouchControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.event.KeyEvent

class DesktopInputTest {
    private val ds = DesktopSettings()
    private val session = GameSession(Settings(), seed = 1, arenas = listOf(Arena.classic(), Arena.classic())).apply { layout = MenuLayout(1280, 720, 1.8f) }
    private val controls = TouchControls().apply { layout(1280, 720) }
    private val input = DesktopInput(ds, session, controls)
    private fun tick(n: Int = 1) = repeat(n) { session.tick(controls) }
    private fun tap(code: Int) { input.key(code, true); input.key(code, false) }
    private fun fly() { tap(KeyEvent.VK_ENTER); tick(); tap(KeyEvent.VK_ENTER); tick() }

    @Test
    fun defaultKeysHoldTheFlightControls() {
        val c = Controls()
        input.key(KeyEvent.VK_W, true); input.key(KeyEvent.VK_A, true); input.key(KeyEvent.VK_SPACE, true)
        controls.read(c)
        assertTrue(c.thrust && c.turn == -1 && c.fire && !c.special)
        input.key(KeyEvent.VK_A, false); input.key(KeyEvent.VK_RIGHT, true); input.key(KeyEvent.VK_E, true)
        controls.read(c)
        assertTrue("arrow keys are the alternates", c.turn == 1 && c.special)
        input.key(KeyEvent.VK_SPACE, true, repeat = true) // auto-repeat doesn't double-count
        input.key(KeyEvent.VK_SPACE, false)
        controls.read(c)
        assertFalse("one release lets go after an auto-repeat", c.fire)
    }

    @Test
    fun twoKeysOrAKeyAndThePadHoldOneButton() {
        input.key(KeyEvent.VK_W, true); input.key(KeyEvent.VK_UP, true)
        input.key(KeyEvent.VK_W, false)
        assertTrue("still held by the other key", input.held(TouchControls.Button.THRUST))
        input.key(KeyEvent.VK_UP, false)
        assertFalse(input.held(TouchControls.Button.THRUST))
        val i = PadIntent().apply { held += Action.FIRE }
        input.pad(i)
        input.key(KeyEvent.VK_SPACE, true); input.key(KeyEvent.VK_SPACE, false)
        assertTrue("the pad keeps holding FIRE", input.held(TouchControls.Button.FIRE))
        input.pad(PadIntent())
        assertFalse(input.held(TouchControls.Button.FIRE))
        input.key(KeyEvent.VK_W, true); input.releaseAll()
        assertFalse("losing focus lets go of everything", input.held(TouchControls.Button.THRUST))
    }

    @Test
    fun reboundKeysWork() {
        ds.bind(Action.FIRE, 0, KeyEvent.VK_L)
        input.key(KeyEvent.VK_L, true)
        assertTrue(input.held(TouchControls.Button.FIRE))
        input.key(KeyEvent.VK_L, false)
        ds.bind(Action.THRUST, 1, KeyEvent.VK_L)
        input.key(KeyEvent.VK_L, true)
        assertTrue("a key moves to its new action", input.held(TouchControls.Button.THRUST) && !input.held(TouchControls.Button.FIRE))
    }

    @Test
    fun theTitleAndPickScreensWorkFromTheKeyboard() {
        assertEquals(Screen.TITLE, session.screen)
        tap(KeyEvent.VK_1); assertEquals(AiLevel.CADET, session.settings.level)
        tap(KeyEvent.VK_RIGHT); assertEquals(AiLevel.PILOT, session.settings.level)
        tap(KeyEvent.VK_LEFT); tap(KeyEvent.VK_LEFT); assertEquals("wraps round", AiLevel.ACE, session.settings.level)
        tap(KeyEvent.VK_R); assertEquals(1, session.settings.arena)
        val sound = session.settings.sound
        tap(KeyEvent.VK_M); assertEquals(!sound, session.settings.sound)
        tap(KeyEvent.VK_ENTER); tick()
        assertEquals(Screen.PICK, session.screen)
        val ships = session.battle.human.ships
        tap(KeyEvent.VK_RIGHT); assertEquals(ships[1], session.humanChoice)
        tap(KeyEvent.VK_4); assertEquals(ships[3], session.humanChoice)
        tap(KeyEvent.VK_RIGHT); assertEquals("wraps to the first", ships[0], session.humanChoice)
        tap(KeyEvent.VK_ESCAPE); tick()
        assertEquals("back to the title", Screen.TITLE, session.screen)
        fly()
        assertEquals(Screen.PLAYING, session.screen)
    }

    @Test
    fun pauseResumeAndQuitFromTheKeyboard() {
        fly()
        tap(KeyEvent.VK_ESCAPE); tick()
        assertEquals(Screen.PAUSED, session.screen)
        tap(KeyEvent.VK_P); tick()
        assertEquals(Screen.PLAYING, session.screen)
        tap(KeyEvent.VK_ESCAPE); tick()
        tap(KeyEvent.VK_Q)
        assertEquals(Screen.TITLE, session.screen)
    }

    @Test
    fun theResultScreenContinuesWithConfirmOrFire() {
        fly()
        session.match.human.hull = 0; session.match.human.alive = false
        tick((3.0 / session.match.cfg.dt).toInt())
        assertTrue(session.resultShowing())
        tap(KeyEvent.VK_SPACE); tick()
        assertFalse("continued", session.screen == Screen.PLAYING && session.resultShowing())
    }

    @Test
    fun thePadDrivesTheMenusToo() {
        val i = PadIntent()
        i.menuRight = true; input.pad(i); i.menuRight = false
        assertEquals(AiLevel.ACE, session.settings.level)
        i.menuDown = true; input.pad(i); i.menuDown = false
        assertEquals(1, session.settings.arena)
        i.confirm = true; input.pad(i); i.confirm = false; tick()
        assertEquals(Screen.PICK, session.screen)
        i.confirm = true; input.pad(i); i.confirm = false; tick()
        assertEquals(Screen.PLAYING, session.screen)
        i.back = true; input.pad(i); i.back = false; tick()
        assertEquals("Start pauses", Screen.PAUSED, session.screen)
    }

    /** The same one-finger touches the window's mouse listener sends. */
    private fun mouse(action: Int, x: Float, y: Float) = controls.onTouch(android.view.MotionEvent(action, floatArrayOf(x), floatArrayOf(y)))

    @Test
    fun aMouseWorksTheOnScreenButtonsLikeOneFinger() {
        // night item 5: mouse input. Press on FIRE holds it, dragging off lets go, releasing lets go
        val f = TouchControls.Button.FIRE.ordinal
        val th = TouchControls.Button.THRUST.ordinal
        mouse(android.view.MotionEvent.ACTION_DOWN, controls.cx[f], controls.cy[f])
        assertTrue(controls.pressed(TouchControls.Button.FIRE))
        mouse(android.view.MotionEvent.ACTION_MOVE, controls.cx[th], controls.cy[th])
        assertFalse("dragged off FIRE", controls.pressed(TouchControls.Button.FIRE))
        assertTrue("onto THRUST", controls.pressed(TouchControls.Button.THRUST))
        mouse(android.view.MotionEvent.ACTION_MOVE, 640f, 360f)
        assertFalse(controls.pressed(TouchControls.Button.THRUST))
        mouse(android.view.MotionEvent.ACTION_UP, 640f, 360f)
        for (b in TouchControls.Button.values()) assertFalse(controls.pressed(b))
    }

    @Test
    fun aMouseClickWorksTheMenus() {
        val lay = session.layout!!
        tick()
        mouse(android.view.MotionEvent.ACTION_DOWN, (lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2)
        mouse(android.view.MotionEvent.ACTION_UP, (lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2)
        tick(30)
        assertEquals("FLY! clicked", Screen.PICK, session.screen)
        mouse(android.view.MotionEvent.ACTION_DOWN, (lay.lockIn[0] + lay.lockIn[2]) / 2, (lay.lockIn[1] + lay.lockIn[3]) / 2)
        mouse(android.view.MotionEvent.ACTION_UP, (lay.lockIn[0] + lay.lockIn[2]) / 2, (lay.lockIn[1] + lay.lockIn[3]) / 2)
        tick()
        assertEquals("LAUNCH! clicked", Screen.PLAYING, session.screen)
    }

    @Test
    fun soundNeverStopsTheGameEvenWithoutAnAudioDevice() {
        // build machines and some PCs have no mixer: every sound then plays as silence instead of throwing
        val sfx = DesktopSfx()
        for (s in com.lillywhite.gravityrun.core.Sfx.values()) repeat(4) { sfx.play(s) }
        val loops = com.lillywhite.gravityrun.core.Sfx.values().filter { it.loops }
        sfx.engines(loops[0], loops[5], 0.6f); sfx.engines(loops[0], loops[5], 0.1f); sfx.engines(loops[1], null, 0f)
        sfx.engines(null, null, 0f)
        sfx.close()
    }
}
