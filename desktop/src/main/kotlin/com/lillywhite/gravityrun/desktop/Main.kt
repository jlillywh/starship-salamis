package com.lillywhite.gravityrun.desktop

import android.content.Context
import com.lillywhite.gravityrun.R
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.ArenaFile
import com.lillywhite.gravityrun.game.GameSession
import com.lillywhite.gravityrun.game.MenuLayout
import com.lillywhite.gravityrun.game.Renderer
import com.lillywhite.gravityrun.game.Screen
import com.lillywhite.gravityrun.game.Settings
import com.lillywhite.gravityrun.game.TouchControls
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics2D
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import javax.swing.JFrame
import javax.swing.JOptionPane
import javax.swing.SwingUtilities

fun main(args: Array<String>) {
    System.setProperty("sun.java2d.noddraw", "true")
    // --replay <crash report> [seconds]: no window; replay the report's moment headless (Replay)
    args.indexOf("--replay").takeIf { it >= 0 }?.let { i ->
        val file = File(args.getOrNull(i + 1) ?: run { System.err.println("--replay needs a crash report file"); kotlin.system.exitProcess(2) })
        val ok = Replay.run(file.readText(), loadArenas(), args.getOrNull(i + 2)?.toDoubleOrNull() ?: 10.0, System.out)
        kotlin.system.exitProcess(if (ok) 0 else 1)
    }
    val settings = DesktopSettings.load()
    // --smoke <png>: open the real window, play a scripted few seconds through its key listener, save a
    // screenshot and exit (used to check a build launches; see desktop/README in the repo docs)
    val smoke = args.indexOf("--smoke").let { if (it >= 0) args.getOrNull(it + 1) ?: "smoke.png" else null }
    SwingUtilities.invokeLater {
        val game = DesktopGame(settings)
        game.show()
        if (smoke != null) Thread({ game.smoke(File(smoke)) }, "smoke").start()
    }
}

/** The game's arena files from the classpath (assets/arenas/index.txt lists them in name order). */
fun loadArenas(): List<Arena> {
    val names = DesktopGame::class.java.getResourceAsStream("/assets/arenas/index.txt")?.bufferedReader()?.readLines()?.filter { it.endsWith(".arena") }.orEmpty()
    val arenas = names.mapNotNull { n ->
        try { ArenaFile.parse(DesktopGame::class.java.getResourceAsStream("/assets/arenas/$n")!!.bufferedReader().readText()) } catch (e: Exception) { null }
    }
    return arenas.ifEmpty { listOf(Arena.classic()) }
}

/** dp-to-pixel factor for a window [h] px tall: the HUD keeps the proportions it has on a landscape phone. */
/** The app icon (the artist's 512 px store icon) at the sizes window managers and taskbars ask for. */
val ICON_SIZES = intArrayOf(16, 24, 32, 48, 64, 128, 256, 512)

fun appIcons(): List<java.awt.image.BufferedImage> {
    val src = DesktopGame::class.java.getResourceAsStream("/icon/icon_512.png")?.use { javax.imageio.ImageIO.read(it) } ?: return emptyList()
    return ICON_SIZES.map { n ->
        if (n == src.width) src else java.awt.image.BufferedImage(n, n, java.awt.image.BufferedImage.TYPE_INT_ARGB).also { img ->
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(src, 0, 0, n, n, null)
            g.dispose()
        }
    }
}

fun densityFor(w: Int, h: Int): Float = (minOf(w, h) / PHONE_DP_HEIGHT).coerceIn(0.75f, 8f)

/** A landscape phone is about this many dp tall (1080 px at density 2.75). */
const val PHONE_DP_HEIGHT = 393f

/**
 * The desktop window: a Java2D canvas the shared [Renderer] draws into, the same fixed-step game loop as the
 * phone, keyboard / mouse / gamepad input, F1 controls dialog, F11 or Alt+Enter full screen, resizable.
 */
