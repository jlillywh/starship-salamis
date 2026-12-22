package com.lillywhite.gravityrun.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Side { HUMAN, ALIEN }

enum class Outcome { PLAYING, HUMAN_WINS, ALIEN_WINS, DRAW }

/** What a pilot (touch controls or the CPU) asks of its ship this step. */
class Controls {
    /** -1 = counter-clockwise (heading decreasing), 0, +1 = clockwise (heading increasing). */
    var turn = 0
    var thrust = false
    var fire = false

    fun clear() { turn = 0; thrust = false; fire = false }
    fun set(other: Controls) { turn = other.turn; thrust = other.thrust; fire = other.fire }
}

class Ship(val side: Side) : Body() {
    /** Radians; 0 = +x, increasing towards +y (screen-down, so clockwise on screen). */
    var heading = 0.0
    var hull = 0
    var alive = true
    var cooldown = 0.0
    /** Weapon energy, 0..[Config.energyMax]. */
    var energy = 0.0
    /** Locked out: ran dry, can't fire until [energy] is full again. */
    var overheated = false
    /** Seconds since the blaster came back from a lockout (for the HUD's "ready" flash). */
    var sinceReady = 99.0
    var ramTimer = 0.0
    var thrusting = false
    /** Seconds since the last hit taken (for the hit flash). */
    var sinceHit = 99.0
    val controls = Controls()
}

class Shot : Body() {
    var active = false
    var owner = Side.HUMAN
    var life = 0.0
}

/** Opacity 0..1 for a shot with [life] seconds left: 1 until the last [Config.shotFadeFraction] of its life, then a linear fade. */
fun shotAlpha(life: Double, cfg: Config): Double {
    val fade = cfg.shotLife * cfg.shotFadeFraction
    if (fade <= 0.0) return if (life > 0.0) 1.0 else 0.0
    return (life / fade).coerceIn(0.0, 1.0)
}

/** One duel in one [arena]: two ships, their shots, the rules and the outcome. Fixed-step and allocation-free. */
class Match(val cfg: Config = Config(), val arena: Arena = Arena.classic(cfg)) {
    val physics = Physics(cfg, arena)
    val human = Ship(Side.HUMAN)
    val alien = Ship(Side.ALIEN)
    val shots = Array(cfg.maxShotsPerShip * 2) { Shot() }
    var outcome = Outcome.PLAYING
        private set
    /** Simulated seconds since the round started, and since it ended. */
    var time = 0.0
        private set
    var overTime = 0.0
        private set
    /** What happened in the last step. */
    val events = Events()

    init { reset() }

    fun reset() {
        outcome = Outcome.PLAYING
        time = 0.0
        overTime = 0.0
        place(human, arena.human)
        place(alien, arena.alien)
        for (s in shots) s.active = false
    }

    private fun place(s: Ship, spec: SpawnSpec) {
        physics.spawn(spec, s)
        s.heading = kotlin.math.atan2(s.vy, s.vx)
        s.hull = cfg.hull
        s.alive = true
        s.cooldown = 0.0
        s.energy = cfg.energyMax
        s.overheated = false
        s.sinceReady = 99.0
        s.ramTimer = 0.0
        s.thrusting = false
        s.sinceHit = 99.0
        s.controls.clear()
    }

    fun ship(side: Side) = if (side == Side.HUMAN) human else alien
    fun foeOf(s: Ship) = if (s.side == Side.HUMAN) alien else human

    /** Advance one fixed step using each ship's [Ship.controls]. */
    fun step() {
        val dt = cfg.dt
        events.clear()
        time += dt
        if (outcome != Outcome.PLAYING) overTime += dt
        stepShip(human, dt)
        stepShip(alien, dt)
        for (shot in shots) if (shot.active) stepShot(shot, dt)
        if (human.alive && alien.alive) ram()
        if (outcome == Outcome.PLAYING) {
            outcome = when {
                !human.alive && !alien.alive -> Outcome.DRAW
                !human.alive -> Outcome.ALIEN_WINS
                !alien.alive -> Outcome.HUMAN_WINS
                else -> Outcome.PLAYING
            }
        }
    }

