"""Black Sun disc and high-contrast outline."""
from common import *

N, SCALE = 128, 4                      # logical pixel grid, nearest upscale
def up(a): return a.repeat(SCALE, 0).repeat(SCALE, 1)
yy, xx = np.mgrid[0:N, 0:N] + 0.5 - N/2
r = np.hypot(xx, yy); R = 62.0
inside = r <= R

# disc: near-black core, a few stepped rim bands
col = np.zeros((N, N, 3), np.float32) + rgb('07050b')
mott = fbm((xx/N, yy/N, np.zeros_like(xx)), 5.0, 4, seed=7)
col[(mott > 0.12) & (r < R-9)] = rgb('0b0811')
for width, c in ((7.0, '0e0916'), (4.5, '1a1026'), (2.5, '3a2148'), (1.2, '8a6248')):
    col[r > R - width] = rgb(c)
save(up(np.dstack([col, inside.astype(np.float32)])), f'{OUT}/black_sun_disc.png', 'RGBA')

# high-contrast outline: black / white / black, same canvas as the disc
o = np.zeros((N, N, 4), np.float32)
for lo, hi, c in ((R-6.5, R-4.5, (0,0,0)), (R-4.5, R-0.5, (1,1,1)), (R-0.5, R+1.9, (0,0,0))):
    m = (r > lo) & (r <= hi); o[m] = (*c, 1)
save(up(o), f'{OUT}/black_sun_outline.png', 'RGBA')

