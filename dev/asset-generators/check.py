"""Sanity checks: sizes, wrap seams, animation loops, additive edges."""
import json, glob
from common import *
Image.MAX_IMAGE_PIXELS = None
L = lambda n: np.asarray(Image.open(f'{OUT}/{n}.png'), np.float32)
bad = []
def seam(n, a, axis, label):
    a = np.moveaxis(a, axis, 0)
    edge = np.abs(a[0] - a[-1]).mean()
    steps = np.abs(np.diff(a, axis=0)).mean(axis=tuple(range(1, a.ndim)))
    lim = np.percentile(steps, 99.5) + 0.5
    print(f'  {n:22s} wrap {label}: seam {edge:5.2f}  (99.5th pct inner step {lim:5.2f})')
    if edge > lim: bad.append((n, label))
for n in sorted(os.path.basename(p)[:-4] for p in glob.glob(f'{OUT}/*.png')):
    im = Image.open(f'{OUT}/{n}.png'); print(f'{n:26s} {im.size[0]}x{im.size[1]} {im.mode}')
print('seams')
for n in ['far_shore', 'far_shore_bleached', 'far_shore_starry']:
    seam(n, L(n), 1, 'u'); seam(n+'_low', L(n+'_low'), 1, 'u')
for n in ['cloud_river_1', 'cloud_river_2', 'cloud_river_3', 'stars']: seam(n, L(n), 1, 'u')
m = L('threshold_mist'); seam('threshold_mist', m, 1, 'u'); seam('threshold_mist', m, 0, 'v')
seam('seam_ring_column', L('seam_ring_column'), 0, 'v')
print('loops (mean change between frames; last one is the wrap)')
def loop(n, F):
    d = [float(np.abs(F[i] - F[(i+1) % len(F)]).mean()) for i in range(len(F))]
    print(f'  {n:16s} min {min(d):.3f} max {max(d):.3f} wrap {d[-1]:.3f}')
    if d[-1] > 1.15*max(d[:-1]): bad.append((n, 'loop'))
for s in ('radiant', 'waning', 'eclipse', 'dimmed', 'blazing'):
    a = L(f'corona_{s}'); F = [a[(i//8)*512:(i//8+1)*512, (i%8)*512:(i%8+1)*512] for i in range(32)]
    loop(s, F)
    e = max(max(f[0].max(), f[-1].max(), f[:,0].max(), f[:,-1].max()) for f in F); c = max(f[236:276, 236:276].max() for f in F)
    if e > 1 or c > 1: bad.append((s, 'edge/centre', e, c))
    json.load(open(f'{OUT}/corona_{s}.json'))
g = L('sun_glow'); col = L('seam_ring_column')
fog = L('sky_fog')
print('glow edge', g[0].max(), g[:,0].max(), 'centre', g[256,256].max(), '| column side edges', col[:,0].max(), col[:,-1].max(),
      '| sky fog zenith/horizon alpha', fog[0,0,3], fog[fog.shape[0]//2,0,3])
if fog[0,0,3] <= 0 or fog[fog.shape[0]//2,0,3] <= fog[0,0,3]:
    bad.append(('sky_fog', 'expected nonzero zenith haze stronger at horizon'))
for p in glob.glob(f'{OUT}/*.json'): json.load(open(p))
print('PROBLEMS:', bad or 'none')
