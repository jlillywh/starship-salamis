package com.lillywhite.gravityrun.game
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.lillywhite.gravityrun.R
import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Camera
import com.lillywhite.gravityrun.core.Config
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome
import com.lillywhite.gravityrun.core.ParticleKind
import com.lillywhite.gravityrun.core.Particles
import com.lillywhite.gravityrun.core.PlanetLook
import com.lillywhite.gravityrun.core.Ship
import com.lillywhite.gravityrun.core.shotAlpha
import com.lillywhite.gravityrun.core.Side
import com.lillywhite.gravityrun.core.Counters
import com.lillywhite.gravityrun.core.FleetBattle
import com.lillywhite.gravityrun.core.FleetShip
import com.lillywhite.gravityrun.core.ShipType
import com.lillywhite.gravityrun.core.Shot
import com.lillywhite.gravityrun.core.WeaponKind
import com.lillywhite.gravityrun.core.cooldownOf
import com.lillywhite.gravityrun.core.energyCost
import com.lillywhite.gravityrun.core.edgeMarker
import com.lillywhite.gravityrun.core.minimapOffset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import com.lillywhite.gravityrun.game.Renderer.Companion.CARD_PIPS_Y
import com.lillywhite.gravityrun.game.Renderer.Companion.CARD_SPECIAL_Y

// The menu screens (pick, bout and match results, title, pause) and their cards, pills and lettering, split
// out of Renderer.kt (oversized-file audit, night 2026-12-23). Extension functions on the renderer: they share
// its paints, art and strings.

/**
 * Fleet pick screen (M4): the alien's ship for this bout revealed at the top (art, name, special, hull), the
 * player's four ships below. Lost ships are greyed and stamped LOST; a carried-over winner shows its hull and
 * clip as left and is the only one that can fly; the ship whose special beats the alien's gets COUNTER!.
 */
