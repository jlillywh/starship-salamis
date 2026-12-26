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
    /** FIRE: the fuse missile (hold to fly it, let go to detonate), or the old auto-fire blaster if [Config.primary] is BOLT. */
    var fire = false
    /** SPECIAL: the weapon picked for the round (fixed clip, one shot per press). */
    var special = false

    fun clear() { turn = 0; thrust = false; fire = false; special = false }
    fun set(other: Controls) { turn = other.turn; thrust = other.thrust; fire = other.fire; special = other.special }
}

class Ship(val side: Side) : Body() {
    /** This ship's performance (thrust, turn, hull, blaster); set by its [type] in a fleet battle. */
    var profile = ShipProfile(thrust = 220.0, turnRate = 3.6, hull = 5, recharge = 0.28, blasterPause = 0.4)
    /** Fleet battles: the ship type flying this bout (null in a bare duel). */
    var type: ShipType? = null
    /** FIRE's ammunition: the type's own (CEO f3fff019), or the bare duel's [Config.defaultAmmo]. */
    var ammo = Ammo("bolt", WeaponKind.BOLT, 420.0, 1.5, 5.0, 1, 0.22, 4)

    /** Flies [t]: its profile, special and main ammunition. */
    fun fly(t: ShipType) { type = t; profile = t.profile; weapon = t.special; ammo = t.ammo }
    /** Radians; 0 = +x, increasing towards +y (screen-down, so clockwise on screen). */
    var heading = 0.0
    var hull = 0
    var alive = true
    var cooldown = 0.0
    /** Weapon energy, 0..[Config.energyMax]. */
    var energy = 0.0
    /** Heavy-weapon shots used this round (see [Config.ammoOf]); reset with the round, never regenerates. */
    var ammoUsed = 0
    /** SPECIAL button state last step, and a pending one-shot trigger. */
    var specialWasDown = false
    var trigger = false
    /** FIRE button state last step (the fuse missile launches on a press and detonates on the release). */
    var fireWasDown = false
    /** A FIRE press waiting to launch the fuse missile (made during the pause between shots); cleared on release. */
    var fuseArmed = false
    /** Pause left before the special can fire again (the blaster has its own [cooldown]). */
    var specialCooldown = 0.0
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
    /** Seconds of spawn shield left (CEO 4c47a2b4): no damage while above zero. */
    var shield = 0.0
    val controls = Controls()
}

/** A projectile: a classic bolt, a glue blob or a seeker. */
class Shot : Body() {
    var active = false
    var owner = Side.HUMAN
    var life = 0.0
    var kind = WeaponKind.BOLT
    /** Set at launch from the firing weapon (a main-ammo shot carries its type's numbers, CEO f3fff019). */
    var maxLife = 0.0
    var radius = 0.0
    var damage = 1
    /** The main ammunition's look id ("needle", "bolt", "slug", "fuse"), or "" for specials. */
    var ammoId = ""
    /** Seekers fly nose-first; this is their nose direction (rad). */
    var heading = 0.0
}

/** Opacity 0..1 for a shot with [life] seconds left: 1 until the last [Config.shotFadeFraction] of its life, then a linear fade. */
fun shotAlpha(life: Double, cfg: Config): Double = shotAlpha(life, cfg.shotLife, cfg)

/** Opacity of a projectile of [kind]'s life (bolts, glue and seekers all fade out at the end). */
fun shotAlpha(s: Shot, cfg: Config): Double = shotAlpha(s.life, s.maxLife, cfg)

fun shotAlpha(life: Double, total: Double, cfg: Config): Double {
    val fade = total * cfg.shotFadeFraction
    if (fade <= 0.0) return if (life > 0.0) 1.0 else 0.0
    return (life / fade).coerceIn(0.0, 1.0)
}

/** One duel in one [arena]: two ships, their shots, the rules and the outcome. Fixed-step and allocation-free. */
class Match(val cfg: Config = Config(), val arena: Arena = Arena.classic(cfg)) {
    val physics = Physics(cfg, arena)
    val human = Ship(Side.HUMAN).also { it.profile = cfg.humanShip; it.ammo = cfg.defaultAmmo() }
    val alien = Ship(Side.ALIEN).also { it.profile = cfg.alienShip; it.ammo = cfg.defaultAmmo() }
    val shots = Array(2 * ((cfg.humanFleet + cfg.alienFleet).maxOf { it.ammo.maxLive }.coerceAtLeast(cfg.maxShotsPerShip) +
        maxOf(cfg.weapons.glueMaxLive, cfg.weapons.seekerMaxLive))) { Shot() }
    var outcome = Outcome.PLAYING
        private set
    /** Simulated seconds since the round started, and since it ended. */
    var time = 0.0
        private set
    var overTime = 0.0
        private set
    /** What happened in the last step. */
    val events = Events()

