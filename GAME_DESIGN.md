# Starship Salamis: game design (short)

Named by Jason on 2026-12-21 (formerly the working title "Gravity Run"). App id
`com.lillywhite.starshipsalamis` (`app/build.gradle.kts`) and the display name (`app_name` string resource)
are kept in one place each. The repo folder is still `gravity-run` until a quiet moment to rename it.

## Pitch
A 2D top-down space duel around a star whose gravity pulls ships **and** shots. A fleet of human rockets vs a fleet
of weird alien ships, fought one duel at a time. Orbit, slingshot, and curve your shots around the star to land hits.

## Core loop
1. Round starts: the two ships on opposite sides of the star, each with a nudge of orbital speed.
2. Fly (rotate, thrust), manage your orbit, and fire. Shots fall in the star's gravity, so they curve.
3. A hit costs 1 hull point. Touching the star destroys a ship outright.
4. First ship to lose all hull loses. Win/lose screen, tap to restart.

## Controls (Android phone, landscape, multi-touch)
- Bottom-left: **rotate left** and **rotate right** buttons.
- Bottom-right: **thrust** and **fire** buttons (since 0.9.4 FIRE is the press-and-hold fuse missile, below;
  the old hold-to-auto-fire blaster is still selectable with `Config.primary = WeaponKind.BOLT`).
