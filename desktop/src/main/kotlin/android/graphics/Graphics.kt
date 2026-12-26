// Desktop stand-in for the few android.graphics types the shared Renderer and PlanetArt use, drawn with
// Java2D. Same names and semantics as Android's (angles in degrees, clockwise on screen; colours ARGB ints),
// so the game's drawing code compiles and looks the same on Windows and Linux. Only what the game uses.
@file:Suppress("unused", "MemberVisibilityCanBePrivate", "UNUSED_PARAMETER")

package android.graphics

import java.awt.BasicStroke
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D

object Color {
    const val TRANSPARENT = 0
    const val BLACK = -0x1000000
    const val WHITE = -0x1
    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
}

class RectF(@JvmField var left: Float = 0f, @JvmField var top: Float = 0f, @JvmField var right: Float = 0f, @JvmField var bottom: Float = 0f) {
    fun set(l: Float, t: Float, r: Float, b: Float) { left = l; top = t; right = r; bottom = b }
    fun width() = right - left
    fun height() = bottom - top
    fun centerX() = (left + right) / 2
    fun centerY() = (top + bottom) / 2
    fun inset(dx: Float, dy: Float) { left += dx; top += dy; right -= dx; bottom -= dy }
}

class Matrix {
    internal val t = AffineTransform()
    fun setRotate(degrees: Float, px: Float, py: Float) { t.setToRotation(Math.toRadians(degrees.toDouble()), px.toDouble(), py.toDouble()) }
    fun setRotate(degrees: Float) { t.setToRotation(Math.toRadians(degrees.toDouble())) }
    fun setTranslate(dx: Float, dy: Float) { t.setToTranslation(dx.toDouble(), dy.toDouble()) }
    fun setScale(sx: Float, sy: Float) { t.setToScale(sx.toDouble(), sy.toDouble()) }
}

open class PathEffect
class DashPathEffect(val intervals: FloatArray, val phase: Float) : PathEffect()

class Path {
    enum class Direction { CW, CCW }
    enum class Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE }
    enum class FillType { WINDING, EVEN_ODD }

    internal var p = Path2D.Float(Path2D.WIND_NON_ZERO)
    private var open = false

    var fillType: FillType
        get() = if (p.windingRule == Path2D.WIND_EVEN_ODD) FillType.EVEN_ODD else FillType.WINDING
        set(v) { p.windingRule = if (v == FillType.EVEN_ODD) Path2D.WIND_EVEN_ODD else Path2D.WIND_NON_ZERO }

    private fun ensureStart() { if (!open) { p.moveTo(0f, 0f); open = true } }
    fun reset() { p = Path2D.Float(p.windingRule); open = false }
    fun rewind() = reset()
    fun moveTo(x: Float, y: Float) { p.moveTo(x, y); open = true }
    fun lineTo(x: Float, y: Float) { ensureStart(); p.lineTo(x, y) }
    fun rLineTo(dx: Float, dy: Float) { ensureStart(); val c = p.currentPoint; p.lineTo(c.x + dx, c.y + dy) }
    fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) { ensureStart(); p.quadTo(x1, y1, x2, y2) }
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) { ensureStart(); p.curveTo(x1, y1, x2, y2, x3, y3) }
    fun close() { if (open) p.closePath() }
    fun addCircle(x: Float, y: Float, r: Float, dir: Direction) {
        p.append(Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), false); open = false
    }
    /** Android's arcTo: an arc of [oval] from [start] deg sweeping [sweep] deg (clockwise on screen); a new
     *  sub-path when [forceMoveTo], else joined to the current point by a line. */
    fun arcTo(oval: RectF, start: Float, sweep: Float, forceMoveTo: Boolean) {
        val a = Arc2D.Float(oval.left, oval.top, oval.width(), oval.height(), -start, -sweep, Arc2D.OPEN)
        p.append(a, !forceMoveTo && open); open = true
    }
    fun addOval(o: RectF, dir: Direction) { p.append(Ellipse2D.Float(o.left, o.top, o.width(), o.height()), false); open = false }
    fun addRect(l: Float, t: Float, r: Float, b: Float, dir: Direction) { p.append(Rectangle2D.Float(l, t, r - l, b - t), false); open = false }
    fun addPath(other: Path) { p.append(other.p, false) }
    fun offset(dx: Float, dy: Float) { p.transform(AffineTransform.getTranslateInstance(dx.toDouble(), dy.toDouble())) }
    fun transform(m: Matrix) { p.transform(m.t) }
    fun isEmpty() = p.currentPoint == null
    /** Sets this path to [a] [op] [b], like Android's Path.op(path1, path2, op). */
    fun op(a: Path, b: Path, op: Op): Boolean {
        val x = Area(a.p); val y = Area(b.p)
        when (op) {
            Op.DIFFERENCE -> x.subtract(y)
            Op.INTERSECT -> x.intersect(y)
            Op.UNION -> x.add(y)
            Op.XOR -> x.exclusiveOr(y)
            Op.REVERSE_DIFFERENCE -> { y.subtract(x); x.reset(); x.add(y) }
        }
        p = Path2D.Float(x); open = false
        return true
    }
    internal fun shape(): Shape = p
}

