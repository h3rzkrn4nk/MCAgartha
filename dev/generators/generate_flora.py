#!/usr/bin/env python3
"""Complete supported flora resource chains from the pinned 26.1.2 vanilla data.
No texture fabrication or placeholder block entities. wood_sets.json owns names.
"""
import copy
import argparse
import shutil
import subprocess
import tempfile
import sys
import json
import re
import zipfile
from pathlib import Path

BASE=Path(__file__).resolve().parents[2]
sys.path.insert(0, str(BASE/'tools'))
import feature_order

R=BASE/'src/main/resources'; A=R/'assets/agartha'; D=R/'data/agartha'
V=zipfile.ZipFile(Path.home()/'.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar')
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--manifest', default='wood_sets.json')
parser.add_argument('--check', action='store_true', help='Generate in a disposable copy and report semantic differences without writing')
args=parser.parse_args()
if args.check:
    with tempfile.TemporaryDirectory(prefix='agartha-flora-check-') as tmp:
        dest=Path(tmp)
        shutil.copytree(R,dest/'src/main/resources')
        shutil.copytree(BASE/'docs',dest/'docs')
        shutil.copytree(BASE/'dev/generators', dest/'dev/generators',
                        ignore=shutil.ignore_patterns('__pycache__'))
        (dest/'tools').mkdir()
        shutil.copy2(BASE/'tools/feature_order.py', dest/'tools')
        jar = dest / feature_order.JAR.relative_to(BASE)
        jar.parent.mkdir(parents=True)
        jar.symlink_to(feature_order.JAR)
        subprocess.run([sys.executable,str(dest/'dev/generators/generate_flora.py'),'--manifest',args.manifest],check=True)
        changed=[]
        for output in dest.rglob('*.json'):
            rel=output.relative_to(dest); original=BASE/rel
            if not original.exists() or json.loads(output.read_text())!=json.loads(original.read_text()): changed.append(str(rel))
        for path in changed: print('DIFF',path)
        print(f'{len(changed)} resource differences; main tree untouched')
        sys.exit(bool(changed))
manifest_path=Path(args.manifest)
if not manifest_path.is_absolute(): manifest_path=R/manifest_path
SELECTED=json.loads(manifest_path.read_text())
ORIGINAL=json.loads((R/'wood_sets.json').read_text())
SUPPLEMENTAL=json.loads((R/'wood_sets_new_all.json').read_text())
if ORIGINAL.keys() & SUPPLEMENTAL.keys(): raise SystemExit('Overlapping wood family IDs')
# Both manifests own distinct IDs; shared inventories always retain both sets.
if manifest_path.resolve()!=(R/'wood_sets.json').resolve():
    if SELECTED.keys() & ORIGINAL.keys():raise SystemExit('Supplemental manifest overlaps existing family IDs')
    SUPPLEMENTAL=SELECTED
SETS={**ORIGINAL,**SUPPLEMENTAL}
for family,m in SETS.items():
    for texture in [m['log'],m['log_top'],m['stripped'],m['stripped_top'],m['planks'],m['leaves'],family+'_sapling']:
        if not (A/'textures/block'/(texture+'.png')).exists(): raise SystemExit('Missing mandatory texture '+texture)
def load(p): return json.loads(p.read_text())
def put(p,d):
    p.parent.mkdir(parents=True,exist_ok=True); p.write_text(json.dumps(d,indent=2)+'\n')
def vanilla(path): return json.loads(V.read(path))
def walk(d,fn):
    if isinstance(d,dict): return {k:walk(v,fn) for k,v in d.items()}
    if isinstance(d,list): return [walk(v,fn) for v in d]
    return fn(d) if isinstance(d,str) else d
def name(s): return s.replace('_',' ').title().replace('Vael Laced','Violet Laced')
lang=load(A/'lang/en_us.json')
registered={}
def item(n,model=None,texture=None):
    put(A/'items'/f'{n}.json',{'model':{'type':'minecraft:model','model':f'agartha:{model or "block/"+n}'}})
    if texture:
        put(A/'models/item'/f'{n}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'agartha:'+texture}})
        put(A/'items'/f'{n}.json',{'model':{'type':'minecraft:model','model':'agartha:item/'+n}})
    lang['block.agartha.'+n]=name(n)
def self_loot(n,drop=None):
    return {'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'agartha:'+(drop or n)}],
             'conditions':[{'condition':'minecraft:survives_explosion'}]}]}
def state(n,properties=None): return {'Name':'agartha:'+n,**({'Properties':properties} if properties else {})}
def provider(n,props=None): return {'type':'minecraft:simple_state_provider','state':state(n,props)}
tags={}
def tag(n,ids): tags.setdefault(n,set()).update(ids)

