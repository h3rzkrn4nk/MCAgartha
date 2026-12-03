from lib import *
S = math.pi

# ================= HUD METERS (81x9 bars + 9x9 icons) =================
def crystal_bar(bg=True):
    w, h = 81, 9; img = blank(w, h)
    if bg:
        for y in range(h):
            for x in range(w):
                edge = x in (0, w-1) or y in (0, h-1)
                if (x in (0, w-1)) and (y in (0, h-1)): continue
                c = hx('#0A1630') if edge else lerp(hx('#16294A'), hx('#0C1A36'), (y-1)/7)
                if not edge and (x + y*2) % 9 == 0: c = hx('#1E3A66')       # faint facet glints
                img.putpixel((x, y), c)
        for x in range(1, w-1): over(img, x, 0, hx('#2E6FD1'))                    # lit top rim
        for x in (20, 40, 60): 
            for y in (0, 8): over(img, x, y, hx('#7FE9FF'))                        # tick studs
    else:
        for y in range(1, h-1):
            for x in range(1, w-1):
                t = (y-1)/6
                c = lerp(hx('#C9FBFF'), hx('#2E8FE0'), t) if y < 5 else lerp(hx('#4FC9F0'), hx('#2A6FD1'), (y-4)/3)
                if (x + y) % 8 == 0: c = lerp(c, (255,255,255,255), 0.35)         # diagonal facet seams
                if (x - y) % 8 == 0: c = lerp(c, hx('#14407A'), 0.45)
                img.putpixel((x, y), c)
        for x in range(1, w-1): img.putpixel((x, 1), hx('#E8FFFF'))
    return img
save(crystal_bar(True),  'gui/sprites/hud/vril_meter_background.png')
save(crystal_bar(False), 'gui/sprites/hud/vril_meter_progress.png')

def corruption_bar(bg=True):
    w, h = 81, 9; img = blank(w, h)
    cracks = [(8,1,10,4),(10,4,9,7),(27,7,29,4),(29,4,28,2),(45,1,47,3),(47,3,46,6),(46,6,48,8),(63,2,62,5),(62,5,64,7),(74,1,73,4)]
    for y in range(h):
        for x in range(w):
            edge = x in (0, w-1) or y in (0, h-1)
            if (x in (0, w-1)) and (y in (0, h-1)): continue
            if bg:
                c = hx('#0A060F') if edge else lerp(hx('#1C1228'), hx('#0E0816'), (y-1)/7)
                img.putpixel((x, y), c)
            elif not edge:
                c = lerp(hx('#B58AF0'), hx('#4A2A8A'), (y-1)/7)
                if y == 1: c = hx('#E0C8FF')
                img.putpixel((x, y), c)
    d = ImageDraw.Draw(img)
    for (x0, y0, x1, y1) in cracks: d.line([(x0,y0),(x1,y1)], fill=hx('#0A060F') if not bg else hx('#4A2A7A'))
    if not bg:
        for (x0, y0, x1, y1) in cracks: over(img, x0+1, y0, hx('#E0C8FF') + ()) if False else None
    if bg:
        for x in (20, 40, 60):                                                       # stage notches 25/50/75 %
            for y in range(0, 9): over(img, x, y, hx('#8E7BA8') if y in (0, 8) else (142,123,168,110))
    return img
save(corruption_bar(True),  'gui/sprites/hud/corruption_meter_background.png')
save(corruption_bar(False), 'gui/sprites/hud/corruption_meter_progress.png')

def crystal_icon():
    img = blank(9, 9)
    pts = [(4,0),(6,2),(7,6),(4,8),(1,6),(2,2)]
    m = mask(lambda d: d.polygon(pts, fill=255), 9)
    img = paint(m, hx('#E8FFFF'), hx('#2E8FE0'), hx('#0A1630'))
    for x, y in ((3,2),(3,3),(4,2)): over(img, x, y, (255,255,255,230))
    return img
save(crystal_icon(), 'gui/sprites/hud/vril_icon.png')
def shard_icon():
    m = mask(lambda d: d.polygon([(4,0),(7,3),(6,8),(3,8),(1,4)], fill=255), 9)
    img = paint(m, hx('#C9A8F5'), hx('#4A2A8A'), hx('#0A060F'))
    ImageDraw.Draw(img).line([(4,1),(3,4),(5,6),(4,8)], fill=hx('#0A060F'))
    return img
save(shard_icon(), 'gui/sprites/hud/corruption_icon.png')

# ================= BOSS BARS (182x5) =================
W = 182
def boss_bar(rows, bg_frame, bg_fill, studs, rowfn=None, tickcol=None):
    bg = blank(W, 5); pr = blank(W, 5)
    for y in range(5):
        for x in range(W):
            if (x in (0, W-1)) and y in (0, 4): continue
            edge = x in (0, W-1) or y in (0, 4)
            bg.putpixel((x, y), bg_frame if edge else bg_fill)
            if 0 < x < W-1 and 0 < y < 4:
                c = rows[y-1]
                if rowfn: c = rowfn(x, y, c)
                pr.putpixel((x, y), c)
    for x in (45, 91, 136):
        for y in range(5): over(bg, x, y, tickcol or studs)
    for x in (0, W-1): over(bg, x, 2, studs)
    return bg, pr
# Sunwarden: ivory stone and bronze, block seams
sw = boss_bar([hx('#FFF0B5'), hx('#F2C75A'), hx('#B8832F')], hx('#8A6A34'), hx('#1A140C'), hx('#FFF0B5'),
              rowfn=lambda x, y, c: lerp(c, hx('#6B4A1E'), 0.55) if x % 14 == 0 else c, tickcol=hx('#C9A04A'))
