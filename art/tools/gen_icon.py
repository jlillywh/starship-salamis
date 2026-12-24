"""Starship Salamis app icon: adaptive-icon layers, store icon, legacy mipmaps, preview sheet.

Run: python3 art/tools/gen_icon.py   (needs pycairo; PIL optional, used to save the store PNG as 32-bit RGBA)
Outputs:
  art/src/icon/icon_background.svg, icon_foreground.svg   (108x108 adaptive layers, source of truth)
  art/src/icon/icon_monochrome.svg                         (108x108 themed-icon layer, white, cut-out line art)
  art/src/icon/app_icon.svg                                (512x512 store artwork = central 72 u of both)
  app/src/main/res/drawable/ic_launcher_background.xml, ic_launcher_foreground.xml, ic_launcher_monochrome.xml
  app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml, ic_launcher_round.xml
  app/src/main/res/mipmap-<dpi>/ic_launcher.png, ic_launcher_round.png  (legacy, 48..192 px)
  art/store/icon_512.png
  art/previews/app_icon.png, app_icon_themed.png
Design (original): a Sunward Patrol rocket (the COURSER sprite) flung up-right out of a slingshot swoosh
round a small banded ochre world, aiming at a small Murk Bloom blob whose acid eye stares back.
Only M/L/C/Z path commands so the same data drives SVG, VectorDrawable and the cairo render.
"""
import math, os, re

ROOT = "/home/jason/Documents/gravity-run"
C = 54.0                      # adaptive canvas centre (108 x 108)
SAFE_R = 33.0                 # key content must stay inside this circle
INK = "#15101F"; SW = 2.2     # ink stroke on the 108 canvas (~1.5 px at 48 px legacy)
RIM_W = SW + 3.0              # sticker rim: 1.5 u of the side's HUD colour outside the ink
P = dict(
    space_bg="#0B0E26", space_nebula="#1A1A44", star="#CFD8FF", star_bright="#FFFFFF",
    human_hull="#F4ECD8", human_accent="#2F5BE0", human_window="#BFE6FF", human_dark="#3B4160",
    human_shot="#8FE3FF", human_flame="#FF9A2E", human_flame_core="#FFF1B8", hud_human="#8FC4FF",
    alien_hull="#9A36B8", alien_dark="#5E1F78", alien_accent="#C6F03A", alien_eye="#F2FFD6",
    giant_1="#D9925A", giant_2="#A8583C", giant_3="#EBC58F",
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
    return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts) + (" Z" if close else "")

def smooth(pts, closed=True):
    n = len(pts); out = [f"M{f(pts[0][0])},{f(pts[0][1])}"]
    for i in (range(n) if closed else range(n-1)):
        p0 = pts[(i-1) % n] if closed or i > 0 else pts[0]
        p1 = pts[i]; p2 = pts[(i+1) % n]
        p3 = pts[(i+2) % n] if closed or i+2 < n else pts[-1]
        c1 = (p1[0] + (p2[0]-p0[0])/6, p1[1] + (p2[1]-p0[1])/6)
        c2 = (p2[0] - (p3[0]-p1[0])/6, p2[1] - (p3[1]-p1[1])/6)
        out.append(f"C{f(c1[0])},{f(c1[1])} {f(c2[0])},{f(c2[1])} {f(p2[0])},{f(p2[1])}")
    return " ".join(out) + (" Z" if closed else "")

def blob(cx, cy, r, terms, n=16, rot0=0.0):
    pts = []
    for i in range(n):
        a = rot0 + 2*math.pi*i/n
        rr = r * (1 + sum(A*math.cos(k*a + ph) for A, k, ph in terms))
        pts.append((cx + rr*math.cos(a), cy + rr*math.sin(a)))
    return smooth(pts)

def xform(d, s, ang_deg, ox, oy, cx=32, cy=32):
    """Scale about (cx,cy), rotate, move to (ox,oy): reuse 64-canvas ship paths on the icon canvas."""
    a = math.radians(ang_deg); co, si = math.cos(a), math.sin(a)
    def pt(m):
        x, y = (float(m.group(1)) - cx)*s, (float(m.group(2)) - cy)*s
        return f"{f(ox + x*co - y*si)},{f(oy + x*si + y*co)}"
    return re.sub(r"(-?\d+\.?\d*),(-?\d+\.?\d*)", pt, d)

def disc_band(cx, cy, r, y0, y1, n=10):
    """Part of a disc between horizontal lines y0 < y1 (planet bands, no clip-path needed)."""
    def side(sign, ya, yb):
        out = []
        for i in range(n+1):
            y = ya + (yb-ya)*i/n
            out.append((cx + sign*math.sqrt(max(r*r - (y-cy)**2, 0)), y))
        return out
    return poly(side(1, y0, y1) + side(-1, y1, y0))

