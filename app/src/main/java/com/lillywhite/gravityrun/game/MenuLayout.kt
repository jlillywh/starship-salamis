package com.lillywhite.gravityrun.game

/** Every tappable thing on the menus and the pause button. */
enum class MenuHit { LEVEL_0, LEVEL_1, LEVEL_2, ARENA, FLY, SOUND, PAUSE, RESUME, QUIT, PICK_0, PICK_1, PICK_2, PICK_3, LOCK_IN, LARGE_TEXT }

/**
 * Screen-space layout of the title screen, pause button and pause panel (art bible "Screens").
 * Rects are [left, top, right, bottom]; circles are centre + radius. Pure math, JVM-tested.
 */
class MenuLayout(val width: Int, val height: Int, val density: Float, val worldAspect: Float = 16f / 9f,
                 /** Large text (art bible 1.15): 1 or [GameSession.LARGE_TEXT_SCALE]. */
                 val textScale: Float = 1f) {
    /** The same screen at another text size. */
    fun withTextScale(scale: Float) = MenuLayout(width, height, density, worldAspect, scale)

    private val w = width.toFloat()
    private val h = height.toFloat()
    private fun dp(v: Float) = v * density

    /** HUD and button size unit: the height of a landscape phone's screen (tablets and portrait, see [uiHeight]). */
    val ui = uiHeight(width, height, density)
    /** Menus (title, pick, pause, results) sit in a centred band this tall: the full height unless portrait. */
    val frameH = minOf(h, w * FRAME_ASPECT)
    val frameTop = (h - frameH) / 2
    private fun fy(f: Float) = frameTop + frameH * f

    /** CADET, PILOT, ACE pills. */
    val levels = Array(3) { FloatArray(4) }
    /** The arena button: tap to cycle through the arenas. */
    val arena = FloatArray(4)
    val fly = FloatArray(4)
    val titleY = fy(0.19f)
    val taglineY = fy(0.27f)
    val skillLabelY = fy(0.37f)

    /** Sound toggle: on the title screen (top right) and inside the pause panel. */
    val soundR = dp(24f)
    val titleSoundX = w - dp(16f) - soundR
    val titleSoundY = dp(16f) + soundR

    /** Large text toggle: top left, mirroring SOUND (title screen and pause panel; bible 1.15). */
    val titleLargeX = dp(16f) + soundR
    val titleLargeY = titleSoundY

    val pauseR = dp(22f)
    /** Top right, under the alien's hull pips (the camera keeps the player's ship near the centre). */
    val pauseX = w - dp(16f) - pauseR
    /**
     * How far the HUD's rows below the ship name move down at Large text: the name and pips grow by the text
     * scale (pips sit at pad + 1.5 name heights, one name height tall: 2.5 x 0.042 U), the bars keep their size.
     */
    val hudShift = ui * 0.042f * 2.5f * (textScale - 1f)
    val pauseY = ui * HUD_BOTTOM + hudShift + dp(16f) + pauseR

    /** The minimap, top left beside the player's HUD (off centre, Jason's 2026-12-22 list), in the world's aspect. */
    val minimap = FloatArray(4)

    /** Weapon-energy bars under the hull pips: the player's big one top left, the CPU's small one top right. */
    val playerBar = FloatArray(4)
    val cpuBar = FloatArray(4)

    /** Pick screen (M3): the alien's weapon card at the top, the player's four cards, LOCK IN. */
    val pickHeaderY: Float
    val alienCard = FloatArray(4)
    val pickLabelY: Float
    val cards = Array(4) { FloatArray(4) }
    /** Taller pick cards with 12 dp small text (landscape phones; see the pick layout). */
    var compactCards = false
        private set
    private val large = textScale > 1f
    val lockIn = FloatArray(4)

    /** The title's menu block (title text, tagline, skill pills, arena, FLY!): the attract sun stays out of it. */
    val titleBand = FloatArray(4)

    val panel = FloatArray(4)
    val resume = FloatArray(4)
    val quit = FloatArray(4)
    val panelHeaderY: Float
    val panelSoundX: Float
    val panelSoundY: Float
    val panelLargeX: Float
    val panelLargeY: Float

    init {
        val h = frameH // menus: fractions of the centred band ([fy] for positions)
        // widths never narrower than in a landscape band of the same height (portrait phones)
        val pw = maxOf(w * 0.18f, h * 0.24f)
        val ph = h * 0.10f
        val gap = w * 0.03f
        val left = (w - 3 * pw - 2 * gap) / 2
        val cy = fy(0.46f)
        for (i in 0 until 3) {
            val l = left + i * (pw + gap)
            levels[i][0] = l; levels[i][1] = cy - ph / 2; levels[i][2] = l + pw; levels[i][3] = cy + ph / 2
        }
        val u = ui // HUD: fractions of the UI unit, anchored to the screen corners
        val pad = u * HUD_PAD // the HUD's corner padding (Renderer.drawHud)
        val hs = hudShift
        playerBar[0] = pad; playerBar[1] = u * 0.162f + hs; playerBar[2] = pad + u * 0.30f; playerBar[3] = u * 0.188f + hs
        cpuBar[0] = w - pad - u * 0.17f; cpuBar[1] = u * 0.162f + hs; cpuBar[2] = w - pad; cpuBar[3] = u * 0.174f + hs
        val rc = u * 0.17f * textScale // (the RECHARGING label's room past the bar grows with the text)
        val mw = minOf(maxOf(w * 0.13f, u * 0.2f), u * 0.24f * worldAspect, (w - pad - u * 0.17f) - (playerBar[2] + rc) - pad)
        val mh = mw / worldAspect
        val ml = playerBar[2] + rc // (clear of the RECHARGING label that runs past the bar)
        if (ml + mw + u * 0.04f <= w - pad - u * ALIEN_BLOCK * textScale) {
            minimap[0] = ml; minimap[1] = pad; minimap[2] = ml + mw; minimap[3] = pad + mh
        } else {
            // Narrow screens (portrait): no room between the corner blocks, so it goes under the player's block
            val top = playerBar[3] + u * 0.03f
            minimap[0] = pad; minimap[1] = top; minimap[2] = pad + mw; minimap[3] = top + mh
        }
        set(arena, w / 2, fy(0.615f), maxOf(w * 0.40f, h * 0.6f), h * 0.10f)
        set(fly, w / 2, fy(0.80f), maxOf(w * 0.26f, h * 0.36f), h * 0.14f)
        if (w >= this.h) {
            pickHeaderY = fy(0.085f)
            // Landscape phones: the cards' small text (0.056 of the card) would fall under the bible's 12 dp
            // floor, so the cards grow and the text is floored at 12 dp (CEO bd936afb Q3); tablets stay as they are
            compactCards = frameH * (0.80f - 0.41f) * 0.056f < dp(12f)
            // (compact: the label rises a little so the COUNTER! ribbon on the taller cards keeps 6 dp under it)
            // Large text on a compact phone (bible 1.15 fit rule 2): a slimmer alien banner, the label and the
            // cards a little higher and LAUNCH! a little lower, so the 15 dp card lines keep a >= 44 dp sprite
            val tall = compactCards && large
            pickLabelY = if (tall) fy(0.338f) else if (compactCards) fy(0.36f) else fy(0.375f)
            // (at least 0.8 of the band's height wide, so its role line fits on squarer 4:3 screens)
            set(alienCard, w / 2, if (tall) fy(0.205f) else fy(0.215f), minOf(maxOf(w * 0.46f, h * 0.8f), h * 1.1f, w * 0.92f), h * (if (tall) 0.17f else 0.19f))
            // (Large: the cards widen into their gaps so a STRONG vs SPORELING line fits at 1.25)
            val cw = w * (if (large) 0.224f else 0.205f)
            val cgap = w * (if (large) 0.012f else 0.022f)
            val cleft = (w - 4 * cw - 3 * cgap) / 2
            val top = if (tall) fy(0.37f) else if (compactCards) fy(0.40f) else fy(0.41f)
            val bottom = if (tall) fy(0.83f) else if (compactCards) fy(0.82f) else fy(0.80f)
            for (i in 0 until 4) {
                val l = cleft + i * (cw + cgap)
                cards[i][0] = l; cards[i][1] = top; cards[i][2] = l + cw; cards[i][3] = bottom
            }
            set(lockIn, w / 2, if (tall) fy(0.905f) else fy(0.895f), w * 0.26f, h * 0.12f)
        } else {
            // Portrait: the player's four cards in a 2 x 2 grid, each shaped like a landscape card (text sizes
            // follow card height, line wraps follow card width), the whole stack centred on the screen
            val sh = this.h
            val cgap = w * 0.03f
            val cw = (w * 0.92f - cgap) / 2
            val acw = w * 0.92f
            val ach = acw / ALIEN_CARD_ASPECT
            val line = w * 0.09f
            val lockH = w * 0.12f
            // Tall phones have room to spare: cards up to 15% taller (bigger sprite and text; artist, bible 1.10)
            val fixed = line + ach + line + cgap + cgap * 2 + lockH
            // (squarer portrait screens, 4:3: cards get shorter so the whole stack stays on screen)
            // (Large text: up to 40% taller, so the 15 dp lines keep their sprite; bible 1.15 fit rule 2)
            val ch = minOf(cw / CARD_ASPECT * (if (large) 1.4f else 1.15f), maxOf(cw / CARD_ASPECT, (sh * 0.8f - fixed) / 2),
                (sh * 0.96f - fixed - dp(6f)) / (2 + 0.08f * 0.52f))
            // the COUNTER! ribbon pokes 0.52 x its height (0.08 card) above a card: keep it 6 dp under the header
            val ribbonGap = ch * 0.08f * 0.52f + dp(6f)
            val stack = fixed + 2 * ch + ribbonGap
            var y = maxOf(0f, (sh - stack) / 2)
            pickHeaderY = y + line * 0.7f; y += line
            set(alienCard, w / 2, y + ach / 2, acw, ach); y += ach
            pickLabelY = y + line * 0.75f; y += line + ribbonGap
            val gridLeft = (w - 2 * cw - cgap) / 2
            for (i in 0 until 4) {
                val l = gridLeft + (i % 2) * (cw + cgap)
                val t = y + (i / 2) * (ch + cgap)
                cards[i][0] = l; cards[i][1] = t; cards[i][2] = l + cw; cards[i][3] = t + ch
            }
            y += 2 * ch + cgap + cgap * 2
            set(lockIn, w / 2, y + lockH / 2, maxOf(w * 0.26f, h * 0.36f), lockH)
        }
        titleBand[0] = minOf(levels[0][0], arena[0], fly[0], w / 2 - h * 0.45f)
        titleBand[2] = maxOf(levels[2][2], arena[2], fly[2], w / 2 + h * 0.45f) // (h 0.45: the title text's half width)
        titleBand[1] = titleY - h * 0.09f; titleBand[3] = fly[3]
        // keep 16 dp (plus the pills' 4 dp drop shadow) between the menu and the sun's warm disc (artist 1.13)
        titleBand[0] -= dp(20f); titleBand[2] += dp(20f); titleBand[1] -= dp(20f); titleBand[3] += dp(20f)
        set(panel, w / 2, this.h / 2, maxOf(w * 0.44f, minOf(w * 0.9f, h * 0.7f)), h * 0.62f)
        panelHeaderY = panel[1] + h * 0.15f
        set(resume, w / 2, fy(0.5f), maxOf(w * 0.30f, h * 0.48f), h * 0.11f)
        set(quit, w / 2, fy(0.65f), maxOf(w * 0.30f, h * 0.48f), h * 0.11f)
        panelSoundX = panel[2] - dp(16f) - soundR
        panelSoundY = panel[1] + dp(16f) + soundR
        panelLargeX = panel[0] + dp(16f) + soundR
        panelLargeY = panelSoundY
    }

    companion object {
        /** Bottom of the HUD (hull pips and energy bars) as a fraction of screen height (see Renderer.drawHud). */
        const val HUD_BOTTOM = 0.2f
        /** The HUD corners' padding from the screen edges, as a fraction of screen height (was 0.036). */
        const val HUD_PAD = 0.05f
        /** ... nor this many dp, so tablet buttons and HUD stay thumb-sized (a big phone is about 410 dp tall). */
        const val UI_MAX_DP = 500f
        /** Menu band height as a fraction of the width (only binds in portrait). */
        const val FRAME_ASPECT = 1.0f
        /** Smallest touch target (dp) for menu rects and round buttons (art bible). */
        const val MIN_TARGET_DP = 48f
        /** Room the alien's top-right name, special icon and clip count need (UI units; the longest name). */
        const val ALIEN_BLOCK = 0.42f
        /** Pick-screen card shapes (width / height) as on a 20:9 landscape phone, reused for the portrait grid. */
        const val CARD_ASPECT = 1.17f
        const val ALIEN_CARD_ASPECT = 5.4f

        /**
         * The size unit for the HUD, touch buttons and game view: the screen's short side (the height on
         * landscape phones, the width in portrait), capped at [UI_MAX_DP] on big tablets. [density] <= 0 skips the cap.
         */
        fun uiHeight(width: Int, height: Int, density: Float): Float {
            var u = minOf(height, width).toFloat()
            if (density > 0f) u = minOf(u, density * UI_MAX_DP)
            return u
        }
    }

    private fun set(r: FloatArray, cx: Float, cy: Float, rw: Float, rh: Float) {
        r[0] = cx - rw / 2; r[1] = cy - rh / 2; r[2] = cx + rw / 2; r[3] = cy + rh / 2
    }

    /** Rect hit, grown to the bible's 48 dp minimum touch target where the drawn rect is shorter (phone pills). */
    private fun inRect(r: FloatArray, x: Float, y: Float): Boolean {
        val gy = maxOf(0f, dp(MIN_TARGET_DP) - (r[3] - r[1])) / 2
        val gx = maxOf(0f, dp(MIN_TARGET_DP) - (r[2] - r[0])) / 2
        return x >= r[0] - gx && x <= r[2] + gx && y >= r[1] - gy && y <= r[3] + gy
    }

    /** Circle hit with the bible's 48 dp minimum touch target. */
    private fun inCircle(cx: Float, cy: Float, r: Float, x: Float, y: Float): Boolean {
        val reach = maxOf(r, dp(24f)) * 1.15f
        val dx = x - cx
        val dy = y - cy
        return dx * dx + dy * dy <= reach * reach
    }

    fun hitTitle(x: Float, y: Float): MenuHit? {
        for (i in 0 until 3) if (inRect(levels[i], x, y)) return MenuHit.values()[i]
        if (inRect(arena, x, y)) return MenuHit.ARENA
        if (inRect(fly, x, y)) return MenuHit.FLY
        if (inCircle(titleSoundX, titleSoundY, soundR, x, y)) return MenuHit.SOUND
        if (inCircle(titleLargeX, titleLargeY, soundR, x, y)) return MenuHit.LARGE_TEXT
        return null
    }

    fun hitPick(x: Float, y: Float): MenuHit? {
        for (i in 0 until 4) if (inRect(cards[i], x, y)) return MenuHit.values()[MenuHit.PICK_0.ordinal + i]
        if (inRect(lockIn, x, y)) return MenuHit.LOCK_IN
        return null
    }

    fun hitPauseButton(x: Float, y: Float) = inCircle(pauseX, pauseY, pauseR, x, y)

    fun hitPausePanel(x: Float, y: Float): MenuHit? = when {
        inRect(resume, x, y) -> MenuHit.RESUME
        inRect(quit, x, y) -> MenuHit.QUIT
        inCircle(panelSoundX, panelSoundY, soundR, x, y) -> MenuHit.SOUND
        inCircle(panelLargeX, panelLargeY, soundR, x, y) -> MenuHit.LARGE_TEXT
        else -> null
    }
}

