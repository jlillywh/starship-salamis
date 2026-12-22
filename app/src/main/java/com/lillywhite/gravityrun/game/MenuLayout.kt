package com.lillywhite.gravityrun.game

/** Every tappable thing on the menus and the pause button. */
enum class MenuHit { LEVEL_0, LEVEL_1, LEVEL_2, ARENA, FLY, SOUND, PAUSE, RESUME, QUIT }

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

    /** The minimap, top centre: the whole world in the world's aspect, between the two HUD corners. */
    val minimap = FloatArray(4)

    /** Weapon-energy bars under the hull pips: the player's big one top left, the CPU's small one top right. */
    val playerBar = FloatArray(4)
    val cpuBar = FloatArray(4)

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
        val pad = h * 0.036f // the HUD's corner padding (Renderer.drawHud)
        playerBar[0] = pad; playerBar[1] = h * 0.148f; playerBar[2] = pad + h * 0.30f; playerBar[3] = h * 0.174f
        cpuBar[0] = w - pad - h * 0.17f; cpuBar[1] = h * 0.148f; cpuBar[2] = w - pad; cpuBar[3] = h * 0.160f
        val mw = minOf(w * 0.13f, h * 0.24f * worldAspect)
        val mh = mw / worldAspect
        minimap[0] = (w - mw) / 2; minimap[1] = dp(8f); minimap[2] = (w + mw) / 2; minimap[3] = dp(8f) + mh
        set(arena, w / 2, h * 0.615f, w * 0.40f, h * 0.10f)
        set(fly, w / 2, h * 0.80f, w * 0.26f, h * 0.14f)
        set(panel, w / 2, h / 2, w * 0.44f, h * 0.62f)
        panelHeaderY = panel[1] + h * 0.15f
        set(resume, w / 2, h * 0.5f, w * 0.30f, h * 0.11f)
        set(quit, w / 2, h * 0.65f, w * 0.30f, h * 0.11f)
        panelSoundX = panel[2] - dp(16f) - soundR
        panelSoundY = panel[1] + dp(16f) + soundR
    }

    companion object {
        /** Bottom of the HUD (hull pips and energy bars) as a fraction of screen height (see Renderer.drawHud). */
        const val HUD_BOTTOM = 0.185f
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

    fun hitPauseButton(x: Float, y: Float) = inCircle(pauseX, pauseY, pauseR, x, y)

    fun hitPausePanel(x: Float, y: Float): MenuHit? = when {
        inRect(resume, x, y) -> MenuHit.RESUME
        inRect(quit, x, y) -> MenuHit.QUIT
        inCircle(panelSoundX, panelSoundY, soundR, x, y) -> MenuHit.SOUND
        else -> null
    }
}
