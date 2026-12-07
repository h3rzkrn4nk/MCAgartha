# Agartha: The Hollow Realm — Alpha 1.1.0.1 for Minecraft 1.21.1

**Second backport build** · **Development build and pre-release snapshot**

**Builds:** `1.1.0.1-alpha-d` (GitHub development build) and `1.1.0.1-alpha-prs` (pre-release snapshot on Modrinth and CurseForge), built from the same source · **Minecraft:** 1.21.1 · **NeoForge:** 21.1.268 · **Java:** 21 · **GeckoLib:** 4.9.6 for NeoForge

**JAR:** `agartha-1.21.1-1.1.0.1-alpha-d.jar` or `agartha-1.21.1-1.1.0.1-alpha-prs.jar`

This build brings Alpha 1.1.0 from Minecraft 26.1.2 to Minecraft 1.21.1. It follows the first backport, Alpha 0.2.2, and is the first public 1.21.1 build since then. It is an Alpha build for playtesting: numbers will change between builds, and worlds made with it may not carry over to later ones.

> **Use a fresh world.**

## Development priority and backport releases

Development prioritizes **Minecraft 26.1.2**. Backports release only at larger milestones, with approximately **1–2 builds per major release phase** (Alpha, Beta, full release). Expect backports to lag behind ongoing development.

## New since the 0.2.2 backport

The content matches the 26.1.2 build `1.1.0.0-alpha`; see its [release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.0-alpha-d/docs/releases/Release%20Notes%201.1.0.0-alpha-d.md) for the full list. In short:

- **The Guardian of the Threshold (prototype):** finish Ilsa's Keeper chapter and ask her about the Guardian. Then sleep in an Overworld or Agartha bed with at least 140 current Vril and 30 available attunement to be offered a dream. Four dream trials (Air, Mirror, Fire and Water) come first, one a night, then the Guardian fight in the Astral realm.
- **Balance and fixes:** the Polar Compass recipe is now a compass surrounded by 8 snowballs. Shadow and Drain deal more damage. Polar Maws are slightly more common. Hollowed hit harder and grant attunement. Several Wayshrine changes are included.
- **New version numbers:** `major.minor.patch.build-stage-channel`, as on 26.1.2. `d` builds are published on GitHub only, `prs` builds also on Modrinth and CurseForge.

This build also has fixes that the 26.1.2 build will receive in 1.1.0.1:

- **Items through the Maw:** items dropped into a Polar Maw fall through it and land on the return platform on the other side.
  - From the Overworld, that's the Agartha hub Maw.
  - On the way back, it's the Overworld Maw the thrower came down through, or the world spawn if they never came through one.
- **Journal:** before your first crossing, the first entry no longer says you have reached Agartha. It suggests exploring the polar regions or crafting a Polar Compass.
- **Elder Ilsa points the way:** ask her for the nearest Wayshrine and she turns and points toward it. She keeps pointing while you talk and for about 10 seconds afterwards. A leyline node's Wayshrine counts too.
- **Trial names:** the dream HUD names the trials "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water".
- **Empedocles:** passing the Trial of Fire earns the challenge advancement *Empedocles*.
- **Guardian:**
  - It turns with you at once, so in the collapsing threshold it always faces you.
  - Guarded hits spark and clang in every phase again, also right after a phase change.
- **Debug commands:**
  - `/agartha boss guardian trials pass <air|mirror|fire|water|all> [player]` marks trials passed and awards their advancements.
  - `/agartha boss guardian trials reset [player]` undoes them.

## Changes for Minecraft 1.21.1

Everything listed for the 0.2.2 backport still applies. In addition:

- **Sleeping in Agartha:** beds let you sleep at night, so dreams can start there. Sleeping through the night in Agartha ends it, as in the Overworld. The 0.2.2 backport refused sleep in Agartha.
- **Astral realm sky:** without a shader pack, the realm uses vanilla's End sky, and the Guardian fight has no sky. With a shader pack, Agartha draws the End sky, or the black void, over the pack's frame, the same way the Agartha sky is drawn.
- **Guardian darkness:** the fight's near darkness comes from a dimmed lightmap. Your brightness setting is ignored for the duration of the fight.
- **Dream movement:** on 1.21.1 the server does not receive a walking player's movement keys. During dreams the client sends them, so that Air wind and Water swimming react to your input. Older clients cannot join a server running this build.
- **Mirror reflections** are drawn with a mirrored player model. Your reflection's held items and arm poses swap sides, as on 26.1.2.
- **Water dream:** water in the Astral realm is drawn as full blocks with the vanilla renderer, and with Sodium 0.6 and 0.8 for 1.21.1.

Fixes from playtesting this backport:

- The game no longer crashes on launch.
- The dream status and dream offer screens are no longer blurred.
- The Guardian arena's blue floor fire is drawn with transparency.
- The Keepers advancement tab shows its background instead of the missing texture.

## Installation and worlds

1. Create a Minecraft **1.21.1** instance with **NeoForge 21.1.268** and **Java 21**.
2. Install **GeckoLib 4.9.6 for NeoForge 1.21.1** and the regular Agartha JAR in the instance's `mods` folder.
3. Use a **fresh world**. Worlds from Minecraft 26.1.2 cannot be downgraded to this build, and worlds from 0.2.2 are not supported.

## Verification and known limitations

- **5,671 Java tests pass.**
- The headless dream validation passes on a dedicated server (seed 12345). It builds all five arenas and simulates Air, Mirror and Fire sessions, item return, simultaneous sessions and offer handling.
- The dream trials and the Guardian fight have been played on a 1.21.1 client. Not every fix in this build has been re-checked in game yet.
- Known limitations of the 0.2.2 backport still apply. Distant Horizons, multiplayer and exhaustive terrain parity are unverified.
- Dream arenas, the Guardian's model, effects and sounds are placeholders. Models, textures, sounds and balance remain subject to change during Alpha development.

Please include **Minecraft 1.21.1**, the Agartha build, NeoForge and GeckoLib versions, any shader or LOD mods, and the relevant logs when reporting a problem.
