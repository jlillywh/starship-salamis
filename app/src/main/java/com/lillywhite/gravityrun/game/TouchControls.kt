package com.lillywhite.gravityrun.game

import android.view.MotionEvent
import com.lillywhite.gravityrun.core.Controls

/**
 * Four on-screen buttons (rotate left, rotate right bottom-left; thrust, fire bottom-right), multi-touch.
 * Touch events arrive on the UI thread; the game thread reads [read]. Keyboard keys add to the same state.
 */
class TouchControls {
    enum class Button { LEFT, RIGHT, THRUST, FIRE }

    val cx = FloatArray(4)
    val cy = FloatArray(4)
    var radius = 0f
        private set

    @Volatile private var touchMask = 0
    @Volatile private var keyMask = 0
    /** Where the latest new finger went down (screen px); written before [tapped]. */
    @Volatile var tapX = -1f
    @Volatile var tapY = -1f
    /** Set by any new finger-down; the game uses it for menus and "tap to restart". */
    @Volatile var tapped = false

    /** Records a tap at (x, y) (touch, or a key press with no position). */
    fun tap(x: Float, y: Float) { tapX = x; tapY = y; tapped = true }

    fun layout(width: Int, height: Int) {
        val r = height * 0.105f
        val m = r * 0.35f
        val y = height - r - m
        radius = r
        cx[Button.LEFT.ordinal] = m + r; cy[Button.LEFT.ordinal] = y
        cx[Button.RIGHT.ordinal] = m * 2 + r * 3; cy[Button.RIGHT.ordinal] = y
        cx[Button.FIRE.ordinal] = width - m - r; cy[Button.FIRE.ordinal] = y
        cx[Button.THRUST.ordinal] = width - m * 2 - r * 3; cy[Button.THRUST.ordinal] = y
    }

    fun pressed(b: Button) = ((touchMask or keyMask) and (1 shl b.ordinal)) != 0

    /** Recomputes which buttons are held from every finger still down. */
    fun onTouch(e: MotionEvent) {
        val action = e.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            tap(e.getX(e.actionIndex), e.getY(e.actionIndex))
        }
        var mask = 0
        if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            val lifted = if (action == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
            for (i in 0 until e.pointerCount) {
                if (i != lifted) mask = mask or hit(e.getX(i), e.getY(i))
            }
        }
        touchMask = mask
    }

    /**
     * Bit of the button under (x, y); the hit area is a little larger than the drawn circle. Where two hit
     * areas overlap (THRUST and FIRE sit 2.35 radii apart) the nearer button wins: the first-listed one used
     * to, so a press on FIRE's inner edge thrust instead of firing (playtest 0.7.1).
     */
    fun hit(x: Float, y: Float): Int {
        val reach = radius * 1.3f
        var best = -1
        var bestD = reach * reach
        for (i in 0 until 4) {
            val dx = x - cx[i]
            val dy = y - cy[i]
            val d = dx * dx + dy * dy
            if (d <= bestD) { best = i; bestD = d }
        }
        return if (best < 0) 0 else 1 shl best
    }

    fun setKey(b: Button, down: Boolean) {
        keyMask = if (down) keyMask or (1 shl b.ordinal) else keyMask and (1 shl b.ordinal).inv()
    }

    /** Copy the held buttons into a ship's controls (heading increases clockwise on screen). */
    fun read(c: Controls) {
        val l = pressed(Button.LEFT)
        val r = pressed(Button.RIGHT)
        c.turn = if (l == r) 0 else if (l) -1 else 1
        c.thrust = pressed(Button.THRUST)
        c.fire = pressed(Button.FIRE)
    }
}
