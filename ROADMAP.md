# Starship Salamis roadmap

Single source of truth. Mode: **Build** (night shift 2026-12-23: local commits only). Owner: product manager
(Mission Control). CEO: Jason. Done items, CEO decisions and release history: `docs/ROADMAP_ARCHIVE.md`.

## Vision
A 2D space duel where gravity is the fun: Sunward Patrol rockets vs Murk Bloom aliens, fleet against fleet,
on big wrap-around arenas full of planets and moving moons. Pulp 1930s-50s comic look, all original. Plays on
Android phones and tablets first, and on Windows and Linux PCs with keyboard, mouse or gamepad.

## Milestones
1. **M5 Worlds** (done): moving moons and 5 arenas (v0.10.0); per-arena balance test (1004b4d).
2. **M6 PC build** (built, not published): desktop game for Windows and Linux with keyboard/mouse and gamepad,
   resizable window, controls settings, packages (db2e79f); publish waits for the CEO (Open CEO Questions).
3. **M7 Tablets** (built, not published): HUD and controls scale for 7-12 inch tablets in portrait and
   landscape, with screenshot checks (54d6e90, a74f9d0); artist pass on large screens running.
4. **M8 Feel pass on real devices**: 60 fps on a mid-range phone, camera and zoom feel, ship and CPU retune.
5. **M9 Release prep** (CEO-gated): store name, icon, store listing, signing, performance pass.

## Active
- Artist pass on the large screens (tablets, portrait, PC windows); then apply its fixes.

## Done tonight (2026-12-23, local commits, not pushed)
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
- **Folder rename** (item 8): not safe while sessions run in `gravity-run`; still Next 11.

## Next
1. Apply the artist's large-screen fixes.
2. Text-fit test: every menu string fits its card or pill at every screen size (measured with the real fonts).
3. On a tablet: thumb reach in portrait, HUD readability at arm's length.
4. Gamepad on a real pad (Linux and Windows), including hot-plug.
5. TIDE RACE: the first spawn wins 0.63 of Ace bouts; re-measure with more bouts and nudge the spawns if it holds.
6. Publish v0.11.0: APK + Windows zip + Linux tar.gz + jar, built in `review/apk` and `desktop/build/dist`.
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
- Publish v0.11.0 (APK + Windows zip + Linux tar.gz + jar) as a GitHub pre-release and push `main`? Yes is my
  recommendation. Details: night rules forbid pushes, so everything is built and committed locally; leak scan of
  the APK and jar found no private email or client folder names.
- (Rule: each open question is a single yes/no where Yes = the PM's recommendation.)

## Release
- Public repo: https://github.com/jlillywh/starship-salamis. Latest release v0.10.0 (versionCode 19).
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK (and from M6 the
  PC packages: `./gradlew :desktop:fatJar :desktop:linuxImage :desktop:windowsZip`), post a GitHub pre-release
  with them attached, link it in README. Never push the private email address or client folder names.
- No Play Store until Jason says so.
