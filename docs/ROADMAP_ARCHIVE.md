# Starship Salamis roadmap archive

Done items, CEO decisions and release history moved out of ROADMAP.md (roadmap rule 9, 2026-12-23).
SHAs are the public ones.

## Done (through v0.10.0)
- Agent definitions `.claude/agents/artist.md`, `.claude/agents/product-manager.md` (77fb298).
- ROADMAP.md + GAME_DESIGN.md (8ce7cac).
- Art bible (`art/ART_BIBLE.md`): humans "Sunward Patrol" (cream/cobalt finned rocket), aliens "The Murk Bloom"
  (violet lopsided organism, acid-green eye); ship vector drawables, palette, manifest (1199d35).
- M1 core: Gradle 8.13 / AGP 8.13 / Kotlin 1.9.24 / JDK 17 project; softened-gravity leapfrog physics, wrap,
  star kill, shots, hits, ramming, outcome; CPU pilot (Cadet/Pilot/Ace) (49404a8). 25 unit tests green.
- **M1 playable**: SurfaceView game loop (120 Hz fixed step), Canvas renderer per the bible, 4-button
  multi-touch controls + keyboard, HUD hull pips, win/lose/draw screen, tap to restart (b50dde9).
  Proof: `./gradlew testDebugUnitTest` 29/29 green (physics 8, match 11, AI 6, controls 2, render 2);
  `assembleDebug` OK; preview `previews/latest.png` (Robolectric render, `GR_PREVIEW=1`).

- Renamed the game to Starship Salamis (CEO order 2026-12-21): docs, art bible, display name, app id
  `com.lillywhite.starshipsalamis` (see git log).

- M1 hardening: game-loop tick (input, CPU, restart-on-tap) moved into `GameSession`, JVM-tested
  (3 tests). Proof: 32/32 green, `assembleDebug` OK (see git log).

- **M2 feel** (ae1ac45): explosions/particles per the bible, screen shake (player only), synthesized sound
  via SoundPool, title screen with attract duel + CPU skill picker + sound toggle, pause (button, back key,
  app switch), quit to title, saved settings, ships/shots drawn on both sides across edges, arena
  letterboxed with a rim. Proof: `./gradlew testDebugUnitTest` 55/55 green (core 36: physics 8, match 11,
  AI 6, effects 6, synth 5; game 19: session 9, menu 4, render 4, controls 2);
  `assembleDebug` OK; previews `latest.png`, `title.png`, `pause.png`.

- M2 art consistency pass (artist, bible v1.2): fixes applied (pause button into the side bar on wide
  phones, round alien hull pips, speaker icon, pips fit the bar, lopsided alien pop, caps prompt).
  Proof: 56/56 green, `assembleDebug` OK, previews refreshed (c71b4d1).

- **Planets & multi-body gravity** (CEO direction 2026-12-21; 47297c0): several planets per arena with
  distinct looks (bible v1.3: sun, giant, rock, ice, lava) and dotted gravity rings; summed softened
  inverse-square gravity with a per-planet cap, wrap-aware; surface contact = crash; shots curve and are
  absorbed; `.arena` text format with validation; LONE STAR, GIANT'S WAKE, MOON FIELD; ARENA button on the
  title. CPU avoids every planet, never thrusts into one, Pilot holds fire when blocked, Ace bends shots
  around planets. Proof: `./gradlew testDebugUnitTest` 77/77 green (new: planets 11, arena file 4,
  CPU +3, session +2); `assembleDebug` OK; previews/latest.png shows GIANT'S WAKE.

- Published to GitHub (Chief order 2026-12-21): local commits rebased onto the cleaned public history with the
  noreply author; no private folder names in working files; v0.3.0 release. Proof: 79/79 green, `assembleDebug` OK.

