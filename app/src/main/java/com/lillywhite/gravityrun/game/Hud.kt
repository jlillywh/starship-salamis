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
import com.lillywhite.gravityrun.game.Renderer.Companion.CARD_PIPS_Y
import com.lillywhite.gravityrun.game.Renderer.Companion.CARD_SPECIAL_Y
import com.lillywhite.gravityrun.game.Renderer.Companion.FIRE_HINT_TIME
import com.lillywhite.gravityrun.game.Renderer.Companion.MARKER_INSET_Y
import com.lillywhite.gravityrun.game.Renderer.Companion.MARKER_INSET_Y_FREE
import com.lillywhite.gravityrun.game.Renderer.Companion.MINIMAP_EDGE_ALPHA
import com.lillywhite.gravityrun.game.Renderer.Companion.MINIMAP_PANEL_ALPHA
import com.lillywhite.gravityrun.game.Renderer.Companion.NEAR_PLANET
import com.lillywhite.gravityrun.game.Renderer.Companion.READY_FLASH
import com.lillywhite.gravityrun.game.Renderer.Companion.SHOT_PULSE

// The HUD (hull pips, energy bars, weapon icons, touch buttons), the edge-of-screen markers and the minimap,
// split out of Renderer.kt (night 2026-12-24) before it passed 1,500 lines. Extensions on Renderer: they use its
// paints, colours and scratch arrays.

/** Edge-of-screen arrows: a big one (with distance) for the CPU ship, small ones for nearby planets. */
internal fun Renderer.drawMarkers(c: Canvas, m: Match, cam: Camera, width: Int, height: Int, t: TouchControls?, lay: MenuLayout?) {
    val hw = width / 2.0
    val hh = height / 2.0
    val insetX = dp(34f).toDouble()
    // Markers stay in the band between the HUD/minimap at the top and the flight buttons at the bottom;
    // with no on-screen buttons (desktop keyboard / pad play) they only need to clear the HUD
    val insetY = ui / 2.0 * (if (t == null) MARKER_INSET_Y_FREE else MARKER_INSET_Y) // (UI units: HUD and buttons)
    // The CPU's marker first: it always shows; a planet marker that would sit on it, or on a nearer planet's
    // marker, is left out (the minimap still shows every world)
    placedCount = 0
    val a = m.alien
    var cpuShown = false
    var cpuX = 0f; var cpuY = 0f; var cpuAngle = 0.0; var cpuDist = 0.0
    if (a.alive) {
        val dx = cam.offsetX(a.x)
        val dy = cam.offsetY(a.y)
        val pad = m.cfg.shipRadius * scale
        if (edgeMarker(dx * scale, dy * scale, hw + pad, hh + pad, insetX, insetY, marker)) {
            clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(15f), dp(14f) * L, width, height)
            cpuX = markerAt[0]; cpuY = markerAt[1]; cpuAngle = marker[2]; cpuDist = sqrt(dx * dx + dy * dy)
            cpuShown = true
            place(cpuX, cpuY, cpuAngle, dp(15f), dp(14f) * L)
        }
    }
    // nearest worlds first
    val n = m.arena.planets.size
    for (i in 0 until n) { order[i] = i; orderKey[i] = surfaceOf(m, cam, i) }
    for (i in 1 until n) { var j = i; while (j > 0 && orderKey[order[j - 1]] > orderKey[order[j]]) { val tmp = order[j]; order[j] = order[j - 1]; order[j - 1] = tmp; j-- } }
    for (k in 0 until n) {
        val i = order[k]
        val p = m.arena.planets[i]
        val dx = cam.offsetX(m.physics.planetX(i))
        val dy = cam.offsetY(m.physics.planetY(i))
        val surface = orderKey[i]
        val r = p.radius * scale
        if (surface > NEAR_PLANET) continue
        if (!edgeMarker(dx * scale, dy * scale, hw + r, hh + r, insetX, insetY, marker)) continue
        clear(t, lay, width / 2f + marker[0].toFloat(), height / 2f + marker[1].toFloat(), marker[2], dp(8f), dp(11f) * L, width, height)
        if (onPlaced(markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f) * L)) continue
        place(markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f) * L)
        arrow(c, markerAt[0], markerAt[1], marker[2], dp(8f), colMapPlanet[p.look.ordinal])
        distance(c, surface, markerAt[0], markerAt[1], marker[2], dp(8f), dp(11f) * L)
    }
    if (cpuShown) {
        arrow(c, cpuX, cpuY, cpuAngle, dp(15f), colHudAlien)
        distance(c, cpuDist, cpuX, cpuY, cpuAngle, dp(15f), dp(14f) * L)
    }
}