def crescent(cx, cy, r, lx, ly, lr, n=24):
    """Disc minus a light circle (centre lx,ly radius lr): the shared top-left shadow as one path."""
    def inside_light(a):
        x, y = cx + r*math.cos(a), cy + r*math.sin(a)
        return (x-lx)**2 + (y-ly)**2 < lr*lr
    # find the disc arc outside the light circle by sampling
    N = 720; out = [not inside_light(2*math.pi*i/N) for i in range(N)]
    start = next(i for i in range(N) if out[i] and not out[i-1])
    end = start
    while out[(end+1) % N]: end += 1
    a0, a1 = 2*math.pi*start/N, 2*math.pi*end/N
    pts = [(cx + r*math.cos(a0 + (a1-a0)*i/n), cy + r*math.sin(a0 + (a1-a0)*i/n)) for i in range(n+1)]
    # back along the light circle (inside the disc)
    b1 = math.atan2(pts[-1][1]-ly, pts[-1][0]-lx); b0 = math.atan2(pts[0][1]-ly, pts[0][0]-lx)
    while b0 < b1: b0 += 2*math.pi
    pts += [(lx + lr*math.cos(b1 + (b0-b1)*i/n), ly + lr*math.sin(b1 + (b0-b1)*i/n)) for i in range(1, n)]
    return poly(pts)

def L(name, d, fill=None, stroke=INK, sw=SW, alpha=1.0, rim=None, cap="round", rim_w=RIM_W, eo=False):
    return dict(name=name, d=d, fill=fill, stroke=stroke if sw > 0 else None, sw=sw, alpha=alpha,
                rim=rim, cap=cap, rim_w=rim_w, eo=eo)

# ---------------------------------------------------------------- layers
def background():
    import random
    rnd = random.Random(1951)
    ls = [L("space", poly([(0, 0), (108, 0), (108, 108), (0, 108)]), P["space_bg"], sw=0)]
    # one large low-contrast nebula blob behind the action (bible: very low contrast)
    # starfield: seeded dots, kept off the planet / rocket / alien centres so they never sit on key shapes
    keep_off = [(54, 54, 30)]
    dots = []
    while len(dots) < 26:
        x, y = rnd.uniform(4, 104), rnd.uniform(4, 104)
        if any((x-a)**2 + (y-b)**2 < r*r for a, b, r in keep_off): continue
        if any((x-a)**2 + (y-b)**2 < 64 for a, b, _ in dots): continue
        dots.append((x, y, rnd.choice([0.55, 0.7, 0.7, 0.9])))
    for i, (x, y, r) in enumerate(dots):
        ls.append(L(f"star{i}", circle(x, y, r), P["star"], sw=0))
    # three comic 4-point sparkles (crisp, hard-edged)
    for i, (x, y, s) in enumerate([(27, 42, 3.4), (67, 83, 2.8), (70, 24, 2.4)]):
        q = s*0.28
        ls.append(L(f"sparkle{i}", poly([(x, y-s), (x+q, y-q), (x+s, y), (x+q, y+q), (x, y+s),
                                         (x-q, y+q), (x-s, y), (x-q, y-q)]), P["star_bright"], sw=0))
    return ls

SHIP = {  # COURSER (= ship_human.svg), 64 canvas, nose +x
    "fin_top": ("human_accent", "M31,23 L20,12 L13,14 L16,24 Z"),
    "fin_bottom": ("human_accent", "M31,41 L20,52 L13,50 L16,40 Z"),
    "nozzle": ("human_dark", "M15,26 L9,24 L9,40 L15,38 Z"),
    "hull": ("human_hull", "M58,32 C53,24 45,22 35,22 L15,23 C12,26 12,38 15,41 L35,42 C45,42 53,40 58,32 Z"),
    "nose_cone": ("human_accent", "M58,32 C55,27 51,24 46,23 C48.5,27 48.5,37 46,41 C51,40 55,37 58,32 Z"),
    "stripe": ("human_accent", "M22,23 L26,23 L26,41 L22,41 Z"),
    "porthole": ("human_accent", circle(36, 32, 5.5)),
    "porthole_glass": ("human_window", circle(36, 32, 2.9)),
}
PX, PY, PR = 35.0, 64.0, 9.0       # planet
ORB, A_END = 14.0, 45.0           # slingshot arc radius round the planet, arc end angle (deg)
RA = -(90.0 - A_END)               # rocket heading = arc tangent at its end
RS = 1.0                           # rocket scale (64-canvas COURSER -> icon units)
_u = (math.cos(math.radians(RA)), math.sin(math.radians(RA)))
_ex, _ey = PX + ORB*math.cos(math.radians(A_END)), PY + ORB*math.sin(math.radians(A_END))
_tx, _ty = _ex + 3*_u[0], _ey + 3*_u[1]                    # nozzle tail (local x = 9)
RX, RY = _tx + (32-9)*RS*_u[0], _ty + (32-9)*RS*_u[1]      # rocket centre (local 32,32)
AX, AY = RX + 6*_u[0] + 30*_u[1], RY + 6*_u[1] - 30*_u[0]   # alien watches from the rocket's port side

