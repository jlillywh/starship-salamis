package com.lillywhite.gravityrun.core

import kotlin.math.sqrt

/** How a planet is drawn (art bible "Planets"); the arena files use the lower-case names. */
enum class PlanetLook { SUN, GIANT, ROCK, ICE, LAVA }

/**
 * A planet: centre, surface radius, gravitational parameter G*M (u^3/s^2) and look. A moon (M5) has an
 * [orbit]: it rides a fixed circle around a fixed parent planet (on rails, not pulled itself), and (x, y) is
 * where it starts at time 0. Its own pull goes with it.
 */
class Planet(val x: Double, val y: Double, val radius: Double, val gm: Double, val look: PlanetLook, val orbit: MoonOrbit? = null) {
    val moving get() = orbit != null
}

/** A moon's path: [radius] from planet [parent]'s centre, one lap every [period] s (negative = clockwise on screen), starting at [phaseDeg]. */
class MoonOrbit(val parent: Int, val radius: Double, val period: Double, val phaseDeg: Double)

/** Where a ship starts: a fixed point and velocity, or a circular orbit around one planet. */
sealed class SpawnSpec {
    class At(val x: Double, val y: Double, val vx: Double, val vy: Double) : SpawnSpec()
    /** Circular orbit of [radius] around planet [planet], starting at [angleDeg] (0 = +x, 90 = down). */
    class Orbit(val planet: Int, val radius: Double, val angleDeg: Double) : SpawnSpec()
}

/** One playfield: a name, its planets and the two start points. */
class Arena(val name: String, val planets: List<Planet>, val human: SpawnSpec, val alien: SpawnSpec) {
    companion object {
        /** The original duel: one star in the middle (also arenas/01_lone_star.arena). */
        fun classic(cfg: Config = Config()) = Arena(
            "LONE STAR",
            listOf(Planet(cfg.cx, cfg.cy, cfg.starKillRadius, cfg.gm, PlanetLook.SUN)),
            SpawnSpec.Orbit(0, cfg.spawnRadius, 180.0),
            SpawnSpec.Orbit(0, cfg.spawnRadius, 0.0),
        )
    }
}

class ArenaFormatException(val line: Int, message: String) : IllegalArgumentException("line $line: $message")

/**
 * The arena file format: plain text, one command per line, `#` starts a comment, numbers in world units
 * (the world is [Config.width] x [Config.height], 6400 x 3600 by default, y points down):
 * ```
 * name MOON FIELD
 * planet <sun|giant|rock|ice|lava> <x> <y> <radius> <gm>
 * moon <look> <parent planet index> <orbit radius> <period s> <phase deg> <radius> <gm>
 * human orbit <planet index> <radius> <angle deg>
 * alien at <x> <y> <vx> <vy>
 * ```
 * Planets (and moons) are numbered from 0 in file order. A moon circles a fixed planet listed before it;
 * period > 0 turns one way, < 0 the other. [parse] checks the layout is playable: 1-8 bodies inside the
 * arena, a flyable gap between planets (for a moon: all along its path), and both spawns clear of every
 * surface and of every moon's path, orbiting only fixed planets.
 */
object ArenaFile {
    const val MAX_PLANETS = 8
    /** Minimum gap between two planet surfaces, so a ship can fly between them. */
    const val MIN_GAP = 60.0
    /** Fastest allowed moon lap (s): quicker moons are unfair to dodge. */
    const val MIN_PERIOD = 8.0

