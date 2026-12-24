package com.lillywhite.gravityrun.game

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Night 2026-12-23: phones stay landscape (Jason's direction), tablets may turn to portrait. */
class OrientationTest {
    @Test
    fun phonesStayLandscapeAndTabletsTurn() {
        for (sw in intArrayOf(320, 360, 393, 411, 599))
            assertEquals("phone $sw dp", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, MainActivity.orientationFor(sw))
        for (sw in intArrayOf(600, 800, 1024))
            assertEquals("tablet $sw dp", ActivityInfo.SCREEN_ORIENTATION_FULL_USER, MainActivity.orientationFor(sw))
    }
}