def foreground():
    ls = []
    # slingshot swoosh: an arc under the planet (from its left side) that peels off along the heading
    pts = [(PX + ORB*math.cos(math.radians(a)), PY + ORB*math.sin(math.radians(a)))
           for a in range(185, int(A_END) - 1, -15)] + [(_ex, _ey), (_tx - 0.5*_u[0], _ty - 0.5*_u[1])]
    sw_path = smooth(pts, closed=False)
    ls.append(L("swoosh_ink", sw_path, None, INK, sw=6.8, cap="round"))
    ls.append(L("swoosh", sw_path, None, P["human_shot"], sw=3.0, cap="round"))
    # planet: banded ochre world, shared top-left light, ink outline drawn last
    px, py, pr = PX, PY, PR
    ls.append(L("planet", circle(px, py, pr), P["giant_1"], sw=0))
    ls.append(L("band_rust", disc_band(px, py, pr, py-2.6, py+0.6), P["giant_2"], sw=0))
    ls.append(L("band_sand", disc_band(px, py, pr, py+3.2, py+5.2), P["giant_3"], sw=0))
    ls.append(L("planet_shadow", crescent(px, py, pr, px-0.25*pr, py-0.25*pr, 1.05*pr), INK, sw=0, alpha=0.35))
    ls.append(L("planet_ink", circle(px, py, pr), None, INK, sw=SW))
    # thrust flame (un-inked effect) behind the nozzle
    ls.append(L("flame", xform("M9,25.5 L-1,32 L9,38.5 Z", RS, RA, RX, RY), P["human_flame"], sw=0))
    ls.append(L("flame_core", xform("M9,28.5 L3.5,32 L9,35.5 Z", RS, RA, RX, RY), P["human_flame_core"], sw=0))
    # the rocket (COURSER sprite, same paths), hud_human sticker rim on hull, fins and nozzle
    for name, (col, d) in SHIP.items():
        rim = P["hud_human"] if name in ("fin_top", "fin_bottom", "nozzle", "hull") else None
        ls.append(L(name, xform(d, RS, RA, RX, RY), P[col], rim=rim))
    # Murk Bloom watcher: lumpy violet blob, one huge eye staring back down the rocket's line
    ax, ay = AX, AY
    look = math.atan2(RY - ay, RX - ax)
    body = blob(ax, ay, 9.4, [(0.13, 3, 0.7), (0.07, 5, 2.3), (0.05, 2, 0.2)], n=18, rot0=0.3)
    ls.append(L("alien_body", body, P["alien_hull"], sw=1.7, rim=P["alien_accent"], rim_w=1.7 + 2.4))
    ex, ey = ax + 1.0*math.cos(look), ay + 1.0*math.sin(look)
    ls.append(L("alien_eye", circle(ex, ey, 5.3, 4.9), P["alien_eye"], sw=1.2))
    ix, iy = ex + 1.2*math.cos(look), ey + 1.2*math.sin(look)
    ls.append(L("alien_iris", circle(ix, iy, 2.6), P["alien_accent"], sw=0.7))
    ls.append(L("alien_pupil", circle(ix + 0.3*math.cos(look), iy + 0.3*math.sin(look), 1.1), INK, sw=0))
    return fit(ls)

FIT_R = 32.6     # fit the whole foreground (incl. the swoosh) inside the 66 dp safe circle
FIT = {}         # the colour foreground's fit (k, gx, gy); the monochrome layer reuses it so the two align

def fit(ls):
    """Scale + move the composition about its own bounding-circle centre so it fills the safe circle."""
    pts = [(float(a), float(b), (l["rim_w"] if l["rim"] else l["sw"])/2, l)
           for l in ls for a, b in re.findall(r"(-?\d+\.?\d*),(-?\d+\.?\d*)", l["d"])]
    best = None
    for gx in [30 + i*0.5 for i in range(60)]:
        for gy in [30 + i*0.5 for i in range(60)]:
            r = max(math.hypot(x-gx, y-gy) + pd for x, y, pd, _ in pts)
            if best is None or r < best[0]: best = (r, gx, gy)
    r, gx, gy = best
    pad = max(pd for *_, pd, _ in pts)
    k = (FIT_R - pad) / (r - pad)
    print(f"fit: centre ({gx:.1f},{gy:.1f}) r {r:.1f} -> scale {k:.3f}")
    FIT.update(k=k, gx=gx, gy=gy)
    return [dict(l, d=xform(l["d"], k, 0, C, C, gx, gy)) for l in ls]

# ---------------------------------------------------------------- themed (monochrome) layer, bible 1.12
# Android 13+ tints this layer with one colour; alpha is the only signal. Cut-out style: every shape is a
# white FILL (no strokes, no gradients, no clip-paths) and the rocket, swoosh, planet and alien are kept
# apart by negative-space gaps of >= MONO_GAP u (pre-fit), so they never merge at 48 px.
WHITE = "#FFFFFF"      # written as #FFFFFFFF in the VectorDrawable (layers named m_*)
MONO_GAP = 3.2
MONO_PR = 8.0          # planet radius in the monochrome layer (colour 9.0): frees a gap under the lower fin
MONO_PUSH = 5.0        # rocket moved this far along its heading (the swoosh follows) ...
MONO_SIDE = 2.0        # ... and this far sideways, away from the planet (the colour fins overlap the planet)
MONO_RS = 0.95         # rocket scale in the monochrome layer

