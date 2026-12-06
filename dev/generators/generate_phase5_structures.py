"""Phase 5 structures: the Vael Wayshrine site and the Abandoned Vael Outpost (design §9).

Writes, under src/main/resources/data/agartha:
  - structure/<site>/<variant>.nbt     templates (gzipped NBT, DataVersion 4790 = Minecraft 26.1.2)
  - worldgen/template_pool/<site>.json single-piece start pools
  - worldgen/structure/<site>.json     agartha:vael_site structures (site rules in VaelSiteStructure)
  - worldgen/structure_set/<site>.json random-spread placement
  - tags/worldgen/biome/has_structure/<site>.json
  - loot_table/chests/<site>.json      caches with a readable record (a written book)

and the record pages' English text into the lang file. No dependencies beyond the standard library:
    python3 dev/generators/generate_phase5_structures.py
"""
import collections
import gzip
import io
import json
import os
import struct

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources")
DATA = os.path.join(ROOT, "data", "agartha")
LANG = os.path.join(ROOT, "assets", "agartha", "lang", "en_us.json")
DATA_VERSION = 4790

WAYSHRINE_SITE = "vael_wayshrine_site"
OUTPOST = "abandoned_vael_outpost"


# ---------------------------------------------------------------------------------------------
# A minimal NBT writer (big-endian, gzipped), enough for structure templates.
# ---------------------------------------------------------------------------------------------

class Int(int):
    pass


class String(str):
    pass


class List(list):
    """A typed list: tag id of the elements (10 compound, 3 int, 8 string, 0 empty)."""

    def __init__(self, tag, items=()):
        super().__init__(items)
        self.tag = tag


def _name(out, name):
    data = name.encode("utf-8")
    out.write(struct.pack(">H", len(data)))
    out.write(data)


def _payload(out, value):
    if isinstance(value, dict):
        for key, v in value.items():
            out.write(bytes([_tag(v)]))
            _name(out, key)
            _payload(out, v)
        out.write(b"\x00")
    elif isinstance(value, List):
        out.write(bytes([value.tag]))
        out.write(struct.pack(">i", len(value)))
        for v in value:
            _payload(out, v)
    elif isinstance(value, str):
        _name(out, value)
    elif isinstance(value, int):
        out.write(struct.pack(">i", value))
    else:
        raise TypeError(type(value))


def _tag(value):
    if isinstance(value, dict):
        return 10
    if isinstance(value, List):
        return 9
    if isinstance(value, str):
        return 8
    if isinstance(value, int):
        return 3
    raise TypeError(type(value))


def write_nbt(path, root):
    buf = io.BytesIO()
    buf.write(b"\x0a")
    _name(buf, "")
    _payload(buf, root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        # mtime 0 keeps the file byte-identical between runs.
        with gzip.GzipFile(fileobj=f, mode="wb", mtime=0) as gz:
            gz.write(buf.getvalue())


class Template:
    """Blocks by position; air is written explicitly so the site clears what grew there."""

    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}
        self.nbt = {}

    def set(self, x, y, z, name, **props):
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (x, y, z)
        self.blocks[(x, y, z)] = (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))

    def fill(self, x0, y0, z0, x1, y1, z1, name, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, **props)

    def clear_above(self, y0):
        """Air everywhere at and above y0 that holds nothing yet."""
        sx, sy, sz = self.size
        for x in range(sx):
            for y in range(y0, sy):
                for z in range(sz):
                    self.blocks.setdefault((x, y, z), ("minecraft:air", ()))

    def write(self, path):
        palette, index = [], {}
        blocks = List(10)
        for pos in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            state = self.blocks[pos]
            if state not in index:
                index[state] = len(palette)
                entry = {"Name": String(state[0])}
                if state[1]:
                    entry["Properties"] = {k: String(v) for k, v in state[1]}
                palette.append(entry)
            block = {"pos": List(3, [Int(c) for c in pos]), "state": Int(index[state])}
            if pos in self.nbt:
                block["nbt"] = self.nbt[pos]
            blocks.append(block)
        write_nbt(path, {
            "DataVersion": Int(DATA_VERSION),
            "size": List(3, [Int(c) for c in self.size]),
            "palette": List(10, palette),
            "blocks": blocks,
            "entities": List(0),
        })