internal fun Renderer.surfaceOf(m: Match, cam: Camera, i: Int): Double {
    val dx = cam.offsetX(m.physics.planetX(i))
    val dy = cam.offsetY(m.physics.planetY(i))
    return sqrt(dx * dx + dy * dy) - m.arena.planets[i].radius
}

internal fun Renderer.discs(ax: Float, ay: Float, ar: Float, bx: Float, by: Float, br: Float): Boolean {
    val d = ar + br + dp(2f)
    return (ax - bx) * (ax - bx) + (ay - by) * (ay - by) < d * d
}

/** Markers placed this frame: arrow x, y, radius, label x, y, radius. */

internal fun Renderer.place(x: Float, y: Float, angle: Double, size: Float, textSize: Float) {
    if (placedCount >= 65) return
    val o = placedCount++ * 6
    val back = size * 2.2f
    placed[o] = x; placed[o + 1] = y; placed[o + 2] = size
    placed[o + 3] = x - cos(angle).toFloat() * back; placed[o + 4] = y - sin(angle).toFloat() * back; placed[o + 5] = textSize * 1.3f
}

/** True if a marker at (x, y) (arrow and label) would touch one already placed this frame (2 dp apart). */
internal fun Renderer.onPlaced(x: Float, y: Float, angle: Double, size: Float, textSize: Float): Boolean {
    val back = size * 2.2f
    val lx = x - cos(angle).toFloat() * back
    val ly = y - sin(angle).toFloat() * back
    val lr = textSize * 1.3f
    for (k in 0 until placedCount) {
        val o = k * 6
        for (q in 0..1) {
            val bx = placed[o + q * 3]; val by = placed[o + q * 3 + 1]; val br = placed[o + q * 3 + 2]
            if (discs(x, y, size, bx, by, br) || discs(lx, ly, lr, bx, by, br)) return true
        }
    }
    return false
}


/** Where an edge marker goes once slid clear of the buttons and the pause button (into [markerAt]). */
internal fun Renderer.clear(t: TouchControls?, lay: MenuLayout?, x: Float, y: Float, angle: Double, size: Float, textSize: Float, width: Int, height: Int) {
    val back = size * 2.2f
    val lx = -cos(angle).toFloat() * back
    val ly = -sin(angle).toFloat() * back
    val reach = size + dp(16f)
    val labelReach = textSize * 1.3f + dp(8f)
    markerAt[0] = x; markerAt[1] = y
    t?.clearMarker(x, y, reach, lx, ly, labelReach,
        width / 2f, height / 2f, lay?.pauseX ?: 0f, lay?.pauseY ?: 0f, lay?.pauseR ?: 0f, markerAt)
    val px = markerAt[0]
    var py = markerAt[1]
    val gap = dp(6f)
    val ty = ly + textSize * 0.35f
    val tr = textSize * 0.8f + gap
    var moved = false
    var n = 0
    // The round-start hint plates sit beside the right-hand buttons: a marker touching one moves up along
    // the edge until it keeps 6 dp clear (artist large-screen pass, bible 1.10)
    while (n++ < 2000 && py > 0f && (onPlate(px, py, size + gap) || onPlate(px + lx, py + ty, tr))) { py -= dp(2f); moved = true }
    // Narrow screens put the minimap under the player's HUD block: a marker touching it moves down
    val map = lay?.minimap
    if (map != null) {
        n = 0
        while (n++ < 2000 && py < height && (onRect(map, px, py, size + gap) || onRect(map, px + lx, py + ty, tr))) { py += dp(2f); moved = true }
    }
    markerAt[1] = py
    if (moved && t != null) t.clearMarker(px, py, reach, lx, ly, labelReach,
        width / 2f, height / 2f, lay?.pauseX ?: 0f, lay?.pauseY ?: 0f, lay?.pauseR ?: 0f, markerAt)
    if (checkFit) {
        val mx = markerAt[0]; val my = markerAt[1]
        if (map != null && (onRect(map, mx, my, size) || onRect(map, mx + lx, my + ty, textSize * 0.8f))) overflows.add("edge marker on the minimap at ${mx.toInt()},${my.toInt()}")
        if (onPlate(mx, my, size) || onPlate(mx + lx, my + ty, textSize * 0.8f)) overflows.add("edge marker on a hint plate at ${mx.toInt()},${my.toInt()}")
    }
}