internal fun Renderer.drawPick(c: Canvas, s: GameSession, lay: MenuLayout) {
    val h = lay.frameH
    val w = lay.width.toFloat()
    val b = s.battle
    val foe = b.alienShip
    label(c, context.getString(R.string.pick_alien_sends, b.bout + 1), w / 2, lay.pickHeaderY, h * 0.04f * L, colTagline)
    val ac = lay.alienCard
    card(c, ac, colHudAlien, selected = false)
    val ch = ac[3] - ac[1]
    if (foe != null) {
        val key = foe.type.side.name + foe.type.id
        val isz = ch * 0.84f
        val icx = ac[0] + ch * 0.12f + isz / 2
        val icy = (ac[1] + ac[3]) / 2
        shipIcon(c, menuArtOf[key]!!, icx, icy, isz, faceLeft = true)
        val tx = ac[0] + ch * 0.24f + isz
        text.typeface = black; text.textSkewX = -0.12f; text.textAlign = Paint.Align.LEFT
        text.textSize = ch * 0.27f * L; text.color = colHudAlien
        val acRight = ac[2] - dp(6f)
        shrinkToFit(nameOf[key]!!, acRight - tx)
        fit(nameOf[key]!!, tx, tx, acRight)
        c.drawText(nameOf[key]!!, tx, ac[1] + ch * 0.34f, text)
        text.typeface = condensed; text.textSkewX = 0f
        text.textSize = ch * 0.15f * L; text.color = colHudText
        shrinkToFit(roleOf[key]!!, acRight - tx)
        fit(roleOf[key]!!, tx, tx, acRight)
        c.drawText(roleOf[key]!!, tx, ac[1] + ch * 0.55f, text)
        val ai = pickable.indexOf(foe.type.special)
        text.color = colHudAlien
        val spec = context.getString(R.string.pick_special, nameAlien[ai], s.match.cfg.ammoOf(foe.type.special) - foe.ammoUsed)
        shrinkToFit(spec, acRight - tx)
        fit(spec, tx, tx, acRight)
        c.drawText(spec, tx, ac[1] + ch * 0.74f, text)
        pips(c, foe.hull, foe.type.profile.hull, ac[2] - ch * 0.12f, ac[1] + ch * 0.8f, ch * 0.12f, colHudAlien, rightToLeft = true)
    }
    text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.RIGHT
    text.textSize = ch * 0.13f * L; text.color = colHudAlien
    c.drawText(context.getString(R.string.pick_fleet_left, b.alien.remaining().size, b.alien.ships.size), ac[2] - ch * 0.12f, ac[1] + ch * 0.25f, text)

    measureCardTextCap(b, lay)
    val carried = b.humanShip
    val header = if (carried != null) context.getString(R.string.pick_fights_on, nameOf[carried.type.side.name + carried.type.id]) else pickYourShip
    label(c, header, w / 2, lay.pickLabelY, h * 0.04f * L, colTagline)
    for (i in 0 until minOf(4, b.human.ships.size)) {
        val f = b.human.ships[i]
        val key = f.type.side.name + f.type.id
        val r = lay.cards[i]
        val sel = f === s.humanChoice && f.alive
        val usable = f.alive && (carried == null || carried === f)
        card(c, r, if (usable) colHudHuman else colHullEmpty, selected = sel)
        val cw = r[2] - r[0]
        val cardH = r[3] - r[1]
        val cx = (r[0] + r[2]) / 2
        // Benched (alive, waiting behind a carried-over winner) reads half-lit; LOST is dim all over (bible 1.8)
        val dim = if (usable) 255 else if (f.alive) 150 else 90
        val art = menuArtOf[key]!!
        art.alpha = dim
        val row = cardRows(cardH, lay.compactCards)
        // (compact cards: a smaller sprite and the name a touch higher make room for the 12 dp lines)
        shipIcon(c, art, cx, r[1] + row[ROW_SPRITE_Y], row[ROW_SPRITE], faceLeft = false)
        art.alpha = 255
        text.typeface = black; text.textSkewX = -0.12f; text.textAlign = Paint.Align.CENTER
        text.textSize = cardH * 0.085f * L
        text.color = if (sel) colMenuSelected else colHudHuman
        text.alpha = dim
        val inL = r[0] + dp(6f)
        val inR = r[2] - dp(6f)
        fit(nameOf[key]!!, cx, inL, inR)
        c.drawText(nameOf[key]!!, cx, r[1] + row[ROW_NAME], text)
        text.typeface = condensed; text.textSkewX = 0f
        text.textSize = cardSmall(cardH); text.color = colHudText; text.alpha = dim
        var y = r[1] + row[ROW_ROLE]
        val roleLines = wrap(roleOf[key]!!, cw * 0.9f)
        // two role lines are reserved, so every card's special line sits at the same height (bible 1.10)
        if (checkFit && roleLines.size > 2) overflows.add("${roleOf[key]} wraps to ${roleLines.size} lines")
        for (line in roleLines) { fit(line, cx, inL, inR); c.drawText(line, cx, y, text); y += text.textSize * 1.12f }
        if (checkFit && y - text.textSize * 1.12f + text.textSize * 0.25f > r[1] + row[ROW_SPECIAL] - text.textSize * 0.8f)
            overflows.add("${roleOf[key]} runs into the special line")
        val wi = pickable.indexOf(f.type.special)
        val isz = (cardH * 0.075f).toInt()
        text.textSize = cardSmall(cardH); text.color = colHudHuman
        val special = nameHuman[wi] + " ×" + (s.match.cfg.ammoOf(f.type.special) - f.ammoUsed)
        val sw = text.measureText(special)
        val il = (cx - (sw + isz * 1.2f) / 2).toInt()
        val iy = (r[1] + row[ROW_SPECIAL] - isz * 0.8f).toInt()
        iconHuman[wi].alpha = dim
        iconHuman[wi].setBounds(il, iy, il + isz, iy + isz); iconHuman[wi].draw(c)
        iconHuman[wi].alpha = 255
        text.textAlign = Paint.Align.LEFT; text.alpha = dim
        if (checkFit && (il < inL || il + isz * 1.2f + sw > inR)) overflows.add("$special (card ${f.type.id})")
        c.drawText(special, il + isz * 1.2f, r[1] + row[ROW_SPECIAL], text)
        text.textAlign = Paint.Align.CENTER
        val ph = cardH * 0.055f
        val pw = f.type.profile.hull * ph * 0.8f - ph * 0.2f
        pips(c, if (f.alive) f.hull else 0, f.type.profile.hull, cx - pw / 2, r[1] + row[ROW_PIPS], ph, colHudHuman, rightToLeft = false)
        text.typeface = condensed; text.textSize = cardSmall(cardH) // (as the role lines: 13 dp on a 7 inch tablet; artist, bible 1.10)
        if (foe != null) {
            strongWeak(f.type.special)?.let { (strong, weak) ->
                fit(strong, cx, inL, inR); fit(weak, cx, inL, inR)
                text.color = colWin; text.alpha = dim; c.drawText(strong, cx, r[1] + row[ROW_STRONG], text)
                text.color = colLose; text.alpha = dim; c.drawText(weak, cx, r[1] + row[ROW_WEAK], text)
            }
            text.alpha = 255
            if (usable && Counters.strongVs(f.type.special) == foe.type.special) {
                // Anchored inside its card: right edge 6 dp in, poking 0.4 of its height above (bible 1.10)
                val bs = cardH * 0.08f * L
                text.typeface = black; text.textSize = bs
                val half = text.measureText(pickCounter) / 2 + bs * 0.5f
                text.typeface = condensed
                badge(c, r[2] - dp(6f) - half, r[1] + bs * 0.23f, bs)
            }
        }
        text.alpha = 255
        if (!f.alive) stamp(c, pickLost, cx, r[1] + cardH * 0.25f, cardH * 0.12f)
    }
    pill(c, lay.lockIn, pickLaunch, selected = true, big = true)
}