# ---------------------------------------------------------------------------------------------
# Vael Wayshrine site: a dormant Wayshrine on a carved dais, its Offering Bowl, four unlit candles
# on posts and a charged Vril crystal in reach, and a small cache. Everything the Kindling needs
# except the offering (which the cache holds), lit candles and the caster's Vril.
# ---------------------------------------------------------------------------------------------

def wayshrine_site():
    t = Template(9, 6, 9)
    # Foundation: a worn cobble ring around a carved dais.
    t.fill(0, 0, 0, 8, 0, 8, "agartha:agartha_cobble_grey")
    t.fill(2, 0, 2, 6, 0, 6, "agartha:vael_carved_stone")
    for x, z in ((0, 0), (8, 0), (0, 8), (8, 8), (0, 4), (8, 4), (4, 0)):
        t.set(x, 0, z, "agartha:agartha_stone_grey")  # weathered gaps
    # The shrine and its bowl (the bowl sits on the shrine).
    t.set(4, 1, 4, "agartha:wayshrine", lit="false", kindlings=0, limit=0)
    t.set(4, 2, 4, "agartha:offering_bowl", filled="false")
    # Candle posts at the dais corners: candles at the bowl's height, 2 blocks out.
    for x, z in ((2, 2), (6, 2), (2, 6), (6, 6)):
        t.set(x, 1, z, "agartha:spiritwood_fence", north="false", south="false", east="false", west="false",
              waterlogged="false")
        t.set(x, 2, z, "minecraft:candle", candles=1, lit="false", waterlogged="false")
    # A charged Vril crystal behind the shrine, within the circle (3 blocks, a level below the bowl).
    t.set(4, 1, 6, "agartha:vril_crystal", charge=4)
    # The cache: a spiritwood barrel by the north-east post, facing up.
    t.set(7, 1, 1, "agartha:spiritwood_barrel", facing="up", open="false")
    t.nbt[(7, 1, 1)] = {"id": String("minecraft:barrel"),
                        "LootTable": String("agartha:chests/" + WAYSHRINE_SITE)}
    t.clear_above(1)
    return t


# ---------------------------------------------------------------------------------------------
# Abandoned Vael Outpost: a one-room spiritwood trail lodge with a porch, a cold campfire and a
# supply cache holding the duty roster. Open door, open windows, roof slabs.
# ---------------------------------------------------------------------------------------------

def outpost():
    t = Template(11, 7, 13)
    sx, sy, sz = t.size
    # Footing: cobble under the walls and porch, planks inside.
    t.fill(0, 0, 0, sx - 1, 0, sz - 1, "agartha:agartha_cobble_grey")
    t.fill(2, 0, 3, 8, 0, 9, "agartha:spiritwood_planks")
    # Walls x1..9, z2..10, three high, logs at the corners.
    for y in range(1, 4):
        for x in range(1, 10):
            for z in (2, 10):
                t.set(x, y, z, "agartha:spiritwood_planks")
        for z in range(2, 11):
            for x in (1, 9):
                t.set(x, y, z, "agartha:spiritwood_planks")
        for x, z in ((1, 2), (9, 2), (1, 10), (9, 10)):
            t.set(x, y, z, "agartha:spiritwood_log", axis="y")
    # Interior air.
    t.fill(2, 1, 3, 8, 3, 9, "minecraft:air")
    # Doorway on the south wall (toward the porch), left open: the door hangs ajar.
    t.set(5, 1, 10, "agartha:spiritwood_door", facing="south", half="lower", hinge="left", open="true",
          powered="false")
    t.set(5, 2, 10, "agartha:spiritwood_door", facing="south", half="upper", hinge="left", open="true",
          powered="false")
    # Windows: open gaps on the east and west walls.
    for z in (5, 7):
        t.set(1, 2, z, "minecraft:air")
        t.set(9, 2, z, "minecraft:air")
    # Roof: bottom slabs with a one-block overhang; a gap where the roof gave way.
    t.fill(0, 4, 1, 10, 4, 11, "agartha:spiritwood_slab", type="bottom", waterlogged="false")
    for x, z in ((6, 4), (7, 4), (7, 5)):
        t.set(x, 4, z, "minecraft:air")
    # Inside: the cache barrel in the back corner, a bedroll, a workbench and the cold stove, a lantern.
    t.set(2, 1, 3, "agartha:spiritwood_barrel", facing="up", open="false")
    t.nbt[(2, 1, 3)] = {"id": String("minecraft:barrel"), "LootTable": String("agartha:chests/" + OUTPOST)}
    t.set(3, 1, 3, "agartha:spiritwood_barrel", facing="up", open="false")  # an emptied store
    t.set(8, 1, 3, "minecraft:crafting_table")
    t.set(8, 1, 4, "minecraft:furnace", facing="west", lit="false")  # "the stove" on the roster
    t.set(7, 1, 7, "minecraft:white_carpet")
    t.set(7, 1, 8, "minecraft:white_carpet")
    t.set(2, 1, 9, "minecraft:lantern", hanging="false", waterlogged="false")
    # Porch: a cold campfire, and a hay bale tied to a post where the sled stood.
    t.set(2, 1, 12, "minecraft:campfire", facing="north", lit="false", signal_fire="false", waterlogged="false")
    t.set(8, 1, 12, "minecraft:hay_block", axis="x")
    t.set(9, 1, 12, "agartha:spiritwood_fence", north="false", south="false", east="false", west="false",
          waterlogged="false")
    t.clear_above(1)
    return t