    private fun stepShip(s: Ship, dt: Double) {
        if (!s.alive) return
        val c = s.controls
        s.heading += c.turn * cfg.turnRate * dt
        if (s.heading > PI) s.heading -= 2 * PI else if (s.heading < -PI) s.heading += 2 * PI
        s.thrusting = c.thrust
        val tx = if (c.thrust) cos(s.heading) * cfg.thrust else 0.0
        val ty = if (c.thrust) sin(s.heading) * cfg.thrust else 0.0
        physics.step(s, dt, tx, ty)
        s.cooldown = (s.cooldown - dt).coerceAtLeast(0.0)
        s.energy = (s.energy + cfg.energyRecharge * dt).coerceAtMost(cfg.energyMax)
        s.sinceReady += dt
        if (s.overheated && s.energy >= cfg.energyMax) {
            s.overheated = false
            s.sinceReady = 0.0
            events.add(EventType.READY, s.side, s.x, s.y)
        }
        s.ramTimer = (s.ramTimer - dt).coerceAtLeast(0.0)
        s.sinceHit += dt
        if (c.fire && s.cooldown == 0.0 && outcome == Outcome.PLAYING) fire(s)
        // Touching any planet's surface is a crash
        if (physics.planetAt(s.x, s.y, cfg.shipRadius * 0.5) >= 0) {
            s.hull = 0
            s.alive = false
            events.add(EventType.DEATH, s.side, s.x, s.y)
        }
    }

    /** True if [s] has the energy for a shot and isn't locked out (the cooldown is checked separately). */
    fun canAfford(s: Ship) = !s.overheated && s.energy >= cfg.shotEnergy - 1e-9

    /** True if firing now would leave [s] locked out (its last shot before the bar must refill). */
    fun lastShot(s: Ship) = canAfford(s) && s.energy - cfg.shotEnergy < cfg.shotEnergy - 1e-9

    /**
     * Spawns a shot at the nose with the ship's velocity plus the muzzle speed and pays its energy. Returns
     * false if the ship is locked out, short of energy, or all its shot slots are busy.
     */
    fun fire(s: Ship): Boolean {
        if (!canAfford(s)) return false
        var live = 0
        var free: Shot? = null
        for (shot in shots) {
            if (shot.active) { if (shot.owner == s.side) live++ } else if (free == null) free = shot
        }
        if (live >= cfg.maxShotsPerShip || free == null) return false
        val hx = cos(s.heading)
        val hy = sin(s.heading)
        free.active = true
        free.owner = s.side
        free.life = cfg.shotLife
        free.x = s.x + hx * (cfg.shipRadius + cfg.shotRadius + 1)
        free.y = s.y + hy * (cfg.shipRadius + cfg.shotRadius + 1)
        free.vx = s.vx + hx * cfg.muzzleSpeed
        free.vy = s.vy + hy * cfg.muzzleSpeed
        physics.wrap(free)
        s.cooldown = cfg.fireCooldown
        s.energy -= cfg.shotEnergy
        if (s.energy < cfg.shotEnergy - 1e-9) s.overheated = true
        events.add(EventType.FIRE, s.side, free.x, free.y)
        return true
    }

    private fun stepShot(shot: Shot, dt: Double) {
        physics.step(shot, dt)
        shot.life -= dt
        if (shot.life <= 0) {
            shot.active = false
            return
        }
        if (physics.planetAt(shot.x, shot.y) >= 0) {
            shot.active = false
            events.add(EventType.ABSORBED, shot.owner, shot.x, shot.y)
            return
        }
        val target = if (shot.owner == Side.HUMAN) alien else human
        if (!target.alive) return
        val dx = physics.wrapDx(shot.x, target.x)
        val dy = physics.wrapDy(shot.y, target.y)
        val r = cfg.shipRadius + cfg.shotRadius
        if (dx * dx + dy * dy < r * r) {
            shot.active = false
            damage(target, cfg.shotDamage)
        }
    }

    private fun ram() {
        val dx = physics.wrapDx(human.x, alien.x)
        val dy = physics.wrapDy(human.y, alien.y)
        val r = cfg.shipRadius * 2
        val d2 = dx * dx + dy * dy
        if (d2 >= r * r || d2 == 0.0) return
        // Equal masses: swap the velocity components along the line of centres (elastic bounce)
        val d = kotlin.math.sqrt(d2)
        val nx = dx / d
        val ny = dy / d
        val rel = (alien.vx - human.vx) * nx + (alien.vy - human.vy) * ny
        if (rel < 0) {
            human.vx += rel * nx; human.vy += rel * ny
            alien.vx -= rel * nx; alien.vy -= rel * ny
        }
        if (human.ramTimer == 0.0 && alien.ramTimer == 0.0) {
            events.add(EventType.RAM, Side.HUMAN, human.x + dx / 2, human.y + dy / 2)
            damage(human, cfg.ramDamage)
            damage(alien, cfg.ramDamage)
            human.ramTimer = cfg.ramCooldown
            alien.ramTimer = cfg.ramCooldown
        }
    }

    private fun damage(s: Ship, amount: Int) {
        if (outcome != Outcome.PLAYING) return
        s.hull = (s.hull - amount).coerceAtLeast(0)
        s.sinceHit = 0.0
        events.add(EventType.HIT, s.side, s.x, s.y)
        if (s.hull == 0) {
            s.alive = false
            events.add(EventType.DEATH, s.side, s.x, s.y)
        }
    }
}
