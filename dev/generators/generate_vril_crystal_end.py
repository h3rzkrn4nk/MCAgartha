"""Writes vril_crystal_end.png: the top/bottom face of Vril crystal.

The side texture's vein meets the top and bottom edges near the centre; the end face carries
that vein as a + (the vein and its transpose) so the veins of stacked and neighbouring faces
link up. Run from the repository root after changing vril_crystal.png.
"""
from pathlib import Path
from PIL import Image

BLOCK = Path("src/main/resources/assets/agartha/textures/block")
side = Image.open(BLOCK / "vril_crystal.png").convert("RGBA")
px = side.load()
BASE = {(0x11, 0x2C, 0x3A), (0x1B, 0x46, 0x58)}


def vein(x, y):
    c = px[x, y][:3]
    return None if c in BASE else px[x, y]


end = Image.new("RGBA", side.size)
out = end.load()
for y in range(16):
    for x in range(16):
        out[x, y] = vein(x, y) or vein(y, x) or px[x, y]
# A bright core where the arms cross.
for x, y in [(7, 7), (8, 7), (7, 8), (8, 8)]:
    out[x, y] = (0xDE, 0xFF, 0xEB, 0xFF)
end.save(BLOCK / "vril_crystal_end.png")
