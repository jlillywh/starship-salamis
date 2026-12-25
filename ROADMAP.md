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
- Night shift 2026-12-24 (checklist items 0-10, then the fallback pool); morning report at the end.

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

## Next
Ready now (no device needed):
1. Frame-time guard: a benchmark test of ms per game tick (Ace vs Ace, every arena, worst case) with a budget
   for 60 fps on a mid-range phone; profile the Ace's bent-shot search if it is over.
2. Colour-blind check: simulate protanopia, deuteranopia and tritanopia on the gameplay, pick and result
   previews and test that the two sides' ships, shots and HUD still differ in lightness.
3. App coverage report that counts Robolectric-run classes (JaCoCo `includeNoLocationClasses`), then raise the
   least-covered file.
4. README and HOW_TO_PLAY accuracy pass for v0.11.x (download names, carried starts, spawn shield, PC icon).
5. Lint: the 3 remaining warnings (AGP version notice, target API 37 available, name-based art lookup), each
   fixed or documented as intended.
6. Renderer.kt is 1,390 lines: move the HUD (bars, pips, markers, minimap) into its own file before it passes
   1,500, renders byte-identical.
7. Regression tests for the last fixes not yet covered: v0.8.1 sound-volume table (one per Sfx, exists?),
   v0.7.2 overlapping FIRE/THRUST touch, carried starts after a draw.
8. Whole-battle balance sweep (`fleetBattles`, 30 s): faster without changing its sample (per-battle pick
   streams would change it, so only exact speed-ups).
9. Desktop: Windows smoke test under Wine if it installs without root; otherwise document as hardware-blocked.

Needs a device or the CEO:
10. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap over
    planets, CPU marker over the sun, moon speeds, carried starts and the shield; then retune with Jason.
11. On a tablet: the 0.11.x tablet and portrait layouts, thumb reach in portrait, HUD at arm's length.
12. Gamepad on a real pad (Linux and Windows), including hot-plug; the Windows zip on a real Windows PC.
13. On a phone: the launcher icon at real size and in Android 13+ themed-icon mode (nose-cone cut).
14. Art leftovers: MOON FIELD's smallest rock and the lava world on a real phone; M2 gallery renders review.
15. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call).

## Open CEO Questions
- None open. (Rule, CEO batch dc42da17: each open question is a single yes/no where Yes = the PM's recommendation.)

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
