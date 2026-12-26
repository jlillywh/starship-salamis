package com.lillywhite.gravityrun.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthTest {
    @Test
    fun everySoundIsAudibleShortAndUnclipped() {
        for (s in Sfx.values()) {
            val pcm = Synth.render(s)
            val seconds = pcm.size.toDouble() / Synth.RATE
            assertTrue("$s length $seconds", seconds in 0.02..1.0)
            val peak = Synth.peak(pcm)
            // Above about -21 dBFS (the fizz is the quietest, on purpose)
            assertTrue("$s is audible (peak $peak)", peak > 3000)
            assertTrue("$s doesn't sit on the rails (peak $peak)", pcm.count { abs(it.toInt()) >= 32767 } < pcm.size / 100)
        }
    }

    @Test
    fun oneShotsEndInSilenceSoTheyDontClick() {
        for (s in Sfx.values().filter { !it.loops }) {
            val pcm = Synth.render(s)
            val tail = pcm.takeLast(Synth.RATE / 200) // last 5 ms
            assertTrue("$s ends quietly", tail.all { abs(it.toInt()) < 800 })
        }
    }

    @Test
    fun everyEngineLoopsWithoutAJump() {
        val loops = Sfx.values().filter { it.loops }
        assertEquals("one engine per ship type", 8, loops.size)
        for (s in loops) {
            val pcm = Synth.render(s)
            // The seam (last sample -> first sample) is no bigger than a typical step inside the sound
            val seam = abs(pcm.last() - pcm.first())
            val typical = (1 until pcm.size).map { abs(pcm[it] - pcm[it - 1]) }.sorted()[pcm.size * 99 / 100]
            assertTrue("$s seam $seam vs 99th-percentile step $typical", seam <= typical)
        }
    }

    @Test
    fun everyShipsShotAndEngineSoundsDifferent() {
        // CEO bd14e69d: no two shots, and no two engines, are the same waveform
        val shots = Sfx.values().filter { it.name.startsWith("FIRE_") }.map { Synth.render(it).toList() }
        assertEquals(8, shots.size)
        assertEquals(shots.size, shots.toSet().size)
        val engines = Sfx.values().filter { it.loops }.map { Synth.render(it).toList() }
        assertEquals(engines.size, engines.toSet().size)
    }

    @Test
    fun soundsAreDeterministic() {
        for (s in Sfx.values()) assertArrayEquals(Synth.render(s), Synth.render(s))
    }

    @Test
    fun wavHeaderIsCanonicalPcm() {
        val pcm = shortArrayOf(0, 1000, -1000, 32767)
        val wav = Synth.wav(pcm)
        assertEquals(44 + 8, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("data", String(wav, 36, 4))
        val b = java.nio.ByteBuffer.wrap(wav).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + 8, b.getInt(4))
        assertEquals(1, b.getShort(20).toInt()) // PCM
        assertEquals(1, b.getShort(22).toInt()) // mono
        assertEquals(Synth.RATE, b.getInt(24))
        assertEquals(16, b.getShort(34).toInt())
        assertEquals(8, b.getInt(40))
        assertEquals(1000, b.getShort(46).toInt())
    }

    /**
     * Played loudness: the loudest 50 ms window's RMS times the sound's mix volume (what the ear notices; a whole-
     * sound RMS would punish the explosion for its long tail).
     */
    private fun loudness(s: Sfx): Double {
        val pcm = Synth.render(s)
        val win = minOf(pcm.size, Synth.RATE / 20)
        var best = 0.0
        var sum = 0.0
        for (i in pcm.indices) {
            sum += pcm[i].toDouble() * pcm[i]
            if (i >= win) sum -= pcm[i - win].toDouble() * pcm[i - win]
            if (i >= win - 1) best = maxOf(best, sum)
        }
        return kotlin.math.sqrt(best / win) * s.volume
    }

    @Test
    fun theMixKeepsItsOrder() {
        // The cues (fizz, menu click, ready chime, dud) sit under both blasters, as their sounds were designed
        // ("subtle, under the blasters"), every ship's shot included, so they never mask a shot. (Measured 2026-12-25: JOLT RING's burst peaks
        // ~4% above EXPLODE; left for the on-phone sound check, ROADMAP.)
        val l = Sfx.values().associateWith { loudness(it) }
        println("played loudness: " + l.entries.sortedByDescending { it.value }.joinToString { "%s %.0f".format(it.key, it.value) })
        val blaster = Sfx.values().filter { it.name.startsWith("FIRE_") }.minOf { l[it]!! }
        for (cue in listOf(Sfx.FIZZ, Sfx.CLICK, Sfx.READY, Sfx.DUD)) assertTrue("$cue (${l[cue]}) under the blasters ($blaster)", l[cue]!! < blaster)
    }
}
