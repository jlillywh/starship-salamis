package com.lillywhite.gravityrun.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** The CPU's skill levels: same rules, different behaviours; their numbers are in [Config.skill]. */
enum class AiLevel(
    /** Simulates its shot first and holds fire if a planet is in the way. */
    val checksLineOfFire: Boolean,
    /** Searches nearby headings for a shot that curves around planets onto the target. */
    val bendsShots: Boolean,
    /** Manages weapon energy: the shot that would lock it out needs a much tighter aim. */
    val managesEnergy: Boolean,
) {
    CADET(checksLineOfFire = false, bendsShots = false, managesEnergy = false),
    PILOT(checksLineOfFire = true, bendsShots = false, managesEnergy = true),
    ACE(checksLineOfFire = true, bendsShots = true, managesEnergy = true),
}

enum class AiMode { EVADE, ATTACK, HUNT, CRUISE }

/**
 * The CPU pilot: a small rule-based brain. [decide] is deterministic for a given seed and state.
 * Priorities: 1 survive (don't crash into any planet), 2 aim with lead and fire (Pilot checks its line of
 * fire, Ace bends shots around planets), 3 hunt a foe that is out of range (the world is several screens
 * across), 4 keep a healthy orbit around the planet pulling hardest.
 */
class CpuPilot(val level: AiLevel = AiLevel.PILOT, seed: Long = 1L) {
    private val rng = java.util.Random(seed)
    private var thinkTimer = 0.0
    var mode = AiMode.CRUISE
        private set
    var targetHeading = 0.0
        private set
    private var wantThrust = false
    private var wantFire = false
    /** Fires only when the nose is within this of the target heading (set per decision and weapon). */
    var aimTolerance = 0.1
        private set
    /** Seconds since its last shot (for [AiSkill.fireInterval]). */
    private var sinceShot = 99.0
    /** How long it has wanted to fire, and how long it needs this time before it may (its reaction delay). */
    private var lockedOn = 0.0
    private var reactionNeed = -1.0
    private val reactRng = java.util.Random(seed * 31 + 7)
    /** Its own stream for the fuse nerves, so they never shift the reaction draws. */
    private val nerveRng = java.util.Random(seed * 131 + 29)
    /** This decision aims the special (true) or the blaster. */
    private var planSpecial = false
    /** Seconds since its last special (for [AiSkill.specialInterval]). */
    private var sinceSpecial = 99.0
    /** This shot's aim error (rad): drawn once per shot and held until it fires, so it can't average out. */
    private var spread = 0.0
    private var spreadDrawn = false
    /** A defensive burst at an incoming projectile is a reflex: no reaction delay. */
    private var reflex = false
    private val probe = Body()
    private val shotProbe = Body()
    private val foeProbe = Body()
    /** Planet index the last evade was from (-1 if none): for tests and debugging. */
    var threat = -1
        private set
    /** Predicted closest miss of the last simulated shot (world units). */
    var predictedMiss = Double.MAX_VALUE
        private set

    /** Forget past decisions (new round). */
    fun reset() {
        thinkTimer = 0.0; mode = AiMode.CRUISE; wantThrust = false; wantFire = false
        sinceShot = 99.0; lockedOn = 0.0; reactionNeed = -1.0; spreadDrawn = false
        sinceSpecial = 99.0; planSpecial = false
        fuseBest = Double.MAX_VALUE
        fuseNerves = 0.0
        fuseSeen = false
    }

