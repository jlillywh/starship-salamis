package com.lillywhite.gravityrun.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Multi-body gravity. Every planet of the [arena] pulls with softened inverse-square gravity
 * (a_i = GM_i d / (|d|^2 + eps_i^2)^1.5, eps_i = [Config.softening] x radius_i), each planet's pull capped
 * at [Config.maxGravity] so tiny dense planets stay playable; the pulls add up. Offsets are wrap-aware
 * (the nearest copy of each planet on the torus). Integration is leapfrog (kick-drift-kick, symplectic),
 * so unthrusted orbits keep their energy. No allocations: bodies are mutable, acceleration lands in ax/ay.
 */
class Physics(val cfg: Config, val arena: Arena = Arena.classic(cfg)) {
    private val n = arena.planets.size
    private val px = DoubleArray(n) { arena.planets[it].x }
    private val py = DoubleArray(n) { arena.planets[it].y }
    /** Indices of the moving moons (M5); empty on a fixed layout, which then costs nothing extra. */
    private val moons = arena.planets.indices.filter { arena.planets[it].moving && cfg.moonsMove }.toIntArray()
    /** Time (s) the moons were last placed for (see [setTime]). */
    var time = 0.0
        private set

    /** Puts every moon where it is at [t] s into the round. */
    fun setTime(t: Double) {
        time = t
        for (i in moons) {
            val o = arena.planets[i].orbit!!
            val a = moonAngle(o, t)
            px[i] = px[o.parent] + cos(a) * o.radius
            py[i] = py[o.parent] + sin(a) * o.radius
        }
    }

    private fun moonAngle(o: MoonOrbit, t: Double) = Math.toRadians(o.phaseDeg) + 2 * Math.PI * t / o.period

    /** Where planet [i]'s centre is now. */
    fun planetX(i: Int) = px[i]
    fun planetY(i: Int) = py[i]

    /** Planet [i]'s velocity now (zero for fixed planets; a moon moves along its circle). */
    fun planetVx(i: Int): Double {
        val o = arena.planets[i].orbit ?: return 0.0
        if (!cfg.moonsMove) return 0.0
        return -sin(moonAngle(o, time)) * o.radius * 2 * Math.PI / o.period
    }
    fun planetVy(i: Int): Double {
        val o = arena.planets[i].orbit ?: return 0.0
        if (!cfg.moonsMove) return 0.0
        return cos(moonAngle(o, time)) * o.radius * 2 * Math.PI / o.period
    }

    /** Wrap-aware distance from (x, y) to planet [planet]'s centre [ahead] s from now (moons move on). */
    fun distToAhead(planet: Int, x: Double, y: Double, ahead: Double): Double {
        val o = arena.planets[planet].orbit
        if (o == null || !cfg.moonsMove || ahead == 0.0) return distTo(planet, x, y)
        val a = moonAngle(o, time + ahead)
        val dx = wrapDx(px[o.parent] + cos(a) * o.radius, x)
        val dy = wrapDy(py[o.parent] + sin(a) * o.radius, y)
        return sqrt(dx * dx + dy * dy)
    }
    private val pr = DoubleArray(n) { arena.planets[it].radius }
    private val pgm = DoubleArray(n) { arena.planets[it].gm }
    private val eps2 = DoubleArray(n) { val e = cfg.softening * pr[it]; e * e }

    private val halfW = cfg.width / 2
    private val halfH = cfg.height / 2
    private val maxG = cfg.maxGravity

    /**
     * Summed gravity on a point at (x, y): writes (ax, ay) into [out]. The hottest loop in the game (the Ace's
     * bent-shot search calls it thousands of times a frame), so it inlines the wrap and only takes the second
     * square root when the pull could be over the cap; results are bit-for-bit those of the plain version
     * (|d| <= sqrt(d^2 + eps^2), so a pull under the cap at the softened distance is under it at |d| too).
     */
    fun gravityAt(x: Double, y: Double, out: DoubleArray) {
        var ax = 0.0
        var ay = 0.0
        val w = cfg.width; val h = cfg.height
        for (i in 0 until n) {
            var dx = x - px[i]
            if (dx > halfW) dx -= w else if (dx < -halfW) dx += w
            var dy = y - py[i]
            if (dy > halfH) dy -= h else if (dy < -halfH) dy += h
            val d2 = dx * dx + dy * dy
            val r2 = d2 + eps2[i]
            val s = sqrt(r2)
            var inv = pgm[i] / (r2 * s)
            // Cap this planet's pull: |a| = inv * |d|
            if (inv * s > maxG) {
                val d = sqrt(d2)
                if (inv * d > maxG) inv = maxG / d
            }
            ax -= dx * inv
            ay -= dy * inv
        }
        out[0] = ax
        out[1] = ay
    }

    /** One planet's pull magnitude at distance [d] from its centre (softened and capped). */
    fun pullAt(planet: Int, d: Double): Double {
        val r2 = d * d + eps2[planet]
        return minOf(pgm[planet] * d / (r2 * sqrt(r2)), cfg.maxGravity)
    }

    /**
     * The "gravity ring": the outermost distance from [planet]'s centre where its pull still equals
     * [thrust] (inside it a ship can't simply thrust straight out). 0 if its surface pull is weaker.
     */
    fun holdRadius(planet: Int, thrust: Double): Double {
        if (pullAt(planet, pr[planet]) < thrust) return 0.0
        var lo = pr[planet]
        var hi = maxOf(cfg.width, cfg.height)
        if (pullAt(planet, hi) >= thrust) return hi
        repeat(50) {
            val mid = (lo + hi) / 2
            if (pullAt(planet, mid) >= thrust) lo = mid else hi = mid
        }
        return lo
    }

