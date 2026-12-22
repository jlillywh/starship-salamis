package com.lillywhite.gravityrun.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The game's sounds, all synthesized at start-up (original, no sample files), each with its mix [volume].
 * The volume lives here, not in a separate table: a table sized for M2's 7 sounds crashed the game on the
 * first weapon sound added later (v0.7.0-0.8.0, ArrayIndexOutOfBounds in SoundBank.play).
 */
enum class Sfx(val volume: Float, val loops: Boolean = false) {
    FIRE_HUMAN(0.55f), FIRE_ALIEN(0.6f), HIT(0.8f), EXPLODE(1f), FIZZ(0.35f), CLICK(0.5f), READY(0.5f),
    /** M3 weapons (shared by both sides). */
    GLUE(0.6f), SEEKER(0.6f), BEAM(0.6f), BURST(0.7f),
    /** FIRE or SPECIAL pressed but it can't fire (recharging, clip empty, or every shot already out). */
    DUD(0.45f),
    THRUST(0.5f, loops = true),
}

/** Deterministic little synthesizer: 16-bit mono PCM at [RATE] Hz, plus a WAV wrapper for SoundPool. */
object Synth {
    const val RATE = 22050

    fun render(s: Sfx): ShortArray = when (s) {
        // Human blaster: a bright falling square-ish zap
        Sfx.FIRE_HUMAN -> tone(0.13, 0.5, { t -> 1300 - 5200 * t }) { t, ph -> soft(square(ph)) * env(t, 0.13, 0.004) }
        // Alien spitter: a wobbling sine "bloop" that rises
        Sfx.FIRE_ALIEN -> tone(0.17, 0.55, { t -> 260 + 900 * t + 90 * sin(2 * PI * 28 * t) }) { t, ph -> sin(ph) * env(t, 0.17, 0.01) }
        // Hull hit: a short noisy crack over a low thump
        Sfx.HIT -> noisy(0.16, 0.7, 3, 0.35, { 140.0 }) { t, n, ph -> (0.6 * n + 0.6 * sin(ph)) * env(t, 0.16, 0.002) }
        // Ship destroyed: a long rumbling burst
        Sfx.EXPLODE -> noisy(0.95, 0.85, 7, 0.08, { t -> 70 - 30 * t }) { t, n, ph -> (0.85 * n + 0.4 * sin(ph)) * exp(-4.2 * t) * env(t, 0.95, 0.005) }
        // A shot swallowed by the star: a quiet hiss
        Sfx.FIZZ -> noisy(0.22, 0.3, 11, 0.9, { 0.0 }) { t, n, _ -> n * env(t, 0.22, 0.01) }
        // Menu click
        Sfx.CLICK -> tone(0.035, 0.45, { 950.0 }) { t, ph -> sin(ph) * env(t, 0.035, 0.002) }
        // Blaster ready again after a lockout: a soft two-step rising chime (subtle, under the blasters)
        Sfx.READY -> tone(0.22, 0.32, { t -> if (t < 0.09) 880.0 else 1320.0 }) { t, ph -> sin(ph) * env(t, 0.22, 0.004) }
        // Dud: a muted low double tick (the trigger clicks on an empty blaster)
        Sfx.DUD -> tone(0.11, 0.4, { 180.0 }) { t, ph -> sin(ph) * (if (t < 0.035 || (t > 0.06 && t < 0.095)) 1.0 else 0.0) * env(t, 0.11, 0.002) }
        // Glue: a wet falling plop
        Sfx.GLUE -> noisy(0.18, 0.6, 13, 0.25, { t -> 190 - 380 * t }) { t, n, ph -> (0.75 * sin(ph) + 0.3 * n) * env(t, 0.18, 0.006) }
        // Seeker launch: a rising whoosh over a climbing tone
        Sfx.SEEKER -> noisy(0.36, 0.55, 17, 0.5, { t -> 260 + 900 * t }) { t, n, ph -> (0.55 * n + 0.45 * sin(ph)) * ramp(t, 0.08) * env(t, 0.36, 0.002) }
        // Beam: a short bright falling zap
        Sfx.BEAM -> tone(0.12, 0.5, { t -> 2300 - 7000 * t }) { t, ph -> soft(square(ph) * 0.6 + sin(2 * ph) * 0.4) * env(t, 0.12, 0.002) }
        // Burst: a low thump with a rushing edge
        Sfx.BURST -> noisy(0.32, 0.75, 19, 0.15, { t -> 95 - 140 * t }) { t, n, ph -> (0.8 * sin(ph) + 0.45 * n) * env(t, 0.32, 0.003) }
        // Rocket roar: brown-ish noise, seamlessly looped
        Sfx.THRUST -> loop(noisy(0.65, 0.35, 5, 0.06, { 55.0 }) { _, n, ph -> 0.8 * n + 0.2 * sin(ph) }, 0.08)
    }

    private fun square(ph: Double) = if (sin(ph) >= 0) 1.0 else -1.0
    private fun soft(v: Double) = v * 0.7
    private fun ramp(t: Double, attack: Double) = (t / attack).coerceAtMost(1.0)
    /** Attack then a curved decay to exactly zero at [len]. */
    private fun env(t: Double, len: Double, attack: Double): Double {
        val d = (1 - t / len).coerceIn(0.0, 1.0)
        return ramp(t, attack) * d * d
    }

    private inline fun tone(len: Double, gain: Double, freq: (Double) -> Double, wave: (Double, Double) -> Double): ShortArray {
        val n = (len * RATE).roundToInt()
        val out = ShortArray(n)
        var ph = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            ph += 2 * PI * freq(t) / RATE
            out[i] = pcm(wave(t, ph) * gain)
        }
        return out
    }

    /** Noise through a one-pole low-pass ([smooth] 0..1: lower = darker), plus an oscillator phase. */
    private inline fun noisy(len: Double, gain: Double, seed: Long, smooth: Double,
                             freq: (Double) -> Double, wave: (Double, Double, Double) -> Double): ShortArray {
        val n = (len * RATE).roundToInt()
        val out = ShortArray(n)
        val rng = java.util.Random(seed)
        var lp = 0.0
        var ph = 0.0
        // Low-passing shrinks the noise; scale it back up so every sound sits at a similar loudness
        val makeUp = 1.0 / kotlin.math.sqrt(smooth / (2 - smooth))
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            lp += smooth * (rng.nextDouble() * 2 - 1 - lp)
            ph += 2 * PI * freq(t) / RATE
            out[i] = pcm(wave(t, (lp * makeUp * 0.5).coerceIn(-1.0, 1.0), ph) * gain)
        }
        return out
    }

    /** Crossfades the tail into the head so the sound loops without a click; returns the shorter loop. */
    fun loop(src: ShortArray, fade: Double): ShortArray {
        val f = (fade * RATE).roundToInt()
        val n = src.size - f
        val out = src.copyOf(n)
        for (i in 0 until f) {
            val a = i.toDouble() / f
            out[i] = (src[n + i] * (1 - a) + src[i] * a).roundToInt().toShort()
        }
        return out
    }

    private fun pcm(v: Double) = (v.coerceIn(-1.0, 1.0) * 32767).roundToInt().toShort()

    fun peak(pcm: ShortArray) = pcm.maxOf { abs(it.toInt()) }

    /** A canonical 44-byte-header PCM WAV file. */
    fun wav(pcm: ShortArray, rate: Int = RATE): ByteArray {
        val data = pcm.size * 2
        val b = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + data); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1)
        b.putInt(rate); b.putInt(rate * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(data)
        for (s in pcm) b.putShort(s)
        return b.array()
    }
}
