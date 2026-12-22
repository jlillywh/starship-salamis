"""Starship Salamis M3 weapon icons: 8 VectorDrawables + SVG sources + preview sheet.

Run: python3 art/tools/gen_weapons.py   (needs pycairo for the preview; PIL not needed)
Outputs:
  app/src/main/res/drawable/weapon_<side>_<kind>.xml   (64dp, viewport 64x64)
  art/src/weapon_<side>_<kind>.svg                      (same path data, source of truth)
  art/previews/weapon_icons.png                         (48 dp + 96 dp, silhouette, grayscale, card mock)
All designs original. Palette must match app/src/main/res/values/art_colors.xml.
"""
import math, os, re

ROOT = "/home/jason/Documents/gravity-run"
INK = "#15101F"; SW = 2.5
RIM_W = SW + 3.0          # sticker rim: 1.5 u of side colour outside the ink line
RIM = {"human": "#8FC4FF", "alien": "#C6F03A"}   # = hud_human / hud_alien

P = dict(  # bible hex values (art_colors.xml)
    human_hull="#F4ECD8", human_accent="#2F5BE0", human_window="#BFE6FF", human_dark="#3B4160",
    alien_hull="#9A36B8", alien_dark="#5E1F78", alien_accent="#C6F03A", alien_eye="#F2FFD6",
    rock="#9C948A", rock_dark="#6E675F",
    glue_human_1="#7286C2", glue_human_2="#E4ECFF",
    glue_alien_1="#9C45CC", glue_alien_2="#C6F03A",
    seeker_human_body="#F4ECD8", seeker_human_glow="#8FE3FF",
    seeker_alien_body="#B45CDB", seeker_alien_glow="#C6F03A",
    beam_human_core="#F7FCFF", beam_human_glow="#6FD8FF",
    beam_alien_core="#F2FFD6", beam_alien_glow="#C6F03A",
    burst_human="#8FC4FF", burst_alien="#D77BFF",
)

f = lambda v: ("%.2f" % v).rstrip("0").rstrip(".")
K = 0.5523

def circle(cx, cy, rx, ry=None):
    ry = rx if ry is None else ry
    kx, ky = rx*K, ry*K
    return (f"M{f(cx+rx)},{f(cy)} C{f(cx+rx)},{f(cy+ky)} {f(cx+kx)},{f(cy+ry)} {f(cx)},{f(cy+ry)} "
            f"C{f(cx-kx)},{f(cy+ry)} {f(cx-rx)},{f(cy+ky)} {f(cx-rx)},{f(cy)} "
            f"C{f(cx-rx)},{f(cy-ky)} {f(cx-kx)},{f(cy-ry)} {f(cx)},{f(cy-ry)} "
            f"C{f(cx+kx)},{f(cy-ry)} {f(cx+rx)},{f(cy-ky)} {f(cx+rx)},{f(cy)} Z")

def poly(pts, close=True):
    s = "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts)
    return s + (" Z" if close else "")

def rot(pts, ang_deg, cx=0, cy=0, dx=0, dy=0):
    a = math.radians(ang_deg); c, s = math.cos(a), math.sin(a)
    return [(cx + dx + (x*c - y*s), cy + dy + (x*s + y*c)) for x, y in pts]

def smooth(pts, closed=True):
    """Catmull-Rom through pts -> cubic Bezier path (organic alien shapes)."""
    n = len(pts); out = [f"M{f(pts[0][0])},{f(pts[0][1])}"]
    rng = range(n) if closed else range(n-1)
    for i in rng:
        p0 = pts[(i-1) % n] if closed or i > 0 else pts[0]
        p1 = pts[i]; p2 = pts[(i+1) % n]
        p3 = pts[(i+2) % n] if closed or i+2 < n else pts[-1]
        c1 = (p1[0] + (p2[0]-p0[0])/6, p1[1] + (p2[1]-p0[1])/6)
        c2 = (p2[0] - (p3[0]-p1[0])/6, p2[1] - (p3[1]-p1[1])/6)
        out.append(f"C{f(c1[0])},{f(c1[1])} {f(c2[0])},{f(c2[1])} {f(p2[0])},{f(p2[1])}")
    return " ".join(out) + (" Z" if closed else "")

