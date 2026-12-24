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
 * sound so rapid repeats overlap, and the thrust loop. Silently does nothing if the PC has no audio device.
 */
class DesktopSfx : SfxSink {
    private val pools: Array<Array<Clip>?>
    private val next = IntArray(Sfx.values().size)
    private var thrustOn = false

    init {
        val fmt = AudioFormat(Synth.RATE.toFloat(), 16, 1, true, false)
        pools = Array(Sfx.values().size) { i ->
            val s = Sfx.values()[i]
            try {
                val pcm = Synth.render(s) // (the thrust roar is already rendered as a seamless loop)
                val bytes = ByteArray(pcm.size * 2)
                for (k in pcm.indices) { bytes[2 * k] = (pcm[k].toInt() and 0xFF).toByte(); bytes[2 * k + 1] = (pcm[k].toInt() shr 8).toByte() }
                Array(if (s.loops) 1 else COPIES) {
                    AudioSystem.getClip().apply {
                        open(fmt, bytes, 0, bytes.size)
                        (getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.let { g ->
                            g.value = (20f * kotlin.math.log10(s.volume.coerceAtLeast(0.01f))).coerceIn(g.minimum, g.maximum)
                        }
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

    override fun thrust(on: Boolean) {
        if (on == thrustOn) return
        thrustOn = on
        val c = pools[Sfx.THRUST.ordinal]?.get(0) ?: return
        if (on) c.loop(Clip.LOOP_CONTINUOUSLY) else c.stop()
    }

    fun close() { for (p in pools) p?.forEach { it.close() } }

    companion object { const val COPIES = 3 }
}
