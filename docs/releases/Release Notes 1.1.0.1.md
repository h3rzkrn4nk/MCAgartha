# Agartha: The Hollow Realm — Alpha 1.1.0.1

**Minecraft 26.1.2 and Minecraft 1.21.1** · **Development build and pre-release snapshot**

Your dreams turn against you, and now the way down is a little kinder. Alpha 1.1.0.1 follows `1.1.0.0-alpha` with fixes from playtesting the dream trials and the Guardian of the Threshold, and a few small additions. It also brings the whole of Alpha 1.1.0 to **Minecraft 1.21.1**, the first 1.21.1 build since the Alpha 0.2.2 backport.

> **Pre-release.** These are Alpha builds for playtesting, not the finished Alpha release. Numbers will change between builds.

## Downloads

Each Minecraft version has two builds made from the same source: `d` is the GitHub development build, `prs` the pre-release snapshot on Modrinth and CurseForge. They play the same; pick one.

| Minecraft | NeoForge | Java | GeckoLib (NeoForge) | JAR |
|---|---|---|---|---|
| **26.1.2** | 26.1.2.129 | 25 | 5.5.2 | `agartha-26.1.2-1.1.0.1-alpha-d.jar` / `agartha-26.1.2-1.1.0.1-alpha-prs.jar` |
| **1.21.1** | 21.1.268 | 21 | 4.9.6 | `agartha-1.21.1-1.1.0.1-alpha-d.jar` / `agartha-1.21.1-1.1.0.1-alpha-prs.jar` |

**Minecraft 26.1.2 is the main version.** Development happens there first. Backports to 1.21.1 come only at larger milestones, about 1–2 builds per release phase (Alpha, Beta, full release), and may lag behind.

## Worlds

- **26.1.2:** worlds from `1.1.0.0-alpha` carry over. Coming from an older build, use a fresh world.
- **1.21.1:** use a fresh world. Worlds from the 0.2.2 backport are not supported, and 26.1.2 worlds cannot be moved down to 1.21.1.

## New in 1.1.0.1 (both versions)

- **Items through the Maw:** items dropped into a Polar Maw fall through it and land on the return platform on the other side.
  - From the Overworld, that's the Agartha hub Maw.
  - On the way back, it's the Overworld Maw the thrower came down through, or the world spawn if they never came through one.
- **Elder Ilsa points the way:** ask her (or a Keeper) for the nearest Wayshrine and she turns and points toward it. She keeps pointing while you talk and for about 10 seconds afterwards. A leyline node's Wayshrine counts too.
- **Empedocles:** passing the Trial of Fire earns a challenge advancement.

### Changed

- **Trial names:** the dream HUD names the trials "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water".
- **Journal:** before your first crossing, the first entry no longer says you have reached Agartha. It suggests exploring the polar regions or crafting a Polar Compass.

### Fixed

- **Guardian:**
  - It turns with you at once, so in the collapsing threshold it always faces you.
  - Guarded hits spark and clang in every phase again. After a phase change they used to stay silent for a long time.

### Commands (operators)

- `/agartha boss guardian trials pass <air|mirror|fire|water|all> [player]` marks trials passed and awards their advancements, as a real pass would.
- `/agartha boss guardian trials reset [player]` marks every trial unpassed again and takes those advancements back.

## New for Minecraft 1.21.1 players

1.21.1 skipped `1.1.0.0-alpha`, so this build also brings everything from it. The [1.1.0.0-alpha changelog entry](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.0-alpha-d/CHANGELOG_d.md) has the full list. In short:

- **The Guardian of the Threshold (prototype):** finish Ilsa's Keeper chapter and ask her about the Guardian. Then sleep in an Overworld or Agartha bed with at least 140 current Vril and 30 available attunement to be offered a dream. Four dream trials (Air, Mirror, Fire and Water) come first, one a night, then the Guardian fight in the Astral realm.
- **Balance and fixes:** the Polar Compass recipe is now a compass surrounded by 8 snowballs. Shadow and Drain deal more damage. Polar Maws are slightly more common. Hollowed hit harder and grant attunement. Several Wayshrine changes are included.
- **New version numbers:** `major.minor.patch.build-stage-channel`, as on 26.1.2.

### Differences on 1.21.1

Everything listed for the 0.2.2 backport still applies. In addition:

- **Sleeping in Agartha:** beds let you sleep at night, so dreams can start there. Sleeping through the night in Agartha ends it, as in the Overworld. The 0.2.2 backport refused sleep in Agartha.
- **Astral realm sky:** without a shader pack, the realm uses vanilla's End sky, and the Guardian fight has no sky. With a shader pack, Agartha draws the End sky, or the black void, over the pack's frame, the same way the Agartha sky is drawn.
- **Guardian darkness:** the fight's near darkness comes from a dimmed lightmap. Your brightness setting is ignored for the duration of the fight.
- **Dream movement:** during dreams the client sends its movement keys to the server, so that Air wind and Water swimming react to your input. Older clients cannot join a server running this build.
- **Mirror reflections** use a mirrored player model. Your reflection's held items and arm poses swap sides, as on 26.1.2.
- **Water dream:** water in the Astral realm is drawn as full blocks with the vanilla renderer, and with Sodium 0.6 and 0.8 for 1.21.1.

Fixed while playtesting the backport:

- The game no longer crashes on launch.
- The dream status and dream offer screens are no longer blurred.
- The Guardian arena's blue floor fire is drawn with transparency.
- The Keepers advancement tab shows its background instead of the missing texture.

## Installation

1. Create a NeoForge instance for your Minecraft version with the NeoForge and Java versions from the table above.
2. Put the matching **GeckoLib for NeoForge** and one Agartha JAR in the instance's `mods` folder.
3. Start a world (see [Worlds](#worlds)).

The magic guide is **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.1-alpha-d/docs/magic/Vril%20Magic%20System.md)**.

## Known issues

- **Being playtested.** Please report what feels off, especially trial difficulty and the Guardian's balance.
- **Placeholders:** the dream arenas, the Guardian's model and its effects and sounds are temporary, as are the structures, creature models and creature sounds from 0.2.2.
- **Single player only:** the dreams are built for one player. Multiplayer and party fights are not supported yet.
- **Shader packs:** the dream trials have been checked only with Complementary Reimagined.
- **1.21.1:** the dream trials and the Guardian fight have been played on a 1.21.1 client, but not every fix in this build has been re-checked in game. Distant Horizons, multiplayer and exact terrain parity with 26.1.2 are unverified.

When reporting a problem, include your Minecraft version, the Agartha build, your NeoForge and GeckoLib versions, any shader or LOD mods, and the relevant logs.

## Checksums (SHA-256)

```
aac7a3a1755681c8ec9d27086cd7cbb7c9f03972203559053080b184e117ac34  agartha-26.1.2-1.1.0.1-alpha-d.jar
f754430dec3102b68d412558d4a9df09a0da712835c82767a10e0e62d03720d3  agartha-26.1.2-1.1.0.1-alpha-prs.jar
60524bc966027e31c6afac62c12a9cf8afffbde6a603619834da089640b01a76  agartha-1.21.1-1.1.0.1-alpha-d.jar
bf67283421e270e2662eb43f1264b1cdf86b5bbb6b5519d048d27896233408b5  agartha-1.21.1-1.1.0.1-alpha-prs.jar
```

Full details: [Development changelog](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.1-alpha-d/CHANGELOG_d.md).
