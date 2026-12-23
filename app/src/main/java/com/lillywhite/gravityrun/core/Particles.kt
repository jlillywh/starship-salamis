package com.lillywhite.gravityrun.core

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Particle kinds, per the art bible's Effects section: the human side explodes in straight hot shards,
 * the alien side in round droplets and goo rings; both get a frame-0 "pop".
 */
enum class ParticleKind {
    POP_HUMAN, SHARD, CHUNK, // human explosion
    POP_ALIEN, DROP, RING, // alien explosion
    SPARK, BIT_HUMAN, BIT_ALIEN, // hit sparks + bits in the shooter's shot colour
    FIZZ_RING, FIZZ_DOT, // a shot swallowed by the star
}

/**
 * A pooled particle system. Fixed capacity ([CAP] = the bible's 200 live particles); when full, new
 * particles replace the oldest. No gravity (keeps effects readable); 2%-per-60-fps-frame drag; wrap.
 */
class Particles(private val cfg: Config, seed: Long = 1937L) {
    val capacity = CAP
    val x = FloatArray(CAP)
    val y = FloatArray(CAP)
    val vx = FloatArray(CAP)
    val vy = FloatArray(CAP)
    val life = FloatArray(CAP)
    val maxLife = FloatArray(CAP)
    val size = FloatArray(CAP)
    /** Per-particle variety: colour pick (0/1) for droplets and chunks, spin for chunks. */
    val variant = IntArray(CAP)
    val kind = arrayOfNulls<ParticleKind>(CAP)
    private var next = 0
    private val rng = java.util.Random(seed)

    fun alive(i: Int) = life[i] > 0f
    fun liveCount() = (0 until CAP).count { life[it] > 0f }
    fun count(k: ParticleKind) = (0 until CAP).count { life[it] > 0f && kind[it] == k }
    fun clear() { life.fill(0f) }

    private fun r(lo: Float, hi: Float) = lo + (hi - lo) * rng.nextFloat()

    /** Spawns [n] particles of kind [k] at (px, py), flying outward at [s0]..[s1] u/s plus (bvx, bvy). */
    fun spawn(k: ParticleKind, n: Int, px: Double, py: Double, bvx: Double, bvy: Double,
              s0: Float, s1: Float, l0: Float, l1: Float, z0: Float, z1: Float) {
        repeat(n) {
            val i = next
            next = (next + 1) % CAP
            val a = rng.nextFloat() * 6.2831855f
            val s = r(s0, s1)
            x[i] = px.toFloat(); y[i] = py.toFloat()
            vx[i] = bvx.toFloat() + cos(a) * s
            vy[i] = bvy.toFloat() + sin(a) * s
            val l = r(l0, l1)
            life[i] = l; maxLife[i] = l
            size[i] = r(z0, z1)
            variant[i] = rng.nextInt(2)
            kind[i] = k
        }
    }

    fun step(dt: Float) {
        val w = cfg.width.toFloat()
        val h = cfg.height.toFloat()
        val drag = 0.98f.pow(dt * 60f)
        for (i in 0 until CAP) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            vx[i] *= drag
            vy[i] *= drag
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            if (x[i] < 0) x[i] += w else if (x[i] >= w) x[i] -= w
            if (y[i] < 0) y[i] += h else if (y[i] >= h) y[i] -= h
        }
    }

    fun humanExplosion(px: Double, py: Double, svx: Double, svy: Double) {
        val bx = svx * 0.5; val by = svy * 0.5
        spawn(ParticleKind.POP_HUMAN, 1, px, py, bx, by, 0f, 0f, 0.12f, 0.12f, 70f, 70f)
        spawn(ParticleKind.SHARD, 22, px, py, bx, by, 150f, 400f, 0.5f, 0.9f, 8f, 16f)
        spawn(ParticleKind.CHUNK, 4, px, py, bx, by, 60f, 180f, 0.8f, 1.2f, 6f, 9f)
    }

    fun alienExplosion(px: Double, py: Double, svx: Double, svy: Double) {
        val bx = svx * 0.5; val by = svy * 0.5
        spawn(ParticleKind.POP_ALIEN, 1, px, py, bx, by, 0f, 0f, 0.12f, 0.12f, 60f, 60f)
        spawn(ParticleKind.DROP, 18, px, py, bx, by, 100f, 300f, 0.6f, 1.1f, 3f, 7f)
        spawn(ParticleKind.RING, 1, px, py, bx, by, 0f, 0f, 0.7f, 0.7f, 110f, 110f)
        spawn(ParticleKind.RING, 1, px, py, bx, by, 0f, 0f, 1.0f, 1.0f, 110f, 110f)
    }

    /** Sparks at the impact point plus a few bits in the shooter's shot colour. */
    fun hitSparks(px: Double, py: Double, victim: Side) {
        spawn(ParticleKind.SPARK, 7, px, py, 0.0, 0.0, 120f, 260f, 0.25f, 0.25f, 6f, 10f)
        val bit = if (victim == Side.ALIEN) ParticleKind.BIT_HUMAN else ParticleKind.BIT_ALIEN
        spawn(bit, 3, px, py, 0.0, 0.0, 60f, 160f, 0.3f, 0.45f, 3f, 5f)
    }

    fun fizz(px: Double, py: Double) {
        spawn(ParticleKind.FIZZ_RING, 1, px, py, 0.0, 0.0, 0f, 0f, 0.3f, 0.3f, 14f, 14f)
        spawn(ParticleKind.FIZZ_DOT, 4, px, py, 0.0, 0.0, 30f, 70f, 0.3f, 0.3f, 1.5f, 2f)
    }

    /** Turns a step's events into effects. */
    fun react(m: Match) {
        val e = m.events
        for (i in 0 until e.count) {
            val side = e.side[i]!!
            val ship = m.ship(side)
            when (e.type[i]!!) {
                EventType.HIT -> hitSparks(e.x[i], e.y[i], side)
                EventType.DEATH ->
                    if (side == Side.HUMAN) humanExplosion(e.x[i], e.y[i], ship.vx, ship.vy)
                    else alienExplosion(e.x[i], e.y[i], ship.vx, ship.vy)
                EventType.ABSORBED -> fizz(e.x[i], e.y[i])
                EventType.RAM -> spawn(ParticleKind.SPARK, 10, e.x[i], e.y[i], 0.0, 0.0, 150f, 300f, 0.3f, 0.3f, 6f, 10f)
                EventType.BLAST -> spawn(ParticleKind.SPARK, 18, e.x[i], e.y[i], 0.0, 0.0, 120f, 420f, 0.25f, 0.45f, 6f, 12f)
                EventType.FIRE, EventType.SPECIAL, EventType.READY -> {}
            }
        }
    }

    companion object {
        const val CAP = 200
    }
}