class DesktopGame(private val ds: DesktopSettings) {
    private val frame = JFrame("Starship Salamis")
    private val canvas = java.awt.Canvas()
    val session = GameSession(Settings(level = ds.level, sound = ds.sound, reduceMotion = ds.reduceMotion, largeText = ds.largeText, arena = ds.arena), arenas = loadArenas())
    private val controls = TouchControls()
    private val input = DesktopInput(ds, session, controls)
    private val pads = Gamepads()
    private val padState = GamepadState()
    private val mapper = GamepadMapper(ds.deadZone)
    private val intent = PadIntent()
    private val sfx = DesktopSfx()
    private val events = ConcurrentLinkedQueue<() -> Unit>()
    @Volatile private var running = true
    @Volatile var padConnected = false
        private set
    private var renderer: Renderer? = null
    private var lastW = -1
    private var lastH = -1
    private val hud = DesktopHints()
    /** Frames drawn so far (the smoke run reports it). */
    @Volatile var frames = 0L
        private set

    init {
        session.sfx = sfx
        frame.defaultCloseOperation = JFrame.DO_NOTHING_ON_CLOSE
        // Window and taskbar icon (Windows and Linux use the window's icon list; Taskbar where the desktop has one)
        val icons = appIcons()
        if (icons.isNotEmpty()) {
            frame.iconImages = icons
            runCatching {
                if (java.awt.Taskbar.isTaskbarSupported() && java.awt.Taskbar.getTaskbar().isSupported(java.awt.Taskbar.Feature.ICON_IMAGE))
                    java.awt.Taskbar.getTaskbar().iconImage = icons.last()
            }
        }
        frame.layout = BorderLayout()
        canvas.preferredSize = Dimension(ds.windowW, ds.windowH)
        canvas.minimumSize = Dimension(640, 360)
        canvas.ignoreRepaint = true
        canvas.focusTraversalKeysEnabled = false // so Tab reaches the game
        frame.add(canvas, BorderLayout.CENTER)
        frame.minimumSize = Dimension(640, 360)
        frame.iconImage = Icons.window()
        canvas.addKeyListener(object : KeyAdapter() {
            private val router = KeyRouter()
            override fun keyPressed(e: KeyEvent) {
                val code = e.keyCode
                when (val r = router.pressed(code, e.isAltDown)) {
                    KeyRouter.Route.FULL_SCREEN -> toggleFullScreen()
                    KeyRouter.Route.CONTROLS -> openControls()
                    KeyRouter.Route.GAME, KeyRouter.Route.GAME_REPEAT -> { val rep = r == KeyRouter.Route.GAME_REPEAT; events += { input.key(code, true, rep) } }
                }
            }
            override fun keyReleased(e: KeyEvent) { val code = e.keyCode; router.released(code); events += { input.key(code, false) } }
        })
        val mouse = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) { val x = e.x.toFloat(); val y = e.y.toFloat(); events += { controls.onTouch(android.view.MotionEvent(android.view.MotionEvent.ACTION_DOWN, floatArrayOf(x), floatArrayOf(y))) } }
            override fun mouseDragged(e: MouseEvent) { val x = e.x.toFloat(); val y = e.y.toFloat(); events += { controls.onTouch(android.view.MotionEvent(android.view.MotionEvent.ACTION_MOVE, floatArrayOf(x), floatArrayOf(y))) } }
            override fun mouseReleased(e: MouseEvent) { val x = e.x.toFloat(); val y = e.y.toFloat(); events += { controls.onTouch(android.view.MotionEvent(android.view.MotionEvent.ACTION_UP, floatArrayOf(x), floatArrayOf(y))) } }
        }
        canvas.addMouseListener(mouse); canvas.addMouseMotionListener(mouse)
        canvas.addFocusListener(object : FocusAdapter() { override fun focusLost(e: FocusEvent) { events += { input.releaseAll() } } })
        frame.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent) = quit()
            override fun windowIconified(e: WindowEvent) { events += { session.requestPause() } }
        })
        frame.addComponentListener(object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent) { if (!ds.fullScreen) { ds.windowW = canvas.width; ds.windowH = canvas.height } }
        })
    }

    fun show() {
        frame.pack()
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
        if (ds.fullScreen) { ds.fullScreen = false; toggleFullScreen() }
        canvas.createBufferStrategy(2)
        canvas.requestFocus()
        Thread({ runLoop() }, "starship-salamis-loop").start()
    }

    private fun runLoop() {
        try { loop() } catch (e: Throwable) {
            running = false
            val f = CrashLog.write(e, { session.crashState() })
            SwingUtilities.invokeLater {
                JOptionPane.showMessageDialog(frame, CrashLog.message(f), "Starship Salamis", JOptionPane.ERROR_MESSAGE)
                quit()
            }
        }
    }

    private fun loop() {
        val dt = session.match.cfg.dt
        var last = System.nanoTime()
        var acc = 0.0
        while (running) {
            val now = System.nanoTime()
            acc += ((now - last) / 1e9).coerceAtMost(0.1)
            last = now
            while (true) { val ev = events.poll() ?: break; ev() }
            if (ds.gamepad) {
                mapper.deadZone = ds.deadZone
                padConnected = pads.poll(padState)
                mapper.map(padState, intent)
                input.pad(intent)
            } else padConnected = false
            while (acc >= dt) { session.tick(controls); acc -= dt }
            draw()
            val spent = (System.nanoTime() - now) / 1e6
            val sleep = (FRAME_MS - spent).toLong()
            if (sleep > 0) Thread.sleep(sleep)
        }
    }

    private fun draw() {
        val bs = canvas.bufferStrategy ?: return
        val w = canvas.width; val h = canvas.height
        if (w <= 0 || h <= 0) return
        if (w != lastW || h != lastH || renderer == null) {
            lastW = w; lastH = h
            val d = densityFor(w, h)
            controls.layout(w, h, d)
            session.layout = MenuLayout(w, h, d)
            renderer = Renderer(Context(d))
        }
        val g = bs.drawGraphics as Graphics2D
        try {
            renderer!!.render(android.graphics.Canvas(g, w, h), session, w, h, if (ds.touchButtons) controls else null)
            hud.draw(g, w, h, session, ds, padConnected)
        } finally { g.dispose() }
        bs.show()
        Toolkit.getDefaultToolkit().sync()
        frames++
    }

    /** Scripted run for --smoke: title -> pick -> launch, thrust and a fuse shell, then a screenshot. */
    fun smoke(out: File) {
        fun key(code: Int, ms: Long) {
            SwingUtilities.invokeAndWait { canvas.dispatchEvent(KeyEvent(canvas, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED)) }
            Thread.sleep(ms)
            SwingUtilities.invokeAndWait { canvas.dispatchEvent(KeyEvent(canvas, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED)) }
            Thread.sleep(150)
        }
        try {
            Thread.sleep(2500)
            key(KeyEvent.VK_ENTER, 50); Thread.sleep(800)
            val pick = session.screen
            key(KeyEvent.VK_ENTER, 50); Thread.sleep(800)
            key(KeyEvent.VK_W, 1200)
            key(KeyEvent.VK_SPACE, 700)
            Thread.sleep(300)
            val shot = java.awt.Robot().createScreenCapture(java.awt.Rectangle(canvas.locationOnScreen, canvas.size))
            javax.imageio.ImageIO.write(shot, "png", out)
            println("smoke: pick screen = $pick, now = ${session.screen}, frames drawn = $frames, window ${canvas.width}x${canvas.height}, saved ${out.path}")
        } catch (e: Throwable) {
            println("smoke failed: $e")
        }
        SwingUtilities.invokeLater { quit() }
    }

    private fun toggleFullScreen() {
        SwingUtilities.invokeLater {
            val dev = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
            ds.fullScreen = !ds.fullScreen
            frame.dispose()
            frame.isUndecorated = ds.fullScreen
            if (ds.fullScreen && dev.isFullScreenSupported) dev.fullScreenWindow = frame
            else {
                if (dev.fullScreenWindow === frame) dev.fullScreenWindow = null
                if (ds.fullScreen) frame.extendedState = JFrame.MAXIMIZED_BOTH
                else { canvas.preferredSize = Dimension(ds.windowW, ds.windowH); frame.pack(); frame.setLocationRelativeTo(null) }
            }
            frame.isVisible = true
            canvas.createBufferStrategy(2)
            canvas.requestFocus()
        }
    }

    private fun openControls() {
        events += { session.requestPause(); input.releaseAll() }
        ControlsDialog(frame, ds, { padConnected }) { toggleFullScreen() }.isVisible = true
        mapper.deadZone = ds.deadZone
        session.settings.reduceMotion = ds.reduceMotion
        if (session.settings.largeText != ds.largeText) events += { session.settings.largeText = ds.largeText; session.layout = session.layout }
        ds.save()
        canvas.requestFocus()
    }

    private fun quit() {
        running = false
        ds.level = session.settings.level; ds.sound = session.settings.sound; ds.arena = session.settings.arena; ds.largeText = session.settings.largeText
        try { ds.save() } catch (e: Exception) { /* read-only home: play on without saving */ }
        sfx.close()
        frame.dispose()
        System.exit(0)
    }

    companion object { const val FRAME_MS = 1000.0 / 60.0 }
}

