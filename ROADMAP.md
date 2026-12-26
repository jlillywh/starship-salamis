# Starship Salamis roadmap

Single source of truth. Mode: **Build** (daytime 2026-12-25: local commits only; publishing needs CEO approval). Owner: product manager
(Mission Control). CEO: Jason. Done items, CEO decisions and release history: `docs/ROADMAP_ARCHIVE.md`.

## Vision
A 2D space duel where gravity is the fun: Sunward Patrol rockets vs Murk Bloom aliens, fleet against fleet,
on big wrap-around arenas full of planets and moving moons. Pulp 1930s-50s comic look, all original. Plays on
Android phones and tablets first, and on Windows and Linux PCs with keyboard, mouse or gamepad.

## Milestones
1. **M5 Worlds** (done): moving moons and 5 arenas (v0.10.0); per-arena balance test (1004b4d).
2. **M6 PC build** (done, published v0.11.0+): Windows and Linux, keyboard/mouse and gamepad, resizable window,
   controls settings, packages; window and taskbar icon (c200cce). Not yet run on a real Windows PC.
3. **M7 Tablets** (done, published v0.11.0+): HUD and controls scale for 7-12 inch tablets in portrait and
   landscape, screenshot checks; not yet seen on a real tablet.
4. **M8 Feel pass on real devices**: 60 fps on a mid-range phone, camera and zoom feel, ship and CPU retune.
5. **M9 Release prep** (CEO-gated): store name, icon, store listing, signing, performance pass.

## Active
- Daytime 2026-12-25 (Chief): weapon differentiation built; next the Large-text artist check, Windows zip trim,
  ROADMAP archive, then ship sounds (bd14e69d).

## Done 2026-12-25 (local commits, not pushed)
- **Weapon differentiation** (CEO f3fff019 / bd936afb Q5): every ship type fires its own main ammunition (`Ammo`
  in Config: speed, life/reach, size, damage, energy, live cap, rate). Scouts SLIVER / SPITTLE needles,
  all-rounders PATROL BOLT / BILE PELLET, gunships LANCER / BLINKER keep the FUSE SHELL (5574395a), heavies
  RIVET / BLOATSEED 2-damage slugs; each role pair shares numbers, looks per art bible 1.16 (artist). CPU aims,
  ranges and paces with its own ammo; HUD notches, fire pulse and FIRE hint (phone and PC) follow the ship.
  Tests: AmmoTest (speed, rate, damage, range, fuse kept, pairs), RendererTest (all 8 drawn and distinct),
  ManualTest (manual FIRE column vs the game). Balance after four tuning rounds (limits unchanged): whole
  battles 0.455, Ace bouts 0.523, types 0.40-0.60. First numbers gave 0.388 and DART 0.05 / BLINKER 0.79.
- **Large text** (CEO bd936afb Q4, bible 1.15): one setting, x1.25 on the HUD corner blocks, edge-marker labels,
  hint plates, pick header/banner/card text and COUNTER!, result tally and TAP prompt, CPU SKILL, PC key bar;
  buttons, minimap, title and display type unchanged. "A A" toggle top-left on the title screen and the pause
  panel (OFF = SOUND style, ON = selected-pill style), caption 1.5 s; PC F1 checkbox; ON at first start when
  Android's font scale >= 1.3. Pick cards at Large stack their rows by text size (sprite >= 44 dp); landscape
  cards widen, compact phone cards and portrait cards grow. Tests: LargeTextTest (first-start rule, both
  toggles, relayout, resize), TabletRenderTest at Large on all 8 sizes (15 dp card text, text-fit), PC key bar
  1.25x, DesktopSettings round trip.
- **TIDE RACE first-bout start re-picked** (fix to 6cebefc): the 2130 u start failed MoonsTest (Cadet crashed
  2/3 seeds); now 2066 u; spawn sweep reports CPU survival. Balance: arenas 0.484 (TIDE RACE 0.453), fleet
  battles 0.543, Ace bouts 0.514, types 0.40-0.59; Easy hit rate 0.22.
- **Pick cards in small PC windows** (fix to 5041741): the 12 dp card floor ran text out of 800x600 and
  1080x1350 windows; the size is now capped so every line fits the card's width and Normal's fixed rows
  (phones keep 12 dp, TabletRenderTest). Caught by DesktopRenderTest. Known limit: on 360 dp-tall phones
  (2400x1080 at density 3.0, the RendererTest preview) 12 dp role lines ran into the special line (5041741
  missed it: its fit check ran on a 393 dp phone only), so text there is now 11.1 dp; 393 dp phones keep 12 dp.

## Done 2026-12-24
- **Carried bout starts** (CEO 4c47a2b4), v0.11.3: bouts after the first start where the ships were, with the
  safe-spawn check (planet clearance, 2 s no-crash coast, 2000 u from the other ship) and a 1.5 s shield when
  they start within 2800 u. CarrySpawnTest (4 tests, safety check mutation-tested); balance kept: fleet battles
  0.503, types 0.41-0.57 (the first try with a 300 u gap gave the humans 0.565, so the gap was widened).
- **App icon** v0.11.1 and **themed icon** v0.11.2 (CEO dc42da17 Q2, f8f29531).

## Done tonight (2026-12-24, local commits, not pushed)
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

## Next
Ready now (no device needed; Chief 2026-12-25 order: 13, then 1, 2, 4, then 10; backward compatibility is
not needed, CEO):
0. Artist in-game check of the 8 main-ammo looks (gallery `build/gallery/ammo_all.png`; the SLIVER at r 4 is
   small at phone size) and whole-battle balance (0.455) only 0.005 above its floor: retune after Jason plays.
