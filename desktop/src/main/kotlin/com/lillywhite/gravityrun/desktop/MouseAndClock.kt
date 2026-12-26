package com.lillywhite.gravityrun.desktop

import android.view.MotionEvent
import com.lillywhite.gravityrun.game.TouchControls

/**
 * The mouse as one finger on the on-screen buttons and menus: press, drag and release become touch down, move
 * and up at the pointer. If the window loses focus (Alt+Tab) or is minimised with the button still down, the
 * release goes to another window, so [cancel] lets go here; otherwise FIRE or THRUST would stay held.
 */
class MouseRouter(private val controls: TouchControls) {
    var down = false
        private set
    private var lastX = 0f
    private var lastY = 0f

    fun press(x: Float, y: Float) { down = true; send(MotionEvent.ACTION_DOWN, x, y) }
    fun drag(x: Float, y: Float) { if (down) send(MotionEvent.ACTION_MOVE, x, y) }
    fun release(x: Float, y: Float) { if (down) { down = false; send(MotionEvent.ACTION_UP, x, y) } }
    fun cancel() { if (down) { down = false; send(MotionEvent.ACTION_CANCEL, lastX, lastY) } }

    private fun send(action: Int, x: Float, y: Float) {
        lastX = x; lastY = y
        controls.onTouch(MotionEvent(action, floatArrayOf(x), floatArrayOf(y)))
    }
}

/**
 * Fixed-step timing for the game loop: real time in, whole physics steps out. A stall (window drag, a slow
 * frame) is capped at [maxCatchUp] s, so after it the game doesn't fast-forward through seconds of play the
 * player never saw; otherwise no time is lost or gained, so the game runs at true speed.
 */
class FrameClock(private val dt: Double, private val maxCatchUp: Double = 0.1) {
    private var last = Long.MIN_VALUE
    private var acc = 0.0

    /** Steps to run for a frame at [nowNanos]. */
    fun steps(nowNanos: Long): Int {
        if (last != Long.MIN_VALUE) acc += ((nowNanos - last) / 1e9).coerceIn(0.0, maxCatchUp)
        last = nowNanos
        var n = 0
        while (acc >= dt) { acc -= dt; n++ }
        return n
    }

    companion object {
        /** How long to sleep after a frame that took [spentMs] to hit [frameMs] (never negative). */
        fun sleepMs(frameMs: Double, spentMs: Double): Long = (frameMs - spentMs).toLong().coerceAtLeast(0L)
    }
}