internal fun Renderer.onRect(p: FloatArray, x: Float, y: Float, reach: Float): Boolean {
    val nx = x.coerceIn(p[0], p[2]); val ny = y.coerceIn(p[1], p[3])
    val dx = x - nx; val dy = y - ny
    return dx * dx + dy * dy < reach * reach
}

/** True if a disc at (x, y) of radius [reach] touches one of this frame's hint plates. */
internal fun Renderer.onPlate(x: Float, y: Float, reach: Float): Boolean {
    for (i in 0 until plateCount) if (onRect(plates[i], x, y, reach)) return true
    return false
}

/** A pulp arrowhead with an ink outline, pointing along [angle]. */
internal fun Renderer.arrow(c: Canvas, x: Float, y: Float, angle: Double, size: Float, color: Int) {
    c.save()
    c.translate(x, y)
    c.rotate(Math.toDegrees(angle).toFloat())
    c.scale(size, size * 0.8f)
    c.translate(-0.6f, 0f)
    fill.color = color
    c.drawPath(arrowHead, fill)
    stroke.color = ink; stroke.strokeWidth = 2.5f / size
    c.drawPath(arrowHead, stroke)
    c.restore()
    stroke.strokeWidth = 1f
}

/** "1.8k"-style distance label just behind an arrow (towards the screen centre). */
internal fun Renderer.distance(c: Canvas, d: Double, x: Float, y: Float, angle: Double, size: Float, textSize: Float) {
    val k = (d / 100).toInt().coerceIn(0, distLabels.size - 1)
    val back = size * 2.2f
    text.typeface = condensed; text.textSkewX = 0f
    text.textAlign = Paint.Align.CENTER
    text.textSize = textSize
    val tx = x - cos(angle).toFloat() * back
    val ty = y - sin(angle).toFloat() * back + textSize * 0.35f
    // Ink outline first, so the label reads over bright planets too
    text.color = ink
    text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = textSize * 0.22f
    c.drawText(distLabels[k], tx, ty, text)
    text.style = Paint.Style.FILL
    text.color = colHudText
    c.drawText(distLabels[k], tx, ty, text)
}

