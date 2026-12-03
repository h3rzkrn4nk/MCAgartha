# Agartha Benchmark History

This file records full headless world-generation benchmarks for Agartha releases and development builds.

## How to read it

- **Throughput** is chunks per second generated to full status, over a 33×33-chunk measured region (1089 chunks) after an identical warmup region. Every run uses a new JVM and a new world.
- **Ratio** is the median Agartha throughput divided by the median vanilla Minecraft throughput, measured in the same suite on the same machine.
- **Current gate:** a release passes when the ratio is at least 0.85 and every Agartha generation stage stays at or below 20 ms at the 95th percentile. The December 2 runs used a minimum ratio of 0.75.
- **Suite:** every benchmark here is a full suite across seeds 12345, 24680 and 37015, with several repetitions per seed.
- **Scope:** the results cover server-side world generation on the test machine only. They do not measure client FPS, rendering, memory over long play sessions, or performance on other hardware.

## Test machine

Linux, AMD Ryzen 5 7600X, Java 25.0.5.1 (Temurin), NeoForge 26.1.2.129, Minecraft 26.1.2. 4 GiB heap, four active processors.

## Results

| Version | Date | Runs per build | Vanilla chunks/s | Agartha chunks/s | Ratio | Agartha p95 chunk ms | Agartha heap peak | Gate | Changes since the previous benchmark |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| Pre-release | 2026-12-02 | 9 (3 seeds × 3) | 44.73 | 43.09 | 0.963 | 40.4 | 3.45 GB | Passed | First full benchmark. Before it, Agartha generated at about 20.7 chunks/s (0.45× vanilla). Cave-noise work is now skipped where terrain height rules caves out, and the cave checks are fused into a single density function that samples terrain height once. Terrain output is bit-identical. |
| Pre-Alpha 0.1.0 Development build | 2026-12-02 | 15 (3 seeds × 5) | 44.80 | 39.04 | 0.871 | 45.6 | 3.71 GB | Passed | New tree families and flora. Coastal cliffs rebuilt with sheer faces, overhangs and headlands. Pointed volcanoes with crater lakes and lava flows. More rugged highlands, Jagged Peaks spires and a stepped canyon. Denser forests with vanilla tree layers. 16 vanilla filler biomes, with vanilla structures excluded from Agartha. Agartha is about 9% slower than at the pre-release benchmark (39.04 vs 43.09 chunks/s). The main added costs are biome selection (about +18%, from choosing among more biomes) and surface rules (about +8%); terrain generation cost was unchanged. Vanilla varied widely between runs (39.2–55.4 chunks/s) while Agartha stayed within 36.7–40.7, so the ratio carries more uncertainty than Agartha's own throughput. |
| Pre-Alpha 0.1.0 release | 2026-12-03 | 15 (3 seeds × 5) | 42.17 | 39.76 | 0.943 | 45.24 | 3.73 GB | Passed | Added Tropics Cliffs and snow-free Inland Jagged Peaks. Reworked coasts, caves, volcanic terrain, and vegetation. Blocked automatic vanilla monster spawns in Agartha and updated night rendering for Iris and Distant Horizons. Agartha throughput rose 1.9% and vanilla throughput fell 5.9%. [Full changes](#changes-since-the-previous-benchmark) |

### December 3, 2026 release build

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

## Running the benchmark

```bash
JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full                   # 3 seeds × 3 repetitions
JAVA_HOME=/path/to/jdk25 tools/benchmark_worldgen.sh --full --repetitions 5   # 3 seeds × 5 repetitions
```

Results depend on the machine and JVM settings. They are evidence for this test setup, not a performance guarantee.
