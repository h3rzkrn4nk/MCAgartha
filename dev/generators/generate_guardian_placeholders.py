"""Guardian of the Threshold prototype: every placeholder asset the boss prototype needs.

Covers the asset side of docs/bosses-technical-implementation/Guardian of the Threshold.md
(roadmap milestone "1 Boss prototype"). Everything here is a labelled placeholder: flat colours,
basic particles, vanilla sounds and greybox arenas. Gameplay code is not part of this script.

Writes:
  assets/agartha/
    geckolib/models|animations/entity/boss/guardian_of_the_threshold.json  (three forms, core)
    geckolib/models|animations/entity/dream/dream_silhouette.json          (mirror, fire, water)
    textures/entity/boss/guardian_of_the_threshold(_glow).png
    textures/entity/dream/dream_silhouette(_glow).png, reflection_cracks.png
    textures/item/astral_core.png, items/astral_core.json, models/item/astral_core.json
    textures/gui/sprites/dream/*, textures/gui/sprites/boss_bar/guardian_*.png
    textures/misc/dream_*.png                 (screen overlays: vignette, fog, deep water)
    textures/particle/*.png, particles/*.json (astral mote, waylight, current, shard, telegraph)
    sounds.json (dream.* and entity.guardian_of_the_threshold.* on vanilla sounds), lang/en_us.json
  data/agartha/
    dimension_type/agartha_astral_real.json, dimension/agartha_astral_real.json (void, fixed time)
    structure/dream/{air,mirror,fire,water,guardian}.nbt  (greybox arenas)
    agartha/dream_arena/{air,mirror,fire,water,guardian}.json  (spawn, checkpoints, trigger volumes)

Run with a Python that has Pillow (and from this folder's parent, or anywhere):
    python dev/generators/generate_guardian_placeholders.py
"""
import collections
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_phase5_placeholders import bone, cube, geometry, box_uv_faces  # noqa: E402
from generate_phase5_structures import Template, merge_lang  # noqa: E402

RES = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources"))
ASSETS = os.path.join(RES, "assets", "agartha")
DATA = os.path.join(RES, "data", "agartha")
TEX = os.path.join(ASSETS, "textures")

WRITTEN = []


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    WRITTEN.append(os.path.relpath(path, RES))


def save(img, rel):
    path = os.path.join(TEX, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    WRITTEN.append(os.path.relpath(path, RES))


def blank(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(c, f):
    return tuple(clamp(ch * f) for ch in c[:3]) + (c[3] if len(c) > 3 else 255,)


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


# Palette: Dreaming Ocean (dimension contract) — blue-grey Vael masonry, dark prismarine, calcite,
# pale Moonglass blue, amethyst, restrained silver-white light.
STONE = (92, 108, 128)
STONE_DARK = (52, 62, 80)
CALCITE = (206, 212, 214)
MOONGLASS = (150, 196, 224)
AMETHYST = (142, 104, 196)
TIDE = (38, 86, 120)
TIDE_LIGHT = (96, 168, 196)
SILVER = (236, 244, 255)
VOID = (10, 12, 22)
VIOLET = (170, 96, 230)


# ---------------------------------------------------------------------------------------------
# Texture painting on box UVs
# ---------------------------------------------------------------------------------------------

def paint_box(img, uv, size, base, rng, noise=10, edge=0.72, top=1.12, bottom=0.8):
    """Fill every face of a box-UV cube with `base`, lit from above, with a darker outline."""
    w, h, d = size
    for name, (x0, y0, fw, fh) in box_uv_faces(uv[0], uv[1], w, h, d).items():
        light = top if name == "top" else bottom if name == "bottom" else (0.92 if name in ("east", "west") else 1.0)
        for y in range(y0, y0 + fh):
            for x in range(x0, x0 + fw):
                f = light * (1 + rng.uniform(-noise, noise) / 255 * 2.5)
                if x in (x0, x0 + fw - 1) or y in (y0, y0 + fh - 1):
                    f *= edge
                img.putpixel((x, y), shade(base, f))


def face(uv, size, name):
    return box_uv_faces(uv[0], uv[1], *size)[name]


def courses(img, rect, colour, every=4, offset=0):
    """Masonry course lines across a face."""
    x0, y0, w, h = rect
    for y in range(y0 + every - 1 + offset, y0 + h - 1, every):
        for x in range(x0 + 1, x0 + w - 1):
            img.putpixel((x, y), colour + (255,))


def rune_line(img, glow, rect, colour, rng, vertical=True):
    """A thin glowing rune channel down (or across) the middle of a face."""
    x0, y0, w, h = rect
    if vertical:
        x = x0 + w // 2
        for y in range(y0 + 1, y0 + h - 1):
            if rng.random() < 0.85:
                img.putpixel((x, y), colour + (255,))
                glow.putpixel((x, y), colour + (255,))
    else:
        y = y0 + h // 2
        for x in range(x0 + 1, x0 + w - 1):
            if rng.random() < 0.85:
                img.putpixel((x, y), colour + (255,))
                glow.putpixel((x, y), colour + (255,))


def glow_box(img, glow, uv, size, colour, rng, core=None):
    """A cube that is light: same pixels in the texture and the glow layer."""
    w, h, d = size
    for name, (x0, y0, fw, fh) in box_uv_faces(uv[0], uv[1], w, h, d).items():
        for y in range(y0, y0 + fh):
            for x in range(x0, x0 + fw):
                cx, cy = (x - x0 + 0.5) / max(1, fw), (y - y0 + 0.5) / max(1, fh)
                r = math.hypot(cx - 0.5, cy - 0.5) * 2
                c = mix(core or SILVER, colour, min(1, r)) if core else shade(colour, 1 + rng.uniform(-0.06, 0.06))
                img.putpixel((x, y), c)
                glow.putpixel((x, y), c)


# ---------------------------------------------------------------------------------------------
# Guardian of the Threshold: one model, three forms (renderer toggles form bones), exposed core
# ---------------------------------------------------------------------------------------------

G = {
    "torso": ([-8, 24, -5], [16, 20, 10], [0, 0]),
    "core": ([-3, 31, -8], [6, 6, 4], [56, 0]),
    "head": ([-5, 44, -5], [10, 10, 10], [0, 32]),
    "halo": ([-9, 56, 1], [18, 18, 0], [80, 0]),
    "arm_left": ([8, 22, -3], [5, 20, 6], [0, 56]),
    "arm_right": ([-13, 22, -3], [5, 20, 6], [24, 56]),
    "blade_left": ([9.5, 4, -1], [3, 18, 1], [48, 56]),
    "blade_right": ([-12.5, 4, -1], [3, 18, 1], [58, 56]),
    "shard": ([0, 0, 0], [6, 10, 0], [68, 56]),
    "tide": ([-10, 2, -7], [20, 22, 14], [0, 84]),
    "plinth": ([-6, 10, -4], [12, 14, 8], [72, 84]),
}


def guardian_model():
    t, c, h, ha = G["torso"], G["core"], G["head"], G["halo"]
    al, ar, bl, br, s = G["arm_left"], G["arm_right"], G["blade_left"], G["blade_right"], G["shard"]
    shards = []
    for i, (x, y, z, ry) in enumerate(((-16, 30, -2, 25), (11, 34, -2, -25), (-14, 44, 4, 40), (9, 46, 4, -40))):
        shards.append(bone(f"shard_{i}", [x + 3, y + 5, z], "form_reflection",
                           [cube([x, y, z], s[1], s[2])], rotation=[0, ry, 0]))
    return geometry("guardian_of_the_threshold", 128, 128, [
        bone("root", [0, 0, 0]),
        bone("body", [0, 24, 0], "root", [cube(*t)]),
        bone("core", [0, 34, -6], "body", [cube(*c)]),
        bone("head", [0, 44, 0], "body", [cube(*h)]),
        bone("halo", [0, 65, 1], "head", [cube(*ha)]),
        bone("arm_left", [10.5, 42, 0], "body", [cube(*al)]),
        bone("arm_right", [-10.5, 42, 0], "body", [cube(*ar)]),
        # Form bones: the renderer shows exactly one form group (and the plinth for sentinel/reflection).
        bone("form_sentinel", [0, 24, 0], "body"),
        bone("blade_left", [11, 22, 0], "arm_left", [cube(*bl)]),
        bone("blade_right", [-11, 22, 0], "arm_right", [cube(*br)]),
        bone("form_reflection", [0, 24, 0], "body"),
        *shards,
        bone("form_tide", [0, 24, 0], "root", [cube(*G["tide"], inflate=0.25)]),
        bone("plinth", [0, 24, 0], "root", [cube(*G["plinth"])]),
    ], bounds=(4, 5))


def kf(*pairs):
    return {str(round(t, 4)): v for t, v in pairs}


def anim(length, bones, loop=False, hold=False):
    a = {"animation_length": length, "bones": bones}
    if loop:
        a["loop"] = True
    elif hold:
        a["loop"] = "hold_on_last_frame"
    return a


def guardian_animations():
    """Named for the controller: wind-up / active / recovery are separate clips so telegraphs
    can be timed from balance data (the server owns the timing; clients only play them)."""
    bob = {"position": kf((0, [0, 0, 0]), (2, [0, 1.5, 0]), (4, [0, 0, 0]))}
    halo_spin = {"rotation": kf((0, [0, 0, 0]), (4, [0, 0, 360]))}
    shard_orbit = {f"shard_{i}": {"position": kf((0, [0, 0, 0]), (2, [0, 1 if i % 2 else -1, 0]), (4, [0, 0, 0]))}
                   for i in range(4)}
    core_pulse = {"scale": kf((0, [1, 1, 1]), (0.5, [1.15, 1.15, 1.15]), (1, [1, 1, 1]))}
    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": anim(4.0, {"root": bob, "halo": halo_spin, "core": {"scale": kf((0, [1, 1, 1]), (2, [1.06, 1.06, 1.06]), (4, [1, 1, 1]))},
                                    "arm_left": {"rotation": kf((0, [0, 0, -4]), (2, [0, 0, -8]), (4, [0, 0, -4]))},
                                    "arm_right": {"rotation": kf((0, [0, 0, 4]), (2, [0, 0, 8]), (4, [0, 0, 4]))},
                                    **shard_orbit}, loop=True),
            "move.drift": anim(2.0, {"root": {"position": kf((0, [0, 0, 0]), (1, [0, 1, 0]), (2, [0, 0, 0]))},
                                     "body": {"rotation": kf((0, [8, 0, 0]), (2, [8, 0, 0]))}, "halo": halo_spin}, loop=True),
            # Sentinel: close-range sweep. Wind-up raises the blades (the readable tell).
            "attack.sentinel_windup": anim(0.8, {
                "arm_left": {"rotation": kf((0, [0, 0, 0]), (0.8, [-150, 0, -20]))},
                "arm_right": {"rotation": kf((0, [0, 0, 0]), (0.8, [-150, 0, 20]))},
                "body": {"rotation": kf((0, [0, 0, 0]), (0.8, [-10, 0, 0]))}}, hold=True),
            "attack.sentinel_strike": anim(0.3, {
                "arm_left": {"rotation": kf((0, [-150, 0, -20]), (0.3, [20, 0, -10]))},
                "arm_right": {"rotation": kf((0, [-150, 0, 20]), (0.3, [20, 0, 10]))},
                "body": {"rotation": kf((0, [-10, 0, 0]), (0.3, [15, 0, 0]))}}, hold=True),
            "attack.sentinel_recover": anim(0.6, {
                "arm_left": {"rotation": kf((0, [20, 0, -10]), (0.6, [0, 0, 0]))},
                "arm_right": {"rotation": kf((0, [20, 0, 10]), (0.6, [0, 0, 0]))},
                "body": {"rotation": kf((0, [15, 0, 0]), (0.6, [0, 0, 0]))}}),
            # Reflection: ranged. Shards fan out, then fire.
            "attack.reflection_windup": anim(1.0, {
                **{f"shard_{i}": {"position": kf((0, [0, 0, 0]), (1.0, [(-4 if i % 2 == 0 else 4), 2, -4])),
                                  "rotation": kf((0, [0, 0, 0]), (1.0, [0, 0, 90]))} for i in range(4)},
                "arm_left": {"rotation": kf((0, [0, 0, 0]), (1.0, [-80, 0, -30]))},
                "arm_right": {"rotation": kf((0, [0, 0, 0]), (1.0, [-80, 0, 30]))}}, hold=True),
            "attack.reflection_cast": anim(0.4, {
                **{f"shard_{i}": {"position": kf((0, [(-4 if i % 2 == 0 else 4), 2, -4]), (0.2, [0, 0, -14]), (0.4, [0, 0, 0])),
                                  "scale": kf((0, [1, 1, 1]), (0.2, [0.2, 0.2, 0.2]), (0.4, [1, 1, 1]))} for i in range(4)},
                "arm_left": {"rotation": kf((0, [-80, 0, -30]), (0.4, [0, 0, 0]))},
                "arm_right": {"rotation": kf((0, [-80, 0, 30]), (0.4, [0, 0, 0]))}}),
            # Tide: the water form rears up, then collapses over a wide area.
            "attack.tide_windup": anim(1.2, {
                "form_tide": {"scale": kf((0, [1, 1, 1]), (1.2, [0.8, 1.5, 0.8]))},
                "body": {"position": kf((0, [0, 0, 0]), (1.2, [0, 8, 0]))}}, hold=True),
            "attack.tide_collapse": anim(0.5, {
                "form_tide": {"scale": kf((0, [0.8, 1.5, 0.8]), (0.25, [2.2, 0.3, 2.2]), (0.5, [1, 1, 1]))},
                "body": {"position": kf((0, [0, 8, 0]), (0.25, [0, -2, 0]), (0.5, [0, 0, 0]))}}),
            "misc.form_shift": anim(1.0, {
                "body": {"rotation": kf((0, [0, 0, 0]), (1.0, [0, 360, 0])),
                         "scale": kf((0, [1, 1, 1]), (0.5, [0.7, 1.2, 0.7]), (1.0, [1, 1, 1]))},
                "halo": {"scale": kf((0, [1, 1, 1]), (0.5, [1.6, 1.6, 1.6]), (1.0, [1, 1, 1]))}}),
            # Collapsing threshold: the core pushes out of the chest and pulses (hit window).
            "misc.core_exposed": anim(1.0, {"core": {"position": kf((0, [0, 0, -3]), (1.0, [0, 0, -3])), **core_pulse},
                                            "arm_left": {"rotation": kf((0, [0, 0, -60]), (1.0, [0, 0, -60]))},
                                            "arm_right": {"rotation": kf((0, [0, 0, 60]), (1.0, [0, 0, 60]))},
                                            "head": {"rotation": kf((0, [-25, 0, 0]), (1.0, [-25, 0, 0]))}}, loop=True),
            "misc.phase_transition": anim(1.5, {
                "root": {"position": kf((0, [0, 0, 0]), (0.75, [0, 6, 0]), (1.5, [0, 0, 0]))},
                "halo": {"rotation": kf((0, [0, 0, 0]), (1.5, [0, 0, 720])),
                         "scale": kf((0, [1, 1, 1]), (0.75, [2, 2, 2]), (1.5, [1, 1, 1]))},
                "arm_left": {"rotation": kf((0, [0, 0, 0]), (0.75, [0, 0, -120]), (1.5, [0, 0, 0]))},
                "arm_right": {"rotation": kf((0, [0, 0, 0]), (0.75, [0, 0, 120]), (1.5, [0, 0, 0]))}}),
            "misc.hurt": anim(0.3, {"body": {"rotation": kf((0, [0, 0, 0]), (0.1, [-8, 0, 0]), (0.3, [0, 0, 0]))}}),
            "misc.defeat": anim(2.5, {
                "root": {"position": kf((0, [0, 0, 0]), (2.5, [0, -12, 0]))},
                "body": {"rotation": kf((0, [0, 0, 0]), (2.5, [20, 0, 0]))},
                "halo": {"scale": kf((0, [1, 1, 1]), (1.5, [0, 0, 0]))},
                "core": {"scale": kf((0, [1, 1, 1]), (1.0, [1.6, 1.6, 1.6]), (2.5, [0, 0, 0]))},
                "head": {"rotation": kf((0, [0, 0, 0]), (2.5, [40, 0, 0]))}}, hold=True),
        },
    }


