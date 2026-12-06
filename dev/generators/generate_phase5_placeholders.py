"""Phase 5 placeholders: GeckoLib models and animations, and the few textures phase 5 lacked.

Reuses existing art wherever it exists (roadmap scope decision: "Search existing textures before
generating new ones"):
  - spirit deer and Hollowed textures (and their _glow layers) are used as they are;
  - the Vril Steed is the deer model with the deer texture recoloured to Vril blue;
  - the Glide mob-effect icon is the effect_float glyph padded to 18x18.
Only the Spirit Skiff hull texture and the spirit hide item are drawn from scratch.

Writes into src/main/resources/assets/agartha. Run with a Python that has Pillow:
    python dev/generators/generate_phase5_placeholders.py
"""
import colorsys
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "agartha")
TEX = os.path.join(ROOT, "textures")
GEO_MODELS = os.path.join(ROOT, "geckolib", "models", "entity")
GEO_ANIMS = os.path.join(ROOT, "geckolib", "animations", "entity")


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def geometry(identifier, width, height, bones, bounds=(3, 3)):
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry." + identifier,
                "texture_width": width,
                "texture_height": height,
                "visible_bounds_width": bounds[0],
                "visible_bounds_height": bounds[1],
                "visible_bounds_offset": [0, bounds[1] / 2 - 0.5, 0],
            },
            "bones": bones,
        }],
    }


def bone(name, pivot, parent=None, cubes=(), rotation=None):
    b = {"name": name, "pivot": pivot}
    if parent:
        b["parent"] = parent
    if rotation:
        b["rotation"] = rotation
    if cubes:
        b["cubes"] = list(cubes)
    return b


def cube(origin, size, uv, inflate=0.0, mirror=False):
    c = {"origin": origin, "size": size, "uv": uv}
    if inflate:
        c["inflate"] = inflate
    if mirror:
        c["mirror"] = True
    return c


def loop(length, bones):
    return {"loop": True, "animation_length": length, "bones": bones}


def swing(amplitude, length, phase=False):
    """A rotation keyframe track swinging +/- amplitude around x over one loop."""
    a = -amplitude if phase else amplitude
    half = round(length / 2, 4)
    return {"rotation": {"0.0": [a, 0, 0], str(half): [-a, 0, 0], str(length): [a, 0, 0]}}


# ---------------------------------------------------------------------------------------------
# Spirit deer (texture 64x28, box UVs decoded from the existing texture). Front is -Z.
# ---------------------------------------------------------------------------------------------

def deer_model():
    legs = []
    for name, x, z in (("leg_front_left", 1, -6), ("leg_front_right", -3, -6),
                       ("leg_back_left", 1, 3), ("leg_back_right", -3, 3)):
        legs.append(bone(name, [x + 1, 8, z + 1], "root", [cube([x, 0, z], [2, 8, 2], [36, 0])]))
    return geometry("spirit_deer", 64, 28, [
        bone("root", [0, 0, 0]),
        bone("body", [0, 11, 0], "root", [cube([-3, 8, -6], [6, 7, 12], [0, 0])]),
        bone("tail", [0, 14, 6], "body", [cube([-1, 12, 6], [2, 2, 1], [40, 19])]),
        bone("neck", [0, 14, -5], "body", [cube([-1.5, 13, -8], [3, 6, 3], [45, 0])]),
        bone("head", [0, 19, -6.5], "neck", [
            cube([-2, 18, -11], [4, 4, 5], [0, 19]),
            cube([-1, 18, -13], [2, 2, 2], [22, 19]),
        ]),
        bone("ears", [0, 21, -7], "head", [
            cube([-4, 20, -8], [2, 3, 1], [34, 19]),
            cube([2, 20, -8], [2, 3, 1], [34, 19], mirror=True),
        ]),
        bone("antlers", [0, 22, -8], "head", [
            cube([-2, 22, -9], [1, 3, 1], [18, 19]),
            cube([1, 22, -9], [1, 3, 1], [30, 19]),
        ]),
        *legs,
    ])


