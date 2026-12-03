"""Supplemental wood content. Called by generate_flora before emissive baking.

All block inputs are supplied artwork; no texture substitutions or boat entities.
"""
import copy

HOMES={
 'frostpine':['frost_heath','snowy_beach','snowy_cliffs','frostspire_ranges','auroral_den'],
 'galewood':['windward_steppe'], 'cinderthorn':['sunscorch_scrub','canyon','volcanic_cliffs','ember_basin'],
 'cloudcedar':['cloudbreak_highlands'], 'brinewood':['reefstrand','sunlit_shallows','tropics_beach'],
 'sinterwood':['hot_springs'], 'azurecap':['azure_caverns'], 'hollowwood':['understory'],
 'moonbirch':['foggy_hills','mistwood'], 'crimsonmaple':['woodland_edge','lush_forest'],
 'goldenash':['windward_steppe','woodland_edge'], 'cragpine':['cliffs','stony_shore','snowy_cliffs'],
 'bloomwillow':['lush_forest','sadistic_swamp_hills'], 'glassroot':['volcanic_beach','volcano'],
 'dreamcap':['dreaming_deep'], 'bonewood':['ominous_woods','canyon']}
EXTRAS={'frostpine':'cone','galewood':'tumbleweed','cinderthorn':'thorns','cloudcedar':'mist_moss',
 'brinewood':'coral_fruit','sinterwood':'crust','azurecap':'shelf','hollowwood':'stalagwood',
 'moonbirch':'catkin','crimsonmaple':'fallen_leaf','goldenash':'seedpod','cragpine':'boulder_moss',
 'bloomwillow':'blossom_vine','glassroot':'shard','dreamcap':'shelf','bonewood':'ribs'}
SNOWY=['snowy_beach','snowy_cliffs','frostspire_ranges','auroral_den']

