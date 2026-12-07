# Agartha: The Hollow Realm — Alpha 1.1.0.1 (pre-release snapshot)

**Version:** `1.1.0.1-alpha-prs` (jar `agartha-26.1.2-1.1.0.1-alpha-prs.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

> **Pre-release snapshot.** This is a public test build ahead of the first stable Alpha release, not the finished Alpha. It is for playtesting: numbers will change between builds. It is built from the same source as the GitHub development build `1.1.0.1-alpha-d`.

Your dreams turn against you, and now the way down is a little kinder. This patch follows `1.1.0.0-alpha` with fixes from playtesting the dream trials and the Guardian of the Threshold, and a few small additions.

> **Use a fresh world** if you are coming from a build before `1.1.0.0-alpha`. Worlds from `1.1.0.0-alpha` carry over.

The magic guide is **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.1-alpha-d/docs/magic/Vril%20Magic%20System.md)**. Everything that came with `1.1.0.0-alpha`, including the dream trials and the Guardian, is described in its [release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.0-alpha-d/docs/releases/Release%20Notes%201.1.0.0-alpha-d.md).

## New

- **Items through the Maw:** items dropped into a Polar Maw fall through it and land on the return platform on the other side.
  - From the Overworld, that's the Agartha hub Maw.
  - On the way back, it's the Overworld Maw the thrower came down through, or the world spawn if they never came through one.
- **Elder Ilsa points the way:** ask her (or a Keeper) for the nearest Wayshrine and she turns and points toward it. She keeps pointing while you talk and for about 10 seconds afterwards. A leyline node's Wayshrine counts too.
- **Empedocles:** passing the Trial of Fire earns a challenge advancement.

## Changed

- **Trial names:** the dream HUD names the trials "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water".
- **Journal:** before your first crossing, the first entry no longer says you have reached Agartha. It suggests exploring the polar regions or crafting a Polar Compass.

## Fixed

- **Guardian:**
  - It turns with you at once, so in the collapsing threshold it always faces you.
  - Guarded hits spark and clang in every phase again. After a phase change they used to stay silent for a long time.

## Commands (operators)

- `/agartha boss guardian trials pass <air|mirror|fire|water|all> [player]` marks trials passed and awards their advancements, as a real pass would.
- `/agartha boss guardian trials reset [player]` marks every trial unpassed again and takes those advancements back.

## Known issues

- **Being playtested.** Please report what feels off, especially trial difficulty and the Guardian's balance.
- **Placeholders:** the dream arenas, the Guardian's model and its effects and sounds are temporary, as are the structures, creature models and creature sounds from 0.2.2.
- **Single player only:** the dreams are built for one player. Multiplayer and party fights are not supported yet.
- **Shader packs:** the dream trials have been checked only with Complementary Reimagined.

Full details: [Release changelog](../../CHANGELOG_r.md).
