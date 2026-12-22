package com.lillywhite.gravityrun.game

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

class MainActivity : Activity() {
    private lateinit var view: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        view = GameView(this)
        setContentView(view)
    }

    override fun onResume() {
        super.onResume()
        immersive()
        view.resume()
    }

    override fun onPause() {
        view.pause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    private fun immersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }
    }

    /** Desk/emulator keys: A/D or arrows rotate, W/Up thrust, Space fire, any key restarts. */
    private fun button(keyCode: Int): TouchControls.Button? = when (keyCode) {
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> TouchControls.Button.LEFT
        KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> TouchControls.Button.RIGHT
        KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> TouchControls.Button.THRUST
        KeyEvent.KEYCODE_SPACE -> TouchControls.Button.FIRE
        else -> null
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val b = button(keyCode) ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) view.controls.tapped = true
        view.controls.setKey(b, true)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val b = button(keyCode) ?: return super.onKeyUp(keyCode, event)
        view.controls.setKey(b, false)
        return true
    }
}