    /** Recent fuse blasts, for drawing: centre, owner, seconds since; a small ring, oldest overwritten. */
    val blastX = DoubleArray(BLASTS)
    val blastY = DoubleArray(BLASTS)
    val blastOwner = arrayOfNulls<Side>(BLASTS)
    val blastAge = DoubleArray(BLASTS)
    var blastCount = 0
        private set
    private var blastNext = 0


    init { reset() }

    fun reset() {
        outcome = Outcome.PLAYING
        time = 0.0
        overTime = 0.0
        physics.setTime(0.0) // moons back to their starting points
        place(human, arena.human)
        place(alien, arena.alien)
        for (s in shots) s.active = false
        blastCount = 0
    }


    private fun place(s: Ship, spec: SpawnSpec) {
        physics.spawn(spec, s)
        s.heading = kotlin.math.atan2(s.vy, s.vx)
        s.hull = s.profile.hull
        s.alive = true
        s.cooldown = 0.0
        s.energy = cfg.energyMax
        s.ammoUsed = 0
        s.specialWasDown = false
        s.fireWasDown = false
        s.fuseArmed = false
        s.trigger = false
        s.specialCooldown = 0.0
        s.overheated = false
        s.sinceReady = 99.0
        s.ramTimer = 0.0
        s.thrusting = false
        s.gummed = 0.0
        s.beamShow = 0.0
        s.sinceBurst = 99.0
        s.sinceHit = 99.0
        s.shield = 0.0
        s.controls.clear()
    }

    /**
     * CEO 4c47a2b4: after [reset], starts the ships at carried spots instead of the arena spawns. [first] is
     * placed first (the bout winner, where it is), then the other one, each at its spot or the nearest safe
     * spot (see [Config.carryPositions]). Ships starting close together get a short shield. Null spots keep the
     * arena spawn (still kept clear of the other ship).
     */
    fun placeCarried(first: Side, fx: Double, fy: Double, sx: Double, sy: Double) {
        val a = ship(first); val b = foeOf(a)
        carry(a, if (fx.isNaN()) a.x else fx, if (fy.isNaN()) a.y else fy, null)
        carry(b, if (sx.isNaN()) b.x else sx, if (sy.isNaN()) b.y else sy, a)
        if (shipGap(a, b) < cfg.spawnShieldRange) { a.shield = cfg.spawnShieldSeconds; b.shield = cfg.spawnShieldSeconds }
    }

