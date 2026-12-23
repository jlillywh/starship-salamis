package com.lillywhite.gravityrun.core

/**
 * The weapon kinds (GAME_DESIGN "Weapons"). Each has a human and an alien version with the same
 * mechanics; only names and looks differ. [BOLT] is the classic gravity-bent shot: not offered on the
 * pick screen, it is the default for a bare [Match] (tests, tools).
 */
enum class WeaponKind {
    BOLT,
    /** Slow lobbed blobs; a hit gums the target (weak thrust for a while). */
    GLUE,
    /** Homing missile that steers at the foe and is bent by gravity. */
    SEEKER,
    /** Instant short straight beam; burns enemy seekers in its path. */
    BEAM,
    /** Ring around the ship: damages and shoves a close foe, pops glue, flings seekers away. */
    BURST;

    companion object {
        /** The four weapons on the pick screen, in card order. */
        val PICKABLE = listOf(GLUE, SEEKER, BEAM, BURST)
    }
}

/** The counter web: a 4-cycle BEAM > SEEKER > BURST > GLUE > BEAM; the other pairs are even. */
object Counters {
    fun strongVs(k: WeaponKind): WeaponKind? = when (k) {
        WeaponKind.BEAM -> WeaponKind.SEEKER
        WeaponKind.SEEKER -> WeaponKind.BURST
        WeaponKind.BURST -> WeaponKind.GLUE
        WeaponKind.GLUE -> WeaponKind.BEAM
        WeaponKind.BOLT -> null
    }

    fun weakVs(k: WeaponKind): WeaponKind? = WeaponKind.PICKABLE.firstOrNull { strongVs(it) == k }

    /** The weapon that beats [k]. */
    fun counterOf(k: WeaponKind): WeaponKind? = weakVs(k)
}

/** Every weapon number in one place (tunable). Energy is a fraction of the bar; times in s; distances in u. */
data class WeaponStats(
    val glueEnergy: Double = 0.15,
    /** Pause after each special shot (CEO playtest 2026-12-23: slower combat; heavies much slower). */
    val glueCooldown: Double = 1.2,
    val glueSpeed: Double = 260.0,
    val glueLife: Double = 2.5,
    val glueRadius: Double = 9.0,
    val glueMaxLive: Int = 6,
    val glueDamage: Int = 1,
    /** A glue hit gums the ship for [gumTime] s: thrust x [gumThrust]. */
    val gumTime: Double = 1.8,
    val gumThrust: Double = 0.55,

    val seekerEnergy: Double = 0.5,
    val seekerCooldown: Double = 2.0,
    /** Launch speed added to the ship's velocity, then [seekerAccel] along its nose up to [seekerMaxSpeed]. */
    val seekerLaunch: Double = 150.0,
    val seekerAccel: Double = 300.0,
    val seekerMaxSpeed: Double = 520.0,
    /** How fast its nose swings towards the foe (rad/s). */
    val seekerTurn: Double = 2.4,
    /** Brakes (no engine, slowing to launch speed) while its nose is further than this off its flight path (rad). */
    val seekerBrakeAngle: Double = 0.9,
    /** How quickly its flight path lines up with its nose (1/s); gravity still bends it in between. */
    val seekerGrip: Double = 3.0,
    val seekerLife: Double = 5.0,
    val seekerRadius: Double = 9.0,
    val seekerMaxLive: Int = 2,
    val seekerDamage: Int = 2,

    val beamEnergy: Double = 0.45,
    val beamCooldown: Double = 2.4,
    val beamRange: Double = 420.0,
    val beamDamage: Int = 1,
    /** How long the drawn beam stays on screen (s). */
    val beamShow: Double = 0.12,

    val burstEnergy: Double = 0.4,
    val burstCooldown: Double = 1.8,
    /** Reach of the ring, from the ship's centre. */
    val burstRadius: Double = 260.0,
    val burstDamage: Int = 1,
    /** Speed given to a shoved foe ship and to flung seekers, straight away from the burst. */
    val burstPush: Double = 320.0,
    /** How long the drawn ring takes to expand and fade (s). */
    val burstShow: Double = 0.3,
)

/** Energy one use of [k] costs. */
fun Config.energyCost(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> shotEnergy
    WeaponKind.GLUE -> weapons.glueEnergy
    WeaponKind.SEEKER -> weapons.seekerEnergy
    WeaponKind.BEAM -> weapons.beamEnergy
    WeaponKind.BURST -> weapons.burstEnergy
}

/** Minimum pause after using [k] (the blaster's is per ship: [ShipProfile.blasterPause]; default the standard human's). */
fun Config.cooldownOf(k: WeaponKind, profile: ShipProfile = humanShip) = when (k) {
    WeaponKind.BOLT -> profile.blasterPause * blasterPauseScale
    WeaponKind.GLUE -> weapons.glueCooldown
    WeaponKind.SEEKER -> weapons.seekerCooldown
    WeaponKind.BEAM -> weapons.beamCooldown
    WeaponKind.BURST -> weapons.burstCooldown
}

/** Projectile launch speed (relative to the ship), life and radius; 0 for the instant weapons. */
fun Config.projectileSpeed(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> muzzleSpeed
    WeaponKind.GLUE -> weapons.glueSpeed
    WeaponKind.SEEKER -> weapons.seekerLaunch
    else -> 0.0
}

fun Config.projectileLife(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> shotLife
    WeaponKind.GLUE -> weapons.glueLife
    WeaponKind.SEEKER -> weapons.seekerLife
    else -> 0.0
}

fun Config.projectileRadius(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> shotRadius
    WeaponKind.GLUE -> weapons.glueRadius
    WeaponKind.SEEKER -> weapons.seekerRadius
    else -> 0.0
}

fun Config.maxLive(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> maxShotsPerShip
    WeaponKind.GLUE -> weapons.glueMaxLive
    WeaponKind.SEEKER -> weapons.seekerMaxLive
    else -> 0
}

fun Config.damageOf(k: WeaponKind) = when (k) {
    WeaponKind.BOLT -> shotDamage
    WeaponKind.GLUE -> weapons.glueDamage
    WeaponKind.SEEKER -> weapons.seekerDamage
    WeaponKind.BEAM -> weapons.beamDamage
    WeaponKind.BURST -> weapons.burstDamage
}

/** The CPU's weapon for a round: Cadet and Pilot at random; Ace counters what the player used last round. */
fun chooseCpuWeapon(level: AiLevel, rng: java.util.Random, playerLast: WeaponKind?): WeaponKind {
    if (level == AiLevel.ACE && playerLast != null) Counters.counterOf(playerLast)?.let { return it }
    return WeaponKind.PICKABLE[rng.nextInt(WeaponKind.PICKABLE.size)]
}
