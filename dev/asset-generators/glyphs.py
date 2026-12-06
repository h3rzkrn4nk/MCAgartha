from lib import *
S = math.pi

# ============ GLYPH SYMBOLS (16x16 masks) ============
def ray_lines(d, cx, cy, r0, r1, n=8, off=0):
    for k in range(n):
        a = off + k*2*S/n
        d.line([(round(cx+r0*math.cos(a)), round(cy+r0*math.sin(a))), (round(cx+r1*math.cos(a)), round(cy+r1*math.sin(a)))], fill=255)
def star(d, cx, cy, ro, ri, n):
    pts = []
    for k in range(2*n):
        r = ro if k % 2 == 0 else ri; a = -S/2 + k*S/n
        pts.append((cx+r*math.cos(a), cy+r*math.sin(a)))
    d.polygon(pts, fill=255)

# ---- Forms ----
def f_self(d):   d.ellipse([2,2,13,13], outline=255); d.rectangle([6,6,9,9], fill=255)
def f_touch(d):  d.rectangle([7,1,8,7], fill=255); d.polygon([(4,7),(11,7),(7.5,12)], fill=255); d.line([(2,14),(13,14)], fill=255)
def f_projectile(d):
    d.line([(2,13),(9,6)], fill=255, width=2); d.polygon([(14,1),(5,3),(12,10)], fill=255); d.point([(1,10),(3,14)], fill=255)
def f_ring(d):
    d.ellipse([4,4,11,11], outline=255); d.rectangle([7,7,8,8], fill=255); ray_lines(d, 7.5, 7.5, 5.8, 7.6, 8)
def f_beam(d):
    d.ellipse([1,5,5,9], fill=255); d.rectangle([5,7,11,8], fill=255); d.polygon([(14,7.5),(10,3),(10,12)], fill=255)
def f_cone(d):
    d.polygon([(2,7.5),(13,2),(13,13)], outline=255); d.line([(2,7.5),(13,7.5)], fill=255); d.line([(7,7),(7,8)], fill=255)
def f_target(d):
    d.ellipse([3,3,12,12], outline=255)
    for r in ([7,0,8,3],[7,12,8,15],[0,7,3,8],[12,7,15,8]): d.rectangle(r, fill=255)
    d.rectangle([7,7,8,8], fill=255)
def f_summon(d):
    d.line([(3,14),(3,7)], fill=255); d.line([(12,14),(12,7)], fill=255); d.arc([3,2,12,12], 180, 360, fill=255)
    d.rectangle([7,7,8,11], fill=255); d.line([(1,14),(14,14)], fill=255)

# ---- Effects ----
def e_light(d):  d.ellipse([5,5,10,10], fill=255); ray_lines(d, 7.5, 7.5, 5, 7.4, 8)
def e_grow(d):
    d.rectangle([7,6,8,13], fill=255); d.ellipse([1,2,7,6], fill=255); d.ellipse([8,1,14,5], fill=255); d.line([(3,14),(12,14)], fill=255); d.point([(5,12),(10,12)], fill=255)
def e_heal(d):   d.rectangle([6,2,9,13], fill=255); d.rectangle([2,6,13,9], fill=255)
def e_sense(d):
    d.rectangle([3,7,4,8], fill=255); d.arc([0,4,8,12], -55, 55, fill=255); d.arc([-3,1,11,15], -50, 50, fill=255); d.arc([-6,-2,14,18], -42, 42, fill=255)
def e_push(d):
    for x in (1, 5, 9):
        d.line([(x,2),(x+4,7),(x,12)], fill=255); d.line([(x+1,2),(x+5,7),(x+1,12)], fill=255)
def e_harm(d):   star(d, 7.5, 7.5, 7.2, 2.8, 8)
def e_ward(d):
    d.polygon([(2,2),(13,2),(13,8),(7.5,14),(2,8)], outline=255); d.polygon([(5,5),(10,5),(10,8),(7.5,11),(5,8)], fill=255)
def e_shadow(d): d.ellipse([2,2,13,13], fill=255); d.ellipse([6,0,17,11], fill=0)
def e_drain(d):
    d.polygon([(7.5,1),(12,8),(12,10),(10,13),(5,13),(3,10),(3,8)], fill=255); d.line([(5,9),(5,11)], fill=0); d.line([(7,6),(7,10)], fill=0)
