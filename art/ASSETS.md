# Starship Salamis: asset manifest

Every in-game asset must be listed here. Status: draft / done (artist) / verified (in-game screenshot checked).

| asset | file(s) | size | frames | side / theme | status |
|---|---|---|---|---|---|
| Human ship | `art/src/ship_human.svg` -> `app/src/main/res/drawable/ship_human.xml` | 64x64 viewport, 64 dp; drawn ~40-50 px | 1 | Human / Sunward Patrol | done, awaiting in-game check |
| Alien ship | `art/src/ship_alien.svg` -> `app/src/main/res/drawable/ship_alien.xml` | 64x64 viewport, 64 dp; drawn ~40-50 px | 1 | Alien / The Murk Bloom | done, awaiting in-game check |
| Palette | `app/src/main/res/values/art_colors.xml` | n/a | n/a | shared (both sides + world + HUD) | done |
| Human shot | code-drawn (Canvas): capsule ~6x2.5 world units, human_shot fill, ink outline, oriented along velocity | ~12x5 px | 1 | Human / Sunward Patrol | spec only (ART_BIBLE) |
| Alien shot | code-drawn (Canvas): circle r~3.5 world units, alien_shot fill, alien_shot_core dot, ink outline | ~10 px | 1 | Alien / The Murk Bloom | spec only (ART_BIBLE) |
| Thrust flames | code-drawn: flickering triangle behind nozzle, *_flame + *_flame_core | ~10-16 px | code-animated | per side | spec only |
| Central star | code-drawn: concentric rings star_core / star_mid / star_glow / star_glow_outer | kill radius 40 u, glow ~72 u | 1 (optional pulse) | shared world | spec only |
| Starfield | code-drawn: seeded dots, starfield / starfield_bright | 1-3 px | 1 | shared world | spec only |
| HUD + touch buttons | code-drawn: hud_* and button_* colours, sans-serif-condensed bold | per layout | 1 | shared UI | spec only |
| Human explosion | code-drawn: ink starburst pop + straight shards + chunks; explosion_human_1/_2/_3 | pop r 70 u, shards 8-16 u | code-animated ~0.9 s | Human / Sunward Patrol | spec only (ART_BIBLE Effects) |
| Alien explosion | code-drawn: ink lumpy blob pop + round droplets + 2 rings; explosion_alien_1/_2/_3 | pop r 60 u, rings to 110 u | code-animated ~1.1 s | Alien / The Murk Bloom | spec only (ART_BIBLE Effects) |
| Hit sparks | code-drawn: 6-8 lines in spark + 3 bits in the shooter's shot colour; hit ship blinks | 6-10 u | code-animated 0.25 s | shared | spec only |
| Star fizz | code-drawn: ring r 4->14 u + 4 dots, star_fizz | ~14 u | code-animated 0.3 s | shared world | spec only |
| Screen shake | code: world-layer offset, player hits (6 u, 0.15 s) / death (14 u, 0.4 s) only | n/a | n/a | shared | spec only |
| Edge-wrap copies | code: same sprite redrawn at opposite edge(s), full opacity | as ship | as ship | both | spec only |
| Title screen | code-drawn: title_text / title_shadow (sans-serif-black, ink offset shadow), tagline_text, dimmed attract duel under overlay_scrim | full screen | 1 | shared UI | spec only (ART_BIBLE Screens) |
| CPU skill picker (CADET / PILOT / ACE) | code-drawn pills: menu_button, menu_button_selected, menu_button_text, menu_button_text_selected, ink, tagline_text | ~18% x 11% screen each | 1 (2 states) | shared UI | spec only |
| FLY! button | code-drawn pill: menu_button_selected fill, ink outline + offset shadow, ink text | ~26% x 15% screen | 1 (pressed state) | shared UI | spec only |
| Sound toggle | code-drawn: button_fill, button_ink speaker glyph, arcs (on) / slash (off) | 48 dp | 2 states | shared UI | spec only |
| Pause button | code-drawn: button_fill circle, pause_icon outline + two bars | 44 dp | 1 | shared UI | spec only |
| Pause panel (RESUME / QUIT TO TITLE / sound) | code-drawn: overlay_scrim, menu_panel, ink + tagline_text double border, menu_button* pills | ~44% x 62% screen | 1 | shared UI | spec only |
| Ships preview | `art/previews/ships_preview.png` | 900x640 | 1 | both | done (review image, not shipped in APK) |

Source-of-truth rule: edit the SVG and the VectorDrawable together (same path data, same hex colours).