1. Artist check of the Large text build (gallery `app/build/gallery/tablet_*_large_*.png`, GR_PREVIEW=1), and
   a choice for 360 dp-tall phones: keep 11.1 dp card text, or 12 dp with the sprite under its 44 dp floor (37 dp).
2. Windows zip size (47 MB, full Temurin JRE): cross-link a trimmed runtime with jlink from the Windows JDK's
   jmods at the local JDK's exact version (one ~190 MB download), as the Linux image already does (31 MB).
3. Split CpuPilot's shot search into `ShotSearch.kt` (bit-identical balance output) when it next grows.
4. ROADMAP archive: move the 2026-12-24 Done sections to `docs/ROADMAP_ARCHIVE.md` (v0.11.4 is published).
5. Desktop: raise Main.kt coverage further (mouse routing and the loop timing; key routing done, KeyRouter).
6. Gamepad reader (69%): Windows XInput path behind an interface so a fake pad drives it in tests.
7. Publish v0.11.5 (Large text, TIDE RACE start, PC card fit) once the CEO approves (see Open CEO Questions).
8. Process: run `:desktop:test` with `--continue` in every full run (an app failure hid two PC failures today).
9. Weapon differentiation (item 13): in progress (Chief 2026-12-25 order: first), artist ammo section first.
10. **Ship sounds** (CEO bd14e69d, after the accessibility, build-size and refactoring items above): each ship
    type gets its own weapon and propulsion sounds and attacks; original sounds only (code-synthesised, as today).

Needs a device or the CEO:
11. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap over
    planets, CPU marker over the sun, moon speeds, carried starts and the shield; then retune with Jason.
    Sound: first time heard on a phone; JOLT RING's burst peaks ~4% above the explosion (SynthTest log).
12. On a tablet: the 0.11.x tablet and portrait layouts, thumb reach in portrait, HUD at arm's length.
13. **Weapon differentiation** (CEO f3fff019; after item 12): each ship type gets its own main ammunition
    fitting its role: its own projectile look, speed, fire rate, damage and range (today every ship's FIRE is the
    same fuse shell). The long ship (LANCER, CEO bd936afb Q5; alien counterpart BLINKER) keeps the press-and-hold charged missile
    that detonates on release (CEO 5574395a). Artist: a distinct look per ammo type within each side's theme
    (bible first, shape tells apart without colour). Done when: per-type numbers in Config.kt; tests for each
    ammo's speed, rate, damage and range; BalanceTest whole fleet battles CPU vs CPU stay 45-55% and every
    ship type 35-65%; robot play on every arena; art bible and ASSETS.md updated; HOW_TO_PLAY tables (ManualTest).
14. Gamepad on a real pad (Linux and Windows), including hot-plug; the Windows zip on a real Windows PC (Wine
    needs root on the XPS, so there is no headless Windows check).
15. On a phone: the launcher icon at real size and in Android 13+ themed-icon mode (nose-cone cut).
16. Art leftovers: MOON FIELD's smallest rock and the lava world on a real phone; M2 gallery renders review;
    the compact phone pick cards (12 dp text sits close to the special line and the card's bottom edge).
17. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call).

## Open CEO Questions
(Rule, CEO batch dc42da17, kept by bd936afb: each open question is a single yes/no where Yes = the PM's
recommendation.)
- Should the FIRE button show a small glyph of the ship's own ammo (needle, bolt, fuse shell or slug), so the
  player sees what FIRE shoots? Yes recommended (artist, bible 1.16). Details: a later HUD spec; no gameplay change.
- Publish v0.11.5 (Large text with its title toggle, the TIDE RACE start fix, the PC card-fit fix) as a GitHub
  pre-release and push main, after a rebuild and the leak scan? Yes recommended.
  Details: everything since v0.11.4 is local only (arena starts, compact phone cards, Large text, per-ship ammo).

## Decisions (CEO batch bd936afb, 2026-12-25)
- Q1 publish v0.11.4 (rebuilt from current master) and push main: YES. Done: pre-release v0.11.4 (APK, Windows
  zip, Linux tar.gz, jar); 224 app + 38 desktop tests, lint 0, leak scan clean.
- Q2 move CLOCKWORK's and TIDE RACE's first-bout starts to >= 2000 u apart: YES. Done: 2359 / 2130 u (every
  arena >= 2040); all arenas human 0.497 (CLOCKWORK 0.453, TIDE RACE 0.516); fleet battles 0.485, bouts 0.516,
  types 0.42-0.54; robot play green.
- Q3 taller phone pick cards so the small text meets 12 dp on 2400x1080, no overlaps: YES. Done: compact cards
  on landscape phones (0.40-0.82 of the height, smaller sprite, label raised), small text floored at 12 dp;
  TabletRenderTest checks 12 dp and text fit on all 8 sizes; tablets unchanged; previews/pick*.png refreshed.
- Q4 Large text toggle also on the title screen (top left), on at first start when Android font scale >= 1.3:
  YES. Done (2026-12-25): built with Large text; see Done 2026-12-25.
- Q5 weapon differentiation (f3fff019): the LANCER keeps the press-and-hold charged missile; the BLINKER is the
  alien counterpart: YES (Next 13).
- Q6 keep the one-yes/no rule: YES.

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

## Release
- Public repo: https://github.com/jlillywh/starship-salamis. Latest release v0.11.4 (versionCode 24): APK, Windows
  zip, Linux tar.gz and jar. Older releases: `docs/ROADMAP_ARCHIVE.md`.
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK (and from M6 the
  PC packages: `./gradlew :desktop:fatJar :desktop:linuxImage :desktop:windowsZip`), post a GitHub pre-release
  with them attached, link it in README. Never push the private email address or client folder names; the
  Windows zip is scanned for the address itself (its bundled Java runtime carries third-party mail-domain text).
- No Play Store until Jason says so.