def e_cleanse(d): d.polygon([(7.5,1),(9,6),(14,7.5),(9,9),(7.5,14),(6,9),(1,7.5),(6,6)], fill=255)
def e_bind(d):   d.ellipse([1,4,9,11], outline=255); d.ellipse([6,4,14,11], outline=255)
def e_reveal(d): d.ellipse([2,2,9,9], outline=255); d.line([(9,9),(13,13)], fill=255, width=2); d.point([(4,4)], fill=255)
def e_air(d):
    for y, x1 in ((4, 9), (8, 11), (12, 8)):
        d.line([(1,y),(x1,y)], fill=255); d.ellipse([x1, y-2, x1+3, y+1], outline=255)
def e_rain(d):
    for x, y in ((4,1),(11,3),(7,8)):
        d.polygon([(x,y),(x+2,y+3),(x+2,y+5),(x,y+6),(x-2,y+5),(x-2,y+3)], fill=255)
def e_portal(d): d.ellipse([3,1,12,14], outline=255); d.ellipse([6,5,9,10], fill=255)
def e_float(d):
    d.polygon([(7.5,1),(12,6),(3,6)], fill=255); d.rectangle([7,6,8,10], fill=255); d.line([(3,13),(12,13)], fill=255); d.line([(5,11),(10,11)], fill=255)

# ---- Modifiers ----
def m_duration(d):
    d.line([(3,2),(12,2)], fill=255); d.line([(3,13),(12,13)], fill=255)
    d.polygon([(3,2),(12,2),(7.5,7.5)], outline=255); d.polygon([(7.5,7.5),(3,13),(12,13)], outline=255); d.polygon([(5,13),(10,13),(7.5,10)], fill=255)
def m_radius(d):
    d.ellipse([4,4,11,11], outline=255); d.line([(1,7),(14,7)], fill=255); d.polygon([(0,7.5),(3,5),(3,10)], fill=255); d.polygon([(15,7.5),(12,5),(12,10)], fill=255)
def m_power(d):  d.polygon([(9,1),(3,8),(7,8),(5,14),(12,6),(8,6)], fill=255)
def m_range(d):
    d.line([(1,7),(14,7)], fill=255); d.line([(1,4),(1,11)], fill=255); d.line([(14,4),(14,11)], fill=255)
    for x in (4, 7, 10): d.line([(x,5),(x,9)], fill=255)
def m_speed(d):
    d.polygon([(14,7.5),(8,3),(8,12)], fill=255)
    for (a, b, y) in ((1,6,5),(2,7,8),(0,5,11)): d.line([(a,y),(b,y)], fill=255)
def m_echo(d):
    d.rectangle([10,7,11,8], fill=255); d.arc([8,5,14,11], 110, 250, fill=255); d.arc([5,2,17,14], 115, 245, fill=255); d.arc([2,-1,20,17], 120, 240, fill=255)
def m_split(d):
    d.line([(7,14),(7,8)], fill=255); d.line([(8,14),(8,8)], fill=255); d.line([(7,8),(3,5)], fill=255); d.line([(8,8),(12,5)], fill=255)
    d.line([(3,5),(3,3)], fill=255); d.line([(12,5),(12,3)], fill=255)
    d.polygon([(3,0.5),(0,4),(6,4)], fill=255); d.polygon([(12,0.5),(9,4),(15,4)], fill=255)
def m_delay(d):
    d.ellipse([2,2,13,13], outline=255); d.line([(7,7),(7,4)], fill=255); d.line([(8,8),(10,10)], fill=255); d.rectangle([7,7,8,8], fill=255)
def m_linger(d):
    pts = [(7.5+0.5*a*math.cos(a), 7.5+0.5*a*math.sin(a)) for a in np.linspace(0, 4*S, 60)]
    d.line(pts, fill=255)
def m_focus(d):
    for x in (1, 2): d.line([(x,3),(x+4,7),(x,12)], fill=255)
    for x in (14, 13): d.line([(x,3),(x-4,7),(x,12)], fill=255)
    d.rectangle([7,6,8,8], fill=255)
