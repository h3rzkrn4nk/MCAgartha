import numpy as np, os
from PIL import Image
# The mod's resources: generated textures are written straight into the source tree.
ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources'))
OUT = os.path.join(ROOT, 'assets/agartha/textures/environment')

def rgb(h): return np.array([int(h[i:i+2], 16) for i in (0, 2, 4)], np.float32) / 255
def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def mix(a, b, t):
    t = t[..., None]; return a * (1 - t) + b * t

_G = np.array([(1,1,0),(-1,1,0),(1,-1,0),(-1,-1,0),(1,0,1),(-1,0,1),(1,0,-1),(-1,0,-1),
               (0,1,1),(0,-1,1),(0,1,-1),(0,-1,-1),(1,1,0),(-1,1,0),(0,-1,1),(0,-1,-1)], np.float32)

def noise(x, y, z, seed=0, pz=None, px=None, py=None):
    """3D gradient noise, about -1..1. px/py/pz = integer periods (tiling, loops)."""
    xi, yi, zi = (np.floor(v).astype(np.int64) for v in (x, y, z))
    xf, yf, zf = (np.float32(v - i) for v, i in ((x, xi), (y, yi), (z, zi)))
    def corner(dx, dy, dz):
        cx, cy, cz = xi + dx, yi + dy, zi + dz
        if px: cx = cx % px
        if py: cy = cy % py
        if pz: cz = cz % pz
        h = ((cx * 73856093) ^ (cy * 19349663) ^ (cz * 83492791) ^ (seed * 2654435761)) & 0xffffffff
        h = ((h ^ (h >> 15)) * 0x2c1b3c6d) & 0xffffffff
        h = ((h ^ (h >> 12)) * 0x297a2d39) & 0xffffffff
        g = _G[(h >> 17) & 15]
        return g[...,0]*(xf-dx) + g[...,1]*(yf-dy) + g[...,2]*(zf-dz)
    u, v, w = (t*t*t*(t*(t*6-15)+10) for t in (xf, yf, zf))
    def lerp(a, b, t): return a + (b - a) * t
    return lerp(lerp(lerp(corner(0,0,0), corner(1,0,0), u), lerp(corner(0,1,0), corner(1,1,0), u), v),
                lerp(lerp(corner(0,0,1), corner(1,0,1), u), lerp(corner(0,1,1), corner(1,1,1), u), v), w)

def fbm(p, f, octaves, seed=0, gain=0.5):
    out = 0; a = 1; tot = 0
    for o in range(octaves):
        out = out + a * noise(p[0]*f, p[1]*f, p[2]*f, seed + o*101)
        tot += a; a *= gain; f *= 2.03
    return out / tot

def save(arr, path, mode=None):
    a = (np.clip(arr, 0, 1) * 255 + 0.5).astype(np.uint8)
    Image.fromarray(a, mode).save(path, optimize=True)
