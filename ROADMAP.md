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
- None; v0.11.3 shipped (carried bout starts). Next items below.

## Done 2026-12-24
- **Carried bout starts** (CEO 4c47a2b4), v0.11.3: bouts after the first start where the ships were, with the
  safe-spawn check (planet clearance, 2 s no-crash coast, 2000 u from the other ship) and a 1.5 s shield when
  they start within 2800 u. CarrySpawnTest (4 tests, safety check mutation-tested); balance kept: fleet battles
  0.503, types 0.41-0.57 (the first try with a 300 u gap gave the humans 0.565, so the gap was widened).
- **App icon** v0.11.1 and **themed icon** v0.11.2 (CEO dc42da17 Q2, f8f29531).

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

## Next
1. On-device check of the 0.11.0 tablet and portrait layouts (any Android tablet; phone in portrait).
2. Title backdrop: keep the attract-mode sun outside the centred menu band (artist NICE 9).
3. On a tablet: thumb reach in portrait, HUD readability at arm's length.
4. Gamepad on a real pad (Linux and Windows), including hot-plug.
5. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap
   transparency over planets, CPU marker over the sun, moon speeds; then retune ship types and CPU levels.
6. Artist: review the side-specific blast rims built tonight (bible note "pending artist review").
7. Speed up BalanceTest (61 s + 34 s of the 180 s suite): run the whole-battle sweep on fewer, longer threads or
   cache bout results per pairing.
8. Desktop: run the Windows zip on a real Windows PC (gamepad, full screen, settings folder).
9. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call; breaks open
    sessions).
10. Art leftovers: MOON FIELD's smallest rock and the lava world checked on a real phone; review of the M2
    gallery renders (FLY! pressed, sound off, human pop, defeat).
11. Desktop window and taskbar icon from `art/store/icon_512.png` (PC build still uses the Java default).
12. On a phone: check the launcher icon at real size and in Android 13+ themed-icon mode (thinnest detail: the nose-cone cut).
13. On a phone: feel of carried bout starts (2000 u start gap, 1.5 s shield ring); retune with Jason.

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
