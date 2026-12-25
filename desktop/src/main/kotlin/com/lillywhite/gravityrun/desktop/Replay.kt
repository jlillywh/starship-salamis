package com.lillywhite.gravityrun.desktop

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.Arena
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.CrashSnapshot
import com.lillywhite.gravityrun.core.Outcome
import java.io.PrintStream

/**
 * `--replay <crash report> [seconds]`: no window. Sets the report's moment up again (CrashSnapshot), lets the
 * Ace pilot fly both ships for [seconds], and logs one line a second; an exception is printed with its stack
 * trace, so a crash from a phone or PC can be chased on any machine with Java.
 */
object Replay {
    /** True if the replay ran (or ended) without an exception; false if the report has no usable snapshot or it threw. */
    fun run(report: String, arenas: List<Arena>, seconds: Double, out: PrintStream): Boolean {
        val m = CrashSnapshot.restore(report, arenas) ?: run { out.println("replay: no game snapshot in the report"); return false }
        out.println("replay: ${m.arena.name} at %.2f s, %.0f s of Ace vs Ace".format(m.time, seconds))
        val h = CpuPilot(AiLevel.ACE, seed = 1); val a = CpuPilot(AiLevel.ACE, seed = 2)
        val steps = (seconds / m.cfg.dt).toInt()
        val perSecond = (1.0 / m.cfg.dt).toInt()
        return try {
            for (k in 1..steps) {
                if (m.outcome != Outcome.PLAYING) { out.println("replay: round over (${m.outcome}) after %.2f s".format(k * m.cfg.dt)); return true }
                h.control(m, m.human); a.control(m, m.alien); m.step()
                if (k % perSecond == 0) out.println("  t %.0f s: human %.0f,%.0f hull %d | alien %.0f,%.0f hull %d".format(
                    k * m.cfg.dt, m.human.x, m.human.y, m.human.hull, m.alien.x, m.alien.y, m.alien.hull))
            }
            out.println("replay: no error")
            true
        } catch (e: Throwable) {
            out.println("replay: the game threw")
            e.printStackTrace(out)
            false
        }
    }
}
