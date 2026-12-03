#!/usr/bin/env python3
"""Biome-specific vegetation density: Verdant Canopy undergrowth, small great trees, and
the sparser Tropics fern layer. Idempotent; generate_flora.py calls apply() before it
re-sorts feature lists, and it can be run on its own (then run feature_order.py --write).

Shared placed features (giant_fern, vanilla grass patches) are used by several biomes,
so per-biome densities get their own placed features instead of editing shared ones.
"""
import json
from pathlib import Path

D = Path(__file__).resolve().parents[1] / 'src/main/resources/data/agartha/worldgen'

def load(p): return json.loads(p.read_text())
def put(p, d):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(d, indent=2) + '\n')

def patch(feature, count, tries, spread=7):
    """Vanilla-style plant patch: `count` centres per chunk, `tries` plants around each."""
    return {'feature': feature, 'placement': [
        {'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:heightmap', 'heightmap': 'MOTION_BLOCKING'}, {'type': 'minecraft:biome'},
        {'type': 'minecraft:count', 'count': tries},
        {'type': 'minecraft:random_offset',
         'xz_spread': {'type': 'minecraft:trapezoid', 'min': -spread, 'max': spread, 'plateau': 0},
         'y_spread': {'type': 'minecraft:trapezoid', 'min': -3, 'max': 3, 'plateau': 0}},
        {'type': 'minecraft:block_predicate_filter',
         'predicate': {'type': 'minecraft:matching_block_tag', 'tag': 'minecraft:air'}}]}

