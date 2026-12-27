# Agartha: The Hollow Realm

Minecraft 1.21.1, NeoForge 21.1.268, Java 21, Gradle 9.1+, ModDevGradle. Singleplayer first.

## The Twilight of the Long Day

Nine explorers went north. They took two sledges, a boat and nine little brass bells.

On the last sounding, a tenth bell answered from under the ice.

Follow their bearings through the Polar Maw. Watch the world turn over. Somewhere above your head, a river runs through fields of wheat. At the centre of it all hangs a black sun, and the patch of darkness at its heart grows wider every morning.

In the drowned city, a machine still stamps a receipt for each dawn. High above the clouds, the wind knows half a hymn. Beneath the roots of the world, a king sits awake with a sword across his knees.

He has one question for a traveller from the surface.

*Does the Sun still rise there?*

**[Player wiki](docs/wiki/README.md)** · [Getting started](docs/wiki/Getting-Started.md) · [Reaching Agartha](docs/wiki/Reaching-Agartha.md) · [Magic](docs/wiki/Magic.md) · [Bosses](docs/wiki/Bosses.md) · [Recipes](docs/wiki/Recipes.md)

[Read the complete lore and dialogue](docs/story/LORE.md) · Includes ending spoilers.

This build plays without quests or faction reputation. Progress comes from three wardens, whose defeats dim the Sun ([Sun Stages](docs/wiki/The-Black-Sun.md#the-sun-dims)), and four verses of its song, until the [Black Sun's Avatar](docs/wiki/Bosses.md#the-black-suns-avatar) wakes in the Heart of the Sun. For development, `-Dagartha.quests=true` turns the quest campaign back on and `-Dagartha.reputation=true` turns faction standing back on.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.268, Java 21
- Required: GeckoLib 4.9.6 for NeoForge 1.21.1
- Optional: Curios API 9.6.1 for Minecraft 1.21.1 enables the Vril Gauntlet in a Curios hands slot, the Climbing Clip on the belt, Paired Ice Axes in the separate Climbing Tools slot, and diving gear in slots under your armor. The gauntlet also works in either hand.

Client settings are under Mods → Agartha → Config, or in `config/agartha-client.toml`: atmosphere particles, the custom sky, Hollow World Curvature, biome fog (with and without shader packs), crossing and corruption effects, the seam window, leyline sparks, journal hints and hiding glyphs that don't fit the chosen Form.

## Current version

This branch holds **Full Release Preview 1, 3.0.0.1-full-prs**, for Minecraft 1.21.1. **Start a new world for it:** biomes, terrain and structure positions have changed.

[Release notes](docs/releases/Release%20Notes%203.0.0.0-full-prs.md) · [What 3.0.0.1 fixes](docs/releases/Release%20Notes%203.0.0.1-full-prs.md) · [Development changelog](CHANGELOG_d.md) · [Release changelog](CHANGELOG_r.md)

## Current state

Agartha can be played from the Polar Maw to one of three endings without quests. The [player wiki](docs/wiki/README.md) explains how everything here works.

**World**

- The Hollow Realm dimension, reached through rare Polar Maws or by mining through the Crustglass world floor. Terrain uses the lower 384 blocks; the build limit is Y 767, and the rest is sky for floating structures.
- 58 Agartha surface and cave biomes, with climate-based placement and separate ocean, coast and inland terrain.
- A hollow-looking world: distant land curves up toward the far shore overhead, under a fixed Black Sun with the vanilla day and night cycle.
- [Weather, eruptions and landmarks](docs/wiki/World.md#weather): ash fall, fog banks, aurora nights and Vril rain by region; volcanoes that erupt; arches, giant skeletons, fallen trees, geodes and huts.
- Caves with entrances from the surface, crystal caverns and underground lakes.
- Leylines: a seed-hashed network of glowing lines and standing-stone nodes that shapes the vegetation around it.

**The road to the Black Sun**

- [Sun Stages](docs/wiki/The-Black-Sun.md#the-sun-dims): each warden that falls (the Sunwarden, the Guardian of the Threshold, the Hollow King) dims the Sun for the whole world and strengthens the Hollowed.
- [Six bosses](docs/wiki/Bosses.md): the Drowned Warden, the Sunwarden, the Guardian of the Threshold with its dream trials, the Hollow King, the Unsung Gale and the Black Sun's Avatar. The Crystal Colossus is a miniboss of the crystal caverns.
- Four verses of the Sun-Song, dropped by the bosses, wake the Avatar in the Heart of the Sun. Its fall offers the endings Mend, Wake and Release.
- A relic from each arena boss, and the Hollow King's crown and blade on his throne.

**Magic**

- A focus and a glyph wheel (`C`), 68 glyphs, and four Paths (Keeper, Hollow, Wayfarer, Seeker) with five tiers, passives, spell levels and Mastery.
- A shrine for each Path, woken by its own ritual; travel between the Wayshrines you have kindled; lesson dreams, relic tablets, corruption, and [passages to the faction hubs](docs/wiki/Shrines-and-Rituals.md#passages).
- Five focuses with their own roles, and three steeds with their own moves. Everything is in the [Vril Magic System guide](docs/magic/Vril%20Magic%20System.md).

**Structures and people**

- [53 of 55 planned structures](docs/wiki/Structures.md), among them Atlantis, the Sun Temples, the Hollowed Warren, the Heart of the Sun, the Castle in the Sky, the Keeper Libraries, ruined and living Vael settlements, shrines, camps, wrecks and sunken treasure. The Rising Stair and the Dream Door are still to come.
- Some were built by others and are used with permission or credit: the Castle in the Sky (theio25), the Jungle Temple (BlockyNights) and the Frostspire Monastery ([HolyPlanet](https://www.planetminecraft.com/member/holyplanet/)). See the [credits](docs/wiki/Structures.md#credits).
- Keepers, Wayfarers, Seekers, the Hollowed, villagers and polar explorers live at camps, hubs and intact settlements. Every trader has [a shop of their own](docs/wiki/People-and-Trading.md), and their dialogue and books carry lore and hints.

**Creatures**

- [Fourteen dinosaurs](docs/wiki/Creatures.md#dinosaurs) and [six gentler animals](docs/wiki/Creatures.md#gentle-animals), spirit deer, shadow fish, and sky whales that can be ridden and built on.
- The Hollowed: walkers, archers, casters, creepers and the drowned.

**Travel and gear**

- Climbing: Expedition Rope, Iron Pitons, traverses, a Climbing Clip, a Rope Brake and paired Ice Axes. Empty hands climb rough rock: alternate left and right clicks to go up, hold Shift to go down. See [Sounding and Climbing](docs/wiki/Climbing.md).
- The Sounding Line and the Polar Compass find Maws; pathfinder compasses find the great structures; the Tide Compass finds sunken treasure.
- The Vael Tidefarer, a sailing ship for five; the Spirit Skiff, which dives while you hold the Agartha Action key (`V`); and diving gear.
- Vael tools and armour, a winged chestplate, four armour sets with full-set passives, the Sunblade and the King's Executioner.
- Deepwheat farming, cooking, and mills that really grind.
- A journal (`J`) with discoveries, rituals, and a field guide to biomes and creatures.

**For developers:** seed validation, world-generation benchmarking, a separate Voxy/Foxy/Iris test setup, and `/agartha` debug commands for travel, bosses, weather, magic and quests.

Current limitations:

- In-game verification of all biome, cave, ocean, and Maw combinations is incomplete
- Multiplayer support exists for individual crossing but completely untested, not a priority yet; the dreams are built for one player
- Performance and shader behavior vary by hardware and modpack; worldgen and LODs are still being profiled
- Worlds may need fresh generation after updates; back up worlds before updating. New structures
  appear only in chunks that haven't been generated yet
- The boss fights and the road between them still need an end-to-end survival playthrough. Bosses are tuned for one player and don't scale up for groups yet.
- The mod has no sounds of its own yet; everything borrows vanilla sounds.

Subject to change:

- Textures (most will get changed as they are placeholder/reference for now)
- Biome/worldgen/cave finetuning
- Tree types
- Vanilla Biomes fleshing out worldgen may or may not stay/get replaced/customized


## Planned content

Agartha is planned as a 15 to 25 hour solo/small-server survival-adventure.

| Area | In the game now | Still planned |
| --- | --- | --- |
| World | 58 Agartha biomes, caves, leylines, Maws, regional weather, eruptions, landmarks | More terrain, cave and biome-placement tuning |
| Overworld story | Expedition camps with journals, the Whispering Cairn, the Polar Compass and the Sounding Line | The Dream Door |
| Magic | Four Paths, 68 glyphs, shrines, rituals, corruption, focuses, steeds, lesson dreams | Balance, the ritual chant, the endings' effects on magic |
| Structures | 53 of 55 | The Rising Stair and the Dream Door |
| Story and NPCs | Sun Stages, four verses, three endings, NPCs with their own dialogue and shops | Quests and faction reputation, probably as a separate mod or add-on |
| Bosses | Six bosses and a miniboss | Balance, scaling for groups, the Unsung Gale's own arena |
| Creatures and travel | Dinosaurs, wildlife, the Hollowed, sky whales, steeds, the Spirit Skiff, the Vael Tidefarer | Lantern Drifters, Rune-Carpets |
| Polish | First world-generation optimization | Music and sound, final textures, compatibility, multiplayer and modpack testing, translation |

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Prototype | Maw entry and playable surface | Done |
| 2. Vertical slice | Sky, Maws, and three playable biomes (attunement moved to phase 4) | Done |
| 3. World and biomes | All biomes, climate, terrain, features, caves, ocean fill, and Maw atmosphere | Built; tuning continues |
| 4. Magic prototype | Attunement, glyph UI, first Paths and ritual, corruption, solo balance | Done: extended in phase 6 |
| 5. Content prototype | Mount, representative creatures, one structure, and a playable quest slice | Done |
| 6. Magic implementation | All four Paths, remaining magic and progression, multiplayer, and balance | Built; multiplayer and balance remain |
| 7. Structures | Planned structures, loot, and biome landmarks | 53 of 55 structures, essentially done |
| 8. Narrative and content | Factions, dialogue, quests, bosses and three endings | Bosses, dialogue and endings are in; quests and reputation are off by default. End-to-end survival playtesting remains open |
| 9. Release polish | Audio, balance, performance, textures, compatibility, modpacks, documentation, and translations | Started |

## Version numbering

Versions are `major.minor.patch.build-stage-channel`, for example `2.0.7.0-beta-d`. Alpha is `1.x`, Beta `2.x`, and `3.0` begins the full release (`full`). A higher number is always newer.

| Channel | Meaning |
| --- | --- |
| `-d` | Development build, GitHub only |
| `-prs` | Pre-release Snapshot on GitHub, Modrinth and CurseForge |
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
| Oceans | Coral Reef, Warm Ocean, Deep Ocean, Ocean Shelf, Icy Seas, Kelp Forest, Dreaming Ocean |
| Cliffs | Cliffs, Snowy Cliffs, Volcanic Cliffs (cinder cones), Tropics Cliffs |
| Inland highlands | Razor Cliffs, Cloudbreak Highlands, Crystal Highlands, Windward Steppe, Ominous Woods, Inland Jagged Peaks |
| Wetlands | Sadistic Swamp, Sadistic Swamp Hills, Hot Springs |
| Hot and volcanic | Sunscorch Scrub, Ember Basin, Ember Canyon, Volcano (cones from small cinder cones to giant calderas) |
| Caves and Dreaming | Azure Caverns, Dreaming Deep, Understory, Dreaming Expanse |
| Agartha versions of vanilla biomes | Snowy Taiga, Taiga, Old Growth Spruce Taiga, Grove, Windswept Hills, Plains, Forest, Birch Forest, Savanna, Wooded Badlands, Sparse Jungle, Mangrove Swamp |

The 58 Agartha biomes listed above include 12 adaptations of vanilla biomes. The dimension also uses four vanilla biomes: Badlands, Desert, Snowy Slopes, and Stony Peaks. In Agartha, their forests are mostly Agartha tree families, with some vanilla trees mixed in. Many trees are Vael- or Amber-laced, with glowing veins in their logs and leaves; laced blocks drop themselves when mined with Silk Touch. Vanilla structures such as villages do not generate in Agartha.

The climate and terrain blend gradually at biome borders. Shores ease from ocean to land, and some rare regions hold structures of their own. Under land, the caves are shared about evenly between three biomes: the Understory in the deep layer (below about Y 52), Azure Caverns in the high layer (about Y 56–92), and the Dreaming Deep in connected pockets through both.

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

Each node also holds a Wayshrine. Leylines strengthen the Power modifier and rituals.

### Food and farming

Deepwheat grows wild in the Verdant Canopy. Plant Deepwheat Seeds on farmland; like wheat, the crop needs water nearby to grow. A ripe crop drops Deepwheat and more seeds. Three Deepwheat bake into Deep Bread. Coconut clusters on palms drop 1–3 coconuts, and a coconut splits into two edible Coconut Halves.

Vanilla monsters don't spawn by themselves in Agartha, not even from spawners; commands, spawn eggs and dispensers still work. Agartha's own monsters stop spawning once 70 are loaded (`hostile_mob_cap` in the server config).

## Cross the Threshold

A Polar Maw is the main route beneath the ice. Rare, widely spaced Maws generate in cold Overworld regions and are marked by a dim blue entrance, and an open shaft down to the seam. The Maw crossing is currently somewhat polished (should only need sound design, small placement tweaks and minor behavior tweaks).

1. Find an expedition camp in the Overworld's cold country: bedrolls, supplies and a journal chest that can hold a **Sounding Line**.
2. Take soundings with the **Sounding Line** (hold use over ice, snow or open water) and follow the deepening readings — within a Maw's reach a bell answers each sounding from below, and right above it the line runs out with no bottom. Or craft a **Polar Compass** (a compass, a Rimeshard from a Whispering Cairn and seven snowballs) and follow it to the nearest Polar Maw within 4,096 blocks. It spins when no Maw is that close, which is common: Maws are very rare (see the end of this section). Inside Agartha it points to the Maw hub, your way home.
3. Enter the Maw and climb down it: set an Iron Piton under the rim, pay out Expedition Rope pitch by pitch and stop on the resting ledges. Free-falling still works, but the return platform is solid and deals fall damage. Elytra and firework rockets still reach the Crustglass iris.
4. Cross the trigger layer beneath the return platform. The fall slows, the Threshold fills with mist and drifting light, and the camera turns before you arrive in Agartha.
5. The destination is a mirrored Maw hub in the Frostspire Ranges. From there, leave upward toward the surface or return through the paired Maw.

At the bottom of every Maw, the seam is a window: looking down, you see the view from the other side's return pad up its Maw to the sky. Maws that open wide at the bottom show a window as wide as their opening. This works with shader packs too. Maw shafts are clear of fog; it only closes in during the crossing. With `seam_portal` turned off in `agartha-client.toml`, the seam shows a flat painting instead.

You can also cross by mining through the world floor, which is Crustglass in both dimensions (the Overworld's bedrock generates as Crustglass). Crustglass requires a diamond-tier or better pickaxe. Falling through a mined hole lands you in an open, dry cave low in the other dimension near the same coordinates. Elytra flight, leashed animals, tamed companions, and mounts follow through the crossing. Returning by Maw or other repeat/ritual routes is shorter after the first crossing. Death, logout, and normal respawn rules apply if a crossing is interrupted.

The public crossing supports reduced-motion settings and multiplayer. Players cross individually, and tamed companions remain with them.

Polar Maw candidates are chosen from the world seed so the Polar Compass and the Sounding Line can find them before their chunks generate. One chunk in 21,000 is tried for a natural Maw, in the snowy and icy land biomes of the Overworld and in the Frostspire Ranges of Agartha. Terrain, village, and spawn-distance checks still apply where relevant. `/agartha find polar_maw` searches nearby loaded chunks, and the Polar Compass also finds unexplored Maws.

## Performance

Generation cost, memory use and render performance still change between builds, and more optimization is planned before the stable release.

### Experimental OpenCL terrain generation

On Minecraft 1.21.1, install C2ME NeoForge and its OpenCL add-on (both
`0.4.0-alpha.0.124`) with an OpenCL driver that supports double precision. The add-on needs the game to run on **Java 25**, not Java 21. Keep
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

These are the latest results, measured with **2.1.1.0-beta-s** on December 16, 2026. 3.0 hasn't been measured yet.

Without other mods, Agartha generated chunks slightly faster than vanilla Minecraft on both versions: **108.3%** of vanilla speed on 26.1.2 and **105.2%** on 1.21.1.

| Minecraft | Setup | Median chunks/s | Speed vs vanilla | p95 chunk time |
| --- | --- | ---: | ---: | ---: |
| 26.1.2 | Vanilla | 44.70 | 100% | 43.9 ms |
| 26.1.2 | **Agartha** | **50.93** | **108.3%** | 35.4 ms |
| 26.1.2 | Agartha + C2ME | 43.58 | 89.4% | 40.3 ms |
| 26.1.2 | Agartha + C2ME + OpenCL | 61.76 | 130.1% | 103.9 ms |
| 1.21.1 | Vanilla | 37.61 | 100% | 48.1 ms |
| 1.21.1 | **Agartha** | **40.56** | **105.2%** | 42.9 ms |
| 1.21.1 | Agartha + C2ME | 36.47 | 97.6% | 46.7 ms |
| 1.21.1 | Agartha + C2ME + OpenCL | 62.26 | 162.6% | 105.2 ms |

"Speed vs vanilla" is the median of run-by-run comparisons on the same seed, so it differs a little from dividing the two medians.

- **OpenCL** gave the highest throughput, but the slowest chunks (p95) took more than twice as long as without it.
- **C2ME without OpenCL** was slower here. The benchmark requests one chunk at a time, which leaves C2ME little to run in parallel, so this doesn't show how it performs in play or pregeneration.
- **Memory:** with a 4 GiB heap, the first C2ME run on 26.1.2 ran out of memory. The results above use 8 GiB.

Each setup ran 20 times (five seeds, four passes), and all 160 runs completed. Each run measured server-side generation of a 33×33 chunk region on Linux with an AMD Ryzen 5 7600X (four active processors), an NVIDIA RTX 3090 Ti, Java 25 and an 8 GiB heap. Results on other hardware will differ, and they say nothing about client FPS.

## Shaderpacks

Tested with Complementary Reimagined. Glowing ores and waving textures work. The custom skybox, the correct day/night cycle and lighting, and the Maw portal **should** work in any shader pack; a few representative shader packs have been briefly tested.

The fog of the Dreaming Deep, Dreaming Expanse, Azure Caverns, Mistwood and Foggy Hills reaches shader packs in each biome's own colour and distance, also with Distant Horizons. Packs that fade fog through the Darkness effect show it as a fade to black rather than the biome colour.

The Astral realm of the dream trials keeps its own dark End sky (black in the Guardian fight) instead of the pack's End sky, and each trial's fog reaches the pack at about its own distance and colour. In the Mirror trial the pack's bright End lighting is dimmed before the first mirror.

In Agartha's hazy biomes the sky near the horizon fades into the fog colour (up to a little above eye level), with or without a shader pack; the Biome Fog setting turns it off.

## LOD mod support
Distant Horizons is tested with and without Complementary Reimagined shaders. With Distant Horizons or Voxy the land stays flat instead of curving up.
No other LOD mod support is implemented or tested yet.

## Branches
`main` targets 26.1.2 only. This branch, `1.21.1-port`, targets Minecraft 1.21.1.

## Contributing

See the [contributing guide](CONTRIBUTING.md) to report bugs, request features, submit builds, or open a pull request through GitHub.

## License

MCAgartha is licensed under the [MIT License](LICENSE).