- **Playtest fix: shorter bullets** (Jason's first playtest of 0.2.0, 2026-12-21): shot life 3.0 -> 1.5 s (~630 u, under
  half the arena, so shots can't loop it), fade-out over the last 15% of life, max 4 live shots per ship; all
  tunable in `Config.kt` (`shotLife`, `shotFadeFraction`, `maxShotsPerShip`). The shorter reach exposed a CPU
  bug (the Pilot built up speed from slingshots until it hit a moon in MOON FIELD): CPU now has a speed governor
  (brakes above max(380 u/s, 1.6x orbit speed)) and attacks within 0.85 of shot reach. Proof: 83/83 green
  (new: lifetime expiry, fade, cap of 4, CPU braking), `assembleDebug` OK, release v0.4.0.

- **Playtest fix: big world + following camera** (Jason's 0.2.0 playtest, 2026-12-21): a 4 x 4-screen
  toroidal world (6400 x 3600, tunable in `Config`), fixed zoom (ships keep their size), camera centred on the
  player with look-ahead and smoothing, three-layer parallax starfield, edge arrows with distance for the CPU
  ship and nearby planets, top-centre minimap; the three arenas re-laid for the big world (CPU starts screens
  away); CPU gains a HUNT mode. Proof: 92/92 green (new: camera centring, look-ahead, seam crossing, world
  copies, marker direction, minimap offsets, CPU hunt, session camera, marker band; renderer tests project
  through the camera), `assembleDebug` OK, previews refreshed, release v0.5.0.

- **Playtest fix: weapon energy** (Jason's 0.2.0 playtest, 2026-12-21): each shot costs 0.22 of a 1.0 bar that
  refills at 0.28/s; running dry locks the blaster until the bar is 100% (~3 s); minimum pause between shots
  0.3 -> 0.5 s; all tunable in `Config`. HUD: big notched bar for the player, thin bar for the CPU, hazard-
  striped blinking orange + RECHARGING when locked, cream flash + soft chime when ready. CPU obeys the same
  rule; Pilot/Ace save their lockout shot for a near-perfect aim, Cadet sprays. Edge-marker distance labels
  got an ink outline (unreadable over the sun). Proof: 99/99 green (new: cost/recharge, lockout until full +
  READY cue, minimum pause, paced fire never locks out, CPU never fires locked out and saves its last shot,
  Cadet spends freely, HUD bar layout, bar renders), `assembleDebug` OK, release v0.6.0.

- **M3 Weapons** (CEO decision 2026-12-21; 7c1e750): one player ship, four weapons per side in a counter web
  (BEAM > SEEKER > BURST > GLUE > BEAM; GAME_DESIGN "Weapons"). Human: GUM MORTAR, GRAVITY HOUND, RAY LANCE,
  JOLT RING; alien: SPORE GOBS, LEECH SEEKER, GLARE BEAM, SHRIEK RING; same stats per side, all on weapon
  energy. Pick screen before every round (alien weapon revealed, strong/weak hints, COUNTER! badge, LOCK IN;
  both locked until the round ends). CPU: Cadet/Pilot random, Ace counters your last pick; per-weapon attack
  logic, standoff arrival, planet detours. Artist: 8 icons, bible v1.6, alien effects differ by shape.
  Proof: 115/115 green (new: counter cycle, energy/pause per weapon, glue slow, seeker homing and gravity bend,
  beam hit/range/planet block, beam burns seekers, burst shove/pops, CPU pick, lock-in, Ace counter, CPU with
  every weapon on every arena, hunt detour), `assembleDebug` OK, previews/pick.png, release v0.7.0.

- **Playtest fix: easier CPU** (Jason's 0.6.0 playtest, 2026-12-21; dd64a9a): even Cadet fired too fast and
  aimed too well. Per-level tuning moved into `Config` (`AiSkill`): own pause between shots, reaction delay,
  per-shot aim error, lead or not, firing range, energy floor. Cadet: 2.2 s pause, 0.5-0.8 s reaction, +/-17 deg,
  no lead, 65% range, fires only above 60% energy. Pilot in between; Ace unchanged. Proof: 116/116 green (new:
  passive-player duel measuring shots and hits per minute per level against set targets, Cadet keeps an energy
  reserve; the sitting-duck test gives Cadet 120 s to land a hit), `assembleDebug` OK, release v0.7.1.

- **Playtest fix: firing obvious** (Jason's 0.7.1 playtest, 2026-12-22; d38d508): "I press shoot and it
  doesn't seem to fire". Fire works for every weapon, every round, while thrusting (now tested). Found: FIRE's
  inner edge counted as THRUST where the hit areas overlap (nearest button now wins), and the heavy weapons go
  silent after 2 shots (lockout or seekers in flight) with no cue. FIRE button now carries the weapon icon and
  an energy ring, RECHARGING when locked, a pulse per shot, a dud click and flash when a press can't fire, and
  a "HOLD TO FIRE: <weapon>" hint at round start. Proof: 120/120 green (new: fire every weapon in rounds 1-2
  while thrusting, FIRE's inner edge, dud press, no dud during the short pause, ring/RECHARGING render),
  `assembleDebug` OK, previews/fire_button.png, release v0.7.2.

- **CEO decision: fixed ammo for heavy weapons** (2026-12-22; aa8344e): GRAVITY HOUND 4, RAY LANCE 7, JOLT
  RING 7 shots per round (`Config.seekerAmmo/beamAmmo/burstAmmo`); no recharge, no energy cost, refilled each
  round; same rule for the alien. Ammo weapons fire one shot per press (a press during the pause is
  remembered), so holding FIRE can't empty the clip. FIRE button shows one segment per shot left, EMPTY plus
  the dud click when spent; the HUD bar shows rounds; pick cards say "N SHOTS PER ROUND"; round hint "TAP TO
  FIRE". CPU: never fires empty, Pilot/Ace aim twice as tight with ammo and keep 2 rings back from defensive
  bursts. Gum keeps the energy bar. Proof: 123/123 green (new: count decrements, no energy cost, no regen
  over 20 s, refill each round, one shot per press with a remembered press, dud when empty, ammo segments
  and EMPTY render, CPU never exceeds or fires empty on every level), `assembleDebug` OK, release v0.7.3.

- **CEO answers batch a9a7d7f2** (2026-12-22; c8936c2, 8b4316e, 2bdfd87): Bangers title font (OFL),
  cobalt title shadow, lighter star halo, opaque pick screen; every ship has a BLASTER on FIRE (energy bar,
  reloads) plus the picked special on a new SPECIAL button with a fixed clip (GUM 6, HOUND 3, LANCE 5,
  RING 5; no reload, refilled each round); ship profiles per side in `Config.humanShip / alienShip`
  (human: thrust 240, turn 4.1, hull 5, 0.4 s blaster; alien: thrust 200, turn 2.8, hull 6, 0.5 s blaster).
  CPU uses its special when it has a good chance (Easy at most every 8 s) and its look-ahead scales with its
  ship's turn rate and thrust. Proof: 125/125 green (new: blaster reloads and locks out; specials keep a fixed
  clip with no reload and refill each round; one special per press alongside held FIRE; duds per button; CPU
  never fires an empty clip and keeps using the blaster; balance test: Ace vs Ace over 192 rounds, human win
  rate 0.497; Pilot vs Pilot 0.30, see GAME_DESIGN), `assembleDebug` OK, release v0.8.0.

- **CRASH FIX v0.8.1** (Jason's phone, 2026-12-22; d68aeb3): root cause found and reproduced in a test:
  SoundBank's per-sound volume table still had M2's 7 entries, so the first weapon sound (GLUE, SEEKER, BEAM,
  BURST, DUD; ordinal 7+) threw ArrayIndexOutOfBounds on the game thread and killed the app. Latent since
  v0.7.0 (likely also behind the 0.7.1 "doesn't seem to fire" report); in 0.8.0 the CPU's specials trigger it
  within seconds. Fix: each Sfx carries its own volume (can't drift again). Crash guard: any uncaught
  exception writes a short report (app/Android version, phone model, time, stack trace) to app storage; the
  game shows "Something went wrong" with Send report (share sheet). Proof: 128/128 green (new: real SoundBank
  plays every sound, failing with the old table at "Index 7 out of bounds for length 7"; full flow title >
  pick > round 1 > result > round 2 > result for every special with sound on, random input on all five
  buttons, a pause and frames drawn; crash report write/read/clear), `assembleDebug` OK. Not run on a device:
  none connected, emulator blocked (no kvm group). Release v0.8.1.

- **M4 Fleet Battles** (CEO, 2026-12-22) (140b4e8): 4 ship types per side, each with its own profile and fixed
  special (Sunward Patrol: DART, COURSER, LANCER, BULWARK; Murk Bloom: SPORELING, LEECHMAW, BLINKER, WAILBELL),
  replacing the weapon pick. Bouts: the CPU picks first and is shown, the player counter-picks; the winner
  carries its hull and clip over; the side that destroys the other's whole fleet wins; a double knockout loses
  both ships and a match where both fleets empty together is a draw. Fleet pick screen (COUNTER!, LOST stamp,
  "fights on"), bout and match result screens, ship names on the HUD; artist made 8 ship silhouettes (bible
  1.7, `art/previews/fleet_ships.png`). Done-when checks all met:
  - Types in `Config.humanFleet / alienFleet`; a bout flies the chosen type's numbers (FleetTest).
  - Carry-over, elimination (both sides), lost ships can't be re-picked, no softlock on double knockouts,
    endBout safe twice or early, CPU picks only living ships and the Ace counters a known ship (FleetTest, 9 tests).
  - Balance: Ace vs Ace over all 16 pairings x 12 bouts, human bout win rate 0.482 (BalanceTest).
  - Full flow: title > pick > bouts > match result > a new battle, drawn every frame (CrashSmokeTest).
  Tests: 139/139 pass (was 128), `assembleDebug` OK. Not run on a device. Release v0.9.0.

- Fleet per-type tuning (e396beb): LANCER faster with a quicker blaster, BLINKER quicker, LEECHMAW's blaster
  slower. Every type now wins 0.40-0.58 of its bouts (was 0.15-0.83 across tries); overall human 0.516. New
  BalanceTest guard: each type 35-65%. Tests 139/139, `assembleDebug` OK. Not run on a device. Release v0.9.1.

- **Fleet balance pass with CPU-vs-CPU fleet battles** (d6fc101): new BalanceTest plays 200 whole battles
  (picks, carry-over, elimination): human match win rate 0.470, every type wins 0.47-0.52 of its bouts; the
  640-bout pairing check gives 0.463 with every type 0.42-0.60 (guard 35-65%). Carry-over magnifies edges
  (51.8% of bouts became 61.5% of battles before the pass). `fleetSweep` tuning aid. Tests 142/142.
- **Artist HUD pass** (bible 1.8, 3300673): artist reviewed every HUD piece and the fleet screens; all 8 fixes
  applied: markers slide clear of the buttons and pause (CPU arrow was hidden under SPECIAL), HUD icon placed
  after the ship name, benched cards half-lit vs LOST dim, bigger card sprites, fleet roster row on the bout
  and match results, FIRE ring 12 dp off the edges, tagline "TWO FLEETS...", "×N" everywhere. Regression
  tests for marker clearance and the edge gap. Tests 144/144, `assembleDebug` OK. Not run on a device. v0.9.2.

- **Slower combat** (CEO playtest 2026-12-23) (68f198e): every weapon fires less often at its own rate (blaster
  pause x1.75; gum 1.2 s; heavies 1.8-2.4 s), and the CPU fires much less on every level (Easy 7 s between
  shots, Normal 3.5 s, Hard 1.4 s; Easy shots/min 8.6 -> 4.4, hits/min 1.4 -> 0.7). All tunable in
  `Config.kt`. Weapons and ships rebalanced (gum clip 3, hound clip 4, COURSER hull 6, small blaster changes):
  whole battles 0.530, fresh bouts 0.452, every type 0.41-0.58. CPU fix: blaster attacks brake instead of
  ramming (a ram beside the sun bounced Easy into it); the orbit-keeping burn is safety-checked. The retired
  bare one-ship duel balance check is replaced by a fleet-character test. Tests 146/146. Not run on a
  device. Release v0.9.3.

- **Press-and-hold missile** (CEO 2026-12-23) (fa7571b): FIRE is now a fuse shell: press launches, hold flies
  it, let go detonates it there; blast 120 u, 2 damage in the core, 1 splash, no self-damage, pops enemy
  shots; also goes off on a hull, a planet or after 2.2 s. One at a time, a press in the pause is remembered.
  CPU lets go nearest its target, later and rarer on easier levels (`AiSkill.fuseLate` / `fuseInterval`):
  Easy 1.2 hits/min, Normal 3.7, Hard 30.3 against a passive player. All tunable (`WeaponStats.fuse*`); the
  old blaster stays as `Config.primary = BOLT`. New FuseTest (launch, release distance, timeout, contact,
  planet, splash falloff, one at a time, remembered press, popped shots, CPU release) + touch press/release
  through GameSession. Balance with the fuse: battles 0.498, bouts 0.468, types 0.39-0.58. Tests 155/155.
  Not run on a device. Release v0.9.4.

- **Bigger ships, roomier view, speed zoom, side minimap** (Jason's 2026-12-22 night list) (f78976a): ships drawn
  1.8x the hit radius (was 1.35x; same hit size); HUD corners padded 5% of screen height (was 3.6%); the camera
  zooms with speed, 0.75 when still to 1.1 at 420 u/s, smoothed 0.9 s (`camZoom*` in `Config.kt`); minimap
  moved off centre to the top left beside the player's HUD, semi-transparent. Tests: zoom eases out when
  speeding up and in when slowing, monotonic, bounded, smooth, direction-free; minimap left of centre and
  clear of the HUD; renderer pixel checks follow the zoom. Tests 156/156. Not run on a device. Release v0.9.5.

- **Artist re-check of the HUD on fresh renders** (bible 1.9) (4c9d7b1): old fixes 1-5 all PASS. Applied: the
  minimap moved right so the RECHARGING label no longer runs under it; no orange in fuse effects (side-coloured
  spark; blast = faint side-colour wash, small hot core, side ring); edge markers drawn over the hint plates;
  hint 3 s (was 4); result roster 0.545 H; no minimap behind the pause panel. New gallery renders of the fuse
  shell in flight and its blast at 0.1/0.3/0.6 of its life. Left for later: a side-specific blast shape.
- **M5: moving moons and more arenas** (4c9d7b1): `moon` line in the arena format (on-rails circle around a fixed
  planet, either direction, validated all the way round); physics, crashes, shots, CPU look-ahead, markers,
  minimap and planet art all follow the moving moon; `Config.moonsMove` freezes them. New arenas CLOCKWORK and
  TIDE RACE after the original three (unchanged; LONE STAR still the default). CPU never crashes on them in
  60 s at any level. CPU fuse release on easier levels is now nervous (early, `AiSkill.fuseEarly`), replacing
  the late release that only produced contact hits. Easy hit-rate check now counts weapon hits per shot (rams
  stay in hits/min). Nerve draws use their own random stream (sharing one moved the battle balance 8 points).
  New tests: MoonsTest (path, period, velocity, reset, gravity follows, crash and shots, freeze, 10 bad-file
  cases, new arenas never overlap over 2 min, CPU look-ahead, CPU survives), fuse energy and lockout, bending
  and wrap, nervous release, CPU launch spacing on every arena and level, zoom snap/smoothstep/no pumping.
  Balance: battles 0.453, bouts 0.495, types 0.44-0.61 (BLINKER strongest). Tests 171/171. Not run on a device.
  Release v0.10.0.

- **PC build (Windows and Linux)** (db2e79f): see ROADMAP.md Milestones.

## Decisions (CEO batch 4f75c68e, 2026-12-22)
- Q1 one hit size for every ship (DART and SPORELING drawn smaller, same hitbox): YES, as built.
- Q2 the BLINKER's look (one big eye on a neck): APPROVED.
- Q3 lost ships on the pick screen dimmed with the red LOST stamp: YES, as built (art bible updated).

## Decisions (CEO batch a9a7d7f2, 2026-12-22)
- Q1 theme names "Sunward Patrol" / "The Murk Bloom": YES; alien eye stays acid-green; OFL "Bangers" bundled for titles (licence in `app/src/main/assets/fonts/OFL-Bangers.txt`). Done (c8936c2).
- Q2 ship stats: NOT identical. Humans light and nimble with a quick blaster, aliens heavy and tough; balanced by a CPU-vs-CPU test. Done (2bdfd87).
- Q3 wireless debugging for the 60 fps check: YES. Steps sent to the Chief; debug APK install only.
- Q4 cobalt title shadow: YES. Done (c8936c2; the outline stays ink).
- Q5 lighter outer star halo (alpha 0x40): YES. Done (c8936c2).
- Q6 inner buttons overlapping the arena edge on 20:9 phones: OK as is.
- Q7 tagline "TWO SHIPS. MANY WORLDS. NO MERCY.": YES (already in).
- Q8 the sun's wide outer halo: KEEP as is.
- Q9 GUM MORTAR shoots gum: YES (as built).
- Q10 SHOCK HALO renamed JOLT RING: YES, keep.
- Q11 hide the ships behind the pick screen: YES. Done (c8936c2, opaque background).
- Q12 heavy weapons: fixed ammo (v0.7.3), superseded by Q13.
- Q13 both ships out of ammo: "regular ammo reloads, big-weapon ammo doesn't": blaster on FIRE that recharges,
  picked special on SPECIAL with a fixed clip, no reload, refilled each round. Done (8b4316e).

## Release history
- Public repo: https://github.com/jlillywh/starship-salamis (Jason approved, 2026-12-21). Published from a cleaned
  history, so all SHAs in this file are the public ones (local pre-publish SHAs are gone).
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK, post a GitHub
  release with the APK attached, link it in README. Never push the private email address or client folder names.
- v0.2.0-test (pre-release, posted by Jason): M2 debug build.
- v0.3.0 (pre-release): Planets & multi-body gravity + M2 finish, `starship-salamis-0.3.0-debug.apk`, versionCode 3.
- v0.4.0 (pre-release): planets build + shorter, fading bullets (cap 4), `starship-salamis-0.4.0-debug.apk`, versionCode 4.
- v0.5.0 (pre-release): + big scrolling world, camera, parallax, edge markers, minimap; versionCode 5.
- v0.6.0 (pre-release): + weapon energy with overheat lockout, 0.5 s minimum pause; versionCode 6.
- No Play Store until Jason says so.
- v0.7.0 (pre-release): + M3 Weapons (4 weapons per side, counter web, pick screen); versionCode 7.
- v0.7.1 (pre-release): + easier CPU levels (Easy beginner-friendly); versionCode 8. (Asked for as 0.6.1, but 0.7.0 was already out and Android won't install a lower version over it.)
- v0.7.2 (pre-release): + obvious firing (FIRE button energy ring, RECHARGING, dud cue, weapon hint; FIRE/THRUST overlap fix); versionCode 9.
- v0.7.3 (pre-release): + fixed ammo for GRAVITY HOUND (4), RAY LANCE (7), JOLT RING (7); versionCode 10.
- v0.8.0 (pre-release): + blaster + special (fixed clip) on two buttons, per-side ship profiles, Bangers title, CEO art answers; versionCode 11.
- v0.8.1 (pre-release): crash fix (sound volume table) + crash guard with Send report; versionCode 12.
- v0.9.0 (pre-release): + M4 Fleet Battles (4 ship types per side, bouts with carry-over, fleet pick screen); versionCode 13.
- v0.9.1 (pre-release): fleet per-type balance (every type 40-58% bout wins); versionCode 14.
- v0.9.2 (pre-release): fleet balance by whole CPU-vs-CPU battles + artist HUD pass; versionCode 15.
- v0.9.3 (pre-release): slower combat (weapons and CPU fire less often); versionCode 16.
- v0.9.4 (pre-release): press-and-hold fuse missile; versionCode 17.
- v0.9.5 (pre-release): bigger ships, roomier HUD, speed zoom, side minimap; versionCode 18.
- v0.10.0 (pre-release): M5 moving moons, CLOCKWORK and TIDE RACE, artist HUD re-check; versionCode 19.
- v0.11.0 (pre-release): + PC build (Windows, Linux, jar), tablet and portrait layouts, artist large-screen pass, arena balance, reduce motion; versionCode 20.

## Night shift 2026-12-23 (published in v0.11.0, 2026-12-24)
- **PC build** (db2e79f): `:desktop` module compiles the game code and renderer unchanged against a Java2D
  stand-in; keyboard/mouse, gamepad (XInput on Windows, /dev/input/js on Linux), resizable window, F11 full
  screen, F1 controls dialog (rebinding, dead zone, touch buttons), settings file; packages: jar, Linux app image
  tar.gz, Windows zip with its own Java runtime. 25 desktop tests; jar and Linux image smoke-run under Xvfb
  (349 frames, pick -> playing). The Windows zip is not run on Windows (no Windows PC here).
- **Roadmap rule 9** (c631007): Vision, Milestones, 12 Next items; history in `docs/ROADMAP_ARCHIVE.md`.
- **Tablet and portrait layouts** (54d6e90): one size unit (short side, capped at 500 dp) for HUD, buttons and
  view, so landscape phones are unchanged; menus in a centred band; 2 x 2 pick grid in portrait; 48 dp menu tap
  targets. `ScreenSizesLayoutTest` (12 sizes), `TabletRenderTest` (7 and 10 inch both ways, phone portrait);
  previews `tablet_landscape.png`, `tablet_portrait.png`. Version 0.11.0 (versionCode 20). Tests 181/181 + 25/25.
- **Touch mapping tests** (a74f9d0): every button answers its centre and inner edge on all 12 sizes; three
  thumbs at once.
- **M5 arena balance** (1004b4d): Ace vs Ace, 64 bouts per arena. Human fleet 0.43-0.56, first spawn
  0.44-0.63 (TIDE RACE highest), crashes at most 0.02 per bout, no timeouts. No tuning needed.
- **Artist pass on large screens** (bible 1.10) (7b1f698, 556ab49): all 7 MUST fixes applied. Narrow screens put
  the minimap under the player's block; edge markers slide clear of hint plates and the minimap; COUNTER! ribbon
  inside its card and clear of the header; two role lines reserved on pick cards; outlined clip counts; desktop
  key bar fits narrow windows and hides behind touch buttons; alien card wider on 4:3; portrait cards up to 15%
  taller on tall phones. New text-fit checks with the real fonts in the tablet and desktop render tests (found
  one more overflow at 800x600, fixed). Not done: NICE 9 (title backdrop sun behind the menu band), NICE 10.
- **TIDE RACE spawns** (38224bd): the first spawn orbited the giant and won 0.60-0.63 of Ace bouts over three
  seeds; it now orbits the small rock world opposite the lava one: 0.46-0.53. Fleet battles 0.488, every type
  0.43-0.57.
- **Renderer.kt split** (8bc117c): menu screens moved to `MenuScreens.kt` (Renderer 1,261 lines); renders
  byte-identical. Tests 186/186 app + 26/26 desktop.
- **Packages rebuilt at 8bc117c**: `review/apk/starship-salamis-0.11.0-debug.apk`, `desktop/build/dist/`
  `starship-salamis-0.11.0-{desktop.jar,linux-x64.tar.gz,windows-x64.zip}`; jar and Linux image smoke-run (pick ->
  playing). Leak scan: no private address or client folder names; the Windows zip's only mail-domain hits are inside
  the bundled Temurin runtime (public-suffix list, upstream licence notices).
- **Edge markers never overlap** (64105aa): CPU marker placed first, planets nearest first, clashes left out.
- **Player manual** (9e3ed41, 8c37d50): `docs/HOW_TO_PLAY.md`, linked from README.
- **Reduce motion** (c7bcaf9): no screen shake when Android's "Remove animations" is on or "Reduce motion" is
  ticked in F1 on a PC. Final run: tests 187/187 app + 26/26 desktop; packages rebuilt and smoke-run.
- **Second half of the night** (all local, final run 190/190 app + 30/30 desktop, packages rebuilt at the end):
  result screens checked at tablet and portrait sizes, fleet row fits narrow phones (87dae31); **tablets may
  turn to portrait** (smallest width 600 dp+), phones stay landscape; the manifest had locked every device to
  landscape (64c0108); Android lint 46 -> 4 issues (same commit); desktop coverage with JaCoCo: mouse on buttons
  and menus, sound without an audio device, Linux pad reader incl. unplug (ccad291); title duel restart and
  pause-panel sound tests (f2ea5a4); STRONG/WEAK card text 13 dp on 7 inch (4a013cf); side-specific blast rims,
  pixel- and mutation-tested (bb09cd5).
- **Folder rename** (item 8): not safe while sessions run in `gravity-run`; still Next 9.

## Done 2026-12-24
- **Carried bout starts** (CEO 4c47a2b4), v0.11.3: bouts after the first start where the ships were, with the
  safe-spawn check (planet clearance, 2 s no-crash coast, 2000 u from the other ship) and a 1.5 s shield when
  they start within 2800 u. CarrySpawnTest (4 tests, safety check mutation-tested); balance kept: fleet battles
  0.503, types 0.41-0.57 (the first try with a 300 u gap gave the humans 0.565, so the gap was widened).
- **App icon** v0.11.1 and **themed icon** v0.11.2 (CEO dc42da17 Q2, f8f29531).

## Night shift 2026-12-24 (published in v0.11.4, 2026-12-25)
- **Title backdrop** (artist NICE 9; ba4e64c, 1c5973c, 2406573, e534871): the attract camera slides sideways (up
  or down only in portrait) so the sun's warm disc stays clear of the menu block plus 20 dp; camera jumps land
  already clear. Sun behind the menu: LONE STAR 0.50 -> 0.06, MOON FIELD 0.27 -> 0 (bible limit 0.10, phone,
  tablet, portrait). TitleFramingTest; title preview taken from a clear frame.
- **Artist review** (bible 1.13 -> 1.14): blast rims PASS (kept); spawn shield MUST fixed: human flat-topped
  octagon, alien lumpy ring, world-fixed (2406573, render test mutation-checked); NICE: rims drawn as one path,
  butt-capped human ticks, truly uneven alien segments. Final re-check PASS.
- **BalanceTest faster** (2406573, e534871, 85f2feb): `gravityAt`/`planetAt` skip work they can prove is
  unneeded (bit-identical results; the Ace's shot search is 85% of the CPU's time, so phones gain too); bout
  sweeps on 2 threads summed in order. BalanceTest 61 -> 42 s, ArenaBalanceTest 36 -> 8 s; output byte-identical.
- **PC window and taskbar icon** (c200cce): the store icon, bundled and scaled 16-512 px; Linux app image icon.
- **Robot play** (f3a1727): an Ace robot flies the player's ship through whole battles on all 5 arenas vs Pilot
  and Ace CPUs, frames drawn: no error, no softlock, <= 7 bouts; all arenas together 0.489 (45-55% guard).
- **Item 7** (press-and-hold missile): already shipped in v0.9.4 (CEO 5574395a); nothing to build.
- **Frame-time guard** (ec867ac): the Ace's bent-shot search steps the foe's path once per search (bit-identical
  play); worst p99 tick 1.82 -> 0.68 ms; TickCostTest (p99 <= 1.0 ms, Ace flying both ships, every arena).
- **Colour-blind check** (afe1988): side identity colours stay >= 25 Delta E apart under protanopia, deuteranopia
  and tritanopia (closest 30.7); the 9 effect pairs that come out close are each tied to a bible shape rule.
- **Coverage** (b5d4195): opt-in `-Pcoverage` report counting Robolectric-run classes; app lines 93.6%
  (Renderer 0% -> 99%); new tests for multi-finger MotionEvents, the installed crash guard, every weapon's table.
- **Docs** (15c2fd6): README and HOW_TO_PLAY accurate for v0.11.x (fleets, shields, xps-heavy, coverage, PC icon).
- **Lint clean, v0.11.4 built, not published** (e213fac): explicit ship resource ids, Gradle 8.14.9, target API 37
  hint ignored with the reason in `app/lint.xml`; 212 app + 31 desktop tests; leak scans 0.
- **Renderer.kt split** (c806cd1): HUD, markers and minimap into `Hud.kt` (Renderer 1,409 -> 886 lines); the
  check found two render nondeterminisms (spore-gob phase from an identity hash; one icon Drawable shared at two
  sizes), both fixed; RendererTest.aSporeGobLooksTheSameEveryRun (mutation-checked).
- **Regression tests** (63da51a): carried starts after a draw (mutation-checked); the v0.8.1 sound table and
  v0.7.2 FIRE/THRUST overlap were already covered (CrashSmokeTest, GameSessionTest, ScreenSizesLayoutTest).
- **`fleetBattles` speed-up: not possible exactly.** Each battle's picks share one random stream and its pilot
  seeds follow the running bout count, so battle n depends on every earlier bout; splitting it changes the
  sample. The exact engine speed-ups above are what it gets.
- **Title re-check** (artist, 2026-12-25): PASS on phone, tablet and portrait; NICE applied: the title
  gallery frame waits for the sun to clear (1763f8a); bible records LONE STAR 0.059 / 0.065 / 0.045 (limit 0.10).
- **Arena spawn safety** (1763f8a): every arena's fixed spawns clear every surface, survive a hands-off start
  and sit beyond twice a blaster shot's reach (CarrySpawnTest 6 green).
- **Manual** (1763f8a): HOW_TO_PLAY ship tables for both fleets (hull, special, shots, counters); ManualTest
  checks them against Config. `docs/RELEASING.md`: the release routine on one page.
- **Crash snapshot** (95244de): crash reports carry screen, arena, CPU skill, bout, match time, both fleets and
  both ships' numbers; a failing snapshot never hides the crash (CrashSmokeTest 6 green).
- **Draw-time guard** (fc5bb82): DrawCostTest, every arena at 2400x1080 and 2560x1600, software canvas worst
  p95 10.8 ms (budget 16.7 ms).
- **Split points noted** (no code change): CpuPilot.kt's shot search (closestApproach .. bestBentShot, ~185
  lines) can move to `ShotSearch.kt`; Match.kt's spawn code (placeCarried .. safeSpawn) to `Spawns.kt` and its
  weapon launches (fire .. burst, ~150 lines) to `MatchWeapons.kt`. Neither file is near 1,500 lines (643, 628).
- **Desktop coverage** (4bdcb2f): the report already existed (`:desktop:jacocoTestReport`); least covered was
  the F1 dialog (0%): its rebind step moved into a headless-testable KeyCapture (KeyCaptureTest).
- **PC crash report snapshot**: the PC crash file carries the same game snapshot as the phone (CrashLogTest).
- **Minimap on portrait phones**: already covered (ScreenSizesLayoutTest checks its place on every size).
- **Crash replay** (CrashSnapshot): a report's game snapshot restores the Match (arena, clock and moons, both
  ships with their fire state, shots in flight) headless; CrashSnapshotTest checks the round trip and that the replay coasts like the
  original.
- **Android crash screen** (ee30da2): CrashScreenTest drives MainActivity: report offered on start, Send shares
  it and clears it, Close clears it, no report no dialog.
- **PC `--replay`** (b02ebc9): replays a crash report's moment headless from the PC build (ReplayTest).
- **Large text spec** (art bible 1.15, artist): one step x1.25, what scales and what doesn't, gaps, the toggle.
- **Phone landscape fit test**: TabletRenderTest now also renders a 2400x1080 phone (title, pick, play, pause,
  result) with the text-fit check (8 sizes green).
- **PC key routing** (KeyRouter): window keys (F11, Alt+Enter, F1) vs game keys and held-key auto-repeat,
  headless-tested; jar smoke run PICK -> PLAYING, 307 frames.
- **Crash dialog wording**: it now tells the player the report includes the game's own numbers (it said
  "only" error, versions and model); CrashScreenTest checks it; the PC message too (CrashLogTest); HOW_TO_PLAY "If the game crashes" section.
- **Sound mix guard** (SynthTest): the four cues stay under both blasters (loudest 50 ms window x volume).
- **Windows smoke under Wine: blocked.** Wine is not installed and installing it needs root; moved to device items.

## Decisions (CEO batch f8f29531, 2026-12-24)
- Q1 the artist draws a dedicated line-art layer for the Android 13+ themed icon: YES. Done in v0.11.2
  (`ic_launcher_monochrome.xml`, bible 1.12, preview `art/previews/app_icon_themed.png`; AppIconTest checks both
  adaptive icons use it).
- Q2 keep the icon's planet without a ring, the slingshot swoosh replaces it (icon only): YES (bible 1.12).

## Decisions (CEO batch dc42da17, 2026-12-24)
- Q1 publish v0.11.0 (APK, Windows zip, Linux tar.gz, jar) as a pre-release and push `main`: YES. Done (v0.11.0,
  leak scan re-run first: no personal email, no client names).
- Q2 the artist draws an original app icon (launcher and store): YES. Done in v0.11.1: COURSER rocket slingshotting
  round a small planet, watched by a one-eyed Murk Bloom blob; adaptive + round + legacy PNGs, store icon
  `art/store/icon_512.png`, preview `art/previews/app_icon.png`, bible 1.11; AppIconTest; lint MissingApplicationIcon gone.
- Q3 raise the Android target to API 35 and retest: YES. Already met: `targetSdk = 36` since M1 (49404a8), above
  the Play requirement of 35; my question misread lint's OldTargetApi, which flags API 37 being available. No
  change; v0.11.0 was built and fully tested at target 36 (app 190/190, desktop 30/30).
- Q4 keep the rule: one yes/no per open question, Yes = the PM's recommendation: YES (standing).
