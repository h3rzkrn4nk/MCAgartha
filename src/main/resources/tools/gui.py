from lib import *
S = math.pi
INK = hx('#3B2A18'); BRONZE = hx('#8A6A34'); GOLD = hx('#C9A04A'); GOLD_L = hx('#F2C75A'); SHADE = hx('#A68850'); HILITE = hx('#F8EFD0')

def framed(w, h, seed, ornament=True, round_corner=True, frame=(INK, GOLD, SHADE)):
    img = parchment(w, h, seed, edge=4)
    a = ImageDraw.Draw(img)
    a.rectangle([0, 0, w-1, h-1], outline=frame[0])
    a.rectangle([1, 1, w-2, h-2], outline=frame[1])
    a.rectangle([2, 2, w-3, h-3], outline=frame[2])
    if round_corner:
        for (x, y) in ((0,0),(w-1,0),(0,h-1),(w-1,h-1)): img.putpixel((x, y), (0,0,0,0))
        for (x, y) in ((1,1),(w-2,1),(1,h-2),(w-2,h-2)): img.putpixel((x, y), frame[0])
    if ornament:
        for (sx, sy, ox, oy) in ((1,1,3,3),(-1,1,w-4,3),(1,-1,3,h-4),(-1,-1,w-4,h-4)):
            for k in range(0, 5):
                over(img, ox + sx*k if sx > 0 else ox - k + 0, oy, frame[1]); over(img, ox, oy + sy*k if sy > 0 else oy - k, frame[1])
            over(img, ox, oy, GOLD_L)
    return img

# ---------------- Dialogue ----------------
dp = framed(48, 48, 11); save(dp, 'gui/sprites/dialogue/panel.png'); nine_slice('gui/sprites/dialogue/panel.png', 48, 48, 10)
pf = blank(40, 40)                                           # portrait frame (transparent centre)
d = ImageDraw.Draw(pf)
d.rectangle([0,0,39,39], outline=INK); d.rectangle([1,1,38,38], outline=GOLD); d.rectangle([2,2,37,37], outline=hx('#6B4E22')); d.rectangle([3,3,36,36], outline=INK)
for (x, y) in ((0,0),(39,0),(0,39),(39,39)): pf.putpixel((x, y), (0,0,0,0))
for (x, y) in ((2,2),(37,2),(2,37),(37,37)): pf.putpixel((x, y), GOLD_L)
for x in range(15, 25): over(pf, x, 0, GOLD_L); over(pf, x, 39, GOLD_L)
save(pf, 'gui/sprites/dialogue/portrait_frame.png')

def button(kind, w=200, h=20):
    if kind == 'normal':   tones = [hx(c) for c in ['#EBDCAE','#E2D09C','#D8C48E','#CDB87F']]; fr = (INK, BRONZE); hi = HILITE; lo = hx('#B79B63')
    elif kind == 'hover':  tones = [hx(c) for c in ['#F8EFC8','#F3E6B8','#EBDBA6','#E2D098']]; fr = (INK, GOLD_L); hi = hx('#FFFBE6'); lo = hx('#D8B864')
    else:                  tones = [hx(c) for c in ['#C9C0A8','#C0B79F','#B7AE96','#AEA58E']]; fr = (hx('#4A4338'), hx('#7A725F')); hi = hx('#D6CEB8'); lo = hx('#9A927C')
    img = parchment(w, h, 5 if kind != 'hover' else 6, edge=0, tones=tones)
    d = ImageDraw.Draw(img)
    d.rectangle([0,0,w-1,h-1], outline=fr[0]); d.rectangle([1,1,w-2,h-2], outline=fr[1])
    d.line([(2,2),(w-3,2)], fill=hi); d.line([(2,h-3),(w-3,h-3)], fill=lo)
    for (x, y) in ((0,0),(w-1,0),(0,h-1),(w-1,h-1)): img.putpixel((x, y), (0,0,0,0))
    if kind == 'hover':
        for x in range(8, w-8): over(img, x, h-4, (47,143,138,255) if x % 2 else (111,224,208,255))
    return img