/** The whole world in the top-left box beside the player's HUD, centred on the camera (so the player is always in the middle). */
internal fun Renderer.drawMinimap(c: Canvas, m: Match, cam: Camera, lay: MenuLayout, width: Int, height: Int) {
    val r = lay.minimap
    val mw = r[2] - r[0]
    val mh = r[3] - r[1]
    val cx = (r[0] + r[2]) / 2
    val cy = (r[1] + r[3]) / 2
    val cfg = m.cfg
    rect.set(r[0], r[1], r[2], r[3])
    // Semi-transparent (Jason's 2026-12-22 list): the world shows through the panel, the marks stay clear
    fill.color = colPanel; fill.alpha = MINIMAP_PANEL_ALPHA
    c.drawRoundRect(rect, dp(6f), dp(6f), fill)
    fill.alpha = 255
    c.save()
    c.clipRect(rect)
    // The part of the world on screen right now
    val vw = (width / scale / cfg.width * mw).toFloat()
    val vh = (height / scale / cfg.height * mh).toFloat()
    stroke.color = colHullEmpty; stroke.strokeWidth = dp(1f)
    c.drawRect(cx - vw / 2, cy - vh / 2, cx + vw / 2, cy + vh / 2, stroke)
    for (i in m.arena.planets.indices) {
        val p = m.arena.planets[i]
        val x = cx + minimapOffset(cam.offsetX(m.physics.planetX(i)), cfg.width, mw.toDouble()).toFloat()
        val y = cy + minimapOffset(cam.offsetY(m.physics.planetY(i)), cfg.height, mh.toDouble()).toFloat()
        fill.color = colMapPlanet[p.look.ordinal]
        c.drawCircle(x, y, maxOf(dp(2f), (p.radius / cfg.width * mw).toFloat()), fill)
    }
    // Ships keep the HUD's shape cue: human square, alien dot
    val u = dp(3f)
    if (m.human.alive) {
        val x = cx + minimapOffset(cam.offsetX(m.human.x), cfg.width, mw.toDouble()).toFloat()
        val y = cy + minimapOffset(cam.offsetY(m.human.y), cfg.height, mh.toDouble()).toFloat()
        fill.color = colHudHuman; c.drawRect(x - u, y - u, x + u, y + u, fill)
    }
    if (m.alien.alive) {
        val x = cx + minimapOffset(cam.offsetX(m.alien.x), cfg.width, mw.toDouble()).toFloat()
        val y = cy + minimapOffset(cam.offsetY(m.alien.y), cfg.height, mh.toDouble()).toFloat()
        fill.color = colHudAlien; c.drawCircle(x, y, u * 1.1f, fill)
    }
    c.restore()
    stroke.color = colTagline; stroke.strokeWidth = dp(1.5f); stroke.alpha = MINIMAP_EDGE_ALPHA
    c.drawRoundRect(rect, dp(6f), dp(6f), stroke)
    stroke.alpha = 255
}

internal fun Renderer.drawHud(c: Canvas, m: Match, width: Int) {
    val h = 0.042f * ui * L
    val pad = ui * MenuLayout.HUD_PAD
    text.typeface = condensed; text.textSkewX = 0f
    text.textSize = h
    text.textAlign = Paint.Align.LEFT
    text.color = colHudHuman
    c.drawText(shipName(m.human.type, Side.HUMAN), pad, pad + h, text)
    pips(c, m.human.hull, m.human.profile.hull, pad, pad + h * 1.5f, h, colHudHuman, rightToLeft = false)
    text.textAlign = Paint.Align.RIGHT
    text.color = colHudAlien
    c.drawText(shipName(m.alien.type, Side.ALIEN), width - pad, pad + h, text)
    pips(c, m.alien.hull, m.alien.profile.hull, width - pad, pad + h * 1.5f, h, colHudAlien, rightToLeft = true)
    // Each side's locked-in weapon, as its icon beside the hull pips
    val sz = (h * 1.7f).toInt()
    val top = pad.toInt()
    text.textSize = h
    val hx = (pad + text.measureText(shipName(m.human.type, Side.HUMAN)) + h * 0.5f).toInt()
    weaponIcon(m.human.weapon, Side.HUMAN)?.let { it.setBounds(hx, top, hx + sz, top + sz); it.draw(c) }
    val ax = (width - pad - text.measureText(shipName(m.alien.type, Side.ALIEN)) - h * 0.5f).toInt() - sz
    weaponIcon(m.alien.weapon, Side.ALIEN)?.let { it.setBounds(ax, top, ax + sz, top + sz); it.draw(c) }
    // ...with the special shots left in its clip
    text.textSize = h * 0.8f
    text.textAlign = Paint.Align.LEFT
    text.color = if (m.ammoLeft(m.human) > 0) colHudHuman else colOverheat
    outlined(c, ammoText(m.ammoLeft(m.human)), (hx + sz).toFloat() + h * 0.15f, top + sz * 0.85f)
    text.textAlign = Paint.Align.RIGHT
    text.color = if (m.ammoLeft(m.alien) > 0) colHudAlien else colOverheat
    val ammoA = ammoText(m.ammoLeft(m.alien))
    outlined(c, ammoA, ax.toFloat() - h * 0.15f, top + sz * 0.85f)
    if (checkFit) {
        // The minimap keeps 0.04 U clear of both corner blocks (artist large-screen pass, bible 1.10)
        val lay = hudLayout
        if (lay != null) {
            val alienLeft = ax - h * 0.15f - text.measureText(ammoA)
            val playerRight = hx + sz + h * 0.15f + text.measureText(ammoText(m.ammoLeft(m.human)))
            val gap = ui * 0.04f
            val mapTop = lay.minimap[1] < pad + h * 1.5f + h // minimap level with the name row
            if (mapTop && (lay.minimap[2] + gap > alienLeft || lay.minimap[0] - gap < playerRight))
                overflows.add("minimap ${lay.minimap[0].toInt()}..${lay.minimap[2].toInt()} vs HUD blocks ${playerRight.toInt()}/${alienLeft.toInt()}")
        }
    }
}

