package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arenas
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.Sfx
import com.lillywhite.gravityrun.core.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    private class Recorder : SfxSink {
        val played = mutableListOf<Sfx>()
        var thrusting = false
        override fun play(s: Sfx) { played += s }
        override fun thrust(on: Boolean) { thrusting = on }
    }

    private val input = TouchControls().apply { layout(2400, 1080) }
    private val sfx = Recorder()
    private val session = GameSession(seed = 5).apply {
        layout = MenuLayout(2400, 1080, 2.75f)
        this.sfx = this@GameSessionTest.sfx
    }
    private val m = session.match
    private val lay = session.layout!!

    private fun ticks(seconds: Double) = repeat((seconds / m.cfg.dt).toInt()) { session.tick(input) }
    private fun tapAt(x: Float, y: Float) { input.tap(x, y); session.tick(input) }
    private fun tapRect(r: FloatArray) = tapAt((r[0] + r[2]) / 2, (r[1] + r[3]) / 2)
    /** Tap FLY! and wait out its pressed moment. */
    private fun fly() { tapRect(lay.fly); ticks(GameSession.FLY_PRESS_TIME + 0.02) }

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
        assertTrue("fresh round", m.time < 0.05 && m.human.hull == m.cfg.hull)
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
        assertTrue(Sfx.FIRE_HUMAN in sfx.played)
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
        assertEquals(Outcome.PLAYING, m.outcome)
        assertEquals(2, session.round)
        assertEquals(m.cfg.hull, m.human.hull)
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
        assertEquals(Screen.PLAYING, session.screen)
        assertEquals(0.0, session.flyPress, 0.0)
    }

    @Test
    fun keyboardEnterStartsFromTheTitle() {
        session.startGameSoon()
        session.tick(input)
        assertEquals(Screen.PLAYING, session.screen)
    }

    @Test
    fun cameraFollowsThePlayerAndSnapsOnANewRound() {
        val s = GameSession(seed = 3, arenas = Arenas.all())
        s.startGame()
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
        s.toTitle(); s.startGame()
        assertTrue("new round: camera on the player at once", kotlin.math.hypot(s.camera.offsetX(s.match.human.x), s.camera.offsetY(s.match.human.y)) <= maxLead + 1e-6)
    }
}
