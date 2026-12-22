"""Starship Salamis FLEET BATTLES: 8 ship-type VectorDrawables + SVG sources + preview sheet.

Run: python3 art/tools/gen_fleet.py   (needs pycairo for the preview)
Outputs:
  app/src/main/res/drawable/ship_<side>_<type>.xml   (64dp, viewport 64x64, nose +x, fits r=28)
  art/src/ship_<side>_<type>.svg                      (same path data, source of truth)
  art/previews/fleet_ships.png                        (gameplay size + large, silhouette, grayscale)
Courser and Leechmaw reuse the M1 ship art from gen_ships.py unchanged.
All designs original. Palette must match app/src/main/res/values/art_colors.xml (no new colours).
"""
import math, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_ships import ROOT, INK, SW, P, circle, mirror, parse, write_vd, write_svg, HUMAN, ALIEN

H_HULL, H_ACC, H_WIN, H_DARK = P["human_hull"], P["human_accent"], P["human_window"], P["human_dark"]
A_HULL, A_DARK, A_ACC, A_EYE = P["alien_hull"], P["alien_dark"], P["alien_accent"], P["alien_eye"]

# ------------------------------------------------------------------ HUMANS (Sunward Patrol)
# Straight lines, mirror-symmetric about y=32, pointed nose, fins, porthole/canopy.

# DART: slim needle, tiny swept fins at the very back, cobalt needle tip, long slit canopy. Smallest.
dart_fin = "M28,28.5 L17.5,19 L12.5,20.5 L16,28.5 Z"
DART = [
    ("fin_top", H_ACC, dart_fin),
    ("fin_bottom", H_ACC, mirror(dart_fin)),
    ("nozzle", H_DARK, "M17,29 L12,28 L12,36 L17,35 Z"),
    ("hull", H_HULL, "M55,32 L42,27 L19,27 L16,29.5 L16,34.5 L19,37 L42,37 Z"),
    ("nose_tip", H_ACC, "M55,32 L46,28.5 L46,35.5 Z"),
    ("canopy", H_WIN, "M40,32 L37,29.5 L26,29.5 L26,34.5 L37,34.5 Z"),
]

# COURSER: the all-rounder = the M1 human rocket, unchanged.
COURSER = list(HUMAN)

# LANCER: cigar body, fins at MID-body (not the tail), and a long forward boom with a lance tip.
lancer_fin = "M39,25 L31,12 L25,12.5 L27,25 Z"
LANCER = [
    ("fin_top", H_ACC, lancer_fin),
    ("fin_bottom", H_ACC, mirror(lancer_fin)),
    ("nozzle", H_DARK, "M14,27 L9,25.5 L9,38.5 L14,37 Z"),
    ("boom", H_HULL, "M43,29.5 L53,29.5 L53,34.5 L43,34.5 Z"),
    ("lance_tip", H_ACC, "M58.5,32 L51,27 L51,37 Z"),
    ("hull", H_HULL, "M46,32 L40,25 L16,25 L14,27.5 L14,36.5 L16,39 L40,39 Z"),
    ("nose_band", H_ACC, "M46,32 L40,25 L37,25 L37,39 L40,39 Z"),
    ("porthole", H_ACC, circle(30, 32, 4.5)),
    ("porthole_glass", H_WIN, circle(30, 32, 2.2)),
]

# BULWARK: broad stubby hull, big slab fins standing straight out (not swept), twin nozzles, a collar band that sticks out of the hull.
bul_fin = "M39,22 L35,8.5 L21,9.5 L17,22 Z"
bul_noz = "M14,24 L8.5,22.5 L8.5,30.5 L14,29.5 Z"
BULWARK = [
    ("fin_top", H_ACC, bul_fin),
    ("fin_bottom", H_ACC, mirror(bul_fin)),
    ("nozzle_top", H_DARK, bul_noz),
    ("nozzle_bottom", H_DARK, mirror(bul_noz)),
    ("hull", H_HULL, "M51,32 L45,21.5 L18,21.5 L14,25 L14,39 L18,42.5 L45,42.5 Z"),
    ("nose_cap", H_ACC, "M51,32 L45,21.5 L45,42.5 Z"),
    ("collar", H_ACC, "M43,18 L38,18 L38,46 L43,46 Z"),
    ("porthole", H_ACC, circle(27, 32, 6)),
    ("porthole_glass", H_WIN, circle(27, 32, 3)),
]

# ------------------------------------------------------------------ ALIENS (The Murk Bloom)
# Curves only, lopsided, never pointed, never fins; every type has an acid eye.

