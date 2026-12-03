# Agartha Implementation Mega Plan

## Handoff Brief

**Audience:** local Qwen implementation instance  
**Target:** NeoForge 26.1.2.129, Minecraft 26.1.2, Java 25  
**Primary outcome:** address the requested world-generation, foliage shader compatibility, and new tree-family work while preserving the repository's current in-progress changes.

This plan is derived from the current source and resources. Treat existing design notes as hypotheses, not truth. In particular, do not copy old sea-level, climate, terrain, or tree-density values from docs without checking the active files under `src/main` and the authoring tools under `tools`.

## Non-Negotiable Worktree Rules

The handoff starts from a heavily modified workspace: the initial inventory showed 3,545 untracked paths, 142 modified files, and 4 deleted docs. These belong to the user/current implementation and must not be reset, cleaned, regenerated over, or staged as part of this work. Make focused changes only. Do not restore deleted documents or rewrite unrelated generated resources.

Before running any generator, inspect its exact outputs and run it only against a disposable copy or with a new dry-run/check mode. `tools/generate_flora.py` currently rewrites models, blockstates, recipes, loot, tags, biome feature lists, lang, a manifest, and the chest atlas. `tools/generate_terrain.py` rewrites many density and noise JSONs. `tools/audit_resources.py` writes `docs/resource-audit.json`; `tools/update_biome_matrix.py` rewrites the biome matrix. Do not run these blindly against the working tree.

Keep the code and data aligned with the pinned 26.1.2 registries. New worlds are required for world-generation validation; existing chunks do not regenerate.

## Verified Current-State Notes

1. `tools/generate_flora.py` removes every `minecraft:trees_*` feature from biome decoration for each biome in its custom `trees` map. This is a strong, testable explanation for vanilla trees being absent in those biomes. Cold/spring biomes not in that map retain their existing vanilla entries. Confirm the affected biome list and generated state before changing it; do not assume one bug explains every no-tree report.
2. The current generator's custom tree map covers Spiritwood, Great Tree, Pale, Dreambloom, Duskwood, and Mire. `AgarthaFlora.java` and `AgarthaWorldgenFeatures.java` likewise register those six growth families plus existing laced sets, not the new family list.
3. `src/main/resources/wood_sets_new_all.json` describes sixteen additional families. The tree-family implementation doc describes the first eight in detail and a second batch of eight. `tools/generate_flora.py` reads only `wood_sets.json`; it does not yet consume `wood_sets_new_all.json`. Its existing pipeline cannot be safely rerun as-is to implement the new families.
4. A preliminary file count found 366 texture files matching the sixteen new family names. Do not treat the pack as complete based on the manifest alone. Compare each family against the full required inventory, including entity sheets, item textures, extra blocks, and emissive overlays. The first-batch doc's 278-PNG claim is not a verified count for the current working tree.
5. The custom biome source partitions ocean, coast, and inland selection at continentalness -0.42 and -0.32. `ocean_shelf` currently accepts temperature -0.55..0.44 while its biome feature list includes warm-ocean vegetation, warm seagrass, and sea pickles. `snowy_beach` occupies the neighboring coastal band and is cold. Narrow the shelf's cold eligibility; do not break the hard C partition to solve a temperature/feature mismatch.
6. The active terrain graph is generated primarily by `tools/generate_terrain.py`. The checked-in `cliff_overhang.json` contributes through `land_height`, but the current `land_height` multiplier is only 0.3. This is a likely reason that the y-aware feature has little visible effect. Preserve its 3D placement and ensure the eventual formula is represented by reproducible authoring source.
7. `hot_spring_pools` is placed at rarity 1/4. `geyser` is placed at rarity 1/32 and shares `HotSpringPoolFeature`'s strict entire-footprint preflight. The pool feature rejects a footprint if any sampled surface differs from the center by more than one block. The vent block has an explicit initial scheduled tick and a repeating eruption cycle, so first prove whether the failure is placement frequency/preflight or tick/render behavior.
8. The current Crystal Highlands `crystal_outcrop` placement is rarity 1/6. `CrystalOutcropFeature` rejects surfaces below Y=140 and creates a short calcite/amethyst spire with a cluster. It does not create broad ground-level amethyst deposits.
9. Ember Basin lists both `minecraft:small_basalt_columns` and `minecraft:large_basalt_columns`, in addition to its authored volcanic features. Remove or sharply reduce the large-column contribution in Ember Basin without automatically changing Volcano.
10. All five volcanic biome resources (Canyon, Ember Basin, Volcanic Beach, Volcanic Cliffs, and Volcano) already include the obsidian and crying-obsidian veins. Those configured features are `minecraft:ore` clusters, placed in step 1 at uniform Y=37..157 (obsidian size 3/count 4; crying obsidian size 4/count 1). They are not dedicated heightmap-anchored surface outcrops, which explains why surface exposure can be sparse even when underground veins generate.
11. Iris compatibility is not wholly absent. `IrisOreMaterialsMixin` calls `IrisFoliageMaterials.addAliases`; the latter maps Agartha leaves to oak-leaf material IDs and common bush/flower types to vanilla analogues. The mixin is optional and Iris is not a compile dependency. Verify which supported shaderpacks actually wave these material IDs, which flower classes are covered, and whether state-specific properties survive. Do not promise universal waving for arbitrary shaderpacks.
12. No `src/test` files were found in the initial check. Add focused automated checks where practical, and include fresh-seed/in-game acceptance tests; static JSON checks alone do not prove worldgen or shader behavior.

