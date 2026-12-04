#!/usr/bin/env python3
"""Author the seeded terrain graph; no runtime generation or gameplay tests.

Keep amplitudes and smooth masks here so numeric changes remain reviewable.
All expressions use the pinned vanilla density-function codecs.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/data/agartha/worldgen'
def write(kind, name, value):
    p = ROOT / kind / (name + '.json')
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, indent=2) + '\n')
def ref(name): return 'agartha:' + name
def op(name, a, b): return {'type':'minecraft:'+name,'argument1':a,'argument2':b}
def add(a,b): return op('add',a,b)
def mul(a,b): return op('mul',a,b)
def sub(a,b): return add(a,mul(-1,b))
def clamp(x, lo=0, hi=1): return {'type':'minecraft:clamp','input':x,'min':lo,'max':hi}
# Temperature/humidity regions are sampled 1.3x denser than their noise definitions, so
# climate regions are ~23% narrower. Every read must use the same scale (router included:
# noise_settings/agartha.json and the hand-written foggy_twin, swamp_t_blend, volcano_blend) or biomes and terrain drift apart.
CLIMATE_SCALE=1.3
def noise(n, scale=1):
    if n in ('temperature','vegetation'): scale*=CLIMATE_SCALE
    return {'type':'minecraft:noise','noise':ref(n),'xz_scale':scale,'y_scale':0}
def smooth(x): return mul(mul(x,x),sub(3,mul(2,x)))
# ramp/band as one agartha:smooth_band node: the same arithmetic in the same order, but the
# input is evaluated once (as vanilla nodes, smooth() repeated x three times and band six).
def ramp(x,lo,hi): return {'type':'agartha:smooth_band','input':x,'a_lo':lo,'a_scale':1/(hi-lo)}
def band(x,lo,hi,fade):
    return {'type':'agartha:smooth_band','input':x,'a_lo':lo-fade,'a_scale':1/(lo-(lo-fade)),
            'b_lo':hi,'b_scale':1/((hi+fade)-hi)}
def cache(x): return {'type':'minecraft:cache_2d','argument':x}
def blend(a,b,weight,lower_only=False):
    return {'type':'agartha:terrain_blend','from':a,'to':b,'alpha':weight,'lower_only':lower_only}
def save(n,x): write('density_function',n,x)
C=ref('cached_continentalness')
# Climate is read many times per column; one column-cached sample each. Inputs sampled at
# other positions (contour_distance, volcano_cone, coast_cliff_margin) keep raw noise().
for _n,_k in [('climate_temperature','temperature'),('climate_humidity','vegetation'),
              ('climate_erosion','erosion'),('climate_ridges','ridges')]: save(_n,noise(_k))
E=ref('climate_erosion'); H=ref('climate_humidity'); T=ref('climate_temperature'); W=ref('climate_ridges')
COAST_START=-.42
LAND_START=-.32
for n,octave,amps in [('rolling_hills',-7,[1,.25]),('plateaus',-10,[1,.15]),
                       ('mountain_peaks',-7,[1,.65,.25]),
                       ('river_channels',-8,[1,.35,.15]),('river_regions',-11,[1]),
                       ('lake_basins',-8,[1,.4]),('large_lake_basins',-10,[1,.15]),
                       # Mid-scale ridged relief for non-lowland terrain and summit spires.
                       ('rugged_hills',-6,[1,.4]),('peak_spires',-5,[1,.5]),
                       # Second gorge set so Canyon reads as a network, not one cut.
                       ('canyon_channels',-7,[1,.3]),
                       # Fine digits seed the sparse volcano-cone grid (see VolcanoConeDensity).
                       ('volcano_jitter',-3,[1])]:
    write('noise',n,{'firstOctave':octave,'amplitudes':amps})
def absv(x): return {'type':'minecraft:abs','argument':x}
def ridged(x): return mul(sub(1,absv(x)),sub(1,absv(x)))  # sharp crests along noise zero-lines
def softcap(x,start,keep): return op('min',x,add(start*(1-keep),mul(keep,x)))
# Broader climate cells, especially erosion/weirdness: the old short wavelengths
# could cut thin ribbons across otherwise large temperature/humidity regions.
for n,octave,amps in [('temperature',-12,[1,.08]),('vegetation',-10,[1,.08]),
                       ('erosion',-10,[1,.25,.08]),('ridges',-10,[1,.15,.04])]:
    write('noise',n,{'firstOctave':octave,'amplitudes':amps})

# One continuous cubic from deep ocean to the land boundary. No temperature steps.
# The open ocean falls to Y30 where continentalness reaches -0.72. Continentalness noise
# seldom goes below about -0.75 (Deep Ocean centres sit near -0.70), so the old -0.9
# endpoint left basins bottoming out near Y55. The shelf near the coast stays shallow.
save('ocean_bathymetry',add(30,mul(75,ramp(C,-.72,-.32))))
# Registered density roots use DIRECT_CODEC, which does not accept bare holder
# references. Keep the shared floor reference inside a valid typed wrapper.
save('shore_surface',cache(ref('coastal_surface')))
save('icy_ocean_floor',cache(ref('coastal_surface')))
save('shallow_ocean_floor',cache(ref('coastal_surface')))

# Bring inland hills in sooner; the former 0.40-wide fade suppressed 96–100%
# of their height in the user's coastal samples. Shared banks bridge both routes
# with the same value and slope, rather than flattening every shore at sea level.
inland=ramp(C,LAND_START,-.12)
detail=noise('terrain_detail',.35)
# Non-lowland country (E below the low-relief class) gains ridged 64-block hills
# and wider rolling hills; the old saturated ramp produced flat-topped swells.
rugged=sub(1,ramp(E,.2,.45))
save('hill_height',add(mul(22,ramp(noise('rolling_hills'),-.55,.6)),
    mul(rugged,add(mul(18,ridged(noise('rugged_hills'))),mul(4,noise('terrain_detail',.7))))))
bank_weight=mul(ramp(C,-.40,LAND_START),sub(1,ramp(C,LAND_START,-.10)))
save('coastal_bank',cache(mul(bank_weight,add(5,add(mul(2.5,clamp(detail,-1,1)),mul(.5,ref('hill_height')))))))
save('seabed_base',cache(add(ref('ocean_bathymetry'),ref('coastal_bank'))))
# Seabed relief, so ocean floors are not one smooth bowl: 64-block mounds and basins, sharp
# 32-block ridges and troughs along the ridge noise's zero lines, and metre-scale roughness.
# The shape is clamped to [-1, 0.9] and scaled by 0.55 per block of water over the base
# floor (at most 16), so a bump never rises past half the water depth (no new islands,
# shores above sea level unchanged) and the deepest troughs stay above Y14.
for n,octave,amps in [('seabed',-6,[1,.5,.25]),('seabed_ridges',-5,[1,.3])]:
    write('noise',n,{'firstOctave':octave,'amplitudes':amps})
seabed_shape=clamp(add(mul(.75,noise('seabed')),add(sub(.45,mul(.9,absv(noise('seabed_ridges')))),
    mul(.25,noise('terrain_detail',.5)))),-1,.9)
SEABED_RELIEF_PER_DEPTH=.55
SEABED_RELIEF_MAX=16
save('ocean_relief',cache(mul(clamp(mul(SEABED_RELIEF_PER_DEPTH,sub(104,ref('seabed_base'))),0,SEABED_RELIEF_MAX),seabed_shape)))
save('coastal_surface',cache(add(ref('seabed_base'),ref('ocean_relief'))))
save('land_surface_flat',add(add(105,ref('coastal_bank')),mul(inland,add(mul(8,ramp(C,-.32,1)),mul(2,detail)))))
save('land_surface_base',add(add(105,ref('coastal_bank')),mul(inland,add(mul(29,ramp(C,-.32,1)),mul(8,detail)))))
save('plateau_height',mul(10,mul(ramp(C,.1,.4),ramp(noise('plateaus'),.3,.55))))
save('land_surface_landforms',add(ref('land_surface_relief'),mul(inland,
    add(ref('hill_height'),ref('plateau_height')))))
swamp=mul(band(T,-.34,.12,.08),mul(ramp(H,.4,.6),mul(band(C,.08,.65,.1),
    mul(ramp(W,.45,.65),ramp(E,0,.35)))))
wet_surface=add(105,mul(1.5,detail))
ordinary=ref('land_surface_landforms')
save('wetland_surface',blend(ordinary,wet_surface,swamp))
volcano_region=mul(band(T,.64,1,.08),mul(band(H,-1,.25,.1),
    mul(band(C,0,1,.1),mul(band(E,-1,-.05,.1),band(W,-.4,.6,.1)))))
apron=mul(.96,op('max',ref('volcano_blend'),volcano_region))
landforms=ref('wetland_surface')
# Rare pointed stratovolcanoes rise from the even apron; the density function makes
# volcanic-coast cones much smaller. It samples climate at candidate centres, so inputs
# must be pure noise (no cache_column nodes).
# The cone asks the biome source itself (Volcano mostly wins by nearest-climate
# fallback outside its declared ranges; coast hosts are explicit), from raw climate noises.
climate={k:noise(n) for k,n in [('temperature','temperature'),('humidity','vegetation'),
    ('continentalness','continentalness'),('erosion','erosion'),('weirdness','ridges')]}
cone={'type':'agartha:volcano_cone','climate':climate,'jitter':ref('volcano_jitter'),
      'cell_size':352,'radius':116,'height':110,'crater_radius':8,'crater_depth':15,'flank_probe':.45}
save('volcano_cone_height',cone)
save('volcano_apron_surface',add(blend(landforms,add(ref('land_surface_flat'),5),apron),ref('volcano_cone_height')))

# Smooth erosion interpolation; the optional highland contribution is reduced
# away from ridges. Preserve highland material profiles and their named paths.
w=ramp(mul(-1,E),-.35,.35)
# High-relief terrain must develop before the rare E=-1 extreme. Inland-only
# shoulders leave the sea join untouched; the same erosion/W axes select biomes.
high=mul(ramp(mul(-1,E),.25,.65),ramp(C,-.12,.18))
base=blend(ref('land_surface_flat'),ref('land_surface_base'),w)
# Canyon country is a flat-topped table cut by a network of gorges. Each gorge has
# three ~1-block-wide wall transitions (vertical steps), giving terraced walls
# and a flat floor ~60 blocks below the rim. W joins the mask so neighbouring
# hot/dry biomes outside the Canyon weirdness band keep their own terrain.
canyon_mask=mul(band(T,.35,.85,.1),mul(band(H,-1,-.1,.1),mul(band(C,-.2,.75,.1),
    mul(band(E,-1,-.35,.1),band(W,.12,.82,.08)))))
gorge=op('min',absv(noise('river_channels')),mul(1.25,absv(noise('canyon_channels'))))
def wall(lo,hi): return sub(1,ramp(gorge,lo,hi))
gorge_depth=add(mul(22,wall(.24,.255)),add(mul(20,wall(.15,.165)),mul(20,wall(.07,.085))))
canyon_table=add(ref('land_surface_flat'),add(70,mul(8,noise('plateaus'))))
ordinary_relief=add(base,mul(sub(ref('land_surface_highlands'),ref('land_surface_base')),high))
# The climate fade at the Canyon edge used to lower the table smoothly, so the gorge
# walls ran out into a sloped valley. Quantising the mask into four tiers turns the
# edge into stepped mesas with vertical risers, like the gorge walls inside.
def tiers(m,n=4,w=.03):
    out=0
    for k in range(n): out=add(out,mul(1/n,ramp(m,(k+.5)/n-w,(k+.5)/n+w)))
    return out
save('land_surface_relief',blend(ordinary_relief,sub(canyon_table,gorge_depth),tiers(canyon_mask)))
# Ordinary highlands use ridge lift without the cliff-only overhang term.
# No range_choice on temperature/humidity: adjacent climates meet continuously.
ridge=ref('highland_ridge')
save('highland_ridge',ramp(W,-.5,.65))
# A raised shoulder gives alpine country height; ridged (1-|n|)^2 peaks give sharp
# crests and saddles instead of the old saturated, flat-topped peak ramp. The
# deepest-erosion inland cells (Jagged Peaks and its neighbours) add crest-bound
# spires. A soft cap above Y300 keeps summits inside the 384-block build range.
peaks=ridged(noise('mountain_peaks'))
jag=mul(ramp(mul(-1,E),.5,.68),ramp(C,.12,.3))
spires=mul(jag,add(mul(48,mul(peaks,peaks)),mul(26,mul(peaks,ridged(noise('peak_spires'))))))
high_lift=add(add(55,add(mul(75,ridge),mul(48,peaks))),spires)
save('land_surface_highlands',softcap(add(ref('land_surface_base'),high_lift),300,.4))

# True cliffs are coastal. The sea face is a ~3-block step across a wiggling
# continentalness contour, measured in blocks (contour_distance = f/|grad f|):
# C changes ~0.001/block in one place and ~0.0001 in another, so the old C-unit
# ramp made 16-50-block sloped walls. Inland, the lift fades over a wide C band so
# the cliff-top plateau descends into the land behind it.
FACE=1.5
# The face sits inside the (narrowed) coast band -0.40..-0.35, so its top is a cliff biome.
face_field=sub(noise('continentalness'),add(-.39,mul(.006,noise('cliff_detail',.25))))
# Cutoffs: continentalness changes at most ~0.001 per block and the climate margin at
# most ~0.004, so beyond these field values the contour is >64 blocks away and one sample
# suffices (most columns, instead of five).
save('cliff_face_distance',{'type':'agartha:contour_distance','input':face_field,'step':2,'limit':64,'cutoff':.1})
face_c=ref('cliff_face_distance')
face=ramp(face_c,-FACE,FACE)
landside=sub(1,ramp(C,-.36,-.17))
# The lift covers exactly the columns where a cliff biome wins the coast band: the
# block-distance contour of the biome source's own cliff margin. An erosion threshold
# also lifted Sunlit Shallows/Reefstrand (they win E -0.1..0.35 in warm humid climates)
# into sand plateaus with a sheer wall at the land edge. The headland wall stands ~3
# blocks inside the cliff biome, and the lift only reaches full height ~20 blocks in,
# so thin cliff-biome strips become low ledges instead of 40-block fins.
cliff_climate={k:noise(n) for k,n in [('temperature','temperature'),('humidity','vegetation'),
    ('continentalness','continentalness'),('erosion','erosion'),('weirdness','ridges')]}
headland_field={'type':'agartha:coast_cliff_margin','climate':cliff_climate}
# Since coast_band.py tiles the band at offset 0, the margin is about |E - split|, under the
# 0.3 cutoff across most of the coast strip, so almost every column took five climate samples
# (noise p95 20.5 -> 26.9 ms). The distance is smooth: evaluate it on a 4-block grid and
# interpolate (25 corner evaluations per chunk instead of 256 columns).
save('cliff_headland_distance',{'type':'agartha:contour_distance','input':headland_field,'step':2,'limit':64,'cutoff':.3,'grid':4})
headland_c=ref('cliff_headland_distance')
# Neighbouring coast (beaches, shallows) rises as a ~40-block shoulder to 35% of the
# lift, so a headland meets them with a slope and a lower wall instead of a full-height
# wall over flat sand.
# The headland wall is sheer only along the coast band. Inland, where the lifted cliff
# plateau meets inland biomes, it becomes a ~48-block slope instead of a 40-block wall.
coast_sheer=sub(1,ramp(C,-.33,-.25))
def headland_reach(hc):
    core=add(mul(coast_sheer,ramp(hc,1.5,4.5)),mul(sub(1,coast_sheer),ramp(hc,-24,24)))
    return add(mul(core,add(.6,mul(.4,ramp(hc,4,10)))),mul(sub(1,core),mul(.35,ramp(hc,-40,1.5))))
cliff_reach=mul(landside,headland_reach(headland_c))
cliff_weight=mul(face,cliff_reach)
save('coastal_cliff_weight',cache(cliff_weight))
# Ridged relief rides on the lift: cliff tops vary ~15 blocks along the coast and
# the plateau behind them is broken country, not one smooth ramp down to the land.
coast_lift=add(add(30,mul(4,clamp(detail,-1,1))),mul(16,ridged(noise('rugged_hills'))))
# The lift starts from held land level, not from the bathymetry: that already falls
# ~20-40 blocks toward the seabed before the face contour, which turned the sea face
# into a 60-block smooth ramp. cliff_lift is the full height of the face over the
# local default surface (seabed on the sea side).
cliff_top=add(op('max',ref('land_surface_default'),add(108,mul(2,clamp(detail,-1,1)))),coast_lift)
# A cone on a volcanic cliff coast replaces the cliff: no 30-block step on its flank.
save('cliff_lift',cache(mul(sub(cliff_top,ref('land_surface_default')),sub(1,ramp(ref('volcano_cone_height'),4,30)))))
# The sea side of the face sat on the bank, a flat stone shelf at sea level, so the
# cliff foot was a dry platform with a 1-block water sheet beyond it. Near the face
# (fading out ~20-48 blocks seaward) the foot is dug to ~Y99, so the sea reaches the wall.
foot_dip=mul(mul(mul(ramp(face_c,-48,-20),sub(1,face)),cliff_reach),clamp(sub(ref('land_surface_default'),99),0,12))
save('land_surface',sub(add(ref('land_surface_default'),mul(cliff_weight,ref('cliff_lift'))),foot_dip))
# Overhangs/notches move the face with height instead of carving slabs: near the
# top it juts ~5 blocks seaward (lip), at Y110-122 it recedes ~4 blocks (sea notch),
# and 3D noise adds +/-2-block ledges. Only columns within ~14 blocks of the face
# evaluate the 3D term (mul short-circuits on a zero first argument).
# Face distance first: mul short-circuits, so open sea never evaluates the headland.
near_face=mul(band(face_c,-10,10,4),cliff_reach)
# The notch and lip heights and depths wander along the coast (~100-block noise), and a
# vertically squashed 3D noise adds uneven ledge strata, so the bands are not one uniform
# groove along every cliff.
def noise3(n,xz,y): return {'type':'minecraft:noise','noise':ref(n),'xz_scale':xz,'y_scale':y}
wander=noise('cliff_detail',.04)
depth_var=noise('rugged_hills',.6)
notch_y=sub('minecraft:y',mul(7,wander))
lip_y=sub('minecraft:y',mul(9,depth_var))
shift=add(mul(add(5,mul(3,wander)),ramp(lip_y,126,138)),
      add(mul(sub(-4,mul(2.5,depth_var)),band(notch_y,108,121,3)),
      add(mul(2,noise3('cliff_detail',.5,.9)),mul(1.5,noise3('cliff_detail',.2,3.0)))))
# Evaluated once per block (cache_once): the face and side-wall terms both read it.
save('cliff_shift',{'type':'minecraft:cache_once','argument':shift})
shift=ref('cliff_shift')
save('cliff_face_mask',near_face)
# The sheer side walls where a headland drops to lower coast (beaches, shallows, the
# shoulder) get the same lip, notch and ledges: the shift moves the headland contour.
# Inland, where the wall is a broad slope, coast_sheer fades the term out.
save('cliff_headland_mask',mul(band(headland_c,-6,12,4),mul(coast_sheer,mul(face,landside))))
face_overhang=mul(ref('cliff_face_mask'),mul(ref('cliff_lift'),sub(ramp(add(face_c,shift),-FACE,FACE),face)))
save('cliff_headland_shifted',{'type':'minecraft:cache_once','argument':add(headland_c,shift)})
headland_overhang=mul(ref('cliff_headland_mask'),mul(ref('cliff_lift'),
    sub(headland_reach(ref('cliff_headland_shifted')),headland_reach(headland_c))))
save('cliff_overhang',{'type':'minecraft:range_choice','input':'minecraft:y',
    'min_inclusive':100,'max_exclusive':190,
    'when_in_range':add(face_overhang,headland_overhang),'when_out_of_range':0})
# Keep the Y-aware face offset outside all column-cached surface functions.
save('land_height',add(sub(ref('cached_land_surface'),'minecraft:y'),ref('cliff_overhang')))

# Rivers are zero-contours (connected across chunks), not independent pool
# placements. A broad regional mask keeps networks sparse; widths broaden at sea.
# Humid Tropics (T>.68, H>.4) carry rivers and lakes too; dry hot biomes stay dry.
wet_temperature=op('max',band(T,-.72,.60,.12),mul(ramp(T,.5,.65),ramp(H,.25,.45)))
wet=mul(ramp(E,-.15,.35),mul(ramp(H,.05,.35),wet_temperature))
save('surface_water_mask',cache(mul(wet,ramp(C,COAST_START,LAND_START))))
channel={'type':'minecraft:abs','argument':noise('river_channels')}
delta=mul(1.7,sub(1,ramp(C,-.32,-.05)))
width=add(1,delta)
distance=mul(channel,sub(85,mul(32,delta)))
# Bank ceiling climbs continuously away from the core. min only lowers terrain.
ceiling=add(100,mul(45,ramp(distance,.25,2.4)))
region=ramp(noise('river_regions'),-.1,.20)
river=mul(ref('surface_water_mask'),region)
original=ref('land_surface')
river_surface=blend(original,ceiling,river,lower_only=True)
save('river_surface',cache(river_surface))

# Mostly small noise basins, with much rarer broad basins. Smooth depressions can
# meet river contours and become joined water bodies without cross-chunk writes.
small=ramp(noise('lake_basins'),.55,.72)
large=ramp(noise('large_lake_basins'),.72,.85)
lake=mul(ref('surface_water_mask'),op('max',small,large))
save('hydrology_surface',cache(blend(ref('river_surface'),101,lake,lower_only=True)))
save('cached_land_surface',cache(ref('hydrology_surface')))
save('land_surface_default',{'type':'minecraft:range_choice','input':C,
    # Coastal cones (Volcanic Beach / Volcanic Cliffs calderas) rise from shore and seabed.
    'min_inclusive':-1000000,'max_exclusive':LAND_START,'when_in_range':add(ref('coastal_surface'),ref('volcano_cone_height')),
    'when_out_of_range':op('max',105,ref('volcano_apron_surface'))})

save('cave_weirdness',cache(W))
# Fuse the original cave guards, evaluating land_height once per block.
# Minecraft already adds the outer cell cache; an inner cave cache would eagerly
# sample noise above/below caves, even when the height/depth guards exclude it.
save('final_density',{'type':'agartha:guarded_cave',
    'terrain':ref('land_height'),'continents':C,
    # Dreaming Deep (W >= 0.55, Y30-75) is a biome of vast caverns: there the chamber
    # threshold drops from 0.62 to ~0.27. Without this the band was nearly solid stone
    # (seed 24680: one 3-block gap in a Y1-111 column) and only its decorations ran.
    # The Y band comes first: mul short-circuits, so other heights skip the W noise.
    # Azure Caverns (middle W, Y55-95) gets a milder +0.15 (threshold ~0.47) between Y60
    # and 90: it spans all middle-weirdness land, so Dreaming Deep's strength would hollow
    # out the whole layer under the surface. Weirdness is read once per column.
    # The boost (0..0.5) is only evaluated where the chamber noise is within max_boost of
    # the threshold; elsewhere it cannot change the outcome.
    'caves':{'type':'minecraft:noise','noise':ref('cave_chambers'),'xz_scale':.8,'y_scale':.8},
    'boost':add(mul(band('minecraft:y',34,70,6),mul(.35,ramp(ref('cave_weirdness'),.5,.6))),
        mul(band('minecraft:y',62,88,5),mul(.15,band(ref('cave_weirdness'),-.5,.5,.05)))),
    'max_boost':.5,
    'min_y':5,'max_y':90,'min_cover':15,'cave_threshold':.62,'land_start':LAND_START})
for name in ['land_surface','land_surface_default','land_surface_landforms','wetland_surface',
             'volcano_apron_surface','land_surface_relief','land_surface_base','land_surface_flat',
             'land_surface_highlands','hill_height','plateau_height']:
    p=ROOT/'density_function'/(name+'.json')
    value=json.loads(p.read_text())
    if value.get('type')!='minecraft:cache_2d': save(name,cache(value))
# Exact column caching avoids recomputing the full surface graph at every Y.
# No interpolation, climate changes, or altered terrain arithmetic is introduced.
for name in ['cached_land_surface','cached_continentalness','coastal_cliff_weight','cliff_headland_distance',
             'land_surface','land_surface_default','land_surface_landforms','wetland_surface',
             'volcano_apron_surface','land_surface_relief','land_surface_base','land_surface_flat',
             'land_surface_highlands','hill_height','plateau_height','coastal_bank','coastal_surface',
             'seabed_base','ocean_relief','ocean_bathymetry','river_surface','hydrology_surface','surface_water_mask',
             'surface_ridges','highland_ridge','climate_temperature','climate_humidity','climate_erosion','climate_ridges','volcano_blend','cliff_face_mask','cliff_headland_mask','cliff_face_distance','volcano_cone_height','cave_weirdness']:
    p=ROOT/'density_function'/(name+'.json')
    value=json.loads(p.read_text())
    while isinstance(value,dict) and value.get('type') in ('minecraft:cache_2d','agartha:cache_column'):
        value=value['argument']
    save(name,{'type':'agartha:cache_column','argument':value,'name':name})
print('Terrain graph generated: smooth coasts, rolling hills, plateaus, rivers, lake basins.')
