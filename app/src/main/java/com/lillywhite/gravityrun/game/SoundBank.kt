package com.lillywhite.gravityrun.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Synth
import java.io.File

/**
 * Plays the synthesized sounds through SoundPool. The WAVs are rendered once into the cache folder
 * (a few hundred KB) and loaded at start-up; the two engine loops (the player's, the CPU's) are
 * streams started, re-voiced and stopped as the ships thrust.
 */
class SoundBank(context: Context) : SfxSink {
    private val pool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = IntArray(Sfx.values().size)
    private val loaded = BooleanArray(Sfx.values().size)

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                val i = ids.indexOf(sampleId)
                if (i >= 0) loaded[i] = true
            }
        }
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        for (s in Sfx.values()) {
            // Versioned names: a changed synth gets fresh files
            val f = File(dir, "${s.name.lowercase()}_v$SYNTH_VERSION.wav")
            if (!f.exists()) f.writeBytes(Synth.wav(Synth.render(s)))
            ids[s.ordinal] = pool.load(f.path, 1)
        }
    }

    override fun play(s: Sfx) {
        if (!loaded[s.ordinal]) return
        pool.play(ids[s.ordinal], s.volume, s.volume, 1, 0, 1f)
    }

    /** One looping stream per engine slot (the player's, the CPU's): which sound it plays and its stream id. */
    private val slotSfx = arrayOfNulls<Sfx>(2)
    private val slotStream = IntArray(2)
    private val slotVol = FloatArray(2)

    override fun engines(mine: Sfx?, foe: Sfx?, foeLevel: Float) {
        slot(0, mine, 1f)
        slot(1, foe, foeLevel)
    }

    private fun slot(i: Int, s: Sfx?, level: Float) {
        val cur = slotSfx[i]
        if (s != cur && slotStream[i] != 0) { pool.stop(slotStream[i]); slotStream[i] = 0; slotSfx[i] = null }
        if (s == null) return
        val v = s.volume * level
        if (slotStream[i] == 0) {
            if (!loaded[s.ordinal]) return
            val id = pool.play(ids[s.ordinal], v, v, 0, -1, 1f)
            if (id == 0) return
            slotStream[i] = id; slotSfx[i] = s; slotVol[i] = v
        } else if (kotlin.math.abs(v - slotVol[i]) > 0.01f) { pool.setVolume(slotStream[i], v, v); slotVol[i] = v }
    }

    /** App backgrounded: silence everything. */
    fun pauseAll() { engines(null, null, 0f); pool.autoPause() }

    fun release() = pool.release()

    companion object {
        const val SYNTH_VERSION = 2
    }
}
