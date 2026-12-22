package com.lillywhite.gravityrun.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Synth
import java.io.File

/**
 * Plays the synthesized sounds through SoundPool. The WAVs are rendered once into the cache folder
 * (a few hundred KB) and loaded at start-up; the thrust roar is one looping stream paused and resumed.
 */
class SoundBank(context: Context) : SfxSink {
    private val pool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = IntArray(Sfx.values().size)
    private val loaded = BooleanArray(Sfx.values().size)
    private var thrustStream = 0
    private var thrustOn = false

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
        val vol = VOLUME[s.ordinal]
        pool.play(ids[s.ordinal], vol, vol, 1, 0, 1f)
    }

    override fun thrust(on: Boolean) {
        if (on == thrustOn) return
        thrustOn = on
        val i = Sfx.THRUST.ordinal
        if (on) {
            if (!loaded[i]) { thrustOn = false; return }
            thrustStream = if (thrustStream == 0) pool.play(ids[i], 0.5f, 0.5f, 0, -1, 1f).also { if (it == 0) thrustOn = false }
            else { pool.resume(thrustStream); thrustStream }
        } else if (thrustStream != 0) {
            pool.pause(thrustStream)
        }
    }

    /** App backgrounded: silence everything. */
    fun pauseAll() { thrust(false); pool.autoPause() }

    fun release() = pool.release()

    companion object {
        const val SYNTH_VERSION = 1
        /** Mix levels per Sfx (in enum order). */
        private val VOLUME = floatArrayOf(0.55f, 0.6f, 0.8f, 1f, 0.35f, 0.5f, 0.5f)
    }
}
