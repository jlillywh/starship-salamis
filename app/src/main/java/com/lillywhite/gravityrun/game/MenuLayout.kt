package com.lillywhite.gravityrun.game

/** Every tappable thing on the menus and the pause button. */
enum class MenuHit { LEVEL_0, LEVEL_1, LEVEL_2, ARENA, FLY, SOUND, PAUSE, RESUME, QUIT, PICK_0, PICK_1, PICK_2, PICK_3, LOCK_IN }

/**
 * Screen-space layout of the title screen, pause button and pause panel (art bible "Screens").
 * Rects are [left, top, right, bottom]; circles are centre + radius. Pure math, JVM-tested.
 */
class MenuLayout(val width: Int, val height: Int, val density: Float, worldAspect: Float = 16f / 9f) {
    private val w = width.toFloat()
    private val h = height.toFloat()
    private fun dp(v: Float) = v * density

    /** CADET, PILOT, ACE pills. */
    val levels = Array(3) { FloatArray(4) }
    /** The arena button: tap to cycle through the arenas. */
    val arena = FloatArray(4)
    val fly = FloatArray(4)
    val titleY = h * 0.19f
    val taglineY = h * 0.27f
    val skillLabelY = h * 0.37f

    /** Sound toggle: on the title screen (top right) and inside the pause panel. */
    val soundR = dp(24f)
    val titleSoundX = w - dp(16f) - soundR
    val titleSoundY = dp(16f) + soundR

    val pauseR = dp(22f)
    /** Top right, under the alien's hull pips (the camera keeps the player's ship near the centre). */
    val pauseX = w - dp(16f) - pauseR
    val pauseY = h * HUD_BOTTOM + dp(16f) + pauseR

    /** The minimap, top left beside the player's HUD (off centre, Jason's 2026-12-22 list), in the world's aspect. */
    val minimap = FloatArray(4)

    /** Weapon-energy bars under the hull pips: the player's big one top left, the CPU's small one top right. */
    val playerBar = FloatArray(4)
    val cpuBar = FloatArray(4)

    /** Pick screen (M3): the alien's weapon card at the top, the player's four cards, LOCK IN. */
    val pickHeaderY = h * 0.085f
    val alienCard = FloatArray(4)
    val pickLabelY = h * 0.375f
    val cards = Array(4) { FloatArray(4) }
    val lockIn = FloatArray(4)

    val panel = FloatArray(4)
    val resume = FloatArray(4)
    val quit = FloatArray(4)
    val panelHeaderY: Float
    val panelSoundX: Float
    val panelSoundY: Float

    init {
        val pw = w * 0.18f
        val ph = h * 0.10f
        val gap = w * 0.03f
        val left = (w - 3 * pw - 2 * gap) / 2
        val cy = h * 0.46f
        for (i in 0 until 3) {
            val l = left + i * (pw + gap)
            levels[i][0] = l; levels[i][1] = cy - ph / 2; levels[i][2] = l + pw; levels[i][3] = cy + ph / 2
        }
        val pad = h * HUD_PAD // the HUD's corner padding (Renderer.drawHud)
        playerBar[0] = pad; playerBar[1] = h * 0.162f; playerBar[2] = pad + h * 0.30f; playerBar[3] = h * 0.188f
        cpuBar[0] = w - pad - h * 0.17f; cpuBar[1] = h * 0.162f; cpuBar[2] = w - pad; cpuBar[3] = h * 0.174f
        val mw = minOf(w * 0.13f, h * 0.24f * worldAspect)
        val mh = mw / worldAspect
        val ml = playerBar[2] + h * 0.17f // (clear of the RECHARGING label that runs past the bar)
        minimap[0] = ml; minimap[1] = pad; minimap[2] = ml + mw; minimap[3] = pad + mh
        set(arena, w / 2, h * 0.615f, w * 0.40f, h * 0.10f)
        set(fly, w / 2, h * 0.80f, w * 0.26f, h * 0.14f)
        set(alienCard, w / 2, h * 0.215f, minOf(w * 0.46f, h * 1.1f), h * 0.19f)
        val cw = w * 0.205f
        val cgap = w * 0.022f
        val cleft = (w - 4 * cw - 3 * cgap) / 2
        for (i in 0 until 4) {
            val l = cleft + i * (cw + cgap)
            cards[i][0] = l; cards[i][1] = h * 0.41f; cards[i][2] = l + cw; cards[i][3] = h * 0.80f
        }
        set(lockIn, w / 2, h * 0.895f, w * 0.26f, h * 0.12f)
        set(panel, w / 2, h / 2, w * 0.44f, h * 0.62f)
        panelHeaderY = panel[1] + h * 0.15f
        set(resume, w / 2, h * 0.5f, w * 0.30f, h * 0.11f)
        set(quit, w / 2, h * 0.65f, w * 0.30f, h * 0.11f)
        panelSoundX = panel[2] - dp(16f) - soundR
        panelSoundY = panel[1] + dp(16f) + soundR
    }

    companion object {
        /** Bottom of the HUD (hull pips and energy bars) as a fraction of screen height (see Renderer.drawHud). */
        const val HUD_BOTTOM = 0.2f
        /** The HUD corners' padding from the screen edges, as a fraction of screen height (was 0.036). */
        const val HUD_PAD = 0.05f
    }

    private fun set(r: FloatArray, cx: Float, cy: Float, rw: Float, rh: Float) {
        r[0] = cx - rw / 2; r[1] = cy - rh / 2; r[2] = cx + rw / 2; r[3] = cy + rh / 2
    }

    private fun inRect(r: FloatArray, x: Float, y: Float) = x >= r[0] && x <= r[2] && y >= r[1] && y <= r[3]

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
        else -> null
    }
}
