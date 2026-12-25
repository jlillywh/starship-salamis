package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.AiLevel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.awt.event.KeyEvent
import java.io.File

class DesktopSettingsTest {
    @Test
    fun defaultsMatchThePhonesKeyboardControls() {
        val s = DesktopSettings()
        assertEquals(Action.LEFT, s.actionFor(KeyEvent.VK_A))
        assertEquals(Action.THRUST, s.actionFor(KeyEvent.VK_W))
        assertEquals(Action.FIRE, s.actionFor(KeyEvent.VK_SPACE))
        assertEquals(Action.SPECIAL, s.actionFor(KeyEvent.VK_E))
        assertEquals(Action.PAUSE, s.actionFor(KeyEvent.VK_ESCAPE))
        assertNull(s.actionFor(KeyEvent.VK_Z))
        assertNull(s.actionFor(0))
    }

    @Test
    fun bindingAKeyTakesItFromItsOldAction() {
        val s = DesktopSettings()
        s.bind(Action.FIRE, 1, KeyEvent.VK_W)
        assertEquals(Action.FIRE, s.actionFor(KeyEvent.VK_W))
        assertEquals("thrust lost W", 0, s.keys[Action.THRUST]!![0])
        s.bind(Action.FIRE, 1, 0)
        assertNull(s.actionFor(KeyEvent.VK_W))
        s.resetKeys()
        assertEquals(Action.THRUST, s.actionFor(KeyEvent.VK_W))
    }

    @Test
    fun settingsSurviveASaveAndLoad() {
        val f = File.createTempFile("ss-settings", ".properties"); f.deleteOnExit()
        val s = DesktopSettings().apply {
            bind(Action.FIRE, 0, KeyEvent.VK_L); gamepad = false; deadZone = 0.5f; fullScreen = true
            touchButtons = true; sound = false; reduceMotion = true; largeText = true; level = AiLevel.ACE; arena = 4; windowW = 1600; windowH = 900
        }
        s.save(f)
        val t = DesktopSettings.load(f)
        assertArrayEquals(intArrayOf(KeyEvent.VK_L, KeyEvent.VK_J), t.keys[Action.FIRE])
        assertEquals(false, t.gamepad); assertEquals(0.5f, t.deadZone, 0f); assertEquals(true, t.fullScreen)
        assertEquals(true, t.touchButtons); assertEquals(true, t.reduceMotion); assertEquals(true, t.largeText); assertEquals(false, t.sound); assertEquals(AiLevel.ACE, t.level)
        assertEquals(4, t.arena); assertEquals(1600, t.windowW); assertEquals(900, t.windowH)
    }

    @Test
    fun aMissingOrBrokenFileGivesDefaults() {
        assertEquals(Action.FIRE, DesktopSettings.load(File("/nonexistent/x.properties")).actionFor(KeyEvent.VK_SPACE))
        val f = File.createTempFile("ss-bad", ".properties"); f.deleteOnExit()
        f.writeText("deadZone=9\nwindowW=5\nlevel=NOPE\nkey.FIRE=garbage\n")
        val t = DesktopSettings.load(f)
        assertEquals("clamped", 0.8f, t.deadZone, 0f)
        assertEquals(640, t.windowW)
        assertEquals(AiLevel.PILOT, t.level)
        assertEquals(Action.FIRE, t.actionFor(KeyEvent.VK_SPACE))
    }
}