def m_leyline(d):
    d.line([(1,13),(7,8)], fill=255); d.line([(8,7),(14,2)], fill=255); d.line([(2,2),(7,7)], fill=255); d.line([(8,8),(13,13)], fill=255); d.ellipse([6,6,9,9], fill=255)
def m_invert(d):
    d.line([(4,13),(4,5)], fill=255); d.line([(5,13),(5,5)], fill=255); d.polygon([(4.5,1),(1,6),(8,6)], fill=255)
    d.line([(10,2),(10,10)], fill=255); d.line([(11,2),(11,10)], fill=255); d.polygon([(10.5,14),(7,9),(14,9)], fill=255)

GROUPS = {
 'form':     dict(top=hx('#FFE9A3'), bot=hx('#E8B63F'), out=hx('#4A3210'), items=[('self',f_self),('touch',f_touch),('projectile',f_projectile),('ring',f_ring),('beam',f_beam),('cone',f_cone),('target',f_target),('summon',f_summon)]),
 'effect':   dict(top=hx('#D2FBFF'), bot=hx('#4FC9E8'), out=hx('#0E3050'), items=[('light',e_light),('grow',e_grow),('heal',e_heal),('sense',e_sense),('push',e_push),('harm',e_harm),('ward',e_ward),('shadow',e_shadow),('drain',e_drain),('cleanse',e_cleanse),('bind',e_bind),('reveal',e_reveal),('air',e_air),('rain',e_rain),('portal',e_portal),('float',e_float)]),
 'modifier': dict(top=hx('#F0DCFF'), bot=hx('#B586EA'), out=hx('#321A55'), items=[('duration',m_duration),('radius',m_radius),('power',m_power),('range',m_range),('speed',m_speed),('echo',m_echo),('split',m_split),('delay',m_delay),('linger',m_linger),('focus',m_focus),('leyline',m_leyline),('invert',m_invert)]),
}
GLYPH_IDS = []
for g, spec in GROUPS.items():
    for name, fn in spec['items']:
        save(paint(mask(fn), spec['top'], spec['bot'], spec['out']), f'gui/sprites/glyph/{g}_{name}.png')
        GLYPH_IDS.append(f'{g}_{name}')

# ============ PATH EMBLEMS (16x16, multi-layer) ============
def L(fn, top, bot, out=None, size=16): return paint(mask(fn, size), top, bot, out)
# Keeper: flame in a leaf cup
keeper = comp(
    L(lambda d: d.polygon([(2,9),(5,13),(8,14),(11,13),(14,9),(11,11),(8,12),(5,11)], fill=255), hx('#8FE8A8'), hx('#2F8F6A'), hx('#103A2A')),
    L(lambda d: d.polygon([(8,1),(11,6),(11,9),(8,12),(5,9),(5,6)], fill=255), hx('#FFF0B5'), hx('#F29A2E'), hx('#5A2A08')),
    L(lambda d: d.polygon([(8,6),(9.5,9),(8,11),(6.5,9)], fill=255), hx('#FFFFFF'), hx('#FFD66B')))
# Seeker: compass star with lens
seeker = comp(
    L(lambda d: star(d, 7.5, 7.5, 7.4, 2.6, 4), hx('#D2FBFF'), hx('#3FA9E0'), hx('#0E2A50')),
    L(lambda d: d.ellipse([5,5,10,10], fill=255), hx('#2E4B9A'), hx('#14243F'), hx('#7FE9FF')),
    L(lambda d: d.rectangle([7,7,8,8], fill=255), hx('#FFF0B5'), hx('#FFD66B')))
# Wayfarer: feather with wind curl
wayfarer = comp(
    L(lambda d: d.polygon([(2,14),(3,9),(7,4),(14,1),(12,8),(8,12)], fill=255), hx('#E8FFF6'), hx('#6FE0C0'), hx('#0E4A44')),
    L(lambda d: (d.line([(2,14),(11,4)], fill=255)), hx('#2E8F88'), hx('#2E8F88')),
    L(lambda d: d.arc([8,9,14,15], 200, 20, fill=255), hx('#E8FFF6'), hx('#E8FFF6')))
