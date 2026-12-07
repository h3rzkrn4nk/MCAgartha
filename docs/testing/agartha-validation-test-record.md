# Agartha Mega-Plan — Validation Test Record

Source-of-truth plan: [Agartha mega plan](../planning/Agartha%20mega%20plan.md)
Baseline commit: `338ece330bbdbbd9202bbff1e98668afcce0af1a` (branch `main`)

For the in-game fresh-world procedure and result template, use
[the fresh-world validation guide](./agartha-fresh-world-validation.md).

## Instrument: headless seed validator

- Code: `src/main/java/dev/agartha/validation/SeedValidator.java` — dev-gated startup hook on
  `ServerStartedEvent`, registered in `Agartha.java`. Inert unless `AGARTHA_VALIDATE` is set.
- Driver: `tools/validate_seed.sh <seed> <biomes|all> [radius] [search_radius]`.
- Gated on `AGARTHA_VALIDATE*` env vars wired from the `server` run in `build.gradle`.
- Per biome: locates via `findClosestBiome3d` (same logic as `/agartha find`), force-generates a
  `(2r+1)^2` chunk grid, then reports biome coverage, per-block counts (all `agartha:*` blocks +
  a set of vanilla feature-signature blocks: water/lava/amethyst/obsidian/calcite/tuff/basalt/
  blackstone/dripstone), and a transect height profile.
- Current driver creates `run/validation/<label>_<seed>_<timestamp>/` with an isolated world,
  `server.properties`, `command.json`, `result.json`, and `server.log`. It never touches development
  worlds or their properties. The historical baseline evidence below retains its original paths.
- Seed is applied via the disposable world's `server.properties`; the moddev launcher does not
  accept `--seed`. The driver exports the configured NeoForge server command, then runs it in that
  directory. Driver-only `agartha.validate.discard=true` exits after closing the report instead of
  saving disposable worlds; manual startup retains normal shutdown.
- Canopy surveys count leaves only in target-biome columns of a 64×64 window. Biome searches prefer
  a representative interior within 256 blocks of the nearest match, using climate queries without
  generating chunks. Reports also retain actual survey coverage, solid-height intervals, successful
  feature placements, and forced geyser lifecycle evidence. `climate` and `flora` are focused modes.

## Phase 0 — Baseline

### Git state
- HEAD: `338ece330bbdbbd9202bbff1e98668afcce0af1a`
- Pre-existing modified file (left untouched): `docs/Agartha New Tree Families and Implementation
  List.md` (second-batch tree-family spec, +45 lines).

### Build baseline
- `./gradlew build` (Java 25, Temurin 25.0.5.1): **BUILD SUCCESSFUL**.
- Dev server boots headless: `runServer` reaches "Done", `agartha:agartha` dimension present,
  mod + mixins load cleanly.

### Pre-existing failures (recorded, NOT fixed — unrelated to this plan)
- 11 recipe parse errors on server start, all `agartha:vael_*` using the removed
  `{"item": ...}` ingredient form (committed in `f7b5d72` "Pre-alpha 0.1.2"):
  `vael_axe, vael_boots, vael_chestplate, vael_helmet, vael_hoe, vael_ingot_from_blasting,
  vael_ingot_from_smelting, vael_leggings, vael_pickaxe, vael_shovel, vael_sword`.

### 3-seed baseline (radius 2 chunks = 5×5, search radius 24000)
Biomes: mistwood, lush_forest, verdant_canopy, snowy_beach, hot_springs, snowy_cliffs,
jagged_peaks, crystal_highlands, ember_basin, canyon.
`logs`/`leaves` = agartha log+stem / agartha leaves block counts in the grid.

| biome | seed 12345 | seed 24680 | seed 37015 |
| --- | --- | --- | --- |
| mistwood | 514 / 4392 | 695 / 6540 | 521 / 6027 |
| lush_forest | 188 / 1588 | 253 / 3303 | 236 / 2994 |
| verdant_canopy | 408 / 6232 | 452 / 7025 | 375 / 6102 |
| snowy_beach | 0 / 0 | 184 / 1584 | 0 / 0 |
| hot_springs | 196 / 1692 | 328 / 5118 | 69 / 1523 |
| snowy_cliffs | NOT FOUND | 131 / 1156 | NOT FOUND |
| jagged_peaks | 69 / 664 | 154 / 3141 | 48 / 503 |
| crystal_highlands | 304 / 3219 | 100 / 1886 | 127 / 1221 |
| ember_basin | 227 / 3997 | 138 / 2901 | 181 / 3783 |
| canyon | 55 / 979 | 175 / 3265 | 0 / 0 |

Baseline observations:
- **snowy_cliffs** is seed-dependent: located only in seed 24680 (absent within 24000 in
  12345/37015). Rare/far biome — revisit search in Phase 5.
- **snowy_beach** has no agartha trees in 12345/37015 (beach, expected); 24680's grid caught
  adjacent-biome trees.
- **hot_springs** shows calcite/tuff pools + low surface water + occasional `geyser_vent`
  (1 in seed 12345) — relevant to Phase 8.
- **crystal_highlands** already has amethyst_block/cluster + calcite/tuff/smooth_basalt —
  Phase 7 targets denser small deposits + rare tall spires.
- **ember_basin** has large `basalt` counts (31858 in 12345) from `large_basalt_columns` —
  Phase 7 removes these; obsidian is currently sparse (7 in 12345).
- **canyon** transect is flat (~Y114–117) — Phase 6 adds climate-masked vertical relief.

## Phase 1 — Vanilla-Tree Background

- Weighted configured-feature delegation and explicit per-biome generator policy are implemented.
  The actual pinned configured IDs (`oak`, `spruce`, `dark_oak`, `mangrove`, `jungle_tree`, etc.)
  were checked in the resolved vanilla jar. Empty weighted lists are rejected by the codec.
- API correction: `noise_based_count.noise_to_count_ratio` is an integer in 26.1.2. Fractional
  rates use ratio 1 plus a rarity filter. The current generator rates are Mistwood 1;
  Verdant Canopy, Mystic Grove and Ominous Woods 1/2; Lush Forest and Sadistic Swamp 1/4;
  Woodland Edge, Foggy Hills and Sadistic Swamp Hills 1/8; Tropics 1/4. Noise factor .2 and
  offset .3 are retained. Mystic Grove's oak/cherry configured mix is weighted 9:1 toward the
  smaller oak crown. In the repeated five-seed 9×9 surveys, Woodland Edge and Foggy Hills stay
  below 23% and 16% vanilla canopy respectively, but Mystic Grove still reaches 38%, and
  several sparse samples have no vanilla canopy. The strict five-seed acceptance is still open.
- Natural palm soil preflight now explicitly accepts grass/podzol/mycelium: pinned `minecraft:dirt`
  contains only dirt, coarse dirt and rooted dirt. Inland palms precede competing vegetation and
  use six attempts; shore palm rate and native vanilla-tree entries remain unchanged.
- Placement evidence is validation-gated; ordinary play has no diagnostic counters or summary logs.
- A follow-up Mystic Grove tuning trial changed vanilla rarity from 1/2 to 1/3 and then
  increased local native tree attempts. Fresh five-seed 9×9 surveys still reached 38% and
  50% vanilla leaves respectively; the latter also reduced native foliage in several seeds
  because feature attempts change generation order and collisions. Both trials were reverted
  to the documented 9:1 oak/cherry, 1/2-chunk policy. The strict acceptance remains open;
  these trial worlds are under `run/validation/background_oak_third_*` and
  `run/validation/background_native_dense_*`.

## Phase 2 — 16 New Tree Families

- All 16 families have blocks, items, furniture entity support, real sapling growth, recipes,
  loot, tags, language, textures, natural features and declared home-biome wiring. No boats or
  new laced families were registered. There are 800 flora resource chains in the combined manifest.
- Shared `LeaningTrunkPlacer`, `CurtainDecorator` and natural-only `HabitatTreeFeature` implement
  the reused shapes, curtains and habitat guards. Cave trees sample actual cave-floor layers;
  the first random-height approach produced too few mushrooms and was replaced.
- After the gameplay pass, leaning trunks select one of four horizontal directions per tree;
  Bloomwillow retains a continuous 2×2 base for four layers, and Cragpine uses a straight
  centered trunk. [Fresh sapling validation](../run/validation/gameplay_trees_12345_20261202T175802Z/result.json)
  records `wide_base_2x2=true` and `straight_centered_trunk=true`.
- API deviation: this jar has `huge_brown_mushroom` and `huge_red_mushroom`, not a generic
  `minecraft:mushroom` feature, and their configuration cannot request a two-wide stem. One shared
  `agartha:giant_mushroom`, using vanilla `HugeMushroomFeatureConfiguration`, implements Azurecap
  and Dreamcap with 2×2 stems, 8–14 height, flat 9-wide caps, attached shelf fungi, and complete
  preflight before writing. Caps/stems are `HugeMushroomBlock`, not leaves.
- Hollowwood uses mangrove roots and root curtains; Frostpine has an explicit snowy-leaf natural
  variant in the four snowy biomes. Glassroot/Bonewood use sparse persistent foliage to avoid decay.
- Extras use appropriate hanging/side/floor survival rules. Emissive geometry preserves base layers;
  all required overlay references are audited. Explicit light levels match the refined plan.
- Generator supports `--manifest` and a disposable no-write `--check`. Static audit now supports
  `--check`, consumes both manifests and checks homes, growth chains, mandatory assets, overlays,
  configured/placed references and integer placement ratios. Main-tree generators were not run.

## Phase 3 — Foliage/Flower Shader Compatibility

- Optional `@Pseudo` Iris material mixin remains dependency-free and preserves explicit pack IDs.
  All new leaves/saplings/waving BushBlock extras inherit aliases; cap/root/crust/shelf/mist-moss
  blocks stay stationary. Properties are copied with `withPropertiesOf`.
- Lockfile contains downloaded, SHA-512-verified official artifacts with computed SHA-256 pins:
  Iris 1.11.4+mc26.1.2, Sodium 0.9.2+mc26.1.2, Foxy 1.0.0, Fabric Voxy 0.2.18-beta for 26.1.2,
  GeckoLib 5.5.2, Complementary Reimagined r5.10. Foxy bridges Voxy into NeoForge.
  The old plan filenames for Sodium/Foxy/Voxy do not identify published compatible releases.
  Iris explicitly requires the selected Sodium release in its published metadata.
- `javap` on the pinned Iris jar verified the exact `setBlockStateIds(Object2IntMap<BlockState>)`
  signature. The pack's documented ore-ID guards were also checked in its downloaded properties.
