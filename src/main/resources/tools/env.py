"""Cloud rivers, floating islands, sun glow, Seam Ring column,
biome sky haze, flat fallback sky and Threshold mist."""
import json, sys
from common import *

def clouds():
    W, H = 2048, 1024; hh = H//2 + 8
    az = (np.arange(W, dtype=np.float32) + 0.5)/W*2*np.pi
    el = np.radians(90 - (np.arange(hh, dtype=np.float32) + 0.5)/H*180)
    A, E = np.meshgrid(az, el)
    d = np.stack([np.cos(E)*np.cos(A), np.cos(E)*np.sin(A), np.sin(E)])
    deg = np.degrees(E)
    #        seed  freq  squash width  alpha  colour    shadow
    layers = ((200, 1.7, 3.2, 3.4, 0.46, 'f2f4e6', '9fbfb8'),
              (300, 2.6, 2.6, 4.2, 0.32, 'f6ecd6', 'b6b6a4'),
              (400, 3.8, 4.0, 5.0, 0.20, 'e9e4f2', 'a9a6c4'))
    for i, (seed, f, squash, narrow, amax, col, shade) in enumerate(layers, 1):
        q = d*np.array([1, 1, squash], np.float32)[:, None, None]
        wp = np.stack([fbm(q, f*0.8, 3, seed=seed+k) for k in (1, 2, 3)])
        q = q + wp*0.55
        river = (1 - np.abs(fbm(q, f, 4, seed=seed+10))*narrow).clip(0, 1)
        billow = fbm(q, f*4.5, 5, seed=seed+20, gain=0.58)
        patch = smooth(-0.06, 0.30, fbm(d, 2.0, 3, seed=seed+30))
        a = smooth(0.12, 0.95, river + billow*0.75)*patch*amax
        a *= smooth(1, 14, deg)*(1 - 0.75*smooth(62, 84, deg))
        rgbc = mix(np.broadcast_to(rgb(shade), A.shape+(3,)), rgb(col), smooth(-0.2, 0.3, billow + river*0.2))
        out = np.zeros((H, W, 4), np.float32); out[..., :3] = rgb(col)
        out[:hh] = np.dstack([rgbc, a])
        save(out, f'{OUT}/cloud_river_{i}.png', 'RGBA')

