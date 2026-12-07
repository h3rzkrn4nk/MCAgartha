#!/usr/bin/env python3
"""Static identifier/resource audit, not a gameplay test suite.

Uses the resolved 26.1.2 vanilla jar to verify built-in IDs. Reports unconsumed
floral assets explicitly rather than pretending every texture is implemented.
"""
import json
import argparse
import re
import zipfile
from pathlib import Path
from collections import defaultdict
from functools import lru_cache

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--check',action='store_true',help='Validate without writing a report')
args=parser.parse_args()

BASE=Path(__file__).resolve().parents[1]
R=BASE/'src/main/resources'
V=zipfile.ZipFile(Path.home()/'.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar')
vanilla=set(V.namelist()); errors=[]; counts=defaultdict(int); used=set()
def fail(message): errors.append(message)
def load(p): return json.loads(p.read_text())
for p in R.rglob('*'):
    if p.suffix=='.json' or p.name.endswith('.mcmeta'):
        try: load(p); counts['json']+=1
        except Exception as e: fail(f'{p.relative_to(BASE)}: {e}')
def exists(path): return (R/path).exists() or path in vanilla
def idpath(id,kind,namespace='assets',suffix='.json'):
    ns,name=id.split(':',1) if ':' in id else ('minecraft',id)
    return f'{namespace}/{ns}/{kind}/{name}{suffix}'
def check(id,kind,origin,namespace='assets',suffix='.json'):
    if id.startswith('#'): return
    path=idpath(id,kind,namespace,suffix)
    if not exists(path): fail(f'{origin}: missing {kind} {id}')
    else: used.add(path)
def walk(d):
    yield d
    if isinstance(d,dict):
        for v in d.values(): yield from walk(v)
    elif isinstance(d,list):
        for v in d: yield from walk(v)

# Check dispatched worldgen type IDs against this project's resolved version.
# Valid resource references alone do not prove that the registry codecs can load.
S=zipfile.ZipFile(BASE/'build/moddev/artifacts/minecraft-patched-26.1.2.129-sources.jar')
def registered_types(source):
    return {'minecraft:'+name for name in re.findall(r'register\(\s*"([a-z0-9_]+)"',S.read(source).decode())}
feature_types=registered_types('net/minecraft/world/level/levelgen/feature/Feature.java')
placement_types=registered_types('net/minecraft/world/level/levelgen/placement/PlacementModifierType.java')
custom=(BASE/'src/main/java/dev/agartha/world/AgarthaWorldgenFeatures.java').read_text()
feature_types.update('agartha:'+name for name in re.findall(r'FEATURES.register\("([a-z0-9_]+)"',custom))
for families in re.findall(r'for \(String family : new String\[\]\{([^}]+)\}\)',custom):
    feature_types.update('agartha:'+family+'_growth' for family in re.findall(r'"([a-z0-9_]+)"',families))
for kind in ['configured_feature','placed_feature']:
    for p in (R/'data/agartha/worldgen'/kind).glob('*.json'):
        for node in walk(load(p)):
            if not isinstance(node,dict):continue
            if 'config' in node and node.get('type') not in feature_types:
                fail(f'{p.name}: unknown feature type {node.get("type")}')
            for modifier in node.get('placement',[]):
                if modifier.get('type') not in placement_types:
                    fail(f'{p.name}: unknown placement modifier type {modifier.get("type")}')

for p in (R/'assets/agartha').rglob('*.json'):
    d=load(p); origin=str(p.relative_to(R))
    if '/models/' in origin:
        if 'parent' in d: check(d['parent'],'models',origin)
        for texture in d.get('textures',{}).values():
            check(texture,'textures',origin,suffix='.png')
    if '/blockstates/' in origin or '/items/' in origin:
        for node in walk(d):
            if isinstance(node,dict) and isinstance(node.get('model'),str): check(node['model'],'models',origin)
            if isinstance(node,dict) and isinstance(node.get('base'),str): check(node['base'],'models',origin)

manifest=load(BASE/'docs/flora-resource-manifest.json')
for n in manifest:
    for kind in ['blockstates','items']:
        if kind=='items' and manifest[n].get('block_only'): continue
        if not (R/'assets/agartha'/kind/(n+'.json')).exists(): fail(f'{n}: missing {kind}')
    if not (R/'data/agartha/loot_table/blocks'/(n+'.json')).exists(): fail(f'{n}: missing block loot')
    counts['flora_chains']+=1

