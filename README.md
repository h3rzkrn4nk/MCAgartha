# Agartha: The Hollow Realm

Minecraft 1.21.1, NeoForge 21.1.268, Java 21, Gradle 9.1+, ModDevGradle. Singleplayer first.

**Alpha 1.1.0.1 for Minecraft 1.21.1 is the second backport build of Agartha.** It ports the 1.1.0.0-alpha content from `main` (the dream trials and the Guardian of the Threshold prototype, on top of Alpha 0.2.2), with playtest fixes. Read the [1.21.1 release notes](docs/releases/Release%20Notes%201.1.0.1%20-%201.21.1.md) for content, compatibility changes and known limitations.

Development prioritizes **Minecraft 26.1.2**. Backports will release only at larger milestones, with approximately **1–2 builds per major release phase** (Alpha, Beta, the 1.0 release, and similar milestones). Expect backports to lag behind ongoing development; this is a milestone release schedule, not a build-for-build update schedule.

Use a new world for this build; the 26.1.2 version uses newer registry and save formats. See the [port notes](docs/planning/port-1.21.1-handoff.md) for conversion details and verification status.

Automated testing has been performed for this backport, and core mechanics have been tested manually in Creative mode. These checks do not constitute exhaustive Survival progression or multiplayer testing.

## First run
1. Generate the wrapper if `gradlew` is missing: `gradle wrapper --gradle-version 9.1.0`
   (or copy it from the 1.21.1 MDK).
2. The baseline GeckoLib version is pinned in `gradle.properties`; fill the optional extra mod versions there only when using `-PwithExtras=true`.
3. `./gradlew runClient` (add `-PwithExtras=true` for Sodium, FTB Quests, Jade, JEI).

## Tasks
| Task | Purpose |
| --- | --- |
| `runClient` | Daily driver, vanilla renderer |
| `runData` | Datagen into `src/generated/resources` (committed; CI fails on a diff) |
| `build` | Jar named `agartha-1.21.1-<version>.jar` |

Current version: **1.1.0.1-alpha** backported to Minecraft 1.21.1 on the `1.21.1-port` branch: the GitHub development build **1.1.0.1-alpha-d** and the Modrinth/CurseForge pre-release snapshot **1.1.0.1-alpha-prs** (`1.1.0.1-alpha-p` in private builds). On Minecraft 26.1.2 the same content is published as the GitHub development build **1.1.0.0-alpha-d** and the Modrinth/CurseForge pre-release snapshot **1.1.0.0-alpha-prs**. The previous 1.21.1 backport was **Alpha 0.2.2** (`alpha-0.2.2-dev`). Use [CHANGELOG_d.md](CHANGELOG_d.md) for GitHub-facing development history, and [CHANGELOG_r.md](CHANGELOG_r.md) for public releases and pre-releases.

## Current State

Agartha is playable as an Alpha world-generation and traversal project. The main playable path currently includes the Hollow Realm dimension, rare Polar Maws, Maw and Crustglass entry routes, the Threshold crossing, the Agartha landing area, the Polar Compass, 56 Agartha surface and cave biomes, custom terrain, a leyline network, the custom sun and sky, biome-specific atmosphere, and debug commands for travel and validation.

Current implementation:

- Dimension, crossing, Maw generation, return attachment, and companion/elytra transfer paths
- Polar Compass that points to the nearest Polar Maw, and Vael tool, armour, smelting and wood recipes.
  Vael axes, hoes and shovels support their vanilla right-click actions.
