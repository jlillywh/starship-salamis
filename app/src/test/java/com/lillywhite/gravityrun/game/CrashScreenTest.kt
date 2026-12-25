package com.lillywhite.gravityrun.game

import android.app.AlertDialog
import android.content.DialogInterface
import android.content.Intent
import android.os.Looper
import com.lillywhite.gravityrun.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

/**
 * The phone's crash screen (v0.8.1 guard): when the last run left a report, the next start shows "Something
 * went wrong" and Send report hands the report text to Android's share sheet, then clears it; Close clears it
 * without sending. No report: no dialog.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xxhdpi")
class CrashScreenTest {
    private val ctx = RuntimeEnvironment.getApplication()

    private fun saveReport(): String {
        CrashReports.write(ctx, IllegalStateException("boom on the last run"), "starship-salamis-loop")
        return CrashReports.pending(ctx)!!
    }

    private fun startActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        return a
    }

    @Test
    fun aSavedReportIsOfferedOnStartAndSendSharesItThenClearsIt() {
        val report = saveReport()
        val activity = startActivity()
        val dialog: AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull("the crash dialog shows on start", dialog)
        assertTrue(dialog!!.isShowing)
        assertEquals(ctx.getString(R.string.crash_title), shadowOf(dialog).title.toString())
        // the player is told everything the report holds, the game snapshot included (2026-12-25)
        val told = shadowOf(dialog).message.toString()
        for (part in listOf("error", "Android", "phone model", "game's own numbers")) assertTrue("message names '$part'", part in told)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("the whole report is shared", report, send.getStringExtra(Intent.EXTRA_TEXT))
        assertNull("sent reports are cleared", CrashReports.pending(ctx))
    }

    @Test
    fun closeClearsTheReportWithoutSendingAndNoReportMeansNoDialog() {
        saveReport()
        val activity = startActivity()
        val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull("nothing shared", shadowOf(activity).nextStartedActivity)
        assertNull("closed reports are cleared", CrashReports.pending(ctx))

        ShadowAlertDialog.reset()
        startActivity()
        assertNull("no report, no dialog", ShadowAlertDialog.getLatestAlertDialog())
    }
}