- Sync now places shader ZIPs in `shaderpacks/`, separate from mod JARs. The mod supplies aliases;
  the selected pack decides which material IDs wave. Sources: [Iris](https://modrinth.com/mod/iris),
  [Foxy](https://modrinth.com/mod/foxy-mod), [Voxy](https://modrinth.com/mod/voxy),
  [Complementary](https://www.complementary.dev/reimagined/).
- Headless runs start without Iris. Client reload, waving, lighting and negative control remain GUI checks.
- Complementary's bright generic ore material made Agartha coal variants white at night;
  the alias now uses the shader pack's vanilla-coal material for coal while preserving explicit
  Agartha shader-pack mappings. A night shader pass remains necessary.

## Phase 4 — Biome Size & Ocean Shelf Adjacency

- Temperature octave -13→-12 and vegetation -11→-10 are authored in the terrain generator and
  generated noise JSON. Both Hot Springs rows use the refined contraction. Cold shelf starts at
  T=-.1 and Icy Seas ends at T=-.1; warm shelf row 2 and reef rows are unchanged.
- Hard C partitions, vertical depth field, sea level 105 and build range 384 are unchanged.
- Climate probes test T=-.54..-.1 and C=-.61..-.42 across three humidity values. Seeded horizontal
  width/coverage scans use Y140, 32-block resolution, 33 transects over ±4096 blocks.
- After the icy-seas playtest, Snowy Beach's upper temperature bound was extended to -.1 to
  match Icy Seas at the ocean/coast boundary. A fresh seed has 0/360 failed cold-shelf probes
  and 0/180 failed snowy-shore probes in
  [the gameplay report](../run/validation/gameplay_followup_v2_12345_20261202T175349Z/result.json).
- A disposable control resource tree restores only the two climate noise files and dimension biome
  table from `338ece3`; no main source is replaced. Control/current reports establish the actual
  horizontal size change separately from new terrain amplitudes.

## Phase 5 — Cliff Overhangs & Snowy Cliff Verticality

- The old fixed Y90–125 undercut sat below the actual Y140–160 cliff tops and did not produce
  the intended overhang. `generate_terrain.py` now places the carve 2–16 blocks below each
  column's baseline surface, adds an upper lip, and limits the carve to the seaward part of
  the coastal cliff mask; `land_height` applies it outside column caches. This is a deliberate
  deviation from the original fixed-Y proposal after the user's playtest.
- Bathymetry, coast endpoints and sea level remain unchanged; static cache-safety checks pass.
  [Extended fresh cross-sections](../run/validation/gameplay_cliffs_extended_12345_20261202T175656Z/result.json)
  show a connected upper ledge and an undercut near the seaward face in both cliff types.
  In-game silhouette, absence of isolated blocks, and aquifer seams still need a GUI pass.

## Phase 6 — Jagged Peaks & Canyon Verticality

- Mountain peak amplitudes are [1,.65,.25], octave -7 retained; highland peak lift is 22.
- Canyon extra relief uses the exact smooth T/H/C/E mask from the plan and adds 20% of the
  highland/base difference, bounded to 120 before scaling. The C boundary and coastal mask do not change.
- Generator and JSON were compared in a disposable copy. Fresh profiles and solid intervals are
  recorded; biome relocation after Phase 4 means old nearest-biome coordinates are not identical
  control locations. Profiles establish observed heights, not a fully isolated causal comparison.
- Gameplay followup raises ordinary hill and inland base relief modestly, widens the flat volcanic
  apron, and lowers generated caldera cones from 32–40 to 24–30 blocks. The biome source now
  rejects Volcano beyond a hot inland climate envelope; seed 12345 formerly selected Volcano
  at T=.57/C=-.22, but now finds it at T=.77/C=.09. At that new location, a same-coordinate
  transect changed from a 12-block to an 11-block height span after the wider apron. A longer
  fly-through is still needed for the region's appearance.

## Phase 7 — Crystal Highlands / Ember Basin / Volcanic Obsidian

- Crystal deposits use a stable-ground, chunk-local full-footprint preflight at step 9, rarity 1/3;
  existing step-4 rare spires remain. Fresh surveys recorded successful deposits and spires.
- Ember Basin no longer has large basalt columns; small columns are retained. Volcano's basalt
  column entries are untouched. Visual dominance of the retained small columns remains a GUI check.
- All five volcanic biomes receive 2 ordinary surface-obsidian attempts per chunk and crying patches
  at 1/24 chunks. Each feature replaces 2–4 exposed host blocks after full footprint, support,
  biome, fluid and block-entity checks, within the originating chunk. Underground veins remain.
- Feature-order DAG and all configured/placed chains pass the static audit.

## Phase 8 — Hot Spring Pools & Geysers

- Diagnosed before changing lifecycle behavior: a forced vent already scheduled and completed two
  eruptions over 500 real loaded server ticks. No speculative tick implementation was added.
- Geyser rarity is 1/8. Surface equality tolerance is ±2, with mineral shell construction and the
  full preflight retained. Grass/podzol are explicitly accepted as shell terrain because the pinned
  dirt tag excludes them. Forced ServerLevel placement uses the completed-world heightmap instead
  of the generation-only WG map; normal worldgen still uses WORLD_SURFACE_WG.
- Validator hashes entire footprints before rejected forced attempts and observes scheduled initial/
  subsequent ticks, wet column readiness, idle phases and repeated eruption starts. Particles and
  sound still require the user's GUI observation. A separate 9×9-chunk Hot Springs survey records
  eligible target-biome chunks and natural successful geysers.

## Phase 9 — Integrated Validation & Handoff

### Gameplay followup — 2026-12-02

- Frozen Heath's surface noise rules now favor snow block and packed ice over exposed grass.
  The [fresh seed 12345 survey](../run/validation/gameplay_followup_v2_12345_20261202T175349Z/result.json)
  counted 3,174 snow blocks and 3,383 packed-ice blocks in its 5×5-chunk grid.
- Mistwood's atmospheric fog ends at 30% of the capped biome fog distance, down from 48%,
  with an earlier near plane. The shader profile still needs a client visual check.
- Dreaming Expanse removes vanilla cherry flowers, spore blossoms and tall grass from its
  surface decoration, uses a dedicated sparse Dreambloom placement, doubles island attempts
  from 1/8 to 1/4 chunks, and always attempts a waterfall on a successful island. The fresh
  5×5 survey counted 35,882 floating-stone blocks and 195 inverted-waterfall blocks; native
  leaves fell to 2,100 from 3,645 in the earlier same-seed survey. Existing chunks will not
  receive these new features.
- The cold shore, tree trunks, coal material, volcano and cliffs have the changes recorded in
  their phase sections above. Playtest acceptance remains open until fresh chunks are viewed
  with the pinned client and shader pack.
- After the cliff graph change, [the paired diagnostic benchmark](../run/validation/benchmark_20261202T175831Z_20006/summary.json)
  measured vanilla at 37.47 chunks/s and Agartha at 37.74 chunks/s (ratio 1.007), with no
  failing stage in this one-run sample. This is diagnostic evidence, not the full three-seed,
  three-repeat acceptance gate.
- After the final volcano and biome-source changes, [the latest paired diagnostic](../run/validation/benchmark_20261202T180919Z_31333/summary.json)
  measured vanilla at 39.34 chunks/s and Agartha at 40.70 chunks/s (ratio 1.035), with no
  failing stage. The full multi-seed acceptance gate remains pending.

### Fresh-world followup — 2026-12-02

Findings from the [fresh-world validation guide](./agartha-fresh-world-validation.md) run, with the headless evidence for each fix. Unless noted, the surveys used seed 12345 with the validator's step-2 surface grid. Worldgen changes need new chunks.

- **Volcano:**
  - **Cause:** the caldera never generated, and the volcanic surface had abrupt jumps.
  - **Cones:** the new `agartha:volcano_cone` density function places pointed cones only where the biome source itself picks Volcano. Each cone has its own size: across 11 cones on four seeds, radius ranged 87–129 blocks, height 91–130 and crater radius 6.4–10.4.
  - **Lava flows:** every cone has one to three rim notches feeding lava channels. Sampled flows on seeds 12345, 24680, 37015 and 48150 ran strictly downhill from the crater lake (Y 209–235) to 49–102 blocks out, with no gaps. The crater lake drains into the flow at the notch.
  - **Apron:** steps of 2+ blocks fell from 27% to 1%.
  - **Removed features:** vanilla basalt columns are gone from Volcano and Ember Basin, where they buried flows.
- **Coastal cliffs:**
  - **Cause:** faces were placed in continentalness units, so where the climate gradient is shallow they became 16–60-block ramps.
  - **Fix:** faces now follow a block-distance contour (`agartha:contour_distance`), and cliff ends are sheer headlands on a second erosion contour. The lift starts from held land level and carries ridged relief.
  - **Result:** a 1-block cross-section of the temperate face shows a vertical wall from Y=145 to the waterline at about Y=108, a 3–4-block notch at Y 110–123 and a lip at Y 124–146. Cliff biomes now rise as cliffs instead of flat stony coast.
- **Relief:**
  - **Jagged Peaks:** Y 225–349, 16-block relief p90 39–46.
  - **Canyon:** a table at about Y=205 with gorge floors at Y 130–146; 9.9% of 2-block steps are 8 blocks or more.
  - **Non-lowland terrain:** gained ridged 64-block hills.
- **Surface and flora:**
  - **Cold Mistwood:** 75% snow.
  - **Woodland Edge:** grass surface rule restored (was 79% bare stone).
  - **Crystal Highlands:** deposits now succeed 156 of 403 times (was 29 of 303); amethyst covers about 4% of the surface plus about 3% buds and clusters.
  - **Volcanic obsidian:** larger patches, 5–8% of the surface.
  - **Palms:** about 1.2 per chunk with 5-block trunk spacing.
  - **Verdant Canopy:** leaf-covered columns rose from 2,695 to 8,545 per 64×64 window (35% vanilla jungle).
  - **Giant ferns:** now check their ground and no longer grow on lava.
  - **Geysers:** per-vent eruption phase and larger bursts.
- **Vanilla filler biomes:**
  - **Mix:** 16 vanilla biomes fill climate gaps (about 22% of land).
  - **Feature order:** `tools/feature_order.py` keeps feature lists in a vanilla-compatible global order; no cycles remain.
  - **Structures:** vanilla structures are excluded from Agartha by `ChunkGeneratorStructureStateMixin`. Structure placement fell back from 353 ms to about 8 ms per diagnostic run.
- **Coverage:** an all-biome survey on seed 24680 found every surface biome except Cloudbreak Highlands (0.1% of land, found on other seeds) with no exceptions. `./gradlew build` passes.
- **Pre-Alpha 0.1.0 benchmark:**
  - **Result:** [the full suite](../run/validation/benchmark_20261202T210446Z_142586/summary.json) (`--full --repetitions 5`, 15 runs per build) **passed** the gate. Agartha median **39.04 chunks/s** (min 36.66, max 40.67, population sd 0.95); vanilla median **44.80 chunks/s** (min 39.21, max 55.39, sd 5.21). Ratio **0.871**, no failed chunks, maximum Agartha stage p95 17.28 ms (noise).
  - **Against the pre-release suite:** Agartha is about 9% slower (43.09 → 39.04 chunks/s). The added cost is biome selection (median 6.8 s per run, choosing among 58 climate entries instead of 45) and surface rules. The noise stage, including the new cone and contour functions, was unchanged within noise.
  - **Not measured:** the measured region contains no volcano, so lava-flow placement is not covered by this benchmark.

### Screenshot followup — 2026-12-03

Fixes for six in-game screenshots and four biome requests. Headless evidence: `run/validation/fixes_12345_*`, `fixes2_24680_*` and `fixes3_37015_*`. Not yet checked in game, and no new benchmark has been run.

- **Sunlit Shallows Y jump and cliff fins at biome edges:**
  - **Cause:** the cliff lift followed an erosion threshold. Sunlit Shallows and Reefstrand win the coast band at E −0.1..0.35 in warm humid climates, so they were lifted into sand plateaus with a sheer wall at the land edge.
  - **Fix:** the new `agartha:coast_cliff_margin` density function asks the biome source how far a cliff biome is from winning. The lift follows its block-distance contour, so only cliff biomes rise. The headland wall stands about 3 blocks inside the cliff biome, and the lift only reaches full height about 20 blocks in, so thin cliff strips become ledges instead of fins.
  - **Result:** Sunlit Shallows and Reefstrand transects now run from Y 105 to 116.
- **Water at the cliff foot:** the sea side of the face sat on a flat stone shelf at sea level. Near the face it is now dug down to about Y 99, so the sea reaches the wall.
- **Cliff foot, second pass:** the dug foot stayed dry. The aquifer only floods with sea water where the surface is more than about 8 blocks below sea level, and the sea fill feature skipped cliff and beach biomes. `shallow_ocean_fill` now also runs in Cliffs, Snowy Cliffs, Volcanic Cliffs and the three beaches. There it fills open air from sea level down, which also reaches under the overhang lip. Seed 12345: 0 dry blocks below sea level along the face section (the validator now reports `dry_below_sea` per column).
- **Cliff shape, second pass:**
  - **Overhang band:** the notch and lip heights wander by up to ±7–9 blocks along the coast, notch depth varies 1.5–6.5 blocks and lip reach 2–8. A vertically squashed 3D noise adds uneven ledge strata.
  - **Length taper:** cliffs reach full height within about 10 blocks of the biome edge (was 22).
  - **Neighbouring coast:** beaches and shallows next to a cliff rise as a slope of about 40 blocks to 35% of the cliff lift, so a headland meets them with a lower wall instead of a full-height wall over flat sand.
- **Volcanic round, 2026-12-03:**
  - **Volcano rarity:** Volcano's climate box lies almost entirely inside Ember Basin's, and with equal fit Ember Basin won, so Volcano only appeared in a thin sliver. Ember Basin now carries a 0.1 offset, so Volcano wins inside its own box. Seed 24680: Volcano went from 0.54% to 1.85% of sampled land, Ember Basin from 4.9% to 2.8%.
  - **Coastal calderas:** Volcanic Beach and Volcanic Cliffs host cones in about half of the 352-block cells they cross, at 80% of the inland size. The flanks may stand in the sea; the cone rises from the shore and seabed surface, and replaces the cliff lift where it stands. The crater and flow feature also runs in the volcanic coasts and ocean biomes. Seed 24680: 8 cones around the surveyed Volcanic Beach and 4 around the Volcanic Cliffs. One beach cone's three flows run from the crater (Y 200) to the sea.
  - **Lava flows:** flows run to 95% of the cone radius (was 86%) and end in a lava pool with a blackstone and magma crust, instead of stopping dead. Vanilla lava springs, which pooled on every canyon terrace, are removed from Canyon.
  - **Obsidian:** sheets have a 3.5–8-block radius with a lobed outline and follow the surface; they may reach into neighbouring chunks. Seed 24680 surface share: Volcanic Cliffs 37%, Ember Basin 39%, Volcanic Beach 29%, Volcano 10%.
  - **Inland cliff walls:** the headland wall is sheer only along the coast band. Inland, where the cliff plateau meets inland biomes, it becomes a slope of about 48 blocks.
  - **Verdant Canopy thicket:** a flat 28 jungle bushes per chunk, the vanilla jungle layer at ratio 40 and small great trees at ratio 16. Canopy leaves per 64×64 window: 26,791 (was 19,690); bush leaves top half of all columns.
- **Volcano without a cone:** each 352-block cell now tries 12 candidate centres, each shrinking to 75% and then 55% of its radius until the Volcano biome holds it. Height scales with radius. Seed 24680 has 11 cones around its surveyed volcano.
- **Cold biomes next to warm ones:** where no biome covers a climate, nearest-climate fallback could pick a biome far outside its temperature range, such as Taiga or Mistwood at warm, dry points. Picks more than 0.15 outside the biome's temperature range are now re-chosen among biomes that fit. In a climate-grid model, no snowy or cold-only biome wins at T ≥ 0.3.
- **Canyon edge:** the climate fade lowered the canyon table smoothly into a sloped valley. The mask is now quantised into four tiers, so the edge descends as stepped mesas with vertical risers.
- **Vanilla filler trees:**
  - **Copies:** `tools/vanilla_fillers.py` copies the 12 tree-bearing fillers from the vanilla JAR as `agartha:<name>`.
  - **Trees:** in each copy, Agartha families replace the vanilla tree feature, plus a thinner vanilla tree background. Frostpine covers the snowy taiga, taiga and grove; Cloudcedar the old-growth taiga; Crimson Maple and Moonbirch the forests; Galewood and Golden Ash the savanna and plains; Cinderthorn and Bonewood the wooded badlands; Bloomwillow the sparse jungle; Mire the mangrove swamp.
  - **Unchanged:** desert, stony peaks, badlands and snowy slopes have no trees and stay vanilla.
  - **Result:** the Agartha share of canopy leaves is 76–88% in the taigas and 48–75% elsewhere.
- **Tropics:**
  - **Sand:** sandy ground below Y 110 and inland sand patches.
  - **Water:** rivers and lakes now reach humid hot climates, and Tropics has lowland water with sand beds.
  - **Thinner vegetation:** half as many palms, no bamboo, plain grass patches instead of jungle grass, a quarter of the giant ferns and a rarer vanilla tree layer.
- **Verdant Canopy:**
  - **Trees:** more great trees and vanilla jungle trees, plus a small great tree variant (9–14-block single trunk, same leaves, lanternfruit and vines).
  - **Undergrowth:** dense large ferns, tall grass, bushes and jungle bushes, with 40 giant fern attempts per chunk. Seed 24680: 1,236 short grass, 584 giant ferns, 426 ferns, 267 tall grass and 262 large ferns per 64×64 window.
  - **Dense jungle pass:** tree attempts were raised: the vanilla jungle layer from 12 to 30, small great trees from 6 to 12, jungle bushes from 5 to 10 and great trees from 5 to 8. The tree features now run before the undergrowth; giant ferns and other ground plants are not replaceable by trees, so when they came first, most canopy trees found no room. Seed 24680, same 64×64 window: canopy leaves went from 6,257 to 19,690, great trees from 2 to 27 placements, and vanilla jungle trees to 535 placements (67% success). Not benchmarked: Verdant Canopy chunks now do considerably more tree work.
- **Hot Springs geysers:**
  - **Size:** each vent has its own size, from small spouts to 14-block fountains. The jet height, width, particle density, eruption length and rest period all scale with it.
  - **Basins:** geysers sit in basins up to 2 blocks wider.
  - **Placement:** natural geysers placed 0 of 15 attempts across two seeds because their basin needs flat ground. They now retry at five spots in the chunk and run in 1 of 5 chunks instead of 1 of 8. Seed 37015: 4 of 8 placed.
- **Build:** `./gradlew build` passes.

### Gameplay round 2 — 2026-12-03

Requests from play-testing. Headless evidence: `run/validation/r8a_12345_*`, `r8b_24680_*`. Shader, Distant Horizons and music changes are client-side and not yet checked in game.

- **Shore band:** the coast band is now C −0.40..−0.35 (was −0.42..−0.32), which roughly halves the width of beaches and shores. A shared sea fill floods any dry column below sea level next to the sea, in every biome.
- **Performance:** the face and headland contours skip their extra samples far from any edge, and the temperature guard picks its fallback from a precomputed per-temperature-band list instead of scoring every biome.
- **Tropics palms:** half as many (rarity 2 on top of the noise count). Five trunk shapes (straight, leaning, bent, twin fork, young), three crown styles (arching, long drooping, short upright fan with a tuft), trunk heights 4–15 and per-tree coconut load (none to heavy).
- **Cliff side walls:** where a headland drops to lower coast (beaches, shallows, the shoulder), the side wall gets the same wandering lip, notch and ledges as the sea face. The term only runs within a few blocks of the wall; inland, where the wall is a broad slope, it fades out.
- **Tropics Cliffs (new biome):** the humid sibling of Volcanic Cliffs on the coast band (T ≥ 0.68, H ≥ 0.15, high relief). Grassy headlands over grey stone with shore palms, tropical grass, blossoms and giant ferns. Volcanic Cliffs keep H ≤ 0.15.
- **Tropics Beach:** its climate window was rarely met on the narrow coast band (H ≥ 0.3 and E ≥ 0.35). It now covers H ≥ 0.15 and E ≥ −0.35, with a lower offset than Stony Shore.
- **Volcano sizes:** inland cones range from 0.45 to 1.15 of the reference radius (was 0.7–1.15). Coastal calderas on Volcanic Beach and Volcanic Cliffs are 0.35–0.7 (was 0.8).
- **Dreaming Expanse:** bone/froglight crystal mushrooms cut from about 5 to about 0.75 per chunk. Giant dreamcaps (1 in 3 chunks) and a new small dreamcap (single 3–5-block stem, domed radius-2 cap, a shelf fungus) now grow on the surface.
- **Azure Caverns:** the band was only won where depth outweighed its 0.55 offset, about Y 55–65. It is now Y 55–95 with no offset, and its carver runs at Y 55–95 with probability 0.14 (was Y 60–90, 0.10).
- **Cave biomes, second pass (seeds 24680 and 37015, `run/validation/caves2_*`):**
  - **Selection:** Understory, Azure Caverns and Dreaming Deep are now selected by their own bands, never by nearest climate. As climate entries they leaked. Without its offset, Azure won low surfaces (about half of land points at Y100). With the offset, Azure only held about Y55–65. Dreaming Deep won every deep point, weirdness 0.12 included, so its "biome" was mostly solid stone. Dreaming Deep is now Y ≤ 75 with W ≥ 0.55, and Azure Caverns Y55–95 with W −0.55..0.55; both are land only. Outside the bands, deep stone keeps the surface biome above it.
  - **Dreaming Deep caverns:** inside its band the chamber threshold drops from 0.62 to about 0.27. Open space in the band went from almost none to 18–30%, and its cave features place 150–168 times per surveyed area.
  - **Azure Caverns carver:** Minecraft picks a chunk's carvers from the biome at Y0, which is never Azure Caverns, so its carver never ran. It is now listed by all 36 Agartha inland surface biomes (`tools/cave_carvers.py`, also re-run by `vanilla_fillers.py`). A milder +0.15 chamber term in Y60–90 opens 4–10% of the band. 70–83 azurecaps place per area, plus a new small azurecap (single stem, radius-2 cap).
  - **Tropics Cliffs:** it was missing from the biome source's coast partition and competed in the inland list. As a proper coast biome it is rare: nearest 7 km (37015) and 18 km (24680) from spawn.
- **Volcano reach:** widened to T ≥ 0.74, H ≤ 0.22, C 0..0.95, E ≤ −0.25, W −0.45..0.65 (the biome-source guard's limits). Coverage on seed 24680 went from 1.85% to 2.09%. On seeds 12345 and 37015 there is no hot, dry land within 4 km at all, so the nearest Volcano stays 5.6–6.8 km away, around or beyond `/locate`'s 6,400-block radius.
- **Ocean depth:** the open ocean falls to Y 25 where continentalness reaches −0.9 (was Y 71 at −1). The coastal shelf stays shallow. Understory is no longer chosen under the ocean partition, so deep seabeds keep their ocean biome.
- **Music:** the dimension type now carries the overworld playlist (the dimension was silent), and 31 native biomes play a fitting vanilla biome track (`tools/biome_music.py`). The filler copies keep their vanilla music.
- **Shaders (Iris, checked against Complementary Reimagined r5.10 source):**
  - **Day/night brightness:** the shader sun was pinned at sunrise, so Complementary lit day and night the same. The sun angle and sun/moon vectors now follow the world's sky light level from the timeline: overhead by day, setting while the light falls (ticks 10000–19000), rising while it returns (to 24000). Shadows still fall straight down.
  - **Night sky:** Complementary treats the skybox as a custom sky. It squares its colour and drops the tint alpha, which crushed the dimmed night layers to black. With a pack active, the skybox sends the square root of each tint, carries the star fade in the colour, and switches the starry shore at mid-dusk. The additive and translucent sky pipelines are assigned to the pack's textured-sky program.
  - **Log noise:** Complementary's `BIOME_SULFUR_CAVES` / `BIOME_ICE_CAVES` uniform warnings come from the pack itself, not from Agartha.
  - **Night brightness, second pass:** packs light the night from their own constants and the block's raw sky light (15 on the surface), so Agartha's near-black nights still looked like a moonlit overworld. Under open sky at night the Darkness-effect uniform `darknessLightFactor` is raised to 0.35 × night, about 0.42× the light at midnight. Underground nothing changes, and a real Darkness effect still wins.
- **Distant Horizons and night fog:** with DH installed, biome fog keeps its colour but no longer pulls the fog in to the vanilla render distance. The pale band along the horizon at night came from the timeline: vanilla darkens fog colour to `#0f0f16` at night, but Agartha only went to `#b58b95`. Night fog now reaches `#130f18` (dusk `#6e5560`), and the night sky colour reaches `#161119`.
- **Night fog with shaders + Distant Horizons:** Complementary fogs distant terrain, DH LODs included, toward its own night horizon colour. That is a fixed pale blue computed from pack constants, which Agartha's fog colour cannot reach, so the band stayed under the black sky. At night under open sky the Darkness fog uniform `darknessFactor` is now raised so distant terrain fades to black, reaching about 95% black at 85% of the far distance (DH render distance when DH renders, otherwise the vanilla render distance). Sky pixels are not fogged; caves and daytime are unchanged (`ShaderNight`, `IrisNightFogMixin`).
- **Smaller climate regions and more Tropics Cliffs (seeds 1, 777, 4242, 12345, 24680, 37015, 90210; `run/validation/scale_*`):**
  - **Climate regions:** temperature and humidity are sampled at `xz_scale` 1.3 (`CLIMATE_SCALE` in `generate_terrain.py`). That makes their regions about 23% narrower. Erosion, weirdness and continentalness are unchanged, so the coastline and relief layout stay as they were. Every read uses the same scale so biomes and terrain stay in step: the router, the generated graph, and the hand-written `foggy_twin`, `swamp_t_blend` and `volcano_blend`. The one exception is Mistwood's cold-surface `noise_threshold` rule, which cannot scale, so its patches move. The median transect region width fell from 288–320 to 256 blocks.
  - **Tropics Cliffs:** see the coast band below.
  - **Volcano:** see the hot, dry band below.
- **Coast band, half cliffs (seeds 12345, 24680, 37015, 777; `run/validation/coast2_*`):**
  - **Before:** Cliffs (offset 0) won every gap in the coast band's climate grid by fallback. Temperate coasts were about 75% cliffs, while cold, hot and tropical coasts were almost all beach (Snowy Beach 309 vs Snowy Cliffs 0). Tropics Cliffs also leaked into unrelated climates.
  - **Now:** `tools/coast_band.py` owns all 13 coast-band entries. Erosion below −0.05 is cliff coast, above is beach/shore, and each side tiles temperature × humidity exactly once with offset 0. Snowy Cliffs pair with Snowy Beach (T < −0.1); Cliffs pair with Sunlit Shallows, Reefstrand and Stony Shore; Tropics Cliffs pair with Tropics Beach (T ≥ 0.52, H ≥ 0); Volcanic Cliffs pair with Volcanic Beach (T ≥ 0.68, H < 0). The coast is 48% cliffs by area.
  - **Tropics Cliffs:** sand over sandstone below Y110 (the waterline and cliff foot) and in sandy patches on the tops; grass, dirt and grey stone elsewhere. A Tropics Beach strip in front of the cliffs is still possible where the erosion boundary runs along the shore. Nearest: 4.8–9.7 km. Tropical coast is rare in itself.
- **Hot, dry band (`tools/hot_dry_band.py`):** the band starts at T 0.60 (was 0.68); Savanna gives up T 0.60–0.68. Volcano takes T ≥ 0.66, E ≤ −0.10 (guard T 0.64, E −0.05, in step with `volcano_region` and `volcano_blend`). Sunscorch Scrub takes E ≥ 0.20, so Badlands keep only the middle erosion strip. On four seeds, hot, dry land went from 3.9% to 6.4% of sampled area: Badlands down about 43%, Volcano about 4×. Nearest Volcano: 0.1, 0.6 and 4.7 km, but 11.7 km on seed 12345.
- **Ocean floor:** basins bottomed out near Y55, because continentalness seldom goes below −0.75 and the floor only reached Y25 at −0.9. It now reaches Y30 at C −0.72; Deep Ocean floors measure Y32–41.
- **Polar Maws:** rarity filter back from the 1-in-16 testing rate to 1 in 320 chunks.
- **Final validation (seeds 12345, 24680, 37015; `run/validation/final_*`):** Volcano, Tropics Cliffs, Tropics Beach, Snowy Cliffs, Stony Shore, Deep Ocean, Frostspire Ranges, Azure Caverns, Dreaming Deep and Sunscorch Scrub found on every seed, with no failures.
- **Benchmark regression and fix (diagnostic runs, seed 12345, client closed):**
  - **Regression:** `benchmark_20261203T053818Z_119965` ran at 0.65× vanilla, with noise p95 26.9 ms (the previous clean pass was 0.79× and 20.5 ms).
  - **Profiling:** JFR via `--jfr`, plus a new per-function column profile. Set `AGARTHA_PROFILE_COLUMNS=<file>` and the benchmark writes misses and exclusive milliseconds per named `cache_column` before it halts.
  - **Cave chamber boosts (the regression):** the Dreaming Deep / Azure boost terms were evaluated for every covered cell and cost about 25% of generation. `guarded_cave` now takes them as an optional `boost` with `max_boost` 0.5, evaluated only where the chamber noise is within 0.5 of the threshold. Result unchanged: the boost is always 0–0.5. 0.65× → 0.785×.
  - **Column caches:** each chunk maps its own cache instances, so every lookup went through a growing per-thread ThreadLocal map. The first worker thread now owns a plain-field tile; other threads keep their ThreadLocal.
  - **Duplicated subexpressions (the largest cost):** the generator's `ramp()` wrote its input 3 times and `band()` 6 times, and vanilla density functions do not share subexpressions. `land_surface_relief` alone sampled about 72 temperature, 72 humidity and 78 erosion noises per column, and the graph had about 100k nodes for every chunk to map and hash. A native `agartha:smooth_band` node applies the same arithmetic in the same order to an input evaluated once. Temperature, humidity, erosion and ridges are now named column caches (`climate_*`); the inputs sampled at other positions (contour distance, volcano cones, cliff margin) keep raw noise. Density JSON went from 1.15 MB to 130 KB (about 945 nodes).
  - **Headland distance:** evaluated on a 4-block grid with interpolation (`contour_distance` `grid`).
  - **Terrain unchanged:** seed 12345, all ten probe biomes, compared with the pre-optimisation run. Positions, cross-sections and coverage match. The only differences (one surface cell, a few feature blocks) also appear between two runs of the same build.
  - **Result:** `benchmark_20261203T061418Z_26442`: vanilla 41.7 chunks/s, Agartha 39.0, **0.936×**; every stage p95 within 20 ms. Sample gate passed. A `--full` run is still needed for acceptance.

### 9.1 — Headless Worldgen Speed Benchmark

- Driver: `tools/benchmark_worldgen.sh` (Python 3.12+ orchestration in
  `tools/benchmark_worldgen.py`). Use Java 25 via `JAVA_HOME` or `PATH`.
- Short default: `JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh` runs one
  vanilla/current 33×33 pair. It reports performance but cannot establish full acceptance.
  Canonical invocation: `JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full`.
  The driver downloads the official Minecraft **26.1.2** server and verifies Mojang's
  SHA-1; `VANILLA_SERVER_JAR` may supply the identical official jar. `26.1.2.129` is
  the **NeoForge** version, not a vanilla release identifier.
- The explicit `--full` suite first runs one full-size vanilla/current pair (seed `12345`).
  If throughput is below 80% of vanilla or any stage exceeds 20 ms p95, it writes
  diagnostics and stops before the remaining runs. On a passing preflight it runs
  the remaining vanilla and current repetitions. Each canonical build has three
  repetitions per seed (`12345, 24680, 37015`). Current repetitions also stop on a
  failing sample. Historical `338ece330bbdbbd9202bbff1e98668afcce0af1a` replay now
  requires `--historical`; it is never run by default. This shorter validation policy
  follows the user's explicit request and supersedes the plan's default historical sweep.
- Vanilla uses a standalone Java instrumentation agent that invokes the same
  dependency-free `BenchmarkWorkload` as the Agartha startup hook. It changes no
  registries or generation behavior and loads no Minecraft mods. Historical replay
  uses that agent with the Agartha dimension; only a Gradle command-export task and
  measurement JVM flags are added to its disposable source copy.
- The workload requests sequential `FULL` chunk completion: 33×33 warmup chunks
  centered at chunk `(4096,4096)`, followed by 33×33 measured chunks at `(8192,4096)`.
  This wide separation avoids warmup dependency halos and spawn generation. The
  measured grid is checked unloaded before timing. Every run has its own new world,
  process, seed properties and ephemeral localhost server port. Development worlds
  and properties are never moved, deleted, or overwritten.
- All JVMs use a fixed 4 GiB minimum/maximum heap and four active processors, with
  identical inherited CPU affinity (first four permitted CPUs), generic runtime
  flags, Java installation, disk and OS. Launcher-specific flags/classpaths are
  preserved in per-run `command.json`. OS page caches are retained consistently;
  the driver does not claim cold OS caches. Builds occur outside measurement.
- NeoForge's Java command is exported from the configured `runServer --nogui` task,
  including its classpath, JVM and program argument files. `/usr/bin/time -v`
  wraps that exact server JVM, excluding Gradle/daemon CPU and elapsed time. JVM
  overrides follow ModDev's argument file so the requested output/radius cannot
  silently revert to defaults. No debug agent is attached to timed processes.
- Startup, warmup and measured wall time are separate. Reports include actual seed,
  dimension, successful/failed chunk counts, average and nearest-rank p95 request
  latency, normalized chunks/s, 10 ms sampled heap peak, memory-pool peak sum, and
  post-GC retained heap delta (GC outside generation timing). The pool peak sum is
  an upper bound because pool peaks need not occur simultaneously.
- Current Agartha reports additionally contain exact, non-draining per-stage and
  per-feature timings, including p95. Exact samples are collected only while the
  benchmark property is enabled. Historical profiler p95 is unavailable; historical
  throughput remains comparable using the shared workload.
- After the report file closes, the driver-only `agartha.benchmark.discard` flag
  halts the JVM immediately. This skips expensive bulk shutdown saves identically
  for every build. These worlds are disposable and may be incomplete on disk;
  use the reports for performance and the seed validator for correctness. Reports
  and logs are closed/flushed before the halt. Manual startup mode without this
  flag retains normal server shutdown.
- A lock prevents concurrent suites. Per-JVM timeouts terminate the whole process
  group, preserving evidence. Missing reports, wrong seeds and failed chunks
  invalidate runs. Exit code 1 indicates a failed canonical performance gate.
- Reports: `run/validation/benchmark_<UTC timestamp>_<pid>/`; environment/source
  hashes, vanilla version metadata, build logs, full server logs, GNU time records,
  commands, raw results, per-seed summaries, median/min/max/population standard
  deviation, gate and top-three stage/feature diagnostics are retained there.
  Completed canonical suites append their evidence tables below automatically.
  `run/` is gitignored; results/worlds are reproducible and never committed.
- `--full --repetitions N` runs N repetitions per seed instead of three (the gate then
  expects 3 × N runs per build). More repetitions reduce the effect of run-to-run variance,
  which is largest in the vanilla baseline.
- Smoke-only invocation: `tools/benchmark_worldgen.sh --smoke` (one seed, one run,
  1×1 warmup/measurement). It exercises vanilla/current startup and reporting;
  add `--historical` to also exercise historical replay. It **cannot pass the performance gate**.
  The earlier completed three-build smoke suite at
  `run/validation/benchmark_20261202T131253Z_752822/summary.json` generated one measured
  chunk per build with zero failures, and current profiler stage p95 data was present.
- Verification: Java compilation/build and benchmark agent compilation pass; fourteen
  Python protocol regression tests pass. Editor diagnostics are clear for all four
  added/updated Java benchmark classes. `git diff --check` passes.
- The full gate requires nine runs per vanilla/current build, 1089 warmup and measured
  chunks in every run, no failed chunks, current profiler data, median throughput
  ratio >=0.80, and every current stage p95 <=20 ms. Smoke statistics are excluded.
- Failed runs identify their three largest stages/features before optimization.
- Gate hardening rejects duplicate seed/repetition rows and non-finite or non-positive
  throughput. Future suites explicitly use the selected baseline Java executable for
  historical/current runs, even if Gradle discovers a different Java 25 toolchain.
- `tools/benchmark_worldgen.sh --diagnostic` is an explicit alias for the short default:
  a single full-size vanilla/current pair that cannot establish acceptance.
  Add `--jfr` for measured-phase CPU/allocation recordings. JFR setup/dumping is
  outside timing; JFR runs are diagnostic only and never establish acceptance.

#### Performance investigation — 2026-12-02

- The original full suite at `run/validation/benchmark_20261202T131341Z_753747/`
  was interrupted at the user's request after historical throughput was about half
  of vanilla. Its nine completed vanilla runs had median **40.28 chunks/s**.
  This interrupted suite is not an acceptance result. One historical repetition's
  raw evidence disappeared during execution; the incomplete historical set must
  not be used for historical summary comparisons.
- Current-build diagnostic before optimization:
  `run/validation/benchmark_20261202T133508Z_766825/summary.json`.
  Seed `12345`, 1089 warmup + 1089 measured chunks per build, no failed chunks.
  Vanilla **46.21 chunks/s**; Agartha **20.69 chunks/s** (ratio **0.4478**, failing).
  Top three stages: noise **51768.30 ms total / 39.20 ms p95**;
  biomes **4794.85 ms / 5.40 ms p95**; surface **3272.81 ms / 2.76 ms p95**.
- Diagnostic JFR confirmation:
  `run/validation/benchmark_20261202T134028Z_769579/agartha_12345_1/generation.jfr`.
  Perlin noise appeared in 3479 of 6259 execution samples. The pinned
  `NoiseChunk.selectCellYZ` eagerly fills all registered `cache_all_in_cell`
  functions, including cave noise inside unselected height/depth branches.
- Optimization: remove the inner cave-noise `cache_all_in_cell` from
  `final_density.json`; keep the outer cache and all guards, scales, thresholds,
  and noise parameters. `generate_terrain.py` authors the same change. A disposable
  before/after generator run changed only this JSON; the two density expressions
  are exactly equal after stripping cache markers. The main-tree generator was
  never run. This reduces unnecessary work without changing terrain arithmetic.
- That first optimization alone remained below the gate:
  `run/validation/benchmark_20261202T134439Z_772235/summary.json` reports vanilla
  **39.06 chunks/s**, Agartha **25.92 chunks/s** (ratio **0.6637**), noise
  **37997.34 ms total / 30.30 ms p95**. The full suite remained stopped.
- A second JFR diagnostic at `run/validation/benchmark_20261202T134908Z_774713/`
  showed remaining cost in the nested range choices and repeated height evaluation.
  The final implementation uses `agartha:guarded_cave` to fuse those guards, sample
  terrain height once, and skip climate/cave samples when height excludes caves.
  Minecraft supplies the outer cell cache itself. All original finite bounds,
  thresholds, noise parameters and terrain arithmetic are preserved.
- `GuardedCaveDensityVerification` runs only during benchmark startup, after
  NeoForge initializes. It compares the optimized function bit-for-bit with the
  original vanilla range-choice graph at boundaries and 100000 deterministic
  random inputs (102880 comparisons total, including NaNs and finite bounds), and
  checks that irrelevant inputs are skipped. A plain Java test JVM cannot initialize
  this pinned NeoForge runtime; the verification therefore executes in the dev server.
- Passing **diagnostic**, not full acceptance:
  `run/validation/benchmark_20261202T135715Z_781695/summary.json`.
  Seed `12345`, identical 33×33 warmup/measurement, JFR disabled, no failed chunks.
  Vanilla **39.38 chunks/s**; Agartha **41.81 chunks/s** (ratio **1.0617**).
  Noise **18233.94 ms total / 16.18 ms p95**; biomes **4899.34 ms / 6.01 ms p95**;
  surface **3520.58 ms / 3.35 ms p95**. All 102880 exact comparisons passed.
  Generator output was checked and rerun for idempotence in a disposable copy;
  only `final_density.json` changed, and the exact script/JSON diff was ported.

### Benchmark evidence benchmark_20261202T140133Z_784464

Incomplete run sets: `{"historical": {"completed_runs": 6, "expected_runs": 9}}`. Historical aggregates are excluded when incomplete.

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.9633274242961009, "minimum_ratio": 0.75, "maximum_stage_p95_ms": 20, "failing_runs": []}

Commit: `338ece330bbdbbd9202bbff1e98668afcce0af1a`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261202T140133Z_784464/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261202T140133Z_784464/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 44.7276 | 41.2654 | 47.2145 | 1.9645 |
| vanilla | measured_wall_ms | 24347.3688 | 23064.9244 | 26390.1500 | 1088.4802 |
| vanilla | average_chunk_ms | 22.3558 | 21.1779 | 24.2315 | 0.9995 |
| vanilla | p95_chunk_ms | 45.8006 | 39.1938 | 47.7089 | 3.3304 |
| vanilla | startup_wall_ms | 6176.0000 | 5908.0000 | 7058.0000 | 370.6547 |
| vanilla | warmup_wall_ms | 26941.3585 | 24930.6388 | 30630.4338 | 1750.3837 |
| vanilla | heap_peak_bytes | 3128151072.0000 | 3095842552.0000 | 3145838152.0000 | 12770069.7542 |
| vanilla | heap_retained_delta_bytes | 321017120.0000 | 287583264.0000 | 331813656.0000 | 18593331.9118 |
| agartha | chunks_per_second | 43.0873 | 41.6445 | 44.1094 | 0.7352 |
| agartha | measured_wall_ms | 25274.2403 | 24688.5979 | 26149.8928 | 435.9651 |
| agartha | average_chunk_ms | 23.2068 | 22.6689 | 24.0108 | 0.4003 |
| agartha | p95_chunk_ms | 40.4159 | 39.4406 | 41.2052 | 0.5518 |
| agartha | startup_wall_ms | 8012.0000 | 7719.0000 | 8648.0000 | 282.1780 |
| agartha | warmup_wall_ms | 25409.8650 | 24642.8983 | 27210.6040 | 888.9430 |
| agartha | heap_peak_bytes | 3447457680.0000 | 3419586336.0000 | 3476040840.0000 | 22048942.6122 |
| agartha | heap_retained_delta_bytes | 561597216.0000 | 553781872.0000 | 568874528.0000 | 5563952.7103 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| agartha | 12345 | 1 | 1089 | 0 | 43.569 | 22.950 | 39.969 | 91.95/2.96 | 1:00.67 |
| agartha | 12345 | 2 | 1089 | 0 | 42.648 | 23.446 | 40.933 | 94.11/3.26 | 1:02.17 |
| agartha | 12345 | 3 | 1089 | 0 | 42.154 | 23.720 | 40.429 | 93.93/3.14 | 1:02.13 |
| agartha | 24680 | 1 | 1089 | 0 | 43.244 | 23.122 | 41.205 | 92.38/2.96 | 0:59.93 |
| agartha | 24680 | 2 | 1089 | 0 | 43.755 | 22.852 | 41.012 | 89.98/3.1 | 0:59.32 |
| agartha | 24680 | 3 | 1089 | 0 | 44.109 | 22.669 | 40.284 | 88.74/3.03 | 0:58.51 |
| agartha | 37015 | 1 | 1089 | 0 | 43.087 | 23.207 | 39.441 | 91.14/3.02 | 0:58.99 |
| agartha | 37015 | 2 | 1089 | 0 | 41.645 | 24.011 | 40.416 | 92.93/2.98 | 1:00.54 |
| agartha | 37015 | 3 | 1089 | 0 | 42.994 | 23.257 | 39.841 | 91.06/3.0 | 0:59.02 |
| historical | 12345 | 1 | 1089 | 0 | 18.614 | 53.721 | 94.384 | 172.96/3.2 | 2:06.70 |
| historical | 12345 | 2 | 1089 | 0 | 19.969 | 50.075 | 90.416 | 167.04/3.28 | 2:01.77 |
| historical | 12345 | 3 | 1089 | 0 | 19.980 | 50.046 | 89.839 | 165.25/3.17 | 2:00.45 |
| historical | 24680 | 1 | 1089 | 0 | 19.588 | 51.050 | 93.860 | 164.33/3.15 | 2:00.48 |
| historical | 24680 | 2 | 1089 | 0 | 19.676 | 50.820 | 90.979 | 164.54/3.23 | 2:00.53 |
| historical | 24680 | 3 | 1089 | 0 | 19.427 | 51.472 | 94.879 | 164.3/3.21 | 2:00.53 |
| vanilla | 12345 | 1 | 1089 | 0 | 44.262 | 22.590 | 45.873 | 90.82/2.41 | 1:00.09 |
| vanilla | 12345 | 2 | 1089 | 0 | 44.728 | 22.356 | 45.242 | 85.47/2.31 | 0:56.93 |
| vanilla | 12345 | 3 | 1089 | 0 | 42.727 | 23.402 | 47.540 | 89.14/2.53 | 0:59.75 |
| vanilla | 24680 | 1 | 1089 | 0 | 46.477 | 21.514 | 39.748 | 89.37/2.41 | 0:59.75 |
| vanilla | 24680 | 2 | 1089 | 0 | 47.215 | 21.178 | 39.194 | 87.41/2.25 | 0:59.07 |
| vanilla | 24680 | 3 | 1089 | 0 | 47.013 | 21.269 | 39.970 | 89.75/2.21 | 1:00.71 |
| vanilla | 37015 | 1 | 1089 | 0 | 42.909 | 23.304 | 46.872 | 87.21/2.39 | 0:59.08 |
| vanilla | 37015 | 2 | 1089 | 0 | 41.265 | 24.231 | 47.709 | 89.4/2.39 | 1:00.96 |
| vanilla | 37015 | 3 | 1089 | 0 | 45.601 | 21.927 | 45.801 | 83.21/2.52 | 0:55.66 |

### Benchmark evidence benchmark_20261202T210446Z_142586

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.8713730649815007, "minimum_ratio": 0.75, "maximum_stage_p95_ms": 20, "failing_runs": []}

Commit: `15b2ca80225c6c18b62ae4f56e5b24df88a264c0`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261202T210446Z_142586/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261202T210446Z_142586/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 44.7989 | 39.2078 | 55.3863 | 5.2106 |
| vanilla | measured_wall_ms | 24308.6588 | 19661.8960 | 27775.0702 | 2673.4427 |
| vanilla | average_chunk_ms | 22.3212 | 18.0542 | 25.5030 | 2.4544 |
| vanilla | p95_chunk_ms | 43.9757 | 35.6528 | 51.0021 | 5.1692 |
| vanilla | startup_wall_ms | 5784.0000 | 5619.0000 | 6989.0000 | 475.8253 |
| vanilla | warmup_wall_ms | 26788.1013 | 22670.5159 | 29298.8257 | 2108.8804 |
| vanilla | heap_peak_bytes | 3124732584.0000 | 3115027040.0000 | 3153775880.0000 | 12479670.8216 |
| vanilla | heap_retained_delta_bytes | 320829968.0000 | 287699736.0000 | 331764384.0000 | 18335486.7676 |
| agartha | chunks_per_second | 39.0365 | 36.6633 | 40.6662 | 0.9465 |
| agartha | measured_wall_ms | 27896.9591 | 26779.0232 | 29702.7659 | 689.1020 |
| agartha | average_chunk_ms | 25.6158 | 24.5896 | 27.2737 | 0.6325 |
| agartha | p95_chunk_ms | 45.5983 | 41.9678 | 47.6124 | 1.6266 |
| agartha | startup_wall_ms | 7834.0000 | 7671.0000 | 9250.0000 | 380.3582 |
| agartha | warmup_wall_ms | 28047.4869 | 27110.6250 | 31950.1702 | 1401.3493 |
| agartha | heap_peak_bytes | 3711063104.0000 | 3703256112.0000 | 3729021480.0000 | 7991362.7678 |
| agartha | heap_retained_delta_bytes | 689267576.0000 | 677134432.0000 | 696291192.0000 | 6856995.0589 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 42.029 | 23.791 | 49.666 | 90.5/2.43 | 1:00.21 |
| agartha | 12345 | 1 | 1089 | 0 | 37.850 | 26.418 | 45.358 | 106.8/3.37 | 1:11.25 |
| vanilla | 12345 | 2 | 1089 | 0 | 39.358 | 25.406 | 48.913 | 97.56/2.46 | 1:04.62 |
| vanilla | 12345 | 3 | 1089 | 0 | 39.208 | 25.503 | 51.002 | 93.86/2.38 | 1:03.93 |
| vanilla | 12345 | 4 | 1089 | 0 | 39.236 | 25.484 | 49.697 | 94.66/2.28 | 1:03.22 |
| vanilla | 12345 | 5 | 1089 | 0 | 41.140 | 24.306 | 46.696 | 94.57/2.37 | 1:02.61 |
| vanilla | 24680 | 1 | 1089 | 0 | 55.386 | 18.054 | 35.653 | 80.17/2.16 | 0:52.29 |
| vanilla | 24680 | 2 | 1089 | 0 | 49.661 | 20.136 | 37.540 | 84.8/2.14 | 0:56.83 |
| vanilla | 24680 | 3 | 1089 | 0 | 49.284 | 20.290 | 37.673 | 85.62/2.14 | 0:56.97 |
| vanilla | 24680 | 4 | 1089 | 0 | 49.603 | 20.159 | 37.600 | 84.84/2.1 | 0:56.89 |
| vanilla | 24680 | 5 | 1089 | 0 | 54.890 | 18.217 | 35.812 | 80.25/2.13 | 0:52.65 |
| vanilla | 37015 | 1 | 1089 | 0 | 43.934 | 22.761 | 44.603 | 83.8/2.18 | 0:56.60 |
| vanilla | 37015 | 2 | 1089 | 0 | 49.232 | 20.311 | 42.118 | 77.62/2.17 | 0:51.39 |
| vanilla | 37015 | 3 | 1089 | 0 | 48.354 | 20.680 | 42.494 | 77.58/2.11 | 0:51.75 |
| vanilla | 37015 | 4 | 1089 | 0 | 44.799 | 22.321 | 43.976 | 83.89/2.28 | 0:55.92 |
| vanilla | 37015 | 5 | 1089 | 0 | 43.575 | 22.948 | 44.357 | 84.61/2.17 | 0:56.78 |
| agartha | 12345 | 2 | 1089 | 0 | 40.666 | 24.590 | 41.968 | 99.61/2.96 | 1:05.52 |
| agartha | 12345 | 3 | 1089 | 0 | 40.054 | 24.966 | 42.411 | 99.67/2.85 | 1:06.09 |
| agartha | 12345 | 4 | 1089 | 0 | 39.837 | 25.101 | 42.419 | 99.76/2.85 | 1:06.42 |
| agartha | 12345 | 5 | 1089 | 0 | 39.037 | 25.616 | 44.526 | 100.5/2.84 | 1:07.26 |
| agartha | 24680 | 1 | 1089 | 0 | 38.198 | 26.177 | 45.995 | 99.02/3.04 | 1:05.46 |
| agartha | 24680 | 2 | 1089 | 0 | 38.251 | 26.141 | 47.048 | 100.61/3.2 | 1:06.00 |
| agartha | 24680 | 3 | 1089 | 0 | 38.633 | 25.883 | 46.307 | 99.71/3.13 | 1:05.26 |
| agartha | 24680 | 4 | 1089 | 0 | 39.114 | 25.565 | 45.602 | 96.92/3.0 | 1:03.69 |
| agartha | 24680 | 5 | 1089 | 0 | 39.234 | 25.487 | 45.513 | 98.07/3.02 | 1:04.51 |
| agartha | 37015 | 1 | 1089 | 0 | 39.141 | 25.548 | 45.598 | 97.98/2.86 | 1:03.78 |
| agartha | 37015 | 2 | 1089 | 0 | 38.154 | 26.209 | 46.327 | 99.33/3.03 | 1:05.12 |
| agartha | 37015 | 3 | 1089 | 0 | 38.540 | 25.946 | 45.845 | 99.31/2.9 | 1:04.94 |
| agartha | 37015 | 4 | 1089 | 0 | 36.663 | 27.274 | 47.612 | 103.21/3.07 | 1:08.03 |
| agartha | 37015 | 5 | 1089 | 0 | 39.284 | 25.455 | 44.925 | 99.04/2.96 | 1:04.05 |

### Benchmark evidence benchmark_20261203T061846Z_29643

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.9429753094036613, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 24680, "run": 2, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17127.231461, "average_ms": 12.510760745799853, "max_ms": 67.095287, "p95_ms": 14.718953}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5024.055228, "average_ms": 3.303126382642998, "max_ms": 46.233206, "p95_ms": 5.693166}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 3938.725604, "average_ms": 2.8770822527392257, "max_ms": 63.39965, "p95_ms": 3.448931}]}, {"seed": 24680, "run": 5, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17408.628273, "average_ms": 12.716309914536156, "max_ms": 70.009042, "p95_ms": 15.252294}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5201.596479, "average_ms": 3.419853043392505, "max_ms": 23.597189, "p95_ms": 6.975318}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4060.477283, "average_ms": 2.966017007304602, "max_ms": 78.503722, "p95_ms": 3.665701}]}]}

