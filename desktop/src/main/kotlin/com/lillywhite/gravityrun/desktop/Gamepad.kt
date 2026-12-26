package com.lillywhite.gravityrun.desktop

import java.io.File
import java.io.InputStream
import kotlin.math.abs

/** One gamepad's state in a layout-neutral form (Xbox names; axes -1..1, triggers 0..1). */
class GamepadState {
    var buttons = 0
    var lx = 0f; var ly = 0f
    var lt = 0f; var rt = 0f
    fun has(b: Int) = buttons and b != 0
    fun copyFrom(o: GamepadState) { buttons = o.buttons; lx = o.lx; ly = o.ly; lt = o.lt; rt = o.rt }

    companion object {
        const val A = 1; const val B = 2; const val X = 4; const val Y = 8
        const val LB = 16; const val RB = 32; const val BACK = 64; const val START = 128
        const val UP = 256; const val DOWN = 512; const val LEFT = 1024; const val RIGHT = 2048
    }
}

/** What the pad asks for this frame: held flight actions plus one-shot menu presses. */
class PadIntent {
    val held = HashSet<Action>()
    /** Menu edges this frame. */
    var confirm = false; var back = false
    var menuLeft = false; var menuRight = false; var menuUp = false; var menuDown = false
}

/**
 * Pad -> game controls (Xbox layout; the same on Windows XInput and the Linux xpad driver):
 * left stick or D-pad = rotate; A or right trigger = thrust; X or right bumper = FIRE (hold to fly the fuse
 * shell, let go to detonate); B or left bumper = SPECIAL; Start = pause / back. On menus A confirms,
 * the D-pad or stick moves the choice, B or Back goes back. Pure, unit-tested.
 */
class GamepadMapper(var deadZone: Float = 0.35f) {
    private val last = GamepadState()
    private var lastStickX = 0
    private var lastStickY = 0

    fun map(s: GamepadState, out: PadIntent) {
        out.held.clear()
        val left = s.has(GamepadState.LEFT) || s.lx < -deadZone
        val right = s.has(GamepadState.RIGHT) || s.lx > deadZone
        if (left && !right) out.held += Action.LEFT
        if (right && !left) out.held += Action.RIGHT
        if (s.has(GamepadState.A) || s.rt > TRIGGER) out.held += Action.THRUST
        if (s.has(GamepadState.X) || s.has(GamepadState.RB)) out.held += Action.FIRE
        if (s.has(GamepadState.B) || s.has(GamepadState.LB) || s.lt > TRIGGER) out.held += Action.SPECIAL
        fun edge(b: Int) = s.has(b) && !last.has(b)
        // The stick counts as a D-pad press once it crosses the dead zone (not every frame it stays there)
        val sx = if (s.lx < -MENU_STICK) -1 else if (s.lx > MENU_STICK) 1 else 0
        val sy = if (s.ly < -MENU_STICK) -1 else if (s.ly > MENU_STICK) 1 else 0
        out.confirm = edge(GamepadState.A)
        out.back = edge(GamepadState.START) || edge(GamepadState.BACK) || edge(GamepadState.B)
        out.menuLeft = edge(GamepadState.LEFT) || (sx == -1 && lastStickX != -1)
        out.menuRight = edge(GamepadState.RIGHT) || (sx == 1 && lastStickX != 1)
        out.menuUp = edge(GamepadState.UP) || (sy == -1 && lastStickY != -1)
        out.menuDown = edge(GamepadState.DOWN) || (sy == 1 && lastStickY != 1)
        lastStickX = sx; lastStickY = sy
        last.copyFrom(s)
    }

