from lib import *
import random

CYAN = hx('#7FE9FF'); CYAN_D = hx('#2E6FD1'); GOLD = hx('#FFD66B'); GOLD_L = hx('#FFF0B5'); WHITE = hx('#FFFFFF')
P = lambda names: [f'agartha:{n}' for n in names]
def pdef(name, textures): save_json({"textures": P(textures)}, f'particles/{name}.json')

# ---------------- runes (16x16, cyan strokes with gold stroke-ends) ----------------
RUNES = [
 [(7,3,7,12),(4,6,10,6),(5,10,9,10)],
 [(4,3,10,3),(7,3,7,12),(4,12,10,12)],
 [(4,3,10,12),(10,3,4,12),(7,2,7,4)],
 [('o',4,4,10,10),(7,10,7,13)],
 [(4,12,7,3),(7,3,10,12),(5,9,9,9)],
 [(4,3,4,12),(4,3,10,7),(10,7,4,11)],
 [(4,4,10,4),(4,4,4,10),(10,4,10,10),(4,10,10,10),(7,6,7,8)],
 [(4,11,4,5),(4,5,8,3),(8,3,10,6),(10,6,8,9),(8,9,6,8)],
]
names = []
for i, strokes in enumerate(RUNES):
    m = Image.new('L', (16, 16), 0); d = ImageDraw.Draw(m)
    for s in strokes:
        if s[0] == 'o': d.ellipse(list(s[1:]), outline=255)
        else: d.line(s, fill=255)
    a = np.array(m) > 127
    img = blank(16, 16)
    for y in range(16):
        for x in range(16):
            if a[y, x]:
                nb = sum(a[y+dy, x+dx] for dx in (-1,0,1) for dy in (-1,0,1) if (dx or dy) and 0<=x+dx<16 and 0<=y+dy<16)
                col = GOLD if nb <= 1 else CYAN
                over(img, x, y, col)
    # soft glow halo + shadow
    out = blank(16, 16)
    for y in range(16):
        for x in range(16):
            if not a[y, x] and any(0<=x+dx<16 and 0<=y+dy<16 and a[y+dy, x+dx] for dx,dy in ((1,0),(-1,0),(0,1),(0,-1))):
                over(out, x, y, (46,111,209,110))
    out.alpha_composite(img)
    save(out, f'particle/rune_{i}.png'); names.append(f'rune_{i}')
pdef('rune', names)

# ---------------- motes and sparks (8x8) ----------------
def tiny(draw):
    img = blank(8, 8); draw(img); return img
warm_frames = [
 lambda im: ([over(im,x,y,(255,194,71,90)) for x,y in [(3,2),(4,2),(2,3),(5,3),(2,4),(5,4),(3,5),(4,5)]], [over(im,x,y,GOLD_L) for x,y in [(3,3),(4,3),(3,4),(4,4)]]),
 lambda im: ([over(im,x,y,(255,194,71,70)) for x,y in [(3,2),(4,2),(2,3),(5,3),(2,4),(5,4),(3,5),(4,5)]], [over(im,x,y,GOLD) for x,y in [(3,3),(4,3),(3,4),(4,4)]]),
 lambda im: ([over(im,x,y,(255,194,71,60)) for x,y in [(3,3),(4,3),(3,4),(4,4)]], over(im,3,3,GOLD_L)),
 lambda im: ([over(im,x,y,(255,194,71,40)) for x,y in [(3,3),(4,4)]],),
]
for i, f in enumerate(warm_frames): save(tiny(f), f'particle/mote_warm_{i}.png')
pdef('mote', [f'mote_warm_{i}' for i in range(4)])

