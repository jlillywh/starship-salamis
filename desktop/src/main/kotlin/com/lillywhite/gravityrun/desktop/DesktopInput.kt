package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.Screen
import com.lillywhite.gravityrun.game.TouchControls
import java.awt.event.KeyEvent

/**
 * Keyboard and gamepad -> the game, on the game-loop thread. Flight actions hold the same buttons the phone's
 * touch controls do (a key and the pad can both hold one); menu keys drive the title, pick and pause screens
 * without a mouse. Pure logic over a real [GameSession], so it is unit-tested headless.
 *
 * Menus: TITLE  left/right = CPU skill (or 1-3), R or pad up/down = arena, M = sound, confirm or FIRE = FLY!
 *        PICK   left/right = choose a ship (or 1-4), confirm or FIRE = launch, pause = back to the title
 *        PLAYING pause = pause; on a result screen confirm or FIRE = continue
 *        PAUSED pause or confirm = resume, Q = quit to the title, M = sound
 */
class DesktopInput(private val settings: DesktopSettings, private val session: GameSession, private val controls: TouchControls) {
    private val keyHeld = HashMap<Action, Int>()
    private val padHeld = HashSet<Action>()

    /** A key went down ([repeat] = auto-repeat) or up. */
    fun key(code: Int, down: Boolean, repeat: Boolean = false) {
        val a = settings.actionFor(code)
        if (a != null) {
            val n = keyHeld[a] ?: 0
            keyHeld[a] = if (down) n + (if (repeat) 0 else 1) else maxOf(0, n - 1)
            if (a.button != null) refresh()
        }
        if (down && !repeat) press(a, code)
    }

    /** The pad's intent for this frame. */
    fun pad(i: PadIntent) {
        val changed = padHeld != i.held
        if (changed) { padHeld.clear(); padHeld += i.held; refresh() }
        if (i.confirm) press(Action.CONFIRM, 0)
        if (i.back) press(Action.PAUSE, 0)
        if (i.menuLeft) menuStep(-1)
        if (i.menuRight) menuStep(1)
        if ((i.menuUp || i.menuDown) && session.screen == Screen.TITLE) session.selectArena(session.settings.arena + if (i.menuUp) -1 else 1)
    }

    /** Lets go of everything (window lost focus). */
    fun releaseAll() { keyHeld.clear(); padHeld.clear(); refresh() }

    private fun refresh() {
        for (a in Action.values()) {
            val b = a.button ?: continue
            controls.setKey(b, (keyHeld[a] ?: 0) > 0 || a in padHeld)
        }
    }

    private fun press(a: Action?, code: Int) {
        val digit = if (code in KeyEvent.VK_1..KeyEvent.VK_9) code - KeyEvent.VK_1 else if (code in KeyEvent.VK_NUMPAD1..KeyEvent.VK_NUMPAD9) code - KeyEvent.VK_NUMPAD1 else -1
        when (session.screen) {
            Screen.TITLE -> when {
                a == Action.CONFIRM || a == Action.FIRE -> session.startGameSoon()
                a == Action.LEFT -> menuStep(-1)
                a == Action.RIGHT -> menuStep(1)
                digit in 0..2 -> session.settings.level = AiLevel.values()[digit]
                code == KeyEvent.VK_R || code == KeyEvent.VK_TAB -> session.selectArena(session.settings.arena + 1)
                code == KeyEvent.VK_M -> session.settings.sound = !session.settings.sound
            }
            Screen.PICK -> when {
                a == Action.CONFIRM || a == Action.FIRE -> session.startGameSoon()
                a == Action.LEFT -> menuStep(-1)
                a == Action.RIGHT -> menuStep(1)
                a == Action.PAUSE -> session.requestBack()
                digit in 0..3 -> session.pickShip(digit)
            }
            Screen.PLAYING -> when {
                a == Action.PAUSE -> session.requestBack()
                session.resultShowing() && (a == Action.CONFIRM || a == Action.FIRE) -> controls.tap(-1f, -1f)
            }
            Screen.PAUSED -> when {
                a == Action.PAUSE || a == Action.CONFIRM -> session.requestBack()
                code == KeyEvent.VK_Q -> session.toTitle()
                code == KeyEvent.VK_M -> session.settings.sound = !session.settings.sound
            }
        }
    }

    /** Left/right on a menu: the CPU skill on the title, the next ship still flying on the pick screen. */
    private fun menuStep(d: Int) {
        when (session.screen) {
            Screen.TITLE -> {
                val n = AiLevel.values().size
                session.settings.level = AiLevel.values()[(session.settings.level.ordinal + d + n) % n]
            }
            Screen.PICK -> {
                val ships = session.battle.human.ships
                val start = ships.indexOf(session.humanChoice).coerceAtLeast(0)
                for (k in 1..ships.size) {
                    val i = ((start + d * k) % ships.size + ships.size) % ships.size
                    if (session.pickShip(i)) return
                }
            }
            else -> {}
        }
    }

    /** True while [b] is held by a key or the pad (for tests and the settings readout). */
    fun held(b: TouchControls.Button) = controls.pressed(b)
}
