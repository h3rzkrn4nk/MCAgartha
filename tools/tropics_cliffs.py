#!/usr/bin/env python3
"""Tropics Cliffs: the humid tropical sibling of Volcanic Cliffs on the coast band, plus a
wider Tropics Beach climate window. Idempotent; run feature_order.py --write afterwards.

Climate ranges for the whole coast band come from coast_band.py: Tropics Cliffs hold the
cliff side (E < 0) at T >= 0.52, H >= 0, Tropics Beach the shore side. The biome is
grassy headland over grey stone, sand at the waterline and in patches on top, with
shore palms, tall tropical grass and blossoms.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/agartha'
LANG = ROOT / 'src/main/resources/assets/agartha/lang/en_us.json'
ID = 'agartha:tropics_cliffs'

def load(p): return json.loads(p.read_text())
def put(p, d): p.write_text(json.dumps(d, indent=2) + '\n')

def biome():
    cliffs = load(DATA / 'worldgen/biome/cliffs.json')
    beach = load(DATA / 'worldgen/biome/tropics_beach.json')
    b = json.loads(json.dumps(cliffs))
    b['temperature'], b['downfall'] = 0.95, 0.85
    b['attributes'] = dict(beach['attributes'])
    b['attributes']['minecraft:audio/background_music'] = {'default': {'max_delay': 24000, 'min_delay': 12000,
        'sound': 'minecraft:music.overworld.sparse_jungle'}}
    b['effects'] = dict(beach['effects'], grass_color='#8fbf5a', foliage_color='#5fae5a')
    b['features'][9] = ['minecraft:glow_lichen', 'minecraft:patch_grass_plain', 'minecraft:patch_sugar_cane',
                        'agartha:tropics_giant_fern', 'agartha:flora_tall_tropical_grass',
                        'agartha:flora_shore_blossom_coral', 'agartha:flora_shore_blossom_cream', 'agartha:shore_palm']
    put(DATA / 'worldgen/biome/tropics_cliffs.json', b)

def dimension():
    # Climate ranges for the whole coast band live in coast_band.py.
    import sys; sys.path.insert(0, str(Path(__file__).resolve().parent))
    import coast_band
    coast_band.main()

def surface():
    """Grass over dirt over grey stone on the headlands; sand over sandstone at and below
    the waterline (Y < 110, sea level 105), with sandy patches on the tops."""
    p = DATA / 'worldgen/noise_settings/agartha.json'; d = load(p)
    seq = d['surface_rule']['sequence']
    def block(name): return {'type': 'minecraft:block', 'result_state': {'Name': name}}
    def low(then): return {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:not', 'invert': {
        'type': 'minecraft:y_above', 'anchor': {'absolute': 110}, 'surface_depth_multiplier': 0,
        'add_stone_depth': False}}, 'then_run': then}
    def patch(then): return {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:noise_threshold',
        'noise': 'minecraft:surface', 'min_threshold': -0.25, 'max_threshold': 0.25}, 'then_run': then}
    def rule(seq_): return {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:biome', 'biome_is': [ID]},
                            'then_run': {'type': 'minecraft:sequence', 'sequence': seq_}}
    layers = {1: [low(block('minecraft:sand')), patch(block('minecraft:sand')), block('minecraft:grass_block')],
              2: [low(block('minecraft:sand')), patch(block('minecraft:sand')), block('minecraft:dirt')],
              3: [low(block('minecraft:sandstone')), patch(block('minecraft:sandstone')),
                  block('agartha:agartha_stone_grey')]}
    for layer, body in layers.items():
        rules = seq[layer]['then_run']['sequence']
        rules[:] = [r for r in rules if r.get('if_true', {}).get('biome_is') != [ID]]
        at = next(i for i, r in enumerate(rules) if r.get('if_true', {}).get('biome_is') == ['agartha:cliffs'])
        rules.insert(at, rule(body))
    put(p, d)

def tags_and_lang():
    p = DATA / 'tags/worldgen/biome/has_ores.json'; d = load(p)
    if ID not in d['values']: d['values'].append(ID)
    put(p, d)
    lang = load(LANG); lang['biome.agartha.tropics_cliffs'] = 'Tropics Cliffs'
    LANG.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + '\n')

if __name__ == '__main__':
    biome(); dimension(); surface(); tags_and_lang()
    print('Tropics Cliffs written; run feature_order.py --write.')
