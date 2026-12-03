"""Corona frame sheets, one per Sun state. Additive RGB on black."""
import json, sys
from common import *

F, COLS, ROWS = 512, 8, 4
DISC = 62.0/64                       # disc radius as a fraction of the disc quad
#         quad  ticks reach gain  body streak ring_w ring  speed flicker  gold      violet    hot
STATES = {
 'radiant': (2.0, 2, 1.00, 1.50, 0.85, 1.00, 0.028, 0.95, 1, 0.00, 'ffb53f', '7a3fd0', 'fff0bd'),
 'waning':  (2.0, 2, 0.55, 1.15, 0.70, 0.80, 0.020, 0.80, 2, 0.75, 'e8a24a', '5c3aa8', 'f6e2b8'),
 'eclipse': (2.0, 3, 0.20, 1.10, 0.22, 0.35, 0.010, 1.10, 1, 0.12, 'd9b070', '3f6f8a', 'f4efd8'),
 'dimmed':  (2.0, 4, 0.62, 0.60, 0.55, 0.45, 0.018, 0.55, 1, 0.15, 'b98a55', '4a2f86', 'd8c4a0'),
 'blazing': (3.0, 1, 1.80, 1.85, 1.00, 1.25, 0.050, 1.15, 2, 0.10, 'ffc04a', 'a24fd8', 'fff8de'),
}

def build(name):
    quad, ticks, reach_k, gain, body_k, streak_k, ring_w, ring_k, speed, flick, gold, violet, hot = STATES[name]
    S = F*2
    gy, gx = (np.mgrid[0:S, 0:S].astype(np.float32) + 0.5)/S*2 - 1
    rad = np.hypot(gx, gy); R0 = DISC/quad
    ux, uy = gx/(rad+1e-6), gy/(rad+1e-6)
    # distance from the limb in disc radii; radiant's frame edge is exactly 1
    d = np.clip(rad - R0, 0, None)/R0*(R0/(1 - R0) if quad == 2.0 else 1.0)
    edge = np.clip(rad - R0, 0, None)/(1 - R0)
    n = COLS*ROWS
    sheet = np.zeros((ROWS*F, COLS*F, 3), np.float32)
    for i in range(n):
        t = i/n
        dn = d/max(reach_k, 1.0)          # larger coronas get longer structures
        wob = noise(ux*2.2, uy*2.2, dn*3 - t*3*speed, 11, pz=3)
        def layer(freq, radial, period, seed):
            return noise(ux*freq + wob*0.35, uy*freq - wob*0.35, dn*radial - t*period*speed, seed, pz=period)
        broad = 0.5 + 0.8*layer(2.6, 3.0, 2, 3) + 0.3*layer(5.5, 5.0, 3, 4)
        fine = 1 - np.abs(layer(9.0, 4.0, 3, 5)*1.6)
        hair = 1 - np.abs(layer(19.0, 7.0, 4, 6)*1.6)
        broad = np.clip(broad, 0, 1.2); fine = np.clip(fine, 0, 1)**3; hair = np.clip(hair, 0, 1)**4
        reach = (0.09 + 0.30*broad**2)*reach_k
        body = np.exp(-d/reach)*(0.35 + 0.65*broad)
        streak = np.exp(-d/(reach*1.5))*(0.40*fine + 0.22*hair)*(0.3 + broad)
        ring = np.exp(-d/ring_w)
        shift = d/max(reach_k, 0.4) + (0.5 - broad)*0.12
        c = mix(np.broadcast_to(rgb(gold), gx.shape+(3,)), rgb(violet), smooth(0.05, 0.42, shift)) \
            * (body*body_k + streak*streak_k)[..., None]
        c += rgb(hot)*(ring*ring_k)[..., None] + rgb('ffc247')*(np.exp(-d/(0.085*reach_k))*0.35*(1.0 if name == 'radiant' else body_k))[..., None]
        if flick:      # patches of the corona gutter out and return
            gap = noise(ux*1.7, uy*1.7, np.full_like(ux, t*4), 21, pz=4)
            pulse = noise(np.full_like(ux, 0.37), ux*0.0, np.full_like(ux, t*8 + 0.5), 22, pz=8)
            c *= np.clip(1 + flick*(1.5*gap + 0.6*pulse - 0.15), 0.15, 1.35)[..., None]
        if name == 'eclipse':      # a few small prominences on the thin ring
            prom = smooth(0.34, 0.55, noise(ux*4.3, uy*4.3, np.full_like(ux, t*2), 31, pz=2))
            c += rgb('ff8a5c')*(prom*np.exp(-d/0.05)*0.8)[..., None]
        c = 1 - np.exp(-c*gain)
        c *= ((1 - smooth(0.55, 0.96, edge))*smooth(R0 - 0.012*2/quad, R0 - 0.002*2/quad, rad))[..., None]
        c = c.reshape(F, 2, F, 2, 3).mean((1, 3))
        dither = (np.random.default_rng(1).random((F, F, 1)) - 0.5)/255*(c.max(-1, keepdims=True) > 0.002)
        y, x = divmod(i, COLS)
        sheet[y*F:(y+1)*F, x*F:(x+1)*F] = c + dither
    save(sheet, f'{OUT}/corona_{name}.png', 'RGB')
    json.dump({"frame_width": F, "frame_height": F, "columns": COLS, "rows": ROWS, "frames": n,
               "order": "row_major", "frame_time_ticks": ticks, "loop": True, "blend": "additive",
               "quad_size_relative_to_disc": quad},
              open(f'{OUT}/corona_{name}.json', 'w'), indent=2)

if __name__ == '__main__':
    for s in (sys.argv[1:] or STATES): build(s)
