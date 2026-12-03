#!/usr/bin/env python3
"""Generate the Vael gear's enchanted (glowing, laced) textures and the winged chestplate's.

Idempotent. Inputs are the supplied Vael textures, the vein pattern of the Violet laced
wood (vael_laced_duskwood_log_e) and vanilla's elytra:

- <item>_enchanted: Vael crystal (violet) pixels deepen towards a glowing violet and carry
  laced veins in the crystal's highlight colours; handles, gold and outlines stay.
- vael_wings: vanilla's elytra recoloured along the Vael palette by brightness.
- vael_winged_chestplate: a small chestplate in front of a pair of Vael wings, for the item.

    dev/generators/generate_vael_gear_textures.py
"""
import io
import zipfile
from pathlib import Path

from PIL import Image

BASE = Path(__file__).resolve().parents[2]
T = BASE / 'src/main/resources/assets/agartha/textures'
V = zipfile.ZipFile(Path.home() / '.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar')

DEEP = (81, 40, 117)       # Violet laced halo
VIOLET = (166, 91, 209)    # Violet laced vein
GLOW = (244, 214, 255)     # Violet laced vein highlight
GLOW_MID = (223, 157, 240)

VEINS = Image.open(T / 'block/vael_laced_duskwood_log_e.png').convert('RGBA')


def vanilla(path):
    return Image.open(io.BytesIO(V.read(path))).convert('RGBA')


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    buffer = io.BytesIO()
    image.save(buffer, 'PNG', optimize=True)
    if not path.exists() or path.read_bytes() != buffer.getvalue():
        path.write_bytes(buffer.getvalue())


def crystal(p):
    """A Vael crystal pixel: violet or lilac (blue above green, red not dominating)."""
    r, g, b, a = p
    return a > 0 and b > g + 12 and b >= r - 10 and max(r, g, b) > 60


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def enchanted(image):
    """Deepen the crystal towards glowing violet and lace it with highlight veins."""
    out = image.copy()
    w, h = image.size
    for y in range(h):
        for x in range(w):
            p = image.getpixel((x, y))
            if not crystal(p):
                continue
            lum = (p[0] * 299 + p[1] * 587 + p[2] * 114) / 255000
            # Shading kept: dark crystal towards the halo, light towards the vein colour.
            body = mix(DEEP, VIOLET, min(1.0, lum * 1.25)) if lum < 0.8 else mix(VIOLET, GLOW_MID, (lum - 0.8) / 0.2)
            vein = VEINS.getpixel((x % 16, y % 16))
            if vein[3] > 0:
                body = GLOW if vein[:3] == (244, 214, 255) or lum > 0.6 else GLOW_MID
            out.putpixel((x, y), body + (p[3],))
    return out


def recolour(image):
    """Map an image onto the Vael palette by brightness, keeping alpha."""
    out = image.copy()
    stops = [DEEP, VIOLET, GLOW_MID, GLOW]
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            if a == 0:
                continue
            lum = (r * 299 + g * 587 + b * 114) / 255000
            t = min(0.999, lum * 1.15) * (len(stops) - 1)
            i = int(t)
            out.putpixel((x, y), mix(stops[i], stops[i + 1], t - i) + (a,))
    return out


for name in ['vael_pickaxe', 'vael_axe', 'vael_shovel', 'vael_hoe', 'vael_sword', 'vael_robes_helmet',
             'vael_robes_chestplate', 'vael_robes_leggings', 'vael_robes_boots']:
    save(enchanted(Image.open(T / f'item/{name}.png').convert('RGBA')), T / f'item/{name}_enchanted.png')
for layer in ['humanoid', 'humanoid_leggings']:
    worn = Image.open(T / f'entity/equipment/{layer}/vael_robes.png').convert('RGBA')
    save(enchanted(worn), T / f'entity/equipment/{layer}/vael_robes_enchanted.png')

wings = recolour(vanilla('assets/minecraft/textures/entity/equipment/wings/elytra.png'))
save(wings, T / 'entity/equipment/wings/vael_wings.png')
save(enchanted(wings), T / 'entity/equipment/wings/vael_wings_enchanted.png')

icon = recolour(vanilla('assets/minecraft/textures/item/elytra.png'))
chest = Image.open(T / 'item/vael_robes_chestplate.png').convert('RGBA')
winged = icon.copy()
# The full-size chestplate would hide the wings: a 10-pixel one sits in front of them.
winged.alpha_composite(chest.resize((10, 10), Image.NEAREST), (3, 5))
save(winged, T / 'item/vael_winged_chestplate.png')
save(enchanted(winged), T / 'item/vael_winged_chestplate_enchanted.png')
print('Vael gear textures written')
