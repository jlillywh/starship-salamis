package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.Camera
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.EventType
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.PlanetLook
import com.lillywhite.gravityrun.core.Particles
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.FleetBattle
import com.lillywhite.gravityrun.core.FleetShip
import com.lillywhite.gravityrun.core.WeaponKind
import com.lillywhite.gravityrun.core.chooseCpuShip
import com.lillywhite.gravityrun.core.wrapDelta

/** PICK: before every bout of a fleet battle, the alien's ship is shown and the player picks theirs (M4). */
enum class Screen { TITLE, PICK, PLAYING, PAUSED }

/** What the player can change; saved by the activity between launches. */
class Settings(
    @Volatile var level: AiLevel = AiLevel.PILOT,
    @Volatile var sound: Boolean = true,
    /** Turns screen shake off (bible: "reduce motion"): the system "Remove animations" switch, F1 on a PC. */
    @Volatile var reduceMotion: Boolean = false,
    /** Large text (art bible 1.15, CEO bd936afb Q4): HUD, card and menu labels x [LARGE_TEXT_SCALE]. */
    @Volatile var largeText: Boolean = false,
    /** Index of the chosen arena. */
    @Volatile var arena: Int = 0,
)

/** Where sounds go: the Android SoundBank in the app, a recorder in tests. */
interface SfxSink {
    fun play(s: Sfx)
    /**
     * The two looping engines: the player's own ship type's [mine] and the CPU's [foe] (null = silent), the foe's
     * at [foeLevel] (0..1) of its mix volume, louder the closer it flies.
     */
    fun engines(mine: Sfx?, foe: Sfx?, foeLevel: Float)

    object None : SfxSink {
        override fun play(s: Sfx) {}
        override fun engines(mine: Sfx?, foe: Sfx?, foeLevel: Float) {}
    }
}

