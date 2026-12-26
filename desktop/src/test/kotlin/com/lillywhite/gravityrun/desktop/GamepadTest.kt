package com.lillywhite.gravityrun.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GamepadTest {
    private val m = GamepadMapper(0.35f)
    private val s = GamepadState()
    private val out = PadIntent()

    @Test
    fun stickAndDpadTurnTriggersAndButtonsFly() {
        s.lx = -0.2f; m.map(s, out)
        assertTrue("inside the dead zone: nothing", out.held.isEmpty())
        s.lx = -0.6f; m.map(s, out)
        assertEquals(setOf(Action.LEFT), out.held)
        s.lx = 0f; s.buttons = GamepadState.RIGHT; m.map(s, out)
        assertEquals(setOf(Action.RIGHT), out.held)
        s.buttons = GamepadState.LEFT or GamepadState.RIGHT; m.map(s, out)
        assertTrue("both ways at once cancel", Action.LEFT !in out.held && Action.RIGHT !in out.held)
        s.buttons = 0; s.rt = 0.3f; m.map(s, out)
        assertFalse(Action.THRUST in out.held)
        s.rt = 0.9f; m.map(s, out)
        assertTrue("right trigger thrusts", Action.THRUST in out.held)
        s.rt = 0f; s.buttons = GamepadState.A or GamepadState.X or GamepadState.B; m.map(s, out)
        assertEquals(setOf(Action.THRUST, Action.FIRE, Action.SPECIAL), out.held)
        s.buttons = GamepadState.RB or GamepadState.LB; m.map(s, out)
        assertEquals(setOf(Action.FIRE, Action.SPECIAL), out.held)
    }

    @Test
    fun menuPressesFireOncePerPress() {
        s.buttons = GamepadState.A; m.map(s, out)
        assertTrue(out.confirm)
        m.map(s, out)
        assertFalse("holding A doesn't repeat", out.confirm)
        s.buttons = 0; m.map(s, out); s.buttons = GamepadState.START; m.map(s, out)
        assertTrue(out.back)
        s.buttons = 0; s.lx = 0.9f; m.map(s, out)
        assertTrue("the stick steps a menu once", out.menuRight)
        m.map(s, out)
        assertFalse(out.menuRight)
        s.lx = 0f; m.map(s, out); s.lx = 0.9f; m.map(s, out)
        assertTrue("and again after it comes back", out.menuRight)
        s.lx = 0f; s.ly = -0.9f; m.map(s, out)
        assertTrue(out.menuUp)
    }

    @Test
    fun xinputStatesDecode() {
        val b = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0, 7)
        b.putShort(4, (0x1000 or 0x0200 or 0x0004 or 0x0010).toShort()) // A, RB, D-pad left, Start
        b.put(6, 0); b.put(7, 255.toByte())
        b.putShort(8, (-32768).toShort()); b.putShort(10, 32767.toShort())
        GamepadMapper.fromXInput(b.array(), s)
        assertTrue(s.has(GamepadState.A) && s.has(GamepadState.RB) && s.has(GamepadState.LEFT) && s.has(GamepadState.START))
        assertFalse(s.has(GamepadState.B))
        assertEquals(1f, s.rt, 1e-6f); assertEquals(0f, s.lt, 1e-6f)
        assertEquals(-1f, s.lx, 1e-6f)
        assertEquals("XInput up is our up (negative y)", -1f, s.ly, 1e-4f)
    }

    @Test
    fun linuxJoystickEventsDecode() {
        fun ev(type: Int, number: Int, value: Int): ByteArray {
            val b = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            b.putInt(0, 1234); b.putShort(4, value.toShort()); b.put(6, type.toByte()); b.put(7, number.toByte())
            return b.array()
        }
        LinuxJoystick.apply(ev(1, 0, 1), s)
        assertTrue(s.has(GamepadState.A))
        LinuxJoystick.apply(ev(0x81, 2, 1), s) // initial-state flag
        assertTrue(s.has(GamepadState.X))
        LinuxJoystick.apply(ev(1, 0, 0), s)
        assertFalse(s.has(GamepadState.A))
        LinuxJoystick.apply(ev(2, 0, -32767), s)
        assertEquals(-1f, s.lx, 1e-4f)
        LinuxJoystick.apply(ev(2, 5, -32767), s)
        assertEquals("trigger at rest", 0f, s.rt, 1e-4f)
        LinuxJoystick.apply(ev(2, 5, 32767), s)
        assertEquals(1f, s.rt, 1e-4f)
        LinuxJoystick.apply(ev(2, 6, 32767), s)
        assertTrue(s.has(GamepadState.RIGHT) && !s.has(GamepadState.LEFT))
        LinuxJoystick.apply(ev(2, 6, 0), s)
        assertFalse(s.has(GamepadState.RIGHT))
        LinuxJoystick.apply(ev(2, 7, -32767), s)
        assertTrue(s.has(GamepadState.UP))
    }

    @Test
    fun theLinuxReaderFollowsThePadAndNoticesWhenItIsUnplugged() {
        // A recorded /dev/input/js stream: A down, stick hard left, then the device goes away (end of stream)
        fun ev(type: Int, number: Int, value: Int) = byteArrayOf(0, 0, 0, 0, (value and 0xFF).toByte(), (value shr 8 and 0xFF).toByte(), type.toByte(), number.toByte())
        val bytes = ev(1, 0, 1) + ev(2, 0, -32767) + ev(1, 2, 1) + ev(1, 2, 0)
        val js = LinuxJoystick(java.io.ByteArrayInputStream(bytes))
        val out = GamepadState()
        var alive = true
        val until = System.currentTimeMillis() + 5000
        while (alive && System.currentTimeMillis() < until) { alive = js.poll(out); Thread.sleep(5) }
        assertFalse("end of stream = pad unplugged", alive)
        assertTrue("A held", out.has(GamepadState.A))
        assertFalse("X pressed and let go", out.has(GamepadState.X))
        assertEquals(-1f, out.lx, 1e-3f)
        js.close()
        // a half-sent event at the end is not applied
        val half = LinuxJoystick(java.io.ByteArrayInputStream(ev(1, 1, 1).copyOf(5)))
        val o2 = GamepadState()
        val end = System.currentTimeMillis() + 5000
        while (half.poll(o2) && System.currentTimeMillis() < end) Thread.sleep(5)
        assertFalse(o2.has(GamepadState.B))
    }

    /** A fake XInput: the pad is plugged in while [state] is non-null; each call returns its bytes. */
    private class FakeXInput : XInputApi {
        var state: ByteArray? = null
        var calls = 0
        var lastUser = -1
        override fun getState(user: Int, raw: ByteArray): Int {
            calls++; lastUser = user
            val st = state ?: return 1167 // ERROR_DEVICE_NOT_CONNECTED
            st.copyInto(raw); return 0
        }
    }

    private fun xinput(buttons: Int, lt: Int = 0, rt: Int = 0, lx: Int = 0, ly: Int = 0): ByteArray {
        val b = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.putInt(0, 7); b.putShort(4, buttons.toShort()); b.put(6, lt.toByte()); b.put(7, rt.toByte())
        b.putShort(8, lx.toShort()); b.putShort(10, ly.toShort())
        return b.array()
    }

    @Test
    fun theWindowsXInputPathFliesTheShipAndSurvivesUnplugging() {
        // Next 6: the XInput path end to end with a fake pad (no Windows needed): player 1, decode, mapping,
        // pull the pad mid-thrust (nothing stays held), plug it back in (picked up at once, no re-probe)
        val api = FakeXInput()
        var probes = 0
        val pads = Gamepads { probes++; XInputPad(api) }
        val st = GamepadState()
        val mapper = GamepadMapper()
        val intent = PadIntent()
        assertFalse("no pad yet", pads.poll(st))
        api.state = xinput(0x1000 or 0x4000, lx = -30000) // A + X, stick left
        assertTrue(pads.poll(st)); assertTrue(pads.connected)
        assertEquals("player 1", 0, api.lastUser)
        mapper.map(st, intent)
        assertEquals(setOf(Action.THRUST, Action.FIRE, Action.LEFT), intent.held)
        api.state = xinput(0, rt = 255, lt = 255) // triggers: thrust + special
        pads.poll(st); mapper.map(st, intent)
        assertEquals(setOf(Action.THRUST, Action.SPECIAL), intent.held)
        api.state = null // unplugged mid-thrust
        assertFalse(pads.poll(st)); assertFalse(pads.connected)
        mapper.map(st, intent)
        assertTrue("nothing stays held", intent.held.isEmpty())
        api.state = xinput(0x4000)
        assertTrue("back at once", pads.poll(st))
        mapper.map(st, intent)
        assertEquals(setOf(Action.FIRE), intent.held)
        assertEquals("XInput stays loaded: probed once", 1, probes)
    }

    @Test
    fun withNoPadTheReaderReprobesEveryTwoSecondsAndALostDeviceIsReplaced() {
        var probes = 0
        var next: PadSource? = null
        val pads = Gamepads { probes++; next }
        val st = GamepadState()
        repeat(Gamepads.PROBE_FRAMES * 2 + 3) { pads.poll(st) }
        assertEquals("one probe per ${Gamepads.PROBE_FRAMES} polls, not every frame", 3, probes)
        // a Linux-style device that later goes away for good
        var alive = true
        var closed = false
        next = object : PadSource {
            override fun poll(out: GamepadState): Boolean { out.buttons = GamepadState.A; return alive }
            override fun close() { closed = true }
        }
        repeat(Gamepads.PROBE_FRAMES + 1) { pads.poll(st) }
        assertTrue(pads.connected); assertEquals(GamepadState.A, st.buttons)
        alive = false
        next = null
        assertFalse(pads.poll(st))
        assertTrue("the lost device is closed", closed)
        assertEquals("and its buttons let go", 0, st.buttons)
        val before = probes
        pads.poll(st)
        assertEquals("re-probed straight away", before + 1, probes)
    }
}
