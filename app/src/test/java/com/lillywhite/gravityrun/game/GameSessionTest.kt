package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.EventType
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.cooldownOf
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.WeaponKind
import com.lillywhite.gravityrun.core.Counters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    private class Recorder : SfxSink {
        val played = mutableListOf<Sfx>()
        var mine: Sfx? = null
        var foe: Sfx? = null
        var foeLevel = 0f
        val thrusting get() = mine != null
        override fun play(s: Sfx) { played += s }
        override fun engines(mine: Sfx?, foe: Sfx?, foeLevel: Float) { this.mine = mine; this.foe = foe; this.foeLevel = foeLevel }
    }

    private val input = TouchControls().apply { layout(2400, 1080) }
    private val sfx = Recorder()
    private val session = GameSession(seed = 5).apply {
        layout = MenuLayout(2400, 1080, 2.75f)
        this.sfx = this@GameSessionTest.sfx
    }
    private val m = session.match
    private val lay = session.layout!!

    /** The player's ship's own main-ammo shot sound. */
    private fun myShot() = Sfx.fire(Side.HUMAN, m.human.ammo.id)

    private fun ticks(seconds: Double) = repeat((seconds / m.cfg.dt).toInt()) { session.tick(input) }
    private fun tapAt(x: Float, y: Float) { input.tap(x, y); session.tick(input) }
    private fun tapRect(r: FloatArray) = tapAt((r[0] + r[2]) / 2, (r[1] + r[3]) / 2)
    /** Tap FLY!, wait out its pressed moment, then LOCK IN the pre-selected weapon on the pick screen. */
    private fun fly() {
        tapRect(lay.fly); ticks(GameSession.FLY_PRESS_TIME + 0.02)
        assertEquals(Screen.PICK, session.screen)
        tapRect(lay.lockIn)
    }

    @Test
    fun startsOnTheTitleWithASilentAttractDuel() {
        assertEquals(Screen.TITLE, session.screen)
        ticks(5.0)
        assertTrue("the attract duel runs", m.time > 4.9)
        assertTrue("the CPUs fly the human ship too", m.human.thrusting || m.shots.any { it.active && it.owner == Side.HUMAN } || m.human.heading != 0.0)
        assertTrue("attract mode is silent", sfx.played.isEmpty())
        assertEquals(0, session.round)
    }

    @Test
    fun pickingASkillThenFlyStartsARoundAgainstThatSkill() {
        tapRect(lay.levels[2])
        assertEquals(AiLevel.ACE, session.settings.level)
        assertEquals(listOf(Sfx.CLICK), sfx.played)
        ticks(1.0)
        fly()
        assertEquals(Screen.PLAYING, session.screen)
        assertEquals(1, session.round)
        assertEquals(AiLevel.ACE, session.cpu.level)
        assertTrue("fresh round", m.time < 0.05 && m.human.hull == m.human.profile.hull)
    }

    @Test
    fun buttonsFlyTheHumanShipAndMakeNoise() {
        fly()
        input.setKey(TouchControls.Button.RIGHT, true)
        input.setKey(TouchControls.Button.THRUST, true)
        input.setKey(TouchControls.Button.FIRE, true)
        val h0 = m.human.heading
        session.tick(input)
        assertTrue(m.human.heading > h0)
        assertTrue(m.human.thrusting)
        assertTrue(sfx.thrusting)
        assertTrue("the blaster's sound", myShot() in sfx.played)
        input.setKey(TouchControls.Button.SPECIAL, true)
        session.tick(input)
        input.setKey(TouchControls.Button.SPECIAL, false)
        assertTrue("SPECIAL plays the picked weapon's sound (${session.humanPick})", Sfx.GLUE in sfx.played)
        input.setKey(TouchControls.Button.THRUST, false)
        session.tick(input)
        assertFalse("the roar stops with the thrust", sfx.thrusting)
    }

    @Test
    fun pauseFreezesTheGameAndResumeOrBackContinues() {
        fly()
        ticks(0.5)
        input.setKey(TouchControls.Button.THRUST, true)
        session.tick(input)
        assertTrue(sfx.thrusting)
        tapAt(lay.pauseX, lay.pauseY)
        assertEquals(Screen.PAUSED, session.screen)
        assertFalse("paused games are silent", sfx.thrusting)
        val t = m.time
        ticks(1.0)
        assertEquals("frozen", t, m.time, 0.0)
        tapRect(lay.resume)
        assertEquals(Screen.PLAYING, session.screen)
        session.requestBack()
        session.tick(input)
        assertEquals("back pauses", Screen.PAUSED, session.screen)
        session.requestBack()
        session.tick(input)
        assertEquals("back again resumes", Screen.PLAYING, session.screen)
        session.requestPause() // app switched away
        session.tick(input)
        assertEquals(Screen.PAUSED, session.screen)
    }

    @Test
    fun quitGoesBackToTheTitle() {
        fly()
        ticks(1.0)
        tapAt(lay.pauseX, lay.pauseY)
        tapRect(lay.quit)
        assertEquals(Screen.TITLE, session.screen)
        assertTrue(m.outcome == Outcome.PLAYING && m.time < 0.02)
    }

    @Test
    fun soundToggleSilencesEverything() {
        tapAt(lay.titleSoundX, lay.titleSoundY)
        assertFalse(session.settings.sound)
        sfx.played.clear()
        fly()
        input.setKey(TouchControls.Button.FIRE, true)
        input.setKey(TouchControls.Button.THRUST, true)
        ticks(1.0)
        assertTrue(sfx.played.isEmpty())
        assertFalse(sfx.thrusting)
    }

    @Test
    fun theScreenShakesOnlyWhenThePlayerIsHurt() {
        fly()
        // Park an alien shot on the human
        fun hitHuman() {
            val shot = m.shots.first { !it.active }
            shot.active = true; shot.owner = Side.ALIEN; shot.life = 1.0
            shot.x = m.human.x; shot.y = m.human.y; shot.vx = m.human.vx; shot.vy = m.human.vy
            m.physics.prime(shot)
            session.tick(input)
        }
        hitHuman()
        assertTrue(session.shakeX != 0.0 || session.shakeY != 0.0)
        assertTrue(Sfx.HIT in sfx.played)
        ticks(0.2)
        assertEquals("a hit's shake is over in 0.15 s", 0.0, session.shakeX, 0.0)
        // The alien being hurt doesn't shake
        val shot = m.shots.first { !it.active }
        shot.active = true; shot.owner = Side.HUMAN; shot.life = 1.0
        shot.x = m.alien.x; shot.y = m.alien.y; shot.vx = m.alien.vx; shot.vy = m.alien.vy
        m.physics.prime(shot)
        session.tick(input)
        assertEquals(0.0, session.shakeX, 0.0)
        // Reduce motion: no shake at all
        session.settings.reduceMotion = true
        hitHuman()
        assertEquals(0.0, session.shakeX, 0.0)
        assertEquals(0.0, session.shakeY, 0.0)
    }

    @Test
    fun tapRestartsOnlyOnceTheResultScreenIsUp() {
        fly()
        m.human.vx = 0.0; m.human.vy = 0.0 // drop into the star
        var guard = 0
        while (m.outcome == Outcome.PLAYING && guard++ < 2000) session.tick(input)
        assertTrue(Sfx.EXPLODE in sfx.played)
        input.tap(5f, 5f)
        session.tick(input)
        assertTrue("too early: ignored", m.outcome != Outcome.PLAYING)
        ticks(Renderer.OVERLAY_DELAY + 0.1)
        assertTrue("and it didn't linger", m.outcome != Outcome.PLAYING)
        input.tap(5f, 5f)
        session.tick(input)
        assertEquals("a new round starts with the weapon pick", Screen.PICK, session.screen)
        tapRect(lay.lockIn)
        assertEquals(Screen.PLAYING, session.screen)
        assertEquals(Outcome.PLAYING, m.outcome)
        assertEquals(2, session.round)
        assertEquals(m.human.profile.hull, m.human.hull)
    }

    @Test
    fun arenaButtonCyclesTheArenasAndFlyUsesTheChoice() {
        val arenas = Arenas.all()
        val s = GameSession(seed = 2, arenas = arenas).apply { layout = MenuLayout(2400, 1080, 2.75f) }
        assertEquals("LONE STAR", s.match.arena.name)
        input.tap((lay.arena[0] + lay.arena[2]) / 2, (lay.arena[1] + lay.arena[3]) / 2)
        s.tick(input)
        assertEquals(1, s.settings.arena)
        assertEquals("GIANT'S WAKE", s.match.arena.name)
        repeat(arenas.size) { // a full lap comes back to the same arena
            input.tap((lay.arena[0] + lay.arena[2]) / 2, (lay.arena[1] + lay.arena[3]) / 2)
            s.tick(input)
        }
        assertEquals("wraps around", 1, s.settings.arena)
        input.tap((lay.fly[0] + lay.fly[2]) / 2, (lay.fly[1] + lay.fly[3]) / 2)
        repeat(20) { s.tick(input) }
        assertEquals(Screen.PICK, s.screen)
        input.tap((lay.lockIn[0] + lay.lockIn[2]) / 2, (lay.lockIn[1] + lay.lockIn[3]) / 2)
        s.tick(input)
        assertEquals(Screen.PLAYING, s.screen)
        assertEquals("GIANT'S WAKE", s.match.arena.name)
        assertEquals(6, s.match.arena.planets.size)
    }

    @Test
    fun aSavedArenaIndexThatNoLongerExistsFallsBackToTheFirst() {
        val s = GameSession(Settings(arena = 9), seed = 1, arenas = Arenas.all())
        assertEquals(0, s.settings.arena)
    }

    @Test
    fun flyShowsPressedBrieflyThenLaunches() {
        tapRect(lay.fly)
        assertEquals("still on the title while FLY! shows pressed", Screen.TITLE, session.screen)
        assertTrue(session.flyPress > 0)
        tapRect(lay.levels[0]) // taps while it's pressed don't change anything
        assertEquals(AiLevel.PILOT, session.settings.level)
        ticks(GameSession.FLY_PRESS_TIME + 0.02)
        assertEquals("FLY! leads to the weapon pick", Screen.PICK, session.screen)
        assertEquals(0.0, session.flyPress, 0.0)
    }

    @Test
    fun keyboardEnterStartsFromTheTitle() {
        session.startGameSoon()
        session.tick(input)
        assertEquals(Screen.PICK, session.screen)
        session.startGameSoon() // Enter again locks in
        session.tick(input)
        assertEquals(Screen.PLAYING, session.screen)
    }

    @Test
    fun cameraFollowsThePlayerAndSnapsOnANewRound() {
        val s = GameSession(seed = 3, arenas = Arenas.all())
        s.startRound()
        val cfg = s.match.cfg
        val maxLead = cfg.camMaxLead * cfg.viewHeight
        repeat((4.0 / cfg.dt).toInt()) {
            s.tick(input)
            if (s.match.human.alive) {
                val off = kotlin.math.hypot(s.camera.offsetX(s.match.human.x), s.camera.offsetY(s.match.human.y))
                assertTrue("player stays near the screen centre ($off)", off < maxLead + 60)
            }
        }
        s.match.human.x = 100.0; s.match.human.y = 100.0
        s.toTitle(); s.startRound()
        assertTrue("new round: camera on the player at once", kotlin.math.hypot(s.camera.offsetX(s.match.human.x), s.camera.offsetY(s.match.human.y)) <= maxLead + 1e-6)
    }

    @Test
    fun weaponsAreLockedInForTheWholeRound() {
        tapRect(lay.fly); ticks(GameSession.FLY_PRESS_TIME + 0.02)
        assertEquals(Screen.PICK, session.screen)
        val alien = session.alienPick
        assertTrue(alien in WeaponKind.PICKABLE)
        tapRect(lay.cards[2]) // RAY LANCE
        assertEquals(WeaponKind.BEAM, session.humanPick)
        ticks(1.0)
        assertEquals("nothing moves on the pick screen", 0.0, m.time, 0.0)
        tapRect(lay.lockIn)
        assertEquals(Screen.PLAYING, session.screen)
        assertEquals(WeaponKind.BEAM, m.human.weapon)
        assertEquals(alien, m.alien.weapon)
        // No way to change it mid-round: the API refuses, taps where the cards were do nothing
        assertFalse(session.pickWeapon(WeaponKind.GLUE))
        for (c in lay.cards) tapRect(c)
        ticks(3.0)
        tapAt(lay.pauseX, lay.pauseY); assertEquals(Screen.PAUSED, session.screen)
        assertFalse(session.pickWeapon(WeaponKind.GLUE))
        tapRect(lay.resume)
        assertEquals(WeaponKind.BEAM, m.human.weapon)
        assertEquals(alien, m.alien.weapon)
        // Until the round ends: then the pick screen comes back, with last round's choice pre-selected
        m.human.vx = 0.0; m.human.vy = 0.0
        var guard = 0
        while (m.outcome == Outcome.PLAYING && guard++ < 4000) session.tick(input)
        ticks(Renderer.OVERLAY_DELAY + 0.1)
        tapAt(5f, 5f)
        assertEquals(Screen.PICK, session.screen)
        if (session.battle.humanShip != null) {
            // The LANCER won: it fights on, no other ship can be chosen
            assertEquals(WeaponKind.BEAM, session.humanPick)
            assertFalse(session.pickWeapon(WeaponKind.BURST))
            tapRect(lay.lockIn)
            assertEquals(WeaponKind.BEAM, m.human.weapon)
        } else {
            // The LANCER was lost: its card can't be picked again, a living ship is chosen instead
            assertFalse(session.pickWeapon(WeaponKind.BEAM))
            assertTrue(session.humanPick != WeaponKind.BEAM)
            assertTrue(session.pickWeapon(WeaponKind.BURST))
            tapRect(lay.lockIn)
            assertEquals(WeaponKind.BURST, m.human.weapon)
        }
    }

    @Test
    fun theAceCountersYourCarriedShipAndBackLeavesThePickScreen() {
        session.settings.level = AiLevel.ACE
        session.startGame()
        session.pickWeapon(WeaponKind.SEEKER)
        session.lockIn()
        // The COURSER wins its bout: it carries over, and the Ace sends the ship that counters it
        m.alien.x = m.arena.planets[0].x; m.alien.y = m.arena.planets[0].y
        session.tick(input)
        assertEquals(Outcome.HUMAN_WINS, m.outcome)
        ticks(Renderer.OVERLAY_DELAY + 0.1)
        tapAt(5f, 5f)
        assertEquals(Screen.PICK, session.screen)
        assertEquals(WeaponKind.SEEKER, session.humanPick)
        val counter = Counters.counterOf(WeaponKind.SEEKER)
        val counterAlive = session.battle.alien.ships.first { it.type.special == counter }.alive
        if (counterAlive) assertEquals("Ace brings the counter to a seeker", counter, session.alienPick)
        else assertTrue("its counter was the ship just lost: another living ship", session.alienShip!!.alive)
        session.requestBack(); session.tick(input)
        assertEquals(Screen.TITLE, session.screen)
    }

    @Test
    fun fireWorksForEveryWeaponInEveryRoundWhileThrusting() {
        // Playtest 0.7.1: "I press shoot and it doesn't seem to fire". The FIRE and THRUST hit boxes are
        // separate and reach past the drawn circle; holding both fires every weapon at once, round after round
        val fx = input.cx[TouchControls.Button.FIRE.ordinal]
        val fy = input.cy[TouchControls.Button.FIRE.ordinal]
        assertEquals(1 shl TouchControls.Button.FIRE.ordinal, input.hit(fx, fy))
        // FIRE's inner edge (towards THRUST, where the hit areas overlap) belongs to FIRE: it used to thrust
        assertEquals(1 shl TouchControls.Button.FIRE.ordinal, input.hit(fx - input.radius * 1.1f, fy))
        assertEquals(1 shl TouchControls.Button.FIRE.ordinal, input.hit(fx - input.radius * 1.17f, fy))
        assertEquals(1 shl TouchControls.Button.THRUST.ordinal, input.hit(input.cx[TouchControls.Button.THRUST.ordinal], fy))
        fly()
        for (round in 1..2) for (k in WeaponKind.PICKABLE) {
            session.startRound(k)
            assertEquals(Screen.PLAYING, session.screen)
            assertEquals("starts with a full bar", m.cfg.energyMax, m.human.energy, 1e-9)
            assertFalse(m.human.overheated)
            input.setKey(TouchControls.Button.THRUST, true)
            input.setKey(TouchControls.Button.FIRE, true)
            session.tick(input)
            assertEquals("$k fires on the first step of round ${session.round}", 1, (0 until m.events.count).count {
                m.events.type[it] == EventType.FIRE && m.events.side[it] == Side.HUMAN
            })
            input.setKey(TouchControls.Button.FIRE, false)
            input.setKey(TouchControls.Button.THRUST, false)
            session.tick(input)
        }
    }

    @Test
    fun aPressThatCannotFireClicksAndFlashesTheButton() {
        fun press(b: TouchControls.Button) { input.setKey(b, true); session.tick(input); input.setKey(b, false); session.tick(input) }
        // FIRE (the blaster), locked out: dud on FIRE
        session.startRound(WeaponKind.GLUE)
        sfx.played.clear()
        press(TouchControls.Button.FIRE)
        assertFalse("a shot that fires is no dud", Sfx.DUD in sfx.played)
        m.human.energy = 0.1; m.human.overheated = true
        ticks(0.5)
        press(TouchControls.Button.FIRE)
        assertTrue("pressing while recharging gives a dud click", Sfx.DUD in sfx.played)
        assertTrue(session.dudFlash > 0 && session.specialDudFlash == 0.0)
        // SPECIAL, clip spent: dud on SPECIAL
        session.startRound(WeaponKind.SEEKER)
        sfx.played.clear()
        repeat(m.cfg.seekerAmmo) { press(TouchControls.Button.SPECIAL); m.shots.forEach { it.active = false }; ticks(m.cfg.cooldownOf(WeaponKind.SEEKER) + 0.05) }
        assertEquals("one shot per press", 0, m.ammoLeft(m.human))
        assertEquals(m.cfg.seekerAmmo, sfx.played.count { it == Sfx.SEEKER })
        assertFalse(Sfx.DUD in sfx.played)
        press(TouchControls.Button.SPECIAL)
        assertTrue("pressing when empty gives a dud click", Sfx.DUD in sfx.played)
        assertTrue("...and flashes that button", session.specialDudFlash > 0 && session.dudFlash == 0.0)
        ticks(GameSession.DUD_FLASH + 0.05)
        assertEquals(0.0, session.specialDudFlash, 1e-9)
        // The blaster still works with the clip empty
        sfx.played.clear()
        press(TouchControls.Button.FIRE)
        assertTrue(myShot() in sfx.played)
    }

    @Test
    fun pressingDuringTheShortPauseIsNotADud() {
        session.startRound(WeaponKind.GLUE)
        sfx.played.clear()
        input.setKey(TouchControls.Button.FIRE, true); session.tick(input)
        input.setKey(TouchControls.Button.FIRE, false); session.tick(input)
        input.setKey(TouchControls.Button.FIRE, true); session.tick(input)
        assertFalse("the pause between shots is normal: the held button fires when it ends", Sfx.DUD in sfx.played)
        ticks(m.cfg.cooldownOf(WeaponKind.BOLT, m.human.profile))
        assertEquals("fired again on its own", 2, sfx.played.count { it == myShot() })
        input.setKey(TouchControls.Button.FIRE, false)
    }

    @Test
    fun holdingFireFliesTheFuseMissileAndLettingGoBlowsItUp() {
        // CEO 2026-12-23: press-and-hold on the phone: touch down launches, lift detonates (with its blast sound);
        // since CEO f3fff019 only the gunships fire the fuse shell (the LANCER carries the RAY LANCE)
        session.startRound(WeaponKind.BEAM)
        sfx.played.clear()
        input.setKey(TouchControls.Button.FIRE, true); session.tick(input)
        assertTrue("touch down launched it", m.liveFuse(m.human) != null)
        assertEquals(1, sfx.played.count { it == Sfx.FIRE_FUSE_HUMAN })
        ticks(0.4)
        assertTrue("still flying while the finger stays down", m.liveFuse(m.human) != null)
        input.setKey(TouchControls.Button.FIRE, false); session.tick(input)
        assertTrue("lifting the finger blew it up", m.liveFuse(m.human) == null && m.blastCount > 0)
        assertTrue("with a bang", Sfx.BURST in sfx.played)
        assertFalse(Sfx.DUD in sfx.played)
    }

    @Test
    fun theTitleDuelStartsAgainAfterEachWinAndStaysSilent() {
        // Coverage gap (night 2026-12-23): the attract duel behind the title must never end
        var ended = false
        var restarted = false
        var t = 0.0
        while (t < 240.0 && !restarted) {
            session.tick(input); t += m.cfg.dt
            if (session.match.outcome != Outcome.PLAYING) ended = true
            else if (ended) restarted = true
        }
        assertTrue("the CPU duel finished once", ended)
        assertTrue("and started again", restarted)
        assertEquals(Screen.TITLE, session.screen)
        assertTrue("the title duel makes no sound", sfx.played.isEmpty())
    }

    @Test
    fun thePausePanelTogglesSoundAndResumes() {
        fly()
        session.requestBack(); session.tick(input)
        assertEquals(Screen.PAUSED, session.screen)
        val before = session.settings.sound
        tapAt(lay.panelSoundX, lay.panelSoundY)
        assertEquals("sound toggled from the pause panel", !before, session.settings.sound)
        assertEquals(Screen.PAUSED, session.screen)
        tapRect(lay.resume)
        assertEquals(Screen.PLAYING, session.screen)
    }

    @Test
    fun eachShipTypeFiresWithItsOwnSoundAndRoarsWithItsOwnEngine() {
        // CEO bd14e69d: distinct weapon and propulsion sounds for each ship
        val shots = mutableMapOf<String, Sfx>()
        val engines = mutableMapOf<String, Sfx>()
        for (w in WeaponKind.PICKABLE) {
            session.startRound(w)
            sfx.played.clear()
            input.setKey(TouchControls.Button.THRUST, true)
            input.setKey(TouchControls.Button.FIRE, true)
            session.tick(input)
            input.setKey(TouchControls.Button.THRUST, false)
            input.setKey(TouchControls.Button.FIRE, false)
            val id = m.human.type!!.id
            val shot = sfx.played.first { it.name.startsWith("FIRE_") }
            assertEquals("$id plays its own ammo's shot", myShot(), shot)
            shots[id] = shot
            engines[id] = sfx.mine!!
            session.tick(input)
            assertEquals("$id's engine stops with the thrust", null, sfx.mine)
        }
        assertEquals("the lancer's fuse shell", Sfx.FIRE_FUSE_HUMAN, shots["lancer"])
        assertEquals(shots.size, shots.values.toSet().size)
        assertEquals(engines.size, engines.values.toSet().size)
        // and the whole fleets, both sides: no two ship types share a shot or an engine
        val all = Side.values().flatMap { m.cfg.fleet(it) }
        assertEquals(all.size, all.map { Sfx.fire(it.side, it.ammo.id) }.toSet().size)
        assertEquals(all.size, all.map { Sfx.engine(it.side, it.id) }.toSet().size)
        assertTrue(all.all { Sfx.engine(it.side, it.id).loops })
    }

    @Test
    fun theCpusEngineIsHeardOnlyWhenItThrustsNearby() {
        session.startRound()
        val h = m.human
        val a = m.alien
        a.x = h.x + 300; a.y = h.y
        a.thrusting = true
        assertEquals(m.cfg.foeEngineMix.toFloat(), session.foeEngineLevel(), 1e-6f)
        a.x = h.x + 1000
        val mid = session.foeEngineLevel()
        assertTrue("fainter further away ($mid)", mid > 0f && mid < m.cfg.foeEngineMix)
        a.x = h.x + m.cfg.foeEngineFar + 10
        assertEquals("out of earshot", 0f, session.foeEngineLevel(), 0f)
        a.x = h.x + 300
        a.thrusting = false
        assertEquals("coasting is silent", 0f, session.foeEngineLevel(), 0f)
        // through the world's wrap edge too: just across the seam is close
        a.thrusting = true
        h.x = 10.0; a.x = m.cfg.width - 10.0; a.y = h.y
        assertEquals(m.cfg.foeEngineMix.toFloat(), session.foeEngineLevel(), 1e-6f)
        // and the sink gets the CPU's ship type's engine at that level
        a.thrusting = true
        session.tick(input)
        if (a.thrusting) {
            assertEquals(Sfx.engine(Side.ALIEN, a.type?.id), sfx.foe)
            assertTrue(sfx.foeLevel > 0f)
        }
        session.settings.sound = false
        session.tick(input)
        assertEquals("sound off silences both engines", null, sfx.foe)
        assertEquals(null, sfx.mine)
    }
}