/**
 * Title backdrop (artist NICE 9, bible 1.13): how far (screen px) to slide the attract duel so the sun's warm
 * disc, centred at ([sunX], [sunY]) with radius [sunR], sits clear of the menu [band] instead of behind it. It
 * slides left, right, up or down (portrait has its room above and below the menu), each capped so the followed
 * ship at ([shipX], [shipY]) stays on a [w] x [h] screen. [side] is the last direction used (0 none, 1 left,
 * 2 right, 3 up, 4 down): it is kept while it still clears the sun, so the view doesn't flick; otherwise the
 * smallest sideways slide that clears wins, then the smallest vertical one (or, if none can, sideways towards
 * the sun's side).
 * Writes the slide to out[0] (x, + = right), out[1] (y, + = down) and the direction to keep to out[2].
 */
fun titleSunShift(sunX: Float, sunY: Float, sunR: Float, shipX: Float, shipY: Float, band: FloatArray, w: Float, h: Float,
                  side: Int, out: FloatArray, shipMargin: Float = TITLE_SHIP_MARGIN) {
    out[0] = 0f; out[1] = 0f; out[2] = 0f
    val behind = sunY + sunR > band[1] && sunY - sunR < band[3] && sunX + sunR > band[0] && sunX - sunR < band[2]
    if (!behind) return
    val clear = sunR * (1 + TITLE_SUN_PAD) // (a pad, so the camera's lag doesn't leave the rim behind the menu)
    val mx = w * shipMargin; val my = h * shipMargin
    fun slide(d: Int): Float = when (d) {
        1 -> (band[0] - clear - sunX).coerceAtLeast(mx - shipX).coerceAtMost(0f)
        2 -> (band[2] + clear - sunX).coerceAtMost(w - mx - shipX).coerceAtLeast(0f)
        3 -> (band[1] - clear - sunY).coerceAtLeast(my - shipY).coerceAtMost(0f)
        else -> (band[3] + clear - sunY).coerceAtMost(h - my - shipY).coerceAtLeast(0f)
    }
    fun clears(d: Int, v: Float): Boolean = when (d) {
        1 -> sunX + v + sunR <= band[0]
        2 -> sunX + v - sunR >= band[2]
        3 -> sunY + v + sunR <= band[1]
        else -> sunY + v - sunR >= band[3]
    }
    var best = 0
    if (side in 1..4 && clears(side, slide(side))) best = side
    // sideways first; up or down only when neither side can clear it (portrait), so a landscape sun never
    // ends up under the title lettering while the camera catches up (artist 1.14)
    for (group in arrayOf(intArrayOf(1, 2), intArrayOf(3, 4))) {
        if (best != 0) break
        var bestMag = Float.MAX_VALUE
        for (d in group) { val v = slide(d); if (clears(d, v) && kotlin.math.abs(v) < bestMag) { bestMag = kotlin.math.abs(v); best = d } }
    }
    if (best == 0) best = if (sunX < shipX) 1 else 2
    val v = slide(best)
    if (best <= 2) out[0] = v else out[1] = v
    out[2] = best.toFloat()
}

/** On the title the followed ship stays at least this fraction of the screen width (height) from the edges. */
const val TITLE_SHIP_MARGIN = 0.08f
/** Extra gap, in sun radii, between the slid-out sun's disc and the menu block. */
const val TITLE_SUN_PAD = 1.6f