# Hollow: cracked ring around a void
def hollow_fn(d):
    d.ellipse([1,1,14,14], outline=255, width=2); d.line([(12,2),(9,6)], fill=0, width=1); d.line([(3,13),(6,10)], fill=0)
hollow = comp(
    L(hollow_fn, hx('#C9B0F0'), hx('#6A4AA0'), hx('#1E1030')),
    L(lambda d: d.ellipse([5,5,10,10], fill=255), hx('#1A1022'), hx('#0A0610'), hx('#8E7BA8')))
for n, im in (('keeper', keeper), ('seeker', seeker), ('wayfarer', wayfarer), ('hollow', hollow)): save(im, f'gui/sprites/path/{n}.png')

# ============ FACTION EMBLEMS (32x32) ============
def flame_fn(d):
    d.ellipse([1,1,30,30], outline=255, width=2)
    for k in range(12):
        a = k*2*S/12; d.line([(round(15.5+13*math.cos(a)), round(15.5+13*math.sin(a))), (round(15.5+15*math.cos(a)), round(15.5+15*math.sin(a)))], fill=255)
def flame_inner(d): d.polygon([(16,5),(22,13),(23,20),(16,28),(9,20),(10,13)], fill=255)
def flame_core(d):  d.polygon([(16,13),(19.5,19),(16,25),(12.5,19)], fill=255)
flame = comp(L(flame_fn, hx('#FFE9A3'), hx('#C9962F'), hx('#3A2608'), 32),
             L(flame_inner, hx('#FFF0B5'), hx('#F0872A'), hx('#4A1E06'), 32),
             L(flame_core, hx('#FFFFFF'), hx('#FFD66B'), None, 32))
def eye_out(d):
    d.polygon([(1,16),(8,9),(16,6),(24,9),(31,16),(24,23),(16,26),(8,23)], fill=255)
def eye_cut(d): d.polygon([(4,16),(9,11),(16,8.5),(23,11),(28,16),(23,21),(16,23.5),(9,21)], fill=255)
def eye_rays(d):
    for (x0,y0,x1,y1) in ((16,0,16,3),(7,2,9,5),(25,2,23,5),(2,6,5,8),(30,6,27,8)): d.line([(x0,y0),(x1,y1)], fill=255)
eye = comp(L(eye_rays, hx('#BFE9FF'), hx('#7FE9FF'), None, 32),
           L(eye_out, hx('#9AD8FF'), hx('#2E4B9A'), hx('#0A1630'), 32),
           L(eye_cut, hx('#F2FBFF'), hx('#C7DDF2'), None, 32),
           L(lambda d: d.ellipse([10,9,21,23], fill=255), hx('#7FE9FF'), hx('#2E6FD1'), hx('#14243F'), 32),
           L(lambda d: d.ellipse([14,12,17,19], fill=255), hx('#14243F'), hx('#0A1020'), None, 32),
           L(lambda d: d.rectangle([17,11,18,12], fill=255), hx('#FFFFFF'), hx('#FFFFFF'), None, 32))
def hring(d):
    d.ellipse([2,2,29,29], outline=255, width=4)
    d.polygon([(16,16),(31,0),(31,12)], fill=0)           # gap in the ring (silence)
    d.line([(6,25),(10,20)], fill=0); d.line([(24,22),(21,18)], fill=0)
hollowring = comp(L(hring, hx('#D7C4F5'), hx('#5E3E9A'), hx('#160A28'), 32),
                  L(lambda d: d.ellipse([10,10,21,21], fill=255), hx('#1A1022'), hx('#050308'), hx('#8E7BA8'), 32))
for n, im in (('flame', flame), ('eye', eye), ('hollow_ring', hollowring)): save(im, f'gui/sprites/faction/{n}.png')

# ============ SPELL-STATE ICONS (16x16) ============
lock = comp(
    L(lambda d: d.arc([4,1,11,9], 180, 360, fill=255, width=2) or d.line([(4,5),(4,8)], fill=255) or d.line([(11,5),(11,8)], fill=255), hx('#B8B0A8'), hx('#6E6862'), hx('#26221E')),
    L(lambda d: d.rectangle([3,7,12,14], fill=255), hx('#C9A04A'), hx('#7A5A22'), hx('#2A1C08')),
    L(lambda d: (d.rectangle([7,9,8,12], fill=255)), hx('#1A1208'), hx('#1A1208')))
