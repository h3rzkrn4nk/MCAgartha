#!/usr/bin/env python3
"""Generate the Polar Compass item assets: needle frames, their models and the item definition.

Frame k points k/N of a full turn clockwise from straight up (frame 0 = straight ahead,
N/4 = right). Existing hand-drawn frames (textures/item/polar_compass_00.png ...) are
kept and only their models and the item definition are written; textures are drawn only
when none exist, or with --force. The item definition points at the lodestone tracker the
server writes (the nearest Polar Maw) and spins while no Maw is known.

    dev/generators/generate_polar_compass.py            # writes into src/main/resources/assets/agartha
    dev/generators/generate_polar_compass.py --force    # redraw all 16 textures

Requires Pillow.
"""

import argparse
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/agartha"
FRAMES = 16

OUTLINE = (34, 52, 74, 255)
RIM_LIGHT = (214, 238, 247, 255)
RIM_MID = (151, 199, 224, 255)
RIM_DARK = (96, 146, 179, 255)
FACE = (24, 38, 60, 255)
FACE_FROST = (49, 74, 104, 255)
TIP = (95, 227, 255, 255)
TIP_GLOW = (190, 246, 255, 255)
TAIL = (225, 234, 240, 255)
PIN = (34, 52, 74, 255)

CENTER = 7.5


def case_pixels():
    """Round icy case: outline, a shaded rim and a dark dial face with frost flecks."""
    pixels = {}
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - CENTER, y - CENTER)
            if d > 7.3:
                continue
            if d > 6.4:
                pixels[x, y] = OUTLINE
            elif d > 5.0:
                # light from the upper left
                shade = (x - CENTER) + (y - CENTER)
                pixels[x, y] = RIM_LIGHT if shade < -2 else RIM_DARK if shade > 3 else RIM_MID
            else:
                pixels[x, y] = FACE
    for x, y in ((5, 5), (10, 4), (4, 9), (11, 10), (8, 11), (6, 11)):
        pixels[x, y] = FACE_FROST
    return pixels


def needle(pixels, frame, frames):
    theta = 2 * math.pi * frame / frames
    dx, dy = math.sin(theta), -math.cos(theta)
    # tail first so the glowing tip wins where they meet
    for step in (0.5, 1.5, 2.5):
        pixels[round(CENTER - dx * step), round(CENTER - dy * step)] = TAIL
    for step in (0.5, 1.5, 2.5, 3.5):
        x, y = round(CENTER + dx * step), round(CENTER + dy * step)
        pixels[x, y] = TIP_GLOW if step >= 3 else TIP
    pixels[round(CENTER), round(CENTER)] = PIN


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def dispatch(target, frames):
    """Compass value v (0 = target straight ahead, rising clockwise) -> frame round(v * frames)."""
    entries = [{"model": {"type": "minecraft:model", "model": f"agartha:item/polar_compass_{k:02d}"},
                "threshold": max(0.0, k - 0.5)} for k in range(frames)]
    entries.append({"model": {"type": "minecraft:model", "model": "agartha:item/polar_compass_00"},
                    "threshold": frames - 0.5})
    return {"type": "minecraft:range_dispatch", "property": "minecraft:compass", "target": target,
            "scale": float(frames), "entries": entries}


def existing_frames(textures):
    count = 0
    while (textures / f"polar_compass_{count:02d}.png").exists():
        count += 1
    return count


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--force", action="store_true", help="overwrite existing textures")
    args = parser.parse_args()

    textures = ASSETS / "textures/item"
    textures.mkdir(parents=True, exist_ok=True)
    found = existing_frames(textures)
    frames = FRAMES if args.force or found == 0 else found
    written = 0
    for frame in range(frames):
        name = f"polar_compass_{frame:02d}"
        png = textures / f"{name}.png"
        if args.force or found == 0:
            pixels = case_pixels()
            needle(pixels, frame, frames)
            image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
            for (x, y), color in pixels.items():
                image.putpixel((x, y), color)
            image.save(png)
            written += 1
        write_json(ASSETS / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"agartha:item/{name}"}})
    write_json(ASSETS / "items/polar_compass.json", {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component",
        "component": "minecraft:lodestone_tracker",
        "on_true": dispatch("lodestone", frames), "on_false": dispatch("none", frames)}})
    print(f"{written} textures drawn ({found} existing frames kept), {frames} models and the item "
          f"definition written in {ASSETS}")


if __name__ == "__main__":
    main()
