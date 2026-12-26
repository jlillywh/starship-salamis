package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Synth
import com.lillywhite.gravityrun.game.SfxSink
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl

/**
 * The game's synthesized sounds (core/Synth, the same as on the phone) through Java Sound: a few clips per
 * sound so rapid repeats overlap, and the two engine loops. Silently does nothing if the PC has no audio device.
 */
class DesktopSfx : SfxSink {
    private val pools: Array<Array<Clip>?>
    private val next = IntArray(Sfx.values().size)
    /** What each engine slot (the player's, the CPU's) is looping now, and at what level. */
    private val slotSfx = arrayOfNulls<Sfx>(2)
    private val slotLevel = FloatArray(2)

    init {
        val fmt = AudioFormat(Synth.RATE.toFloat(), 16, 1, true, false)
        pools = Array(Sfx.values().size) { i ->
            val s = Sfx.values()[i]
            try {
                val pcm = Synth.render(s) // (the engines are already rendered as seamless loops)
                val bytes = ByteArray(pcm.size * 2)
                for (k in pcm.indices) { bytes[2 * k] = (pcm[k].toInt() and 0xFF).toByte(); bytes[2 * k + 1] = (pcm[k].toInt() shr 8).toByte() }
                Array(if (s.loops) 1 else COPIES) {
                    AudioSystem.getClip().apply {
                        open(fmt, bytes, 0, bytes.size)
                        gain(this, s.volume)
                    }
                }
            } catch (e: Exception) { null } catch (e: LinkageError) { null }
        }
    }

    override fun play(s: Sfx) {
        val pool = pools[s.ordinal] ?: return
        val c = pool[next[s.ordinal]]
        next[s.ordinal] = (next[s.ordinal] + 1) % pool.size
        c.stop(); c.framePosition = 0; c.start()
    }

    override fun engines(mine: Sfx?, foe: Sfx?, foeLevel: Float) {
        slot(0, mine, 1f)
        slot(1, foe, foeLevel)
    }

    private fun slot(i: Int, s: Sfx?, level: Float) {
        val cur = slotSfx[i]
        if (s != cur) {
            cur?.let { pools[it.ordinal]?.get(0)?.stop() }
            slotSfx[i] = null
            val c = s?.let { pools[it.ordinal]?.get(0) } ?: return
            gain(c, s.volume * level); slotLevel[i] = level
            c.loop(Clip.LOOP_CONTINUOUSLY); slotSfx[i] = s
        } else if (s != null && kotlin.math.abs(level - slotLevel[i]) > 0.01f) {
            pools[s.ordinal]?.get(0)?.let { gain(it, s.volume * level) }; slotLevel[i] = level
        }
    }

    private fun gain(c: Clip, v: Float) {
        (c.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.let { g ->
            g.value = (20f * kotlin.math.log10(v.coerceAtLeast(0.01f))).coerceIn(g.minimum, g.maximum)
        }
    }

    fun close() { for (p in pools) p?.forEach { it.close() } }

    companion object { const val COPIES = 3 }
}
