# Changelog

All notable changes to Agartha: The Hollow Realm are listed here.
Versions follow `0.x.y` until 1.0; jar names include the Minecraft version.

## [0.1.2.0-pre-alpha] - 2026-12-04

Leylines across Agartha, deepwheat farming and new foods, shader-pack fog for Agartha's
hazy biomes, livelier hot springs, far more varied volcanoes, and vanilla right-click
actions for Vael tools. **Use a fresh world** to see the
world generation changes (leylines, volcanoes, loot): existing chunks are not regenerated.

### Added

- **Leylines**: a seed-hashed network of nodes linked by lines across Agartha. Along a line,
  glowing flora grows thicker, sun inlays and Vril crystal surface, and trees and Understory
  roots turn Vael-laced more often; each node holds a standing-stone ring around a Vril well.
  Violet sparks drift up from lines near the player.
- **Deepwheat farming and new foods.** Deepwheat Seeds plant the crop; harvested Deepwheat is
  a separate item. Three deepwheat in a row bake **Deep Bread** (6 hunger, 0.7 saturation),
  and one deepwheat crafts into 2 seeds. A coconut splits into 2 edible **Coconut Halves**
  (3 hunger). All four items have dark violet textures, and each recipe unlocks in the
  recipe book.
- **Shader packs keep biome fog** in the Dreaming Deep, Dreaming Expanse, Azure Caverns,
  Mistwood and Foggy Hills. Each biome's fog colour and distance reach the pack, and blend
  smoothly between biomes. These biomes also keep their fog distance with Distant Horizons.
  Packs that fade fog through the Darkness effect fade to black rather than the biome colour.
- **Hot springs are livelier.** Pool steam rises about three times as often, and open spring
  water steams, bubbles and splashes around the player.

### Fixed

- Fully grown deepwheat drops deepwheat and 0–3 seeds (more with Fortune), like wheat;
  unripe deepwheat drops one seed. Deepwheat items in existing worlds become harvested
  deepwheat, which no longer plants.
- Coconut clusters drop 1–3 coconuts.
- Vael axes strip logs and scrape/wax-remove blocks, Vael hoes till soil, and Vael shovels
  flatten dirt or extinguish campfires, like their vanilla counterparts.

### Changed

- Volcanoes hosted by Volcanic Beach and Volcanic Cliffs are now small cinder cones
  (roughly 14–35 blocks in radius and 20–33 blocks tall before biome-edge shrinking).
- Volcano-biome cones now vary much more: small cinder cones, mid-sized cones and giants up to
  1.3× the old reference size, some broad and squat, some giants with wide calderas.

## [0.1.2-pre-alpha] - 2026-12-03

Laced forms for nearly every tree, a winged Vael chestplate, glowing enchanted Vael gear,
rougher seabeds, ice floes, irregular hot springs, toxic swamp water, and a Maw window
that shows more of the far sky. **Use a fresh world** to see the world generation
changes: chunks that already exist are not regenerated.

### Added

- **More laced trees.** Frostpine, Bonewood, Crimson Maple, Moonbirch, Brinewood,
  Sinterwood, Cloud Cedar, Galewood and Cinderthorn now have Vael- and Amber-laced forms.
  So do the vanilla trees that grow in Agartha: oak, birch, spruce, jungle, acacia, dark
  oak, mangrove, cherry and pale oak. Palms have a Vael-laced form and Dreambloom has an
  Amber-laced form. Each set has a log, a wood, stripped forms of both, leaves and a
  sapling. Logs glow at light 4 (Vael) or 6 (Amber), and leaves at 2 or 3. Laced trees grow
  naturally: about 2 in 5 trees of these kinds are laced. The colour follows the biome
  where the original laced trees do, and is otherwise split evenly. The saplings grow
  laced trees.
- **Laced blocks can be mined.** Every laced log, wood and leaf block, old and new, drops
  itself when mined with Silk Touch. Without Silk Touch, logs and wood drop the unlaced
  block, and leaves drop as their unlaced leaves do.