/** HUD text with a thin ink outline (reads over the bright sun; artist large-screen pass). */
internal fun Renderer.outlined(c: Canvas, s: String, x: Float, y: Float) {
    val col = text.color
    text.color = ink
    text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = dp(1.5f) * 2
    c.drawText(s, x, y, text)
    text.style = Paint.Style.FILL
    text.color = col
    c.drawText(s, x, y, text)
}

internal fun Renderer.ammoText(n: Int) = if (n in ammoTexts.indices) ammoTexts[n] else "×$n"

internal fun Renderer.weaponIcon(k: WeaponKind, side: Side): Drawable? {
    val i = pickable.indexOf(k)
    if (i < 0) return null
    return (if (side == Side.HUMAN) iconHuman else iconAlien)[i]
}

/**
 * Weapon-energy bars (our own "blaster battery"): a segmented gauge, one notch per shot's worth. Ready =
 * the side's shot colour; locked out = hot orange with ink hazard stripes, blinking, plus RECHARGING by
 * the player's bar; back from a lockout = a short cream flash around the bar.
 */
internal fun Renderer.drawEnergy(c: Canvas, m: Match, lay: MenuLayout) {
    energyBar(c, m, m.human, lay.playerBar, colHumanShot, big = true)
    energyBar(c, m, m.alien, lay.cpuBar, colAlienShot, big = false)
}

internal fun Renderer.energyBar(c: Canvas, m: Match, s: Ship, r: FloatArray, ready: Int, big: Boolean) {
    val cfg = m.cfg
    val bh = r[3] - r[1]
    val corner = bh / 2
    rect.set(r[0], r[1], r[2], r[3])
    fill.color = colHullEmpty
    c.drawRoundRect(rect, corner, corner, fill)
    val f = (s.energy / cfg.energyMax).toFloat().coerceIn(0f, 1f)
    val right = r[0] + (r[2] - r[0]) * f
    c.save()
    c.clipRect(r[0], r[1], right, r[3])
    if (s.overheated) {
        val blink = ((m.time * 4).toInt() % 2 == 0)
        fill.color = if (blink) colOverheat else colOverheatDim
        c.drawRoundRect(rect, corner, corner, fill)
        // Diagonal ink hazard stripes
        stroke.color = ink; stroke.strokeWidth = bh * 0.28f
        var x = r[0] - bh
        while (x < r[2]) { c.drawLine(x, r[3], x + bh, r[1], stroke); x += bh * 0.9f }
    } else {
        fill.color = ready
        c.drawRoundRect(rect, corner, corner, fill)
    }
    c.restore()
    // One notch per shot's worth of energy (big bar only): you can count the shots left
    if (big) {
        stroke.color = ink; stroke.strokeWidth = maxOf(1f, bh * 0.12f)
        val cost = s.ammo.energy
        var e = cost
        while (e < cfg.energyMax - 1e-9) {
            val x = r[0] + (r[2] - r[0]) * (e / cfg.energyMax).toFloat()
            c.drawLine(x, r[1], x, r[3], stroke)
            e += cost
        }
    }
    stroke.color = ink; stroke.strokeWidth = maxOf(1.5f, bh * (if (big) 0.16f else 0.22f))
    c.drawRoundRect(rect, corner, corner, stroke)
    if (s.sinceReady < READY_FLASH) {
        val a = (1 - s.sinceReady / READY_FLASH).toFloat()
        stroke.color = colTagline; stroke.alpha = (a * 255).toInt(); stroke.strokeWidth = dp(3f)
        rect.inset(-dp(3f), -dp(3f))
        c.drawRoundRect(rect, corner + dp(3f), corner + dp(3f), stroke)
        stroke.alpha = 255
    }
    if (big && s.overheated && s.alive) {
        text.typeface = condensed; text.textSkewX = 0f
        text.textAlign = Paint.Align.LEFT
        text.textSize = bh * 0.95f * L
        text.color = colOverheat
        c.drawText(hudRecharging, r[2] + bh * 0.6f, r[3] - bh * 0.12f, text)
    }
}