for k in ('normal', 'hover', 'disabled'):
    save(button(k), f'gui/sprites/dialogue/choice_{k}.png'); nine_slice(f'gui/sprites/dialogue/choice_{k}.png', 200, 20, 5)
def divider(w=96, h=7):
    img = blank(w, h); c = w//2
    for x in range(w):
        t = abs(x - c)/c
        if 10 < abs(x-c): over(img, x, 3, (138,106,52,int(255*(1-t)**0.8)))
        if 10 < abs(x-c) < 40: over(img, x, 4, (201,160,74,int(180*(1-t))))
    for (dx, dy) in [(0,0),(-1,0),(1,0),(0,-1),(0,1),(-2,0),(2,0),(0,-2),(0,2)][:5]: over(img, c+dx, 3+dy, GOLD_L if (dx, dy) == (0,0) else GOLD)
    for dx in (-6,-5,-4,5,6,7)[:]: over(img, c+dx-(1 if dx < 0 else 0), 3, GOLD)
    return img
save(divider(), 'gui/sprites/dialogue/divider.png')

# ---------------- Journal ----------------
LEATHER = [hx('#3A2616'), hx('#4A3320'), hx('#5C4026'), hx('#6B4A2B')]
def journal():
    w, h = 292, 180; img = Image.new('RGBA', (w, h), (0,0,0,0))
    rng = np.random.default_rng(3)
    lea = Image.new('RGBA', (w, h)); lp = lea.load()
    nz = vnoise(w, h, 5, rng)
    for y in range(h):
        for x in range(w): lp[x, y] = LEATHER[min(3, int(nz[y, x]*3.2))]
    img.alpha_composite(lea)
    d = ImageDraw.Draw(img); d.rectangle([0,0,w-1,h-1], outline=hx('#1E130A'))
    left = parchment(138, 168, 21, edge=6); right = parchment(138, 168, 22, edge=6)
    img.alpha_composite(left, (7, 6)); img.alpha_composite(right, (147, 6))
    for x0 in (7, 147):                                       # page edge lines + gold margin rule
        d.rectangle([x0+8, 14, x0+129, 159], outline=hx('#B79B63'))
    for y in range(8, 172):                                   # spine gutter
        for k in range(7):
            over(img, 145 - k, y, (60, 38, 20, int(150*(1-k/7)))); over(img, 146 + k, y, (60, 38, 20, int(150*(1-k/7))))
        over(img, 145, y, hx('#2A1A0E')); over(img, 146, y, hx('#2A1A0E'))
    for y in range(12, 170, 12): over(img, 145, y, hx('#C9A04A')); over(img, 146, y, hx('#C9A04A'))   # stitching
    for (cx, cy) in ((4,3),(287,3),(4,176),(287,176)): d.rectangle([cx-3, cy-2, cx+3, cy+2], fill=hx('#C9A04A'), outline=hx('#5A3E14'))
    for (x, y) in ((0,0),(w-1,0),(0,h-1),(w-1,h-1)): img.putpixel((x, y), (0,0,0,0))
    return img
save(journal(), 'gui/journal/book_spread.png')
def arrow(hover, back):
    img = blank(23, 13); col = GOLD_L if hover else hx('#4A3320'); out = hx('#1E130A')
    pts = [(1,6),(8,1),(8,4),(21,4),(21,8),(8,8),(8,11)]
    if not back: pts = [(22-x, y) for x, y in pts]
    m = mask(lambda d: d.polygon(pts, fill=255), 23); m = m.crop((0,0,23,13))
    return paint(m, col, lerp(col, (0,0,0,255), 0.25), out)
for h_ in (0, 1):
    for b_ in (0, 1): save(arrow(h_, b_), f'gui/journal/page_{"back" if b_ else "forward"}{"_hover" if h_ else ""}.png')
