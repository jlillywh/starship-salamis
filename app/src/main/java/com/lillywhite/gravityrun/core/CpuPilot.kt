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
    /** Danger distance from the star's centre, as a multiple of the kill radius. */
    val caution: Double,
    /** Aim noise (radians, +/-) added to each decision. */
    val aimNoise: Double,
) {
    CADET(0.35, 0.20, 0.9, 2.2, 0.25),
    PILOT(0.15, 0.10, 1.4, 2.6, 0.08),
    ACE(0.05, 0.05, 1.8, 2.8, 0.02),
}

enum class AiMode { EVADE, ATTACK, CRUISE }

/**
 * The CPU pilot: a small rule-based brain. [decide] is deterministic for a given seed and state.
 * Priorities: 1 survive (don't fall into the star), 2 aim with lead and fire, 3 keep orbital speed.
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
        c.fire = wantFire && abs(err) < level.fireTolerance && me.cooldown == 0.0
    }

    /** The decision itself: sets mode, target heading, thrust and fire wishes. */
    fun decide(match: Match, me: Ship, foe: Ship) {
        val cfg = match.cfg
        val ph = match.physics
        val rx = me.x - cfg.cx
        val ry = me.y - cfg.cy
        val r = sqrt(rx * rx + ry * ry).coerceAtLeast(1e-6)
        val outX = rx / r
        val outY = ry / r
        // Prograde direction around the star (same sense as the current angular momentum)
        val lz = rx * me.vy - ry * me.vx
        val sense = if (lz >= 0) 1.0 else -1.0
        val proX = -outY * sense
        val proY = outX * sense

        // 1. Survive: coast a probe along our path and see how close to the star it gets
        if (minStarDistance(ph, me, level.lookAhead) < cfg.starKillRadius * level.caution) {
            mode = AiMode.EVADE
            targetHeading = atan2(outY * 0.8 + proY, outX * 0.8 + proX)
            wantThrust = true
            wantFire = false
            return
        }

        // 2. Attack: lead the target in our own frame (shots inherit our velocity)
        if (foe.alive) {
            val dx = ph.wrapDx(me.x, foe.x)
            val dy = ph.wrapDy(me.y, foe.y)
            val dvx = foe.vx - me.vx
            val dvy = foe.vy - me.vy
            val t = interceptTime(dx, dy, dvx, dvy, cfg.muzzleSpeed)
            val range = cfg.muzzleSpeed * cfg.shotLife * 0.6
            if (t != null && t * cfg.muzzleSpeed < range) {
                mode = AiMode.ATTACK
                val noise = (rng.nextDouble() * 2 - 1) * level.aimNoise
                targetHeading = normalize(atan2(dy + dvy * t, dx + dvx * t) + noise)
                wantFire = true
                // Keep enough speed for a stable orbit while attacking
                wantThrust = speedOf(me) < ph.circularSpeed(r) * 0.75
                return
            }
        }

        // 3. Cruise: hold a healthy orbit and close in
        mode = AiMode.CRUISE
        wantFire = false
        val vc = ph.circularSpeed(r)
        val radialV = me.vx * outX + me.vy * outY
        targetHeading = if (radialV < -vc * 0.3) atan2(outY + proY, outX + proX) else atan2(proY, proX)
        wantThrust = speedOf(me) < vc * 0.95 || radialV < -vc * 0.3
    }

    /** Closest approach to the star's centre over the next [horizon] s, coasting (no thrust). */
    fun minStarDistance(ph: Physics, s: Ship, horizon: Double): Double {
        probe.x = s.x; probe.y = s.y; probe.vx = s.vx; probe.vy = s.vy
        ph.prime(probe)
        val dt = 1.0 / 30.0
        var best = ph.distToStar(probe.x, probe.y)
        var t = 0.0
        while (t < horizon) {
            ph.step(probe, dt)
            val d = ph.distToStar(probe.x, probe.y)
            if (d < best) best = d
            t += dt
        }
        return best
    }

    companion object {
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