internal fun Renderer.pips(c: Canvas, hull: Int, max: Int, x0: Float, y: Float, h: Float, color: Int, rightToLeft: Boolean) {
    // Compact so they stay in the corner. Human pips are squares, alien pips round dots:
    // a shape cue that doesn't depend on colour (bible)
    val w = h * 0.6f
    val gap = h * 0.2f
    stroke.color = ink; stroke.strokeWidth = h * 0.12f
    for (i in 0 until max) {
        val left = if (rightToLeft) x0 - (i + 1) * w - i * gap else x0 + i * (w + gap)
        fill.color = if (i < hull) color else colHullEmpty
        if (rightToLeft) {
            val cx = left + w / 2
            val cy = y + h * 0.3f
            c.drawCircle(cx, cy, h * 0.3f, fill)
            c.drawCircle(cx, cy, h * 0.3f, stroke)
        } else {
            c.drawRect(left, y, left + w, y + h * 0.6f, fill)
            c.drawRect(left, y, left + w, y + h * 0.6f, stroke)
        }
    }
}

internal fun Renderer.drawButtons(c: Canvas, t: TouchControls, s: GameSession) {
    val r = t.radius
    for (b in TouchControls.Button.values()) {
        if (b == TouchControls.Button.FIRE || b == TouchControls.Button.SPECIAL) { actionButton(c, t, s, b); continue }
        val x = t.cx[b.ordinal]
        val y = t.cy[b.ordinal]
        fill.color = if (t.pressed(b)) colButtonPressed else colButton
        c.drawCircle(x, y, r, fill)
        stroke.color = colButtonInk; stroke.strokeWidth = r * 0.07f
        c.drawCircle(x, y, r, stroke)
        fill.color = colButtonInk
        when (b) {
            TouchControls.Button.LEFT, TouchControls.Button.RIGHT -> {
                // A curved arrow: a 200-degree arc with a head at its end
                val dir = if (b == TouchControls.Button.RIGHT) 1f else -1f
                val a = r * 0.45f
                arc.set(x - a, y - a, x + a, y + a)
                stroke.strokeWidth = r * 0.12f
                c.drawArc(arc, if (dir > 0) 160f else 20f, 200f * dir, false, stroke)
                c.save()
                c.translate(x + a * dir, y)
                c.rotate(90f)
                c.scale(r * 0.16f, r * 0.16f)
                c.drawPath(arrowHead, fill)
                c.restore()
            }
            TouchControls.Button.THRUST -> {
                // A bold "forward" arrow (thrust pushes along the nose)
                c.save()
                c.translate(x, y + r * 0.2f)
                c.rotate(-90f)
                c.scale(r * 0.42f, r * 0.5f)
                c.drawPath(arrowHead, fill)
                c.restore()
                stroke.strokeWidth = r * 0.16f
                c.drawLine(x, y + r * 0.2f, x, y + r * 0.55f, stroke)
            }
            TouchControls.Button.FIRE, TouchControls.Button.SPECIAL -> {} // drawn by actionButton
        }
    }
}

