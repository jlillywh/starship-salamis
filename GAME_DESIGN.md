# Starship Salamis: game design (short)

Named by Jason on 2026-12-21 (formerly the working title "Gravity Run"). App id
`com.lillywhite.starshipsalamis` (`app/build.gradle.kts`) and the display name (`app_name` string resource)
are kept in one place each. The repo folder is still `gravity-run` until a quiet moment to rename it.

## Pitch
A 2D top-down space duel around a star whose gravity pulls ships **and** shots. One human rocket vs one
weird alien ship. Orbit, slingshot, and curve your shots around the star to land hits.

## Core loop
1. Round starts: the two ships on opposite sides of the star, each with a nudge of orbital speed.
2. Fly (rotate, thrust), manage your orbit, and fire. Shots fall in the star's gravity, so they curve.
3. A hit costs 1 hull point. Touching the star destroys a ship outright.
4. First ship to lose all hull loses. Win/lose screen, tap to restart.

## Controls (Android phone, landscape, multi-touch)
- Bottom-left: **rotate left** and **rotate right** buttons.
- Bottom-right: **thrust** and **fire** buttons (hold fire = auto-fire at the cooldown rate).
- All four can be held together. Keyboard on the desk build/emulator: A/D or arrows rotate, W/Up thrust, Space fire.

## Screens (M2)
- **Title:** STARSHIP SALAMIS over a dimmed, silent CPU-vs-CPU attract duel; CPU skill picker
  (Cadet / Pilot / Ace, default Pilot), FLY!, sound toggle. Skill and sound are remembered.
- **Playing:** HUD (hull pips each side), four flight buttons, pause button top centre.
- **Paused:** frozen game; Resume, Quit to title, sound toggle. Back key toggles pause; switching apps pauses.
- **Result:** Victory / Defeated / Double knockout; tap to fly again.

## Feel (M2)
- Effects per the art bible: human ships burst into straight hot shards, alien ships into droplets and
  goo rings; hit sparks; a fizz where the star swallows a shot. Screen shake only when the player is hurt
  (a "reduce motion" setting exists, no UI yet).
- Sound is synthesized in code at start-up (no sample files): two blaster voices, hit, explosion,
  fizz, menu click and a looping thrust roar.
- The arena keeps 16:9; wider phones get ink side bars. Ships and shots crossing an edge are drawn on
  both sides.

## Gravity model
- Fixed physics step of 1/120 s (2 steps per 60 fps frame), independent of frame rate.
- One point mass (the star) at the arena centre: `a = -GM * r / (|r|^2 + eps^2)^(3/2)` (softened Newton).
- Integrator: leapfrog (kick-drift-kick), symplectic, so an unthrusted orbit keeps its energy to within a
  few percent over many orbits (unit-tested).
- Ships and shots use the same gravity. Shots inherit the ship's velocity plus a muzzle speed and live 3 s.
- Arena: a fixed world (1600 x 900 units) mapped to the screen; ships and shots **wrap** at the edges.
  Gravity uses the plain (unwrapped) offset to the star.
- Star: kill radius 40 units. Ships inside it are destroyed; shots inside it are absorbed.

## Ships
- Hull 5. Shot damage 1. Fire cooldown 0.3 s. Up to 8 live shots per ship. Thrust 220 u/s^2, turn 3.6 rad/s.
- Hit radius 28 units; sprites are drawn 1.35x larger (forgiving hitbox, readable at phone size). Ramming costs both 1 hull.
- Human and alien ships share the same stats in milestone 1 (fairness first; asymmetry later, CEO call).

## CPU AI levels
The AI is a pure function `decide(world, me, foe) -> (turn, thrust, fire)`, unit-tested.
1. **Survive:** predict its own path ~1.5 s ahead; if it would pass inside the danger radius, turn to the
   prograde/outward direction and thrust.
2. **Aim:** point at the lead-predicted foe position (straight-line lead, corrected by its own muzzle speed).
3. **Fire:** when the aim error is under the level's tolerance and the cooldown is ready.
4. **Cruise:** if slow or drifting inward, thrust to keep an orbit.
- Levels: **Cadet** (slow reactions, wide aim error, rarely fires), **Pilot** (default, milestone 1),
  **Ace** (fast, tight aim, uses gravity-curved shot prediction). Same rules, different parameters.

## Win condition
Reduce the foe's hull to 0 or let it fall into the star. Both lost in the same step = draw.

## Milestones
- **M1 playable:** one human ship vs one CPU alien, gravity well, curving shots, hits/damage, win/lose
  screen, restart, touch controls, unit tests (physics + AI), debug APK.
- **M2 feel:** particles/explosions, sound, screen shake, title screen, AI level picker, pause.
- **M3 content:** more ship pairs (one per side per bible), arenas (binary star, moons), best-of-3 rounds.
- **M4 release prep:** store name, icon, Play listing, performance pass on a mid-range phone (CEO-gated).
