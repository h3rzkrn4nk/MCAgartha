# Performance Optimization — 2.2.1.0-beta-s

A quicker and cleaner 2.2.0.0. Agartha's terrain generates about a third faster, and a quarter faster again on the GPU with fewer slow chunks. The hard line across the sky just below the horizon is gone, and Agartha Stone looks like a block again in your inventory.

### Faster world generation

- Agartha generates its terrain faster, with or without C2ME. Without C2ME, a seed generates the same terrain as in 2.2.0.0.
- With C2ME and the experimental OpenCL terrain, the slowest chunks take about 40% less time, so there is less stutter than in 2.2.0.0.

## Fixed

- The far shore in Agartha's sky no longer has a hard line across it just below the horizon.
- Agartha Stone and Blue-Gray Agartha Stone show as blocks in your inventory and when dropped, not as flat squares.

## Performance

World generation in chunks per second on a test machine (higher is better), and the time the slowest 5% of chunks took (lower is better). The percentages compare with vanilla Minecraft.

| Setup | Chunks/s | vs vanilla | Slowest chunks |
| --- | ---: | ---: | ---: |
| Vanilla, 4 GB heap | 45.6 | | 44 ms |
| Agartha 2.2.0.0 without C2ME | 46.1 | +1% | 38 ms |
| **Agartha 2.2.1.0 without C2ME** | **60.6** | **+33%** | **29 ms** |
| Vanilla, 8 GB heap | 45.1 | | 44 ms |
| Agartha 2.2.0.0 with C2ME and OpenCL | 61.9 | +37% | 105 ms |
| **Agartha 2.2.1.0 with C2ME and OpenCL** | **77.0** | **+71%** | **61 ms** |

Without C2ME, Agartha is compared with vanilla on a 4 GB heap; with C2ME, on an 8 GB heap. The vanilla figures come from earlier runs of the same test on the same machine and seeds (December 15 and 16), not from new runs.

**Performance will vary depending on your setup.** These figures come from a Ryzen 5 7600X limited to four processors, an RTX 3090 Ti and Java 25, on seeds 12345, 24680 and 37015. They can't be compared with the table in the 2.2.0.0 notes, which used other seeds and settings. The test requests one chunk at a time, so it doesn't show how C2ME performs during pregeneration or normal play.

## Chunky pregeneration

Pregenerating with [Chunky](https://modrinth.com/plugin/chunky) 1.5.116, Radius 1,536 blocks, twice each.

| Setup | Average | Slowest 1% | Slowest 5% | Median | Fastest | vs vanilla |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Vanilla Overworld (no Agartha) | 122.1 | 33.6 | 91.3 | 125.2 | 280.8 | |
| Overworld with Agartha 2.2.1.0 | 118.8 | 32.5 | 87.0 | 121.9 | 294.0 | −3% |
| **Agartha** | **145.8** | **35.5** | **109.4** | **146.5** | **250.0** | **+19%** |

### Radius 8,000 run

A second, larger comparison used a new seed, 7350291, and a square of radius 8,000 blocks around 0, 0 (about a million chunks), one run per setup.

| Setup | Chunks | Average | Slowest 1% | Slowest 5% | Median | Fastest | vs vanilla |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Vanilla Overworld (no Agartha), stopped halfway | 518,970 | 118.2 | 52.4 | 77.8 | 121.6 | 232.9 | |
| Agartha, same first 518,970 chunks | 518,970 | 161.2 | 84.8 | 109.9 | 165.9 | 270.7 | +36% |
| **Agartha, full square** | **1,002,001** | **156.7** | **85.4** | **104.1** | **160.0** | **270.7** | **+33%** |

The vanilla run was stopped after 518,970 chunks. The first two rows cover the same area and compare directly; the last row is the whole square, compared with the same half-square vanilla run. All figures except the chunk counts are chunks per second, as in the table above.

**Every large Agartha structure has at least one copy inside the square, so the Agartha run generates all of them.** 


## Known issue

- With C2ME installed, with or without OpenCL, under 1% of Agartha's blocks generate differently than without it. Adding or removing C2ME on an existing world can leave small seams.

## Credits

- Castle in the Sky: theio25 ([Laputa: Castle in the Sky](https://www.planetminecraft.com/project/laputa-castle-in-the-sky-4457295/)), used with permission.
- Jungle Temple: BlockyNights ([Jungle Temple](https://www.planetminecraft.com/project/jungle-temple-3623375/)).
- Frostspire Monastery: [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/) ([Church of the Deposition of the Robe](https://www.planetminecraft.com/project/church-of-the-deposition-of-the-robe/)), used with permission.
