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
    /** Heavy-weapon shots used this round (see [Config.ammoOf]); reset with the round, never regenerates. */
    var ammoUsed = 0
    /** Fire button state last step, and a pending one-shot trigger (ammo weapons). */
    var fireWasDown = false
    var trigger = false
    /** Locked out: ran dry, can't fire until [energy] is full again. */
    var overheated = false
    /** Seconds since the blaster came back from a lockout (for the HUD's "ready" flash). */
    var sinceReady = 99.0
    var ramTimer = 0.0
    var thrusting = false
    /** The weapon locked in for this round (set before [Match.reset]; reset keeps it). */
    var weapon = WeaponKind.BOLT
    /** Seconds left gummed by glue (thrust weakened). */
    var gummed = 0.0
    /** Last beam fired (for drawing): seconds left on screen, start point, heading and length. */
    var beamShow = 0.0
    var beamX = 0.0
    var beamY = 0.0
    var beamHeading = 0.0
    var beamLength = 0.0
    /** Seconds since the last burst (for drawing the ring). */
    var sinceBurst = 99.0
    /** Seconds since the last hit taken (for the hit flash). */
    var sinceHit = 99.0
    val controls = Controls()
}

/** A projectile: a classic bolt, a glue blob or a seeker. */
class Shot : Body() {
    var active = false
    var owner = Side.HUMAN
    var life = 0.0
    var kind = WeaponKind.BOLT
    /** Seekers fly nose-first; this is their nose direction (rad). */
    var heading = 0.0
}

/** Opacity 0..1 for a shot with [life] seconds left: 1 until the last [Config.shotFadeFraction] of its life, then a linear fade. */
fun shotAlpha(life: Double, cfg: Config): Double = shotAlpha(life, cfg.shotLife, cfg)

/** Opacity of a projectile of [kind]'s life (bolts, glue and seekers all fade out at the end). */
fun shotAlpha(s: Shot, cfg: Config): Double = shotAlpha(s.life, cfg.projectileLife(s.kind), cfg)

fun shotAlpha(life: Double, total: Double, cfg: Config): Double {
    val fade = total * cfg.shotFadeFraction
    if (fade <= 0.0) return if (life > 0.0) 1.0 else 0.0
    return (life / fade).coerceIn(0.0, 1.0)
}

