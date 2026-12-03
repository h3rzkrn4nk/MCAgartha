# Changelog

All notable changes to Agartha: The Hollow Realm are listed here.
Versions follow `0.x.y` until 1.0; jar names include the Minecraft version.

## [Unreleased]

### Changed

- **The Polar Maw seam is a window.** Looking down at the seam, you see what you will see
  after crossing: the view from the far Maw's return pad up its shaft to the sky, as if
  through an opening. The far shaft's packed ice walls are lit like the shaft you stand
  in, and the far sky shows day or night. It moves
  with you as a real opening would. The flat painting remains under shader packs, and with
  the new client option `seam_portal` (in `agartha-client.toml`) turned off.
- **Maws no longer build the mirrored shaft section above the seam.** The window shows the
  far Maw instead. Crustglass now floors the bottom layer around the seam. Maws generated
  before this update keep their mirrored section.


Recipes that failed to load now work, the Polar Compass arrives, and the cave layers are
rebalanced. **Use a fresh world:** cave biomes and Polar Maw positions change in newly
generated chunks, and existing chunks are not regenerated.

### Added

- **Polar Compass.** Craft a compass surrounded by 4 packed ice and 4 snowballs. It points
  to the nearest Polar Maw within 4,096 blocks, including Maws in chunks you have not
  explored yet, and spins when none is that close. Inside Agartha it points to the Maw hub
  you arrive at, your way home.
- Recipes for all 66 wood and stripped wood blocks (4 logs make 3).
- Vael ore blocks (for example, mined with Silk Touch) can be smelted or blasted into Vael
  ingots.
- **Agartha recipes appear in the recipe book.** Each recipe unlocks when you pick up one of
  its key ingredients, as vanilla recipes do.
- Source release tools: `compress_screenshots.py` (shrinks PNG screenshots below an upload
  size limit), `feature_order.py` (checks biome feature order) and `sample_screenshots.py`,
  which the README already described but the source release left out.

### Changed

- **Cave biomes are shared about evenly.** Under land, the Understory, Azure Caverns and the
  Dreaming Deep each take about a third of the caves. The Understory fills the deep layer
  (below about Y 52), Azure Caverns the high layer (about Y 56–92), and the Dreaming Deep
  runs in connected pockets through both. Before, Azure Caverns took most of the cave space
  and the Understory was rare.
- **Polar Maw placement.** Maws are just as rare (1 chunk in 320), but which chunks get one
  is now decided by the world seed, so the compass can find them before they generate.
  Gape-shaped Maws whose rim would be open become a plain shaft instead of no Maw.
- **Polar Maws follow the terrain.** On slopes, a Maw's snow and ice walls and marker
  pillars stop at the surrounding ground instead of standing up to 11 blocks above it.
- **Polar Maws in Agartha are as common as in the overworld.** In the Frostspire Ranges a
  chunk gets a Maw 1 time in 356, which gives the same number of Maws per area of suitable
  terrain as overworld cold biomes.
- **Laced trees are common where they grow.** About 2 in 5 trees are Vael- or Amber-laced
  in the biomes that have them (and Vael-laced near leyline markers), instead of 1 in 50
  (1 in 10 near markers). Where both kinds can grow, they split about evenly. Natural
  tropical palms are Amber-laced 2 times in 5 too. Saplings are unchanged.
- Old-growth spruce taiga is less common (about 2% of the surface instead of a large share
  of the cold forest climate).
- Each wood's sign is crafted from that wood's planks, and each wood's ladder needs one of
  its planks in the middle. Before, every sign used oak planks and every ladder recipe was
  the same as vanilla's, so only one of them could ever be crafted.
- Updated Vael Robes textures.

### Fixed

- Vael tool, armour and raw Vael smelting recipes failed to load and could not be crafted.
- Fog, sky and water colours now change when you go down into a cave biome. Before, they
  kept the colours of the surface biome above until you moved sideways.
- Plants no longer grow on top of Agartha trees and giant mushrooms, and bone/froglight
  mushrooms no longer grow on other plants or under tree canopies. (The 0.1.0 changelog
  listed these, but the 0.1.0 jar was built just before they were added.)
- **Biome generation is deterministic.** Where two biomes claimed exactly the same climate,
  the one you got depended on which chunks had generated before, so the same seed could
  give different biomes. Each overlap now has one winner: Icy Seas, Woodland Edge and
  Volcano win theirs, and native Agartha biomes win over vanilla ones elsewhere.
- Vael ore and the other Agartha ores now generate in every biome of the dimension. The
  vanilla-style biomes (for example badlands, desert, snowy slopes and stony peaks) had none.
- Finding a Polar Maw with `/agartha find polar_maw` no longer logs "Unprimed heightmap"
  errors.