/** Both engines off (pause, pick screen). */
fun SfxSink.quiet() = engines(null, null, 0f)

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
    /** Robot play (tests and demos): when set, this pilot flies the player's ship instead of the touch input. */
    internal var autopilot: CpuPilot? = null
    private val attractHuman = CpuPilot(AiLevel.ACE, seed + 1)
    private val attractAlien = CpuPilot(AiLevel.PILOT, seed + 2)

    @Volatile var screen = Screen.TITLE
        private set
    /** Player rounds started (0 while only the attract duel has run). */
    var round = 0
        private set

    /** Set on the UI thread when the surface size changes, read by the game thread. */
    /** Screen layout; set from the view's size, it always carries the current text size (Large text). */
    @Volatile var layout: MenuLayout? = null
        set(v) { field = if (v != null && v.textScale != textScale()) v.withTextScale(textScale()) else v }

    /** The text scale for the current setting. */
    fun textScale() = if (settings.largeText) LARGE_TEXT_SCALE else 1f

    /** Seconds left of the "LARGE TEXT: ON/OFF" caption after a tap on its toggle. */
    var largeTextCaption = 0.0
        private set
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

    /** The fleet battle being played (a fresh one per FLY!; on the title, an unused one). */
    var battle = FleetBattle(match.cfg)
        private set
    /** Pick screen: the player's highlighted ship (their carried-over winner if they have one in play). */
    var humanChoice: FleetShip = battle.human.ships[0]
        private set
    /** The alien's ship for the coming bout (shown on the pick screen). */
    val alienShip: FleetShip? get() = battle.alienShip
    /** Specials of the two ships on the pick screen (each ship type has its own fixed special). */
    val alienPick: WeaponKind get() = battle.alienShip?.type?.special ?: WeaponKind.PICKABLE[0]
    val humanPick: WeaponKind get() = humanChoice.type.special
    private val pickRng = java.util.Random(seed xor 0x77)
    private val attractRng = java.util.Random(seed xor 0x3c)
    init { attractWeapons(); match.reset(); snapTitle() }

    /** Seconds left showing FLY! pressed before the round starts (0 = not pressed). */
    var flyPress = 0.0
        private set

    /** Seconds left of the FIRE / SPECIAL buttons' "dud" flash: pressed but couldn't fire. */
    var dudFlash = 0.0
        private set
    var specialDudFlash = 0.0
        private set
    private var fireWasDown = false
    private var specialWasDown = false

    @Volatile private var backRequested = false
    @Volatile private var startRequested = false

    /** Keyboard Enter (UI thread): on the title opens the pick screen, on the pick screen locks in. */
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
        if (largeTextCaption > 0) largeTextCaption = maxOf(0.0, largeTextCaption - match.cfg.dt)

        if (pauseRequested) {
            pauseRequested = false
            if (screen == Screen.PLAYING) screen = Screen.PAUSED
        }
        if (backRequested) {
            backRequested = false
            when (screen) {
                Screen.PLAYING -> screen = Screen.PAUSED
                Screen.PAUSED -> screen = Screen.PLAYING
                Screen.PICK -> toTitle()
                Screen.TITLE -> {}
            }
        }

        if (startRequested) {
            startRequested = false
            if (screen == Screen.TITLE) { startGame(); return }
            if (screen == Screen.PICK) { lockIn(); return }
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
                    MenuHit.LARGE_TEXT -> toggleLargeText()
                    else -> {}
                }
                attractHuman.control(match, match.human)
                attractAlien.control(match, match.alien)
                if (lay != null && titleFraming) frameTitle(lay)
                advance(audible = false)
                camBiasX = 0.0; camBiasY = 0.0
                // Keep the attract duel going forever
                if (match.outcome != Outcome.PLAYING && match.overTime > 2.5) {
                    attractWeapons()
                    match.reset(); attractHuman.reset(); attractAlien.reset(); particles.clear()
                    snapTitle()
                }
            }
            Screen.PICK -> {
                if (tapped && lay != null) when (val hit = lay.hitPick(tx, ty)) {
                    MenuHit.PICK_0, MenuHit.PICK_1, MenuHit.PICK_2, MenuHit.PICK_3 -> {
                        if (pickShip(hit.ordinal - MenuHit.PICK_0.ordinal)) click() else dud()
                    }
                    MenuHit.LOCK_IN -> { click(); lockIn() }
                    else -> {}
                }
            }
            Screen.PLAYING -> {
                if (tapped && lay != null && !resultShowing() && lay.hitPauseButton(tx, ty)) {
                    click(); screen = Screen.PAUSED; sfx.quiet(); return
                }
                // Only a tap made while the result screen is showing restarts
                if (tapped && resultShowing()) { if (battle.outcome == Outcome.PLAYING) openPick() else startGame(); return }
                input.read(match.human.controls)
                autopilot?.control(match, match.human)
                // A fresh press that can't fire (recharging, or every shot already out) gets a dud click and
                // a flash on the button, so a silent button never looks broken (playtest 0.7.1)
                val h = match.human
                val live = h.alive && match.outcome == Outcome.PLAYING
                val down = h.controls.fire
                val dud = down && !fireWasDown && live && match.fireBlocked(h)
                fireWasDown = down
                val sDown = h.controls.special
                val sDud = sDown && !specialWasDown && live && match.specialBlocked(h)
                specialWasDown = sDown
                cpu.control(match, match.alien)
                advance(audible = true)
                // The moment the bout is decided, the battle settles it (the winner's hull and clip as they are now)
                if (battle.inBout && match.outcome != Outcome.PLAYING) battle.endBout(match)
                dudFlash = (dudFlash - match.cfg.dt).coerceAtLeast(0.0)
                specialDudFlash = (specialDudFlash - match.cfg.dt).coerceAtLeast(0.0)
                if (dud) dudFlash = DUD_FLASH
                if (sDud) specialDudFlash = DUD_FLASH
                if ((dud || sDud) && settings.sound) sfx.play(Sfx.DUD)
            }
            Screen.PAUSED -> {
                sfx.quiet()
                if (tapped && lay != null) when (lay.hitPausePanel(tx, ty)) {
                    MenuHit.RESUME -> { click(); screen = Screen.PLAYING }
                    MenuHit.QUIT -> { click(); toTitle() }
                    MenuHit.SOUND -> toggleSound()
                    MenuHit.LARGE_TEXT -> toggleLargeText()
                    else -> {}
                }
            }
        }
    }

    /** Switches to arena [index] (wrapping around the list); the attract duel restarts there. */
    /**
     * A plain-text snapshot of the game for crash reports (ROADMAP Next 3): screen, arena, CPU skill, bout and
     * match time, each fleet's ships, and both ships in play with their numbers, enough to set the same moment
     * up again headless. Only game numbers: nothing about the player or the phone.
     */
    fun crashState(): String = buildString {
        val m = match
        append("screen: ").append(screen).append('\n')
        append("arena: ").append(m.arena.name).append(" (").append(settings.arena).append(")\n")
        append("cpu: ").append(settings.level).append('\n')
        append("bout: ").append(battle.bout).append(", match time ").append("%.2f".format(java.util.Locale.US, m.time))
            .append(" s, outcome ").append(m.outcome).append('\n')
        for ((side, fleet) in listOf("human" to battle.human, "alien" to battle.alien)) {
            append(side).append(" fleet: ")
            append(fleet.ships.joinToString { "${it.type.id}${if (it.alive) "" else " lost"} hull ${it.hull} used ${it.ammoUsed}" })
            append('\n')
        }
        for (sh in arrayOf(m.human, m.alien)) {
            append(sh.side.name.lowercase()).append(" ship: ").append(sh.type?.id ?: "-")
            append(" at %.1f %.1f v %.2f %.2f heading %.4f hull %d alive %b shield %.2f energy %.3f used %d".format(
                java.util.Locale.US, sh.x, sh.y, sh.vx, sh.vy, sh.heading, sh.hull, sh.alive, sh.shield, sh.energy, sh.ammoUsed))
            append('\n')
        }
        for (sh in arrayOf(m.human, m.alien)) append("%s fire: down %b armed %b overheated %b cooldown %.3f special %.3f\n".format(
            java.util.Locale.US, sh.side.name.lowercase(), sh.fireWasDown, sh.fuseArmed, sh.overheated, sh.cooldown, sh.specialCooldown))
        append("shots active: ").append(m.shots.count { it.active }).append('\n')
        for (sh in m.shots) if (sh.active) append("shot: %s %s at %.1f %.1f v %.2f %.2f life %.3f heading %.4f\n".format(
            java.util.Locale.US, sh.kind, sh.owner, sh.x, sh.y, sh.vx, sh.vy, sh.life, sh.heading))
    }

    fun selectArena(index: Int) {
        settings.arena = Math.floorMod(index, arenas.size)
        match = Match(arena = arenas[settings.arena])
        attractWeapons()
        match.reset()
        attractHuman.reset(); attractAlien.reset(); particles.clear(); clearShake()
        snapTitle()
    }

    /** FLY!: a new fleet battle, on to the pick screen for its first bout. */
    fun startGame() {
        battle = FleetBattle(match.cfg)
        humanChoice = battle.human.ships[0]
        openPick()
    }

    /**
     * Before every bout: if the CPU needs a ship it chooses first (Cadet/Pilot at random, Ace countering the
     * player's carried-over winner) and it is shown; the player's choice is their winner if it carried over,
     * else their last pick if still alive, else their first living ship. If the battle is already over it
     * starts a new one, so the pick screen never waits on a choice that can't be made.
     */
    fun openPick() {
        if (battle.outcome != Outcome.PLAYING) { startGame(); return }
        if (battle.inBout) battle.endBout(match) // a bout left unsettled (quit mid-way) can't block the next
        cpu = CpuPilot(settings.level, seed + round)
        if (battle.needsPick(Side.ALIEN)) {
            chooseCpuShip(settings.level, pickRng, battle.alien.ships, battle.humanShip?.type)?.let { battle.choose(Side.ALIEN, it) }
        }
        humanChoice = battle.humanShip ?: humanChoice.takeIf { it.alive } ?: battle.human.remaining().first()
        match.reset()
        particles.clear()
        clearShake()
        camera.snap(match.human)
        sfx.quiet()
        screen = Screen.PICK
    }

    /**
     * Choose ship [index] of the player's fleet on the pick screen. Only while picking, only a living ship, and
     * not when the player's winner carried over (it fights on).
     */
    fun pickShip(index: Int): Boolean {
        if (screen != Screen.PICK || index !in battle.human.ships.indices) return false
        val f = battle.human.ships[index]
        if (!battle.canChoose(Side.HUMAN, f)) return false
        humanChoice = f
        return true
    }

    /** Choose the player's ship that carries special [k] (tests and tools). */
    fun pickWeapon(k: WeaponKind): Boolean = pickShip(battle.human.ships.indexOfFirst { it.type.special == k })

    /** LAUNCH: both ships (and so their weapons) are fixed until the bout is won or lost; the bout starts. */
    fun lockIn(): Boolean {
        if (screen != Screen.PICK) return false
        if (battle.needsPick(Side.HUMAN) && !battle.choose(Side.HUMAN, humanChoice)) return false
        if (!battle.startBout(match)) return false
        cpu.reset()
        autopilot?.reset()
        particles.clear()
        clearShake()
        camera.snap(match.human)
        round++
        dudFlash = 0.0; fireWasDown = false; specialDudFlash = 0.0; specialWasDown = false
        screen = Screen.PLAYING
        return true
    }

    /** Shortcut for tests and tools: a new fleet battle, the ship carrying [weapon], launch. */
    fun startRound(weapon: WeaponKind = WeaponKind.PICKABLE[0]) {
        startGame(); pickWeapon(weapon); lockIn()
    }

    /** The attract duel shows off a random ship type on each side. */
    private fun attractWeapons() {
        val cfg = match.cfg
        for (s in arrayOf(match.human, match.alien)) {
            val types = cfg.fleet(s.side)
            val t = types[attractRng.nextInt(types.size)]
            s.fly(t)
        }
    }

    private fun dud() { if (settings.sound) sfx.play(Sfx.DUD) }

    companion object {
        /** The sun's warm disc (its outer drawn layer, PlanetArt.drawSun; not the faint halo) in radii, for the title framing. */
        const val SUN_DISC = 1.7

        /** How long FLY! shows pressed before launching (art bible "Screens"). */
        const val FLY_PRESS_TIME = 0.12
        /** How long the FIRE button flashes after a dud press. */
        const val DUD_FLASH = 0.35
        /** Large text: one step (art bible 1.15). */
        const val LARGE_TEXT_SCALE = 1.25f
        /** The toggle's caption, fading over its last 0.3 s (bible 1.15). */
        const val LARGE_CAPTION_TIME = 1.5
    }

    fun toTitle() {
        attractWeapons()
        match.reset(); attractHuman.reset(); attractAlien.reset(); particles.clear(); clearShake()
        snapTitle()
        sfx.quiet()
        screen = Screen.TITLE
    }

    /** Large text on/off: applies at once (the layout is rebuilt with the new text size). */
    fun toggleLargeText() {
        settings.largeText = !settings.largeText
        layout = layout // the setter rebuilds it at the new scale
        largeTextCaption = LARGE_CAPTION_TIME
        click()
    }

    private fun toggleSound() {
        settings.sound = !settings.sound
        if (!settings.sound) sfx.quiet()
        click()
    }

    private fun click() { if (settings.sound) sfx.play(Sfx.CLICK) }

    private fun clearShake() { shakeX = 0.0; shakeY = 0.0; shakeLeft = 0.0; shakeAmp = 0.0 }

    private fun shake(amp: Double, dur: Double) {
        if (settings.reduceMotion) return
        if (amp >= shakeAmp * (shakeLeft / shakeDur)) { shakeAmp = amp; shakeDur = dur; shakeLeft = dur }
    }

    /** Title backdrop: world x offset added to the camera's target this step, and the side the sun was pushed to. */
    private var camBiasX = 0.0
    private var camBiasY = 0.0
    private var sunSide = 0
    /** Title framing on/off and its ship margin (tests and tuning). */
    internal var titleFraming = true
    internal var titleShipMargin = TITLE_SHIP_MARGIN
    private val sunShift = FloatArray(3)
    private val titleLead = DoubleArray(2)

    /**
     * Title (artist NICE 9): slides the attract camera sideways so the sun's bright disc stays clear of the menu
     * block (the ship it follows stays on screen). Uses the camera's own target (ship + look-ahead) so the slide
     * doesn't feed back on itself.
     */
    private fun frameTitle(lay: MenuLayout) {
        val cfg = match.cfg
        val scale = lay.ui / (cfg.viewHeight * camera.zoom)
        val ship = match.human
        camera.leadFor(ship.vx, ship.vy, titleLead)
        val cx = ship.x + titleLead[0]; val cy = ship.y + titleLead[1]
        var best = -1
        for (i in match.arena.planets.indices) if (match.arena.planets[i].look == PlanetLook.SUN) { best = i; break }
        if (best < 0) { sunSide = 0; return }
        val ph = match.physics
        val sx = (lay.width / 2.0 + wrapDelta(ph.planetX(best) - cx, cfg.width) * scale).toFloat()
        val sy = (lay.height / 2.0 + wrapDelta(ph.planetY(best) - cy, cfg.height) * scale).toFloat()
        val shipX = (lay.width / 2.0 + wrapDelta(ship.x - cx, cfg.width) * scale).toFloat()
        val shipY = (lay.height / 2.0 + wrapDelta(ship.y - cy, cfg.height) * scale).toFloat()
        val r = (match.arena.planets[best].radius * SUN_DISC * scale).toFloat()
        titleSunShift(sx, sy, r, shipX, shipY, lay.titleBand, lay.width.toFloat(), lay.height.toFloat(), sunSide, sunShift, titleShipMargin)
        sunSide = sunShift[2].toInt()
        camBiasX = -sunShift[0] / scale // the scene slides right when the camera moves left
        camBiasY = -sunShift[1] / scale
    }

    /** A title camera jump (new attract duel, arena change) lands already slid clear of the menu. */
    private fun snapTitle() {
        camera.snap(match.human)
        sunSide = 0
        val lay = layout ?: return
        if (!titleFraming) return
        frameTitle(lay)
        camera.snap(match.human, camBiasX, camBiasY)
        camBiasX = 0.0; camBiasY = 0.0
    }

    /**
     * Engine loops (CEO bd14e69d): the player's ship type's own roar while thrusting, and the CPU's engine while it
     * thrusts, full at [Config.foeEngineNear] and fading out by [Config.foeEngineFar] (about a screen away).
     */
    private fun engineSounds() {
        val h = match.human
        val a = match.alien
        val on = settings.sound
        val mine = if (on && h.alive && h.thrusting) Sfx.engine(Side.HUMAN, h.type?.id) else null
        val level = foeEngineLevel()
        val foe = if (on && level > 0f) Sfx.engine(Side.ALIEN, a.type?.id) else null
        sfx.engines(mine, foe, level)
    }

    /** How loud the CPU's engine is heard (0 when it isn't thrusting or is out of earshot). */
    internal fun foeEngineLevel(): Float {
        val h = match.human
        val a = match.alien
        if (!a.alive || !a.thrusting) return 0f
        val c = match.cfg
        val d = kotlin.math.hypot(match.physics.wrapDx(h.x, a.x), match.physics.wrapDy(h.y, a.y))
        val t = ((c.foeEngineFar - d) / (c.foeEngineFar - c.foeEngineNear)).coerceIn(0.0, 1.0)
        return (t * t * c.foeEngineMix).toFloat()
    }

    /** One physics step plus its effects; sound and shake only for the player's own game. */
    private fun advance(audible: Boolean) {
        val dt = match.cfg.dt
        match.step()
        camera.follow(match.human, dt, camBiasX, camBiasY)
        particles.react(match)
        particles.step(dt.toFloat())
        val e = match.events
        var played = 0
        for (i in 0 until e.count) {
            val side = e.side[i]!!
            val s = when (e.type[i]!!) {
                EventType.FIRE -> Sfx.fire(side, match.ship(side).ammo.id)
                EventType.SPECIAL -> when (match.ship(side).weapon) {
                    WeaponKind.BOLT, WeaponKind.FUSE -> Sfx.fire(side, match.ship(side).ammo.id)
                    WeaponKind.GLUE -> Sfx.GLUE
                    WeaponKind.SEEKER -> Sfx.SEEKER
                    WeaponKind.BEAM -> Sfx.BEAM
                    WeaponKind.BURST -> Sfx.BURST
                }
                EventType.HIT, EventType.RAM -> Sfx.HIT
                EventType.DEATH -> Sfx.EXPLODE
                EventType.ABSORBED -> Sfx.FIZZ
                EventType.READY -> Sfx.READY
                EventType.BLAST -> Sfx.BURST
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
        if (audible) engineSounds()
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