class Typeface private constructor(internal val font: Font) {
    companion object {
        const val NORMAL = 0
        const val BOLD = 1
        const val ITALIC = 2
        const val BOLD_ITALIC = 3
        val DEFAULT = Typeface(Font(Font.SANS_SERIF, Font.PLAIN, 12))
        /**
         * Android's family names, mapped to fonts every Windows and Linux Java has. "Condensed" families get a
         * horizontal squeeze so HUD text keeps the width it has on a phone.
         */
        fun create(family: String?, style: Int): Typeface {
            val awtStyle = (if (style and BOLD != 0) Font.BOLD else 0) or (if (style and ITALIC != 0) Font.ITALIC else 0)
            val black = family?.contains("black") == true
            var f = Font(Font.SANS_SERIF, if (black) Font.BOLD else awtStyle, 12)
            if (family?.contains("condensed") == true) f = f.deriveFont(AffineTransform.getScaleInstance(CONDENSED, 1.0))
            return Typeface(f)
        }
        /** A TTF from the game's assets (on the desktop: the classpath under assets/). */
        fun createFromAsset(assets: android.content.res.AssetManager, path: String): Typeface {
            val s = assets.open(path)
            return s.use { Typeface(Font.createFont(Font.TRUETYPE_FONT, it)) }
        }
        /** Squeeze applied to "condensed" families (Java has no condensed sans on every system). */
        const val CONDENSED = 0.86
    }
}

open class Paint(flags: Int = 0) {
    enum class Style { FILL, STROKE, FILL_AND_STROKE }
    enum class Cap { BUTT, ROUND, SQUARE }
    enum class Join { MITER, ROUND, BEVEL }
    enum class Align { LEFT, CENTER, RIGHT }

    companion object {
        const val ANTI_ALIAS_FLAG = 1
        const val FILTER_BITMAP_FLAG = 2
        const val DITHER_FLAG = 4
        private val frc = FontRenderContext(null, true, true)
    }

    var isAntiAlias = flags and ANTI_ALIAS_FLAG != 0
    var color: Int = Color.BLACK
    var alpha: Int
        get() = color ushr 24
        set(v) { color = (color and 0xFFFFFF) or (v.coerceIn(0, 255) shl 24) }
    var style = Style.FILL
    var strokeWidth = 0f
    var strokeCap = Cap.BUTT
    var strokeJoin = Join.MITER
    var strokeMiter = 4f
    var textSize = 12f
    var textAlign = Align.LEFT
    var textSkewX = 0f
    var letterSpacing = 0f
    var typeface: Typeface? = null
    var pathEffect: PathEffect? = null

    fun setARGB(a: Int, r: Int, g: Int, b: Int) { color = Color.argb(a, r, g, b) }

    private var cachedFont: Font? = null
    private var cachedKey = ""
    internal fun font(): Font {
        val base = (typeface ?: Typeface.DEFAULT).font
        val key = "${System.identityHashCode(base)}/$textSize/$letterSpacing"
        if (key != cachedKey || cachedFont == null) {
            var f = base.deriveFont(textSize)
            if (letterSpacing != 0f) f = f.deriveFont(mapOf(TextAttribute.TRACKING to letterSpacing))
            cachedFont = f; cachedKey = key
        }
        return cachedFont!!
    }

    fun measureText(s: String): Float = if (s.isEmpty()) 0f else font().getStringBounds(s, frc).width.toFloat()
    fun measureText(s: CharSequence, start: Int, end: Int) = measureText(s.subSequence(start, end).toString())

