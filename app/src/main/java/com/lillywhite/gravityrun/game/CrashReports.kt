package com.lillywhite.gravityrun.game

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Crash guard (v0.8.1, after a crash on Jason's phone with no logcat): any uncaught exception is written as a
 * short plain-text report into the app's private storage; the next screen offers "Send report" (Android's
 * share sheet), so the stack trace reaches us. The report holds only the app version, the Android version,
 * the phone model, the time, the stack trace and a snapshot of the game's own numbers ([state]): no personal
 * data, and nothing leaves the phone unless the player chooses to share it.
 */
object CrashReports {
    private const val DIR = "crash"
    private const val NAME = "last_crash.txt"

    fun file(ctx: Context) = File(File(ctx.filesDir, DIR), NAME)

    /** Supplies the game snapshot for the report (set by the game view); may be null or throw. */
    @Volatile var state: (() -> String)? = null

    /** The snapshot, or a note why there isn't one: a failing snapshot must never hide the crash itself. */
    private fun snapshot(): String = try {
        state?.invoke() ?: "(none)\n"
    } catch (t: Throwable) {
        "(snapshot failed: ${t.javaClass.simpleName})\n"
    }

    /** The report text for [e] thrown on [thread]. */
    fun format(e: Throwable, thread: String, appVersion: String, time: Date = Date(), game: String = snapshot()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val trace = StringWriter().also { e.printStackTrace(PrintWriter(it)) }.toString()
        return buildString {
            append("Starship Salamis crash report\n")
            append("app: ").append(appVersion).append('\n')
            append("android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
            append("time: ").append(stamp.format(time)).append('\n')
            append("thread: ").append(thread).append('\n')
            append('\n').append(trace.take(MAX_TRACE))
            if (!trace.endsWith('\n')) append('\n')
            append("\ngame:\n").append(game.take(MAX_GAME))
        }
    }

    /** Saves a report for [e]; never throws (a crash while reporting a crash must not hide the first one). */
    fun write(ctx: Context, e: Throwable, thread: String) {
        try {
            val f = file(ctx)
            f.parentFile?.mkdirs()
            f.writeText(format(e, thread, appVersion(ctx)))
        } catch (_: Throwable) {
        }
    }

    /** The saved report, if the app crashed and the player hasn't dealt with it yet. */
    fun pending(ctx: Context): String? = file(ctx).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    fun clear(ctx: Context) { file(ctx).delete() }

    /** Records crashes on any thread before the system's own handler ends the app. */
    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Guard) return
        Thread.setDefaultUncaughtExceptionHandler(Guard(app, previous))
    }

    private class Guard(val app: Context, val previous: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            write(app, e, t.name)
            previous?.uncaughtException(t, e)
        }
    }

    fun appVersion(ctx: Context): String = try {
        @Suppress("DEPRECATION")
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        "${ctx.packageName} ${info.versionName}"
    } catch (_: Exception) {
        ctx.packageName
    }

    private const val MAX_TRACE = 12_000
    private const val MAX_GAME = 4_000
}
