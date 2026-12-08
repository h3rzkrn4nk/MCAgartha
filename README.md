# Agartha: The Hollow Realm

NeoForge 26.1.2, Java 25, Gradle 9.1+, ModDevGradle. Singleplayer first.

## Requirements

- Minecraft 26.1.2, NeoForge 26.1.2.129, Java 25
- Required: [GeckoLib 5.5.2 for NeoForge 26.1.2](https://modrinth.com/mod/geckolib/version/xfVfPcoC)
- Optional: **Curios API** 15.0.0+26.1.2. With it, the Vril Gauntlet can be worn in a Curios hands slot instead of the off hand. Agartha works without it.

Client settings (atmosphere particles, sky, biome fog, shader-pack fog, crossing effects, seam window, leyline sparks) are under Mods → Agartha → Config, or in `config/agartha-client.toml`. With cheats enabled, `/agartha tp`, `/agartha find <biome>`, `/agartha find leyline` (or `leyline_node`, `leyline_far`) and `/agartha find polar_maw` help with testing.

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

Current version: **2.0.7.0-beta**, published as the GitHub development build **2.0.7.0-beta-d**. The latest Modrinth/CurseForge build is the pre-release snapshot **1.1.0.1-alpha-prs**. Use [CHANGELOG_d.md](CHANGELOG_d.md) for GitHub-facing development history, and [CHANGELOG_r.md](CHANGELOG_r.md) for public releases and pre-releases.

## Current State

Agartha is playable as a Beta development build (**2.0.7.0-beta-d**). The main playable path currently includes the Hollow Realm dimension, rare Polar Maws, Maw and Crustglass entry routes, the Threshold crossing, the Agartha landing area, the Polar Compass, 56 Agartha surface and cave biomes, custom terrain, a leyline network, the custom sun and sky, biome-specific atmosphere, Vril magic with a shrine for each Path, the first large structures, and debug commands for travel and validation.

Current implementation:

- Dimension, crossing, Maw generation, return attachment, and companion/elytra transfer paths. Agartha's build limit is
  Y 767: terrain uses the lower 384 blocks, the rest is sky for floating structures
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
- Vril magic (Beta, being playtested): a Spiritwood Staff and a glyph wheel (`C`), 68 glyphs, four Paths (Keeper,
  Hollow, Wayfarer, Seeker) with five tiers, spell levels and Mastery, meditation, Vril crystals, relic tablets and corruption. Each Path has its own
  shrine (Wayshrine, Hollow Altar, Waystone, Star Lens) woken by a ritual, with seven more rituals, Path passives,
  faction standing, focuses including the Vril Gauntlet, and lesson dreams. See the
  [2.0.6.2 release notes](docs/releases/Release%20Notes%202.0.6.2-beta-d.md) and the
  [2.0.7.0 release notes](docs/releases/Release%20Notes%202.0.7.0-beta-d.md).
  How the magic works is described in the [Vril Magic System guide](docs/magic/Vril%20Magic%20System.md).
- Structures (11 of 37 planned): Vael Wayshrine sites, Hollowed shrine ruins, Wayfarer and Seeker camps, Abandoned
  Vael Outposts, leyline node rings, Polar Maws, the dream arenas, and new in 2.0.7.0 the floating Seeker Observatory,
  the Castle in the Sky (built by theio25, used with permission) and the Jungle Temple (built by BlockyNights).
  Most containers in the new structures are still empty, and the floating ones need a way to fly.
- Content prototype (alpha-0.2.2-dev, being playtested): slice of chapter 3 "The Keepers" with Elder Ilsa and a
  journal (`J`), spirit deer and the Hollowed, Vael Wayshrine sites and Abandoned Vael Outposts, the
  Wayfarer Path, the Spirit Skiff and the Vril Steed.
- [Guardian boss prototype](docs/releases/Guardian%20Prototype%20Notes.md) (Beta, being playtested): sleep-triggered
  Air, Mirror, Fire and Water trials followed by the Guardian of the Threshold, which unlocks the fourth Path tier.
  Functional core mechanics with **placeholder arenas/assets**.

Current limitations:

- In-game verification of all biome, cave, ocean, and Maw combinations is incomplete
- Multiplayer support exists for individual crossing but completely untested, not a priority yet; the dreams are built for one player
- Performance and shader behavior vary by hardware and modpack; worldgen and LODs are still being profiled
- Beta saves and worlds may require fresh generation after updates; back up worlds before updating. New structures
  appear only in chunks that haven't been generated yet
- Factions, NPCs beyond Elder Ilsa, quests and the story beyond a short slice of chapter 3 are not in the game yet

Subject to change:

- Textures (most will get changed as they are placeholder/reference for now)
- Biome/worldgen/cave finetuning
- Tree types
- Vanilla Biomes fleshing out worldgen may or may not stay/get replaced/customized


## Planned content

Agartha is planned as a 15 to 25 hour solo/small-server survival-adventure.

| Area | In the game now | Still planned |
| --- | --- | --- |
| World | 56 Agartha biomes, caves, leylines, Maws, the Threshold crossing | Dreaming Ocean, more terrain and cave tuning |
| Overworld story | Polar Maws and the Polar Compass | Explorer camps, logs and clues that lead you there |
| Magic | Four Paths (Keeper, Hollow, Wayfarer, Seeker), 68 glyphs, shrines, rituals, attunement, corruption, focuses, lesson dreams | Balance, the remaining progression that depends on quests |
| Structures | 11 of 37 | The other 26, including a settlement for each of the four factions |
| Story and NPCs | Elder Ilsa and a short slice of chapter 3, faction standing | The factions and their people, the remaining chapters, three endings |
| Bosses | Guardian of the Threshold (prototype) | 4 to 5 bosses planned |
| Creatures and travel | Spirit deer, the Hollowed, Vril Steed, Spirit Skiff | More creatures and enemies, Lantern Drifters, Rune-Carpets, a Great Sky-Whale, Rising Stairs |
| Gear and farming | Vael gear, Deepwheat, Coconuts, relic tablets | Lanternfruit farming, more recipes and lore tablets |
| Polish | First world-generation optimization | Final music and sound, textures, shaders, compatibility, multiplayer and modpack testing, translation |

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Prototype | Maw entry and playable surface | Done |
| 2. Vertical slice | Sky, Maws, and three playable biomes (attunement moved to phase 4) | Done |
| 3. World and biomes | All biomes, climate, terrain, features, caves, ocean fill, and Maw atmosphere | In progress: implemented; in-game verification and tuning remain |
| 4. Magic prototype | Attunement, glyph UI, first Paths and ritual, corruption, solo balance | Done: extended in phase 6 |
| 5. Content prototype | Mount, representative creatures, one structure, and a playable quest slice | Done |
| 6. Magic implementation | All four Paths, remaining magic and progression, multiplayer, and balance | In progress: shrines for every Path, rituals, focuses and lesson dreams are in; quest-gated progression, multiplayer and balance remain |
| 7. Structures | Planned structures, loot, and biome landmarks | In progress: 11 of 37 structures |
| 8. Narrative and content | NPCs, then quests and the story, bosses and three endings, replacing placeholder text from phase 5 | Started: Guardian boss prototype |
| 9. Release polish | Audio, balance, performance, textures, compatibility, modpacks, documentation, and translations | Planned |

[Documentation](docs/README.md) · [TODO](docs/planning/TODO.md) · [Planned content](docs/structures/PLANNED.md) · [Ideas](docs/planning/IDEAS.md) · [Lore](docs/story/LORE.md) · [Issues](docs/planning/ISSUES.md)

## Version numbering

Versions are `major.minor.patch.build-stage-channel`, for example `2.0.7.0-beta-d`. Alpha is `1.x`, Beta `2.x`, the full release starts at `3.0`. A higher number is always newer.

| Channel | Meaning |
| --- | --- |
| `-d` | Development build, GitHub only |
| `-prs` | Pre-release on GitHub, Modrinth and CurseForge |
| `-r` | Stable release on GitHub, Modrinth and CurseForge |
| `-s` | Snapshot of one development state |
| `-p` | Private build, not published |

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
2. Craft a **Polar Compass** (a compass surrounded by 8 snowballs) and follow it to the nearest Polar Maw within 4,096 blocks. It spins when no Maw is that close, which is common: Maws are very rare (see the end of this section). Inside Agartha it points to the Maw hub, your way home.

3. Enter the Maw or use Elytra and firework rockets to descend toward the Crustglass iris.
4. Cross the trigger layer beneath the return platform. The fall slows, the Threshold fills with mist and drifting light, and the camera turns before you arrive in Agartha.
5. The destination is a mirrored Maw hub in the Frostspire Ranges. From there, leave upward toward the surface or return through the paired Maw.

At the bottom of every Maw, the seam is a window: looking down, you see the view from the other side's return pad up its Maw to the sky. Maws that open wide at the bottom show a window as wide as their opening. This works with shader packs too. Maw shafts are clear of fog; it only closes in during the crossing. With `seam_portal` turned off in `agartha-client.toml`, the seam shows a flat painting instead.

You can also cross by mining through the world floor, which is Crustglass in both dimensions (the Overworld's bedrock generates as Crustglass). Crustglass requires a diamond-tier or better pickaxe. Falling through a mined hole lands you in an open, dry cave low in the other dimension near the same coordinates. Elytra flight, leashed animals, tamed companions, and mounts follow through the crossing. Returning by Maw or other repeat/ritual routes is shorter after the first crossing. Death, logout, and normal respawn rules apply if a crossing is interrupted.

The public crossing supports reduced-motion settings and multiplayer. Players cross individually, and tamed companions remain with them.

Polar Maw candidates are chosen from the world seed so the Polar Compass can find them before their chunks generate. The Overworld checks one chunk in 23,040 for natural Maws (roughly one Maw for every 16 snowy biome areas) in snowy and icy land biomes. Agartha checks one chunk in 23,040 for natural Maws in the Frostspire Ranges, as rare as the Overworld. Terrain, village, and spawn-distance checks still apply where relevant. `/agartha find polar_maw` searches nearby loaded chunks, and the Polar Compass also finds unexplored Maws.

## Performance

Agartha is in Beta, so generation cost, memory use, render performance, and large-world behavior will vary as biomes, structures, entities, magic, and networking are completed.
There will be additional optimization work done before the full release, this section is just to prevent excessive performance degradation.
The benchmark history records full acceptance runs for releases and development builds.

### Benchmark snapshot

Beta 2.0.7.0 generated a median of **43.82 chunks/s** across 6 Agartha runs, **100.7%** of the **43.52 chunks/s** vanilla Minecraft 26.1.2 baseline measured in the same two-pass suite, with the build limit at Y 767 and all current structures. All 12 runs completed without warmup or measured chunk failures.

| Seed (two runs each) | Agartha median chunks/s | Vanilla median chunks/s | Agartha / vanilla |
| --- | ---: | ---: | ---: |
| `12345` | 40.61 | 42.29 | 96.0% |
| `24680` | 49.70 | 49.37 | 100.7% |
| `37015` | 43.82 | 41.75 | 105.0% |

Noise had the highest generation-stage p95 at **12.88 ms**, below the 20 ms limit. Median per-run chunk p95 was **39.85 ms** for Agartha and **45.48 ms** for vanilla. Median sampled heap peaks were **3.83 GB** and **3.12 GB**, respectively. The last five-pass suite, before the build limit rose, measured **104.7%**. Chunks around a Castle in the Sky generate about 12% slower than the same area without one. [Benchmark history](docs/testing/Benchmark%20History.md#beta-2070-plus-jungle-temple-build-limit-y-767)

The benchmark measured server-side world generation on Linux with an AMD Ryzen 5 7600X, Java 25.0.5.1, and NeoForge 26.1.2.129. Each run measured a 33×33 chunk region with a 4 GiB JVM heap and four active processors.

## Shaderpacks

Tested with Complementary Reimagined. Glowing ores and waving textures work. The custom skybox, the correct day/night cycle and lighting, and the Maw portal **should** work in any shader pack; a few representative shader packs have been briefly tested.

The fog of the Dreaming Deep, Dreaming Expanse, Azure Caverns, Mistwood and Foggy Hills reaches shader packs in each biome's own colour and distance, also with Distant Horizons. Packs that fade fog through the Darkness effect show it as a fade to black rather than the biome colour.

The Astral realm of the dream trials keeps its own dark End sky (black in the Guardian fight) instead of the pack's End sky, and each trial's fog reaches the pack at about its own distance and colour. In the Mirror trial the pack's bright End lighting is dimmed before the first mirror.

In Agartha's hazy biomes the sky near the horizon fades into the fog colour (up to a little above eye level), with or without a shader pack; the Biome Fog setting turns it off.

### Other tools

Scripts that regenerate checked-in resources live in [`dev/generators/`](dev/generators/). Run them when changing the resources they own.

- `dev/generators/generate_recipe_advancements.py` writes the hidden advancements that put each recipe in the recipe book once the player picks up a key ingredient, and removes ones for deleted recipes. Run it after adding, renaming or removing a recipe; `./gradlew test` fails if one is missing.
- `dev/generators/generate_leyline_trees.py` writes the larger, more laced `_large` shapes that trees grow into on leylines. Run it after changing a laced tree.
- `dev/generators/generate_vril_crystal_end.py` draws Vril crystal's top and bottom face (the side vein as a +) from its side texture.
- `dev/generators/generate_crop_foods.py` draws the Deepwheat, Deepwheat Seeds, Deep Bread and Coconut Half item textures.
- `tools/validate_seed.py <seed> <biome> [radius] [search radius]` surveys a biome in a disposable headless world. `--leylines` adds vegetation on and off a leyline around a forested node and at the point furthest from the lines; `--deepwheat` counts wild deepwheat and grows test crops; `--crust` checks the Overworld's Crustglass floor and the cave landings for falls through it.
- `tools/feature_order.py --check` (or `--write`) keeps biome feature lists in an order compatible with vanilla. Minecraft refuses to load the dimension if two biomes list shared features in contradicting orders. Run it after editing a biome's features. It needs one Gradle build first, for the patched Minecraft JAR.

## LOD mod support
Distant Horizons is tested and validated with and without Complementary Reimagined shaders.
No other LOD mod support is implemented or tested yet.


## Branches
`main` targets 26.1.2 only. Later drops go on `port/<mc version>`.
`alpha` holds Alpha content (the Vril magic prototype) on top of `main`; its builds use `1.0.0.x-alpha-d` and are published only as GitHub pre-releases.

## Contributing

See the [contributing guide](CONTRIBUTING.md) to report bugs, request features, submit builds, or open a pull request through GitHub.

## License

MCAgartha is licensed under the [MIT License](LICENSE).