## Implementation Order

### Phase 0: Establish a Safe Baseline

1. Record the current worktree status and leave all existing edits/untracked files untouched. Do not use reset, clean, checkout, or broad formatting commands.
2. In a disposable copy, capture current resource audit results and the feature lists for representative affected biomes: `mistwood`, `lush_forest`, `verdant_canopy`, `snowy_beach`, `hot_springs`, `snowy_cliffs`, `jagged_peaks`, `crystal_highlands`, `ember_basin`, and `canyon`.
3. Capture current terrain profiles and biome widths from at least three new seeds before tuning. Record coordinates/seed and use repeatable cross-sections, not visual memory alone.
4. Establish which scripts own which files. Any numeric terrain adjustment must update the authoring source and the generated resource together. Any generated flora adjustment must update the generator and its checked-in output in a controlled way.
5. Run the existing baseline build only if the current worktree is buildable without overwriting user-authored files. Record pre-existing failures separately; do not fix unrelated failures under this plan.

### Phase 1: Restore a Deliberate Vanilla-Tree Background

**Primary files:** `tools/generate_flora.py`, affected biome resources under `src/main/resources/data/agartha/worldgen/biome/`, and any new configured/placed features required by the implementation.

1. Confirm the suspected path: in an isolated copy, run or trace the flora generator's tree section and show that its filter removes the vanilla tree passes from biomes assigned custom families. If the affected biome JSON still has valid vanilla trees but they fail in-game, investigate feature registration/order and placement separately before changing density.
2. Keep the biome-authored Agartha families. Add a low-frequency vanilla-tree background in forest biomes instead of stacking the full vanilla forest pass on top of custom trees. Start with approximately one vanilla placement attempt per chunk in mixed forests and one attempt every two chunks in sparse/cold/coastal biomes; tune from observed successful placements. Keep Vanilla trees a minority of visible canopy in bespoke biomes (initial acceptance target: under 30% of tree canopy area over surveyed 64x64-block patches).
3. Do not try to reference a placed feature as if it were a configured feature. Inspect the pinned 26.1.2 vanilla data to select configured tree features or implement a small deterministic selector that delegates to those configured features, then add a correctly ordered placed feature with an explicit low-rate modifier.
4. Preserve standard vanilla placements in biomes that currently retain them. Avoid blanket `minecraft:trees_*` deletion from the flora generator. Add an explicit per-biome policy (none, sparse vanilla, or normal vanilla) so future generator runs cannot silently erase the background trees.
5. Check step-9 decoration order, surface heightmap choice, biome filter, valid ground blocks, feature registry IDs, and adjacent-feature ordering. Ensure the new wrapper never places outside its target biome or across chunk boundaries.
6. After editing, regenerate only the exact affected biome resources in an isolated copy, compare them, and manually port the minimal diff. Do not invoke the full generator on this workspace.

**Acceptance:** in five fresh seeds, all targeted tree biomes show both their intended Agartha species and occasional vanilla forms. No target forest is treeless, vanilla does not dominate the canopy, and sparse or shore biomes do not become dense forests.

