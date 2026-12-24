package com.lillywhite.gravityrun.game

import android.graphics.Bitmap
import android.graphics.Canvas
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
}
