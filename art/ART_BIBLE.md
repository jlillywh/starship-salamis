# Starship Salamis: art bible

Version 1.4 (2026-12-21) · Owner: artist · Status: draft, pending Jason's review.
Changelog: 1.4 (in-game planet check): giant ring sizes stated as semi-axes, butt-capped ring halves,
lava hot rim, deeper ice-cap bumps, ARENA pill on the title, tagline no longer says ONE STAR.
1.3 adds Planets (look ids sun / giant / rock / ice / lava) and the gravity ring cue.
1.2 adds the letterbox/arena rule (PM decision, artist agrees), tightens the alien pop
shape and the alien HUD pip shape after the M2 render check. 1.1 adds Effects and Screens (M2).
1.0 first bible + ships.
Colour values live in `app/src/main/res/values/art_colors.xml` (the code reads these; keep both in sync).

## Style in 5 lines
1. Pulp space-serial comic book (1930s-50s feel): bold dark ink outlines on every shape, flat bright fills.
2. Top-down view, ships drawn nose-right (+x), centred, inside a radius-28 circle of a 64x64 canvas.
3. Big simple shapes: each ship must read at 40-50 px on a phone. Max ~8 shapes per ship, no tiny details.
4. Humans = light, clean, symmetric, hard-edged. Aliens = mid-dark, organic, lopsided, soft-edged.
5. Deep navy space, crisp starfield, a hot comic-book star and/or big inked planets. Everything is original.

## Side A, HUMANS: theme "Sunward Patrol"
- **Personality:** plucky, polished, optimistic; a cream rocket with a cobalt racing trim.
- **Shape language:** straight lines, symmetric about the long axis, pointed nose, swept fins,
  porthole. Triangles + capsule. Mirror-symmetric always.
- **Silhouette rule:** long and narrow (length about 1.7x width), pointed front, two sharp fins at back.
  Never round or blobby.
- **Palette:**
  | name | hex | use |
  |---|---|---|
  | human_hull | #F4ECD8 | main hull (high value: the lightest object on screen besides the star) |
  | human_accent | #2F5BE0 | nose cone, fins, stripe, porthole ring |
  | human_window | #BFE6FF | porthole glass |
  | human_dark | #3B4160 | nozzle, metal parts |
  | human_shot | #8FE3FF | shot |
  | human_flame / _core | #FF9A2E / #FFF1B8 | thrust flame |
- **Shading/halftone:** none in M1 (flat). Later: one hard-edged shadow band on the bottom (-y side
  after rotation is fine; do not rotate lighting), or a 45-degree halftone dot pattern in human_dark at
  25% only on 192 px+ art (title screen), never on in-game sprites.

## Side B, ALIENS: theme "The Murk Bloom"
- **Personality:** strange, hungry, alive; a floating violet organism that stares at you.
- **Shape language:** curves only, no straight edges, deliberately asymmetric: one big pod up,
  one small pod down, three uneven trailing tendrils, one huge eye at the front.
- **Silhouette rule:** roughly round body with bumps and a ragged trailing edge. Never pointed,
  never symmetric, never fins.
- **Palette:**
  | name | hex | use |
  |---|---|---|
  | alien_hull | #9A36B8 | body, middle tendril (mid value) |
  | alien_dark | #5E1F78 | pods, outer tendrils, spot |
  | alien_accent | #C6F03A | iris, pod glow dots (acid) |
  | alien_eye | #F2FFD6 | eye white |
  | alien_shot / _core | #C6F03A / #5E1F78 | shot |
  | alien_flame / _core | #FF6FD8 / #FFD6F4 | thrust "bio-glow" wisps |
- **Shading/halftone:** flat in M1. Later: soft round spots in alien_dark (never stripes),
  dot halftone allowed only on 192 px+ art.

## Telling the sides apart (colour-blind safe)
- **Value:** human is light (cream), alien is mid-dark (violet); they separate in grayscale.
- **Hue:** human = warm cream + blue; alien = purple + acid yellow-green. No red-vs-green coding anywhere.
- **Shape:** straight/pointed/symmetric vs round/lumpy/asymmetric. Silhouettes alone identify them.
- **Shots:** human = cyan elongated capsule (oriented along velocity); alien = acid round blob with a dark
  core. Shape differs as well as colour.