def blob(cx, cy, r, terms, n=14, rot0=0.0, sx=1.0, sy=1.0):
    """Lumpy closed curve: r(a) = r * (1 + sum(amp*cos(k*a + ph)))."""
    pts = []
    for i in range(n):
        a = rot0 + 2*math.pi*i/n
        rr = r * (1 + sum(A*math.cos(k*a + ph) for A, k, ph in terms))
        pts.append((cx + sx*rr*math.cos(a), cy + sy*rr*math.sin(a)))
    return smooth(pts)

def annulus_arc(cx, cy, r_in, r_out, a0, a1, wob=None, steps=None):
    """Filled ring segment from angle a0 to a1 (deg). wob(a) adds radius (organic)."""
    steps = steps or max(4, int(abs(a1-a0)/12))
    w = wob or (lambda a: 0.0)
    outer, inner = [], []
    for i in range(steps+1):
        a = math.radians(a0 + (a1-a0)*i/steps)
        outer.append((cx + (r_out+w(a))*math.cos(a), cy + (r_out+w(a))*math.sin(a)))
        inner.append((cx + (r_in+w(a))*math.cos(a), cy + (r_in+w(a))*math.sin(a)))
    if wob is None:  # engineered: true arcs via SVG A is not in our parser; dense polyline is fine
        return poly(outer + inner[::-1])
    return smooth(outer + inner[::-1]) if False else poly(outer + inner[::-1])

def ring(cx, cy, r_in, r_out):
    return circle(cx, cy, r_out) + " " + circle(cx, cy, r_in)

def L(name, fill, d, sw=SW, rim=True, evenodd=False, stroke=INK):
    return dict(n=name, fill=fill, d=d, sw=sw, rim=rim, evenodd=evenodd, stroke=stroke)

# ---------------------------------------------------------------- HUMAN (Sunward Patrol)
def human_glue():
    # GUM MORTAR: squat cobalt mortar on a base plate, lobbing one big gum ball up-right.
    barrel = rot([(-5.5, 0), (-6.5, -21), (6.5, -21), (5.5, 0)], 40, 18, 48)
    lip = rot([(-8, -19), (-8, -25), (8, -25), (8, -19)], 40, 18, 48)
    band = rot([(-6, -8), (-6.3, -12.5), (6.3, -12.5), (6, -8)], 40, 18, 48)
    return [
        L("base", P["human_dark"], poly([(5, 57), (32, 57), (28, 49), (9, 49)])),
        L("barrel", P["human_accent"], poly(barrel)),
        L("band", P["human_hull"], poly(band), rim=False),
        L("lip", P["human_hull"], poly(lip)),
        L("ball", P["glue_human_1"], circle(47, 17, 10)),
        L("ball_shine", P["glue_human_2"], poly([(41.5, 15.5), (43.5, 11.3), (47.5, 10), (45.5, 14)]), sw=1.5, rim=False),
    ]

def human_seeker():
    # GRAVITY HOUND: finned cream missile that has just swung round a small planet (straight cyan wake dashes).
    s = 1.2
    body = [(13*s, 0), (6*s, -4*s), (-9*s, -4*s), (-9*s, 4*s), (6*s, 4*s)]
    nose = [(13*s, 0), (6*s, -4*s), (6*s, 4*s)]
    fin1 = [(-3*s, -4*s), (-11*s, -10*s), (-12*s, -4*s)]
    fin2 = [(-3*s, 4*s), (-11*s, 10*s), (-12*s, 4*s)]
    flame = [(-9*s, -2.6*s), (-16*s, 0), (-9*s, 2.6*s)]
    A, X, Y = -38, 43, 21
    wake = []
    for i, t in enumerate([150, 195, 240]):   # straight tangent dashes on an arc round the planet
        a = math.radians(t); R = 15.5
        cx, cy = 21 + R*math.cos(a), 43 + R*math.sin(a)
        tx, ty = -math.sin(a), math.cos(a); hl, hw = 3.4, 1.3
        nx, ny = math.cos(a), math.sin(a)
        dash = [(cx - tx*hl - nx*hw, cy - ty*hl - ny*hw), (cx + tx*hl - nx*hw, cy + ty*hl - ny*hw),
                (cx + tx*hl + nx*hw, cy + ty*hl + ny*hw), (cx - tx*hl + nx*hw, cy - ty*hl + ny*hw)]
        wake.append(L(f"wake{i}", P["seeker_human_glow"], poly(dash), sw=2))
    return [
        L("planet", P["rock"], circle(21, 43, 9)),
        L("planet_crater", P["rock_dark"], circle(18.5, 45, 2.8), sw=1.5, rim=False),
        *wake,
        L("flame", P["seeker_human_glow"], poly(rot(flame, A, X, Y))),
        L("fin_a", P["human_accent"], poly(rot(fin1, A, X, Y))),
        L("fin_b", P["human_accent"], poly(rot(fin2, A, X, Y))),
        L("body", P["seeker_human_body"], poly(rot(body, A, X, Y))),
        L("nose", P["human_accent"], poly(rot(nose, A, X, Y)), rim=False),
    ]

