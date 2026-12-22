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
| Ships preview | `art/previews/ships_preview.png` | 900x640 | 1 | both | done (review image, not shipped in APK) |

Source-of-truth rule: edit the SVG and the VectorDrawable together (same path data, same hex colours).
