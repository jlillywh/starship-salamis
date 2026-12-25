package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.desktop.KeyRouter.Route
import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.event.KeyEvent

/** The PC window's key routing (KeyRouter): window keys vs game keys, and held-key auto-repeat. */
class KeyRouterTest {
    @Test
    fun windowKeysNeverReachTheGame() {
        val r = KeyRouter()
        assertEquals(Route.FULL_SCREEN, r.pressed(KeyEvent.VK_F11, false))
        assertEquals(Route.FULL_SCREEN, r.pressed(KeyEvent.VK_ENTER, true))
        assertEquals(Route.CONTROLS, r.pressed(KeyEvent.VK_F1, false))
        assertEquals("plain Enter is the game's (menus)", Route.GAME, r.pressed(KeyEvent.VK_ENTER, false))
    }

    @Test
    fun aHeldKeysAutoRepeatIsMarkedUntilItIsReleased() {
        val r = KeyRouter()
        assertEquals(Route.GAME, r.pressed(KeyEvent.VK_SPACE, false))
        assertEquals(Route.GAME_REPEAT, r.pressed(KeyEvent.VK_SPACE, false))
        assertEquals(Route.GAME_REPEAT, r.pressed(KeyEvent.VK_SPACE, false))
        assertEquals("another key is its own press", Route.GAME, r.pressed(KeyEvent.VK_W, false))
        r.released(KeyEvent.VK_SPACE)
        assertEquals("pressed again after release", Route.GAME, r.pressed(KeyEvent.VK_SPACE, false))
    }
}
