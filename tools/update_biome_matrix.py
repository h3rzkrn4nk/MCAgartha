#!/usr/bin/env python3
"""Refresh the matrix inventory after approved climate/feature edits.
Retain authored terrain/neighbor notes; source ranges and feature IDs come from
their corresponding dimension/biome resources.
"""
import json
from pathlib import Path
BASE=Path(__file__).resolve().parents[1]
R=BASE/'src/main/resources/data/agartha'
P=BASE/'docs/Agartha Biome Matrix.md'
entries=json.loads((R/'dimension/agartha.json').read_text())['generator']['biome_source']['biomes']
lines=P.read_text().splitlines()
def fmt(value):
    return '…'.join(fmt(v) for v in value) if isinstance(value,list) else f'{value:g}'
existing={int(line.split('|')[1]) for line in lines
          if line.startswith('| ') and line.split('|')[1].strip().isdigit()}
notes={
    'alpine_meadows':('high; grassy alpine shoulders','Mistwood, Frostspire Ranges, Jagged Peaks'),
    'jagged_peaks':('high; snowy stone summits','Frostspire Ranges, Alpine Meadows'),
    'crystal_highlands':('high; calcite ridges and amethyst outcrops','Alpine Meadows, Woodland Edge, Cloudbreak Highlands')}
insert=max(i for i,line in enumerate(lines) if line.startswith('| ') and line.split('|')[1].strip().isdigit())+1
for index,entry in enumerate(entries):
    if index in existing:continue
    name=entry['biome'].split(':')[1]
    terrain,neighbors=notes.get(name,('see biome resource','see climate ranges'))
    row=f'| {index} | [{name}](../src/main/resources/data/agartha/worldgen/biome/{name}.json) |'
    row+=' 0 |'*7+f' {terrain} | {neighbors} | |'
    lines.insert(insert,row);insert+=1
for i,line in enumerate(lines):
    if not line.startswith('| ') or not line.split('|')[1].strip().isdigit():continue
    cells=line.split('|');entry=entries[int(cells[1])];params=entry['parameters'];name=entry['biome'].split(':')[1]
    for column,key in enumerate(['temperature','humidity','continentalness','erosion','depth','weirdness','offset'],3):
        cells[column]=' '+fmt(params[key])+' '
    if name.endswith('cliffs'):cells[10]=' high; coastal cliff '
    if name=='woodland_edge':cells[10]=' high; inland highland edge '
    biome=json.loads((R/'worldgen/biome'/f'{name}.json').read_text())
    features=[f.split(':')[1] for step,fs in enumerate(biome['features']) if step!=6 for f in fs]
    cells[12]=' '+', '.join(features)+' ';lines[i]='|'.join(cells)
P.write_text('\n'.join(lines)+'\n')