def human_beam():
    # RAY LANCE: boxy cobalt emitter with cooling fins, a dead-straight beam, a 4-point hit flash.
    flash = []
    for i in range(8):
        a = math.radians(45*i); r = 8 if i % 2 == 0 else 2.8
        flash.append((51.5 + r*math.cos(a), 32 + r*math.sin(a)))
    return [
        L("fin_top", P["human_accent"], poly([(9, 24), (13, 17), (19, 17), (19, 24)])),
        L("fin_bottom", P["human_accent"], poly([(9, 40), (13, 47), (19, 47), (19, 40)])),
        L("emitter", P["human_hull"], poly([(6, 24), (21, 24), (25, 28), (25, 36), (21, 40), (6, 40)])),
        L("emitter_band", P["human_accent"], poly([(11, 24), (15, 24), (15, 40), (11, 40)]), rim=False),
        L("beam", P["beam_human_glow"], poly([(25, 28.5), (49, 28.5), (49, 35.5), (25, 35.5)])),
        L("beam_core", P["beam_human_core"], poly([(26, 31), (48, 31), (48, 33), (26, 33)]), sw=0, rim=False),
        L("flash", P["beam_human_core"], poly(flash)),
    ]

def human_burst():
    # JOLT RING: cobalt hub, one solid ring, and an outer ring cut into 4 equal engineered arcs.
    # Rings get no sticker rim (they are already high-contrast and the rim doubled their lines).
    arcs = [L(f"halo{i}", P["burst_human"], annulus_arc(32, 32, 22.5, 27.5, 90*i + 12, 90*i + 78), rim=False) for i in range(4)]
    return [
        *arcs,
        L("ring", P["burst_human"], ring(32, 32, 12.5, 17.5), evenodd=True, rim=False),
        L("hub", P["human_accent"], circle(32, 32, 7)),
        L("hub_glass", P["human_hull"], circle(32, 32, 3), rim=False),
    ]

def alien_glue():
    # SPORE GOBS: a lopsided spore sac with an acid mouth, spitting one big lumpy gob with a drip.
    return [
        L("sac", P["alien_dark"], blob(19, 45, 12, [(0.10, 3, 0.4), (0.06, 5, 1.9)], n=12, rot0=0.3, sx=1.05, sy=0.9)),
        L("sac_spot", P["alien_hull"], circle(14, 48, 3.4), rim=False),
        L("mouth", P["alien_accent"], blob(27.5, 36.5, 4.2, [(0.18, 2, 0.7)], n=8, rot0=0.2), rim=False),
        L("gob_small", P["glue_alien_1"], blob(36.5, 27, 3.6, [(0.15, 3, 0.2)], n=8)),
        L("gob", P["glue_alien_1"], blob(47, 17, 10, [(0.13, 3, 1.0), (0.07, 5, 0.3)], n=12, rot0=0.25)),
        L("spore1", P["glue_alien_2"], circle(43.5, 14, 2.6), sw=1.5, rim=False),
        L("spore2", P["glue_alien_2"], circle(50.5, 21, 1.9), sw=1.5, rim=False),
    ]

