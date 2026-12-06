# Agartha: The Hollow Realm — Pre-Alpha 0.1.3

**Version:** `0.1.3.0-pre-alpha` · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

Leylines cross Agartha, the world floor can be mined and fallen through, hot springs cascade and heal, Polar Maws are far rarer, and the hazy biomes swallow the horizon in fog.

> **Use a fresh world.** Leylines, hot springs, volcanoes, the Crustglass floor and Maw placement only appear in newly generated chunks. Existing chunks are not regenerated.

## Highlights

### Leylines
Lines of pooled Vril run across Agartha between nodes about 4,000 blocks apart.
- **Finding them.** You can't see them from afar: you find one by following the land. Over about 1,200 blocks towards a line, plants and trees grow denser, more of the trees are Vael- or Amber-laced, and they grow larger. Far from any line, forests thin to scattered, mostly plain trees.
- **On a line:** every tree that can be laced is, in a taller, wider form. Plants grow two to three times as thick, grass and flowers grow tall, glowing flora (and, very rarely, Vril crystal) breaks through, and violet sparks drift up. Biome fog clears while you stand there.
- **Nodes:** each holds a ring of standing stones around a Vril well rimmed with sun inlays.
- **Commands:** `/agartha find leyline`, `/agartha tp leyline` and `leyline_node` take you to the nearest line or node.

### Through the world floor
- The Overworld's bedrock floor is now **Crustglass**, like Agartha's.
- Mine through it with a diamond pickaxe and drop in. You land in an open, dry cave low in the other dimension, near the same coordinates.
- This works both ways.

### Hot springs
- Springs are bigger, deeper and more varied, from warm terraces two blocks deep to basins up to six deep, with grassy, mossy rims.
- Most come in clusters: lower pools are fed from the main pool by stepped streams.
- Neighbouring springs join up: the higher one spills into the lower. About half of all streams run two blocks wide.
- The water heals: bathing gives a gentle Regeneration.

### Polar Maws
- **Rarity.** Maws are now very rare in both dimensions, roughly one for every 16 snowy biome areas, so the Polar Compass might spin. Every crossing still arrives at Agartha's hub Maw, and Maws in existing worlds are still found.
- **The crossing** starts two blocks below the return platform.
- **No fog in the shaft.** It stays clear; fog only closes in during the crossing.
- **Wide Maws** show a seam window as wide as their opening.

### Sky and fog
- In Mistwood, the Dreaming Expanse and other hazy biomes, the sky near the horizon fades into the fog, while the far shore overhead stays clear.
- Shader packs now keep these biomes' fog, also with Distant Horizons.

### Farming and food
- **Deepwheat:** plant Deepwheat Seeds on watered farmland (it grows faster on a leyline). Harvest Deepwheat and bake **Deep Bread**.
- **Coconuts:** coconuts split into edible **Coconut Halves**.
- **Wild crops:** wild Deepwheat, Dreamroot and Lanternfruit generate again.

### Settings
Agartha's client settings are now in **Mods → Agartha → Config**: atmosphere particles, sky, biome fog, shader-pack fog, crossing effects, seam window and leyline sparks.

## Also changed
- **Volcanoes** range from small cinder cones to giant calderas; volcanic coasts get small cinder cones.
- **Vril crystal** glows brighter, and stacked crystals' veins link up (changed bottom/top texture).
- **Vael tools:** axes strip logs, hoes till soil and shovels make paths, like their vanilla counterparts.
- **Fixes:**
  - Trees no longer grow into each other at biome edges.
  - Cloudcedar mist moss no longer lies on the ground like dropped items.
  - Deepwheat and coconuts drop sensible amounts.

## Known issues
- **Floating islands:** the Dreaming Expanse's floating islands can log "setBlock in a far chunk" errors during generation. They predate this release and are harmless to play.
- **Testing:** multiplayer is still untested.

Full details: [Release changelog](../../CHANGELOG_r.md).