for p in (R/'data/agartha/worldgen/biome').glob('*.json'):
    d=load(p); origin=p.name
    for f in sum(d['features'],[]): check(f,'worldgen/placed_feature',origin,'data')
    for c in d['carvers']: check(c,'worldgen/configured_carver',origin,'data')
    counts['biomes']+=1
for p in (R/'data/agartha/worldgen/placed_feature').glob('*.json'):
    d=load(p)
    if isinstance(d['feature'],str): check(d['feature'],'worldgen/configured_feature',p.name,'data')
# Palm saplings must share the custom frond generator, not the generic template
# used while authoring other wood families. Guard against generator regression.
for family in ['palm','amber_laced_palm']:
    p=R/'data/agartha/worldgen/configured_feature'/(family+'_tree.json')
    if load(p)['type']!='agartha:'+family+'_growth':
        fail(f'{family}: sapling growth bypasses the Agartha palm generator')
for kind in ['recipe','loot_table']:
    for p in (R/'data/agartha'/kind).rglob('*.json'):
        for node in walk(load(p)):
            if not isinstance(node,dict):continue
            if node.get('type')=='minecraft:item' and isinstance(node.get('name'),str): check(node['name'],'items',p.name)
            if isinstance(node.get('result'),dict) and isinstance(node['result'].get('id'),str): check(node['result']['id'],'items',p.name)
for family in {**load(R/'wood_sets.json'),**load(R/'wood_sets_new_all.json')}:
    # 26.2 draws the sign board as a block model; the edit screen has its own picture.
    for path in [f'assets/agartha/textures/block/{family}_sign.png',f'assets/agartha/textures/gui/signs/{family}.png']:
        if not exists(path): fail(f'{family}: missing sign texture {path}')
        else:used.add(path)
    chest=f'assets/agartha/textures/entity/chest/{family}.png'
    if not exists(chest):fail(f'{family}: missing single chest entity texture')
    else:used.add(chest)
# The laced masks must reach actual model elements, including through vanilla's
# unqualified parent names. A texture merely existing is not glow support.
for family,wood in load(R/'wood_sets.json').items():
    if not wood['laced_of']:continue
    for name in [wood['log'],wood['stripped'],wood['leaves'],family+'_wood',wood['stripped'].replace('_log','_wood')]:
        state=load(R/'assets/agartha/blockstates'/(name+'.json'))
        for variant in state['variants'].values():
            path=R/idpath(variant['model'],'models')
            if path.exists() and not any(e.get('light_emission',0)>0 for e in load(path).get('elements',[])):
                fail(f'{name}: laced emissive mask is absent from {variant["model"]}')
        counts['laced_glow_models']+=1
for p in (R/'data/agartha/worldgen/configured_feature').glob('*.json'):
    for node in walk(load(p)):
        if isinstance(node,dict) and isinstance(node.get('feature'),str):
            check(node['feature'],'worldgen/configured_feature' if load(p).get('type') in ('agartha:vanilla_tree_background','agartha:habitat_tree') else 'worldgen/placed_feature',p.name,'data')
        if isinstance(node,dict) and isinstance(node.get('Name'),str) and node['Name'].startswith('agartha:'):
            check(node['Name'],'blockstates',p.name)

# Supplemental families must form complete growth, asset and home-biome chains.
from flora_new_families import HOMES, EXTRAS
new=load(R/'wood_sets_new_all.json')
registry=(BASE/'src/main/java/dev/agartha/registry/AgarthaFlora.java').read_text()
for family,m in new.items():
    if '"'+family+'"' not in registry:fail(f'{family}: missing Java family registration')
    for key in ['log','log_top','stripped','stripped_top','planks','leaves']:
        check('agartha:block/'+m[key],'textures',family,suffix='.png')
    for texture in [family+'_sapling','potted_'+family+'_sapling',family+'_'+EXTRAS[family]]:
        check('agartha:block/'+texture,'textures',family,suffix='.png')
    check('agartha:'+family+'_tree','worldgen/configured_feature',family,'data')
    natural=R/'data/agartha/worldgen/placed_feature'/('flora_'+family+'_trees.json')
    if not natural.exists():fail(f'{family}: missing natural placement')
    for home in HOMES[family]:
        biome=R/'data/agartha/worldgen/biome'/(home+'.json')
        if not biome.exists():fail(f'{family}: missing home biome {home}')
        elif 'agartha:flora_'+family+'_trees' not in load(biome)['features'][9]:fail(f'{family}: not wired to {home}')
    for home in (R/'data/agartha/worldgen/biome').glob('*.json'):
        if 'agartha:flora_'+family+'_trees' in sum(load(home)['features'],[]) and home.stem not in HOMES[family]:fail(f'{family}: outside home {home.stem}')