# SPORELING: a lopsided puffball cluster of five sacs of different sizes, one small eye. Smallest.
SPORELING = [
    ("sac_rear_top", A_HULL, circle(23, 23.5, 6.5)),
    ("sac_rear_low", A_DARK, circle(21.5, 39.5, 5)),
    ("sac_low", A_HULL, circle(33.5, 44, 6.5)),
    ("sac_top", A_HULL, circle(41.5, 18.5, 4.5)),
    ("sac_main", A_HULL, circle(35, 30.5, 10.5)),
    ("glow_rear", A_ACC, circle(22, 22.5, 2)),
    ("glow_low", A_ACC, circle(32.5, 46, 1.8)),
    ("eye", A_EYE, circle(39.5, 29, 5.5, 5)),
    ("iris", A_ACC, circle(41, 29, 3.2)),
    ("pupil", INK, circle(41.6, 29, 0.8, 2.2)),
]

# LEECHMAW: the all-rounder = the M1 alien, unchanged.
LEECHMAW = list(ALIEN)

# BLINKER: one huge eye pushed out front on a curved neck, small lumpy body + a tendril behind.
BLINKER = [
    ("tendril", A_DARK, "M16,40 C13,43 13,47 10,46 C11,51 17,50 21,44 Z"),
    ("body", A_HULL, "M28,33 C29,25 24,22 18,24 C12,26 10,33 12,39 C14,45 21,46 25,42 C27,40 27.5,37 28,33 Z"),
    ("pod", A_DARK, circle(16, 22, 4)),
    ("pod_glow", A_ACC, circle(15.5, 21.5, 1.5)),
    ("neck", A_DARK, "M24,29 C28,25 33,25 36,27 C36,30 36,33 36,36 C32,34 28,35 25,38 Z"),
    ("socket", A_HULL, circle(43, 31, 13.5, 13)),
    ("eye", A_EYE, circle(44, 31, 10.5, 10)),
    ("iris", A_ACC, circle(46, 31, 7)),
    ("pupil", INK, circle(47.5, 31, 2, 5)),
    ("lid", A_DARK, "M32,25 C34,16 47,14 54,22 C50,21 44,20 38,22 C35,23 33,24 32,25 Z"),
]

# WAILBELL: a broad bell / jelly cap, dome forward, ragged mantle at the back, four uneven trailing
# frills, two small eyes, one glow spot. Bulkiest.
WAILBELL = [
    ("frill_1", A_DARK, "M24,15 C18,13 15,19 11,17 C11,22 16,21 23,20 Z"),
    ("frill_2", A_HULL, "M23,25 C15,23 12,30 6.5,28 C8,34 14,33 23,31 Z"),
    ("frill_3", A_DARK, "M23,35 C15,35 13,42 7.5,40.5 C10,46 16,45 23,40 Z"),
    ("frill_4", A_HULL, "M24,45 C19,47 18,51 14.5,50.5 C16,54 21,53 26,49 Z"),
    ("bell", A_HULL, "M23,10 C42,4 58,15 57.5,31 C57,47 43,59 24,53 "
                     "C27,49 22,46 25,42 C21,38 26,34 22,30 C26,25 21,21 25,17 C22,15 22,12 23,10 Z"),
    ("mantle", A_DARK, "M31,10 C37,20 38,42 32,55 C29,54 27,54 24,53 C27,49 22,46 25,42 C21,38 26,34 22,30 "
                       "C26,25 21,21 25,17 C22,15 22,12 23,10 C26,9 28,9.5 31,10 Z"),
    ("glow_top", A_ACC, circle(43, 15.5, 2.3)),
    ("eye_big", A_EYE, circle(48, 26, 5, 4.8)),
    ("iris_big", A_ACC, circle(49.3, 26, 2.8)),
    ("eye_small", A_EYE, circle(46, 39, 3.6, 3.4)),
    ("iris_small", A_ACC, circle(47, 39, 1.9)),
]

SHIPS = [  # (file name, side, type label, special, layers, note)
    ("ship_human_dart", "human", "DART", "GUM MORTAR", DART, "slim needle scout with tiny swept fins."),
    ("ship_human_courser", "human", "COURSER", "GRAVITY HOUND", COURSER, "finned bullet rocket (all-rounder)."),
    ("ship_human_lancer", "human", "LANCER", "RAY LANCE", LANCER, "gunship: mid fins, forward lance boom."),
    ("ship_human_bulwark", "human", "BULWARK", "JOLT RING", BULWARK, "heavy: broad hull, wide fins, collar, twin nozzles."),
    ("ship_alien_sporeling", "alien", "SPORELING", "SPORE GOBS", SPORELING, "lopsided puffball of spore sacs."),
    ("ship_alien_leechmaw", "alien", "LEECHMAW", "LEECH SEEKER", LEECHMAW, "lopsided organic eye-ship (all-rounder)."),
    ("ship_alien_blinker", "alien", "BLINKER", "GLARE BEAM", BLINKER, "gunship: one huge eye on a neck."),
    ("ship_alien_wailbell", "alien", "WAILBELL", "SHRIEK RING", WAILBELL, "heavy: bell cap with trailing frills."),
]

