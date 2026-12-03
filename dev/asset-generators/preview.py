"""Preview only: composites the textures roughly as a renderer would.
Per-state tints and layer strengths here are suggestions, not part of the textures."""
import json
from common import *
from PIL import ImageDraw, ImageFont
Image.MAX_IMAGE_PIXELS = None
PRE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'preview')  # outside the mod resources
def load(n): return np.asarray(Image.open(f'{OUT}/{n}.png'), np.float32)/255

def sample(tex, u, v, wrap=False, nearest=False):
    h, w = tex.shape[:2]
    if nearest:
        x = (u*w).astype(int) % w if wrap else np.clip((u*w).astype(int), 0, w-1)
        return tex[np.clip((v*h).astype(int), 0, h-1), x]
    x = u*w - 0.5; y = np.clip(v*h - 0.5, 0, h-1.001)
    x = x % w if wrap else np.clip(x, 0, w-1.001)
    x0 = x.astype(int) % w; y0 = y.astype(int); fx = (x - np.floor(x))[...,None]; fy = (y-y0)[...,None]
    x1 = (x0+1) % w; y1 = y0+1
    return (tex[y0,x0]*(1-fx)*(1-fy) + tex[y0,x1]*fx*(1-fy) + tex[y1,x0]*(1-fx)*fy + tex[y1,x1]*fx*fy)

W, H, SS = 1200, 750, 2
def camera(pitch, vfov, yaw):
    w, h = W*SS, H*SS; f = (h/2)/np.tan(np.radians(vfov)/2)
    py, px = np.mgrid[0:h, 0:w] + 0.5; x = (px-w/2)/f; y = -(py-h/2)/f
    p = np.radians(pitch); a = np.radians(yaw)
    fwd = np.cos(p) - np.sin(p)*y; up = np.sin(p) + np.cos(p)*y
    d = np.stack([np.cos(a)*fwd - np.sin(a)*x, np.sin(a)*fwd + np.cos(a)*x, up], -1)
    return (d/np.linalg.norm(d, axis=-1, keepdims=True)).astype(np.float32)

def billboard(d, el, az, size_deg):
    """returns u, v, mask for a square sky sprite whose top points to the zenith"""
    e, a = np.radians(el), np.radians(az)
    c = np.array([np.cos(e)*np.cos(a), np.cos(e)*np.sin(a), np.sin(e)])
    right = np.array([-np.sin(a), np.cos(a), 0]); up = np.cross(c, right)
    if up[2] < 0: up = -up
    k = d @ c; t = np.tan(np.radians(size_deg)/2)
    k = np.where(k > 0.2, k, np.nan)
    u = np.nan_to_num((d @ right)/k/t, nan=9); v = np.nan_to_num((d @ up)/k/t, nan=9)
    return (u+1)/2, (1-v)/2, (np.abs(u) < 1) & (np.abs(v) < 1)

def over(c, s, m=None, k=1.0):
    a = s[..., 3:]*k
    if m is not None: a = a*m[..., None]
    return c*(1-a) + s[..., :3]*a
def add(c, s, m=None, k=1.0):
    s = s[..., :3]*k
    if m is not None: s = s*m[..., None]
    return c + s

ISLES = ((0, 68, 62, 11), (1, 74, 128, 8), (5, 56, 118, 7), (2, 63, 40, 6), (7, 70, 100, 4.5))
def scene(shore='far_shore', corona='radiant', glow=1.0, tint=(1,1,1), clouds=(1,1,1), stars=0,
          column=0, outline=False, pitch=60, vfov=80, yaw=90, disc_deg=17, frame=3, isles=True):
    d = camera(pitch, vfov, yaw)
    el = np.arcsin(np.clip(d[..., 2], -1, 1)); az = np.arctan2(d[..., 1], d[..., 0])
    u = (az/(2*np.pi)) % 1; v = 0.5 - el/np.pi
    c = sample(load(shore), u, v, True)*np.array(tint, np.float32)
    if stars: c = over(c, sample(load('stars'), u, v, True), smooth(0.1, 0.5, el), stars)
    for i, k in enumerate(clouds, 1):
        if k: c = over(c, sample(load(f'cloud_river_{i}'), (u + i*0.13) % 1, v, True)*np.array((*tint, 1), np.float32), None, k)
    if isles:
        atlas = load('floating_islands')
        for idx, e, a, size in ISLES:
            bu, bv, m = billboard(d, e, a, size); r, col = divmod(idx, 4)
            s = sample(atlas, (col + np.clip(bu, 0, .999))/4, (r + np.clip(bv, 0, .999))/2, nearest=True)
            c = over(c, s*np.array((*tint, 1), np.float32), m)
    if corona:
        bu, bv, m = billboard(d, 89.99, yaw, disc_deg)
        c = over(c, sample(load('black_sun_disc'), bu, bv), m)
        meta = json.load(open(f'{OUT}/corona_{corona}.json')); q = meta['quad_size_relative_to_disc']
        sheet = load(f'corona_{corona}'); r, col = divmod(frame, 8)
        qd = lambda k: 2*np.degrees(np.arctan(k*np.tan(np.radians(disc_deg)/2)))
        bu, bv, m = billboard(d, 89.99, yaw, qd(q))
        fr = sheet[r*512:(r+1)*512, col*512:(col+1)*512]
        c = add(c, sample(fr, np.clip(bu,0,1), np.clip(bv,0,1)), m)
        if glow:
            bu, bv, m = billboard(d, 89.99, yaw, qd(4.0))
            c = add(c, sample(load('sun_glow'), np.clip(bu,0,1), np.clip(bv,0,1)), m, glow)
        if outline:
            bu, bv, m = billboard(d, 89.99, yaw, disc_deg)
            c = over(c, sample(load('black_sun_outline'), np.clip(bu,0,1), np.clip(bv,0,1), nearest=True), m)
    if column:
        da = np.angle(np.exp(1j*(az - np.radians(yaw + 28))))*np.cos(el)
        bu = da/np.radians(7) + 0.5; bv = (el/np.radians(25)) % 1
        m = (np.abs(bu - 0.5) < 0.5) & (el > -0.02)
        c = add(c, sample(load('seam_ring_column'), np.clip(bu,0,1), bv), m*(1 - smooth(0.35, 1.0, el)), column)
    c[el < 0] = rgb('111c1a')*np.array(tint, np.float32)
    return Image.fromarray((np.clip(c,0,1)*255).astype(np.uint8)).resize((W, H), Image.LANCZOS)

