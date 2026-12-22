package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.Camera
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.EventType
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Particles
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Side

enum class Screen { TITLE, PLAYING, PAUSED }

/** What the player can change; saved by the activity between launches. */
class Settings(
    @Volatile var level: AiLevel = AiLevel.PILOT,
    @Volatile var sound: Boolean = true,
    /** Turns screen shake off (bible: "reduce motion"); no UI for it yet. */
    @Volatile var reduceMotion: Boolean = false,
    /** Index of the chosen arena. */
    @Volatile var arena: Int = 0,
)

/** Where sounds go: the Android SoundBank in the app, a recorder in tests. */
interface SfxSink {
    fun play(s: Sfx)
    fun thrust(on: Boolean)

    object None : SfxSink {
        override fun play(s: Sfx) {}
        override fun thrust(on: Boolean) {}
    }
}

/**
 * The live game, one fixed physics step at a time: screens (title with an attract-mode duel, playing,
 * paused), the player's buttons, the CPU, effects, screen shake and sound cues. No Android types, so it
 * is JVM-tested; the view only feeds it input and draws it.
 */
class GameSession(
    val settings: Settings = Settings(),
    private val seed: Long = System.nanoTime(),
    /** The arenas to pick from (loaded from assets/arenas by the activity). */
    val arenas: List<Arena> = listOf(Arena.classic()),
) {
    init { if (settings.arena !in arenas.indices) settings.arena = 0 }

    /** The current duel; replaced when the player picks another arena. */
    var match = Match(arena = arenas[settings.arena])
        private set
    val particles = Particles(match.cfg, seed)
    /** Follows the player's ship (on the title, the attract duel's human-side ship). */
    val camera = Camera(match.cfg).also { it.snap(match.human) }
    var cpu = CpuPilot(settings.level, seed)
        private set
    private val attractHuman = CpuPilot(AiLevel.ACE, seed + 1)
    private val attractAlien = CpuPilot(AiLevel.PILOT, seed + 2)

    @Volatile var screen = Screen.TITLE
        private set
    /** Player rounds started (0 while only the attract duel has run). */
    var round = 0
        private set

    /** Set on the UI thread when the surface size changes, read by the game thread. */
    @Volatile var layout: MenuLayout? = null
    var sfx: SfxSink = SfxSink.None

    /** Screen-shake offset of the world layer, in world units. */
    var shakeX = 0.0
        private set
    var shakeY = 0.0
        private set
    private var shakeAmp = 0.0
    private var shakeLeft = 0.0
    private var shakeDur = 1.0
    private val rng = java.util.Random(seed xor 0x5a1a)

    /** Seconds left showing FLY! pressed before the round starts (0 = not pressed). */
    var flyPress = 0.0
        private set

    @Volatile private var backRequested = false
    @Volatile private var startRequested = false

    /** Keyboard Enter on the title (UI thread): start a round on the next tick. */
    fun startGameSoon() { startRequested = true }
    @Volatile private var pauseRequested = false

    /** Back key (UI thread): playing -> paused, paused -> playing. Handled on the next tick. */
    fun requestBack() { backRequested = true }

    /** App going to the background (UI thread): pause a running game. */
    fun requestPause() { pauseRequested = true }

    /** True while the round's result screen is up (and the pause button hidden). */
    fun resultShowing() = match.outcome != Outcome.PLAYING && match.overTime > Renderer.OVERLAY_DELAY

    fun tick(input: TouchControls) {
        val tapped = input.tapped
        input.tapped = false
        val tx = input.tapX
        val ty = input.tapY
        val lay = layout

        if (pauseRequested) {
            pauseRequested = false
            if (screen == Screen.PLAYING) screen = Screen.PAUSED
        }
        if (backRequested) {
            backRequested = false
            when (screen) {
                Screen.PLAYING -> screen = Screen.PAUSED
                Screen.PAUSED -> screen = Screen.PLAYING
                Screen.TITLE -> {}
            }
        }

        if (startRequested) {
            startRequested = false
            if (screen == Screen.TITLE) { startGame(); return }
        }

        when (screen) {
            Screen.TITLE -> {
                // FLY! shows pressed for a moment, then the round starts
                if (flyPress > 0) {
                    flyPress -= match.cfg.dt
                    if (flyPress <= 0) { flyPress = 0.0; startGame(); return }
                }
                if (tapped && lay != null && flyPress == 0.0) when (val hit = lay.hitTitle(tx, ty)) {
                    MenuHit.LEVEL_0, MenuHit.LEVEL_1, MenuHit.LEVEL_2 -> {
                        settings.level = AiLevel.values()[hit.ordinal]; click()
                    }
                    MenuHit.ARENA -> { selectArena(settings.arena + 1); click() }
                    MenuHit.FLY -> { click(); flyPress = FLY_PRESS_TIME }
                    MenuHit.SOUND -> toggleSound()
                    else -> {}
                }
                attractHuman.control(match, match.human)
                attractAlien.control(match, match.alien)
                advance(audible = false)
                // Keep the attract duel going forever
                if (match.outcome != Outcome.PLAYING && match.overTime > 2.5) {
                    match.reset(); attractHuman.reset(); attractAlien.reset(); particles.clear()
                    camera.snap(match.human)
                }
            }
            Screen.PLAYING -> {
                if (tapped && lay != null && !resultShowing() && lay.hitPauseButton(tx, ty)) {
                    click(); screen = Screen.PAUSED; sfx.thrust(false); return
                }
                // Only a tap made while the result screen is showing restarts
                if (tapped && resultShowing()) {
                    match.reset(); cpu.reset(); particles.clear(); round++
                    camera.snap(match.human)
                }
                input.read(match.human.controls)
                cpu.control(match, match.alien)
                advance(audible = true)
            }
            Screen.PAUSED -> {
                sfx.thrust(false)
                if (tapped && lay != null) when (lay.hitPausePanel(tx, ty)) {
                    MenuHit.RESUME -> { click(); screen = Screen.PLAYING }
                    MenuHit.QUIT -> { click(); toTitle() }
                    MenuHit.SOUND -> toggleSound()
                    else -> {}
                }
            }
        }
    }

    /** Switches to arena [index] (wrapping around the list); the attract duel restarts there. */
    fun selectArena(index: Int) {
        settings.arena = Math.floorMod(index, arenas.size)
        match = Match(arena = arenas[settings.arena])
        attractHuman.reset(); attractAlien.reset(); particles.clear(); clearShake()
        camera.snap(match.human)
    }

    /** New player round at the chosen skill. */
    fun startGame() {
        cpu = CpuPilot(settings.level, seed + round)
        match.reset()
        particles.clear()
        clearShake()
        camera.snap(match.human)
        round++
        screen = Screen.PLAYING
    }

    companion object {
        /** How long FLY! shows pressed before launching (art bible "Screens"). */
        const val FLY_PRESS_TIME = 0.12
    }

    fun toTitle() {
        match.reset(); attractHuman.reset(); attractAlien.reset(); particles.clear(); clearShake()
        camera.snap(match.human)
        sfx.thrust(false)
        screen = Screen.TITLE
    }

    private fun toggleSound() {
        settings.sound = !settings.sound
        if (!settings.sound) sfx.thrust(false)
        click()
    }

    private fun click() { if (settings.sound) sfx.play(Sfx.CLICK) }

    private fun clearShake() { shakeX = 0.0; shakeY = 0.0; shakeLeft = 0.0; shakeAmp = 0.0 }

    private fun shake(amp: Double, dur: Double) {
        if (settings.reduceMotion) return
        if (amp >= shakeAmp * (shakeLeft / shakeDur)) { shakeAmp = amp; shakeDur = dur; shakeLeft = dur }
    }

    /** One physics step plus its effects; sound and shake only for the player's own game. */
    private fun advance(audible: Boolean) {
        val dt = match.cfg.dt
        match.step()
        camera.follow(match.human, dt)
        particles.react(match)
        particles.step(dt.toFloat())
        val e = match.events
        var played = 0
        for (i in 0 until e.count) {
            val side = e.side[i]!!
            val s = when (e.type[i]!!) {
                EventType.FIRE -> if (side == Side.HUMAN) Sfx.FIRE_HUMAN else Sfx.FIRE_ALIEN
                EventType.HIT, EventType.RAM -> Sfx.HIT
                EventType.DEATH -> Sfx.EXPLODE
                EventType.ABSORBED -> Sfx.FIZZ
                EventType.READY -> Sfx.READY
            }
            if (audible) {
                if (side == Side.HUMAN && e.type[i] == EventType.HIT) shake(6.0, 0.15)
                if (side == Side.HUMAN && e.type[i] == EventType.DEATH) shake(14.0, 0.4)
                // The ready chime is only for the player's own blaster
                if (s == Sfx.READY && side != Side.HUMAN) continue
                // At most one sound of each kind per step
                val bit = 1 shl s.ordinal
                if (settings.sound && played and bit == 0) { sfx.play(s); played = played or bit }
            }
        }
        if (audible) sfx.thrust(settings.sound && match.human.alive && match.human.thrusting)
        if (shakeLeft > 0) {
            shakeLeft = (shakeLeft - dt).coerceAtLeast(0.0)
            val a = shakeAmp * shakeLeft / shakeDur
            shakeX = (rng.nextDouble() * 2 - 1) * a
            shakeY = (rng.nextDouble() * 2 - 1) * a
        } else {
            shakeX = 0.0; shakeY = 0.0
        }
    }
}