def bez(p0, p1, p2, p3, n=12):
    return [tuple((1-t)**3*a + 3*(1-t)**2*t*b + 3*(1-t)*t*t*c + t**3*d for a, b, c, d in zip(p0, p1, p2, p3))
            for t in (i/n for i in range(1, n+1))]

def polyline(d):
    """M/L/C/Z path -> list of points (curves sampled)."""
    toks = re.findall(r"[MLCZ]|-?\d+\.?\d*", d); i = 0; cmd = None; pts = []
    while i < len(toks):
        t = toks[i]
        if t in "MLCZ": cmd = t; i += 1; continue
        if cmd in "ML": pts.append((float(toks[i]), float(toks[i+1]))); i += 2
        elif cmd == "C":
            v = [float(x) for x in toks[i:i+6]]; i += 6
            pts += bez(pts[-1], v[0:2], v[2:4], v[4:6])
    return pts

def clip_x(pts, x0, keep_less):
    """Sutherland-Hodgman clip of a closed polygon by the vertical line x = x0."""
    inside = (lambda p: p[0] <= x0) if keep_less else (lambda p: p[0] >= x0)
    out = []
    for i, cur in enumerate(pts):
        prv = pts[i-1]
        if inside(cur) != inside(prv):
            t = (x0 - prv[0]) / (cur[0] - prv[0])
            out.append((x0, prv[1] + t*(cur[1]-prv[1])))
        if inside(cur): out.append(cur)
    return out

def ribbon(centre, w, cap_n=8):
    """Filled outline of a round-capped stroke of width w along a polyline (the swoosh as a fill)."""
    h = w/2; left, right = [], []
    for i, (x, y) in enumerate(centre):
        a = centre[max(i-1, 0)]; b = centre[min(i+1, len(centre)-1)]
        dx, dy = b[0]-a[0], b[1]-a[1]; n = math.hypot(dx, dy)
        nx, ny = -dy/n, dx/n
        left.append((x + h*nx, y + h*ny)); right.append((x - h*nx, y - h*ny))
    def cap(p, q, c):          # half circle from p round to q about c
        a0 = math.atan2(p[1]-c[1], p[0]-c[0])
        return [(c[0] + h*math.cos(a0 - math.pi*j/cap_n), c[1] + h*math.sin(a0 - math.pi*j/cap_n))
                for j in range(1, cap_n)]
    return poly(left + cap(left[-1], right[-1], centre[-1]) + right[::-1] + cap(right[0], left[0], centre[0]))

def monochrome():
    ls = []
    # swoosh: same arc as the colour layer, 3.4 u wide, stopping MONO_GAP short of the nozzle (no flame)
    arc = [(PX + ORB*math.cos(math.radians(a)), PY + ORB*math.sin(math.radians(a)))
           for a in range(185, int(A_END) - 1, -5)]
    SWW = 3.4
    out = (-_u[1], _u[0])                        # sideways, away from the planet
    tail = (_tx + MONO_PUSH*_u[0] + MONO_SIDE*out[0], _ty + MONO_PUSH*_u[1] + MONO_SIDE*out[1])
    rx = tail[0] + (32-9)*MONO_RS*_u[0]; ry = tail[1] + (32-9)*MONO_RS*_u[1]
    back = MONO_GAP + SWW/2
    end = (tail[0] - back*_u[0], tail[1] - back*_u[1])
    arc = arc + [end]
    ls.append(L("m_swoosh", ribbon(arc, SWW), WHITE, sw=0))
    # planet: solid disc split into three bands by two gaps (the colour layer's band lines), no ring
    pr = min(MONO_PR, ORB - SWW/2 - MONO_GAP)   # keeps MONO_GAP to the swoosh
    G = 2.2
    for name, y0, y1 in (("m_planet_top", -pr, -2.6 - G/2), ("m_planet_mid", -2.6 + G/2, 2.4 - G/2),
                         ("m_planet_low", 2.4 + G/2, pr)):
        ls.append(L(name, disc_band(PX, PY, pr, PY + y0, PY + y1, n=14), WHITE, sw=0))
    # rocket: solid COURSER silhouette (hull rear + fins + nozzle), porthole cut out with a glass dot,
    # nose cone split off by a gap where the colour nose cone starts
    hull = polyline(SHIP["hull"][1])[:-1]
    rear = poly(clip_x(hull, 44.2, True)); nose = poly(clip_x(hull, 47.0, False))
    ls.append(L("m_hull", rear + " " + circle(36, 32, 4.9), WHITE, sw=0, eo=True))
    ls.append(L("m_nose", nose, WHITE, sw=0))
    for n in ("fin_top", "fin_bottom", "nozzle"):
        ls.append(L("m_" + n, SHIP[n][1], WHITE, sw=0))
    ls.append(L("m_glass", circle(36, 32, 2.1), WHITE, sw=0))
    for l in ls[-6:]:
        l["d"] = xform(l["d"], MONO_RS, RA, rx, ry)
    # alien: lumpy blob with the eye cut out and a solid pupil staring at the rocket
    ax, ay = AX, AY
    look = math.atan2(RY - ay, RX - ax)
    body = blob(ax, ay, 9.4, [(0.13, 3, 0.7), (0.07, 5, 2.3), (0.05, 2, 0.2)], n=18, rot0=0.3)
    ex, ey = ax + 0.6*math.cos(look), ay + 0.6*math.sin(look)
    ls.append(L("m_alien", body + " " + circle(ex, ey, 4.5, 4.2), WHITE, sw=0, eo=True))
    ls.append(L("m_pupil", circle(ex + 0.5*math.cos(look), ey + 0.5*math.sin(look), 2.0), WHITE, sw=0))
    k, gx, gy = FIT["k"], FIT["gx"], FIT["gy"]
    return [dict(l, d=xform(l["d"], k, 0, C, C, gx, gy)) for l in ls]