def deer_animations():
    def gait(length, amplitude):
        return loop(length, {
            "leg_front_left": swing(amplitude, length),
            "leg_back_right": swing(amplitude, length),
            "leg_front_right": swing(amplitude, length, phase=True),
            "leg_back_left": swing(amplitude, length, phase=True),
            "neck": {"rotation": {"0.0": [4, 0, 0], str(round(length / 2, 4)): [-2, 0, 0], str(length): [4, 0, 0]}},
        })

    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": loop(4.0, {
                "neck": {"rotation": {"0.0": [0, 0, 0], "1.5": [8, 0, 0], "2.5": [8, 0, 0], "4.0": [0, 0, 0]}},
                "ears": {"rotation": {"0.0": [0, 0, 0], "3.0": [0, 0, 0], "3.2": [0, 0, 12], "3.4": [0, 0, 0],
                                      "4.0": [0, 0, 0]}},
                "tail": {"rotation": {"0.0": [0, 0, 0], "0.2": [0, 15, 0], "0.4": [0, -15, 0], "0.6": [0, 0, 0],
                                      "4.0": [0, 0, 0]}},
            }),
            "move.walk": gait(1.0, 25),
            "move.run": gait(0.5, 40),
        },
    }


# ---------------------------------------------------------------------------------------------
# Humanoid (player skin layout, 64x64): the Hollowed and Vael NPCs.
# ---------------------------------------------------------------------------------------------

def humanoid_model(identifier):
    return geometry(identifier, 64, 64, [
        bone("root", [0, 0, 0]),
        bone("body", [0, 24, 0], "root", [
            cube([-4, 12, -2], [8, 12, 4], [16, 16]),
            cube([-4, 12, -2], [8, 12, 4], [16, 32], inflate=0.25),
        ]),
        bone("head", [0, 24, 0], "body", [
            cube([-4, 24, -4], [8, 8, 8], [0, 0]),
            cube([-4, 24, -4], [8, 8, 8], [32, 0], inflate=0.5),
        ]),
        bone("right_arm", [-5, 22, 0], "body", [
            cube([-8, 12, -2], [4, 12, 4], [40, 16]),
            cube([-8, 12, -2], [4, 12, 4], [40, 32], inflate=0.25),
        ]),
        bone("left_arm", [5, 22, 0], "body", [
            cube([4, 12, -2], [4, 12, 4], [32, 48]),
            cube([4, 12, -2], [4, 12, 4], [48, 48], inflate=0.25),
        ]),
        bone("right_leg", [-1.9, 12, 0], "root", [
            cube([-3.9, 0, -2], [4, 12, 4], [0, 16]),
            cube([-3.9, 0, -2], [4, 12, 4], [0, 32], inflate=0.25),
        ]),
        bone("left_leg", [1.9, 12, 0], "root", [
            cube([-0.1, 0, -2], [4, 12, 4], [16, 48]),
            cube([-0.1, 0, -2], [4, 12, 4], [0, 48], inflate=0.25),
        ]),
    ], bounds=(2, 3))


def hollowed_animations():
    # Negative x raises an arm toward the front (-Z), as Blockbench previews it.
    reach = {"rotation": {"0.0": [-35, 0, 0], "1.5": [-42, 0, 4], "3.0": [-35, 0, 0]}}
    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": loop(3.0, {
                "body": {"rotation": {"0.0": [8, 0, 0], "1.5": [10, 0, 0], "3.0": [8, 0, 0]}},
                "head": {"rotation": {"0.0": [-6, 0, -10], "1.5": [-6, 0, -16], "3.0": [-6, 0, -10]}},
                "right_arm": reach,
                "left_arm": {"rotation": {"0.0": [-30, 0, 0], "1.5": [-38, 0, -4], "3.0": [-30, 0, 0]}},
            }),
            "move.walk": loop(1.2, {
                "body": {"rotation": {"0.0": [10, 0, 0], "1.2": [10, 0, 0]}},
                "head": {"rotation": {"0.0": [-8, 0, -10], "1.2": [-8, 0, -10]}},
                "right_leg": swing(30, 1.2),
                "left_leg": swing(30, 1.2, phase=True),
                "right_arm": {"rotation": {"0.0": [-60, 0, 0], "0.6": [-45, 0, 0], "1.2": [-60, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [-45, 0, 0], "0.6": [-60, 0, 0], "1.2": [-45, 0, 0]}},
            }),
            "attack.swing": {
                "loop": False,
                "animation_length": 0.5,
                "bones": {
                    "right_arm": {"rotation": {"0.0": [-60, 0, 0], "0.15": [-120, 0, 0], "0.35": [-20, 0, 0],
                                               "0.5": [-60, 0, 0]}},
                    "left_arm": {"rotation": {"0.0": [-45, 0, 0], "0.15": [-115, 0, 0], "0.35": [-15, 0, 0],
                                              "0.5": [-45, 0, 0]}},
                },
            },
        },
    }