def guardian_textures():
    rng = random.Random(17)
    img, glow = blank(128, 128), blank(128, 128)
    t, c, h, ha = G["torso"], G["core"], G["head"], G["halo"]
    # Torso: blue-grey Vael masonry, calcite trim, a Moonglass rune channel to the core.
    paint_box(img, t[2], t[1], STONE, rng)
    for n in ("north", "south", "east", "west"):
        courses(img, face(t[2], t[1], n), STONE_DARK, every=5)
    rune_line(img, glow, face(t[2], t[1], "north"), MOONGLASS, rng)
    rune_line(img, glow, face(t[2], t[1], "south"), MOONGLASS, rng)
    x0, y0, w, _ = face(t[2], t[1], "north")
    for x in range(x0, x0 + w):  # calcite collar
        img.putpixel((x, y0), CALCITE + (255,))
        img.putpixel((x, y0 + 1), shade(CALCITE, 0.85))
    # Core: silver-white heart (the hit target in the final phase).
    glow_box(img, glow, c[2], c[1], MOONGLASS, rng, core=SILVER)
    # Head: calcite mask, two Moonglass eyes and an amethyst brow.
    paint_box(img, h[2], h[1], CALCITE, rng, noise=8)
    fx, fy, fw, fh = face(h[2], h[1], "north")
    for ex in (fx + 2, fx + fw - 4):
        for dx in range(2):
            for dy in range(2):
                img.putpixel((ex + dx, fy + 4 + dy), MOONGLASS + (255,))
                glow.putpixel((ex + dx, fy + 4 + dy), SILVER + (255,))
    for x in range(fx + 1, fx + fw - 1):
        img.putpixel((x, fy + 2), AMETHYST + (255,))
    for x in range(fx + 3, fx + fw - 3):  # mouth slit
        img.putpixel((x, fy + 7), STONE_DARK + (255,))
    # Halo: a thin broken ring of light on a zero-depth plane (north and south faces).
    for n in ("north", "south"):
        x0, y0, w, hh = face(ha[2], ha[1], n)
        cx, cy, r = x0 + w / 2 - 0.5, y0 + hh / 2 - 0.5, w / 2 - 1
        for y in range(y0, y0 + hh):
            for x in range(x0, x0 + w):
                dist = math.hypot(x - cx, y - cy)
                ang = math.degrees(math.atan2(y - cy, x - cx)) % 360
                if abs(dist - r) < 0.9 and not (80 < ang < 100):  # gap at the bottom
                    col = mix(MOONGLASS, SILVER, 0.5)
                    img.putpixel((x, y), col)
                    glow.putpixel((x, y), col)
    # Arms: masonry with calcite bracers.
    for key in ("arm_left", "arm_right"):
        o, s, uv = G[key]
        paint_box(img, uv, s, STONE, rng)
        for n in ("north", "south", "east", "west"):
            x0, y0, w, hh = face(uv, s, n)
            courses(img, (x0, y0, w, hh), STONE_DARK, every=5, offset=1)
            for x in range(x0, x0 + w):
                for y in (y0 + hh - 4, y0 + hh - 3):
                    img.putpixel((x, y), CALCITE + (255,))
    # Sentinel blades: pale stone edges with an amethyst core line.
    for key in ("blade_left", "blade_right"):
        o, s, uv = G[key]
        paint_box(img, uv, s, CALCITE, rng, noise=6)
        for n in ("north", "south"):
            rune_line(img, glow, face(uv, s, n), AMETHYST, rng)
    # Reflection shards: dark mirror glass with violet cracks (both faces).
    o, s, uv = G["shard"]
    for n in ("north", "south"):
        x0, y0, w, hh = face(uv, s, n)
        for y in range(y0, y0 + hh):
            for x in range(x0, x0 + w):
                img.putpixel((x, y), mix(VOID, MOONGLASS, 0.15 + 0.25 * (y - y0) / hh))
        cx = x0 + rng.randrange(1, w - 1)
        for y in range(y0, y0 + hh):
            cx = max(x0, min(x0 + w - 1, cx + rng.choice((-1, 0, 0, 1))))
            img.putpixel((cx, y), VIOLET + (255,))
            glow.putpixel((cx, y), VIOLET + (255,))
    # Tide form: deep water body with foam streaks.
    o, s, uv = G["tide"]
    paint_box(img, uv, s, TIDE, rng, noise=14, edge=0.85)
    for n in ("north", "south", "east", "west"):
        x0, y0, w, hh = face(uv, s, n)
        for i in range(w * 2):
            x = x0 + rng.randrange(w)
            y = y0 + rng.randrange(hh)
            for k in range(rng.randrange(2, 5)):
                if y + k < y0 + hh:
                    img.putpixel((x, y + k), TIDE_LIGHT + (255,))
        for x in range(x0, x0 + w):  # foam crest
            img.putpixel((x, y0), SILVER + (255,))
            glow.putpixel((x, y0), shade(TIDE_LIGHT, 0.8))
    # Plinth: dark prismarine-like stone the sentinel and reflection forms float above.
    o, s, uv = G["plinth"]
    paint_box(img, uv, s, (44, 84, 86), rng, noise=12)
    for n in ("north", "south", "east", "west"):
        courses(img, face(uv, s, n), (28, 56, 60), every=4)
    save(img, "entity/boss/guardian_of_the_threshold.png")
    save(glow, "entity/boss/guardian_of_the_threshold_glow.png")