def merged_mono(fg):
    """The 1.11 themed layer (= colour foreground, every pixel tinted): kept only for the comparison sheet."""
    return [dict(l, fill=WHITE if l["fill"] else None, stroke=WHITE if l["stroke"] else None,
                 rim=WHITE if l["rim"] else None, alpha=1.0) for l in fg]

MONO_GROUPS = {"swoosh": ["m_swoosh"], "planet": ["m_planet_top", "m_planet_mid", "m_planet_low"],
               "rocket": ["m_hull", "m_nose", "m_fin_top", "m_fin_bottom", "m_nozzle", "m_glass"],
               "alien": ["m_alien", "m_pupil"]}

def check_gaps(mono, need=2.8):
    """Smallest outline-to-outline gap between the four objects, in canvas units and in px at 48 px."""
    def segs(names):
        out = []
        for l in mono:
            if l["name"] in names:
                for sub in re.split(r"(?=M)", l["d"]):
                    if sub.strip():
                        q = polyline(sub); out += list(zip(q, q[1:] + q[:1]))
        return out
    def d_ps(p, a, b):
        dx, dy = b[0]-a[0], b[1]-a[1]; L2 = dx*dx + dy*dy or 1e-9
        t = max(0, min(1, ((p[0]-a[0])*dx + (p[1]-a[1])*dy) / L2))
        return math.hypot(p[0] - a[0] - t*dx, p[1] - a[1] - t*dy)
    S = {g: segs(n) for g, n in MONO_GROUPS.items()}; ks = list(S); worst = 99
    for i in range(len(ks)):
        for j in range(i+1, len(ks)):
            m = min(min(d_ps(a, *sb) for a, _ in S[ks[i]] for sb in S[ks[j]]),
                    min(d_ps(a, *sa) for a, _ in S[ks[j]] for sa in S[ks[i]]))
            print(f"  gap {ks[i]:6s}-{ks[j]:6s} {m:5.2f} u = {m*48/72:4.2f} px at 48 px")
            worst = min(worst, m)
    print(f"monochrome: smallest object gap {worst:.2f} u (need >= {need})")
    return worst

# ---------------------------------------------------------------- writers
def argb(hexcol, alpha):
    return "#%02X%s" % (round(alpha*255), hexcol[1:]) if alpha < 1 else hexcol

def write_vd(path, layers, note):
    out = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {note} -->",
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp" android:height="108dp"',
           '    android:viewportWidth="108" android:viewportHeight="108">']
    def p(l, stroke, sw, fill):
        a = [f'    <!-- {l["name"]} -->', "    <path"]
        if fill: a.append(f'        android:fillColor="{"#FFFFFFFF" if l["name"].startswith("m_") else argb(fill, l["alpha"])}"')
        if fill and l.get("eo"): a.append('        android:fillType="evenOdd"')
        if stroke:
            a.append(f'        android:strokeColor="{stroke}" android:strokeWidth="{f(sw)}"')
            a.append(f'        android:strokeLineJoin="round" android:strokeLineCap="{l["cap"]}"')
        a.append(f'        android:pathData="{l["d"]}" />')
        return a
    for l in layers:   # rims first, all under every ink line (as the weapon icons)
        if l["rim"]: out += p(dict(l, name=l["name"] + "_rim"), l["rim"], l["rim_w"], None)
    for l in layers:
        out += p(l, l["stroke"], l["sw"], l["fill"])
    out.append("</vector>")
    open(path, "w").write("\n".join(out) + "\n")

def svg_paths(layers, indent="  "):
    out = []
    def p(l, stroke, sw, fill):
        s = f'{indent}<path id="{l["name"]}" fill="{fill or "none"}"'
        if fill and l["alpha"] < 1: s += f' fill-opacity="{f(l["alpha"])}"'
        if fill and l.get("eo"): s += ' fill-rule="evenodd"'
        if stroke:
            s += (f' stroke="{stroke}" stroke-width="{f(sw)}" stroke-linejoin="round"'
                  f' stroke-linecap="{l["cap"]}"')
        return s + f' d="{l["d"]}"/>'
    for l in layers:
        if l["rim"]: out.append(p(dict(l, name=l["name"] + "_rim"), l["rim"], l["rim_w"], None))
    for l in layers:
        out.append(p(l, l["stroke"], l["sw"], l["fill"]))
    return out