for family,textures in {'cinderthorn':['log','leaves','thorns'], 'azurecap':['log','log_top','cap','shelf'],
                        'dreamcap':['log','log_top','cap','shelf'],'glassroot':['leaves','shard']}.items():
    for suffix in textures:
        texture=family+'_'+suffix
        check('agartha:block/'+texture+'_e','textures',family,suffix='.png')
        # End textures share the log model. All intended masks must reach geometry.
        model=R/'assets/agartha/models/block'/((family+'_log_end' if suffix=='log_top' else texture)+'.json')
        if not model.exists() or 'agartha:block/'+texture+'_e' not in model.read_text():fail(f'{texture}: missing emissive geometry')
for p in (R/'data/agartha/worldgen/placed_feature').glob('*.json'):
    for modifier in load(p).get('placement',[]):
        if modifier.get('type')=='minecraft:noise_based_count' and type(modifier.get('noise_to_count_ratio')) is not int:
            fail(f'{p.name}: noise_based_count requires integer ratio in pinned Minecraft')
# Mushroom multipart parts must each contribute a single base face. Replacing
# one part with a cube produces six overlapping cubes and incorrect end masks.
for family in ['azurecap','dreamcap']:
    for block in [family+'_log',family+'_cap']:
        for part in load(R/'assets/agartha/blockstates'/(block+'.json'))['multipart']:
            model=load(R/idpath(part['apply']['model'],'models'))
            base=[e for e in model.get('elements',[]) if not e.get('light_emission')]
            if sum(len(e.get('faces',{})) for e in base)!=1:fail(f'{block}: multipart model must have exactly one base face')

# Background IDs are vanilla configured features, never placed-feature keys.
for p in (R/'data/agartha/worldgen/configured_feature').glob('vanilla_tree_background_*.json'):
    for tree in load(p)['config']['trees']:check(tree['feature'],'worldgen/configured_feature',p.name,'data')

# Verify density references separately from noise parameter references.
edges={}
for p in (R/'data/agartha/worldgen/density_function').glob('*.json'):
    deps=set()
    root=load(p)
    # Registry entries use DIRECT_CODEC: references are allowed in arguments,
    # but a registered root must be a number or a typed density object.
    if not (type(root) in (int,float) or isinstance(root,dict) and isinstance(root.get('type'),str)):
        fail(f'{p.name}: density root must be a number or a typed object, not a bare reference')
    def density(node):
        if isinstance(node,str) and node.startswith('agartha:'):
            check(node,'worldgen/density_function',p.name,'data'); deps.add(node[8:])
        elif isinstance(node,dict):
            for k,v in node.items():
                if k=='noise' and isinstance(v,str): check(v,'worldgen/noise',p.name,'data')
                elif k!='type': density(v)
        elif isinstance(node,list):
            for v in node:density(v)
    density(root);edges[p.stem]=deps
def acyclic(graph,label):
    seen=set();active=[]
    def visit(n):
        if n in active: fail(f'{label} cycle: {active[active.index(n):]+[n]}');return
        if n in seen:return
        active.append(n)
        for nxt in graph.get(n,[]):visit(nxt)
        active.pop();seen.add(n)
    for n in graph:visit(n)
acyclic(edges,'density')
counts['density_functions']=len(edges)
# Acyclic graphs can still expand exponentially through repeated references.
# Budget the active root before relying on per-visitor sharing at runtime.
if not any(error.startswith('density cycle:') for error in errors):
    density_data={p.stem:load(p) for p in (R/'data/agartha/worldgen/density_function').glob('*.json')}
    def expanded_size(node):
        if isinstance(node,str) and node.startswith('agartha:') and node[8:] in density_data:
            return 1+expanded_density_size(node[8:])
        if isinstance(node,dict):
            return 1+sum(expanded_size(v) for k,v in node.items() if k not in ('type','noise'))
        if isinstance(node,list):return sum(map(expanded_size,node))
        return 1
    @lru_cache(None)
    def expanded_density_size(name):return expanded_size(density_data[name])
    counts['expanded_final_density_nodes']=expanded_density_size('final_density')
    if counts['expanded_final_density_nodes']>50000:
        fail('final_density exceeds 50,000 expanded nodes; factor repeated terrain blends before shipping')