# Hollow King: charcoal, violet veins, bone frame
def hk_row(x, y, c): return lerp(c, hx('#0E0A14'), 0.7) if (x*3 + y*5) % 29 in (0, 1) else c
hk = boss_bar([hx('#B79BE0'), hx('#7A5AB0'), hx('#3A2A55')], hx('#C8BFA8'), hx('#0E0A14'), hx('#E8E0C8'), rowfn=hk_row, tickcol=hx('#8E7BA8'))
# Avatar: black core, gold -> violet corona gradient
def av_row(x, y, c):
    g = lerp(hx('#FFD66B'), hx('#8E5BD0'), x/(W-1)); 
    return lerp(g, hx('#120A1A'), [0.0, 0.18, 0.55][y-1])
av = boss_bar([hx('#000000')]*3, hx('#6A4AA0'), hx('#050308'), hx('#FFD66B'), rowfn=av_row, tickcol=hx('#8E5BD0'))
# Avatar trials: Song (gold-teal), Light (white-gold), Silence (violet-black with silver)
def song_row(x, y, c): return lerp(lerp(hx('#FFD66B'), hx('#6FE0D0'), 0.5+0.5*math.sin(x*0.22)), hx('#3A2A08'), [0.0, 0.2, 0.55][y-1])
def light_row(x, y, c): return lerp(lerp(hx('#FFFFFF'), hx('#FFE08A'), (x % 20)/20), hx('#8A6A34'), [0.0, 0.15, 0.5][y-1])
def sil_row(x, y, c): 
    b = lerp(hx('#5E3E9A'), hx('#2A1848'), (y-1)/2)
    return hx('#C9C9E0') if (x*7 + y*3) % 37 == 0 else b
avs = boss_bar([hx('#000000')]*3, hx('#C9962F'), hx('#2A1E08'), hx('#FFF0B5'), rowfn=song_row)
avl = boss_bar([hx('#000000')]*3, hx('#F2E6C0'), hx('#2A2418'), hx('#FFFFFF'), rowfn=light_row)
avx = boss_bar([hx('#000000')]*3, hx('#3A2A55'), hx('#06030C'), hx('#8E7BA8'), rowfn=sil_row)
for name, (bg, pr) in (('sunwarden', sw), ('hollow_king', hk), ('avatar', av), ('avatar_song', avs), ('avatar_light', avl), ('avatar_silence', avx)):
    save(bg, f'gui/sprites/boss_bar/{name}_background.png'); save(pr, f'gui/sprites/boss_bar/{name}_progress.png')

# ================= RITUAL & PUZZLE INDICATORS =================
pe = paint(mask(lambda d: d.polygon([(3.5,0),(7,3.5),(3.5,7),(0,3.5)], outline=255), 8), hx('#8A6A34'), hx('#5A4220'))
save(pe, 'gui/sprites/ritual/pip_empty.png')
pf = comp(paint(mask(lambda d: d.polygon([(3.5,0),(7,3.5),(3.5,7),(0,3.5)], fill=255), 8), hx('#FFF6D0'), hx('#E8B63F'), hx('#4A3210')))
save(pf, 'gui/sprites/ritual/pip_full.png')
def rbar(fill):
    img = blank(64, 7)
    for y in range(7):
        for x in range(64):
            if x in (0, 63) and y in (0, 6): continue
            edge = x in (0, 63) or y in (0, 6)
            if not fill: img.putpixel((x, y), hx('#3B2A18') if edge else lerp(hx('#1C1410'), hx('#0E0A08'), (y-1)/4))
            elif not edge:
                c = lerp(hx('#FFF0B5'), hx('#D9A441'), (y-1)/4); c = lerp(c, hx('#6FE0D0'), 0.25) if (x % 8 == 0) else c
                img.putpixel((x, y), c)
    return img
save(rbar(False), 'gui/sprites/ritual/progress_background.png'); save(rbar(True), 'gui/sprites/ritual/progress_fill.png')
def sun_disc(img, col_outer, col_in):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x-7.5, y-7.5)
            if d <= 5.6: over(img, x, y, col_in)
            elif d <= 6.8: over(img, x, y, col_outer)
    for k in range(8):
        a = k*S/4
        for r in (7.2, 7.9): over(img, round(7.5+r*math.cos(a)), round(7.5+r*math.sin(a)), col_outer)
succ = blank(16, 16); sun_disc(succ, hx('#F2C75A'), hx('#2A6F68'))
d = ImageDraw.Draw(succ); d.line([(4,8),(7,11),(12,5)], fill=hx('#F3FFF8'), width=2)
save(succ, 'gui/sprites/ritual/success.png')
fail = blank(16, 16)
for y in range(16):
    for x in range(16):
        dd = math.hypot(x-7.5, y-7.5)
        if dd <= 5.6: over(fail, x, y, hx('#1A1022'))
        elif dd <= 6.8: over(fail, x, y, hx('#8E5BD0'))
d = ImageDraw.Draw(fail); d.line([(4,4),(7,7),(6,9),(11,12)], fill=hx('#C9A8F5')); d.line([(11,4),(8,7)], fill=hx('#C9A8F5')); d.line([(3,11),(6,9)], fill=hx('#8E5BD0'))
save(fail, 'gui/sprites/ritual/failure.png')
pend = blank(16, 16)
for y in range(16):
    for x in range(16):
        dd = math.hypot(x-7.5, y-7.5)
        if 5.2 <= dd <= 6.6: over(pend, x, y, hx('#8A6A34') if (x+y) % 2 else hx('#C9A04A'))
over(pend, 7, 7, hx('#C9A04A')); over(pend, 8, 8, hx('#C9A04A')); over(pend, 7, 8, hx('#8A6A34')); over(pend, 8, 7, hx('#8A6A34'))
save(pend, 'gui/sprites/ritual/pending.png')