# ------------------------------------------------------------------ checks
def max_radius(layers):
    return max(math.hypot(x-32, y-32) for _, _, d in layers for poly in parse(d) for x, y in poly) + SW/2

# ------------------------------------------------------------------ cairo preview
def hexrgb(h):
    h = h.lstrip("#"); return tuple(int(h[i:i+2], 16)/255 for i in (0, 2, 4))

def trace(ctx, d):
    toks = re.findall(r"[MLCZ]|-?\d+\.?\d*", d); i = 0; cmd = None
    while i < len(toks):
        t = toks[i]
        if t in "MLCZ":
            cmd = t; i += 1
            if t == "Z": ctx.close_path()
            continue
        if cmd == "M": ctx.move_to(float(toks[i]), float(toks[i+1])); i += 2; cmd = "L"
        elif cmd == "L": ctx.line_to(float(toks[i]), float(toks[i+1])); i += 2
        elif cmd == "C": ctx.curve_to(*[float(x) for x in toks[i:i+6]]); i += 6

def draw_ship(ctx, layers, cx, cy, px, ang=0.0, mode="color"):
    """Draw a 64-unit ship box at px pixels, centred at (cx, cy), rotated ang degrees."""
    import cairo
    ctx.save(); ctx.translate(cx, cy); ctx.rotate(math.radians(ang)); ctx.scale(px/64, px/64); ctx.translate(-32, -32)
    ctx.set_line_join(cairo.LINE_JOIN_ROUND); ctx.set_line_cap(cairo.LINE_CAP_ROUND)
    for _, fill, d in layers:
        ctx.new_path(); trace(ctx, d)
        ctx.set_source_rgb(*((0, 0, 0) if mode == "sil" else hexrgb(fill))); ctx.fill_preserve()
        ctx.set_line_width(SW); ctx.set_source_rgb(*((0, 0, 0) if mode == "sil" else hexrgb(INK))); ctx.stroke()
    ctx.restore()

