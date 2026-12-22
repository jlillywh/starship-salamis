import math, re, os, sys
from PIL import Image, ImageDraw, ImageFont
ROOT = "/home/jason/Documents/gravity-run"
INK = "#15101F"; SW = 2.5
K = 0.5523
def circle(cx, cy, rx, ry=None):
    ry = rx if ry is None else ry
    f = lambda v: ("%.2f" % v).rstrip("0").rstrip(".")
    kx, ky = rx*K, ry*K
    return (f"M{f(cx+rx)},{f(cy)} C{f(cx+rx)},{f(cy+ky)} {f(cx+kx)},{f(cy+ry)} {f(cx)},{f(cy+ry)} "
            f"C{f(cx-kx)},{f(cy+ry)} {f(cx-rx)},{f(cy+ky)} {f(cx-rx)},{f(cy)} "
            f"C{f(cx-rx)},{f(cy-ky)} {f(cx-kx)},{f(cy-ry)} {f(cx)},{f(cy-ry)} "
            f"C{f(cx+kx)},{f(cy-ry)} {f(cx+rx)},{f(cy-ky)} {f(cx+rx)},{f(cy)} Z")

# palette (must match art_colors.xml)
P = dict(human_hull="#F4ECD8", human_accent="#2F5BE0", human_window="#BFE6FF", human_dark="#3B4160",
         alien_hull="#9A36B8", alien_dark="#5E1F78", alien_accent="#C6F03A", alien_eye="#F2FFD6")

def mirror(d):  # mirror y about 32
    out = []
    for tok in re.findall(r"[MLCZ]|-?\d+\.?\d*,-?\d+\.?\d*", d):
        if "," in tok:
            x, y = map(float, tok.split(",")); out.append(f"{x:g},{64-y:g}")
        else: out.append(tok)
    return " ".join(out).replace(" Z", " Z").replace("M ", "M").replace("L ", "L").replace("C ", "C")

fin_top = "M31,23 L20,12 L13,14 L16,24 Z"
HUMAN = [
  ("fin_top", P["human_accent"], fin_top),
  ("fin_bottom", P["human_accent"], mirror(fin_top)),
  ("nozzle", P["human_dark"], "M15,26 L9,24 L9,40 L15,38 Z"),
  ("hull", P["human_hull"], "M58,32 C53,24 45,22 35,22 L15,23 C12,26 12,38 15,41 L35,42 C45,42 53,40 58,32 Z"),
  ("nose_cone", P["human_accent"], "M58,32 C55,27 51,24 46,23 C48.5,27 48.5,37 46,41 C51,40 55,37 58,32 Z"),
  ("stripe", P["human_accent"], "M22,23 L26,23 L26,41 L22,41 Z"),
  ("porthole", P["human_accent"], circle(36,32,5.5)),
  ("porthole_glass", P["human_window"], circle(36,32,2.8)),
]
ALIEN = [
  ("tendril_upper", P["alien_dark"], "M25,25 C18,21 15,16 10,18 C10,25 16,30 23,32 Z"),
  ("tendril_mid", P["alien_hull"], "M22,31 C14,30 11,37 6,34 C7,43 15,44 24,40 Z"),
  ("tendril_lower", P["alien_dark"], "M27,42 C22,47 19,52 13,49 C15,55 24,54 32,45 Z"),
  ("pod_big", P["alien_dark"], circle(27,15,6.5)),
  ("pod_small", P["alien_dark"], circle(41,50,4)),
  ("body", P["alien_hull"], "M55,30 C57,21 47,15 37,17 C29,18 22,22 20,30 C18,38 24,46 34,47 C45,48 53,40 55,30 Z"),
  ("pod_big_glow", P["alien_accent"], circle(26,13,2.2)),
  ("pod_small_glow", P["alien_accent"], circle(41,51,1.5)),
  ("spot", P["alien_dark"], circle(30,37,3.2)),
  ("eye", P["alien_eye"], circle(43,29,9.5,9)),
  ("iris", P["alien_accent"], circle(45.5,29,5.5)),
  ("pupil", INK, circle(46.5,29,1.2,3.4)),
]