- **HUD:** human info on the LEFT in hud_human blue; alien info on the RIGHT in hud_alien acid.
- Check every new asset in grayscale and as a black silhouette (see `art/previews/ships_preview.png`).

## Line weight
- Ink #15101F, stroke 2.5 units on the 64-unit ship canvas (about 1.9 px at 48 px), round joins and caps.
- Every filled shape gets the ink stroke, including eyes and windows. Effects (flames, glow) do not.
- Shots: 1.5-2 px ink outline at game size. HUD buttons: 3 dp ink-cream outline (button_ink).

## Shared world palette
| name | hex | use |
|---|---|---|
| space_bg | #0B0E26 | background fill |
| space_nebula | #1A1A44 | optional large soft blobs, very low contrast |
| starfield / starfield_bright | #CFD8FF / #FFFFFF | 1-3 px dots, 150-250 on screen, a few bright 3 px |
| star_core | #FFF4D0 | central star disc |
| star_mid | #FFE08A | inner ring |
| star_glow | #FFB238 | glow ring |
| star_glow_outer | #66FF7A1A | outer halo (translucent) |
| star_kill_ring | #80FF7A1A | optional thin ring at kill radius 40 |
| ink | #15101F | all outlines |
- **Star look:** concentric hard-edged rings (core, mid, glow, outer halo), comic style, no smooth
  gradient required (Canvas radial gradient is acceptable for the outer halo only). Core radius =
  kill radius (40 world units); glow rings out to ~1.8x. Optional slow pulse of the halo (+-5%).
- **Starfield:** static, random seeded; no stars drawn over the star's glow.

## Planets (world objects, all code-drawn with plain Canvas)
Planets are scenery that can kill: they must never read as a ship or a shot. No cream/cobalt, no
violet/acid as a dominant colour; every planet is an inked disc with NO eye, NO fins, NO glow wisps.
Radius r = 25-100 u (about 30-120 px on a phone). Details are seeded per planet so they never flicker.
- **Light:** one light for the whole arena, from the TOP-LEFT (direction (-1,-1)). Every planet except
  `sun` gets the same shadow: clip to the disc, fill (disc minus a circle of radius 1.05r centred at
  (-0.25r, -0.25r) from the planet centre) with `ink` at 35% alpha. Hard edge, no gradient.
- **Outline:** `ink` stroke = clamp(0.06r, 2.5, 4) u, round joins, drawn LAST over all details.
- **Draw order:** stars, gravity rings, planets (with giant ring back half under the disc), shots, ships.
  The surface (crash) is the disc only; the giant's ring is decoration and never collides.
- **Edges:** keep planets fully inside the arena in layout files; if one ever crosses an edge, it follows
  the ship wrap rule (identical copy at the opposite edge).

| look id | personality | palette (hex) |
|---|---|---|
| `sun` | the hot heart of the arena | existing star_core / star_mid / star_glow / star_glow_outer; no shadow, no outline change |
| `giant` | slow, heavy, majestic | planet_giant_1 #D9925A ochre base, _2 #A8583C rust bands, _3 #EBC58F sand bands, ring #8FA3A8 slate |
| `rock` | small, battered, stubborn | planet_rock_1 #9C948A grey base, _2 #6E675F crater floors, _3 #C9C2B6 crater rims |
| `ice` | pale, cold, fragile | planet_ice_1 #D6E6E2 frost base, _2 #9DBAB8 cracks, _3 #F7FBFA polar caps |
| `lava` | dark, angry, hot inside | planet_lava_1 #4A2C2C crust, _2 #2E1C1E dark plates, _3 #F2603A glowing cracks |

- **`sun`:** unchanged (see Shared world palette). Kill radius = r; glow rings to ~1.8r.
- **`giant`:** disc in _1. 5 horizontal bands clipped to the disc, tilted -15 degrees with the ring:
  alternate _2 and _3, band heights 0.12-0.22r, uneven spacing (seeded) so it never looks like a flag.
  Ring: ellipse with SEMI-axes 1.6r x 0.42r (full size 3.2r x 0.84r), tilted -15 degrees, stroke 0.14r
  in planet_giant_ring with a 1.5 u ink edge each side. Draw the upper half before the disc and the
  lower half after it (it passes in front). Both halves use BUTT caps (round caps leave an ink seam
  across the band at the two tips); the front half's slate stroke sweeps 2 degrees past each end.
  r < 50: 3 bands. The ring is the giant's signature; always draw it.