### Phase 2: Integrate All Sixteen New Tree Families

Treat the sixteen entries in `wood_sets_new_all.json` as the requested implementation scope. Use `docs/Agartha New Tree Families and Implementation List.md` for design intent, but verify all names and supplied assets against current source. Avoid adding boats/boat entities: the current project deliberately avoids fake or unsupported boat entities, and the tree doc makes boat registration optional.

#### Family-to-Biome Placement Matrix

| Family | Intended home biomes | Natural density/shape constraint |
| --- | --- | --- |
| Frostpine | Frost Heath, Snowy Beach, Snowy Cliffs, Frostspire Ranges, Auroral Den | Sparse in lowlands/beaches; small stands or ledge clumps in highlands; snowy leaf variant where supplied |
| Galewood | Windward Steppe | Scattered, lean consistently; tumbleweed as a separate sparse ground feature |
| Cinderthorn | Sunscorch Scrub, Canyon, Volcanic Cliffs, Ember Basin edges | Sparse; do not populate the center of Ember Basin; thorn extra remains rare and correctly emissive |
| Cloudcedar | Cloudbreak Highlands | Dense stands, but preserve visibility/paths; hanging mist moss is a separate canopy decorator |
| Brinewood | Reefstrand, Sunlit Shallows islands, Tropics Beach | Moderate in Reefstrand, rare on islands, sparse on beach; never plant underwater or on non-island water columns |
| Sinterwood | Hot Springs | Moderate, but keep pool footprints and sightlines clear |
| Azurecap | Azure Caverns | Cave-floor mushroom trees only; cap, stem, and shelf are not ordinary leaf blocks |
| Hollowwood | Understory | Sparse cave-floor trunks with root curtains; stalagwood stays a distinct floor feature |
| Moonbirch | Foggy Hills, Mistwood | Mixed stands at low-to-moderate density |
| Crimsonmaple | Woodland Edge, Lush Forest | Mixed stands, low density beside established Spiritwood |
| Goldenash | Windward Steppe edge, Woodland Edge | Scattered; do not turn open steppe into woodland |
| Cragpine | Cliffs, Stony Shore, Snowy Cliffs | Sparse and terrain-aware; place on stable ledges, never over water/void |
| Bloomwillow | Lush Forest, Sadistic Swamp Hills | Moderate mixed stands; avoid filling already wet/low sightlines |
| Glassroot | Volcanic Beach, Volcano slopes | Rare; respect the volcanic shoreline and avoid lava/water columns |
| Dreamcap | Dreaming Deep | Cave-floor mushroom trees only; emissive cap/shelf; reuse validated Azurecap geometry where possible |
| Bonewood | Ominous Woods, Canyon | Sparse; keep Duskwood dominant in Ominous Woods |

#### Registry, Assets, and Generator Work

1. Audit every new family's supplied texture inventory before registration. For each family, account for log side/top, stripped side/top, planks, leaves/cap/roots, sapling and pot, door/trapdoor, ladder, bookshelf, barrel parts, chest/sign entity sheets, and item icons as specified by its design. Validate extras and all `_e` overlays separately. Missing inputs must be reported, not silently mapped to unrelated textures.
2. Extend the flora authoring pipeline to consume the new-family manifest without reprocessing or overwriting the existing `wood_sets.json` families. Prefer an explicit manifest argument and `--dry-run`/`--check` output; the default run must remain deterministic and idempotent. Validate that the consolidated manifest does not duplicate IDs from the existing manifest.
3. Register blocks, block items, wood types, signs, chests, saplings/pots, light levels, and extras in the established registry pattern. Update block-entity allowed-block registration for new barrels/chests/signs as applicable. Preserve single-chest behavior and do not invent unsupported entity furniture.
4. Treat Azurecap and Dreamcap as giant mushroom systems, not ordinary leaf canopies. Treat Hollowwood roots and Azurecap/Dreamcap shelves as their correct block/plant types. Implement safe placement and support/survival rules for extras. Keep Frostpine's snowy leaves as a deliberate variant rather than silently recoloring all leaves.
5. Add configured and placed feature chains, plus sapling growth paths, for all sixteen. Reuse vanilla configured tree templates for conventional forms where possible; use a small number of focused custom features for leaned trunks, hanging/root decorators, or mushroom geometry where JSON cannot express the requested shape. Do not create one Java class per species without need.
6. Register the growth feature types in `AgarthaWorldgenFeatures` and ensure `AgarthaFlora.sapling()` points each sapling to a configured feature that exists. Keep natural biome restrictions in placed-feature placement or feature preflight; planted saplings must still grow outside their home biome where vanilla behavior would permit it.
7. Add family blocks to correct vanilla and Agartha tags: logs/logs_that_burn, leaves or mushroom-block tags, saplings, planks, wooden parts, mineable tags, flammable/fuel tags, and flower/plant tags. Avoid claiming mushroom caps are leaves. Add recipes, language entries, loot tables, Fortune/decay behavior, sapling drops, and stick drops for leaves.
8. Reconcile all per-family biome placements with the matrix above and the existing user feature lists. Use low initial frequencies so the existing biome vegetation remains legible. Keep Sinterwood and geyser/spring feature footprints from overlapping destructively.
9. Add emissive model layers and validated light levels for Cinderthorn, Azurecap, Glassroot, and Dreamcap. Ensure base textures remain visible and emissive overlays are only attached to intended model faces. Do not add light to every block of a glowing tree if only a subset is meant to glow.
10. Extend the static audit to validate the supplemental manifest, all resource references, configured/placed-feature chains, tree-grower targets, biome home IDs, tags, and mandatory textures. The audit must be able to run in check-only mode without rewriting docs or resources.