def tab(sel):
    w, h = 28, 24; img = blank(w, h)
    body = parchment(w-2, h-2, 41 + sel, edge=2) if sel else parchment(w-2, h-2, 41, edge=2, tones=[hx(c) for c in ['#C9B484','#BFA874','#B59E68','#A88F58','#9A8150','#8A7242']])
    img.alpha_composite(body, (1, 1)); d = ImageDraw.Draw(img)
    d.rectangle([0,0,w-1,h-1], outline=INK)
    if sel: d.line([(0, h-1),(w-1, h-1)], fill=(0,0,0,0)); d.rectangle([1,1,w-2,2], fill=GOLD)
    for (x, y) in ((0,0),(w-1,0)): img.putpixel((x, y), (0,0,0,0))
    return img
save(tab(0), 'gui/journal/tab.png'); save(tab(1), 'gui/journal/tab_selected.png')

# ---------------- Quest book skin ----------------
save(parchment(64, 64, 8, tile=True, tones=[hx(c) for c in ['#EADBAE','#E2D09E','#D9C58F','#D0BA82','#C6AF76']]), 'gui/quest_book/background_tile.png')
qp = framed(48, 48, 14, frame=(INK, BRONZE, hx('#6B4E22'))); save(qp, 'gui/quest_book/panel.png'); nine_slice('gui/quest_book/panel.png', 48, 48, 10)
def hexmask(r, c, ring=None):
    pts = rot_points(c, c, r, 6, start=-S/2)
    m = Image.new('L', (32, 32), 0); ImageDraw.Draw(m).polygon(pts, fill=255); return m, pts
def node(kind):
    img = blank(32, 32); m, pts = hexmask(15.2, 15.5)
    cols = {'normal': (hx('#E9D8A9'), hx('#8A6A34'), hx('#3B2A18')), 'complete': (hx('#CFF5E8'), hx('#F2C75A'), hx('#3A2A08')),
            'locked': (hx('#8C8A94'), hx('#5A5864'), hx('#1E1C24')), 'special': (hx('#D8C4F5'), hx('#C9962F'), hx('#2A1448'))}[kind]
    fill, rim, outl = cols
    img.alpha_composite(paint(m, rim, lerp(rim, (0,0,0,255), 0.35), outl))
    m2 = Image.new('L', (32, 32), 0); ImageDraw.Draw(m2).polygon(rot_points(15.5, 15.5, 12, 6, start=-S/2), fill=255)
    inner = paint(m2, fill, lerp(fill, (0,0,0,255), 0.18), lerp(rim, (0,0,0,255), 0.4))
    img.alpha_composite(inner)
    d = ImageDraw.Draw(img)
    if kind == 'complete':
        for k in range(6):
            x, y = pts[k]; d.rectangle([round(x)-1, round(y)-1, round(x)+1, round(y)+1], fill=GOLD_L)
    if kind == 'special':
        d.polygon(rot_points(15.5, 15.5, 9.5, 6, start=-S/2), outline=hx('#8E5BD0'))
        for k in range(6): x, y = pts[k]; d.point((round(x), round(y)), fill=hx('#FFF0B5'))
    if kind == 'locked':
        for y in range(6, 26, 4): d.line([(7, y), (24, y+0)], fill=(70,68,80,120))
    return img
for k in ('normal', 'complete', 'locked', 'special'): save(node(k), f'gui/quest_book/node_{k}.png')

# ---------------- Glyph wheel ----------------
N = 256; C = (N-1)/2
yy, xx = np.mgrid[0:N, 0:N]; rr = np.hypot(xx-C, yy-C); th = (np.arctan2(xx-C, -(yy-C)) % (2*S))
R_IN, R_OUT = 62, 124
par = np.array(parchment(N, N, 77, edge=0)).astype(np.uint8)
ring = np.zeros((N, N, 4), np.uint8)
in_ring = (rr >= R_IN) & (rr <= R_OUT)
ring[in_ring] = par[in_ring]
def band(r0, r1, col):
    m = (rr >= r0) & (rr < r1); ring[m] = col
