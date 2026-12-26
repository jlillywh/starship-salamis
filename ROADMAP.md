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
- Daytime 2026-12-25 (Chief): weapon differentiation, Large-text check, Windows zip trim, ROADMAP archive and
  ship sounds (bd14e69d) done; next the ready items below.

## Done 2026-12-25 (local commits, not pushed)
- **Chief order, polish round** (then stop until Jason plays):
  - Main ammo frames for the artist (bible 1.18): both sides firing, camera between the ships, each side's oldest
    shot at 30% and 10% opacity, 2400x1080 (`RendererTest.mainAmmoInFlightBothSidesFiringNearTheFade`, fails if a
    checked shot is off screen). Artist MUST fixed: a fading shot is drawn into one layer and faded whole
    (`saveLayerAlpha`; the PC canvas stand-in gained real layers), so SPITTLE no longer splits into "grapes"
    (`aFadingShotFadesAsOnePicture`); NICE: BLOATSEED's blunt tip softened.
  - Next 8: `scripts/full-check.sh` is the one full run (always `--continue`, app + desktop tests, lint, one
    summary line, exit 0 only when all green); docs/RELEASING.md uses it.
  - Next 6: gamepad reader behind `PadSource`; Windows XInput behind `XInputApi`, so a fake pad drives the
    XInput path in tests (decode, player 1, unplug mid-thrust lets go, re-plug without a re-probe); re-probe
    every 2 s with no pad, a lost Linux device closed and replaced.
  - Next 5: `MouseRouter` and `FrameClock` out of Main.kt, tested where a player would notice: fixed a real bug,
    Alt+Tab or minimise with the mouse held on FIRE/THRUST left it held (now cancelled on focus loss); a drag
    with no press does nothing; the loop runs at true speed with jitter, a stall can't fast-forward, a
    backwards clock is harmless, a slow frame doesn't sleep.
- **Ship sounds** (CEO bd14e69d): every ship type has its own synthesized main-ammo shot and engine loop (8 + 8,
  human mechanical, alien organic; GAME_DESIGN table); the CPU's engine is heard while it thrusts within about a
  screen, fading with distance (`Config.foeEngine*`). Phone SoundPool and PC Java Sound each run two engine
  slots. Tests: SynthTest (8 seamless engine loops, no two shots or engines alike, every shot above the cues),
  GameSessionTest (each ship plays its own shot and engine, CPU engine level by distance, across the wrap seam,
  silent when coasting or sound off), CrashSmokeTest and the PC no-audio test drive the engine slots.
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

## Next
Ready now (no device needed):
0. Main ammo: whole-battle balance (0.455) sits 0.005 above its floor: retune after Jason plays.
1. Large text: NICE: a full-brightness caption frame; the 360 dp phone question is under Open CEO Questions.
3. Split CpuPilot's shot search into `ShotSearch.kt` (bit-identical balance output) when it next grows.
7. Publish v0.11.5 (Large text, TIDE RACE start, PC card fit, ammo, ship sounds, Windows zip trim) once the CEO
   approves (see Open CEO Questions).

Needs a device or the CEO:
11. On a phone: ship size and speed-zoom feel, camera lead/lag, hint plates under thumbs, minimap over
    planets, CPU marker over the sun, moon speeds, carried starts and the shield; then retune with Jason.
    Sound: first time heard on a phone, incl. the 8 ship shots and engines and the CPU engine fade; JOLT RING's burst peaks ~4% above the explosion (SynthTest log).
12. On a tablet: the 0.11.x tablet and portrait layouts, thumb reach in portrait, HUD at arm's length.
14. Gamepad on a real pad (Linux and Windows), including hot-plug; the Windows zip on a real Windows PC (Wine
    needs root on the XPS, so there is no headless Windows check).
15. On a phone: the launcher icon at real size and in Android 13+ themed-icon mode (nose-cone cut).
16. Art leftovers: MOON FIELD's smallest rock and the lava world on a real phone; M2 gallery renders review;
    the compact phone pick cards (12 dp text sits close to the special line and the card's bottom edge).
17. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call).

### First phone and tablet session (for Jason, about 20 minutes; items 11, 12, 15)
1. Install the newest APK; check the launcher icon at home-screen size and with themed icons on.
2. Play 3 fleet battles on Pilot: does a battle last long enough to enjoy, or end too fast?
3. Fly each human ship once: do they feel different (speed, turning, their FIRE ammo)?
4. Thumbs: can you reach and hold THRUST + FIRE + turn together; do any labels hide under a thumb?
5. Camera: does the speed zoom feel smooth, or does it pump in and out?
6. Listen (sound on): each ship's shot and engine; can you hear the alien's engine before you see it?
7. Is anything too loud? (JOLT RING's blast and the explosion are the loudest.)
8. Tablet: the same in landscape and portrait; is the HUD readable at arm's length?
9. Large text (A A, title top-left): readable on the pick cards without overlaps?
10. Note the 3 things you liked least; they decide what comes next.

## Open CEO Questions
(Rule, CEO batch dc42da17, kept by bd936afb: each open question is a single yes/no where Yes = the PM's
recommendation.)
- On phones only 360 dp tall, should the pick-card text go back to the 12 dp minimum, with the ship picture
  shrinking to about 37 dp (under its usual 44 dp floor) on those phones only? Yes recommended (artist, bible
  1.17). Details: today 11.1 dp; the fix uses the 13 dp gap between ship and name first and restores the 6 dp rule.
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

## Release
- Public repo: https://github.com/jlillywh/starship-salamis. Latest release v0.11.4 (versionCode 24): APK, Windows
  zip, Linux tar.gz and jar. Older releases: `docs/ROADMAP_ARCHIVE.md`.
- Each milestone: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the debug APK (and from M6 the
  PC packages: `./gradlew :desktop:fatJar :desktop:linuxImage :desktop:windowsZip`), post a GitHub pre-release
  with them attached, link it in README. Never push the private email address or client folder names; the
  Windows zip is scanned for the address itself (its bundled Java runtime carries third-party mail-domain text).
- No Play Store until Jason says so.