private const val ROW_SPRITE_Y = 0
private const val ROW_SPRITE = 1
private const val ROW_NAME = 2
private const val ROW_ROLE = 3
private const val ROW_SPECIAL = 4
private const val ROW_PIPS = 5
private const val ROW_STRONG = 6
private const val ROW_WEAK = 7
private val cardRow = FloatArray(8)

/**
 * A pick card's rows, from its top: sprite centre and size, then the baselines of the name, first role line,
 * special line, pips top, STRONG and WEAK. Normal text: fixed fractions of the card. Large text (bible 1.15):
 * stacked from the bottom by the text's own size, the sprite giving way (never below 44 dp, never above its
 * Normal size); a sprite squeezed under 44 dp is reported as a fit failure.
 */
internal fun Renderer.cardRows(cardH: Float, compact: Boolean): FloatArray {
    val r = cardRow
    if (L <= 1f) {
        r[ROW_SPRITE_Y] = cardH * (if (compact) 0.18f else 0.20f); r[ROW_SPRITE] = cardH * (if (compact) 0.32f else 0.36f)
        r[ROW_NAME] = cardH * (if (compact) 0.43f else 0.45f); r[ROW_ROLE] = cardH * 0.525f
        r[ROW_SPECIAL] = cardH * CARD_SPECIAL_Y; r[ROW_PIPS] = cardH * CARD_PIPS_Y
        r[ROW_STRONG] = cardH * 0.86f; r[ROW_WEAK] = cardH * 0.94f
        return r
    }
    val ts = cardSmall(cardH)
    val ns = cardH * 0.085f * L
    val cap = 0.71f // cap height of the condensed bold, per em
    val desc = 0.21f
    r[ROW_WEAK] = cardH - dp(10f) - ts * desc
    r[ROW_STRONG] = r[ROW_WEAK] - ts * 1.15f
    val ph = cardH * 0.055f
    r[ROW_PIPS] = r[ROW_STRONG] - ts * cap - dp(4f) - ph
    r[ROW_SPECIAL] = r[ROW_PIPS] - dp(4f) - cardH * 0.075f * 0.2f
    // two role lines reserved, the second clear of the special line (the fit check above)
    val role2 = r[ROW_SPECIAL] - ts * (0.8f + 0.25f) - dp(1f)
    r[ROW_ROLE] = role2 - ts * 1.12f
    r[ROW_NAME] = r[ROW_ROLE] - ts * cap - dp(3f)
    val spriteTop = dp(10f)
    val spriteBottom = r[ROW_NAME] - ns * cap - dp(3f)
    val normal = cardH * (if (compact) 0.32f else 0.36f)
    val size = minOf(normal, spriteBottom - spriteTop)
    if (checkFit && size < dp(44f) - 0.5f) overflows.add("card sprite ${size / density} dp (floor 44)")
    r[ROW_SPRITE] = size
    r[ROW_SPRITE_Y] = (spriteTop + spriteBottom) / 2
    return r
}

