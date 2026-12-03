#!/usr/bin/env python3
"""Background music for the Agartha dimension, from the vanilla Minecraft playlist.

The dimension type plays the general overworld playlist (music.game, creative music in
creative mode). Native Agartha biomes add the vanilla biome track that fits them, like
vanilla biomes do; biomes not listed (oceans, beaches, plains-like) play the general
playlist. The vanilla filler copies keep the music of the vanilla biome they copy.
Idempotent.
"""
import json
from pathlib import Path

DATA = Path(__file__).resolve().parents[1] / 'src/main/resources/data/agartha'
KEY = 'minecraft:audio/background_music'

def track(sound): return {'max_delay': 24000, 'min_delay': 12000, 'sound': sound}

MUSIC = {
    'alpine_meadows': 'overworld.meadow', 'cloudbreak_highlands': 'overworld.meadow',
    'hot_springs': 'overworld.meadow', 'windward_steppe': 'overworld.meadow',
    'auroral_den': 'overworld.grove', 'frost_heath': 'overworld.snowy_slopes',
    'snowy_cliffs': 'overworld.snowy_slopes', 'frostspire_ranges': 'overworld.frozen_peaks',
    'jagged_peaks': 'overworld.jagged_peaks', 'cliffs': 'overworld.stony_peaks',
    'crystal_highlands': 'overworld.stony_peaks', 'volcanic_cliffs': 'overworld.stony_peaks',
    'canyon': 'overworld.badlands', 'sunscorch_scrub': 'overworld.desert',
    'volcano': 'nether.basalt_deltas', 'ember_basin': 'nether.basalt_deltas',
    'azure_caverns': 'overworld.dripstone_caves', 'understory': 'overworld.lush_caves',
    'dreaming_deep': 'overworld.deep_dark', 'dreaming_expanse': 'overworld.cherry_grove',
    'mystic_grove': 'overworld.cherry_grove', 'lush_forest': 'overworld.flower_forest',
    'mistwood': 'overworld.forest', 'ominous_woods': 'overworld.forest',
    'woodland_edge': 'overworld.forest', 'foggy_hills': 'overworld.old_growth_taiga',
    'sadistic_swamp': 'overworld.swamp', 'sadistic_swamp_hills': 'overworld.swamp',
    'verdant_canopy': 'overworld.jungle', 'tropics': 'overworld.sparse_jungle',
    'tropics_cliffs': 'overworld.sparse_jungle',
}

def put(p, d): p.write_text(json.dumps(d, indent=2) + '\n')

def main():
    p = DATA / 'dimension_type/agartha.json'; d = json.loads(p.read_text())
    d['attributes'][KEY] = {'creative': track('minecraft:music.creative'), 'default': track('minecraft:music.game')}
    put(p, d)
    for name, sound in MUSIC.items():
        p = DATA / 'worldgen/biome' / f'{name}.json'; d = json.loads(p.read_text())
        d.setdefault('attributes', {})[KEY] = {'default': track('minecraft:music.' + sound)}
        put(p, d)
    print(f'Dimension playlist set; {len(MUSIC)} biomes given a biome track.')

if __name__ == '__main__':
    main()
