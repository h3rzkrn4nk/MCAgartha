# Agartha: The Hollow Realm

NeoForge 26.1.2, Java 25, Gradle 9.1+, ModDevGradle. Singleplayer first.

## First run
1. Generate the wrapper if `gradlew` is missing: `gradle wrapper --gradle-version 9.1.0`
   (or copy it from the 26.1.1 MDK).
2. The baseline GeckoLib version is pinned in `gradle.properties`; fill the optional extra mod versions there only when using `-PwithExtras=true`.
3. `./gradlew runClient` (add `-PwithExtras=true` for Sodium, FTB Quests, Jade, JEI).

## Tasks
| Task | Purpose |
| --- | --- |
| `runClient` | Daily driver, vanilla renderer |
| `runData` | Datagen into `src/generated/resources` (committed; CI fails on a diff) |
| `build` | Jar named `agartha-26.1.2-<version>.jar` |

Current release: **Pre-Alpha 0.1.2** (`0.1.2-pre-alpha`). See the [changelog](CHANGELOG.md).

## Current State

Agartha is playable as a Pre-Alpha world-generation and traversal project. The main playable path currently includes the Hollow Realm dimension, rare Polar Maws, Maw and Crustglass entry routes, the Threshold crossing, the Agartha landing area, the Polar Compass, 56 Agartha surface and cave biomes, custom terrain, the custom sun and sky, biome-specific atmosphere, and debug commands for travel and validation.

Current implementation:

- Dimension, crossing, Maw generation, return attachment, and companion/elytra transfer paths
- Polar Compass that points to the nearest Polar Maw, and Vael tool, armour, smelting and wood recipes.
  Vael axes, hoes and shovels support their vanilla right-click actions.
- Winged Vael Chestplate (a Vael chestplate crafted with an elytra), and enchanted Vael gear that glows
- Custom surface and cave terrain with climate-based biome selection and separate ocean/coast/inland routing
- Fixed-position Black Sun sky with the vanilla day/night light cycle and optional reduced-motion-compatible crossing visuals
- Biome resources, flora, ores, structures, and generated terrain resources under active development
- Seed validation, world-generation benchmarking, and a separate Voxy/Foxy/Iris LOD test setup

Current limitations:

- In-game verification of all biome, cave, ocean, and Maw combinations is incomplete
- Multiplayer support exists for individual crossing but completely untested, not a priority yet
- Performance and shader behavior vary by hardware and modpack; worldgen and LODs are still being profiled
- Pre-Alpha saves and worlds may require fresh generation after updates

Subject to change in pre-alpha:

- Textures
- Biome/worldgen/cave finetuning
- Tree types
- Vanilla Biomes fleshing out worldgen may or may not stay/get replaced/customized


## Planned content

Agartha is planned as a 15 to 25 hour solo/small-server survival-adventure. The design targets:

- 56 Agartha biomes, cave and surface systems, Maws, the Threshold crossing
- overworld story to guide the player into the new dimension (abandonded explorer camps, logs, new materials, polar compass).
- magic system, three Paths, rituals, attunement, and staged corruption
- mounts, new creatures/enemies, the first structure and quest chapter, then the remaining magic and progression systems
- 8 to 10 structure types, 6 core NPCs, 3 bosses, three endings, and 30 to 40 spell glyphs at launch
- Spirit Skiffs, Lantern Drifters, Steeds, Rune-Carpets, a Great Sky-Whale, and Rising Stairs
- Vael Ore gear, Lanternfruit and Deepwheat farming, crafting, ritual items, lore tablets, and faction reputation
- Final original music and custom sound design, shaders, balance, performance optimization, compatibility, multiplayer testing, modpack testing, and documentation

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Prototype | Maw entry and playable surface | Done |
| 2. Vertical slice | Sky, Maws, attunement, and three playable biomes | Done |
| 3. World and biomes | All biomes, climate, terrain, features, caves, ocean fill, and Maw atmosphere  in a somewhat final stage  | In progress |
| 4. Magic prototype | Glyph UI, two Paths, one ritual, corruption stage one, and solo balance | Planned |
| 5. Content prototype | Mount, representative creatures, one structure, and a playable quest slice | Planned |
| 6. Magic implementation | Remaining magic and progression, multiplayer, and balance | Planned |
| 7. Structures | Planned structures, loot, and biome landmarks | Planned |
| 8. Narrative and content | Remaining chapters, NPC dialogue, three bosses, and three endings | Planned |
| 9. Release polish | Audio, balance, performance, textures, compatibility, modpacks, and documentation | Planned |

