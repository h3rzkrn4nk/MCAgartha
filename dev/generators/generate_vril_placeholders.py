#!/usr/bin/env python3
"""Placeholder textures for the Vril magic prototype (roadmap phase 4).

Programmer art, meant to be replaced: everything else the prototype shows (glyph icons, HUD
meters, glyph wheel, staff, particles, mob-effect icons, corruption overlay) already has final
art in the tree. This draws only what had none:

- block/wayshrine_side, wayshrine_top           dormant Wayshrine: carved Vael stone, dull sun
- block/wayshrine_side_lit, wayshrine_top_lit   kindled Wayshrine: the sun inlay glowing gold
- block/exhausted_wayshrine_side, _top          spent Wayshrine: grey, darkened, the inlay cracked
- block/offering_bowl                           Spiritwood planks, darkened for the bowl's rim
- block/offering_bowl_offering                  a warm glowing lump: an offering in the bowl
- item/hollowbone_shard                         vanilla bone, recoloured ash-violet and cracked

Built from Agartha's own carved stone, sun inlay and Spiritwood planks, and the vanilla bone
item. Deterministic and idempotent.

    dev/generators/generate_vril_placeholders.py
"""
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / 'src/main/resources/assets/agartha/textures'
VANILLA = Path.home() / '.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar'


def own(path):
    return Image.open(TEX / path).convert('RGBA')


def vanilla(path):
    with zipfile.ZipFile(VANILLA) as jar, jar.open(f'assets/minecraft/textures/{path}') as f:
        return Image.open(f).convert('RGBA')


def scale(im, factor, warm=(0, 0, 0)):
    """Multiply RGB by factor and add a warm offset, keeping alpha."""
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            px[x, y] = (min(255, int(r * factor + warm[0])), min(255, int(g * factor + warm[1])),
                        min(255, int(b * factor + warm[2])), a)
    return out


def gilded(im):
    """Push the inlay's ochre pixels toward bright gold; leave the stone around them."""
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if r > b + 25 and g > b:  # the gold of the inlay, not the pale stone
                px[x, y] = (255, min(255, g + 70), min(255, b + 40), a)
            else:
                px[x, y] = (min(255, r + 12), min(255, g + 10), min(255, b + 4), a)
    return out


def emblem(side, top):
    """Carved stone with the inlay's centre (an 8x8 sun) set into the middle of the face."""
    out = side.copy()
    sun = top.crop((4, 4, 12, 12))
    out.alpha_composite(sun, (4, 4))
    return out


def hollowbone(bone):
    out = bone.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (r + g + b) / 3
            px[x, y] = (int(lum * 0.62 + 18), int(lum * 0.55 + 10), int(lum * 0.72 + 30), a)
    # A dark violet crack down the shaft.
    for x, y in ((6, 9), (7, 8), (8, 8), (9, 7), (10, 6)):
        if px[x, y][3]:
            px[x, y] = (58, 36, 74, 255)
    return out


def offering():
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = out.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            t = max(0.0, 1.0 - d / 8.5)
            px[x, y] = (255, int(150 + 100 * t), int(50 + 120 * t * t), 255)
    return out


def exhausted(im):
    """Grey and darken an image, then score a fixed crack across it."""
    out = im.copy()
    px = out.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            grey = int((r * 0.3 + g * 0.59 + b * 0.11) * 0.62)
            px[x, y] = (grey + 4, grey + 2, grey + 8, a)
    crack = [(3, 0), (4, 1), (4, 2), (5, 3), (6, 4), (6, 5), (7, 6), (8, 7), (8, 8), (9, 9), (10, 10),
             (10, 11), (9, 12), (10, 13), (11, 14), (11, 15), (7, 7), (6, 8), (5, 9), (8, 6)]
    for x, y in crack:
        px[x, y] = (22, 18, 26, 255)
    return out


def main():
    stone = own('block/vael_carved_stone.png')
    inlay = own('block/sun_inlay.png')
    planks = own('block/spiritwood_planks.png')

    dull_inlay = scale(inlay, 0.72, (0, 0, 6))
    lit_inlay = gilded(inlay)
    outputs = {
        'block/wayshrine_side.png': emblem(scale(stone, 0.86), dull_inlay),
        'block/wayshrine_top.png': dull_inlay,
        'block/wayshrine_side_lit.png': emblem(stone, lit_inlay),
        'block/wayshrine_top_lit.png': lit_inlay,
        'block/exhausted_wayshrine_side.png': exhausted(emblem(scale(stone, 0.86), dull_inlay)),
        'block/exhausted_wayshrine_top.png': exhausted(dull_inlay),
        'block/offering_bowl.png': scale(planks, 0.8, (6, 0, 0)),
        'block/offering_bowl_offering.png': offering(),
        'item/hollowbone_shard.png': hollowbone(vanilla('item/bone.png')),
    }
    for name, image in outputs.items():
        image.save(TEX / name)
        print('wrote', name)


if __name__ == '__main__':
    main()