save(lock, 'gui/sprites/spell_state/locked.png')
for i in range(8):                                    # cooldown sweep, i=0 fully covered
    img = blank(16, 16); cov = (8 - i)/8
    for y in range(16):
        for x in range(16):
            ang = (math.atan2(x-7.5, -(y-7.5)) % (2*S)) / (2*S)     # clockwise from top
            if ang >= 1 - cov: over(img, x, y, (12, 16, 36, 170 if (x+y) % 2 or cov > 0.5 else 140))
            if abs(ang - (1-cov)) < 0.012 and i > 0 and 0 < math.hypot(x-7.5, y-7.5) < 8.5: over(img, x, y, (127,233,255,230))
    save(img, f'gui/sprites/spell_state/cooldown_{i}.png')
def novril(d): d.polygon([(7.5,1),(12,6),(10,14),(5,14),(3,6)], outline=255); d.line([(3,13),(13,2)], fill=255)
save(comp(L(lambda d: d.polygon([(7.5,1),(12,6),(10,14),(5,14),(3,6)], outline=255), hx('#6B7FA8'), hx('#3A4A6E'), hx('#0A0E1C')),
          L(lambda d: d.line([(2,14),(13,1)], fill=255, width=1), hx('#C98AF0'), hx('#8E5BD0'), hx('#2A1448'))), 'gui/sprites/spell_state/no_vril.png')
# ready pulse frame (20x20)
fr = blank(20, 20)
for k in range(2, 6):
    for (x, y) in [(k,1),(19-k,1),(k,18),(19-k,18),(1,k),(18,k),(1,19-k),(18,19-k)]: over(fr, x, y, hx('#FFD66B') if k < 5 else hx('#FFF0B5'))
save(fr, 'gui/sprites/spell_state/ready_frame.png')

# ============ MOB EFFECT ICONS (18x18) ============
def effect_icon(bg_top, bg_bot, border, symbol_img, shine=True):
    img = blank(18, 18)
    for y in range(1, 17):
        for x in range(1, 17):
            if (x in (1,16)) and (y in (1,16)): continue
            edge = x in (1,16) or y in (1,16)
            c = border if edge else lerp(bg_top, bg_bot, (y-2)/13)
            img.putpixel((x, y), c)
    if shine:
        for x in range(3, 9): over(img, x, 2, (255,255,255,60))
    img.alpha_composite(symbol_img, (1, 1))
    return img
def eye_sym(stage):
    iris = [hx('#E8FBFF'), hx('#C9E8F5'), hx('#8E7BA8'), hx('#1A1022')][stage-1]
    img = blank(16, 16)
    almond = mask(lambda d: d.polygon([(1,8),(4,5),(8,4),(12,5),(15,8),(12,11),(8,12),(4,11)], fill=255))
    img.alpha_composite(paint(almond, hx('#EDEAF5'), hx('#A59BBB'), hx('#140A22')))
    for y in range(16):
        for x in range(16):
            if math.hypot(x-7.5, y-7.5) < 2.6: img.putpixel((x, y), iris)
    if stage >= 4:
        for x, y in ((7,7),(8,7),(7,8),(8,8)): img.putpixel((x, y), hx('#050308'))
    # cracks, one per stage
    cr = [[(12,3),(10,6)], [(3,3),(5,6),(4,8)], [(13,12),(10,10),(11,8)], [(2,12),(5,10),(6,12)]]
    for st in range(stage-1 if stage > 1 else 0):
        for (a, b) in zip(cr[st], cr[st][1:]): ImageDraw.Draw(img).line([a, b], fill=hx('#B58AF0'))
    return img
bgs = [(hx('#7A6AA8'), hx('#4A3E70'), hx('#241A3A')), (hx('#5E4A8E'), hx('#33244E'), hx('#1A1030')), (hx('#43306A'), hx('#1F1434'), hx('#120A22')), (hx('#2A1D44'), hx('#0C0714'), hx('#07040C'))]
for i, nm in enumerate(['touched','marked','hollowing','hollowed'], 1):
    save(effect_icon(*bgs[i-1], eye_sym(i)), f'mob_effect/corruption_{nm}.png')