/** "STRONG vs <alien ship>" / "WEAK vs <alien ship>" for a human special, by the alien ship carrying the matching special. */
internal fun Renderer.strongWeak(k: WeaponKind): Pair<String, String>? {
    val strong = Counters.strongVs(k) ?: return null
    val weak = Counters.weakVs(k) ?: return null
    fun alienNamed(w: WeaponKind) = cfg0.alienFleet.firstOrNull { it.special == w }?.let { nameOf[it.side.name + it.id] } ?: ""
    val key = k.name
    return strongWeakCache.getOrPut(key) {
        context.getString(R.string.pick_strong, alienNamed(strong)) to context.getString(R.string.pick_weak, alienNamed(weak))
    }
}
private val strongWeakCache = HashMap<String, Pair<String, String>>()

/** A ship's art centred at (x, y) in a box [size] wide, nose right (human) or left (alien, facing the player). */
internal fun Renderer.shipIcon(c: Canvas, art: Drawable, x: Float, y: Float, size: Float, faceLeft: Boolean) {
    c.save()
    c.translate(x, y)
    if (faceLeft) c.rotate(180f)
    val half = (size / 2).toInt()
    art.setBounds(-half, -half, half, half)
    art.draw(c)
    c.restore()
}

/** A tilted ink-and-red rubber stamp over a card (LOST). */
internal fun Renderer.stamp(c: Canvas, word: String, x: Float, y: Float, size: Float) {
    c.save()
    c.translate(x, y)
    c.rotate(-12f)
    text.typeface = black; text.textSkewX = -0.1f; text.textAlign = Paint.Align.CENTER; text.textSize = size
    val tw = text.measureText(word)
    rect.set(-tw / 2 - size * 0.4f, -size * 0.85f, tw / 2 + size * 0.4f, size * 0.35f)
    fill.color = ink; c.drawRoundRect(rect, size * 0.2f, size * 0.2f, fill)
    stroke.color = colLose; stroke.strokeWidth = dp(3f); c.drawRoundRect(rect, size * 0.2f, size * 0.2f, stroke)
    text.color = colLose; c.drawText(word, 0f, 0f, text)
    text.typeface = condensed; text.textSkewX = 0f
    c.restore()
}

/** A pick-screen card: panel fill, ink outline, a side-coloured inner rule; selected = yellow outline + shadow. */
internal fun Renderer.card(c: Canvas, r: FloatArray, accent: Int, selected: Boolean) {
    val corner = dp(12f)
    if (selected) {
        val off = dp(6f)
        rect.set(r[0] + off, r[1] + off, r[2] + off, r[3] + off)
        fill.color = ink; c.drawRoundRect(rect, corner, corner, fill)
    }
    rect.set(r[0], r[1], r[2], r[3])
    fill.color = colPanel; c.drawRoundRect(rect, corner, corner, fill)
    stroke.color = ink; stroke.strokeWidth = dp(4f); c.drawRoundRect(rect, corner, corner, stroke)
    rect.inset(dp(4f), dp(4f))
    stroke.color = if (selected) colMenuSelected else accent
    stroke.strokeWidth = dp(if (selected) 4f else 2f)
    c.drawRoundRect(rect, corner, corner, stroke)
}

internal fun Renderer.badge(c: Canvas, x: Float, y: Float, size: Float) {
    c.save()
    c.translate(x, y)
    c.rotate(8f)
    text.typeface = black; text.textSkewX = -0.15f; text.textAlign = Paint.Align.CENTER; text.textSize = size
    val tw = text.measureText(pickCounter)
    rect.set(-tw / 2 - size * 0.5f, -size * 0.75f, tw / 2 + size * 0.5f, size * 0.55f)
    fill.color = ink; c.drawRoundRect(rect.left + dp(3f), rect.top + dp(3f), rect.right + dp(3f), rect.bottom + dp(3f), size * 0.3f, size * 0.3f, fill)
    fill.color = colCounter; c.drawRoundRect(rect, size * 0.3f, size * 0.3f, fill)
    stroke.color = ink; stroke.strokeWidth = dp(2.5f); c.drawRoundRect(rect, size * 0.3f, size * 0.3f, stroke)
    text.color = ink; c.drawText(pickCounter, 0f, size * 0.32f, text)
    text.typeface = condensed; text.textSkewX = 0f
    c.restore()
}