# A surface cache may not depend on Y: cliff undercuts belong in final density.
def contains_y(n,seen=None):
    seen=set() if seen is None else seen
    if n in seen:return False
    seen.add(n)
    p=R/'data/agartha/worldgen/density_function'/(n+'.json')
    return 'minecraft:y' in p.read_text() or any(contains_y(d,seen) for d in edges[n])
if contains_y('cached_land_surface'):fail('cached_land_surface depends on Y inside cache_2d')
def column_safe(n,seen=None):
    seen=set() if seen is None else seen
    if n in seen:return True
    seen.add(n)
    d=load(R/'data/agartha/worldgen/density_function'/(n+'.json'))
    for node in walk(d):
        if node=='minecraft:y':return False
        if not isinstance(node,dict):continue
        t=node.get('type')
        if t in ['minecraft:y_clamped_gradient','minecraft:blend_alpha','minecraft:blend_offset',
                 'minecraft:blend_density','minecraft:old_blended_noise','minecraft:shifted_noise']:
            return False
        if t=='minecraft:noise' and node.get('y_scale',1)!=0:return False
    return all(column_safe(dep,seen) for dep in edges[n])
for p in (R/'data/agartha/worldgen/density_function').glob('*.json'):
    if any(isinstance(node,dict) and node.get('type')=='agartha:cache_column' for node in walk(load(p))):
        if not column_safe(p.stem):fail(f'{p.name}: column cache depends on Y or context blending')

order={}
active_biomes=load(R/'data/agartha/dimension/agartha.json')['generator']['biome_source']['biomes']
for biome in {row['biome'] for row in active_biomes}:
    namespace,name=biome.split(':',1)
    if namespace=='minecraft':
        data=json.loads(V.read(f'data/minecraft/worldgen/biome/{name}.json'))
    else:
        data=load(R/'data/agartha/worldgen/biome'/f'{name}.json')
    for step,fs in enumerate(data['features']):
        for f in fs:order.setdefault((step,f),set())
        for x,y in zip(fs,fs[1:]):order[(step,x)].add((step,y))
acyclic(order,'feature order')

# All surface biome identities must belong to exactly one physical C partition.
source=load(R/'data/agartha/dimension/agartha.json')['generator']['biome_source']
for e in source['biomes']:
    n=e['biome'].split(':')[1]; c=e['parameters']['continentalness']
    check(e['biome'],'worldgen/biome','dimension','data')
    if any(t in n for t in ['cliffs','beach','shore','strand']) or n=='sunlit_shallows':
        if c!=[-.42,-.32]:fail(f'{n}: not restricted to the coastal band')

# 26.1 dimensions use registered clock/timeline resources for daylight effects.
for p in (R/'data/agartha/dimension_type').glob('*.json'):
    d=load(p)
    if 'default_clock' in d:check(d['default_clock'],'world_clock',p.name,'data')
    timelines=d.get('timelines',[])
    for timeline in [timelines] if isinstance(timelines,str) else timelines:
        check(timeline,'timeline',p.name,'data')
for p in (R/'data/agartha/timeline').glob('*.json'):
    d=load(p);check(d['clock'],'world_clock',p.name,'data')
    for attribute,track in d['tracks'].items():
        frames=track['keyframes'];ticks=[f['ticks'] for f in frames]
        if ticks!=sorted(ticks) or any(t<0 or t>=d['period_ticks'] for t in ticks):
            fail(f'{p.name}: invalid keyframe times in {attribute}')
    counts['timelines']+=1

for path in ['assets/agartha/items/agartha_icon.json','assets/agartha/models/item/agartha_icon.json','assets/agartha/textures/icons/icon.png']:
    if not exists(path):fail('Creative icon missing '+path)
unused=[]
for p in (R/'assets/agartha/textures').rglob('*.png'):
    path=str(p.relative_to(R))
    if path not in used:unused.append(path)
report={'counts':dict(counts),'errors':errors,'present_but_not_model_referenced':sorted(unused),
        'limits':['Static JSON/reference/schema-shape checks only; no client resource reload or fresh-world review.',
                  'Unreferenced textures can be legitimate code-loaded sky, particle, GUI, or deferred furniture assets.']}
if not args.check:
    (BASE/'docs/resource-audit.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(dict(counts)))
for error in errors:print('ERROR:',error)
print(f'{len(errors)} errors; {len(unused)} textures not referenced by block/item models (see docs/resource-audit.json).')
raise SystemExit(bool(errors))