    /** Fill [me].controls for this step. Call once per physics step before [Match.step]. */
    fun control(match: Match, me: Ship) {
        val c = me.controls
        if (!me.alive) { c.clear(); return }
        val sk = match.cfg.skill(level)
        if (reactionNeed < 0) reactionNeed = sk.reactionMin + reactRng.nextDouble() * (sk.reactionMax - sk.reactionMin)
        if (!spreadDrawn) { spread = (reactRng.nextDouble() * 2 - 1) * sk.aimNoise; spreadDrawn = true }
        sinceShot += match.cfg.dt
        thinkTimer -= match.cfg.dt
        if (thinkTimer <= 0) {
            decide(match, me, match.foeOf(me))
            thinkTimer = sk.thinkInterval
        }
        // Between decisions: steer towards the chosen heading every step
        val err = angleDiff(targetHeading, me.heading)
        val deadband = me.profile.turnRate * match.cfg.dt
        c.turn = if (err > deadband) 1 else if (err < -deadband) -1 else 0
        c.thrust = wantThrust && abs(err) < 0.6
        // Reaction delay: the clock runs from the moment it wants to shoot, not from a perfect aim, so its aim
        // error still shows in where the shot goes
        lockedOn = if (wantFire) lockedOn + match.cfg.dt else 0.0
        sinceSpecial += match.cfg.dt
        val ready = lockedOn >= reactionNeed || reflex
        if (planSpecial) {
            // The special: a fixed clip, so a careful pilot spends every round as if it were its last
            var tolerance = aimTolerance
            if (level.managesEnergy) tolerance *= LAST_SHOT_AIM
            c.fire = false
            c.special = wantFire && abs(err) < tolerance && !match.specialBlocked(me) && me.specialCooldown == 0.0 &&
                ready && (sinceSpecial >= sk.specialInterval || reflex)
            if (c.special) {
                sinceSpecial = 0.0
                lockedOn = 0.0
                reactionNeed = sk.reactionMin + reactRng.nextDouble() * (sk.reactionMax - sk.reactionMin)
                spreadDrawn = false
            }
        } else if (me.ammo.kind == WeaponKind.FUSE && match.liveFuse(me) != null) {
            // The fuse missile is flying: keep holding FIRE, let go when it is as close to the foe as it gets
            c.special = false
            // (an easier pilot lets go early, at its nervous distance: [AiSkill.fuseEarly], drawn per shell)
            if (!fuseSeen) { fuseSeen = true; fuseBest = Double.MAX_VALUE; fuseNerves = if (sk.fuseEarly > 0) nerveRng.nextDouble() * sk.fuseEarly else 0.0 }
            c.fire = !shouldDetonate(match, me, match.liveFuse(me)!!)
        } else {
            fuseSeen = false
            // The FIRE weapon (fuse missile launch or blaster), on the same energy rule as the player; a careful
            // pilot saves the shot that would lock it out for a near-certain aim
            var tolerance = aimTolerance
            if (level.managesEnergy && match.lastShot(me)) tolerance *= LAST_SHOT_AIM
            c.special = false
            c.fire = wantFire && abs(err) < tolerance && !match.fireBlocked(me) && me.cooldown == 0.0 &&
                ready && sinceShot >= (if (me.ammo.kind == WeaponKind.FUSE) maxOf(sk.fireInterval, sk.fuseInterval) else sk.fireInterval) && me.energy >= sk.energyFloor * match.cfg.energyMax
            if (c.fire) {
                sinceShot = 0.0
                lockedOn = 0.0
                reactionNeed = sk.reactionMin + reactRng.nextDouble() * (sk.reactionMax - sk.reactionMin)
                spreadDrawn = false
            }
        }
    }

    /** Closest the flying fuse missile has come to the foe so far (u). */
    private var fuseBest = Double.MAX_VALUE
    /** This shell's nervous extra release distance (u), drawn at launch from 0..[AiSkill.fuseEarly]. */
    private var fuseNerves = 0.0
    /** True while the CPU's current shell is in flight (its nerves are drawn once, when first seen). */
    private var fuseSeen = false

    /**
     * Release now? When the foe's hull is inside the blast's core, or the missile has passed its closest point
     * to the foe while the foe is inside the blast, or it is about to run out anyway. Seconds-ahead check, so
     * the release lands on the step it is needed.
     */
    private fun shouldDetonate(match: Match, me: Ship, m: Shot): Boolean {
        val w = match.cfg.weapons
        val foe = match.foeOf(me)
        if (!foe.alive) return true
        val d = kotlin.math.hypot(match.physics.wrapDx(m.x, foe.x), match.physics.wrapDy(m.y, foe.y)) - match.cfg.shipRadius
        val passing = d > fuseBest + 0.5
        fuseBest = minOf(fuseBest, d)
        return d <= w.fuseBlastRadius * w.fuseCoreFraction + fuseNerves || (passing && fuseBest <= w.fuseBlastRadius)
    }