/** Greedy word wrap with the current text paint; cached by text and width. */
internal fun Renderer.wrap(s: String, maxW: Float): List<String> {
    val key = s + "|" + maxW.toInt() + "|" + text.textSize.toInt()
    wrapped[key]?.let { return it }
    val out = ArrayList<String>()
    var line = ""
    for (word in s.split(' ')) {
        val tryLine = if (line.isEmpty()) word else "$line $word"
        if (text.measureText(tryLine) <= maxW || line.isEmpty()) line = tryLine else { out += line; line = word }
    }
    if (line.isNotEmpty()) out += line
    wrapped[key] = out
    return out
}

/** Bout result (BOUT WON / SHIP LOST / BOTH DESTROYED), or the match result once a fleet is gone, plus fleets left. */
internal fun Renderer.drawResult(c: Canvas, s: GameSession, width: Int, height: Int) {
    val m = s.match
    val b = s.battle
    val fh = minOf(height.toFloat(), width * MenuLayout.FRAME_ASPECT) // the menus' centred band (portrait)
    val top = (height - fh) / 2
    fill.color = colScrim
    c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
    val over = b.bout > 0 && b.outcome != Outcome.PLAYING
    val outcome = if (over) b.outcome else m.outcome
    val headline: String
    val color: Int
    when (outcome) {
        Outcome.HUMAN_WINS -> { headline = if (over) matchWin else if (b.bout > 0) boutWon else resultWin; color = colWin }
        Outcome.ALIEN_WINS -> { headline = if (over) matchLose else if (b.bout > 0) boutLost else resultLose; color = colLose }
        else -> { headline = if (over) matchDraw else if (b.bout > 0) boutDraw else resultDraw; color = colHudText }
    }
    titleText(c, headline, width / 2f, top + fh * 0.45f, fh * (if (over) 0.13f else 0.15f), color)
    text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.CENTER
    if (b.bout > 0) {
        // Both fleets at a glance: human ships nose right left of centre, alien ships facing them; lost ships
        // dim with a red slash (bible 1.8)
        // 40 dp ships, smaller on narrow portrait phones so both rows of four fit across (left and right of centre)
        val box = minOf(dp(40f), (width / 2f - dp(24f) - dp(12f)) / (4 * 1.2f))
        val gap = box * 0.2f
        val ry = top + fh * 0.545f
        for ((side, fleet) in listOf(Side.HUMAN to b.human, Side.ALIEN to b.alien)) {
            for ((i, f) in fleet.ships.withIndex()) {
                val k = if (side == Side.HUMAN) fleet.ships.size - 1 - i else i
                val off = dp(24f) + box / 2 + k * (box + gap)
                val x = if (side == Side.HUMAN) width / 2f - off else width / 2f + off
                val art = menuArtOf[f.type.side.name + f.type.id]!!
                art.alpha = if (f.alive) 255 else 90
                shipIcon(c, art, x, ry, box, faceLeft = side == Side.ALIEN)
                art.alpha = 255
                if (!f.alive) {
                    stroke.color = colLose; stroke.strokeWidth = dp(3f)
                    c.drawLine(x - box * 0.4f, ry + box * 0.4f, x + box * 0.4f, ry - box * 0.4f, stroke)
                }
            }
        }
        text.textSize = fh * 0.045f * L
        text.color = colTagline
        val fleets = context.getString(R.string.bout_fleets, b.human.remaining().size, b.alien.remaining().size)
        fit(fleets, width / 2f, 0f, width.toFloat())
        c.drawText(fleets, width / 2f, top + fh * 0.635f, text)
    }
    text.textSize = fh * 0.055f * L
    text.color = colHudText
    val next = if (b.bout > 0 && !over) boutNext else resultRestart
    fit(next, width / 2f, 0f, width.toFloat())
    c.drawText(next, width / 2f, top + fh * (if (b.bout > 0) 0.72f else 0.66f), text)
}

/** Pulp title lettering: ink offset shadow, ink outline, then the fill (bible "Screens"). */
internal fun Renderer.titleText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int,
                                left: Float = 0f, right: Float = frameW) {
    text.typeface = black
    text.textSkewX = -0.2f
    text.textAlign = Paint.Align.CENTER
    text.textSize = size
    // (the skew leans the top right by about 0.2 of the size; the shadow sits 6 dp right)
    if (checkFit && (x - text.measureText(s) / 2 < left || x + text.measureText(s) / 2 + size * 0.2f + dp(6f) > right))
        overflows.add("title '$s' wider than ${left.toInt()}..${right.toInt()}")
    text.color = colTitleShadow
    c.drawText(s, x + dp(6f), y + dp(6f), text)
    text.color = ink
    text.style = Paint.Style.STROKE
    text.strokeJoin = Paint.Join.ROUND
    text.strokeWidth = dp(6f)
    c.drawText(s, x, y, text)
    text.style = Paint.Style.FILL
    text.color = color
    c.drawText(s, x, y, text)
    text.textSkewX = 0f
    text.typeface = condensed
}

