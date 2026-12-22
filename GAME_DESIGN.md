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

## Gravity model (planets, multi-body)
- Each arena holds 1-8 fixed planets. The scale is compressed: planets are big and close together
  (radius 25-100 u in a 1600 x 900 world).
- Every planet pulls ships **and** shots: `a_i = -GM_i * d / (|d|^2 + eps_i^2)^(3/2)`, softening
  `eps_i = 0.5 * radius_i`, each planet's pull capped at 3000 u/s^2 so small dense planets stay playable.
  The pulls add up. Closer = harder pull (inverse square outside the softening).
- Offsets are wrap-aware (the nearest copy of each planet on the torus), so gravity is smooth across edges.
- Fixed physics step of 1/120 s; leapfrog (kick-drift-kick, symplectic): an unthrusted orbit keeps its
  energy over many orbits, with one planet or several (unit-tested).
- Touching any planet's surface is a crash (ship destroyed); shots hitting a surface are absorbed.
- Each planet shows a faint dotted **gravity ring** where its pull equals a ship's thrust: inside it you
  can't simply thrust straight out; orbit or slingshot instead.
- Arena edges wrap for ships, shots and effects.

## Arenas
Plain-text files in `app/src/main/assets/arenas/*.arena`, loaded in name order (format in `core/Arena.kt`):
```
name MOON FIELD
planet <sun|giant|rock|ice|lava> <x> <y> <radius> <gm>
human orbit <planet> <radius> <angle deg>      # or: human at <x> <y> <vx> <vy>
alien orbit <planet> <radius> <angle deg>
```
The parser rejects unplayable layouts with a line number (planets out of the arena or closer than a 60 u
gap, spawns inside or touching a planet). Shipped: **LONE STAR** (the original single star), **GIANT'S
WAKE** (a ringed giant with a rock and an ice moon), **MOON FIELD** (a small sun and four moons). Pick
on the title screen with the ARENA button; the choice is remembered.

## Ships
- Hull 5. Shot damage 1. Fire cooldown 0.3 s. Shots live 1.5 s (`shotLife`; about 630 u, under half the arena, so they fade before they can loop it) and fade out over the last 15% (`shotFadeFraction`). Up to 4 live shots per ship (`maxShotsPerShip`); all three are tunable in `Config.kt` (playtest 0.2.0: 3 s shots made the arena too crowded to fly). Thrust 220 u/s^2, turn 3.6 rad/s.
- Hit radius 28 units; sprites are drawn 1.35x larger (forgiving hitbox, readable at phone size). Ramming costs both 1 hull.
- Human and alien ships share the same stats in milestone 1 (fairness first; asymmetry later, CEO call).

## CPU AI levels
The AI is a pure function `decide(world, me, foe) -> (turn, thrust, fire)`, unit-tested.
1. **Survive:** coast its own path 1.2-1.8 s ahead; if it would pass too close to any planet's surface,
   climb away from that planet (outward + prograde around it) and thrust.
2. **Aim:** point at the lead-predicted foe position (straight-line lead, corrected by its own muzzle speed).
3. **Fire:** when the aim error is under the level's tolerance and the cooldown is ready.
4. **Cruise:** hold an orbit around whichever planet pulls hardest; never thrust down into a planet.
- **Using planets:** Pilot simulates its shot and holds fire if a planet is in the way; Ace searches
  headings and bends shots around planets onto the target.
- Levels: **Cadet** (slow reactions, wide aim error, rarely fires), **Pilot** (default, milestone 1),
  **Ace** (fast, tight aim, bends shots around planets). Same rules, different parameters.

## Win condition
Reduce the foe's hull to 0 or let it crash into a planet. Both lost in the same step = draw.

## Milestones
- **M1 playable:** one human ship vs one CPU alien, gravity well, curving shots, hits/damage, win/lose
  screen, restart, touch controls, unit tests (physics + AI), debug APK.
- **M2 feel:** particles/explosions, sound, screen shake, title screen, AI level picker, pause.
- **Planets (CEO 2026-12-21):** multi-body gravity, planets with distinct looks, arena files, arena picker.
- **M3 content:** more ship pairs (one per side per bible), more arenas (moving moons), best-of-3 rounds.
- **M4 release prep:** store name, icon, Play listing, performance pass on a mid-range phone (CEO-gated).