def parse(d, steps=16):
    toks = re.findall(r"[MLCZ]|-?\d+\.?\d*", d); i=0; cmd=None; pts=[]; cur=(0,0); polys=[]
    while i < len(toks):
        t = toks[i]
        if t in "MLCZ":
            cmd = t; i += 1
            if t == "Z": polys.append(pts); pts=[]; continue
            continue
        if cmd == "M":
            cur = (float(toks[i]), float(toks[i+1])); i += 2
            if pts: polys.append(pts)
            pts=[cur]; cmd="L"
        elif cmd == "L":
            cur = (float(toks[i]), float(toks[i+1])); i += 2; pts.append(cur)
        elif cmd == "C":
            c = [float(x) for x in toks[i:i+6]]; i += 6
            p0=cur; p1=(c[0],c[1]); p2=(c[2],c[3]); p3=(c[4],c[5])
            for s in range(1, steps+1):
                u=s/steps; a=(1-u)**3; b=3*(1-u)**2*u; cc=3*(1-u)*u*u; dd=u**3
                pts.append((a*p0[0]+b*p1[0]+cc*p2[0]+dd*p3[0], a*p0[1]+b*p1[1]+cc*p2[1]+dd*p3[1]))
            cur=p3
    if pts: polys.append(pts)
    return polys

def check_radius(name, layers):
    m = max(math.hypot(x-32,y-32) for _,_,d in layers for poly in parse(d) for x,y in poly) + SW/2
    print(name, "max radius incl stroke = %.2f" % m); assert m <= 28.0, name

def write_vd(name, layers, note):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', f'<!-- {note} Generated from art/src/{name}.svg. Nose points +x, centred at (32,32), fits r=28. -->',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="64dp" android:height="64dp"',
             '    android:viewportWidth="64" android:viewportHeight="64">']
    for n,fill,d in layers:
        lines.append(f'    <!-- {n} -->')
        lines.append(f'    <path android:fillColor="{fill}" android:strokeColor="{INK}" android:strokeWidth="{SW}"')
        lines.append(f'        android:strokeLineJoin="round" android:strokeLineCap="round"')
        lines.append(f'        android:pathData="{d}" />')
    lines.append('</vector>')
    p = f"{ROOT}/app/src/main/res/drawable/{name}.xml"; os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p,"w").write("\n".join(lines)+"\n")

def write_svg(name, layers, note):
    lines = ['<?xml version="1.0" encoding="UTF-8"?>', f'<!-- Starship Salamis: {note} Source of truth for app/src/main/res/drawable/{name}.xml. Original design. -->',
             '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">']
    for n,fill,d in layers:
        lines.append(f'  <path id="{n}" fill="{fill}" stroke="{INK}" stroke-width="{SW}" stroke-linejoin="round" stroke-linecap="round" d="{d}"/>')
    lines.append('</svg>')
    p = f"{ROOT}/art/src/{name}.svg"; os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p,"w").write("\n".join(lines)+"\n")

def render(layers, px, mode="color"):
    S = 8; big = px*S; sc = big/64
    im = Image.new("RGBA",(big,big),(0,0,0,0)); dr = ImageDraw.Draw(im)
    for n,fill,d in layers:
        f = fill if mode=="color" else "#000000"
        ink = INK if mode=="color" else "#000000"
        for poly in parse(d):
            q=[(x*sc,y*sc) for x,y in poly]
            dr.polygon(q, fill=f)
            w=max(1,int(SW*sc)); dr.line(q+[q[0]], fill=ink, width=w, joint="curve")
            r=w/2
            for x,y in q[::4]: dr.ellipse([x-r,y-r,x+r,y+r], fill=ink)
    return im.resize((px,px), Image.LANCZOS)

