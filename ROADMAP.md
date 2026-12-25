# Starship Salamis roadmap

Single source of truth. Mode: **Build** (night shift 2026-12-24 to 06:30: local commits only). Owner: product manager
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
- Night shift 2026-12-24 (checklist items 0-10, then the fallback pool); morning report written to
  MissionControl/handoffs/morning/gravity_run_2026-12-25.md (final full run 224 app + 38 desktop green).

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
Ready now (no device needed):
1. Accessibility: Large text (bible 1.15 spec: one step x1.25, toggle in the pause panel and PC F1 dialog),
   checked by the text-fit test at every size; after the card re-layout question below.
2. Windows zip size (47 MB, full Temurin JRE): cross-link a trimmed runtime with jlink from the Windows JDK's
   jmods at the local JDK's exact version (one ~190 MB download), as the Linux image already does (31 MB).
3. Split CpuPilot's shot search into `ShotSearch.kt` (bit-identical balance output) when it next grows.
4. ROADMAP archive: move the 2026-12-24 Done sections to `docs/ROADMAP_ARCHIVE.md` after v0.11.4 is published.
5. GAME_DESIGN.md: record the carried-start gap decision and the arena-spawn rule once Jason answers.
6. Desktop: raise Main.kt coverage further (mouse routing and the loop timing; key routing done, KeyRouter).
7. Gamepad reader (69%): Windows XInput path behind an interface so a fake pad drives it in tests.
8. Android crash screen: a Robolectric test that MainActivity shows the report and its Send button on start-up.
9. PC: a `--replay <crash file>` flag that opens the game paused at the report's moment (CrashSnapshot).
10. PC: the same Large text checkbox reads in the F1 dialog's test (once Large text is built).

Needs a device or the CEO:
11. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap over
    planets, CPU marker over the sun, moon speeds, carried starts and the shield; then retune with Jason.
    Sound: first time heard on a phone; JOLT RING's burst peaks ~4% above the explosion (SynthTest log).
12. On a tablet: the 0.11.x tablet and portrait layouts, thumb reach in portrait, HUD at arm's length.
13. **Weapon differentiation** (CEO f3fff019; after item 12): each ship type gets its own main ammunition
    fitting its role: its own projectile look, speed, fire rate, damage and range (today every ship's FIRE is the
    same fuse shell). The long ship (LANCER, pending the question below) keeps the press-and-hold charged missile
    that detonates on release (CEO 5574395a). Artist: a distinct look per ammo type within each side's theme
    (bible first, shape tells apart without colour). Done when: per-type numbers in Config.kt; tests for each
    ammo's speed, rate, damage and range; BalanceTest whole fleet battles CPU vs CPU stay 45-55% and every
    ship type 35-65%; robot play on every arena; art bible and ASSETS.md updated; HOW_TO_PLAY tables (ManualTest).
14. Gamepad on a real pad (Linux and Windows), including hot-plug; the Windows zip on a real Windows PC (Wine
    needs root on the XPS, so there is no headless Windows check).
15. On a phone: the launcher icon at real size and in Android 13+ themed-icon mode (nose-cone cut).
16. Art leftovers: MOON FIELD's smallest rock and the lava world on a real phone; M2 gallery renders review.
17. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call).

## Open CEO Questions
- Publish v0.11.4 (APK, Windows zip, Linux tar.gz, jar; lint clean, Hud split, faster tests) as a GitHub
  pre-release and push `main`? Yes is my recommendation. Details: built and leak-scanned tonight; the night
  rules forbid pushing. The packages get rebuilt from the current `master` (crash snapshot, Hud split) first.
- Move CLOCKWORK's and TIDE RACE's starting spots so every arena's first bout starts at least 2000 u apart,
  like carried starts? Yes is my recommendation. Details: they start 1.8k and 1.35k apart (others 2.0-2.6k),
  out of blaster reach but on screen sooner; moving them needs a per-arena balance re-run (ArenaBalanceTest).
- Re-lay out the phone pick cards (taller cards) so their small text meets the bible's 12 dp minimum? Yes is
  my recommendation. Details: on a 2400x1080 phone the role, special and STRONG/WEAK lines are ~8.6 dp (artist
  re-check 2026-12-25); a plain 12 dp floor makes the role lines run into the special line on all four cards
  (tried and reverted), so the cards need more height.
- Show the Large text toggle on the title screen too (top left), and turn it on at first start when Android's
  font size is 1.3 or more? Yes is my recommendation (artist; the game draws its own text, so it ignores that
  setting today).
- For weapon differentiation (CEO f3fff019), is "the long ship" that keeps the press-and-hold charged missile
  the LANCER? Yes is my recommendation. Details: the LANCER is the longest human ship (27.8 u, cigar hull with a
  spike past the nose); the DART is a slimmer needle but the smallest; the aliens' counterpart would be the
  BLINKER (same role).
- (Rule, CEO batch dc42da17: each open question is a single yes/no where Yes = the PM's recommendation.)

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
- Public repo: https://github.com/jlillywh/starship-salamis. Latest release v0.11.3 (versionCode 23): APK, Windows
  zip, Linux tar.gz and jar. Older releases: `docs/ROADMAP_ARCHIVE.md`.
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK (and from M6 the
  PC packages: `./gradlew :desktop:fatJar :desktop:linuxImage :desktop:windowsZip`), post a GitHub pre-release
  with them attached, link it in README. Never push the private email address or client folder names; the
  Windows zip is scanned for the address itself (its bundled Java runtime carries third-party mail-domain text).
- No Play Store until Jason says so.