    /** Specific orbital energy (per unit mass) matching the softened force (exact outside the capped zone). */
    fun energy(b: Body): Double {
        var pot = 0.0
        for (i in 0 until n) {
            val dx = wrapDx(px[i], b.x)
            val dy = wrapDy(py[i], b.y)
            pot -= pgm[i] / sqrt(dx * dx + dy * dy + eps2[i])
        }
        return 0.5 * (b.vx * b.vx + b.vy * b.vy) + pot
    }

    /** Speed of a circular orbit of radius r around [planet], counting that planet alone. */
    fun circularSpeed(r: Double, planet: Int = 0) = sqrt(pullAt(planet, r) * r)

    /** Distance to the centre of the first planet (the star on the classic arena). */
    fun distToStar(x: Double, y: Double) = distTo(0, x, y)

    /** Wrap-aware distance from (x, y) to the centre of [planet]. */
    fun distTo(planet: Int, x: Double, y: Double): Double {
        val dx = wrapDx(px[planet], x)
        val dy = wrapDy(py[planet], y)
        return sqrt(dx * dx + dy * dy)
    }

    /** Gap between (x, y) and the nearest planet surface (negative inside a planet). */
    fun clearance(x: Double, y: Double): Double {
        var best = Double.MAX_VALUE
        for (i in 0 until n) best = minOf(best, distTo(i, x, y) - pr[i])
        return best
    }

    /** The planet whose surface is within [margin] of (x, y), or -1. */
    fun planetAt(x: Double, y: Double, margin: Double = 0.0): Int {
        for (i in 0 until n) {
            val lim = pr[i] + margin
            // quick exact reject: the distance is at least the larger axis offset
            val dx = wrapDx(px[i], x); if (dx >= lim || -dx >= lim) continue
            val dy = wrapDy(py[i], y); if (dy >= lim || -dy >= lim) continue
            if (sqrt(dx * dx + dy * dy) < lim) return i
        }
        return -1
    }

    /** The planet pulling hardest at (x, y): the one a ship there is really orbiting. */
    fun dominantPlanet(x: Double, y: Double): Int {
        var best = 0
        var bestPull = -1.0
        for (i in 0 until n) {
            val p = pullAt(i, distTo(i, x, y))
            if (p > bestPull) { bestPull = p; best = i }
        }
        return best
    }

    /** Where a ship starting from [s] is placed: writes x, y, vx, vy into [b]. */
    fun spawn(s: SpawnSpec, b: Body) {
        when (s) {
            is SpawnSpec.At -> { b.x = s.x; b.y = s.y; b.vx = s.vx; b.vy = s.vy }
            is SpawnSpec.Orbit -> {
                val a = Math.toRadians(s.angleDeg)
                val v = circularSpeed(s.radius, s.planet)
                b.x = px[s.planet] + cos(a) * s.radius
                b.y = py[s.planet] + sin(a) * s.radius
                // Same orbital sense for every spawn (as in the original duel)
                b.vx = v * sin(a)
                b.vy = -v * cos(a)
            }
        }
        prime(b)
    }

    private val g = DoubleArray(2)

    /** Seeds the stored acceleration (call once after placing a body by hand). */
    fun prime(b: Body) {
        gravityAt(b.x, b.y, g)
        b.ax = g[0]; b.ay = g[1]
    }

    /**
     * One leapfrog step of [dt] with an extra constant acceleration (thrust) (tx, ty).
     * [b.ax]/[b.ay] must hold the gravity at the current position (see [prime]).
     */
    fun step(b: Body, dt: Double, tx: Double = 0.0, ty: Double = 0.0) {
        val h = 0.5 * dt
        b.vx += (b.ax + tx) * h
        b.vy += (b.ay + ty) * h
        b.x += b.vx * dt
        b.y += b.vy * dt
        wrapPosition(b)
        gravityAt(b.x, b.y, g)
        b.ax = g[0]; b.ay = g[1]
        b.vx += (b.ax + tx) * h
        b.vy += (b.ay + ty) * h
    }

    /** Toroidal arena: leaving one edge enters the opposite edge (gravity is wrap-aware, so it is unchanged). */
    fun wrap(b: Body) {
        wrapPosition(b)
        prime(b)
    }

    private fun wrapPosition(b: Body) {
        if (b.x < 0) b.x += cfg.width else if (b.x >= cfg.width) b.x -= cfg.width
        if (b.y < 0) b.y += cfg.height else if (b.y >= cfg.height) b.y -= cfg.height
    }

    /** Shortest x offset from a to b on the torus. */
    fun wrapDx(ax: Double, bx: Double): Double {
        var d = bx - ax
        if (d > cfg.width / 2) d -= cfg.width else if (d < -cfg.width / 2) d += cfg.width
        return d
    }

    fun wrapDy(ay: Double, by: Double): Double {
        var d = by - ay
        if (d > cfg.height / 2) d -= cfg.height else if (d < -cfg.height / 2) d += cfg.height
        return d
    }
}

/** A point mass: position, velocity and the gravity at its position. */
open class Body {
    var x = 0.0
    var y = 0.0
    var vx = 0.0
    var vy = 0.0
    var ax = 0.0
    var ay = 0.0
}