def alien_seeker():
    # LEECH SEEKER: a fat fused-segment larva curling round the same small planet, acid eye up front.
    segs = [(25, 53, 4.2), (34.5, 51.5, 5.4), (43, 45, 6.6), (47, 32.5, 7.6), (45.5, 20, 9)]
    out = [L("planet", P["rock"], circle(20, 33, 8.5)),
           L("planet_crater", P["rock_dark"], circle(17.5, 35, 2.6), sw=1.5, rim=False)]
    for i, (x, y, r) in enumerate(segs):
        out.append(L(f"seg{i}", P["seeker_alien_body"], blob(x, y, r, [(0.08, 3, i*1.3)], n=8, rot0=i)))
    out += [
        L("eye", P["seeker_alien_glow"], circle(49, 17.5, 3.8, 3.4), sw=2, rim=False),
        L("pupil", INK, circle(49.8, 17.3, 1.0, 2.1), sw=0, rim=False),
        L("mouth", P["alien_dark"], blob(40.5, 16.5, 2.8, [(0.2, 2, 0.5)], n=7), sw=1.8, rim=False),
        L("spot", P["alien_dark"], circle(44.5, 43.5, 2), sw=1.5, rim=False),
    ]
    return out

def alien_beam():
    # GLARE BEAM: a huge lidded eye glaring a widening, rippling acid ray to the right.
    up, lo = [], []
    for i in range(7):
        x = 24 + i*4.8; h = 3 + i*1.9 + (1.2 if i % 2 else -0.4)
        up.append((x, 30.5 - h)); lo.append((x + 1.7, 33 + h*0.85 + (0.8 if i % 3 == 1 else 0)))
    ray = smooth(up + [(57, 16), (57.5, 46)] + lo[::-1][:-1], closed=True)
    core = poly([(25, 30.5), (53, 25.5), (54, 35.5), (25, 33)])
    return [
        L("ray", P["beam_alien_glow"], ray),
        L("ray_core", P["beam_alien_core"], core, sw=0, rim=False),
        L("lid", P["alien_hull"], blob(17, 32, 12.2, [(0.09, 3, 2.2), (0.05, 2, 0.6)], n=12, rot0=0.4, sx=1.0, sy=0.92)),
        L("eye", P["alien_eye"], circle(18.5, 31.5, 8, 7.4)),
        L("iris", P["alien_accent"], circle(21, 31.5, 4.6)),
        L("pupil", INK, circle(22, 31.5, 1.1, 3.2), sw=0, rim=False),
        L("lid_spot", P["alien_dark"], circle(9, 41, 2.6), sw=1.5, rim=False),
    ]

def alien_burst():
    # SHRIEK RING: a screaming violet head inside one wobbly broken ring and two uneven outer wave scraps.
    wob1 = lambda a: 1.3*math.sin(5*a + 0.7)
    wob2 = lambda a: 1.6*math.sin(4*a + 2.0)
    out = [L(f"wave{i}", P["burst_alien"], annulus_arc(32, 32, 22, 27, a0, a1, wob=wob2, steps=14), rim=False)
           for i, (a0, a1) in enumerate([(-50, 60), (150, 250)])]
    out += [
        L("ring", P["burst_alien"], annulus_arc(32, 32, 14, 18.5, 75, 395, wob=wob1, steps=30), rim=False),
        L("head", P["alien_hull"], blob(31, 31.5, 9.5, [(0.1, 3, 0.9), (0.06, 4, 2.0)], n=10, rot0=0.2)),
        L("maw", P["alien_dark"], blob(33, 34, 4.4, [(0.15, 2, 0.3)], n=8, sy=1.3)),
        L("maw_glow", P["alien_accent"], circle(27, 27.5, 2), sw=1.5, rim=False),
    ]
    return out