- Winged Vael Chestplate (a Vael chestplate crafted with an elytra), and enchanted Vael gear that glows
- Custom surface and cave terrain with climate-based biome selection and separate ocean/coast/inland routing
- Leylines: a seed-hashed network of glowing lines and standing-stone nodes that shapes the vegetation around it
- Deepwheat farming (seeds and harvest), Deep Bread, and edible Coconut Halves
- Biome fog that shader packs keep in the hazy biomes, including with Distant Horizons, and a fog-veiled horizon in those biomes
- A Crustglass world floor in both dimensions that can be mined and fallen through to the other dimension
- Fixed-position Black Sun sky with the vanilla day/night light cycle and optional reduced-motion-compatible crossing visuals
- Biome resources, flora, ores, structures, and generated terrain resources under active development
- Seed validation, world-generation benchmarking, and a separate Voxy/Foxy/Iris LOD test setup
- Vril magic prototype (since the alpha-0.2.1-dev pre-release, being playtested): a Spiritwood Staff and a glyph
  wheel (`C`), eight glyphs, the Keeper and Hollow Paths, attunement, the Kindling ritual at leyline-node
  Wayshrines, shrine meditation, Vril crystals, and the first corruption stage. See the [design document](docs/general/Agartha%20Design%20Document.md#6-vril-magic)
  and the [magic system guide](docs/magic/Vril%20Magic%20System.md).
- Content prototype (alpha-0.2.2-dev, being playtested): chapter 3 "The Keepers" with Elder Ilsa and a
  journal (`J`), spirit deer and the Hollowed, Vael Wayshrine sites and Abandoned Vael Outposts, the
  Wayfarer Path, the Spirit Skiff and the Vril Steed.
- Unreleased [Guardian boss prototype](docs/releases/Guardian%20Prototype%20Notes.md): sleep-triggered
  Air, Mirror, Fire and Water trials followed by the Guardian of the Threshold. Functional core
  mechanics with **placeholder arenas/assets**; in-game acceptance remains pending.

Current limitations:

- In-game verification of all biome, cave, ocean, and Maw combinations is incomplete
- Multiplayer support exists for individual crossing but completely untested, not a priority yet
- Performance and shader behavior vary by hardware and modpack; worldgen and LODs are still being profiled
- Alpha saves and worlds may require fresh generation after updates

Subject to change:

- Textures (most will get changed as they are placeholder/reference for now)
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
- Vael Ore gear, Lanternfruit farming and more Deepwheat recipes, crafting, ritual items, lore tablets, and faction reputation
- Final original music and custom sound design, shaders, balance, performance optimization, compatibility, multiplayer testing, modpack testing, documentation, and translation

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Prototype | Maw entry and playable surface | Done |
| 2. Vertical slice | Sky, Maws, and three playable biomes (attunement moved to phase 4) | Done |
| 3. World and biomes | All biomes, climate, terrain, features, caves, ocean fill, and Maw atmosphere  in a somewhat final stage  | In progress |
| 4. Magic prototype | Attunement, glyph UI, two Paths, one ritual, corruption stage one, and solo balance | In progress: implemented, in-game playtest and solo balance pending |
| 5. Content prototype | Mount, representative creatures, one structure, and a playable quest slice | Planned |
| 6. Magic implementation | Remaining magic and progression, multiplayer, and balance | Planned |
| 7. Structures | Planned structures, loot, and biome landmarks | Planned |
| 8. Narrative and content | Remaining chapters, NPC dialogue, three bosses, and three endings, replacing/reworking placeholder text from phase 5 | Planned |
| 9. Release polish | Audio, balance, performance, replacing/reworking textures, compatibility, modpacks, documentation, and translations | Planned |

[Documentation](docs/README.md) · [TODO](docs/planning/TODO.md) · [Planned content](docs/structures/PLANNED.md) · [Ideas](docs/planning/IDEAS.md) · [Lore](docs/story/LORE.md) · [Issues](docs/planning/ISSUES.md)

## Version numbering

- Minecraft 26.1.2 is the primary development target; this branch is the Minecraft 1.21.1 backport.
- Backports release only at larger milestones: approximately 1–2 builds per major release phase, such as Alpha, Beta and full release. Backports may lag behind the current development branch.
- Use `major.minor.patch.index-stage-channel`; increment the fourth index for development patch builds.
- Alpha builds use `1.x.y.z-alpha-<channel>`; the current build is `1.1.0.0-alpha` (`-p` private, `-d` on GitHub, `-prs` on Modrinth and CurseForge). The stable Alpha release will ship with a bumped patch number.
- Public pre-release snapshots use `-prs`, for example `1.1.0.0-alpha-prs`.
- General-purpose snapshots use `-s`, for example `1.1.0.0-alpha-s`.
- Beta development starts at `2.0.0.1-beta-d`; Beta releases at `2.0.0.0-beta-r`.
- Full development starts at `3.0.0.1-full-d`; the first full release is `3.0.0.0-full-r`.
- Channels: `p` for private builds, `d` for public GitHub development, `prs` for public pre-release test builds, `r` for official stable releases, and `s` for general-purpose snapshots.
- `p` builds remain private; `d` builds go to public GitHub only; `prs` and `r` go to public GitHub for source/release plus Modrinth/CurseForge; `s` builds are general public or private snapshots and may be distributed when appropriate.
- Pre-Alpha begins during the world and biome phase; Alpha follows the content prototype and ends after its release gates; Beta spans magic completion through narrative completion; full release follows final polish.
- Jar filenames include the Minecraft version and complete build identifier.
- The new scheme started on 2026-12-06 with private build `1.0.0.1`. Earlier `alpha-0.2.x-dev` releases keep their names.
- `alpha-0.2.3`, which would have been the next release number under the old scheme, was folded into `1.1.0.0-alpha` together with several other additions. After playtesting, the stable Alpha release will ship with a bumped patch number, and then Beta development begins.
- Public builds may skip build numbers that stayed private. A snapshot freezes one private source state and records its commit or build identifier in its release notes or jar metadata.
- Later Minecraft releases use `port/<mc-version>` branches.

### Commit tagging

Run `tools/tag_version.sh` after a committed build bump. It creates:

- An exact annotated build tag containing the entire version, such as `v1.1.0.0-alpha-p`.

The exact tag is immutable and can point to only one commit. Optional `--push` pushes the exact tag to `origin`; use `--remote <name>` to select another remote.

```bash
./tools/tag_version.sh
./tools/tag_version.sh --push
```

## Explore Agartha

Agartha is a hollow tropical inner world beneath the polar ice. Travel outward from your first Maw to discover snowbound peaks, fog forests, warm oceans, crystal caves, wild wetlands, volcanic ranges, and the disorienting depths of the Dreaming regions.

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
| Hot and volcanic | Sunscorch Scrub, Ember Basin, Ember Canyon, Volcano (cones from small cinder cones to giant calderas) |
| Caves and Dreaming | Azure Caverns, Dreaming Deep, Understory, Dreaming Expanse |
| Agartha versions of vanilla biomes | Snowy Taiga, Taiga, Old Growth Spruce Taiga, Grove, Windswept Hills, Plains, Forest, Birch Forest, Savanna, Wooded Badlands, Sparse Jungle, Mangrove Swamp |

The 56 Agartha biomes listed above include 12 adaptations of vanilla biomes. The dimension also uses four vanilla biomes: Badlands, Desert, Snowy Slopes, and Stony Peaks. In Agartha, their forests are mostly Agartha tree families, with some vanilla trees mixed in. Many trees are Vael- or Amber-laced, with glowing veins in their logs and leaves; laced blocks drop themselves when mined with Silk Touch. Vanilla structures such as villages do not generate in Agartha.

The climate and terrain blend gradually at biome borders. Shores ease from ocean to land, and some rare regions contain unique resources or structures (planned). Under land, the caves are shared about evenly between three biomes: the Understory in the deep layer (below about Y 52), Azure Caverns in the high layer (about Y 56–92), and the Dreaming Deep in connected pockets through both.

Water in the Sadistic Swamp is toxic and poisons players in it. The Icy Seas freeze in floes rather than one sheet. Hot springs, from shallow terraces to deep basins and clusters of pools joined by stepped streams, one or two blocks wide, with grassy and mossy rims, steam, bubble and splash; higher pools, including neighbouring springs, spill down into lower ones, and their water slowly heals (Regeneration I).

### Leylines

Lines of pooled Vril cross Agartha between seed-chosen nodes, about one every 4,000 blocks, joined by lines about 60 blocks wide, with wide gaps between lines. They are found by following the land as it grows lusher: over about 1,200 blocks towards a line, vegetation thickens and trees grow more often laced and larger. They read as lush, glowing bands through the land:

- On and near a line, every tree with a laced form grows laced and larger; off the lines laced and large trees grow rarer with distance, smoothly down to 1 in 20 laced far away. Also on and near a line, plants grow two to three times as densely and into their tall forms, and glowing flora and, very rarely, Vril crystal break through, and deepwheat grows up to about 3.5 times as fast. Away from the lines, vegetation thins with distance, to scattered trees far from any line (the Verdant Canopy stays lush).
- Vril crystal breaks through natural ground only, never on top of plants or mushrooms.
- Each node holds a ring of standing stones, with no trees within 18 blocks, around a small Vril well rimmed with sun inlays.
- `/agartha find leyline` and `/agartha tp leyline` find or teleport to the nearest line; `leyline_node` targets the nearest node. The debug target `leyline_far` finds the point within about 4,000 blocks furthest from every line.
- Violet sparks drift up thickly around nodes and sparsely along lines.
- The air over a line is clear: biome fog and atmosphere particles fade out there.
- Dead Vael Roots under a line, down into the Understory, are laced.

Each node also holds a Wayshrine, the centre of the Vril magic prototype; leylines strengthen the Power modifier and rituals. The Polar Compass hum is still planned.

### Food and farming

Deepwheat grows wild in the Verdant Canopy. Plant Deepwheat Seeds on farmland; like wheat, the crop needs water nearby to grow. A ripe crop drops Deepwheat and more seeds. Three Deepwheat bake into Deep Bread. Coconut clusters on palms drop 1–3 coconuts, and a coconut splits into two edible Coconut Halves.

Vanilla monsters are blocked from spawning automatically in Agartha, including from spawners. Passive wildlife still spawns, and players can summon monsters with commands or spawn eggs.

## Cross the Threshold

A Polar Maw is the main route beneath the ice. Rare, widely spaced Maws generate in cold Overworld regions and are marked by a dim blue entrance, and an open shaft down to the seam. The Maw crossing is currently somewhat polished (should only need sound design, small placement tweaks and minor behavior tweaks).

1. *Planned:* find abandoned explorer camps in the Overworld that point toward the poles.
2. Craft a **Polar Compass** (a compass surrounded by 4 packed ice and 4 snowballs) and follow it to the nearest Polar Maw within 4,096 blocks. It spins when no Maw is that close, which is common: Maws are very rare (see below). Inside Agartha it points to the Maw hub, your way home.

3. Enter the Maw or use Elytra and firework rockets to descend toward the Crustglass iris.
4. Cross the trigger layer beneath the return platform. The fall slows, the Threshold fills with mist and drifting light, and the camera turns before you arrive in Agartha.
5. The destination is a mirrored Maw hub in the Frostspire Ranges. From there, leave upward toward the surface or return through the paired Maw.

At the bottom of every Maw, the seam is a window: looking down, you see the view from the other side's return pad up its Maw to the sky. Maws that open wide at the bottom show a window as wide as their opening. This works with shader packs too. Maw shafts are clear of fog; it only closes in during the crossing. With `seam_portal` turned off in `agartha-client.toml`, the seam shows a flat painting instead.

You can also cross by mining through the world floor, which is Crustglass in both dimensions (the Overworld's bedrock generates as Crustglass). Crustglass requires a diamond-tier or better pickaxe. Falling through a mined hole lands you in an open, dry cave low in the other dimension near the same coordinates. Elytra flight, leashed animals, tamed companions, and mounts follow through the crossing. Returning by Maw or other repeat/ritual routes is shorter after the first crossing. Death, logout, and normal respawn rules apply if a crossing is interrupted.

The public crossing supports reduced-motion settings and multiplayer. Players cross individually, and tamed companions remain with them.

## Performance

Agartha is in Alpha, so generation cost, memory use, render performance, and large-world behavior will vary as biomes, structures, entities, magic, and networking are completed.
There will be additional optimization work done before the full release, this section is just to prevent excessive performance degradation.
The benchmark history records full acceptance runs for releases and development builds.

### Benchmark snapshot

Alpha 1.1.0.0 generated a median of **43.58 chunks/s** across 15 Agartha runs, **103.1%** of the **42.27 chunks/s** vanilla Minecraft 26.1.2 baseline measured in the same five-pass suite. All 30 runs completed without warmup or measured chunk failures.

| Seed (five runs each) | Agartha median chunks/s | Vanilla median chunks/s | Agartha / vanilla |
| --- | ---: | ---: | ---: |
| `12345` | 41.84 | 40.14 | 104.2% |
| `24680` | 47.12 | 47.65 | 98.9% |
| `37015` | 43.58 | 42.27 | 103.1% |

Noise had the highest generation-stage p95 at **14.39 ms**, below the 20 ms limit. Median per-run chunk p95 was **39.00 ms** for Agartha and **46.82 ms** for vanilla. Median sampled heap peaks were **3.78 GB** and **3.13 GB**, respectively. [Benchmark history](docs/testing/Benchmark%20History.md#alpha-1100-alpha-p)

The benchmark measured server-side world generation on Linux with an AMD Ryzen 5 7600X, Java 25.0.5.1, and NeoForge 26.1.2.129. Each run measured a 33×33 chunk region with a 4 GiB JVM heap and four active processors.

### To Test Performance on your setup

- Create a fresh world for terrain and world-generation tests; existing chunks will not be regenerated.
- Add render distance and simulation distance gradually. Custom terrain and cave systems can be more expensive than vanilla generation.
- Use the vanilla renderer for baseline testing. Sodium and the optional extras can be added with `-PwithExtras=true`, but the full LOD stack is a separate test setup.
- LOD testing is isolated under `tools/lod-instance/` and is not bundled into normal builds. Voxy, Foxy, Iris, and their pinned dependencies are not runtime dependencies of Agartha. LOD work has not started yet.
- The historical performance suite uses `tools/benchmark_worldgen.sh --smoke` or `--full`. These are benchmarks, separate from functional validation, and the recorded 26.1.2 results above do not establish this backport's performance.
- Full acceptance runs are recorded in [the benchmark history](docs/testing/Benchmark%20History.md).
- Run `./gradlew test` for the biome-generation test suite in `src/test/` (part of `./gradlew build`; about 10 seconds). It checks the dimension's climate entries and biome files, feature order across biomes, and biome selection: the ocean, coast and inland bands, the cave layers, the extreme-terrain guards, the temperature fallback and the coast cliff margin. It also loads every recipe with the game's codec, checks that ingredients and results exist, that no two crafting recipes share the same inputs, and that every recipe has a recipe-book unlock advancement (run `dev/generators/generate_recipe_advancements.py` after adding, renaming or removing a recipe). It runs on the real data files without starting a world, so run it after every biome or climate change.

### Functional validation on 1.21.1

Use Java 21. The headless validator creates disposable worlds and saves commands, logs and JSON reports under `run/validation/`:

```bash
python3 tools/validate_seed.py 12345 all 2 24000 --full
```

`--full` enables functional biome, climate, cave, sapling, leyline, farming, Crustglass, structure, shrine, compass and geyser checks; it does not run benchmarks. Repeat for seeds `24680`, `37015`, `48150` and `59285`. A biome reported as not found is untested. Inspect the JSON findings as well as the process exit status. The suite freezes its compiled runtime and splits checks into separate worlds to bound memory use; only the Overworld-specific checks require normal Overworld terrain. Use `--resume /absolute/path/to/suite` to continue an interrupted suite with its original frozen build.

Camera and loading-screen behaviour require a graphical client. This opt-in check uses its own disposable world and checks visible Maw descent, flip and arrival in both directions:

```bash
AGARTHA_CROSSING_CHECK="$PWD/build/port-validation/crossing-camera-check" ./gradlew runClient
```

Glyph-wheel rendering, selection and saved-spell binding can be checked at GUI scales 2 and 3:

```bash
AGARTHA_GUI_CHECK="$PWD/build/port-validation/glyph-wheel-check" ./gradlew runClient
```

## Shaderpacks

Tested with Complementary Reimagined. Glowing ores and waving textures work. The custom skybox, the correct day/night cycle and lighting, and the Maw portal **should** work in any shader pack; a few representative shader packs have been briefly tested.

The fog of the Dreaming Deep, Dreaming Expanse, Azure Caverns, Mistwood and Foggy Hills reaches shader packs in each biome's own colour and distance, also with Distant Horizons. Packs that fade fog through the Darkness effect show it as a fade to black rather than the biome colour.

The Astral realm of the dream trials keeps its own dark End sky (black in the Guardian fight) instead of the pack's End sky, and each trial's fog reaches the pack at about its own distance and colour. In the Mirror trial the pack's bright End lighting is dimmed before the first mirror.

In Agartha's hazy biomes the sky near the horizon fades into the fog colour (up to a little above eye level), with or without a shader pack; the Biome Fog setting turns it off.

### Worldgen screenshots

Run this from a graphical desktop with Java 21 to generate 24 named PNGs in `SampleScreenshots/`. The vanilla, Complementary Reimagined, and Distant Horizons plus Complementary Reimagined modes each pick eight biomes and capture them across day and night. Each mode uses its own random seed to choose and generate the biomes. The seed is recorded in its PNGs. The profiles disable Minecraft's vanilla clouds and Complementary's cloud layer while retaining Agartha's custom sky.

```bash
tools/sample_screenshots.py --instance /path/to/1.21.1/minecraft
```

Use the Minecraft game directory containing the NeoForge Iris, Sodium, and Distant Horizons JARs in `mods/` and the Complementary Reimagined ZIP in `shaderpacks/`. The script starts temporary single-player clients. It waits for the chunks in view to load and for their terrain meshes to be built. The Distant Horizons profile also waits for generated terrain data within its 20-chunk radius. Use `--seed` once per selected mode to replay particular worlds, or add `--mode vanilla --only inland_jagged_peaks` for a single test capture.

To shrink captures for upload sites with a size limit, run `tools/compress_screenshots.py SampleScreenshots/`. It keeps each file as a PNG just under 2 MB and copies the originals to a backup folder first. It requires Pillow. Use `--dry-run` to preview the changes.

### Other tools

Scripts that regenerate checked-in resources live in [`dev/generators/`](dev/generators/). Run them when changing the resources they own.

- `dev/generators/generate_recipe_advancements.py` writes the hidden advancements that put each recipe in the recipe book once the player picks up a key ingredient, and removes ones for deleted recipes. Run it after adding, renaming or removing a recipe; `./gradlew test` fails if one is missing.
- `dev/generators/generate_leyline_trees.py` writes the larger, more laced `_large` shapes that trees grow into on leylines. Run it after changing a laced tree.
- `dev/generators/generate_vril_crystal_end.py` draws Vril crystal's top and bottom face (the side vein as a +) from its side texture.
- `dev/generators/generate_crop_foods.py` draws the Deepwheat, Deepwheat Seeds, Deep Bread and Coconut Half item textures.
- `tools/validate_seed.py <seed> <biome> [radius] [search radius]` surveys a biome in a disposable headless world. `--leylines` adds vegetation on and off a leyline around a forested node and at the point furthest from the lines; `--deepwheat` counts wild deepwheat and grows test crops; `--crust` checks the Overworld's Crustglass floor and the cave landings for falls through it.
- `tools/feature_order.py --check` (or `--write`) keeps biome feature lists in an order compatible with vanilla. Minecraft refuses to load the dimension if two biomes list shared features in contradicting orders. Run it after editing a biome's features. It needs one Gradle build first, for the patched Minecraft JAR.

## Load a packaged test build
1. Build with Java 21: `./gradlew build`.
2. Create a separate Minecraft 1.21.1 instance with NeoForge 21.1.268, and configure its launcher to use Java 21.
3. Copy `build/libs/agartha-1.21.1-1.1.0.1-alpha-p.jar` (the name follows `release_channel` in `gradle.properties`) into that instance's `mods` folder. Use the regular `.jar`, not the `-sources.jar`.
4. Install [GeckoLib 4.9.6 for NeoForge 1.21.1](https://modrinth.com/mod/geckolib/version/k7D9pAsm) in the same `mods` folder. The Fabric build is not compatible.
5. Launch the instance and create a fresh world for terrain tests. Existing chunks will not be regenerated.

6. Enable cheats (or use a game-master account) to run `/agartha tp`, `/agartha find <biome>` for any Agartha biome, `/agartha find leyline`, `leyline_node` or `leyline_far`, or `/agartha find polar_maw` after exploring nearby Overworld terrain.

Agartha's client settings (atmosphere particles, sky, biome fog, shader-pack fog, crossing effects, seam window, leyline sparks) are under Mods → Agartha → Config, or in `config/agartha-client.toml`.

Polar Maw candidates are chosen from the world seed so the Polar Compass can find them before their chunks generate. The Overworld checks one chunk in 23,040 for natural Maws (roughly one Maw for every 16 snowy biome areas) in snowy and icy land biomes. Agartha checks one chunk in 23,040 for natural Maws in the Frostspire Ranges, as rare as the Overworld. Terrain, village, and spawn-distance checks still apply where relevant. `/agartha find polar_maw` searches nearby loaded chunks, and the Polar Compass also finds unexplored Maws.

For the official launcher, use the launcher's game directory `mods` folder (typically `~/Library/Application Support/minecraft/mods` on macOS, `%AppData%\.minecraft\mods` on Windows, or `~/.minecraft/mods` on Linux). For Prism Launcher or another multi-instance launcher, use that instance's own `mods` folder.

## LOD mod support
Distant Horizons has not yet been verified on this Minecraft 1.21.1 backport. The radiant sky and seam portals have been checked with the vanilla renderer and with Iris 1.8.12, Sodium 0.6.13 and Complementary Reimagined r5.10.1.
No LOD mod compatibility is confirmed for this backport build.


## Branches
`main` targets Minecraft 26.1.2, which remains the development priority.

`1.21.1-port` holds the Minecraft 1.21.1 backport, currently 1.1.0.1-alpha (first backport: Alpha 0.2.2). It merges `main` and converts the result with `tools/port_to_1_21_1.py`. Backports receive milestone builds only, approximately 1–2 per major release phase (Alpha, Beta, full release). Later Minecraft ports use `port/<mc version>` branches.

## Contributing

See the [contributing guide](CONTRIBUTING.md) to report bugs, request features, submit builds, or open a pull request through GitHub.

## License

MCAgartha is licensed under the [MIT License](LICENSE).