**Acceptance:** all sixteen families load without missing models/textures/loot/recipe/registry IDs; each sapling grows; each natural feature appears only in its declared home biomes and matches its density/shape notes; extras survive/release drops correctly; all emissive variants pass night testing. Test all home biomes across fresh seeds, not merely one specimen per tree.

### Phase 3: Make Foliage and Flowers Shader-Wave Compatible

**Primary files:** `src/main/java/dev/agartha/client/compat/IrisFoliageMaterials.java`, `src/main/java/dev/agartha/mixin/client/IrisOreMaterialsMixin.java`, `src/main/resources/agartha.mixins.json`, block tags, and the new-family block definitions.

1. Keep the existing optional Iris mixin and its explicit shader-pack mapping precedence. Verify the pinned Iris version and method signature; the hook must remain optional when Iris is absent.
2. Build an inventory of every Agartha foliage/flower class: `LeavesBlock`, `DoublePlantBlock`, `FlowerBedBlock`, `BushBlock`, vines, saplings, and custom hanging plants. Map only appropriate classes to vanilla materials that the tested shaderpack actually waves. Include new families and special foliage without mapping mushrooms or stationary blocks to leaves.
3. Preserve matching block-state properties when deriving analogues. Confirm the alias code handles every valid state and that shader-pack-provided Agartha IDs remain higher priority than aliases.
4. Add or correct standard block tags used by shaderpacks and vanilla plant behavior (`minecraft:leaves`, flower/small-flower/tall-flower, sapling, and relevant plant tags). Do not edit or ship third-party shaderpack files. Document the limitation that shaderpacks control which material IDs wave; the mod can expose compatible aliases but cannot force every pack to animate every custom block.
5. Validate in the supported Iris + Sodium runtime with at least one known foliage-waving pack and one pack with no waving rule. Confirm leaves and flowers move in the first pack, remain stable in the second, and block lighting/emissive layers are unaffected. Also test with Iris absent to prove vanilla rendering and startup are unaffected.

**Acceptance:** all intended Agartha leaves and flowers are classified as waving-compatible by the named tested pack; no mixin crash without Iris; explicit shaderpack Agartha mappings win; no visible model/material regressions.

### Phase 4: Biome Size and Ocean Shelf Adjacency

**Primary files:** `src/main/resources/data/agartha/dimension/agartha.json`, relevant `worldgen/noise/*.json`, and `tools/generate_terrain.py` for authored noise values.