for family,m in SETS.items():
    base=m['laced_of'] or family
    # laced_of is the base-family key in the supplied manifest.
    mapping={'oak_log':m['log'],'stripped_oak_log':m['stripped'],
             'oak_wood':family+'_wood','stripped_oak_wood':m['stripped'].replace('_log','_wood')}
    for suffix in ['planks','leaves','sapling','slab','stairs','fence','fence_gate','door','trapdoor','button','pressure_plate','ladder','bookshelf','barrel','chest']:
        mapping['oak_'+suffix]=family+'_'+suffix
    mapping['oak_leaves']=m['leaves']
    mapping['oak_planks']=m['planks']
    mapping['oak_sapling']=family+'_sapling'
    def replace(s):
        # Exact prefix matching also covers oak_stairs_inner and button_inventory.
        for src,dst in sorted(mapping.items(),key=lambda x:-len(x[0])):
            if s.startswith('minecraft:block/'+src): return 'agartha:block/'+dst+s[len('minecraft:block/'+src):]
            if s=='minecraft:'+src: return 'agartha:'+dst
        return s
    done=set()
    def model(src):
        if src in done: return
        done.add(src)
        p='assets/minecraft/models/block/'+src+'.json'
        d=walk(vanilla(p),replace)
        if 'tintindex' in json.dumps(d):
            def untint(x):
                if isinstance(x,dict): return {k:untint(v) for k,v in x.items() if k!='tintindex'}
                if isinstance(x,list): return [untint(v) for v in x]
                return x
            d=untint(d)
        # Leaves inherit tint from the vanilla parent; use a cube without tint.
        if src=='oak_leaves':
            d={'parent':'minecraft:block/cube_all','textures':{'all':'agartha:block/'+m['leaves']},'render_type':'minecraft:cutout_mipped'}
        if any(t in src for t in ['sapling','door','ladder']): d['render_type']='minecraft:cutout'
        for slot,tex in list(d.get('textures',{}).items()):
            if tex=='minecraft:block/oak_planks': d['textures'][slot]='agartha:block/'+m['planks']
        target=replace('minecraft:block/'+src).split('block/',1)[1]
        # Manifests carry stripped texture spelling and both log end textures.
        for slot,tex in list(d.get('textures',{}).items()):
            if tex=='agartha:block/'+m['log']+'_top': d['textures'][slot]='agartha:block/'+m['log_top']
            if tex=='agartha:block/'+m['stripped']+'_top': d['textures'][slot]='agartha:block/'+m['stripped_top']
        put(A/'models/block'/f'{target}.json',d)
    for src,n in mapping.items():
        # Ladder and bookshelf have no oak-specific vanilla ID.
        template=src.removeprefix('oak_') if src in ('oak_ladder','oak_bookshelf','oak_barrel','oak_chest') else src
        d=vanilla('assets/minecraft/blockstates/'+template+'.json')
        if template!=src:
            d=walk(d,lambda s: s.replace('minecraft:block/'+template,'minecraft:block/'+src))
        d=walk(d,replace)
        put(A/'blockstates'/f'{n}.json',d)
        refs=set(re.findall(r'agartha:block/([^" ]+)',json.dumps(d)))
        for target in refs:
            reverse=next((k+target[len(v):] for k,v in sorted(mapping.items(),key=lambda x:-len(x[1])) if target.startswith(v)),None)
            if reverse and any(reverse.startswith(x) for x in ('oak_ladder','oak_bookshelf','oak_barrel','oak_chest')):
                original=template+reverse[len(src):]
                md=vanilla('assets/minecraft/models/block/'+original+'.json')
                md=walk(md,lambda s:s.replace('minecraft:block/'+template,'agartha:block/'+n).replace('minecraft:block/oak_planks','agartha:block/'+m['planks']))
                if template=='ladder': md['render_type']='minecraft:cutout'
                put(A/'models/block'/f'{target}.json',md)
            elif reverse: model(reverse)
        if src=='oak_button': model('oak_button_inventory')
        if src=='oak_fence': model('oak_fence_inventory')
        if src=='oak_door': item(n,texture='item/'+family+'_door')
        elif src=='oak_sapling': item(n,texture='block/'+n)
        elif src=='oak_button': item(n,'block/'+n+'_inventory')
        elif src=='oak_fence': item(n,'block/'+n+'_inventory')
        elif src=='oak_trapdoor': item(n,'block/'+n+'_bottom')
        else: item(n)
        if src=='oak_chest':
            put(A/'items'/f'{n}.json',{'model':{'type':'minecraft:special','base':'minecraft:item/chest',
                 'model':{'type':'minecraft:chest','texture':'agartha:'+family}}})
        # Vanilla loot preserves slab counts, door lower-half conditions, sapling
        # Fortune/decay, explosion behavior, and bookshelf book drops.
        loot=walk(vanilla('data/minecraft/loot_table/blocks/'+template+'.json'),replace)
        if base!=family:
            bm=SETS[base]
            replacements={v:(bm['log'] if k=='oak_log' else bm['stripped'] if k=='stripped_oak_log'
                else bm['stripped'].replace('_log','_wood') if k=='stripped_oak_wood'
                else base+v[len(family):]) for k,v in mapping.items()}
            for pool in loot.get('pools',[]):
                def drops(x):
                    if isinstance(x,dict):
                        for k,v in x.items():
                            if k=='name' and isinstance(v,str) and v.startswith('agartha:'):
                                key=v[8:]
                                if key in replacements and not key.endswith('_sapling'): x[k]='agartha:'+replacements[key]
                            else: drops(v)
                    elif isinstance(x,list):
                        for v in x: drops(v)
                drops(pool)
        if template=='ladder': loot=self_loot(n,(base+'_ladder') if base!=family else n)
        if template=='bookshelf' and base!=family: loot=self_loot(n,base+'_bookshelf')
        if template=='barrel': loot=walk(loot,lambda s: 'agartha:'+base+'_barrel' if s=='minecraft:barrel' else s)
        if template=='chest': loot=walk(loot,lambda s: 'agartha:'+base+'_chest' if s=='minecraft:chest' else s)
        if src=='oak_leaves':
            loot['pools']=[p for p in loot['pools'] if 'minecraft:apple' not in json.dumps(p)]
        put(D/'loot_table/blocks'/f'{n}.json',loot)
        registered[n]={'family':family,'template':template,'base':base}
    for suffix in ['planks','slab','stairs','fence','fence_gate','door','trapdoor','button','pressure_plate']:
        recipe_name='oak_'+suffix
        path='data/minecraft/recipe/'+recipe_name+'.json'
        if path not in V.namelist(): continue
        d=walk(vanilla(path),replace)
        if suffix=='planks':
            # Never downgrade crystal planks. Only the matching log tag crafts them.
            d=walk(d,lambda s:'#agartha:'+family+'_logs' if s=='#minecraft:oak_logs' else s)
        put(D/'recipe'/f'{family}_{suffix}.json',d)
    for suffix in ['barrel','bookshelf','ladder','chest']:
        d=vanilla('data/minecraft/recipe/'+suffix+'.json')
        d=walk(d,lambda s:'agartha:'+family+'_'+suffix if s=='minecraft:'+suffix else
            'agartha:'+m['planks'] if s=='#minecraft:planks' else
            'agartha:'+family+'_slab' if s=='#minecraft:wooden_slabs' else s)
        put(D/'recipe'/f'{family}_{suffix}.json',d)
    for form in ['sign','wall_sign']:
        n=family+'_'+form
        sd=vanilla('assets/minecraft/blockstates/oak_'+form+'.json')
        sd=walk(sd,lambda s:s.replace('minecraft:block/oak_sign','agartha:block/'+family+'_sign'))
        put(A/'blockstates'/f'{n}.json',sd)
        put(D/'loot_table/blocks'/f'{n}.json',self_loot(n,(base if base!=family else family)+'_sign'))
        registered[n]={'kind':'sign','block_only':form=='wall_sign','family':family,'base':base}
    put(A/'models/block'/f'{family}_sign.json',{'textures':{'particle':'agartha:block/'+m['planks']}})
    item(family+'_sign',texture='item/'+family+'_sign')
    sign_recipe=walk(vanilla('data/minecraft/recipe/oak_sign.json'),lambda s:'agartha:'+family+'_sign' if s=='minecraft:oak_sign' else 'agartha:'+m['planks'] if s=='#minecraft:planks' else s)
    put(D/'recipe'/f'{family}_sign.json',sign_recipe)
    logids=[m['log'],m['stripped'],family+'_wood',m['stripped'].replace('_log','_wood')]
    tag('logs',logids); tag('logs_that_burn',logids); tag(family+'_logs',logids)
    for tagname,suffix in [('planks','planks'),('leaves','leaves'),('saplings','sapling'),('wooden_slabs','slab'),
                          ('wooden_stairs','stairs'),('wooden_fences','fence'),('fence_gates','fence_gate'),
                          ('wooden_doors','door'),('wooden_trapdoors','trapdoor'),('wooden_buttons','button'),
                          ('wooden_pressure_plates','pressure_plate')]: tag(tagname,[m['leaves'] if suffix=='leaves' else family+'_'+suffix])
    # Full base/laced configured trees and growth keys.
    template='great_tree' if base=='great_tree' else 'pale_tree' if base=='pale' else 'spiritwood_tree'
    tree=load(D/'worldgen/configured_feature'/f'{template}.json')
    cfg=tree['config']; cfg['trunk_provider']=provider(m['log'],{'axis':'y'})
    cfg['decorators']=[d for d in cfg['decorators'] if d['type']!='minecraft:attached_to_leaves']
    persistent='true' if base=='great_tree' else 'false'
    cfg['foliage_provider']=provider(m['leaves'],{'persistent':persistent,'distance':'7','waterlogged':'false'})
    if base=='dreambloom': cfg['foliage_placer']['radius']=3
    if base=='mire': cfg['trunk_placer']['base_height']=4
    if base=='mire':
        cfg['root_placer']=vanilla('data/minecraft/worldgen/configured_feature/mangrove.json')['config']['root_placer']
        cfg['root_placer']['root_provider']=provider('mire_roots',{'waterlogged':'false'})
    if base=='duskwood': cfg['foliage_placer']['radius']=3
    put(D/'worldgen/configured_feature'/f'{family}_tree.json',tree)
    # Laced saplings and rare naturally laced trees preserve a 45% crystal mix.
    if base!=family:
        bt=SETS[base]
        for field,bn,ln,props in [('trunk_provider',bt['log'],m['log'],{'axis':'y'}),
                                 ('foliage_provider',bt['leaves'],m['leaves'],{'persistent':persistent,'distance':'7','waterlogged':'false'})]:
            cfg[field]={'type':'minecraft:weighted_state_provider','entries':[
                {'data':state(bn,props),'weight':55},{'data':state(ln,props),'weight':45}]}
        put(D/'worldgen/configured_feature'/f'{family}_tree.json',tree)

