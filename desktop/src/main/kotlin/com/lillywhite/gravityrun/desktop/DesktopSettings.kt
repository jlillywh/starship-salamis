package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.game.TouchControls
import java.awt.event.KeyEvent
import java.io.File
import java.util.Properties

/** A game action a key or pad button can be bound to. */
enum class Action(val label: String) {
    LEFT("Rotate left"), RIGHT("Rotate right"), THRUST("Thrust"), FIRE("Fire (hold = fly the fuse shell, let go = boom)"),
    SPECIAL("Special weapon"), PAUSE("Pause / back"), CONFIRM("Menus: fly / lock in / continue");

    /** The touch button this action holds down, if it is a flight control. */
    val button: TouchControls.Button? get() = when (this) {
        LEFT -> TouchControls.Button.LEFT; RIGHT -> TouchControls.Button.RIGHT; THRUST -> TouchControls.Button.THRUST
        FIRE -> TouchControls.Button.FIRE; SPECIAL -> TouchControls.Button.SPECIAL; else -> null
    }
}

/**
 * The desktop settings, saved as a small properties file: key bindings (two keys per action), gamepad on/off
 * and stick dead zone, full screen, on-screen touch buttons, sound, CPU level, arena and window size.
 * Pure data + load/save, unit-tested.
 */
class DesktopSettings {
    /** Key codes (java.awt.event.KeyEvent.VK_*) per action: [primary, alternate]; 0 = unbound. */
    val keys = HashMap<Action, IntArray>().apply { putAll(DEFAULT_KEYS.mapValues { it.value.copyOf() }) }
    var gamepad = true
    /** Stick dead zone, 0.1-0.8 of full travel. */
    var deadZone = 0.35f
    var fullScreen = false
    /** Show the phone's on-screen buttons (for touch screens / mouse play). */
    var touchButtons = false
    var sound = true
    /** No screen shake (accessibility; the phone follows the system "Remove animations" switch). */
    var reduceMotion = false
    /** Large text (bible 1.15): bigger HUD, card and menu labels. */
    var largeText = false
    var level = AiLevel.PILOT
    var arena = 0
    var windowW = 1280
    var windowH = 720

    /** The action bound to [code], if any (primary keys win over alternates). */
    fun actionFor(code: Int): Action? {
        if (code == 0) return null
        for ((a, k) in keys) if (k[0] == code) return a
        for ((a, k) in keys) if (k[1] == code) return a
        return null
    }

    /** Binds [code] as [action]'s key [slot] (0 primary, 1 alternate), unbinding it from anything else. */
    fun bind(action: Action, slot: Int, code: Int) {
        if (code != 0) for (k in keys.values) for (i in 0..1) if (k[i] == code) k[i] = 0
        keys.getOrPut(action) { IntArray(2) }[slot] = code
    }

    fun resetKeys() { keys.clear(); keys.putAll(DEFAULT_KEYS.mapValues { it.value.copyOf() }) }

    fun toProperties(): Properties = Properties().also { p ->
        for ((a, k) in keys) p["key.${a.name}"] = "${k[0]},${k[1]}"
        p["gamepad"] = gamepad.toString(); p["deadZone"] = deadZone.toString()
        p["fullScreen"] = fullScreen.toString(); p["touchButtons"] = touchButtons.toString()
        p["sound"] = sound.toString(); p["reduceMotion"] = reduceMotion.toString(); p["largeText"] = largeText.toString(); p["level"] = level.name; p["arena"] = arena.toString()
        p["windowW"] = windowW.toString(); p["windowH"] = windowH.toString()
    }

    fun save(file: File = defaultFile()) {
        file.parentFile?.mkdirs()
        file.outputStream().use { toProperties().store(it, "Starship Salamis desktop settings") }
    }

    companion object {
        val DEFAULT_KEYS: Map<Action, IntArray> = mapOf(
            Action.LEFT to intArrayOf(KeyEvent.VK_A, KeyEvent.VK_LEFT),
            Action.RIGHT to intArrayOf(KeyEvent.VK_D, KeyEvent.VK_RIGHT),
            Action.THRUST to intArrayOf(KeyEvent.VK_W, KeyEvent.VK_UP),
            Action.FIRE to intArrayOf(KeyEvent.VK_SPACE, KeyEvent.VK_J),
            Action.SPECIAL to intArrayOf(KeyEvent.VK_E, KeyEvent.VK_K),
            Action.PAUSE to intArrayOf(KeyEvent.VK_ESCAPE, KeyEvent.VK_P),
            Action.CONFIRM to intArrayOf(KeyEvent.VK_ENTER, 0),
        )

        /** %APPDATA%\StarshipSalamis on Windows, ~/.config/starship-salamis elsewhere. */
        fun defaultFile(): File {
            val appData = System.getenv("APPDATA")
            val dir = if (appData != null && System.getProperty("os.name").startsWith("Windows")) File(appData, "StarshipSalamis")
            else File(System.getenv("XDG_CONFIG_HOME") ?: (System.getProperty("user.home") + "/.config"), "starship-salamis")
            return File(dir, "settings.properties")
        }

        fun fromProperties(p: Properties): DesktopSettings = DesktopSettings().apply {
            for (a in Action.values()) {
                val v = p.getProperty("key.${a.name}") ?: continue
                val parts = v.split(",").mapNotNull { it.trim().toIntOrNull() }
                if (parts.size == 2) keys[a] = intArrayOf(parts[0], parts[1])
            }
            gamepad = p.getProperty("gamepad")?.toBooleanStrictOrNull() ?: gamepad
            deadZone = (p.getProperty("deadZone")?.toFloatOrNull() ?: deadZone).coerceIn(0.1f, 0.8f)
            fullScreen = p.getProperty("fullScreen")?.toBooleanStrictOrNull() ?: fullScreen
            touchButtons = p.getProperty("touchButtons")?.toBooleanStrictOrNull() ?: touchButtons
            sound = p.getProperty("sound")?.toBooleanStrictOrNull() ?: sound
            reduceMotion = p.getProperty("reduceMotion")?.toBooleanStrictOrNull() ?: reduceMotion
            largeText = p.getProperty("largeText")?.toBooleanStrictOrNull() ?: largeText
            level = AiLevel.values().firstOrNull { it.name == p.getProperty("level") } ?: level
            arena = p.getProperty("arena")?.toIntOrNull() ?: arena
            windowW = (p.getProperty("windowW")?.toIntOrNull() ?: windowW).coerceIn(640, 7680)
            windowH = (p.getProperty("windowH")?.toIntOrNull() ?: windowH).coerceIn(360, 4320)
        }

        /** Settings from [file], or defaults if it is missing or unreadable. */
        fun load(file: File = defaultFile()): DesktopSettings = try {
            if (!file.isFile) DesktopSettings() else fromProperties(Properties().apply { file.inputStream().use { load(it) } })
        } catch (e: Exception) { DesktopSettings() }
    }
}
