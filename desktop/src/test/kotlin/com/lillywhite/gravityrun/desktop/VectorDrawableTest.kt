package com.lillywhite.gravityrun.desktop

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.VectorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage

/** The Java2D stand-ins behave like Android's where the game depends on it. */
class VectorDrawableTest {
    @Test
    fun pathDataAndColoursParse() {
        val p = VectorDrawable.parsePathData("M10,10 L20,10 L20,20 Z m5,5 l1,0 h2 v3 C1,2 3,4 5,6 z")
        val b = p.p.bounds2D
        assertEquals(1.0, b.minX, 1e-6); assertEquals("relative m/l/h after Z continue from the start point", 20.0, b.maxX, 1e-6)
        assertEquals(0xFF5E1F78.toInt(), VectorDrawable.parseColor("#5E1F78"))
        assertEquals(0x80FFFFFF.toInt(), VectorDrawable.parseColor("#80FFFFFF"))
        assertEquals(0xFFFF0000.toInt(), VectorDrawable.parseColor("#F00"))
    }

    @Test
    fun aVectorDrawsIntoItsBoundsWithItsAlpha() {
        val xml = """<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="8dp" android:height="8dp"
            android:viewportWidth="8" android:viewportHeight="8"><path android:fillColor="#FF0000" android:pathData="M0,0 L8,0 L8,8 L0,8 Z"/></vector>"""
        val d = VectorDrawable.parse(xml)
        val img = BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        d.setBounds(10, 10, 30, 30); d.alpha = 255
        d.draw(Canvas(g, 40, 40))
        g.dispose()
        assertEquals(0xFFFF0000.toInt(), img.getRGB(20, 20))
        assertEquals("outside the bounds untouched", 0, img.getRGB(5, 5))
        val half = d.mutate().apply { alpha = 128; setBounds(0, 0, 40, 40) }
        val img2 = BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB)
        val g2 = img2.createGraphics(); half.draw(Canvas(g2, 40, 40)); g2.dispose()
        assertEquals(128.0, (img2.getRGB(20, 20) ushr 24).toDouble(), 2.0)
    }

    @Test
    fun paintAlphaAndTextAlignBehaveLikeAndroid() {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF123456.toInt(); p.alpha = 0x40
        assertEquals(0x40123456, p.color)
        p.color = 0xFFABCDEF.toInt()
        assertEquals("setting the colour resets alpha", 255, p.alpha)
        p.textSize = 40f
        val w = p.measureText("FLY!")
        assertTrue(w > 20f)
        val img = BufferedImage(400, 100, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        p.textAlign = Paint.Align.RIGHT
        Canvas(g, 400, 100).drawText("FLY!", 200f, 60f, p)
        g.dispose()
        var right = 0; var left = 0
        for (y in 0 until 100) for (x in 0 until 400) if (img.getRGB(x, y) ushr 24 > 128) { if (x > 202) right++ else left++ }
        assertTrue("right-aligned text ends at x ($left left, $right right)", left > 50 && right < 5)
    }

    @Test
    fun androidArcAnglesAreClockwise() {
        val img = BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val p = Paint().apply { style = Paint.Style.FILL; color = 0xFF00FF00.toInt() }
        // 0 to 90 degrees clockwise on screen = the bottom-right quarter
        Canvas(g, 100, 100).drawArc(android.graphics.RectF(10f, 10f, 90f, 90f), 0f, 90f, true, p)
        g.dispose()
        assertEquals(0xFF00FF00.toInt(), img.getRGB(70, 70))
        assertEquals(0, img.getRGB(70, 30))
    }
}