/**
 * FIRE and SPECIAL (playtest 0.7.1: "I press shoot and it doesn't seem to fire"; CEO 2026-12-22: a
 * blaster that recharges plus a special with a fixed clip). FIRE wears the blaster's energy as a ring
 * (one notch per shot): locked out = hazard orange, dimmed and RECHARGING. SPECIAL carries the picked
 * weapon's icon and one ring segment per shot left: spent = EMPTY. Both sink when pressed, pulse on a
 * shot, and flash orange and shake on a press that can't fire. For the first seconds of a round a label
 * says what each does.
 */
internal fun Renderer.actionButton(c: Canvas, t: TouchControls, s: GameSession, b: TouchControls.Button) {
    val m = s.match
    val h = m.human
    val cfg = m.cfg
    val special = b == TouchControls.Button.SPECIAL
    val r = t.rad[b.ordinal]
    val pressed = t.pressed(b)
    val dud = if (special) s.specialDudFlash else s.dudFlash
    val shakeX = if (dud > 0) (sin(m.time * 90.0) * r * 0.07 * dud / GameSession.DUD_FLASH).toFloat() else 0f
    val x = t.cx[b.ordinal] + shakeX
    val y = t.cy[b.ordinal]
    val br = if (pressed) r * 0.93f else r
    val empty = special && m.ammoLeft(h) == 0
    val locked = !special && h.overheated
    // The ring: blaster energy, or one segment per special shot left
    val ringR = r * 1.17f
    val ringW = r * 0.15f
    arc.set(x - ringR, y - ringR, x + ringR, y + ringR)
    stroke.color = ink; stroke.strokeWidth = ringW + r * 0.08f
    c.drawCircle(x, y, ringR, stroke)
    stroke.color = colHullEmpty; stroke.strokeWidth = ringW
    c.drawCircle(x, y, ringR, stroke)
    if (special) {
        val ammo = cfg.ammoOf(h.weapon)
        val left = m.ammoLeft(h)
        val seg = 360f / ammo.coerceAtLeast(1)
        for (i in 0 until ammo) {
            stroke.color = if (i >= ammo - left) colSpecial else colHullEmpty
            c.drawArc(arc, -90f + i * seg + 5f, seg - 10f, false, stroke)
        }
    } else {
        val f = (h.energy / cfg.energyMax).toFloat().coerceIn(0f, 1f)
        stroke.color = if (locked) (if ((m.time * 4).toInt() % 2 == 0) colOverheat else colOverheatDim) else colHumanShot
        c.drawArc(arc, -90f, 360f * f, false, stroke)
        // One notch per shot's worth (count your shots without looking at the HUD)
        stroke.color = ink; stroke.strokeWidth = maxOf(1.5f, r * 0.04f)
        val cost = h.ammo.energy
        var e = cost
        while (e < cfg.energyMax - 1e-9) {
            val a = (-PI / 2 + 2 * PI * e / cfg.energyMax).toFloat()
            c.drawLine(x + cos(a) * (ringR - ringW / 2), y + sin(a) * (ringR - ringW / 2), x + cos(a) * (ringR + ringW / 2), y + sin(a) * (ringR + ringW / 2), stroke)
            e += cost
        }
    }
    // The button itself: the blaster's starburst, or the special's icon
    fill.color = if (pressed) colButtonPressed else colButton
    c.drawCircle(x, y, br, fill)
    stroke.color = colButtonInk; stroke.strokeWidth = r * 0.07f
    c.drawCircle(x, y, br, stroke)
    val icon = if (special) pickable.indexOf(h.weapon).let { if (it < 0) null else buttonIconHuman[it] } else null
    if (icon != null) {
        val half = (br * 0.66f).toInt()
        icon.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
        icon.alpha = if (empty) 90 else 255
        icon.draw(c)
        icon.alpha = 255
    } else {
        fill.color = colButtonInk
        if (locked) fill.alpha = 90
        c.save(); c.translate(x, y); c.scale(br * 0.5f, br * 0.5f); c.drawPath(burst, fill); c.restore()
        fill.alpha = 255
    }
    // Just fired: a cream pulse racing outwards
    val cd = if (special) h.specialCooldown else h.cooldown
    val since = (if (special) cfg.cooldownOf(h.weapon) else cfg.cooldownOf(h.ammo.kind, h.profile) * h.ammo.pauseScale) - cd
    if (cd > 0 && since < SHOT_PULSE) {
        val k = (since / SHOT_PULSE).toFloat()
        stroke.color = colTagline; stroke.alpha = ((1 - k) * 255).toInt(); stroke.strokeWidth = r * 0.1f
        c.drawCircle(x, y, ringR + r * 0.1f + r * 0.35f * k, stroke)
        stroke.alpha = 255
    }
    // Blaster ready again after a lockout: the same pulse, slower
    if (!special && h.sinceReady < READY_FLASH) {
        val k = (h.sinceReady / READY_FLASH).toFloat()
        stroke.color = colTagline; stroke.alpha = ((1 - k) * 255).toInt(); stroke.strokeWidth = r * 0.12f
        c.drawCircle(x, y, ringR + r * 0.45f * k, stroke)
        stroke.alpha = 255
    }
    // A press that couldn't fire: an orange flash on the ring
    if (dud > 0) {
        stroke.color = colOverheat; stroke.alpha = (255 * dud / GameSession.DUD_FLASH).toInt(); stroke.strokeWidth = ringW * 1.3f
        c.drawCircle(x, y, ringR, stroke)
        stroke.alpha = 255
    }
    if ((locked || empty) && h.alive) {
        // RECHARGING / EMPTY on an ink plate across the button
        val word = if (empty) hudEmpty else hudRecharging
        text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.CENTER
        text.textSize = minOf(r * 0.3f, t.radius * 0.26f)
        val tw = text.measureText(word)
        rect.set(x - tw / 2 - r * 0.1f, y - text.textSize * 0.7f, x + tw / 2 + r * 0.1f, y + text.textSize * 0.7f)
        fill.color = ink; c.drawRoundRect(rect, r * 0.08f, r * 0.08f, fill)
        text.color = colOverheat
        c.drawText(word, x, y + text.textSize * 0.35f, text)
    }
    // Round start: say what the button does, to its left
    if (m.time < FIRE_HINT_TIME && m.outcome == Outcome.PLAYING) {
        val hint = if (special) {
            val i = WeaponKind.PICKABLE.indexOf(h.weapon)
            specialHint.format(if (i >= 0) nameHuman[i] else "", cfg.ammoOf(h.weapon))
        } else fireHintFor(h)
        val a = (255 * (1 - ((m.time - (FIRE_HINT_TIME - 1)).coerceAtLeast(0.0)))).toInt().coerceIn(0, 255)
        text.typeface = condensed; text.textSkewX = 0f; text.textAlign = Paint.Align.RIGHT
        text.textSize = t.radius * 0.3f * L
        // FIRE's label goes above THRUST (FIRE has THRUST beside it); SPECIAL's to its left
        val tx = if (special) t.cx[b.ordinal] - ringR - t.radius * 0.25f else t.cx[TouchControls.Button.THRUST.ordinal] + t.radius
        val ty = if (special) y + text.textSize * 0.35f else t.cy[TouchControls.Button.THRUST.ordinal] - t.radius * 1.45f
        val tw = text.measureText(hint)
        rect.set(tx - tw - r * 0.15f, ty - text.textSize * 1.05f, tx + r * 0.15f, ty + text.textSize * 0.38f)
        if (plateCount < plates.size) { val p = plates[plateCount++]; p[0] = rect.left; p[1] = rect.top; p[2] = rect.right; p[3] = rect.bottom }
        fill.color = ink; fill.alpha = a * 200 / 255; c.drawRoundRect(rect, r * 0.1f, r * 0.1f, fill); fill.alpha = 255
        text.color = colTagline; text.alpha = a
        c.drawText(hint, tx, ty, text)
        text.alpha = 255
    }
}

/** FIRE's round-start hint for [h]: let go to blow for the fuse shell, else "HOLD: <its own ammo>" (bible 1.17). */
internal fun Renderer.fireHintFor(h: Ship): String =
    if (h.ammo.kind == WeaponKind.FUSE) fuseHint else fireHints[h.ammo.id] ?: fireHint
