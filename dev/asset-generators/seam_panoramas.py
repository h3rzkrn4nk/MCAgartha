"""Seam panoramas: cubemaps of the sky on the far side of a Polar Maw seam.

The seam portal (dev.agartha.client.seam.SeamPortalRenderer) samples these by view
direction, so looking down through a seam shows the other dimension's sky. Writes four
cubemaps of six 512x512 faces to assets/agartha/textures/environment/seam/:

  agartha_day, agartha_night     Agartha's sky as AgarthaSkyboxRenderer draws it in the
                                 RADIANT state: far shore (or starry shore), terrain cap, stars,
                                 cloud rivers, floating islands, Black Sun, corona and glow.
                                 Unlit: the renderer's day/night light tint is applied at
                                 runtime, as the sky renderer applies it.
  overworld_day, overworld_night A procedural overworld sky (gradient, sun and clouds; or
                                 night gradient, stars and moon), final colours.

Face layout is vanilla's title-screen panorama: _0 north (-Z), _1 east, _2 south, _3 west,
_4 up, _5 down, each an upright view (image top = up for the side faces). The shader looks
up (dir.x, -dir.y, -dir.z), which vanilla's CubeMapTexture (faces _1,_3,_5,_4,_0,_2 to GL
layers +X..-Z, rows flipped) turns into exactly this layout.

    python3 seam_panoramas.py      (needs numpy and Pillow)
"""
import os
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.normpath(os.path.join(HERE, '..', '..', 'src', 'main', 'resources'))
ENV = os.path.join(RES, 'assets/agartha/textures/environment')
OUT = os.path.join(ENV, 'seam')
N = int(os.environ.get('SEAM_FACE', 512))

# ----------------------------------------------------------------- face directions
def face_directions(face, n=N):
    """World direction (unit) of every pixel centre of panorama face `face` (0..5)."""
    c = (np.arange(n, dtype=np.float64) + 0.5) / n * 2 - 1
    px, py = np.meshgrid(c, c)            # px: left->right, py: top->bottom
    one = np.ones_like(px)
    d = {
        0: (px, -py, -one),               # north
        1: (one, -py, px),                # east
        2: (-px, -py, one),               # south
        3: (-one, -py, -px),              # west
        4: (px, one, -py),                # up (bottom edge meets the north face)
        5: (px, -one, py),                # down
    }[face]
    v = np.stack(d, axis=-1)
    return v / np.linalg.norm(v, axis=-1, keepdims=True)

# ----------------------------------------------------------------- texture sampling
def load(name):
    im = Image.open(os.path.join(ENV, name)).convert('RGBA')
    return np.asarray(im, np.float64) / 255.0

def bilinear(tex, u, v, wrap_u=False):
    """Sample tex (H,W,4) at texture coords u,v in [0,1] (v=0 is the image top), with
    GL-style texel centres; u wraps or clamps, v clamps."""
    h, w = tex.shape[:2]
    x = u * w - 0.5
    y = v * h - 0.5
    x0 = np.floor(x).astype(np.int64); y0 = np.floor(y).astype(np.int64)
    fx = (x - x0)[..., None]; fy = (y - y0)[..., None]
    def cx(i): return np.mod(i, w) if wrap_u else np.clip(i, 0, w - 1)
    def cy(i): return np.clip(i, 0, h - 1)
    a = tex[cy(y0), cx(x0)]; b = tex[cy(y0), cx(x0 + 1)]
    c = tex[cy(y0 + 1), cx(x0)]; d = tex[cy(y0 + 1), cx(x0 + 1)]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy

def dome_uv(d):
    """Texture coords of direction d on the sky dome (AgarthaSkyboxRenderer.addSphereVertex:
    x = sin(2pi u) sin(pi v), y = cos(pi v), z = cos(2pi u) sin(pi v))."""
    u = np.mod(np.arctan2(d[..., 0], d[..., 2]) / (2 * np.pi), 1.0)
    v = np.arccos(np.clip(d[..., 1], -1, 1)) / np.pi
    return u, v

def over(dst, rgb, alpha):
    """TRANSLUCENT blend: src*a + dst*(1-a)."""
    a = alpha[..., None]
    return rgb * a + dst * (1 - a)