Commit: `15b2ca80225c6c18b62ae4f56e5b24df88a264c0`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261203T061846Z_29643/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261203T061846Z_29643/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 42.1685 | 36.9575 | 49.5428 | 3.7746 |
| vanilla | measured_wall_ms | 25824.9913 | 21980.9769 | 29466.2881 | 2208.1323 |
| vanilla | average_chunk_ms | 23.7131 | 20.1836 | 27.0552 | 2.0273 |
| vanilla | p95_chunk_ms | 46.8712 | 37.9317 | 54.5771 | 4.9268 |
| vanilla | startup_wall_ms | 6012.0000 | 5701.0000 | 7651.0000 | 540.7295 |
| vanilla | warmup_wall_ms | 29247.3675 | 24995.1310 | 31903.5856 | 2160.4875 |
| vanilla | heap_peak_bytes | 3121318480.0000 | 3110936520.0000 | 3153925960.0000 | 13936816.4607 |
| vanilla | heap_retained_delta_bytes | 320942160.0000 | 287591872.0000 | 332082336.0000 | 18448625.6923 |
| agartha | chunks_per_second | 39.7638 | 37.8137 | 41.4933 | 1.0857 |
| agartha | measured_wall_ms | 27386.7100 | 26245.2113 | 28799.1240 | 752.6179 |
| agartha | average_chunk_ms | 25.1468 | 24.0990 | 26.4424 | 0.6906 |
| agartha | p95_chunk_ms | 45.2426 | 43.4827 | 47.5672 | 0.9929 |
| agartha | startup_wall_ms | 8290.0000 | 7761.0000 | 9342.0000 | 431.2556 |
| agartha | warmup_wall_ms | 28691.3049 | 27304.4857 | 30624.4244 | 862.6491 |
| agartha | heap_peak_bytes | 3734907400.0000 | 3717151416.0000 | 3747884128.0000 | 8045855.0411 |
| agartha | heap_retained_delta_bytes | 693103232.0000 | 686652856.0000 | 700523320.0000 | 4368455.1925 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 36.957 | 27.055 | 54.577 | 98.83/2.44 | 1:07.91 |
| agartha | 12345 | 1 | 1089 | 0 | 39.387 | 25.386 | 44.529 | 100.53/3.31 | 1:07.06 |
| vanilla | 12345 | 2 | 1089 | 0 | 39.732 | 25.166 | 48.782 | 95.87/2.37 | 1:04.43 |
| vanilla | 12345 | 3 | 1089 | 0 | 39.572 | 25.268 | 50.039 | 95.5/2.34 | 1:04.48 |
| vanilla | 12345 | 4 | 1089 | 0 | 38.111 | 26.237 | 52.434 | 95.69/2.4 | 1:05.26 |
| vanilla | 12345 | 5 | 1089 | 0 | 40.294 | 24.816 | 47.908 | 96.81/2.62 | 1:06.07 |
| vanilla | 24680 | 1 | 1089 | 0 | 47.376 | 21.106 | 39.585 | 89.7/2.38 | 1:00.73 |
| vanilla | 24680 | 2 | 1089 | 0 | 43.776 | 22.840 | 42.007 | 92.47/2.37 | 1:03.05 |
| vanilla | 24680 | 3 | 1089 | 0 | 45.990 | 21.742 | 40.595 | 92.66/2.48 | 1:02.76 |
| vanilla | 24680 | 4 | 1089 | 0 | 49.381 | 20.250 | 37.932 | 85.23/2.14 | 0:56.93 |
| vanilla | 24680 | 5 | 1089 | 0 | 49.543 | 20.184 | 38.026 | 85.68/2.1 | 0:57.32 |
| vanilla | 37015 | 1 | 1089 | 0 | 43.042 | 23.232 | 44.733 | 85.59/2.16 | 0:56.97 |
| vanilla | 37015 | 2 | 1089 | 0 | 42.168 | 23.713 | 47.422 | 89.96/2.37 | 0:59.92 |
| vanilla | 37015 | 3 | 1089 | 0 | 44.102 | 22.674 | 44.333 | 84.49/2.27 | 0:56.49 |
| vanilla | 37015 | 4 | 1089 | 0 | 40.087 | 24.943 | 47.633 | 88.38/2.27 | 0:59.64 |
| vanilla | 37015 | 5 | 1089 | 0 | 41.740 | 23.956 | 46.871 | 89.23/2.25 | 1:00.02 |
| agartha | 12345 | 2 | 1089 | 0 | 39.215 | 25.498 | 44.378 | 97.5/3.12 | 1:05.37 |
| agartha | 12345 | 3 | 1089 | 0 | 40.186 | 24.882 | 44.943 | 95.95/3.08 | 1:04.33 |
| agartha | 12345 | 4 | 1089 | 0 | 38.953 | 25.669 | 45.804 | 96.53/3.16 | 1:04.78 |
| agartha | 12345 | 5 | 1089 | 0 | 38.349 | 26.073 | 43.483 | 101.32/3.43 | 1:07.31 |
| agartha | 24680 | 1 | 1089 | 0 | 40.676 | 24.582 | 45.682 | 96.91/3.05 | 1:04.56 |
| agartha | 24680 | 2 | 1089 | 0 | 40.055 | 24.964 | 45.243 | 100.91/3.2 | 1:05.44 |
| agartha | 24680 | 3 | 1089 | 0 | 40.340 | 24.787 | 44.168 | 96.97/3.23 | 1:04.08 |
| agartha | 24680 | 4 | 1089 | 0 | 41.493 | 24.099 | 44.103 | 98.63/3.18 | 1:05.36 |
| agartha | 24680 | 5 | 1089 | 0 | 38.866 | 25.726 | 45.507 | 101.29/3.4 | 1:06.88 |
| agartha | 37015 | 1 | 1089 | 0 | 38.194 | 26.179 | 46.456 | 105.04/3.41 | 1:09.08 |
| agartha | 37015 | 2 | 1089 | 0 | 40.544 | 24.663 | 45.048 | 97.68/3.09 | 1:04.84 |
| agartha | 37015 | 3 | 1089 | 0 | 39.764 | 25.147 | 45.882 | 97.07/3.12 | 1:04.65 |
| agartha | 37015 | 4 | 1089 | 0 | 37.814 | 26.442 | 47.567 | 99.17/3.11 | 1:05.89 |
| agartha | 37015 | 5 | 1089 | 0 | 41.371 | 24.170 | 45.328 | 98.82/3.32 | 1:05.32 |

