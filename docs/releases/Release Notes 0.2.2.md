# Agartha: The Hollow Realm — Alpha 0.2.2 (development build)

**Version:** `alpha-0.2.2-dev` (jar `agartha-26.1.2-alpha-0.2.2-dev.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

> **Pre-release.** This is a development build from the alpha branch, not the finished Alpha release. It is for playtesting: numbers will change between builds, and worlds made with it may not carry over to later ones.

The Hollow Realm gets its first inhabitants. Meet Elder Ilsa, follow a slice of chapter 3, "The Keepers", track down Wayshrine sites with the help of a spirit deer, take up the new Wayfarer Path and earn your first mounts.

> **Use a fresh world.**

The magic guide, including the Wayfarer Path and Glyph Scrolls, is **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v0.2.2-dev/docs/general/Vril%20Magic%20System.md)**.

## Highlights

### The Keepers (chapter 3 questslice)
- **Elder Ilsa**, the first Vael NPC, waits beside the hub Maw when you first arrive in Agartha. Talk to her to start the chapter.
- **The path:** craft the Spiritwood Staff, kindle your first Wayshrine, awaken a Path, kindle three different shrines, then return to Ilsa for your reward.
- **Journal (`J`):** follow your current goal and discoveries, and reread finished entries. There is also a new "The Keepers" advancement tab, with hidden discoveries.

### Creatures
- **Spirit deer:** rare and shy, in the Mistwood and the Foggy Hills. Feed one Deepwheat or a Spirit Bloom by hand and it leads you to the nearest Vael Wayshrine site within about 512 blocks. Drops **Spirit Hide**.
- **The Hollowed:** emptied Vael in the dark of the Hollowbone biomes. They smell Vril from 32 blocks away, and each hit leaves corruption.

### Structures
- **Vael Wayshrine site:** common, with a dormant shrine and everything needed for a first Kindling.
- **Abandoned Vael Outpost:** a rarer spiritwood lodge with a cache and deepwheat seeds.
- **Glyph Scrolls:** learn a glyph from your Paths without a shrine lesson. Found in site caches, and one is given by Ilsa.

### The Wayfarer Path
A third Path, awakened at a lit shrine. All its glyphs are Self only.

| Glyph | Tier | Vril | What it does |
|---|---|---|---|
| Dash | 1 | 8 | A burst the way you look, on the ground or in the air |
| Glide | 1 | 10 | 20 seconds of slow fall, no fall damage |
| Satchel | 1 | 6 | Your own pack of 9 slots (18 at tier 2), kept on death |
| Steed | 2 | 20 | Calls the Vril Steed |

### Mounts
- **Vril Steed:** a fast stag of light that only you can ride. It drinks 0.4 Vril a second.
- **Spirit Skiff:** Ilsa's reward for the chapter. Call it onto water for 5 Vril.

### Commands
- `/agartha vril awaken` and `tier` accept `wayfarer`; `info` counts the different shrines you have kindled.
- `/agartha npc ilsa` moves Ilsa's home to where you stand; `/agartha npc place <profile>` places a Vael NPC.

## Known issues
- **Being playtested.** Please report what feels off.
- **Placeholders:** the structures, creature models and textures are temporary, and creature sounds are pitched vanilla sounds.
- **Spirit deer:** a fed deer occasionally doesn't lead you to a Wayshrine site and gives no message. The cause isn't found yet.
- **Performance:** the world-generation benchmark has not been rerun with the new creatures and structures.

Full details: [Development changelog](../../CHANGELOG_d.md).
