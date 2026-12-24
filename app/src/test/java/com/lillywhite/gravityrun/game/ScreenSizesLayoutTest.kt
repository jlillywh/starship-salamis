package com.lillywhite.gravityrun.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Night item 3/5 (2026-12-23): the HUD, touch buttons and menus fit and stay usable on phones, 7-12 inch
 * tablets (portrait and landscape) and desktop windows. Pure layout math, no rendering.
 */
class ScreenSizesLayoutTest {
    data class Screen(val name: String, val w: Int, val h: Int, val density: Float)

    private val screens = listOf(
        Screen("phone 20:9 landscape", 2400, 1080, 2.75f),
        Screen("phone 20:9 portrait", 1080, 2400, 2.75f),
        Screen("small phone landscape", 1600, 720, 2f),
        Screen("7 inch landscape", 1536, 900, 1.5f),
        Screen("7 inch portrait", 900, 1536, 1.5f),
        Screen("10 inch landscape", 2560, 1600, 2f),
        Screen("10 inch portrait", 1600, 2560, 2f),
        Screen("12 inch 4:3 landscape", 2732, 2048, 2f),
        Screen("12 inch 4:3 portrait", 2048, 2732, 2f),
        Screen("desktop 1280x720", 1280, 720, 720 / 393f),
        Screen("desktop 1920x1080", 1920, 1080, 1080 / 393f),
        Screen("desktop 800x600", 800, 600, 600 / 393f),
    )