def text(ctx, s, x, y, size, col="#F4ECD8"):
    import cairo
    ctx.select_font_face("Roboto Condensed", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(size); ctx.set_source_rgb(*hexrgb(col)); ctx.move_to(x, y); ctx.show_text(s)

def starfield(ctx, x, y, w, h, n, seed):
    import random; rnd = random.Random(seed)
    for _ in range(n):
        sx, sy = x + rnd.random()*w, y + rnd.random()*h; r = rnd.choice([0.6, 0.6, 0.9, 0.9, 1.4])
        ctx.new_path(); ctx.set_source_rgb(*hexrgb("#FFFFFF" if r > 1 else "#CFD8FF")); ctx.arc(sx, sy, r, 0, 2*math.pi); ctx.fill()

def sil_mask(layers, px=60):
    """Binary silhouette at px (for the within-side overlap check)."""
    import cairo
    s = cairo.ImageSurface(cairo.FORMAT_A8, px, px); c = cairo.Context(s)
    draw_ship(c, layers, px/2, px/2, px, 0, "sil")
    data = s.get_data(); st = s.get_stride()
    return [[data[yy*st+xx] > 127 for xx in range(px)] for yy in range(px)]

def iou(a, b):
    i = u = 0
    for ra, rb in zip(a, b):
        for p, q in zip(ra, rb): i += p and q; u += p or q
    return i / u

def mean_value(layers, px=60):
    """Mean luminance (0-255) of the ship's own pixels, for the light-human / dark-alien rule."""
    import cairo
    s = cairo.ImageSurface(cairo.FORMAT_ARGB32, px, px); c = cairo.Context(s)
    draw_ship(c, layers, px/2, px/2, px); data = s.get_data(); st = s.get_stride(); tot = n = 0
    for yy in range(px):
        for xx in range(px):
            b, g, r, a = data[yy*st+4*xx:yy*st+4*xx+4]
            if a > 250 and r + g + b > 120: tot += 0.299*r + 0.587*g + 0.114*b; n += 1
    return tot / n

def preview(out):
    import cairo
    W, H = 1600, 1040
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, W, H); ctx = cairo.Context(surf)
    ctx.set_source_rgb(*hexrgb("#0B0E26")); ctx.paint(); starfield(ctx, 0, 0, W, H, 420, 7)
    text(ctx, "STARSHIP SALAMIS  FLEET SHIP TYPES  (bible 1.7)   large = 192 px box, gameplay = 60 px box, 1 px = 1 px", 20, 32, 20)
    for row, side in enumerate(["human", "alien"]):
        y0 = 60 + row*300
        ships = [s for s in SHIPS if s[1] == side]
        text(ctx, "SUNWARD PATROL (humans)" if side == "human" else "THE MURK BLOOM (aliens)", 20, y0 + 16, 18,
             "#8FC4FF" if side == "human" else "#C6F03A")
        for k, (fn, _, label, special, layers, _) in enumerate(ships):
            x0 = 20 + k*395
            # hit circle (r=28 of 64) as a faint ring for scale
            ctx.new_path(); ctx.set_source_rgb(*hexrgb("#1A1A44")); ctx.set_line_width(1)
            ctx.arc(x0+110, y0+130, 28*192/64, 0, 2*math.pi); ctx.stroke()
            draw_ship(ctx, layers, x0+110, y0+130, 192)
            draw_ship(ctx, layers, x0+265, y0+105, 60)
            draw_ship(ctx, layers, x0+335, y0+105, 60, -120)
            draw_ship(ctx, layers, x0+300, y0+170, 60, 150)
            text(ctx, label, x0+20, y0+252, 20); text(ctx, "special: " + special, x0+20, y0+274, 15, "#8E96C8")
    # gameplay lineup: all 8 at 60 px, mixed headings, as they would meet in a bout
    y = 680; text(ctx, "Gameplay size, mixed headings (60 px box; hit circle ~26 px radius):", 20, y, 17)
    for k, s in enumerate(SHIPS):
        draw_ship(ctx, s[4], 60 + k*80, y+55, 60, [0, 35, 200, 300, 180, 20, 140, 260][k])
    # silhouettes on white
    text(ctx, "Silhouettes 60 px:", 700, y, 17)
    ctx.set_source_rgb(1, 1, 1); ctx.rectangle(700, y+12, 880, 90); ctx.fill()
    for k, s in enumerate(SHIPS):
        draw_ship(ctx, s[4], 745 + k*108, y+57, 60, 0, "sil")
    # grayscale strip (rendered then desaturated)
    y = 830; text(ctx, "Grayscale value check (60 px and 96 px):", 20, y, 17)
    gs = cairo.ImageSurface(cairo.FORMAT_RGB24, 1560, 180); g = cairo.Context(gs)
    g.set_source_rgb(*hexrgb("#0B0E26")); g.paint()
    for k, s in enumerate(SHIPS):
        draw_ship(g, s[4], 50 + k*195, 60, 60); draw_ship(g, s[4], 130 + k*195, 120, 96)
    gs.flush(); d = gs.get_data(); st = gs.get_stride()
    for yy in range(180):
        for xx in range(1560):
            o = yy*st + 4*xx; v = int(0.299*d[o+2] + 0.587*d[o+1] + 0.114*d[o])
            d[o] = d[o+1] = d[o+2] = v
    gs.mark_dirty(); ctx.set_source_surface(gs, 20, y+12); ctx.paint()
    os.makedirs(os.path.dirname(out), exist_ok=True); surf.write_to_png(out); print("wrote", out)

if __name__ == "__main__":
    for fn, side, label, special, layers, note in SHIPS:
        m = max_radius(layers)
        print(f"{fn:24s} max radius incl stroke {m:5.2f}  shapes {len(layers):2d}  mean value {mean_value(layers):5.1f}")
        assert m <= 28.0, fn
        theme = "Sunward Patrol" if side == "human" else "The Murk Bloom"
        write_vd(fn, layers, f"{side.upper()} side, theme {theme}, fleet type {label} (special {special}): {note}")
        write_svg(fn, layers, f"{side.upper()} ship type {label}, theme {theme}.")
    masks = {s[0]: sil_mask(s[4]) for s in SHIPS}
    for side in ("human", "alien"):
        names = [s[0] for s in SHIPS if s[1] == side]
        for i in range(len(names)):
            for j in range(i+1, len(names)):
                print(f"silhouette IoU {names[i][5:]:>16s} vs {names[j][5:]:<16s} {iou(masks[names[i]], masks[names[j]]):.2f}")
    preview(f"{ROOT}/art/previews/fleet_ships.png")
