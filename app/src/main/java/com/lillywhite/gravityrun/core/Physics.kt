package com.lillywhite.gravityrun.core

import kotlin.math.sqrt

/**
 * The gravity well. Softened Newtonian point mass at the arena centre, integrated with leapfrog
 * (kick-drift-kick), which is symplectic: unthrusted orbits keep their energy over many orbits.
 * No allocations: bodies are mutable and the acceleration lands in [Body.ax]/[Body.ay].
 */
class Physics(val cfg: Config) {
    private val eps2 = cfg.softening * cfg.softening

    /** Gravity on a body at (x, y): writes into [out] (ax, ay). */
    fun gravityAt(x: Double, y: Double, out: DoubleArray) {
        val dx = x - cfg.cx
        val dy = y - cfg.cy
        val r2 = dx * dx + dy * dy + eps2
        val inv = cfg.gm / (r2 * sqrt(r2))
        out[0] = -dx * inv
        out[1] = -dy * inv
    }

    /** Specific orbital energy (per unit mass) matching the softened force. */
    fun energy(b: Body): Double {
        val dx = b.x - cfg.cx
        val dy = b.y - cfg.cy
        return 0.5 * (b.vx * b.vx + b.vy * b.vy) - cfg.gm / sqrt(dx * dx + dy * dy + eps2)
    }

    /** Speed of a circular orbit at radius r under the softened force. */
    fun circularSpeed(r: Double): Double {
        val r2 = r * r + eps2
        return sqrt(cfg.gm * r * r / (r2 * sqrt(r2)))
    }

    fun distToStar(x: Double, y: Double): Double {
        val dx = x - cfg.cx
        val dy = y - cfg.cy
        return sqrt(dx * dx + dy * dy)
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
        // Gravity is taken from the unwrapped position, then the body wraps (the force is continuous
        // across the step; only the position jumps by one arena width).
        gravityAt(b.x, b.y, g)
        b.ax = g[0]; b.ay = g[1]
        b.vx += (b.ax + tx) * h
        b.vy += (b.ay + ty) * h
        wrap(b)
    }

    /** Toroidal arena: leaving one edge enters the opposite edge. */
    fun wrap(b: Body) {
        if (b.x < 0) b.x += cfg.width else if (b.x >= cfg.width) b.x -= cfg.width
        if (b.y < 0) b.y += cfg.height else if (b.y >= cfg.height) b.y -= cfg.height
        // Wrapping moves the body, so refresh its gravity
        gravityAt(b.x, b.y, g)
        b.ax = g[0]; b.ay = g[1]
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