/** Desktop key/pad hints drawn over the game in the art bible's plate style (tagline text on an ink plate). */
class DesktopHints {
    private val ink = java.awt.Color(Context().getColor(R.color.ink))
    private val textCol = java.awt.Color(Context().getColor(R.color.tagline_text))
    private var font: Font? = null
    private var fontH = 0

    fun lines(session: GameSession, ds: DesktopSettings, pad: Boolean): List<String> {
        fun k(a: Action) = ds.keys[a]?.firstOrNull { it != 0 }?.let { KeyEvent.getKeyText(it).uppercase() } ?: "-"
        return when (session.screen) {
            Screen.TITLE -> if (pad) listOf("A: FLY!   D-PAD \u2190/\u2192: CPU SKILL   \u2191/\u2193: ARENA", "F1: CONTROLS   F11: FULL SCREEN")
                else listOf("${k(Action.CONFIRM)}: FLY!   ${k(Action.LEFT)}/${k(Action.RIGHT)}: CPU SKILL   R: ARENA   M: SOUND", "F1: CONTROLS   F11: FULL SCREEN")
            Screen.PICK -> if (pad) listOf("D-PAD \u2190/\u2192: CHOOSE A SHIP   A: LAUNCH   B: BACK")
                else listOf("${k(Action.LEFT)}/${k(Action.RIGHT)} OR 1-4: CHOOSE A SHIP   ${k(Action.CONFIRM)}: LAUNCH   ${k(Action.PAUSE)}: BACK")
            Screen.PLAYING -> when {
                session.resultShowing() -> listOf(if (pad) "A: CONTINUE" else "${k(Action.CONFIRM)}: CONTINUE")
                // (each ship type's own FIRE: only the gunships' fuse shell is let go to blow, CEO f3fff019)
                session.match.time < HINT_TIME -> {
                    val fuse = session.match.human.ammo.kind == com.lillywhite.gravityrun.core.WeaponKind.FUSE
                    val padFire = if (fuse) "HOLD X / RB: FUSE SHELL, LET GO: BOOM" else "HOLD X / RB: FIRE"
                    val keyFire = if (fuse) "HOLD ${k(Action.FIRE)}: FUSE SHELL, LET GO: BOOM" else "HOLD ${k(Action.FIRE)}: FIRE"
                    if (pad) listOf("STICK: TURN   A / RT: THRUST   $padFire   B / LB: SPECIAL   START: PAUSE")
                    else listOf("${k(Action.LEFT)}/${k(Action.RIGHT)}: TURN   ${k(Action.THRUST)}: THRUST   $keyFire   ${k(Action.SPECIAL)}: SPECIAL   ${k(Action.PAUSE)}: PAUSE")
                }
                else -> emptyList()
            }
            Screen.PAUSED -> listOf(if (pad) "START: RESUME   F1: CONTROLS" else "${k(Action.PAUSE)}: RESUME   Q: QUIT TO TITLE   M: SOUND   F1: CONTROLS")
        }
    }

