#!/usr/bin/env python3
"""Azure Caverns carver for inland surface biomes. Idempotent.

Minecraft picks a chunk's carvers from the biome at Y0. There, middle-weirdness land
(Azure Caverns' band, W -0.55..0.55) selects the surface biome above, so the
agartha:azure_caverns carver (Y55-95) listed only by Azure Caverns itself never ran. It is
added to every Agartha inland surface biome (and the Agartha filler copies). Vanilla
filler biomes (minecraft:*) cannot list it without changing the Overworld.
"""
import json
from pathlib import Path

DATA = Path(__file__).resolve().parents[1] / 'src/main/resources/data/agartha'
OCEANS = {'deep_ocean', 'warm_ocean', 'kelp_forest', 'ocean_shelf', 'coral_reef', 'icy_seas'}
COASTS = {'cliffs', 'snowy_cliffs', 'volcanic_cliffs', 'tropics_cliffs', 'snowy_beach', 'tropics_beach',
          'volcanic_beach', 'stony_shore', 'reefstrand', 'sunlit_shallows'}
CAVES = {'understory', 'azure_caverns', 'dreaming_deep'}
CARVER = 'agartha:azure_caverns'

def main():
    dim = json.loads((DATA / 'dimension/agartha.json').read_text())
    names = sorted({e['biome'].split(':')[1] for e in dim['generator']['biome_source']['biomes']
                    if e['biome'].startswith('agartha:')} - OCEANS - COASTS - CAVES)
    changed = 0
    for name in names:
        p = DATA / 'worldgen/biome' / f'{name}.json'
        d = json.loads(p.read_text())
        carvers = d.get('carvers', [])
        if isinstance(carvers, str): carvers = [carvers]
        if CARVER not in carvers:
            d['carvers'] = carvers + [CARVER]
            p.write_text(json.dumps(d, indent=2) + '\n'); changed += 1
    print(f'{changed} of {len(names)} inland surface biomes now carry {CARVER}.')

if __name__ == '__main__':
    main()
