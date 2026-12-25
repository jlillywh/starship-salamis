package com.lillywhite.gravityrun.game

import android.view.MotionEvent
import com.lillywhite.gravityrun.core.Controls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The real touch path (night 2026-12-24 coverage: onTouch had no test): Android MotionEvents with several
 * fingers, as the phone sends them. Thrust with one thumb and fire with the other; lifting one finger keeps the
 * other's button held; the last finger up or a cancel releases everything; every new finger is a tap.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiTouchTest {
    private val t = TouchControls().apply { layout(2400, 1080, 2.75f) }
    private val c = Controls()
    private fun x(b: TouchControls.Button) = t.cx[b.ordinal]
    private fun y(b: TouchControls.Button) = t.cy[b.ordinal]

    private fun event(action: Int, index: Int, vararg fingers: TouchControls.Button): MotionEvent {
        val props = Array(fingers.size) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(fingers.size) { MotionEvent.PointerCoords().apply { x = x(fingers[it]); y = y(fingers[it]) } }
        val a = if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP)
            action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else action
        return MotionEvent.obtain(0L, 0L, a, fingers.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    @Test
    fun twoThumbsThrustAndFireAndLiftOneAtATime() {
        val thrust = TouchControls.Button.THRUST; val fire = TouchControls.Button.FIRE
        t.onTouch(event(MotionEvent.ACTION_DOWN, 0, thrust))
        assertTrue("first finger is a tap", t.tapped); assertEquals(x(thrust), t.tapX, 0.01f)
        t.read(c); assertTrue(c.thrust); assertFalse(c.fire)
        t.tapped = false
        t.onTouch(event(MotionEvent.ACTION_POINTER_DOWN, 1, thrust, fire))
        assertTrue("second finger is a tap too", t.tapped); assertEquals(x(fire), t.tapX, 0.01f)
        t.read(c); assertTrue("both held", c.thrust && c.fire)
        // the thrust thumb lifts (pointer 0 up while both are still in the event): only FIRE stays held
        t.onTouch(event(MotionEvent.ACTION_POINTER_UP, 0, thrust, fire))
        t.read(c); assertFalse("thrust released", c.thrust); assertTrue("fire still held", c.fire)
        t.onTouch(event(MotionEvent.ACTION_UP, 0, fire))
        t.read(c); assertFalse(c.thrust || c.fire)
    }

    @Test
    fun aCancelReleasesEveryButtonAndMovesTrackTheFinger() {
        val left = TouchControls.Button.LEFT; val right = TouchControls.Button.RIGHT
        t.onTouch(event(MotionEvent.ACTION_DOWN, 0, left))
        t.read(c); assertEquals(-1, c.turn)
        t.tapped = false
        // sliding the thumb from LEFT onto RIGHT turns the other way, and a move is not a tap
        t.onTouch(event(MotionEvent.ACTION_MOVE, 0, right))
        t.read(c); assertEquals(1, c.turn); assertFalse("a move is no tap", t.tapped)
        t.onTouch(event(MotionEvent.ACTION_CANCEL, 0, right))
        t.read(c); assertEquals(0, c.turn)
    }
}