ICONS = {
    ("human", "glue"): (human_glue, "GUM MORTAR: mortar lobbing a gum ball."),
    ("human", "seeker"): (human_seeker, "GRAVITY HOUND: finned missile swinging round a planet."),
    ("human", "beam"): (human_beam, "RAY LANCE: emitter, straight beam, hit flash."),
    ("human", "burst"): (human_burst, "JOLT RING: hub, solid ring, 4 engineered arcs."),
    ("alien", "glue"): (alien_glue, "SPORE GOBS: spore sac spitting a lumpy spore gob."),
    ("alien", "seeker"): (alien_seeker, "LEECH SEEKER: segmented larva curling round a planet."),
    ("alien", "beam"): (alien_beam, "GLARE BEAM: lidded eye glaring a widening rippling ray."),
    ("alien", "burst"): (alien_burst, "SHRIEK RING: screaming head in a wobbly broken ring + wave scraps."),
}

# ---------------------------------------------------------------- writers
def write_vd(side, kind, layers, note):
    name = f"weapon_{side}_{kind}"
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           f'<!-- {side.upper()} weapon icon, {note} Generated by art/tools/gen_weapons.py from art/src/{name}.svg. Original design. -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="64dp" android:height="64dp"',
           '    android:viewportWidth="64" android:viewportHeight="64">']
    for l in layers:  # sticker rim pass first, in the side's HUD colour
        if l["rim"]:
            out.append(f'    <!-- rim: {l["n"]} -->')
            out.append(f'    <path android:strokeColor="{RIM[side]}" android:strokeWidth="{f(RIM_W)}"')
            out.append('        android:strokeLineJoin="round" android:strokeLineCap="round"')
            out.append(f'        android:pathData="{l["d"]}" />')
    for l in layers:
        out.append(f'    <!-- {l["n"]} -->')
        attrs = f'android:fillColor="{l["fill"]}"'
        if l["sw"] > 0:
            attrs += f' android:strokeColor="{l["stroke"]}" android:strokeWidth="{f(l["sw"])}"'
        out.append(f'    <path {attrs}')
        extra = '        android:strokeLineJoin="round" android:strokeLineCap="round"'
        if l["evenodd"]: extra += ' android:fillType="evenOdd"'
        out.append(extra)
        out.append(f'        android:pathData="{l["d"]}" />')
    out.append('</vector>')
    p = f"{ROOT}/app/src/main/res/drawable/{name}.xml"
    open(p, "w").write("\n".join(out) + "\n")

def write_svg(side, kind, layers, note):
    name = f"weapon_{side}_{kind}"
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           f'<!-- Starship Salamis {side} weapon icon: {note} Source of truth for app/src/main/res/drawable/{name}.xml. Original design. -->',
           '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">']
    for l in layers:
        if l["rim"]:
            out.append(f'  <path id="rim_{l["n"]}" fill="none" stroke="{RIM[side]}" stroke-width="{f(RIM_W)}" stroke-linejoin="round" stroke-linecap="round" d="{l["d"]}"/>')
    for l in layers:
        st = f'stroke="{l["stroke"]}" stroke-width="{f(l["sw"])}"' if l["sw"] > 0 else 'stroke="none"'
        fr = ' fill-rule="evenodd"' if l["evenodd"] else ''
        out.append(f'  <path id="{l["n"]}" fill="{l["fill"]}"{fr} {st} stroke-linejoin="round" stroke-linecap="round" d="{l["d"]}"/>')
    out.append('</svg>')
    os.makedirs(f"{ROOT}/art/src", exist_ok=True)
    open(f"{ROOT}/art/src/{name}.svg", "w").write("\n".join(out) + "\n")

# ---------------------------------------------------------------- cairo preview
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

def draw_icon(ctx, side, layers, x, y, px, mode="color"):
    import cairo
    ctx.save(); ctx.translate(x, y); ctx.scale(px/64, px/64)
    ctx.set_line_join(cairo.LINE_JOIN_ROUND); ctx.set_line_cap(cairo.LINE_CAP_ROUND)
    for l in layers:
        if l["rim"]:
            ctx.new_path(); trace(ctx, l["d"]); ctx.set_line_width(RIM_W)
            ctx.set_source_rgb(*((0, 0, 0) if mode == "sil" else hexrgb(RIM[side]))); ctx.stroke()
    for l in layers:
        ctx.new_path(); trace(ctx, l["d"])
        ctx.set_fill_rule(cairo.FILL_RULE_EVEN_ODD if l["evenodd"] else cairo.FILL_RULE_WINDING)
        ctx.set_source_rgb(*((0, 0, 0) if mode == "sil" else hexrgb(l["fill"]))); ctx.fill_preserve()
        if l["sw"] > 0:
            ctx.set_line_width(l["sw"]); ctx.set_source_rgb(*((0, 0, 0) if mode == "sil" else hexrgb(l["stroke"]))); ctx.stroke()
        ctx.new_path()
    ctx.restore()