# ----------------------------------------------------------------- Agartha sky
SKY_RADIUS, SUN_DISTANCE, SUN_DISC_WIDTH = 512.0, 480.0, 154.0
SUN_TILT_DEGREES = 18.0  # Match AgarthaSkyboxRenderer.SUN_TILT_DEGREES.
SUN_TILT = np.radians(SUN_TILT_DEGREES)
SUN_DIRECTION = np.array([np.sin(SUN_TILT), np.cos(SUN_TILT), 0.0])
SUN_RIGHT = np.array([np.cos(SUN_TILT), -np.sin(SUN_TILT), 0.0])
SUN_UP = np.array([0.0, 0.0, -1.0])
FADE_START, FADE_END = 14.0 / 180.0, 34.0 / 180.0
LAT_SEGMENTS = 32

def shore_fade(v):
    """Vertex alpha of the shore dome (shoreFade), interpolated across each of the 32
    latitude bands as the mesh does."""
    def fade(x):
        t = np.clip((x - FADE_START) / (FADE_END - FADE_START), 0, 1)
        return np.round(255 * t * t * (3 - 2 * t)) / 255
    band = np.clip(np.floor(v * LAT_SEGMENTS), 0, LAT_SEGMENTS - 1)
    v0 = band / LAT_SEGMENTS; v1 = (band + 1) / LAT_SEGMENTS
    f = (v - v0) / (v1 - v0)
    return fade(v0) * (1 - f) + fade(v1) * f

def quad_hit(d, centre, right, up, half_w, half_h):
    """Where rays from the origin along d meet a camera-facing quad: local (a, b) in
    [-1, 1]^2 and a hit mask. The quad's normal is its centre direction."""
    n = centre / np.linalg.norm(centre)
    denom = d @ n
    facing = denom > 1e-6
    # Rays that never meet the plane get a finite stand-in distance (and no hit): NaN or
    # infinite coordinates would poison the blend even at alpha 0.
    t = np.linalg.norm(centre) / np.where(facing, denom, 1.0)
    p = d * t[..., None] - centre
    a = (p @ right) / half_w
    b = (p @ up) / half_h
    hit = facing & (np.abs(a) <= 1) & (np.abs(b) <= 1)
    return np.clip(a, -1, 1), np.clip(b, -1, 1), hit