## Polar Compass, recipes and cave split (December 3, 2026)

- **Polar Compass** (`agartha:polar_compass`, `PolarCompassItem`): points to the nearest Polar Maw within 4,096 blocks in the holder's dimension and spins when there is none. In Agartha it also points to the crossing hub Maw. The server writes the target as an untracked lodestone target, so the vanilla compass renderer draws the needle from the existing 16 hand-drawn frames (`tools/generate_polar_compass.py` writes their models and the item definition). Recipe: compass surrounded by 8 snowballs. A Rimeshard ingredient waits for the Whispering Cairn.
- **Predictable Maws:** the `rarity_filter` (1 in 320 chunks, decided by the decoration random) became `agartha:polar_maw_chunk`, the same rate chosen by a hash of seed and chunk. `PolarMawFeature.predictSite` repeats `place()`'s site checks on noise terrain. A Gape whose rim is open now becomes a plain shaft instead of no Maw. Village overlap is the one check not predicted; candidates are confirmed against the generated Maw once their chunks load. New worlds place Maws in different chunks than before.
- **Prediction accuracy** (`-Dagartha.validate.compass=true`, `run/validation/compass4_*`, `compass8_*`): generated chunks matched the prediction in 66 of 66 overworld samples over seeds 12345, 24680 and 37015 (30 Maws, 36 empty candidates) and 6 of 6 Agartha samples. The first version missed shallow water in snowy biomes, which `freeze_top_layer` turns to ice before the Maw is placed.
- **Cost:** predictions take 3–16 ms each and run on a background thread; the server thread spends under 1.5 ms per compass update (worst 9.6 ms, first search after start-up). A search settles in 0.15–3.4 s. Maw marker lookups now read the `WORLD_SURFACE` heightmap; `WORLD_SURFACE_WG` is not kept on loaded chunks and logged "Unprimed heightmap" errors.
- **Recipes:** the Vael tool, armour and raw-vael smelting recipes used the removed `{"item": ...}` ingredient form and failed to load; they now load. Added Vael ore smelting and blasting (`#agartha:vael_ores`) and wood/stripped-wood recipes for all 66 wood blocks (4 logs → 3). 2,057 recipes load with no parse errors.

### Benchmark evidence benchmark_20261203T102732Z_199249

Incomplete run sets: `{"agartha": {"completed_runs": 2, "expected_runs": 9}}`. Historical aggregates are excluded when incomplete.

Performance gate: {"eligible": false, "passed": false, "sample_passed": false, "agartha_to_vanilla_median_throughput": 0.8280415263663161, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": []}

Commit: `15b2ca80225c6c18b62ae4f56e5b24df88a264c0`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261203T102732Z_199249/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261203T102732Z_199249/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 45.9560 | 40.2768 | 52.1214 | 4.3032 |
| vanilla | measured_wall_ms | 23696.6016 | 20893.5118 | 27037.8759 | 2222.8916 |
| vanilla | average_chunk_ms | 21.7580 | 19.1838 | 24.8253 | 2.0411 |
| vanilla | p95_chunk_ms | 45.0071 | 37.5836 | 47.6737 | 4.2051 |
| vanilla | startup_wall_ms | 6246.0000 | 5685.0000 | 6733.0000 | 357.6481 |
| vanilla | warmup_wall_ms | 27900.8128 | 24053.9190 | 29672.6993 | 1734.1586 |
| vanilla | heap_peak_bytes | 3123599664.0000 | 3097023776.0000 | 3153085768.0000 | 16179094.5646 |
| vanilla | heap_retained_delta_bytes | 320935392.0000 | 287563256.0000 | 331955832.0000 | 18639785.7864 |
| agartha | chunks_per_second | 38.0534 | 37.8526 | 38.2542 | 0.2008 |
| agartha | measured_wall_ms | 28618.4456 | 28467.4360 | 28769.4552 | 151.0096 |
| agartha | average_chunk_ms | 26.2772 | 26.1387 | 26.4157 | 0.1385 |
| agartha | p95_chunk_ms | 46.1692 | 46.0512 | 46.2872 | 0.1180 |
| agartha | startup_wall_ms | 8860.0000 | 8591.0000 | 9129.0000 | 269.0000 |
| agartha | warmup_wall_ms | 28813.5061 | 28776.1126 | 28850.8997 | 37.3936 |
| agartha | heap_peak_bytes | 3763921604.0000 | 3761864664.0000 | 3765978544.0000 | 2056940.0000 |
| agartha | heap_retained_delta_bytes | 697494092.0000 | 696950208.0000 | 698037976.0000 | 543884.0000 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 42.269 | 23.656 | 47.252 | 90.0/2.5 | 1:00.41 |
| agartha | 12345 | 1 | 1089 | 0 | 37.853 | 26.416 | 46.287 | 103.75/3.25 | 1:07.81 |
| vanilla | 12345 | 2 | 1089 | 0 | 42.422 | 23.570 | 47.562 | 89.87/2.4 | 1:00.13 |
| vanilla | 12345 | 3 | 1089 | 0 | 40.828 | 24.492 | 47.617 | 95.22/2.38 | 1:03.86 |
| vanilla | 24680 | 1 | 1089 | 0 | 48.883 | 20.456 | 38.503 | 86.22/2.19 | 0:57.69 |
| vanilla | 24680 | 2 | 1089 | 0 | 51.951 | 19.246 | 37.584 | 82.77/2.12 | 0:55.41 |
| vanilla | 24680 | 3 | 1089 | 0 | 52.121 | 19.184 | 37.931 | 86.06/2.27 | 0:56.33 |
| vanilla | 37015 | 1 | 1089 | 0 | 45.956 | 21.758 | 45.007 | 83.3/2.52 | 0:55.68 |
| vanilla | 37015 | 2 | 1089 | 0 | 40.277 | 24.825 | 47.674 | 92.03/2.37 | 1:02.00 |
| vanilla | 37015 | 3 | 1089 | 0 | 46.399 | 21.551 | 44.752 | 82.61/2.28 | 0:54.60 |
| agartha | 12345 | 2 | 1089 | 0 | 38.254 | 26.139 | 46.051 | 101.13/3.25 | 1:07.01 |

### Benchmark evidence benchmark_20261203T104044Z_207618

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.9106645951216104, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 24680, "run": 3, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17798.708161, "average_ms": 13.001247743608472, "max_ms": 82.056052, "p95_ms": 16.146102}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5186.139819, "average_ms": 3.4096908737672584, "max_ms": 27.085148, "p95_ms": 6.766664}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4089.711191, "average_ms": 2.9873712132943755, "max_ms": 66.275725, "p95_ms": 3.909315}]}]}

