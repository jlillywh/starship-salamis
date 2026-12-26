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
    /** Main ammo shots (CEO bd14e69d): each ship's own; [FIRE_HUMAN] / [FIRE_ALIEN] are the all-rounders' bolt and pellet. */
    FIRE_SLIVER(0.62f), FIRE_FUSE_HUMAN(0.6f), FIRE_RIVET(0.6f),
    FIRE_SPITTLE(0.66f), FIRE_FUSE_ALIEN(0.6f), FIRE_BLOATSEED(0.65f),
    /** Engines: one seamless loop per ship type (the player's own, and the CPU's when it flies close). */
    ENGINE_DART(0.6f, loops = true), ENGINE_COURSER(0.5f, loops = true), ENGINE_LANCER(0.5f, loops = true),
    ENGINE_BULWARK(0.55f, loops = true), ENGINE_SPORELING(0.45f, loops = true), ENGINE_LEECHMAW(0.5f, loops = true),
    ENGINE_BLINKER(0.45f, loops = true), ENGINE_WAILBELL(0.42f, loops = true);

    companion object {
        /** The main-ammo shot sound of a ship of [side] firing [ammoId] (Config: needle, bolt, fuse, slug). */
        fun fire(side: Side, ammoId: String): Sfx {
            val h = side == Side.HUMAN
            return when (ammoId) {
                "needle" -> if (h) FIRE_SLIVER else FIRE_SPITTLE
                "fuse" -> if (h) FIRE_FUSE_HUMAN else FIRE_FUSE_ALIEN
                "slug" -> if (h) FIRE_RIVET else FIRE_BLOATSEED
                else -> if (h) FIRE_HUMAN else FIRE_ALIEN
            }
        }

        /** The engine loop of ship type [typeId] (null or unknown: the side's all-rounder). */
        fun engine(side: Side, typeId: String?): Sfx = when (typeId) {
            "dart" -> ENGINE_DART
            "lancer" -> ENGINE_LANCER
            "bulwark" -> ENGINE_BULWARK
            "sporeling" -> ENGINE_SPORELING
            "blinker" -> ENGINE_BLINKER
            "wailbell" -> ENGINE_WAILBELL
            "leechmaw" -> ENGINE_LEECHMAW
            "courser" -> ENGINE_COURSER
            else -> if (side == Side.HUMAN) ENGINE_COURSER else ENGINE_LEECHMAW
        }
    }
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
        // --- Main ammo shots (each ship's own; FIRE_HUMAN / FIRE_ALIEN are the all-rounders' bolt and pellet) ---
        // SLIVER (human scouts): a thin, very short high tick-zap
        Sfx.FIRE_SLIVER -> tone(0.07, 0.5, { t -> 2600 - 16000 * t }) { t, ph -> soft(square(ph)) * env(t, 0.07, 0.002) }
        // Human FUSE SHELL: a hollow launch thunk with a rising whistle
        Sfx.FIRE_FUSE_HUMAN -> tone(0.22, 0.55, { t -> if (t < 0.04) 210.0 else 600 + 2200 * (t - 0.04) }) { t, ph -> (if (t < 0.04) square(ph) * 0.8 else sin(ph) * 0.6) * env(t, 0.22, 0.002) }
        // RIVET (human heavies): a heavy riveting chunk, a low square over a noisy crack
        Sfx.FIRE_RIVET -> noisy(0.2, 0.7, 23, 0.4, { t -> 230 - 600 * t }) { t, n, ph -> (0.55 * square(ph) + 0.45 * n) * env(t, 0.2, 0.002) }
        // SPITTLE (alien scouts): a tiny wet "pt" that flicks upward
        Sfx.FIRE_SPITTLE -> noisy(0.08, 0.6, 29, 0.5, { t -> 700 + 14000 * t }) { t, n, ph -> (0.7 * sin(ph) + 0.35 * n) * env(t, 0.08, 0.003) }
        // Alien FUSE SHELL: a gurgling launch, a wobbling sine climbing over a wet rush
        Sfx.FIRE_FUSE_ALIEN -> noisy(0.24, 0.6, 31, 0.3, { t -> 280 + 1500 * t + 120 * sin(2 * PI * 40 * t) }) { t, n, ph -> (0.7 * sin(ph) + 0.3 * n) * env(t, 0.24, 0.006) }
        // BLOATSEED (alien heavies): a deep wobbling belch
        Sfx.FIRE_BLOATSEED -> noisy(0.26, 0.75, 37, 0.12, { t -> 170 - 260 * t + 25 * sin(2 * PI * 17 * t) }) { t, n, ph -> (0.8 * sin(ph) + 0.35 * n) * env(t, 0.26, 0.008) }
        // --- Engines, one seamless loop per ship type: human rockets roar, alien drives throb and warble ---
        // DART: a thin high hiss with a bright whine
        Sfx.ENGINE_DART -> loop(noisy(0.6, 0.32, 41, 0.35, { 880.0 }) { _, n, ph -> 0.75 * n + 0.2 * sin(ph) }, 0.08)
        // COURSER: the classic mid rocket roar
        Sfx.ENGINE_COURSER -> loop(noisy(0.65, 0.35, 5, 0.06, { 55.0 }) { _, n, ph -> 0.8 * n + 0.2 * sin(ph) }, 0.08)
        // LANCER: a roar with a fast 12 Hz combustion pulse
        Sfx.ENGINE_LANCER -> loop(noisy(0.67, 0.36, 43, 0.12, { 90.0 }) { t, n, ph -> (0.8 * n + 0.25 * sin(ph)) * (0.7 + 0.3 * sin(2 * PI * 12 * t)) }, 0.08)
        // BULWARK: a deep heavy rumble
        Sfx.ENGINE_BULWARK -> loop(noisy(0.7, 0.42, 47, 0.025, { 38.0 }) { _, n, ph -> 0.75 * n + 0.35 * sin(ph) }, 0.1)
        // SPORELING: a quick fluttering buzz, like wings
        Sfx.ENGINE_SPORELING -> loop(tone(0.6, 0.3, { 210.0 }) { t, ph -> soft(square(ph)) * (0.55 + 0.45 * sin(2 * PI * 25 * t)) }, 0.08)
        // LEECHMAW: a wet gurgling throb
        Sfx.ENGINE_LEECHMAW -> loop(noisy(0.65, 0.4, 53, 0.08, { t -> 120 + 45 * sin(2 * PI * 6 * t) }) { t, n, ph -> (0.5 * n + 0.5 * sin(ph)) * (0.65 + 0.35 * sin(2 * PI * 6 * t)) }, 0.08)
        // BLINKER: an eerie warbling hum
        Sfx.ENGINE_BLINKER -> loop(tone(0.7, 0.32, { t -> 330 + 40 * sin(2 * PI * 5 * t) }) { _, ph -> sin(ph) * 0.8 + sin(1.5 * ph) * 0.2 }, 0.08)
        // WAILBELL: a low moan with a slow swell
        Sfx.ENGINE_WAILBELL -> loop(tone(0.8, 0.36, { t -> 140 + 20 * sin(2 * PI * 2.5 * t) }) { t, ph -> (sin(ph) * 0.7 + sin(2 * ph) * 0.3) * (0.75 + 0.25 * sin(2 * PI * 2.5 * t)) }, 0.1)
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
