"""Stars: sparse warm-white points on an equirectangular RGBA layer."""
from common import *

def star_layer(W, H, count=1400, seed=5):
    rng = np.random.default_rng(seed)
    out = np.zeros((H, W, 4), np.float32)
    el = np.arcsin(rng.uniform(0.03, 1.0, count)); az = rng.uniform(0, 2*np.pi, count)
    size = rng.random(count)
    tex = np.pi/H                                    # one texel, radians
    base = 2048/H if H < 2048 else 1.0
    for e, a, s in zip(el, az, size):
        r = tex*(0.55 if s < 0.86 else 1.05 if s < 0.985 else 1.7)*max(1.0, H/1024)
        alpha = 0.35 + 0.65*rng.random()**0.7 if s < 0.985 else 1.0
        col = rgb(['fff3da', 'ffe9c2', 'fffaf0', 'ffdfb0'][rng.integers(4)])
        cy = int((0.5 - e/np.pi)*H); cx = int(a/(2*np.pi)*W)
        ry = int(r/tex) + 2; rx = min(W//2, int(r/(tex*max(np.cos(e), 0.02))) + 2)
        ys = np.arange(max(cy-ry, 0), min(cy+ry+1, H)); xs = np.arange(cx-rx, cx+rx+1)
        pe = np.pi/2 - (ys + 0.5)/H*np.pi; pa = (xs + 0.5)/W*2*np.pi
        dx = (pa[None, :] - a)*np.cos(e); dy = (pe[:, None] - e)
        m = np.hypot(dx, dy) <= r
        if not m.any(): m[np.abs(ys - cy).argmin(), rx] = True
        yy, xx = np.nonzero(m)
        out[ys[yy], xs[xx] % W] = (*col, alpha)
    out[..., :3][out[..., 3] == 0] = rgb('fff3da')   # no dark fringes when filtered
    return out

if __name__ == '__main__':
    save(star_layer(2048, 1024), f'{OUT}/stars.png', 'RGBA')
