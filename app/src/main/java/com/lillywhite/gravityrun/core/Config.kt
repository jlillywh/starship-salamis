package com.lillywhite.gravityrun.core

/** Every tuning number of a match in one place (see GAME_DESIGN.md). World units; seconds. */
data class Config(
    /**
     * The world: a toroidal (wrap-around) field about 4 x 4 screens (playtest 0.2.0: "much larger, not zoomed
     * out"). Arena files are laid out for this size and checked against it.
     */
    val width: Double = 6400.0,
    val height: Double = 3600.0,
    /**
     * One screen at the game's fixed zoom: the camera always shows [viewHeight] world units top to bottom
     * (wider phones see more to the sides), so ships keep the on-screen size they had in the one-screen arena.
     */
    val viewWidth: Double = 1600.0,
    val viewHeight: Double = 900.0,
    /** Camera look-ahead: it leads the ship by its velocity times this (s), up to [camMaxLead] x viewHeight. */
    val camLead: Double = 0.6,
    val camMaxLead: Double = 0.22,
    /** Camera smoothing time constant (s): how quickly it catches up with the ship plus look-ahead. */
    val camLag: Double = 0.25,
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
    /** Minimum pause between two shots (s). Playtest 0.2.0: 0.3 s let you spray a barrage. */
    val fireCooldown: Double = 0.5,
    /**
     * Weapon energy (playtest 0.2.0: "firing is too easy"). The bar holds [energyMax]; each shot costs
     * [shotEnergy]; it refills at [energyRecharge] per second. When a shot leaves too little for another, the
     * blaster locks out until the bar is completely full again. Defaults: 4 quick shots empty it, the lockout
     * lasts about 3 s, and firing about once every 0.8 s never locks out.
     */
    val energyMax: Double = 1.0,
    val shotEnergy: Double = 0.22,
    val energyRecharge: Double = 0.28,
    val muzzleSpeed: Double = 420.0,
    /** Seconds a shot lives. Playtest 0.2.0: 3 s let shots loop the arena; 1.5 s ~ 630 u, under half a screen's width. */
    val shotLife: Double = 1.5,
    /** Last fraction of a shot's life over which it fades out, so players see it is about to vanish. */
    val shotFadeFraction: Double = 0.15,
    val shotRadius: Double = 5.0,
    /** Live shots per ship; firing does nothing while a ship already has this many in flight. */
    val maxShotsPerShip: Int = 4,
    val shotDamage: Int = 1,
    /** Ship-on-ship ram: damage to each, then this long before another ram can count. */
    val ramDamage: Int = 1,
    val ramCooldown: Double = 0.6,

    val spawnRadius: Double = 300.0,

    /** M3 weapons: every weapon number (see [WeaponStats]). */
    val weapons: WeaponStats = WeaponStats(),
    /**
     * Every ship has two weapons (CEO, 2026-12-22: "regular ammo reloads, big-weapon ammo doesn't"): the
     * [primary] blaster on FIRE, on the recharging energy bar, and the special picked for the round on
     * SPECIAL, with a fixed clip of this many shots, no reload, refilled each new round. The blaster always
     * works, so a round never stalls with both sides empty; the clip is a few decisive shots to spend wisely.
     */
    val primary: WeaponKind = WeaponKind.BOLT,
    val glueAmmo: Int = 6,
    val seekerAmmo: Int = 3,
    val beamAmmo: Int = 5,
    val burstAmmo: Int = 5,

    /** CPU skill tuning per level (see [AiSkill]); Cadet = Easy, Pilot = Normal, Ace = Hard. */
    val aiCadet: AiSkill = AiSkill(
        thinkInterval = 0.15, fireTolerance = 0.12, lookAhead = 1.4, caution = 64.0, aimNoise = 0.3,
        fireInterval = 2.2, reactionMin = 0.5, reactionMax = 0.8, leadsTarget = false, rangeFraction = 0.65,
        energyFloor = 0.6, specialInterval = 8.0,
    ),
    val aiPilot: AiSkill = AiSkill(
        thinkInterval = 0.15, fireTolerance = 0.10, lookAhead = 1.4, caution = 64.0, aimNoise = 0.08,
        fireInterval = 1.0, reactionMin = 0.25, reactionMax = 0.4, leadsTarget = true, rangeFraction = 1.0,
        energyFloor = 0.3, specialInterval = 3.0,
    ),
    val aiAce: AiSkill = AiSkill(
        thinkInterval = 0.05, fireTolerance = 0.05, lookAhead = 1.8, caution = 72.0, aimNoise = 0.02,
        fireInterval = 0.0, reactionMin = 0.0, reactionMax = 0.0, leadsTarget = true, rangeFraction = 1.0,
        energyFloor = 0.0, specialInterval = 1.0,
    ),
) {
    /** Special shots per round for [k] (0 for the blaster, which runs on energy). */
    fun ammoOf(k: WeaponKind): Int = when (k) {
        WeaponKind.GLUE -> glueAmmo
        WeaponKind.SEEKER -> seekerAmmo
        WeaponKind.BEAM -> beamAmmo
        WeaponKind.BURST -> burstAmmo
        WeaponKind.BOLT -> 0
    }

    fun skill(level: AiLevel): AiSkill = when (level) {
        AiLevel.CADET -> aiCadet
        AiLevel.PILOT -> aiPilot
        AiLevel.ACE -> aiAce
    }

    val cx get() = width / 2
    val cy get() = height / 2
}

/**
 * One CPU skill level's numbers. Playtest 0.6.0: "even on the easiest level the CPU fires too rapidly and aims
 * too well", so Easy now waits long between shots, reacts slowly, doesn't lead, and spends energy lazily.
 */
data class AiSkill(
    /** Seconds between fresh decisions. */
    val thinkInterval: Double,
    /** Fires only when the nose is within this many radians of its (noisy) aim heading. */
    val fireTolerance: Double,
    /** How far ahead (s) it checks its own coasting path for planets. */
    val lookAhead: Double,
    /** Danger: its coasting path passes closer than this to a planet's surface (world units). */
    val caution: Double,
    /** Random aim spread (radians, +/-) drawn with each decision. */
    val aimNoise: Double,
    /** Its own minimum pause between shots (s), on top of the weapon's cooldown; 0 = weapon cooldown only. */
    val fireInterval: Double,
    /** Reaction delay: it must hold a lined-up aim for a random time in this range (s) before each shot. */
    val reactionMin: Double,
    val reactionMax: Double,
    /** Aims where the target will be (true) or simply where it is now (false). */
    val leadsTarget: Boolean,
    /** Fires only within this fraction of a shot's or seeker's reach. */
    val rangeFraction: Double,
    /** Lazy spender: fires only with at least this fraction of a full energy bar. */
    val energyFloor: Double,
    /** Least time (s) between two uses of its special (Easy rarely uses it). */
    val specialInterval: Double,
)
