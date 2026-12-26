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
     * One screen at zoom 1: the camera shows [viewHeight] world units top to bottom times its speed zoom
     * ([camZoomNear]..[camZoomFar]); wider phones see more to the sides.
     */
    val viewWidth: Double = 1600.0,
    val viewHeight: Double = 900.0,
    /**
     * The CPU's engine sound (CEO bd14e69d): heard at full [foeEngineMix] of its volume within [foeEngineNear] u,
     * fading (squared) to silence at [foeEngineFar] u, about a screen away, so a ship you can't see is barely heard.
     */
    val foeEngineNear: Double = 500.0,
    val foeEngineFar: Double = 1600.0,
    val foeEngineMix: Double = 0.6,
    /** Camera look-ahead: it leads the ship by its velocity times this (s), up to [camMaxLead] x viewHeight. */
    val camLead: Double = 0.6,
    val camMaxLead: Double = 0.22,
    /** Camera smoothing time constant (s): how quickly it catches up with the ship plus look-ahead. */
    val camLag: Double = 0.25,
    /**
     * Speed zoom (Jason's 2026-12-22 list): the view shows [viewHeight] x zoom world units top to bottom; zoom
     * eases from [camZoomNear] when the ship is still to [camZoomFar] at [camZoomSpeed] u/s and faster, with
     * smoothing time [camZoomLag] (s), so speeding up opens the view and slowing down closes in.
     */
    val camZoomNear: Double = 0.75,
    val camZoomFar: Double = 1.1,
    val camZoomSpeed: Double = 420.0,
    val camZoomLag: Double = 0.9,
    /** M5: moons ride their circles (false = every moon stays where it starts, as a fixed planet). */
    val moonsMove: Boolean = true,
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
    /**
     * Each side's ship (CEO, 2026-12-22: not identical; each fits its look, balanced so neither side wins more
     * often, checked by BalanceTest: Ace vs Ace over 192 rounds, human win rate 45-55%). Humans: a light,
     * nimble rocket with a quick-cycling blaster (more thrust, quicker turn, 0.4 s between shots, 5 hull).
     * Aliens: a heavy, tough bloom (6 hull, sluggish turn and thrust, 0.5 s between shots). Hull decides most
     * duels, so the human's faster blaster is what pays for the alien's extra hull point.
     */
    val humanShip: ShipProfile = ShipProfile(thrust = 240.0, turnRate = 4.1, hull = 5, recharge = 0.28, blasterPause = 0.4),
    val alienShip: ShipProfile = ShipProfile(thrust = 200.0, turnRate = 2.8, hull = 6, recharge = 0.28, blasterPause = 0.5),
    /**
     * Weapon energy (playtest 0.2.0: "firing is too easy"). The bar holds [energyMax]; each shot costs
     * [shotEnergy]; it refills at each ship's [ShipProfile.recharge] per second. When a shot leaves too little for another, the
     * blaster locks out until the bar is completely full again. Defaults: 4 quick shots empty it, the lockout
     * lasts about 3 s, and firing about once every 0.8 s never locks out.
     */
    val energyMax: Double = 1.0,
    val shotEnergy: Double = 0.22,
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
    /**
     * CEO 4c47a2b4: bouts after the first start each ship where its side's ship was when the last bout ended
     * (the winner where it is, the newcomer where its side's ship went down), not at the arena's spawn points.
     * Each carried spot must be safe: at least [spawnClearance] from every planet surface, at least
     * [spawnMinSeparation] from the other ship, and a [spawnSafeSeconds] coast in orbit from it must not crash; if
     * not, the nearest safe spot (rings of [spawnSearchStep] out to [spawnSearchMax]) is used, else the arena spawn.
     * Ships starting within [spawnShieldRange] of each other are shielded (no damage) for [spawnShieldSeconds].
     * Balance (BalanceTest.carrySweep, 3 seeds x 200 CPU fleet battles): carrying spots with a 300 u gap gave the
     * nimbler human fleet 58% of battles (48% with fixed spawns); a 2000 u gap (just off screen, the CPU arrow
     * shows it) brings it back to 49%.
     */
    val carryPositions: Boolean = true,
    val spawnClearance: Double = 90.0,
    val spawnMinSeparation: Double = 2000.0,
    val spawnSafeSeconds: Double = 2.0,
    val spawnSearchStep: Double = 60.0,
    val spawnSearchMax: Double = 3500.0,
    val spawnShieldRange: Double = 2800.0,
    val spawnShieldSeconds: Double = 1.5,

    /** M3 weapons: every weapon number (see [WeaponStats]). */
    val weapons: WeaponStats = WeaponStats(),
    /**
     * Every ship has two weapons (CEO, 2026-12-22: "regular ammo reloads, big-weapon ammo doesn't"): the
     * [primary] blaster on FIRE, on the recharging energy bar, and the special picked for the round on
     * SPECIAL, with a fixed clip of this many shots, no reload, refilled each new round. The blaster always
     * works, so a round never stalls with both sides empty; the clip is a few decisive shots to spend wisely.
     */
    /**
     * The FIRE-button weapon. Since CEO 2026-12-23: [WeaponKind.FUSE], the press-and-hold missile (press to
     * launch, release to detonate). [WeaponKind.BOLT] is the earlier auto-fire blaster (hold = a shot every
     * blaster pause); set it here to switch back.
     */
    val primary: WeaponKind = WeaponKind.FUSE,
    /**
     * CEO playtest 2026-12-23 ("slow combat so Jason survives longer"): every ship's blaster pause is its
     * profile's [ShipProfile.blasterPause] times this (1.75: e.g. COURSER 0.40 -> 0.70 s between shots).
     */
    val blasterPauseScale: Double = 1.75,
    /**
     * Main ammunition per role (CEO f3fff019): scouts fire fast short-range needles, all-rounders the standard
     * bolt, gunships keep the press-and-hold fuse missile (CEO 5574395a), heavies a slow 2-damage slug. Each
     * human/alien role pair shares its numbers and differs in look. Balance: BalanceTest (45-55%, types 35-65%).
     */
    val needleAmmo: Ammo = Ammo("needle", WeaponKind.BOLT, speed = 640.0, life = 1.0, radius = 4.0, damage = 1, energy = 0.12, maxLive = 6, pauseScale = 0.6),
    val boltAmmo: Ammo = Ammo("bolt", WeaponKind.BOLT, speed = 480.0, life = 1.5, radius = 5.0, damage = 1, energy = 0.22, maxLive = 4, pauseScale = 0.85),
    val slugAmmo: Ammo = Ammo("slug", WeaponKind.BOLT, speed = 360.0, life = 1.7, radius = 9.0, damage = 2, energy = 0.40, maxLive = 2, pauseScale = 1.4),
    val glueAmmo: Int = 3,
    val seekerAmmo: Int = 4,
    val beamAmmo: Int = 5,
    val burstAmmo: Int = 5,

    /**
     * Fleet battles (CEO, 2026-12-22): each side's four ship types, each with its own profile and fixed special.
     * The all-rounders (COURSER, LEECHMAW) fly the standard [humanShip] / [alienShip]; the others trade speed
     * for toughness around them. Paired by special (DART/SPORELING glue, COURSER/LEECHMAW seeker, LANCER/BLINKER
     * beam, BULWARK/WAILBELL burst), each pair keeps the standard human-vs-alien trade, checked by BalanceTest.
     */
    val humanFleet: List<ShipType> = listOf(
        ShipType("dart", Side.HUMAN, WeaponKind.GLUE, ShipProfile(thrust = 265.0, turnRate = 4.5, hull = 5, recharge = 0.30, blasterPause = 0.36), needleAmmo),
        ShipType("courser", Side.HUMAN, WeaponKind.SEEKER, humanShip.copy(hull = 6, blasterPause = 0.42), boltAmmo),
        ShipType("lancer", Side.HUMAN, WeaponKind.BEAM, ShipProfile(thrust = 230.0, turnRate = 3.9, hull = 6, recharge = 0.28, blasterPause = 0.395), fuseAmmoOf(weapons)),
        ShipType("bulwark", Side.HUMAN, WeaponKind.BURST, ShipProfile(thrust = 212.0, turnRate = 3.5, hull = 6, recharge = 0.26, blasterPause = 0.485), slugAmmo),
    ),
    val alienFleet: List<ShipType> = listOf(
        ShipType("sporeling", Side.ALIEN, WeaponKind.GLUE, ShipProfile(thrust = 225.0, turnRate = 3.1, hull = 6, recharge = 0.30, blasterPause = 0.52), needleAmmo),
        ShipType("leechmaw", Side.ALIEN, WeaponKind.SEEKER, alienShip.copy(blasterPause = 0.66), boltAmmo),
        ShipType("blinker", Side.ALIEN, WeaponKind.BEAM, ShipProfile(thrust = 195.0, turnRate = 2.8, hull = 7, recharge = 0.28, blasterPause = 0.52), fuseAmmoOf(weapons)),
        ShipType("wailbell", Side.ALIEN, WeaponKind.BURST, ShipProfile(thrust = 195.0, turnRate = 2.8, hull = 6, recharge = 0.30, blasterPause = 0.44), slugAmmo),
    ),

    /** CPU skill tuning per level (see [AiSkill]); Cadet = Easy, Pilot = Normal, Ace = Hard. */
    val aiCadet: AiSkill = AiSkill(
        thinkInterval = 0.15, fireTolerance = 0.12, lookAhead = 1.4, caution = 64.0, aimNoise = 0.45,
        fireInterval = 7.0, reactionMin = 0.5, reactionMax = 0.8, leadsTarget = false, rangeFraction = 0.65,
        energyFloor = 0.6, specialInterval = 16.0, fuseEarly = 260.0, fuseInterval = 9.0,
    ),
    val aiPilot: AiSkill = AiSkill(
        thinkInterval = 0.15, fireTolerance = 0.10, lookAhead = 1.4, caution = 64.0, aimNoise = 0.08,
        fireInterval = 3.5, reactionMin = 0.25, reactionMax = 0.4, leadsTarget = true, rangeFraction = 1.0,
        energyFloor = 0.3, specialInterval = 7.0, fuseEarly = 110.0, fuseInterval = 8.0,
    ),
    val aiAce: AiSkill = AiSkill(
        thinkInterval = 0.05, fireTolerance = 0.05, lookAhead = 1.8, caution = 72.0, aimNoise = 0.02,
        fireInterval = 1.4, reactionMin = 0.0, reactionMax = 0.0, leadsTarget = true, rangeFraction = 1.0,
        energyFloor = 0.0, specialInterval = 3.5,
    ),
) {
    /** Special shots per round for [k] (0 for the blaster, which runs on energy). */
    fun ammoOf(k: WeaponKind): Int = when (k) {
        WeaponKind.GLUE -> glueAmmo
        WeaponKind.SEEKER -> seekerAmmo
        WeaponKind.BEAM -> beamAmmo
        WeaponKind.BURST -> burstAmmo
        WeaponKind.BOLT, WeaponKind.FUSE -> 0
    }

    /** The press-and-hold fuse missile as an [Ammo] (its numbers live in [WeaponStats]). */
    fun fuseAmmo() = fuseAmmoOf(weapons)

    /** A bare duel's FIRE ammo (no ship type): [primary]'s, from the classic numbers. */
    fun defaultAmmo(): Ammo = if (primary == WeaponKind.FUSE) fuseAmmo()
        else Ammo("bolt", WeaponKind.BOLT, muzzleSpeed, shotLife, shotRadius, shotDamage, shotEnergy, maxShotsPerShip)

    fun ship(side: Side): ShipProfile = if (side == Side.HUMAN) humanShip else alienShip

    fun fleet(side: Side): List<ShipType> = if (side == Side.HUMAN) humanFleet else alienFleet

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
    /**
     * Nervous fuse release: lets go of FIRE as soon as the shell is within a random extra 0..[fuseEarly] u of
     * the blast core (drawn per shell), so an easier pilot often blows it short. (Letting go late doesn't
     * work: on a straight course the shell just reaches the hull and goes off on contact, a full hit.)
     */
    val fuseEarly: Double = 0.0,
    /** Least time (s) between two fuse-missile launches (the splash forgives a near miss, so it fires rarer). */
    val fuseInterval: Double = 0.0,
)

/**
 * One side's ship performance: thrust (u/s^2), turn rate (rad/s), hull points, blaster recharge (bar/s) and
 * the blaster's minimum pause between shots (s; playtest 0.2.0: 0.3 s let you spray a barrage).
 */
data class ShipProfile(val thrust: Double, val turnRate: Double, val hull: Int, val recharge: Double, val blasterPause: Double)
