package com.lillywhite.gravityrun.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Night 2026-12-24 item 6: the PC window and taskbar use the artist's store icon, not Java's default cup. */
class AppIconTest {
    @Test
    fun theStoreIconIsBundledAndScaledToEveryWindowSize() {
        val icons = appIcons()
        assertEquals("one image per size", ICON_SIZES.size, icons.size)
        for ((i, img) in icons.withIndex()) {
            assertEquals(ICON_SIZES[i], img.width); assertEquals(ICON_SIZES[i], img.height)
        }
        // it is the real artwork: the 32 px copy has a dark navy field and bright cream/cobalt rocket pixels
        val px = icons[ICON_SIZES.indexOf(32)]
        var bright = 0; var dark = 0
        for (y in 0 until 32) for (x in 0 until 32) {
            val c = px.getRGB(x, y)
            val l = ((c shr 16 and 255) * 30 + (c shr 8 and 255) * 59 + (c and 255) * 11) / 100
            if (l > 180) bright++ else if (l < 50) dark++
        }
        assertTrue("navy field ($dark px)", dark > 200)
        assertTrue("bright rocket ($bright px)", bright > 30)
    }
}