# ---------------------------------------------------------------------------------------------
# Data files
# ---------------------------------------------------------------------------------------------

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


WAYSHRINE_BIOMES = [
    "alpine_meadows", "auroral_den", "birch_forest", "canyon", "cloudbreak_highlands", "crystal_highlands",
    "dreaming_expanse", "ember_basin", "foggy_hills", "forest", "frost_heath", "frostspire_ranges", "grove",
    "hot_springs", "lush_forest", "mistwood", "mystic_grove", "old_growth_spruce_taiga", "ominous_woods",
    "plains", "savanna", "snowy_taiga", "sparse_jungle", "sunscorch_scrub", "taiga", "tropics",
    "verdant_canopy", "windswept_hills", "windward_steppe", "wooded_badlands", "woodland_edge",
]
# Forest ridges, cold passes and canyon shelves (design §9).
OUTPOST_BIOMES = [
    "alpine_meadows", "birch_forest", "canyon", "foggy_hills", "forest", "frost_heath", "frostspire_ranges",
    "grove", "lush_forest", "mistwood", "old_growth_spruce_taiga", "snowy_taiga", "taiga", "windswept_hills",
    "wooded_badlands", "woodland_edge",
]


def structure_files(name, template_size, biomes, spacing, separation, salt, leylines, terrain="beard_thin"):
    pool = {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {
        "element_type": "minecraft:single_pool_element",
        "location": f"agartha:{name}/{name}",
        "processors": "minecraft:empty",
        "projection": "rigid",
    }}]}
    write_json(os.path.join(DATA, "worldgen", "template_pool", name + ".json"), pool)
    structure = {
        "type": "agartha:vael_site",
        "biomes": f"#agartha:has_structure/{name}",
        "step": "surface_structures",
        "terrain_adaptation": terrain,
        "spawn_overrides": {},
        "start_pool": f"agartha:{name}",
        "footprint": max(template_size[0], template_size[2]),
        "max_slope": 3,
        "leylines": leylines,
        "leyline_margin": 4,
    }
    write_json(os.path.join(DATA, "worldgen", "structure", name + ".json"), structure)
    write_json(os.path.join(DATA, "worldgen", "structure_set", name + ".json"), {
        "structures": [{"structure": f"agartha:{name}", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": separation,
                      "salt": salt},
    })
    write_json(os.path.join(DATA, "tags", "worldgen", "biome", "has_structure", name + ".json"),
               {"replace": False, "values": ["agartha:" + b for b in biomes]})


def book(key, title, author, pages, lang):
    keys = []
    for i, text in enumerate(pages, 1):
        k = f"book.agartha.{key}.page{i}"
        lang[k] = text
        keys.append({"translate": k})
    return [{"function": "minecraft:set_book_cover", "title": title, "author": author},
            {"function": "minecraft:set_written_book_pages", "pages": keys, "mode": "replace_all"}]


def item(name, weight=1, lo=None, hi=None, functions=()):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    fs = list(functions)
    if lo is not None:
        fs.insert(0, {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}})
    if fs:
        e["functions"] = fs
    return e


def chance(p):
    return [{"condition": "minecraft:random_chance", "chance": p}]


