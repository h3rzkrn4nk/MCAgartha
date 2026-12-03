#!/usr/bin/env python3
"""Bigger hot, dry land; smaller Badlands. Idempotent.

The hot-dry band starts at T 0.60 instead of 0.68: Savanna gives up T 0.60..0.68, and
Badlands, Wooded Badlands, Sunscorch Scrub and Ember Basin extend down to 0.60.
Badlands (offset 0.25) shrink to the middle erosion strip where others claim the ends:
Volcano (offset 0) now takes T >= 0.66, E <= -0.10, and Sunscorch Scrub (offset 0) takes
E >= 0.20. Outside Volcano's continentalness/weirdness window Badlands still fill in.
Keep in step with the Volcano guard in AgarthaBiomeSource (T .64, E -.05),
volcano_region in generate_terrain.py and the T threshold in volcano_blend.json (.64).
"""
import json
from pathlib import Path

DIM = Path(__file__).resolve().parents[1] / 'src/main/resources/data/agartha/dimension/agartha.json'
HOT = 0.60

def main():
    d = json.loads(DIM.read_text())
    for e in d['generator']['biome_source']['biomes']:
        name, q = e['biome'].split(':')[1], e['parameters']
        if name == 'savanna': q['temperature'] = [0.42, HOT]
        if name in ('badlands', 'wooded_badlands', 'ember_basin'): q['temperature'] = [HOT, 1.0]
        if name == 'sunscorch_scrub': q['temperature'], q['erosion'] = [HOT, 1.0], [0.2, 1.0]
        if name == 'volcano': q['temperature'], q['erosion'] = [0.66, 1.0], [-1.0, -0.1]
    DIM.write_text(json.dumps(d, indent=2) + '\n')
    print('Hot-dry band written.')

if __name__ == '__main__':
    main()