def tree(feature, ratio, offset=.5, sapling='minecraft:jungle_sapling'):
    return {'feature': feature, 'placement': [
        {'type': 'minecraft:noise_based_count', 'noise_to_count_ratio': ratio, 'noise_factor': .2, 'noise_offset': offset},
        {'type': 'minecraft:in_square'}, {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
        {'type': 'minecraft:heightmap', 'heightmap': 'MOTION_BLOCKING_NO_LEAVES'}, {'type': 'minecraft:biome'},
        {'type': 'minecraft:block_predicate_filter',
         'predicate': {'type': 'minecraft:would_survive', 'state': {'Name': sapling, 'Properties': {'stage': '0'}}}}]}

def small_great_tree():
    """A young great tree: the same wood, leaves, lanternfruit and vines on a single
    9-14 block trunk with a compact crown, filling the gap under the giants."""
    big = load(D / 'configured_feature/great_tree_tree.json')
    cfg = json.loads(json.dumps(big['config']))
    cfg['trunk_placer'] = {'type': 'minecraft:straight_trunk_placer', 'base_height': 9, 'height_rand_a': 3, 'height_rand_b': 2}
    cfg['foliage_placer'] = {'type': 'minecraft:blob_foliage_placer', 'radius': 3, 'offset': 0, 'height': 4}
    cfg['minimum_size'] = {'type': 'minecraft:two_layers_feature_size', 'limit': 1, 'lower_size': 0, 'upper_size': 1}
    cfg['decorators'] = [x for x in cfg['decorators'] if x['type'] != 'minecraft:trunk_vine']
    return {'type': 'minecraft:tree', 'config': cfg}

def surface(feature, placement):
    return {'feature': feature, 'placement': placement + [{'type': 'minecraft:in_square'},
        {'type': 'minecraft:heightmap', 'heightmap': 'MOTION_BLOCKING_NO_LEAVES'}, {'type': 'minecraft:biome'}]}

def set_features(biome, step, remove=(), replace=None, add=(), front=()):
    p = D / 'biome' / f'{biome}.json'
    d = load(p)
    fs = [f for f in d['features'][step] if f not in remove]
    for old, new in (replace or {}).items():
        fs = [new if f == old else f for f in fs]
    fs += [f for f in add if f not in fs]
    fs = [f for f in front if f in fs] + [f for f in fs if f not in front]
    d['features'][step] = fs
    put(p, d)

def apply():
    put(D / 'configured_feature/great_tree_small_tree.json', small_great_tree())
    put(D / 'placed_feature/verdant_small_great_trees.json', tree('agartha:great_tree_small_tree', 16))
    # Impenetrable thicket: a flat ~28 jungle bushes per chunk between the trees.
    bushes = tree('minecraft:jungle_bush', 10, .5, 'minecraft:oak_sapling')
    bushes['placement'][0] = {'type': 'minecraft:count', 'count': 28}
    put(D / 'placed_feature/verdant_jungle_bushes.json', bushes)
    # Undergrowth: ferns, tall grass and bushes under the canopy, much denser than the
    # shared vanilla patches (patch_large_fern is 1 in 5 chunks, tall grass 1 in 32).
    put(D / 'placed_feature/verdant_large_fern.json', patch('minecraft:large_fern', 3, 64))
    put(D / 'placed_feature/verdant_tall_grass.json', patch('minecraft:tall_grass', 3, 64))
    put(D / 'placed_feature/verdant_bush.json', patch('minecraft:bush', 2, 24, 5))
    giant = load(D / 'placed_feature/giant_fern.json')
    verdant_fern = json.loads(json.dumps(giant)); verdant_fern['placement'][0]['count'] = 40
    tropics_fern = json.loads(json.dumps(giant)); tropics_fern['placement'][0]['count'] = 6
    put(D / 'placed_feature/verdant_giant_fern.json', verdant_fern)
    put(D / 'placed_feature/tropics_giant_fern.json', tropics_fern)
    set_features('verdant_canopy', 9, replace={'agartha:giant_fern': 'agartha:verdant_giant_fern'},
                 add=['agartha:verdant_large_fern', 'agartha:verdant_tall_grass', 'agartha:verdant_bush',
                      'agartha:verdant_jungle_bushes', 'agartha:verdant_small_great_trees'],
                 # Trees first: giant ferns and other ground plants are not replaceable by
                 # trees, so when they came first most canopy trees found no room
                 # (great trees 5 of 159, vanilla jungle trees 343 of 714).
                 front=['agartha:flora_great_tree_trees', 'agartha:vanilla_tree_background_verdant_canopy',
                        'agartha:verdant_small_great_trees', 'agartha:verdant_jungle_bushes'])
    # Dreaming Expanse: dreamcaps on the open surface, the giant 2x2 caps scattered and
    # the small single-stem variant in loose groups. They bypass the habitat wrapper,
    # which keeps Dreaming Deep dreamcaps below Y90.
    small = load(D / 'configured_feature/dreamcap_tree.json'); small['config']['foliage_radius'] = 2
    put(D / 'configured_feature/dreamcap_small_tree.json', small)
    put(D / 'placed_feature/dreaming_expanse_dreamcaps.json',
        surface('agartha:dreamcap_tree', [{'type': 'minecraft:rarity_filter', 'chance': 3}]))
    put(D / 'placed_feature/dreaming_expanse_small_dreamcaps.json',
        surface('agartha:dreamcap_small_tree', [{'type': 'minecraft:noise_based_count', 'noise_to_count_ratio': 2,
                                                 'noise_factor': .2, 'noise_offset': .3}]))
    # Azure Caverns: a small single-stem azurecap between the giant ones, on cave floors.
    # The habitat wrapper (cave depth, sturdy floor) is the same as for the giants.
    small = load(D / 'configured_feature/azurecap_tree.json'); small['config']['foliage_radius'] = 2
    put(D / 'configured_feature/azurecap_small_tree.json', small)
    put(D / 'configured_feature/flora_azurecap_small_trees.json',
        {'type': 'agartha:habitat_tree', 'config': {'family': 'azurecap', 'feature': 'agartha:azurecap_small_tree'}})
    put(D / 'placed_feature/azure_caverns_small_azurecaps.json', {'feature': 'agartha:flora_azurecap_small_trees',
        'placement': [{'type': 'minecraft:count_on_every_layer', 'count': 6}, {'type': 'minecraft:biome'}]})
    set_features('azure_caverns', 9, add=['agartha:azure_caverns_small_azurecaps'])
    set_features('dreaming_expanse', 9, add=['agartha:dreaming_expanse_dreamcaps', 'agartha:dreaming_expanse_small_dreamcaps'])
    set_features('tropics', 9, replace={'agartha:giant_fern': 'agartha:tropics_giant_fern'})

if __name__ == '__main__':
    apply()
    print('Biome vegetation placements written; run feature_order.py --write.')