def islands():
    headings = [0.14, 0.32, 0.47, 0.63, 0.78, 0.91, 0.25, 0.72]
    elevations = [0.19, 0.33, 0.24, 0.40, 0.16, 0.29, 0.37, 0.21]
    widths = [70.0, 52.0, 66.0, 58.0, 74.0, 60.0, 54.0, 68.0]
    heights = [34.0, 29.0, 38.0, 30.0, 32.0, 35.0, 28.0, 33.0]
    out = []
    for i in range(8):
        h = headings[i] * 2 * np.pi; e = elevations[i] * np.pi
        direction = np.array([np.sin(h) * np.cos(e), np.sin(e), np.cos(h) * np.cos(e)])
        right = np.array([np.cos(h), 0.0, -np.sin(h)])
        up = np.array([-np.sin(h) * np.sin(e), np.cos(e), -np.cos(h) * np.sin(e)])
        u0, u1 = (i % 4) / 4, (i % 4 + 1) / 4
        v0, v1 = (i // 4) / 2, (i // 4 + 1) / 2
        out.append((direction * (SKY_RADIUS - 18), right, up, widths[i] / 2, heights[i] / 2, u0, u1, v0, v1))
    return out

def sun_layer(d, distance, width):
    """Local (u, v) on the tilted sun quad, matching sunTransform."""
    x, y, hit = quad_hit(d, SUN_DIRECTION * distance, SUN_RIGHT, SUN_UP, width / 2, width / 2)
    return (x + 1) / 2, (1 - y) / 2, hit

# Zenith cap (AgarthaSkyboxRenderer.addCapVertex): a plain patch of mid-latitude terrain
# mapped flat across the zenith at the shore's scale, instead of the shore texture's top
# rows, which are painted as a brown band and would ring the Black Sun.
CAP_U, CAP_V, CAP_MAX_RADIUS = 0.22, 0.69, 0.7

def cap_uv(u, v):
    radius = np.minimum(np.sin(v * np.pi), CAP_MAX_RADIUS)
    longitude = u * 2 * np.pi
    return (CAP_U + np.sin(longitude) * radius / (2 * np.pi),
            CAP_V + np.cos(longitude) * radius / np.pi)

def agartha(d, night, tex):
    u, v = dome_uv(d)
    shore = tex['far_shore_starry' if night else 'far_shore']
    col = bilinear(shore, *cap_uv(u, v), wrap_u=True)[..., :3]  # terrain-patch cap
    s = bilinear(shore, u, v, wrap_u=True)
    col = over(col, s[..., :3], s[..., 3] * shore_fade(v))      # shore dome
    if night:
        st = bilinear(tex['stars'], u, v, wrap_u=True)          # stars, starAlpha 1
        col = over(col, st[..., :3], st[..., 3])
    for name, alpha in (('cloud_river_1', 0.68), ('cloud_river_2', 0.48), ('cloud_river_3', 0.36)):
        c = bilinear(tex[name], u, v, wrap_u=True)
        col = over(col, c[..., :3], c[..., 3] * alpha)
    for centre, right, up, hw, hh, u0, u1, v0, v1 in islands():
        a, b, hit = quad_hit(d, centre, right, up, hw, hh)
        iu = u0 + (a + 1) / 2 * (u1 - u0)
        iv = v1 - (b + 1) / 2 * (v1 - v0)
        c = bilinear(tex['floating_islands'], iu, iv)
        col = over(col, c[..., :3], np.where(hit, c[..., 3] * 0.88, 0))
    su, sv, hit = sun_layer(d, SUN_DISTANCE, SUN_DISC_WIDTH)
    c = bilinear(tex['black_sun_disc'], su, sv)
    col = over(col, c[..., :3], np.where(hit, c[..., 3], 0))
    # Additive (LIGHTNING: src * alpha + dst). Corona frame 0 of the 8x4 sheet, then glow.
    su, sv, hit = sun_layer(d, SUN_DISTANCE - 1, SUN_DISC_WIDTH * 2.0)
    c = bilinear(tex['corona_radiant'], su / 8, sv / 4)
    col = col + np.where(hit[..., None], c[..., :3] * c[..., 3:4], 0)
    su, sv, hit = sun_layer(d, SUN_DISTANCE - 2, SUN_DISC_WIDTH * 4.0)
    c = bilinear(tex['sun_glow'], su, sv)
    col = col + np.where(hit[..., None], c[..., :3] * c[..., 3:4], 0)
    # A ray entering the seam from above always continues upward, so the lower hemisphere
    # is never sampled: a flat continuation of the horizon keeps the files small.
    horizon = bilinear(shore, np.linspace(0, 1, 64, endpoint=False), np.full(64, 0.5), wrap_u=True)[:, :3].mean(0)
    below = np.clip(-d[..., 1] / 0.08, 0, 1)[..., None]
    col = col * (1 - below) + horizon * below
    return np.clip(col, 0, 1)

# ----------------------------------------------------------------- overworld sky
def hex_rgb(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float64) / 255

def value_noise(p, seed):
    """Smooth 2D value noise for arrays of points p (..., 2)."""
    rng = np.random.default_rng(seed)
    perm = rng.permutation(256)
    vals = rng.random(256)
    i = np.floor(p).astype(np.int64); f = p - i
    f = f * f * (3 - 2 * f)
    def h(ix, iy): return vals[perm[(perm[ix & 255] + iy) & 255]]
    x0, y0 = i[..., 0], i[..., 1]
    a, b = h(x0, y0), h(x0 + 1, y0)
    c, e = h(x0, y0 + 1), h(x0 + 1, y0 + 1)
    return (a * (1 - f[..., 0]) + b * f[..., 0]) * (1 - f[..., 1]) + (c * (1 - f[..., 0]) + e * f[..., 0]) * f[..., 1]

def fbm(p, seed, octaves=5):
    total, amp, norm = 0.0, 0.5, 0.0
    for o in range(octaves):
        total = total + amp * value_noise(p * (2 ** o), seed + o)
        norm += amp; amp *= 0.5
    return total / norm

def unit(v): v = np.asarray(v, np.float64); return v / np.linalg.norm(v)

OVERWORLD_SUN = unit([np.cos(np.radians(55)), np.sin(np.radians(55)), 0.18])     # mid-morning, east
OVERWORLD_MOON = unit([-np.cos(np.radians(42)), np.sin(np.radians(42)), -0.25])  # evening, west

def disc(d, centre, radius_deg, soft_deg):
    ang = np.degrees(np.arccos(np.clip(d @ centre, -1, 1)))
    return np.clip((radius_deg + soft_deg - ang) / soft_deg, 0, 1)

def overworld(d, night):
    y = d[..., 1]
    elev = np.clip(y, 0, 1)
    if not night:
        zenith, horizon, ground = hex_rgb('5d8fe6'), hex_rgb('bcd6f5'), hex_rgb('9fb7cf')
        t = (elev ** 0.55)[..., None]
        col = horizon * (1 - t) + zenith * t
        # Clouds: soft fBm on a flat layer above the viewer, fading toward the horizon.
        k = np.where(y > 0.02, 1.0 / np.where(y > 0.02, y, 1.0), 0.0)
        plane = np.stack([d[..., 0] * k, d[..., 2] * k], axis=-1) * 1.6
        n = fbm(plane + 7.3, 11)
        cover = np.clip((n - 0.52) / 0.18, 0, 1) * np.clip((y - 0.04) / 0.25, 0, 1)
        col = over(col, np.broadcast_to(hex_rgb('f7f9fc'), col.shape), cover * 0.85)
        glow = np.clip(d @ OVERWORLD_SUN, 0, 1) ** 24
        col = col + glow[..., None] * hex_rgb('fff1c4') * 0.45
        col = over(col, np.broadcast_to(hex_rgb('fffbe8'), col.shape), disc(d, OVERWORLD_SUN, 2.6, 0.5))
    else:
        zenith, horizon, ground = hex_rgb('03050d'), hex_rgb('101a2e'), hex_rgb('0b111e')
        t = (elev ** 0.45)[..., None]
        col = horizon * (1 - t) + zenith * t
        rng = np.random.default_rng(29)
        stars = rng.normal(size=(2600, 3)); stars /= np.linalg.norm(stars, axis=1, keepdims=True)
        stars = stars[stars[:, 1] > 0.02]
        size = rng.uniform(0.07, 0.22, len(stars)); light = rng.uniform(0.35, 1.0, len(stars))
        cos_lim = np.cos(np.radians(0.6))
        flat = d.reshape(-1, 3); acc = np.zeros(len(flat))
        for s, r, b in zip(stars, size, light):
            dot = flat @ s
            near = dot > cos_lim
            if near.any():
                ang = np.degrees(np.arccos(np.clip(dot[near], -1, 1)))
                acc[near] += b * np.exp(-(ang / r) ** 2)
        star = np.clip(acc.reshape(d.shape[:-1]), 0, 1) * np.clip(y / 0.15, 0, 1)
        col = col + star[..., None] * hex_rgb('e6ecff')
        glow = np.clip(d @ OVERWORLD_MOON, 0, 1) ** 60
        col = col + glow[..., None] * hex_rgb('8fa3c8') * 0.25
        m = disc(d, OVERWORLD_MOON, 2.2, 0.4)
        shade = 0.88 + 0.12 * fbm(np.stack([d[..., 0], d[..., 2]], -1) * 90, 5, 3)
        col = over(col, hex_rgb('e9edf5') * shade[..., None], m)
    below = np.clip(-y / 0.08, 0, 1)[..., None]                  # never visible through a seam
    col = col * (1 - below) + ground * below
    return np.clip(col, 0, 1)

# ----------------------------------------------------------------- output
def write(name, shade):
    os.makedirs(OUT, exist_ok=True)
    for face in range(6):
        d = face_directions(face)
        rgb = shade(d)
        if not np.isfinite(rgb).all():
            raise ValueError(f'{name} face {face} has non-finite colours')
        img = Image.fromarray(np.round(rgb * 255).astype(np.uint8), 'RGB')
        img.save(os.path.join(OUT, f'{name}_{face}.png'), optimize=True)
    print('wrote', name)

if __name__ == '__main__':
    tex = {n: load(n + '.png') for n in ('far_shore', 'far_shore_starry', 'stars', 'cloud_river_1',
                                         'cloud_river_2', 'cloud_river_3', 'floating_islands',
                                         'black_sun_disc', 'corona_radiant', 'sun_glow')}
    write('agartha_day', lambda d: agartha(d, False, tex))
    write('agartha_night', lambda d: agartha(d, True, tex))
    write('overworld_day', lambda d: overworld(d, False))
    write('overworld_night', lambda d: overworld(d, True))
