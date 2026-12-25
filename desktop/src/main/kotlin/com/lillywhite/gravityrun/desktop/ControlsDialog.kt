package com.lillywhite.gravityrun.desktop

import java.awt.BorderLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JDialog
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JSlider
import javax.swing.Timer

/**
 * F1 settings for controls: rebind each action's two keys (click a key, then press the new one; Backspace
 * clears it), gamepad on/off and stick dead zone, on-screen touch buttons, full screen, and a reset. The game
 * pauses while it is open; changes are saved when it closes.
 */
class ControlsDialog(owner: JFrame, private val ds: DesktopSettings, private val padConnected: () -> Boolean, private val toggleFullScreen: () -> Unit) :
    JDialog(owner, "Starship Salamis - Controls", true) {

    private val keyButtons = HashMap<Pair<Action, Int>, JButton>()
    private val capture = KeyCapture(ds)

    init {
        val grid = JPanel(GridBagLayout())
        grid.border = BorderFactory.createEmptyBorder(12, 12, 12, 12)
        val c = GridBagConstraints().apply { insets = Insets(3, 6, 3, 6); anchor = GridBagConstraints.WEST }
        c.gridy = 0
        c.gridx = 0; grid.add(JLabel("<html><b>Action</b></html>"), c)
        c.gridx = 1; grid.add(JLabel("<html><b>Key</b></html>"), c)
        c.gridx = 2; grid.add(JLabel("<html><b>Second key</b></html>"), c)
        c.gridx = 3; grid.add(JLabel("<html><b>Gamepad</b></html>"), c)
        for (a in Action.values()) {
            c.gridy++
            c.gridx = 0; grid.add(JLabel(a.label), c)
            for (slot in 0..1) {
                val b = JButton(name(ds.keys[a]?.get(slot) ?: 0))
                b.addActionListener { capture.start(a, slot); b.text = "press a key..."; b.requestFocusInWindow() }
                b.addKeyListener(object : KeyAdapter() {
                    override fun keyPressed(e: KeyEvent) {
                        if (capture.press(e.keyCode)) { refresh(); e.consume() }
                    }
                })
                keyButtons[a to slot] = b
                c.gridx = 1 + slot; grid.add(b, c)
            }
            c.gridx = 3; grid.add(JLabel(PAD[a] ?: ""), c)
        }
        val options = JPanel(GridBagLayout())
        val o = GridBagConstraints().apply { insets = Insets(3, 6, 3, 6); anchor = GridBagConstraints.WEST; gridx = 0; gridy = 0 }
        val pad = JCheckBox("Use a gamepad (Xbox layout: XInput on Windows, /dev/input/js* on Linux)", ds.gamepad)
        pad.addActionListener { ds.gamepad = pad.isSelected }
        options.add(pad, o)
        o.gridy++
        val padStatus = JLabel()
        options.add(padStatus, o)
        o.gridy++
        val dz = JSlider(10, 80, (ds.deadZone * 100).toInt())
        dz.addChangeListener { ds.deadZone = dz.value / 100f }
        options.add(JPanel(BorderLayout()).apply { add(JLabel("Stick dead zone  "), BorderLayout.WEST); add(dz, BorderLayout.CENTER) }, o)
        o.gridy++
        val touch = JCheckBox("Show the on-screen touch buttons (touch screens, mouse)", ds.touchButtons)
        touch.addActionListener { ds.touchButtons = touch.isSelected }
        options.add(touch, o)
        o.gridy++
        val calm = JCheckBox("Reduce motion (no screen shake)", ds.reduceMotion)
        calm.addActionListener { ds.reduceMotion = calm.isSelected }
        options.add(calm, o)
        o.gridy++
        val large = JCheckBox("Large text (bigger HUD, card and menu labels)", ds.largeText)
        large.addActionListener { ds.largeText = large.isSelected }
        options.add(large, o)
        o.gridy++
        val fs = JCheckBox("Full screen (F11 or Alt+Enter)", ds.fullScreen)
        fs.addActionListener { toggleFullScreen() }
        options.add(fs, o)
        o.gridy++
        val reset = JButton("Reset keys to defaults")
        reset.addActionListener { ds.resetKeys(); refresh() }
        val close = JButton("Close")
        close.addActionListener { dispose() }
        options.add(JPanel().apply { add(reset); add(close) }, o)
        layout = BorderLayout()
        add(grid, BorderLayout.CENTER)
        add(options, BorderLayout.SOUTH)
        val timer = Timer(250) { padStatus.text = if (!ds.gamepad) "Gamepad off" else if (padConnected()) "Gamepad: connected" else "Gamepad: none found (plug one in any time)" }
        timer.start()
        addWindowListener(object : java.awt.event.WindowAdapter() { override fun windowClosed(e: java.awt.event.WindowEvent) { timer.stop() } })
        defaultCloseOperation = DISPOSE_ON_CLOSE
        pack()
        setLocationRelativeTo(owner)
    }

    private fun refresh() { for ((k, b) in keyButtons) b.text = name(ds.keys[k.first]?.get(k.second) ?: 0) }

    companion object {
        fun name(code: Int) = if (code == 0) "(none)" else KeyEvent.getKeyText(code)
        /** What each action is on a pad (see [GamepadMapper]); shown next to the key bindings. */
        val PAD = mapOf(
            Action.LEFT to "Left stick / D-pad left", Action.RIGHT to "Left stick / D-pad right",
            Action.THRUST to "A / right trigger", Action.FIRE to "X / right bumper (hold)",
            Action.SPECIAL to "B / left bumper / left trigger", Action.PAUSE to "Start", Action.CONFIRM to "A (menus)",
        )
    }
}

/**
 * The rebind step of the controls dialog, kept apart from Swing so it can be tested headless: after [start]
 * the next key press becomes that action's key in that slot; Backspace clears the slot; F1 and F11 (the
 * dialog's and full screen's own keys) are ignored and the capture keeps waiting.
 */
class KeyCapture(private val ds: DesktopSettings) {
    var waiting: Pair<Action, Int>? = null
        private set

    fun start(a: Action, slot: Int) { waiting = a to slot }

    /** Handles a key press; true if it was taken as a binding. */
    fun press(keyCode: Int): Boolean {
        val w = waiting ?: return false
        if (keyCode == KeyEvent.VK_F1 || keyCode == KeyEvent.VK_F11) return false
        ds.bind(w.first, w.second, if (keyCode == KeyEvent.VK_BACK_SPACE) 0 else keyCode)
        waiting = null
        return true
    }
}
