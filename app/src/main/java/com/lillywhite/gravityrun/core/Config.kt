package com.lillywhite.gravityrun.core

/** Every tuning number of a match in one place (see GAME_DESIGN.md). World units; seconds. */
data class Config(
    val width: Double = 1600.0,
    val height: Double = 900.0,
    /** Gravitational parameter G*M of the star. A circular orbit at r = 250 takes about 8 s. */
    val gm: Double = 9.6e6,
    /** Softening length as a fraction of each planet's radius: keeps the pull finite near the centre. */
    val softening: Double = 0.5,
    /** The classic star's radius (touching it is a crash). */
    val starKillRadius: Double = 40.0,
    /** Cap on any one planet's pull (u/s^2), so small dense planets stay playable. */
    val maxGravity: Double = 3000.0,
    val dt: Double = 1.0 / 120.0,

    val shipRadius: Double = 28.0,
    val hull: Int = 5,
    val thrust: Double = 220.0,
    val turnRate: Double = 3.6,
    val fireCooldown: Double = 0.3,
    val muzzleSpeed: Double = 420.0,
    val shotLife: Double = 3.0,
    val shotRadius: Double = 5.0,
    val maxShotsPerShip: Int = 8,
    val shotDamage: Int = 1,
    /** Ship-on-ship ram: damage to each, then this long before another ram can count. */
    val ramDamage: Int = 1,
    val ramCooldown: Double = 0.6,

    val spawnRadius: Double = 300.0,
) {
    val cx get() = width / 2
    val cy get() = height / 2
}