band(R_OUT-1, R_OUT+0.5, INK); band(R_OUT-3, R_OUT-1, GOLD); band(R_OUT-4, R_OUT-3, SHADE)
band(R_IN-0.5, R_IN+1, INK); band(R_IN+1, R_IN+3, GOLD); band(R_IN+3, R_IN+4, SHADE)
band(R_IN+9, R_IN+10, hx('#B79B63')); band(R_OUT-10, R_OUT-9, hx('#B79B63'))     # glyph-lane rules
# 12 radial dividers between slots
for k in range(12):
    a = (k + 0.5) * 2*S/12
    for r in np.arange(R_IN+10, R_OUT-9, 0.5):
        x = int(round(C + r*math.sin(a))); y = int(round(C - r*math.cos(a))); ring[y, x] = (183, 155, 99, 255)
# outer rune ticks: gold/cyan beads on the outer border
for k in range(48):
    a = k*2*S/48; r = R_OUT - 6.5
    x = int(round(C + r*math.sin(a))); y = int(round(C - r*math.cos(a)))
    col = hx('#2F8F8A') if k % 12 == 0 else (hx('#C9A04A') if k % 4 == 0 else hx('#A68850'))
    ring[y, x] = col
    if k % 12 == 0: ring[y, x+1] = col; ring[y+1, x] = col; ring[y+1, x+1] = col
# soft drop shadow outside
sh = (rr > R_OUT+0.5) & (rr < R_OUT+3.5); ring[sh & (ring[..., 3] == 0)] = (10, 6, 4, 70)
save(Image.fromarray(ring, 'RGBA'), 'gui/glyph_wheel/ring.png')

def slot(kind, w=26, h=26):
    img = blank(w, h)
    if kind == 'locked': tones = [hx(c) for c in ['#6A6670','#625E69','#5A5662','#524E5A']]
    elif kind == 'selected': tones = [hx(c) for c in ['#CFF5F0','#BDEBE8','#AEDDDC','#9FCFD2']]
    else: tones = [hx(c) for c in ['#E9D8A9','#E0CD9A','#D6C18B','#CBB47D']]
    body = parchment(w-2, h-2, 90 + len(kind), edge=2, tones=tones)
    img.alpha_composite(body, (1, 1)); d = ImageDraw.Draw(img)
    out = {'normal': (INK, BRONZE), 'hover': (INK, GOLD_L), 'selected': (hx('#0E3A44'), hx('#7FE9FF')), 'locked': (hx('#1E1C24'), hx('#4A4854'))}[kind]
    d.rectangle([0,0,w-1,h-1], outline=out[0]); d.rectangle([1,1,w-2,h-2], outline=out[1])
    for (x, y) in ((0,0),(w-1,0),(0,h-1),(w-1,h-1)): img.putpixel((x, y), (0,0,0,0))
    for (x, y) in ((1,1),(w-2,1),(1,h-2),(w-2,h-2)): img.putpixel((x, y), out[0])
    if kind in ('hover', 'selected'):
        glow = hx('#FFD66B') if kind == 'hover' else hx('#7FE9FF')
        for (x, y) in ((2,2),(w-3,2),(2,h-3),(w-3,h-3)): img.putpixel((x, y), glow)
    if kind == 'locked':
        for y in range(3, h-3, 3): d.line([(3, y), (w-4, y)], fill=(40,38,48,110))
    return img
for k in ('normal', 'hover', 'selected', 'locked'): save(slot(k), f'gui/glyph_wheel/slot_{k}.png')

# wedge highlight (30 degrees, pointing up; the renderer rotates it)
wd = np.zeros((N, N, 4), np.uint8)
dth = np.minimum(th, 2*S - th)
m = in_ring & (dth <= S/12)
f = 1 - (dth/(S/12))**3
alpha = dither(np.where(m, 0.18 + 0.32*f, 0), 5)
wd[..., 0] = 255; wd[..., 1] = 226; wd[..., 2] = 130; wd[..., 3] = (alpha*255).astype(np.uint8)
edge = m & (np.abs(dth - S/12) < 0.012)
wd[edge] = (255, 240, 180, 230)
save(Image.fromarray(wd, 'RGBA'), 'gui/glyph_wheel/wedge_highlight.png')

