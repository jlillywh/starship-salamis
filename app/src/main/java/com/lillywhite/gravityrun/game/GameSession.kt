package com.lillywhite.gravityrun.game

import com.lillywhite.gravityrun.core.AiLevel
import com.lillywhite.gravityrun.core.CpuPilot
import com.lillywhite.gravityrun.core.Match
import com.lillywhite.gravityrun.core.Outcome

/**
 * One fixed physics step of the live game: the player's buttons drive the human ship, the CPU flies the
 * alien, and a tap on the result screen starts a new round. Kept free of the SurfaceView so it is JVM-tested.
 */
class GameSession(
    val match: Match = Match(),
    val cpu: CpuPilot = CpuPilot(AiLevel.PILOT, seed = System.nanoTime()),
) {
    /** Rounds started so far (the first round is 1). */
    var round = 1
        private set

    fun tick(input: TouchControls) {
        // Only a tap made while the result screen is showing restarts; taps during play are dropped
        val tapped = input.tapped
        input.tapped = false
        if (match.outcome != Outcome.PLAYING && match.overTime > Renderer.OVERLAY_DELAY && tapped) {
            match.reset()
            cpu.reset()
            round++
        }
        input.read(match.human.controls)
        cpu.control(match, match.alien)
        match.step()
    }
}