# Authored grove variants; static Dreambloom Grove is the plan's safe default.
for fam,leaf in [('spiritwood','spiritwood_leaves_grove'),('dreambloom','dreambloom_leaves_grove')]:
    d=load(D/'worldgen/configured_feature'/f'{fam}_tree.json'); d['config']['foliage_provider']=provider(leaf,{'persistent':'false','distance':'7','waterlogged':'false'})
    put(D/'worldgen/configured_feature'/f'{fam}_grove_tree.json',d)
for fam in SETS:
    base=SETS[fam]['laced_of'] or fam
    if base not in ['pale','mire','great_tree']: continue
    plant={'pale':'pale_hanging_moss','mire':'mire_hanging_moss','great_tree':'great_tree_vines'}[base]
    p=D/'worldgen/configured_feature'/f'{fam}_tree.json'; d=load(p)
    d['config']['decorators'].append({'type':'minecraft:attached_to_leaves','probability':.12,
        'exclusion_radius_xz':1,'exclusion_radius_y':1,'required_empty_blocks':1,'directions':['down'],
        'block_provider':provider(plant,{'up':'true','north':'false','south':'false','east':'false','west':'false'})})
    if fam=='great_tree':
        d['config']['foliage_provider']={'type':'minecraft:weighted_state_provider','entries':[
            {'data':state('great_tree_leaves',{'persistent':'true'}),'weight':11},
            {'data':state('great_tree_leaves_lanternfruit',{'persistent':'true'}),'weight':1}]}
    put(p,d)