    companion object {
        /** A trigger counts as pressed past this travel. */
        const val TRIGGER = 0.4f
        /** The stick moves a menu choice past this travel. */
        const val MENU_STICK = 0.6f

        /**
         * XINPUT_STATE (16 bytes, little-endian: packet DWORD, wButtons WORD, two trigger BYTEs, four thumb
         * SHORTs) to a [GamepadState].
         */
        fun fromXInput(raw: ByteArray, out: GamepadState) {
            val bb = java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val w = bb.getShort(4).toInt() and 0xFFFF
            var b = 0
            if (w and 0x1000 != 0) b = b or GamepadState.A
            if (w and 0x2000 != 0) b = b or GamepadState.B
            if (w and 0x4000 != 0) b = b or GamepadState.X
            if (w and 0x8000 != 0) b = b or GamepadState.Y
            if (w and 0x0100 != 0) b = b or GamepadState.LB
            if (w and 0x0200 != 0) b = b or GamepadState.RB
            if (w and 0x0020 != 0) b = b or GamepadState.BACK
            if (w and 0x0010 != 0) b = b or GamepadState.START
            if (w and 0x0001 != 0) b = b or GamepadState.UP
            if (w and 0x0002 != 0) b = b or GamepadState.DOWN
            if (w and 0x0004 != 0) b = b or GamepadState.LEFT
            if (w and 0x0008 != 0) b = b or GamepadState.RIGHT
            out.buttons = b
            out.lt = (raw[6].toInt() and 0xFF) / 255f
            out.rt = (raw[7].toInt() and 0xFF) / 255f
            out.lx = (bb.getShort(8) / 32767f).coerceIn(-1f, 1f)
            // XInput's Y is up-positive; ours is down-positive like the screen
            out.ly = (-bb.getShort(10) / 32767f).coerceIn(-1f, 1f)
        }
    }
}

/** One pad source (the Linux joystick device, Windows XInput, or a fake in tests). */
interface PadSource : AutoCloseable {
    /** Copies the pad's latest state into [out]; false when no pad is connected right now. */
    fun poll(out: GamepadState): Boolean
    /** After a false poll: true if this source is gone for good (re-probe for another), false if it stays (XInput). */
    val dropWhenDisconnected: Boolean get() = true
    override fun close() {}
}

/**
 * Linux joystick API (/dev/input/jsN): 8-byte events (time u32, value s16, type u8, number u8; type 1 =
 * button, 2 = axis, 0x80 = initial state), applied to a [GamepadState] with the xpad layout. Pure parser
 * plus a reader thread, so no native library is needed on Linux.
 */
class LinuxJoystick internal constructor(private val input: InputStream) : PadSource {
    private val state = GamepadState()
    @Volatile private var open = true
    private val thread = Thread({ readLoop() }, "gamepad-js").apply { isDaemon = true; start() }

    /** Copies the latest state into [out]; false once the pad is gone. */
    override fun poll(out: GamepadState): Boolean { synchronized(state) { out.copyFrom(state) }; return open }

    private fun readLoop() {
        val ev = ByteArray(8)
        try {
            while (open) {
                var n = 0
                while (n < 8) { val r = input.read(ev, n, 8 - n); if (r < 0) { open = false; return }; n += r }
                synchronized(state) { apply(ev, state) }
            }
        } catch (e: java.io.IOException) { open = false }
    }

    override fun close() { open = false; try { input.close() } catch (_: java.io.IOException) {} }

    companion object {
        /** The first readable /dev/input/js*, or null. */
        fun open(): LinuxJoystick? {
            val dir = File("/dev/input")
            val js = dir.listFiles { f -> f.name.startsWith("js") }?.sortedBy { it.name } ?: return null
            for (f in js) try { return LinuxJoystick(f.inputStream()) } catch (e: Exception) { /* no permission: next */ }
            return null
        }

        /** Applies one js_event to [s] (xpad numbering). */
        fun apply(ev: ByteArray, s: GamepadState) {
            val value = ((ev[4].toInt() and 0xFF) or (ev[5].toInt() shl 8)).toShort().toInt()
            val type = ev[6].toInt() and 0x7F
            val number = ev[7].toInt() and 0xFF
            if (type == 1) {
                val bit = when (number) {
                    0 -> GamepadState.A; 1 -> GamepadState.B; 2 -> GamepadState.X; 3 -> GamepadState.Y
                    4 -> GamepadState.LB; 5 -> GamepadState.RB; 6 -> GamepadState.BACK; 7 -> GamepadState.START
                    else -> 0
                }
                s.buttons = if (value != 0) s.buttons or bit else s.buttons and bit.inv()
            } else if (type == 2) {
                val v = (value / 32767f).coerceIn(-1f, 1f)
                when (number) {
                    0 -> s.lx = v
                    1 -> s.ly = v
                    2 -> s.lt = (v + 1f) / 2f
                    5 -> s.rt = (v + 1f) / 2f
                    6 -> { s.buttons = s.buttons and (GamepadState.LEFT or GamepadState.RIGHT).inv(); if (v < -0.5f) s.buttons = s.buttons or GamepadState.LEFT; if (v > 0.5f) s.buttons = s.buttons or GamepadState.RIGHT }
                    7 -> { s.buttons = s.buttons and (GamepadState.UP or GamepadState.DOWN).inv(); if (v < -0.5f) s.buttons = s.buttons or GamepadState.UP; if (v > 0.5f) s.buttons = s.buttons or GamepadState.DOWN }
                }
            }
        }
    }
}