# ---------------------------------------------------------------------------------------------
# Dream silhouette: the monster behind the mirror, the shapes in the deep, the closing trees
# ---------------------------------------------------------------------------------------------

S = {
    "body": ([-4, 14, -2], [8, 20, 4], [0, 0]),
    "head": ([-4, 34, -4], [8, 8, 8], [0, 24]),
    "arm_left": ([4, 10, -1], [3, 24, 2], [32, 0]),
    "arm_right": ([-7, 10, -1], [3, 24, 2], [44, 0]),
    "tail": ([-3, 0, -1], [6, 14, 2], [32, 28]),
}


def silhouette_model():
    b, h, al, ar, tl = (S[k] for k in ("body", "head", "arm_left", "arm_right", "tail"))
    return geometry("dream_silhouette", 64, 64, [
        bone("root", [0, 0, 0]),
        bone("body", [0, 14, 0], "root", [cube(*b)]),
        bone("head", [0, 34, 0], "body", [cube(*h)]),
        bone("arm_left", [5.5, 34, 0], "body", [cube(*al)]),
        bone("arm_right", [-5.5, 34, 0], "body", [cube(*ar)]),
        bone("tail", [0, 14, 0], "root", [cube(*tl)]),
    ], bounds=(2, 3))


def silhouette_animations():
    return {
        "format_version": "1.8.0",
        "animations": {
            "misc.idle": anim(5.0, {
                "body": {"rotation": kf((0, [0, 0, -3]), (2.5, [0, 0, 3]), (5, [0, 0, -3]))},
                "tail": {"rotation": kf((0, [0, 0, 6]), (2.5, [0, 0, -6]), (5, [0, 0, 6]))},
                "arm_left": {"rotation": kf((0, [0, 0, -5]), (2.5, [0, 0, -12]), (5, [0, 0, -5]))},
                "arm_right": {"rotation": kf((0, [0, 0, 5]), (2.5, [0, 0, 12]), (5, [0, 0, 5]))}}, loop=True),
            "move.drift": anim(3.0, {
                "root": {"position": kf((0, [0, 0, 0]), (1.5, [0, 1.5, 0]), (3, [0, 0, 0]))},
                "body": {"rotation": kf((0, [12, 0, 0]), (3, [12, 0, 0]))},
                "tail": {"rotation": kf((0, [20, 0, 0]), (1.5, [35, 0, 0]), (3, [20, 0, 0]))}}, loop=True),
            # Mirror failure: the monster reaches the player (a failure animation, not an attack).
            "misc.lunge": anim(0.6, {
                "root": {"position": kf((0, [0, 0, 0]), (0.6, [0, 0, -24]))},
                "body": {"rotation": kf((0, [0, 0, 0]), (0.6, [35, 0, 0]))},
                "arm_left": {"rotation": kf((0, [0, 0, 0]), (0.6, [-140, 0, -20]))},
                "arm_right": {"rotation": kf((0, [0, 0, 0]), (0.6, [-140, 0, 20]))}}, hold=True),
            # Water gaze exposure: the shapes in the deep rush closer.
            "misc.rush": anim(1.0, {
                "root": {"position": kf((0, [0, 0, 0]), (1.0, [0, 6, -10]))},
                "body": {"rotation": kf((0, [0, 0, 0]), (1.0, [-30, 0, 0]))}}, hold=True),
            "misc.fade": anim(1.0, {"root": {"scale": kf((0, [1, 1, 1]), (1.0, [0.6, 1.4, 0.6]))}}, hold=True),
        },
    }


def silhouette_textures():
    rng = random.Random(23)
    img, glow = blank(64, 64), blank(64, 64)
    for key, (o, s, uv) in S.items():
        paint_box(img, uv, s, (16, 14, 26), rng, noise=6, edge=1.6, top=1.0, bottom=1.0)
        for name, (x0, y0, w, h) in box_uv_faces(uv[0], uv[1], *s).items():  # faint violet rim
            if name in ("top", "bottom"):
                continue
            for y in range(y0, y0 + h):
                for x in (x0, x0 + w - 1):
                    img.putpixel((x, y), (52, 30, 78, 255))
        if key == "tail":  # dissolve toward the bottom
            for name, (x0, y0, w, h) in box_uv_faces(uv[0], uv[1], *s).items():
                for y in range(y0, y0 + h):
                    for x in range(x0, x0 + w):
                        if rng.random() < (y - y0) / max(1, h) * 0.8:
                            img.putpixel((x, y), (0, 0, 0, 0))
    fx, fy, fw, fh = face(S["head"][2], S["head"][1], "north")
    for ex in (fx + 1, fx + fw - 3):  # pale, slightly uneven eyes
        for dx in range(2):
            img.putpixel((ex + dx, fy + 3), SILVER + (255,))
            glow.putpixel((ex + dx, fy + 3), (220, 200, 255, 255))
    save(img, "entity/dream/dream_silhouette.png")
    save(glow, "entity/dream/dream_silhouette_glow.png")


def reflection_cracks():
    """Overlay drawn over the delayed player reflection (64 x 64, any skin layout): violet cracks."""
    rng = random.Random(31)
    img = blank(64, 64)
    for _ in range(14):
        x, y = rng.randrange(64), rng.randrange(64)
        for _ in range(rng.randrange(6, 16)):
            img.putpixel((x % 64, y % 64), VIOLET + (230,))
            if rng.random() < 0.3:
                img.putpixel(((x + 1) % 64, y % 64), (110, 60, 160, 160))
            x += rng.choice((-1, 0, 1))
            y += rng.choice((0, 1, 1))
    save(img, "entity/dream/reflection_cracks.png")


# ---------------------------------------------------------------------------------------------
# Astral Core (reward item)
# ---------------------------------------------------------------------------------------------