    fun draw(g: Graphics2D, w: Int, h: Int, session: GameSession, ds: DesktopSettings, pad: Boolean) {
        // With the touch buttons showing in flight, the buttons explain themselves: no key bar (artist, bible 1.10)
        if (ds.touchButtons && session.screen == Screen.PLAYING) return
        val raw = lines(session, ds, pad)
        if (raw.isEmpty()) return
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val ls = fitted(raw, w, h, session.layout?.textScale ?: 1f) { size -> g.getFontMetrics(fontOf(size)) }
        g.font = fontOf(fontH)
        val fm = g.fontMetrics
        val size = fontH
        // Bottom centre, below the edge-marker band
        val lineH = (fm.height * 1.25f).toInt()
        var y = h - lineH * ls.size - (h * 0.02f).toInt() + fm.ascent
        for (s in ls) {
            val tw = fm.stringWidth(s)
            val x = (w - tw) / 2
            g.color = java.awt.Color(ink.red, ink.green, ink.blue, 200)
            g.fillRoundRect(x - size / 2, y - fm.ascent - size / 4, tw + size, fm.height + size / 2, size, size)
            g.color = textCol
            g.drawString(s, x, y)
            y += lineH
        }
    }

    private fun fontOf(size: Int): Font {
        if (font == null || fontH != size) { font = Font(Font.SANS_SERIF, Font.BOLD, size); fontH = size }
        return font!!
    }

