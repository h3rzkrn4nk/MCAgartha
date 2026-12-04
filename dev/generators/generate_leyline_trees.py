#!/usr/bin/env python3
"""Larger "_large" shapes of every laced configured tree, grown on and near leylines
(LeylineGrowth.large). Trunks are half again as tall, crowns one block wider and 75% of
logs and leaves laced (45% on ordinary laced trees); vanilla codec limits are respected. Re-run after changing a laced tree.
"""
import copy, glob, json
from pathlib import Path

CF = Path(__file__).resolve().parents[2] / 'src/main/resources/data/agartha/worldgen/configured_feature'


def grow_int(value, add, cap):
    if isinstance(value, int):
        return min(cap, value + add) if value > 0 else value
    if isinstance(value, dict) and value.get('type') == 'minecraft:uniform':
        value = dict(value)
        value['min_inclusive'] = min(cap, value['min_inclusive'] + add)
        value['max_inclusive'] = min(cap, value['max_inclusive'] + add)
    elif isinstance(value, dict) and value.get('type') == 'minecraft:constant':
        value = dict(value, value=min(cap, value['value'] + add))
    return value


LACED_SHARE = 75  # percent of laced blocks in a leyline tree's weighted log and leaf mixes


def more_laced(provider):
    """Raise the laced share of a weighted log/leaf mix (normal trees: 45%)."""
    if isinstance(provider, dict) and provider.get('type') == 'minecraft:weighted_state_provider':
        for entry in provider['entries']:
            entry['weight'] = LACED_SHARE if 'laced' in entry['data']['Name'] else 100 - LACED_SHARE


def enlarge(tree):
    c = tree['config']
    for key in ('trunk_provider', 'foliage_provider'):
        more_laced(c.get(key))
    trunk = c['trunk_placer']
    trunk['base_height'] = min(32, round(trunk['base_height'] * 1.5) + 1)
    for k in ('height_rand_a', 'height_rand_b'):
        if k in trunk:
            trunk[k] = min(24, trunk[k] + (trunk[k] + 1) // 2)
    foliage = c['foliage_placer']
    if 'radius' in foliage:
        foliage['radius'] = grow_int(foliage['radius'], 1, 16)
    for k in ('height', 'foliage_height'):
        if isinstance(foliage.get(k), int):
            foliage[k] = min(16, foliage[k] + 1)
    if 'crown_height' in foliage:
        foliage['crown_height'] = grow_int(foliage['crown_height'], 3, 24)
    return tree


written = 0
for f in sorted(glob.glob(str(CF / '*laced*.json'))):
    if f.endswith('_large.json'):
        continue
    tree = json.loads(Path(f).read_text())
    if tree['type'] != 'minecraft:tree':
        continue
    out = Path(f[:-5] + '_large.json')
    if f.endswith('_laced_duskwood_tree.json') and tree['config']['foliage_placer']['type'] == 'minecraft:blob_foliage_placer':
        tree['config']['foliage_placer']['type'] = 'agartha:duskwood_blob'
    out.write_text(json.dumps(enlarge(copy.deepcopy(tree)), indent=2) + '\n')
    written += 1
print(f'{written} large laced trees')