## Version numbering

- Minecraft 26.1.2 is the current target.
- Pre-1.0 releases use `0.x.y`; jar filenames include the Minecraft version.
- Pre-Alpha begins during the world and biome phase; Alpha follows the content prototype; Beta spans magic completion through narrative completion; 1.0 follows release polish.
- Later Minecraft releases use `port/<mc-version>` branches.

## Explore Agartha

Agartha is a hollow tropical inner world beneath the polar ice. Travel outward from your first Maw to discover snowbound peaks, fog forests, warm oceans, crystal caves, wild wetlands, volcanic ranges, and the Disorienting depths of the Dreaming regions.

| Region | Public-facing biomes |
| --- | --- |
| Cold surface | Frostspire Ranges, Frost Heath, Auroral Den, Alpine Meadows, Jagged Peaks |
| Temperate forests | Mistwood, Foggy Hills, Mystic Grove, Lush Forest, Woodland Edge |
| Warm jungles | Tropics, Verdant Canopy |
| Shores and beaches | Tropics Beach, Volcanic Beach (cinder cones), Snowy Beach, Sunlit Shallows, Reefstrand, Stony Shore |
| Oceans | Coral Reef, Warm Ocean, Deep Ocean, Ocean Shelf, Icy Seas, Kelp Forest |
| Cliffs | Cliffs, Snowy Cliffs, Volcanic Cliffs (cinder cones), Tropics Cliffs |
| Inland highlands | Cloudbreak Highlands, Crystal Highlands, Windward Steppe, Ominous Woods, Inland Jagged Peaks |
| Wetlands | Sadistic Swamp, Sadistic Swamp Hills, Hot Springs |
| Hot and volcanic | Sunscorch Scrub, Ember Basin, Ember Canyon, Volcano |
| Caves and Dreaming | Azure Caverns, Dreaming Deep, Understory, Dreaming Expanse |
| Agartha versions of vanilla biomes | Snowy Taiga, Taiga, Old Growth Spruce Taiga, Grove, Windswept Hills, Plains, Forest, Birch Forest, Savanna, Wooded Badlands, Sparse Jungle, Mangrove Swamp |

The 56 Agartha biomes listed above include 12 adaptations of vanilla biomes. The dimension also uses four vanilla biomes: Badlands, Desert, Snowy Slopes, and Stony Peaks. In Agartha, their forests are mostly Agartha tree families, with some vanilla trees mixed in. Many trees are Vael- or Amber-laced, with glowing veins in their logs and leaves; laced blocks drop themselves when mined with Silk Touch. Vanilla structures such as villages do not generate in Agartha.

The climate and terrain blend gradually at biome borders. Shores ease from ocean to land, and some rare regions contain unique resources or structures (planned). Under land, the caves are shared about evenly between three biomes: the Understory in the deep layer (below about Y 52), Azure Caverns in the high layer (about Y 56–92), and the Dreaming Deep in connected pockets through both.

Water in the Sadistic Swamp is toxic and poisons players in it. The Icy Seas freeze in floes rather than one sheet.

Vanilla monsters are blocked from spawning automatically in Agartha, including from spawners. Passive wildlife still spawns, and players can summon monsters with commands or spawn eggs.

## Cross the Threshold

A Polar Maw is  the main route beneath the ice. Rare, widely spaced Maws generate in cold Overworld regions and are marked by a dim blue entrance, and an open shaft down to the seam. The Maw crossing is currently somewhat polished (should only need sound design, small placement tweaks and minor behavior tweaks).

1. *Planned:* find abandoned explorer camps in the Overworld that point toward the poles.
2. Craft a **Polar Compass** (a compass surrounded by 4 packed ice and 4 snowballs) and follow it to the nearest Polar Maw within 4,096 blocks. It spins when no Maw is that close. Inside Agartha it points to the Maw hub, your way home.

