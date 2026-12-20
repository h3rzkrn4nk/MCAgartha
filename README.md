# Agartha: The Hollow Realm

NeoForge 26.1.2, Java 25, Gradle 9.1+, ModDevGradle. Singleplayer first.

## Requirements

- Minecraft 26.1.2, NeoForge 26.1.2.129, Java 25
- Required: [GeckoLib 5.5.2 for NeoForge 26.1.2](https://modrinth.com/mod/geckolib/version/xfVfPcoC)
- Optional: **Curios API** 15.0.0+26.1.2. With it, the Vril Gauntlet can be worn in a Curios hands slot instead of the off hand. Agartha works without it.

Client settings (atmosphere particles, sky, biome fog, shader-pack fog, crossing effects, seam window, leyline sparks) are under Mods → Agartha → Config, or in `config/agartha-client.toml`.

## Current version

This branch builds **2.3.0.2-beta-s** for Minecraft 26.1.2, including sounding and climbing and quests disabled by default. [Snapshot release notes](docs/releases/Release%20Notes%202.3.0.2-beta-s.md) · [Development changelog](CHANGELOG_d.md) · [Release changelog](CHANGELOG_r.md)

## Current State

Agartha is playable as a Beta snapshot (**2.3.0.2-beta-s**). The main playable path currently includes the Hollow Realm dimension, rare Polar Maws, Maw and Crustglass entry routes, the Threshold crossing, the Agartha landing area, the Polar Compass and the Sounding Line, 56 Agartha surface and cave biomes, custom terrain, a leyline network, the custom sun and sky, biome-specific atmosphere, Vril magic with a shrine for each Path, the large structures, and debug commands for travel and validation.

Current implementation:

- Climbing and sounding: Expedition Rope, Iron Pitons, traverses, a Climbing Clip, Rope Brake, Sounding Line and paired ice axes. Empty hands climb rough rock without a clip; alternate left/right clicks to ascend and hold Shift to descend. Worn paired axes provide the same controls on ice. Selecting rope or a piton locks vertical climbing into a gear hang. [Controls and focused live-test results](docs/testing/worn-climbing-tools.md).

- Dimension, crossing, Maw generation, return attachment, and companion/elytra transfer paths. Agartha's build limit is
  Y 767: terrain uses the lower 384 blocks, the rest is sky for floating structures
- Polar Compass that points to the nearest Polar Maw, and Vael tool, armour, smelting and wood recipes.
  Vael axes, hoes and shovels support their vanilla right-click actions.
- Sounding Line and climbing gear (Expedition Rope, Iron Piton, Ice Axe, Rope Brake, Climbing Clip):
  sound the ice to find a Polar Maw, then climb down it pitch by pitch, stopping on the resting ledges.
  The return platform is solid, so a free-fall in deals fall damage.
  See [Sounding and Climbing](docs/general/Sounding%20and%20Climbing.md).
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
  shrine (Wayshrine, Hollow Altar, Waystone, Star Lens) woken by a ritual, with Path passives,
  faction standing, focuses including the Vril Gauntlet, and lesson dreams. See the
  [2.0.7.1 release notes](docs/releases/Release%20Notes%202.0.7.1-beta-s.md), which cover everything since 1.1.0.1-alpha.
  How the magic works is described in the [Vril Magic System guide](docs/magic/Vril%20Magic%20System.md).
- Faction passage rituals send a caster from an awake shrine to its faction hub in Agartha.
  [Recipes and destinations](docs/magic/Rituals.md#faction-passages)
- Structures (50 of 52 built, [All Structures](docs/structures/All%20Structures.md)): the faction shrines and camps,
  the Vael settlements and ruins, Polar Maws, the dream arenas, expedition camps, the Whispering Cairn, the ruined
  portals, the Seeker Observatory/High Archive, the Castle in the Sky (built by theio25, used with permission), the
  Jungle Temple (built by BlockyNights, credited as per their planetminecraft site), the Frostspire Monastery (built by
  [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/), used with permission), Atlantis, the Sunken
  Sanctuary, the Heart of the Sun, the Sun Temples, the Keeper Libraries, the Icebound Pyramid, the Volcano Ruins,
  the wrecked ships, the Desert Pyramid and the Magma Monument. Two remain planned: the Rising Stair and the Dream Door.
- Content prototype (alpha-0.2.2-dev, being playtested): slice of chapter 3 "The Keepers" with Elder Ilsa and a
  journal (`J`), spirit deer and the Hollowed, Vael Wayshrine sites and Abandoned Vael Outposts, the
  Wayfarer Path, the Spirit Skiff (which dives at Wayfarer tier 2: hold the Agartha Action key, `V`) and the Vril Steed.
- [Guardian boss prototype](docs/releases/Guardian%20Prototype%20Notes.md) (Beta, being playtested): sleep-triggered after completing Ilsa's Quest slice.
  Air, Mirror, Fire and Water trials followed by the Guardian of the Threshold, which unlocks the fourth Path tier.
  Functional core mechanics with **placeholder arenas/assets**.
- Factions and their people (being playtested): Keepers, Wayfarers, Seekers, the Hollowed, settlement villagers and
  polar explorers live at camps, faction hubs and intact settlements, each with a random name, skin and height; the
  named voices are Elder Ilsa, Tolo at Waymeet, Brann and the Archivist at the High Archive, the Penitent in the
  Hollowed Warren and a wandering mystic. Everyone but the named voices can be hurt, and hurting or killing someone
  costs faction standing. Barter is rolled fresh every day, with prices and stock by standing.
- Quests (being playtested): 81 story quests covering the campaign through its three endings, all four factions, side
  quests and daily errands, disabled by default; enable with `-Dagartha.quests=true`. The Hollow Sounding leads to the Maw with the Sounding Line,
  and nine more side quests ("The Bell Beneath the Ice") are in.

Current limitations:

- In-game verification of all biome, cave, ocean, and Maw combinations is incomplete
- Multiplayer support exists for individual crossing but completely untested, not a priority yet; the dreams are built for one player
- Performance and shader behavior vary by hardware and modpack; worldgen and LODs are still being profiled
- Beta saves and worlds may require fresh generation after updates; back up worlds before updating. New structures
  appear only in chunks that haven't been generated yet
- The bosses after the Guardian (4 to 5 planned) are not in the game yet; the campaign and its endings are written as
  quests and are being playtested

Subject to change:

- Textures (most will get changed as they are placeholder/reference for now)
- Biome/worldgen/cave finetuning
- Tree types
- Vanilla Biomes fleshing out worldgen may or may not stay/get replaced/customized
- Current story slice Dialogue


## Planned content

Agartha is planned as a 15 to 25 hour solo/small-server survival-adventure.

| Area | In the game now | Still planned |
| --- | --- | --- |
| World | 56 Agartha biomes, caves, leylines, Maws, the Threshold crossing | More terrain and cave tuning |
| Overworld story | Expedition camps with journals, the Polar Compass and the Sounding Line | The story beyond the quest-written campaign |
| Magic | Four Paths (Keeper, Hollow, Wayfarer, Seeker), 68 glyphs, shrines, rituals, attunement, corruption, focuses, lesson dreams | Balance, the remaining progression that depends on quests |
| Structures | 50 of 52 | The Rising Stair and the Dream Door |
| Story and NPCs | Factions and their people with named voices and daily barter, 81 quests (disabled by default), faction standing | Quest balance and playtesting of the campaign through its three endings |
| Bosses | Guardian of the Threshold (prototype) | 4 to 5 bosses planned |
| Creatures and travel | Spirit deer, the Hollowed (six kinds), Drowned Hollowed, Vril Steed, Spirit Skiff, sky whales with harness riding, shadow fish | More creatures and enemies, Lantern Drifters, Rune-Carpets, Rising Stairs |
| Gear and farming | Vael gear, Deepwheat, Coconuts, relic tablets, the Sounding Line and climbing gear (rope, pitons, Ice Axes, brake, clip) | Lanternfruit farming, more recipes and lore tablets |
| Polish | First world-generation optimization | Final music and sound, textures, shaders, compatibility, multiplayer and modpack testing, translation |

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Prototype | Maw entry and playable surface | Done |
| 2. Vertical slice | Sky, Maws, and three playable biomes (attunement moved to phase 4) | Done |
| 3. World and biomes | All biomes, climate, terrain, features, caves, ocean fill, and Maw atmosphere | In progress: all biomes implemented; in-game verification and tuning remain |
| 4. Magic prototype | Attunement, glyph UI, first Paths and ritual, corruption, solo balance | Done: extended in phase 6 |
| 5. Content prototype | Mount, representative creatures, one structure, and a playable quest slice | Done |
| 6. Magic implementation | All four Paths, remaining magic and progression, multiplayer, and balance | In progress: shrines for every Path, rituals, focuses and lesson dreams are in; quest-gated progression, multiplayer and balance remain |
| 7. Structures | Planned structures, loot, and biome landmarks | In progress: 50 of 52 structures |
| 8. Narrative and content | NPCs, then quests and the story, bosses and three endings, replacing placeholder text from phase 5 | In progress: the factions, their people and the quest-written campaign are in and being playtested; the remaining bosses and endings stay |
| 9. Release polish | Audio, balance, performance, textures, compatibility, modpacks, documentation, and translations | Planned |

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

1. Find an expedition camp in the Overworld's cold country: bedrolls, supplies and a journal chest that can hold a **Sounding Line**.
2. Take soundings with the **Sounding Line** (hold use over ice, snow or open water) and follow the deepening readings — within a Maw's reach a bell answers each sounding from below, and right above it the line runs out with no bottom. Or craft a **Polar Compass** (a compass surrounded by 8 snowballs) and follow it to the nearest Polar Maw within 4,096 blocks. It spins when no Maw is that close, which is common: Maws are very rare (see the end of this section). Inside Agartha it points to the Maw hub, your way home.

3. Enter the Maw and climb down it: set an Iron Piton under the rim, pay out Expedition Rope pitch by pitch and stop on the resting ledges. Free-falling still works, but the return platform is solid and deals fall damage. Elytra and firework rockets still reach the Crustglass iris.
4. Cross the trigger layer beneath the return platform. The fall slows, the Threshold fills with mist and drifting light, and the camera turns before you arrive in Agartha.
5. The destination is a mirrored Maw hub in the Frostspire Ranges. From there, leave upward toward the surface or return through the paired Maw.

At the bottom of every Maw, the seam is a window: looking down, you see the view from the other side's return pad up its Maw to the sky. Maws that open wide at the bottom show a window as wide as their opening. This works with shader packs too. Maw shafts are clear of fog; it only closes in during the crossing. With `seam_portal` turned off in `agartha-client.toml`, the seam shows a flat painting instead.

You can also cross by mining through the world floor, which is Crustglass in both dimensions (the Overworld's bedrock generates as Crustglass). Crustglass requires a diamond-tier or better pickaxe. Falling through a mined hole lands you in an open, dry cave low in the other dimension near the same coordinates. Elytra flight, leashed animals, tamed companions, and mounts follow through the crossing. Returning by Maw or other repeat/ritual routes is shorter after the first crossing. Death, logout, and normal respawn rules apply if a crossing is interrupted.

The public crossing supports reduced-motion settings and multiplayer. Players cross individually, and tamed companions remain with them.

Polar Maw candidates are chosen from the world seed so the Polar Compass and the Sounding Line can find them before their chunks generate. The Overworld checks one chunk in 23,040 for natural Maws (roughly one Maw for every 16 snowy biome areas) in snowy and icy land biomes. Agartha checks one chunk in 23,040 for natural Maws in the Frostspire Ranges, as rare as the Overworld. Terrain, village, and spawn-distance checks still apply where relevant. `/agartha find polar_maw` searches nearby loaded chunks, and the Polar Compass also finds unexplored Maws.

## Performance

Agartha is in Beta, so generation cost, memory use, render performance, and large-world behavior will vary as biomes, structures, entities, magic, and networking are completed.
There will be additional optimization work done before the full release, this section is just to prevent excessive performance degradation.
The benchmark history records full acceptance runs for releases and development builds.

### Experimental OpenCL terrain generation

On Minecraft 26.1.2, install C2ME NeoForge and its OpenCL add-on (both
`0.4.0-alpha.0.103`) with an OpenCL driver that supports double precision. Keep
C2ME's `[openclAccel]` option `enabled` on and add
`-Dagartha.terrain.opencl=true` to the JVM arguments on the machine that
generates the world. In PrismLauncher this goes in the instance's Java arguments.

Agartha samples its cached terrain columns on the CPU and uses the GPU for the
density and aquifer pass. Biome selection still runs on the CPU. The bridge
only loads with that C2ME version and the opt-in flag. Keep C2ME's
`allowIncompatibilityFallback = true` so unsupported dimensions and OpenCL
initialization failures can use CPU worldgen. Remove the JVM flag to return
Agartha to CPU generation.

C2ME itself, with or without OpenCL, generates Agartha terrain that differs from
terrain generated without it in under 1% of blocks. Adding or removing C2ME on an
existing world can leave small seams where new chunks meet old ones.

### Benchmark snapshot

Beta 2.0.7.1 generated a median of **45.91 chunks/s** across 18 Agartha runs, **99.4%** of the **46.18 chunks/s** vanilla Minecraft 26.1.2 baseline measured in the same six-pass suite, with the build limit at Y 767 and all current structures. All 36 runs completed without warmup or measured chunk failures.

| Seed (six runs each) | Agartha median chunks/s | Vanilla median chunks/s | Agartha / vanilla |
| --- | ---: | ---: | ---: |
| `12345` | 41.43 | 42.32 | 97.9% |
| `24680` | 51.29 | 49.49 | 103.6% |
| `37015` | 45.91 | 45.08 | 101.8% |

Noise had the highest generation-stage p95 at **13.33 ms**, below the 20 ms limit. Median per-run chunk p95 was **38.66 ms** for Agartha and **43.23 ms** for vanilla. Median sampled heap peaks were **3.82 GB** and **3.12 GB**, respectively. Chunks around a Castle in the Sky generate about 12% slower than the same area without one. [Benchmark history](docs/testing/Benchmark%20History.md#beta-2071-beta-s)

The benchmark measured server-side world generation on Linux with an AMD Ryzen 5 7600X, Java 25.0.5.1, and NeoForge 26.1.2.129. Each run measured a 33×33 chunk region with a 4 GiB JVM heap and four active processors.

## Shaderpacks

Tested with Complementary Reimagined. Glowing ores and waving textures work. The custom skybox, the correct day/night cycle and lighting, and the Maw portal **should** work in any shader pack; a few representative shader packs have been briefly tested.

The fog of the Dreaming Deep, Dreaming Expanse, Azure Caverns, Mistwood and Foggy Hills reaches shader packs in each biome's own colour and distance, also with Distant Horizons. Packs that fade fog through the Darkness effect show it as a fade to black rather than the biome colour.

The Astral realm of the dream trials keeps its own dark End sky (black in the Guardian fight) instead of the pack's End sky, and each trial's fog reaches the pack at about its own distance and colour. In the Mirror trial the pack's bright End lighting is dimmed before the first mirror.

In Agartha's hazy biomes the sky near the horizon fades into the fog colour (up to a little above eye level), with or without a shader pack; the Biome Fog setting turns it off.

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