Commit: `15b2ca80225c6c18b62ae4f56e5b24df88a264c0`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261203T104044Z_207618/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261203T104044Z_207618/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 43.0014 | 39.9515 | 53.4284 | 4.0806 |
| vanilla | measured_wall_ms | 25324.7700 | 20382.4321 | 27258.0707 | 2101.1721 |
| vanilla | average_chunk_ms | 23.2536 | 18.7150 | 25.0287 | 1.9294 |
| vanilla | p95_chunk_ms | 45.4342 | 36.6657 | 50.4833 | 4.6429 |
| vanilla | startup_wall_ms | 6110.0000 | 5768.0000 | 6603.0000 | 231.4200 |
| vanilla | warmup_wall_ms | 27559.6623 | 26295.2032 | 30558.6030 | 1301.6999 |
| vanilla | heap_peak_bytes | 3124516280.0000 | 3102410832.0000 | 3151973240.0000 | 12417522.9976 |
| vanilla | heap_retained_delta_bytes | 321114224.0000 | 287622552.0000 | 331950792.0000 | 18697786.7011 |
| agartha | chunks_per_second | 39.1598 | 38.1851 | 41.7958 | 1.1396 |
| agartha | measured_wall_ms | 27809.1079 | 26055.2786 | 28519.0028 | 778.2441 |
| agartha | average_chunk_ms | 25.5347 | 23.9248 | 26.1860 | 0.7142 |
| agartha | p95_chunk_ms | 44.1356 | 42.4489 | 48.7456 | 1.8367 |
| agartha | startup_wall_ms | 8233.0000 | 7951.0000 | 9031.0000 | 345.5607 |
| agartha | warmup_wall_ms | 28047.5168 | 26960.2320 | 29825.7853 | 819.1576 |
| agartha | heap_peak_bytes | 3739896736.0000 | 3717033008.0000 | 3758011064.0000 | 16073092.8235 |
| agartha | heap_retained_delta_bytes | 686847160.0000 | 683013688.0000 | 698917352.0000 | 5076521.6804 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 40.919 | 24.437 | 46.422 | 92.39/2.2 | 1:01.61 |
| agartha | 12345 | 1 | 1089 | 0 | 38.185 | 26.186 | 45.279 | 97.99/3.11 | 1:05.70 |
| vanilla | 12345 | 2 | 1089 | 0 | 39.951 | 25.029 | 49.758 | 91.37/2.21 | 1:01.70 |
| vanilla | 12345 | 3 | 1089 | 0 | 41.462 | 24.115 | 50.483 | 91.01/2.31 | 1:00.57 |
| vanilla | 24680 | 1 | 1089 | 0 | 47.453 | 21.072 | 39.219 | 91.67/2.42 | 1:00.95 |
| vanilla | 24680 | 2 | 1089 | 0 | 46.915 | 21.313 | 38.912 | 88.94/2.27 | 0:59.72 |
| vanilla | 24680 | 3 | 1089 | 0 | 53.428 | 18.715 | 36.666 | 82.32/2.19 | 0:54.82 |
| vanilla | 37015 | 1 | 1089 | 0 | 43.400 | 23.040 | 44.949 | 87.61/2.32 | 0:58.77 |
| vanilla | 37015 | 2 | 1089 | 0 | 43.001 | 23.254 | 46.879 | 88.37/2.23 | 0:58.44 |
| vanilla | 37015 | 3 | 1089 | 0 | 41.309 | 24.206 | 45.434 | 89.59/2.43 | 1:00.76 |
| agartha | 12345 | 2 | 1089 | 0 | 39.593 | 25.255 | 42.449 | 97.59/3.27 | 1:03.86 |
| agartha | 12345 | 3 | 1089 | 0 | 38.879 | 25.718 | 44.136 | 98.35/3.28 | 1:05.87 |
| agartha | 24680 | 1 | 1089 | 0 | 41.796 | 23.925 | 42.600 | 96.52/3.14 | 1:03.48 |
| agartha | 24680 | 2 | 1089 | 0 | 41.009 | 24.383 | 42.674 | 97.64/3.16 | 1:04.90 |
| agartha | 24680 | 3 | 1089 | 0 | 38.802 | 25.769 | 48.746 | 102.81/3.51 | 1:07.30 |
| agartha | 37015 | 1 | 1089 | 0 | 38.401 | 26.039 | 44.688 | 99.69/3.32 | 1:06.50 |
| agartha | 37015 | 2 | 1089 | 0 | 39.967 | 25.019 | 43.966 | 96.78/3.16 | 1:04.46 |
| agartha | 37015 | 3 | 1089 | 0 | 39.160 | 25.535 | 44.981 | 96.66/3.12 | 1:04.58 |

### Benchmark evidence benchmark_20261203T115426Z_259396

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.8545377828460873, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 24680, "run": 2, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17874.430601, "average_ms": 13.056559971512053, "max_ms": 73.839603, "p95_ms": 14.771382}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4658.264811, "average_ms": 3.0626330118343197, "max_ms": 20.694333, "p95_ms": 5.365595}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4059.120609, "average_ms": 2.965026010956903, "max_ms": 61.89415, "p95_ms": 3.727408}]}, {"seed": 24680, "run": 3, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17566.008658, "average_ms": 12.831270020452884, "max_ms": 70.370194, "p95_ms": 14.638459}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4722.633217, "average_ms": 3.1049528053911897, "max_ms": 39.468424, "p95_ms": 5.249655}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4142.559118, "average_ms": 3.0259745200876553, "max_ms": 60.526297, "p95_ms": 3.78625}]}, {"seed": 24680, "run": 4, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17712.62034, "average_ms": 12.938364017531045, "max_ms": 71.935813, "p95_ms": 15.398911}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5023.231796, "average_ms": 3.3025850072320844, "max_ms": 23.968842, "p95_ms": 5.999016}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4345.734064, "average_ms": 3.17438572972973, "max_ms": 70.598808, "p95_ms": 3.979948}]}, {"seed": 24680, "run": 5, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 18041.469808, "average_ms": 13.178575462381302, "max_ms": 74.638358, "p95_ms": 16.23733}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4787.70865, "average_ms": 3.1477374424720574, "max_ms": 22.887142, "p95_ms": 5.720818}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4130.703955, "average_ms": 3.017314795471147, "max_ms": 67.81584, "p95_ms": 3.905556}]}]}

Commit: `15b2ca80225c6c18b62ae4f56e5b24df88a264c0`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261203T115426Z_259396/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261203T115426Z_259396/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 44.4067 | 39.1621 | 51.1873 | 3.4094 |
| vanilla | measured_wall_ms | 24523.3216 | 21274.7975 | 27807.5315 | 1911.0825 |
| vanilla | average_chunk_ms | 22.5174 | 19.5342 | 25.5329 | 1.7547 |
| vanilla | p95_chunk_ms | 45.5444 | 38.8795 | 53.2093 | 4.6217 |
| vanilla | startup_wall_ms | 6205.0000 | 6018.0000 | 6570.0000 | 167.0524 |
| vanilla | warmup_wall_ms | 27687.8263 | 24041.4510 | 30329.1159 | 1906.2614 |
| vanilla | heap_peak_bytes | 3120318152.0000 | 3096355600.0000 | 3127692272.0000 | 10398680.6092 |
| vanilla | heap_retained_delta_bytes | 321126976.0000 | 287593504.0000 | 332039688.0000 | 18790542.8888 |
| agartha | chunks_per_second | 37.9472 | 36.5326 | 40.4753 | 1.2065 |
| agartha | measured_wall_ms | 28697.7617 | 26905.3256 | 29808.9576 | 896.1909 |
| agartha | average_chunk_ms | 26.3502 | 24.7044 | 27.3699 | 0.8227 |
| agartha | p95_chunk_ms | 47.0583 | 44.2113 | 48.7896 | 1.5496 |
| agartha | startup_wall_ms | 8783.0000 | 8292.0000 | 9145.0000 | 267.8598 |
| agartha | warmup_wall_ms | 29156.3498 | 28244.0516 | 31064.7582 | 774.5072 |
| agartha | heap_peak_bytes | 3740482392.0000 | 3717704672.0000 | 3763743120.0000 | 15691554.6404 |
| agartha | heap_retained_delta_bytes | 687693168.0000 | 683204224.0000 | 698184808.0000 | 5513088.7278 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 39.859 | 25.085 | 53.209 | 89.87/2.67 | 1:01.02 |
| agartha | 12345 | 1 | 1089 | 0 | 39.468 | 25.335 | 44.211 | 100.52/3.49 | 1:06.71 |
| vanilla | 12345 | 2 | 1089 | 0 | 44.407 | 22.517 | 45.409 | 86.17/2.36 | 0:57.64 |
| vanilla | 12345 | 3 | 1089 | 0 | 39.667 | 25.208 | 49.567 | 92.89/2.38 | 1:03.09 |
| vanilla | 12345 | 4 | 1089 | 0 | 44.284 | 22.580 | 46.305 | 86.0/2.38 | 0:58.32 |
| vanilla | 12345 | 5 | 1089 | 0 | 39.162 | 25.533 | 52.672 | 93.58/2.47 | 1:03.19 |
| vanilla | 24680 | 1 | 1089 | 0 | 47.400 | 21.095 | 39.230 | 88.22/2.4 | 1:00.03 |
| vanilla | 24680 | 2 | 1089 | 0 | 46.836 | 21.349 | 39.821 | 88.52/2.34 | 1:00.03 |
| vanilla | 24680 | 3 | 1089 | 0 | 47.504 | 21.049 | 39.735 | 88.84/2.31 | 0:59.73 |
| vanilla | 24680 | 4 | 1089 | 0 | 51.187 | 19.534 | 38.879 | 82.67/2.33 | 0:55.89 |
| vanilla | 24680 | 5 | 1089 | 0 | 46.327 | 21.583 | 40.341 | 89.22/2.37 | 1:00.81 |
| vanilla | 37015 | 1 | 1089 | 0 | 42.534 | 23.509 | 46.477 | 87.82/2.38 | 0:59.26 |
| vanilla | 37015 | 2 | 1089 | 0 | 44.462 | 22.489 | 44.757 | 82.49/2.45 | 0:55.64 |
| vanilla | 37015 | 3 | 1089 | 0 | 45.579 | 21.938 | 45.544 | 83.14/2.44 | 0:55.28 |
| vanilla | 37015 | 4 | 1089 | 0 | 40.447 | 24.721 | 48.083 | 90.24/2.57 | 1:01.18 |
| vanilla | 37015 | 5 | 1089 | 0 | 41.105 | 24.326 | 48.644 | 92.15/2.64 | 1:01.87 |
| agartha | 12345 | 2 | 1089 | 0 | 37.163 | 26.906 | 46.347 | 103.2/3.43 | 1:08.26 |
| agartha | 12345 | 3 | 1089 | 0 | 39.178 | 25.522 | 44.843 | 100.05/3.41 | 1:06.03 |
| agartha | 12345 | 4 | 1089 | 0 | 36.687 | 27.255 | 48.790 | 103.16/3.61 | 1:09.03 |
| agartha | 12345 | 5 | 1089 | 0 | 37.947 | 26.350 | 47.820 | 102.68/3.37 | 1:07.92 |
| agartha | 24680 | 1 | 1089 | 0 | 40.475 | 24.704 | 44.270 | 98.71/3.32 | 1:05.21 |
| agartha | 24680 | 2 | 1089 | 0 | 39.244 | 25.479 | 44.559 | 100.74/3.33 | 1:06.78 |
| agartha | 24680 | 3 | 1089 | 0 | 39.643 | 25.223 | 45.645 | 99.89/3.4 | 1:06.37 |
| agartha | 24680 | 4 | 1089 | 0 | 38.072 | 26.263 | 47.830 | 102.72/3.46 | 1:08.80 |
| agartha | 24680 | 5 | 1089 | 0 | 38.854 | 25.735 | 47.058 | 104.94/3.67 | 1:09.35 |
| agartha | 37015 | 1 | 1089 | 0 | 36.736 | 27.218 | 48.332 | 103.17/3.42 | 1:08.93 |
| agartha | 37015 | 2 | 1089 | 0 | 37.385 | 26.746 | 47.703 | 104.97/3.44 | 1:10.20 |
| agartha | 37015 | 3 | 1089 | 0 | 36.533 | 27.370 | 48.349 | 103.08/3.55 | 1:09.17 |
| agartha | 37015 | 4 | 1089 | 0 | 37.867 | 26.405 | 46.465 | 102.04/3.4 | 1:07.69 |
| agartha | 37015 | 5 | 1089 | 0 | 37.023 | 27.008 | 47.795 | 101.43/3.34 | 1:07.74 |

### Benchmark evidence benchmark_20261203T150355Z_393352

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.8793746000960336, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 24680, "run": 1, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 18825.489124, "average_ms": 13.751270360847334, "max_ms": 75.721173, "p95_ms": 16.908013}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5162.491772, "average_ms": 3.3941431768573307, "max_ms": 24.4947, "p95_ms": 6.612229}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4299.19775, "average_ms": 3.1403928049671297, "max_ms": 70.395733, "p95_ms": 4.066932}]}, {"seed": 24680, "run": 2, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 18604.458951, "average_ms": 13.589816618699782, "max_ms": 99.920472, "p95_ms": 17.470119}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5500.210103, "average_ms": 3.6161802123602893, "max_ms": 59.095815, "p95_ms": 7.008932}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4428.963412, "average_ms": 3.2351814550766984, "max_ms": 90.601731, "p95_ms": 4.119822}]}, {"seed": 24680, "run": 3, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 18685.740309, "average_ms": 13.649189414901388, "max_ms": 75.288823, "p95_ms": 16.736938}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5359.312883, "average_ms": 3.5235456166995394, "max_ms": 72.720031, "p95_ms": 5.835676}, {"name": "surface", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 4191.703239, "average_ms": 3.06187234404675, "max_ms": 62.950946, "p95_ms": 3.811237}]}]}

Commit: `5eeb890e29ca80bcd507f9a27df071fac4084d76`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261203T150355Z_393352/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261203T150355Z_393352/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 42.3724 | 38.9154 | 50.3599 | 2.9832 |
| vanilla | measured_wall_ms | 25700.6704 | 21624.3645 | 27983.8126 | 1632.0425 |
| vanilla | average_chunk_ms | 23.5987 | 19.8546 | 25.6948 | 1.4988 |
| vanilla | p95_chunk_ms | 46.5187 | 38.9443 | 52.6708 | 4.1721 |
| vanilla | startup_wall_ms | 6295.0000 | 6047.0000 | 6856.0000 | 282.8767 |
| vanilla | warmup_wall_ms | 27742.4529 | 26090.3368 | 33260.4761 | 2657.6666 |
| vanilla | heap_peak_bytes | 3122652152.0000 | 3092770120.0000 | 3152593776.0000 | 16459040.5994 |
| vanilla | heap_retained_delta_bytes | 321030832.0000 | 287742496.0000 | 331924336.0000 | 18556200.9267 |
| agartha | chunks_per_second | 37.2612 | 36.2044 | 39.1022 | 0.9799 |
| agartha | measured_wall_ms | 29226.0777 | 27850.0661 | 30079.2140 | 750.0827 |
| agartha | average_chunk_ms | 26.8346 | 25.5722 | 27.6177 | 0.6883 |
| agartha | p95_chunk_ms | 47.5684 | 43.9676 | 50.3471 | 1.8550 |
| agartha | startup_wall_ms | 8524.0000 | 8139.0000 | 9527.0000 | 452.5363 |
| agartha | warmup_wall_ms | 28915.4041 | 27821.1210 | 31195.6187 | 1307.2166 |
| agartha | heap_peak_bytes | 3774252208.0000 | 3753714360.0000 | 3799938432.0000 | 17524914.4846 |
| agartha | heap_retained_delta_bytes | 712975976.0000 | 708164384.0000 | 721277184.0000 | 4669956.8964 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 42.002 | 23.806 | 52.671 | 89.95/2.44 | 0:59.67 |
| agartha | 12345 | 1 | 1089 | 0 | 38.057 | 26.274 | 43.968 | 99.72/3.43 | 1:06.48 |
| vanilla | 12345 | 2 | 1089 | 0 | 43.254 | 23.118 | 47.844 | 89.09/2.63 | 1:00.25 |
| vanilla | 12345 | 3 | 1089 | 0 | 38.915 | 25.695 | 50.453 | 96.14/2.37 | 1:04.85 |
| vanilla | 24680 | 1 | 1089 | 0 | 50.360 | 19.855 | 38.944 | 84.81/2.58 | 0:57.28 |
| vanilla | 24680 | 2 | 1089 | 0 | 42.319 | 23.626 | 46.401 | 96.09/2.86 | 1:05.75 |
| vanilla | 24680 | 3 | 1089 | 0 | 45.752 | 21.855 | 39.804 | 95.87/2.77 | 1:04.67 |
| vanilla | 37015 | 1 | 1089 | 0 | 42.219 | 23.685 | 46.279 | 87.84/2.37 | 0:58.85 |
| vanilla | 37015 | 2 | 1089 | 0 | 42.715 | 23.410 | 46.519 | 86.83/2.38 | 0:58.60 |
| vanilla | 37015 | 3 | 1089 | 0 | 42.372 | 23.599 | 46.741 | 87.2/2.31 | 0:58.80 |
| agartha | 12345 | 2 | 1089 | 0 | 39.102 | 25.572 | 44.555 | 99.22/3.37 | 1:05.64 |
| agartha | 12345 | 3 | 1089 | 0 | 36.204 | 27.618 | 47.830 | 102.0/3.52 | 1:08.55 |
| agartha | 24680 | 1 | 1089 | 0 | 36.692 | 27.250 | 48.363 | 103.85/3.64 | 1:10.61 |
| agartha | 24680 | 2 | 1089 | 0 | 36.767 | 27.195 | 50.347 | 105.66/3.87 | 1:11.38 |
| agartha | 24680 | 3 | 1089 | 0 | 37.261 | 26.835 | 47.568 | 106.14/3.75 | 1:11.10 |
| agartha | 37015 | 1 | 1089 | 0 | 37.998 | 26.314 | 46.841 | 101.32/3.68 | 1:08.53 |
| agartha | 37015 | 2 | 1089 | 0 | 36.982 | 27.038 | 47.728 | 102.48/3.36 | 1:08.12 |
| agartha | 37015 | 3 | 1089 | 0 | 39.037 | 25.615 | 45.918 | 96.53/3.29 | 1:04.91 |

## Leyline vegetation (December 4, 2026)

Trees with laced forms are always laced and larger on and near leylines, surface vegetation is denser there and thinned to 55% elsewhere.

