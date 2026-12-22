package com.lillywhite.gravityrun.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** The CPU's skill levels: same rules, different reaction time, aim and caution. */
enum class AiLevel(
    /** Seconds between fresh decisions (the pilot's reaction time). */
    val thinkInterval: Double,
    /** Fires only when the nose is within this many radians of the aim point. */
    val fireTolerance: Double,
    /** How far ahead (seconds) it checks its own path for the star. */
    val lookAhead: Double,
    /** Danger: its coasting path passes closer than this to any planet's surface (world units). */
    val caution: Double,
    /** Aim noise (radians, +/-) added to each decision. */
    val aimNoise: Double,
    /** Simulates its shot first and holds fire if a planet is in the way. */
    val checksLineOfFire: Boolean,
    /** Searches nearby headings for a shot that curves around planets onto the target. */
    val bendsShots: Boolean,
    /** Manages weapon energy: the shot that would lock it out needs a much tighter aim. */
    val managesEnergy: Boolean,
) {
    CADET(0.35, 0.20, 1.2, 48.0, 0.25, checksLineOfFire = false, bendsShots = false, managesEnergy = false),
    PILOT(0.15, 0.10, 1.4, 64.0, 0.08, checksLineOfFire = true, bendsShots = false, managesEnergy = true),
    ACE(0.05, 0.05, 1.8, 72.0, 0.02, checksLineOfFire = true, bendsShots = true, managesEnergy = true),
}

enum class AiMode { EVADE, ATTACK, HUNT, CRUISE }

/**
 * The CPU pilot: a small rule-based brain. [decide] is deterministic for a given seed and state.
 * Priorities: 1 survive (don't crash into any planet), 2 aim with lead and fire (Pilot checks its line of
 * fire, Ace bends shots around planets), 3 hunt a foe that is out of range (the world is several screens
 * across), 4 keep a healthy orbit around the planet pulling hardest.
 */
class CpuPilot(val level: AiLevel = AiLevel.PILOT, seed: Long = 1L) {
    private val rng = java.util.Random(seed)
    private var thinkTimer = 0.0
    var mode = AiMode.CRUISE
        private set
    var targetHeading = 0.0
        private set
    private var wantThrust = false
    private var wantFire = false
    private val probe = Body()
    private val shotProbe = Body()
    private val foeProbe = Body()
    /** Planet index the last evade was from (-1 if none): for tests and debugging. */
    var threat = -1
        private set
    /** Predicted closest miss of the last simulated shot (world units). */
    var predictedMiss = Double.MAX_VALUE
        private set

    /** Forget past decisions (new round). */
    fun reset() { thinkTimer = 0.0; mode = AiMode.CRUISE; wantThrust = false; wantFire = false }

    /** Fill [me].controls for this step. Call once per physics step before [Match.step]. */
    fun control(match: Match, me: Ship) {
        val c = me.controls
        if (!me.alive) { c.clear(); return }
        thinkTimer -= match.cfg.dt
        if (thinkTimer <= 0) {
            decide(match, me, match.foeOf(me))
            thinkTimer = level.thinkInterval
        }
        // Between decisions: steer towards the chosen heading every step
        val err = angleDiff(targetHeading, me.heading)
        val deadband = match.cfg.turnRate * match.cfg.dt
        c.turn = if (err > deadband) 1 else if (err < -deadband) -1 else 0
        c.thrust = wantThrust && abs(err) < 0.6
        // Same weapon-energy rule as the player: nothing while locked out or short of energy; a careful pilot
        // saves the shot that would lock it out for a near-certain aim
        var tolerance = level.fireTolerance
        if (level.managesEnergy && match.lastShot(me)) tolerance *= LAST_SHOT_AIM
        c.fire = wantFire && match.canAfford(me) && abs(err) < tolerance && me.cooldown == 0.0
    }

