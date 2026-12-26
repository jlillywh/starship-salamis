package com.lillywhite.gravityrun.core

/**
 * Sets a crash report's moment up again headless (ROADMAP Next: replay tool). The report's `game:` section
 * (GameSession.crashState) names the arena, the match time (so moons are where they were) and both ships'
 * type, position, velocity, heading, hull, shield, energy, special shots used and fire state (held FIRE,
 * armed fuse, lockout, cooldowns); shots in flight are listed too. [restore] builds a [Match] in that state,
 * ready to [Match.step] with pilots.
 */
object CrashSnapshot {
    private val ARENA = Regex("""^arena: (.+) \((\d+)\)$""")
    private val SHOT = Regex("""^shot: (\w+) (\w+) at (\S+) (\S+) v (\S+) (\S+) life (\S+) heading (\S+)$""")
    private val FIRE = Regex("""^(human|alien) fire: down (\w+) armed (\w+) overheated (\w+) cooldown (\S+) special (\S+)$""")
    private val TIME = Regex("""match time (\S+) s""")
    private val SHIP = Regex(
        """^(human|alien) ship: (\S+) at (\S+) (\S+) v (\S+) (\S+) heading (\S+) hull (\d+) alive (\w+) shield (\S+) energy (\S+) used (\d+)$""")

    /** The match the report describes, on the arena of that name from [arenas]; null if the report has no game section. */
    fun restore(report: String, arenas: List<Arena>, cfg: Config = Config()): Match? {
        val lines = report.substringAfter("\ngame:\n", "").lines()
        val arenaName = lines.firstNotNullOfOrNull { ARENA.find(it)?.groupValues?.get(1) } ?: return null
        val arena = arenas.firstOrNull { it.name == arenaName } ?: return null
        val m = Match(cfg, arena)
        var ships = 0
        for (l in lines) {
            val g = SHIP.find(l)?.groupValues ?: continue
            val s = if (g[1] == "human") m.human else m.alien
            val fleet = if (g[1] == "human") cfg.humanFleet else cfg.alienFleet
            fleet.firstOrNull { it.id == g[2] }?.let { s.fly(it) }
            ships++
        }
        if (ships < 2) return null
        m.reset() // arena spawns and full energy first, then the report's numbers on top
        lines.firstNotNullOfOrNull { TIME.find(it)?.groupValues?.get(1)?.toDoubleOrNull() }?.let {
            m.setClock(it) // moons where they were
        }
        for (l in lines) {
            val g = SHIP.find(l)?.groupValues ?: continue
            val s = if (g[1] == "human") m.human else m.alien
            s.x = g[3].toDouble(); s.y = g[4].toDouble(); s.vx = g[5].toDouble(); s.vy = g[6].toDouble()
            s.heading = g[7].toDouble(); s.hull = g[8].toInt(); s.alive = g[9].toBoolean()
            s.shield = g[10].toDouble(); s.energy = g[11].toDouble(); s.ammoUsed = g[12].toInt()
            m.physics.prime(s)
        }
        for (l in lines) {
            val g = FIRE.find(l)?.groupValues ?: continue
            val s = if (g[1] == "human") m.human else m.alien
            s.fireWasDown = g[2].toBoolean(); s.fuseArmed = g[3].toBoolean(); s.overheated = g[4].toBoolean()
            s.cooldown = g[5].toDouble(); s.specialCooldown = g[6].toDouble()
        }
        var slot = 0
        for (l in lines) {
            val g = SHOT.find(l)?.groupValues ?: continue
            if (slot >= m.shots.size) break
            val kind = WeaponKind.values().firstOrNull { it.name == g[1] } ?: continue
            val owner = Side.values().firstOrNull { it.name == g[2] } ?: continue
            val sh = m.shots[slot++]
            sh.active = true; sh.kind = kind; sh.owner = owner
            sh.x = g[3].toDouble(); sh.y = g[4].toDouble(); sh.vx = g[5].toDouble(); sh.vy = g[6].toDouble()
            sh.life = g[7].toDouble(); sh.heading = g[8].toDouble()
            // its weapon's numbers: the owner's main ammo, or the special's
            val a = (if (owner == Side.HUMAN) m.human else m.alien).ammo
            if (kind == a.kind) { sh.radius = a.radius; sh.damage = a.damage; sh.maxLife = a.life; sh.ammoId = a.id }
            else { sh.radius = cfg.projectileRadius(kind); sh.damage = cfg.damageOf(kind); sh.maxLife = cfg.projectileLife(kind); sh.ammoId = "" }
            m.physics.prime(sh)
        }
        return m
    }
}