- **`rock`:** disc in _1. Craters = 3 + floor(r / 20) circles, radius 0.12-0.28r (min 4 u), never
  overlapping the centre of each other: each crater = _3 rim circle, then a _2 floor circle offset 15%
  of its radius toward the light (lit rim shows lower-right). Craters may hang off the edge (clipped).
- **`ice`:** disc in _1. Two polar caps (_3): the disc clipped above y = -0.6r and below y = +0.7r, with
  a wavy lower/upper edge (3 bumps, amplitude 0.12r so they read at r 30). Cracks: 3 + floor(r / 30) jagged polylines in _2 (3-4
  segments each, stroke max(1.5, 0.03r) u, straight segments, sharp angles) across the middle band.
- **`lava`:** disc in _1. 3-5 irregular _2 plates (5-7 sided polygons, 0.3-0.5r). Glowing cracks in _3:
  4 + floor(r / 25) jagged polylines, stroke max(2, 0.045r) u, drawn in the gaps between plates.
  Optional slow crack pulse (alpha 75-100%, 1.5 s). Cracks get no ink; the disc outline does.
  Hot rim (lava only, because its crust is barely above navy in value): after the shadow and before
  the ink outline, stroke a circle of radius r - 0.5 x outline in lava_3 at 55% alpha, width
  max(2, 0.05r) u, so the outline reads as hot-edged and the disc never melts into space. Lava's
  shadow uses ink at 20% (not 35%) so the lower-right still shows crust.
- **Grayscale check:** sun = white, ice = very light, giant / rock = mid, lava = dark with bright
  lines. Every planet sits well above space_bg in value. Planets are big round inked discs with
  surface texture; ships are small; shots are tiny: size alone separates them.