    /** The decision itself: sets mode, target heading, thrust and fire wishes. */
    fun decide(match: Match, me: Ship, foe: Ship) {
        val cfg = match.cfg
        val ph = match.physics
        val arena = match.arena

        // 1. Survive: coast a probe along our path; if it skims a planet, climb away from that planet
        val danger = closestApproach(ph, me, level.lookAhead)
        if (danger < level.caution) {
            mode = AiMode.EVADE
            val p = arena.planets[threat]
            orbitFrame(ph, me, p)
            targetHeading = atan2(outY * 0.8 + proY, outX * 0.8 + proX)
            wantThrust = true
            wantFire = false
            return
        }
        threat = -1

        // 1b. Speed governor: slingshots and evasive burns add energy and nothing else removes it; a runaway
        // CPU ends up too fast to dodge (seen in MOON FIELD with 1.5 s shots). Brake retrograde when too fast.
        run {
            val home = ph.dominantPlanet(me.x, me.y)
            val r = orbitFrame(ph, me, arena.planets[home])
            val v = speedOf(me)
            if (v > maxOf(MAX_SPEED, ph.circularSpeed(r, home) * MAX_SPEED_ORBITS)) {
                mode = AiMode.CRUISE
                targetHeading = atan2(-me.vy, -me.vx)
                wantThrust = true
                wantFire = false
                return
            }
        }

        // 2. Attack: lead the target in our own frame (shots inherit our velocity)
        if (foe.alive) {
            val dx = ph.wrapDx(me.x, foe.x)
            val dy = ph.wrapDy(me.y, foe.y)
            val dvx = foe.vx - me.vx
            val dvy = foe.vy - me.vy
            val t = interceptTime(dx, dy, dvx, dvy, cfg.muzzleSpeed)
            val range = cfg.muzzleSpeed * cfg.shotLife * ATTACK_REACH
            if (t != null && t * cfg.muzzleSpeed < range) {
                mode = AiMode.ATTACK
                var aim = atan2(dy + dvy * t, dx + dvx * t)
                wantFire = true
                if (level.bendsShots) {
                    aim = bestBentShot(match, me, foe, aim)
                    wantFire = predictedMiss < (cfg.shipRadius + cfg.shotRadius) * 1.5
                } else if (level.checksLineOfFire) {
                    predictedMiss = simulateShot(match, me, foe, aim)
                    wantFire = predictedMiss != BLOCKED
                }
                val noise = (rng.nextDouble() * 2 - 1) * level.aimNoise
                targetHeading = normalize(aim + noise)
                // Keep enough speed for a stable orbit while attacking, but never thrust down into a planet:
                // only when the aim doesn't point inward at the planet we're orbiting
                val home = ph.dominantPlanet(me.x, me.y)
                val r = orbitFrame(ph, me, arena.planets[home])
                val inward = -(kotlin.math.cos(aim) * outX + kotlin.math.sin(aim) * outY)
                wantThrust = speedOf(me) < ph.circularSpeed(r, home) * 0.75 && inward < 0.3
                return
            }
        }

        // 3. Hunt: the foe is out of range (maybe screens away): fly towards it at a steady speed, steering the
        // velocity (not just the nose) so gravity and old momentum get cancelled out
        if (foe.alive) {
            val dx = ph.wrapDx(me.x, foe.x)
            val dy = ph.wrapDy(me.y, foe.y)
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6)
            mode = AiMode.HUNT
            wantFire = false
            val ex = dx / d * HUNT_SPEED - me.vx
            val ey = dy / d * HUNT_SPEED - me.vy
            if (sqrt(ex * ex + ey * ey) > HUNT_SLACK) {
                targetHeading = atan2(ey, ex)
                wantThrust = true
            } else {
                targetHeading = atan2(dy, dx)
                wantThrust = false
            }
            return
        }

