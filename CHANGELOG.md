# Changelog

All notable changes to Agartha: The Hollow Realm are listed here.
Versions follow `0.x.y` until 1.0; jar names include the Minecraft version.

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

[0.1.0-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.0-pre-alpha
