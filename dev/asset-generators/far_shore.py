"""Far shore: equirectangular inner surface of the hollow world.
Row 0 = zenith, middle row = horizon. Climate bands arch down to
the horizon: ice forms a dome at u = 0.25 and u = 0.75, with temperate and
tropical arches around it. Writes the radiant, bleached and starry variants."""
from common import *
import os, sys
W = int(os.environ.get('SHORE_W', 4096)); H = W//2
NAMES = ('far_shore', 'far_shore_bleached', 'far_shore_starry')
img = {k: np.zeros((H, W, 3), np.float32) for k in NAMES}
wetland, area = [], []
az = (np.arange(W, dtype=np.float32) + 0.5) / W * 2*np.pi

def surface(el, a):
    return np.stack([np.cos(el)*np.cos(a), np.cos(el)*np.sin(a), np.sin(el)*np.ones_like(a)])

ARCH = np.float32(np.radians(90))                       # u = 0.25 (and 0.75)
EMBER = surface(np.radians(60), ARCH)
DREAM = surface(np.radians(43), ARCH + np.float32(np.pi))

def height(p, wp):
    q = p + wp*0.38
    return fbm(q, 2.1, 8, seed=20, gain=0.56)

LIGHT = np.array([0.55, -0.62, 0.56], np.float32)
_rng = np.random.default_rng(11)
_t1 = np.cross(DREAM, [0, 0, 1]); _t1 /= np.linalg.norm(_t1); _t2 = np.cross(DREAM, _t1)
FALL = np.float32(_t2)
STONES = []
while len(STONES) < 34:
    u, v = _rng.uniform(-0.21, 0.21, 2); r = float(0.012 + 0.036*_rng.random()**2.2)
    centre = np.float32(DREAM + u*_t1 + v*_t2); centre /= np.linalg.norm(centre)
    if u*u + v*v < 0.21**2 and all(np.linalg.norm(centre - o) > (r + q)*1.05 for o, q in STONES):
        STONES.append((centre, r))
SEA = -0.19

def haze_colour(e):
    stops = [0, 6, 16, 32, 55, 90]
    cols = ['b9d9c9', 'a6cdc0', '86b3ac', '6f9590', '8d8f76', 'c29a68']
    c = np.stack([rgb(h) for h in cols])
    return np.stack([np.interp(e, stops, c[:, k]) for k in range(3)], -1).astype(np.float32)