- All four can be held together. Keyboard on the desk build/emulator: A/D or arrows rotate, W/Up thrust, Space fire.
- **FIRE button** (playtest 0.7.1, "I press shoot and it doesn't seem to fire"): it carries the locked-in
  weapon's icon and wears the weapon energy as a ring (one notch per shot). Pressed = it sinks and darkens;
  each shot = a cream pulse; locked out = hazard-orange ring, dimmed icon, RECHARGING across it; a press that
  can't fire (recharging, or every seeker/gum ball already out) = a dud click plus an orange flash and shake;
  ready again = a cream pulse and the chime. The first 4 s of a round show "HOLD TO FIRE: <weapon>" above it.
  Overlapping hit areas go to the nearer button (FIRE's inner edge used to count as THRUST).
- **Two weapon buttons** (CEO 2026-12-22, "regular ammo reloads, big-weapon ammo doesn't"): **FIRE** is the
  ship's BLASTER (hold = auto-fire, energy bar with lockout, reloads); **SPECIAL** (smaller, above FIRE) is
  the weapon picked for the round with a fixed clip: one shot per tap, no reload, refilled each new round.
  The blaster always works, so a round never stalls with both clips empty. Clips: GUM MORTAR 6, GRAVITY
  HOUND 3, RAY LANCE 5, JOLT RING 5 (`Config.glueAmmo / seekerAmmo / beamAmmo / burstAmmo`). SPECIAL shows
  the weapon's icon and one gold segment per shot left, EMPTY when spent; keyboard E or Left Shift.

## Screens (M2)
- **Title:** STARSHIP SALAMIS over a dimmed, silent CPU-vs-CPU attract duel; CPU skill picker
  (Cadet / Pilot / Ace, default Pilot), FLY!, sound toggle. Skill and sound are remembered.
- **Playing:** HUD (hull pips each side), four flight buttons, pause button top right.
- **Paused:** frozen game; Resume, Quit to title, sound toggle. Back key toggles pause; switching apps pauses.
- **Result:** Victory / Defeated / Double knockout; tap to fly again.

## Feel (M2)
- Effects per the art bible: human ships burst into straight hot shards, alien ships into droplets and
  goo rings; hit sparks; a fizz where the star swallows a shot. Screen shake only when the player is hurt
  (a "reduce motion" setting exists, no UI yet).
- Sound is synthesized in code at start-up (no sample files, all original): hit, explosion, fizz, menu click,
  ready chime, dud, the four specials, and per ship type (CEO bd14e69d) its own main-ammo shot and engine loop:
  | Ship | Shot | Engine |
  |---|---|---|
  | DART / SPORELING | SLIVER tick-zap / SPITTLE wet flick | thin high hiss / fluttering wing buzz |
  | COURSER / LEECHMAW | PATROL BOLT zap / BILE PELLET bloop | mid rocket roar / wet gurgling throb |
  | LANCER / BLINKER | fuse launch thunk + whistle / gurgling launch | pulsing roar / warbling hum |
  | BULWARK / WAILBELL | RIVET chunk / BLOATSEED belch | deep rumble / low swelling moan |
  Humans sound mechanical (square waves, noise roars), aliens organic (wobbling sines, warbles). The CPU's engine
  is heard while it thrusts within about a screen (`Config.foeEngineNear/Far/Mix`: full at 500 u, silent at
  1600 u), so you can hear it coming before the marker says so. The "attacks" half of the order is the per-ship
  main ammo (weapon differentiation, above).

## World and camera (playtest 0.2.0: "much larger, not zoomed out")
- The world is about **4 x 4 screens** (6400 x 3600 world units, `Config.width/height`) and wraps at the
  edges (a torus), with the planets spread across it.
- **Speed zoom** (Jason's 2026-12-22 list, v0.9.5): the screen spans 900 world units (`Config.viewHeight`)
  times the camera's zoom top to bottom; wider phones see more to the sides. No letterbox bars. The zoom
  follows the player's speed: 0.75 when still (close in, ships big) easing to 1.1 at 420 u/s and faster
  (opens out, 10% more world than the old fixed view), on a smoothstep curve with a 0.9 s smoothing time,
  so speeding up opens the view and slowing down closes in without jumps (`camZoomNear/Far/Speed/Lag`).
- **Camera:** centred on the player's ship, leading it by velocity x 0.6 s (capped at 0.22 screen heights,
  `camLead`/`camMaxLead`) so you see more of where you're going, and smoothed with a 0.25 s time constant
  (`camLag`) so it glides. It snaps on a new round. Our own design: a lead-then-ease follow, nothing more.
- **Parallax starfield:** three star layers that scroll at 15%, 35% and 60% of the camera's motion, so
  speed and direction are felt even in empty space.
- **Edge markers:** when the CPU ship is off screen, a big alien-green arrow on the screen edge points at it
  with its distance (e.g. "1.8k" = 1800 u); planets within 2400 u of their surface get small arrows in their
  own colour. Markers stay between the HUD and the flight buttons.
- **Minimap** (top left, beside the player's HUD, since v0.9.5; semi-transparent so the world shows
  through): the whole world, centred on the player, with planets, both ships (human square, alien dot, as in
  the HUD) and the current view's outline.
- **HUD padding:** the HUD corners sit 5% of the screen height in from the edges (was 3.6%) with slightly
  smaller text, for a roomier frame.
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
moon <look> <parent> <orbit radius> <period s> <phase deg> <radius> <gm>   # M5: a moving moon
human orbit <planet> <radius> <angle deg>      # or: human at <x> <y> <vx> <vy>
alien orbit <planet> <radius> <angle deg>
```
The parser rejects unplayable layouts with a line number (planets outside the world or closer than a 60 u
gap, spawns inside or touching a planet). Coordinates are for the 6400 x 3600 world. Shipped: **LONE
STAR** (a big star in the middle, three far-off rocks), **GIANT'S WAKE** (a ringed giant and five small
worlds), **MOON FIELD** (a small sun with four moons, plus a giant and two moons out in the dark), and since
M5 (v0.10.0) **CLOCKWORK** (a ringed giant with three moving moons: 40 s, 60 s the other way, 90 s) and
**TIDE RACE** (a small sun with two moons racing round it in opposite directions, four fixed corner
worlds). The CPU
always starts off screen, screens away. Pick on the title screen with the ARENA button; the choice is
remembered. The three original arenas come first and are unchanged; LONE STAR stays the default.

**Moving moons (M5).** A `moon` line puts a body on a fixed circle around a fixed planet listed before it
(on rails: it isn't pulled itself). Its pull, its surface (a crash) and the shots it swallows all go with
it; a moon sweeping into a parked ship is a crash. Negative period = the other way round. The parser also
checks: lap at least 8 s, the whole path inside the world and a 60 u gap from every other body all the way
round, all moons around one planet, fixed planets listed first, and no spawn on a moon's path or orbiting a
moon. The CPU's coasting check looks at where each moon will be, not where it is now. `Config.moonsMove =
false` freezes every moon at its start point. Moons are drawn shifted along their path, lit top-left like
every other world.

## Ships
- **Weapon energy** (playtest 0.2.0: "firing is too easy"): each ship's blaster has an energy bar
  (`energyMax` 1.0). A shot costs `shotEnergy` 0.22, the bar refills at `energyRecharge` 0.28/s. If a shot
  leaves too little for another, the blaster **locks out** until the bar is 100% full again (about 3 s after
  4 quick shots). Firing about once every 0.8 s never locks out, so pacing your shots pays. The CPU obeys the
  same rule; Pilot and Ace save the shot that would lock them out for a near-perfect aim; Cadet spends
  lazily (only fires with at least 60% of a bar, so it never locks out).
- HUD: the player's bar under the hull pips (top left, notched one notch per shot); the CPU's thin bar top
  right. Ready = the side's shot colour; locked out = blinking hot orange with ink hazard stripes and
  RECHARGING; when it's full again the bar flashes cream and a soft two-note chime plays (player only).
- Hull 5. Shot damage 1. Minimum pause between shots (`fireCooldown`) 0.5 s (was 0.3 s). Shots live 1.5 s (`shotLife`; about 630 u, under half a screen, so the sky never fills up) and fade out over the last 15% (`shotFadeFraction`). Up to 4 live shots per ship (`maxShotsPerShip`); all three are tunable in `Config.kt` (playtest 0.2.0: 3 s shots made the arena too crowded to fly). Thrust 220 u/s^2, turn 3.6 rad/s.
- Hit radius 28 units; sprites are drawn 1.8x larger (was 1.35x; v0.9.5, "make the spaceships look larger"; forgiving hitbox, readable at phone size). Ramming costs both 1 hull.
- M1-M3 had identical stats; since 2026-12-22 each side has its own profile:
- **Ship profiles** (CEO 2026-12-22: not identical, each fits its look; `Config.humanShip / alienShip`):

  | | Human rocket (light, nimble) | Alien bloom (heavy, tough) |
  |---|---|---|
  | Thrust | 240 u/s^2 | 200 u/s^2 |
  | Turn rate | 4.1 rad/s | 2.8 rad/s |
  | Hull | 5 | 6 |
  | Blaster pause | 0.40 s | 0.50 s |
  | Blaster recharge | 0.28 bar/s | 0.28 bar/s |

  Balance (BalanceTest): Ace flies both ships for 192 rounds over every arena with random specials, spawns
  swapped every other round; human win rate 0.497 (target 45-55%). Hull decides most duels, so the human's
  quicker blaster is what pays for the alien's extra hull point; recharge barely matters. With Pilot flying
  both (its own 1 s pause between shots hides the quicker blaster) the human wins 0.30; a real player holding
  FIRE gets the full rate, which is why the Ace is the balance reference.

## Fleet battles (CEO decision 2026-12-22, M4; replaces the per-round weapon pick)
Each side has a **fleet of 4 ship types**. Each type has fixed weaponry: the blaster every ship carries plus
its own special (no weapon pick any more). A **match** is a series of 1-v-1 **bouts**:
1. Before a bout, every side with no ship in play picks one of its living ships. The CPU picks first and its
   ship is shown (name, role, special and clip, hull), then the player picks, so counter-picking stays.
   Cadet and Pilot pick at random; the Ace sends the ship whose special beats the player's known ship.
2. The bout plays like a duel. The **winner carries over** into the next bout with the hull and special clip
   it ended with (blaster energy refills); the loser's ship is lost. Both destroyed together = both lost.
   **Where bouts start (CEO 4c47a2b4):** the first bout uses the arena's spawns; after that the winner starts
   where it was when the bout ended and the newcomer where its side's ship went down, each in orbit of the
   planet pulling hardest there. Safe-spawn check: at least 90 u from every planet surface, a 2 s coast
   must not crash (no killing gravity well), and at least 2000 u from the other ship (just off screen; the
   CPU arrow shows it); otherwise the nearest safe spot on rings of 60 u, out to 3500 u, else the arena spawn.
   Ships starting within 2800 u of each other get a 1.5 s spawn shield (no damage; a ring in the side's
   flame colour that flickers as it ends). Balance (BalanceTest.carrySweep, 3 seeds x 200 battles): a 300 u
   gap gave the nimbler humans 58% of battles; 2000 u gives 49% (fixed spawns: 48%). All numbers in Config.kt.
   The arena files' own first-bout spawns follow the same 2000 u gap (CEO bd936afb Q2; CarrySpawnTest checks
   every arena): CLOCKWORK and TIDE RACE moved from 1.8k / 1.35k to 2359 / 2066 u, picked by a 256-bout sweep
   (ArenaBalanceTest.spawnSweep) for human 0.45 / 0.45 and first spawn 0.48 / 0.45. TIDE RACE's first pick
   (2130 u) let the Cadet CPU crash on TIDE RACE (MoonsTest) and the next two failed the Easy hit-rate or the
   whole-battle band, so the sweep now also reports `cpuLost` (MoonsTest's rule) per candidate.
3. The side that destroys the other's **whole fleet** wins the match (both fleets gone together = draw).
   A match takes 4 to 7 bouts. Tap after the match result starts a new battle.

Pick screen: the alien's ship at the top with its fleet count; the player's 4 cards (ship art, name, role,
special with shots left, hull pips, STRONG vs / WEAK vs the alien ship whose special it beats / loses to).
COUNTER! marks the card that beats the alien; lost ships are dimmed and stamped LOST; a carried-over winner
is the only card that can fly ("YOUR DART FIGHTS ON"). Results: BOUT WON / SHIP LOST / BOTH DESTROYED with
both fleets' counts, then FLEET VICTORY / FLEET DESTROYED / MUTUAL DESTRUCTION. The HUD shows the ship names.

| Sunward Patrol | Special | Thrust | Turn | Hull | Recharge | Blaster pause | The Murk Bloom | Special | Thrust | Turn | Hull | Recharge | Blaster pause |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| DART (scout) | GUM MORTAR | 265 | 4.5 | 5 | 0.30 | 0.36 | SPORELING (scout) | SPORE GOBS | 225 | 3.1 | 6 | 0.30 | 0.46 |
| COURSER (all-rounder) | GRAVITY HOUND | 240 | 4.1 | 6 | 0.28 | 0.42 | LEECHMAW (all-rounder) | LEECH SEEKER | 200 | 2.8 | 6 | 0.28 | 0.66 |
| LANCER (gunship) | RAY LANCE | 230 | 3.9 | 6 | 0.28 | 0.395 | BLINKER (gunship) | GLARE BEAM | 195 | 2.8 | 7 | 0.28 | 0.48 |
| BULWARK (heavy) | JOLT RING | 212 | 3.5 | 6 | 0.26 | 0.485 | WAILBELL (heavy) | SHRIEK RING | 195 | 2.8 | 6 | 0.30 | 0.44 |

All numbers in `Config.humanFleet / alienFleet`. "Blaster pause" is the profile value; in play it is multiplied
by `blasterPauseScale` 1.75 (see Pace below). Balance is checked two ways (BalanceTest, the Ace flying every
bout, spawns swapped):
- **Whole fleet battles, CPU vs CPU** (the real flow: picks, carry-over, elimination; 200 battles, random
  picks, the human side picking after seeing the alien): human match win rate 0.470 (target 45-55%); every
  type wins 0.47-0.52 of the bouts it flies.
- **Fresh bouts over all 16 pairings** (20 bouts each per seed, 640 total): human 0.463 (45-55%); every type
  wins 0.42-0.60 of its bouts (guard 35-65%).
Carry-over magnifies small edges: a 51.8% bout edge became a 61.5% battle edge, so the battle test is the
one to watch. Single changes swing a type a lot (the AI's caution scales with thrust, so slower ships also
crash less); `fleetSweep` (env GR_FLEET_SWEEP=1) tries candidate profiles against both measures at once.
Single pairings still swing widely: that is the counter web at work. Retune after phone play.

## Pace (CEO playtest 2026-12-23: "slow combat so Jason survives longer")
- **Player weapons fire less often, each at its own rate** (all in `Config.kt` / `WeaponStats`):
  blaster = each ship's pause x `blasterPauseScale` 1.75 (0.63-0.85 s, was 0.36-0.66 s); GUM MORTAR 1.2 s
  (was 0.35); the heavies are slowest: GRAVITY HOUND 2.0 s (was 1.2), RAY LANCE 2.4 s (was 0.8), JOLT RING
  1.8 s (was 0.9). Clips: gum 3 (was 6), hound 4 (was 3), lance 5, ring 5; a gum hit sticks 1.8 s at 55%
  thrust (was 2.5 s at 40%). The gum and hound changes rebalanced the weapons after the slowdown.
- **The CPU fires much less often on every level** (`AiSkill.fireInterval` / `specialInterval`): Easy 7 s /
  16 s (was 2.2 / 8), Normal 3.5 / 7 (was 1.0 / 3), Hard 1.4 / 3.5 (was 0 / 1). Easy's aim spread is now
  +/-0.45 rad (was 0.3). Against a player who does nothing: Easy 4.4 shots and 0.7 hits per minute (was 8.6
  and 1.4), Normal 5.6 and 2.2 (was 10.6 and 7.1), Hard 30.6 and 29.9 (was 60 and 59).
- Balance tests fly a "reference pilot" (the Ace with no pause between shots, like a player holding FIRE),
  because the CPU's own pauses would hide the ships' blaster differences.

## Fuse missile on FIRE (CEO 2026-12-23, v0.9.4)
- **Press** FIRE: a fuse shell leaves the nose (gravity bends it like any shot). **Hold**: it keeps flying.
  **Let go**: it detonates where it is, so how long you hold sets the distance. One shell at a time; a held
  button never auto-fires a second one. A press made during the short pause between shells is remembered
  and launches when the pause ends; a tap released before then does nothing.
- It also goes off by itself on hitting a hull (a core hit), a planet, or at the end of its 2.2 s flight.
- **Blast**: radius 120 u. A hull inside the inner 40% (the core) takes 2 damage, anywhere else in the blast
  takes 1 (splash); outside, nothing. Never hurts its own ship. Enemy shots inside the blast are popped
  (seekers excepted). On screen: the shell is a fat shot with a blinking spark, your own shell shows a faint
  dashed ring of its blast reach, and the blast is a hot flash with an expanding ring and sparks.
- Energy 0.34 per shell (about 3 per full bar, lockout rules unchanged); pause between shells = the ship's
  blaster pause (0.63-0.85 s); speed 360 u/s. All in `WeaponStats.fuse*` (core/Weapons.kt).
- **CPU**: holds FIRE while the shell flies and lets go when the target's hull is inside the core or the shell
  has just passed its closest point with the target in the blast. Easier pilots are **nervous**: each shell
  gets a random extra 0..`AiSkill.fuseEarly` u (Easy 260, Normal 110, Hard 0) added to the release distance,
  so they often blow it short. (v0.9.4 let them go *late* instead; that didn't help, because on a straight
  course the shell just reaches the hull and goes off on contact, a full hit.) They also wait longer between
  shells (`AiSkill.fuseInterval`: Easy 9 s, Normal 8 s). Against a player who does nothing, over all five
  arenas: Easy 4.4 shells and 1.1 hits per minute (0.7 of them rams; shell hit rate 0.09), Normal 5.6 and
  3.7, Hard 32.1 and 31.2. Fleet balance: whole battles 0.453, fresh bouts 0.495, every type 0.44-0.61.
- **Look** (bible 1.9): side colours only, no orange: human shell spark cream/blue, alien lime/violet; the
  blast is a faint wash of the side's shot colour over its reach, a small hot core (pale yellow / lime) that
  shrinks fast, and an ink-backed ring in the side's colour.

## Main ammunition per ship type (CEO f3fff019 / bd936afb Q5)
Every ship type fires its own ammunition on FIRE, fitting its role. Each human/alien role pair shares the
numbers (balance) and differs in look (art bible 1.16). All of it bends round planets and runs on the energy
bar. Rate = the ship's blaster pause x 1.75 (Pace) x the ammo's rate factor. Numbers in `Config.kt` (`Ammo`).

| Role (human / alien) | Ammo (human / alien) | Speed u/s | Life s (reach u) | Size u | Damage | Energy | Live | Rate x |
|---|---|---|---|---|---|---|---|---|
| Scouts DART / SPORELING | SLIVER / SPITTLE needles | 640 | 1.0 (640) | 4 | 1 | 0.12 | 6 | 0.6 |
| All-rounders COURSER / LEECHMAW | PATROL BOLT / BILE PELLET | 480 | 1.5 (720) | 5 | 1 | 0.22 | 4 | 0.85 |
| Gunships LANCER / BLINKER | FUSE SHELL (press, hold, let go) | 360 | 2.2 | 7 | 2 core / 1 splash | 0.34 | 1 | 1.7 |
| Heavies BULWARK / WAILBELL | RIVET / BLOATSEED slugs | 360 | 1.7 (612) | 9 | 2 | 0.40 | 2 | 1.4 |

Tuning (BalanceTest, CPU vs CPU, never loosening a limit): with every type on its own ammo the first numbers
gave whole battles 0.388 and Ace bouts by type 0.05 (DART) to 0.79 (BLINKER): short needles were useless and
the fuse shell dominated. Four rounds (needle reach and rate up, bolt a little quicker, fuse slower, slug quicker
and faster, SPORELING and BLINKER blasters 0.46 / 0.48 -> 0.52 s) gave whole battles 0.455, Ace bouts 0.523 and
every type 0.40-0.60 (limits 45-55% and 35-65%).

## Weapons (CEO decision 2026-12-21; since M4 each ship type carries one fixed special)
M3 had one ship per side and a per-round weapon pick; M4 fleet battles replaced that (above). The weapon
kinds, counter web and numbers below are unchanged.

Four weapon **kinds**, each in a human and an alien version: same mechanics and numbers on both sides
(the two ships stay equal), different names and looks. Every weapon draws on the weapon-energy bar.

| Kind | Human | Alien | What it does | Energy / pause |
|---|---|---|---|---|
| Glue | **GUM MORTAR**: gum balls | **SPORE GOBS**: sticky spores | Slow lobbed blobs (gravity bends them). A hit does 1 damage and **gums** the ship: 40% thrust for 2.5 s | 0.15 / 0.35 s |
| Seeker | **GRAVITY HOUND**: homing missile | **LEECH SEEKER**: homing larva | Launches slowly, then accelerates and steers at the foe (limited turn rate); gravity pulls it, so it swings round planets. 2 damage. 5 s fuel | 0.50 / 1.2 s |
| Beam | **RAY LANCE**: laser | **GLARE BEAM**: eye ray | Instant straight beam, 420 u; stopped by planets; burns through enemy seekers in its path. 1 damage | 0.45 / 0.8 s |
| Burst | **JOLT RING**: repulsor ring | **SHRIEK RING**: scream wave | A ring out to 260 u around the ship: 1 damage and a hard shove to a foe inside it, pops enemy glue blobs, flings enemy seekers away (they turn back) | 0.40 / 0.9 s |

**Counter web** (a 4-cycle; the other pairs are even):

| Kind | Strong vs | Weak vs | Why |
|---|---|---|---|
| Beam | Seeker | Glue | burns seekers out of the sky; but a gummed ship can't close to beam range |
| Seeker | Burst | Beam | out-ranges the 260 u ring, and a shoved seeker turns back; but beams burn it |
| Burst | Glue | Seeker | pops every blob that comes close; but can't reach a seeker pilot far away |
| Glue | Beam | Burst | gums the beam ship before it can close in; but the ring pops the blobs |

The pick screen shows each card's one-line description and "STRONG vs / WEAK vs" with the alien weapon
names; the card that counters the revealed alien weapon is marked **COUNTER**.

**CPU choice:** Cadet and Pilot pick at random; Ace picks the weapon that counters what the player used
last round (random on the first round). **CPU use:** glue and the old shot logic aim with lead and bent
paths; the seeker fires when roughly facing a foe within range; the beam fires when the foe is inside
420 u and within its angular size; the burst fires when the foe or an enemy projectile is inside the ring.
The weapon-energy rules apply to every weapon, and Pilot/Ace still save their lockout shot.

All numbers live in `WeaponStats` (core/Weapons.kt) and are tunable.

## CPU AI levels
The AI is a pure function `decide(world, me, foe) -> (turn, thrust, fire)`, unit-tested.
1. **Survive:** coast its own path 1.4-1.8 s ahead; if it would pass too close to any planet's surface,
   climb away from that planet (outward + prograde around it) and thrust.
2. **Aim:** point at the lead-predicted foe position (straight-line lead, corrected by its own muzzle speed).
3. **Fire:** when the aim error is under the level's tolerance and the cooldown is ready.
4. **Speed governor:** above max(380 u/s, 1.6 x local orbit speed) it brakes, so slingshots never run away.
5. **Hunt:** a foe beyond shot reach (0.85 x 630 u) is chased at about 300 u/s, steering its velocity (not
   just its nose) towards the foe so gravity and old momentum are cancelled.
6. **Cruise:** (foe gone) hold an orbit around whichever planet pulls hardest; never thrust down into a planet.
- **Using planets:** Pilot simulates its shot and holds fire if a planet is in the way; Ace searches
  headings and bends shots around planets onto the target.
- Levels (all numbers in `Config.aiCadet / aiPilot / aiAce`; retuned after Jason's 0.6.0 playtest, where even
  the easiest CPU "fires too rapidly and aims too well"):

  | | Cadet (Easy) | Pilot (Normal) | Ace (Hard) |
  |---|---|---|---|
  | Own pause between shots | 2.2 s | 1.0 s | weapon cooldown only (0.5 s) |
  | Reaction delay before each shot | 0.5-0.8 s | 0.25-0.4 s | none |
  | Aim error per shot (held until it fires) | +/-0.30 rad (17 deg) | +/-0.08 rad | +/-0.02 rad |
  | Leads its target | no | yes | yes, and bends shots around planets |
  | Fires within | 65% of shot reach | full reach | full reach |
  | Fires only with energy of at least | 60% | 30% | any |

  Planet avoidance is the same for Cadet and Pilot (a weak CPU should miss, not crash). Measured against a
  passive player over every arena (test `easyIsBeginnerFriendlyAndHardStaysSharp`): Cadet about 12 shots and
  3 hits a minute (23% hit rate; targets: at most 25 shots, 4 hits, 25%), Pilot about 13 shots and 8 hits, Ace
  about 65 shots and 64 hits. A defensive JOLT/SHRIEK RING at an incoming shot is a reflex (no reaction delay).

## Screens: phones, tablets and PCs (night 2026-12-23)
- One size unit for the HUD, flight buttons and game view: the screen's short side (the height on landscape
  phones, so phones are unchanged), capped at 500 dp on big tablets (`MenuLayout.uiHeight`, `UI_MAX_DP`).
  Ships, buttons and HUD text stay thumb-sized on a 12 inch tablet instead of growing with the screen, and
  the player sees more of the world around them.
- Flight buttons: radius 0.105 units, and in portrait never more than width / 11.5 so the bottom row fits.
- Menus (title, pick, pause, results) sit in a centred band at most as tall as the screen is wide
  (`FRAME_ASPECT`); in portrait the pick screen lays the four cards in a 2 x 2 grid shaped like landscape cards.
- Every menu tap target reaches at least 48 dp, even where the drawn pill is shorter (phone skill pills).
- PC: the same code in a resizable window (see README "PC"); keyboard, mouse and gamepad.
- Checked by `ScreenSizesLayoutTest` (12 screen sizes from phones to 12 inch tablets and desktop windows)
  and `TabletRenderTest` (renders at 7 and 10 inch in both orientations and phone portrait).

## Win condition
A bout: reduce the foe's hull to 0 or let it crash into a planet (both lost in the same step = both ships
lost). The match: destroy the other side's whole fleet.

## Milestones
- **M1 playable:** one human ship vs one CPU alien, gravity well, curving shots, hits/damage, win/lose
  screen, restart, touch controls, unit tests (physics + AI), debug APK.
- **M2 feel:** particles/explosions, sound, screen shake, title screen, AI level picker, pause.
- **Planets (CEO 2026-12-21):** multi-body gravity, planets with distinct looks, arena files, arena picker;
  playtest fixes: shorter fading bullets, a 4 x 4-screen world with a following camera, parallax, edge
  markers and a minimap, weapon energy with an overheat lockout.
- **M3 weapons (CEO 2026-12-21):** one ship per side; 4 weapon kinds x 2 sides in a counter web; pick
  screen with the alien's weapon revealed first; weapons locked in per round; weapon icons and effects.
- **M4 fleet battles (CEO 2026-12-22):** 4 ship types per side with fixed specials, bouts with carry-over,
  elimination win, fleet pick screen, 8 ship silhouettes.
- **M5 content:** more arenas with moving moons (done in v0.10.0: CLOCKWORK, TIDE RACE).
- **M6 release prep:** store name, icon, Play listing, performance pass on a mid-range phone (CEO-gated).
