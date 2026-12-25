package com.lillywhite.gravityrun.core

/**
 * One ship type in a side's fleet (CEO, 2026-12-22: "each ship type has its own fixed weaponry"): the blaster
 * every ship carries plus this type's own [special], flown with this type's [profile]. Names and art are keyed
 * by [id] (strings `ship_<id>`, drawables `ship_<side>_<id>`).
 */
data class ShipType(val id: String, val side: Side, val special: WeaponKind, val profile: ShipProfile)

/** A ship in a fleet: fresh on the bench, carried over (hull and clip as its last bout left them), or lost. */
class FleetShip(val type: ShipType) {
    var hull = type.profile.hull
        internal set
    var ammoUsed = 0
        internal set
    var alive = true
        internal set
}

/** One side's fleet for a match. */
class Fleet(val side: Side, types: List<ShipType>) {
    val ships: List<FleetShip> = types.map { FleetShip(it) }
    fun remaining(): List<FleetShip> = ships.filter { it.alive }
    val defeated get() = ships.none { it.alive }
}

/**
 * A fleet battle: a series of 1-v-1 [Match] bouts until one side's whole fleet is gone. Before each bout every
 * side without a ship in play picks one of its living ships (the CPU first, so the player can counter-pick);
 * the bout winner stays in, carrying its hull and special clip into the next bout; the loser's ship is lost; a
 * bout where both ships die loses both. Pure rules, no Android; GameSession drives it.
 */
class FleetBattle(val cfg: Config = Config()) {
    val human = Fleet(Side.HUMAN, cfg.humanFleet)
    val alien = Fleet(Side.ALIEN, cfg.alienFleet)
    /** The ship each side has in play (carried over or picked); null = that side must pick. */
    var humanShip: FleetShip? = null
        private set
    var alienShip: FleetShip? = null
        private set
    /** Bouts started so far. */
    var bout = 0
        private set
    /** True between [startBout] and [endBout]. */
    var inBout = false
        private set
    /** The last finished bout's outcome (PLAYING before the first ends). */
    var lastBout = Outcome.PLAYING
        private set

    /** Where each side's ship was when the last bout ended (NaN before the first ends), CEO 4c47a2b4. */
    var humanEndX = Double.NaN; private set
    var humanEndY = Double.NaN; private set
    var alienEndX = Double.NaN; private set
    var alienEndY = Double.NaN; private set

    fun fleet(side: Side) = if (side == Side.HUMAN) human else alien
    fun current(side: Side) = if (side == Side.HUMAN) humanShip else alienShip

    /** The match result: a side wins when the other's fleet is gone; both gone together is a draw. */
    val outcome: Outcome get() = when {
        human.defeated && alien.defeated -> Outcome.DRAW
        human.defeated -> Outcome.ALIEN_WINS
        alien.defeated -> Outcome.HUMAN_WINS
        else -> Outcome.PLAYING
    }

    /** True if [side] has to pick a ship before the next bout (it has none in play but still has living ships). */
    fun needsPick(side: Side) = !inBout && current(side) == null && !fleet(side).defeated

    /** True if [ship] may be chosen by [side] now: its side has to pick and the ship is a living member of it. */
    fun canChoose(side: Side, ship: FleetShip) = needsPick(side) && ship.alive && ship in fleet(side).ships

    fun choose(side: Side, ship: FleetShip): Boolean {
        if (!canChoose(side, ship)) return false
        if (side == Side.HUMAN) humanShip = ship else alienShip = ship
        return true
    }

    /** Both sides have a ship in play and the match isn't over. */
    fun ready() = !inBout && outcome == Outcome.PLAYING && humanShip != null && alienShip != null

    /** Puts both chosen ships into [match] (type, profile, special, carried hull and clip) and resets it. */
    fun startBout(match: Match): Boolean {
        if (!ready()) return false
        load(match.human, humanShip!!)
        load(match.alien, alienShip!!)
        match.reset()
        if (cfg.carryPositions && !humanEndX.isNaN()) {
            // the last bout's winner goes first, where it is; on a draw the player's side does
            if (lastBout == Outcome.ALIEN_WINS) match.placeCarried(Side.ALIEN, alienEndX, alienEndY, humanEndX, humanEndY)
            else match.placeCarried(Side.HUMAN, humanEndX, humanEndY, alienEndX, alienEndY)
        }
        match.human.hull = humanShip!!.hull; match.human.ammoUsed = humanShip!!.ammoUsed
        match.alien.hull = alienShip!!.hull; match.alien.ammoUsed = alienShip!!.ammoUsed
        bout++
        inBout = true
        return true
    }

    private fun load(s: Ship, f: FleetShip) {
        s.type = f.type
        s.profile = f.type.profile
        s.weapon = f.type.special
    }

    /**
     * Settles a finished bout from [match] (call once, when its outcome is decided): the winner keeps its hull
     * and clip as they are now; a destroyed ship is lost. False if no bout is running or it isn't over yet.
     */
    fun endBout(match: Match): Boolean {
        if (!inBout || match.outcome == Outcome.PLAYING) return false
        humanEndX = match.human.x; humanEndY = match.human.y
        alienEndX = match.alien.x; alienEndY = match.alien.y
        settle(match.human, humanShip!!, match.outcome != Outcome.HUMAN_WINS)
        settle(match.alien, alienShip!!, match.outcome != Outcome.ALIEN_WINS)
        if (!humanShip!!.alive) humanShip = null
        if (!alienShip!!.alive) alienShip = null
        lastBout = match.outcome
        inBout = false
        return true
    }

    private fun settle(s: Ship, f: FleetShip, lost: Boolean) {
        if (lost) { f.alive = false; f.hull = 0; return }
        f.hull = s.hull.coerceAtLeast(1)
        f.ammoUsed = s.ammoUsed
    }
}

/**
 * The CPU's ship for the next bout, from its living ships. Ace counters the player's ship when it is known (the
 * player's winner carried over): the type whose special beats it; otherwise, and on Cadet and Pilot, at random.
 */
fun chooseCpuShip(level: AiLevel, rng: java.util.Random, mine: List<FleetShip>, foe: ShipType?): FleetShip? {
    val alive = mine.filter { it.alive }
    if (alive.isEmpty()) return null
    if (level == AiLevel.ACE && foe != null) {
        val counter = Counters.counterOf(foe.special)
        alive.firstOrNull { it.type.special == counter }?.let { return it }
    }
    return alive[rng.nextInt(alive.size)]
}