def astral_core():
    img = blank(16, 16)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= 5.6:
                t = d / 5.6
                c = mix(SILVER, MOONGLASS, t)
                if x + y < 12 and d > 3.5:
                    c = shade(c, 1.05)
                if x + y > 19:
                    c = mix(c, AMETHYST, 0.45)
                img.putpixel((x, y), c)
            elif d <= 6.6:
                img.putpixel((x, y), (40, 52, 84, 255))
    for (x, y) in ((7, 2), (8, 2), (2, 7), (2, 8), (13, 7), (13, 8), (7, 13), (8, 13)):
        img.putpixel((x, y), (40, 52, 84, 255))
    # A four-point star in the heart.
    for k in range(-3, 4):
        img.putpixel((7 + k, 7), SILVER + (255,))
        img.putpixel((7, 7 + k), SILVER + (255,))
    img.putpixel((5, 4), (255, 255, 255, 255))
    save(img, "item/astral_core.png")
    write_json(os.path.join(ASSETS, "items", "astral_core.json"),
               {"model": {"type": "minecraft:model", "model": "agartha:item/astral_core"}})
    write_json(os.path.join(ASSETS, "models", "item", "astral_core.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "agartha:item/astral_core"}})


# ---------------------------------------------------------------------------------------------
# GUI: dream panel, faction cards, trial icons, HUD meters, boss bar
# ---------------------------------------------------------------------------------------------

def nine_slice(rel, w, h, border):
    write_json(os.path.join(TEX, rel + ".mcmeta"),
               {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}})


def panel(w, h, fill, frame, inner, rng):
    img = blank(w, h)
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            if edge == 0:
                c = shade(frame, 0.55)
            elif edge == 1:
                c = frame + (255,)
            elif edge == 2:
                c = shade(frame, 0.75)
            elif edge == 3:
                c = inner + (255,)
            else:
                t = y / h
                c = shade(mix(fill, shade(fill, 0.7)[:3], t), 1 + rng.uniform(-0.03, 0.03))
            img.putpixel((x, y), c)
    for (x, y) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        img.putpixel((x, y), (0, 0, 0, 0))
    # Small star studs in the corners of the frame.
    for (x, y) in ((5, 5), (w - 6, 5), (5, h - 6), (w - 6, h - 6)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            img.putpixel((x + dx, y + dy), SILVER + (255,) if (dx, dy) == (0, 0) else MOONGLASS + (255,))
    return img


def meter(w, h, colour, background):
    bg, fg = blank(w, h), blank(w, h)
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            bg.putpixel((x, y), (20, 22, 34, 255) if edge == 0 else background + (255,))
            if edge >= 1:
                t = (y - 1) / max(1, h - 3)
                fg.putpixel((x, y), mix(shade(colour, 1.25)[:3], shade(colour, 0.75)[:3], t))
    return bg, fg


def icon(draw_fn, size=16):
    img = blank(size, size)
    draw_fn(img, ImageDraw.Draw(img))
    return img


def trial_icons():
    def air(img, d):  # three stepping platforms rising over the void
        for i, (x, y) in enumerate(((1, 12), (6, 9), (11, 6))):
            d.rectangle([x, y, x + 3, y + 1], fill=CALCITE + (255,))
            d.line([x, y + 2, x + 3, y + 2], fill=STONE + (255,))
        d.line([2, 4, 6, 4], fill=MOONGLASS + (255,))
        d.line([4, 2, 9, 2], fill=MOONGLASS + (200,))
        d.rectangle([12, 1, 14, 5], outline=SILVER + (255,))

    def mirror(img, d):  # tall dark mirror with a violet crack
        d.rectangle([4, 1, 11, 14], fill=(20, 22, 40, 255), outline=CALCITE + (255,))
        d.line([8, 2, 7, 6], fill=VIOLET + (255,))
        d.line([7, 6, 9, 10], fill=VIOLET + (255,))
        d.line([9, 10, 8, 13], fill=VIOLET + (255,))
        d.point([6, 4], fill=SILVER + (255,))

    def fire(img, d):  # volcano with a blue light
        d.polygon([(1, 14), (6, 5), (9, 5), (14, 14)], fill=(70, 46, 46, 255))
        d.line([6, 5, 9, 5], fill=(240, 120, 40, 255))
        d.polygon([(6, 5), (7, 1), (8, 3), (9, 5)], fill=(255, 160, 60, 255))
        d.point([12, 3], fill=MOONGLASS + (255,))
        d.line([3, 14, 12, 14], fill=CALCITE + (255,))

    def water(img, d):  # wave line over the deep with a silver light
        d.rectangle([1, 7, 14, 14], fill=TIDE + (255,))
        for x in range(1, 15):
            y = 7 + int(round(math.sin(x / 2.0)))
            d.point([x, y], fill=TIDE_LIGHT + (255,))
        d.ellipse([10, 1, 13, 4], fill=SILVER + (255,))
        d.point([5, 11], fill=(16, 14, 26, 255))
        d.point([6, 11], fill=(16, 14, 26, 255))

    def guardian(img, d):  # the core in its halo
        d.ellipse([2, 2, 13, 13], outline=MOONGLASS + (255,))
        d.ellipse([5, 5, 10, 10], fill=SILVER + (255,))
        d.point([7, 1], fill=(0, 0, 0, 0))
        d.point([8, 1], fill=(0, 0, 0, 0))

    def locked(img, d):
        d.ellipse([3, 3, 12, 12], outline=(80, 86, 104, 255))
        d.line([5, 10, 10, 5], fill=(80, 86, 104, 255))

    def passed(img, d):  # small check badge, drawn in a corner over a trial icon
        d.line([9, 12, 11, 14], fill=(120, 230, 150, 255), width=2)
        d.line([11, 14, 15, 9], fill=(120, 230, 150, 255), width=2)

    for name, fn in (("air", air), ("mirror", mirror), ("fire", fire), ("water", water),
                     ("guardian", guardian), ("locked", locked), ("passed", passed)):
        save(icon(fn), f"gui/sprites/dream/trial_{name}.png")


def gui_sprites():
    rng = random.Random(41)
    save(panel(48, 48, (22, 28, 52), (120, 140, 176), (40, 48, 82), rng), "gui/sprites/dream/panel.png")
    nine_slice("gui/sprites/dream/panel.png", 48, 48, 10)
    save(panel(32, 40, (30, 36, 60), (96, 110, 140), (44, 52, 84), rng), "gui/sprites/dream/faction_card.png")
    nine_slice("gui/sprites/dream/faction_card.png", 32, 40, 7)
    save(panel(32, 40, (40, 50, 86), (210, 224, 246), (70, 84, 130), rng), "gui/sprites/dream/faction_card_selected.png")
    nine_slice("gui/sprites/dream/faction_card_selected.png", 32, 40, 7)
    save(panel(32, 40, (22, 24, 34), (60, 64, 76), (30, 32, 44), rng), "gui/sprites/dream/faction_card_disabled.png")
    nine_slice("gui/sprites/dream/faction_card_disabled.png", 32, 40, 7)
    # Divider under titles.
    div = blank(96, 5)
    for x in range(96):
        t = 1 - abs(x - 47.5) / 48
        div.putpixel((x, 2), mix((40, 48, 82), SILVER, t))
    for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        div.putpixel((47 + dx, 2 + dy), MOONGLASS + (255,))
    save(div, "gui/sprites/dream/divider.png")
    trial_icons()
    # HUD meters, sized like the Vril meter (81 x 9) so they stack under it.
    bg, fg = meter(81, 9, (196, 214, 240), (34, 38, 56))
    save(bg, "gui/sprites/dream/trial_progress_background.png")
    save(fg, "gui/sprites/dream/trial_progress_progress.png")
    bg, fg = meter(81, 9, (124, 76, 190), (30, 26, 44))
    save(bg, "gui/sprites/dream/gaze_meter_background.png")
    save(fg, "gui/sprites/dream/gaze_meter_progress.png")
    bg, fg = meter(81, 9, (226, 120, 70), (40, 28, 30))
    save(bg, "gui/sprites/dream/deadline_meter_background.png")
    save(fg, "gui/sprites/dream/deadline_meter_progress.png")

    def eye(img, d):  # gaze icon, 9 x 9
        d.ellipse([0, 2, 8, 6], outline=(170, 140, 220, 255))
        d.point([4, 4], fill=SILVER + (255,))

    def hourglass(img, d):  # deadline / closing return route
        d.line([1, 0, 7, 0], fill=CALCITE + (255,))
        d.line([1, 8, 7, 8], fill=CALCITE + (255,))
        d.polygon([(2, 1), (6, 1), (4, 4)], fill=(226, 120, 70, 255))
        d.polygon([(4, 4), (2, 7), (6, 7)], fill=(120, 80, 60, 255))

    def wake(img, d):  # a closed eye: woke up
        d.arc([0, 1, 8, 7], 0, 180, fill=SILVER + (255,))

    save(icon(eye, 9), "gui/sprites/dream/gaze_icon.png")
    save(icon(hourglass, 9), "gui/sprites/dream/deadline_icon.png")
    save(icon(wake, 9), "gui/sprites/dream/wake_icon.png")
    # Boss bar (182 x 5, like the existing boss bars).
    bg, fg = blank(182, 5), blank(182, 5)
    for y in range(5):
        for x in range(182):
            edge = y in (0, 4) or x in (0, 181)
            bg.putpixel((x, y), (16, 20, 36, 255) if edge else (40, 48, 82, 255))
            if not edge:
                star = (x * 7 + y * 3) % 23 == 0
                fg.putpixel((x, y), SILVER + (255,) if star else mix(MOONGLASS, (90, 130, 200), (y - 1) / 2))
            else:
                fg.putpixel((x, y), (60, 80, 130, 255))
    save(bg, "gui/sprites/boss_bar/guardian_background.png")
    save(fg, "gui/sprites/boss_bar/guardian_progress.png")


# ---------------------------------------------------------------------------------------------
# Screen overlays (256 x 256, like misc/corruption_overlay_*)
# ---------------------------------------------------------------------------------------------

def vignette(colour, inner, outer, seed, wisps=0):
    rng = random.Random(seed)
    img = blank(256, 256)
    blobs = [(rng.uniform(0, 256), rng.uniform(0, 256), rng.uniform(20, 60)) for _ in range(wisps)]
    for y in range(256):
        for x in range(256):
            d = math.hypot((x - 127.5) / 128, (y - 127.5) / 128)
            a = max(0.0, min(1.0, (d - inner) / (outer - inner)))
            for bx, by, br in blobs:
                a = max(a, 0.35 * max(0.0, 1 - math.hypot(x - bx, y - by) / br) * min(1.0, d * 1.4))
            a = a ** 1.6
            img.putpixel((x, y), colour + (clamp(a * 255),))
    return img


def overlays():
    save(vignette((10, 14, 30), 0.55, 1.35, 1), "misc/dream_vignette.png")          # entry, intros, wake
    save(vignette((180, 186, 200), 0.35, 1.25, 2, wisps=10), "misc/dream_fog.png")  # mirror corridor fog
    save(vignette((6, 18, 30), 0.15, 1.05, 3, wisps=8), "misc/dream_deep_water.png")  # water gaze exposure


# ---------------------------------------------------------------------------------------------
# Particles
# ---------------------------------------------------------------------------------------------

def particle_frames(name, size, frames, draw):
    for i in range(frames):
        img = blank(size, size)
        draw(img, ImageDraw.Draw(img), i, frames)
        save(img, f"particle/{name}_{i}.png")
    write_json(os.path.join(ASSETS, "particles", name + ".json"),
               {"textures": [f"agartha:{name}_{i}" for i in range(frames)]})


def particles():
    def mote(img, d, i, n):  # astral mote: silver-blue star, shrinking
        r = 3 - i
        c = mix(SILVER, MOONGLASS, i / n)
        d.point([4, 4], fill=c)
        for k in range(1, max(1, r) + 1):
            a = clamp(255 * (1 - k / (r + 1)))
            for p in ((4 + k, 4), (4 - k, 4), (4, 4 + k), (4, 4 - k)):
                d.point(p, fill=c[:3] + (a,))

    def waylight(img, d, i, n):  # blue route light (Fire trial), pulsing
        r = [1.5, 2.5, 3.0, 2.0][i]
        for y in range(8):
            for x in range(8):
                dist = math.hypot(x - 3.5, y - 3.5)
                if dist <= r:
                    img.putpixel((x, y), mix(SILVER, (90, 150, 255), dist / max(r, 0.1))[:3] + (clamp(255 * (1 - dist / (r + 0.6))),))

    def current(img, d, i, n):  # water/air current streak
        length = [3, 5, 6, 4][i]
        for x in range(length):
            a = clamp(255 * (1 - x / length))
            d.point([1 + x, 4], fill=TIDE_LIGHT + (a,))
            if x % 2 == 0:
                d.point([1 + x, 3], fill=SILVER + (a // 2,))

    def shard(img, d, i, n):  # mirror shard, tumbling
        pts = [[(3, 1), (5, 3), (4, 6), (2, 4)], [(2, 2), (6, 3), (5, 5), (1, 5)],
               [(4, 1), (6, 5), (3, 6), (2, 3)], [(1, 3), (5, 1), (6, 4), (3, 6)]][i]
        d.polygon(pts, fill=(36, 30, 60, 230), outline=VIOLET + (255,))

    def telegraph(img, d, i, n):  # attack telegraph ring, 16 x 16, closing in
        r = 7 - i * 1.5
        for y in range(16):
            for x in range(16):
                dist = math.hypot(x - 7.5, y - 7.5)
                if abs(dist - r) < 0.8:
                    img.putpixel((x, y), (255, 170, 90, 230))
                elif dist < r - 0.8:
                    img.putpixel((x, y), (255, 120, 60, 40))

    particle_frames("astral_mote", 8, 4, mote)
    particle_frames("dream_waylight", 8, 4, waylight)
    particle_frames("dream_current", 8, 4, current)
    particle_frames("mirror_shard", 8, 4, shard)
    particle_frames("guardian_telegraph", 16, 4, telegraph)


# ---------------------------------------------------------------------------------------------
# Sounds (vanilla placeholders; every name checked against SoundEvents)
# ---------------------------------------------------------------------------------------------

SOUNDS = {
    # Dream flow
    "dream.offer": ("minecraft:block.amethyst_block.resonate", 0.8, 0.7),
    "dream.enter": ("minecraft:block.portal.trigger", 0.35, 1.6),
    "dream.wake": ("minecraft:block.beacon.deactivate", 0.7, 0.8),
    "dream.intro.assemble": ("minecraft:block.respawn_anchor.charge", 0.7, 1.3),
    "dream.intro.seal": ("minecraft:block.end_portal_frame.fill", 1.0, 0.6),
    "dream.trial.pass": ("minecraft:block.beacon.power_select", 0.9, 1.2),
    "dream.trial.fail": ("minecraft:entity.elder_guardian.curse", 0.6, 0.8),
    # Air
    "dream.air.wind": ("minecraft:item.elytra.flying", 0.3, 1.4),
    "dream.air.platform_warn": ("minecraft:block.amethyst_block.step", 1.0, 0.6),
    "dream.air.platform_crumble": ("minecraft:block.pointed_dripstone.break", 1.0, 0.7),
    # Mirror
    "dream.mirror.crack": ("minecraft:block.glass.break", 0.6, 0.5),
    "dream.mirror.footsteps": ("minecraft:block.sculk.step", 0.7, 0.7),
    "dream.mirror.lunge": ("minecraft:entity.warden.roar", 0.6, 1.2),
    # Fire
    "dream.fire.roar": ("minecraft:block.fire.ambient", 1.0, 0.6),
    "dream.fire.close": ("minecraft:block.lava.extinguish", 0.8, 0.5),
    "dream.fire.trees_close": ("minecraft:block.wood.break", 0.8, 0.5),
    # Water
    "dream.water.wall": ("minecraft:entity.player.splash.high_speed", 1.0, 0.5),
    "dream.water.current": ("minecraft:block.bubble_column.whirlpool_inside", 0.8, 0.7),
    "dream.water.deep": ("minecraft:ambient.cave", 0.6, 0.6),
    # Guardian
    "entity.guardian_of_the_threshold.ambient": ("minecraft:entity.elder_guardian.ambient", 1.0, 0.6),
    "entity.guardian_of_the_threshold.hurt": ("minecraft:entity.iron_golem.hurt", 1.0, 0.7),
    "entity.guardian_of_the_threshold.death": ("minecraft:entity.elder_guardian.death", 1.0, 0.6),
    "entity.guardian_of_the_threshold.form_shift": ("minecraft:block.respawn_anchor.set_spawn", 1.0, 0.8),
    "entity.guardian_of_the_threshold.telegraph": ("minecraft:block.bell.resonate", 0.8, 1.4),
    "entity.guardian_of_the_threshold.sentinel_strike": ("minecraft:entity.iron_golem.attack", 1.0, 0.8),
    "entity.guardian_of_the_threshold.reflection_cast": ("minecraft:entity.illusioner.cast_spell", 1.0, 0.8),
    "entity.guardian_of_the_threshold.tide_collapse": ("minecraft:entity.player.splash.high_speed", 1.0, 0.4),
    "entity.guardian_of_the_threshold.current_reverse": ("minecraft:block.bubble_column.upwards_inside", 1.0, 0.6),
    "entity.guardian_of_the_threshold.core_exposed": ("minecraft:block.beacon.ambient", 1.0, 1.4),
    "entity.guardian_of_the_threshold.phase": ("minecraft:block.end_portal.spawn", 0.4, 1.2),
    "entity.guardian_of_the_threshold.contract": ("minecraft:block.respawn_anchor.deplete", 1.0, 0.6),
    "dream.guardian.victory": ("minecraft:ui.toast.challenge_complete", 0.8, 1.0),
}

SUBTITLES = {
    "dream.offer": "A dream calls",
    "dream.enter": "Drifting off",
    "dream.wake": "Waking",
    "dream.intro.assemble": "The dream takes shape",
    "dream.intro.seal": "The way back closes",
    "dream.trial.pass": "Trial passed",
    "dream.trial.fail": "The dream breaks",
    "dream.air.wind": "Wind gusts",
    "dream.air.platform_warn": "Platform trembles",
    "dream.air.platform_crumble": "Platform crumbles",
    "dream.mirror.crack": "Mirror cracks",
    "dream.mirror.footsteps": "False footsteps",
    "dream.mirror.lunge": "Something lunges",
    "dream.fire.roar": "Dream-fire roars",
    "dream.fire.close": "Fire closes in",
    "dream.fire.trees_close": "Trees close around you",
    "dream.water.wall": "Water rises",
    "dream.water.current": "Current pulls",
    "dream.water.deep": "Something moves below",
    "entity.guardian_of_the_threshold.ambient": "Guardian hums",
    "entity.guardian_of_the_threshold.hurt": "Guardian hurts",
    "entity.guardian_of_the_threshold.death": "Guardian fades",
    "entity.guardian_of_the_threshold.form_shift": "Guardian changes form",
    "entity.guardian_of_the_threshold.telegraph": "Guardian prepares an attack",
    "entity.guardian_of_the_threshold.sentinel_strike": "Guardian strikes",
    "entity.guardian_of_the_threshold.reflection_cast": "Guardian casts reflections",
    "entity.guardian_of_the_threshold.tide_collapse": "Guardian crashes down",
    "entity.guardian_of_the_threshold.current_reverse": "Current reverses",
    "entity.guardian_of_the_threshold.core_exposed": "Guardian's core opens",
    "entity.guardian_of_the_threshold.phase": "The Threshold shifts",
    "entity.guardian_of_the_threshold.contract": "The Threshold contracts",
    "dream.guardian.victory": "The Guardian is overcome",
}


def check_sound_names():
    """Fail early on a misspelt vanilla sound event, when the client jar is in the Gradle cache."""
    import subprocess
    jar = os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar")
    if not os.path.exists(jar):
        print("  (client jar not found; vanilla sound names not checked)")
        return
    data = subprocess.run(["unzip", "-p", jar, "net/minecraft/sounds/SoundEvents.class"],
                          capture_output=True, check=True).stdout.decode("latin-1")
    missing = [v[0] for v in SOUNDS.values() if v[0].split(":", 1)[1] not in data]
    if missing:
        raise SystemExit("Unknown vanilla sound events: " + ", ".join(sorted(set(missing))))


def sounds(lang):
    check_sound_names()
    path = os.path.join(ASSETS, "sounds.json")
    with open(path) as f:
        sj = json.load(f, object_pairs_hook=collections.OrderedDict)
    for key, (name, volume, pitch) in SOUNDS.items():
        sj[key] = {"subtitle": f"subtitles.agartha.{key}",
                   "sounds": [{"name": name, "type": "event", "volume": volume, "pitch": pitch}]}
        lang[f"subtitles.agartha.{key}"] = SUBTITLES[key]
    with open(path, "w") as f:
        f.write(json.dumps(sj, indent=2, ensure_ascii=False) + "\n")
    WRITTEN.append(os.path.relpath(path, RES))


# ---------------------------------------------------------------------------------------------
# The Astral dimension: one void level with fixed twilight; arenas are allocated cells in it
# ---------------------------------------------------------------------------------------------

def dimension():
    write_json(os.path.join(DATA, "dimension_type", "agartha_astral_real.json"), {
        "ambient_light": 0.1,
        "attributes": {
            "minecraft:audio/background_music": {
                "default": {"max_delay": 24000, "min_delay": 6000, "replace_current_music": True,
                            "sound": "minecraft:music.end"}
            },
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never",
                                            "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#2a3150",
            "minecraft:visual/cloud_color": "#00000000",
            "minecraft:visual/fog_color": "#1c2a4a",
            "minecraft:visual/sky_color": "#0b1530",
            "minecraft:visual/sky_light_color": "#8fa8e0",
            "minecraft:visual/sky_light_factor": 0.25
        },
        "coordinate_scale": 1.0,
        "default_clock": "minecraft:the_end",
        "has_ceiling": False,
        "has_ender_dragon_fight": False,
        "has_fixed_time": True,
        "has_skylight": True,
        "height": 256,
        "infiniburn": "#minecraft:infiniburn_end",
        "logical_height": 256,
        "min_y": 0,
        "monster_spawn_block_light_limit": 0,
        "monster_spawn_light_level": 0,
        "skybox": "end",
        "timelines": []
    })
    write_json(os.path.join(DATA, "dimension", "agartha_astral_real.json"), {
        "type": "agartha:agartha_astral_real",
        "generator": {
            "type": "minecraft:flat",
            "settings": {"biome": "minecraft:the_void", "features": False, "lakes": False,
                         "layers": [], "structure_overrides": []}
        }
    })


# ---------------------------------------------------------------------------------------------
# Greybox arenas. Each builder returns the template and its encounter data (positions relative
# to the template's origin), so the trigger volumes always match the blocks.
# ---------------------------------------------------------------------------------------------

VAEL = "agartha:vael_stone"
CARVED = "agartha:vael_carved_stone"
BLUE_STONE = "agartha:agartha_stone_blue_grey"
BLUE_COBBLE = "agartha:agartha_cobble_blue_grey"
DREAM_GLASS = "minecraft:light_blue_stained_glass"
MIST = "minecraft:white_stained_glass"
MARK = "minecraft:sea_lantern"


def box(x0, y0, z0, x1, y1, z1):
    return [min(x0, x1), min(y0, y1), min(z0, z1), max(x0, x1), max(y0, y1), max(z0, z1)]


def arena_data(name, t, **fields):
    data = collections.OrderedDict()
    data["template"] = f"agartha:dream/{name}"
    data["size"] = list(t.size)
    data["placeholder"] = True
    data.update(fields)
    return data


def air_arena():
    t = Template(72, 40, 21)
    zc = 10
    platforms, checkpoints, wind = [], [], []

    def pad(id_, x, y, w, kind, block):
        x1 = x + w - 1
        t.fill(x, y, zc - w // 2, x1, y, zc + (w - 1) // 2, block)
        b = box(x, y + 1, zc - w // 2, x1, y + 3, zc + (w - 1) // 2)
        platforms.append({"id": id_, "kind": kind, "box": box(x, y, zc - w // 2, x1, y, zc + (w - 1) // 2)})
        return b

    # Rear doorway (retracts in the intro) and the start foothold.
    t.fill(0, 10, zc - 1, 0, 14, zc + 1, CARVED)
    t.fill(0, 11, zc, 0, 13, zc, "minecraft:air")
    platforms.append({"id": "rear_bridge", "kind": "retract", "box": box(1, 10, zc - 1, 3, 10, zc + 1)})
    t.fill(1, 10, zc - 1, 3, 10, zc + 1, VAEL)
    start = pad("start", 4, 10, 5, "stable", VAEL)
    t.set(6, 10, zc, CARVED)
    # The route: stone, dream-glass and mist pads, with marked rest pads between sections.
    route = [
        ("a1", 11, 11, 3, "stable", VAEL), ("a2", 16, 12, 3, "timed", DREAM_GLASS),
        ("a3", 21, 12, 3, "mist", MIST), ("rest1", 26, 13, 5, "rest", CARVED),
        ("b1", 34, 14, 3, "timed", DREAM_GLASS), ("b2", 39, 15, 3, "stable", VAEL),
        ("b3", 44, 15, 2, "mist", MIST), ("rest2", 48, 16, 5, "rest", CARVED),
        ("c1", 56, 17, 3, "timed", DREAM_GLASS), ("c2", 61, 18, 3, "timed", DREAM_GLASS),
    ]
    for i, (id_, x, y, w, kind, block) in enumerate(route):
        b = pad(id_, x, y, w, kind, block)
        if kind == "rest":
            t.set(x + w // 2, y, zc, MARK)  # the mark players learn to look for
            checkpoints.append({"id": id_, "box": b})
    # Wind lanes over the second and third sections: steady lateral push with a visible lead-in.
    wind.append({"id": "w1", "box": box(33, 13, 0, 46, 22, 20), "direction": [0, 0, 1], "lead_in_ticks": 30})
    wind.append({"id": "w2", "box": box(55, 16, 0, 64, 25, 20), "direction": [0, 0, -1], "lead_in_ticks": 30})
    # Goal: a silent doorway hanging in the air.
    t.fill(67, 19, zc - 2, 69, 19, zc + 2, VAEL)
    t.fill(70, 20, zc - 2, 70, 25, zc + 2, CARVED)
    t.fill(70, 21, zc - 1, 70, 24, zc + 1, "minecraft:air")
    goal = box(69, 21, zc - 1, 70, 24, zc + 1)
    return t, arena_data(
        "air", t,
        spawn={"pos": [6.5, 11, zc + 0.5], "yaw": -90},
        rear={"box": box(0, 10, zc - 1, 3, 14, zc + 1), "kind": "doorway_and_bridge"},
        platforms=platforms, checkpoints=checkpoints, checkpoint_order=[c["id"] for c in checkpoints],
        wind_lanes=wind, goal={"box": goal},
        failure={"void_plane_y": 2, "bounds": box(-4, 0, -4, 75, 39, 24)},
        intro={"camera_track": ["start", "rear_doorway", "route"], "safe_volume": start},
    )


def mirror_arena():
    t = Template(9, 9, 52)
    # Corridor: blue-grey Vael masonry, carved floor runner, ceiling.
    t.fill(0, 0, 0, 8, 0, 51, BLUE_STONE)
    t.fill(3, 0, 1, 5, 0, 44, CARVED)
    t.fill(0, 1, 0, 0, 7, 51, BLUE_COBBLE)
    t.fill(8, 1, 0, 8, 7, 51, BLUE_COBBLE)
    t.fill(0, 8, 0, 8, 8, 51, BLUE_STONE)
    for z in range(4, 44, 8):  # dim wall lights so the fog has something to swallow
        t.set(0, 4, z, "minecraft:soul_lantern", hanging="false", waterlogged="false")
        t.set(8, 4, z, "minecraft:soul_lantern", hanging="false", waterlogged="false")
    # Entrance frame (sealed like a turning page in the intro).
    t.fill(1, 1, 0, 7, 7, 0, "minecraft:air")
    # The mirror: an obsidian frame with a tinted-glass plane; the reflection renders on it.
    t.fill(1, 1, 46, 7, 7, 46, "minecraft:obsidian")
    t.fill(2, 1, 46, 6, 6, 46, "minecraft:tinted_glass")
    # The chamber behind the mirror, where the monster silhouette stands.
    t.fill(1, 1, 47, 7, 7, 50, "minecraft:air")
    t.fill(1, 0, 47, 7, 0, 50, "minecraft:polished_blackstone")
    t.fill(0, 0, 51, 8, 8, 51, "minecraft:polished_blackstone")
    return t, arena_data(
        "mirror", t,
        spawn={"pos": [4.5, 1, 3.5], "yaw": 0},
        forward_axis=[0, 0, 1],
        rear={"box": box(1, 1, 0, 7, 7, 1), "kind": "page_seal"},
        mirror={"plane_z": 46, "box": box(2, 1, 46, 6, 6, 46)},
        goal={"box": box(2, 1, 44, 6, 6, 45), "must_face": True},
        monster={"pos": [4.5, 1, 49.5], "entity": "agartha:dream_silhouette", "scale": 2.2},
        fog={"start_z": 0, "end_z": 40},
        failure={"bounds": box(0, 0, -1, 8, 8, 46), "reasons": ["turned_back", "retreated", "attacked_reflection"]},
        intro={"camera_track": ["entrance", "mirror_rise", "reflection"], "safe_volume": box(3, 1, 2, 5, 3, 4)},
    )


def fire_arena():
    t = Template(41, 46, 80)
    # Ground: scorched floor at y=4.
    t.fill(0, 3, 0, 40, 3, 49, "minecraft:blackstone")
    t.fill(0, 4, 0, 40, 4, 49, "minecraft:coarse_dirt")
    # Start clearing and the cracked ground behind it (closed in the intro).
    t.fill(17, 4, 0, 23, 4, 4, "minecraft:calcite")
    rear = box(15, 4, 0, 25, 9, 1)
    # The burning pass: pale ash (calcite) runner, flame walls (magma and orange glass), blue lights.
    pass_x0, pass_x1 = 18, 22
    t.fill(pass_x0, 4, 5, pass_x1, 4, 44, "minecraft:calcite")
    for z in range(5, 45):
        for x in (pass_x0 - 1, pass_x1 + 1):
            t.set(x, 4, z, "minecraft:magma_block")
            if z % 3 != 0:
                t.set(x, 5, z, "minecraft:orange_stained_glass")
        if z % 6 == 2:
            t.set(pass_x0 - 2, 5, z, "minecraft:soul_lantern", hanging="false", waterlogged="false")
    # Intact forest on the west (the apparent refuge): spruce trunks and persistent leaves.
    rng = random.Random(7)
    for _ in range(26):
        x, z = rng.randrange(2, 14), rng.randrange(6, 46)
        t.fill(x, 5, z, x, 9, z, "minecraft:spruce_log", axis="y")
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                for y in (9, 10, 11):
                    if abs(dx) + abs(dz) <= (3 if y < 11 else 1) and 0 <= x + dx <= 15 and 0 <= z + dz < 50:
                        if (x + dx, y, z + dz) not in t.blocks:
                            t.set(x + dx, y, z + dz, "minecraft:spruce_leaves", persistent="true",
                                  distance=1, waterlogged="false")
    # Dark water on the east (the other false refuge).
    t.fill(25, 1, 4, 40, 4, 49, "minecraft:blackstone")  # closed basin: no water at the template edge
    t.fill(26, 2, 5, 39, 4, 48, "minecraft:water", level=0)
    # Volcanic slope: basalt steps rising one block every two, z 45..63.
    y = 4
    for z in range(45, 64):
        if (z - 45) % 2 == 0:
            y += 1
        t.fill(pass_x0 - 2, 3, z, pass_x1 + 2, y - 1, z, "minecraft:basalt", axis="y")
        t.fill(pass_x0, y, z, pass_x1, y, z, "minecraft:calcite" if z % 4 else "minecraft:soul_soil")
    summit_y = y
    t.fill(pass_x0 - 2, summit_y, 64, pass_x1 + 2, summit_y, 66, "minecraft:blackstone")
    # The volcano's throat: a blackstone ring around a shaft; magma glow at the bottom, well below
    # the goal volume (the dream fades before anything can touch it).
    cx, cz, r = 20, 72, 6
    for x in range(cx - r - 1, cx + r + 2):
        for z in range(cz - r - 1, cz + r + 2):
            d = math.hypot(x - cx, z - cz)
            if 0 <= x < 41 and 0 <= z < 80:
                if r - 0.5 <= d <= r + 1.2:
                    t.fill(x, 0, z, x, summit_y, z, "minecraft:blackstone")
                elif d < r - 0.5:
                    t.set(x, 0, z, "minecraft:magma_block")
                    t.set(x, 1, z, "minecraft:shroomlight" if (x + z) % 5 == 0 else "minecraft:magma_block")
    pass_volumes = [{"id": f"pass_{i}", "box": box(pass_x0, 5, z0, pass_x1, 9, z0 + 9)} for i, z0 in enumerate(range(5, 45, 10))]
    ascent = [{"id": f"ascent_{i}", "box": box(pass_x0, 5, z0, pass_x1, summit_y + 4, z0 + 5)} for i, z0 in enumerate(range(45, 64, 6))]
    return t, arena_data(
        "fire", t,
        spawn={"pos": [20.5, 5, 2.5], "yaw": 0},
        rear={"box": rear, "kind": "cracked_ground"},
        checkpoints=pass_volumes + ascent, checkpoint_order=[c["id"] for c in pass_volumes + ascent],
        failure_volumes=[
            {"reason": "forest", "box": box(0, 5, 5, pass_x0 - 2, 20, 49)},
            {"reason": "water", "box": box(pass_x1 + 2, 1, 5, 40, 20, 49)},
        ],
        fire_front={"axis": [0, 0, 1], "start_z": 0, "end_z": 66},
        summit={"box": box(pass_x0 - 2, summit_y + 1, 64, pass_x1 + 2, summit_y + 3, 66), "jump_deadline": True},
        goal={"box": box(cx - 3, 4, cz - 3, cx + 3, summit_y - 4, cz + 3), "kind": "descent"},
        failure={"bounds": box(-2, 0, -2, 42, 45, 81)},
        intro={"camera_track": ["ring_ignites", "rear_cracks", "pass_opens"], "safe_volume": box(18, 5, 1, 22, 7, 4)},
    )


def water_arena():
    W, H, L = 25, 42, 56
    t = Template(W, H, L)
    surface = 38
    # Basin: dark prismarine walls and floor; deep shaft from z 22 to 40.
    t.fill(0, 0, 0, W - 1, surface, L - 1, "minecraft:dark_prismarine")
    t.fill(1, 26, 1, W - 2, surface, L - 2, "minecraft:water", level=0)                 # surface swim layer
    t.fill(1, 2, 22, W - 2, 25, 40, "minecraft:water", level=0)                       # the deep (descent + release)
    t.fill(9, 2, 41, 15, 25, 47, "minecraft:water", level=0)                         # ascent column
    t.fill(9, 1, 41, 15, 1, 47, "minecraft:soul_sand")                              # bubble column up
    # The sinking foothold at the start and the shore that recedes (handled by the intro).
    t.fill(10, surface, 2, 14, surface, 5, "minecraft:calcite")
    # The silver light the player swims toward (moves with the current; this is its start).
    t.set(12, surface + 2, 52, "minecraft:sea_lantern")
    t.fill(12, surface + 1, 52, 12, surface + 1, 52, "minecraft:dark_prismarine")
    # Faint marks on the deep floor so depth reads in the greybox.
    for z in range(23, 40, 4):
        t.set(1, 3, z, "minecraft:prismarine")
        t.set(W - 2, 3, z, "minecraft:prismarine")
    return t, arena_data(
        "water", t,
        spawn={"pos": [12.5, surface + 1, 3.5], "yaw": 0},
        surface_y=surface,
        rear={"box": box(1, 26, 1, W - 2, surface + 3, 6), "kind": "water_wall"},
        zones=[
            {"id": "surface_swim", "box": box(1, 30, 6, W - 2, surface, 21), "current": [0, 0, -0.02]},
            {"id": "forced_descent", "box": box(1, 4, 22, W - 2, surface, 34), "current": [0, -0.05, 0.01], "forced": True},
            {"id": "deep_release", "box": box(1, 2, 35, W - 2, 12, 40)},
            {"id": "ascent", "box": box(9, 2, 41, 15, surface, 47), "current": [0, 0.08, 0]},
        ],
        light={"start": [12.5, surface + 2, 52.5], "retreat_per_second": 0.9},
        silhouettes=[{"pos": [x + 0.5, 4, z + 0.5]} for x, z in ((4, 26), (20, 30), (8, 36), (17, 38))],
        gaze={"pitch_down_degrees": 50},
        goal={"box": box(9, surface - 1, 41, 15, surface + 2, 47)},
        failure={"bounds": box(0, 0, -1, W, H, L), "reasons": ["looked_down", "stopped_swimming", "attacked_silhouette"]},
        intro={"camera_track": ["shore_recedes", "foothold_sinks", "wall_rises"], "safe_volume": box(10, surface, 2, 14, surface + 2, 5)},
    )


def guardian_arena():
    S_ = 49
    t = Template(S_, 34, S_)
    cx = cz = 24
    y = 10
    rings = [(14, BLUE_COBBLE, "outer"), (10, BLUE_STONE, "middle"), (6, VAEL, "inner"), (2, CARVED, "core")]
    for x in range(S_):
        for z in range(S_):
            d = math.hypot(x - cx, z - cz)
            for r, block, _ in rings[::-1]:
                if d <= r + 0.4:
                    t.set(x, y, z, block)
                    t.set(x, y - 1, z, "minecraft:dark_prismarine")
                    break
    # Three anchors at 120 degrees: dark prismarine pillars crowned with amethyst and light.
    anchors = []
    for i in range(3):
        a = math.radians(90 + 120 * i)
        ax, az = int(round(cx + 12 * math.cos(a))), int(round(cz + 12 * math.sin(a)))
        t.fill(ax, y + 1, az, ax, y + 6, az, "minecraft:dark_prismarine")
        t.set(ax, y + 7, az, "minecraft:amethyst_block")
        t.set(ax, y + 8, az, MARK)
        anchors.append({"id": f"anchor_{i}", "pos": [ax + 0.5, y + 1, az + 0.5]})
    # Staging platform (the bridge to it forms when the player accepts).
    t.fill(cx - 2, y, 1, cx + 2, y, 5, CARVED)
    t.set(cx, y, 3, MARK)
    # Return aperture: a ring of carved stone above the arena, closed during the fight.
    for k in range(48):
        a = 2 * math.pi * k / 48
        t.set(int(round(cx + 6 * math.cos(a))), 30, int(round(cz + 6 * math.sin(a))), CARVED)
    # Slots where temporary platforms appear (Astral trials phase) and the current zones.
    slots = []
    for i in range(8):
        a = 2 * math.pi * i / 8
        slots.append({"id": f"slot_{i}", "box": box(int(cx + 19 * math.cos(a)) - 1, y + 2 + (i % 3) * 2,
                                                     int(cz + 19 * math.sin(a)) - 1, int(cx + 19 * math.cos(a)) + 1,
                                                     y + 2 + (i % 3) * 2, int(cz + 19 * math.sin(a)) + 1)})
    return t, arena_data(
        "guardian", t,
        spawn={"pos": [cx + 0.5, y + 1, 3.5], "yaw": 0},
        staging={"box": box(cx - 2, y + 1, 1, cx + 2, y + 3, 5), "bridge": box(cx - 1, y, 6, cx + 1, y, cz - 15)},
        center=[cx + 0.5, y + 1, cz + 0.5],
        guardian_spawn=[cx + 0.5, y + 1, cz + 0.5],
        anchors=anchors,
        rings=[{"id": n, "radius": r} for r, _, n in rings],
        contraction={"from_radius": 14, "to_radius": 6, "min_radius": 6},
        temporary_platform_slots=slots,
        current_zones=[{"id": f"current_{i}", "anchor": f"anchor_{i}", "radius": 6} for i in range(3)],
        return_aperture={"center": [cx + 0.5, 30, cz + 0.5], "radius": 6},
        failure={"void_plane_y": 2, "bounds": box(-4, 0, -4, S_ + 3, 33, S_ + 3)},
        phases=["astral_trials", "guardian_forms", "collapsing_threshold"],
    )


def arenas():
    for name, builder in (("air", air_arena), ("mirror", mirror_arena), ("fire", fire_arena),
                          ("water", water_arena), ("guardian", guardian_arena)):
        t, data = builder()
        path = os.path.join(DATA, "structure", "dream", name + ".nbt")
        t.write(path)
        WRITTEN.append(os.path.relpath(path, RES))
        write_json(os.path.join(DATA, "agartha", "dream_arena", name + ".json"), data)


# ---------------------------------------------------------------------------------------------
# English text: names, offers, HUD, results, faction choice, journal, commands, Ilsa's entry
# ---------------------------------------------------------------------------------------------

def text(lang):
    L = lang
    L["entity.agartha.guardian_of_the_threshold"] = "Guardian of the Threshold"
    L["entity.agartha.dream_silhouette"] = "Dream Silhouette"
    L["item.agartha.astral_core"] = "Astral Core"
    L["item.agartha.astral_core.desc"] = "The Guardian's heart. Opens Path tier 3."
    L["dimension.agartha.agartha_astral_real"] = "The Threshold"
    # Placeholder disclosure (journal, entry and release notes, not repeated in combat).
    L["dream.agartha.prototype"] = "PROTOTYPE — placeholder arenas and assets"
    L["dream.agartha.debug_attempt"] = "Debug attempt — progression and costs not saved"
    # Trials and phases.
    for k, v in (("air", "Test of Air"), ("mirror", "Test of the Mirror"), ("fire", "Test of Fire"),
                 ("water", "Test of Water"), ("guardian", "The Guardian")):
        L[f"dream.agartha.trial.{k}"] = v
    for k, v in (("air", "Follow the route. Don't fall."), ("mirror", "Walk into the mirror. Don't turn around."),
                 ("fire", "Stay on the burning pass. Jump at the summit."), ("water", "Swim toward the light. Don't look down."),
                 ("guardian", "Face the Guardian.")):
        L[f"dream.agartha.trial.{k}.goal"] = v
    for k, v in (("astral_trials", "Astral Trials"), ("guardian_forms", "Guardian Forms"),
                 ("collapsing_threshold", "Collapsing Threshold")):
        L[f"dream.agartha.phase.{k}"] = v
    for k, v in (("sentinel", "Vael Sentinel"), ("reflection", "Reflection"), ("tide", "Collapsing Water")):
        L[f"dream.agartha.form.{k}"] = v
    L["dream.agartha.boss_bar"] = "Guardian of the Threshold — %s"
    # Offers (the design's wording).
    L["screen.agartha.dream.offer.trial.title"] = "A dream takes hold"
    L["screen.agartha.dream.offer.trial.text"] = "As sleep comes, the room seems to fold away. %s waits on the other side."
    L["screen.agartha.dream.offer.trial.accept"] = "You feel yourself drifting off to some other place."
    L["screen.agartha.dream.offer.trial.decline"] = "You force yourself back to consciousness and awake with a sweat."
    L["screen.agartha.dream.offer.fight.title"] = "The Threshold"
    L["screen.agartha.dream.offer.fight.text"] = "All four trials are behind you. Something vast waits where the dream ends."
    L["screen.agartha.dream.offer.fight.accept"] = "Face your fears"
    L["screen.agartha.dream.offer.fight.decline"] = "Wake up"
    L["screen.agartha.dream.preparing"] = "The dream is taking shape…"
    # HUD.
    L["hud.agartha.dream.progress"] = "Progress"
    L["hud.agartha.dream.gaze"] = "Look ahead"
    L["hud.agartha.dream.deadline"] = "The way is closing"
    L["hud.agartha.dream.rest"] = "Rest here while the next path forms"
    L["hud.agartha.dream.jump"] = "Jump"
    # Results.
    L["screen.agartha.dream.result.passed.title"] = "%s passed"
    L["screen.agartha.dream.result.passed.text"] = "You wake in your bed. The dream will come again."
    L["screen.agartha.dream.result.failed.title"] = "The dream breaks"
    L["screen.agartha.dream.result.vril"] = "Vril −%s"
    L["screen.agartha.dream.result.attunement"] = "Attunement −%s"
    L["screen.agartha.dream.result.corruption"] = "Corruption +%s%%"
    L["screen.agartha.dream.result.kept"] = "Trials you passed stay passed."
    L["screen.agartha.dream.result.declined"] = "You wake without a cost. The dream can come again."
    L["screen.agartha.dream.result.aborted"] = "The dream faded before it began. Nothing was lost."
    L["screen.agartha.dream.result.debug"] = "Debug attempt: would have cost Vril −%s, attunement −%s, corruption +%s%%."
    L["screen.agartha.dream.result.continue"] = "Wake"
    for k, v in (
        ("air.fell", "You fell into the blackness."),
        ("mirror.turned_back", "You turned around."),
        ("mirror.retreated", "You backed away from the mirror."),
        ("mirror.attacked_reflection", "You struck at your reflection."),
        ("fire.forest", "The trees closed around you."),
        ("fire.water", "The dark water pulled you under."),
        ("fire.overtaken", "You stopped, and the fire caught you."),
        ("fire.refused_jump", "You would not jump."),
        ("water.looked_down", "You looked down for too long."),
        ("water.stopped_swimming", "You stopped swimming, and the deep took you."),
        ("water.attacked_silhouette", "You struck at the shapes below."),
        ("left_arena", "The dream let go of you."),
        ("guardian.defeated", "The Guardian overcame you."),
        ("guardian.timeout", "The Threshold closed before you could finish."),
    ):
        L[f"dream.agartha.failure.{k}"] = v
    # Victory and the faction choice.
    L["screen.agartha.dream.victory.title"] = "The Guardian is overcome"
    L["screen.agartha.dream.victory.text"] = "Its heart is yours: the Astral Core. Path tier 3 is open to you."
    L["screen.agartha.dream.victory.claim"] = "Take the Astral Core"
    L["screen.agartha.dream.victory.claim_full"] = "Your pack is full. Ilsa will keep the Astral Core for you."
    L["screen.agartha.faction_choice.title"] = "Choose your faction"
    L["screen.agartha.faction_choice.text"] = "Beyond the Threshold, one Path can go further than the rest. Choose the one whose tier 4 you will seek. Buying it still costs what it costs."
    for k, name, desc in (
        ("keeper", "Keepers", "Tend the light and the leylines."),
        ("hollow", "Hollowed", "Take strength from the dark."),
        ("wayfarer", "Wayfarers", "Hold the roads between places."),
        ("seeker", "Seekers", "Read the Sun and what it hides."),
    ):
        L[f"screen.agartha.faction_choice.{k}"] = name
        L[f"screen.agartha.faction_choice.{k}.desc"] = desc
    L["screen.agartha.faction_choice.confirm"] = "Choose %s"
    L["screen.agartha.faction_choice.later"] = "Decide later"
    L["screen.agartha.faction_choice.pending"] = "You haven't chosen a faction yet. Open your journal to choose."
    L["screen.agartha.faction_choice.locked"] = "You need this Path awakened to choose it."
    # Journal.
    L["journal.agartha.dream.title"] = "Beyond the Threshold"
    L["journal.agartha.dream.requirements"] = "Sleep with at least 140 Vril and 30 attunement to spend, and a dream may come."
    L["journal.agartha.dream.trials"] = "Trials passed: %s of 4"
    L["journal.agartha.dream.next"] = "Next dream: %s"
    L["journal.agartha.dream.core"] = "Astral Core: %s"
    L["journal.agartha.dream.core.unclaimed"] = "not yet earned"
    L["journal.agartha.dream.core.claimable"] = "earned, waiting to be claimed"
    L["journal.agartha.dream.core.claimed"] = "claimed"
    L["journal.agartha.dream.faction"] = "Faction: %s"
    L["journal.agartha.dream.faction.pending"] = "not chosen yet"
    L["journal.agartha.dream.done"] = "The Guardian is overcome. The dreams have stopped."
    L["journal.agartha.dream.prototype_note"] = "This encounter is a prototype: its arenas and art are placeholders."
    # Ilsa's prototype dialogue, the guardian_* advancements and their journal lines belong to the
    # encounter code (dialogue.agartha.elder_ilsa.guardian_*, advancement/journal keepers.guardian_*).
    # Commands (/agartha boss guardian ...).
    C = "commands.agartha.boss.guardian."
    L[C + "start"] = "Started a debug attempt at %s for %s."
    L[C + "phase"] = "Started %s at phase %s (debug attempt)."
    L[C + "chance.on"] = "Random chance ON for %s: eligible sleeps roll for a dream."
    L[C + "chance.off"] = "Random chance OFF for %s: every eligible sleep offers a dream."
    L[C + "conditions.on"] = "Conditions ON for %s: story, 140 Vril and 30 attunement are required."
    L[C + "conditions.off"] = "Conditions OFF for %s: story, Vril and attunement checks are skipped."
    L[C + "summary"] = "Random chance %s: %s; conditions %s."
    L[C + "summary.roll"] = "eligible sleeps roll for a dream"
    L[C + "summary.always"] = "every eligible sleep offers a dream"
    L[C + "on"] = "ON"
    L[C + "off"] = "OFF"
    L[C + "status.header"] = "Guardian of the Threshold — %s"
    L[C + "status.trials"] = "Trials: Air %s, Mirror %s, Fire %s, Water %s"
    L[C + "status.victory"] = "Victory: %s · Core: %s · Faction: %s"
    L[C + "status.session"] = "Session: %s (%s)"
    L[C + "status.no_session"] = "Session: none"
    L[C + "status.overrides"] = "Overrides: chance %s, conditions %s"
    L[C + "status.debug"] = "A debug attempt is active."
    L[C + "stop"] = "Stopped the debug attempt for %s. No costs or rewards were applied."
    L[C + "stop.none"] = "%s has no debug attempt to stop."
    L[C + "debug_clear"] = "Cleared debug overrides for %s: chance ON, conditions ON."
    L[C + "error.normal_active"] = "%s is in a normal dream encounter. Let it finish first."
    L[C + "error.not_in_fight"] = "%s is not in a debug Guardian fight."
    L[C + "error.no_capacity"] = "No free arena cell. Try again when another dream has ended."
    L[C + "error.player"] = "Name an online player when running this from the console."
    L["message.agartha.dream.core_kept"] = "Ilsa is keeping your Astral Core. Talk to her to claim it."
    L["message.agartha.dream.no_build"] = "The dream won't let you change it."
    L["message.agartha.dream.no_shortcut"] = "That doesn't work here. The dream wants you to walk it."


def main():
    lang = collections.OrderedDict()
    write_json(os.path.join(ASSETS, "geckolib", "models", "entity", "boss", "guardian_of_the_threshold.json"), guardian_model())
    write_json(os.path.join(ASSETS, "geckolib", "animations", "entity", "boss", "guardian_of_the_threshold.json"), guardian_animations())
    guardian_textures()
    write_json(os.path.join(ASSETS, "geckolib", "models", "entity", "dream", "dream_silhouette.json"), silhouette_model())
    write_json(os.path.join(ASSETS, "geckolib", "animations", "entity", "dream", "dream_silhouette.json"), silhouette_animations())
    silhouette_textures()
    reflection_cracks()
    astral_core()
    gui_sprites()
    overlays()
    particles()
    sounds(lang)
    dimension()
    arenas()
    text(lang)
    merge_lang(lang)
    print(f"Wrote {len(WRITTEN)} files and {len(lang)} lang keys.")


if __name__ == "__main__":
    main()
