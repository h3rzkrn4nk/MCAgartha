# Agartha Benchmark History

This file records full headless world-generation benchmarks for Agartha releases and development builds.

## How to read it

- **Throughput** is chunks per second generated to full status, over a 33×33-chunk measured region (1089 chunks) after an identical warmup region. Every run uses a new JVM and a new world.
- **Ratio** is the median Agartha throughput divided by the median vanilla Minecraft throughput, measured in the same suite on the same machine.
- **Current gate:** a release passes when the ratio is at least 0.85 and every Agartha generation stage stays at or below 20 ms at the 95th percentile. The December 2 runs used a minimum ratio of 0.75.
- **Suite:** the benchmarks use seeds 12345, 24680 and 37015. The results table lists the repetition count for each build.
- **Scope:** the results cover server-side world generation on the test machine only. They do not measure client FPS, rendering, memory over long play sessions, or performance on other hardware.

## Test machine

Linux, AMD Ryzen 5 7600X, Java 25.0.5.1 (Temurin), NeoForge 26.1.2.129, Minecraft 26.1.2. 4 GiB heap, four active processors.

## Results

| Version | Date | Runs per build | Vanilla chunks/s | Agartha chunks/s | Ratio | Agartha p95 chunk ms | Agartha heap peak | Gate | Changes since the previous benchmark |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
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
