#!/usr/bin/env python3
"""Agartha copies of the vanilla filler biomes that carry trees.

The dimension mixes vanilla biomes (taiga, forest, savanna...) into the climate grid.
Their vanilla tree features cannot be changed without changing the Overworld, so each
tree-bearing filler is copied from the pinned vanilla JAR as agartha:<name>. In the copy,
the vanilla tree feature is replaced by suitable Agartha tree families plus a thinner
vanilla tree background (the same agartha:vanilla_tree_background feature the native
biomes use). Everything else (effects, spawns, carvers, other features) stays vanilla.

The dimension's biome list and the noise settings' surface-rule biome conditions are
switched from minecraft:<name> to agartha:<name>; lang entries are added. Treeless
fillers (desert, stony_peaks, badlands, snowy_slopes) remain vanilla biomes.

Run feature_order.py --write afterwards: the copies share features with native biomes.
"""
import json, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'src/main/resources/data/agartha'
JAR = ROOT / 'build/moddev/artifacts/minecraft-patched-26.1.2.129.jar'
LANG = ROOT / 'src/main/resources/assets/agartha/lang/en_us.json'

# name: (Agartha families [(family, noise_to_count_ratio, rarity)],
#        vanilla background ([(tree, weight)], ratio, rarity)).
# Ratio 1 is about one Agartha tree per chunk; the background (offset .3) is about
# 0.45 trees per chunk per ratio unit. Vanilla forests place ~10 trees per chunk.
FILLERS = {
    'snowy_taiga': ([('frostpine', 5, 1)], ([('minecraft:spruce', 3), ('minecraft:pine', 1)], 3, 1)),
    'taiga': ([('frostpine', 3, 1), ('cragpine', 2, 1)], ([('minecraft:spruce', 2), ('minecraft:pine', 1)], 3, 1)),
    'old_growth_spruce_taiga': ([('cloudcedar', 4, 1)], ([('minecraft:mega_spruce', 1), ('minecraft:spruce', 2)], 3, 1)),
    'grove': ([('frostpine', 4, 1)], ([('minecraft:spruce', 1)], 2, 1)),
    'windswept_hills': ([('cragpine', 1, 1), ('galewood', 1, 1)], ([('minecraft:spruce', 1), ('minecraft:oak', 1)], 1, 1)),
    'plains': ([('goldenash', 1, 4)], ([('minecraft:oak', 1)], 1, 6)),
    'forest': ([('crimsonmaple', 3, 1), ('moonbirch', 2, 1)],
               ([('minecraft:oak', 2), ('minecraft:birch', 2), ('minecraft:fancy_oak', 1)], 4, 1)),
    'birch_forest': ([('moonbirch', 5, 1)], ([('minecraft:birch', 1)], 3, 1)),
    'savanna': ([('galewood', 1, 1), ('goldenash', 1, 2)], ([('minecraft:acacia', 1)], 1, 1)),
    'wooded_badlands': ([('cinderthorn', 2, 1), ('bonewood', 1, 1)], ([('minecraft:oak', 1)], 2, 1)),
    'sparse_jungle': ([('bloomwillow', 2, 1)], ([('minecraft:jungle_tree', 2), ('minecraft:jungle_bush', 3)], 2, 1)),
    'mangrove_swamp': ([('mire', 3, 1)], ([('minecraft:mangrove', 2), ('minecraft:tall_mangrove', 1)], 4, 1)),
}
TITLES = {'old_growth_spruce_taiga': 'Old Growth Spruce Taiga', 'windswept_hills': 'Windswept Hills'}

def put(p, d):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(d, indent=2) + '\n')

def placement(ratio, rarity, offset, heightmap):
    out = [{'type': 'minecraft:noise_based_count', 'noise_to_count_ratio': ratio, 'noise_factor': .2, 'noise_offset': offset},
           {'type': 'minecraft:in_square'},
           {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
           {'type': 'minecraft:heightmap', 'heightmap': heightmap}, {'type': 'minecraft:biome'}]
    return out + ([{'type': 'minecraft:rarity_filter', 'chance': rarity}] if rarity > 1 else [])

def growth(fam):
    # Older families use <family>_growth; the newer ones name it flora_<family>_trees.
    cf = DATA / 'worldgen/configured_feature'
    name = f'{fam}_growth' if (cf / f'{fam}_growth.json').exists() else f'flora_{fam}_trees'
    assert (cf / f'{name}.json').exists(), fam
    return 'agartha:' + name

def main():
    jar = zipfile.ZipFile(JAR)
    for name, (families, (mix, ratio, rarity)) in FILLERS.items():
        biome = json.loads(jar.read(f'data/minecraft/worldgen/biome/{name}.json'))
        trees = [f for f in biome['features'][9] if isinstance(f, str) and f.startswith('minecraft:trees_')]
        assert len(trees) == 1, (name, trees)
        added = []
        for fam, fam_ratio, fam_rarity in families:
            pid = f'filler_{name}_{fam}_trees'
            put(DATA / 'worldgen/placed_feature' / f'{pid}.json',
                {'feature': growth(fam), 'placement': placement(fam_ratio, fam_rarity, .5, 'WORLD_SURFACE_WG')})
            added.append('agartha:' + pid)
        bg = f'vanilla_tree_background_{name}'
        put(DATA / 'worldgen/configured_feature' / f'{bg}.json', {'type': 'agartha:vanilla_tree_background',
            'config': {'trees': [{'feature': f, 'weight': w} for f, w in mix]}})
        # MOTION_BLOCKING_NO_LEAVES: from WORLD_SURFACE_WG origins land on Agartha canopies.
        put(DATA / 'worldgen/placed_feature' / f'{bg}.json',
            {'feature': 'agartha:' + bg, 'placement': placement(ratio, rarity, .3, 'MOTION_BLOCKING_NO_LEAVES')})
        added.append('agartha:' + bg)
        i = biome['features'][9].index(trees[0])
        biome['features'][9][i:i + 1] = added
        # Shore dips below sea level stay dry without the shared sea fill (see ShallowOceanFillFeature).
        biome['features'][8].insert(0, 'agartha:shallow_ocean_fill')
        put(DATA / 'worldgen/biome' / f'{name}.json', biome)

    ids = {f'minecraft:{n}': f'agartha:{n}' for n in FILLERS}
    dim_path = DATA / 'dimension/agartha.json'
    dim = json.loads(dim_path.read_text())
    for entry in dim['generator']['biome_source']['biomes']:
        entry['biome'] = ids.get(entry['biome'], entry['biome'])
    put(dim_path, dim)

    ns_path = DATA / 'worldgen/noise_settings/agartha.json'
    ns = json.loads(ns_path.read_text())
    def walk(node):
        if isinstance(node, dict):
            if node.get('type') == 'minecraft:biome' and 'biome_is' in node:
                node['biome_is'] = [ids.get(b, b) for b in node['biome_is']]
            for v in node.values(): walk(v)
        elif isinstance(node, list):
            for v in node: walk(v)
    walk(ns)
    put(ns_path, ns)

    lang = json.loads(LANG.read_text())
    for n in FILLERS:
        lang.setdefault(f'biome.agartha.{n}', TITLES.get(n, n.replace('_', ' ').title()))
    LANG.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + '\n')
    print(f'{len(FILLERS)} filler biomes copied with Agartha trees.')
    # The copies are rebuilt from the JAR: re-add the Azure Caverns carver.
    import cave_carvers; cave_carvers.main()

if __name__ == '__main__':
    main()