def check_bounds(name, layers):
    pts = [(float(a), float(b)) for l in layers for a, b in re.findall(r"(-?\d+\.?\d*),(-?\d+\.?\d*)", l["d"])]
    m = max(max(abs(x-32), abs(y-32)) for x, y in pts) + RIM_W/2
    assert m <= 32.0, f"{name} spills the 64 box: {m:.1f}"
    return m

def text(ctx, s, x, y, size, col="#F4ECD8", bold=True):
    import cairo
    ctx.select_font_face("Roboto Condensed", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD if bold else cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(size); ctx.set_source_rgb(*hexrgb(col)); ctx.move_to(x, y); ctx.show_text(s)

def rrect(ctx, x, y, w, h, r):
    ctx.new_path(); ctx.arc(x+w-r, y+r, r, -math.pi/2, 0); ctx.arc(x+w-r, y+h-r, r, 0, math.pi/2)
    ctx.arc(x+r, y+h-r, r, math.pi/2, math.pi); ctx.arc(x+r, y+r, r, math.pi, 1.5*math.pi); ctx.close_path()

def preview(icons):
    import cairo
    W, H = 1400, 900
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, W, H); ctx = cairo.Context(surf)
    ctx.set_source_rgb(*hexrgb("#0B0E26")); ctx.paint()
    text(ctx, "STARSHIP SALAMIS M3 WEAPON ICONS  (1 dp = 1 px here; 96 dp and 48 dp on the card colour #1E2448)", 20, 30, 20)
    kinds = ["glue", "seeker", "beam", "burst"]
    names = {("human", "glue"): "GUM MORTAR", ("human", "seeker"): "GRAVITY HOUND", ("human", "beam"): "RAY LANCE",
             ("human", "burst"): "JOLT RING", ("alien", "glue"): "SPORE GOBS", ("alien", "seeker"): "LEECH SEEKER",
             ("alien", "beam"): "GLARE BEAM", ("alien", "burst"): "SHRIEK RING"}
    for r, side in enumerate(["human", "alien"]):
        y0 = 50 + r*190
        ctx.set_source_rgb(*hexrgb("#1E2448")); ctx.rectangle(10, y0, 830, 175); ctx.fill()
        text(ctx, side.upper(), 18, y0 + 20, 16, RIM[side])
        for c, kind in enumerate(kinds):
            x0 = 20 + c*205
            draw_icon(ctx, side, icons[(side, kind)], x0, y0 + 30, 96)
            draw_icon(ctx, side, icons[(side, kind)], x0 + 110, y0 + 54, 48)
            text(ctx, names[(side, kind)], x0, y0 + 160, 15)
    # silhouettes + grayscale (48 dp)
    y0 = 440
    ctx.set_source_rgb(1, 1, 1); ctx.rectangle(10, y0, 830, 150); ctx.fill()
    text(ctx, "SILHOUETTE 48 dp", 18, y0 + 18, 14, "#15101F")
    for r, side in enumerate(["human", "alien"]):
        for c, kind in enumerate(kinds):
            draw_icon(ctx, side, icons[(side, kind)], 30 + c*200, y0 + 30 + r*58, 48, "sil")
            draw_icon(ctx, side, icons[(side, kind)], 100 + c*200, y0 + 30 + r*58, 32, "sil")
    gs = cairo.ImageSurface(cairo.FORMAT_RGB24, 830, 160); g = cairo.Context(gs)
    g.set_source_rgb(*hexrgb("#1E2448")); g.paint()
    for r, side in enumerate(["human", "alien"]):
        for c, kind in enumerate(kinds):
            draw_icon(g, side, icons[(side, kind)], 20 + c*200, 20 + r*66, 48)
            draw_icon(g, side, icons[(side, kind)], 90 + c*200, 28 + r*66, 32)
    gs.flush(); buf = gs.get_data(); st = gs.get_stride()
    for yy in range(160):
        for xx in range(830):
            o = yy*st + xx*4; b, gg, rr = buf[o], buf[o+1], buf[o+2]
            v = int(0.299*rr + 0.587*gg + 0.114*b); buf[o] = buf[o+1] = buf[o+2] = v
    gs.mark_dirty()
    ctx.set_source_surface(gs, 10, 610); ctx.paint()
    text(ctx, "GRAYSCALE 48 + 32 dp", 18, 790, 14)
    # pick-screen card mock (two cards): selected + COUNTER
    def card(x, y, side, kind, selected, counter, strong, weak, desc):
        w, h = 250, 330
        if selected:
            ctx.set_source_rgb(*hexrgb(INK)); rrect(ctx, x+6, y+6, w, h, 14); ctx.fill()
        rrect(ctx, x, y, w, h, 14); ctx.set_source_rgb(*hexrgb("#1E2448")); ctx.fill_preserve()
        ctx.set_line_width(5 if selected else 3)
        ctx.set_source_rgb(*hexrgb("#FFE08A" if selected else "#F4ECD8")); ctx.stroke()
        draw_icon(ctx, side, icons[(side, kind)], x + w/2 - 48, y + 22, 96)
        text(ctx, names[(side, kind)], x + 18, y + 150, 26)
        text(ctx, desc, x + 18, y + 180, 14, "#F4ECD8", bold=False)
        text(ctx, "STRONG VS  " + strong, x + 18, y + 220, 15, "#8FC4FF")
        text(ctx, "WEAK VS  " + weak, x + 18, y + 246, 15, "#3B4160" if False else "#B8BCD0")
        if counter:  # ribbon badge top-left, tilted
            ctx.save(); ctx.translate(x - 8, y + 8); ctx.rotate(-0.12)
            rrect(ctx, 0, 0, 112, 30, 6); ctx.set_source_rgb(*hexrgb("#FFC233")); ctx.fill_preserve()
            ctx.set_line_width(3); ctx.set_source_rgb(*hexrgb(INK)); ctx.stroke()
            text(ctx, "COUNTER", 12, 22, 19, INK); ctx.restore()
    text(ctx, "PICK CARD MOCK", 870, 70, 16)
    card(870, 90, "human", "beam", False, False, "LEECH SEEKER", "SPORE GOBS", "Instant straight beam.")
    card(1135, 90, "human", "burst", True, True, "SPORE GOBS", "LEECH SEEKER", "Ring that shoves and pops.")
    text(ctx, "Alien revealed: SPORE GOBS. Right card = selected + COUNTER.", 870, 460, 14)
    for i, (side, kind) in enumerate([("alien", "glue")]):
        draw_icon(ctx, side, icons[(side, kind)], 870, 480, 64)
    out = f"{ROOT}/art/previews/weapon_icons.png"; surf.write_to_png(out); print("wrote", out)

def lum(h):
    c = [((v/12.92) if v <= 0.03928 else ((v+0.055)/1.055)**2.4) for v in hexrgb(h)]
    return 0.2126*c[0] + 0.7152*c[1] + 0.0722*c[2]

def contrast(a, b):
    la, lb = sorted([lum(a), lum(b)], reverse=True); return (la+0.05)/(lb+0.05)

if __name__ == "__main__":
    icons = {}
    for (side, kind), (fn, note) in ICONS.items():
        layers = fn(); icons[(side, kind)] = layers
        m = check_bounds(f"{side}_{kind}", layers)
        print(f"{side:5s} {kind:6s} layers={len(layers):2d} extent={m:.1f}")
        write_vd(side, kind, layers, note); write_svg(side, kind, layers, note)
    print("contrast vs space_bg #0B0E26 / card #1E2448:")
    for k in ["glue_human_1", "glue_alien_1", "seeker_human_body", "seeker_alien_body", "beam_human_glow",
              "beam_alien_glow", "burst_human", "burst_alien"]:
        print(f"  {k:18s} {P[k]}  {contrast(P[k], '#0B0E26'):.1f}:1  {contrast(P[k], '#1E2448'):.1f}:1")
    preview(icons)