3. Enter the Maw or use Elytra and firework rockets to descend toward the Crustglass iris.
4. Cross the trigger layer beneath the return platform. The fall slows, the Threshold fills with mist and drifting light, and the camera turns before you arrive in Agartha.
5. The destination is a mirrored Maw hub in the Frostspire Ranges. From there, leave upward toward the surface or return through the paired Maw.

At the bottom of every Maw, the seam is a window: looking down, you see the view from the other side's return pad up its Maw to the sky. This works with shader packs too. With `seam_portal` turned off in `agartha-client.toml`, the seam shows a flat painting instead.

You can also enter or return by mining Crustglass at the world seam. Crustglass requires a diamond-tier or better pickaxe. Elytra flight, leashed animals, tamed companions, and mounts follow through the crossing. Returning by Maw or other repeat/ritual routes is shorter after the first crossing. Death, logout, and normal respawn rules apply if a crossing is interrupted.

The public crossing supports reduced-motion settings and multiplayer. Players cross individually, and tamed companions remain with them.

## Performance

Agartha is in Pre-Alpha, so generation cost, memory use, render performance, and large-world behavior will vary as biomes, structures, entities, magic, and networking are completed.
There will be additional optimization work done before the full release, this section is just to prevent excessive performance degredation.
The benchmark history records full acceptance runs for releases and development builds.

### Benchmark snapshot

The Pre-Alpha 0.1.2 release build passed the full headless world-generation benchmark against vanilla Minecraft 26.1.2 on December 3, 2026. Each build ran three repetitions on each of seeds `12345`, `24680`, and `37015` for 9 runs per build. All measured and warmup chunks completed successfully.

- Median throughput was **37.26 chunks/s** for Agartha and **42.37 chunks/s** for vanilla.
- Agartha reached **87.9%** of vanilla median throughput, above the **85%** gate.
- Agartha's worst generation-stage p95 was **17.47 ms** for noise, below the **20 ms** limit.
- Median per-run chunk p95 was **47.57 ms** for Agartha and **46.52 ms** for vanilla.
- Median sampled heap peak was **3.77 GB** for Agartha and **3.12 GB** for vanilla.

