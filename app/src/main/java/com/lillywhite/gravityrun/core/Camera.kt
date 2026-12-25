package com.lillywhite.gravityrun.core

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sqrt

/** Shortest signed offset [d] on a wrap-around axis of length [size] (result in [-size/2, size/2)). */
fun wrapDelta(d: Double, size: Double): Double {
    var r = d - size * floor(d / size)
    if (r >= size / 2) r -= size
    return r
}

/**
 * The player's camera: its centre (x, y) follows a ship around the toroidal world with a little look-ahead
 * in the direction of travel and exponential smoothing, so the view glides instead of jerking. The [zoom]
 * follows the ship's speed (see [Config.camZoomNear]). [travelX]/[travelY] add up every move without wrapping, for parallax.
 * Pure math, JVM-tested; the renderer only reads it.
 */
class Camera(private val cfg: Config) {
    var x = cfg.cx
        private set
    var y = cfg.cy
        private set
    var travelX = 0.0
        private set
    var travelY = 0.0
        private set

    /** View size multiplier: the screen shows viewHeight x zoom world units top to bottom. */
    var zoom = cfg.camZoomNear
        private set

    private val lead = DoubleArray(2)

    /** The zoom the camera eases towards for a ship moving at (vx, vy): near when still, far at speed. */
    fun zoomFor(vx: Double, vy: Double): Double {
        val f = (sqrt(vx * vx + vy * vy) / cfg.camZoomSpeed).coerceIn(0.0, 1.0)
        val e = f * f * (3 - 2 * f) // smoothstep: gentle at both ends
        return cfg.camZoomNear + (cfg.camZoomFar - cfg.camZoomNear) * e
    }

    /** Look-ahead for a ship moving at (vx, vy): velocity x [Config.camLead], capped in length. */
    fun leadFor(vx: Double, vy: Double, out: DoubleArray) {
        var lx = vx * cfg.camLead
        var ly = vy * cfg.camLead
        val max = cfg.camMaxLead * cfg.viewHeight
        val len = sqrt(lx * lx + ly * ly)
        if (len > max) { lx *= max / len; ly *= max / len }
        out[0] = lx; out[1] = ly
    }

    /** Jump straight to [target] (new round, new arena): no glide. */
    fun snap(target: Body, biasX: Double = 0.0, biasY: Double = 0.0) {
        leadFor(target.vx, target.vy, lead)
        x = wrap(target.x + lead[0] + biasX, cfg.width)
        y = wrap(target.y + lead[1] + biasY, cfg.height)
        zoom = zoomFor(target.vx, target.vy)
    }

    /** One smoothing step of [dt] s towards [target] plus its look-ahead (and a [biasX]/[biasY] offset, title backdrop), the short way round the torus. */
    fun follow(target: Body, dt: Double, biasX: Double = 0.0, biasY: Double = 0.0) {
        leadFor(target.vx, target.vy, lead)
        val dx = wrapDelta(target.x + lead[0] + biasX - x, cfg.width)
        val dy = wrapDelta(target.y + lead[1] + biasY - y, cfg.height)
        val k = 1 - exp(-dt / cfg.camLag)
        x = wrap(x + dx * k, cfg.width)
        y = wrap(y + dy * k, cfg.height)
        travelX += dx * k
        travelY += dy * k
        zoom += (zoomFor(target.vx, target.vy) - zoom) * (1 - exp(-dt / cfg.camZoomLag))
    }

    /** Where world point (wx, wy) is relative to the camera centre, the short way round (world units). */
    fun offsetX(wx: Double) = wrapDelta(wx - x, cfg.width)
    fun offsetY(wy: Double) = wrapDelta(wy - y, cfg.height)

    /**
     * Which copies of the world overlap a view of half-size ([halfW], [halfH]) around the camera: writes
     * (dx, dy) shifts into [out] (8 slots) and returns how many (1, or up to 4 near a corner of the world).
     * Drawing the world once per shift shows everything across the wrap seams.
     */
    fun worldCopies(halfW: Double, halfH: Double, out: DoubleArray): Int {
        var n = 0
        for (ky in -1..1) {
            val sy = ky * cfg.height
            if (y - halfH > sy + cfg.height || y + halfH < sy) continue
            for (kx in -1..1) {
                val sx = kx * cfg.width
                if (x - halfW > sx + cfg.width || x + halfW < sx) continue
                out[n * 2] = sx; out[n * 2 + 1] = sy; n++
            }
        }
        return n
    }

    private fun wrap(v: Double, size: Double) = v - size * floor(v / size)
}

/**
 * An edge-of-screen marker for something off screen at offset (dx, dy) from the screen centre, with the
 * view's half-size ([halfW], [halfH]). Returns false when the point is on screen (no marker). Otherwise
 * writes the marker's position (relative to the centre, on the border of the box kept [insetX]/[insetY]
 * inside the screen edges, along the line towards the target) and its pointing angle (radians) into
 * [out] = (x, y, angle).
 */
fun edgeMarker(dx: Double, dy: Double, halfW: Double, halfH: Double, insetX: Double, insetY: Double, out: DoubleArray): Boolean {
    if (kotlin.math.abs(dx) <= halfW && kotlin.math.abs(dy) <= halfH) return false
    val bx = (halfW - insetX).coerceAtLeast(1.0)
    val by = (halfH - insetY).coerceAtLeast(1.0)
    val tx = if (dx != 0.0) bx / kotlin.math.abs(dx) else Double.MAX_VALUE
    val ty = if (dy != 0.0) by / kotlin.math.abs(dy) else Double.MAX_VALUE
    val t = minOf(tx, ty)
    out[0] = dx * t
    out[1] = dy * t
    out[2] = kotlin.math.atan2(dy, dx)
    return true
}

/** Minimap position of a world offset [d] (already wrap-relative to the map's centre) on an axis of [worldSize]. */
fun minimapOffset(d: Double, worldSize: Double, mapSize: Double) = wrapDelta(d, worldSize) / worldSize * mapSize