def write_svg(path, layers, note, size=108, view="0 0 108 108"):
    out = ['<?xml version="1.0" encoding="UTF-8"?>', f"<!-- {note} -->",
           f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="{view}">']
    out += svg_paths(layers)
    out.append("</svg>")
    open(path, "w").write("\n".join(out) + "\n")

def write_store_svg(path, bg, fg):
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           "<!-- Starship Salamis app icon, 512x512 store artwork. = the central 72 u (the adaptive icon's",
           "     visible area) of icon_background.svg + icon_foreground.svg. Generated by art/tools/gen_icon.py.",
           "     Original design: Sunward Patrol rocket slingshotting round an ochre world at a Murk Bloom watcher. -->",
           '<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="18 18 72 72">',
           '  <g id="background">'] + svg_paths(bg, "    ") + ["  </g>", '  <g id="foreground">'] \
          + svg_paths(fg, "    ") + ["  </g>", "</svg>"]
    open(path, "w").write("\n".join(out) + "\n")

ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<!-- Starship Salamis launcher icon (adaptive, API 26+). Layers from art/src/icon/ via art/tools/gen_icon.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""

# ---------------------------------------------------------------- render (cairo)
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

def draw_layers(ctx, layers, mode="color"):
    import cairo
    ctx.set_line_join(cairo.LINE_JOIN_ROUND)
    col = lambda h, a=1.0: ctx.set_source_rgba(*((0, 0, 0) if mode == "sil" else hexrgb(h)), a)
    for l in layers:
        if l["rim"]:
            ctx.new_path(); trace(ctx, l["d"]); ctx.set_line_width(l["rim_w"])
            ctx.set_line_cap(cairo.LINE_CAP_ROUND); col(l["rim"]); ctx.stroke()
    for l in layers:
        ctx.new_path(); trace(ctx, l["d"])
        ctx.set_line_cap(cairo.LINE_CAP_ROUND if l["cap"] == "round" else cairo.LINE_CAP_BUTT)
        if l["fill"]:
            ctx.set_fill_rule(cairo.FILL_RULE_EVEN_ODD if l.get("eo") else cairo.FILL_RULE_WINDING)
            col(l["fill"], l["alpha"]); ctx.fill_preserve()
        if l["stroke"]:
            ctx.set_line_width(l["sw"]); col(l["stroke"]); ctx.stroke()
        ctx.new_path()

def mask_path(ctx, shape, x, y, s):
    """shape: 'circle' | 'squircle' | 'rsquare' (legacy) | 'square'; box (x,y,s)."""
    import cairo
    if shape == "circle":
        ctx.arc(x + s/2, y + s/2, s/2, 0, 2*math.pi)
    elif shape == "squircle":     # superellipse n=4 (Pixel-style squircle)
        n = 4.0; pts = []
        for i in range(181):
            a = 2*math.pi*i/180; c, si = math.cos(a), math.sin(a)
            pts.append((x + s/2 + s/2*math.copysign(abs(c)**(2/n), c),
                        y + s/2 + s/2*math.copysign(abs(si)**(2/n), si)))
        ctx.move_to(*pts[0]); [ctx.line_to(*p) for p in pts[1:]]; ctx.close_path()
    elif shape == "rsquare":
        r = s*0.16
        ctx.new_sub_path()
        for cx, cy, a in ((x+s-r, y+r, -90), (x+s-r, y+s-r, 0), (x+r, y+s-r, 90), (x+r, y+r, 180)):
            ctx.arc(cx, cy, r, math.radians(a), math.radians(a+90))
        ctx.close_path()
    else:
        ctx.rectangle(x, y, s, s)

THEMED = {"light": ("#DCE4F7", "#1E3050"), "dark": ("#2B3A55", "#D7E3FF")}   # (tinted bg, icon tint)

def render_icon(ctx, bg, fg, x, y, px, shape="square", view=72.0, mode="color", mono=None, theme="dark"):
    """Draw the composite icon into a px box; view = visible width of the 108 canvas (72 = adaptive).
    mode "mono": the launcher's themed icon, i.e. the `mono` layer list tinted one colour on a tinted plate."""
    ctx.save()
    mask_path(ctx, shape, x, y, px); ctx.clip()
    ctx.translate(x, y); ctx.scale(px/view, px/view); ctx.translate(-(108-view)/2, -(108-view)/2)
    if mode != "mono":
        draw_layers(ctx, bg)
        draw_layers(ctx, fg)
    else:
        plate, tint = THEMED[theme]
        ctx.set_source_rgb(*hexrgb(plate)); ctx.paint()
        draw_layers(ctx, [dict(l, fill=tint if l["fill"] else None, stroke=tint if l["stroke"] else None,
                               rim=tint if l["rim"] else None, alpha=1.0) for l in mono])
    ctx.restore()