def islands():
    N, K = 128, 2
    atlas = np.zeros((2*N, 4*N, 4), np.float32); atlas[..., :3] = rgb('3b3f62')
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    def n1(x, f, seed): return fbm((x, np.full_like(x, seed*0.37), np.zeros_like(x)), f, 4, seed=seed)
    for i in range(8):
        rng = np.random.default_rng(100 + i)
        img = np.zeros((N, N, 4), np.float32)
        def rock(cx, y0, hw, depth, seed, trees):
            u = (xx[0] - cx)/hw; ok = np.abs(u) < 1
            prof = np.clip(1 - np.abs(u)**rng.uniform(1.1, 2.0), 0, 1)
            top = y0 - (n1(xx[0], 0.07, seed)*9 + 3)*prof**0.4*hw/50
            teeth = np.clip(n1(xx[0], 0.14, seed+1)*2.4, -0.45, 0.9)
            bot = y0 + depth*prof**1.3*(0.75 + 0.6*teeth) + 2*prof
            m = ok & (yy >= top) & (yy <= bot)
            rel = (yy - top)/np.maximum(bot - top, 1)
            tex = fbm((xx, yy*1.8, np.zeros_like(xx)), 0.09, 3, seed=seed+2)
            band = rel + tex*0.5
            c = np.zeros((N, N, 3), np.float32) + rgb('565b80')
            c[band > 0.34] = rgb('3b3f62'); c[band > 0.68] = rgb('2a2b4a')
            grass = m & (yy < top + 3.5 + tex*5)
            c[grass] = rgb('2f6a60')
            lip = fbm((xx, xx*0 + seed, xx*0), 0.11, 2, seed=seed+5) > -0.02
            c[m & (yy < top + 1.5) & lip & (hw > 14)] = rgb('b9a878')      # patchy sunlit rim
            img[m] = np.dstack([c, np.full((N, N), 0.88)])[m]
            for _ in range(trees):
                tx = int(rng.uniform(cx - hw*0.7, cx + hw*0.7)); r = rng.uniform(2.2, 5.0)*hw/50
                ty = top[tx] - r*0.8
                crown = np.hypot(xx - tx, (yy - ty)*1.25) + fbm((xx, yy, xx*0), 0.35, 2, seed=seed+tx)*3 < r
                trunk = (np.abs(xx - tx) < 1) & (yy >= ty) & (yy <= top[tx] + 1)
                img[crown | trunk] = (*rgb('285449'), 0.88)
                img[crown & (yy < ty - r*0.35)] = (*rgb('6f9a72'), 0.88)
            return top, bot
        hw = rng.uniform(32, 52); cx = 64 + rng.uniform(-6, 6); y0 = rng.uniform(46, 58)
        top, bot = rock(cx, y0, hw, rng.uniform(26, 50), 500 + i*7, int(rng.integers(3, 9)))
        if i in (1, 4, 6):                                      # Vael ruin: broken colonnade
            stone, dark = rgb('b9ad9a'), rgb('8a8290')
            heights = rng.permutation((13, 13, 7, 10))
            heights[:2] = 13
            xs_ = [int(cx - 16 + j*9) for j in range(4)]
            floor = int(max(top[x_] for x_ in xs_)) + 1
            for x_, ht in zip(xs_, heights):
                img[floor-ht:floor, x_:x_+2] = (*stone, 0.9)
                img[floor-ht:floor, x_+2] = (*dark, 0.9)
                if ht == 13: img[floor-ht-1, x_-1:x_+4] = (*stone, 0.9)
            img[floor-16:floor-14, xs_[0]-1:xs_[1]+4] = (*stone, 0.9)      # surviving lintel
            img[floor-1:floor+1, xs_[0]-2:xs_[-1]+5] = (*dark, 0.9)        # plinth
        if i in (0, 2, 5, 7):                                   # thinning waterfall
            fx = int(cx + rng.uniform(-0.55, 0.55)*hw); start = int(top[fx]) + 3
            for y in range(start, N - 4):
                a = 0.75*(1 - (y - start)/(N - 4 - start))
                for x in (fx, fx + 1):
                    if (y + x*3) % 11 > 1: img[y, x] = (*rgb('9ff0e0'), a)
        for _ in range(int(rng.integers(1, 4))):                # satellite stones
            s = rng.uniform(5, 11); side = rng.choice((-1, 1))
            sx = np.clip(cx + side*(hw + rng.uniform(-2, 12)), s + 3, N - s - 3)
            rock(sx, rng.uniform(62, 96), s, s*1.3, 900 + int(rng.integers(999)), 0)
        edge = np.zeros((N, N), bool); edge[2:-2, 2:-2] = True; img[~edge] = 0
        img[..., :3][img[..., 3] == 0] = rgb('3b3f62')
        r, c_ = divmod(i, 4); atlas[r*N:(r+1)*N, c_*N:(c_+1)*N] = img
    save(atlas.repeat(K, 0).repeat(K, 1), f'{OUT}/floating_islands.png', 'RGBA')
    json.dump({"cell_width": N*K, "cell_height": N*K, "columns": 4, "rows": 2, "sprites": 8,
               "order": "row_major", "blend": "alpha", "filter": "nearest"},
              open(f'{OUT}/floating_islands.json', 'w'), indent=2)

def sun_glow():
    S = 512; quad = 4.0; R0 = (62/64)/quad
    gy, gx = (np.mgrid[0:S, 0:S].astype(np.float32) + 0.5)/S*2 - 1
    rad = np.hypot(gx, gy); d = np.clip((rad - R0)/(1 - R0), 0, 1)
    c = rgb('ffc66a')*(np.exp(-d/0.16)*0.42)[..., None] + rgb('8a55c8')*(np.exp(-((d - 0.3)/0.3)**2)*0.13)[..., None]
    c *= (smooth(R0 - 0.02, R0 + 0.015, rad)*(1 - smooth(0.4, 0.98, d)))[..., None]
    c += (np.random.default_rng(2).random((S, S, 1)) - 0.5)/255*(c.max(-1, keepdims=True) > 0.002)
    save(c, f'{OUT}/sun_glow.png', 'RGB')

