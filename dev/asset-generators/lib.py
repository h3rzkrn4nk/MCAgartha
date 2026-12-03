import os, math, json
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources'))
ASSETS = ROOT + '/assets/agartha'
MANIFEST = []

def hx(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2],16), int(h[2:4],16), int(h[4:6],16), a)
def lerp(a, b, t):
    t = max(0.0, min(1.0, t)); return tuple(int(round(a[i]+(b[i]-a[i])*t)) for i in range(len(a)))
def blank(w, h): return Image.new('RGBA', (w, h), (0,0,0,0))

def save(img, rel):
    p = f'{ASSETS}/textures/{rel}'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p); MANIFEST.append((rel, img.size)); return rel

def save_json(obj, rel):
    p = f'{ASSETS}/{rel}'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as f: json.dump(obj, f, indent=2)

def nine_slice(rel, w, h, border):
    save_json({"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}},
              f'textures/{rel}.mcmeta')

def over(img, x, y, c):
    if not (0 <= x < img.width and 0 <= y < img.height): return
    sr, sg, sb, sa = c
    if sa == 0: return
    dr, dg, db, da = img.getpixel((x, y))
    if sa == 255 or da == 0: img.putpixel((x, y), (sr, sg, sb, sa)); return
    a = sa/255; b = da/255; oa = a + b*(1-a)
    f = lambda s, d: int(round((s*a + d*b*(1-a))/oa))
    img.putpixel((x, y), (f(sr,dr), f(sg,dg), f(sb,db), int(round(oa*255))))

BAYER = (np.array([[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]]) + 0.5) / 16.0
def bayer_tile(h, w): return np.tile(BAYER, (h//4+1, w//4+1))[:h, :w]
def dither(v, levels):
    """quantise float array 0..1 into `levels` steps with ordered dither -> 0..1"""
    h, w = v.shape
    s = np.clip(v, 0, 1) * levels
    lo = np.floor(s); frac = s - lo
    return np.clip(lo + (frac > bayer_tile(h, w)), 0, levels) / levels

def vnoise(w, h, scale, rng):
    gw = max(2, int(math.ceil(w/scale))); gh = max(2, int(math.ceil(h/scale)))
    g = rng.random((gh, gw)).astype(np.float32)
    g3 = np.tile(g, (3, 3))
    im = Image.fromarray((g3*255).astype(np.uint8)).resize((w*3, h*3), Image.BICUBIC)
    a = np.asarray(im, dtype=np.float32)[h:2*h, w:2*w] / 255.0
    a = (a - a.min()) / max(1e-6, a.max() - a.min())
    return a

TONES = [hx(c) for c in ['#F3E6BC','#E9D8A9','#DFCB98','#D2BB84','#C2A66F','#AD8F58']]
def parchment(w, h, seed=1, edge=5, tile=False, tones=TONES, edge_strength=0.45):
    rng = np.random.default_rng(seed)
    n = 0.5*vnoise(w, h, max(10, min(w, h)//3), rng) + 0.3*vnoise(w, h, 6, rng) + 0.2*vnoise(w, h, 2, rng)
    n = n*0.62
    if not tile and edge > 0:
        yy, xx = np.mgrid[0:h, 0:w]
        de = np.minimum(np.minimum(xx, w-1-xx), np.minimum(yy, h-1-yy))
        n = n + edge_strength*np.clip(1 - de/edge, 0, 1)**1.3
    stain = vnoise(w, h, 11, rng)
    n = n + np.where(stain > 0.80, 0.22, 0.0)
    k = len(tones) - 1
    v = np.clip(n, 0, 1) * k
    lo = np.floor(v); frac = v - lo
    idx = np.clip(lo + (frac > bayer_tile(h, w)), 0, k).astype(int)
    sp = rng.random((h, w)) < 0.012
    idx = np.where(sp, np.minimum(idx+1, k), idx)
    arr = np.zeros((h, w, 4), np.uint8)
    for i, c in enumerate(tones): arr[idx == i] = c
    return Image.fromarray(arr, 'RGBA')

# ---------- 1-bit mask drawing + colourising (glyph engine) ----------
def mask(fn, size=16):
    m = Image.new('L', (size, size), 0); fn(ImageDraw.Draw(m)); return m

def paint(m, top, bot, outline=None):
    w, h = m.size; a = np.array(m) > 127
    img = blank(w, h)
    for y in range(h):
        for x in range(w):
            if a[y, x]:
                img.putpixel((x, y), lerp(top, bot, y/max(1, h-1)))
            elif outline:
                for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    nx, ny = x+dx, y+dy
                    if 0 <= nx < w and 0 <= ny < h and a[ny, nx]:
                        img.putpixel((x, y), outline); break
    return img

def comp(*layers):
    base = layers[0].copy()
    for l in layers[1:]: base.alpha_composite(l)
    return base

def scale_nn(img, k): return img.resize((img.width*k, img.height*k), Image.NEAREST)
def rot_points(cx, cy, r, n, start=-math.pi/2): return [(cx+r*math.cos(start+i*2*math.pi/n), cy+r*math.sin(start+i*2*math.pi/n)) for i in range(n)]