def generate(g):
    A,D,R=g['A'],g['D'],g['R']; put,load,walk=g['put'],g['load'],g['walk']
    vanilla,provider,state=g['vanilla'],g['provider'],g['state']
    item,loot,tag=g['item'],g['self_loot'],g['tag']
    registered=g['registered']
    def special(n,template,texture):
        d=vanilla('assets/minecraft/blockstates/'+template+'.json')
        import re
        refs=set(re.findall(r'minecraft:block/([^" ]+)',str(d).replace("'",'"')))
        mapping={src:src.replace(template,n) if template in src else n+'_inside' for src in refs}
        for src,target in mapping.items():
            model=vanilla('assets/minecraft/models/block/'+src+'.json')
            model['textures']={k:'agartha:block/'+texture for k in model.get('textures',{})}
            put(A/'models/block'/(target+'.json'),model)
        put(A/'blockstates'/(n+'.json'),walk(d,lambda s:'agartha:block/'+mapping[s.removeprefix('minecraft:block/')] if s.startswith('minecraft:block/') and s.removeprefix('minecraft:block/') in mapping else s))
        put(D/'loot_table/blocks'/(n+'.json'),loot(n));item(n)
    for fam,m in g['SUPPLEMENTAL'].items():
        extra=fam+'_'+EXTRAS[fam]
        if not (A/'textures/block'/(extra+'.png')).exists(): raise SystemExit('Missing extra '+extra)
        if fam in ('azurecap','dreamcap'):
            special(fam+'_log','mushroom_stem',fam+'_log')
            # Mushroom multipart models are single faces, not full cubes. Keep
            # that geometry and route only the two exposed ends to the end texture.
            end=fam+'_log_end'
            put(A/'models/block'/(end+'.json'),{'parent':'minecraft:block/template_single_face','textures':{'texture':'agartha:block/'+fam+'_log_top'}})
            logstate=load(A/'blockstates'/(fam+'_log.json'))
            for part in logstate['multipart']:
                if part.get('when',{}).get('up')=='true' or part.get('when',{}).get('down')=='true':part['apply']['model']='agartha:block/'+end
            put(A/'blockstates'/(fam+'_log.json'),logstate)
            inventory=fam+'_log_inventory'
            put(A/'models/block'/(inventory+'.json'),{'parent':'minecraft:block/cube_bottom_top','textures':{'side':'agartha:block/'+fam+'_log','top':'agartha:block/'+fam+'_log_top','bottom':'agartha:block/'+fam+'_log_top'}})
            item(fam+'_log','block/'+inventory)
            special(m['leaves'],'brown_mushroom_block',m['leaves'])
            put(D/'loot_table/blocks'/(m['leaves']+'.json'),loot(m['leaves']))
            # Caps are mushroom tissue, never leaf-decaying blocks.
            g['tags'].get('leaves',set()).discard(m['leaves'])
            tag('mushroom_grow_block',[m['leaves']])
        elif fam=='hollowwood':
            special('hollowwood_roots','mangrove_roots','hollowwood_roots')
            g['tags'].get('leaves',set()).discard('hollowwood_roots')
        if fam=='frostpine':
            n='frostpine_leaves_snowy'
            put(A/'blockstates'/(n+'.json'),{'variants':{'':{'model':'agartha:block/'+n}}})
            put(A/'models/block'/(n+'.json'),{'parent':'minecraft:block/cube_all','textures':{'all':'agartha:block/'+n},'render_type':'minecraft:cutout_mipped'})
            item(n);d=load(D/'loot_table/blocks/frostpine_leaves.json');d=walk(d,lambda s:s.replace('agartha:frostpine_leaves','agartha:'+n));put(D/'loot_table/blocks'/(n+'.json'),d)
            registered[n]={'kind':'special'};tag('leaves',[n])
        if extra=='sinterwood_crust':
            put(A/'models/block'/(extra+'.json'),{'parent':'minecraft:block/cube_all','textures':{'all':'agartha:block/'+extra}})
        else:
            put(A/'models/block'/(extra+'.json'),{'parent':'minecraft:block/cross','textures':{'cross':'agartha:block/'+extra},'render_type':'minecraft:cutout'})
            if extra not in ('azurecap_shelf','dreamcap_shelf','cloudcedar_mist_moss'):tag('small_flowers',[extra])
        put(A/'blockstates'/(extra+'.json'),{'variants':{'':{'model':'agartha:block/'+extra}}})
        item(extra);put(D/'loot_table/blocks'/(extra+'.json'),loot(extra));registered[extra]={'kind':'special'}
        g['lang']['block.agartha.'+extra]=extra.replace('_',' ').title()
        if fam in ('azurecap','dreamcap'):
            tree={'type':'agartha:giant_mushroom','config':{'cap_provider':provider(m['leaves']),
                  'stem_provider':provider(m['log']),'foliage_radius':4,
                  'can_place_on':{'type':'minecraft:solid'}}}
        else:
            template='spruce' if fam in ('frostpine','cloudcedar','cragpine') else 'oak'
            cfg=copy.deepcopy(vanilla('data/minecraft/worldgen/configured_feature/'+template+'.json')['config'])
            cfg['trunk_provider']=provider(fam+'_wood' if fam=='bloomwillow' else m['log'],{'axis':'y'})
            leafprops={} if fam=='hollowwood' else {'persistent':'true' if fam in ('glassroot','bonewood') else 'false','distance':'7','waterlogged':'false'}
            cfg['foliage_provider']=provider(m['leaves'],leafprops)
            heights={'frostpine':(6,3),'cloudcedar':(11,5),'galewood':(5,3),'brinewood':(5,3),'cinderthorn':(4,3),
              'sinterwood':(4,2),'hollowwood':(8,3),'moonbirch':(7,4),'crimsonmaple':(8,4),'goldenash':(10,5),
              'cragpine':(6,4),'bloomwillow':(7,3),'glassroot':(5,3),'bonewood':(5,4)}
            h,r=heights[fam];cfg['trunk_placer'].update(base_height=h,height_rand_a=r,height_rand_b=0)
            if fam=='crimsonmaple':cfg['trunk_placer']['type']='minecraft:forking_trunk_placer'
            lean={'galewood':3,'brinewood':2,'bloomwillow':2,'goldenash':1,'glassroot':2}
            if fam in lean:cfg['trunk_placer']={'type':'agartha:leaning_trunk','base_height':h,'height_rand_a':r,'height_rand_b':0,'direction':'east','amount':lean[fam],'width':2 if fam=='bloomwillow' else 1}
            if fam not in ('frostpine','cloudcedar','cragpine'):
                cfg['foliage_placer']={'type':'minecraft:blob_foliage_placer','radius':3 if fam in ('crimsonmaple','bloomwillow','hollowwood') else 2,'offset':0,'height':3 if fam=='goldenash' else 2}
            cfg['decorators']=[]
            if fam in ('glassroot','bonewood'):
                # Vanilla random_spread has explicit attempts, preserving leaf holes.
                cfg['foliage_placer']={'type':'minecraft:random_spread_foliage_placer','radius':2,'offset':0,'foliage_height':2,'leaf_placement_attempts':12}
            if fam in ('bloomwillow','hollowwood','cloudcedar'):
                hanging='hollowwood_roots' if fam=='hollowwood' else 'bloomwillow_leaves' if fam=='bloomwillow' else extra
                cfg['decorators'].append({'type':'agartha:curtain','provider':provider(hanging,{'persistent':'true'} if fam=='bloomwillow' else None),'min_length':3 if fam=='bloomwillow' else 2,'max_length':5,'probability':.18,'from_logs':fam=='hollowwood'})
            if fam in ('moonbirch','brinewood','bloomwillow'):
                cfg['decorators'].append({'type':'minecraft:attached_to_leaves','probability':.08,'exclusion_radius_xz':1,'exclusion_radius_y':1,'required_empty_blocks':1,'directions':['down'],'block_provider':provider(extra)})
            elif fam not in ('cloudcedar','hollowwood'):
                if fam=='sinterwood':cfg['below_trunk_provider']=provider(extra)
                else: cfg['decorators'].append({'type':'minecraft:place_on_ground','tries':4,'radius':3,'height':2,'block_state_provider':provider(extra)})
            tree={'type':'minecraft:tree','config':cfg}
        put(D/'worldgen/configured_feature'/(fam+'_tree.json'),tree)
        if fam=='frostpine':
            snowy=copy.deepcopy(tree);snowy['config']['foliage_provider']=provider('frostpine_leaves_snowy',{'persistent':'false','distance':'7','waterlogged':'false'})
            put(D/'worldgen/configured_feature/frostpine_snowy_tree.json',snowy)
        natural={'type':'agartha:habitat_tree','config':{'family':fam,'feature':'agartha:'+fam+'_tree'}}
        put(D/'worldgen/configured_feature'/('flora_'+fam+'_trees.json'),natural)
        placement=[{'type':'minecraft:noise_based_count','noise_to_count_ratio':2 if fam in ('cloudcedar','azurecap','dreamcap') else 1,'noise_factor':.2,'noise_offset':.5}, {'type':'minecraft:in_square'}]
        if fam in ('azurecap','dreamcap','hollowwood'):
            placement=[placement[0],{'type':'minecraft:count_on_every_layer','count':4}]
        else:placement += [{'type':'minecraft:surface_water_depth_filter','max_water_depth':0},{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}]
        if fam not in ('cloudcedar','azurecap','dreamcap','moonbirch','sinterwood'):placement.append({'type':'minecraft:rarity_filter','chance':4 if fam in ('bonewood','glassroot','cragpine') else 2})
        placement.append({'type':'minecraft:biome'})
        put(D/'worldgen/placed_feature'/('flora_'+fam+'_trees.json'),{'feature':'agartha:flora_'+fam+'_trees','placement':placement})
    # Separate sparse cave-floor extra: survives on stone, unlike ordinary grass.
    put(D/'worldgen/configured_feature/hollowwood_stalagwood.json',{'type':'minecraft:simple_block','config':{'to_place':provider('hollowwood_stalagwood')}})
    placed=load(D/'worldgen/placed_feature/flora_hollowwood_trees.json');placed['feature']='agartha:hollowwood_stalagwood'
    put(D/'worldgen/placed_feature/hollowwood_stalagwood.json',placed)

def wire(g):
    D,load,put=g['D'],g['load'],g['put']
    for p in (D/'worldgen/biome').glob('*.json'):
        d=load(p)
        ids={'agartha:flora_'+fam+'_trees' for fam in HOMES}
        ids.add('agartha:hollowwood_stalagwood')
        d['features'][9]=[f for f in d['features'][9] if f not in ids]
        features=['agartha:flora_'+fam+'_trees' for fam,homes in sorted(HOMES.items()) if p.stem in homes]
        if p.stem=='understory':features.append('agartha:hollowwood_stalagwood')
        # Shared supplemental features always follow all pre-existing features.
        tail=[f for f in d['features'][9] if f in ('agartha:surface_obsidian','agartha:surface_crying_obsidian')]
        d['features'][9]=[f for f in d['features'][9] if f not in tail]+features+tail
        put(p,d)
