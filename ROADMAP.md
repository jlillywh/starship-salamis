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

- **M2 feel** (af92471): explosions/particles per the bible, screen shake (player only), synthesized sound
  via SoundPool, title screen with attract duel + CPU skill picker + sound toggle, pause (button, back key,
  app switch), quit to title, saved settings, ships/shots drawn on both sides across edges, arena
  letterboxed with a rim. Proof: `./gradlew testDebugUnitTest` 55/55 green (core 36: physics 8, match 11,
  AI 6, effects 6, synth 5; game 19: session 9, menu 4, render 4, controls 2);
  `assembleDebug` OK; previews `latest.png`, `title.png`, `pause.png`.

- M2 art consistency pass (artist, bible v1.2): fixes applied (pause button into the side bar on wide
  phones, round alien hull pips, speaker icon, pips fit the bar, lopsided alien pop, caps prompt).
  Proof: 56/56 green, `assembleDebug` OK, previews refreshed (88d1c47).

- **Planets & multi-body gravity** (CEO direction 2026-12-21; df59fd0): several planets per arena with
  distinct looks (bible v1.3: sun, giant, rock, ice, lava) and dotted gravity rings; summed softened
  inverse-square gravity with a per-planet cap, wrap-aware; surface contact = crash; shots curve and are
  absorbed; `.arena` text format with validation; LONE STAR, GIANT'S WAKE, MOON FIELD; ARENA button on the
  title. CPU avoids every planet, never thrusts into one, Pilot holds fire when blocked, Ace bends shots
  around planets. Proof: `./gradlew testDebugUnitTest` 77/77 green (new: planets 11, arena file 4,
  CPU +3, session +2); `assembleDebug` OK; previews/latest.png shows GIANT'S WAKE.

## Active
- Planets art check done (bible v1.4): lava hot rim, clean ring tips, ARENA control with arrows, ice caps,
  tagline (see git log for SHA). Next art step: check MOON FIELD's smallest rock and the lava on a real phone.
- M2 leftovers: artist review of the new gallery renders (FLY! pressed, sound off, human pop, defeat).
- M1 on-device check: BLOCKED (no phone on adb; emulator can't run on this XPS: no KVM permission,
  AVD wants 16 GB RAM vs 7.8 GB). See Open CEO Questions.

## Next
0. Rename the repo folder `gravity-run` -> `starship-salamis` at a quiet moment (Chief's call; breaks open sessions).
1. M2 tuning pass on a phone (thrust, gravity, CPU difficulty per level) once a phone is available.
2. M3: more ship pairs (one per side per bible), moving moons, more arenas, best-of-3 rounds.
3. M4 release prep (CEO-gated): store listing, icon, performance pass on a mid-range phone.

## Open CEO Questions
- Are the art theme names "Sunward Patrol" (humans) and "The Murk Bloom" (aliens) OK? Details: the artist also asks whether the alien eye stays acid-green, and whether to bundle the OFL "Bangers" font for titles in M2.
- Should human and alien ships stay identical in stats? Details: M1 keeps them equal for fairness; asymmetric ships are a scope change.
- Can you connect your phone over wireless debugging for a 60 fps check? Details: only an install of the debug APK from `review/apk/`, no store or push. The emulator is not an option on this XPS (no KVM permission; needs `sudo usermod -aG kvm jason` plus a re-login, and still too little RAM for the API 37 image).

- May the title lettering's shadow be cobalt instead of ink? Details: the artist says the ink shadow nearly vanishes on the navy background; it's a palette-rule change, so it needs your OK.
- May the star's outer halo be lighter (alpha 66 -> about 40)? Details: it reads as a flat brown disc on renders; also a palette change.
- Is it OK that on 20:9 phones the inner rotate and thrust buttons overlap the arena edge? Details: about 300 px of each inner button covers the arena; moving all controls into the side bars would make them smaller.

- OK with the new working tagline "TWO SHIPS. MANY WORLDS. NO MERCY."? Details: the old "ONE STAR..." no longer fit arenas with several planets; it's one string in `strings.xml`.
- Keep the sun's wide brown outer halo, or shrink it to about 1.8x its radius? Details: the artist says it can read as solid ground, though only the bright core kills; shrinking it is a look change.

## Release
- Nothing released. No GitHub pushes, no Play Store, until Jason says so.