flowers=['shore_blossom_coral','shore_blossom_cream','reef_bloom','woodland_bell','woodland_star','woodland_daisy',
         'spirit_bloom','frostbell','aurora_bloom','dreamroot_flower','ash_flower_cluster','fern_glade_tuft',
         'young_giant_fern','withered_giant_fern','dry_grass','ash_grass','foggy_hill_heath',
         'pearlcap_small','dusk_mushroom','mire_mushroom','hot_spring_toadstool','vael_laced_dead_vael_roots']
# Texture identity is validated before registering: no invented filenames.
aliases={'young_giant_fern':'giant_fern_young','withered_giant_fern':'giant_fern_withered'}
for n in flowers:
    put(A/'blockstates'/f'{n}.json',{'variants':{'':{'model':'agartha:block/'+n}}})
    put(A/'models/block'/f'{n}.json',{'parent':'minecraft:block/cross','render_type':'minecraft:cutout',
                                    'textures':{'cross':'agartha:block/'+aliases.get(n,n)}})
    item(n,texture='block/'+aliases.get(n,n)); put(D/'loot_table/blocks'/f'{n}.json',self_loot(n,'dead_vael_roots' if n=='vael_laced_dead_vael_roots' else n)); registered[n]={'kind':'plant'}
for n,t,tex in [('spiritwood_leaves_grove','oak_leaves','spiritwood_leaves_grove'),
                ('great_tree_leaves_lanternfruit','oak_leaves','great_tree_leaves_lanternfruit'),
                ('dreambloom_leaves_grove','oak_leaves','dreambloom_leaves_grove'),
                ('pale_moss_block','moss_block','pale_moss_block'),('mire_roots','mangrove_roots','mire_roots'),
                ('mire_water_lily','lily_pad','mire_water_lily'),('fallen_petals','pink_petals','fallen_petals'),
                ('tall_tropical_grass','tall_grass','tall_tropical_grass'),
                ('spring_moss','moss_carpet','spring_moss'),('frost_moss','moss_carpet','frost_moss'),
                ('cliff_glow_lichen','moss_carpet','cliff_glow_lichen'),
                ('pearlcap_cap','brown_mushroom_block','pearlcap_cap'),('pearlcap_stem','mushroom_stem','pearlcap_stem'),
                ('pearlescent_froglight_cap','pearlescent_froglight','pearlescent_froglight_cap'),
                ('great_tree_vines','vine','great_tree_vines'),('glow_vine','vine','glow_vine'),
                ('pale_hanging_moss','vine','pale_hanging_moss'),('mire_hanging_moss','vine','mire_hanging_moss')]:
    mapping={t:n}
    d=vanilla('assets/minecraft/blockstates/'+t+'.json')
    refs=set(re.findall(r'minecraft:block/([^" ]+)',json.dumps(d)))
    for src in refs:
        target=src.replace(t,n)
        md=vanilla('assets/minecraft/models/block/'+src+'.json')
        md=walk(md,lambda s:s.replace('minecraft:block/'+t,'agartha:block/'+tex))
        # No biome tint for authored foliage/plant colours.
        if t=='oak_leaves': md={'parent':'minecraft:block/cube_all','textures':{'all':'agartha:block/'+tex},'render_type':'minecraft:cutout_mipped'}
        if t=='mushroom_stem': md=walk(md,lambda s:s.replace('minecraft:block/mushroom_block_inside','agartha:block/pearlcap_inside'))
        if t=='brown_mushroom_block': md=walk(md,lambda s:s.replace('minecraft:block/mushroom_block_inside','agartha:block/pearlcap_inside'))
        if t=='pink_petals': md=walk(md,lambda s:s.replace('agartha:block/fallen_petals_stem','agartha:block/fallen_petals'))
        if t=='pearlescent_froglight': md={'parent':'minecraft:block/cube_all','textures':{'all':'agartha:block/pearlescent_froglight_cap'}}
        if t in ['lily_pad','pink_petals','tall_grass','moss_carpet','vine','mangrove_roots']: md['render_type']='minecraft:cutout'
        put(A/'models/block'/f'{target}.json',md)
    d=walk(d,lambda s:s.replace('minecraft:block/'+t,'agartha:block/'+n))
    put(A/'blockstates'/f'{n}.json',d)
    if n=='tall_tropical_grass': item(n,texture='block/tall_tropical_grass_top')
    elif n=='fallen_petals': item(n,texture='block/fallen_petals')
    else: item(n)
    put(D/'loot_table/blocks'/f'{n}.json',self_loot(n)); registered[n]={'template':t,'kind':'special'}