- **Unit tests:** `./gradlew test`, 0 failures.
- **Headless survey** (`tools/validate_seed.py 12345 lush_forest 1 2000 --leylines`, `run/validation/leyline-veg-main_12345_20261204T045317Z`): node at X −250, Z 843 (Mystic Grove), 192 × 192 blocks around it, surface columns classified by leyline strength (on: ≥ 0.15). No server errors.

| | Columns | Plant tops | Tree tops | Laced tree tops |
| --- | --- | --- | --- | --- |
| On a line | 7,328 | 820 (11.2%) | 4,289 (58.5%) | 2,639 (61.5% of tree tops; about 72% excluding Mire and Bloomwillow, which have no laced form) |
| Off the lines | 29,536 | 1,146 (3.9%) | 14,629 (49.5%) | 1,564 (10.7%) |

  Laced trees keep some unlaced logs and leaves by design (25% on leyline trees), so laced tree tops stay below 100% even where every tree is laced.
- **Dev client** (`runClient` with a `WorldgenScreenshotCapture` job, seed 12345, vanilla renderer, `run/leyline-client-test-054153`): the node overview, close and west views show large, heavily laced great trees and dreambloom around the node, and sparser forest off the line. Passed; the only log warnings were the optional Iris mixins without Iris installed.

### Wider, sparser leylines (December 4, 2026)

Lines widened (22-block half-width, 36-block node pools) and spaced out (720-block cells); `/agartha find|tp leyline` and `leyline_node` added; Vril crystal moved to the overgrowth pass and restricted to natural ground; no trees within 14 blocks of a node. Extra on-line vegetation placements now pass their feature's placement filters: before this, a neighbouring chunk's grass patch could replace the block under a crystal, leaving it floating on grass.

- **Unit tests:** `./gradlew test`, 0 failures, including the new `LeylinesTest` (nearest line point and nearest node match a brute-force search over 13 × 13 cells, 300 seeds each).
- **Headless survey** (`tools/validate_seed.py 12345 lush_forest 1 2000 --leylines`, `run/validation/leyline-veg_12345_20261204T053159Z`): node at X −1055, Z −538 (Birch Forest). No server errors.

| | Columns | Plant tops | Tree tops | Laced tree tops |
| --- | --- | --- | --- | --- |
| On a line | 10,562 | 1,231 (11.7%) | 6,130 (58.0%) | 4,597 (75.0%) |
| Off the lines | 26,302 | 1,275 (4.8%) | 6,711 (25.5%) | 1,519 (22.6%) |

  Ground under Vril crystal: grass block 137, podzol 10, mycelium 7; no crystal on a plant. Tree blocks inside the node ring: 0.
- The benchmark below predates the deepwheat fix and these leyline changes.

### Leyline sparks, rarer crystal, well rim, deepwheat water (December 4, 2026)

Leyline sparks about six times as frequent; Vril crystal on lines about seven times rarer and brighter (light 12) with a + vein on its top and bottom; sun inlays only on the well rim, which is levelled, cleared above and kept free of vegetation; deepwheat planted only on farmland, grows only with water, and up to 1 + 3 × strength times as fast on a leyline.

- **Unit tests:** `./gradlew test`, 0 failures.
- **Leyline survey** (`run/validation/leyline-veg_12345_20261204T053829Z`, same node): Vril crystal 21 (was 154; ground: grass block 17, mycelium 3, podzol 1; none on plants); sun inlays outside the well 0; all 12 rim slots sun inlay with air above; tree blocks in the ring 0. On-line plant tops 1,247, laced tree tops 4,605 of 6,132.
- **Deepwheat growth** (`tools/validate_seed.py 12345 lush_forest 1 2000 --deepwheat`, `run/validation/deepwheat-water_*`, 20 trials each, average random ticks to ripe):

| Plot | Ripe trials | Random ticks | About |
| --- | --- | --- | --- |
| Moist farmland | 20/20 | 54.3 | 62 min |
| Moist farmland on a leyline (strength 0.75) | 20/20 | 15.8 | 18 min |
| Dry farmland | 0/20 | – | never |
| Grass, no water | 0/20 | – | never |
| Grass, water 2 blocks away | 20/20 | 200.7 | 3.8 h |

### Wider, rarer leylines, clear air, settings menu (December 4, 2026)

Leylines widened again (40-block half-width, 48-block node pools) and spaced to 1,200-block cells; Vril crystal on lines ten times rarer; line sparks cut to about a twentieth, nodes unchanged; biome fog and atmosphere clear on lines (`LeylineStatePayload`); `/agartha tp leyline` now loads the target chunk before reading its height (it landed at the world's bottom, Y 1, in unloaded chunks); Agartha config screen in the Mods menu.

- **Unit tests:** `./gradlew test`, 0 failures.
- **Leyline survey** (`run/validation/leyline-veg_12345_20261204T055447Z`): node at X −601, Z −429 (Birch Forest). On-line columns 19,454 (was 10,562), off-line 17,410; Vril crystal 4, all on grass block; tree blocks in the ring 0; 12 of 12 rim slots sun inlay with air above; no inlays elsewhere.
- **Dev client** (`runClient`, seed 12345, vanilla renderer, temporary check driver since removed): Mods → Agartha → Config opens "Agartha Settings"; Client Settings → Visual Effects lists all seven toggles with names. `/agartha tp leyline` landed at Y 123 on podzol, `/agartha tp leyline_node` at Y 146 on grass beside the ring, and a second line teleport from Mistwood at Y 127; the clearing reached 1.0 on each line and was 0 in Mistwood away from a line. Node screenshot shows the ring, uncovered inlay rim, crystal spire and spark column.

### Distance-based thinning, hot springs, mist moss (December 4, 2026)

Off-line vegetation keeps about 50% just outside a line, falling to about 15% from 280 blocks away (±25% soft noise; Verdant Canopy 55%); hot springs larger, more frequent and varied (satellite clusters, four rim palettes, depths 1–5; geysers placed before pools); hanging curtains keep two blocks of open air below.

- **Unit tests:** `./gradlew test`, 0 failures, including `LeylinesTest.vegetationThinsWithDistanceFromLines` (mean kept share above 0.4 within 50 blocks of a line, below 0.2 beyond 300).
- **Far forest** (`validate_seed.py 12345 old_growth_spruce_taiga 2 6000`, 404 blocks from a line, kept share 0.12): Agartha leaves in the 64 × 64 centre 642 (3,361 with the flat 55%); vanilla background trees 13 placed of 17 attempts (32 of 50 before). Lush Forest, 134 blocks from a line (kept share 0.34): 1,658 Agartha leaves.
- **Hot springs** (`validate_seed.py 12345 hot_springs 4 6000`, same 144 × 144 area): water 9,685 (4,903 before), geyser vents 7 (4), dripstone blocks 188 (9).
- **Mist moss** (`old_growth_spruce_taiga`): before, 346 mist moss blocks rested on leaves and 86 on soil; after, every curtain hangs with air below (44 curtains, none touching). No plants without support beyond vanilla mushrooms, whose light check does not apply before lighting.
- **Dev client** (seed 12345, temporary check driver since removed): a far spruce taiga shows open, scattered trees; the leyline band nearby is a dense laced canopy. Hot springs showed separate sealed pools with sinter-and-moss and tuff-and-dripstone rims.

### Rarer Maws, cascading and healing hot springs, wide Maw windows (December 4, 2026)

Polar Maws four times as rare (Overworld 1 chunk in 1,440, Agartha 1 in 1,600; existing worlds keep their old rates through `PolarMawLocator.previousRates`); hot spring satellites sit no higher than the main pool and lower ones are fed by a stepped channel; rims of grass and moss; Hot Springs water gives Regeneration I (`HealingWater`); the seam window of a Maw that opens wide at the bottom is as wide as the opening; Maw fog only while the crossing plays.

- **Unit tests:** `./gradlew test`, 0 failures, including the new `HealingWaterTest`.
- **Headless survey** (`validate_seed.py 12345 hot_springs 4 6000`): every channel placed (7 of 7) and every satellite at or below its main pool (7 of 7); 7–10 geysers. A dev-client check confirmed Regeneration in Hot Springs water.
- **Not verified in a client:** the wide-opening seam window in an Overworld Maw, and whether channel water stays put once the chunks tick (the last client check ran out of memory).

### Sparser leylines, laced trees by distance, `leyline_far` (December 4, 2026)

Leyline cells 2,000 blocks (was 1,200), links east/south 55% (65%) and diagonal 15% (22%); off-line vegetation fades over 400 blocks (280). Laced chance for natural trees with laced forms is 0.8 just outside a line, falling to 0.08 from 800 blocks (was a flat 2 in 5); on a line every one is still laced. New debug target `/agartha find|tp leyline_far`.

- **Unit tests:** `./gradlew test`, 5,523 tests, 0 failures. `LeylinesTest` adds `farthestPointIsFarFromEveryLine` (20 seeds; within 40 blocks of the best of 200 random points in the cell) and `lacedChanceFallsWithDistanceFromLines`.
- **Headless survey** (`tools/validate_seed.py 12345 lush_forest 1 4000 --leylines --label leyline-sparse`, `run/validation/leyline-sparse_12345_20261204T064444Z`): node at X −1002, Z −716 (Birch Forest). No server errors.

| | Columns | Tree tops | Laced tree tops |
| --- | --- | --- | --- |
| On a line | 19,463 | 10,192 | 7,545 (74.0%) |
| Off the lines, within 96 blocks of the node | 17,401 | 3,665 | 1,575 (43.0%) |
| `leyline_far` point X 152, Z −1786 (Taiga, 1,070 blocks from a line), 128 × 128 | 16,384 | 1,685 | 15 (0.9%) |

  Tree blocks inside the node ring: 0; sun inlays outside the well: 0.
- The benchmark below predates both batches.

### Zenith sky without the brown smudge (December 4, 2026)

The far-shore map's polar rows are a brown band (about RGB 101, 88, 60), and the zenith cap under the faded shore was drawn in that one colour: a flat brown disc around the Black Sun, 18° from overhead. The cap now maps a plain terrain patch (map u 0.22, v 0.69, below the v = 0.5 seam) flat across the zenith at the shore's scale.

- **Build:** `./gradlew compileJava`, no errors.
- **Offline preview** (the dome, fade and cap maths reproduced in Python, looking straight up with a 100° view): the old cap reproduces the reported brown disc; the new one shows continuous land around the sun for `far_shore`, `far_shore_bleached`, `far_shore_starry` and `far_shore_low`.
- **Not verified in a client.**

### Hot spring channels, leyline taper, trees at biome edges (December 4, 2026)

- **Hot spring channels.** Satellites were mostly rejected: aimed 8–14 blocks from the main pool's centre, they landed in or beside its water (55 of 98 rejections), or outside the write area (14). They now go 7–10 blocks past the main pool's shore, below its rim and inside the write area, tried lowest first, and 70% of springs get them (45% before). `validate_seed.py 12345 hot_springs 4 6000` (`run/validation/springs-sat3_12345_20261204T070311Z`): satellites 42 (9 before), channels 39 (8), main pools 81 (90), spring water 10,611 (10,275), geysers 6 (7–10 in earlier runs). No server errors (the first run logged unprimed-heightmap errors from the satellite search in a loaded level; fixed).
- **Leylines** 4,000-block cells (2,000 before). One influence per chunk, eased from 1 at a line's edge to 0 at 1,200 blocks, now drives the kept share (1 to 0.15), an extra placement in the inner half, the laced chance (1 to 0.05) and the larger-shape chance (influence²). Ring clearing 18 blocks (14). `validate_seed.py 12345 lush_forest 1 6000 --leylines` (`run/validation/leyline-taper2_*`): node at X 2880, Z 2862 (Forest).

| | Columns | Tree tops | Laced tree tops |
| --- | --- | --- | --- |
| On a line | 16,525 | 13,244 | 10,049 (75.9%) |
| Off the lines, within 96 blocks of the node | 20,339 | 14,907 | 10,959 (73.5%) |
| `leyline_far` point X 1810, Z 6637 (Windswept Hills, 3,918 blocks from a line), 128 × 128 | 16,384 | 290 | 9 (3.1%) |

  Tree blocks inside the node ring: 0 (8 with the 14-block clearing, from big crowns rooted just outside it); sun inlays outside the well: 0. No server errors.
- **Trees at biome edges.** In the vegetal step a tree is skipped where a log stands within 3 blocks of its origin (origin to 4 blocks up). Not yet checked in a client at a biome edge.
- **Unit tests:** `./gradlew test`, 5,523 tests, 0 failures.

### Rarer Overworld Maws, lower crossing start, Crustglass floor and cave landings (December 4, 2026)

- **Overworld Maws** 1 chunk in 23,040 (1,440 before; the compass still finds Maws at 1,440, 360 and 320). Agartha unchanged (1,600).
- **Maw crossing start** two blocks below the top of the return platform in both dimensions (`AgarthaCrossing.MAW_CROSSING_START`); it started at the fog band, three blocks above the top. Not checked in a client.
- **Overworld floor** (`validate_seed.py 12345 plains 0 2000 --crust`, `run/validation/crust_12345_20261204T071226Z`): 5 × 5 chunks around X 320, Z 320: all 6,400 floor-layer blocks Crustglass, 19,269 Crustglass and 0 bedrock in the bottom six layers.
- **Cave landings** (`AgarthaCrossing.findCave`, six spots per dimension): 11 of 12 found, each with no fluid around, out of the sky and 45–66 air blocks of 75 around the feet; Overworld at Y −58 to −33 (deepslate, clay, smooth basalt floors), Agartha at Y 5 to 33 (mud, amethyst, rooted dirt, Vael stone). One Agartha spot (X −1500, Z 2200) had no cave in reach and falls back to the nearest surface. Searches took 0–3 ms each. The full fall-through (hold, warm-up, transfer) was not run with a player. No server errors.
- **Unit tests:** `./gradlew test`, 5,523 tests, 0 failures.

### Agartha Maws as rare as the Overworld's, fog veils the sky (December 4, 2026)

- **Agartha Maws** 1 chunk in 23,040 (1,600 before; the compass still finds Maws at 1,600, 400 and 356). The hub Maw every crossing arrives at is unaffected.
- **Sky fog veil** (`SkyFogOcclusion`): a band from below the horizon to 6° above eye level, fading out by 24°; target opacity by biome fog distance — Mistwood (0.30), Understory, Azure Caverns, Dreaming Deep and Ominous Woods 1.0; Dreaming Expanse 0.96; Volcano 0.59; Ember Basin 0.53; Auroral Den and Frostspire Ranges 0.15; Hot Springs 0.07; Cloudbreak Highlands 0.02; others 0.
- **Build and tests:** `./gradlew compileJava` and `./gradlew test` (5,523 tests, 0 failures).
- **Dev client** (seed 12345, 25 blocks above the ground, looking level and 35° up): Mistwood (X −1312, Z −1472): the horizon fades into the fog while the far shore overhead stays clear. Volcano: a red band at the horizon fading out above it; at about 0.6 opacity the fogged terrain's silhouette shows against the band. Lush Forest: no veil. The Dreaming Expanse shot landed inside an island and shows nothing of the sky. The log shows 980 `setBlock in a far chunk` errors from `dreaming_expanse_islands`, which also appear in runs from December 2 (not from this change).

### Benchmark evidence benchmark_20261204T045342Z_34134

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 0.9044688830277029, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 24680, "run": 1, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17732.858948, "average_ms": 12.953147514974434, "max_ms": 74.955467, "p95_ms": 15.303217}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 5629.529714, "average_ms": 3.7012029677843525, "max_ms": 48.74075, "p95_ms": 5.69608}, {"name": "features", "calls": 1225, "successes": 1225, "failures": 0, "total_ms": 4435.975309, "average_ms": 3.6212043338775515, "max_ms": 54.928532, "p95_ms": 5.413946}]}, {"seed": 24680, "run": 2, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17192.541223, "average_ms": 12.558466926953981, "max_ms": 69.103103, "p95_ms": 14.152388}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4800.717543, "average_ms": 3.1562902978303744, "max_ms": 25.641485, "p95_ms": 5.413966}, {"name": "features", "calls": 1225, "successes": 1225, "failures": 0, "total_ms": 4417.986042, "average_ms": 3.606519217959184, "max_ms": 42.195747, "p95_ms": 5.376436}]}, {"seed": 24680, "run": 3, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 17390.072207, "average_ms": 12.702755447041637, "max_ms": 69.710014, "p95_ms": 14.251175}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4876.203814, "average_ms": 3.205919667324129, "max_ms": 53.168406, "p95_ms": 5.527372}, {"name": "features", "calls": 1225, "successes": 1225, "failures": 0, "total_ms": 4495.480513, "average_ms": 3.669780010612245, "max_ms": 60.719194, "p95_ms": 5.542119}]}]}

Commit: `6728124ab0064b32075fd5a844313719ef5fea57`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261204T045342Z_34134/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261204T045342Z_34134/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 41.5967 | 40.3507 | 50.6233 | 3.4681 |
| vanilla | measured_wall_ms | 26179.9475 | 21511.8332 | 26988.3967 | 1885.7361 |
| vanilla | average_chunk_ms | 24.0374 | 19.7513 | 24.7812 | 1.7315 |
| vanilla | p95_chunk_ms | 47.0824 | 37.2094 | 49.6450 | 4.4674 |
| vanilla | startup_wall_ms | 6293.0000 | 5784.0000 | 6702.0000 | 241.0293 |
| vanilla | warmup_wall_ms | 27739.0881 | 25486.7548 | 30942.4875 | 1587.8256 |
| vanilla | heap_peak_bytes | 3125913888.0000 | 3114027920.0000 | 3148417736.0000 | 11365248.0089 |
| vanilla | heap_retained_delta_bytes | 320721136.0000 | 287735680.0000 | 331711304.0000 | 18481731.9483 |
| agartha | chunks_per_second | 37.6229 | 36.4058 | 39.1151 | 0.9530 |
| agartha | measured_wall_ms | 28945.1058 | 27840.9199 | 29912.8530 | 725.0818 |
| agartha | average_chunk_ms | 26.5774 | 25.5635 | 27.4656 | 0.6657 |
| agartha | p95_chunk_ms | 47.0801 | 43.2968 | 49.6922 | 1.8925 |
| agartha | startup_wall_ms | 8339.0000 | 8167.0000 | 9379.0000 | 346.4768 |
| agartha | warmup_wall_ms | 29368.1852 | 29030.7862 | 29709.6534 | 234.7715 |
| agartha | heap_peak_bytes | 3734880432.0000 | 3716937608.0000 | 3767839848.0000 | 18132754.2333 |
| agartha | heap_retained_delta_bytes | 711287496.0000 | 702146072.0000 | 715615048.0000 | 4892924.1033 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 41.597 | 24.037 | 48.501 | 90.53/2.37 | 1:00.25 |
| agartha | 12345 | 1 | 1089 | 0 | 39.115 | 25.564 | 43.297 | 101.73/3.4 | 1:07.32 |
| vanilla | 12345 | 2 | 1089 | 0 | 40.351 | 24.781 | 47.828 | 92.82/2.46 | 1:03.01 |
| vanilla | 12345 | 3 | 1089 | 0 | 45.710 | 21.876 | 44.211 | 84.56/2.33 | 0:56.43 |
| vanilla | 24680 | 1 | 1089 | 0 | 47.611 | 21.002 | 38.562 | 88.17/2.09 | 0:58.97 |
| vanilla | 24680 | 2 | 1089 | 0 | 50.623 | 19.751 | 37.209 | 84.63/2.35 | 0:56.29 |
| vanilla | 24680 | 3 | 1089 | 0 | 45.801 | 21.831 | 39.888 | 92.81/2.49 | 1:02.07 |
| vanilla | 37015 | 1 | 1089 | 0 | 41.455 | 24.120 | 47.604 | 89.76/2.35 | 1:00.54 |
| vanilla | 37015 | 2 | 1089 | 0 | 41.125 | 24.314 | 47.082 | 90.59/2.21 | 1:00.27 |
| vanilla | 37015 | 3 | 1089 | 0 | 40.611 | 24.621 | 49.645 | 91.16/2.53 | 1:01.99 |
| agartha | 12345 | 2 | 1089 | 0 | 37.252 | 26.842 | 47.080 | 101.49/3.28 | 1:08.47 |
| agartha | 12345 | 3 | 1089 | 0 | 37.623 | 26.577 | 46.071 | 101.35/3.28 | 1:07.66 |
| agartha | 24680 | 1 | 1089 | 0 | 38.493 | 25.977 | 47.167 | 100.22/3.2 | 1:07.16 |
| agartha | 24680 | 2 | 1089 | 0 | 39.004 | 25.636 | 45.711 | 99.66/3.27 | 1:06.67 |
| agartha | 24680 | 3 | 1089 | 0 | 38.812 | 25.763 | 45.139 | 102.04/3.24 | 1:07.09 |
| agartha | 37015 | 1 | 1089 | 0 | 36.821 | 27.156 | 48.786 | 105.44/3.33 | 1:08.44 |
| agartha | 37015 | 2 | 1089 | 0 | 37.258 | 26.838 | 48.524 | 101.52/3.34 | 1:08.15 |
| agartha | 37015 | 3 | 1089 | 0 | 36.406 | 27.466 | 49.692 | 102.45/3.37 | 1:08.72 |