1. Separate two controls: climate-range width in `dimension/agartha.json` changes eligibility/coverage, while noise `firstOctave` changes spatial scale. Tune them in separate commits or clearly separated diffs.
2. For the general request that biomes be less wide, first make a modest spatial-frequency change to the horizontal climate fields. A +1 `firstOctave` step is the initial experiment for the relevant temperature/vegetation fields; do not change the vertical depth field or terrain height amplitudes. Change erosion/ridge noise scale only if measurements show those classes are also too broad. Update the generator source and corresponding noise JSON together.
3. Keep the three erosion/verticality classes and all existing vertical relief amplitudes unchanged during the biome-size pass. A biome width change must not flatten mountains, change the 384-block build range, or move sea level.
4. Narrow Hot Springs independently from the global scale pass. Its current entries span T -0.6..-0.18, H 0.4..1, C -0.2..0.7, W -0.45..0.5, with separate medium- and low-erosion rows. Preserve both erosion rows and start by contracting the broad T/H/C/W extents by roughly 15-20% around their current centers. Survey three to five seeds and adjust one axis at a time so the biome remains easy to find and still has room for pools/trees.
5. Fix the cold shelf overlap. Keep the C partition unchanged. Narrow the first `ocean_shelf` temperature row upward from its current -0.55 minimum (initial candidate: about -0.1) so cold ocean columns select `icy_seas`, not a warm-vegetation shelf. Keep the separate 0.44..0.68 dry/wet shelf and reef climate rows consistent. Confirm coral/warm-ocean features only occur in the intended warm temperature bands.
6. Check beach/shelf adjacency at the partition boundary using cold and warm columns. A cold `icy_seas` to `snowy_beach` transition is expected; a warm/coral `ocean_shelf` immediately against cold `snowy_beach` is not. Do not widen the coast band or change -0.42/-0.32 without updating the biome source partition, all climate points, coast density graph, and validators.
7. Compare contiguous region widths and biome coverage across the same seeds before/after. Aim for a modest 15-25% reduction in oversized horizontal regions, not fragmented one-chunk ribbons. The metric is a sampled outcome, not a guaranteed percentage from a climate range.

**Acceptance:** Hot Springs remains common enough to find but its contiguous footprint is visibly smaller; horizontal biomes are less expansive without reduced mountain height; cold shelves resolve to icy/cold biomes; the warm shelf retains coral/vegetation only where intended; no ocean/coast/inland partition regression.

### Phase 5: Cliff Overhangs and Snowy Cliff Verticality

**Primary files:** `tools/generate_terrain.py`, `worldgen/density_function/cliff_overhang.json`, `land_height.json`, `land_surface.json`, `coastal_cliff_weight.json`, and the corresponding noise resources.

1. Confirm that `land_height` feeds the active `final_density` route and that `cliff_overhang` is not a dead alias. Keep the y-aware term outside any 2D column cache.
2. Increase the undercut/overhang contribution from the current 0.3 multiplier using measured cross-sections. Start with a 2-3x amplitude experiment, not an unbounded multiplier. Shape it as alternating ledges/undercuts using `cliff_detail` and `terrain_detail`, gated by the coastal cliff mask and high-relief erosion. Keep terrain continuous at both C endpoints.
3. Ensure the mask reaches the full `snowy_cliffs` climate cell (C -0.42..-0.32, E -1..-0.35) and the temperate cliff cell. Snow biome selection must not produce a broad flat table. Maintain high cliff faces and ledges rather than converting every coastal column into a spike.
4. Keep bathymetry, Y=105 sea level, bank continuity, and inland mountain relief unchanged in this pass. Add a quick static or scripted profile check for density values at cliff-top, face, undercut, and seabed positions if existing utilities can sample them.
5. Put the final numerical formula in the terrain authoring script. Re-run only the terrain generator in a disposable copy, review the exact output diff, and port only its intended files.

**Acceptance:** cross-sections of snowy and temperate cliffs contain visible overhangs/ledges and at least one substantial vertical face, not only horizontal terraces; no unsupported floating blocks, exposed aquifer leaks, severe coast discontinuity, or changed ocean floor.

### Phase 6: Jagged Peaks and Canyon Verticality

**Primary files:** `tools/generate_terrain.py`, `worldgen/noise/mountain_peaks.json`, highland density functions, and only if needed a new authored canyon noise/density function.