put(A/'blockstates/coconut_cluster.json',{'variants':{'':{'model':'agartha:block/coconut_cluster'}}})
put(A/'models/block/coconut_cluster.json',{'parent':'minecraft:block/cross','render_type':'minecraft:cutout','textures':{'cross':'agartha:block/coconut_cluster'}})
item('coconut_cluster',texture='block/coconut_cluster'); item('coconut',texture='block/coconut')
lang['item.agartha.coconut']='Coconut'
put(D/'loot_table/blocks/coconut_cluster.json',self_loot('coconut_cluster','coconut'))
registered['coconut_cluster']={'kind':'hanging'}

# Supplemental family shapes and assets are authored before the emissive pass.
from flora_new_families import generate
generate(globals())

# Add supported per-element emissive faces, keeping the supplied base textures.
# No new renderer dependency. The ordinary base layer remains the fallback.
def flatten_model(d):
    parent=d.get('parent','')
    # Vanilla model parents commonly omit the namespace (e.g. block/cube).
    if parent and (':' not in parent or parent.startswith('minecraft:')):
        path='assets/minecraft/models/'+parent.removeprefix('minecraft:')+'.json'
        inherited=flatten_model(vanilla(path)) if path in V.namelist() else {}
    elif parent.startswith('agartha:'):
        path=A/'models'/(parent[8:]+'.json')
        inherited=flatten_model(load(path)) if path.exists() else {}
    else: inherited={}
    return {**inherited,**d,'textures':{**inherited.get('textures',{}),**d.get('textures',{})}}
for p in (A/'models/block').glob('*.json'):
    d=load(p)
    if not any((A/'textures'/(s[8:]+'_e.png')).exists() for s in d.get('textures',{}).values() if s.startswith('agartha:')): continue
    flat=flatten_model(d); textures=flat.get('textures',{}); overlays=[]
    def resolve(t):
        seen=set()
        while t.startswith('#') and t[1:] in textures and t not in seen:
            seen.add(t); t=textures[t[1:]]
        return t
    # Drop only our previous overlays when a model wasn't re-authored above.
    flat['elements']=[e for e in flat.get('elements',[]) if not any(
        f.get('texture','').startswith('#emissive_') for f in e.get('faces',{}).values())]
    for element in flat.get('elements',[]):
        overlay=copy.deepcopy(element); faces={}
        for side,face in overlay.get('faces',{}).items():
            t=resolve(face['texture'])
            if t.startswith('agartha:') and (A/'textures'/(t[8:]+'_e.png')).exists():
                key='emissive_'+side; textures[key]=t+'_e'; face['texture']='#'+key
                face.pop('tintindex',None); faces[side]=face
        if faces:
            overlay['faces']=faces; overlay['light_emission']=15; overlay['shade']=False; overlays.append(overlay)
    if overlays:
        flat['elements']+=overlays; flat['render_type']='minecraft:cutout_mipped'; put(p,flat)

for n,ids in tags.items():
    namespace='agartha' if n.endswith('_logs') and n not in ('logs','logs_that_burn') else 'minecraft'
    for kind in ['block','item']:
        p=R/'data'/namespace/'tags'/kind/f'{n}.json'; d=load(p) if p.exists() else {'replace':False,'values':[]}
        d['values']=sorted(set(d['values'])|{'agartha:'+v for v in ids}); put(p,d)
for tagname,ids in [('mineable/axe',[n for n,x in registered.items() if 'family' in x and not n.endswith(('_leaves','_sapling'))]),
                    ('small_flowers',['shore_blossom_coral','shore_blossom_cream','reef_bloom','woodland_bell','woodland_star','woodland_daisy','spirit_bloom','frostbell','aurora_bloom','dreamroot_flower'])]:
    p=R/'data/minecraft/tags/block'/f'{tagname}.json'; d=load(p) if p.exists() else {'replace':False,'values':[]}
    d['values']=sorted(set(d['values'])|{'agartha:'+v for v in ids});put(p,d)