- **Enchanted Vael gear glows.** Enchanted Vael tools and armour show glowing violet
  laced veins in the inventory and, for armour, when worn.
- **Winged Vael Chestplate.** Craft a Vael chestplate with an elytra, or combine them in an
  anvil (chestplate left, elytra right, 5 levels). The new chestplate keeps the armour,
  enchantments and damage of the Vael chestplate you used, and glides like an elytra.

### Changed

- **Hot spring pools are irregular and more common.** Pools have lobed, uneven shores and
  deepen towards the middle. Each Hot Springs chunk now tries for a pool, instead of 1 chunk
  in 4. In a test world, pools were about 5 times as common as before.
- **Sadistic Swamp water is toxic.** Standing or swimming in water in the Sadistic Swamp
  and Sadistic Swamp Hills poisons you. Creative and spectator players are unaffected.
- **Icy seas freeze in floes.** The sea surface is a patchwork of ice and open water
  instead of one sheet of ice.
- **Ocean floors are rougher.** Seabeds have ridges, hollows and mounds. Their height grows with
  depth, up to about 16 blocks in deep water, so shallow floors stay gentle.
- **Vael ore is easy to find in Agartha.** Veins are larger (size 6 instead of 3), get four
  placement attempts per chunk (up from three), and spread over Y 30–110 instead of
  Y 45–93. Fewer veins are lost where they touch caves.
- **Polar Maw placement.** Maws are just as rare in the Overworld (1 chunk in 360), but
  only form in snowy and icy land biomes, including Snowy Taiga. In Agartha they form in
  the Frostspire Ranges, 1 chunk in 400. Which chunks get one is decided by the world seed,
  so the compass can find them before they generate. Gape-shaped Maws whose rim would be
  open become a plain shaft instead of no Maw.
- **The Polar Maw seam is a window.** Looking down at the seam, you see what you will see
  after crossing: the view from the far Maw's return pad up its shaft to the sky, as if
  through an opening. The far shaft's packed ice walls are lit like the shaft you stand
  in, and the far sky shows day or night. It moves
  with you as a real opening would. Only the lowest part of the far shaft is drawn, fading
  into the sky, and the sky is widened like a wide-angle lens, so even from high above the
  seam you see the Black Sun or the overworld sun and the sky around it, not just a small
  patch of sky. Under Iris, the window renders after the shader pack finishes the frame;
  the painting remains with the client option `seam_portal` (in `agartha-client.toml`)
  turned off.
- **The Black Sun sits 18° east of overhead** instead of straight overhead.
- Agartha's custom skybox renders even when ShaderBlocks disables the vanilla skybox.
  The skybox and Black Sun render after Iris composites the scene, so shader packs such
  as Solas v3.9 no longer replace them.
- **Maws no longer build the mirrored shaft section above the seam.** The window shows the
  far Maw instead. Crustglass now floors the bottom layer around the seam. Maws generated
  before this update keep their mirrored section.

### Fixed

- Sinterwood crust around hot springs had see-through gaps in its texture. It is now
  fully opaque.

### Performance

- Full world-generation benchmark (3 seeds × 3 runs against vanilla Minecraft 26.1.2):
  Agartha generates **37.26 chunks/s**, **87.9%** of vanilla's 42.37 chunks/s, above the
  85% release gate. Per seed the ratio is 0.91, 0.80 and 0.90; seed 24680, where vanilla is
  fastest, is still the weak spot. The slowest generation stage (noise) peaks at 17.47 ms
  at the 95th percentile, under the 20 ms limit. The rougher seabeds and the new trees and
  pools cost about 5% more noise time and 9% more feature time than 0.1.1.
  [Benchmark history](docs/Benchmark%20History.md)

## [0.1.1-pre-alpha] - 2026-12-03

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
- **Polar Maws follow the terrain in both dimensions.** Shaft walls follow the local
  slope, and marker pillars extend down to lower ground.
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

[0.1.2-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.2-pre-alpha
[0.1.1-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.1-pre-alpha
[0.1.0-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.0-pre-alpha
