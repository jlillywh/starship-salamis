@file:Suppress("unused")

package android.graphics.drawable

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Desktop stand-in for android.graphics.drawable.Drawable: bounds, alpha, draw. */
abstract class Drawable {
    var boundsLeft = 0; var boundsTop = 0; var boundsRight = 0; var boundsBottom = 0
    open var alpha: Int = 255
    fun setBounds(l: Int, t: Int, r: Int, b: Int) { boundsLeft = l; boundsTop = t; boundsRight = r; boundsBottom = b }
    open fun mutate(): Drawable = this
    abstract fun draw(canvas: Canvas)
}

/**
 * An Android vector drawable read from its XML (the game's ships and weapon icons): each <path> with its
 * fill, stroke, width, caps, joins and fill type, scaled from the viewport into the bounds. Path data uses
 * the SVG commands M/m L/l H/h V/v C/c Q/q Z/z.
 */
class VectorDrawable(private val viewportW: Float, private val viewportH: Float, private val parts: List<Part>) : Drawable() {
    class Part(val path: Path, val fill: Int?, val stroke: Int?, val strokeWidth: Float, val cap: Paint.Cap, val join: Paint.Join)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** A copy with its own alpha (Android's mutate()). */
    override fun mutate(): Drawable = VectorDrawable(viewportW, viewportH, parts)

    override fun draw(canvas: Canvas) {
        val w = (boundsRight - boundsLeft).toFloat(); val h = (boundsBottom - boundsTop).toFloat()
        if (w <= 0 || h <= 0) return
        canvas.save()
        canvas.translate(boundsLeft.toFloat(), boundsTop.toFloat())
        canvas.scale(w / viewportW, h / viewportH)
        for (p in parts) {
            if (p.fill != null) { fillPaint.color = p.fill; fillPaint.alpha = (fillPaint.alpha * alpha) / 255; canvas.drawPath(p.path, fillPaint) }
            if (p.stroke != null && p.strokeWidth > 0) {
                strokePaint.color = p.stroke; strokePaint.alpha = (strokePaint.alpha * alpha) / 255
                strokePaint.strokeWidth = p.strokeWidth; strokePaint.strokeCap = p.cap; strokePaint.strokeJoin = p.join
                canvas.drawPath(p.path, strokePaint)
            }
        }
        canvas.restore()
    }

    companion object {
        /** Parses a vector drawable's XML text. */
        fun parse(xml: String): VectorDrawable {
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(xml.byteInputStream())
            val ns = "http://schemas.android.com/apk/res/android"
            val root = doc.documentElement
            fun attr(e: org.w3c.dom.Element, n: String) = e.getAttributeNS(ns, n).ifEmpty { null }
            val vw = attr(root, "viewportWidth")!!.toFloat()
            val vh = attr(root, "viewportHeight")!!.toFloat()
            val parts = ArrayList<Part>()
            val nodes = root.getElementsByTagName("path")
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as org.w3c.dom.Element
                val path = parsePathData(attr(e, "pathData") ?: continue)
                if (attr(e, "fillType") == "evenOdd") path.fillType = Path.FillType.EVEN_ODD
                parts += Part(path, attr(e, "fillColor")?.let(::parseColor), attr(e, "strokeColor")?.let(::parseColor),
                    attr(e, "strokeWidth")?.toFloat() ?: 0f,
                    when (attr(e, "strokeLineCap")) { "round" -> Paint.Cap.ROUND; "square" -> Paint.Cap.SQUARE; else -> Paint.Cap.BUTT },
                    when (attr(e, "strokeLineJoin")) { "round" -> Paint.Join.ROUND; "bevel" -> Paint.Join.BEVEL; else -> Paint.Join.MITER })
            }
            return VectorDrawable(vw, vh, parts)
        }

        /** #RGB, #ARGB, #RRGGBB or #AARRGGBB to an ARGB int. */
        fun parseColor(s: String): Int {
            val h = s.trim().removePrefix("#")
            val v = when (h.length) {
                3 -> 0xFF000000L or h.map { "$it$it" }.joinToString("").toLong(16)
                4 -> h.map { "$it$it" }.joinToString("").toLong(16)
                6 -> 0xFF000000L or h.toLong(16)
                8 -> h.toLong(16)
                else -> throw IllegalArgumentException("bad colour $s")
            }
            return v.toInt()
        }

        /** SVG path data (the subset vector drawables use) to a Path. */
        fun parsePathData(d: String): Path {
            val p = Path()
            val tokens = Regex("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?").findAll(d).map { it.value }.toList()
            var i = 0
            var cmd = 'M'
            var x = 0f; var y = 0f; var sx = 0f; var sy = 0f
            fun num() = tokens[i++].toFloat()
            fun more() = i < tokens.size && !tokens[i][0].isLetter()
            while (i < tokens.size) {
                if (tokens[i][0].isLetter()) cmd = tokens[i++][0]
                val rel = cmd.isLowerCase()
                when (cmd.uppercaseChar()) {
                    'M' -> {
                        var nx = num(); var ny = num(); if (rel) { nx += x; ny += y }
                        p.moveTo(nx, ny); x = nx; y = ny; sx = nx; sy = ny
                        cmd = if (rel) 'l' else 'L' // further pairs are line-tos
                    }
                    'L' -> { var nx = num(); var ny = num(); if (rel) { nx += x; ny += y }; p.lineTo(nx, ny); x = nx; y = ny }
                    'H' -> { var nx = num(); if (rel) nx += x; p.lineTo(nx, y); x = nx }
                    'V' -> { var ny = num(); if (rel) ny += y; p.lineTo(x, ny); y = ny }
                    'C' -> {
                        val v = FloatArray(6) { num() }
                        if (rel) for (k in 0 until 6) v[k] += if (k % 2 == 0) x else y
                        p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); x = v[4]; y = v[5]
                    }
                    'Q' -> {
                        val v = FloatArray(4) { num() }
                        if (rel) for (k in 0 until 4) v[k] += if (k % 2 == 0) x else y
                        p.quadTo(v[0], v[1], v[2], v[3]); x = v[2]; y = v[3]
                    }
                    'Z' -> { p.close(); x = sx; y = sy; if (more()) cmd = 'L' }
                    else -> throw IllegalArgumentException("unsupported path command '$cmd' in $d")
                }
            }
            return p
        }
    }
}