put(A/'lang/en_us.json',lang)
chest_sprites=[{'type':'minecraft:single','resource':'agartha:entity/chest/'+family} for family in SETS]
put(R/'assets/minecraft/atlases/chests.json',{'sources':chest_sprites})
# Complete pot artwork is used as an inventory sprite; in-world geometry uses
# vanilla's actual pot plus the matching authored plant, not a pot sprite overlay.
for texture in sorted((A/'textures/block').glob('potted_*.png')):
    plant=texture.stem[7:]
    if plant not in registered and plant!='ash_flower':continue
    n=texture.stem
    d=vanilla('assets/minecraft/models/block/potted_dandelion.json')
    d=walk(d,lambda s:'agartha:block/'+aliases.get(plant,plant) if s=='minecraft:block/dandelion' else s)
    d['render_type']='minecraft:cutout'; put(A/'models/block'/f'{n}.json',d)
    put(A/'blockstates'/f'{n}.json',{'variants':{'':{'model':'agartha:block/'+n}}})
    item(n,texture='block/'+n)
    loot=self_loot(n,plant); loot['pools'].append({'rolls':1,'entries':[{'type':'minecraft:item','name':'minecraft:flower_pot'}],
        'conditions':[{'condition':'minecraft:survives_explosion'}]})
    put(D/'loot_table/blocks'/f'{n}.json',loot); registered[n]={'kind':'potted','plant':plant}
put(A/'lang/en_us.json',lang)
put(BASE/'docs/flora-resource-manifest.json',registered)

# Biome-local placement is authoritative here. Features are appended in one global
# order, preventing cyclic feature sorting when neighboring biomes share patches.
matrix={
 'sunlit_shallows':['shore_blossom_coral','shore_blossom_cream'], 'coral_reef':['reef_bloom'],
 'tropics_beach':['shore_blossom_coral','shore_blossom_cream','tall_tropical_grass'],
 'reefstrand':['shore_blossom_coral','shore_blossom_cream'],
 'volcanic_beach':['dry_grass','ash_grass'], 'stony_shore':['cliff_glow_lichen'],
 'snowy_beach':['frost_moss','frostbell'],
 'mistwood':['spirit_bloom'], 'foggy_hills':['spirit_bloom','foggy_hill_heath'],
 'frostspire_ranges':['frostbell','frost_moss'], 'snowy_cliffs':['frost_moss','frostbell'],
 'ember_basin':['dry_grass','ash_grass','ash_flower_cluster'], 'canyon':['dry_grass','ash_grass'],
 'cliffs':['cliff_glow_lichen','dry_grass'], 'volcanic_cliffs':['ash_grass','dry_grass'],
 'dreaming_expanse':['fallen_petals','dreamroot_flower'], 'dreaming_deep':['dreamroot_flower','pearlcap_small'],
 'auroral_den':['frostbell','aurora_bloom','frost_moss'], 'mystic_grove':['fallen_petals','woodland_bell'],
 'volcano':['ash_grass'], 'ominous_woods':['dusk_mushroom'],
 'sadistic_swamp':['mire_mushroom','mire_water_lily'], 'sadistic_swamp_hills':['mire_mushroom','mire_water_lily'],
 'tropics':['tall_tropical_grass','reef_bloom'], 'hot_springs':['hot_spring_toadstool','spring_moss'],
}
for b in ['lush_forest','woodland_edge']:
    matrix[b]=['woodland_bell','woodland_star','woodland_daisy','fern_glade_tuft','young_giant_fern']
matrix['woodland_edge'].append('withered_giant_fern')
trees={'spiritwood':['mistwood','lush_forest','woodland_edge','mystic_grove'],
       'great_tree':['verdant_canopy'],'pale':['mistwood','foggy_hills','mystic_grove'],
       'dreambloom':['dreaming_expanse','mystic_grove'],'duskwood':['ominous_woods'],
       'mire':['sadistic_swamp','sadistic_swamp_hills']}
height={'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}
plant_cluster=[{'type':'minecraft:count','count':8},
    {'type':'minecraft:random_offset',
     'xz_spread':{'type':'minecraft:trapezoid','min':-3,'max':3,'plateau':0},
     'y_spread':{'type':'minecraft:trapezoid','min':-1,'max':1,'plateau':0}},
    {'type':'minecraft:biome'},
    {'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:matching_blocks','blocks':['minecraft:air']}}]
for plant in sorted({p for plants in matrix.values() for p in plants}):
    props={'half':'lower'} if plant=='tall_tropical_grass' else None
    # 26.1 removed random_patch. Vanilla patches now place a simple_block using
    # count + trapezoid offsets in the placed-feature pipeline. Preserve eight
    # attempts with the original horizontal/vertical spreads and density noise.
    put(D/'worldgen/configured_feature'/f'flora_{plant}.json',{'type':'minecraft:simple_block',
        'config':{'to_place':provider(plant,props)}})
    put(D/'worldgen/placed_feature'/f'flora_{plant}.json',{'feature':'agartha:flora_'+plant,'placement':[
        {'type':'minecraft:noise_based_count','noise_to_count_ratio':2,'noise_factor':.2,'noise_offset':.4},
        {'type':'minecraft:in_square'},height]+plant_cluster})
tree_attempts={'spiritwood':6,'great_tree':8,'pale':1,'dreambloom':4,'duskwood':6,'mire':4}
for fam in trees:
    put(D/'worldgen/configured_feature'/f'{fam}_growth.json',{'type':f'agartha:{fam}_growth','config':{}})
    put(D/'worldgen/placed_feature'/f'flora_{fam}_trees.json',{'feature':f'agartha:{fam}_growth','placement':[
        {'type':'minecraft:noise_based_count','noise_to_count_ratio':tree_attempts[fam],'noise_factor':.2,'noise_offset':.5},
        {'type':'minecraft:in_square'},{'type':'minecraft:surface_water_depth_filter','max_water_depth':0},height,{'type':'minecraft:biome'}]})
