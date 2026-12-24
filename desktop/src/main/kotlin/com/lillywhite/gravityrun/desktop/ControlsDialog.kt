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
    private var waiting: Pair<Action, Int>? = null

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
                b.addActionListener { waiting = a to slot; b.text = "press a key..."; b.requestFocusInWindow() }
                b.addKeyListener(object : KeyAdapter() {
                    override fun keyPressed(e: KeyEvent) {
                        val w = waiting ?: return
                        val code = if (e.keyCode == KeyEvent.VK_BACK_SPACE) 0 else e.keyCode
                        if (code == KeyEvent.VK_F1 || code == KeyEvent.VK_F11) return
                        ds.bind(w.first, w.second, code)
                        waiting = null
                        refresh()
                        e.consume()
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