def spark(arm, core=WHITE, col=CYAN, alpha=255):
    def f(im):
        c = (col[0], col[1], col[2], alpha)
        for k in range(1, arm+1):
            for x, y in [(3-k,3),(4+k,3),(3-k,4),(4+k,4),(3,3-k),(4,3-k),(3,4+k),(4,4+k)]:
                if arm == 3 and k == 3: over(im, x, y, (col[0], col[1], col[2], alpha//2))
                else: over(im, x, y, c)
        for x, y in [(3,3),(4,3),(3,4),(4,4)]: over(im, x, y, core)
    return f
spark_frames = [spark(3), spark(2), spark(1, alpha=210), lambda im: [over(im,x,y,(127,233,255,120)) for x,y in [(3,3),(4,4)]]]
for i, f in enumerate(spark_frames): save(tiny(f), f'particle/leyline_spark_{i}.png')
pdef('leyline_spark', [f'leyline_spark_{i}' for i in range(4)])

# ---------------- light shafts (16x16 tapered strips, 3 widths x gold/teal) ----------------
def shaft(top_w, bot_w, tint, phase):
    a = np.zeros((16, 16), np.float32)
    for y in range(16):
        hw = top_w + (bot_w - top_w) * y/15
        for x in range(16):
            dx = abs(x - 7.5)
            f = 1 - dx/hw
            if f > 0:
                v = (f ** 0.7) * (0.55 + 0.45*math.sin((y*0.5 + phase)*1.1)**2) * (1 - 0.45*y/15)
                a[y, x] = v
    a = dither(np.clip(a*1.15, 0, 1), 4)
    img = blank(16, 16)
    for y in range(16):
        for x in range(16):
            if a[y, x] > 0:
                c = lerp(tint[0], tint[1], 1 - abs(x-7.5)/8)
                img.putpixel((x, y), (c[0], c[1], c[2], int(255*(0.4+0.6*a[y, x]))))
    return img
gold_t = (hx('#FFE08A'), hx('#FFFBE6')); teal_t = (hx('#8FF0E0'), hx('#F0FFFC'))
sn = []
for tn, tint in (('', gold_t), ('teal_', teal_t)):
    for i, (tw, bw, ph) in enumerate([(7.5,3.5,0),(5.5,2.5,2),(4,2,4)]):
        save(shaft(tw, bw, tint, ph), f'particle/light_shaft_{tn}{i}.png'); sn.append(f'light_shaft_{tn}{i}')
pdef('light_shaft', [n for n in sn if 'teal' not in n]); pdef('light_shaft_teal', [n for n in sn if 'teal' in n])

# ---------------- Vril rain & splash ----------------
rain = blank(8, 8)
for y in range(1, 7):
    c = lerp(hx('#5FE0D0'), hx('#FFD66B'), (y-1)/5)
    over(rain, 3, y, c); over(rain, 4, y, c)
over(rain, 3, 1, hx('#C9FFF2')); over(rain, 4, 1, (111,224,208,140)); over(rain, 4, 6, (255,214,107,150))
save(rain, 'particle/vril_rain.png'); pdef('vril_rain', ['vril_rain'])

def splash(frame):
    img = blank(16, 16); cx = cy = 7.5
    rings = [(1.5, 255), (3.2, 230), (5.2, 170), (6.8, 90)]
    r, al = rings[frame]
    for y in range(16):
        for x in range(16):
            d = math.hypot((x-cx)*1.0, (y-cy)*1.7)  # squashed ring
            if abs(d - r) < 0.75 and (r > 2 or d < 2):
                c = lerp(hx('#5FE0D0'), hx('#FFD66B'), (x/15))
                over(img, x, y, (c[0], c[1], c[2], al))
    drops = [[(7,5),(8,5)], [(4,4),(11,4),(7,3),(8,2)], [(2,5),(13,5),(5,2),(10,2),(7,1)], [(1,6),(14,6),(4,3),(11,3)]][frame]
    for x, y in drops: over(img, x, y, (255,236,160,min(255, al+40)))
    return img
for i in range(4): save(splash(i), f'particle/vril_splash_{i}.png')
pdef('vril_splash', [f'vril_splash_{i}' for i in range(4)])

# ---------------- ash and embers (8x8) ----------------
ASH = [
 ['..##....','.####...','.####...','..##....'],
 ['.###....','####....','.###....','..#.....'],
 ['..#.....','.###....','..###...','...#....'],
 ['.##.....','####....','.####...','..##....'],
]
def ash(pat, dark, mid):
    img = blank(8, 8)
    for y, row in enumerate(pat):
        for x, ch in enumerate(row):
            if ch == '#': over(img, x+1, y+2, mid if (x+y) % 3 == 0 else dark)
    return img
for i, p in enumerate(ASH): save(ash(p, hx('#2A2426'), hx('#4F4648')), f'particle/ash_{i}.png')
pdef('ash', [f'ash_{i}' for i in range(4)])
for i, (p, ember) in enumerate([(ASH[2], [(3,3)]), (ASH[1], [(2,3),(3,4)])]):
    img = ash(p, hx('#2A2426'), hx('#4F4648'))
    for x, y in ember: over(img, x+1, y+2, hx('#FF9A3C'))
    over(img, ember[0][0]+1, ember[0][1]+2, hx('#FFD66B'))
    save(img, f'particle/ember_{i}.png')
pdef('ember', ['ember_0', 'ember_1'])

# ---------------- spores (8x8, pale blue) ----------------
def spore(r, a):
    img = blank(8, 8)
    for y in range(8):
        for x in range(8):
            d = math.hypot(x-3.5, y-3.5)
            if d <= r*0.55: over(img, x, y, (230,246,255,a))
            elif d <= r: over(img, x, y, (127,182,232,int(a*0.55)))
    return img
for i, (r, a) in enumerate([(2.1,255),(1.7,230),(1.4,200),(1.0,150)]): save(spore(r, a), f'particle/spore_{i}.png')
pdef('spore', [f'spore_{i}' for i in range(4)])

# ---------------- spell effects (16x16, 4 frames each) ----------------
def circ_pts(r): return [(x,y) for y in range(16) for x in range(16) if abs(math.hypot(x-7.5,y-7.5)-r) < 0.6]
def star4(img, r, col, core, alpha):
    c = (col[0], col[1], col[2], alpha)
    for k in range(1, r+1):
        w = 1 if k <= r*0.6 else 0
        for x, y in [(7-k,7),(8+k,7),(7-k,8),(8+k,8),(7,7-k),(8,7-k),(7,8+k),(8,8+k)]: over(img, x, y, c)
    for x, y in [(7,7),(8,7),(7,8),(8,8)]: over(img, x, y, (core[0],core[1],core[2],alpha))
    if r >= 4:
        for k in (2,3):
            for sx, sy in ((-1,-1),(1,-1),(-1,1),(1,1)):
                x = 7 + (k if sx > 0 else -k) + (1 if sx > 0 else 0); y = 7 + (k if sy > 0 else -k) + (1 if sy > 0 else 0)
                over(img, x, y, (col[0], col[1], col[2], alpha//2))

def fx_light(f):
    img = blank(16, 16); r, a = [(2,255),(4,255),(6,220),(7,120)][f]; star4(img, r, GOLD, WHITE, a); return img
def fx_heal(f):
    img = blank(16, 16); r, a = [(2,255),(4,255),(5,230),(6,120)][f]; g = hx('#7DEBA0')
    for k in range(-r, r+1):
        for t in (0,1):
            over(img, 7+t+0, 7+k+(1 if k>0 else 0)+0, (g[0],g[1],g[2],a)); over(img, 7+k+(1 if k>0 else 0), 7+t, (g[0],g[1],g[2],a))
    for x, y in [(7,7),(8,7),(7,8),(8,8)]: over(img, x, y, (255,255,255,a))
    for x, y in [(3,3),(12,4),(4,12),(12,12)][:f+1]: over(img, x, y, (200,255,215,a))
    return img
def fx_growth(f):
    img = blank(16, 16); g1, g2, gl = hx('#2F8F4A'), hx('#6BD66B'), hx('#C9FFB0')
    h = [3,5,7,8][f]; a = 255 if f < 3 else 170
    for y in range(h): over(img, 7, 14-y, (g1[0],g1[1],g1[2],a)); over(img, 8, 14-y, (g2[0],g2[1],g2[2],a))
    if f >= 1:
        for k in range(1, 2+f):
            over(img, 7-k, 12-h//2-k//2+1, (g2[0],g2[1],g2[2],a)); over(img, 8+k, 12-h//2-k//2+1, (g2[0],g2[1],g2[2],a))
            over(img, 7-k, 13-h//2-k//2+1, (g1[0],g1[1],g1[2],a)); over(img, 8+k, 13-h//2-k//2+1, (g1[0],g1[1],g1[2],a))
    if f >= 2:
        for x, y in [(3,3),(12,2),(2,9),(13,8)][:f]: over(img, x, y, (gl[0],gl[1],gl[2],a))
    over(img, 6, 14, (g1[0],g1[1],g1[2],a)); over(img, 9, 14, (g1[0],g1[1],g1[2],a))
    return img
def fx_sense(f):
    img = blank(16, 16); r, a = [(2,255),(4,230),(6,170),(7.2,90)][f]
    for x, y in circ_pts(r): over(img, x, y, (127,233,255,a))
    if f < 3: [over(img, x, y, (255,255,255,a)) for x, y in [(7,7),(8,7),(7,8),(8,8)]]
    return img
def fx_push(f):
    img = blank(16, 16); a = [255,240,190,100][f]; base = 2 + f*2
    for r in (base, base+3):
        for y in range(16):
            for x in range(16):
                ang = math.atan2(y-7.5, x-3.5); d = math.hypot(x-3.5, y-7.5)
                if abs(d-r) < 0.6 and abs(ang) < 0.95: over(img, x, y, (190,250,245,a if r == base else a//2))
    for x, y in [(1,7),(2,7),(1,8),(0,5),(1,5),(0,10),(1,10)][:2+f]: over(img, x, y, (255,255,255,a))
    return img
def fx_ward(f):
    img = blank(16, 16); r, a = [3,5,6,7][f], [255,255,230,150][f]
    pts = rot_points(7.5, 7.5, r, 6)
    d = ImageDraw.Draw(img)
    m = Image.new('L', (16,16), 0); md = ImageDraw.Draw(m); md.polygon(pts, outline=255)
    arr = np.array(m)
    for y in range(16):
        for x in range(16):
            if arr[y, x]: over(img, x, y, (hx('#6FE0D0')[0], hx('#6FE0D0')[1], hx('#6FE0D0')[2], a) if (x+y) % 2 else (255,214,107,a))
    if f >= 1:
        for x, y in rot_points(7.5, 7.5, r*0.5, 6): over(img, int(round(x)), int(round(y)), (255,255,255,a//2))
    return img
def fx_shadow(f):
    rng = random.Random(7+f); img = blank(16, 16)
    r = [2.2, 4, 5.5, 6.5][f]; a = [255,245,200,110][f]
    for y in range(16):
        for x in range(16):
            d = math.hypot(x-7.5, (y-7.5)*1.15) + rng.uniform(-0.9, 0.9) * (0.5 + f*0.4)
            if f >= 2 and rng.random() < 0.1*f and d > r*0.5: continue
            if d < r*0.62: over(img, x, y, (26,16,34,a))
            elif d < r: over(img, x, y, (142,123,168,int(a*0.85)))
    return img
for name, fn in [('light',fx_light),('heal',fx_heal),('growth',fx_growth),('sense',fx_sense),('push',fx_push),('ward',fx_ward),('shadow',fx_shadow)]:
    for f in range(4): save(fn(f), f'particle/spell_{name}_{f}.png')
    pdef(f'spell_{name}', [f'spell_{name}_{f}' for f in range(4)])
