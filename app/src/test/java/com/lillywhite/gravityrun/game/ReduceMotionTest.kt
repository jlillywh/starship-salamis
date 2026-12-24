package com.lillywhite.gravityrun.game

import android.provider.Settings.Global
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Accessibility (night 2026-12-23): the system "Remove animations" switch turns the screen shake off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReduceMotionTest {
    @Test
    fun followsTheSystemAnimationSwitch() {
        val cr = RuntimeEnvironment.getApplication().contentResolver
        Global.putFloat(cr, Global.ANIMATOR_DURATION_SCALE, 1f)
        assertFalse(MainActivity.systemReducesMotion(cr))
        Global.putFloat(cr, Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue("animations removed -> no shake", MainActivity.systemReducesMotion(cr))
        Global.putFloat(cr, Global.ANIMATOR_DURATION_SCALE, 0.5f)
        assertFalse("slower animations are not 'removed'", MainActivity.systemReducesMotion(cr))
    }
}
