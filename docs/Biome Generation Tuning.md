# Biome Generation Tuning

World generation is data-driven. There is no single runtime setting that assigns an exact percentage to every biome: Agartha's biome source chooses biomes from climate ranges, while terrain and cave density functions decide where land, ocean, and caves form.

Edit the JSON files under `src/main/resources/data/agartha/` and test the result in a new world. Already-generated chunks are not regenerated. These are source resources, so rebuild the mod after changing them.

## Main controls

| What to tune | File | Controls |
| --- | --- | --- |
| Which biomes can appear, including land, ocean, and underground biomes | `dimension/agartha.json` | Each biome's `parameters` ranges: `temperature`, `humidity`, `continentalness`, `erosion`, `depth`, and `weirdness`. |
| Ocean versus land coverage | `worldgen/density_function/land_surface_default.json`, `land_surface_base.json`, `land_surface_terrain.json`, and the `continentalness` ranges in `dimension/agartha.json` | Continentalness cutoffs mark ocean floors, coastlines, and the land/ocean climate regions. Keep related cutoffs aligned when moving the coastline. |
| Continental landmass scale | `worldgen/noise/continentalness.json` | `firstOctave` and `amplitudes` control the scale and variation of the continentalness noise. |
| Surface biome-region scale | `worldgen/noise/temperature.json`, `vegetation.json`, `erosion.json`, and `ridges.json` | Their noise settings influence the climate fields used to distribute surface biomes. Temperature and humidity are also read at `xz_scale` 1.3 (`CLIMATE_SCALE` in `dev/generators/generate_terrain.py`); change that factor in the router, the generator and `foggy_twin`/`swamp_t_blend`/`volcano_blend` together. |
| Cave placement and size | `worldgen/density_function/final_density.json` and `worldgen/noise/cave_chambers.json` | The cave noise range, its `xz_scale`/`y_scale`, and the chamber noise settings control cave openings and chamber scale. |
| Underground biome coverage | `dimension/agartha.json` and the configured carvers | The `depth`, `weirdness`, and `continentalness` ranges for `agartha:azure_caverns`, `agartha:dreaming_deep`, and `agartha:understory` control where those biomes are selected; the carver Y ranges (`azure_caverns` 55–95, `dreaming_deep_vaults` 30–75, `understory_caverns` 5–40) set the hard carved bounds. |
| Ocean floor shape | `worldgen/density_function/ocean_bathymetry.json` and `shallow_ocean_floor.json` | Surface-height formulas for ocean terrain; this changes depth/shape, not the biome's climate range. |
| Volcano scale | `src/main/java/dev/agartha/world/VolcanoConeDensity.java` | Inland Volcano cones and Volcanic Beach/Cliffs cinder cones have separate size profiles. Coastal cones are about 14–35 blocks in radius and 20–33 blocks tall before shrinking to fit biome edges. |
| Leyline vegetation | `src/main/java/dev/agartha/world/LeylineGrowth.java`, `Leylines.java` and `dev/generators/generate_leyline_trees.py` | `NEAR` (strength counted as on a line, 0.15), `FADE_START`/`FAR_DISTANCE` (30 and 1,200 blocks: the span of a line's influence), `FAR_KEEP` (share of surface vegetation kept far from lines, 0.15; all at a line's edge; varied ±25% by a 96-block noise), `EXTRA_FROM` (influence above which off-line placements gain an extra, 0.5), `LACED_FAR` (laced chance far from lines, 0.05) and `OFF_LINE_KEEP` (the Verdant Canopy's share, 0.55) set the taper; the large-shape chance is influence². `Leylines.LINE_WIDTH` (40), `CELL` (4000) and the link chances in `Leylines.links` (east/south 0.55, diagonal 0.15) set how wide and how frequent lines are; `LeylineGrowth.RING_CLEARING` (18) keeps trees out of node rings. `PlacedFeatureLeylineMixin.TRUNK_GAP` (3) is the minimum gap between a new tree and an existing trunk. The generator sets the size and laced share of leyline trees; re-run it after changing a laced tree. |
| Hot springs | `HotSpringShape.java`, `HotSpringPoolFeature.java`, `placed_feature/hot_spring_pools.json` | Lobe sizes and counts, `maxDepth` (pools 2–4, basins 4–6) and `MAX_REACH` (13, the one-chunk write limit) shape a spring; the placed `count` (5 tries a chunk, each with 6 retries), the shore tolerance (±6 blocks) and `SATELLITE_PERCENT` (70) set how common they are. Satellite spots (`downhill`) sit 7–10 blocks past the main pool's shore in 12 directions, below its rim and inside the write area, tried lowest first; `channel()` joins a lower one with a stepped stream; `neighbourPool` finds another spring's pool (standing water two deep, within `JOIN_REACH` 26 blocks and 6 blocks of height) so the higher main pool spills into the lower. `WIDE_PERCENT` (50) of streams get a second column of water beside the path; a stream whose cells (±1) leave the write area is skipped. `Palette` holds the grass and moss rim mixes. Hot Springs water heals through `HealingWater` (biome tag `agartha:healing_water`). |

## Changing biome coverage

In `dimension/agartha.json`, find the entry for a biome and adjust the range that should define its region. For example, widening a surface biome's `temperature` or `humidity` range makes it eligible in more climate conditions. To adjust ocean biomes, change their `continentalness` and, where appropriate, `temperature` ranges. To adjust cave biomes, change their `depth` ranges.

These are climate ranges, not per-biome percentages. Minecraft selects the closest matching entry, so changing one range can change neighboring biomes too. There is no reliable direct conversion from a range width to a percentage of chunks.

Two entries for different biomes in the same partition must not overlap at the same `offset`. Inside such an overlap both are at distance zero, and Minecraft's climate search keeps whichever entry the generating thread found last. The biome then depends on chunk generation order: the same seed generates differently, and the overlap is speckled. Decide which biome wins and give the other entry a slightly higher offset (the December 2026 fix used +0.0001 per step, written as e.g. `0.25015` because the game truncates offsets to 1/10000), or trim its range. `./gradlew test` fails on any such overlap and on entries that can no longer win anywhere.

## Changing the amount of ocean

For biome selection, ocean identity ends at C=-0.40, coast occupies -0.40…-0.35, and inland identity starts at -0.35 (`COAST_MIN_C` and `INLAND_MIN_C` in `AgarthaBiomeSource`). The terrain routing below still blends over the wider -0.42…-0.32 buffer. `AgarthaBiomeSource` enforces these partitions before choosing the nearest climate entry, because vanilla multi-noise intervals alone are distance targets rather than exclusion bounds. All cliff variants are coastal. The deepest Understory remains an explicit exception below its own cave thresholds.

The active graph is `cached_land_surface → hydrology_surface → river_surface → land_surface → land_surface_default`. Base bathymetry rises cubically from Y=71 at C=-1 to Y=105 at C=-0.32. The shared `coastal_bank` adds gentle rolling relief from C=-0.42, joins both terrain routes at C=-0.32, and fades out by C=-0.10. Inland routing adds smoothly weighted relief, hills, plateaus, wetlands and a volcanic apron. Never move a physical cutoff without updating the biome-source partition and matrix. Sea level Y=105 means first air; filled water blocks end at Y=104.

The reproducible numerical source is `dev/generators/generate_terrain.py`. Change it alongside generated density JSON so a later regeneration preserves tuning. `land_surface_terrain`, the named shore aliases and legacy cliff height files are retained for resource compatibility; the active root graph, rather than a filename's historical meaning, determines whether they affect terrain.

Depth is a pure Y function: `depth = clamp(-1.5 + 0.015·y, -1, 1)`, so `y = (depth + 1.5) / 0.015`. Surface biomes occupy the positive depth range (Y above the cave zone). Under land (C ≥ -0.35) the whole cave zone up to Y ~92 belongs to one of the three cave biomes, split into a deep and a high layer and divided by `weirdness` in `AgarthaBiomeSource`, never by nearest climate. The thresholds are land-weirdness percentiles chosen so each cave biome takes about a third of the cave zone (measured 33–36% / 31–35% / 32–34% on seeds 24680 and 12345 with `-Dagartha.validate.census=true`):

| Cave biome | Deep layer, Y ≤ ~52 (depth ≤ -0.70) | High layer, Y ~56–92 (depth -0.70 … -0.075) | Continentalness |
| --- | --- | --- | --- |
| Understory | W ≤ 0.075 (~57% of the layer) | — | ≥ -0.40 |
| Dreaming Deep | W > 0.075 | W > 0.27 | ≥ -0.35 |
| Azure Caverns | — | W ≤ 0.27 (~80% of the layer) | ≥ -0.35 |

Dreaming Deep columns run continuously through both layers. Below sea and shore columns the deep stone keeps the ocean or coast biome. `final_density` opens chambers to match: +0.35 for Dreaming Deep (W ≥ ~0.05 at Y 2–50, W ≥ ~0.25 at Y 50–88) and +0.15 for Azure Caverns (W ≤ ~0.22 at Y 54–88). Understory relies on the base cave noise. Sea level is Y=105.

This boundary is not an exact ocean-chunk fraction. Values like `0.2` or `0.8` cannot be entered as guaranteed ocean percentages: the noise distribution is not uniform, and the resulting share depends on the world seed and terrain. Treat the examples above as starting points, then compare several fresh seeds and adjust.

## Changing biome size

There are two different kinds of size:

- **Biome region coverage:** widen or narrow the biome's climate ranges in `dimension/agartha.json`.
- **Physical scale of terrain/climate patterns:** change `firstOctave` in the relevant `worldgen/noise/*.json` file. A higher `firstOctave` usually gives smaller, more frequent patterns; a lower one usually gives broader patterns. Make small changes and test, since this also changes the surrounding noise pattern.

For caves, `final_density.json` contains the chamber noise's `xz_scale` and `y_scale`, as well as a threshold and height range. Adjusting these changes cave shape/frequency, not the percentage of chunks assigned to a cave biome.

## Safe tuning workflow

1. Make a backup or commit the current JSON values.
2. Change one category at a time: biome climate ranges, land/ocean boundary, or noise scale.
3. Keep related continentalness cutoffs aligned across the terrain density functions and biome source.
4. Rebuild the mod, create a fresh test world, and compare several seeds before settling on values.

## Continentalness contract and terrain matrix

The continentalness axis owns the ocean/shore/land split. Every density cutoff and biome `continentalness` range must stay aligned with this contract:

| Band | Continentalness (C) | Terrain routing |
| --- | --- | --- |
| Deep ocean | C < -0.62 | `ocean_bathymetry` |
| Ocean shelf | -0.62 … -0.42 | `ocean_bathymetry` |
| Coastal buffer | -0.42 … -0.32 | shared bathymetry plus gentle rolling banks; additional cliff lift at high verticality |
| Land | C ≥ -0.32 | smooth erosion relief, rounded hills and sparse broad plateau shoulders |
| Rough cliff band | -0.42 … -0.32 | coastal envelope times erosion weight; no rare ridge gate |

Bathymetry is `71 + 34*t*t*(3-2*t)` with `t=clamp((C+1)/0.68,0,1)`. It is independent of ocean temperature. Cliff weight is zero at both coastal C endpoints, so the shared floor/waterline remains continuous. The Y-dependent undercut term lives in `land_height`, outside the two-dimensional surface caches. Ordinary inland hills/detail fade in over C=-0.32…-0.12. Shared banks provide relief at that boundary, rather than forcing the entire shore to Y=105. Bank lift is a smooth coastal weight times `5 + 2.5*clamp(detail,-1,1) + 0.5*hill_height`; it rises over C=-0.40…-0.32 and tapers back to zero by C=-0.10 and is shared by ocean/coast and inland routes. Thus the coast/land join has the same value and slope on both sides. The coastal climate width is 0.10 rather than 0.18; actual width in blocks remains seed/noise dependent.

Rivers and lakes lower the seeded surface before density generation. Eligibility fades through low-relief wet/temperate climate; region noise keeps river contours sparse, and basin noise supplies mostly small lakes with rare broad depressions. A bounded chunk-local feature seals and fills exposed lowland depressions to the same Y=105 waterline. See the [implementation handoff](./Agartha%20Implementation%20Handoff.md) for limitations and review steps.

### Erosion verticality

Mountain extension: developed inland highlands target Y=160–220 with occasional peaks near Y=260. Their weight is `smoothstep((-E-0.25)/0.40) * smoothstep((C+0.12)/0.30)`. The highland lift is `45 + 50*highland_ridge + 17*smoothstep((mountain_peaks-0.35)/0.45)`, where `highland_ridge=smoothstep((W+0.5)/1.15)`. `mountain_peaks` uses octave -7 and amplitudes [1, 0.5, 0.15]. Lower foothills are intentional; these are profile targets, not hard altitude bounds. The ocean/coast routing and its continuous endpoints are unchanged. Alpine Meadows, Jagged Peaks and Crystal Highlands occupy matching inland/high-relief climate cells in the matrix.

The custom `agartha:erosion` noise retains the three biome verticality classes. The active height graph uses continuous cubic interpolation between their envelopes; the old discrete `erosion_verticality` helper is retained for compatibility:

| Verticality | Erosion (E) | Terrain effect |
| --- | --- | --- |
| High | -1.00 … -0.35 | strong relief: cliffs, ravines, volcanic ridges (`land_surface_highlands`) |
| Medium | -0.35 … 0.35 | rolling terrain, moderate ridge variation (`land_surface_base`) |
| Low | 0.35 … 1.00 | flat / low relief, land base plus local detail only (`land_surface_flat`) |

`land_surface_relief` interpolates flat/base/highland envelopes using smooth erosion weights. Strong undercuts are confined to coastal cliff columns. Broad hill/plateau noise supplies ordinary inland variation without hard climate switches. Wetland masks lower swamp-compatible lowlands, and Volcano's climate/ridge mask supplies its flatter approach.

### Biome terrain matrix

The full current climate and feature inventory is [Agartha Biome Matrix](./Agartha%20Biome%20Matrix.md). It includes coastal Snowy/Volcanic Cliffs, inland Woodland Edge, hard source partitions and current placed-feature references.

### Climate-axis roles

- **continentalness (C):** ocean / shore / land / coast split (see contract above). Land-only cave biomes (Dreaming Deep, Azure Caverns) start at C = -0.35; the Understory also reaches under the coast band (C ≥ -0.40).
- **weirdness (W):** flat vs. highland/cliff extremes (coastal cliffs now cover the full W range and are selected by high-relief erosion instead of a rare W ≥ 0.82 gate); also divides the cave layers (Understory W ≤ 0.075 in the deep layer, Azure Caverns W ≤ 0.27 in the high layer, Dreaming Deep above those in both; see the cave table above), so each cave cell resolves to one clear cave biome.
- **ridges:** major terrain profiles and the coastal cliff envelope (smooth ridge weighting in `land_surface.json`, combined with high verticality).
- **erosion (E):** drives the low/medium/high verticality classes (see the erosion verticality table above). Every surface biome carries a verticality-appropriate erosion range; ocean and cave biomes stay unrestricted.
- **surface_detail:** local variation only, never biome identity.
- **cliff_detail:** 3D y-aware noise used by `cliff_overhang.json` to carve ledges, overhangs and undercuts into cliff faces.
- **temperature / humidity / vegetation:** resolve beach and forest subtypes within a band (e.g. snowy vs. temperate vs. tropical beach; forest vs. swamp), and select the coastal biome/material family (snowy / temperate / volcanic).
