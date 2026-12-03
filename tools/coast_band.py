#!/usr/bin/env python3
"""Coast band (C -0.40..-0.35): about half cliffs, half beach/shore, in every climate.
Idempotent; owns every coast-band entry in dimension/agartha.json.

Erosion is roughly centred on 0: E < SPLIT is cliff coast, E >= SPLIT beach/shore. Each side
tiles temperature x humidity exactly once (offset 0), so no point of the band falls back
to nearest climate. Before this, Cliffs (offset 0) won every gap by fallback: temperate
coasts were mostly cliffs while cold, hot and tropical coasts were mostly beach.

The cliff terrain follows the biome source's own cliff margin (CoastCliffMarginDensity),
so moving these ranges moves the headlands with them.
"""
import json
from pathlib import Path

DIM = Path(__file__).resolve().parents[1] / 'src/main/resources/data/agartha/dimension/agartha.json'
COAST = ('snowy_cliffs', 'cliffs', 'volcanic_cliffs', 'tropics_cliffs', 'snowy_beach', 'sunlit_shallows',
         'stony_shore', 'reefstrand', 'tropics_beach', 'volcanic_beach')
SPLIT = -0.05   # erosion leans slightly low on coasts; -0.05 lands near 50/50
COLD, WARM, TROPIC, HOT = -0.1, 0.44, 0.52, 0.68   # temperature edges
HUMID, TROPIC_HUMID = 0.2, 0.0                       # humidity edges

CLIFF_SIDE = [   # biome, temperature, humidity
    ('snowy_cliffs', [-1.0, COLD], [-1.0, 1.0]),
    ('cliffs', [COLD, TROPIC], [-1.0, 1.0]),
    ('cliffs', [TROPIC, HOT], [-1.0, TROPIC_HUMID]),
    ('volcanic_cliffs', [HOT, 1.0], [-1.0, TROPIC_HUMID]),
    ('tropics_cliffs', [TROPIC, 1.0], [TROPIC_HUMID, 1.0]),
]
SHORE_SIDE = [
    ('snowy_beach', [-1.0, COLD], [-1.0, 1.0]),
    ('sunlit_shallows', [COLD, WARM], [HUMID, 1.0]),
    ('stony_shore', [COLD, WARM], [-1.0, HUMID]),
    ('reefstrand', [WARM, TROPIC], [HUMID, 1.0]),
    ('stony_shore', [WARM, TROPIC], [-1.0, HUMID]),
    ('tropics_beach', [TROPIC, 1.0], [TROPIC_HUMID, 1.0]),
    ('stony_shore', [TROPIC, HOT], [-1.0, TROPIC_HUMID]),
    ('volcanic_beach', [HOT, 1.0], [-1.0, TROPIC_HUMID]),
]

def coast_entry(e):
    c = e['parameters']['continentalness']
    return e['biome'].split(':')[1] in COAST and c[0] >= -0.4 and c[1] <= -0.35

def main():
    d = json.loads(DIM.read_text())
    entries = d['generator']['biome_source']['biomes']
    at = next(i for i, e in enumerate(entries) if coast_entry(e))
    entries[:] = [e for e in entries if not coast_entry(e)]
    new = []
    for side, erosion in ((CLIFF_SIDE, [-1.0, SPLIT]), (SHORE_SIDE, [SPLIT, 1.0])):
        for name, t, h in side:
            new.append({'biome': 'agartha:' + name, 'parameters': {
                'temperature': t, 'humidity': h, 'continentalness': [-0.4, -0.35], 'erosion': erosion,
                'weirdness': [-1.0, 1.0], 'depth': [0.0, 1.0], 'offset': 0.0}})
    entries[at:at] = new
    DIM.write_text(json.dumps(d, indent=2) + '\n')
    print(f'Coast band written: {len(new)} entries, split at E {SPLIT}.')

if __name__ == '__main__':
    main()
