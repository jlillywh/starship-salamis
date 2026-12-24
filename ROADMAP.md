# Starship Salamis roadmap

Single source of truth. Mode: **Build** (night shift 2026-12-23: local commits only). Owner: product manager
(Mission Control). CEO: Jason. Done items, CEO decisions and release history: `docs/ROADMAP_ARCHIVE.md`.

## Vision
A 2D space duel where gravity is the fun: Sunward Patrol rockets vs Murk Bloom aliens, fleet against fleet,
on big wrap-around arenas full of planets and moving moons. Pulp 1930s-50s comic look, all original. Plays on
Android phones and tablets first, and on Windows and Linux PCs with keyboard, mouse or gamepad.

## Milestones
1. **M5 Worlds** (in progress): moving moons and 5 arenas (done, v0.10.0); balance pass on the new arenas.
2. **M6 PC build** (in progress): desktop game for Windows and Linux with keyboard/mouse and gamepad, resizable
   window, controls settings, packages (done locally, db2e79f); publish with the next release (CEO-gated tonight).
3. **M7 Tablets**: HUD and controls scale for 7-12 inch tablets in portrait and landscape, with screenshot checks.
4. **M8 Feel pass on real devices**: 60 fps on a mid-range phone, camera and zoom feel, ship and CPU retune.
5. **M9 Release prep** (CEO-gated): store name, icon, store listing, signing, performance pass.

## Active
- Night shift 2026-12-23: PC build committed; tablet layouts next, then input/layout tests, artist pass on large
  screens, M5 arena balance.

## Next
1. Tablet layouts: scale HUD, buttons and menus by the screen's short side; portrait layout; renders at 7, 10
   and 12 inch sizes.
2. Layout tests at phone, tablet and desktop sizes (nothing overlaps, text inside its plate, buttons reachable).
3. Input mapping tests for touch (multi-touch, overlaps) next to the desktop keyboard and gamepad tests.
4. Artist pass on the large screens (HUD spacing, readable text) with fixes.
5. M5 balance: CPU-vs-CPU battles on every arena; no arena gives one side more than 60%.
6. Package v0.11.0: APK + Windows zip + Linux tar.gz + jar with clear names (publish waits for the CEO).
7. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap
   transparency over planets, CPU marker over the sun, moon speeds; then retune ship types and CPU levels.
8. Artist: side-specific blast shape (alien lumpy segments, human clean ring with ticks), so the sides read
   apart in greyscale.
9. Split `Renderer.kt` (over 1,500 lines) into HUD, world and menu painters, all tests green.
10. Desktop: run the Windows zip on a real Windows PC (gamepad, full screen, settings folder).
11. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call; breaks open
    sessions).
12. Art leftovers: MOON FIELD's smallest rock and the lava world checked on a real phone; review of the M2
    gallery renders (FLY! pressed, sound off, human pop, defeat).

## Open CEO Questions
- None open yet tonight. (Rule: each open question is a single yes/no where Yes = the PM's recommendation.)

## Release
- Public repo: https://github.com/jlillywh/starship-salamis. Latest release v0.10.0 (versionCode 19).
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK (and from M6 the
  PC packages: `./gradlew :desktop:fatJar :desktop:linuxImage :desktop:windowsZip`), post a GitHub pre-release
  with them attached, link it in README. Never push the private email address or client folder names.
- No Play Store until Jason says so.
