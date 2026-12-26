# Starship Salamis: art bible

Version 1.18 (2026-12-25) · Owner: artist · Status: draft, pending Jason's review.
Changelog: 1.18 (artist's check of the four ammo_flight_<type>.png frames): shapes, sides and palette pass;
SPITTLE must fade as one silhouette (seams); the human fade and the human FUSE SHELL are still unseen. No new colours.
1.17 (artist's check of c84e31e Large text and 5b65233 ammo renders): Large text passes (check line
under its spec); SLIVER now inks UNDER the fill (ink first, 3 u wide, then the cyan kite) because the 1.16 order
left a ~10 x 2 px cyan speck; BLOATSEED outline is a smooth curve with a softer lobe (0.12) because the 16-point
polygon grew a point; the FIRE hint names the ship's ammo. No new colours.
1.16 adds "Main ammunition per ship type" (CEO bd936afb Q5): six new FIRE ammo looks
(SLIVER / PATROL BOLT / RIVET, SPITTLE / BILE PELLET / BLOATSEED; FUSE SHELL kept for LANCER / BLINKER). No new colours.
1.15 adds the "Large text" accessibility option spec (HUD and typography): one 1.25 step,
what scales and what does not, fit order, gaps, the pause-panel toggle and F1 checkbox, PM test list. No new colours.
1.14 (re-check of commit 2406573 renders) marks the spawn shield (octagon / lumpy ring) and the
reworked blast rims as BUILT and verified; adds the title-framing rule that a vertical slide must never park
the warm disc behind the title lettering. No new colours.
1.13 (night review of v0.11.3 renders) resolves the fuse-shell blast rims (kept, with
three small fixes and the rim numbers corrected to as-built), adds "Spawn shield" (CEO 4c47a2b4; the plain
ring must get a side shape) and the title-framing rule (sun's warm disc clear of the menu block); tagline
copy updated to the shipped "TWO FLEETS..." line. No new colours.
1.12 (CEO f8f29531, both approved) adds the dedicated line-art themed (monochrome) icon layer
and records "planet without a ring, the slingshot swoosh replaces it (icon only)" as a CEO decision. No new colours.
1.11 adds "App icon" (launcher adaptive icon, legacy mipmaps, Play Store 512 icon; CEO-approved
original icon). No new colours. 1.10 (large-screen pass on 0.11.0 tablet, portrait and desktop renders) adds "Large screens":
the one-unit rule, minimap / HUD clearance on narrow screens, COUNTER! ribbon anchoring, two-line role text
in cards, marker vs hint-plate clearance, ink stroke on HUD clip text, desktop key bar fit. No new colours.
1.9 (HUD re-check on v0.9.5 renders) records the shipped 0.9.4/0.9.5 HUD: corner padding 0.05 H,
minimap top-left and semi-transparent, sprites 1.8 x hit radius, speed zoom, FIRE hint plate, fuse shell and
blast look, result-screen roster/tally positions; adds the layout rules "no HUD text under the minimap" and
"edge markers stay readable over hint plates". No new colours.
1.8 (HUD pass after FLEET BATTLES) adds "HUD and fleet screens": in-flight HUD (name labels,
per-type hull pips, special icon + ammo, energy bars, edge markers, minimap), FIRE / SPECIAL buttons, fleet
pick cards (selected / benched / LOST), bout and match result screens, all as shipped in 0.9.x; pick-card
sprite size relaxed to the shipped card (>= 44 dp); dud-press button shake allowed. No new colours.
1.7 (FLEET BATTLES) adds Fleet ship types: 4 ship types per side (Dart / Courser / Lancer / Bulwark,
Sporeling / Leechmaw / Blinker / Wailbell), silhouette rules per type, no new colours.
1.6 (M3 in-game check): spore-gob lumps deepened to read at 11 px, beam ink edge allowed,
larva drawn head-on-top with no pointed exhaust, gum blobs inked and kept off the eye/porthole, pick screen
rules updated to the shipped layout (wide alien banner, top-right COUNTER! badge, win/lose text colours).
1.5 adds Weapons (M3): 8 weapon icons, per-weapon effects, gummed-ship look,
pick-screen cards, tuned weapon colours. 1.4 (in-game planet check): giant ring sizes stated as semi-axes, butt-capped ring halves,
lava hot rim, deeper ice-cap bumps, ARENA pill on the title, tagline no longer says ONE STAR.
1.3 adds Planets (look ids sun / giant / rock / ice / lava) and the gravity ring cue.
1.2 adds the letterbox/arena rule (PM decision, artist agrees), tightens the alien pop
shape and the alien HUD pip shape after the M2 render check. 1.1 adds Effects and Screens (M2).
1.0 first bible + ships.
Colour values live in `app/src/main/res/values/art_colors.xml` (the code reads these; keep both in sync).

## Style in 5 lines
1. Pulp space-serial comic book (1930s-50s feel): bold dark ink outlines on every shape, flat bright fills.
2. Top-down view, ships drawn nose-right (+x), centred, inside a radius-28 circle of a 64x64 canvas.
3. Big simple shapes: each ship must read at 40-50 px on a phone. Max ~10 shapes per ship (12 is the ceiling), no tiny details.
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
  core (the Courser / Leechmaw reference shots; per-type ammo in "Main ammunition per ship type", 1.16). Shape differs as well as colour.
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
| star_glow_outer | #40FF7A1A | outer halo (translucent; lightened from #66 with CEO OK 2026-12-22, size kept) |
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
  spacing +0.05. Hull shown as one pip per hull point of the ship TYPE (5-7 since 1.7; human: squares;
  alien: ROUND dots, required, so the sides differ in shape as well as colour). Pips must fit inside the letterbox bar where there is one
  (shrink the pip or the gap), never crossing the arena rim.
- **Titles / win-lose:** "Bangers" (SIL OFL, Google Fonts) for the pulp comic headline; fall back to
  `sans-serif-condensed` bold italic if the font is not bundled. Headline gets a 3 dp ink outline.
- **Buttons:** circles, 3 dp outline, simple glyphs (rotate arrows, flame, starburst), no text.
- **Large text (1.15, accessibility option; BUILT 2026-12-25 by the PM, pending the artist's check).**
  As built: the toggle also sits on the title screen, top-left (CEO bd936afb Q4), caption below FLY!;
  it is ON at first start when Android's font scale is >= 1.3. Pick cards at Large
  stack their rows from the bottom by the text's own size (sprite gives way, 44 dp floor, never above its
  Normal size); landscape cards widen into their gaps (0.205 -> 0.224 of the width) so "STRONG vs
  SPORELING" fits; compact phone cards also get a slimmer alien banner (0.19 -> 0.17 H) and LAUNCH! sits
  0.01 H lower; portrait cards may grow to 1.4 x their shape height. The text-fit test passes at 1.25 on all eight sizes, so the portrait-HUD 1.15 fallback is not
  built. Normal frames are unchanged.
  **Artist's check 2026-12-25 (c84e31e renders, all 8 sizes x 5 screens, Normal vs Large): PASS.** What scales
  does (HUD names, pips, clip, marker labels, hint plates, CPU SKILL, pick headers / banner / card text, result tally
  and TAP prompt); what must not doesn't (buttons, minimap, energy-bar width, pause button, title lettering, tagline,
  pill labels, PAUSED, headlines; the pause panel does not reflow). "A A" OFF = SOUND style, ON = cream fill, ink
  glyph, thick ink rim and offset shadow: reads without colour. Captions sit below FLY! and between PAUSED and RESUME
  (10-11 px = ~3.5 dp each side on phones: tight but clear). Portrait Large cards keep 17 px (5.7 dp) inside the
  inner rule for the widest line (STRONG vs SPORELING / LEECHMAW): at the 6 dp limit, keep it so. Minor: the pause
  caption renders at ~78% alpha in every gallery frame (shot mid-fade); render one frame at full alpha.
  Known limit, 360 dp-tall phones at Normal (previews/pick.png): card text 11.1 dp, the WEAK line only 14 px
  (4.7 dp) above the inner rule and the role line 13 px (4.3 dp) above the special line, while ~38 px (13 dp) of
  air sits between the sprite and the name. Artist's recommendation (to Jason): 12 dp text with the sprite down to
  ~37 dp on those phones only, taking the sprite-to-name air first, and restore the 6 dp inner-rule gap. Pending
  Jason; until he answers, 44 dp stays the floor.
  Spec: One setting, OFF by default, saved with
  SOUND (phone) / in DesktopSettings (PC); applies at once, no restart. NO new colours, fonts or art.
  - **One step: L = 1.25** (Normal = 1.0). Why one: every text size is a fraction of its own box, so each
    step means bigger boxes and a full text-fit matrix; 1.25 is what the tight layouts can take without a
    redesign (two portrait HUD corner blocks at 1.25 still keep >= 0.04 U apart; at 1.4 the widest pair,
    e.g. BULWARK vs SPORELING, does not fit 1080 px wide). It lifts the 12 dp label floor (Large screens)
    to 15 dp and the HUD name from ~17 to ~21 dp. L multiplies AFTER the one-unit rule (U), so tablets
    and desktop get the same 1.25 in dp.
  - **Scales x L (text, plus whatever the code already derives from that text's size):**
    HUD corner blocks: ship TYPE name, hull pips, special icon (1.7 x text) and clip "xN" (0.8 x text),
    RECHARGING label; the energy bars keep their width and thickness but move down to stay under the
    pips (same gap as now), so HUD_BOTTOM grows (~0.20 U -> ~0.23 U) and the pause button follows it.
    The RECHARGING clearance before the minimap grows with it (0.17 U -> 0.17 L U).
    Edge-marker labels (CPU 14 -> 18 dp, planets 11 -> 14 dp; the arrowheads stay).
    Hint plates (text and plate padding). Pick screen: both header labels, alien banner name / role /
    SPECIAL / FLEET n/4, card name, role lines, special line, STRONG / WEAK lines, COUNTER! ribbon.
    Result screens: roster tally and the TAP prompt. Title: the CPU SKILL label. Desktop key-hint bar.
  - **Does NOT scale:** ship art and every world object; FIRE / SPECIAL / THRUST / turn buttons (size and
    place: thumbs learn them, and markers and plates are already routed round them); the words drawn ON a
    button (RECHARGING / EMPTY plates: tied to the button's size, and the state also shows without text as
    the orange ring, dimmed glyph and dud shake); minimap (a map, sized from U); pause button (44 dp),
    sound toggle and the new toggle (48 dp); marker arrowheads; LOST stamp; effects. Display type is
    already big and stays: title lettering, tagline (flavour copy, and at 1.25 it would overflow a portrait
    phone), skill / ARENA / FLY! / LAUNCH! / RESUME / QUIT pill labels, PAUSED, result headlines. So the
    pause panel itself does not reflow when its own toggle is tapped.
  - **Fit, in this order, never by shrinking text below L:** (1) wrap at the defined break points only:
    " · " in hint plates and the result tally, spaces in role lines (cards reserve TWO role lines at
    Large too; a third line is a fit failure); (2) on pick cards, use the slack between the role and
    special lines, then let the sprite give way down to the 44 dp floor (ship art never GROWS; this is
    the one place it may shrink), then grow the cards into the gap above LAUNCH! (LAUNCH! stays >= 48 dp
    tall, its shadow >= 8 dp below the cards); (3) the portrait HUD only: if the two corner blocks come
    within 0.04 U, use the largest L that fits for the HUD blocks, but never under 1.15. Never clip or
    ellipsize.
  - **Gaps that must still hold at Large:** text >= 6 dp from every flight button and the pause button;
    hint plates >= 8 dp inside the screen edges and >= 6 dp from buttons and markers; player and alien
    HUD blocks >= 0.04 U apart, and the minimap >= 0.04 U from the alien block (else the 1.10 "under the
    player's block" placement); no HUD text under the minimap (1.9); pause button top >= 8 dp under the
    alien HUD block bottom; marker labels >= 6 dp clear of plates, buttons, pause and minimap (1.10);
    pick-card text >= 6 dp inside the card's inner rule, COUNTER! anchoring rules unchanged; roster sprites
    >= 2 dp above the tally caps, TAP prompt >= 8 dp below the tally; pips still inside any letterbox bar.
  - **The control (phone pause panel, and title screen if Jason agrees):** a 48 dp circle in the panel's
    top-LEFT corner, 16 dp margins, mirroring SOUND top-right (the panel has no room for a third pill).
    Glyph: two capital A's in condensed bold, button_ink, a small one (0.5 r) then a big one (0.85 r),
    baselines aligned, centred as a pair. OFF = SOUND's style (button_fill, 3 dp button_ink outline).
    ON = the selected-pill rule: menu_button_selected fill, ink glyph, 4 dp ink outline, +4 dp ink offset
    shadow (reads without colour). Label text: on each tap, "LARGE TEXT: ON" / "LARGE TEXT: OFF" in the
    tagline style (0.04 H x L) on an ink plate, centred between the PAUSED baseline and the RESUME top,
    1.5 s, fading over the last 0.3 s, no motion. The same circle works with the mouse on PC.
  - **PC F1 dialog:** a JCheckBox "Large text (bigger HUD, card and menu labels)" directly under "Reduce
    motion (no screen shake)", applied live.
  - **PM test list (text-fit, Normal AND Large):** phone 2400x1080 landscape, 1080x2400 portrait, a 7 inch
    (density 1.5) and a 10-12 inch (density 2) tablet in both orientations, desktop 1280x720 and a narrow
    portrait window. States: every human x alien name pair (widest names), double-digit clip, fire_locked
    (RECHARGING), EMPTY, hint plates up with markers near them and near the pause button, pick screen with
    COUNTER! on the right-most card, LOST and benched cards, bout and match results with a full roster and
    the longest headline, pause panel in both toggle states with the caption showing. Assert: no text
    clipped or truncated, every gap above holds (extend the existing overflow / checkFit checks), Large
    sizes = 1.25 x Normal within 0.5 dp (portrait HUD >= 1.15), Normal frames unchanged from today
    (pixel-compare), TitleFramingTest unchanged (the title block does not scale). Add *_large gallery
    frames and one contact sheet for the artist's check.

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
- **Wrap rule (ships drawn twice):** when a ship's sprite circle (1.8 x hit radius since v0.9.5, was 1.35) crosses an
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
| title_shadow | #2F5BE0 | cobalt offset shadow of the title (CEO OK 2026-12-22; the outline stays ink #15101F) |
| tagline_text | #F4ECD8 | tagline, small labels |
| menu_panel | #E61E2448 | pause panel / picker backing (translucent navy) |
| menu_button | #1E2448 | unselected button fill |
| menu_button_selected | #FFE08A | selected button fill (and the FLY! button) |
| menu_button_text / _selected | #F4ECD8 / #15101F | label on unselected / selected button |
| pause_icon | #CCF4ECD8 | pause glyph during play |

- **Fonts:** title = `sans-serif-black` (fallback `sans-serif-condensed` bold), ALL CAPS, italic skew
  -0.2 (Paint.textSkewX). Everything else = `sans-serif-condensed` bold, ALL CAPS, spacing +0.05.
  Bangers is now bundled (CEO OK 2026-12-22): `app/src/main/assets/fonts/Bangers-Regular.ttf` with its
  SIL OFL licence beside it (`OFL-Bangers.txt`, also in `art/fonts/`); used for every display headline.
- **Title screen layout (landscape):**
  - Behind: an attract-mode CPU vs CPU duel (normal renderer), then a full-screen overlay_scrim
    (#B30B0E26) to dim it. No HUD or touch buttons in attract mode.
  - "STARSHIP SALAMIS" centred at 18-24% of height, text size ~11% of screen height (two lines
    allowed on narrow screens). Draw order: shadow copy in title_shadow offset (+6 dp, +6 dp), then
    the text stroked 6 dp in ink (round join), then filled title_text on top.
  - Tagline under it, 4% of height, tagline_text: "TWO FLEETS. MANY WORLDS. NO MERCY." (as shipped since
    FLEET BATTLES; the old "ONE STAR" and "TWO SHIPS" lines are out).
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

## Weapons (M3: one ship per side, four weapon kinds each)
Same mechanics on both sides, different looks. Hue family is LOCKED per side (colour-blind rule):
human weapons = cream / cobalt / cool cyan-blue; alien weapons = violet / acid / pale-acid. No orange in
any weapon effect (orange is the human flame and the overheat bar only). Every weapon is also told
apart by SHAPE: human = straight, symmetric, hard-edged; alien = lumpy, uneven, wobbly. Projectiles keep
a 2 u ink outline; beams and rings are effects (no ink on the glow, ink only where stated). Sizes in
world units (u); ship hit radius 28 u, ship sprite ~50 u (1.8 x hit radius since v0.9.5). Numbers that are gameplay (range, radius) come
from `WeaponStats`; draw to those.

| name | hex | use |
|---|---|---|
| glue_human_1 / _2 | #7286C2 / #E4ECFF | gum ball body (slate-cobalt gum) / shine |
| glue_alien_1 / _2 | #9C45CC / #C6F03A | spore gob body (violet) / acid spore dots |
| seeker_human_body / _glow | #F4ECD8 / #8FE3FF | missile body (cream) / ion exhaust + wake dashes (cyan) |
| seeker_alien_body / _glow | #B45CDB / #C6F03A | larva segments (light violet) / eye + slime drops (acid) |
| beam_human_core / _glow | #F7FCFF / #6FD8FF | lance core line / glow band |
| beam_alien_core / _glow | #F2FFD6 / #C6F03A | glare core wedge / acid ray |
| burst_human / burst_alien | #8FC4FF / #D77BFF | halo ring / shriek wave |
| gum_overlay | #B38C8AA0 | gummed-ship film and blobs (70% grey-lilac; darkens cream, greys violet) |
| counter_badge | #FFC233 | COUNTER ribbon on the pick card (warmer than the #FFE08A selection yellow) |

Value check vs space_bg (#0B0E26): glue_alien_1 3.7:1 is the lowest; every other weapon colour is 5:1
or more. glue_alien_1 is always drawn with its acid spore dots, so the blob never melts into the navy.

### Per weapon
- **GLUE, human GUM MORTAR.** Icon: a squat cobalt mortar on a dark base plate, cream muzzle lip, one big
  gum ball up-right with a shine. World: circle r = glueRadius (9 u) in glue_human_1, 2 u ink outline,
  one small glue_human_2 shine quad (a 4-point sliver) at upper-left (shared top-left light). PERFECT circle,
  no wobble. Trail: none.
- **GLUE, alien SPORE GOBS.** Icon: a lopsided dark spore sac with an acid mouth spitting a big lumpy gob
  and a small one. World: lumpy blob r 9 u, r(a) = 9 (1 + 0.22 cos(3a + p) + 0.08 cos(5a))
  (1.6: 0.13 was invisible at the real ~11 px on-screen radius; the gob read as a perfect circle), p seeded per
  gob, slowly rotating (0.5 rev/s); glue_alien_1 fill, 2 u ink, two glue_alien_2 dots (r 2.2 and 1.6 u)
  off-centre. Never a perfect circle.
- **SEEKER, human GRAVITY HOUND.** Icon: a cream finned missile with a cobalt nose, cyan exhaust, and
  three straight cyan wake dashes on an arc round a small grey planet. World: missile polygon along its
  heading, 24 u long x 8 u wide (nose triangle cobalt human_accent, body seeker_human_body, two cobalt
  swept fins), 2 u ink. The cobalt nose and fins are REQUIRED: a plain cream capsule reads as the
  basic human shot. Exhaust: un-inked triangle 8 u in seeker_human_glow, flickers 6-10 u. Wake: a
  short straight DASH (4 x 1.5 u, no ink) dropped every 0.08 s, fading over 0.5 s, so the bent path shows
  as a dashed curve.
- **SEEKER, alien LEECH SEEKER.** Icon: a fat fused-segment larva curling round the same small planet,
  acid eye at the head. World: 4 overlapping circles along its recent path (radii 9, 7.5, 6, 4.5 u;
  each centre on the trail 6 u behind the previous), seeker_alien_body, 2 u ink, drawn tail first so the
  head is on top (head drawn LAST). Head: acid seeker_alien_glow eye (ellipse 3.5 x 3 u, ink 1.5 u) toward the heading.
  Segments wobble +-1 u sideways (sine, 4 Hz). Trail: ROUND acid drops (r 1.5 u, no ink), every 0.1 s,
  fading over 0.6 s. Never straight dashes, never fins, never a pointed/triangle
  exhaust (the acid drops ARE its exhaust).
- **BEAM, human RAY LANCE.** Icon: a boxy cream emitter with cobalt fins and band, a straight cyan bar,
  a 4-point white hit flash. World (beamShow 0.12 s, then fade over 0.08 s): a straight line from the nose
  to the hit point or 420 u: stroke 10 u beam_human_glow BUTT caps, then 3 u beam_human_core on top. An ink
  edge (about 3 u each side, under the glow) is allowed on both beams (1.6: it keeps the glow off the navy).
  At the end: a 4-point star (outer r 14 u, inner r 4 u) in beam_human_core with a 2 u ink outline. Constant
  width, ruler-straight, symmetric.
- **BEAM, alien GLARE BEAM.** Icon: a huge lidded eye glaring a widening rippling acid ray. World (same
  timing): a WEDGE polygon from the nose (half-width 3 u) to the end (half-width 18 u); both long edges
  ripple: offset = 3 u * sin(d / 25 u * 2pi + t * 30), so the edge looks wobbly, not ruled. Fill
  beam_alien_glow at 85% alpha, inner wedge (40% of the width) beam_alien_core; ink edge as the
  human beam. Never a constant-width bar (1.6 check: a straight acid bar is indistinguishable in grayscale). At the end: a
  lumpy splash blob r 12 u (alien bump formula) in beam_alien_glow with a 2 u ink outline.
- **BURST, human JOLT RING.** Icon: a cobalt hub with a cream centre, one solid ring and an outer ring
  cut into 4 equal arcs. World (burstShow 0.3 s): ring radius grows 38 u -> 260 u (ease-out), stroke
  14 u -> 4 u, burst_human, alpha 100% -> 0% over the last half. A second, thin (3 u) concentric ring
  10 u inside it. Then 8 equal radial ticks (6 u long, 3 u wide) on the outer ring at 45-degree steps.
  Perfect circles, even spacing, no ink.
- **BURST, alien SHRIEK RING.** Icon: a screaming violet head (dark maw, acid glow spot) inside one
  wobbly broken ring and two uneven outer wave scraps. World (same timing and radius): a WOBBLY ring
  r(a) = R (1 + 0.04 sin(5a + 10 t)), stroke 14 -> 4 u, burst_alien, broken by 2-3 uneven gaps
  (20-50 degrees, seeded per burst), plus a thinner (3 u) second wobble ring 14 u behind it with
  different gaps. No ticks, no ink. Never a perfect circle, never even spacing.
- **Grayscale rule:** human projectiles are mid (gum) to very light (missile); alien gob is mid-dark with
  bright dots, the larva mid with a bright eye. Shape alone separates: circle vs lumpy blob, finned dart
  vs segment chain, ruled bar vs rippling wedge, clean ticked ring vs broken wobbly ring.

### Gummed ship (gumTime 2.5 s)
On a glue hit, stick 3 blobs onto the ship sprite, in SHIP-local coordinates (they rotate with the ship):
r 7, 5 and 4 u at seeded spots within 0.6 x the sprite radius, never in front of x = +0.1r
(the alien eye and the human porthole must stay visible), filled gum_overlay with a 1.5 u ink outline,
each with a 1.5 u dot of the SHOOTER's glue _2 colour (human shine / alien acid spore) so you can tell
whose gum it is. Plus 2 drips: short capsules (3 u wide, 6-10 u long, gum_overlay, 1.5 u ink) trailing off the blobs
opposite the ship's velocity (space has no "down"). The thrust flame
is drawn at 40% length while gummed (matches gumThrust). Blobs shrink to 0 over the last 0.4 s.
No colour tint on the ship itself (keeps the side colours readable).

### Pick screen cards (before each round)
- Layout (1.6, as shipped): label "THE ALIEN BRINGS", then the alien's weapon as a WIDE banner card
  (~45% screen width: icon left at ~78% card height, name in hud_alien black italic, description in
  hud_text), then "PICK YOUR WEAPON", the 4 human cards in a row, then LOCK IN (M2 selected pill style).
- **Card:** rounded rect (corner 14 dp), menu_button (#1E2448) fill, 3 dp tagline_text outline; 4 cards
  ~21% screen width x ~55% height each with >= 2% gaps. Content top to bottom, left-aligned with 16 dp
  padding: weapon icon 96 dp centred at the top (never below 64 dp); NAME in sans-serif-condensed bold
  ALL CAPS ~6% height, tagline_text; one-line description in sans-serif-condensed regular ~3.4% height
  (wrap to 2 lines max); "STRONG vs <ALIEN NAME>" in win_text (#FFE08A) and "WEAK vs <ALIEN NAME>" in
  lose_text (#FF6FD8), the same pair as the result screen (1.6: reads well in the render). The prefixes STRONG VS / WEAK VS bold; never colour-only (the words carry it).
- **COUNTER badge:** on the ONE card that beats the revealed alien weapon: a ribbon in counter_badge with
  a 2.5 dp ink outline and ink offset shadow, "COUNTER!" in ink black italic caps, tilted +8 degrees and
  overhanging the card's top-RIGHT corner (1.6, as shipped). Text at least 8% of card height (the ribbon
  is the one call-to-action on the screen; 6% rendered only ~22 px tall on a 1080 px screen).
- **Selected card:** menu_button_selected (#FFE08A) outline 5 dp, plus an ink offset shadow (+6 dp, +6 dp)
  under the card (same rule as the selected pills); unselected cards have no shadow. Selection must read
  without colour (thicker outline + shadow). Tap = select; the FLY! button confirms and locks both weapons.
- **In-game reminder:** the HUD shows each side's weapon icon at 32 dp beside its energy bar (human left,
  alien right) for the whole round; no extra lock glyph needed.
- **Alien card:** same card, but its outline is hud_alien (acid) 3 dp and the icon is the alien one; no
  STRONG/WEAK lines, just the name and description.

## Fleet ship types (FLEET BATTLES, bible 1.7)
Each side flies a fleet of four ship TYPES; each type has a fixed special weapon. Courser and Leechmaw ARE
the M1 ships (unchanged art). Same canvas, palette, ink (2.5 u), round joins and flat fills as the M1 ships:
64-unit box, nose +x, centred at (32,32), everything (incl. stroke) inside r = 28. NO new colours: each side
uses only its four ship colours plus ink. Generated by `art/tools/gen_fleet.py` (SVG + VectorDrawable from
the same path data), checked in `art/previews/fleet_ships.png`.

**Reading order at gameplay size (~60 px box):** 1) side, from shape + value (human = pointed, symmetric,
finned, light cream; alien = round, lopsided, eyed, mid-dark violet); 2) type, from the SILHOUETTE alone
(never from a colour swap or a small badge); 3) weight, from overall size: light types sit well inside the
circle (max radius ~22-24 u), medium/heavy types fill it (~27 u).

| side | type | role / special | silhouette rule (what must stay true) | max r |
|---|---|---|---|---|
| Human | DART | scout, fastest, lowest hull / GUM MORTAR | slim needle (hull 10 u tall, length ~4x width), long slit canopy, tiny swept fins at the very tail, cobalt needle tip. Smallest human. | 24.3 |
| Human | COURSER | all-rounder / GRAVITY HOUND | = M1 rocket: bullet hull, round cobalt ogive nose, stripe, porthole, two swept fins at the back. | 27.4 |
| Human | LANCER | gunship / RAY LANCE | cigar hull with fins at MID-body (not the tail), a cream boom and a cobalt arrow tip sticking out past the nose: reads as "body + spike". | 27.8 |
| Human | BULWARK | heavy, slowest, toughest / JOLT RING | broad stubby hull (21 u tall), big slab fins standing straight out (not swept), cobalt collar band wider than the hull, twin nozzles, big porthole. | 26.6 |
| Alien | SPORELING | small, quick / SPORE GOBS | lopsided puffball: one main sac with a small eye, four smaller sacs of different sizes stuck round it, no tendrils. Smallest alien. | 22.3 |
| Alien | LEECHMAW | all-rounder / LEECH SEEKER | = M1 alien: round body, one big eye, big pod up / small pod down, three trailing tendrils. | 27.3 |
| Alien | BLINKER | gunship / GLARE BEAM | one HUGE eye (socket r 13 u) pushed out front on a short neck, small lumpy body + one pod + one tendril behind: reads as "big disc + small blob" (dumbbell). Heavy dark lid over the top of the eye. | 27.7 |
| Alien | WAILBELL | heavy, slowest, toughest / SHRIEK RING | wide bell / jelly cap (dome forward, 46 u tall), ragged dark mantle across the back, four uneven trailing frills, two small eyes of different size, one glow spot. Bulkiest alien. | 27.2 |

Rules for any future type:
- Humans: mirror-symmetric, straight edges, pointed nose, at least two fins, a porthole or canopy in
  human_window. Vary hull length/width, fin POSITION (tail / mid) and fin SHAPE (swept / slab); never round.
- Aliens: curves only, asymmetric, at least one eye (alien_eye + acid iris), no fins, no points. Vary the
  body plan (cluster / blob + tendrils / eye-on-neck / bell + frills), not just the size.
- Dark-only parts (human_dark, alien_dark) vanish on navy because the ink does too: never let a type's
  identifying silhouette feature be dark-only (the Lancer boom is cream and the Bulwark collar cobalt for
  this reason; the Blinker neck is dark but the dumbbell still reads from the eye and body).
- Shape count: aim for <= 10 shapes; Leechmaw (12) and Wailbell (11) are the ceiling.
- Measured on the 60 px render: mean fill value humans 121-134, aliens 75-103 (0-255), so the light/dark
  side rule holds for every type; within a side no two silhouettes overlap more than IoU 0.72 (Leechmaw vs
  Wailbell, told apart by the frill fringe and flat bell front).
- Fleet pick / bout screens (PM): show each type with its sprite (1.8: ~0.36 of card height, >= 44 dp; the
  shipped cards have no room for 64 dp) and its name; in flight the HUD shows the type NAME, not the sprite
  (1.8, as shipped: the name reads better than a 32 dp sprite at the corner). Destroyed types (CEO decision 4f75c68e, 2026-12-22): the
  card and sprite are dimmed and stamped LOST (tilted ink plate, lose_text red), as built. Every type keeps the
  same hit size; the DART and SPORELING are only drawn smaller (CEO). The BLINKER's eye-on-a-neck look is approved.

## Main ammunition per ship type (1.16)
CEO bd936afb Q5 / f3fff019: every fleet type fires its OWN main ammunition on FIRE. Mechanics are the PM's
(`WeaponStats` / ship type config); this section is the LOOK only. All code-drawn with Canvas primitives in the
existing `drawShot` style: reuse `fill` / `stroke` / `fx` (no allocations per frame), every paint multiplied by
`shotAlphaByte` (the fade over the last 15% of life), wrap copies as every other shot. NO new colours, no orange.
`r` = the ammo's gameplay radius (draw to it); "along" = unit vector of the shot's velocity (a), "across" = its
normal (b). Phone scale: ~1.2 px per u before the speed zoom, so r 4 = ~5 px, r 9 = ~11 px.

| ship (side) | ammo name | r | look in one line |
|---|---|---|---|
| DART (human) | **SLIVER** | 4 | long thin cyan kite (needle), pointed, plus one detached straight dash behind |
| COURSER (human) | **PATROL BOLT** | 5 | today's cyan capsule, unchanged (the human reference shot) |
| LANCER (human) | **FUSE SHELL** | 7 | unchanged (see "Fuse shell" in HUD and fleet screens): fat cyan capsule + blinking cream spark + own reach ring |
| BULWARK (human) | **RIVET** | 9 | blunt cream bullet slab (pentagon) with a cobalt band and two straight cyan speed lines |
| SPORELING (alien) | **SPITTLE** | 4 | acid teardrop: inked round head with two FUSED shrinking lumps trailing, tail wiggles |
| LEECHMAW (alien) | **BILE PELLET** | 5 | today's round acid blob with dark core, unchanged (the alien reference shot) |
| BLINKER (alien) | **FUSE SHELL** | 7 | unchanged: fat round acid gob + blinking dark/acid spark |
| WAILBELL (alien) | **BLOATSEED** | 9 | big lumpy acid oval with three uneven dark spots, slowly tumbling |

**SLIVER (Dart, human scout needle).** Kite polygon in `fx`, along/across in units of r: nose (+2.0, 0),
shoulders (-0.2, +-0.45), tail (-2.4, 0): 17.6 u long x 3.6 u wide (aspect ~5:1). Fill human_shot (#8FE3FF), ink
stroke 1.5 u, MITER join (hard point; human). **1.17: ink goes UNDER the fill** (stroke the kite in ink at 3 u
first, then fill it cyan), so the whole 3.6 u width shows cyan; drawn on top, the ink ate the kite to ~10 x 2 px. Behind it, one detached dash: line from -3.0 r to -4.2 r along,
stroke 0.35 r (1.4 u), human_shot at 60% of shotAlphaByte, BUTT caps, no ink. 2 fills/strokes + 1 line.
Reads apart: from the PATROL BOLT by being twice as thin and pointed (kite, not a round-ended pill) with a gap-dash
("dot-dash" speed cue); from the GRAVITY HOUND by having no cream body, no cobalt nose, no fins and no exhaust.

**PATROL BOLT (Courser).** Exactly today's `drawShot` human branch (capsule half-length 1.6 r, cyan stroke 1.4 r
over ink 2.4 r, round caps). No change: it is the baseline every other human ammo is measured against.

**RIVET (Bulwark, human heavy slug).** Blunt bullet pentagon in `fx`, units of r: nose (+1.25, 0),
(+0.7, +-0.75), back corners (-0.9, +-0.75): ~19.4 x 13.5 u, flat square back. Fill human_hull (#F4ECD8), ink
stroke 2 u, MITER join. Cobalt band: line across from (-0.25, -0.75) to (-0.25, +0.75), stroke 0.3 r, human_accent
(#2F5BE0), BUTT caps (draw before the ink stroke so the ink stays on top at the edges). Speed lines: two straight
lines from (-1.05, +-0.45) to (-1.85, +-0.45), stroke 2 u, human_shot at 60%, BUTT caps, no ink. Oriented along
velocity, no spin (humans are steady). 1 polygon fill + 1 stroke + 3 lines.
Reads apart: lightest and biggest human shot; blunt square-backed slab vs the round-ended cyan FUSE SHELL capsule;
vs the GRAVITY HOUND (24 x 8 u, cobalt NOSE + swept FINS + cyan exhaust): the rivet is stubby (aspect 1.4 vs 3),
cream nose, the cobalt is a mid BAND, no fins; vs the GUM MORTAR ball: straight edges and a point, not a circle.

**SPITTLE (Sporeling, alien scout needle).** Three FUSED circles along -velocity, drawn as one silhouette: first
all three ink circles, then all three acid fills (so the ink never cuts between lumps). Centres at 0, -1.0 r and
-1.75 r along; acid radii 1.0 r, 0.68 r, 0.42 r; ink circles +1.6 u bigger. The two tail lumps sway across by
+-0.22 r * sin(t * 12 + slot) (the second lump in opposite phase) so the tail wiggles. Fill alien_shot (#C6F03A),
NO dark core (the core is the BILE PELLET's mark). Overall ~14 x 11 u. 6 circles.
Reads apart: from the BILE PELLET by the trailing fused tail and no dark centre (a bright teardrop, not a ringed
dot); from the LEECH SEEKER larva by size (head 4 u vs 9 u), value (bright acid vs mid violet), no eye and a
straight course; never detached round dots (the 1.5 lesson: loose round dots read as bubbles).

**BILE PELLET (Leechmaw).** Exactly today's `drawShot` alien branch (ink 1.5 r, acid 1.1 r, alien_shot_core
0.45 r). No change.

**BLOATSEED (Wailbell, alien heavy slug).** Lumpy oval in `fx`, 16 points, at angle a:
x = 1.2 r cos(a) k, y = 0.85 r sin(a) k, k = 1 + 0.15 cos(3a + p) + 0.06 cos(5a), p = seeded per shot + 2 t
(the lumps crawl). **1.17: lobe 0.15 -> 0.12, and draw the outline as a SMOOTH closed curve** (quadTo each
point with the midpoints of neighbouring points as on-curve ends), never straight 16-gon edges: the polygon's
long-axis lobe grew a sharp tip, and alien ammo never has a point. The whole shape TUMBLES: rotate the canvas by spin = seed + 0.35 rev/s * t (NOT along the
velocity; the tumble is the heavy cue). Fill alien_shot (#C6F03A), ink stroke 2.5 u, round join. Three dark
spots in alien_shot_core (#5E1F78), no ink, in shape-local coordinates (they tumble with it): (+0.35 r, -0.2 r)
r 0.24 r; (-0.2 r, +0.15 r) r 0.17 r; (-0.5 r, -0.3 r) r 0.12 r (uneven sizes and spacing, never a face).
No trail. ~22 x 16 u before ink. 1 path fill + 1 path stroke + 3 circles.
Reads apart: biggest alien shot; lumpy OVAL with three spots vs the round FUSE SHELL gob with one blinking centre;
vs the SPORE GOBS glob: value is inverted (bloatseed = bright acid with dark spots, gob = mid violet with bright
acid dots), and the gob is round; vs the BILE PELLET: three off-centre spots, lumps, tumble, almost twice the size.

**Grayscale / silhouette check (must hold at phone size):**
- Human (all straight, hard, along velocity): SLIVER = thin pointed needle + dash; PATROL BOLT = short round pill;
  FUSE SHELL = fat pill + blinking centre + dashed ring; RIVET = light blunt slab with a dark band.
- Alien (all round, lumpy, uneven): SPITTLE = bright teardrop with a wiggling tail; BILE PELLET = small dot with a
  dark core; FUSE SHELL = fat round gob, blinking core; BLOATSEED = big lumpy tumbling oval, three dark spots.
- Across sides the old rule still carries it: human ammo = straight / pointed / steady, alien = round / lumpy /
  wobbling. Never give a human ammo a wobble or round lump, never give an alien ammo a point, a fin or a dash.
- Hit sparks and star fizz are unchanged; the shooter's 3 hit bits keep the side's shot colour.
- **FIRE hint (1.17):** "HOLD: <ammo name>" from the ship's ammo (HOLD: SLIVER / PATROL BOLT / RIVET, the alien
  names for the CPU never show); 5b65233 still says "HOLD: BLASTER" for every non-fuse ship and the eight
  ammo_* strings are unused. Fuse ships keep their hint.
- **Artist's check 2026-12-25 (5b65233, gallery/ammo_all.png, 6x crops + greyscale):** PATROL BOLT, BILE PELLET,
  both FUSE SHELLs, RIVET (cobalt band, square back, "=" speed lines) and SPITTLE (bright teardrop, fused tail, no
  core) match the spec and read apart in greyscale. Two fixes above: SLIVER too faint (read as a star), BLOATSEED
  pointed. Watch: alien FUSE SHELL vs BILE PELLET differ only by size (7 vs 5) and the blink; acceptable since
  1.13, recheck in motion. previews/latest.png and desktop.png show no main ammo in flight; the PM's in-flight,
  fade and both-sides frames below are still owed.
- PM to render: each of the 6 in flight on a 2400x1080 frame (both sides firing in one frame), a 4x crop per ammo,
  grayscale, and one frame near the fade (last 15%) to check the tail/dash fade with the body.
- **Artist's check 2026-12-25 (ammo_flight_dart/courser/lancer/bulwark.png, 2400x1080, 6x crops + greyscale):**
  all eight looks match the spec at phone size and tell apart by shape alone (needle+dash, pill, slab+band+"=";
  teardrop, ringed dot, round gob, spotted lumpy oval); human straight/steady vs alien round/lumpy holds; ink and
  palette match the ships; nothing reads as a star or a HUD dot. MUST 1: SPITTLE in its fade (78%) shows its three
  circles as seams (head 158/189 vs overlaps 189/228 RGB): each circle blends separately, so the "one silhouette"
  rule breaks into grapes. Fix: while shotAlphaByte < 255, draw each shot inside one
  c.saveLayerAlpha(x-4.5r, y-4.5r, x+4.5r, y+4.5r, shotAlphaByte) at full alpha (also fixes the BILE PELLET core
  going mauve and ink showing through every fading fill); spittle-only fallback: one Path of three addCircle(CW)
  for the ink pass and one for the acid pass, each drawn once. MUST 2 (frames, not art): no HUMAN shot in any
  frame is fading (every human pixel is full 143/227/255 or 244/236/216: the fading ones are off-screen or under
  FIRE), the human FUSE SHELL is clipped at the right edge, and the alien shots are at ~78%, the top of the window.
  PM to re-render with the camera centred between the ships, one frame at ~30% and one at ~10% per type, and the
  LANCER frame with its shell on screen. NICE: BLOATSEED still shows a blunt egg tip at some phases; drop the
  0.06 cos(5a) term to 0.03 in drawBloatseed.
- **Re-check 2026-12-25 (ammo_flight_<type>_{30,10}.png, spittle_fade.png):** MUST 1 and the NICE are fixed:
  the fading SPITTLE is one flat fill (123/149/50 throughout at 60%), the BILE PELLET core stays violet, and the
  BLOATSEED is a round egg with no tip. SLIVER, RIVET, SPITTLE, PELLET and BLOATSEED keep their shapes at 30% and fade
  out as dim ghosts at 10%, never as stars. FUSE SHELLs don't fade (lancer _30 = _10), and both are on screen. Still
  open: the fading PATROL BOLT (courser, x 1560-1620, y 595) sits under the TAP hint plate in both frames; the
  test's on-screen check must also rule out the HUD plates and buttons.

## HUD and fleet screens (1.8, as shipped in 0.9.x; checked on 2400x1080 renders)
Density in the gallery renders is ~3.0 px/dp. Fractions are of screen height (H) unless stated. NO new colours.

**In-flight HUD (top corners, human LEFT / alien RIGHT, mirrored)**
- Ship TYPE name: sans-serif-condensed bold caps, 0.045 H, hud_human (left-aligned) / hud_alien
  (right-aligned), inset 0.8 x text height from the corner.
- Hull pips under the name: one per hull point of the type (5-7); human squares, alien round dots, 2 dp-ish
  ink stroke; lost pips hud_hull_empty. Human pips run left-to-right, alien right-to-left.
- Special icon (the type's fixed special, 1.7 x text height, sticker-rim icon from Weapons) beside the name,
  with the clip as "x6" in 0.8 x text height in the side colour; energy_overheat orange when the clip is 0.
  The icon sits AFTER the measured name with a gap of >= 0.5 x text height (never on top of the letters).
- Energy bars under the pips. Human = BIG bar: human_shot cyan fill, hud_hull_empty track, ink notch per
  blaster shot, ink outline, RECHARGING label to its right in energy_overheat. Alien = THIN bar (no notches,
  no label): alien_shot acid fill. The size difference is intended: your own energy is the one you manage.
  Locked out: blinking energy_overheat / energy_overheat_dim with ink hazard stripes (shared HUD warning
  colours, allowed on the alien bar: the "no orange" rule is for alien EFFECTS). Ready flash: a 3 dp
  tagline_text halo round the bar for 0.45 s.
- Edge markers: CPU ship = 15 dp hud_alien arrowhead with ink outline + distance label ("1.6k",
  condensed 14 dp, hud_text with an ink stroke); planets = 8 dp arrow in the planet's map colour + 11 dp
  label. Markers live in the band between the top HUD and the bottom buttons and must never sit under or
  on any touch button (1.8 fix list).
- Corner padding: 0.05 H from the screen edges for both corners (v0.9.5); name text 0.042 H.
- Minimap: top-left rounded box beside the player's energy bar (v0.9.5; was top centre), semi-transparent
  menu_panel fill (alpha 105/255) and a 1.5 dp tagline_text rim (alpha 150), camera rectangle in
  hud_hull_empty, player = hud_human square, CPU = hud_alien dot, planets = small dots in map colours.
  Rule (1.9): no HUD text may run under the minimap; the RECHARGING label to the right of the energy bar
  needs ~0.15 H of clear space, so the minimap starts after it.
- First seconds of a round (4 s, last second fades): hint plates "TAP: <SPECIAL> · N SHOTS" beside SPECIAL
  and "HOLD: FUSE SHELL · LET GO: BOOM" above THRUST (tagline_text on an ink plate, alpha ~200). Rule (1.9):
  an edge marker must never be hidden by a plate (draw markers above the plates, or slide them clear).

**Ships and camera (v0.9.5)**
- Ships are drawn 1.8 x their hit radius (was 1.35): ~90-130 px tall on a 1080 px-high frame, by type.
  Body plans per type (Fleet ship types) must still read at the smallest zoom.
- Speed zoom: the view spans viewHeight x zoom world units, 0.75 when still to 1.1 at full speed, eased.
  HUD, buttons and markers are screen-space and never scale with the zoom; only the world does.

**Fuse shell (FIRE since v0.9.4, both sides)**
- In flight: a fat shot in the side's shot shape (human cyan capsule, alien round acid gob) with a small
  blinking spark at its centre; the player's own shell also shows a faint dashed blast-reach ring
  (human_shot, alpha ~90). The CPU's shell shows no ring.
- Spark and blast follow the weapon colour rule (no orange in weapon effects): human spark cream/tagline
  blinking with human_shot, human blast flash cream; alien spark alien_shot_core blinking with alien_shot,
  alien flash pale acid. Blast (as built, v0.10.0) = a faint wash of the owner's shot colour
  over the reach (alpha 0.16), a small hot core (explosion_human_1 / alien_shot, 42% of the reach) shrinking
  fast, and an ink-edged rim in the owner's shot colour expanding out (a half-opaque flash over the whole
  reach read as a muddy planet on navy, so it was dropped). Rim strokes (world units,
  before the camera zoom): ink 16 -> 4 u, colour 9 -> 2 u over the blast life.
- **Blast rim shape by side (artist review 1.13: KEPT; fixes built in 2406573, verified 1.14).** Checked on fuse_blast_1/3/6 in colour and
  grayscale: the sides read apart without colour (unbroken ring + spokes vs broken, stepped arcs), each
  matches its side's shape language, and both keep the ink-backed rule.
  - Human = one clean ring + 8 short straight ticks pointing OUT (r -> 1.14 r), at 0/45/90... deg.
    Ticks use BUTT caps (hard-edged side; round caps are the alien's), and ring + ticks are drawn as one
    path or inside one alpha layer, so the fade never doubles alpha at the 8 joins.
  - Alien = 6 segments with round caps, uneven in length, gap and radius so the rim is never symmetric
    (v0.11.3 repeated every 180 deg; the 1.12 "16 degree gaps" text was never built). As built, going
    round from 0 deg: sweeps 50/38/46/34/52/40 deg,
    gaps after each 24/16/22/-4/26/16 deg (the -4 is one deliberate fused seam where two radii overlap),
    radii 1.04/0.95/1.01/0.97/1.05/0.93 r. Sum = 360.
  - Never give the human rim gaps or wobble, or the alien rim ticks or straight ends.

**Spawn shield (1.13; CEO 4c47a2b4; side shapes built in 2406573, verified on spawn_shield.png and
spawn_shield_blink.png, bible 1.14)**
- When a carried bout starts with the ships closer than the shield range, both get 1.5 s of no damage.
  Shown as a ring round each ship at 2.16 x hit radius (1.2 x the sprite radius), drawn over the ship,
  ink-backed, in the side's flame core: human_flame_core #FFF1B8 / alien_flame_core #FFD6F4. On for the
  first 1.0 s, then blinks on/off every 1/16 s for the last 0.5 s (the "about to end" cue). No new colours.
- Side SHAPE (both flame cores are pale, so they are the same grey; colour alone fails the grayscale rule):
  - Human = a regular OCTAGON (straight sides, miter joins, circumradius = the ring radius), drawn in
    world axes with a flat side on top (it does not turn with the ship).
  - Alien = a closed LUMPY ring, r(a) = R x (1 + 0.08 cos(5a) + 0.05 cos(3a + 1.1)), round joins, also in
    world axes (as built). Never an octagon or straight edges.
  - Not dashed (the player's fuse-shell reach ring is dashed) and no ticks (the human blast rim has them).
- Line weight at 2400x1080, zoom 1: colour 5 px over 9 px ink (2 px of ink each side); never under 3 px colour
  at the widest zoom. As built: 4.2 u colour over 7.5 u ink (world units). In grayscale the octagon and
  the lumpy ring read apart at a glance; the blink frame keeps the full shape and weight.

**FIRE and SPECIAL buttons (bottom right; SPECIAL smaller, above FIRE)**
- Both: button_fill circle, button_ink outline, sink 7% when pressed, pulse on a shot.
- FIRE: starburst glyph; outer energy ring in human_shot cyan with ink notches (one per shot). Locked out:
  ring energy_overheat, glyph dimmed, RECHARGING on an ink plate across the button in energy_overheat.
- SPECIAL: the type's weapon icon; one special_ammo #FFC233 gold ring segment per shot left (ink gaps);
  spent segments hud_hull_empty. Clip empty: icon dimmed, EMPTY on an ink plate in energy_overheat.
- Dud press (can't fire): the pressed button flashes orange and does a short sideways shake. This is the
  ONE allowed button shake (feedback on your own press); the HUD never shakes on hits.
- The FIRE ring must keep >= 12 dp from the screen edges (1.8 fix list).

**Fleet pick screen (opaque space_bg)**
- Header "BOUT N: THE MURK BLOOM SENDS" (tagline style, 0.04 H). Alien banner card: hud_alien 2 dp inner
  rule, alien sprite facing LEFT at 0.84 card height, name in Bangers-style black italic hud_alien, role line
  in hud_text (sentence case allowed for role lines: they are flavour copy, not labels), "SPECIAL: <NAME> xN"
  in hud_alien, "FLEET n/4" top-right, hull dots bottom-right.
- Second header "PICK YOUR SHIP", or "YOUR <TYPE> FIGHTS ON" when a winner carries over.
- Four human cards: card = menu_button-ish panel, 4 dp ink outline + 2 dp hud_human inner rule; sprite nose
  right at the top; name black italic hud_human; role line; special icon + "<NAME> ×N" in hud_human; hull
  pips (carried damage shows as empty pips); STRONG vs / WEAK vs in win_text / lose_text.
- Selected card: menu_button_selected 4 dp inner rule + 6 dp ink offset shadow, name in menu_button_selected.
- COUNTER! ribbon (counter_badge) on the card whose special beats the alien's, top-right corner, +8 deg.
- LOST card (CEO 4f75c68e): hud_hull_empty rule, sprite alpha ~35%, tilted -12 deg ink plate with a 3 dp
  lose_text border and "LOST" in lose_text over the sprite.
- Benched card (alive, but the carried-over winner must fight): hud_hull_empty rule, no stamp, and must
  stay readable (1.8 fix list: dimmed less than LOST).
- LAUNCH! = the big selected pill (menu_button_selected fill, ink outline + offset shadow, Bangers ink text).

**Bout / match result (over the frozen, scrimmed bout)**
- overlay_scrim over everything; headline in the title style (Bangers, cobalt offset shadow, ink outline):
  BOUT WON! / FLEET VICTORY! in win_text, SHIP LOST! / FLEET DESTROYED! in lose_text, BOTH DESTROYED! /
  MUTUAL DESTRUCTION! in hud_text. Bout headline 0.15 H, match headline 0.13 H, at 0.45 H.
- Fleet roster row at 0.56 H (human ships left, alien right, lost ships crossed with a lose_text slash);
  tally "YOUR FLEET n · ALIEN FLEET n" in tagline_text at 0.635 H; prompt "TAP FOR THE NEXT BOUT" /
  "TAP TO FLY AGAIN" in hud_text 0.055 H at 0.72 H (bouts) or 0.66 H. Keep >= 2 dp of clear space between
  the roster sprites and the tally caps.

## Large screens (1.10: tablets, portrait, desktop; checked on 0.11.0 renders)
One UI unit U = the screen's short side, capped at 500 dp (phones unchanged). HUD, buttons, markers and the
game view size from U; menus sit in a centred band. Everything below is in U or dp. NO new colours.
- Physical size is the target, not pixels: on a 10 inch tablet (density 2) and 7 inch (1.5) the ship, HUD
  name (~17 dp) and buttons should match a phone in dp; the extra screen is open space, and that is fine.
- Minimum text: 12 dp for any label (marker labels, STRONG/WEAK, role lines), 11 dp only for planet markers.
- Narrow screens (portrait phone, portrait desktop window): the minimap must keep >= 0.04 U clear of the
  measured left edge of the alien HUD block (clip text "xN" + icon). If it does not fit beside the player's
  energy bar, put it under the player's block (left-aligned, top = energy bar bottom + 0.03 U).
- HUD clip text ("x3", "x5") gets the same 1.5 dp ink stroke as marker labels: the HUD can sit over a
  cream sun, where unstroked hud_alien text vanishes.
- Edge markers keep >= 6 dp clear of every hint plate and of the key-hint bar (slide along the edge),
  not just drawn above them.
- Pick cards: the role line always reserves TWO lines of height (wrapped or not), so the special line
  never moves up into a wrapped role; the COUNTER! ribbon is anchored inside its card (right edge at card
  right - 6 dp, top at card top - 0.4 x ribbon height) and the "PICK YOUR SHIP" header keeps >= ribbon
  height + 6 dp above the cards, so the ribbon never touches the header or the next card.
- Portrait pick (2x2 grid) and portrait title: centre the whole block vertically in the safe area (equal
  empty space above the header and below LAUNCH! / FLY!).
- Title decor planet sits outside the centred menu band (or fully behind the title text), never behind the
  CPU SKILL buttons or the tagline.
- **Title framing (1.13, artist NICE 9, built v0.11.3):** the attract camera slides sideways so the star's
  WARM DISC (radius 1.7 x the core/kill radius = core + mid + glow rings; the translucent outer halo and the
  dashed gravity ring do not count) stays outside the menu block (bounding box of title, tagline, CPU SKILL
  row, ARENA pill and FLY!, including offset shadows). Budget: the disc overlaps the block <= 10% of attract
  time per arena (TitleFramingTest; v0.11.3: LONE STAR 0.08, MOON FIELD 0). Camera jumps land already slid
  clear (no visible slide-in under the menu). The outer halo may pass behind the pills. Aim for >= 16 dp
  (48 px at 2400x1080) between the block and the warm disc. As built (2406573): block padded 20 dp a side,
  the slide may go left, right, up or down; behind-menu time LONE STAR 0.082 / 0.059 / 0.067 (phone /
  tablet / portrait), MOON FIELD 0, TIDE RACE 0.
- **No disc behind the title lettering (1.14):** the block includes the title. A vertical slide may only be
  chosen when the whole warm disc then clears the block + 20 dp; on landscape phones there is no room above
  the title (top at ~0.10 H) or below FLY! (bottom at ~0.87 H), so slide sideways there. The Mission Control
  preview (previews/title.png) must be a frame with the disc fully clear, never a budgeted overlap frame.
  Verified 2026-12-25 on e534871 renders (sideways first, 20 dp vertical pad): title.png disc ~110 px left
  of CADET, halo clear too; 7 tablet/portrait gallery titles all clear of the lettering (portrait slides the
  sun off the right edge). Behind-menu time after e534871 (TitleFramingTest, 2026-12-25): LONE STAR 0.059 /
  0.065 / 0.045 (phone / tablet / portrait), MOON FIELD 0, TIDE RACE 0; all within 0.10. The gallery frame
  title_fly_pressed_sound_off is now taken after the same sun-clear wait as title.png.
- Desktop key-hint bar (tagline_text on an ink plate, bottom centre): must fit inside the window minus
  0.03 U each side; if it does not, wrap to two centred lines (never clip). Hide it when the touch buttons
  are shown (desktop_touch): it collides with the FIRE ring and turn buttons.

## App icon (1.11, CEO-approved original icon, 2026-12-24)
Generated by `art/tools/gen_icon.py` (one geometry list drives the SVG sources, the VectorDrawables and
every PNG; edit the script, never the outputs by hand).
- **Concept:** one bold shape, the Sunward Patrol COURSER rocket (the same sprite paths, scaled), flying
  up-right out of a slingshot swoosh round a small banded ochre world, while a small Murk Bloom watcher
  (lumpy violet blob, one huge eye) stares at it from the upper-left. Original; no emblem, no lettering.
- **Layers (108 dp canvas):** background = full-bleed `space_bg` + seeded `starfield` dots (kept outside
  r 30 of the centre) + three hard-edged 4-point sparkles in `starfield_bright`. Foreground = swoosh,
  planet, flame, rocket, alien. The whole foreground is auto-fitted inside the 66 dp safe circle (r 32.6;
  the generator prints the max radius and must stay <= 33). The visible area is the central 72 dp.
- **Colours:** existing hex only: rocket human_hull / human_accent / human_window / human_dark with a
  1.5 u `hud_human` sticker rim; swoosh `human_shot` cyan on a 6.8 u ink band; planet planet_giant_1 base
  with one _2 and one _3 band, the shared top-left shadow (ink 35%), no ring (icon only: the swoosh takes
  the ring's place; CEO-approved f8f29531, do not add a ring back to the icon planet); flame human_flame / _core (un-inked); alien alien_hull body, alien_eye white,
  alien_accent iris, ink pupil, 1.2 u `hud_alien` sticker rim. No gradients (minSdk 24 VectorDrawable).
- **Line weight:** ink 2.2 u on the 108 canvas (about 1.5 px at 48 px). The alien is small, so its own
  strokes are thinner (body 1.7, eye 1.2, iris 0.7) or the ink swallows the eye white.
- **Read at 48 px:** cream rocket with cobalt nose and fins on navy is the read; the alien reads as a violet
  blob with an acid ring and a pale eye; the planet as an ochre disc. In grayscale the rocket is the
  lightest shape, the alien and planet are mid.
- **Masks:** keep all key content inside the safe circle so circle, squircle and rounded-square masks never
  cut the rocket nose, the alien or the planet. Legacy PNGs: `ic_launcher.png` = rounded square (corner
  16%), `ic_launcher_round.png` = circle, both the central 72 dp of the composite, transparent outside.
- **Themed icon (Android 13+), 1.12, CEO-approved f8f29531:** `<monochrome>` = its own layer,
  `drawable/ic_launcher_monochrome.xml` (source `art/src/icon/icon_monochrome.svg`), not the colour
  foreground (which merged rocket + planet + swoosh into one blob). Rules:
  - One colour: `#FFFFFFFF` fills only, no strokes, no gradients, no clip-paths; the launcher tints it, alpha
    is the only signal. Holes are `fillType="evenOdd"` sub-paths.
  - Cut-out style: four objects (swoosh, planet, rocket, alien) separated by negative space, never touching.
    Gap >= 2.8 u after the fit (about 1.9 px at 48 px); the generator prints every pair's gap.
  - Rocket: solid COURSER silhouette (hull + fins + nozzle), porthole cut out with a glass dot, and a cut
    where the colour nose cone starts. No flame (it would bridge the swoosh and the rocket).
  - Swoosh: the same arc as a filled 3.4 u ribbon, round ends, stopping 3.2 u short of the nozzle.
  - Planet: solid disc (r 8, colour 9) cut into three bands at the colour band lines; still no ring.
  - Alien: solid blob with the eye cut out and a solid pupil looking at the rocket.
  - The colour icon's top fin and nozzle overlap the planet, so in this layer only the rocket is moved 5 u
    along its heading and 2 u away from the planet, at 0.95 scale. Same composition, same fit transform;
    content stays inside the safe circle (max r 32.5).
- **Store icon:** `art/store/icon_512.png`, 512 x 512 32-bit PNG, full square, no rounded corners (Play
  applies its own mask) = `art/src/icon/app_icon.svg`.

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
- DON'T shake the HUD or buttons (only exception: the dud-press shake on your own FIRE / SPECIAL), and never shake on the alien's hits.
- DON'T put orange in any weapon effect, or give a human weapon wobble/blobs or an alien weapon straight dashes or ticks.
- DO give every weapon icon the side's sticker rim (1.5 u of hud_human / hud_alien outside the ink) on its
  main shapes; ring icons skip it (their rings are bright enough and the rim doubles the lines).

## CEO decisions 2026-12-22 (batch a9a7d7f2)
- Theme names "Sunward Patrol" (humans) and "The Murk Bloom" (aliens) confirmed; the alien eye stays acid-green.
- Title lettering in Bangers with a cobalt offset shadow and ink outline; star outer halo at #40 alpha, same size.
- Pick screen is opaque space_bg (ships behind it hidden).
- Two weapon buttons: FIRE (blaster; starburst icon; energy ring in human_shot cyan) and SPECIAL (smaller, above
  FIRE; the picked weapon's icon; one `special_ammo` #FFC233 gold segment per shot left; EMPTY on an ink plate).
  Consistency pass done in bible 1.8 (see "HUD and fleet screens").