    fun parse(text: String, cfg: Config = Config()): Arena {
        var name: String? = null
        val planets = mutableListOf<Planet>()
        var human: SpawnSpec? = null
        var alien: SpawnSpec? = null
        var humanLine = 0
        var alienLine = 0
        text.lines().forEachIndexed { i, raw ->
            val ln = i + 1
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) return@forEachIndexed
            val w = line.split(Regex("\\s+"))
            fun num(k: Int): Double = w.getOrNull(k)?.toDoubleOrNull()
                ?: throw ArenaFormatException(ln, "expected a number at word ${k + 1} in \"$line\"")
            fun count(n: Int) { if (w.size != n) throw ArenaFormatException(ln, "expected ${n - 1} values after '${w[0]}'") }
            when (w[0]) {
                "name" -> name = line.substringAfter("name").trim().ifEmpty { throw ArenaFormatException(ln, "empty name") }
                "planet" -> {
                    count(6)
                    val look = PlanetLook.values().firstOrNull { it.name.equals(w[1], ignoreCase = true) }
                        ?: throw ArenaFormatException(ln, "unknown planet look '${w[1]}'")
                    val p = Planet(num(2), num(3), num(4), num(5), look)
                    if (p.radius <= 0 || p.gm <= 0) throw ArenaFormatException(ln, "radius and gm must be positive")
                    if (p.x - p.radius < 0 || p.x + p.radius > cfg.width || p.y - p.radius < 0 || p.y + p.radius > cfg.height) {
                        throw ArenaFormatException(ln, "planet sticks out of the ${cfg.width.toInt()}x${cfg.height.toInt()} arena")
                    }
                    for (q in planets) {
                        if (q.moving) throw ArenaFormatException(ln, "list fixed planets before moons")
                        if (dist(p.x, p.y, q.x, q.y) < p.radius + q.radius + MIN_GAP) {
                            throw ArenaFormatException(ln, "planet is too close to another (needs a ${MIN_GAP.toInt()} u gap)")
                        }
                    }
                    planets += p
                    if (planets.size > MAX_PLANETS) throw ArenaFormatException(ln, "at most $MAX_PLANETS planets")
                }
                "moon" -> {
                    count(8)
                    val look = PlanetLook.values().firstOrNull { it.name.equals(w[1], ignoreCase = true) }
                        ?: throw ArenaFormatException(ln, "unknown planet look '${w[1]}'")
                    val parentIndex = num(2).toInt()
                    val parent = planets.getOrNull(parentIndex) ?: throw ArenaFormatException(ln, "no planet $parentIndex to orbit")
                    if (parent.moving) throw ArenaFormatException(ln, "a moon must orbit a fixed planet")
                    val orbit = MoonOrbit(parentIndex, num(3), num(4), num(5))
                    val radius = num(6)
                    val gm = num(7)
                    if (radius <= 0 || gm <= 0) throw ArenaFormatException(ln, "radius and gm must be positive")
                    if (kotlin.math.abs(orbit.period) < MIN_PERIOD) throw ArenaFormatException(ln, "period must be at least ${MIN_PERIOD.toInt()} s either way")
                    if (orbit.radius < parent.radius + radius + MIN_GAP) throw ArenaFormatException(ln, "moon orbit is too close to its planet")
                    if (parent.x - orbit.radius - radius < 0 || parent.x + orbit.radius + radius > cfg.width ||
                        parent.y - orbit.radius - radius < 0 || parent.y + orbit.radius + radius > cfg.height) {
                        throw ArenaFormatException(ln, "moon path sticks out of the ${cfg.width.toInt()}x${cfg.height.toInt()} arena")
                    }
                    for (q in planets) {
                        if (q === parent) continue
                        val qo = q.orbit
                        val gap = when {
                            qo == null -> kotlin.math.abs(dist(parent.x, parent.y, q.x, q.y) - orbit.radius)
                            qo.parent == parentIndex -> kotlin.math.abs(qo.radius - orbit.radius)
                            else -> throw ArenaFormatException(ln, "all moons must circle the same planet")
                        }
                        if (gap < q.radius + radius + MIN_GAP) throw ArenaFormatException(ln, "moon path passes too close to another body (needs a ${MIN_GAP.toInt()} u gap)")
                    }
                    val a = Math.toRadians(orbit.phaseDeg)
                    planets += Planet(parent.x + kotlin.math.cos(a) * orbit.radius, parent.y + kotlin.math.sin(a) * orbit.radius, radius, gm, look, orbit)
                    if (planets.size > MAX_PLANETS) throw ArenaFormatException(ln, "at most $MAX_PLANETS planets")
                }
                "human", "alien" -> {
                    val spec = when (w.getOrNull(1)) {
                        "orbit" -> { count(5); SpawnSpec.Orbit(num(2).toInt(), num(3), num(4)) }
                        "at" -> { count(6); SpawnSpec.At(num(2), num(3), num(4), num(5)) }
                        else -> throw ArenaFormatException(ln, "spawn must be 'orbit' or 'at'")
                    }
                    if (w[0] == "human") { human = spec; humanLine = ln } else { alien = spec; alienLine = ln }
                }
                else -> throw ArenaFormatException(ln, "unknown command '${w[0]}'")
            }
        }
        val end = text.lines().size
        if (name == null) throw ArenaFormatException(end, "missing 'name'")
        if (planets.isEmpty()) throw ArenaFormatException(end, "needs at least one planet")
        val h = human ?: throw ArenaFormatException(end, "missing 'human' spawn")
        val a = alien ?: throw ArenaFormatException(end, "missing 'alien' spawn")
        checkSpawn(h, humanLine, planets, cfg)
        checkSpawn(a, alienLine, planets, cfg)
        return Arena(name!!, planets, h, a)
    }

    private fun checkSpawn(s: SpawnSpec, ln: Int, planets: List<Planet>, cfg: Config) {
        val (x, y) = when (s) {
            is SpawnSpec.At -> s.x to s.y
            is SpawnSpec.Orbit -> {
                val p = planets.getOrNull(s.planet) ?: throw ArenaFormatException(ln, "no planet ${s.planet}")
                if (p.moving) throw ArenaFormatException(ln, "spawns orbit fixed planets, not moons")
                val a = Math.toRadians(s.angleDeg)
                (p.x + kotlin.math.cos(a) * s.radius) to (p.y + kotlin.math.sin(a) * s.radius)
            }
        }
        if (x < 0 || x >= cfg.width || y < 0 || y >= cfg.height) throw ArenaFormatException(ln, "spawn is outside the arena")
        for (p in planets) {
            if (dist(x, y, p.x, p.y) < p.radius + cfg.shipRadius * 2) throw ArenaFormatException(ln, "spawn is too close to a planet")
            val o = p.orbit ?: continue
            val q = planets[o.parent]
            if (kotlin.math.abs(dist(x, y, q.x, q.y) - o.radius) < p.radius + cfg.shipRadius * 2) throw ArenaFormatException(ln, "spawn is on a moon's path")
        }
    }

    private fun dist(ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = ax - bx
        val dy = ay - by
        return sqrt(dx * dx + dy * dy)
    }
}
