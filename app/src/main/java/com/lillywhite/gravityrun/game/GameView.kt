package com.lillywhite.gravityrun.game

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.lillywhite.gravityrun.core.Arena

/**
 * The game surface: a render thread paced by the display (vsync on unlockCanvasAndPost) that runs the
 * session at a fixed 120 Hz physics step, whatever the frame rate.
 */
@SuppressLint("ViewConstructor") // made in code only, never from a layout file
class GameView(context: Context, settings: Settings, arenas: List<Arena>) :
    SurfaceView(context), SurfaceHolder.Callback, Runnable {
    val session = GameSession(settings, arenas = arenas)

    init { CrashReports.state = { session.crashState() } }
    val controls = TouchControls()
    private val renderer = Renderer(context)
    private val sounds = SoundBank(context)

    /** Called on the UI thread if the game loop crashed (its report is already saved). */
    var onCrash: (() -> Unit)? = null

    @Volatile private var running = false
    private var thread: Thread? = null
    private var surfaceReady = false
    @Volatile private var w = 0
    @Volatile private var h = 0

    init {
        holder.addCallback(this)
        isFocusable = true
        keepScreenOn = true
        session.sfx = sounds
    }

    override fun surfaceCreated(holder: SurfaceHolder) { surfaceReady = true; start() }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        w = width; h = height
        controls.layout(width, height, resources.displayMetrics.density)
        session.layout = MenuLayout(width, height, resources.displayMetrics.density)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) { surfaceReady = false; stop() }

    fun resume() { if (surfaceReady) start() }

    /** App going to the background: pause the game and silence it. */
    fun pause() {
        session.requestPause()
        stop()
        sounds.pauseAll()
    }

    fun release() = sounds.release()

    private fun start() {
        if (running) return
        running = true
        thread = Thread(this, "starship-salamis-loop").also { it.start() }
    }

    private fun stop() {
        running = false
        thread?.join(500)
        thread = null
    }

    override fun run() {
        try {
            loop()
        } catch (e: Throwable) {
            // Crash guard: save the report and let the activity show "Something went wrong" instead of
            // the app vanishing
            running = false
            CrashReports.write(context, e, Thread.currentThread().name)
            post { onCrash?.invoke() }
        }
    }

    private fun loop() {
        var last = System.nanoTime()
        var acc = 0.0
        val dt = session.match.cfg.dt
        while (running) {
            val now = System.nanoTime()
            // Clamp long gaps (app switch, debugger) so the game never fast-forwards
            acc += ((now - last) / 1e9).coerceAtMost(0.1)
            last = now
            while (acc >= dt) {
                session.tick(controls)
                acc -= dt
            }
            val canvas: Canvas = (if (Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas())
                ?: continue
            try {
                renderer.render(canvas, session, w, h, controls)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        controls.onTouch(event)
        // Accessibility services see a lifted finger as a click
        if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