def loot_tables(lang):
    shrine_book = book(WAYSHRINE_SITE, "A Keeper's Note", "Tamsin of the Choir", [
        "To whoever tends this shrine after me: the bowl takes raw Vael gladly and a diamond grudgingly. "
        "Four candles, lit, at the posts. The crystal behind the shrine must hold its charge.",
        "Then give it your own Vril and wait. When the flame catches, sit with it a while. It will teach you "
        "something, and then it will sleep again until the next offering.",
        "We are called back to the hub before the next dimming. Leave the bowl clean.",
    ], lang)
    write_json(os.path.join(DATA, "loot_table", "chests", WAYSHRINE_SITE + ".json"), {
        "type": "minecraft:chest",
        "pools": [
            # The offering for this shrine's Kindling.
            {"rolls": 1, "entries": [item("agartha:raw_vael", lo=1, hi=2)]},
            {"rolls": 1, "entries": [item("minecraft:written_book", functions=shrine_book)]},
            # Food a spirit deer takes from the hand, so a newcomer can be led to the next site.
            {"rolls": 1, "entries": [item("agartha:deepwheat", lo=1, hi=3)]},
            {"rolls": 1, "conditions": chance(0.5), "entries": [item("agartha:glyph_scroll")]},
            {"rolls": 1, "conditions": chance(0.35), "entries": [item("agartha:vril_crystal")]},
            {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 4}, "entries": [
                item("minecraft:candle", 4, 1, 3),
                item("minecraft:flint_and_steel", 2),
                item("agartha:deep_bread", 4, 1, 3),
                item("agartha:spiritwood_log", 3, 1, 3),
                item("minecraft:torch", 3, 2, 6),
            ]},
        ],
        "random_sequence": f"agartha:chests/{WAYSHRINE_SITE}",
    })
    roster = book(OUTPOST, "Duty Roster", "Post Warden Hesk", [
        "Trail post, upper Mistwood.\n\nOn watch: Hesk, Orrin, Lyse, Pell, Dannaway.\n\nOrrin: gone to the "
        "hub with the first carts.\nLyse: gone.\nPell: gone.",
        "Dannaway asks to stay until the thaw. Denied. The Keepers want every pair of hands at the shrines "
        "before the light fails further.",
        "Left: seed jars, two bales, the stove. Took: the sled, the good rope, the lantern oil. If you find "
        "this, follow the ridge toward the hub. Mind the dark woods.",
    ], lang)
    write_json(os.path.join(DATA, "loot_table", "chests", OUTPOST + ".json"), {
        "type": "minecraft:chest",
        "pools": [
            {"rolls": 1, "entries": [item("minecraft:written_book", functions=roster)]},
            {"rolls": 1, "entries": [item("agartha:deepwheat_seeds", lo=2, hi=5)]},
            {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
                item("agartha:deep_bread", 5, 1, 3),
                item("agartha:deepwheat", 3, 2, 5),
                item("minecraft:torch", 4, 3, 8),
                item("agartha:spiritwood_log", 4, 2, 6),
                item("agartha:spiritwood_planks", 3, 4, 10),
                item("minecraft:string", 2, 1, 4),
                item("minecraft:coal", 3, 1, 4),
                item("minecraft:leather", 2, 1, 2),
            ]},
        ],
        "random_sequence": f"agartha:chests/{OUTPOST}",
    })


def merge_lang(additions):
    with open(LANG) as f:
        lang = json.load(f, object_pairs_hook=collections.OrderedDict)
    lang.update(additions)
    with open(LANG, "w") as f:
        f.write(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


def main():
    site = wayshrine_site()
    site.write(os.path.join(DATA, "structure", WAYSHRINE_SITE, WAYSHRINE_SITE + ".nbt"))
    lodge = outpost()
    lodge.write(os.path.join(DATA, "structure", OUTPOST, OUTPOST + ".nbt"))
    # Wayshrine sites are common (about one per 20 x 20 chunks), stay out of leyline node pools;
    # outposts are rare (one per 32 x 32) and keep off leylines entirely (§15.7).
    structure_files(WAYSHRINE_SITE, site.size, WAYSHRINE_BIOMES, 20, 6, 1847201153, "avoid_nodes")
    structure_files(OUTPOST, lodge.size, OUTPOST_BIOMES, 32, 12, 902114873, "avoid")
    lang = collections.OrderedDict()
    loot_tables(lang)
    merge_lang(lang)


if __name__ == "__main__":
    main()