        // 4. Cruise: hold a healthy orbit around whichever planet pulls hardest here
        mode = AiMode.CRUISE
        wantFire = false
        val home = ph.dominantPlanet(me.x, me.y)
        val r = orbitFrame(ph, me, arena.planets[home])
        val vc = ph.circularSpeed(r, home)
        val radialV = me.vx * outX + me.vy * outY
        targetHeading = if (radialV < -vc * 0.3) atan2(outY + proY, outX + proX) else atan2(proY, proX)
        wantThrust = speedOf(me) < vc * 0.95 || radialV < -vc * 0.3
    }

    // Orbit frame around one planet (set by [orbitFrame]): outward and prograde unit vectors
    private var outX = 0.0
    private var outY = 0.0
    private var proX = 0.0
    private var proY = 0.0

    /** Sets the outward/prograde directions of [me] around [p]; returns the distance to its centre. */
    private fun orbitFrame(ph: Physics, me: Ship, p: Planet): Double {
        val rx = ph.wrapDx(p.x, me.x)
        val ry = ph.wrapDy(p.y, me.y)
        val r = sqrt(rx * rx + ry * ry).coerceAtLeast(1e-6)
        outX = rx / r; outY = ry / r
        // Prograde: the same sense as the current angular momentum around this planet
        val sense = if (rx * me.vy - ry * me.vx >= 0) 1.0 else -1.0
        proX = -outY * sense; proY = outX * sense
        return r
    }

    /**
     * Closest approach to any planet's surface over the next [horizon] s, coasting (no thrust).
     * Sets [threat] to that planet.
     */
    fun closestApproach(ph: Physics, s: Ship, horizon: Double): Double {
        probe.x = s.x; probe.y = s.y; probe.vx = s.vx; probe.vy = s.vy
        ph.prime(probe)
        val dt = 1.0 / 30.0
        var best = Double.MAX_VALUE
        var t = 0.0
        while (true) {
            for (i in ph.arena.planets.indices) {
                val c = ph.distTo(i, probe.x, probe.y) - ph.arena.planets[i].radius
                if (c < best) { best = c; threat = i }
            }
            if (t >= horizon) break
            ph.step(probe, dt)
            t += dt
        }
        return best
    }

    /**
     * Fires a pretend shot at [heading] and lets it and the foe coast under gravity. Returns the closest
     * miss distance, or [BLOCKED] if a planet swallows the shot before it gets near the foe.
     */
    fun simulateShot(match: Match, me: Ship, foe: Ship, heading: Double): Double {
        val cfg = match.cfg
        val ph = match.physics
        val hx = kotlin.math.cos(heading)
        val hy = kotlin.math.sin(heading)
        val muzzle = cfg.shipRadius + cfg.shotRadius + 1
        shotProbe.x = me.x + hx * muzzle; shotProbe.y = me.y + hy * muzzle
        shotProbe.vx = me.vx + hx * cfg.muzzleSpeed; shotProbe.vy = me.vy + hy * cfg.muzzleSpeed
        ph.wrap(shotProbe)
        foeProbe.x = foe.x; foeProbe.y = foe.y; foeProbe.vx = foe.vx; foeProbe.vy = foe.vy
        ph.prime(foeProbe)
        val dt = 1.0 / 30.0
        var best = Double.MAX_VALUE
        var t = 0.0
        while (t < cfg.shotLife) {
            ph.step(shotProbe, dt)
            ph.step(foeProbe, dt)
            t += dt
            val dx = ph.wrapDx(shotProbe.x, foeProbe.x)
            val dy = ph.wrapDy(shotProbe.y, foeProbe.y)
            val d = sqrt(dx * dx + dy * dy)
            if (d < best) best = d
            if (ph.planetAt(shotProbe.x, shotProbe.y) >= 0) {
                // Swallowed: only blocked if it never got close to the foe first
                return if (best < (cfg.shipRadius + cfg.shotRadius) * 1.5) best else BLOCKED
            }
            // Getting further away for a while: the closest pass is behind us
            if (d > best + 200) break
        }
        return best
    }

    /** Ace: tries headings around the straight lead and keeps the shot predicted to pass closest. */
    private fun bestBentShot(match: Match, me: Ship, foe: Ship, lead: Double): Double {
        var bestH = lead
        var bestMiss = simulateShot(match, me, foe, lead)
        for (k in 1..BEND_STEPS) {
            for (sign in intArrayOf(-1, 1)) {
                val h = lead + sign * k * BEND_SPAN / BEND_STEPS
                val miss = simulateShot(match, me, foe, h)
                if (miss < bestMiss) { bestMiss = miss; bestH = h }
            }
        }
        // Refine around the best coarse heading: ternary search on the miss distance
        val step = BEND_SPAN / BEND_STEPS
        var lo = bestH - step
        var hi = bestH + step
        repeat(REFINE_ITERATIONS) {
            val m1 = lo + (hi - lo) / 3
            val m2 = hi - (hi - lo) / 3
            if (simulateShot(match, me, foe, m1) < simulateShot(match, me, foe, m2)) hi = m2 else lo = m1
        }
        val h = (lo + hi) / 2
        val miss = simulateShot(match, me, foe, h)
        if (miss < bestMiss) { bestMiss = miss; bestH = h }
        predictedMiss = bestMiss
        return bestH
    }

    companion object {
        /** [simulateShot] result when a planet is in the way. */
        const val BLOCKED = Double.MAX_VALUE
        /** Attack only targets within this fraction of a shot's straight-line reach (muzzleSpeed * shotLife). */
        const val ATTACK_REACH = 0.85
        /** Speed governor: brake when faster than this (u/s, below the 420 muzzle speed) ... */
        const val MAX_SPEED = 380.0
        /** ... or than this many times the local circular-orbit speed, whichever is higher. */
        const val MAX_SPEED_ORBITS = 1.6
        /** Hunt: cruising speed towards a far-away foe (u/s, under [MAX_SPEED]) and the velocity error it accepts. */
        const val HUNT_SPEED = 300.0
        const val HUNT_SLACK = 40.0
        /** Energy-managing levels fire the shot that would lock them out only within this fraction of their aim tolerance. */
        const val LAST_SHOT_AIM = 0.5
        /** Ace's bent-shot search: headings up to +/- BEND_SPAN rad around the lead, in BEND_STEPS steps per side. */
        const val BEND_SPAN = 0.6
        const val BEND_STEPS = 6
        /** Ternary-search rounds refining the best coarse heading (each narrows the window to 2/3). */
        const val REFINE_ITERATIONS = 10

        /** Smallest t > 0 with |d + v t| = s t (straight-line lead), or null if the target can't be caught. */
        fun interceptTime(dx: Double, dy: Double, vx: Double, vy: Double, s: Double): Double? {
            val a = vx * vx + vy * vy - s * s
            val b = 2 * (dx * vx + dy * vy)
            val c = dx * dx + dy * dy
            if (abs(a) < 1e-9) return if (b < 0) -c / b else null
            val disc = b * b - 4 * a * c
            if (disc < 0) return null
            val sq = sqrt(disc)
            val t1 = (-b - sq) / (2 * a)
            val t2 = (-b + sq) / (2 * a)
            val lo = minOf(t1, t2)
            val hi = maxOf(t1, t2)
            return if (lo > 0) lo else if (hi > 0) hi else null
        }

        fun normalize(a: Double): Double {
            var x = a
            while (x > PI) x -= 2 * PI
            while (x < -PI) x += 2 * PI
            return x
        }

        /** Signed shortest turn from [from] to [to], in (-PI, PI]. */
        fun angleDiff(to: Double, from: Double) = normalize(to - from)

        fun speedOf(b: Body) = sqrt(b.vx * b.vx + b.vy * b.vy)

    }
}
