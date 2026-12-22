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

## World and camera (playtest 0.2.0: "much larger, not zoomed out")
- The world is about **4 x 4 screens** (6400 x 3600 world units, `Config.width/height`) and wraps at the
  edges (a torus), with the planets spread across it.
- **Fixed zoom:** the screen always spans 900 world units top to bottom (`Config.viewHeight`), so ships keep
  the on-screen size they had in the one-screen arena; wider phones see more to the sides. No letterbox bars.
- **Camera:** centred on the player's ship, leading it by velocity x 0.6 s (capped at 0.22 screen heights,
  `camLead`/`camMaxLead`) so you see more of where you're going, and smoothed with a 0.25 s time constant
  (`camLag`) so it glides. It snaps on a new round. Our own design: a lead-then-ease follow, nothing more.
- **Parallax starfield:** three star layers that scroll at 15%, 35% and 60% of the camera's motion, so
  speed and direction are felt even in empty space.
- **Edge markers:** when the CPU ship is off screen, a big alien-green arrow on the screen edge points at it
  with its distance (e.g. "1.8k" = 1800 u); planets within 2400 u of their surface get small arrows in their
  own colour. Markers stay between the HUD and the flight buttons.
- **Minimap** (top centre): the whole world, centred on the player, with planets, both ships (human square,
  alien dot, as in the HUD) and the current view's outline.
- Across the wrap seam the world is simply drawn again next to itself (1-4 copies), so nothing pops.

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
The parser rejects unplayable layouts with a line number (planets outside the world or closer than a 60 u
gap, spawns inside or touching a planet). Coordinates are for the 6400 x 3600 world. Shipped: **LONE
STAR** (a big star in the middle, three far-off rocks), **GIANT'S WAKE** (a ringed giant and five small
worlds), **MOON FIELD** (a small sun with four moons, plus a giant and two moons out in the dark). The CPU
always starts off screen, screens away. Pick on the title screen with the ARENA button; the choice is
remembered.

## Ships
- **Weapon energy** (playtest 0.2.0: "firing is too easy"): each ship's blaster has an energy bar
  (`energyMax` 1.0). A shot costs `shotEnergy` 0.22, the bar refills at `energyRecharge` 0.28/s. If a shot
  leaves too little for another, the blaster **locks out** until the bar is 100% full again (about 3 s after
  4 quick shots). Firing about once every 0.8 s never locks out, so pacing your shots pays. The CPU obeys the
  same rule; Pilot and Ace save the shot that would lock them out for a near-perfect aim, Cadet sprays.
- HUD: the player's bar under the hull pips (top left, notched one notch per shot); the CPU's thin bar top
  right. Ready = the side's shot colour; locked out = blinking hot orange with ink hazard stripes and
  RECHARGING; when it's full again the bar flashes cream and a soft two-note chime plays (player only).
- Hull 5. Shot damage 1. Minimum pause between shots (`fireCooldown`) 0.5 s (was 0.3 s). Shots live 1.5 s (`shotLife`; about 630 u, under half a screen, so the sky never fills up) and fade out over the last 15% (`shotFadeFraction`). Up to 4 live shots per ship (`maxShotsPerShip`); all three are tunable in `Config.kt` (playtest 0.2.0: 3 s shots made the arena too crowded to fly). Thrust 220 u/s^2, turn 3.6 rad/s.
- Hit radius 28 units; sprites are drawn 1.35x larger (forgiving hitbox, readable at phone size). Ramming costs both 1 hull.
- Human and alien ships share the same stats in milestone 1 (fairness first; asymmetry later, CEO call).

## CPU AI levels
The AI is a pure function `decide(world, me, foe) -> (turn, thrust, fire)`, unit-tested.
1. **Survive:** coast its own path 1.2-1.8 s ahead; if it would pass too close to any planet's surface,
   climb away from that planet (outward + prograde around it) and thrust.
2. **Aim:** point at the lead-predicted foe position (straight-line lead, corrected by its own muzzle speed).
3. **Fire:** when the aim error is under the level's tolerance and the cooldown is ready.
4. **Speed governor:** above max(380 u/s, 1.6 x local orbit speed) it brakes, so slingshots never run away.
5. **Hunt:** a foe beyond shot reach (0.85 x 630 u) is chased at about 300 u/s, steering its velocity (not
   just its nose) towards the foe so gravity and old momentum are cancelled.
6. **Cruise:** (foe gone) hold an orbit around whichever planet pulls hardest; never thrust down into a planet.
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
- **Planets (CEO 2026-12-21):** multi-body gravity, planets with distinct looks, arena files, arena picker;
  playtest fixes: shorter fading bullets, a 4 x 4-screen world with a following camera, parallax, edge
  markers and a minimap, weapon energy with an overheat lockout.
- **M3 content:** more ship pairs (one per side per bible), more arenas (moving moons), best-of-3 rounds.
- **M4 release prep:** store name, icon, Play listing, performance pass on a mid-range phone (CEO-gated).
