@file:Suppress("unused")

package android.view

/**
 * Desktop stand-in for MotionEvent, enough for TouchControls.onTouch: the desktop feeds mouse presses as
 * one-finger touches (so the on-screen buttons and menus work with a mouse or a touch screen).
 */
class MotionEvent(val actionMasked: Int, private val xs: FloatArray, private val ys: FloatArray, val actionIndex: Int = 0) {
    val pointerCount get() = xs.size
    val action get() = actionMasked
    fun getX(i: Int) = xs[i]
    fun getY(i: Int) = ys[i]
    fun getX() = xs[0]
    fun getY() = ys[0]
    fun getPointerId(i: Int) = i

    companion object {
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        const val ACTION_MOVE = 2
        const val ACTION_CANCEL = 3
        const val ACTION_POINTER_DOWN = 5
        const val ACTION_POINTER_UP = 6
    }
}
