package com.lillywhite.gravityrun.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Accessibility (night 2026-12-24): the two sides must stay apart for colour-blind players. Each side's colour
 * pair is run through full-severity protanopia, deuteranopia and tritanopia simulations (Machado et al. 2009,
 * linear RGB) and compared in CIELAB (Delta E 1976). The identity colours (hull, shots, HUD, accents, missile
 * and beam glows) must stay at least [IDENTITY_MIN] apart under every simulation. Effect colours that come out
 * close for one deficiency are allowed only because their shapes differ (art bible), listed in [SHAPE_TOLD].
 */
class ColourBlindTest {
    private val colours: Map<String, Int> by lazy {
        val f = listOf("src/main/res/values/art_colors.xml", "app/src/main/res/values/art_colors.xml").map(::File).first { it.exists() }
        Regex("""name="([a-z_0-9]+)">#FF([0-9A-Fa-f]{6})""").findAll(f.readText()).associate { it.groupValues[1] to it.groupValues[2].toInt(16) }
    }

    private val sims = mapOf(
        "protanopia" to arrayOf(doubleArrayOf(0.152286, 1.052583, -0.204868), doubleArrayOf(0.114503, 0.786281, 0.099216), doubleArrayOf(-0.003882, -0.048116, 1.051998)),
        "deuteranopia" to arrayOf(doubleArrayOf(0.367322, 0.860646, -0.227968), doubleArrayOf(0.280085, 0.672501, 0.047413), doubleArrayOf(-0.011820, 0.042940, 0.968881)),
        "tritanopia" to arrayOf(doubleArrayOf(1.255528, -0.076749, -0.178779), doubleArrayOf(-0.078411, 0.930809, 0.147602), doubleArrayOf(0.004733, 0.691367, 0.303900)),
    )

    private fun lin(v: Int): Double { val c = v / 255.0; return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4) }

    private fun lab(rgb: DoubleArray): DoubleArray {
        val (r, g, b) = Triple(rgb[0], rgb[1], rgb[2])
        val x = 0.4124 * r + 0.3576 * g + 0.1805 * b; val y = 0.2126 * r + 0.7152 * g + 0.0722 * b; val z = 0.0193 * r + 0.1192 * g + 0.9505 * b
        fun f(t: Double) = if (t > 0.008856) t.pow(1.0 / 3) else 7.787 * t + 16.0 / 116
        val fx = f(x / 0.9505); val fy = f(y); val fz = f(z / 1.089)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    private fun seen(rgb: Int, m: Array<DoubleArray>): DoubleArray {
        val c = doubleArrayOf(lin(rgb shr 16 and 255), lin(rgb shr 8 and 255), lin(rgb and 255))
        return lab(DoubleArray(3) { j -> (m[j][0] * c[0] + m[j][1] * c[1] + m[j][2] * c[2]).coerceIn(0.0, 1.0) })
    }

    private fun deltaE(a: String, b: String, m: Array<DoubleArray>): Double {
        val x = seen(colours.getValue(a), m); val y = seen(colours.getValue(b), m)
        return sqrt((0 until 3).sumOf { (x[it] - y[it]) * (x[it] - y[it]) })
    }

    @Test
    fun theSidesIdentityColoursStayApartForColourBlindPlayers() {
        val worst = StringBuilder()
        for ((a, b) in IDENTITY) for ((name, m) in sims) {
            val d = deltaE(a, b, m)
            worst.append("%s/%s %s %.1f; ".format(a, b, name, d))
            assertTrue("$a vs $b under $name: Delta E %.1f >= $IDENTITY_MIN".format(d), d >= IDENTITY_MIN)
        }
        println(worst)
    }

    @Test
    fun closeEffectColoursAreToldApartByShape() {
        // every effect pair that falls under the identity bar for some deficiency must be on the shape-told list
        val all = colours.keys.filter { it.contains("human") }.mapNotNull { h ->
            val a = h.replace("human", "alien"); if (a in colours) h to a else null
        }
        for ((h, a) in all) {
            val min = sims.values.minOf { deltaE(h, a, it) }
            if (min < IDENTITY_MIN) assertTrue("$h vs $a only Delta E %.1f: needs a shape difference (add it to SHAPE_TOLD with the bible rule)".format(min), h in SHAPE_TOLD)
            else assertTrue("$h vs $a is %.1f apart now: drop it from SHAPE_TOLD".format(min), h !in SHAPE_TOLD)
        }
    }

    companion object {
        /** Measured 2026-12-24: the closest identity pair is the HUD colours under tritanopia, 30.7. */
        const val IDENTITY_MIN = 25.0
        val IDENTITY = listOf(
            "human_hull" to "alien_hull", "human_shot" to "alien_shot", "hud_human" to "hud_alien",
            "human_accent" to "alien_accent", "seeker_human_glow" to "seeker_alien_glow", "beam_human_glow" to "beam_alien_glow",
        )
        /** Effect colours that rely on shape (art bible): the bible rule that tells each pair apart. */
        val SHAPE_TOLD = mapOf(
            // (measured minimum Delta E over the three deficiencies, 2026-12-24)
            "human_dark" to "16.6: nozzle and metal parts inside the hull silhouettes (rocket vs blob)",
            "human_flame" to "18.1: thrust flames sit on different hull silhouettes",
            "human_flame_core" to "10.9: spawn shield octagon vs lumpy ring (bible 1.13)",
            "explosion_human_1" to "17.7: deaths, star flash and straight shards vs acid droplets and goo rings",
            "explosion_human_2" to "18.1: deaths, straight shards vs droplets",
            "glue_human_1" to "19.9: gum balls vs lumpy spore gobs",
            "glue_human_2" to "13.4: gum balls vs lumpy spore gobs",
            "beam_human_core" to "3.8: RAY LANCE ruler-straight bar vs GLARE BEAM rippling wedge",
            "burst_human" to "14.9: JOLT RING perfect circles with ticks vs SHRIEK RING wobbly broken ring",
        )
    }
}