## Wild crops and Deepwheat growth (December 4, 2026)

`tools/validate_seed.py 12345 plains 0 2000 --deepwheat` (`DeepwheatValidation`): counts crops in 256 × 256 blocks of Verdant Canopy around X −320, Z 640 (11,270 columns, 82% under canopy), then grows test crops above the terrain with random ticks.

| Build | Wild Deepwheat | Wild Lanternfruit | Notes |
| --- | ---: | ---: | --- |
| Before (`deepwheat_12345_20261204T051857Z`) | 0 | 0 | Crops refused grass and moss, and their light check fails during world generation. |
| Grass and worldgen fix, single plants | 13 | 3 | Ground: moss 10, podzol 3. |
| Patches that may replace grass and ferns (`deepwheat_12345_20261204T052219Z`) | 32 | 6 | Ages 1–7 all present; ground: moss 27, podzol 5. |

- **Growth:** on moist farmland in full light, Deepwheat ripened after 39 random ticks (about 44 minutes at the default random tick speed) and dropped 1 Deepwheat and 3 seeds; on grass after 171 random ticks (about 3 hours), dropping 1 Deepwheat and 4 seeds. No server errors.

### Deeper hot springs, wide streams, springs joining springs (December 4, 2026)

Pools 2–4 deep (was 1–3) and basins 4–6 (was 3–5), still stepping one block per ring from the shore. `channel()` now joins any two bodies of water: a main pool and its satellite, or a main pool and another spring's pool already in the world (`neighbourPool`: standing hot-spring water at least two deep, within 26 blocks and 6 blocks of height; the higher spills into the lower). Half of all streams add a second column of water beside the path. Streams whose cells (±1) would leave the feature's write area are skipped.

- **Tests:** `./gradlew test`, 5,523 passed (`HotSpringShapeTest` with the new depths: neighbouring depths differ by at most one, and most springs reach full depth). `feature_order.py --check` clean.
- **Headless survey** (`validate_seed.py 12345 hot_springs 4 6000`, `run/validation/springs-wide_12345_20261204T073813Z`): main pools 69 (81 before: the deeper shell has to be terrain all the way down), satellites 37 (42), satellite streams 29 of 37 (39 of 42), main-to-main streams 43 of 67 attempts; 29 of the 72 streams two blocks wide; geysers 7. No server errors or warnings beyond vanilla command-ambiguity notices; no far-chunk writes.
- **Not verified in a client:** the look of the wide and main-to-main streams.


### Benchmark evidence benchmark_20261204T073845Z_161265

Incomplete run sets: `{"agartha": {"completed_runs": 2, "expected_runs": 15}}`. Historical aggregates are excluded when incomplete.