    /** The decision itself: sets mode, target heading, thrust and fire wishes. */
    fun decide(match: Match, me: Ship, foe: Ship) {
        val cfg = match.cfg
        val ph = match.physics
        val sk = cfg.skill(level)

        // 1. Survive: coast a probe along our path; if it skims a planet, climb away from that planet
        val danger = closestApproach(ph, me, lookAhead(cfg, me))
        if (danger < caution(cfg, me)) {
            mode = AiMode.EVADE
            orbitFrame(ph, me, threat)
            targetHeading = atan2(outY * 0.8 + proY, outX * 0.8 + proX)
            wantThrust = true
            wantFire = false
            return
        }
        threat = -1

        // 1b. Speed governor: slingshots and evasive burns add energy and nothing else removes it; a runaway
        // CPU ends up too fast to dodge (seen in MOON FIELD with 1.5 s shots). Brake retrograde when too fast.
        run {
            val home = ph.dominantPlanet(me.x, me.y)
            val r = orbitFrame(ph, me, home)
            val v = speedOf(me)
            if (v > maxOf(MAX_SPEED, ph.circularSpeed(r, home) * MAX_SPEED_ORBITS)) {
                mode = AiMode.CRUISE
                targetHeading = atan2(-me.vy, -me.vx)
                wantThrust = true
                wantFire = false
                return
            }
        }

        // 2. Attack: the round's special when it has a good chance (and a round left), else the blaster
        aimTolerance = sk.fireTolerance
        planSpecial = false
        val canSpecial = !match.specialBlocked(me) && sinceSpecial >= sk.specialInterval
        // (Pilot and Ace keep their last rings for the foe rather than for stray shots)
        val defend = canSpecial && me.weapon == WeaponKind.BURST &&
            projectileNear(match, me, cfg.weapons.burstRadius * BURST_DEFEND) &&
            (!level.managesEnergy || match.ammoLeft(me) > DEFEND_RESERVE)
        reflex = defend
        if (foe.alive) {
            val dx = ph.wrapDx(me.x, foe.x)
            val dy = ph.wrapDy(me.y, foe.y)
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6)
            if (canSpecial && attackWith(match, me, foe, me.weapon, dx, dy, dist, defend)) { planSpecial = true; return }
            if (attackWith(match, me, foe, me.ammo.kind, dx, dy, dist, false)) return
        }