**Gravity ring cue** (`gravity_ring` #40CFD8FF, starfield blue at 25% alpha): one thin DOTTED circle
per planet at the radius where its pull equals a ship's thrust (code computes it). Round dots, 2 u
long with 8 u gaps (DashPathEffect + round cap), stroke 1.5 u. No fill, no label, no animation, not
drawn for rings smaller than 1.15r. Drawn under planets, shots and ships; it may overlap other rings
and fade under the letterbox clip like everything else. It is a hint, never a wall: it must stay
fainter than the dimmest starfield dot cluster and never compete with shots.

## HUD and typography
| name | hex | use |
|---|---|---|
| hud_text | #F4ECD8 | general text |
| hud_human / hud_alien | #8FC4FF / #C6F03A | per-side hull pips and labels |
| hud_hull_empty | #3B4160 | lost hull pips |
| button_fill / _pressed | #B31E2448 / #E62F5BE0 | touch buttons (translucent) |
| button_ink | #F4ECD8 | button outlines and icons |
| overlay_scrim | #B30B0E26 | win/lose overlay |
| win_text / lose_text | #FFE08A / #FF6FD8 | result headline |
- **HUD font:** `sans-serif-condensed` bold (Roboto Condensed, ships with Android), ALL CAPS, letter
  spacing +0.05. Hull shown as 5 pips (human: squares; alien: ROUND dots, required, so the sides
  differ in shape as well as colour). Pips must fit inside the letterbox bar where there is one
  (shrink the pip or the gap), never crossing the arena rim.
- **Titles / win-lose:** "Bangers" (SIL OFL, Google Fonts) for the pulp comic headline; fall back to
  `sans-serif-condensed` bold italic if the font is not bundled. Headline gets a 3 dp ink outline.
- **Buttons:** circles, 3 dp outline, simple glyphs (rotate arrows, flame, starburst), no text.

## Effects (M2, all code-drawn with Canvas circles, lines and polygons)
Sizes are in world units (u); the world is 1600x900. Particles get NO ink outline (bible rule: effects
are un-inked) except the big explosion "pop" disc. Fade = alpha 255 -> 0 over the particle's life.

| name | hex | use |
|---|---|---|
| explosion_human_1 / _2 / _3 | #FFF1B8 / #FF9A2E / #B8401A | cream flash, hot orange shards, burnt-rust embers |
| explosion_alien_1 / _2 / _3 | #C6F03A / #FF6FD8 / #5E1F78 | acid droplets, pink bio-glow, violet goo rings |
| spark | #FFFBE8 | hit sparks (both sides) |
| star_fizz | #CCFFE08A | shot absorbed by the star (translucent) |

- **Human explosion "comic KA-BOOM" (straight, hard, hot):** frame 0: an ink-outlined spiky starburst
  (10-12 points, outer r 70 u, inner r 38 u) in explosion_human_1, 0.12 s. Then 18-24 straight shards:
  thin triangles/lines 8-16 u long, oriented along their velocity, speeds 150-400 u/s, life 0.5-0.9 s,
  colour fades _1 -> _2 -> _3 over life. 3-5 hull "chunks" (small cream/cobalt quads, spinning).
- **Alien explosion "bio-burst" (round, wobbly, wet):** frame 0: an ink-outlined lumpy blob (circle with
  5-7 UNEVEN bumps, r 60 u; bump sizes and spacing must vary so it never reads as a symmetric flower or
  star, e.g. r = 0.82 + 0.12 cos(5a) + 0.06 cos(3a + 1.1)) in explosion_alien_2, 0.12 s. Then 16-20 ROUND droplets (r 3-7 u, no streaks) at
  100-300 u/s, life 0.6-1.1 s, mixed _1 acid and _2 pink, plus 2 expanding rings (stroke 4 u) in _3
  violet growing to r 110 u. Never straight shards, never orange.
- **Grayscale rule:** human burst reads as LIGHT and spiky (cream/orange are high value); alien burst
  reads as a bright-dot speckle inside DARK rings. Shape (shards vs droplets/rings) carries it alone.
- **Particle motion:** no gravity on particles (keeps them readable); they inherit 50% of the
  ship's velocity, then slow by 2%/frame. They wrap like everything else. Cap 200 live particles.
- **Hit sparks:** on a hit, 6-8 spark lines (length 6-10 u, stroke 2 u) radiating from the impact
  point, life 0.25 s, plus 3 droplets/shards in the shooter's shot colour. The hit ship blinks
  (alpha 40%) twice in 0.2 s. Same spark for both sides: the shot colour tells who hit.
- **Star fizz (shot absorbed):** where the shot meets the kill radius: a short ring (r 4 -> 14 u,
  stroke 2 u) in star_fizz plus 4 tiny star_fizz dots drifting outward, 0.3 s. Small and quiet.
- **Screen shake:** only when the PLAYER (human) is hit or dies. Hit: 6 u amplitude, 0.15 s;
  death: 14 u, 0.4 s; random offset, linear decay. Translate the world layer only, never the HUD or
  buttons. Alien hits/deaths do not shake. Honour a future "reduce motion" setting (amplitude 0).
- **Wrap rule (ships drawn twice):** when a ship's sprite circle (1.35 x hit radius) crosses an
  arena edge, draw the SAME sprite again at the opposite edge (x +- 1600 and/or y +- 900; corners up
  to 4 copies). Same rotation, same flame, same blink, full opacity: no fade, no ghosting, no outline
  change. Shots and particles near an edge follow the same rule.
- **Letterbox and arena rim (screens wider than 16:9, e.g. 20:9 phones):** the 16:9 arena is centred and
  scaled to the screen height; the side bars are filled flat `ink` (#15101F), no stars, no art. The
  arena gets a 2 dp rim in `hud_hull_empty` (#3B4160), drawn AFTER the world so it sits on top of any
  ship crossing it. The world layer (stars, star, ships, shots, particles, wrap copies) is clipped to
  the arena: a ship crossing an edge shows cut cleanly in half on both sides, never spilling into a
  bar. HUD labels, pips and touch buttons are screen-space and may sit over the bars and the rim.
  Screen shake moves the world inside the clip; the rim and bars never move.

## Screens (M2, Canvas shapes + system fonts only)
| name | hex | use |
|---|---|---|
| title_text | #FFE08A | STARSHIP SALAMIS lettering |
| title_shadow | #15101F | ink offset shadow + outline of the title |
| tagline_text | #F4ECD8 | tagline, small labels |
| menu_panel | #E61E2448 | pause panel / picker backing (translucent navy) |
| menu_button | #1E2448 | unselected button fill |
| menu_button_selected | #FFE08A | selected button fill (and the FLY! button) |
| menu_button_text / _selected | #F4ECD8 / #15101F | label on unselected / selected button |
| pause_icon | #CCF4ECD8 | pause glyph during play |

- **Fonts:** title = `sans-serif-black` (fallback `sans-serif-condensed` bold), ALL CAPS, italic skew
  -0.2 (Paint.textSkewX). Everything else = `sans-serif-condensed` bold, ALL CAPS, spacing +0.05.
  Bangers stays optional for later; do not block M2 on bundling it.
- **Title screen layout (landscape):**
  - Behind: an attract-mode CPU vs CPU duel (normal renderer), then a full-screen overlay_scrim
    (#B30B0E26) to dim it. No HUD or touch buttons in attract mode.
  - "STARSHIP SALAMIS" centred at 18-24% of height, text size ~11% of screen height (two lines
    allowed on narrow screens). Draw order: shadow copy in title_shadow offset (+6 dp, +6 dp), then
    the text stroked 6 dp in title_shadow (round join), then filled title_text on top.
  - Tagline under it, 4% of height, tagline_text: "TWO SHIPS. MANY WORLDS. NO MERCY." (working copy; arenas
    now have several planets, so the old "ONE STAR" line is out).
  - Skill picker row at ~55% height: label "CPU SKILL" (tagline style), then three pill buttons
    CADET / PILOT / ACE side by side, each ~18% screen width x 11% height, corner radius = half height.
    Unselected: menu_button fill, 3 dp tagline_text outline, menu_button_text label.
    Selected: menu_button_selected fill, 4 dp ink outline, ink offset shadow (+4 dp) under the pill,
    menu_button_text_selected label. Selection must read without colour (fill vs outline + shadow).
    Default PILOT.
  - ARENA picker (1.4): one pill under the skill row, ~40% width x 10% height, unselected-pill style
    (menu_button fill, 3 dp tagline_text outline). Label = arena name only, e.g. "LONE STAR", with a
    small filled triangle (14 dp, tagline_text) inset 28 dp from each end pointing outward, so it reads
    as "tap to cycle" and not as a fourth skill option. Keep >= 4% of height clear above and below it.
  - FLY! button centred at ~78% height, ~26% width x 15% height, pill: menu_button_selected fill,
    5 dp ink outline, +6 dp ink offset shadow, "FLY!" in title font, ink colour. Pressed: drop the
    shadow and shift the button +4 dp (it "presses into" the page).
  - Sound toggle: 48 dp circle, top-right, 16 dp margin, button_fill + 3 dp button_ink outline;
    glyph = speaker (small square + triangle) in button_ink; ON adds two arcs, OFF adds a diagonal
    slash (4 dp, button_ink). Min touch target 48 dp everywhere.
- **Pause button (during play):** top centre, 16 dp from top, 44 dp circle, button_fill + 2 dp
  pause_icon outline, two vertical bars (6 x 18 dp, 6 dp gap) in pause_icon. Hidden on the result screen.
- **Pause panel:** game frozen, overlay_scrim over everything, centred panel ~44% width x 62% height,
  menu_panel fill, 4 dp ink outline + 4 dp tagline_text inner outline (double comic border), corner
  radius 16 dp. "PAUSED" header in the title style (smaller, ~8% height). Two stacked pill buttons:
  RESUME (styled as selected, first) and QUIT TO TITLE (unselected style), plus the same sound toggle
  in the panel's top-right corner. Back key = RESUME.
- **Result screen:** win_text / lose_text headline in the title style; the prompt under it ("TAP TO FLY
  AGAIN") follows the ALL CAPS rule like every other label.
- **Transitions:** none required; at most a 0.2 s scrim fade. No sliding panels.

## Do / don't
- DO keep every ship inside the r=28 circle, nose +x, centred at (32,32).
- DO use only the hex values above; add a colour here first, then to art_colors.xml.
- DO test at 48 px, in grayscale and as silhouette before shipping an asset.
- DON'T use gradients or filters in VectorDrawables (minSdk 24: path/group/fill/stroke only).
- DON'T give aliens straight edges or fins, or humans blobs or eyes.
- DON'T use red vs green to separate anything.
- DON'T copy or trace any existing ship, logo, character or name (Flash Gordon or any other property);
  no lightning-bolt emblems, no existing insignia. Era feel only.
- DON'T add a third theme; new ships extend Sunward Patrol or The Murk Bloom.
- DON'T give alien effects orange or straight shards, or human effects round goo/rings; effects follow the side.
- DON'T shake the HUD or buttons, and never shake on the alien's hits.