/** One duel in one [arena]: two ships, their shots, the rules and the outcome. Fixed-step and allocation-free. */
class Match(val cfg: Config = Config(), val arena: Arena = Arena.classic(cfg)) {
    val physics = Physics(cfg, arena)
    val human = Ship(Side.HUMAN)
    val alien = Ship(Side.ALIEN)
    val shots = Array(2 * maxOf(cfg.maxShotsPerShip, cfg.weapons.glueMaxLive, cfg.weapons.seekerMaxLive)) { Shot() }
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
        s.ammoUsed = 0
        s.fireWasDown = false
        s.trigger = false
        s.overheated = false
        s.sinceReady = 99.0
        s.ramTimer = 0.0
        s.thrusting = false
        s.gummed = 0.0
        s.beamShow = 0.0
        s.sinceBurst = 99.0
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
        val power = if (s.gummed > 0) cfg.thrust * cfg.weapons.gumThrust else cfg.thrust
        val tx = if (c.thrust) cos(s.heading) * power else 0.0
        val ty = if (c.thrust) sin(s.heading) * power else 0.0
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
        s.gummed = (s.gummed - dt).coerceAtLeast(0.0)
        s.beamShow = (s.beamShow - dt).coerceAtLeast(0.0)
        s.sinceBurst += dt
        // Ammo weapons are one shot per press (holding must not empty a fixed clip); a press made during the
        // short pause between shots is remembered and fires when the pause ends
        val want = if (cfg.usesAmmo(s.weapon)) {
            if (c.fire && !s.fireWasDown) s.trigger = true
            if (!c.fire) s.trigger = false
            s.trigger
        } else c.fire
        s.fireWasDown = c.fire
        if (want && s.cooldown == 0.0 && outcome == Outcome.PLAYING) { fire(s); s.trigger = false }
        // Touching any planet's surface is a crash
        if (physics.planetAt(s.x, s.y, cfg.shipRadius * 0.5) >= 0) {
            s.hull = 0
            s.alive = false
            events.add(EventType.DEATH, s.side, s.x, s.y)
        }
    }

    /** Heavy-weapon shots [s] has left this round (0 for energy weapons). */
    fun ammoLeft(s: Ship) = (cfg.ammoOf(s.weapon) - s.ammoUsed).coerceAtLeast(0)

    /**
     * True if [s] can pay for a shot (the cooldown is checked separately): ammo weapons need a round left;
     * energy weapons need the energy and no lockout.
     */
    fun canAfford(s: Ship) =
        if (cfg.usesAmmo(s.weapon)) ammoLeft(s) > 0
        else !s.overheated && s.energy >= cfg.energyCost(s.weapon) - 1e-9

    /** True if firing now would leave [s] locked out (energy weapons) or empty (ammo weapons). */
    fun lastShot(s: Ship): Boolean {
        if (cfg.usesAmmo(s.weapon)) return ammoLeft(s) == 1
        val cost = cfg.energyCost(s.weapon)
        return canAfford(s) && s.energy - cost < cost - 1e-9
    }

    /**
     * Uses [s]'s weapon (bolt/glue/seeker: a projectile from the nose; beam and burst: instant) and pays its
     * energy. Returns false if the ship is locked out, short of energy, or all its projectile slots are busy.
     */
    /** Projectiles [s] has in flight. */
    fun liveShots(s: Ship): Int = shots.count { it.active && it.owner == s.side }

    /**
     * True if pressing fire now would do nothing until something clears: locked out, short of energy, or every
     * projectile slot busy. The short pause between shots doesn't count: a held button fires as soon as it ends.
     */
    fun fireBlocked(s: Ship): Boolean = !canAfford(s) ||
        (s.weapon != WeaponKind.BEAM && s.weapon != WeaponKind.BURST && liveShots(s) >= cfg.maxLive(s.weapon))

    fun fire(s: Ship): Boolean {
        if (!canAfford(s)) return false
        val ok = when (s.weapon) {
            WeaponKind.BEAM -> { beam(s); true }
            WeaponKind.BURST -> { burst(s); true }
            else -> launch(s)
        }
        if (!ok) return false
        s.cooldown = cfg.cooldownOf(s.weapon)
        if (cfg.usesAmmo(s.weapon)) { s.ammoUsed++; return true }
        val cost = cfg.energyCost(s.weapon)
        s.energy -= cost
        if (s.energy < cost - 1e-9) s.overheated = true
        return true
    }

    private fun launch(s: Ship): Boolean {
        val k = s.weapon
        var live = 0
        var free: Shot? = null
        for (shot in shots) {
            if (shot.active) { if (shot.owner == s.side) live++ } else if (free == null) free = shot
        }
        if (live >= cfg.maxLive(k) || free == null) return false
        val hx = cos(s.heading)
        val hy = sin(s.heading)
        val speed = cfg.projectileSpeed(k)
        val muzzle = cfg.shipRadius + cfg.projectileRadius(k) + 1
        free.active = true
        free.owner = s.side
        free.kind = k
        free.heading = s.heading
        free.life = cfg.projectileLife(k)
        free.x = s.x + hx * muzzle
        free.y = s.y + hy * muzzle
        free.vx = s.vx + hx * speed
        free.vy = s.vy + hy * speed
        physics.wrap(free)
        physics.prime(free)
        events.add(EventType.FIRE, s.side, free.x, free.y)
        return true
    }

    /**
     * How far a beam from [s] along [heading] reaches before a planet stops it (at most the beam range),
     * marching along the line in small steps. Pure query, also used by the CPU.
     */
    fun beamReach(s: Ship, heading: Double): Double {
        val hx = cos(heading)
        val hy = sin(heading)
        val start = cfg.shipRadius + 1
        var d = start
        val step = 6.0
        while (d < cfg.weapons.beamRange) {
            if (physics.planetAt(s.x + hx * d, s.y + hy * d) >= 0) return d
            d += step
        }
        return cfg.weapons.beamRange
    }

    /** Distance along a ray from (ox, oy) heading (hx, hy) to its closest approach to (px, py), and that miss. */
    private fun along(ox: Double, oy: Double, hx: Double, hy: Double, px: Double, py: Double, out: DoubleArray) {
        val dx = physics.wrapDx(ox, px)
        val dy = physics.wrapDy(oy, py)
        val t = dx * hx + dy * hy
        out[0] = t
        out[1] = kotlin.math.abs(dx * hy - dy * hx)
    }
    private val rayTmp = DoubleArray(2)

    private fun beam(s: Ship) {
        val w = cfg.weapons
        val hx = cos(s.heading)
        val hy = sin(s.heading)
        var reach = beamReach(s, s.heading)
        // Burns through every enemy seeker on the way
        for (shot in shots) {
            if (!shot.active || shot.owner == s.side || shot.kind != WeaponKind.SEEKER) continue
            along(s.x, s.y, hx, hy, shot.x, shot.y, rayTmp)
            if (rayTmp[0] > 0 && rayTmp[0] < reach && rayTmp[1] < w.seekerRadius + 6) {
                shot.active = false
                events.add(EventType.ABSORBED, shot.owner, shot.x, shot.y)
            }
        }
        // Stops at the foe's hull
        val foe = foeOf(s)
        if (foe.alive) {
            along(s.x, s.y, hx, hy, foe.x, foe.y, rayTmp)
            if (rayTmp[0] > 0 && rayTmp[1] < cfg.shipRadius && rayTmp[0] - cfg.shipRadius < reach) {
                reach = maxOf(cfg.shipRadius + 1, rayTmp[0] - kotlin.math.sqrt(cfg.shipRadius * cfg.shipRadius - rayTmp[1] * rayTmp[1]))
                damage(foe, w.beamDamage)
            }
        }
        s.beamShow = w.beamShow
        s.beamX = s.x; s.beamY = s.y; s.beamHeading = s.heading; s.beamLength = reach
        events.add(EventType.FIRE, s.side, s.x + hx * cfg.shipRadius, s.y + hy * cfg.shipRadius)
    }

    private fun burst(s: Ship) {
        val w = cfg.weapons
        val r = w.burstRadius
        // Pops enemy glue (and bolts), flings enemy seekers away (they turn back by themselves)
        for (shot in shots) {
            if (!shot.active || shot.owner == s.side) continue
            val dx = physics.wrapDx(s.x, shot.x)
            val dy = physics.wrapDy(s.y, shot.y)
            val d = kotlin.math.sqrt(dx * dx + dy * dy)
            if (d > r) continue
            if (shot.kind == WeaponKind.SEEKER) {
                val nx = if (d > 1e-6) dx / d else 1.0
                val ny = if (d > 1e-6) dy / d else 0.0
                shot.vx = nx * w.burstPush; shot.vy = ny * w.burstPush
                shot.heading = kotlin.math.atan2(ny, nx)
            } else {
                shot.active = false
                events.add(EventType.ABSORBED, shot.owner, shot.x, shot.y)
            }
        }
        // Damages and shoves a foe inside the ring
        val foe = foeOf(s)
        if (foe.alive) {
            val dx = physics.wrapDx(s.x, foe.x)
            val dy = physics.wrapDy(s.y, foe.y)
            val d = kotlin.math.sqrt(dx * dx + dy * dy)
            if (d < r + cfg.shipRadius) {
                val nx = if (d > 1e-6) dx / d else 1.0
                val ny = if (d > 1e-6) dy / d else 0.0
                val outward = foe.vx * nx + foe.vy * ny
                if (outward < w.burstPush) { foe.vx += (w.burstPush - outward) * nx; foe.vy += (w.burstPush - outward) * ny }
                damage(foe, w.burstDamage)
            }
        }
        s.sinceBurst = 0.0
        events.add(EventType.FIRE, s.side, s.x, s.y)
    }

    private fun stepShot(shot: Shot, dt: Double) {
        if (shot.kind == WeaponKind.SEEKER) stepSeeker(shot, dt) else physics.step(shot, dt)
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
        val r = cfg.shipRadius + cfg.projectileRadius(shot.kind)
        if (dx * dx + dy * dy < r * r) {
            shot.active = false
            if (shot.kind == WeaponKind.GLUE) target.gummed = cfg.weapons.gumTime
            damage(target, cfg.damageOf(shot.kind))
        }
    }

    /** A seeker: its nose swings towards the foe at a limited rate, its engine pushes along the nose, gravity bends it. */
    private fun stepSeeker(m: Shot, dt: Double) {
        val w = cfg.weapons
        val target = if (m.owner == Side.HUMAN) alien else human
        if (target.alive) {
            val want = kotlin.math.atan2(physics.wrapDy(m.y, target.y), physics.wrapDx(m.x, target.x))
            var diff = want - m.heading
            while (diff > PI) diff -= 2 * PI
            while (diff < -PI) diff += 2 * PI
            val maxTurn = w.seekerTurn * dt
            m.heading += diff.coerceIn(-maxTurn, maxTurn)
        }
        // Pointing well off its course (it overshot or got flung): it throttles back and brakes to turn tighter,
        // instead of circling the target forever
        val vx0 = m.vx
        val vy0 = m.vy
        val heading = kotlin.math.atan2(vy0, vx0)
        var off = m.heading - heading
        while (off > PI) off -= 2 * PI
        while (off < -PI) off += 2 * PI
        val turning = kotlin.math.abs(off) > w.seekerBrakeAngle
        val accel = if (turning) 0.0 else w.seekerAccel
        physics.step(m, dt, cos(m.heading) * accel, sin(m.heading) * accel)
        var v = kotlin.math.sqrt(m.vx * m.vx + m.vy * m.vy)
        if (turning && v > w.seekerLaunch) {
            val slower = maxOf(w.seekerLaunch, v - w.seekerAccel * dt)
            m.vx *= slower / v; m.vy *= slower / v; v = slower
        }
        if (v > w.seekerMaxSpeed) { m.vx *= w.seekerMaxSpeed / v; m.vy *= w.seekerMaxSpeed / v; v = w.seekerMaxSpeed }
        // Its flight path follows the nose (a missile, not a sled): blend the velocity direction towards it
        if (v > 1e-6) {
            val k = (w.seekerGrip * dt).coerceAtMost(1.0)
            val nx = cos(m.heading) * v
            val ny = sin(m.heading) * v
            m.vx += (nx - m.vx) * k; m.vy += (ny - m.vy) * k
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