1. Jagged Peaks use the same broad highland envelope as other highlands. Make the peak profile sharper rather than simply raising every highland. Increase high-frequency peak contribution and local ridge contrast in small steps; the current mountain peak noise is octave -7 with amplitudes [1, 0.5, 0.15], and the current highland lift is a broad shoulder plus ridge and peak terms. Preserve saddles and foothills.
2. Use several profile transects through Jagged Peaks. The desired silhouette is a quick shoulder-to-summit rise, narrow/sharp summits, and deep adjacent saddles. Keep developed highlands near the existing overall target band (about Y=160-220 with occasional peaks near Y=260) unless measurements justify a bounded adjustment.
3. Canyon needs a larger floor-to-rim elevation delta, not just a uniform elevation shift. Add a hot/dry/high-relief masked contribution using the active climate/noise fields or a dedicated canyon noise. Keep it local to canyon-like cells so adjacent biomes and global mountains are not raised. Begin with a measured 20% increase in canyon local relief; cap maxima and retain traversable transitions.
4. Update generator source and JSON together. Avoid altering the continentalness cutoffs or coastal cliffs while addressing inland canyon relief.

**Acceptance:** Jagged Peaks show clearly sharper and more abrupt peaks across several seeds; Canyon transects show a larger floor-to-rim delta than baseline while neighboring terrain profiles stay within baseline variation; no build-height clipping or excessive isolated needle spikes.

### Phase 7: Crystal Highlands Surface Amethyst and Ember Basin Basalt

**Crystal Highlands files:** `CrystalOutcropFeature.java`, registered feature list, configured/placed feature JSON, and `crystal_highlands.json`.

1. Keep the existing tall outcrop as a rare landmark. Add a distinct ground-level deposit feature rather than lowering the outcrop's Y>=140 guard and turning every old spire into a ground patch.
2. Make deposits chunk-local and surface-aware. Use a small cluster of exposed/partially embedded amethyst blocks among calcite/host stone on stable Crystal Highlands ground; reject water, air gaps, block entities, and non-target biome positions. Limit footprint and avoid replacing broad terrain columns.
3. Add a separate placed feature in the correct surface decoration step with a count/rate higher than the landmark spires but still sparse. Avoid a feature-order cycle with existing shared features.

**Ember Basin files:** `ember_basin.json`, and a custom low-rate placement only if the vanilla placed feature cannot be tuned safely.

1. Remove `minecraft:large_basalt_columns` from Ember Basin first. Retain `minecraft:small_basalt_columns` only if a fresh-seed survey shows they remain appropriate; otherwise replace them with a lower-frequency placement backed by valid 26.1.2 configured features.
2. Leave Volcano's basalt profile unchanged unless a separate test proves it also needs adjustment. Do not reduce all basalt features globally.

**Volcanic surface obsidian files:** the five volcanic biome JSONs listed in the current-state notes, plus new configured/placed features and a focused feature registration only if a data-driven surface placement cannot reliably guarantee exposure.

1. Keep the existing step-1 underground veins. Add a separate, surface-specific outcrop path in the surface-decoration step, anchored from `WORLD_SURFACE_WG` and restricted to Canyon, Ember Basin, Volcanic Beach, Volcanic Cliffs, and Volcano.
2. Prefer small patches that replace only exposed volcanic host blocks (blackstone, basalt/smooth basalt, and appropriate red/orange terracotta). The result must remain visibly connected to natural ground; do not place unsupported blocks in air, cover lava/water, or create a solid surface blanket. Keep the custom feature chunk-local and preflight its full footprint before writing.
3. Make ordinary obsidian more common than crying obsidian. Initial tuning target: one or two small obsidian patches per volcanic chunk, with crying-obsidian patches roughly one per 8-16 chunks. Measure actual exposed block counts and tune from fresh-seed samples; these are starting rates, not guaranteed final density.
4. Preserve biome feature ordering and avoid global feature changes. If a data-driven `minecraft:ore` feature placed at the heightmap does not yield repeatable exposed blocks, use a small dedicated surface feature rather than increasing the existing Y=37..157 underground counts and hoping more veins reach the surface.

**Acceptance:** Crystal Highlands has frequent but small ground amethyst/calcite deposits in addition to occasional tall outcrops; Ember Basin no longer has dominant large basalt columns but remains visibly volcanic; Volcano is unchanged.
**Volcanic obsidian acceptance:** all five volcanic biomes show naturally embedded surface obsidian patches, crying obsidian remains a rarer accent, existing underground veins still generate, and no patch creates floating blocks, exposed fluid leaks, or large artificial plates.

### Phase 8: Hot Spring Pools and Working Geysers