Seed `24680` had the narrowest margin at **80.4%** of its vanilla median, below 85% on its own, because vanilla runs fastest on that seed. The suite passes on the overall median ratio. [Benchmark history](docs/Benchmark%20History.md#pre-alpha-012-release-build)

The benchmark measured server-side world generation on Linux with an AMD Ryzen 5 7600X, Java 25.0.5.1, and NeoForge 26.1.2.129. Each run measured a 33×33 chunk region with a 4 GiB JVM heap and four active processors.

### To Test Performance on your setup

- Create a fresh world for terrain and world-generation tests; existing chunks will not be regenerated.
- Add render distance and simulation distance gradually. Custom terrain and cave systems can be more expensive than vanilla generation.
- Use the vanilla renderer for baseline testing. Sodium and the optional extras can be added with `-PwithExtras=true`, but the full LOD stack is a separate test setup.
- LOD testing is isolated under `tools/lod-instance/` and is not bundled into normal builds. Voxy, Foxy, Iris, and their pinned dependencies are not runtime dependencies of Agartha. LOD work has no started yet.
- Run `tools/benchmark_worldgen.sh --smoke` for a quick benchmark smoke check, or `tools/benchmark_worldgen.sh --full` for the canonical headless world-generation suite. Add `--repetitions N` to `--full` to run each seed N times (default 3) and reduce run-to-run variance. Java 25 and a sufficiently provisioned machine are required.
- Full acceptance runs are recorded in [the benchmark history](docs/Benchmark%20History.md).
- Run `./gradlew test` for the biome-generation test suite in `src/test/` (part of `./gradlew build`; about 10 seconds). It checks the dimension's climate entries and biome files, feature order across biomes, and biome selection: the ocean, coast and inland bands, the cave layers, the extreme-terrain guards, the temperature fallback and the coast cliff margin. It also loads every recipe with the game's codec, checks that ingredients and results exist, that no two crafting recipes share the same inputs, and that every recipe has a recipe-book unlock advancement (run `dev/generators/generate_recipe_advancements.py` after adding, renaming or removing a recipe). It runs on the real data files without starting a world, so run it after every biome or climate change.

## Shaderpacks

Tested  with complimentory reimagined. Glowing ores and waving textures work. The custom skybox andcorrect day/night cycle/lighting and the maw portal **should** work in any shader pack, a few representative shader packs have been briefly tested.

### Worldgen screenshots

Run this from a graphical desktop with Java 25 to generate 24 named PNGs in `SampleScreenshots/`. The vanilla, Complementary Reimagined, and Distant Horizons plus Complementary Reimagined modes each pick eight biomes and capture them across day and night. Each mode uses its own random seed to choose and generate the biomes. The seed is recorded in its PNGs. The profiles disable Minecraft's vanilla clouds and Complementary's cloud layer while retaining Agartha's custom sky.

```bash
tools/sample_screenshots.py --instance /path/to/26.1.2/minecraft
```

Use the Minecraft game directory containing the NeoForge Iris, Sodium, and Distant Horizons JARs in `mods/` and the Complementary Reimagined ZIP in `shaderpacks/`. The script starts temporary single-player clients. It waits for the chunks in view to load and for their terrain meshes to be built. The Distant Horizons profile also waits for generated terrain data within its 20-chunk radius. Use `--seed` once per selected mode to replay particular worlds, or add `--mode vanilla --only inland_jagged_peaks` for a single test capture.

To shrink captures for upload sites with a size limit, run `tools/compress_screenshots.py SampleScreenshots/`. It keeps each file as a PNG just under 2 MB and copies the originals to a backup folder first. It requires Pillow. Use `--dry-run` to preview the changes.

### Other tools

Scripts that regenerate checked-in resources live in [`dev/generators/`](dev/generators/). Run them when changing the resources they own.

- `dev/generators/generate_recipe_advancements.py` writes the hidden advancements that put each recipe in the recipe book once the player picks up a key ingredient, and removes ones for deleted recipes. Run it after adding, renaming or removing a recipe; `./gradlew test` fails if one is missing.
- `tools/feature_order.py --check` (or `--write`) keeps biome feature lists in an order compatible with vanilla. Minecraft refuses to load the dimension if two biomes list shared features in contradicting orders. Run it after editing a biome's features. It needs one Gradle build first, for the patched Minecraft JAR.

## Load a packaged test build
1. Build with Java 25: `./gradlew build`.
2. Create a separate Minecraft 26.1.2 instance with NeoForge 26.1.2.129, and configure its launcher to use Java 25.
3. Copy `build/libs/agartha-26.1.2-0.1.2-pre-alpha.jar` into that instance's `mods` folder. Use the regular `.jar`, not the `-sources.jar`.
4. Install [GeckoLib 5.5.2 for NeoForge 26.1.2](https://modrinth.com/mod/geckolib/version/xfVfPcoC) in the same `mods` folder. The Fabric build is not compatible.
5. Launch the instance and create a fresh world for terrain tests. Existing chunks will not be regenerated.
6. Enable cheats (or use a game-master account) to run `/agartha tp`, `/agartha find <biome>` for any Agartha biome, or `/agartha find polar_maw` after exploring nearby Overworld terrain.

Polar Maw candidates are chosen from the world seed so the Polar Compass can find them before their chunks generate. The Overworld checks one chunk in 360 for natural Maws in snowy and icy land biomes. Agartha checks one chunk in 400 for natural Maws in the Frostspire Ranges. Terrain, village, and spawn-distance checks still apply where relevant. `/agartha find polar_maw` searches nearby loaded chunks, and the Polar Compass also finds unexplored Maws.

For the official launcher, use the launcher's game directory `mods` folder (typically `~/Library/Application Support/minecraft/mods` on macOS, `%AppData%\.minecraft\mods` on Windows, or `~/.minecraft/mods` on Linux). For Prism Launcher or another multi-instance launcher, use that instance's own `mods` folder.

## LOD mod support
Distant horizons is tested and validated with and without complementory reimagined shaders.
No other LODs mod support is  implemented or tested yet.


## Branches
`main` targets 26.1.2 only. Later drops go on `port/<mc version>`.

## Contributing

See the [contributing guide](CONTRIBUTING.md) to report bugs, request features, submit builds, or open a pull request through GitHub.

## License

MCAgartha is licensed under the [MIT License](LICENSE).