font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 24)
def label(im, s):
    d = ImageDraw.Draw(im); b = d.textbbox((16, 12), s, font=font)
    d.rectangle((b[0]-8, b[1]-6, b[2]+8, b[3]+6), fill=(10,12,16)); d.text((16, 12), s, font=font, fill=(238,232,214)); return im

if __name__ == '__main__':
    shots = [
        ('Radiant', {}),
        ('Waning', dict(corona='waning', glow=.45, tint=(.70,.80,.90))),
        ('Eclipse', dict(corona='eclipse', glow=.15, tint=(.32,.55,.58), stars=.25)),
        ('Dimmed', dict(corona='dimmed', glow=.25, tint=(.42,.42,.56), stars=.9, clouds=(.7,.5,.4))),
        ('Wake: blazing + bleached', dict(shore='far_shore_bleached', corona='blazing', clouds=(.7,.55,.45))),
        ('Release: starry, light column', dict(shore='far_shore_starry', corona=None, column=1,
              tint=(1,1,1), clouds=(.14,.1,0), isles=False, pitch=40)),
        ('Radiant near horizon: column', dict(column=.8, pitch=30, vfov=75)),
        ('High-contrast outline, side heading', dict(outline=True, yaw=185, pitch=55)),
    ]
    out = Image.new('RGB', (W*2 + 8, H*4 + 24), (10,12,16))
    for i, (name, kw) in enumerate(shots):
        out.paste(label(scene(**kw), name), ((i % 2)*(W+8), (i//2)*(H+8))); print(name, flush=True)
    out.save(f'{PRE}/sun_states.png', optimize=True)

    close = Image.new('RGB', (2408, 480), (10,12,16))
    for i, (name, kw) in enumerate((('Radiant', {}), ('Waning', shots[1][1]), ('Eclipse', shots[2][1]),
                                    ('Dimmed', shots[3][1]), ('Blazing', shots[4][1]))):
        im = scene(**{**kw, 'pitch': 89.9, 'vfov': 56, 'isles': False}).crop((360, 135, 840, 615))
        close.paste(label(im, name), (i*482, 0))
    close.save(f'{PRE}/sun_closeups.png', optimize=True)

    # every other layer on its own
    def checker(w, h):
        yy, xx = np.mgrid[0:h, 0:w]; k = ((xx//20 + yy//20) % 2)[..., None]
        return Image.fromarray(np.where(k, 52, 34).repeat(3, 2).astype(np.uint8))
    sheet = Image.new('RGB', (2400, 1880), (10,12,16))
    def put(n, box, text, crop=None, resample=Image.LANCZOS):
        x, y, w, h = box; im = Image.open(f'{OUT}/{n}.png')
        if crop: im = im.crop(crop)
        im = im.resize((w, h), resample)
        bg = checker(w, h)
        if im.mode == 'RGBA': bg.paste(im, (0, 0), im)
        else: bg = im.convert('RGB')
        sheet.paste(label(bg, text), (x, y))
    for i in range(3): put(f'cloud_river_{i+1}', (i*802, 0, 796, 398), f'cloud river {i+1}')
    put('floating_islands', (0, 406, 1196, 598), 'floating islands', resample=Image.NEAREST)
    put('stars', (1204, 713, 1196, 291), 'stars (detail)', (0, 100, 1024, 350))
    put('threshold_mist', (0, 1012, 860, 860), 'Threshold mist, tiled 2x2')
    m = Image.open(f'{OUT}/threshold_mist.png').resize((430, 430), Image.LANCZOS); t = checker(860, 860)
    for a in (0, 430):
        for b in (0, 430): t.paste(m, (a, b), m)
    sheet.paste(label(t, 'Threshold mist, tiled 2x2'), (0, 1012))
    put('sun_glow', (868, 1012, 600, 600), 'sun glow')
    put('seam_ring_column', (1476, 1012, 215, 860), 'column')
    put('fallback_sky', (1699, 1012, 260, 860), 'fallback sky')
    put('fallback_sun', (1967, 1012, 433, 433), 'fallback sun', resample=Image.NEAREST)
    sheet.save(f'{PRE}/layers.png', optimize=True)