**Primary files:** `HotSpringPoolFeature.java`, `GeyserFeature.java`, `GeyserVentBlock.java`, `placed_feature/hot_spring_pools.json`, `placed_feature/geyser.json`, and `hot_springs.json`.

1. Reproduce in a fresh seed and capture whether natural placement fails before `finishPool`, or whether a generated vent fails to tick. Add temporary diagnostic logging or a test-only forced placement in a disposable run; do not leave noisy logging in production.
2. Improve natural sample frequency: move geyser rarity from 1/32 toward 1/8 as an initial experiment, then measure successful placements. The shared footprint preflight is likely a larger limiter than the tick cycle.
3. Relax the one-block surface-height equality only as far as the pool shell can safely accommodate (initially test a two-block range), or adapt the footprint to local surface height. Keep the full preflight-before-write invariant, avoid partial pools, and retain fluid/block-entity checks.
4. Ensure a vent is placed at the pool floor after the shell/water writes, its initial server tick is reliably scheduled when generated, and it re-schedules in loaded chunks. Verify water depth and air clearance match the geyser block's eruption checks. Confirm chunk postprocessing does not erase the vent or its tick.
5. Keep hot spring pools visually subordinate to the biome. The oversized-biome correction is in Phase 4; separately reduce only the large basin chance/radius if playtests show pools themselves, rather than the biome region, are too large.

**Acceptance:** a forced test vent erupts, stops, and repeats on the server with correct particles/sound and no fluid column leaks; a fresh-world sample of at least 64 eligible hot-spring chunks produces natural geysers consistently; rejected placements leave zero partial edits; ordinary pools remain sealed and reasonably sized.

### Phase 9: Unified Validation and Handoff

1. Build on Java 25: `./gradlew build`. Resolve only failures introduced by this work; report baseline errors separately.
2. Validate every changed JSON and all resource references. Update `tools/audit_resources.py` to check supplemental tree manifests and support a no-write check mode before running it on the main worktree.
3. Validate datagen only after confirming its output scope. If `./gradlew runData` is required, run it in an isolated copy or review/port the exact generated diff; do not overwrite unrelated user changes.
4. Start a fresh development client/world and test fixed seeds. Use `/agartha find <biome>` to reach each named biome, then survey fresh chunks. Test five seeds for broad biome/terrain changes and at least three seeds per individual tree family when practical.
5. Keep a test record containing seed, coordinates, biome ID, expected/observed feature, tree counts, height profiles, geyser state, and shaderpack/version. Capture representative screenshots or profile notes for cliffs, peaks, canyon, hot springs, Crystal Highlands, and Ember Basin.
6. Test renderer combinations: vanilla renderer, Iris + Sodium with the chosen waving shaderpack, Iris with a non-waving pack, and no Iris. Verify client startup and resource reload.
7. Update only the directly relevant docs after source behavior is stable. Do not restore or regenerate any deleted or modified docs outside this work. Keep `mega_plan.md` as the handoff contract and report deviations against it.

## Cross-Cutting Acceptance Checklist

- [ ] Existing user changes remain intact; no broad generator output or cleanup was applied.
- [ ] Vanilla trees appear as a minority background in custom-tree biomes and remain present in native vanilla-tree biomes.
- [ ] All sixteen new families have complete validated content, growth, tags, loot, recipes, and biome wiring.
- [ ] Iris aliases cover intended Agartha leaves/flowers and work only as far as the tested shaderpack's material rules allow.
- [ ] Ocean shelf warm/coral vegetation no longer wins in cold shelf temperatures beside Snowy Beach.
- [ ] Horizontal biome scale is modestly reduced without reducing vertical terrain height or changing build range/sea level.
- [ ] Cliffs and Snowy Cliffs have real vertical faces and visible overhangs.
- [ ] Jagged Peaks are sharply peaked; Canyon has a measurable larger local floor-to-rim delta.
- [ ] Crystal Highlands has ground-level amethyst deposits in addition to rare spires.
- [ ] Ember Basin large basalt columns are removed/reduced without changing Volcano unintentionally.
- [ ] Surface obsidian is visibly more common across the five volcanic biomes; crying obsidian remains distinctly rarer and the underground veins are retained.
- [ ] Hot spring geysers both generate and visibly tick; spring pools remain sealed.
- [ ] Build and resource checks pass, and all in-game conclusions use newly generated chunks.