old=['agartha:spiritwood_trees','agartha:verdant_grove_trees','agartha:great_trees','agartha:pale_trees','agartha:swamp_pale_trees']
for b in sorted(set(matrix)|{b for bs in trees.values() for b in bs}):
    p=D/'worldgen/biome'/f'{b}.json'; d=load(p)
    d['features'][9]=[f for f in d['features'][9] if not f.startswith('agartha:flora_') and f not in old]
    features=['agartha:flora_'+f+'_trees' for f,bs in trees.items() if b in bs]
    features+=['agartha:flora_'+p for p in matrix.get(b,[])]
    d['features'][9]+=sorted(features); put(p,d)
put(R/'data/agartha/tags/block/leyline_markers.json',{'replace':False,'values':['agartha:sun_inlay']})
for b,kind in [('tropics','inland_palm'),('tropics_beach','shore_palm')]:
    put(D/'worldgen/configured_feature'/f'{kind}.json',{'type':'agartha:'+kind,'config':{}})
    # Inland Tropics are open palm country with sandy clearings, not a palm thicket.
    put(D/'worldgen/placed_feature'/f'{kind}.json',{'feature':'agartha:'+kind,'placement':[
        {'type':'minecraft:noise_based_count','noise_to_count_ratio':1,'noise_factor':.2,'noise_offset':.4},
        {'type':'minecraft:in_square'},{'type':'minecraft:surface_water_depth_filter','max_water_depth':0},height,{'type':'minecraft:biome'}]
        # Half the former density (about one palm per three chunks): scattered
        # single palms and small clumps instead of a continuous palm stand.
        +[{'type':'minecraft:rarity_filter','chance':2}]})
    p=D/'worldgen/biome'/f'{b}.json'; d=load(p)
    remaining=[f for f in d['features'][9] if f not in ['agartha:tropical_palms','agartha:shore_palm','agartha:inland_palm']]
    d['features'][9]=['agartha:'+kind]+remaining if kind=='inland_palm' else remaining+['agartha:'+kind]
    put(p,d)
# Dreaming Expanse needs open ground around its island landmarks. Keep a few
# Dreambloom trees without sharing the denser Mystic Grove placement rate.
p=D/'worldgen/placed_feature/flora_dreambloom_trees.json'
d=load(p)
d['placement'][0]['noise_to_count_ratio']=1
put(D/'worldgen/placed_feature/dreaming_expanse_dreambloom_trees.json',d)
p=D/'worldgen/biome/dreaming_expanse.json';d=load(p)
d['features'][9]=[f for f in d['features'][9] if f not in ('minecraft:flower_cherry','minecraft:spore_blossom','minecraft:patch_tall_grass_2')]
d['features'][9]=[f.replace('agartha:flora_dreambloom_trees','agartha:dreaming_expanse_dreambloom_trees') for f in d['features'][9]]
put(p,d)
# Saplings use the same frond/coconut generator at their exact planted position,
# with no natural-biome restriction. Retain the configured IDs TreeGrower uses.
for family in ['palm','amber_laced_palm']:
    put(D/'worldgen/configured_feature'/f'{family}_tree.json',{'type':'agartha:'+family+'_growth','config':{}})
# Per-biome vanilla tree background. Each mapped biome keeps its authored Agartha
# family but gains a vanilla tree background (delegating to vanilla configured
# trees). "none" biomes keep only their custom feature. Biomes not in the map keep
# their vanilla forest entries untouched. Entries: weighted trees, attempts per
# chunk (noise_based_count ratio), rarity and optionally the noise offset
# (default .3, about 1.3 placements per chunk at ratio 3). Origins come from
# MOTION_BLOCKING_NO_LEAVES: from WORLD_SURFACE_WG they landed on canopy leaves
# under Agartha trees and mostly failed (Mystic Grove: 2 of 11 attempts).
vanilla_bg={
 'mistwood':([('minecraft:spruce',3),('minecraft:oak',1)],2,1),
 'lush_forest':([('minecraft:oak',2),('minecraft:fancy_oak',1),('minecraft:dark_oak',1)],1,1),
 'woodland_edge':([('minecraft:oak',2),('minecraft:birch',2),('minecraft:fancy_oak',1)],1,1),
 'mystic_grove':([('minecraft:oak',9),('minecraft:cherry',1)],1,2),
 # A jungle layer: canopy trees, a few giants and dense low jungle bushes.
 # Measured at ratio 3: ~1.3 placements per chunk, so the mid-story stayed open.
 # Dense jungle: vanilla jungles try ~50 trees per chunk; ratio 30 tries ~25-50 here.
 'verdant_canopy':([('minecraft:jungle_tree',6),('minecraft:mega_jungle_tree',3),('minecraft:jungle_bush',3),('minecraft:fancy_oak',1)],40,1,.8),
 'foggy_hills':([('minecraft:pale_oak',1),('minecraft:spruce',1)],1,2),
 'ominous_woods':([('minecraft:dark_oak',1)],1,1),
 'sadistic_swamp':([('minecraft:mangrove',1)],1,2),
 'sadistic_swamp_hills':([('minecraft:mangrove',1)],1,4),
 'tropics':([('minecraft:jungle_tree',1),('minecraft:jungle_bush',2)],1,2),
 'dreaming_expanse':(None,None,None),
 'tropics_beach':(None,None,None),
}
for b,(mix,ratio,rarity,*offset) in vanilla_bg.items():
    if mix:
        put(D/'worldgen/configured_feature'/f'vanilla_tree_background_{b}.json',
            {'type':'agartha:vanilla_tree_background',
             'config':{'trees':[{'feature':f,'weight':w} for f,w in mix]}})
        put(D/'worldgen/placed_feature'/f'vanilla_tree_background_{b}.json',
            {'feature':f'agartha:vanilla_tree_background_{b}','placement':[
                {'type':'minecraft:noise_based_count','noise_to_count_ratio':ratio,'noise_factor':.2,'noise_offset':(offset or [.3])[0]},
                {'type':'minecraft:in_square'},
                {'type':'minecraft:surface_water_depth_filter','max_water_depth':0},
                {'type':'minecraft:heightmap','heightmap':'MOTION_BLOCKING_NO_LEAVES'},{'type':'minecraft:biome'}]
                +([{'type':'minecraft:rarity_filter','chance':rarity}] if rarity>1 else [])})
    p=D/'worldgen/biome'/f'{b}.json';d=load(p)
    feats=[f for f in d['features'][9] if not f.startswith('minecraft:trees_')
           and f!='minecraft:dark_forest_vegetation']
    feats=[f for f in feats if not f.startswith('agartha:vanilla_tree_background_')]
    if mix: feats.append(f'agartha:vanilla_tree_background_{b}')
    d['features'][9]=feats; put(p,d)