Performance gate: {"eligible": false, "passed": false, "sample_passed": false, "agartha_to_vanilla_median_throughput": 0.8120830356904168, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": []}

Commit: `6728124ab0064b32075fd5a844313719ef5fea57`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261204T073845Z_161265/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261204T073845Z_161265/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 43.8965 | 39.4801 | 48.7072 | 3.0392 |
| vanilla | measured_wall_ms | 24808.3712 | 22358.0699 | 27583.5383 | 1700.2777 |
| vanilla | average_chunk_ms | 22.7799 | 20.5297 | 25.3281 | 1.5614 |
| vanilla | p95_chunk_ms | 44.8940 | 37.9006 | 49.2073 | 3.7954 |
| vanilla | startup_wall_ms | 6062.0000 | 5775.0000 | 6657.0000 | 246.4531 |
| vanilla | warmup_wall_ms | 27844.9654 | 24298.5552 | 29754.7151 | 1754.0696 |
| vanilla | heap_peak_bytes | 3126666728.0000 | 3118181072.0000 | 3156091136.0000 | 14351322.9545 |
| vanilla | heap_retained_delta_bytes | 320882584.0000 | 287449048.0000 | 330956360.0000 | 18250949.5087 |
| agartha | chunks_per_second | 35.6476 | 35.6072 | 35.6879 | 0.0403 |
| agartha | measured_wall_ms | 30549.0964 | 30514.5258 | 30583.6670 | 34.5706 |
| agartha | average_chunk_ms | 28.0512 | 28.0193 | 28.0832 | 0.0319 |
| agartha | p95_chunk_ms | 46.9120 | 46.7766 | 47.0475 | 0.1355 |
| agartha | startup_wall_ms | 8159.0000 | 8084.0000 | 8234.0000 | 75.0000 |
| agartha | warmup_wall_ms | 30451.6879 | 30439.7490 | 30463.6269 | 11.9390 |
| agartha | heap_peak_bytes | 3874897672.0000 | 3869482504.0000 | 3880312840.0000 | 5415168.0000 |
| agartha | heap_retained_delta_bytes | 814959192.0000 | 814494624.0000 | 815423760.0000 | 464568.0000 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 41.140 | 24.306 | 47.286 | 92.29/2.44 | 1:01.54 |
| agartha | 12345 | 1 | 1089 | 0 | 35.688 | 28.019 | 47.047 | 104.37/3.8 | 1:10.25 |
| vanilla | 12345 | 2 | 1089 | 0 | 39.480 | 25.328 | 48.148 | 93.43/2.31 | 1:03.05 |
| vanilla | 12345 | 3 | 1089 | 0 | 40.829 | 24.491 | 46.701 | 91.62/2.44 | 1:01.87 |
| vanilla | 12345 | 4 | 1089 | 0 | 40.587 | 24.637 | 49.207 | 91.47/2.3 | 1:01.47 |
| vanilla | 12345 | 5 | 1089 | 0 | 40.830 | 24.491 | 47.091 | 91.63/2.25 | 1:01.22 |
| vanilla | 24680 | 1 | 1089 | 0 | 47.970 | 20.845 | 39.119 | 88.99/2.3 | 0:59.31 |
| vanilla | 24680 | 2 | 1089 | 0 | 48.707 | 20.530 | 37.901 | 87.05/2.17 | 0:58.08 |
| vanilla | 24680 | 3 | 1089 | 0 | 48.090 | 20.793 | 38.460 | 87.55/2.25 | 0:58.76 |
| vanilla | 24680 | 4 | 1089 | 0 | 48.434 | 20.646 | 38.464 | 87.87/2.41 | 0:59.08 |
| vanilla | 24680 | 5 | 1089 | 0 | 45.584 | 21.935 | 39.798 | 90.38/2.33 | 1:00.42 |
| vanilla | 37015 | 1 | 1089 | 0 | 45.022 | 22.208 | 44.886 | 83.27/2.35 | 0:55.05 |
| vanilla | 37015 | 2 | 1089 | 0 | 44.054 | 22.699 | 44.434 | 86.89/2.45 | 0:57.90 |
| vanilla | 37015 | 3 | 1089 | 0 | 43.641 | 22.913 | 45.013 | 84.76/2.27 | 0:57.00 |
| vanilla | 37015 | 4 | 1089 | 0 | 43.397 | 23.042 | 45.402 | 84.72/2.2 | 0:57.38 |
| vanilla | 37015 | 5 | 1089 | 0 | 43.896 | 22.780 | 44.894 | 85.08/2.27 | 0:57.06 |
| agartha | 12345 | 2 | 1089 | 0 | 35.607 | 28.083 | 46.777 | 107.27/3.75 | 1:10.40 |

### Five-repetition benchmark attempt (December 4, 2026)

`tools/benchmark_worldgen.sh --full --repetitions 5` (`run/validation/benchmark_20261204T073845Z_161265`) stopped after 15 vanilla runs and 2 Agartha runs. The runner's early stop compares the Agartha median so far (seed 12345 only, 35.65 chunks/s) with the vanilla median over all three seeds (43.90), giving 0.81, under the 0.85 gate. Against vanilla on the same seed (40.83 chunks/s) the ratio is 0.87, down from 0.90 on the earlier 0.1.3 build (39.12 chunks/s). The difference is almost all in the feature stage (+2.2 s per run), mainly `duskwood_growth` (Ominous Woods trees): 6,312 placements at 0.41 ms each, against 2,615 at 0.22 ms. The cause is the wider leyline taper (more trees kept, more of them in the larger form), not the leyline lookup, which is cached per chunk. Noise, the slowest stage, is unchanged (17.2 s per run). No result for the full suite; the published benchmark remains the earlier build's.

### Benchmark evidence benchmark_20261204T081216Z_179269

Incomplete run sets: `{"vanilla": {"completed_runs": 1, "expected_runs": 15}, "agartha": {"completed_runs": 1, "expected_runs": 15}}`. Historical aggregates are excluded when incomplete.

Performance gate: {"eligible": false, "passed": false, "sample_passed": false, "agartha_to_vanilla_median_throughput": 0.7968548161943753, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": [{"seed": 12345, "run": 1, "top_3_stages_or_features": [{"name": "noise", "calls": 1369, "successes": 1369, "failures": 0, "total_ms": 18684.277465, "average_ms": 13.648120865595324, "max_ms": 70.246235, "p95_ms": 16.98889}, {"name": "features", "calls": 1225, "successes": 1225, "failures": 0, "total_ms": 6714.353506, "average_ms": 5.481104902857143, "max_ms": 69.764021, "p95_ms": 9.813442}, {"name": "biomes", "calls": 1521, "successes": 1521, "failures": 0, "total_ms": 4966.620689, "average_ms": 3.2653653445101907, "max_ms": 45.366109, "p95_ms": 6.246136}]}]}

Commit: `6728124ab0064b32075fd5a844313719ef5fea57`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../run/validation/benchmark_20261204T081216Z_179269/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../run/validation/benchmark_20261204T081216Z_179269/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 41.4510 | 41.4510 | 41.4510 | 0.0000 |
| vanilla | measured_wall_ms | 26272.0038 | 26272.0038 | 26272.0038 | 0.0000 |
| vanilla | average_chunk_ms | 24.1240 | 24.1240 | 24.1240 | 0.0000 |
| vanilla | p95_chunk_ms | 45.9251 | 45.9251 | 45.9251 | 0.0000 |
| vanilla | startup_wall_ms | 6245.0000 | 6245.0000 | 6245.0000 | 0.0000 |
| vanilla | warmup_wall_ms | 27265.9034 | 27265.9034 | 27265.9034 | 0.0000 |
| vanilla | heap_peak_bytes | 3126065928.0000 | 3126065928.0000 | 3126065928.0000 | 0.0000 |
| vanilla | heap_retained_delta_bytes | 321135848.0000 | 321135848.0000 | 321135848.0000 | 0.0000 |
| agartha | chunks_per_second | 33.0304 | 33.0304 | 33.0304 | 0.0000 |
| agartha | measured_wall_ms | 32969.6241 | 32969.6241 | 32969.6241 | 0.0000 |
| agartha | average_chunk_ms | 30.2723 | 30.2723 | 30.2723 | 0.0000 |
| agartha | p95_chunk_ms | 50.3264 | 50.3264 | 50.3264 | 0.0000 |
| agartha | startup_wall_ms | 8103.0000 | 8103.0000 | 8103.0000 | 0.0000 |
| agartha | warmup_wall_ms | 30763.9893 | 30763.9893 | 30763.9893 | 0.0000 |
| agartha | heap_peak_bytes | 3878141360.0000 | 3878141360.0000 | 3878141360.0000 | 0.0000 |
| agartha | heap_retained_delta_bytes | 810369008.0000 | 810369008.0000 | 810369008.0000 | 0.0000 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 41.451 | 24.124 | 45.925 | 89.68/2.29 | 1:00.61 |
| agartha | 12345 | 1 | 1089 | 0 | 33.030 | 30.272 | 50.326 | 108.1/3.87 | 1:13.06 |

### Duskwood five-pass measurements (December 4, 2026)

The official runner stopped after its first matched pair on seed 12345 at 79.7% of vanilla. The remaining 28 samples used the runner's same server commands, workload, CPU affinity and fresh-world procedure. The [supplemental summary](../run/validation/benchmark_20261204T081216Z_179269/supplemental-summary.json) includes the original pair once and all 28 additional runs. Both the official preflight and the completed sample set fell below the 85% throughput threshold.

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| 12345 | 33.03 | 39.95 | 82.7% |
| 24680 | 39.25 | 47.39 | 82.8% |
| 37015 | 35.57 | 41.81 | 85.1% |
| All 15 runs per build | 35.57 | 42.24 | 84.2% |

All 30 runs completed 1,089 warmup and 1,089 measured chunks each, with zero failures. Agartha's highest stage p95 was 17.72 ms for noise, below the 20 ms limit. On seed 12345, median time per `duskwood_growth` call was 0.422 ms across five runs, versus 0.413 ms across the two runs before the foliage change. The profiler measures the whole feature, including both tree sizes. These timings show no measurable Duskwood speedup.

### Agartha-only five-pass worldgen comparison

All 15 Agartha runs completed on three seeds, five repetitions each. The 16,335 measured chunks and 16,335 warmup chunks completed with zero failures. The 85% throughput and 20 ms stage-p95 thresholds were both met against the prior vanilla baseline. The highest stage p95 was 15.23 ms (noise). The pooled median was 38.95 chunks/s against the recorded vanilla median of 42.24.

The comparison uses all 15 vanilla rows from `benchmark_20261204T081216Z_179269`. The two vanilla runs completed before switching to Agartha-only and the interrupted third vanilla run are excluded. The summary records the source of each row. This is a historical-baseline comparison. [Raw summary](../run/validation/benchmark_20261204T085021Z_205136/agartha-only-summary.json) · [Per-seed results and stage timings](Benchmark%20History.md#pre-alpha-013-worldgen-optimization)

The build passed 5,523 tests. All five router inputs resolved to the same noise names and scales as before, with zero vertical scale. A separate comparison checked the leyline chunk exclusion against full strength evaluation across 524,288 columns near nodes, segments and arbitrary terrain. Every excluded column had zero strength.

## Vril magic prototype, roadmap phase 4 (December 3, 2026)

- **Unit tests:** `SpellGrammarTest`, `VrilBalanceTest` and `GlyphDataTest` (`src/test/java/dev/agartha/vril/`) cover spell grammar, costs, cooldowns, balance formulas, corruption cap and stages, Ward reduction, the player-data network codec, and the shipped glyph and ritual data (decoding, binding, icons, lang, Java implementation, 6–8 glyphs, tiers 1–2 for both Paths). `./gradlew test`: 5,550 tests, 0 failures.
- **Headless boot** (`run/validation/phase4boot_12345_20261203T190132Z`, seed 12345, disposable world): the server loads the `agartha:glyph` and `agartha:ritual` datapack registries, the Wayshrine POI, the new blocks, entities, effects and loot tables, generates chunks and stops cleanly. The log has no Agartha errors or warnings; its only worldgen warning (`UniformHeight: Empty height range`) also appears in earlier runs.
- **Not yet verified:** glyph wheel, HUD, particles, sounds, Kindling, meditation and balance in a client. Record the in-game results here.

## Leyline Wayshrines — 2026-12-04

Headless check `AGARTHA_VALIDATE=shrines` (`dev.agartha.validation.ShrineValidation`): generates the 5×5 chunks around the shrine spot of each node in a 7×7 block of leyline cells (49 nodes) and looks for the Wayshrine three blocks east of the node with air above it.

| Build | Seed | Shrines present | Covered | Report |
| --- | --- | --- | --- | --- |
| Before the fix | 12345 | 45 / 49 (3 over water, 1 under laced Duskwood leaves) | 1 (water) | [result](../run/validation/shrines_baseline_12345_20261204T111432Z/result.json) |
| After | 12345 | 49 / 49 | 0 | [result](../run/validation/shrines_12345_20261204T111259Z/result.json) |
| After | 24680 | 49 / 49 | 0 | [result](../run/validation/shrines_24680_20261204T111559Z/result.json) |


## Content prototype structures — 2026-12-04

Headless check `tools/validate_seed.py <seed> shrines 2 --structures` (`dev.agartha.validation.StructureValidation`): from the hub Maw, finds the nearest Vael Wayshrine site and Abandoned Vael Outpost, generates the 5×5 chunks around each start and counts Wayshrines, offering bowls and unopened loot containers inside the structure's bounds; also places Elder Ilsa. The server log has no datapack, registry, advancement, loot table or structure errors; its only worldgen warning (`UniformHeight: Empty height range`) is the known one.

| Seed | Ilsa | Wayshrine site | Outpost | Report |
| --- | --- | --- | --- | --- |
| 12345 | (21, 123, 8), beside the hub Maw | 740 blocks from the hub; 1 shrine with its bowl, 1 cache | 3,183 blocks from the hub; 1 cache | [result](../run/validation/phase5_12345_20261204T194439Z/result.json) |

- The same run's shrine survey found 49 / 49 node Wayshrines but **2 covered** (glow lichen at 5559, 105, 13359; laced Duskwood leaves at 9344, 126, 9228), where the morning run found none. A rerun with the phase 5 structure sets removed ([result](../run/validation/shrines_nostruct_12345_20261204T195009Z/result.json)) gives the same two, so they don't come from the new structures. Still open.
- 740 blocks to the nearest Wayshrine site is a long first walk for chapter 3. Check more seeds, and tighten the set's spacing if it is typical.

## Guardian boss prototype — 2026-12-05

**Automated validation only; real-client survival, visual readability and live multiplayer acceptance remain pending.** Arenas and assets are placeholders. Run the [Guardian playtest](Guardian%20Alpha%20Snapshot%20Checklist.md) before closing Alpha milestone D.

- Java 25 `./gradlew build`: **passed**, 37 suites / 5,590 tests, zero failures or errors. Includes progress serialization/defaults, attunement penalty invariants, arena geometry/resource codecs, Water gaze/input behavior, Guardian phase gates and content/journal data.
- Dedicated-server `tools/validate_seed.py 12345 dreams 0 --skip-build --label guardian-final-validation`: **passed**. [Report](../../run/validation/guardian-final-validation_12345_20261205T084324Z/result.json), [server log](../../run/validation/guardian-final-validation_12345_20261205T084324Z/server.log).
- The real server loaded `agartha:agartha_astral_real` and the `/agartha boss guardian` command tree. All five arena build/intro/cleanup checks passed (19 / 19 / 83 / 198 / 27 ms respectively for Air / Mirror / Fire / Water / Guardian in this run).
- Supplementary server-side FakePlayer simulation passed normal Air failure with once-only penalties and safe return; debug failure without costs/progression; normal Mirror completion; two simultaneous isolated debug sessions with independent cleanup; and all chance/condition combinations with an ineligible fixture at configured chance zero. Fixtures override transfer/pose and call the manager's tick directly; these checks do **not** substitute for real networking, human traversal, sleep UI or live player isolation.
- Pending: full normal progression through all four trials and Guardian, real damage/defeat/victory reward flow, disconnect/restart acceptance, bed obstruction, equipment shortcuts, GUI scales and shader compatibility.

### Four-trial playtest refinements — 2026-12-05

- Java 25 `./gradlew build prepareWorldgenBenchmark`: **passed**, 38 suites / 5,594 tests, zero failures or errors. The 11 arena tests cover the extended Air route, conservative jump margins, collision-preserving visual phasing, strict Mirror gaze, continuous Fire ascent and near-lava descent threshold, Water effort/gaze/bounds and resource codecs. Additional checks cover expanded chunk envelopes and durable ticket ownership serialization.
- Dedicated-server `tools/validate_seed.py 12345 dreams 0 --skip-build --label guardian-playtest-refinement`: **passed**. [Report](../../run/validation/guardian-playtest-refinement_12345_20261205T174026Z/result.json), [server log](../../run/validation/guardian-playtest-refinement_12345_20261205T174026Z/server.log).
- All five arena build/intro/cleanup checks passed. Air's opening segment exists while its final segment remains unassembled; Fire's pass contains actual fire and its caldera throat is open above contained lava. Session simulation additionally confirms stale flight/gravity flags are cleared on return and pre-existing administrator-forced chunks survive cleanup.
- Client title-only HUD, camera lock/turn, player-skin reflection and translucent shadow, dense fog, heat/light effects and sound intensity **still require real-client playtesting**. Automated geometry checks do not prove human traversal or Water balance. Follow the updated [manual checklist](Guardian%20Alpha%20Snapshot%20Checklist.md).
- Air's gate physically retreats during the opening only; an approach-triggered perspective/chasing-gate illusion is not implemented.

### Four-trial playtest round two — 2026-12-05

- Java 25 `./gradlew build prepareWorldgenBenchmark`: **passed**, 38 suites / 5,605 tests, zero failures or errors. The 20 arena tests cover independent randomized Air phasing, wind progression, ordered Mirror crossings/choice/shadow windows, the longer narrow Fire route, particle thinning, Water depth/current/pocket rules and the final ascent predicate. Movement-fatigue bounds, expanded chunk envelopes and save defaults are also covered.
- Final dedicated-server `tools/validate_seed.py 12345 dreams 0 --skip-build --label guardian-trials-round2-final`: **passed**. [Report](../../run/validation/guardian-trials-round2-final_12345_20261205T185819Z/result.json), [server log](../../run/validation/guardian-trials-round2-final_12345_20261205T185819Z/server.log).
- Arena checks confirm a clear Fire intro spawn, adjacent left ocean/intact grassy right forest, open lava throat, sealed dry Water pockets and checkpoint-based Air assembly. Build/intro/clear timings were 19 / 57 / 602 / 2,957 / 11 ms for Air / Mirror / Fire / Water / Guardian respectively; these are synchronous smoke timings, not a live multiplayer performance acceptance result.
- Real-server FakePlayer checks pass all three Mirror sections without early completion, corrupted-choice and present-shadow failures, sprint suppression, fatigue cleanup, and dropped-stack recovery in every trial. Named items and a damaged sword preserve components through save/reload; a full inventory keeps the remainder saved and retries exactly once after space opens. Existing penalty, flight, ticket-ownership, session-isolation and toggle checks still pass.
- Item-component preservation is checked in the real-server harness: the FML unit-test environment has not bound item component defaults and cannot construct those fixtures safely. Empty recovery queues and old-save defaults remain covered by unit tests.
- **Real-client acceptance remains pending:** immediate black entry/loading-screen coverage, Mirror skin/shadow visibility and timing, wind direction/intensity, thick Fire readability, ordinary Water traversal and lateral-current balance. Use the updated [playtest checklist](Guardian%20Alpha%20Snapshot%20Checklist.md), including inventory-full and disconnect/restart cases. No visual or human traversal pass is claimed by this validation.

### Dream accept-rejection acknowledgement — 2026-12-05

- Java 25 `./gradlew build prepareWorldgenBenchmark`: **passed**, 38 suites / 5,606 tests, zero failures or errors. Explicit rejection replies cover missing sessions, stale offers and duplicate accepts; valid loading/running sessions remain intact and current-offer expiry is not reset.
- Dedicated-server `tools/validate_seed.py 12345 dreams 0 --skip-build --label guardian-accept-rejections`: **passed**. [Report](../../run/validation/guardian-accept-rejections_12345_20261205T190235Z/result.json), [server log](../../run/validation/guardian-accept-rejections_12345_20261205T190235Z/server.log). Added fixtures verify missing/stale/duplicate accepts preserve valid session state, changed eligibility closes the offer, and all prior trial/item-recovery checks still pass.
- Replies use the existing payloads. Stale tokens for an offered dream resend its canonical offer; otherwise send `closed`, followed by the canonical active state when a legitimate encounter is already loading/running/settling. Real-client loading-screen and blackout acceptance remains pending.

### Fire HUD atlas crash — 2026-12-05

- Client crash at 20:04:52 identified `DreamHud.fire` passing `minecraft:textures/atlas/blocks.png` to `AtlasManager.getAtlasOrThrow`. Corrected the lookup to `AtlasIds.BLOCKS` (`minecraft:blocks`); the sprite remains `block/fire_0`.
- Java 25 `./gradlew build`: **passed**, 39 suites / 5,607 tests, zero failures or errors. The new atlas-ID/source-contract regression test passed. Inspection of the rebuilt jar's bytecode confirms the Fire HUD uses `AtlasIds.BLOCKS` at the failing lookup.
- No live OpenGL render pass was exercised by these checks. Replace the installed development jar, restart the client and repeat the Fire HUD/resource-reload check in the [manual playtest](Guardian%20Alpha%20Snapshot%20Checklist.md).

### Trial and Guardian retest fixes — 2026-12-06

- Java 25 `./gradlew build prepareWorldgenBenchmark --offline`: **passed**. Regression tests cover contact-driven Air collapse, larger sealed Water spheres, Mirror depth and surface attachment, Guardian randomized dodge ranges in every phase, stronger currents and platform grace boundaries. Final `./gradlew assemble --offline`: **passed**, refreshing the mod and source jars after the server validator changes.
- Dedicated-server `tools/validate_seed.py 12345 dreams 0 --label trial-retest`: **passed**. [Report](../../run/validation/trial-retest_12345_20261206T055229Z/result.json), [server log](../../run/validation/trial-retest_12345_20261206T055229Z/server.log). All five arena build/intro/cleanup checks passed. Added checks cover hilly Agartha forest wood, the reduced Mirror dimensions, radius-four pocket seals and the expanded transparent Guardian floor.
- Session fixtures confirm untouched Air platforms remain visible, leaving pauses their contact timer, prolonged standing warns before actual collapse, and Water rejects sprinting. Existing Mirror progression, item recovery, penalty settlement, forced-chunk preservation and session-isolation checks pass. Updated stale smoke assertions to sample water outside the widened Fire route and use the configured pit length.
- Wall and ceiling Mirror copies remain surface-attached; only the three main mirrors use player distance. Real-client visibility, audio balance, human traversal and Guardian combat/platform balance remain **pending** in the [manual checklist](Guardian%20Alpha%20Snapshot%20Checklist.md). The server fixture does not establish a visual or live multiplayer pass.

### Trial traversal and Guardian playtest adjustments — 2026-12-06

- Java 25 `./gradlew build`: **passed** after the Air, Mirror, Water and Guardian tuning changes. Focused tests cover faster contact-based Air collapse, Air-only sprint restoration, Mirror reset delays and final-panel clipping, 64 randomized Water route seeds, current bounds, Guardian perimeter geometry and Guardian-only hunger drain.
- Dedicated-server `tools/validate_seed.py 12345 dreams 0 --label guardian-prototype-final`: **passed** with the installed macOS Java 25. [Report](../../run/validation/guardian-prototype-final_12345_20261206T083950Z/result.json), [server log](../../run/validation/guardian-prototype-final_12345_20261206T083950Z/server.log). All five arena build/intro/cleanup checks and session simulations passed; Water waylights were present, the portal aperture remained clear, and the Guardian perimeter was built.
- The headless check does not establish route readability, particle performance, floor-flame visibility, hunger/regen feel, or fall prevention in a live client. Those manual acceptance checks remain **pending** in the [Guardian playtest checklist](Guardian%20Alpha%20Snapshot%20Checklist.md).

### 1.1.0.0-alpha-p release checks — 2026-12-07

- Java 25 `./gradlew build --offline`: **passed**, 46 suites / 5,668 tests, zero failures or errors. New tests cover the return landing (never in the void after a mid-air debug start), the ramped Fire wall pace, the half-heart Guardian bonus, short-lived Guardian particles, the Astral sky and shader dream fog, and Mirror figure lighting and shadow tints under shader packs.
- Dedicated-server `tools/validate_seed.py 12345 dreams --skip-build --label release-1100`: **passed**. Water arena build/intro/clear 3,992 ms (1.0.3.3: about 4.4 s). [Report](../../run/validation/release-1100_12345_20261207T003908Z/result.json)
- Five-pass worldgen benchmark `benchmark_20261207T000659Z_290854`: **passed**, pooled ratio 1.031 over 15 runs per build, highest stage p95 14.39 ms. [Benchmark history](Benchmark%20History.md#alpha-1100-alpha-p)
- Shader-pack rendering (Astral sky, dream fog, Mirror lighting and shadows), the Fire wall pace, the faster Mirror walk and the return landing still need the in-game checks in the [Guardian Alpha snapshot checklist](Guardian%20Alpha%20Snapshot%20Checklist.md). Headless checks do not render.

### Benchmark evidence benchmark_20261207T000659Z_290854

Performance gate: {"eligible": true, "passed": true, "sample_passed": true, "agartha_to_vanilla_median_throughput": 1.0310118579414806, "minimum_ratio": 0.85, "maximum_stage_p95_ms": 20, "failing_runs": []}

Commit: `ff4441b6b758f07eced897973cc8c855ed184e16`; historical replay: `338ece330bbdbbd9202bbff1e98668afcce0af1a`.
Working tree status and exact source SHA-256 inventory: [environment.json](../../run/validation/benchmark_20261207T000659Z_290854/environment.json). Current work is an uncommitted development candidate.
Official Minecraft 26.1.2 server SHA-256: `cd47e7c38328f64768fd17af8fcd8b22496b40b63d4ffee81e71ae059fedcb42`.
NeoForge 26.1.2.129; Java: `openjdk version "25.0.5.1" 2026-11-17 LTS`.
JVM flags: `-Xms4G -Xmx4G -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.lang.invoke=ALL-UNNAMED --add-exports=jdk.naming.dns/com.sun.jndi.dns=java.naming`; CPU affinity: `[0, 1, 2, 3]`.
CPU/RAM/disk, complete JVM commands, versions and cache policy are in the environment and per-run evidence.
Warmup center (4096,4096); measured center (8192,4096); 33x33 chunks, sequential FULL completion.
Historical worldgen is untouched; the standalone agent measures it without the new profiler JSON extension.
Raw [summary.json](../../run/validation/benchmark_20261207T000659Z_290854/summary.json) and per-run server.log/time.txt/result.json remain gitignored.

| Build | Metric | Median | Minimum | Maximum | Population stddev |
| --- | --- | ---: | ---: | ---: | ---: |
| vanilla | chunks_per_second | 42.2734 | 38.6653 | 52.3096 | 3.7846 |
| vanilla | measured_wall_ms | 25760.8899 | 20818.3574 | 28164.8053 | 2061.7355 |
| vanilla | average_chunk_ms | 23.6542 | 19.1157 | 25.8609 | 1.8931 |
| vanilla | p95_chunk_ms | 46.8237 | 37.8574 | 50.9549 | 4.3403 |
| vanilla | startup_wall_ms | 6083.0000 | 5898.0000 | 6759.0000 | 261.4454 |
| vanilla | warmup_wall_ms | 27638.0794 | 25725.4079 | 30716.0269 | 1768.3853 |
| vanilla | heap_peak_bytes | 3125856504.0000 | 3098180200.0000 | 3153844720.0000 | 14902870.6255 |
| vanilla | heap_retained_delta_bytes | 320910952.0000 | 287491760.0000 | 331475016.0000 | 18440971.5554 |
| agartha | chunks_per_second | 43.5844 | 41.3131 | 47.5078 | 2.1456 |
| agartha | measured_wall_ms | 24986.0267 | 22922.5639 | 26359.6848 | 1177.4862 |
| agartha | average_chunk_ms | 22.9432 | 21.0484 | 24.2038 | 1.0810 |
| agartha | p95_chunk_ms | 38.9958 | 36.6313 | 40.1041 | 1.1999 |
| agartha | startup_wall_ms | 7848.0000 | 7746.0000 | 8736.0000 | 304.3977 |
| agartha | warmup_wall_ms | 26082.9408 | 24879.7930 | 26589.2362 | 553.9158 |
| agartha | heap_peak_bytes | 3779156336.0000 | 3770513360.0000 | 3801297312.0000 | 11232209.5164 |
| agartha | heap_retained_delta_bytes | 709807616.0000 | 685428040.0000 | 732100416.0000 | 17275189.0072 |

| Build | Seed | Run | Chunks | Failed | chunks/s | Average ms | p95 ms | CPU user/system s | Elapsed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| vanilla | 12345 | 1 | 1089 | 0 | 40.135 | 24.914 | 47.703 | 93.75/2.49 | 1:03.61 |
| agartha | 12345 | 1 | 1089 | 0 | 41.837 | 23.900 | 39.226 | 92.3/3.27 | 1:00.49 |
| vanilla | 12345 | 2 | 1089 | 0 | 40.152 | 24.904 | 47.193 | 91.49/2.35 | 1:01.53 |
| vanilla | 12345 | 3 | 1089 | 0 | 38.665 | 25.861 | 50.955 | 96.73/2.53 | 1:05.28 |
| vanilla | 12345 | 4 | 1089 | 0 | 41.798 | 23.922 | 49.609 | 88.05/2.55 | 0:59.17 |
| vanilla | 12345 | 5 | 1089 | 0 | 40.000 | 24.998 | 47.973 | 93.03/2.59 | 1:02.57 |
| vanilla | 24680 | 1 | 1089 | 0 | 46.984 | 21.282 | 38.733 | 89.82/2.57 | 1:01.13 |
| vanilla | 24680 | 2 | 1089 | 0 | 52.310 | 19.116 | 37.857 | 83.36/2.39 | 0:55.83 |
| vanilla | 24680 | 3 | 1089 | 0 | 48.399 | 20.660 | 39.270 | 88.14/2.28 | 0:58.83 |
| vanilla | 24680 | 4 | 1089 | 0 | 47.169 | 21.199 | 39.667 | 89.3/2.33 | 1:00.57 |
| vanilla | 24680 | 5 | 1089 | 0 | 47.651 | 20.984 | 38.910 | 87.53/2.21 | 0:59.11 |
| vanilla | 37015 | 1 | 1089 | 0 | 41.923 | 23.852 | 45.657 | 86.79/2.33 | 0:59.06 |
| vanilla | 37015 | 2 | 1089 | 0 | 42.515 | 23.520 | 46.824 | 86.33/2.33 | 0:58.72 |
| vanilla | 37015 | 3 | 1089 | 0 | 42.273 | 23.654 | 46.927 | 87.85/2.24 | 0:58.98 |
| vanilla | 37015 | 4 | 1089 | 0 | 41.642 | 24.013 | 48.059 | 86.93/2.3 | 0:58.95 |
| vanilla | 37015 | 5 | 1089 | 0 | 42.450 | 23.556 | 45.695 | 86.33/2.26 | 0:58.18 |
| agartha | 12345 | 2 | 1089 | 0 | 41.313 | 24.204 | 39.339 | 95.48/3.38 | 1:02.22 |
| agartha | 12345 | 3 | 1089 | 0 | 41.617 | 24.027 | 39.500 | 94.95/3.32 | 1:01.86 |
| agartha | 12345 | 4 | 1089 | 0 | 43.296 | 23.096 | 39.144 | 93.76/3.48 | 1:01.40 |
| agartha | 12345 | 5 | 1089 | 0 | 42.918 | 23.299 | 38.712 | 92.61/3.27 | 1:00.00 |
| agartha | 24680 | 1 | 1089 | 0 | 47.508 | 21.048 | 36.702 | 88.7/3.11 | 0:57.89 |
| agartha | 24680 | 2 | 1089 | 0 | 47.310 | 21.136 | 36.664 | 88.96/3.16 | 0:58.09 |
| agartha | 24680 | 3 | 1089 | 0 | 47.091 | 21.235 | 36.631 | 89.16/3.15 | 0:58.34 |
| agartha | 24680 | 4 | 1089 | 0 | 46.468 | 21.519 | 37.085 | 91.04/3.08 | 0:58.93 |
| agartha | 24680 | 5 | 1089 | 0 | 47.120 | 21.222 | 36.794 | 88.68/3.18 | 0:58.29 |
| agartha | 37015 | 1 | 1089 | 0 | 43.855 | 22.802 | 38.914 | 90.15/3.09 | 0:58.77 |
| agartha | 37015 | 2 | 1089 | 0 | 42.879 | 23.321 | 40.104 | 91.3/3.14 | 0:59.82 |
| agartha | 37015 | 3 | 1089 | 0 | 44.171 | 22.638 | 39.326 | 90.74/3.21 | 0:58.56 |
| agartha | 37015 | 4 | 1089 | 0 | 43.584 | 22.943 | 39.080 | 90.25/3.07 | 0:59.03 |
| agartha | 37015 | 5 | 1089 | 0 | 43.105 | 23.198 | 38.996 | 90.75/3.23 | 0:59.57 |
