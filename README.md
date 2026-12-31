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

This build plays without quests or faction reputation. Progress comes from three wardens, whose defeats dim the Sun ([Sun Stages](docs/wiki/The-Black-Sun.md#the-sun-dims)), and four verses of its song, until the [Black Sun's Avatar](docs/wiki/Bosses.md#the-black-suns-avatar) wakes in the Heart of the Sun. For development, `-Dagartha.quests=true` turns the quest campaign back on and `-Dagartha.reputation=true` turns faction standing back on.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.268, Java 21
- Required: GeckoLib 4.9.6 for NeoForge 1.21.1
- Required for players: **Agartha Assets** 1.0.0 or newer, the music and the sky in a file of their own. The same file fits Minecraft 26.1.2 and 1.21.1. Servers don’t need it.
- Optional: Curios API 9.6.1 for Minecraft 1.21.1 enables the Vril Gauntlet in a Curios hands slot, the Climbing Clip on the belt, Paired Ice Axes in the separate Climbing Tools slot, and diving gear in slots under your armor. The gauntlet also works in either hand.
- Optional: **JEI** shows milling recipes and the rituals you have learned. **Jade** shows shrine Kindlings, crystal charge and wildlife harvests.

Client settings are under Mods → Agartha → Config, sorted into World & Sky, Effects & Particles, Hints & Interface and Music, where you can turn off any piece and set how many come from Minecraft. They are saved in `config/agartha-client.toml`. `/agartha music current` names the piece that is playing, and *Now Playing in Chat* on the Music page names each new one as it starts.

## Current version

This branch holds **Full Release Preview, 3.2.0.0-full-prs**, for Minecraft 1.21.1: corrupted wildlife and Hollow raids, tropical fruits, small animals and plants for every biome, and more to find on the way. Worlds from 3.0 carry over. **Coming from 2.3 or earlier, start a new world:** biomes, terrain and structure positions have changed.

[Release notes](docs/releases/Release%20Notes%203.2.0.0-full-prs.md) · [What 3.1.1.0 changes](docs/releases/Release%20Notes%203.1.1.0-full-prs.md) · [Full Release Preview 2](docs/releases/Release%20Notes%203.1.0.0-full-prs.md) · [Full Release Preview 1](docs/releases/Release%20Notes%203.0.0.0-full-prs.md) · [What 3.0.0.2 changes](docs/releases/Release%20Notes%203.0.0.2-full-prs.md) · [What 3.0.0.1 fixes](docs/releases/Release%20Notes%203.0.0.1-full-prs.md) · [Development changelog](CHANGELOG_d.md) · [Release changelog](CHANGELOG_r.md)

## Current state

Agartha can be played from the Polar Maw to one of three endings without quests. The [player wiki](docs/wiki/README.md) explains how everything here works.

**World**

- The Hollow Realm dimension, reached through rare Polar Maws or by mining through the Crustglass world floor. Terrain uses the lower 384 blocks; the build limit is Y 767, and the rest is sky for floating structures.
- 58 Agartha surface and cave biomes, with climate-based placement and separate ocean, coast and inland terrain.
- A hollow-looking world: distant land curves up toward the far shore overhead, under a fixed Black Sun with the vanilla day and night cycle.
- [Weather, eruptions and landmarks](docs/wiki/World.md#weather): ash fall, fog banks, aurora nights and Vril rain by region; volcanoes that erupt; arches, giant skeletons, fallen trees, geodes and huts.
- Caves with entrances from the surface, crystal caverns and underground lakes.
- Music for land, sea and caves, and a looping theme for every phase of six boss fights. Minecraft’s own ambience plays in the biomes; Agartha’s own sound effects are switched off for now.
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

Subject to change:

- Textures (most will get changed as they are placeholder/reference for now)
- Biome/worldgen/cave finetuning
- Tree types
- Vanilla Biomes fleshing out worldgen may or may not stay/get replaced/customized


## Version numbering

Versions are `major.minor.patch.build-stage-channel`, for example `2.0.7.0-beta-d`. Alpha is `1.x`, Beta `2.x`, and `3.0` begins the full release (`full`). A higher number is always newer.

| Channel | Meaning |
| --- | --- |
| `-d` | Development build, GitHub only |
| `-prs` | Pre-release Snapshot on GitHub, Modrinth and CurseForge |
| `-r` | Stable release on GitHub, Modrinth and CurseForge |
| `-s` | Snapshot of one development state |
| `-p` | Private build, not published |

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

These are the latest results for Minecraft 26.1.2, measured with **3.2.0.0-full-prs** on December 30, 2026. Without other mods, Agartha generated chunks about **31% faster** than vanilla Minecraft generates its Overworld.

**One chunk at a time** (four processors)

| Setup | Heap | Median chunks/s | Speed vs vanilla | p95 chunk time |
| --- | ---: | ---: | ---: | ---: |
| Vanilla | 4 GiB | 44.3 | 100% | 45.6 ms |
| **Agartha** | 4 GiB | **57.9** | **131%** | 32.3 ms |
| Agartha + C2ME | 8 GiB | 40.2 | 91% | 42.0 ms |
| Agartha + C2ME + OpenCL | 8 GiB | 81.1 | 183% | 57.9 ms |

**64 chunks requested at once** (eight processors, 8 GiB heap), closer to pregeneration or fast travel

| Setup | Median chunks/s | Speed vs vanilla |
| --- | ---: | ---: |
| Vanilla | 104.0 | 100% |
| **Agartha** | **125.9** | **121%** |
| Agartha + C2ME | 140.4 | 135% |
| Agartha + C2ME + OpenCL | 297.7 | 286% |

- **OpenCL** was the fastest setup in both tests. One chunk at a time, its slowest chunks (p95) still took longer than Agartha's without it.
- **C2ME without OpenCL** only helps when many chunks load at once. One at a time it was slower than Agartha alone.
- **Memory:** Agartha alone peaked at 3.9 GB of its 4 GiB heap, vanilla at 3.1 GB. Give a larger modpack more than 4 GiB, and C2ME at least 8 GiB.

"Speed vs vanilla" divides the two medians. Vanilla with C2ME wasn't measured, and the two C2ME rows of the first table are compared with vanilla on the smaller heap. The first two rows are medians of 15 runs (three seeds, five each), all others of 6 (three seeds, two each). No chunk failed in any run. Each run generated a 33×33 chunk region on a server, on Linux with an AMD Ryzen 5 7600X, an NVIDIA RTX 3090 Ti and Java 25. Results on other hardware will differ.

**Frames per second** (higher is better)

| Landscape | Overworld without Agartha | Overworld with Agartha | Agartha |
| --- | ---: | ---: | ---: |
| Plains | 1,666 | 1,796 | 1,507 |
| Forest | 1,936 | 1,904 | 1,589 |
| Snow | 2,090 | 1,908 | 1,497 |
| Jungle / Verdant Canopy | 1,352 | 1,269 | 911 |
| Hills | 1,936 | 1,863 | 1,575 |
| Sea | 1,806 | 1,728 | 1,797 |
| **Average** | **1,762** | **1,710 (−3%)** | **1,412 (−20%)** |
| **Slowest 1% of frames** | **667** | **611** | **506** |

The table was measured before the last optimization of the Verdant Canopy, the heaviest landscape. In a separate before-and-after test at one spot there, frame rates rose from about 813 to 1,007 fps (**+24%**).

Median of three runs per landscape at 1920×1080, render distance 12, Fancy graphics, no frame limit, no Sodium and no shaders, while the camera turns once on the spot. Single runs differed by up to about 15%, so small gaps mean little. With Agartha installed, the Overworld runs about as fast as without it. These rates come from a fast graphics card; slower ones reach far fewer frames.

**Flying through the world**, while the game creates or loads the land ahead

| | Overworld without Agartha | Agartha |
| --- | ---: | ---: |
| **Outbound, over new land** | | |
| Average fps | 715 | 595 (−17%) |
| Slowest 1% of frames, fps | 137 | 86 |
| Stutters (frames over 33 ms) per flight | 10 | 15 |
| Land within view that was there | 65% | **72%** |
| **Return, over the same land** | | |
| Average fps | 510 | 441 (−14%) |
| Slowest 1% of frames, fps | 101 | 87 |
| Stutters (frames over 33 ms) per flight | 16 | **12** |

Each flight covers about 1,500 blocks in 45 seconds, as fast as an elytra with rockets, at 3840×2160 and render distance 32 with an 8 GB heap, no Sodium and no shaders. The figures are averages of six flights per direction (two routes, three runs). No frame took longer than 67 ms. The world generation tables above were measured before the stutter fixes that these flights include.

**Minecraft 1.21.1** was last measured with 2.1.1.0-beta-s on December 16, 2026, one chunk at a time with an 8 GiB heap. There, "Speed vs vanilla" is the median of run-by-run comparisons on the same seed.

| Setup | Median chunks/s | Speed vs vanilla | p95 chunk time |
| --- | ---: | ---: | ---: |
| Vanilla | 37.61 | 100% | 48.1 ms |
| **Agartha** | **40.56** | **105.2%** | 42.9 ms |
| Agartha + C2ME | 36.47 | 97.6% | 46.7 ms |
| Agartha + C2ME + OpenCL | 62.26 | 162.6% | 105.2 ms |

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
