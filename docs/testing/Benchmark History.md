# Agartha Benchmark History

This file records full headless world-generation benchmarks for Agartha releases and development builds.

## How to read it

- **Throughput** is chunks per second generated to full status, over a 33×33-chunk measured region (1089 chunks) after an identical warmup region. Every run uses a new JVM and a new world.
- **Ratio** is the median Agartha throughput divided by the median vanilla Minecraft throughput, measured in the same suite on the same machine.
- **Current gate:** a release passes when the ratio is at least 0.85 and every Agartha generation stage stays at or below 20 ms at the 95th percentile. The December 2 runs used a minimum ratio of 0.75.
- **Suite:** the standard seeds are 12345, 24680 and 37015. Larger suites list their additional seeds below. The results table lists the repetition count for each build.
- **Scope:** the results cover server-side world generation on the test machine only. They do not measure client FPS, rendering, memory over long play sessions, or performance on other hardware.

## Test machine

Linux, AMD Ryzen 5 7600X, Java 25.0.5.1 (Temurin), NeoForge 26.1.2.129, Minecraft 26.1.2. 4 GiB heap, four active processors.

## 1.21.1 port benchmark

The `1.21.1-port` benchmarks use Minecraft 1.21.1, NeoForge 21.1.268 and Java 21 on the same Ryzen 5 7600X system, with a 4 GiB heap and four active processors. Both snapshots used three seeds and three repetitions per build. The 2.0.7.3-beta-s suite reused the nine vanilla baselines from `benchmark_20261210T140148Z_89823`. The 2.0.7.5-beta-s suite measured both builds from fresh worlds.

| Version | Date | Runs per build | Vanilla chunks/s | Agartha chunks/s | Ratio | Agartha p95 chunk ms | Agartha heap peak | Gate | Changes since the previous benchmark |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| 2.1.0.0-beta-s (Minecraft 1.21.1) | 2026-12-16 | 15 (3 seeds × 5) | 38.58 | 39.68 | 1.029 | 43.13 | 3.95 GB | Passed | Release build: the 2.1.0.0 content brought over to 1.21.1. Per-seed ratios: 12345 1.017, 24680 1.063, 37015 0.993. Evidence: `run/validation/benchmark_20261216T012525Z_152080/summary.json`. |
| 2.0.7.5-beta-s (Minecraft 1.21.1) | 2026-12-11 | 9 (3 seeds × 3) | 38.13 | 34.96 | 0.917 | 47.13 | 3.93 GB | Passed | Rare wild Hollowed and the Agartha monster cap. Evidence: `run/validation/benchmark_20261211T135706Z_281313/summary.json`. |
| 2.0.7.3-beta-s (Minecraft 1.21.1) | 2026-12-10 | 9 (3 seeds × 3; vanilla reused) | 35.07 | 34.82 | 0.993 | 47.36 | 3.93 GB | Passed | Fresh Agartha samples for the 1.21.1 snapshot. Evidence: `run/validation/benchmark_agartha_only_20261210T141836Z_100612/summary.json`. |

## Results

