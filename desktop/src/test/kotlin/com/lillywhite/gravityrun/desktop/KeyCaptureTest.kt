package com.lillywhite.gravityrun.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.event.KeyEvent

/** The F1 dialog's rebind step (KeyCapture), headless: what a key press after "press a key..." does. */
class KeyCaptureTest {
    @Test
    fun aPressAfterStartBindsThatSlotAndStealsTheKeyFromItsOldAction() {
        val ds = DesktopSettings()
        val k = KeyCapture(ds)
        assertFalse("no capture running: keys pass through", k.press(KeyEvent.VK_Q))
        val oldThrust = ds.keys[Action.THRUST]!![0]
        k.start(Action.FIRE, 1)
        assertTrue(k.press(oldThrust))
        assertNull("one key per capture", k.waiting)
        assertEquals(oldThrust, ds.keys[Action.FIRE]!![1])
        assertEquals("taken from THRUST", 0, ds.keys[Action.THRUST]!![0])
        assertEquals(Action.FIRE, ds.actionFor(oldThrust))
        assertFalse("the next press is not captured", k.press(KeyEvent.VK_Z))
    }

    @Test
    fun backspaceClearsTheSlotAndTheDialogKeysAreIgnored() {
        val ds = DesktopSettings()
        val k = KeyCapture(ds)
        k.start(Action.LEFT, 0)
        assertFalse("F1 is the dialog's own key", k.press(KeyEvent.VK_F1))
        assertFalse("F11 is full screen", k.press(KeyEvent.VK_F11))
        assertEquals("still waiting", Action.LEFT to 0, k.waiting)
        assertTrue(k.press(KeyEvent.VK_BACK_SPACE))
        assertEquals("cleared", 0, ds.keys[Action.LEFT]!![0])
        assertEquals("shown as none", "(none)", ControlsDialog.name(0))
    }
}