for top in range(0, H//2 + 8, 128):
    rows = np.arange(top, min(top+128, H//2 + 8))
    el = np.radians(90 - (rows + 0.5)/H*180).astype(np.float32)
    A, E = np.meshgrid(az, np.clip(el, 0, None))
    p = surface(E, A); e = np.degrees(E)
    wp = np.stack([fbm(p, 3.0, 5, seed=s) for s in (1, 2, 3)])
    h = height(p, wp)
    eps = 0.006
    slope = (height(p + LIGHT[:, None, None]*eps, wp) - h) / eps
    shade = np.clip(1 - slope*0.16, 0.62, 1.34)
    det  = fbm(p, 14, 5, seed=40)
    det2 = fbm(p, 55, 3, seed=50)
    dh = np.degrees(np.arccos(np.clip(np.cos(E)*np.abs(np.cos(A - ARCH)), 0, 1)))
    clim = dh + 6*fbm(p, 2.6, 5, seed=60) + 2*det        # arched climate "latitude"
    land = smooth(SEA - 0.004, SEA + 0.004, h)
    rel = np.clip((h - SEA)/0.4, 0, 1)

    base = lambda c: np.broadcast_to(rgb(c), h.shape + (3,))
    # tropics: canopy greens, earthy uplands
    tro = mix(base('1f5c3a'), rgb('3d7d42'), smooth(-0.25, 0.3, det))
    tro = mix(tro, rgb('123f2c'), smooth(0.0, 0.35, det2))
    tro = mix(tro, rgb('6b4a2b'), smooth(0.52, 0.86, rel + det*0.25))
    # temperate forest into mistwood
    tem = mix(base('4a6b45'), rgb('77805a'), smooth(-0.2, 0.3, det))
    tem = mix(tem, rgb('4e5d5a'), smooth(0.02, 0.35, det2))
    mist = smooth(0.0, 0.3, fbm(p, 5.0, 4, seed=70))
    tem = mix(tem, rgb('9aa8a4'), mist*0.75)
    # polar ice and ranges
    def peaks(dz):
        q = np.stack([np.cos(A)*17, np.sin(A)*17, (E + dz)*27])
        q = q + 0.9*np.stack([fbm(q, 0.35, 3, seed=s) for s in (81, 82, 83)])
        r = (1 - np.abs(fbm(q, 0.62, 5, seed=80, gain=0.55))*2.3).clip(0, 1)
        return r*r
    ridge = peaks(0.0)
    lit = np.clip((ridge - peaks(0.0045))*5.5, -1, 1)       # slopes facing the sun overhead
    ice = mix(base('4a78a8'), rgb('bfe3f5'), smooth(0.04, 0.42, ridge))
    ice = mix(ice, rgb('f4fbff'), smooth(0.05, 0.55, lit))
    ice = mix(ice, rgb('24466e'), smooth(0.05, 0.55, -lit))
    ice = mix(ice, rgb('ffffff'), smooth(0.72, 0.95, ridge))
    c = mix(ice, tem, smooth(19, 28, clim))
    c = mix(c, tro, smooth(40, 50, clim))
    polar = 1 - smooth(19, 28, clim)
    c *= (1 + (shade - 1)*(1 - polar))[..., None]

    # seas, shallows, shore sand
    depth = np.clip((SEA - h)/0.16, 0, 1)
    warm = smooth(34, 52, clim)
    shallow = mix(mix(base('8fc4d2'), rgb('4f958f'), smooth(18, 30, clim)), rgb('2fb8ac'), warm)
    deep = mix(mix(base('3f6e94'), rgb('23565f'), smooth(18, 30, clim)), rgb('12495c'), warm)
    sea = mix(shallow, deep, smooth(0.05, 0.75, depth + det*0.1))
    reef = smooth(0.18, 0.4, det2) * (1 - smooth(0.05, 0.3, depth)) * warm
    sea = mix(sea, rgb('7ad8c4'), reef*0.8)
    c = mix(sea, c, land)
    beach = np.exp(-((h - SEA - 0.006)/0.007)**2) * warm
    c = mix(c, rgb('e8d5a3'), beach*0.85)

    # rivers
    rv = np.abs(fbm(p + wp*0.5, 4.2, 5, seed=90))
    river = (1 - smooth(0.004, 0.012, rv)) * land * (1 - smooth(0.25, 0.55, rel)) * smooth(16, 28, clim)
    c = mix(c, rgb('5fc2b4'), river*0.8)

    # Ember Basin: dark basalt bowl with lava seams
    de = np.sqrt(((p - EMBER[:, None, None])**2).sum(0))*1.2 + 0.22*fbm(p, 6, 5, seed=95)
    basin = 1 - smooth(0.22, 0.40, de)
    rock = mix(base('2a2224'), rgb('4a3432'), smooth(-0.2, 0.3, det)) * shade[..., None]
    scorch = (1 - smooth(0.30, 0.55, de)) * land
    c = mix(c, rgb('7a5434'), scorch*0.75)
    c = mix(c, rock, basin)
    crack = np.abs(fbm(p + wp*0.2, 13, 5, seed=96))
    lava = (1 - smooth(0.006, 0.04, crack)) * basin
    core = 1 - smooth(0.0, 0.2, de)
    emit = (rgb('b8431f') * (lava*1.0 + core*0.28)[..., None] +
            rgb('ffd66b') * ((1 - smooth(0.003, 0.016, crack))*basin*(0.35 + core))[..., None])

    # Dreaming Deep pocket: violet hollow scattered with floating stones
    dd = np.sqrt(((p - DREAM[:, None, None])**2).sum(0)) + 0.07*fbm(p, 9, 4, seed=97)
    dream = 1 - smooth(0.235, 0.265, dd)
    if (dd < 0.34).any():
        halo = (1 - smooth(0.24, 0.34, dd))
        c = mix(c, rgb('3a2c66'), halo*0.55)
        c = mix(c, mix(base('2c2152'), rgb('5a4a8c'), smooth(-0.2, 0.3, det)), dream)
        pj = p + 0.012*np.stack([fbm(p, 38, 3, seed=s) for s in (120, 121, 122)])
        shadow = np.zeros_like(h); falls = np.zeros_like(h); stones = []
        for centre, radius in STONES:
            v = pj - centre[:, None, None]
            if ((v*v).sum(0) > (radius + 0.09)**2).all(): continue
            def disc(offset, scale):
                w = v - offset[:, None, None]
                return 1 - smooth(radius*scale - 0.0022, radius*scale + 0.0022, np.sqrt((w*w).sum(0)))
            shadow = np.maximum(shadow, disc(-LIGHT*radius*0.75, 1.0))
            stones.append((disc(0*LIGHT, 1.0), disc(LIGHT*radius*0.28, 0.72)))
            along = (v*FALL[:, None, None]).sum(0); across = np.sqrt(np.clip((v*v).sum(0) - along**2, 0, None))
            if radius > 0.022:
                falls = np.maximum(falls, (1 - smooth(0.002, 0.0055, across))*smooth(0, radius, along)*(1 - smooth(radius*1.6, radius*2.8, along)))
        c = mix(c, rgb('140d2a'), shadow*0.75*dream)
        c = mix(c, rgb('9ff0e0'), falls)
        for body, top in stones:
            c = mix(c, rgb('b793c4'), body)
            c = mix(c, mix(base('f0c4dc'), rgb('e4d8f4'), smooth(-0.1, 0.25, det2)), top)

    # Lanternfruit groves glinting in the canopy
    grove = smooth(0.34, 0.52, noise(*(p*120), 98)) * smooth(0.05, 0.3, fbm(p, 7, 3, seed=99))
    emit = emit + rgb('ffc247') * (grove*land*smooth(44, 56, clim)*(1-basin)*0.5)[..., None]

    # atmosphere: thick at the horizon, thinner overhead
    haze = np.interp(e, [0, 3, 10, 20, 32, 48, 70, 90], [1, .86, .55, .37, .31, .28, .27, .31]).astype(np.float32)
    veil = fbm(p, 3.4, 5, seed=110)
    haze = np.clip(haze + veil*0.16*smooth(0, 14, e), 0, 1)
    haze = haze*(1 - 0.5*dream)
    wetland.append(((1 - land)*(e > 8)*np.cos(E)).sum()); area.append(((e > 8)*np.cos(E)).sum())
    luma = lambda v: v @ np.array([0.3, 0.55, 0.15], np.float32)

    # radiant
    hc = haze_colour(e)
    r = mix(c, hc, haze) + emit*(1 - haze*0.75)[..., None]
    r = mix(r, r*np.array([0.60, 0.46, 0.55], np.float32) + rgb('2a1424')*0.35, smooth(58, 84, e)*0.85)
    img['far_shore'][rows] = r

    # bleached (Wake): Frostspire thawed, colours washed out, heavier warm haze
    thaw = (1 - smooth(19, 30, clim))*land
    meadow = mix(base('6f7f63'), rgb('8a7a62'), smooth(-0.15, 0.25, det))
    meadow = mix(meadow, rgb('e6eef0'), smooth(0.55, 0.9, ridge))      # snow left on peaks
    meadow = mix(meadow, rgb('55808a'), smooth(0.1, 0.5, -lit)*0.7)    # meltwater
    w = mix(c, meadow, thaw*0.9)
    w = mix(w, np.repeat(luma(w)[..., None], 3, -1), np.full_like(h, 0.42))*0.62 + rgb('f6e9cc')*0.40
    wh = np.stack([np.interp(e, [0, 20, 55, 90], [a_, b_, c_, d_]) for a_, b_, c_, d_ in
                   zip(rgb('f4ead2'), rgb('e6dcc2'), rgb('d8c29c'), rgb('e8c890'))], -1).astype(np.float32)
    w = mix(w, wh, np.clip(haze*1.08 + 0.04, 0, 1)) + emit*0.25*(1 - haze)[..., None]
    w = mix(w, w*np.array([0.86, 0.74, 0.66], np.float32), smooth(62, 86, e))
    img['far_shore_bleached'][rows] = w

    # starry (Release): night-blue land lit only by lanterns and crystals
    n = np.repeat(luma(c)[..., None], 3, -1)
    n = (c*0.45 + n*0.55)*np.array([0.30, 0.40, 0.56], np.float32)
    nh = np.stack([np.interp(e, [0, 12, 35, 90], [a_, b_, c_, d_]) for a_, b_, c_, d_ in
                   zip(rgb('2f5458'), rgb('203a4c'), rgb('141f38'), rgb('0a0d20'))], -1).astype(np.float32)
    n = mix(n, nh, np.clip(haze*1.05, 0, 1))
    town = smooth(0.12, 0.34, fbm(p, 9, 3, seed=130))*land
    warm_l = smooth(0.44, 0.60, noise(*(p*150), 131))*town
    cool_l = smooth(0.49, 0.65, noise(*(p*120), 132))*smooth(0.05, 0.3, fbm(p, 5, 3, seed=133))*land
    glow = (rgb('ffc247')*warm_l[..., None] + rgb('7fe9ff')*cool_l[..., None] + emit*0.7)
    n = n + glow*(smooth(3, 22, e)*(1 - haze*0.45))[..., None]
    img['far_shore_starry'][rows] = n

# below the horizon: quiet haze falling to a deep tone
from stars import star_layer
from PIL import ImageFilter
hor = H//2
below = {'far_shore': ('b9d9c9', '17343a'), 'far_shore_bleached': ('f4ead2', '6e6552'),
         'far_shore_starry': ('2f5458', '070a14')}
dn = (np.arange(hor, H, dtype=np.float32) + 0.5)/H*180 - 90
for name in NAMES:
    im = img[name]; top_c, low_c = below[name]
    t = smooth(0, 55, dn)[:, None]
    bc = (rgb(top_c)*(1 - t) + rgb(low_c)*t)[:, None, :]
    k = np.ones(H - hor, np.float32); k[:8] = smooth(0, 8, np.arange(8, dtype=np.float32))
    k = k[:, None, None]
    im[hor:] = im[hor:]*(1 - k) + bc*k
    if name == 'far_shore_starry':
        st = star_layer(W, H)
        el_rows = 90 - (np.arange(H, dtype=np.float32) + 0.5)/H*180
        a_ = st[..., 3:]*smooth(6, 30, el_rows)[:, None, None]
        im[:] = im*(1 - a_) + st[..., :3]*a_
    im += (np.random.default_rng(3).random((H, W, 1), np.float32) - 0.5)/255
    save(im, f'{OUT}/{name}.png', 'RGB')
    # low-detail version, wrapped horizontally so the seam stays clean
    full = Image.open(f'{OUT}/{name}.png'); pad = 32
    wide = Image.new('RGB', (W + 2*pad, H))
    wide.paste(full, (pad, 0)); wide.paste(full.crop((W-pad, 0, W, H)), (0, 0)); wide.paste(full.crop((0, 0, pad, H)), (W+pad, 0))
    wide = wide.filter(ImageFilter.GaussianBlur(2.5))
    wide.crop((pad, 0, W+pad, H)).resize((W//4, H//4), Image.BOX).save(f'{OUT}/{name}_low.png', optimize=True)
print('water fraction above 8 deg: %.1f%%' % (100*sum(wetland)/sum(area)))