def png(path, bg, fg, px, shape):
    import cairo
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, px, px); ctx = cairo.Context(surf)
    ctx.set_antialias(cairo.ANTIALIAS_BEST)
    render_icon(ctx, bg, fg, 0, 0, px, shape)
    surf.write_to_png(path)

def text(ctx, s, x, y, size, col="#F4ECD8"):
    import cairo
    ctx.select_font_face("DejaVu Sans Condensed", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(size); ctx.set_source_rgb(*hexrgb(col)); ctx.move_to(x, y); ctx.show_text(s)

def preview(bg, fg, mono, path):
    import cairo
    W, HALF, EXTRA = 1600, 330, 300
    H = 2*HALF + EXTRA
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, W, H); ctx = cairo.Context(surf)
    ctx.set_source_rgb(*hexrgb("#ECEFF4")); ctx.rectangle(0, 0, W, HALF); ctx.fill()
    ctx.set_source_rgb(*hexrgb("#121212")); ctx.rectangle(0, HALF, W, H - HALF); ctx.fill()
    for half, tcol in ((0, "#15101F"), (1, "#F4ECD8")):
        y0 = half*HALF
        text(ctx, ("LIGHT" if half == 0 else "DARK") + " WALLPAPER  -  circle / squircle / legacy rounded square"
             " / themed (" + ("light" if half == 0 else "dark") + " tint, line-art monochrome layer)", 24, y0 + 34, 20, tcol)
        x = 24
        for shape, mode in (("circle", "color"), ("squircle", "color"), ("rsquare", "color"), ("squircle", "mono")):
            text(ctx, shape if mode == "color" else "themed", x, y0 + 66, 16, tcol)
            cx = x
            for px in (48, 96, 192):
                render_icon(ctx, bg, fg, cx, y0 + 80 + (192-px), px, shape, mode=mode, mono=mono,
                            theme="light" if half == 0 else "dark")
                text(ctx, f"{px} px", cx, y0 + 296, 14, tcol)
                cx += px + 14
            x += 48 + 96 + 192 + 2*14 + 26
    y0 = 2*HALF + 46; lab = y0 - 14; T = "#F4ECD8"
    text(ctx, "108 dp canvas: safe r 33 (cyan), visible 72 (white)", 24, lab, 13, T)
    ctx.save(); ctx.translate(24, y0); ctx.scale(220/108, 220/108)
    draw_layers(ctx, bg); draw_layers(ctx, fg)
    ctx.set_line_width(0.6); ctx.set_source_rgb(*hexrgb("#8FE3FF")); ctx.arc(C, C, SAFE_R, 0, 2*math.pi); ctx.stroke()
    ctx.set_source_rgb(1, 1, 1); ctx.rectangle(18, 18, 72, 72); ctx.stroke()
    ctx.restore()
    text(ctx, "foreground layer only", 380, lab, 13, T)
    ctx.save(); ctx.translate(380, y0); ctx.scale(220/108, 220/108)
    ctx.set_source_rgb(*hexrgb("#3a3a3a")); ctx.rectangle(0, 0, 108, 108); ctx.fill()
    draw_layers(ctx, fg); ctx.restore()
    tmp = cairo.ImageSurface(cairo.FORMAT_RGB24, 220, 220); t = cairo.Context(tmp)
    render_icon(t, bg, fg, 0, 0, 220, "square")
    g = cairo.ImageSurface(cairo.FORMAT_RGB24, 220, 220)
    src = tmp.get_data(); dst = g.get_data(); stride = tmp.get_stride()
    for yy in range(220):
        for xx in range(220):
            o = yy*stride + xx*4
            v = int(0.114*src[o] + 0.587*src[o+1] + 0.299*src[o+2])
            dst[o] = dst[o+1] = dst[o+2] = v
    g.mark_dirty()
    text(ctx, "grayscale", 736, lab, 13, T)
    ctx.set_source_surface(g, 736, y0); ctx.paint()
    s48 = cairo.ImageSurface(cairo.FORMAT_ARGB32, 48, 48); t = cairo.Context(s48)
    render_icon(t, bg, fg, 0, 0, 48, "circle")
    text(ctx, "48 px circle, 4.5x nearest", 1000, lab, 13, T)
    ctx.save(); ctx.translate(1000, y0); ctx.scale(220/48, 220/48)
    ctx.set_source_surface(s48, 0, 0); ctx.get_source().set_filter(cairo.FILTER_NEAREST); ctx.paint(); ctx.restore()
    s512 = cairo.ImageSurface.create_from_png(os.path.join(ROOT, "art/store/icon_512.png"))
    text(ctx, "store icon_512.png", 1264, lab, 13, T)
    ctx.save(); ctx.translate(1264, y0); ctx.scale(220/512, 220/512)
    ctx.set_source_surface(s512, 0, 0); ctx.paint(); ctx.restore()
    surf.write_to_png(path)