- The Agartha creative tab shows the Agartha logo. Before, its icon texture sat outside
  the item texture atlas, so the tab showed the missing-texture pattern.

### Performance

- Full world-generation benchmark (3 seeds × 5 runs against vanilla Minecraft 26.1.2):
  Agartha generates **37.95 chunks/s**, **85.5%** of vanilla's 44.41 chunks/s, just above
  the 85% release gate. Per seed the ratio is 0.95, 0.83 and 0.87. Seed 24680, where
  vanilla is fastest, is the weak spot. The slowest generation stage (noise) stays at
  16.68 ms at the 95th percentile, under the 20 ms limit. [Benchmark history](docs/Benchmark%20History.md)

## [0.1.0-pre-alpha] - 2026-12-03

First public release. Agartha is in Pre-Alpha: the dimension, its world generation
and the way into it are playable. Magic, creatures, structures, quests and the story
are not in yet (see the roadmap in the README).

### Requirements

- Minecraft 26.1.2 with NeoForge 26.1.2.129
- Java 25
- GeckoLib 5.5.2 for NeoForge (the Fabric build does not work)

### Added

**The Hollow Realm dimension**
- A hollow tropical inner world beneath the polar ice, with its own terrain, caves,
  oceans and sky.
- 56 Agartha biomes across cold peaks, fog forests, jungles, shores, oceans, cliffs,
  highlands, wetlands, volcanic regions and caves, including 12 Agartha versions of
  vanilla biomes. The full list is in the README.
- Climate-based biome selection. Ocean, coast and inland biomes are kept apart, so
  shores ease from sea to land, and biomes blend gradually at their borders.
- Three cave layers with their own biomes: Azure Caverns, the Dreaming Deep and the
  Understory. Fog and atmosphere change as you descend into them.
- Volcanoes with craters and lava flows, canyons, coastal cliffs, hot springs,
  geysers, crystal deposits and floating Dreaming Expanse islands.
- Agartha tree families and giant mushrooms (Dreamcap, Azurecap, Pearlcap and
  bone/froglight mushrooms). Forests are mostly Agartha trees, with some vanilla
  trees mixed in. Plants do not grow on top of Agartha trees or mushrooms, and the
  bone/froglight mushrooms do not grow on other plants or under tree canopies.
- Agartha stone, ores and flora.

**Getting there: Polar Maws and the Threshold**
- Rare Polar Maws in cold Overworld regions: a dim blue entrance and an open shaft
  down to the world seam.
- The Threshold crossing: the fall slows, mist and drifting light fill the view, and
  you arrive at a mirrored Maw hub in the Frostspire Ranges.
- An alternative way in or out by mining Crustglass at the seam (diamond-tier pickaxe
  or better).
- Elytra flight, leashed animals, tamed companions and mounts travel through with you.
  Return trips are shorter after the first crossing.
- The crossing respects reduced-motion settings.

**Sky and atmosphere**
- A fixed-position Black Sun sky that keeps the vanilla day/night light cycle.
- Biome-specific fog, sky and water colours.

**World rules**
- Vanilla monsters do not spawn naturally in Agartha, including from spawners.
  Passive wildlife still spawns, and commands and spawn eggs still work.
- Vanilla structures such as villages do not generate in Agartha.

**Commands** (cheats or operator required)
- `/agartha tp` to travel to the dimension.
- `/agartha find <biome>` to locate any Agartha biome, and `/agartha find polar_maw`
  to locate a Maw in nearby explored Overworld terrain.
- `/agartha debug ...` for surface, world-generation profiling and crossing tests.

**Tools for testing**
- Headless seed validation and a world-generation benchmark against vanilla
  (`tools/validate_seed.sh`, `tools/benchmark_worldgen.sh`).
- A screenshot script for vanilla, Complementary Reimagined and Distant Horizons
  set-ups (`tools/sample_screenshots.py`).

### Performance

In the full headless benchmark, Agartha generated chunks at 94.3% of vanilla's
median speed (39.76 vs 42.17 chunks/s) over 15 runs on three seeds. Details are in
[the benchmark history](docs/Benchmark%20History.md).

### Compatibility

- Tested with Complementary Reimagined: glowing ores and waving foliage work. The
  custom sky and lighting may not load correctly in other shaderpacks.
- Tested with Distant Horizons, with and without Complementary Reimagined. No other
  LOD mods are supported yet.

### Known limitations

- Not every combination of biome, cave, ocean and Maw has been checked in-game.
- Multiplayer crossing is implemented but untested.
- Performance and shader behaviour vary with hardware and modpack.
- Textures, biome tuning, caves and tree types will still change. Vanilla-based
  biomes may be reworked or replaced.
- Updates may need a fresh world: chunks that already exist are not regenerated.

[0.1.1-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.1-pre-alpha
[0.1.0-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.0-pre-alpha
