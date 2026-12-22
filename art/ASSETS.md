# Starship Salamis: asset manifest

Every in-game asset must be listed here. Status: draft / done (artist) / verified (in-game screenshot checked).

| asset | file(s) | size | frames | side / theme | status |
|---|---|---|---|---|---|
| Human ship | `art/src/ship_human.svg` -> `app/src/main/res/drawable/ship_human.xml` | 64x64 viewport, 64 dp; drawn ~40-50 px | 1 | Human / Sunward Patrol | verified (M2 renders 2400x1080, 2026-12-21) |
| Alien ship | `art/src/ship_alien.svg` -> `app/src/main/res/drawable/ship_alien.xml` | 64x64 viewport, 64 dp; drawn ~40-50 px | 1 | Alien / The Murk Bloom | verified (M2 renders 2400x1080, 2026-12-21) |
| Palette | `app/src/main/res/values/art_colors.xml` | n/a | n/a | shared (both sides + world + HUD) | done |
| Human shot | code-drawn (Canvas): capsule ~6x2.5 world units, human_shot fill, ink outline, oriented along velocity | ~12x5 px | 1 | Human / Sunward Patrol | verified (title attract render) |
| Alien shot | code-drawn (Canvas): circle r~3.5 world units, alien_shot fill, alien_shot_core dot, ink outline | ~10 px | 1 | Alien / The Murk Bloom | verified (latest.png) |
| Thrust flames | code-drawn: flickering triangle behind nozzle, *_flame + *_flame_core | ~10-16 px | code-animated | per side | verified (human, latest.png); alien wisps not yet seen in a render |
| Planets: giant / rock / ice / lava | code-drawn: inked disc + clipped bands / craters / caps + cracks / plates + glowing cracks, shared top-left shadow, giant ring; planet_* colours | r 25-100 u (~30-120 px) | 1 (lava optional crack pulse) | shared world | verified for rock / ice / giant shape + shadow (arena_2/3.png); DRIFT: giant ring tip seams (round caps), lava too dark on navy (needs 1.4 hot rim), ice-cap bumps too flat |
| Gravity ring cue | code-drawn: dotted circle at pull = thrust radius, gravity_ring, 1.5 u stroke, 2 u dots / 8 u gaps | per planet | 1 | shared world | verified (arena_3.png: fainter than every star dot, under shots and planets) |
| Central star | code-drawn: concentric rings star_core / star_mid / star_glow / star_glow_outer | kill radius 40 u, glow ~72 u | 1 (optional pulse) | shared world | verified; outer halo reads muddy brown on navy (low priority, see report) |
| Starfield | code-drawn: seeded dots, starfield / starfield_bright | 1-3 px | 1 | shared world | verified |
| HUD + touch buttons | code-drawn: hud_* and button_* colours, sans-serif-condensed bold | per layout | 1 | shared UI | DRIFT: alien pips are squares (bible: round dots); human pips cross the arena rim on 20:9 |
| Human explosion | code-drawn: ink starburst pop + straight shards + chunks; explosion_human_1/_2/_3 | pop r 70 u, shards 8-16 u | code-animated ~0.9 s | Human / Sunward Patrol | shards + chunks verified at 0.15 s; starburst pop not yet captured in any render |
| Alien explosion | code-drawn: ink lumpy blob pop + round droplets + 2 rings; explosion_alien_1/_2/_3 | pop r 60 u, rings to 110 u | code-animated ~1.1 s | Alien / The Murk Bloom | DRIFT: pop is an evenly spaced 6-bump flower (bible 1.2: uneven bumps); droplets + rings verified |
| Hit sparks | code-drawn: 6-8 lines in spark + 3 bits in the shooter's shot colour; hit ship blinks | 6-10 u | code-animated 0.25 s | shared | verified (latest.png) |
| Star fizz | code-drawn: ring r 4->14 u + 4 dots, star_fizz | ~14 u | code-animated 0.3 s | shared world | spec only (not yet seen in a render) |
| Screen shake | code: world-layer offset, player hits (6 u, 0.15 s) / death (14 u, 0.4 s) only | n/a | n/a | shared | spec only (motion, not checkable in stills) |
| Edge-wrap copies | code: same sprite redrawn at opposite edge(s), full opacity | as ship | as ship | both | verified (wrap.png: clean cut both sides, rim on top, nothing in bars) |
| Title screen | code-drawn: title_text / title_shadow (sans-serif-black, ink offset shadow), tagline_text, dimmed attract duel under overlay_scrim | full screen | 1 | shared UI | verified (title.png); ink stroke/shadow nearly invisible on navy, open question |
| CPU skill picker (CADET / PILOT / ACE) | code-drawn pills: menu_button, menu_button_selected, menu_button_text, menu_button_text_selected, ink, tagline_text | ~18% x 11% screen each | 1 (2 states) | shared UI | verified |
| FLY! button | code-drawn pill: menu_button_selected fill, ink outline + offset shadow, ink text | ~26% x 15% screen | 1 (pressed state) | shared UI | verified (unpressed state only) |
| Sound toggle | code-drawn: button_fill, button_ink speaker glyph, arcs (on) / slash (off) | 48 dp | 2 states | shared UI | DRIFT: speaker box hidden under the triangle, glyph reads as a back arrow; OFF state not seen |
| Pause button | code-drawn: button_fill circle, pause_icon outline + two bars | 44 dp | 1 | shared UI | verified look; DRIFT in placement: covers the arena top-centre (alien hid under it in latest.png) |
| Pause panel (RESUME / QUIT TO TITLE / sound) | code-drawn: overlay_scrim, menu_panel, ink + tagline_text double border, menu_button* pills | ~44% x 62% screen | 1 | shared UI | verified (pause.png) |
| Result screen (VICTORY / DEFEAT) | code-drawn: win_text / lose_text headline in title style, tagline_text prompt, overlay_scrim | full screen | 1 | shared UI | DRIFT: prompt is mixed case "Tap to fly again" (bible: ALL CAPS); DEFEAT not seen |
| Letterbox bars + arena rim | code-drawn: ink bars, 2 dp hud_hull_empty rim on top of the clipped world | screen minus 16:9 arena | 1 | shared world | verified (all M2 renders) |
| Ships preview | `art/previews/ships_preview.png` | 900x640 | 1 | both | done (review image, not shipped in APK) |

Source-of-truth rule: edit the SVG and the VectorDrawable together (same path data, same hex colours).