internal fun Renderer.label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
    text.typeface = condensed; text.textSkewX = 0f
    text.textAlign = Paint.Align.CENTER
    text.textSize = size
    text.color = color
    fit(s, x, 0f, frameW)
    c.drawText(s, x, y, text)
}

/** A pill button; selected = yellow fill, ink outline and offset shadow (reads without colour). */
internal fun Renderer.pill(c: Canvas, r: FloatArray, s: String, selected: Boolean, big: Boolean, pressed: Boolean = false) {
    if (pressed) {
        // Pressed "into the page": no shadow, shifted by the shadow offset
        val off = dp(4f)
        c.save(); c.translate(off, off)
        pill(c, r, s, selected, big, pressed = false, shadow = false)
        c.restore()
        return
    }
    pill(c, r, s, selected, big, pressed = false, shadow = selected)
}

internal fun Renderer.pill(c: Canvas, r: FloatArray, s: String, selected: Boolean, big: Boolean, pressed: Boolean, shadow: Boolean) {
    val radius = (r[3] - r[1]) / 2
    if (shadow && !pressed) {
        val off = dp(if (big) 6f else 4f)
        rect.set(r[0] + off, r[1] + off, r[2] + off, r[3] + off)
        fill.color = ink
        c.drawRoundRect(rect, radius, radius, fill)
    }
    rect.set(r[0], r[1], r[2], r[3])
    fill.color = if (selected) colMenuSelected else colMenuButton
    c.drawRoundRect(rect, radius, radius, fill)
    stroke.color = if (selected) ink else colTagline
    stroke.strokeWidth = dp(if (big) 5f else if (selected) 4f else 3f)
    c.drawRoundRect(rect, radius, radius, stroke)
    val h = r[3] - r[1]
    val cx = (r[0] + r[2]) / 2
    if (big) {
        text.typeface = black; text.textSkewX = -0.2f
        text.textAlign = Paint.Align.CENTER
        text.textSize = h * 0.55f
        text.color = ink
        fit(s, cx, r[0] + radius * 0.4f, r[2] - radius * 0.4f)
        c.drawText(s, cx, r[1] + h * 0.7f, text)
        text.textSkewX = 0f; text.typeface = condensed
    } else {
        label(c, s, cx, r[1] + h * 0.66f, h * 0.45f, if (selected) colMenuTextSelected else colMenuText)
        fit(s, cx, r[0] + radius * 0.4f, r[2] - radius * 0.4f)
    }
}

internal fun Renderer.soundToggle(c: Canvas, x: Float, y: Float, r: Float, on: Boolean) {
    fill.color = colButton
    c.drawCircle(x, y, r, fill)
    stroke.color = colButtonInk; stroke.strokeWidth = dp(3f)
    c.drawCircle(x, y, r, stroke)
    // Speaker: a small square and a triangle
    val u = r * 0.18f
    fill.color = colButtonInk
    c.drawRect(x - u * 3f, y - u, x - u * 1.8f, y + u, fill)
    c.save()
    c.translate(x - u * 0.4f, y)
    c.scale(-u * 1.6f, u * 2.2f)
    c.drawPath(arrowHead, fill)
    c.restore()
    stroke.strokeWidth = dp(2.5f)
    if (on) {
        arc.set(x - u * 0.6f, y - u * 1.8f, x + u * 1.4f, y + u * 1.8f)
        c.drawArc(arc, -50f, 100f, false, stroke)
        arc.set(x - u * 0.6f, y - u * 3f, x + u * 3f, y + u * 3f)
        c.drawArc(arc, -50f, 100f, false, stroke)
    } else {
        stroke.strokeWidth = dp(4f)
        c.drawLine(x - u * 3.2f, y + u * 3.2f, x + u * 3.2f, y - u * 3.2f, stroke)
    }
}

