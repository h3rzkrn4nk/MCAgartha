# Performance Optimization — 2.2.1.0-beta-s

A quicker and cleaner 2.2.0.0 for Minecraft 1.21.1. Agartha's terrain now generates about 55% faster than vanilla 1.21.1, where 2.1.0.0 was level with it, and Agartha's dimension pregenerates about a third faster than the vanilla Overworld. The hard line across the sky just below the horizon is gone, and Agartha Stone looks like a block again in your inventory.

**Beta snapshot for Minecraft 1.21.1** with NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6.

### Faster world generation

- Agartha generates its terrain faster, with or without C2ME. Without C2ME, a seed generates the same terrain as in 2.2.0.0.
- Generation no longer searches for underground water and lava pockets in the open air high above the terrain, as later Minecraft versions already do. The generated blocks are unchanged.
- Chunks unload and save with less work: the server no longer retries unloading chunks that a new ticket has reclaimed, and saves sections of empty sky without expanding them. This also speeds up pregenerating the Overworld.
- The experimental OpenCL terrain (C2ME and its OpenCL add-on `0.4.0-alpha.0.124` on Java 25) gets the same speed-ups as the 26.1.2 build, where the slowest chunks take about 40% less time. It was not measured on 1.21.1.

## Fixed

- The far shore in Agartha's sky no longer has a hard line across it just below the horizon.
- Agartha Stone and Blue-Gray Agartha Stone show as blocks in your inventory and when dropped, not as flat squares.

## Performance

World generation in chunks per second on a test machine (higher is better), and the time the slowest 5% of chunks took (lower is better). The percentages compare with vanilla Minecraft 1.21.1.

| Setup | Chunks/s | vs vanilla | Slowest chunks |
| --- | ---: | ---: | ---: |
| Vanilla 1.21.1 | 36.8 | | 51 ms |
| Agartha 2.1.0.0 without C2ME | 39.7 | +3% | 43 ms |
| **Agartha 2.2.1.0 without C2ME** | **56.9** | **+55%** | **32 ms** |

Vanilla and 2.2.1.0 were measured together on December 17. The 2.1.0.0 row comes from its own run on December 16 and is compared with the vanilla figure from that run (38.6). 2.2.0.0 was not measured on 1.21.1.

**Performance will vary depending on your setup.** These figures come from a Ryzen 5 7600X limited to four processors, Java 21 and a 4 GB heap, on seeds 12345, 24680 and 37015, two runs each. The test requests one chunk at a time, so it doesn't show how C2ME performs during pregeneration or normal play.

## Chunky pregeneration

Pregenerating with [Chunky](https://modrinth.com/plugin/chunky) 1.4.23 on a dedicated server, seed 12345, radius 1,536 blocks, twice each. Chunks per second.

| Setup | Average | Slowest 1% | Slowest 5% | Median | Fastest | vs vanilla |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Vanilla Overworld (no Agartha) | 91.5 | 16.2 | 44.1 | 95.6 | 227.1 | |
| Overworld with Agartha 2.2.1.0 | 98.3 | 22.9 | 45.5 | 101.4 | 225.3 | +7% |
| **Agartha** | **123.1** | **20.9** | **58.3** | **122.0** | **297.4** | **+35%** |

The Overworld also pregenerates faster with Agartha installed, because the chunk unloading and saving changes apply to every dimension.

### Radius 8,000 run (26.1.2 build)

A second, larger comparison on the 26.1.2 build used a new seed, 7350291, and a square of radius 8,000 blocks around 0, 0 (about a million chunks), one run per setup.

| Setup | Chunks | Average | Slowest 1% | Slowest 5% | Median | Fastest | vs vanilla |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Vanilla Overworld (no Agartha), stopped halfway | 518,970 | 118.2 | 52.4 | 77.8 | 121.6 | 232.9 | |
| Agartha, same first 518,970 chunks | 518,970 | 161.2 | 84.8 | 109.9 | 165.9 | 270.7 | +36% |
| **Agartha, full square** | **1,002,001** | **156.7** | **85.4** | **104.1** | **160.0** | **270.7** | **+33%** |

The vanilla run was stopped after 518,970 chunks. The first two rows cover the same area and compare directly; the last row is the whole square, compared with the same half-square vanilla run. All figures except the chunk counts are chunks per second, as in the table above.

**Every large Agartha structure has at least one copy inside the square, so the Agartha run generates all of them.** 


## Known issues

- With C2ME installed, with or without OpenCL, under 1% of Agartha's blocks generate differently than without it. Adding or removing C2ME on an existing world can leave small seams.
- With OpenCL on Minecraft 1.21.1, the same seed does not always generate exactly the same blocks from one run to the next. This was already the case in 2.2.0.0.

## Credits

- Castle in the Sky: theio25 ([Laputa: Castle in the Sky](https://www.planetminecraft.com/project/laputa-castle-in-the-sky-4457295/)), used with permission.
- Jungle Temple: BlockyNights ([Jungle Temple](https://www.planetminecraft.com/project/jungle-temple-3623375/)).
- Frostspire Monastery: [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/) ([Church of the Deposition of the Robe](https://www.planetminecraft.com/project/church-of-the-deposition-of-the-robe/)), used with permission.
