# Starship Salamis: art bible

Version 1.0 (2026-12-21) · Owner: artist · Status: draft, pending Jason's review.
Colour values live in `app/src/main/res/values/art_colors.xml` (the code reads these; keep both in sync).

## Style in 5 lines
1. Pulp space-serial comic book (1930s-50s feel): bold dark ink outlines on every shape, flat bright fills.
2. Top-down view, ships drawn nose-right (+x), centred, inside a radius-28 circle of a 64x64 canvas.
3. Big simple shapes: each ship must read at 40-50 px on a phone. Max ~8 shapes per ship, no tiny details.
4. Humans = light, clean, symmetric, hard-edged. Aliens = mid-dark, organic, lopsided, soft-edged.
5. Deep navy space, crisp starfield, one hot comic-book star in the middle. Everything is original.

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
  spacing +0.05. Hull shown as 5 pips (human: small cream-blue rockets or squares; alien: round dots).
- **Titles / win-lose:** "Bangers" (SIL OFL, Google Fonts) for the pulp comic headline; fall back to
  `sans-serif-condensed` bold italic if the font is not bundled. Headline gets a 3 dp ink outline.
- **Buttons:** circles, 3 dp outline, simple glyphs (rotate arrows, flame, starburst), no text.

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