def themed_sheet(old, new, path):
    """Close-up: the 1.11 merged themed blob vs the 1.12 line-art layer, 48 px (plus 4x zoom) and 192 px."""
    import cairo
    W, H = 1240, 640
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, W, H); ctx = cairo.Context(surf)
    ctx.set_source_rgb(*hexrgb("#121212")); ctx.paint()
    T = "#F4ECD8"
    text(ctx, "Themed icon (Android 13+), squircle mask: OLD = colour foreground tinted (1.11) vs NEW = line-art layer (1.12)",
         24, 34, 18, T)
    cols = [("48 light", 48, "light", 1), ("48 dark", 48, "dark", 1), ("48 dark, 4x nearest", 48, "dark", 4),
            ("192 light", 192, "light", 1), ("192 dark", 192, "dark", 1)]
    for row, (lab, layers) in enumerate((("OLD", old), ("NEW", new))):
        y = 80 + row*280
        text(ctx, lab, 24, y + 110, 22, T)
        x = 110
        for name, px, th, z in cols:
            text(ctx, name, x, y, 14, T)
            s = cairo.ImageSurface(cairo.FORMAT_ARGB32, px, px); c = cairo.Context(s)
            render_icon(c, None, None, 0, 0, px, "squircle", mode="mono", mono=layers, theme=th)
            ctx.save(); ctx.translate(x, y + 14 + (192 - px*z)); ctx.scale(z, z)
            ctx.set_source_surface(s, 0, 0); ctx.get_source().set_filter(cairo.FILTER_NEAREST); ctx.paint()
            ctx.restore()
            x += max(px*z, 110) + 34
    surf.write_to_png(path)

def check_safe(fg):
    worst = 0.0; who = None
    for l in fg:
        pad = (l["rim_w"] if l["rim"] else l["sw"]) / 2
        for a, b in re.findall(r"(-?\d+\.?\d*),(-?\d+\.?\d*)", l["d"]):
            r = math.hypot(float(a) - C, float(b) - C) + pad
            if r > worst: worst, who = r, l["name"]
    print(f"key content max radius {worst:.1f} (safe {SAFE_R}) at {who}")
    return worst

def main():
    bg, fg = background(), foreground()
    mono = monochrome()
    check_safe(fg); check_safe(mono); check_gaps(mono)
    src = os.path.join(ROOT, "art/src/icon"); os.makedirs(src, exist_ok=True)
    write_svg(f"{src}/icon_background.svg", bg, "Starship Salamis adaptive icon BACKGROUND (108x108, full bleed): "
              "space_bg navy, seeded starfield + 3 sparkles. Generated by art/tools/gen_icon.py.")
    write_svg(f"{src}/icon_foreground.svg", fg, "Starship Salamis adaptive icon FOREGROUND (108x108; key content "
              "inside the central r 33 safe circle). Generated by art/tools/gen_icon.py. Original design.")
    write_svg(f"{src}/icon_monochrome.svg", mono, "Starship Salamis adaptive icon MONOCHROME (Android 13+ themed icon, "
              "108x108): one colour, alpha only, cut-out line art; rocket / swoosh / planet / alien kept apart by gaps. "
              "Generated by art/tools/gen_icon.py. Original design.")
    write_store_svg(f"{src}/app_icon.svg", bg, fg)
    res = os.path.join(ROOT, "app/src/main/res")
    write_vd(f"{res}/drawable/ic_launcher_background.xml", bg,
             "Launcher icon background. Generated from art/src/icon/icon_background.svg by art/tools/gen_icon.py.")
    write_vd(f"{res}/drawable/ic_launcher_foreground.xml", fg,
             "Launcher icon foreground. Generated from art/src/icon/icon_foreground.svg by art/tools/gen_icon.py.")
    write_vd(f"{res}/drawable/ic_launcher_monochrome.xml", mono,
             "Launcher icon themed (monochrome) layer, Android 13+: white fills only, the launcher tints it. "
             "Generated from art/src/icon/icon_monochrome.svg by art/tools/gen_icon.py.")
    os.makedirs(f"{res}/mipmap-anydpi-v26", exist_ok=True)
    for n in ("ic_launcher", "ic_launcher_round"):
        open(f"{res}/mipmap-anydpi-v26/{n}.xml", "w").write(ADAPTIVE)
    for dpi, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        os.makedirs(f"{res}/mipmap-{dpi}", exist_ok=True)
        png(f"{res}/mipmap-{dpi}/ic_launcher.png", bg, fg, px, "rsquare")
        png(f"{res}/mipmap-{dpi}/ic_launcher_round.png", bg, fg, px, "circle")
    os.makedirs(os.path.join(ROOT, "art/store"), exist_ok=True)
    store = os.path.join(ROOT, "art/store/icon_512.png")
    png(store, bg, fg, 512, "square")
    try:   # Play wants a 32-bit PNG; cairo drops the alpha channel when every pixel is opaque
        from PIL import Image
        Image.open(store).convert("RGBA").save(store)
    except ImportError:
        pass
    preview(bg, fg, mono, os.path.join(ROOT, "art/previews/app_icon.png"))
    themed_sheet(merged_mono(fg), mono, os.path.join(ROOT, "art/previews/app_icon_themed.png"))
    print("done")

if __name__ == "__main__":
    main()