    internal fun layout(s: String) = TextLayout(s, font(), frc)

    internal fun stroke(): BasicStroke {
        val cap = when (strokeCap) { Cap.BUTT -> BasicStroke.CAP_BUTT; Cap.ROUND -> BasicStroke.CAP_ROUND; Cap.SQUARE -> BasicStroke.CAP_SQUARE }
        val join = when (strokeJoin) { Join.MITER -> BasicStroke.JOIN_MITER; Join.ROUND -> BasicStroke.JOIN_ROUND; Join.BEVEL -> BasicStroke.JOIN_BEVEL }
        val w = if (strokeWidth <= 0f) 1f else strokeWidth
        val dash = pathEffect as? DashPathEffect
        return if (dash != null) BasicStroke(w, cap, join, maxOf(1f, strokeMiter), dash.intervals.map { maxOf(it, 0.01f) }.toFloatArray(), dash.phase)
        else BasicStroke(w, cap, join, maxOf(1f, strokeMiter))
    }

    internal fun awtColor() = java.awt.Color(color, true)
}

/**
 * Android-style canvas over a Graphics2D: save/restore of transform and clip, and the draw calls the game
 * uses. Fills and strokes follow the paint's style, as on Android.
 */
class Canvas(g0: Graphics2D, private val w: Int, private val h: Int) {
    /** Where drawing goes now: the window's graphics, or an offscreen layer between saveLayerAlpha and its restore. */
    var g: Graphics2D = g0
        private set
    val width get() = w
    val height get() = h

    private val transforms = ArrayList<AffineTransform>()
    private val clips = ArrayList<Shape?>()

    init {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    }

    fun save(): Int { transforms.add(g.transform); clips.add(g.clip); return transforms.size }

    /** An offscreen layer: drawn into at full opacity, then composited once at [alpha] (like Android's). */
    private class Layer(val parent: Graphics2D, val img: java.awt.image.BufferedImage?, val x: Int, val y: Int, val alpha: Int, val depth: Int)
    private val layers = ArrayList<Layer>()

    /** Like Android's: everything until the matching restore draws as one picture at [alpha] (0..255). */
    fun saveLayerAlpha(left: Float, top: Float, right: Float, bottom: Float, alpha: Int): Int {
        val n = save()
        val box = g.transform.createTransformedShape(Rectangle2D.Float(left, top, right - left, bottom - top)).bounds
            .intersection(java.awt.Rectangle(0, 0, w, h))
        if (box.isEmpty) { layers.add(Layer(g, null, 0, 0, alpha, n)); return n }
        val img = java.awt.image.BufferedImage(box.width, box.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g2 = img.createGraphics()
        g2.setRenderingHints(g.renderingHints)
        g2.translate(-box.x.toDouble(), -box.y.toDouble())
        g2.transform(g.transform)
        layers.add(Layer(g, img, box.x, box.y, alpha, n))
        g = g2
        return n
    }

    fun restore() {
        if (transforms.isEmpty()) return
        val top = layers.lastOrNull()
        if (top != null && top.depth == transforms.size) {
            layers.removeAt(layers.size - 1)
            if (top.img != null) {
                g.dispose()
                g = top.parent
                val t = g.transform
                val comp = g.composite
                g.transform = AffineTransform()
                g.composite = java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, top.alpha.coerceIn(0, 255) / 255f)
                g.drawImage(top.img, top.x, top.y, null)
                g.composite = comp
                g.transform = t
            } else g = top.parent
        }
        g.transform = transforms.removeAt(transforms.size - 1)
        g.clip = clips.removeAt(clips.size - 1)
    }
    fun restoreToCount(n: Int) { while (transforms.size >= n && transforms.isNotEmpty()) restore() }
    fun translate(dx: Float, dy: Float) = g.translate(dx.toDouble(), dy.toDouble())
    fun scale(sx: Float, sy: Float) = g.scale(sx.toDouble(), sy.toDouble())
    fun scale(sx: Float, sy: Float, px: Float, py: Float) { translate(px, py); scale(sx, sy); translate(-px, -py) }
    fun rotate(deg: Float) = g.rotate(Math.toRadians(deg.toDouble()))
    fun rotate(deg: Float, px: Float, py: Float) = g.rotate(Math.toRadians(deg.toDouble()), px.toDouble(), py.toDouble())
    fun clipRect(r: RectF): Boolean { g.clip(Rectangle2D.Float(r.left, r.top, r.width(), r.height())); return true }
    fun clipRect(l: Float, t: Float, r: Float, b: Float): Boolean { g.clip(Rectangle2D.Float(l, t, r - l, b - t)); return true }
    fun clipPath(p: Path): Boolean { g.clip(p.shape()); return true }