    /**
     * The hint lines at the largest size (11-30 px) whose plates fit the window less 0.03 of its short side each
     * side; lines still too wide at 11 px split in two at a gap between hints. Sets [fontH]. Large text
     * ([scale] 1.25, bible 1.15) starts 1.25 bigger and splits before it shrinks below the scaled floor.
     */
    fun fitted(raw: List<String>, w: Int, h: Int, scale: Float = 1f, metrics: (Int) -> java.awt.FontMetrics): List<String> {
        val avail = w - 2 * (minOf(w, h) * 0.03f)
        val floor = (MIN_SIZE * scale).toInt()
        var size = (h * 0.028f * scale).coerceIn(floor.toFloat(), 30f * scale).toInt()
        fun widest(ls: List<String>, sz: Int): Float { val fm = metrics(sz); return ls.maxOf { fm.stringWidth(it) + sz.toFloat() } }
        while (size > floor && widest(raw, size) > avail) size--
        var ls = raw
        if (widest(ls, size) > avail) ls = raw.flatMap { split(it) }
        fontOf(size)
        return ls
    }

    private fun split(s: String): List<String> {
        val parts = s.split("   ")
        if (parts.size < 2) return listOf(s)
        val half = (parts.size + 1) / 2
        return listOf(parts.take(half).joinToString("   "), parts.drop(half).joinToString("   "))
    }

    companion object { const val HINT_TIME = 4.0; const val MIN_SIZE = 11 }
}

/**
 * Where a key press goes (kept apart from Swing so it tests headless): F11 or Alt+Enter toggle full screen,
 * F1 opens the controls dialog, anything else goes to the game, marked as a repeat while the key stays held
 * (the OS auto-repeats held keys; the game must not read each repeat as a new press).
 */
class KeyRouter {
    enum class Route { FULL_SCREEN, CONTROLS, GAME, GAME_REPEAT }
    private val down = HashSet<Int>()

    fun pressed(code: Int, altDown: Boolean): Route = when {
        code == KeyEvent.VK_F11 || (code == KeyEvent.VK_ENTER && altDown) -> Route.FULL_SCREEN
        code == KeyEvent.VK_F1 -> Route.CONTROLS
        down.add(code) -> Route.GAME
        else -> Route.GAME_REPEAT
    }

    fun released(code: Int) { down.remove(code) }
}

/** Crash reports for the desktop (the phone's CrashReports needs Android): a text file in the settings folder. */
object CrashLog {
    /** What the player is told after a crash: where the file is and everything it holds. */
    fun message(f: File) = "Something went wrong. A crash report was saved to:\n${f.path}\nPlease send it to us. " +
        "It holds only the error, the game, system and Java versions and the game's own numbers at that moment " +
        "(arena, ships, shots)."

    /** Writes the report for [e] with the game snapshot from [state] (a failing snapshot never hides the crash). */
    fun write(e: Throwable, state: (() -> String)? = null, dir: File = DesktopSettings.defaultFile().parentFile): File {
        dir.mkdirs()
        val f = File(dir, "crash-${System.currentTimeMillis()}.txt")
        val sw = java.io.StringWriter()
        e.printStackTrace(java.io.PrintWriter(sw))
        val game = try { state?.invoke() ?: "(none)\n" } catch (t: Throwable) { "(snapshot failed: ${t.javaClass.simpleName})\n" }
        f.writeText("Starship Salamis ${DesktopGame::class.java.`package`?.implementationVersion ?: "dev"} on ${System.getProperty("os.name")} ${System.getProperty("os.version")}, Java ${System.getProperty("java.version")}\n\n$sw\ngame:\n$game")
        return f
    }
}

/** The window icon: the human rocket drawn by the game's own art. */
object Icons {
    fun window(): java.awt.Image {
        val img = java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            val d = Context().getDrawable(R.drawable.ship_human)!!
            d.setBounds(0, 0, 64, 64)
            val c = android.graphics.Canvas(g, 64, 64)
            c.rotate(-90f, 32f, 32f)
            d.draw(c)
        } finally { g.dispose() }
        return img
    }
}
