package com.lillywhite.gravityrun.core

/**
 * Where to draw extra copies of something of radius [r] at (x, y) so it shows on both sides while it
 * crosses an edge of the toroidal arena. Writes up to 3 (dx, dy) offsets into [out] (6 slots) and
 * returns how many.
 */
fun wrapGhosts(x: Double, y: Double, r: Double, width: Double, height: Double, out: DoubleArray): Int {
    val gx = when { x < r -> width; x > width - r -> -width; else -> 0.0 }
    val gy = when { y < r -> height; y > height - r -> -height; else -> 0.0 }
    var n = 0
    if (gx != 0.0) { out[0] = gx; out[1] = 0.0; n = 1 }
    if (gy != 0.0) { out[n * 2] = 0.0; out[n * 2 + 1] = gy; n++ }
    if (gx != 0.0 && gy != 0.0) { out[n * 2] = gx; out[n * 2 + 1] = gy; n++ }
    return n
}