        // 3. Hunt: the foe is out of range (maybe screens away): fly towards it at a steady speed, steering the
        // velocity (not just the nose) so gravity and old momentum get cancelled out
        if (foe.alive) {
            val dx = ph.wrapDx(me.x, foe.x)
            val dy = ph.wrapDy(me.y, foe.y)
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6)
            mode = AiMode.HUNT
            wantFire = defend
            planSpecial = defend
            if (defend) aimTolerance = PI
            // Arrive, don't overshoot: close at up to HUNT_SPEED relative to the foe, slowing towards the
            // weapon's standoff distance, matching the foe's own motion
            // (far away: just fly at the foe at HUNT_SPEED, so a pilot starting in a tight orbit isn't told to stop dead)
            val gap = d - standoff(cfg, me, me.ammo.kind)
            val ex: Double
            val ey: Double
            if (detour(ph, me, dx, dy, d)) {
                // A planet sits on the straight line: head for a point beside it instead
                ex = wayX * HUNT_SPEED - me.vx
                ey = wayY * HUNT_SPEED - me.vy
            } else if (gap > ARRIVE_ZONE) {
                ex = dx / d * HUNT_SPEED - me.vx
                ey = dy / d * HUNT_SPEED - me.vy
            } else {
                val closeSpeed = (ARRIVE_GAIN * gap).coerceIn(0.0, HUNT_SPEED)
                ex = dx / d * closeSpeed + foe.vx - me.vx
                ey = dy / d * closeSpeed + foe.vy - me.vy
            }
            if (sqrt(ex * ex + ey * ey) > HUNT_SLACK) {
                targetHeading = atan2(ey, ex)
                wantThrust = safeToThrust(match, me, targetHeading)
            } else {
                targetHeading = atan2(dy, dx)
                wantThrust = false
            }
            return
        }

        // 4. Cruise: hold a healthy orbit around whichever planet pulls hardest here
        mode = AiMode.CRUISE
        wantFire = false
        val home = ph.dominantPlanet(me.x, me.y)
        val r = orbitFrame(ph, me, home)
        val vc = ph.circularSpeed(r, home)
        val radialV = me.vx * outX + me.vy * outY
        targetHeading = if (radialV < -vc * 0.3) atan2(outY + proY, outX + proX) else atan2(proY, proX)
        wantThrust = speedOf(me) < vc * 0.95 || radialV < -vc * 0.3
    }

    // Orbit frame around one planet (set by [orbitFrame]): outward and prograde unit vectors
    private var outX = 0.0
    private var outY = 0.0
    private var proX = 0.0
    private var proY = 0.0

    /** Sets the outward/prograde directions of [me] around planet [i] (where it is now); returns the distance to its centre. */
    private fun orbitFrame(ph: Physics, me: Ship, i: Int): Double {
        val rx = ph.wrapDx(ph.planetX(i), me.x)
        val ry = ph.wrapDy(ph.planetY(i), me.y)
        val r = sqrt(rx * rx + ry * ry).coerceAtLeast(1e-6)
        outX = rx / r; outY = ry / r
        // Prograde: the same sense as the current angular momentum around this planet
        val sense = if (rx * me.vy - ry * me.vx >= 0) 1.0 else -1.0
        proX = -outY * sense; proY = outX * sense
        return r
    }

    /** Keep enough speed for a stable orbit while aiming, but never thrust down into a planet. */
    private fun keepOrbitWhileAiming(match: Match, me: Ship, aim: Double) {
        val ph = match.physics
        val home = ph.dominantPlanet(me.x, me.y)
        val r = orbitFrame(ph, me, home)
        val inward = -(kotlin.math.cos(aim) * outX + kotlin.math.sin(aim) * outY)
        // Like every other burn, only if it keeps us clear of the planets (2026-12-23: with the longer pauses
        // between shots the Easy CPU spent longer lining up, and this burn took it into LONE STAR's sun)
        wantThrust = speedOf(me) < ph.circularSpeed(r, home) * 0.75 && inward < 0.3 && safeToThrust(match, me, targetHeading)
    }

    /** Short-range weapons: thrust nose-first towards the foe while further than [near] and not closing fast. */
    private fun closeIn(match: Match, me: Ship, foe: Ship, dx: Double, dy: Double, dist: Double, near: Double) {
        val closing = -((foe.vx - me.vx) * dx + (foe.vy - me.vy) * dy) / dist
        // Never thrust at a foe on the far side of a planet: that's flying into the planet
        val clear = match.beamReach(me, atan2(dy, dx)) >= minOf(dist, match.cfg.weapons.beamRange) - match.cfg.shipRadius
        wantThrust = clear && dist > near && closing < CLOSE_IN_SPEED && safeToThrust(match, me, atan2(dy, dx))
        // Too close and still closing fast: brake against the relative motion (skip the shot) rather than ram
        if (dist < near && closing > BRAKE_CLOSING) {
            targetHeading = atan2(foe.vy - me.vy, foe.vx - me.vx)
            wantThrust = safeToThrust(match, me, targetHeading)
            wantFire = false
        }
    }

    /**
     * How far ahead to check for planets, and how close is too close: the level's values, stretched for a ship
     * that turns or thrusts slower than the reference (the heavy alien needs more warning to get clear).
     */
    private fun lookAhead(cfg: Config, me: Ship) =
        cfg.skill(level).lookAhead * (REF_TURN / me.profile.turnRate).coerceAtLeast(1.0)

    private fun caution(cfg: Config, me: Ship) =
        cfg.skill(level).caution * (REF_THRUST / me.profile.thrust).coerceAtLeast(1.0)

    /**
     * Tries an attack with weapon [k]: if the foe is within its reach, sets mode, heading and the fire wish and
     * returns true. [defend]: a burst at an incoming projectile even when the foe is far.
     */
    private fun attackWith(match: Match, me: Ship, foe: Ship, k: WeaponKind, dx: Double, dy: Double, dist: Double, defend: Boolean): Boolean {
        val cfg = match.cfg
        val sk = cfg.skill(level)
        // Aim error: this shot's held spread (see [spread])
        val noise = spread
        when (k) {
            WeaponKind.BOLT, WeaponKind.GLUE, WeaponKind.FUSE -> {
                // Lead the target in our own frame (shots inherit our velocity)
                val speed = speedOf(cfg, me, k)
                val dvx = foe.vx - me.vx
                val dvy = foe.vy - me.vy
                // (Easy doesn't lead: it aims at where the foe is now)
                val t = if (sk.leadsTarget) interceptTime(dx, dy, dvx, dvy, speed) else dist / speed
                val range = speed * lifeOf(cfg, me, k) * ATTACK_REACH * sk.rangeFraction
                if (t != null && t * speed < range) {
                    mode = AiMode.ATTACK
                    var aim = if (sk.leadsTarget) atan2(dy + dvy * t, dx + dvx * t) else atan2(dy, dx)
                    wantFire = true
                    if (level.bendsShots) {
                        aim = bestBentShot(match, me, foe, aim, k)
                        wantFire = predictedMiss < (cfg.shipRadius + radiusOf(cfg, me, k)) * 1.5
                    } else if (level.checksLineOfFire) {
                        predictedMiss = simulateShot(match, me, foe, aim, k)
                        wantFire = predictedMiss != BLOCKED
                    }
                    targetHeading = normalize(aim + noise)
                    keepOrbitWhileAiming(match, me, aim)
                    // About to ram: brake against the relative motion instead (2026-12-23: a ram beside the sun
                    // bounced the Easy CPU into it; the short-range weapons already did this in closeIn)
                    val closing = -(dvx * dx + dvy * dy) / dist
                    if (dist < cfg.shipRadius * RAM_GUARD && closing > BRAKE_CLOSING) {
                        targetHeading = atan2(dvy, dvx)
                        wantThrust = safeToThrust(match, me, targetHeading)
                        wantFire = false
                    }
                    return true
                }
            }
            WeaponKind.SEEKER -> if (dist < SEEKER_RANGE * sk.rangeFraction) {
                // Point roughly at the foe and let the seeker do the rest
                mode = AiMode.ATTACK
                val aim = atan2(dy, dx)
                aimTolerance = SEEKER_AIM
                wantFire = true
                targetHeading = normalize(aim + noise)
                keepOrbitWhileAiming(match, me, aim)
                return true
            }
            WeaponKind.BEAM -> if (dist < cfg.weapons.beamRange * BEAM_REACH) {
                // Instant: aim straight at it, within its angular size; Pilot/Ace check a planet isn't in the way
                mode = AiMode.ATTACK
                val aim = atan2(dy, dx)
                aimTolerance = atan2(cfg.shipRadius * 0.7, dist)
                wantFire = !level.checksLineOfFire || match.beamReach(me, aim) >= dist - cfg.shipRadius
                targetHeading = normalize(aim + noise * 0.3)
                closeIn(match, me, foe, dx, dy, dist, cfg.weapons.beamRange * 0.6)
                return true
            }
            WeaponKind.BURST -> if (dist < cfg.weapons.burstRadius * BURST_APPROACH || defend) {
                // Close in nose-first; fire once the foe is inside the ring (aim doesn't matter)
                mode = AiMode.ATTACK
                val aim = atan2(dy, dx)
                aimTolerance = PI
                wantFire = dist < cfg.weapons.burstRadius + cfg.shipRadius * 0.5 || defend
                targetHeading = aim
                closeIn(match, me, foe, dx, dy, dist, cfg.weapons.burstRadius * 0.5)
                return true
            }
        }
        return false
    }

    /**
     * Would a burn along [heading] keep us clear of every planet? Coasts our path as if we had thrust for
     * [SAFE_BURN] s and checks it against our caution, so hunting or closing in never drops us into a well.
     */
    private fun safeToThrust(match: Match, me: Ship, heading: Double): Boolean {
        val dv = me.profile.thrust * SAFE_BURN
        val keep = threat
        val c = closestApproach(match.physics, me, lookAhead(match.cfg, me), me.vx + kotlin.math.cos(heading) * dv, me.vy + kotlin.math.sin(heading) * dv)
        threat = keep
        return c >= caution(match.cfg, me) * 1.5
    }

    // Unit direction to the detour waypoint (set by [detour])
    private var wayX = 0.0
    private var wayY = 0.0

    /**
     * If the straight line to the foe (offset (dx, dy), length d) passes within a planet's safe distance,
     * sets [wayX]/[wayY] to the direction of a waypoint beside the nearest such planet (on the side the line
     * already passes) and returns true.
     */
    private fun detour(ph: Physics, me: Ship, dx: Double, dy: Double, d: Double): Boolean {
        val ux = dx / d
        val uy = dy / d
        var bestT = Double.MAX_VALUE
        for (i in ph.arena.planets.indices) {
            val p = ph.arena.planets[i]
            val px = ph.wrapDx(me.x, ph.planetX(i))
            val py = ph.wrapDy(me.y, ph.planetY(i))
            val along = px * ux + py * uy
            if (along <= 0 || along >= d || along >= bestT) continue
            val side = px * uy - py * ux // signed perpendicular distance of the planet from the line
            val safe = p.radius * DETOUR_RADII + DETOUR_MARGIN
            if (kotlin.math.abs(side) >= safe) continue
            // Waypoint: beside the planet, perpendicular to the line, on the side the line already passes
            val sgn = if (side >= 0) -1.0 else 1.0
            val wx = px + uy * sgn * safe
            val wy = py - ux * sgn * safe
            val wl = sqrt(wx * wx + wy * wy).coerceAtLeast(1e-6)
            wayX = wx / wl; wayY = wy / wl
            bestT = along
        }
        return bestT != Double.MAX_VALUE
    }

    /** [k]'s projectile numbers as [me] fires it: its own main ammo (CEO f3fff019), else the special's. */
    private fun speedOf(cfg: Config, me: Ship, k: WeaponKind) = if (k == me.ammo.kind) me.ammo.speed else cfg.projectileSpeed(k)
    private fun lifeOf(cfg: Config, me: Ship, k: WeaponKind) = if (k == me.ammo.kind) me.ammo.life else cfg.projectileLife(k)
    private fun radiusOf(cfg: Config, me: Ship, k: WeaponKind) = if (k == me.ammo.kind) me.ammo.radius else cfg.projectileRadius(k)

    /** How far from the foe each weapon likes to fight (the hunt slows down towards this). */
    private fun standoff(cfg: Config, me: Ship, k: WeaponKind) = when (k) {
        // (scaled by the level's range so a short-range Easy CPU parks where it can actually shoot)
        WeaponKind.BOLT, WeaponKind.GLUE, WeaponKind.FUSE -> speedOf(cfg, me, k) * lifeOf(cfg, me, k) * 0.5 * minOf(1.0, cfg.skill(level).rangeFraction / 0.85)
        WeaponKind.SEEKER -> SEEKER_RANGE * 0.5
        WeaponKind.BEAM -> cfg.weapons.beamRange * 0.6
        WeaponKind.BURST -> cfg.weapons.burstRadius * 0.5
    }

    /** True if an enemy projectile is within [r] of [me] (a reason to fire a burst). */
    private fun projectileNear(match: Match, me: Ship, r: Double): Boolean {
        for (s in match.shots) {
            if (!s.active || s.owner == me.side) continue
            val dx = match.physics.wrapDx(me.x, s.x)
            val dy = match.physics.wrapDy(me.y, s.y)
            if (dx * dx + dy * dy < r * r) return true
        }
        return false
    }

    /**
     * Closest approach to any planet's surface over the next [horizon] s, coasting (no thrust).
     * Sets [threat] to that planet.
     */
    fun closestApproach(ph: Physics, s: Ship, horizon: Double): Double = closestApproach(ph, s, horizon, s.vx, s.vy)

    private fun closestApproach(ph: Physics, s: Ship, horizon: Double, vx: Double, vy: Double): Double {
        probe.x = s.x; probe.y = s.y; probe.vx = vx; probe.vy = vy
        ph.prime(probe)
        val dt = 1.0 / 30.0
        var best = Double.MAX_VALUE
        var t = 0.0
        while (true) {
            for (i in ph.arena.planets.indices) {
                // (a moon is checked where it will be by then, not where it is now)
                val c = ph.distToAhead(i, probe.x, probe.y, t) - ph.arena.planets[i].radius
                if (c < best) { best = c; threat = i }
            }
            if (t >= horizon) break
            ph.step(probe, dt)
            t += dt
        }
        return best
    }

    /**
     * Fires a pretend shot at [heading] and lets it and the foe coast under gravity. Returns the closest
     * miss distance, or [BLOCKED] if a planet swallows the shot before it gets near the foe.
     */
    fun simulateShot(match: Match, me: Ship, foe: Ship, heading: Double, k: WeaponKind = me.ammo.kind): Double {
        fillFoePath(match, me, foe, k)
        return simulateAlongPath(match, me, heading, k)
    }

    /** The foe's coasting path at the shot simulation's 1/30 s steps, shared by every heading tried in one search. */
    private var pathX = DoubleArray(0)
    private var pathY = DoubleArray(0)
    private var pathSteps = 0

    private fun fillFoePath(match: Match, me: Ship, foe: Ship, k: WeaponKind) {
        val ph = match.physics
        val life = lifeOf(match.cfg, me, k)
        foeProbe.x = foe.x; foeProbe.y = foe.y; foeProbe.vx = foe.vx; foeProbe.vy = foe.vy
        ph.prime(foeProbe)
        var n = 0
        var t = 0.0
        while (t < life) { n++; t += SIM_DT }
        if (pathX.size < n) { pathX = DoubleArray(n); pathY = DoubleArray(n) }
        for (i in 0 until n) { ph.step(foeProbe, SIM_DT); pathX[i] = foeProbe.x; pathY[i] = foeProbe.y }
        pathSteps = n
    }

    /** [simulateShot] against the path [fillFoePath] stored (bit-for-bit the same as stepping the foe alongside). */
    private fun simulateAlongPath(match: Match, me: Ship, heading: Double, k: WeaponKind): Double {
        val cfg = match.cfg
        val ph = match.physics
        val hx = kotlin.math.cos(heading)
        val hy = kotlin.math.sin(heading)
        val speed = speedOf(cfg, me, k)
        val radius = radiusOf(cfg, me, k)
        val muzzle = cfg.shipRadius + radius + 1
        shotProbe.x = me.x + hx * muzzle; shotProbe.y = me.y + hy * muzzle
        shotProbe.vx = me.vx + hx * speed; shotProbe.vy = me.vy + hy * speed
        ph.wrap(shotProbe)
        ph.prime(shotProbe)
        var best = Double.MAX_VALUE
        for (i in 0 until pathSteps) {
            ph.step(shotProbe, SIM_DT)
            val dx = ph.wrapDx(shotProbe.x, pathX[i])
            val dy = ph.wrapDy(shotProbe.y, pathY[i])
            val d = sqrt(dx * dx + dy * dy)
            if (d < best) best = d
            if (ph.planetAt(shotProbe.x, shotProbe.y) >= 0) {
                // Swallowed: only blocked if it never got close to the foe first
                return if (best < (cfg.shipRadius + radius) * 1.5) best else BLOCKED
            }
            // Getting further away for a while: the closest pass is behind us
            if (d > best + 200) break
        }
        return best
    }

    /** Ace: tries headings around the straight lead and keeps the shot predicted to pass closest. */
    private fun bestBentShot(match: Match, me: Ship, foe: Ship, lead: Double, w: WeaponKind): Double {
        fillFoePath(match, me, foe, w) // the foe's path is the same for every heading tried
        var bestH = lead
        var bestMiss = simulateAlongPath(match, me, lead, w)
        for (k in 1..BEND_STEPS) {
            for (sign in intArrayOf(-1, 1)) {
                val h = lead + sign * k * BEND_SPAN / BEND_STEPS
                val miss = simulateAlongPath(match, me, h, w)
                if (miss < bestMiss) { bestMiss = miss; bestH = h }
            }
        }
        // Refine around the best coarse heading: ternary search on the miss distance
        val step = BEND_SPAN / BEND_STEPS
        var lo = bestH - step
        var hi = bestH + step
        repeat(REFINE_ITERATIONS) {
            val m1 = lo + (hi - lo) / 3
            val m2 = hi - (hi - lo) / 3
            if (simulateAlongPath(match, me, m1, w) < simulateAlongPath(match, me, m2, w)) hi = m2 else lo = m1
        }
        val h = (lo + hi) / 2
        val miss = simulateAlongPath(match, me, h, w)
        if (miss < bestMiss) { bestMiss = miss; bestH = h }
        predictedMiss = bestMiss
        return bestH
    }

    companion object {
        /** [simulateShot] result when a planet is in the way. */
        const val BLOCKED = Double.MAX_VALUE
        /** Attack only targets within this fraction of a shot's straight-line reach (muzzleSpeed * shotLife). */
        const val ATTACK_REACH = 0.85
        /** Speed governor: brake when faster than this (u/s, below the 420 muzzle speed) ... */
        const val MAX_SPEED = 380.0
        /** ... or than this many times the local circular-orbit speed, whichever is higher. */
        const val MAX_SPEED_ORBITS = 1.6
        /** Hunt: cruising speed towards a far-away foe (u/s, under [MAX_SPEED]) and the velocity error it accepts. */
        const val HUNT_SPEED = 300.0
        const val HUNT_SLACK = 40.0
        /** Energy-managing levels fire the shot that would lock them out only within this fraction of their aim tolerance. */
        const val LAST_SHOT_AIM = 0.5
        /** Turn rate and thrust the levels' look-ahead and caution were tuned for (the pre-profile ship). */
        const val REF_TURN = 3.6
        const val REF_THRUST = 220.0
        /** Ring rounds Pilot/Ace keep back from defensive bursts. */
        const val DEFEND_RESERVE = 2
        /** Seeker: launches at a foe within this range when its nose is within [SEEKER_AIM] rad. */
        const val SEEKER_RANGE = 1500.0
        const val SEEKER_AIM = 0.35
        /** Beam: attacks inside this fraction of the beam's range. */
        const val BEAM_REACH = 0.9
        /** Burst: starts closing in from this many ring radii; fires defensively at projectiles within [BURST_DEFEND] of the ring. */
        const val BURST_APPROACH = 1.8
        const val BURST_DEFEND = 0.8
        /** Blaster/gum attacks brake instead of ramming when the foe is closer than this many ship radii. */
        const val RAM_GUARD = 6.0
        /** Short-range weapons stop thrusting at the foe once closing faster than this (u/s). */
        const val CLOSE_IN_SPEED = 140.0
        /** Short-range weapons brake once inside their near distance and closing faster than this (u/s). */
        const val BRAKE_CLOSING = 90.0
        /** Hunt arrival: desired closing speed per unit of distance beyond the standoff (1/s). */
        const val ARRIVE_GAIN = 0.8
        /** Arrival (matching the foe's motion) only starts within this distance of the standoff (u). */
        const val ARRIVE_ZONE = 600.0
        /** Safety check for optional burns: the path is predicted as if thrusting this long (s). */
        const val SAFE_BURN = 0.4
        /** Hunting routes around a planet on the straight line: it keeps this many radii plus a margin from its centre. */
        const val DETOUR_RADII = 2.0
        const val DETOUR_MARGIN = 140.0
        /** Ace's bent-shot search: headings up to +/- BEND_SPAN rad around the lead, in BEND_STEPS steps per side. */
        const val BEND_SPAN = 0.6
        /** Shot-prediction time step (s). */
        const val SIM_DT = 1.0 / 30.0
        const val BEND_STEPS = 6
        /** Ternary-search rounds refining the best coarse heading (each narrows the window to 2/3). */
        const val REFINE_ITERATIONS = 10

        /** Smallest t > 0 with |d + v t| = s t (straight-line lead), or null if the target can't be caught. */
        fun interceptTime(dx: Double, dy: Double, vx: Double, vy: Double, s: Double): Double? {
            val a = vx * vx + vy * vy - s * s
            val b = 2 * (dx * vx + dy * vy)
            val c = dx * dx + dy * dy
            if (abs(a) < 1e-9) return if (b < 0) -c / b else null
            val disc = b * b - 4 * a * c
            if (disc < 0) return null
            val sq = sqrt(disc)
            val t1 = (-b - sq) / (2 * a)
            val t2 = (-b + sq) / (2 * a)
            val lo = minOf(t1, t2)
            val hi = maxOf(t1, t2)
            return if (lo > 0) lo else if (hi > 0) hi else null
        }

        fun normalize(a: Double): Double {
            var x = a
            while (x > PI) x -= 2 * PI
            while (x < -PI) x += 2 * PI
            return x
        }

        /** Signed shortest turn from [from] to [to], in (-PI, PI]. */
        fun angleDiff(to: Double, from: Double) = normalize(to - from)

        fun speedOf(b: Body) = sqrt(b.vx * b.vx + b.vy * b.vy)

    }
}