    private fun paintShape(s: Shape, p: Paint) {
        g.color = p.awtColor()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, if (p.isAntiAlias) RenderingHints.VALUE_ANTIALIAS_ON else RenderingHints.VALUE_ANTIALIAS_OFF)
        if (p.style != Paint.Style.STROKE) g.fill(s)
        if (p.style != Paint.Style.FILL) { g.stroke = p.stroke(); g.draw(s) }
    }

    fun drawColor(c: Int) {
        val t = g.transform; val clip = g.clip
        g.transform = AffineTransform(); g.clip = null
        g.color = java.awt.Color(c, true)
        g.fillRect(0, 0, w, h)
        g.transform = t; g.clip = clip
    }
    fun drawCircle(cx: Float, cy: Float, r: Float, p: Paint) { if (r > 0) paintShape(Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r), p) }
    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) = paintShape(Rectangle2D.Float(minOf(l, r), minOf(t, b), kotlin.math.abs(r - l), kotlin.math.abs(b - t)), p)
    fun drawRect(r: RectF, p: Paint) = drawRect(r.left, r.top, r.right, r.bottom, p)
    fun drawRoundRect(r: RectF, rx: Float, ry: Float, p: Paint) = drawRoundRect(r.left, r.top, r.right, r.bottom, rx, ry, p)
    fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, p: Paint) =
        paintShape(RoundRectangle2D.Float(l, t, r - l, b - t, 2 * rx, 2 * ry), p)
    fun drawOval(r: RectF, p: Paint) = paintShape(Ellipse2D.Float(r.left, r.top, r.width(), r.height()), p)
    fun drawPath(path: Path, p: Paint) = paintShape(path.shape(), p)
    fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, p: Paint) {
        g.color = p.awtColor(); g.stroke = p.stroke(); g.draw(Line2D.Float(x0, y0, x1, y1))
    }
    /** Android angles: degrees from +x, positive = clockwise on screen. */
    fun drawArc(oval: RectF, start: Float, sweep: Float, useCenter: Boolean, p: Paint) {
        val a = Arc2D.Float(oval.left, oval.top, oval.width(), oval.height(), -start, -sweep, if (useCenter) Arc2D.PIE else Arc2D.OPEN)
        paintShape(a, p)
    }
    /** Points as dots of the paint's stroke width (round or square, by its cap). */
    fun drawPoints(pts: FloatArray, p: Paint) = drawPoints(pts, 0, pts.size, p)
    fun drawPoints(pts: FloatArray, offset: Int, count: Int, p: Paint) {
        g.color = p.awtColor()
        val d = if (p.strokeWidth <= 0f) 1f else p.strokeWidth
        val round = p.strokeCap == Paint.Cap.ROUND
        var i = offset
        while (i + 1 < offset + count) {
            val x = pts[i] - d / 2; val y = pts[i + 1] - d / 2
            if (round) g.fill(Ellipse2D.Float(x, y, d, d)) else g.fill(Rectangle2D.Float(x, y, d, d))
            i += 2
        }
    }
    /** Text on its baseline at (x, y), aligned and skewed like Android's (skew leans the glyphs right for negative values). */
    fun drawText(s: String, x: Float, y: Float, p: Paint) {
        if (s.isEmpty()) return
        val tl = p.layout(s)
        val adv = tl.advance
        val ox = when (p.textAlign) { Paint.Align.LEFT -> 0f; Paint.Align.CENTER -> -adv / 2; Paint.Align.RIGHT -> -adv }
        val at = AffineTransform.getTranslateInstance(x.toDouble(), y.toDouble())
        if (p.textSkewX != 0f) at.concatenate(AffineTransform(1.0, 0.0, p.textSkewX.toDouble(), 1.0, 0.0, 0.0))
        at.translate(ox.toDouble(), 0.0)
        paintShape(tl.getOutline(at), p)
    }
}
