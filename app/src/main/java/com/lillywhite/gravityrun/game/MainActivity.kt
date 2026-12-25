package com.lillywhite.gravityrun.game

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import com.lillywhite.gravityrun.R
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.util.Log
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.ArenaFile

class MainActivity : Activity() {
    private lateinit var view: GameView
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phones stay landscape; tablets turn either way (night 2026-12-23, tablet layouts)
        requestedOrientation = orientationFor(resources.configuration.smallestScreenWidthDp)
        CrashReports.install(this)
        view = GameView(this, loadSettings(), loadArenas())
        view.onCrash = { showCrashReport(restart = true) }
        setContentView(view)
        // Crashed last time (on any thread)? Offer the report now
        if (CrashReports.pending(this) != null) view.post { showCrashReport(restart = false) }
        if (Build.VERSION.SDK_INT >= 33) {
            // Predictive back (API 33+; required from target 36): back pauses/resumes, and leaves from the title
            backCallback = OnBackInvokedCallback { onBack() }.also {
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it)
            }
        }
    }

    private var crashDialog: AlertDialog? = null

    /**
     * "Something went wrong" with a Send report button (Android's share sheet: mail, chat, notes...). After a
     * crash in the running game the activity restarts cleanly once the dialog is closed.
     */
    private fun showCrashReport(restart: Boolean) {
        if (isFinishing || crashDialog?.isShowing == true) return
        val report = CrashReports.pending(this) ?: return
        crashDialog = AlertDialog.Builder(this)
            .setTitle(R.string.crash_title)
            .setMessage(R.string.crash_message)
            .setCancelable(false)
            .setPositiveButton(R.string.crash_send) { _, _ ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_subject))
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                try {
                    startActivity(Intent.createChooser(send, getString(R.string.crash_send)))
                } catch (_: ActivityNotFoundException) {
                }
                CrashReports.clear(this)
                if (restart) recreate()
            }
            .setNegativeButton(R.string.crash_close) { _, _ ->
                CrashReports.clear(this)
                if (restart) recreate()
            }
            .show()
    }

    private fun onBack() {
        if (view.session.screen == Screen.TITLE) finish() else view.session.requestBack()
    }

    override fun onResume() {
        super.onResume()
        immersive()
        view.resume()
    }

    override fun onPause() {
        view.pause()
        saveSettings()
        super.onPause()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 33) backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        view.release()
        super.onDestroy()
    }

    /** Every assets/arenas/\*.arena file in name order; a broken file is skipped (and logged), never fatal. */
    private fun loadArenas(): List<Arena> {
        val names = assets.list("arenas")?.filter { it.endsWith(".arena") }?.sorted().orEmpty()
        val arenas = names.mapNotNull { name ->
            try {
                ArenaFile.parse(assets.open("arenas/$name").bufferedReader().use { it.readText() })
            } catch (e: IllegalArgumentException) {
                Log.w("StarshipSalamis", "skipping arena $name: ${e.message}")
                null
            }
        }
        return arenas.ifEmpty { listOf(Arena.classic()) }
    }

    private fun loadSettings(): Settings {
        val p = getSharedPreferences(PREFS, MODE_PRIVATE)
        val level = AiLevel.values().firstOrNull { it.name == p.getString(KEY_LEVEL, null) } ?: AiLevel.PILOT
        return Settings(level = level, sound = p.getBoolean(KEY_SOUND, true),
            reduceMotion = storedReduceMotion(p) || systemReducesMotion(contentResolver), arena = p.getInt(KEY_ARENA, 0),
            largeText = largeTextAtStart(if (p.contains(KEY_LARGE_TEXT)) p.getBoolean(KEY_LARGE_TEXT, false) else null,
                resources.configuration.fontScale))
    }

    private fun storedReduceMotion(p: android.content.SharedPreferences) = p.getBoolean(KEY_REDUCE_MOTION, false)

    private fun saveSettings() {
        val s = view.session.settings
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_LEVEL, s.level.name)
            .putBoolean(KEY_SOUND, s.sound)
            .putBoolean(KEY_REDUCE_MOTION, storedReduceMotion(getSharedPreferences(PREFS, MODE_PRIVATE))) // (never the system's switch)
            .putInt(KEY_ARENA, s.arena)
            .putBoolean(KEY_LARGE_TEXT, s.largeText)
            .apply()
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

    /** Desk/emulator keys: A/D or arrows rotate, W/Up thrust, Space fire, P or Esc pause. */
    private fun button(keyCode: Int): TouchControls.Button? = when (keyCode) {
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> TouchControls.Button.LEFT
        KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> TouchControls.Button.RIGHT
        KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> TouchControls.Button.THRUST
        KeyEvent.KEYCODE_SPACE -> TouchControls.Button.FIRE
        KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_SHIFT_LEFT -> TouchControls.Button.SPECIAL
        else -> null
    }

    // From API 33 back arrives through the OnBackInvokedCallback; only older systems send KEYCODE_BACK here
    @SuppressLint("GestureBackNavigation")
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            // Below API 33 the back key arrives here
            KeyEvent.KEYCODE_BACK -> { onBack(); return true }
            KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_ESCAPE -> { view.session.requestBack(); return true }
            KeyEvent.KEYCODE_ENTER -> {
                if (view.session.screen == Screen.TITLE || view.session.screen == Screen.PICK) view.session.startGameSoon()
                return true
            }
        }
        val b = button(keyCode) ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) view.controls.tap(-1f, -1f)
        view.controls.setKey(b, true)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val b = button(keyCode) ?: return super.onKeyUp(keyCode, event)
        view.controls.setKey(b, false)
        return true
    }

    companion object {
        private const val PREFS = "starship_salamis"
        private const val KEY_LEVEL = "cpu_level"
        private const val KEY_SOUND = "sound"
        private const val KEY_REDUCE_MOTION = "reduce_motion"

        /** Smallest width (dp) from which a device counts as a tablet and may play in portrait too. */
        const val TABLET_MIN_DP = 600

        /** Landscape only on phones (Jason's direction); any orientation the user allows on tablets. */
        fun orientationFor(smallestWidthDp: Int): Int =
            if (smallestWidthDp >= TABLET_MIN_DP) ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        /** The system's accessibility "Remove animations" switch (animator scale 0) turns screen shake off too. */
        fun systemReducesMotion(cr: android.content.ContentResolver): Boolean = try {
            android.provider.Settings.Global.getFloat(cr, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
        private const val KEY_ARENA = "arena"
        private const val KEY_LARGE_TEXT = "large_text"

        /** Android's font size from which Large text starts ON at first launch (CEO bd936afb Q4). */
        const val LARGE_FONT_SCALE = 1.3f

        /**
         * Large text at start-up: the player's saved choice, or (first launch, nothing saved) ON when Android's
         * font size is [LARGE_FONT_SCALE] or more, since the game draws its own text and ignores that setting.
         */
        fun largeTextAtStart(saved: Boolean?, fontScale: Float): Boolean = saved ?: (fontScale >= LARGE_FONT_SCALE - 1e-4f)
    }
}
