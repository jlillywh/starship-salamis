package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import com.lillywhite.gravityrun.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** CEO dc42da17 Q2: the app ships the artist's own launcher icon (adaptive + round), not the system default. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconTest {
    @Test
    fun manifestUsesTheLauncherIconsAndTheyDraw() {
        val app = RuntimeEnvironment.getApplication()
        assertEquals(R.mipmap.ic_launcher, app.applicationInfo.icon)
        for (id in intArrayOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val d = checkNotNull(app.getDrawable(id)) { "icon $id loads" }
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 96, 96)
            d.draw(Canvas(bmp))
            assertTrue("icon $id has size", d.intrinsicWidth > 0 && d.intrinsicHeight > 0)
        }
    }

    /** CEO f8f29531 Q1: the Android 13+ themed icon has its own line-art layer, not the colour foreground. */
    @Test
    fun themedIconUsesTheLineArtLayer() {
        val app = RuntimeEnvironment.getApplication()
        val mono = app.getDrawable(R.drawable.ic_launcher_monochrome)
        assertTrue("line-art layer loads", mono != null && mono.intrinsicWidth > 0)
        for (id in intArrayOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val icon = app.getDrawable(id) as AdaptiveIconDrawable
            assertTrue("icon $id has a monochrome layer", icon.monochrome != null)
        }
        val xml = { name: String -> java.io.File("src/main/res/mipmap-anydpi-v26/$name.xml").readText() }
        for (n in listOf("ic_launcher", "ic_launcher_round"))
            assertTrue("$n monochrome -> line art", xml(n).contains("<monochrome android:drawable=\"@drawable/ic_launcher_monochrome\""))
    }
}