# hub (64x64): the Black Sun in miniature
H = 64; hc = (H-1)/2; hy, hxg = np.mgrid[0:H, 0:H]; hr = np.hypot(hxg-hc, hy-hc); hth = np.arctan2(hxg-hc, -(hy-hc))
hub = np.zeros((H, H, 4), np.uint8)
def hband(r0, r1, col): hub[(hr >= r0) & (hr < r1)] = col
hband(0, 30, hx('#1C1410')); hband(0, 29, hx('#2A1E14'))
hband(20, 22, hx('#3B2A18'))
for r0, r1, c in ((22, 24, '#5E3E9A'), (24, 26, '#8E5BD0'), (26, 28, '#C9962F'), (28, 29.5, '#F2C75A')): hband(r0, r1, hx(c))
for k in range(16):                                                       # corona flicker
    a = k*2*S/16
    for r in (29.5, 30.5):
        x = int(round(hc + r*math.sin(a))); y = int(round(hc - r*math.cos(a))); 
        if 0 <= x < H and 0 <= y < H: hub[y, x] = hx('#FFD66B') if k % 2 == 0 else hx('#8E5BD0')
hband(0, 19.5, hx('#050308')); hband(19.5, 20.5, hx('#2A1840'))
hub[(hr < 20) & (hr > 18) & (((hxg + hy) % 3) == 0)] = hx('#3A2A55')
save(Image.fromarray(hub, 'RGBA'), 'gui/glyph_wheel/hub.png')

# ======= Mod icon (128x128) =======
M = 64; mc = (M-1)/2; my, mx = np.mgrid[0:M, 0:M]; mr = np.hypot(mx-mc, my-mc); mt = np.arctan2(mx-mc, -(my-mc))
rng = np.random.default_rng(5)
ang_noise = np.interp(np.arctan2(my-mc, mx-mc).ravel(), np.linspace(-S, S, 25), rng.random(25)).reshape(M, M)
bgt = np.clip(mr/45, 0, 1)[..., None]
bg = np.array([22, 34, 64], np.float32)*(1-bgt) + np.array([8, 10, 22], np.float32)*bgt
img = np.zeros((M, M, 3), np.float32) + bg
edge = 25 + 4.0*ang_noise
t = (mr - 17.5)/(edge - 17.5)
I = np.where((t >= 0) & (t <= 1), np.clip(1 - t, 0, 1)**0.55, 0.0) + 0.35*np.exp(-np.clip(mr-17.5, 0, None)/7)*(mr > 17.5)
for k in range(14):                                                       # flares
    a_ = k*2*S/14 + 0.2; da = np.abs(((mt - a_ + S) % (2*S)) - S)
    I += (da < 0.05) * (mr > 24) * np.clip(1 - (mr-24)/(5 + 5*(k % 3)), 0, 1) * 0.8
I = dither(np.clip(I, 0, 1), 6)
tt = np.clip(t, 0, 1)[..., None]
violet = np.array([170, 104, 240], np.float32); gold = np.array([255, 208, 96], np.float32); amber = np.array([232, 140, 40], np.float32)
glowc = np.where(tt < 0.5, violet*(1 - tt/0.5) + gold*(tt/0.5), gold*(1 - (tt-0.5)/0.5) + amber*((tt-0.5)/0.5))
glowc = np.where(((mr > 24) & (t > 1))[..., None], gold, glowc)
hot = np.clip((I - 0.85)/0.15, 0, 1)[..., None] * ((tt > 0.2) & (tt < 0.6))
glowc = glowc*(1-hot*0.6) + np.array([255, 246, 210], np.float32)*hot*0.6
img = img*(1 - I[..., None]) + glowc*I[..., None]
disc = mr <= 17.5; rim = (mr > 16) & (mr <= 17.8)
img[disc] = (3, 2, 6); img[rim & disc] = (40, 24, 64)
img[(mr > 17) & (mr <= 17.8)] = img[(mr > 17) & (mr <= 17.8)]*0.4 + np.array([60, 36, 96])*0.6
for _ in range(34):                                                         # stars
    x, y = rng.integers(0, M, 2)
    if mr[y, x] > 31: img[y, x] = (255, 244, 214)
logo = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB').convert('RGBA')
save(scale_nn(logo, 2), 'icon/agartha.png')
