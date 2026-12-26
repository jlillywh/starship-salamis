package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The player manual's ship tables (docs/HOW_TO_PLAY.md) match the game: every ship's hull, special shot count
 * and counters, so a retune can't leave the manual telling players the wrong thing.
 */
class ManualTest {
    private val cfg = Config()
    private val app = File(System.getProperty("user.dir")!!).let { if (it.name == "app") it else File(it, "app") }
    private val manual = File(app.parentFile, "docs/HOW_TO_PLAY.md").readLines()
    private val strings = File(app, "src/main/res/values/strings.xml").readText()

    private fun name(t: ShipType) = t.id.uppercase()

    /** The table cells of the row for ship [t] (the row starts "| NAME:"). */
    private fun row(t: ShipType): List<String> {
        val line = manual.firstOrNull { it.startsWith("| ${name(t)}:") } ?: error("no manual row for ${name(t)}")
        return line.trim().trim('|').split('|').map { it.trim() }
    }

    /** The other fleet's ship whose special is [k]. */
    private fun foeWith(t: ShipType, k: WeaponKind?): String {
        val foes = if (t.side == Side.HUMAN) cfg.alienFleet else cfg.humanFleet
        return name(foes.first { it.special == k })
    }

    @Test
    fun theShipTablesMatchTheGame() {
        for (t in cfg.humanFleet + cfg.alienFleet) {
            val r = row(t)
            assertEquals("${name(t)} hull", t.profile.hull.toString(), r[1])
            // its own main ammo (CEO f3fff019) by the name the game's strings give it
            val ammo = Regex("<string name=\"ammo_${t.side.name.lowercase()}_${t.ammo.id}\">([^<]+)</string>").find(strings)!!.groupValues[1]
            assertTrue("${name(t)} FIRE is $ammo (got ${r[2]})", r[2].startsWith(ammo))
            val strong = r[r.size - 2]; val weak = r[r.size - 1]
            assertEquals("${name(t)} strong vs", foeWith(t, Counters.strongVs(t.special)), strong)
            assertEquals("${name(t)} weak vs", foeWith(t, Counters.weakVs(t.special)), weak)
            if (t.side == Side.HUMAN) assertEquals("${name(t)} shots", cfg.ammoOf(t.special).toString(), r[4])
        }
        assertTrue("both fleets listed", cfg.humanFleet.size + cfg.alienFleet.size == 8)
    }
}