internal fun Renderer.drawTitle(c: Canvas, s: GameSession, lay: MenuLayout) {
    val h = lay.frameH
    val w = lay.width.toFloat()
    titleText(c, titleGame, w / 2, lay.titleY, h * 0.11f, colTitle)
    label(c, titleTagline, w / 2, lay.taglineY, h * 0.04f, colTagline)
    label(c, titleSkill, w / 2, lay.skillLabelY, h * 0.04f * L, colTagline)
    for (i in 0 until 3) pill(c, lay.levels[i], levelNames[i], s.settings.level == AiLevel.values()[i], big = false)
    // Formatted only when the arena changes (no per-frame string building)
    if (arenaLabelFor !== s.match.arena) { arenaLabel = s.match.arena.name; arenaLabelFor = s.match.arena }
    pill(c, lay.arena, arenaLabel, selected = false, big = false)
    // Outward arrows at both ends: it's a "cycle through" control, not a fourth skill option
    fill.color = colTagline
    val ay = (lay.arena[1] + lay.arena[3]) / 2
    for (dir in intArrayOf(-1, 1)) {
        c.save()
        c.translate(if (dir < 0) lay.arena[0] + dp(28f) else lay.arena[2] - dp(28f), ay)
        c.scale(dir * dp(14f) / 1.2f, dp(14f) / 2f)
        c.translate(-0.6f, 0f)
        c.drawPath(arrowHead, fill)
        c.restore()
    }
    pill(c, lay.fly, buttonFly, selected = true, big = true, pressed = s.flyPress > 0)
    soundToggle(c, lay.titleSoundX, lay.titleSoundY, lay.soundR, s.settings.sound)
    largeTextToggle(c, lay.titleLargeX, lay.titleLargeY, lay.soundR, s.settings.largeText)
    // (below FLY!: between the tagline and CPU SKILL it covered the label)
    largeTextCaption(c, s, w / 2, lay.fly[3] + h * 0.075f)
}

/**
 * The Large text toggle (bible 1.15): a 48 dp circle with a small and a big A. OFF = SOUND's style; ON = the
 * selected-pill rule (yellow fill, 4 dp ink outline, ink offset shadow), so the state reads without colour.
 */
internal fun Renderer.largeTextToggle(c: Canvas, x: Float, y: Float, r: Float, on: Boolean) {
    if (on) {
        fill.color = ink
        c.drawCircle(x + dp(4f), y + dp(4f), r, fill)
    }
    fill.color = if (on) colMenuSelected else colButton
    c.drawCircle(x, y, r, fill)
    stroke.color = if (on) ink else colButtonInk; stroke.strokeWidth = dp(if (on) 4f else 3f)
    c.drawCircle(x, y, r, stroke)
    text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.LEFT
    text.color = if (on) ink else colButtonInk
    text.textSize = r * 0.5f
    val small = text.measureText("A")
    text.textSize = r * 0.85f
    val big = text.measureText("A")
    val gap = r * 0.06f
    val x0 = x - (small + gap + big) / 2
    val base = y + r * 0.3f
    c.drawText("A", x0 + small + gap, base, text)
    text.textSize = r * 0.5f
    c.drawText("A", x0, base, text)
}

/** "LARGE TEXT: ON/OFF" on an ink plate for 1.5 s after a tap, fading over its last 0.3 s, no motion (bible 1.15). */
internal fun Renderer.largeTextCaption(c: Canvas, s: GameSession, x: Float, y: Float) {
    val t = s.largeTextCaption
    if (t <= 0) return
    val a = (255 * minOf(1.0, t / 0.3)).toInt().coerceIn(0, 255)
    val word = if (s.settings.largeText) largeTextOn else largeTextOff
    text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.CENTER
    text.textSize = (hudLayout?.frameH ?: frameW) * 0.04f * L
    val tw = text.measureText(word)
    val pad = text.textSize * 0.4f
    rect.set(x - tw / 2 - pad, y - text.textSize * 0.95f, x + tw / 2 + pad, y + text.textSize * 0.4f)
    fill.color = ink; fill.alpha = a * 220 / 255
    c.drawRoundRect(rect, pad, pad, fill); fill.alpha = 255
    text.color = colTagline; text.alpha = a
    fit(word, x, 0f, frameW)
    c.drawText(word, x, y, text)
    text.alpha = 255
}