| Version | Date | Runs per build | Vanilla chunks/s | Agartha chunks/s | Ratio | Agartha p95 chunk ms | Agartha heap peak | Gate | Changes since the previous benchmark |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| 2.1.0.0-beta-s (Minecraft 26.1.2) | 2026-12-16 | 15 (3 seeds × 5) | 44.48 | 48.75 | 1.096 | 35.36 | 3.86 GB | Passed | Release build. Standard three seeds, so the ratio is not directly comparable with the five-seed development run. Per-seed ratios: 12345 1.000, 24680 1.109, 37015 1.096. Evidence: `run/validation/benchmark_20261216T005654Z_132518/summary.json`. |
| 2.1.0.0-beta-s development (Minecraft 26.1.2) | 2026-12-15 | 25 (5 seeds × 5) | 43.94 | 49.52 | 1.127 | 36.02 | 3.87 GB | Passed | Terrain masks skip unused mountain and headland samples. Reused climate, cliff, river and highland calculations. [Seed results](#terrain-optimization-on-five-seeds) |
| 2.1.0.0-beta-s before terrain optimization | 2026-12-15 | 6 (3 seeds × 2) | 43.71 | 47.10 | 1.078 | 37.76 | 3.87 GB | Passed | Quick baseline on the standard seeds with the working tree's unreleased changes. |
| 2.0.8.1 plus unreleased changes (Minecraft 26.1.2) | 2026-12-14 | 15 (3 seeds × 5) | 45.23 | 43.43 | 0.960 | 38.42 | 3.86 GB | Passed | Sunken Sanctuary, Heart of the Sun, grounded Vael site placement and the Dreaming Deep tunnels from 2.0.8.0. A first run failed its preflight at 0.844: the tunnels raised the noise stage on seed 12345 from 14.4 s to 17.2 s. Tunnel sheet A now uses one octave, sheet B two, and the regional noise is skipped wherever sheet A rules a tunnel out (noise stage 15.2 s). Per-seed ratios: 12345 0.948, 24680 0.976, 37015 0.973. Evidence: `run/validation/benchmark_20261214T012925Z_69894/summary.json`. |
| 2.0.7.5-beta-s (Minecraft 26.1.2) | 2026-12-11 | 9 (3 seeds × 3) | 44.90 | 42.08 | 0.937 | 38.78 | 3.85 GB | Passed | Rare wild Hollowed and the Agartha monster cap. Evidence: `run/validation/benchmark_20261211T141938Z_293881/summary.json`. |
| 2.0.7.3-beta-s (Minecraft 26.1.2) | 2026-12-10 | 9 (3 seeds × 3) | 42.54 | 39.67 | 0.932 | 41.88 | 3.87 GB | Passed | Right-click HUD icon alignment and Wayfarer lesson spell bindings. Evidence: `run/validation/benchmark_20261210T132119Z_68099/summary.json`. |
| Pre-release | 2026-12-02 | 9 (3 seeds × 3) | 44.73 | 43.09 | 0.963 | 40.4 | 3.45 GB | Passed | First full benchmark. Before it, Agartha generated at about 20.7 chunks/s (0.45× vanilla). Cave-noise work is now skipped where terrain height rules caves out, and the cave checks are fused into a single density function that samples terrain height once. Terrain output is bit-identical. |
| Pre-Alpha 0.1.0 Development build | 2026-12-02 | 15 (3 seeds × 5) | 44.80 | 39.04 | 0.871 | 45.6 | 3.71 GB | Passed | New tree families and flora. Coastal cliffs rebuilt with sheer faces, overhangs and headlands. Pointed volcanoes with crater lakes and lava flows. More rugged highlands, Jagged Peaks spires and a stepped canyon. Denser forests with vanilla tree layers. 16 vanilla filler biomes, with vanilla structures excluded from Agartha. Agartha is about 9% slower than at the pre-release benchmark (39.04 vs 43.09 chunks/s). The main added costs are biome selection (about +18%, from choosing among more biomes) and surface rules (about +8%); terrain generation cost was unchanged. Vanilla varied widely between runs (39.2–55.4 chunks/s) while Agartha stayed within 36.7–40.7, so the ratio carries more uncertainty than Agartha's own throughput. |
| Pre-Alpha 0.1.0 release | 2026-12-03 | 15 (3 seeds × 5) | 42.17 | 39.76 | 0.943 | 45.24 | 3.73 GB | Passed | Added Tropics Cliffs and snow-free Inland Jagged Peaks. Reworked coasts, caves, volcanic terrain, and vegetation. Blocked automatic vanilla monster spawns in Agartha and updated night rendering for Iris and Distant Horizons. Agartha throughput rose 1.9% and vanilla throughput fell 5.9%. [Full changes](#changes-since-the-previous-benchmark) |
| Pre-Alpha 0.1.1 release | 2026-12-03 | 9 (3 seeds × 3) | 43.00 | 39.16 | 0.911 | 44.14 | 3.74 GB | Passed | Cave biomes split about evenly between the Understory, Azure Caverns and the Dreaming Deep, with an extra cave-density term. Seed-chosen Polar Maw chunks, Polar Compass, new recipes, and vegetation kept off and out from under custom trees and giant mushrooms. Agartha throughput fell 1.5% and vanilla throughput rose 2.0%. [Full changes](#changes-since-the-010-release) |
| Pre-Alpha 0.1.1 release, 5 passes | 2026-12-03 | 15 (3 seeds × 5) | 44.41 | 37.95 | 0.855 | 47.06 | 3.74 GB | Passed (margin 0.005) | Deterministic biome overlaps, Agartha ores in all 16 vanilla-style biomes, rarer old-growth spruce taiga, terrain-following Polar Maws at 1 in 356 in the Frostspire Ranges, and recipe-book unlocks. Agartha throughput fell 3.1% and the pooled vanilla median rose 3.3%, but per seed vanilla was 0–2.6% slower and Agartha 2.4–5.5% slower. The noise stage, whose code did not change, was about 9% slower, so most of the drop is the machine rather than the code. [Full changes](#five-pass-rerun) |
| Pre-Alpha 0.1.2 release | 2026-12-03 | 9 (3 seeds × 3) | 42.37 | 37.26 | 0.879 | 47.57 | 3.77 GB | Passed | Rougher seabeds (two new seabed noises in the coastal surface), ice floes in the Icy Seas, irregular and more frequent hot spring pools, laced variants of supplemental and vanilla trees, and larger, more frequent Vael ore veins. Agartha throughput fell 1.8% against the 0.1.1 five-pass run (4.9% against the 0.1.1 three-pass run); noise-stage time rose about 5% and feature-stage time about 9%. [Full changes](#pre-alpha-012-release-build) |
| Pre-Alpha 0.1.3 early build | 2026-12-04 | 9 (3 seeds × 3) | 41.60 | 37.62 | 0.904 | 47.08 | 3.73 GB | Passed | Leylines (seed-hashed node network, line flora, node stone rings and wells), leyline vegetation (always-laced, larger trees and denser plants on lines; surface vegetation thinned to 55% off them), deepwheat and foods, shader biome fog, livelier hot springs and more varied volcanoes. Agartha throughput rose 1.0% against the 0.1.2 run and the ratio rose from 0.879 to 0.904; feature time rose about 9%. Later 0.1.3 world generation changes are not measured. [Full changes](#pre-alpha-013-early-build) |
| Pre-Alpha 0.1.3 Duskwood build | 2026-12-04 | 15 (3 seeds × 5) | 42.24 | 35.57 | 0.842 | 47.97 | 3.88 GB | Failed preflight | Remaining samples completed separately. [Details](#pre-alpha-013-duskwood-optimization) |
| Pre-Alpha 0.1.3 worldgen optimization | 2026-12-04 | 15 Agartha, 15 prior vanilla | 42.24 | 38.95 | 0.922 | 41.82 | 3.84 GB | Above thresholds using prior baseline | Reuse climate samples by column, skip dry sections in fluid activation and skip distant leyline checks. [Details](#pre-alpha-013-worldgen-optimization) |
| Alpha 0.2.1 development build | 2026-12-04 | 6 (3 seeds × 2) | 45.06 | 43.01 | 0.954 | 38.92 | 3.78 GB | Passed | Wayshrines and cleared terraces at leyline nodes, with sparser vegetation just outside leylines. [Details](#alpha-021-development-build) |
| Alpha 1.1.0.0-alpha-p | 2026-12-07 | 15 (3 seeds × 5) | 42.27 | 43.58 | 1.031 | 39.00 | 3.78 GB | Passed | Content prototype structures, the Guardian dreams and their Astral dimension, and the boss-fight work since 0.2.1. The dreams generate on demand in their own dimension, so the overworld workload is unchanged in kind. Agartha throughput rose 1.3% against the 0.2.1 two-pass run. [Details](#alpha-1100-alpha-p) |
| Beta 2.0.4.0-beta-p (quick test) | 2026-12-07 | 6 (3 seeds × 2) | 42.06 | 40.55 | 0.964 | 41.6 | 3.78 GB | Passed | Quick two-pass test after minor biome worldgen edits, not a full acceptance run: flatter terrain with gentler slopes (flat land about 31% → 41%), smaller Ominous Woods, Sunscorch Scrub and Hot Springs, larger Verdant Canopy and Plains. Evidence `benchmark_20261207T174728Z_450313` (run on the changes later committed as `bb78fb38`). |
| Beta 2.0.6.3 plus unreleased changes | 2026-12-08 | 15 (3 seeds × 5) | 44.59 | 38.47 | 0.863 | 44.70 | 3.77 GB | Passed (margin 0.013) | Faction shrine sites, their higher frequency and the floating Seeker Observatory since the last benchmark. Structure-start time rose from about 0.10 to 1.25 s per run. [Details](#beta-2063-plus-unreleased-changes) |
| Beta 2.0.6.3 plus worldgen optimization | 2026-12-08 | 15 (3 seeds × 5) | 43.69 | 45.74 | 1.047 | 37.91 | 3.78 GB | Passed | Shrine sites test leylines before sampling terrain; cave noise stops after its coarse octaves where no cave can open; grid columns of the land surface are shared between chunks. Terrain is bit-identical. Every seed at or above 0.99×. [Details](#beta-2063-worldgen-optimization) |
| Beta 2.0.6.3 plus Castle in the Sky | 2026-12-08 | 9 (3 seeds × 3) | 41.54 | 43.89 | 1.057 | 40.49 | 3.82 GB | Passed | Build limit raised to Y 511 (terrain unchanged), Seeker Observatory higher and rarer, Castle in the Sky as 32 × 32 tiles (`agartha:tiled_site`) offered every even chunk. Stage times match the optimization run within noise. [Details](#beta-2063-plus-castle-in-the-sky) |
| Beta 2.0.7.0 plus Jungle Temple (quick test) | 2026-12-08 | 6 (3 seeds × 2) | 43.52 | 43.82 | 1.007 | 39.85 | 3.83 GB | Passed | Build limit raised to Y 767, rebuilt Castle in the Sky, Jungle Temple. [Details](#beta-2070-plus-jungle-temple-build-limit-y-767) |
| Beta 2.0.7.1-beta-s | 2026-12-09 | 18 (3 seeds × 6) | 46.18 | 45.91 | 0.994 | 38.66 | 3.82 GB | Passed | Magma and blue ice veins, rare sugar cane springs, fewer volcano cones (cell 352 → 512), Jungle Temple terrain skirt, plus non-worldgen changes (Spirit Skiff, HUD, six saved spells). [Details](#beta-2071-beta-s) |

### Pre-Alpha 0.1.0 release build

The full acceptance run `benchmark_20261203T061846Z_29643` measured the development tree based on commit `15b2ca8`. All 30 runs completed with zero measured or warmup chunk failures.

#### Changes since the previous benchmark

- Added Tropics Cliffs and snow-free Inland Jagged Peaks. Replaced 12 tree-bearing vanilla filler entries with Agartha biome variants that mix custom tree families with a thinner vanilla tree layer.
- Narrowed the coast band, tied cliff height to cliff biome boundaries, and let seawater reach cliff bases. Deepened ocean basins, added coastal calderas, extended lava flows into pools, and reshaped canyon edges into stepped mesas.
- Retuned cave biomes with dedicated climate and depth bands and expanded Azure Caverns' carver range. Reworked Tropics palms, densified Verdant Canopy, added small dreamcaps, and gave Hot Springs geysers variable sizes and more placement attempts.
- Blocked automatic vanilla monster spawns in Agartha. Updated night sky and fog rendering, including Iris shader lighting and distant fog with Distant Horizons.
- Precomputed temperature-band biome fallback lists, introduced a native smooth-band density function to reduce repeated noise sampling, and deferred cave chamber boosts until they can affect the result. Added column-cache profiling to the benchmark tooling. [Validation notes](agartha-validation-test-record.md)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 39.22 | 39.57 | 0.991× |
| `24680` | 40.34 | 47.38 | 0.851× |
| `37015` | 39.76 | 42.17 | 0.943× |

Seed `24680` had the narrowest margin. Repetitions 2 and 5 reached 84.55% and 82.04% of that seed's vanilla median. Both cleared the stage latency limit, and the overall ratio cleared the 0.85× acceptance gate.

Noise accounted for 53% of recorded Agartha generation-stage time and had the highest per-run stage p95 at 16.76 ms, below the 20 ms limit. Compared with the Dec 2 full run, median biome-stage p95 fell from 7.64 to 5.65 ms and median feature-stage p95 rose from 3.45 to 4.13 ms.

Vanilla's median per-run chunk p95 was 46.87 ms. Its median sampled heap peak was 3.12 GB, compared with Agartha's 3.73 GB.

### Pre-Alpha 0.1.1 release build

The full acceptance run `benchmark_20261203T104044Z_207618` measured the 0.1.1 release tree. All 18 runs completed with zero measured or warmup chunk failures. An earlier attempt the same morning (`benchmark_20261203T102732Z_199249`) stopped at the early sample check. Its two Agartha runs (37.85 and 38.25 chunks/s on seed `12345`) matched this run. The early check compared them with vanilla's median across all three seeds, which was raised by fast seed `24680` runs.

#### Changes since the 0.1.0 release

- Rebalanced cave biomes to about a third each for the Understory (below about Y 52), Azure Caverns (about Y 56–92) and the Dreaming Deep (connected pockets through both layers). The final density adds one more banded cave-boost term.
- Polar Maws are placed in chunks chosen by a hash of the world seed and chunk position instead of a rarity roll, at the same 1-in-320 rate. The Polar Compass predicts sites on a background thread, which is not part of chunk generation.
- Dreamcaps and crystal mushrooms no longer generate on other vegetation or under tree canopies. No vegetation generates on top of Agartha's custom trees and giant mushrooms. This adds a canopy check to the two mushroom placements and a block check before each vegetation-step feature in Agartha.
- Recipes, item assets and client biome visuals changed, but they do not affect world generation.

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 38.88 | 40.92 | 0.950× |
| `24680` | 41.01 | 47.45 | 0.864× |
| `37015` | 39.16 | 43.00 | 0.911× |

Seed `24680` again had the narrowest margin. Repetition 3 reached 81.77% of that seed's vanilla median. Vanilla ranged from 39.95 to 53.43 chunks/s across all runs, while Agartha stayed within 38.19–41.80.

Noise accounted for 53% of recorded Agartha generation-stage time and had the highest per-run stage p95 at 16.15 ms, below the 20 ms limit. Compared with the 0.1.0 release run, median biome-stage p95 fell from 5.65 to 5.37 ms and median feature-stage p95 rose from 4.13 to 4.55 ms.

Vanilla's median per-run chunk p95 was 45.43 ms. Its median sampled heap peak was 3.12 GB, compared with Agartha's 3.74 GB.

#### Five-pass rerun

The full acceptance run `benchmark_20261203T115426Z_259396` measured the final 0.1.1 tree with five repetitions per seed. All 30 runs completed with zero measured or warmup chunk failures. The gate passed at a pooled ratio of 0.855 (37.95 against 44.41 chunks/s), just above the 0.85 minimum.

Changes since the three-pass run:

- Biome entries that claimed exactly the same climate now have one winner each. Before, the result depended on the previous lookup on the same thread. One duplicate deep-ocean entry was removed, and old-growth spruce taiga takes about 2% of the surface.
- `#agartha:has_ores` now includes the 16 vanilla-style biomes, so Agartha's ore features run in those chunks too.
- Polar Maw walls and pillars stop at the noise ground height around the Maw (sampled only when a Maw is built). Agartha Maws use their own 1-in-356 chunk filter in the Frostspire Ranges.
- Recipe-book unlock advancements and recipe fixes do not affect world generation.

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 37.95 | 39.86 | 0.952× |
| `24680` | 39.24 | 47.40 | 0.828× |
| `37015` | 37.02 | 42.53 | 0.870× |

Seed `24680` is below 0.85 on its own: its Agartha runs reached 80.3–85.4% of that seed's vanilla median. The gate compares pooled medians across all seeds, so it still passed. Vanilla ranged from 39.16 to 51.19 chunks/s, while Agartha stayed within 36.53–40.48.

Median per-run stage p95, compared with the three-pass run: noise 15.57 ms (was 14.23), biomes 5.72 (5.37), features 4.69 (4.55), surface 3.91 (3.57). The highest per-run stage p95 was 16.68 ms (noise), below the 20 ms limit. Every stage slowed by a similar share, including noise, which nothing in this change set touches. That points to slower conditions on the test machine. The ore and biome changes may add a small part, but this run cannot separate it from the machine.

Vanilla's median per-run chunk p95 was 45.54 ms. Its median sampled heap peak was 3.12 GB, compared with Agartha's 3.74 GB.

## Running the benchmark

```bash
JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full                   # 3 seeds × 3 repetitions
JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full --repetitions 2   # 3 seeds × 2 repetitions
JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full --repetitions 5   # 3 seeds × 5 repetitions
```

Results depend on the machine and JVM settings. They are evidence for this test setup, not a performance guarantee.

### Pre-Alpha 0.1.2 release build

The full acceptance run `benchmark_20261203T150355Z_393352` measured the 0.1.2 release tree (uncommitted, based on commit `5eeb890`) with three repetitions per seed. All 18 runs completed with zero measured or warmup chunk failures. The gate passed at a pooled ratio of 0.879 (37.26 against 42.37 chunks/s).

#### Changes since the 0.1.1 release

- Ocean floors: two new seabed noises add ridges, hollows and mounds to the coastal surface, growing with water depth up to about 16 blocks.
- Icy Seas freeze in floes through the frozen temperature modifier instead of a uniformly frozen biome.
- Hot spring pools use an irregular lobed shape and are attempted in every Hot Springs chunk instead of 1 in 4.
- Laced variants of nine supplemental tree families and the vanilla trees that grow in Agartha, chosen at tree placement; Vael ore veins are larger and placed 3 times per chunk over Y 30–110.

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 38.06 | 42.00 | 0.906× |
| `24680` | 36.77 | 45.75 | 0.804× |
| `37015` | 38.00 | 42.37 | 0.897× |

Seed `24680` is again the weak spot: vanilla is fastest there, and all three Agartha runs on it fell below 0.85 of that seed's vanilla median. The pooled ratio cleared the gate.

Noise remained the costliest stage, with a median per-run p95 of 16.11 ms (0.1.1: 14.23 ms) and a highest p95 of 17.47 ms, below the 20 ms limit. Median total noise time per run rose from 17.43 to 18.34 s and feature time from 3.72 to 4.07 s. Vanilla's median was 1.5% below the 0.1.1 three-pass run, so part of the change is the machine.

Vanilla's median per-run chunk p95 was 46.52 ms. Its median sampled heap peak was 3.12 GB, compared with Agartha's 3.77 GB.


### Pre-Alpha 0.1.3 early build

The full acceptance run `benchmark_20261204T045342Z_34134` measured an early 0.1.3 tree (uncommitted, based on commit `6728124`) with three repetitions per seed.

**Not measured:** world generation changed after this run and before the 0.1.3 release: leylines respaced (2,000- then 4,000-block cells) with a 1,200-block vegetation, laced and tree-size taper; distance-thinned off-line vegetation; a trunk-spacing check on every surface tree in Agartha's vegetal step; hot spring clusters with satellite pools and channels (5 pool attempts a chunk); the Overworld Crustglass floor feature (once per chunk, bottom five layers); rarer Polar Maws. All 18 runs completed with zero measured or warmup chunk failures. The gate passed at a pooled ratio of 0.904 (37.62 against 41.60 chunks/s).

#### Changes since the 0.1.2 release

- Leylines: a seed-hashed network of nodes (one per 480-block cell) linked by lines. A once-per-chunk feature places line flora, sun inlays and Vril crystal, and a standing-stone ring with a Vril well at each node.
- Leyline vegetation: a `PlacedFeature` mixin adds one or two extra placements of surface vegetation on lines and keeps 55% of placements off them. Trees on lines are always laced and use larger `_large` shapes (74 generated configured trees). A last-pass feature grows plants on lines into tall forms and laces Dead Vael Roots down the column.
- Inland volcanoes in three size classes with squat shields and wider calderas; small cinder cones on volcanic coasts.
- Deepwheat loot and items, coconut loot, and client-only changes (shader fog, hot spring particles, textures) that do not affect generation.

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 37.62 | 41.60 | 0.904× |
| `24680` | 38.81 | 47.61 | 0.815× |
| `37015` | 36.82 | 41.13 | 0.895× |

Seed `24680` is again the weak spot: vanilla is fastest there, and all three Agartha runs on it fell below 0.85 of that seed's vanilla median (0.808–0.819). The pooled ratio cleared the gate.

Noise remained the costliest stage, with a median per-run p95 of 14.81 ms (0.1.2: 16.11 ms) and a highest p95 of 15.47 ms, below the 20 ms limit. Median total noise time per run fell from 18.34 to 17.73 s, and feature time rose from 4.07 to 4.44 s, the cost of the leyline vegetation and features. Vanilla's median was 1.8% below the 0.1.2 run, so part of the change is the machine.

Vanilla's median per-run chunk p95 was 47.08 ms. Its median sampled heap peak was 3.13 GB, compared with Agartha's 3.73 GB.


### Pre-Alpha 0.1.3 Duskwood optimization

The December 4 five-pass attempt stopped at preflight on seed 12345 (79.7% of vanilla). Completing the remaining samples separately with the same workload gave **35.57 chunks/s for Agartha and 42.24 for vanilla**, or **84.2%** across 15 runs per build. Both results fell below the 85% gate. Seed-matched median ratios were 82.7% for 12345, 82.8% for 24680 and 85.1% for 37015. All chunks generated successfully. [Five-pass measurements](agartha-validation-test-record.md#duskwood-five-pass-measurements-december-4-2026)

### Pre-Alpha 0.1.3 worldgen optimization

Five Agartha runs per seed reached **38.95 chunks/s**, up **9.5%** from the Duskwood build's 35.57. The comparison reuses that build's five vanilla runs per seed on the same machine and workload. Against that fixed baseline the pooled ratio rose from 84.2% to **92.2%**. The earlier 0.1.3 build measured 37.62 chunks/s (90.4%) in a three-pass paired suite, and 0.1.2 measured 37.26 (87.9%). The 0.1.0 release measured 39.76 (94.3%) over five passes.

| Seed | Previous Agartha chunks/s | Optimized Agartha chunks/s | Gain | Recorded vanilla chunks/s | Ratio |
| --- | ---: | ---: | ---: | ---: | ---: |
| 12345 | 33.03 | 37.19 | 12.6% | 39.95 | 93.1% |
| 24680 | 39.25 | 43.83 | 11.7% | 47.39 | 92.5% |
| 37015 | 35.57 | 38.95 | 9.5% | 41.81 | 93.2% |

The largest stage gain was biome generation. Median cumulative time per Agartha run fell from 4.93 to 2.93 seconds after caching the five height-independent climate noises by column. Feature time fell from 5.64 to 4.41 seconds. Shallow-ocean fill fell from 853 to 127 ms after skipping dry sections during fluid activation. The leyline placement and overgrowth features fell from 171 to 15 ms and 205 to 20 ms, respectively. Noise still dominated at 17.67 seconds (previously 17.91). Duskwood itself showed no pooled timing gain. [Validation record](agartha-validation-test-record.md#agartha-only-five-pass-worldgen-comparison)

### Alpha 0.2.1 development build

The paired two-pass run `benchmark_20261204T131612Z_375257` measured the `alpha-0.2.1-dev` working tree based on `af63905` against a fresh vanilla Minecraft 26.1.2 baseline. Each of the 12 runs completed 1,089 warmup chunks and 1,089 measured chunks with zero failures. [Local benchmark report](../run/validation/benchmark_20261204T131612Z_375257/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 41.94 | 40.99 | 1.023× |
| `24680` | 45.62 | 47.03 | 0.970× |
| `37015` | 42.72 | 45.12 | 0.947× |

The pooled throughput ratio was **0.954**, above the **0.85** minimum. The highest Agartha stage p95 was **15.25 ms** for noise on seed `37015`, pass 1, below the **20 ms** limit. Median per-run chunk p95 was **38.92 ms** for Agartha and **45.19 ms** for vanilla. Median sampled heap peaks were **3.78 GB** and **3.12 GB**, respectively.

### Alpha 1.1.0.0-alpha-p

The paired five-pass run `benchmark_20261207T000659Z_290854` measured the `1.1.0.0-alpha-p` working tree based on `ff4441b6` against a fresh vanilla Minecraft 26.1.2 baseline. Each of the 30 runs completed 1,089 warmup chunks and 1,089 measured chunks with zero failures. [Local benchmark report](../../run/validation/benchmark_20261207T000659Z_290854/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 41.84 | 40.14 | 1.042× |
| `24680` | 47.12 | 47.65 | 0.989× |
| `37015` | 43.58 | 42.27 | 1.031× |

The pooled throughput ratio was **1.031**, above the **0.85** minimum, and the first five-pass run in which Agartha out-generates vanilla. The highest Agartha stage p95 was **14.39 ms** for noise on seed `12345`, pass 2, below the **20 ms** limit. Median per-run chunk p95 was **39.00 ms** for Agartha and **46.82 ms** for vanilla. Median sampled heap peaks were **3.78 GB** and **3.13 GB**, respectively. Agartha's runs were steady (41.3–47.5 chunks/s); vanilla varied more (38.7–52.3), so the pooled ratio carries more uncertainty than Agartha's own throughput.

### Beta 2.0.6.3 plus unreleased changes

The five-pass run `benchmark_20261208T140146Z_294434` measured the working tree on `b30dd144` (observatory generation and cache loot uncommitted). All 30 runs completed with zero measured or warmup chunk failures. The script's early check stopped it after 2 of the 15 Agartha runs, which were at 0.816×. The other 13 were then run into the same folder with the same build, JVM and CPU limits, after checking that no source file had changed. [Local benchmark report](../../run/validation/benchmark_20261208T140146Z_294434/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 35.80 | 44.52 | 0.804× |
| `24680` | 42.42 | 47.91 | 0.886× |
| `37015` | 38.47 | 42.50 | 0.905× |

The pooled throughput ratio was **0.863**, above the **0.85** minimum. Seed `12345` was below it on its own. The highest Agartha stage p95 was **15.89 ms** (noise, seed `37015`, pass 1), below the **20 ms** limit.

Against the `2.0.4.0-beta-p` two-pass run, Agartha was 1.6% to 5.1% slower per seed, while vanilla was faster. The only stage that grew was structure starts, from a median 104 ms to 1,252 ms per run. The likely cause, not yet profiled per structure, is that each shrine site candidate samples terrain height before the cheap leyline test, and Wayfarer camps now have a candidate every 5 × 5 chunks.

The follow-up run below, with the leyline test first, measured **0.984** pooled (42.57 against 43.24 chunks/s, `benchmark_20261208T143716Z_312628`, again completed after an early stop), with seed `12345` at 0.904×. Structure-start time fell to a median 344 ms per run.

### Beta 2.0.6.3 worldgen optimization

The five-pass run `benchmark_20261208T153312Z_341455` measured the working tree on `b30dd144` with three optimizations. All 30 runs completed with zero measured or warmup chunk failures, and the script ran the full suite without an early stop. [Local benchmark report](../../run/validation/benchmark_20261208T153312Z_341455/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 40.91 | 41.15 | 0.994× |
| `24680` | 52.01 | 47.74 | 1.089× |
| `37015` | 45.74 | 41.42 | 1.104× |

The pooled throughput ratio was **1.047**. The highest Agartha stage p95 was **13.40 ms**, below the **20 ms** limit. Median per-run chunk p95 was **37.91 ms** for Agartha and **45.60 ms** for vanilla. Median sampled heap peaks were **3.78 GB** and **3.12 GB**.

Changes:

- **Shrine sites:** `VaelSiteStructure` tests the leyline rule (arithmetic) before sampling terrain height at five points. Site positions are unchanged (structure validation on seed `12345` matched the previous result exactly).
- **Cave noise:** the cave chambers noise is now `agartha:staged_noise`. Inside `agartha:guarded_cave` it adds its octaves coarsest first and stops once the finer octaves cannot reach the cave threshold, even with the chamber boost. It uses a bound of 1.05 per `ImprovedNoise` sample (the true maximum is about 1.036; vanilla assumes 2.0). Values it finishes use vanilla's arithmetic in vanilla's order. The benchmark preflight checks 6 million samples against plain sampling, and it stops early at 87% of them.
- **Land surface columns:** NoiseChunk asks for the preliminary surface on a 4-block grid around each chunk, for aquifers and surface rules, and each chunk computed those columns again. `agartha:cache_column` now shares grid columns in a store across chunks and threads of one world's noise. Column-cache misses fell from 1.45 to 0.76 million per run.

Median noise-stage time per run fell from 17.04 to 14.62 s and biome-stage time from 2.80 to 2.16 s. A new dev mode, `-Dagartha.benchmark.terrain_hash=<file>`, hashes every block of 899 chunks in three areas at the SURFACE status. The hash was the same before and after the change (`f69f383088fd6432`, Y 0–382). After the build limit rose to Y 511, the hash now covers the terrain height, Y 0–383. It was `9dba9c1a67164432` with both the old and the new limit, with nothing generated above Y 383.

### Beta 2.0.6.3 plus Castle in the Sky

The three-pass run `benchmark_20261208T163351Z_379766` measured the working tree on `b30dd144` after the build limit rose to Y 511 and the Castle in the Sky was added. All 18 runs completed with zero measured or warmup chunk failures. [Local benchmark report](../../run/validation/benchmark_20261208T163351Z_379766/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 39.47 | 39.03 | 1.011× |
| `24680` | 49.32 | 46.16 | 1.069× |
| `37015` | 43.89 | 41.45 | 1.059× |

The pooled throughput ratio was **1.057**. The highest Agartha stage p95 was **13.73 ms**. Median heap peak rose from 3.78 to 3.82 GB, the extra empty sections of the taller world. Structure-start time stayed at about 0.27 s per run, although the castle's structure set offers every even chunk: away from a site the check is arithmetic only. No castle lies in the measured areas, so this run does not include placing one.

#### Time for an area with a castle

Measured separately, seed `12345`, three Agartha runs each, measuring the 33 × 33 chunks centred on the castle at chunk (-243, -116) with the new dev settings `-Dagartha.benchmark.measure_x` and `measure_z`. The comparison is the same area with the castle switched off (empty biome tag), so the terrain is identical.

| Area | Median chunks/s | Feature time per run | Feature stage p95 | Structure starts per run |
| --- | ---: | ---: | ---: | ---: |
| With the castle | 33.84 | 9.66 s | 22.4 ms | 0.63 s |
| Without the castle | 40.61 | 5.79 s | 9.4 ms | 0.37 s |

The castle's area generates at **0.833×** the speed of the same area without it. Its feature stage p95 is above the 20 ms gate in that area only. Each 32 × 32 tile is placed once in each of its 2 × 2 chunks, and each placement walks all of the tile's blocks.


#### 16 × 16 tiles and build limit Y 767

Same area and method, seed `12345`, three Agartha runs each.

| Change | Castle area, median chunks/s | Feature stage p95 |
| --- | ---: | ---: |
| 32 × 32 tiles (above) | 33.84 | 22.4 ms |
| 16 × 16 tiles, one per chunk | 34.18 | about 22 ms |
| plus known shape and one ground check per site | 35.85 | about 17 ms |
| plus build limit Y 767, castle 280 blocks up | 35.81 | about 17 ms |

Splitting into 16 × 16 tiles alone barely helped. The cost was the neighbour-shape pass after placing each block. Placing tiles with a known shape, as vanilla jigsaw pieces do, removed it and also let all 3,320,545 blocks place (265 had been dropped before). Each site now judges its ground once instead of once per tile.

At build limit Y 767, the area without a castle (chunk (512, 256)) ran at 36.68, 37.57 and 37.88 chunks/s, median **37.57**, against about 39.5–41 at Y 511. Biome-stage time rose from about 2.2 to 3.2–3.5 s per run, because the taller world samples biomes for twice as many sections above the terrain. A per-column cache for biomes above Y 176 brought biome time back to 2.1–2.5 s but did not change throughput beyond run-to-run noise (median 36.81). It also changed one column's sky biome, an exact climate tie resolved in a different order, so it was not kept.

### Beta 2.0.7.0 plus Jungle Temple, build limit Y 767

The two-pass run `benchmark_20261208T203000Z_64213` measured the working tree on `b30dd144` with the build limit at Y 767, the rebuilt Castle in the Sky (388 × 304 × 389) and the Jungle Temple. All 12 runs completed with zero chunk failures. [Local benchmark report](../../run/validation/benchmark_20261208T203000Z_64213/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 40.61 | 42.29 | 0.960× |
| `24680` | 49.70 | 49.37 | 1.007× |
| `37015` | 43.82 | 41.75 | 1.050× |

The pooled throughput ratio was **1.007**, down from 1.057 at Y 511: the taller world samples biomes for more sections above the terrain. The highest Agartha stage p95 was **12.88 ms**. Median heap peak was 3.83 GB. The Jungle Temple's site check adds no measurable structure-start time.

### Beta 2.0.7.1-beta-s

The six-pass run `benchmark_20261209T112423Z_117160` measured the working tree on `87899bfb` before the 2.0.7.1 release commit. All 36 runs completed with zero warmup or measured chunk failures. [Local benchmark report](../../run/validation/benchmark_20261209T112423Z_117160/summary.json)

| Seed | Agartha median chunks/s | Vanilla median chunks/s | Ratio |
| --- | ---: | ---: | ---: |
| `12345` | 41.43 | 42.32 | 0.979× |
| `24680` | 51.29 | 49.49 | 1.036× |
| `37015` | 45.91 | 45.08 | 1.018× |

The pooled throughput ratio was **0.994** (the preflight sample measured 0.975). The highest Agartha stage p95 was noise at **13.33 ms** (median across runs 11.79 ms); features peaked at 9.28 ms. Median heap peak was 3.82 GB. The new magma and blue ice veins and sugar cane springs, and the Jungle Temple skirt, add no measurable cost against the 2.0.7.0 two-pass run (1.007).

## Terrain optimization on five seeds

On December 15, 2026 the full suite reached 112.72% of vanilla throughput against a target of 95–115% overall. All 54,450 measured chunks and 54,450 warmup chunks completed across both builds. The highest individual Agartha stage p95 was 12.53 ms.

| Seed | Vanilla chunks/s | Agartha chunks/s | Agartha / vanilla | Median noise stage total before → after (s) |
| ---: | ---: | ---: | ---: | ---: |
| 12345 | 42.07 | 42.24 | 100.40% | 14.85 → 13.85 |
| 24680 | 49.90 | 54.37 | 108.97% | 12.72 → 12.18 |
| 37015 | 44.88 | 48.96 | 109.10% | 14.52 → 13.89 |
| 13579 | 43.49 | 49.18 | 113.07% | — → 13.08 |
| 86420 | 43.09 | 60.79 | 141.08% | — → 10.28 |

The two additional seeds had no pre-optimization runs. Seed 86420 exceeded the target band. The change in aggregate ratio includes the effect of adding seeds. On the three shared seeds, median Agartha throughput rose from 47.10 to 48.96 chunks/s and vanilla rose from 43.71 to 45.55. The noise stage totals are cumulative profiler times per measured region.

Raw summaries are under `run/validation/benchmark_20261215T173839Z_296369/summary.json` (baseline) and `run/validation/benchmark_20261215T175450Z_305852/summary.json` (validation).

## C2ME and OpenCL comparison (2.1.1.0-beta-s)

Measured 2026-12-16. Four setups on both Minecraft versions, five seeds (12345, 24680, 37015, 48151, 62342), four passes each: 160 runs, all successful, 1089 measured chunks per run.

**Not comparable with the results above.** Every run here used an 8 GiB heap, not 4 GiB, and every 1.21.1 run used Java 25, which its OpenCL add-on needs. This is not a release gate run.

C2ME and OpenCL add-on: 0.4.0-alpha.0.103+26.1.2 and 0.4.0-alpha.0.124+1.21.1. GPU: NVIDIA RTX 3090 Ti. CPU: four pinned processors of the test machine.

Throughput is the median of 20 runs. "vs vanilla" is the median of the ratios between runs with the same version, seed and pass.

| Minecraft | Setup | Chunks/s | vs vanilla | p95 chunk ms |
| --- | --- | ---: | ---: | ---: |
| 26.1.2 | Vanilla | 44.70 | 1.000 | 43.9 |
| 26.1.2 | Agartha | 50.93 | 1.083 | 35.4 |
| 26.1.2 | Agartha + C2ME | 43.58 | 0.894 | 40.3 |
| 26.1.2 | Agartha + C2ME + OpenCL | 61.76 | 1.301 | 103.9 |
| 1.21.1 | Vanilla | 37.61 | 1.000 | 48.1 |
| 1.21.1 | Agartha | 40.56 | 1.052 | 42.9 |
| 1.21.1 | Agartha + C2ME | 36.47 | 0.976 | 46.7 |
| 1.21.1 | Agartha + C2ME + OpenCL | 62.26 | 1.626 | 105.2 |

- OpenCL generated 21% more chunks per second than Agartha without C2ME on 26.1.2 and 53% more on 1.21.1, with a much higher p95 chunk time. The cause of the higher p95 has not been investigated.
- C2ME without OpenCL was slower than no C2ME: 15% on 26.1.2 and 8% on 1.21.1. The benchmark requests one chunk at a time, which leaves C2ME little to run in parallel, so this does not show how it performs during pregeneration or play.
- With a 4 GiB heap, the first C2ME run on 26.1.2 ran out of memory.
- C2ME itself changes about 0.6% (26.1.2) to 0.8% (1.21.1) of Agartha blocks in the areas compared.

Evidence: `run/validation/c2me_matrix_2.1.1.0/results.jsonl` in the 26.1.2 tree.