ward_sym = comp(L(e_ward, hx('#FFF6D0'), hx('#E8B63F'), hx('#4A3210')), L(lambda d: d.rectangle([7,6,8,9], fill=255), hx('#7FE9FF'), hx('#2E6FD1')))
save(effect_icon(hx('#4FC9C0'), hx('#1F6E78'), hx('#0E3A44'), ward_sym), 'mob_effect/ward.png')
def bottle(body_top, body_bot, liquid, seal):
    img = blank(16, 16)
    img.alpha_composite(L(lambda d: (d.rectangle([6,1,9,3], fill=255)), hx('#B9945A'), hx('#7A5A2E'), hx('#2A1C08')))
    img.alpha_composite(L(lambda d: d.polygon([(6,4),(9,4),(13,8),(13,13),(11,14),(4,14),(2,13),(2,8)], fill=255), body_top, body_bot, hx('#14101C')))
    for y in range(8, 13):
        for x in range(3, 13):
            p = img.getpixel((x, y))
            if p[3] == 255 and sum(p[:3]) > 150: img.putpixel((x, y), liquid)
    over(img, 4, 9, (255,255,255,200)); over(img, 4, 10, (255,255,255,120))
    for x in range(6, 10): over(img, x, 4, seal)
    return img
b1 = bottle(hx('#E8E0F5'), hx('#A59BBB'), hx('#A06ADA'), hx('#F29AC0')); save(effect_icon(hx('#6F58A8'), hx('#3A2A60'), hx('#1A1030'), b1), 'mob_effect/dreamroot_tonic.png')
b2 = bottle(hx('#FFF0B5'), hx('#C9962F'), hx('#F2C75A'), hx('#F3E6BC')); save(effect_icon(hx('#D9B04A'), hx('#8A6420'), hx('#3A2608'), b2), 'mob_effect/keepers_draught.png')
cup = comp(L(lambda d: (d.polygon([(2,7),(13,7),(12,13),(3,13)], fill=255), d.arc([11,8,15,12], -90, 90, fill=255)), hx('#F3E6BC'), hx('#C2A66F'), hx('#2A1C08')),
           L(lambda d: d.rectangle([4,7,11,8], fill=255), hx('#9AD88A'), hx('#6BB070')),
           L(lambda d: (d.line([(5,5),(6,3),(5,1)], fill=255), d.line([(9,5),(10,3),(9,1)], fill=255)), hx('#FFFFFF'), hx('#DFF5EE')))
save(effect_icon(hx('#8FC9A8'), hx('#3F7A62'), hx('#17382C'), cup), 'mob_effect/mist_tea.png')
jar = comp(L(lambda d: d.rectangle([3,6,12,14], fill=255), hx('#7FB6F0'), hx('#2E5FB0'), hx('#0A1630')),
           L(lambda d: d.rectangle([4,3,11,6], fill=255), hx('#D8C08A'), hx('#9A7A44'), hx('#2A1C08')),
           L(lambda d: d.ellipse([6,8,9,11], fill=255), hx('#F2FBFF'), hx('#BFE3F5'), hx('#14243F')),
           L(lambda d: d.rectangle([7,9,8,10], fill=255), hx('#14243F'), hx('#14243F')))
save(effect_icon(hx('#6A9FD8'), hx('#2A4F8A'), hx('#0E1E40'), jar), 'mob_effect/seekers_salve.png')
# Spell effects shown in the inventory: Lantern Glow (self-cast Light) and Mending (Heal).
light_sym = L(e_light, hx('#FFFBE6'), hx('#F2C75A'), hx('#5A3A0A'))
save(effect_icon(hx('#E8C25A'), hx('#9A6A18'), hx('#3A2608'), light_sym), 'mob_effect/lantern_glow.png')
heal_sym = L(e_heal, hx('#F2FFF4'), hx('#9FF0B4'), hx('#1E5A34'))
save(effect_icon(hx('#6FCB8A'), hx('#2F7A4E'), hx('#123A24'), heal_sym), 'mob_effect/mending.png')