def column():
    W, H = 256, 1024
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    u = (x + 0.5)/W*2 - 1; v = y/H
    wob = noise(u*2, v*4, u*0, 41, py=4)
    strands = np.clip(noise(u*9 + wob*0.7, v*6, u*0, 42, py=6)*1.3 + 0.5, 0, 1)
    fine = np.clip(noise(u*24 + wob, v*12, u*0, 43, py=12)*1.5 + 0.45, 0, 1)
    pulse = 0.88 + 0.24*noise(u*1.5, v*5, u*0, 44, py=5)
    core = np.exp(-(u/0.13)**2); body = np.exp(-(u/0.36)**2)
    c = (rgb('fff4cf')*(core*0.8*pulse)[..., None] +
         rgb('f2cf82')*(body*(0.18 + 0.34*strands**2 + 0.14*fine**2))[..., None])
    c = (1 - np.exp(-c*1.4))*(1 - smooth(0.55, 0.97, np.abs(u)))[..., None]
    save(c, f'{OUT}/seam_ring_column.png', 'RGB')

def sky_fog():
    W, H = 4, 256
    v = (np.arange(H, dtype=np.float32) + 0.5)/H
    angle = np.abs(v - 0.5)*180
    horizon = 1 - smooth(0, 30, angle)
    alpha = 0.4 + 0.6*horizon
    out = np.ones((H, W, 4), np.float32)
    out[..., 3] = alpha[:, None]
    save(out, f'{OUT}/sky_fog.png', 'RGBA')

def fallback():
    H = 512; el = 90 - (np.arange(H) + 0.5)/H*180
    stops = [-90, -55, -25, -4, 0, 8, 25, 50, 72, 90]
    cols = ['17343a', '17343a', '5f817d', 'b9d9c9', 'b9d9c9', 'a3c8ba', '779d93', '6e8273', '75604f', '50394a']
    c = np.stack([rgb(h) for h in cols])
    g = np.stack([np.interp(el, stops, c[:, k]) for k in range(3)], -1)[:, None, :].repeat(16, 1)
    g = g + (np.random.default_rng(4).random((H, 16, 1)) - 0.5)/255
    save(g, f'{OUT}/fallback_sky.png', 'RGB')
    N, K = 64, 4
    yy, xx = np.mgrid[0:N, 0:N] + 0.5 - N/2; r = np.hypot(xx, yy)
    s = np.zeros((N, N, 4), np.float32); s[..., :3] = rgb('7a3fd0')
    for rad, col, a in ((29, '7a3fd0', .35), (26, '7a3fd0', .75), (23.5, 'ffc247', 1), (21.5, 'fff0bd', 1), (20, '07050b', 1)):
        s[r <= rad] = (*rgb(col), a)
    save(s.repeat(K, 0).repeat(K, 1), f'{OUT}/fallback_sun.png', 'RGBA')

def mist():
    S = 1024
    y, x = (np.mgrid[0:S, 0:S].astype(np.float32) + 0.5)/S
    def pf(u, v, f, octaves, seed):
        out = 0; a = 1; tot = 0
        for o in range(octaves):
            out = out + a*noise(u*f, v*f, u*0 + 0.5*o, seed + o, px=f, py=f)
            tot += a; a *= 0.55; f *= 2
        return out/tot
    wx = pf(x, y, 3, 4, 70); wy = pf(x, y, 3, 4, 80)
    dens = pf(x + wx*0.22, y + wy*0.22, 4, 7, 90)
    wisps = pf(x + wy*0.35, y + wx*0.35, 7, 5, 100)
    a = smooth(-0.32, 0.42, dens + wisps*0.4)*0.82 + 0.08
    c = mix(np.broadcast_to(rgb('7fb8ad'), x.shape+(3,)), rgb('d8f2e8'), smooth(-0.25, 0.35, dens))
    save(np.dstack([c, a]), f'{OUT}/threshold_mist.png', 'RGBA')

if __name__ == '__main__':
    for fn in (sys.argv[1:] or ['clouds', 'islands', 'sun_glow', 'column', 'sky_fog', 'fallback', 'mist']):
        globals()[fn](); print(fn, 'done', flush=True)