internal fun Renderer.drawPauseButton(c: Canvas, lay: MenuLayout) {
    fill.color = colButton
    c.drawCircle(lay.pauseX, lay.pauseY, lay.pauseR, fill)
    stroke.color = colPauseIcon; stroke.strokeWidth = dp(2f)
    c.drawCircle(lay.pauseX, lay.pauseY, lay.pauseR, stroke)
    fill.color = colPauseIcon
    val bw = dp(6f); val bh = dp(18f); val gap = dp(6f)
    c.drawRect(lay.pauseX - gap / 2 - bw, lay.pauseY - bh / 2, lay.pauseX - gap / 2, lay.pauseY + bh / 2, fill)
    c.drawRect(lay.pauseX + gap / 2, lay.pauseY - bh / 2, lay.pauseX + gap / 2 + bw, lay.pauseY + bh / 2, fill)
}

internal fun Renderer.drawPausePanel(c: Canvas, s: GameSession, lay: MenuLayout) {
    val p = lay.panel
    val corner = dp(16f)
    rect.set(p[0], p[1], p[2], p[3])
    fill.color = colPanel
    c.drawRoundRect(rect, corner, corner, fill)
    // Double comic border: ink outside, cream inside
    stroke.color = ink; stroke.strokeWidth = dp(4f)
    c.drawRoundRect(rect, corner, corner, stroke)
    rect.inset(dp(4f), dp(4f))
    stroke.color = colTagline
    c.drawRoundRect(rect, corner, corner, stroke)
    titleText(c, pauseHeader, (p[0] + p[2]) / 2, lay.panelHeaderY, lay.frameH * 0.08f, colTitle, p[0], p[2])
    pill(c, lay.resume, pauseResume, selected = true, big = false)
    pill(c, lay.quit, pauseQuit, selected = false, big = false)
    soundToggle(c, lay.panelSoundX, lay.panelSoundY, lay.soundR, s.settings.sound)
    largeTextToggle(c, lay.panelLargeX, lay.panelLargeY, lay.soundR, s.settings.largeText)
    // Centred between the PAUSED baseline and RESUME's top
    largeTextCaption(c, s, (p[0] + p[2]) / 2, (lay.panelHeaderY + lay.resume[1]) / 2 + lay.frameH * 0.02f)
}

/**
 * Pick cards' small text (role lines, special, STRONG/WEAK): 0.056 of the card, never under the bible's 12 dp
 * label floor (CEO bd936afb Q3: a landscape phone's cards gave ~8.6 dp). Recorded for the tests.
 */
internal fun Renderer.cardSmall(cardH: Float): Float =
    // never wider than the card allows (a small PC window's cards are too narrow for 12 dp; phones never hit the cap)
    // and, with Normal's fixed rows, two role lines must fit between the role and special rows (2.17 lines)
    minOf(maxOf(cardH * 0.056f, dp(12f)) * L, cardTextCap, if (L <= 1f) cardH * (CARD_SPECIAL_Y - 0.525f) / 2.17f else Float.MAX_VALUE)
        .also { cardSmallText = it }

/**
 * [cardTextCap] for this pick frame: the small-text size at which every card's special line (with its icon),
 * STRONG / WEAK line and two-line role still fit inside the card (6 dp in from each side).
 */
internal fun Renderer.measureCardTextCap(b: FleetBattle, lay: MenuLayout) {
    val r = lay.cards[0]
    val inner = r[2] - r[0] - dp(12f)
    val cardH = r[3] - r[1]
    text.typeface = condensed; text.textSkewX = 0f; text.textSize = 100f
    var cap = Float.MAX_VALUE
    for (i in 0 until minOf(4, b.human.ships.size)) {
        val f = b.human.ships[i]
        val key = f.type.side.name + f.type.id
        val wi = pickable.indexOf(f.type.special)
        val special = text.measureText(nameHuman[wi] + " ×" + (cfg0.ammoOf(f.type.special) - f.ammoUsed))
        cap = minOf(cap, (inner - cardH * 0.075f * 1.2f) * 100f / special)
        strongWeak(f.type.special)?.let { (s, w) -> cap = minOf(cap, inner * 100f / text.measureText(s), inner * 100f / text.measureText(w)) }
        // two role lines at 0.9 of the card's width, with room for the word break
        cap = minOf(cap, 2 * (r[2] - r[0]) * 0.9f * 0.85f * 100f / text.measureText(roleOf[key]!!))
    }
    cardTextCap = cap * 0.98f // (the icon and its left edge round to whole pixels)
}