if __name__ == "__main__":
    check_radius("human", HUMAN); check_radius("alien", ALIEN)
    write_vd("ship_human", HUMAN, "HUMAN side, theme Sunward Patrol: finned bullet rocket.")
    write_vd("ship_alien", ALIEN, "ALIEN side, theme The Murk Bloom: lopsided organic eye-ship.")
    write_svg("ship_human", HUMAN, "HUMAN ship, theme Sunward Patrol.")
    write_svg("ship_alien", ALIEN, "ALIEN ship, theme The Murk Bloom.")
    import random; random.seed(3)
    W,H = 900, 640
    img = Image.new("RGB",(W,H),"#0B0E26"); dr = ImageDraw.Draw(img)
    for _ in range(260):
        x,y = random.randrange(W), random.randrange(H); r = random.choice([0,0,0,1,1,2])
        dr.ellipse([x-r,y-r,x+r,y+r], fill="#CFD8FF" if r<2 else "#FFFFFF")
    # star with glow
    cx,cy=760,150
    for rr,col in [(90,"#3A2A3A"),(70,"#7A4A2A"),(52,"#FFB238"),(40,"#FFE08A"),(30,"#FFF4D0")]:
        dr.ellipse([cx-rr,cy-rr,cx+rr,cy+rr], fill=col)
    try: font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 16)
    except: font = ImageFont.load_default()
    dr.text((20,10),"Starship Salamis ship preview: 192 px (top), 48 px game size + rotations, silhouette, grayscale",fill="#F4ECD8",font=font)
    for row,(name,layers) in enumerate([("HUMAN  Sunward Patrol",HUMAN),("ALIEN  The Murk Bloom",ALIEN)]):
        x0 = 20 + row*300
        img.paste(render(layers,192),(x0,40),render(layers,192))
        dr.text((x0,236),name,fill="#F4ECD8",font=font)
    # game-size row: both ships at 48 px, several headings, close together
    y=290
    dr.text((20,y-20),"48 px, headings 0/90/200/315/135/30 deg:",fill="#F4ECD8",font=font)
    for i,ang in enumerate([0,90,200,315,135,30]):
        for j,layers in enumerate([HUMAN,ALIEN]):
            s = render(layers,48).rotate(-ang, resample=Image.BICUBIC, expand=False)
            img.paste(s,(20+i*140+j*58,y),s)
    # silhouettes
    y=370; dr.text((20,y-20),"Silhouettes (48 px and 96 px):",fill="#F4ECD8",font=font)
    sil = Image.new("RGB",(400,110),"#FFFFFF"); img.paste(sil,(20,y))
    for j,layers in enumerate([HUMAN,ALIEN]):
        for k,px in enumerate([48,96]):
            s=render(layers,px,"sil"); img.paste(s,(30+j*190+k*60,y+(110-px)//2),s)
    # grayscale
    y=510; dr.text((20,y-20),"Grayscale (value check) at 48 and 96 px:",fill="#F4ECD8",font=font)
    g=Image.new("RGB",(400,110),"#0B0E26")
    for j,layers in enumerate([HUMAN,ALIEN]):
        for k,px in enumerate([48,96]):
            s=render(layers,px); g.paste(s,(10+j*190+k*60,(110-px)//2),s)
    g=g.convert("L").convert("RGB"); img.paste(g,(20,y))
    # shots
    y=440; dr.text((460,y-20+ -100),"",fill="#fff")
    sx=470; sy=470
    dr.text((sx,sy-20),"Shots (game size):",fill="#F4ECD8",font=font)
    # human shot: cyan capsule with ink outline
    for k in range(2): dr.rounded_rectangle([sx+k*36,sy,sx+k*36+18,sy+7],radius=3,fill="#8FE3FF",outline=INK,width=2)
    # alien shot: acid blob with dark core
    for k in range(2):
        ax=sx+120+k*36; dr.ellipse([ax,sy-3,ax+12,sy+9],fill="#C6F03A",outline=INK,width=2); dr.ellipse([ax+4,sy+1,ax+8,sy+5],fill="#5E1F78")
    # HUD sample
    dr.text((470,520),"HULL 5",fill="#8FC4FF",font=font); dr.text((600,520),"HULL 5",fill="#C6F03A",font=font)
    out=f"{ROOT}/art/previews/ships_preview.png"; os.makedirs(os.path.dirname(out),exist_ok=True); img.save(out); print("wrote",out)