    private fun inside(r: FloatArray, s: Screen) = r[0] >= 0 && r[1] >= 0 && r[2] <= s.w && r[3] <= s.h
    private fun apart(a: FloatArray, b: FloatArray) = a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]

    @Test
    fun landscapePhonesKeepTheirLayout() {
        // the phone layout every earlier render and test was made with: the unit is the height
        assertEquals(1080f, MenuLayout.uiHeight(2400, 1080, 2.75f), 0f)
        assertEquals(720f, MenuLayout.uiHeight(1600, 720, 2f), 0f)
        val t = TouchControls().apply { layout(2400, 1080, 2.75f) }
        val old = TouchControls().apply { layout(2400, 1080) }
        for (i in 0 until 5) { assertEquals(old.cx[i], t.cx[i], 0f); assertEquals(old.cy[i], t.cy[i], 0f) }
        assertEquals(1080 * 0.105f, t.radius, 1e-3f)
    }

    @Test
    fun theUiUnitIsTheShortSideCappedOnBigTablets() {
        assertEquals(1080f, MenuLayout.uiHeight(1080, 2400, 2.75f), 0f)
        assertEquals("10 inch: capped at ${MenuLayout.UI_MAX_DP} dp", 1000f, MenuLayout.uiHeight(2560, 1600, 2f), 0f)
        assertEquals(1000f, MenuLayout.uiHeight(1600, 2560, 2f), 0f)
    }

    @Test
    fun flightButtonsAreThumbSizedInsideTheScreenAndNeverOverlap() {
        for (s in screens) {
            val t = TouchControls().apply { layout(s.w, s.h, s.density) }
            for (i in 0 until 5) {
                val ring = t.rad[i] * 1.17f
                assertTrue("${s.name}: button $i on screen", t.cx[i] - ring >= 0 && t.cx[i] + ring <= s.w &&
                    t.cy[i] - ring >= 0 && t.cy[i] + ring <= s.h)
                for (j in i + 1 until 5) {
                    val d = Math.hypot((t.cx[i] - t.cx[j]).toDouble(), (t.cy[i] - t.cy[j]).toDouble())
                    assertTrue("${s.name}: buttons $i and $j apart", d >= (t.rad[i] + t.rad[j]) * 1.0)
                }
            }
            val dp = t.radius / s.density
            // main buttons at least the 48 dp touch target across, and never bigger than a palm on tablets
            assertTrue("${s.name}: radius $dp dp", dp >= 24f && dp <= 56f)
            assertTrue("${s.name}: special at least 48 dp across", t.rad[TouchControls.Button.SPECIAL.ordinal] * 2 / s.density >= 48f)
        }
    }

    @Test
    fun hudPiecesSitInTheTopCornersWithoutOverlap() {
        for (s in screens) {
            val l = MenuLayout(s.w, s.h, s.density)
            val t = TouchControls().apply { layout(s.w, s.h, s.density) }
            for (r in arrayOf(l.playerBar, l.cpuBar, l.minimap)) assertTrue("${s.name}: on screen", inside(r, s))
            // beside the player's block, clear of the alien's, or (narrow screens) under the player's block
            val beside = l.minimap[0] > l.playerBar[2] &&
                l.minimap[2] + l.ui * 0.04f <= s.w - l.ui * MenuLayout.HUD_PAD - l.ui * MenuLayout.ALIEN_BLOCK
            val under = l.minimap[1] > l.playerBar[3] && l.minimap[2] < s.w / 2f
            assertTrue("${s.name}: minimap placed", beside || under)
            assertTrue("${s.name}: minimap left of the CPU bar", l.minimap[2] < l.cpuBar[0])
            assertTrue("${s.name}: minimap above the flight buttons' band", l.minimap[3] < s.h * 0.5f)
            assertTrue("${s.name}: minimap readable (${l.minimap[2] - l.minimap[0]} px)", (l.minimap[2] - l.minimap[0]) / s.density >= 60f)
            assertTrue("${s.name}: HUD in the top part", l.playerBar[3] < s.h * 0.25f)
            // the pause button is on screen and clear of SPECIAL (the highest flight button)
            assertTrue(l.pauseX + l.pauseR <= s.w && l.pauseY - l.pauseR >= 0)
            val sp = TouchControls.Button.SPECIAL.ordinal
            assertTrue("${s.name}: pause clear of SPECIAL", t.cy[sp] - t.rad[sp] * 1.17f > l.pauseY + l.pauseR)
        }
    }

    @Test
    fun menusFitOnEveryScreenWithFullSizeTapTargets() {
        for (s in screens) {
            val l = MenuLayout(s.w, s.h, s.density)
            val rows = l.levels.toList() + listOf(l.arena, l.fly, l.alienCard, l.lockIn, l.panel) + l.cards.toList()
            for (r in rows) assertTrue("${s.name}: menu rect on screen", inside(r, s))
            // drawn at least 36 dp tall; the tap target reaches 48 dp (24 dp above and below the centre)
            for (r in l.levels.toList() + listOf(l.arena, l.fly, l.lockIn, l.resume, l.quit))
                assertTrue("${s.name}: ${(r[3] - r[1]) / s.density} dp tall", (r[3] - r[1]) / s.density >= 36f)
            for (i in 0 until 3) {
                val x = (l.levels[i][0] + l.levels[i][2]) / 2
                val y = (l.levels[i][1] + l.levels[i][3]) / 2
                for (dy in floatArrayOf(-23.5f, 23.5f)) assertEquals("${s.name}: pill $i 48 dp target",
                    MenuHit.values()[i], l.hitTitle(x, y + dy * s.density))
            }
            for (i in 0 until 3) for (j in i + 1 until 3) assertTrue(apart(l.levels[i], l.levels[j]))
            for (i in 0 until 4) for (j in i + 1 until 4) assertTrue(apart(l.cards[i], l.cards[j]))
            assertTrue("${s.name}: title, skills, arena, FLY! top to bottom",
                l.titleY < l.skillLabelY && l.levels[0][3] < l.arena[1] && l.arena[3] < l.fly[1])
            // the COUNTER! ribbon (0.08 card tall, 0.52 of it above the card) stays 6 dp under the header baseline
            val ch = l.cards[0][3] - l.cards[0][1]
            assertTrue("${s.name}: ribbon clear of the header", l.cards[0][1] - ch * 0.08f * 0.52f - 6f * s.density >= l.pickLabelY - 0.5f)
            assertTrue("${s.name}: alien card above the player's cards, LOCK IN below",
                l.alienCard[3] < l.cards[0][1] && l.cards[0][3] < l.lockIn[1])
            for (r in arrayOf(l.resume, l.quit)) assertTrue("${s.name}: pause buttons in the panel",
                r[0] >= l.panel[0] && r[2] <= l.panel[2] && r[1] >= l.panel[1] && r[3] <= l.panel[3])
            // portrait: the menus sit in a centred band instead of stretching down the whole screen
            assertTrue("${s.name}: menu band", l.frameH <= s.w * MenuLayout.FRAME_ASPECT + 1f && l.frameTop >= 0f)
        }
    }

    @Test
    fun everyButtonAnswersItsOwnTouchOnEveryScreenAndEmptySpaceNone() {
        for (s in screens) {
            val t = TouchControls().apply { layout(s.w, s.h, s.density) }
            for (i in 0 until 5) {
                assertEquals("${s.name}: centre of $i", 1 shl i, t.hit(t.cx[i], t.cy[i]))
                // a thumb landing on the drawn edge, on the side facing the screen centre, still counts
                val dx = s.w / 2f - t.cx[i]
                val dy = s.h / 2f - t.cy[i]
                val n = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                val ex = t.cx[i] + dx / n * t.rad[i] * 0.98f
                val ey = t.cy[i] + dy / n * t.rad[i] * 0.98f
                assertEquals("${s.name}: inner edge of $i", 1 shl i, t.hit(ex, ey))
            }
            assertEquals("${s.name}: screen centre is the arena", 0, t.hit(s.w / 2f, s.h / 2f))
            assertEquals("${s.name}: top left is the HUD", 0, t.hit(s.w * 0.05f, s.h * 0.05f))
        }
    }

    @Test
    fun thrustAndFireHeldTogetherAtTheSameTimeOnEveryScreen() {
        // two thumbs: one on THRUST, one on FIRE (multi-touch) -> both held, on every screen size
        for (s in screens) {
            val t = TouchControls().apply { layout(s.w, s.h, s.density) }
            val th = TouchControls.Button.THRUST.ordinal
            val f = TouchControls.Button.FIRE.ordinal
            val l = TouchControls.Button.LEFT.ordinal
            val mask = t.hit(t.cx[th], t.cy[th]) or t.hit(t.cx[f], t.cy[f]) or t.hit(t.cx[l], t.cy[l])
            assertEquals(s.name, (1 shl th) or (1 shl f) or (1 shl l), mask)
        }
    }
}
