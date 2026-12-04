#!/usr/bin/env python3
"""Deepwheat, deepwheat seeds, deep bread and coconut half item textures.

Vanilla shapes, recoloured: the grain items onto dark violet-to-amber ramps (the
Deep's dusk light), the coconut half onto the coconut texture's own browns.
"""
import zipfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / 'src/main/resources/assets/agartha/textures'
V = zipfile.ZipFile(Path.home() / '.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar')


def vanilla(name):
    with V.open(f'assets/minecraft/textures/item/{name}.png') as f:
        return Image.open(f).convert('RGBA')


def palette(path):
    im = Image.open(TEX / path).convert('RGBA')
    cols = sorted({p[:3] for p in im.get_flattened_data() if p[3]}, key=lambda c: sum(c))
    return cols


def ramp(img, cols):
    """Map each opaque pixel's luminance onto the palette, darkest to lightest."""
    px = [p for p in img.get_flattened_data() if p[3]]
    lums = [0.3 * r + 0.59 * g + 0.11 * b for r, g, b, _ in px]
    lo, hi = min(lums), max(lums)
    out = Image.new('RGBA', img.size)
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            if not a:
                continue
            t = (0.3 * r + 0.59 * g + 0.11 * b - lo) / max(hi - lo, 1)
            out.putpixel((x, y), (*cols[min(int(t * len(cols)), len(cols) - 1)], a))
    return out


# Deep-grown grain: violet shadows rising to muted amber highlights, darker than wheat.
wheat = [(34, 20, 46), (58, 36, 78), (88, 58, 104), (120, 86, 112), (156, 112, 92), (190, 146, 98)]
seeds = [(24, 14, 34), (50, 30, 72), (84, 54, 110), (128, 92, 140), (176, 140, 120)]
# Bread crust: deep violet-brown, a dusky amber crumb on top.
crust = [(30, 16, 36), (54, 30, 58), (84, 50, 72), (118, 76, 80), (152, 104, 88), (182, 136, 104)]

ramp(vanilla('wheat'), wheat).save(TEX / 'item/deepwheat.png')
ramp(vanilla('wheat_seeds'), seeds).save(TEX / 'item/deepwheat_seeds.png')
ramp(vanilla('bread'), crust).save(TEX / 'item/deep_bread.png')

# Coconut half: shell rim in the coconut's browns, cream flesh with a pale glow centre.
shell = palette('block/coconut.png')
half = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        dx, dy = (x - 7.5) / 6.5, (y - 6.0) / 6.5
        if dy < 0:
            continue  # flat cut face on top, bowl below
        d = (dx * dx + dy * dy) ** 0.5
        if d <= 1.0:
            if d > 0.78 or y >= 12:
                c = shell[-1] if (x + y) % 3 else shell[-2]
                if d > 0.93:
                    c = shell[1]
            elif y == 6:
                c = (236, 228, 210) if x % 2 else (250, 244, 228)
            else:
                c = (226, 236, 232) if d < 0.4 else (240, 232, 214)
            half.putpixel((x, y), (*c, 255))
for x in range(2, 14):
    half.putpixel((x, 5), (*shell[1], 255)) if abs(x - 7.5) > 5 else None
half.save(TEX / 'item/coconut_half.png')
print('wrote 4 textures')