    private fun shipGap(a: Body, b: Body): Double {
        val dx = physics.wrapDx(a.x, b.x); val dy = physics.wrapDy(a.y, b.y)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private val probe = Body()

    /** Moves [s] to the nearest safe spot to (x, y), in orbit of the planet pulling hardest there. */
    private fun carry(s: Ship, x: Double, y: Double, other: Ship?) {
        val cx = wrapX(x); val cy = wrapY(y)
        var r = 0.0
        while (r <= cfg.spawnSearchMax) {
            val tries = if (r == 0.0) 1 else 16
            for (k in 0 until tries) {
                val ang = 2 * Math.PI * k / tries
                val tx = wrapX(cx + kotlin.math.cos(ang) * r); val ty = wrapY(cy + kotlin.math.sin(ang) * r)
                if (safeSpawn(tx, ty, other)) { orbitAt(s, tx, ty); s.heading = kotlin.math.atan2(s.vy, s.vx); return }
            }
            r += cfg.spawnSearchStep
        }
        // nothing safe nearby: the arena spawn from reset() stays
    }

    private fun wrapX(v: Double) = v - cfg.width * kotlin.math.floor(v / cfg.width)
    private fun wrapY(v: Double) = v - cfg.height * kotlin.math.floor(v / cfg.height)

    /** Writes position (x, y) and a circular-orbit velocity about the dominant planet there into [b]. */
    private fun orbitAt(b: Body, x: Double, y: Double) {
        val i = physics.dominantPlanet(x, y)
        val a = kotlin.math.atan2(physics.wrapDy(physics.planetY(i), y), physics.wrapDx(physics.planetX(i), x))
        val v = physics.circularSpeed(physics.distTo(i, x, y), i)
        b.x = x; b.y = y
        b.vx = v * kotlin.math.sin(a); b.vy = -v * kotlin.math.cos(a) // same orbital sense as the arena spawns
        physics.prime(b)
    }

    /** A spawn at (x, y) is clear of every planet, apart from [other], and its first seconds of coasting don't crash. */
    internal fun safeSpawn(x: Double, y: Double, other: Ship?): Boolean {
        if (physics.clearance(x, y) < cfg.spawnClearance) return false
        if (other != null) {
            probe.x = x; probe.y = y
            if (shipGap(probe, other) < cfg.spawnMinSeparation) return false
        }
        orbitAt(probe, x, y)
        val steps = (cfg.spawnSafeSeconds / cfg.dt).toInt()
        for (k in 0 until steps) {
            physics.step(probe, cfg.dt)
            if (physics.planetAt(probe.x, probe.y, cfg.shipRadius) >= 0) return false
        }
        return true
    }

    /** Sets the round's clock to [t] seconds, moons included (replaying a crash report's moment). */
    fun setClock(t: Double) { time = t; physics.setTime(t) }

    fun ship(side: Side) = if (side == Side.HUMAN) human else alien
    fun foeOf(s: Ship) = if (s.side == Side.HUMAN) alien else human

    /** Advance one fixed step using each ship's [Ship.controls]. */
    fun step() {
        val dt = cfg.dt
        events.clear()
        time += dt
        physics.setTime(time) // moons move on
        for (i in 0 until blastCount) blastAge[i] += dt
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
        val prof = s.profile
        s.heading += c.turn * prof.turnRate * dt
        if (s.heading > PI) s.heading -= 2 * PI else if (s.heading < -PI) s.heading += 2 * PI
        s.thrusting = c.thrust
        val power = if (s.gummed > 0) prof.thrust * cfg.weapons.gumThrust else prof.thrust
        val tx = if (c.thrust) cos(s.heading) * power else 0.0
        val ty = if (c.thrust) sin(s.heading) * power else 0.0
        physics.step(s, dt, tx, ty)
        s.cooldown = (s.cooldown - dt).coerceAtLeast(0.0)
        s.specialCooldown = (s.specialCooldown - dt).coerceAtLeast(0.0)
        s.energy = (s.energy + prof.recharge * dt).coerceAtMost(cfg.energyMax)
        s.sinceReady += dt
        if (s.overheated && s.energy >= cfg.energyMax) {
            s.overheated = false
            s.sinceReady = 0.0
            events.add(EventType.READY, s.side, s.x, s.y)
        }
        s.ramTimer = (s.ramTimer - dt).coerceAtLeast(0.0)
        s.sinceHit += dt
        s.shield = (s.shield - dt).coerceAtLeast(0.0)
        s.gummed = (s.gummed - dt).coerceAtLeast(0.0)
        s.beamShow = (s.beamShow - dt).coerceAtLeast(0.0)
        s.sinceBurst += dt
        if (s.ammo.kind == WeaponKind.FUSE) {
            // FIRE: the fuse missile. A press launches it; releasing the button detonates it where it is
            // (a press made during the pause between shots is remembered and launches when the pause ends;
            // a missile that went off on its own needs a fresh press for the next one)
            val live = liveFuse(s)
            if (c.fire && !s.fireWasDown) s.fuseArmed = true
            if (!c.fire) s.fuseArmed = false
            if (live != null) { if (!c.fire) detonate(live) }
            else if (s.fuseArmed && s.cooldown == 0.0 && outcome == Outcome.PLAYING && fire(s)) s.fuseArmed = false
        } else {
            // FIRE: the blaster, held = auto-fire on the energy bar
            if (c.fire && s.cooldown == 0.0 && outcome == Outcome.PLAYING) fire(s)
        }
        s.fireWasDown = c.fire
        // SPECIAL: one shot per press (holding must not empty a fixed clip); a press made during the special's
        // pause is remembered and fires when the pause ends
        if (c.special && !s.specialWasDown) s.trigger = true
        if (!c.special) s.trigger = false
        s.specialWasDown = c.special
        if (s.trigger && s.specialCooldown == 0.0 && outcome == Outcome.PLAYING) { fireSpecial(s); s.trigger = false }
        // Touching any planet's surface is a crash
        if (physics.planetAt(s.x, s.y, cfg.shipRadius * 0.5) >= 0) {
            s.hull = 0
            s.alive = false
            events.add(EventType.DEATH, s.side, s.x, s.y)
        }
    }

    /** Special shots [s] has left this round (its clip never reloads; a new round refills it). */
    fun ammoLeft(s: Ship) = (cfg.ammoOf(s.weapon) - s.ammoUsed).coerceAtLeast(0)

    /** True if [s]'s blaster has the energy for a shot and isn't locked out (the cooldown is checked separately). */
    fun canAfford(s: Ship) = !s.overheated && s.energy >= s.ammo.energy - 1e-9

    /** True if firing the blaster now would leave [s] locked out (its last shot before the bar must refill). */
    fun lastShot(s: Ship): Boolean {
        val cost = s.ammo.energy
        return canAfford(s) && s.energy - cost < cost - 1e-9
    }

    /** [s]'s fuse missile in flight, if any. */
    fun liveFuse(s: Ship): Shot? {
        for (shot in shots) if (shot.active && shot.owner == s.side && shot.kind == WeaponKind.FUSE) return shot
        return null
    }

    /**
     * Detonates fuse missile [m] where it is: full [WeaponStats.fuseDamage] to a ship whose hull is inside the
     * blast's core, [WeaponStats.fuseSplashDamage] elsewhere in the blast; enemy shots in the blast are popped.
     */
    fun detonate(m: Shot) {
        if (!m.active || m.kind != WeaponKind.FUSE) return
        m.active = false
        val w = cfg.weapons
        events.add(EventType.BLAST, m.owner, m.x, m.y)
        blastX[blastNext] = m.x; blastY[blastNext] = m.y; blastOwner[blastNext] = m.owner; blastAge[blastNext] = 0.0
        blastNext = (blastNext + 1) % BLASTS
        blastCount = minOf(BLASTS, blastCount + 1)
        for (s in arrayOf(human, alien)) {
            if (!s.alive || (s.side == m.owner && !w.fuseSelfDamage)) continue
            val d = kotlin.math.hypot(physics.wrapDx(m.x, s.x), physics.wrapDy(m.y, s.y)) - cfg.shipRadius
            val dmg = blastDamage(d)
            if (dmg > 0) damage(s, dmg)
        }
        for (shot in shots) {
            if (!shot.active || shot.owner == m.owner || shot.kind == WeaponKind.SEEKER) continue
            if (kotlin.math.hypot(physics.wrapDx(m.x, shot.x), physics.wrapDy(m.y, shot.y)) < w.fuseBlastRadius) {
                shot.active = false
                events.add(EventType.ABSORBED, shot.owner, shot.x, shot.y)
            }
        }
    }

    /** Blast damage to a hull whose nearest edge is [d] from the centre (negative = the centre is inside it). */
    fun blastDamage(d: Double): Int {
        val w = cfg.weapons
        return when {
            d <= w.fuseBlastRadius * w.fuseCoreFraction -> w.fuseDamage
            d <= w.fuseBlastRadius -> w.fuseSplashDamage
            else -> 0
        }
    }

    /** Projectiles of kind [k] that [s] has in flight. */
    fun liveShots(s: Ship, k: WeaponKind): Int = shots.count { it.active && it.owner == s.side && it.kind == k }

    private fun capped(s: Ship, k: WeaponKind) =
        k != WeaponKind.BEAM && k != WeaponKind.BURST && liveShots(s, k) >= maxLiveOf(s, k)

    /** Live cap for [s]'s weapon [k]: its own main ammo's, else the special's. */
    private fun maxLiveOf(s: Ship, k: WeaponKind) = if (k == s.ammo.kind) s.ammo.maxLive else cfg.maxLive(k)

    /**
     * True if pressing FIRE now would do nothing until something clears: locked out, short of energy, or every
     * blaster bolt in flight. The short pause between shots doesn't count: a held button fires when it ends.
     */
    fun fireBlocked(s: Ship): Boolean = !canAfford(s) || capped(s, s.ammo.kind)

    /** True if pressing SPECIAL now would do nothing until something clears: the clip is empty or every special projectile is out. */
    fun specialBlocked(s: Ship): Boolean = ammoLeft(s) == 0 || capped(s, s.weapon)

    /** Fires [s]'s blaster and pays its energy. False if locked out, short of energy, or every bolt is out. */
    fun fire(s: Ship): Boolean {
        if (!canAfford(s)) return false
        val a = s.ammo
        if (!launch(s, a.kind, EventType.FIRE, a)) return false
        s.cooldown = cfg.cooldownOf(a.kind, s.profile) * a.pauseScale
        val cost = a.energy
        s.energy -= cost
        if (s.energy < cost - 1e-9) s.overheated = true
        return true
    }

    /**
     * Uses [s]'s special (glue/seeker: a projectile from the nose; beam and burst: instant) and spends one round
     * of its clip. False if the clip is empty or every special projectile is out.
     */
    fun fireSpecial(s: Ship): Boolean {
        if (ammoLeft(s) == 0) return false
        val ok = when (s.weapon) {
            WeaponKind.BEAM -> { beam(s); true }
            WeaponKind.BURST -> { burst(s); true }
            else -> launch(s, s.weapon, EventType.SPECIAL)
        }
        if (!ok) return false
        s.specialCooldown = cfg.cooldownOf(s.weapon)
        s.ammoUsed++
        return true
    }

    private fun launch(s: Ship, k: WeaponKind, event: EventType, ammo: Ammo? = null): Boolean {
        var live = 0
        var free: Shot? = null
        for (shot in shots) {
            if (shot.active) { if (shot.owner == s.side && shot.kind == k) live++ } else if (free == null) free = shot
        }
        if (live >= (ammo?.maxLive ?: cfg.maxLive(k)) || free == null) return false
        val hx = cos(s.heading)
        val hy = sin(s.heading)
        val speed = ammo?.speed ?: cfg.projectileSpeed(k)
        val radius = ammo?.radius ?: cfg.projectileRadius(k)
        val muzzle = cfg.shipRadius + radius + 1
        free.radius = radius
        free.damage = ammo?.damage ?: cfg.damageOf(k)
        free.ammoId = ammo?.id ?: ""
        free.active = true
        free.owner = s.side
        free.kind = k
        free.heading = s.heading
        free.life = ammo?.life ?: cfg.projectileLife(k)
        free.maxLife = free.life
        free.x = s.x + hx * muzzle
        free.y = s.y + hy * muzzle
        free.vx = s.vx + hx * speed
        free.vy = s.vy + hy * speed
        physics.wrap(free)
        physics.prime(free)
        events.add(event, s.side, free.x, free.y)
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
        events.add(EventType.SPECIAL, s.side, s.x + hx * cfg.shipRadius, s.y + hy * cfg.shipRadius)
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
        events.add(EventType.SPECIAL, s.side, s.x, s.y)
    }

    private fun stepShot(shot: Shot, dt: Double) {
        if (shot.kind == WeaponKind.SEEKER) stepSeeker(shot, dt) else physics.step(shot, dt)
        shot.life -= dt
        val fuse = shot.kind == WeaponKind.FUSE
        if (shot.life <= 0) {
            // A fuse missile held to the end of its flight detonates by itself
            if (fuse) detonate(shot) else shot.active = false
            return
        }
        if (physics.planetAt(shot.x, shot.y) >= 0) {
            if (fuse) { detonate(shot); return }
            shot.active = false
            events.add(EventType.ABSORBED, shot.owner, shot.x, shot.y)
            return
        }
        val target = if (shot.owner == Side.HUMAN) alien else human
        if (!target.alive) return
        val dx = physics.wrapDx(shot.x, target.x)
        val dy = physics.wrapDy(shot.y, target.y)
        val r = cfg.shipRadius + shot.radius
        if (dx * dx + dy * dy < r * r) {
            // A fuse missile that reaches a hull detonates on contact (a core hit)
            if (fuse) { detonate(shot); return }
            shot.active = false
            if (shot.kind == WeaponKind.GLUE) target.gummed = cfg.weapons.gumTime
            damage(target, shot.damage)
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
        if (outcome != Outcome.PLAYING || s.shield > 0.0) return
        s.hull = (s.hull - amount).coerceAtLeast(0)
        s.sinceHit = 0.0
        events.add(EventType.HIT, s.side, s.x, s.y)
        if (s.hull == 0) {
            s.alive = false
            events.add(EventType.DEATH, s.side, s.x, s.y)
        }
    }

    companion object {
        /** Fuse blasts remembered for drawing. */
        const val BLASTS = 8
    }
}
