from lib import *
import random

def to_img(rgb, alpha):
    h, w = alpha.shape
    arr = np.zeros((h, w, 4), np.uint8)
    arr[..., :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    arr[..., 3] = np.round(np.clip(alpha, 0, 1) * 255).astype(np.uint8)
    return Image.fromarray(arr, 'RGBA')

def edge_dist(n, p=3.0):
    yy, xx = np.mgrid[0:n, 0:n]
    x = (xx - (n-1)/2) / ((n-1)/2); y = (yy - (n-1)/2) / ((n-1)/2)
    return (np.abs(x)**p + np.abs(y)**p) ** (1/p)   # 0 centre .. 1 at edge-middle (superellipse)

N = 256
# ---------------- Corruption vignette: 4 strengths ----------------
specs = [(0.80, 0.34, 0, 5), (0.66, 0.56, 7, 6), (0.50, 0.76, 16, 7), (0.34, 0.92, 28, 8)]
for s, (start, maxa, veins, seed) in enumerate(specs, 1):
    rng = np.random.default_rng(seed); rnd = random.Random(seed)
    d = edge_dist(N)
    t = np.clip((d - start) / (1.08 - start), 0, 1)
    nz = vnoise(N, N, 14, rng) * 0.18 - 0.09
    t = np.clip(t + nz * (t > 0), 0, 1)
    a = dither((t**1.4) * maxa, 6)
    # colour: violet near the clear area -> black at the very edge
    k = np.clip(t, 0, 1)[..., None]
    inner = np.array([112, 56, 196], np.float32); outer = np.array([14, 8, 22], np.float32)
    rgb = inner * (1-k) + outer * k
    img = to_img(rgb, a)
    # tendrils
    if veins:
        dr = ImageDraw.Draw(img)
        reach = (1 - start) * (N/2) * 1.1
        for _ in range(veins):
            side = rnd.randrange(4); p = rnd.uniform(10, N-10)
            x, y = [(p,0),(N-1,p),(p,N-1),(0,p)][side]
            dx, dy = [(0,1),(-1,0),(0,-1),(1,0)][side]
            ln = rnd.uniform(0.35, 1.0) * reach
            steps = int(ln)
            for i in range(steps):
                col = (110, 70, 175, 235) if i % 7 else (170, 130, 220, 255)
                dr.point((int(x), int(y)), fill=col)
                dr.point((int(x)+1, int(y)), fill=(60, 30, 110, 230))
                dr.point((int(x), int(y)+1), fill=(60, 30, 110, 230))
                x += dx*1.0 + rnd.choice((-1, 0, 0, 1)) * (abs(dy)) ; y += dy*1.0 + rnd.choice((-1, 0, 0, 1)) * (abs(dx))
                if rnd.random() < 0.035 and s >= 3:  # side branch
                    bx, by = x, y; bd = rnd.choice((-1, 1))
                    for j in range(rnd.randint(4, 12)):
                        dr.point((int(bx), int(by)), fill=(110, 70, 175, 200))
                        bx += (bd if dx == 0 else dx*0.8); by += (bd if dy == 0 else dy*0.8)
    save(img, f'misc/corruption_overlay_{s}.png')

# ---------------- Cold: frost edge ----------------
rng = np.random.default_rng(31); rnd = random.Random(31)
d = edge_dist(N, 3.0)
t = np.clip((d - 0.74)/0.36, 0, 1) + (vnoise(N, N, 9, rng) - 0.5) * 0.25 * (d > 0.6)
a = dither(np.clip(t, 0, 1)**1.2 * 0.75, 5)
k = np.clip(t, 0, 1)[..., None]
rgb = np.array([150, 205, 238], np.float32)*(1-k) + np.array([235, 248, 255], np.float32)*k
img = to_img(rgb, a); dr = ImageDraw.Draw(img)
def shard(base, side, ln, bw, lean):
    bx, by = base
    dx, dy = [(0,1),(-1,0),(0,-1),(1,0)][side]
    px, py = -dy, dx
    tip = (bx + dx*ln + px*lean, by + dy*ln + py*lean)
    p1 = (bx - px*bw/2, by - py*bw/2); p2 = (bx + px*bw/2, by + py*bw/2)
    m = Image.new('L', (N, N), 0); ImageDraw.Draw(m).polygon([p1, p2, tip], fill=255)
    m = np.array(m) > 127
    ys, xs = np.nonzero(m)
    for x, y in zip(xs, ys):
        f = (abs((x-bx)*dx + (y-by)*dy)) / max(1, ln)          # 0 at edge .. 1 at tip
        side_v = ((x-bx)*px + (y-by)*py)
        col = (244, 253, 255, 255) if side_v < 0 and f < 0.8 else ((200, 236, 252, 245) if f < 0.7 else (150, 205, 238, 230))
        if side_v > 0 and f > 0.5: col = (126, 184, 225, 235)
        dr.point((int(x), int(y)), fill=col)
for side in range(4):
    p = 0
    while p < N:
        ln = rnd.choice((6, 9, 13, 18, 24, 32)) * (1.3 if (p < 36 or p > N-36) else 1)
        base = [(p,0),(N-1,p),(p,N-1),(0,p)][side]
        shard(base, side, ln, rnd.randint(5, 9), rnd.uniform(-4, 4)); p += rnd.randint(3, 7)
save(img, 'misc/cold_overlay.png')

# ---------------- Heat: amber haze ----------------
rng = np.random.default_rng(77)
d = edge_dist(N, 2.4)
t = np.clip((d - 0.45)/0.65, 0, 1)
wav = np.sin(np.mgrid[0:N, 0:N][0] * 0.22 + vnoise(N, N, 28, rng) * 5) * 0.5 + 0.5      # shimmer bands
t2 = np.clip(t * (0.9 + 0.2*wav), 0, 1)
a = dither(t2**1.4 * 0.5, 5)
k = np.clip(t, 0, 1)[..., None]
rgb = np.array([255, 170, 70], np.float32)*(1-k) + np.array([230, 90, 30], np.float32)*k
save(to_img(rgb, a), 'misc/heat_overlay.png')

# ---------------- Pale-eye layer (64x64 player skin overlay) ----------------
pe = blank(64, 64)
glow = (232, 251, 255, 255); soft = (160, 236, 240, 255)
for (x0, x1) in ((9, 10), (13, 14)):
    for x in (x0, x1):
        over(pe, x, 12, glow if x in (10, 13) else soft)
        over(pe, x, 11, (150, 232, 240, 70)); over(pe, x, 13, (150, 232, 240, 70))
# same glow on the hat layer so it survives helmets/hair
for (x0, x1) in ((41, 42), (45, 46)):
    for x in (x0, x1): over(pe, x, 12, (200, 245, 250, 120))
save(pe, 'entity/player/pale_eyes.png')