/** XInputGetState(user, state): fills the 16-byte XINPUT_STATE in [raw]; 0 = connected (else 1167 = not connected). */
fun interface XInputApi {
    fun getState(user: Int, raw: ByteArray): Int
}

/**
 * Windows XInput, player 1. The real [XInputApi] calls xinput1_4.dll through JNA (falling back to xinput9_1_0 and
 * xinput1_3); tests pass a fake. XInput itself stays loaded when the pad is unplugged, so a re-plugged pad comes
 * straight back without a re-probe.
 */
class XInputPad(private val api: XInputApi) : PadSource {
    private val raw = ByteArray(16)

    override fun poll(out: GamepadState): Boolean {
        java.util.Arrays.fill(raw, 0)
        if (api.getState(0, raw) != 0) return false
        GamepadMapper.fromXInput(raw, out)
        return true
    }

    override val dropWhenDisconnected get() = false

    companion object {
        fun open(): XInputPad? {
            if (!System.getProperty("os.name").startsWith("Windows")) return null
            for (lib in listOf("xinput1_4", "xinput9_1_0", "xinput1_3")) {
                try {
                    val fn = com.sun.jna.Function.getFunction(lib, "XInputGetState")
                    val mem = com.sun.jna.Memory(16)
                    return XInputPad { user, raw ->
                        val r = fn.invokeInt(arrayOf<Any>(user, mem))
                        if (r == 0) mem.read(0, raw, 0, 16)
                        r
                    }
                } catch (e: Throwable) { /* next */ }
            }
            return null
        }
    }
}

/**
 * Whichever pad this OS offers ([probe]: the Linux joystick device, else XInput), re-probed every [PROBE_FRAMES]
 * polls while there is none, so a pad plugged in later is picked up; a lost Linux device is closed and re-probed.
 */
class Gamepads(private val probe: () -> PadSource? = { LinuxJoystick.open() ?: XInputPad.open() }) {
    private var src: PadSource? = null
    private var probeIn = 0
    var connected = false
        private set

    fun poll(out: GamepadState): Boolean {
        if (src == null) {
            if (probeIn > 0) { probeIn--; return none(out) }
            probeIn = PROBE_FRAMES
            src = probe() ?: return none(out)
        }
        val s = src!!
        connected = s.poll(out)
        if (!connected) {
            if (s.dropWhenDisconnected) { s.close(); src = null; probeIn = 0 }
            return none(out)
        }
        return true
    }

    /** No pad: nothing held, so a pad pulled mid-thrust doesn't leave the ship thrusting. */
    private fun none(out: GamepadState): Boolean {
        connected = false
        out.buttons = 0; out.lx = 0f; out.ly = 0f; out.lt = 0f; out.rt = 0f
        return false
    }

    /** True if [v] is outside the dead zone (helper for the settings dialog's test readout). */
    fun moved(v: Float, dz: Float) = abs(v) > dz

    companion object {
        /** Polls between probes while no pad is found (about 2 s at 60 fps). */
        const val PROBE_FRAMES = 120
    }
}
