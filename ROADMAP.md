# Starship Salamis roadmap

Single source of truth. Mode: **Build**. Owner: product manager (Mission Control). CEO: Jason.

## Done
- Agent definitions `.claude/agents/artist.md`, `.claude/agents/product-manager.md` (a769dcd).
- ROADMAP.md + GAME_DESIGN.md (b14f33f).
- Art bible (`art/ART_BIBLE.md`): humans "Sunward Patrol" (cream/cobalt finned rocket), aliens "The Murk Bloom"
  (violet lopsided organism, acid-green eye); ship vector drawables, palette, manifest (e423e6f).
- M1 core: Gradle 8.13 / AGP 8.13 / Kotlin 1.9.24 / JDK 17 project; softened-gravity leapfrog physics, wrap,
  star kill, shots, hits, ramming, outcome; CPU pilot (Cadet/Pilot/Ace) (4bebcba). 25 unit tests green.
- **M1 playable**: SurfaceView game loop (120 Hz fixed step), Canvas renderer per the bible, 4-button
  multi-touch controls + keyboard, HUD hull pips, win/lose/draw screen, tap to restart (ac1732b).
  Proof: `./gradlew testDebugUnitTest` 29/29 green (physics 8, match 11, AI 6, controls 2, render 2);
  `assembleDebug` OK; preview `previews/latest.png` (Robolectric render, `GR_PREVIEW=1`).

- Renamed the game to Starship Salamis (CEO order 2026-12-21): docs, art bible, display name, app id
  `com.lillywhite.starshipsalamis` (see git log).

- M1 hardening: game-loop tick (input, CPU, restart-on-tap) moved into `GameSession`, JVM-tested
  (3 tests). Proof: 32/32 green, `assembleDebug` OK (see git log).

## Active
- **M2 feel** (Chief's order 2026-12-21): explosions/particles + screen shake, procedural sound, title screen
  with CPU skill picker (Cadet/Pilot/Ace) and attract-mode duel, pause (button, back key, app switch), ships
  drawn on both sides when wrapping across an edge. Artist: effects + screens section of the bible.
- M1 on-device check: BLOCKED (no phone on adb; emulator can't run on this XPS: no KVM permission,
  AVD wants 16 GB RAM vs 7.8 GB). See Open CEO Questions.

## Next
0. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call; breaks open sessions).
1. M2 tuning pass on a phone (thrust, gravity, CPU difficulty per level) once a phone is available.
2. M3: more ship pairs (one per side per bible), arenas (binary star, moons), best-of-3 rounds.
3. M4 release prep (CEO-gated): store listing, icon, performance pass on a mid-range phone.

## Open CEO Questions
- Are the art theme names "Sunward Patrol" (humans) and "The Murk Bloom" (aliens) OK? Details: the artist also asks whether the alien eye stays acid-green, and whether to bundle the OFL "Bangers" font for titles in M2.
- Should human and alien ships stay identical in stats? Details: M1 keeps them equal for fairness; asymmetric ships are a scope change.
- Can you connect your phone over wireless debugging for a 60 fps check? Details: only an install of the debug APK from `review/apk/`, no store or push. The emulator is not an option on this XPS (no KVM permission; needs `sudo usermod -aG kvm jason` plus a re-login, and still too little RAM for the API 37 image).

## Release
- Nothing released. No GitHub pushes, no Play Store, until Jason says so.
