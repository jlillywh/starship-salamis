package com.lillywhite.gravityrun.core

/** Things that happened during one [Match.step], for effects and sound. */
/**
 * FIRE: a FIRE-button shot (blaster bolt or fuse missile launched). SPECIAL: the round's special weapon.
 * ABSORBED: a shot hit a planet's surface. READY: a locked-out blaster is full again. BLAST: a fuse missile
 * detonated (its owner's side, at the blast centre).
 */
enum class EventType { FIRE, SPECIAL, HIT, DEATH, ABSORBED, RAM, READY, BLAST }

/** A fixed-size, allocation-free list of this step's events (cleared at the start of every step). */
class Events(capacity: Int = 64) {
    val type = arrayOfNulls<EventType>(capacity)
    val side = arrayOfNulls<Side>(capacity)
    val x = DoubleArray(capacity)
    val y = DoubleArray(capacity)
    var count = 0
        private set

    fun clear() { count = 0 }

    /** Records an event; silently drops it if the step already holds [capacity] events. */
    fun add(t: EventType, s: Side, ex: Double, ey: Double) {
        if (count == type.size) return
        type[count] = t; side[count] = s; x[count] = ex; y[count] = ey
        count++
    }

    fun count(t: EventType) = (0 until count).count { type[it] == t }
}