def npc_animations():
    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": loop(4.0, {
                "head": {"rotation": {"0.0": [0, 0, 0], "2.0": [3, 0, 0], "4.0": [0, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [0, 0, 3], "2.0": [0, 0, 5], "4.0": [0, 0, 3]}},
                "left_arm": {"rotation": {"0.0": [0, 0, -3], "2.0": [0, 0, -5], "4.0": [0, 0, -3]}},
            }),
            "move.walk": loop(1.2, {
                "right_leg": swing(25, 1.2),
                "left_leg": swing(25, 1.2, phase=True),
                "right_arm": swing(20, 1.2, phase=True),
                "left_arm": swing(20, 1.2),
            }),
            "misc.interact": {
                "loop": False,
                "animation_length": 1.0,
                "bones": {
                    "right_arm": {"rotation": {"0.0": [0, 0, 0], "0.25": [-70, 0, -15], "0.75": [-70, 0, -15],
                                               "1.0": [0, 0, 0]}},
                },
            },
        },
    }


# ---------------------------------------------------------------------------------------------
# Spirit Skiff: a pale spiritwood hull with a wisp lantern at the bow (texture 128x64).
# ---------------------------------------------------------------------------------------------

def skiff_model():
    return geometry("spirit_skiff", 128, 64, [
        bone("root", [0, 0, 0]),
        bone("hull", [0, 0, 0], "root", [
            cube([-6, 0, -11], [12, 2, 22], [0, 0]),
            cube([-7, 0, -11], [1, 5, 22], [0, 24]),
            cube([6, 0, -11], [1, 5, 22], [0, 24], mirror=True),
            cube([-6, 0, -12], [12, 4, 1], [70, 0]),
            cube([-6, 0, 11], [12, 4, 1], [70, 0]),
        ]),
        bone("post", [0, 4, -11], "root", [cube([-0.5, 4, -12], [1, 8, 1], [100, 0])]),
        bone("lantern", [0, 12, -11.5], "post", [cube([-1.5, 9, -13], [3, 3, 3], [70, 8])]),
    ], bounds=(3, 2))


def skiff_animations():
    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": loop(3.0, {
                "lantern": {
                    "position": {"0.0": [0, 0, 0], "1.5": [0, 0.6, 0], "3.0": [0, 0, 0]},
                    "rotation": {"0.0": [0, 0, 0], "3.0": [0, 360, 0]},
                },
            }),
        },
    }


def box_uv_faces(u, v, w, h, d):
    """Face rectangles of a box UV at (u, v) for a cube of size (w, h, d)."""
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h), "south": (u + d + w + d, v + d, w, h),
    }


def plank_fill(img, rect, rng, base=(206, 213, 209), seam=(151, 161, 157), stripe_every=4, along_x=True):
    x0, y0, w, h = rect
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            i = (y - y0) if along_x else (x - x0)
            if i % stripe_every == stripe_every - 1:
                c = seam
            else:
                n = rng.randint(-8, 8)
                c = tuple(max(0, min(255, ch + n)) for ch in base)
            img.putpixel((x, y), c + (255,))


def skiff_textures():
    rng = random.Random(5)
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    for face in box_uv_faces(0, 0, 12, 2, 22).values():  # floor
        plank_fill(img, face, rng, along_x=False)
    for face in box_uv_faces(0, 24, 1, 5, 22).values():  # gunwales
        plank_fill(img, face, rng, base=(216, 222, 218), stripe_every=6)
    for face in box_uv_faces(70, 0, 12, 4, 1).values():  # bow and stern
        plank_fill(img, face, rng, base=(196, 204, 200), stripe_every=5)
    for face in box_uv_faces(100, 0, 1, 8, 1).values():  # lantern post
        plank_fill(img, face, rng, base=(160, 170, 166), stripe_every=99)
    for name, (x0, y0, w, h) in box_uv_faces(70, 8, 3, 3, 3).items():  # wisp lantern
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
                img.putpixel((x, y), (120, 200, 210, 255) if edge else (180, 250, 240, 255))
                glow.putpixel((x, y), (150, 255, 230, 255) if not edge else (90, 220, 210, 255))
    # A faint Vril seam along the gunwales.
    for (x0, y0, w, h) in (box_uv_faces(0, 24, 1, 5, 22)["east"], box_uv_faces(0, 24, 1, 5, 22)["west"]):
        for x in range(x0, x0 + w):
            glow.putpixel((x, y0 + 1), (110, 230, 220, 255))
    save(img, "entity/vehicle/spirit_skiff.png")
    save(glow, "entity/vehicle/spirit_skiff_glow.png")