water_biomes=load(D/'tags/worldgen/biome/has_surface_water.json')['values']
for b in water_biomes:
    p=D/'worldgen/biome'/(b.split(':')[1]+'.json'); d=load(p)
    if 'minecraft:seagrass_river' not in d['features'][8]: d['features'][8].append('minecraft:seagrass_river')
    if 'minecraft:patch_sugar_cane' not in d['features'][9]: d['features'][9].append('minecraft:patch_sugar_cane')
    put(p,d)
put(D/'worldgen/configured_feature/pearlcap.json',{'type':'agartha:pearlcap','config':{}})
put(D/'worldgen/placed_feature/pearlcap.json',{'feature':'agartha:pearlcap','placement':[
    {'type':'minecraft:rarity_filter','chance':8},{'type':'minecraft:in_square'},
    {'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':30},'max_inclusive':{'absolute':75}}},
    {'type':'minecraft:environment_scan','direction_of_search':'down','max_steps':12,
     'target_condition':{'type':'minecraft:solid'},'allowed_search_condition':{'type':'minecraft:matching_blocks','blocks':['minecraft:air']}},
    {'type':'minecraft:random_offset','xz_spread':0,'y_spread':1},{'type':'minecraft:biome'}]})
p=D/'worldgen/biome/dreaming_deep.json';d=load(p)
if 'agartha:pearlcap' not in d['features'][9]: d['features'][9].append('agartha:pearlcap')
# Cave flora must sample cave floors, never the top-of-world heightmap.
for plant in ['dreamroot_flower','pearlcap_small']:
    p=D/'worldgen/placed_feature'/f'cave_{plant}.json'
    d=load(D/'worldgen/placed_feature/pearlcap.json');d['feature']='agartha:flora_'+plant;d['placement'][0]={'type':'minecraft:count','count':3}
    d['placement']+=plant_cluster;put(p,d)
d['feature']='agartha:pearlcap'
p=D/'worldgen/biome/dreaming_deep.json';d=load(p)
d['features'][9]=[f.replace('agartha:flora_dreamroot_flower','agartha:cave_dreamroot_flower').replace('agartha:flora_pearlcap_small','agartha:cave_pearlcap_small') for f in d['features'][9]]
put(p,d)
for p in (D/'worldgen/biome').glob('*.json'):
    d=load(p)
    d['features']=[list(dict.fromkeys(fs)) for fs in d['features']]
    # Shared features (e.g. sugar cane) are ordered globally by feature_order.py below.
    put(p,d)
put(D/'worldgen/configured_feature/laced_roots.json',{'type':'agartha:laced_roots','config':{}})
d=load(D/'worldgen/placed_feature/pearlcap.json');d['feature']='agartha:laced_roots';d['placement'][0]={'type':'minecraft:count','count':3}
d['placement'][2]['height']['min_inclusive']={'absolute':5};d['placement'][2]['height']['max_inclusive']={'absolute':40}
put(D/'worldgen/placed_feature/laced_roots.json',d)
p=D/'worldgen/biome/understory.json';d=load(p)
if 'agartha:laced_roots' not in d['features'][9]:d['features'][9].append('agartha:laced_roots')
put(p,d)
print('Flora resource chains:',len(registered))
from flora_new_families import wire
wire(globals())
import biome_vegetation
biome_vegetation.apply()
# Vanilla biomes share the dimension; keep every biome list in one cycle-free order.
if feature_order.reorder(write=True): raise SystemExit('feature order cycle remains')