# ---------------------------------------------------------------------------------------------
# Recolours and icons
# ---------------------------------------------------------------------------------------------

def recolour(src, dst, hue, sat_scale=1.0, light_scale=1.0):
    img = Image.open(os.path.join(TEX, src)).convert("RGBA")
    out = Image.new("RGBA", img.size)
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            if a == 0:
                out.putpixel((x, y), (0, 0, 0, 0))
                continue
            hh, ll, ss = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            nr, ng, nb = colorsys.hls_to_rgb(hue, min(1.0, ll * light_scale), min(1.0, max(ss, 0.25) * sat_scale))
            out.putpixel((x, y), (round(nr * 255), round(ng * 255), round(nb * 255), a))
    save(out, dst)


def glide_icon():
    src = Image.open(os.path.join(TEX, "gui/sprites/glyph/effect_float.png")).convert("RGBA")
    out = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    out.paste(src, (1, 1))
    save(out, "mob_effect/glide.png")


def spirit_hide():
    """A pale, softly glowing pelt: a rounded hide shape on 16x16."""
    rng = random.Random(9)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rows = ["......####......",
            "....########....",
            "...##########...",
            "..############..",
            ".##############.",
            ".##############.",
            "..############..",
            "..############..",
            "..############..",
            ".##############.",
            ".##############.",
            "..############..",
            "...##########...",
            "....###..###....",
            "....##....##....",
            "................"]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "#":
                continue
            edge = any(
                not (0 <= x + dx < 16 and 0 <= y + dy < 16) or rows[y + dy][x + dx] != "#"
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                c = (120, 150, 140)
            else:
                n = rng.randint(-10, 10)
                c = (196 + n, 226 + n, 214 + n)
                if (x + y) % 5 == 0:
                    c = (160, 236, 218)  # spirit sheen
            img.putpixel((x, y), tuple(max(0, min(255, ch)) for ch in c) + (255,))
    save(img, "item/spirit_hide.png")


def save(img, rel):
    path = os.path.join(TEX, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def item_models():
    for name in ("spirit_deer_spawn_egg", "hollowed_spawn_egg", "spirit_hide", "spirit_skiff", "glyph_scroll"):
        write_json(os.path.join(ROOT, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": "agartha:item/" + name}})
        write_json(os.path.join(ROOT, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": "agartha:item/" + name}})


def main():
    write_json(os.path.join(GEO_MODELS, "creature", "spirit_deer.json"), deer_model())
    write_json(os.path.join(GEO_ANIMS, "creature", "spirit_deer.json"), deer_animations())
    write_json(os.path.join(GEO_MODELS, "creature", "hollowed.json"), humanoid_model("hollowed"))
    write_json(os.path.join(GEO_ANIMS, "creature", "hollowed.json"), hollowed_animations())
    write_json(os.path.join(GEO_MODELS, "npc", "humanoid.json"), humanoid_model("vael_npc"))
    write_json(os.path.join(GEO_ANIMS, "npc", "humanoid.json"), npc_animations())
    write_json(os.path.join(GEO_MODELS, "vehicle", "spirit_skiff.json"), skiff_model())
    write_json(os.path.join(GEO_ANIMS, "vehicle", "spirit_skiff.json"), skiff_animations())
    skiff_textures()
    recolour("entity/creature/spirit_deer.png", "entity/creature/vril_steed.png", hue=0.58, sat_scale=1.2,
             light_scale=0.95)
    recolour("entity/creature/spirit_deer_glow.png", "entity/creature/vril_steed_glow.png", hue=0.55,
             sat_scale=1.0)
    glide_icon()
    spirit_hide()
    item_models()


if __name__ == "__main__":
    main()
