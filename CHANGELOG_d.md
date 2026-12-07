# Development Changelog

This public GitHub-facing changelog lists the **Minecraft 1.21.1 backport** builds on the `1.21.1-port` branch: development (`d`), general snapshot (`s`), pre-release (`prs`) and stable (`r`) entries. It excludes private-only (`p`) entries. Development prioritizes **Minecraft 26.1.2**; its builds are listed in the changelogs on the `main` branch. Backports release only at larger milestones, about 1–2 builds per major release phase (Alpha, Beta, the full release and so on), and may lag behind the current development branch.

Versions use `major.minor.patch.build-stage-channel`. The stage is `alpha`, `beta` or `full`, and the major number follows it: 1 for Alpha, 2 for Beta, 3 for the first full release, then one more for each later major release. A higher number always means a newer version, whatever the stage or channel. The channel says where a build goes:

- `p`: private build, never published.
- `d`: development build, GitHub only.
- `prs`: pre-release snapshot on GitHub, Modrinth and CurseForge, published before the first stable release of a major or minor version.
- `r`: stable release on GitHub, Modrinth and CurseForge.
- `s`: general snapshot that freezes one development state.

Examples: `1.1.0.1-alpha-d`, `1.1.0.1-alpha-prs`, `2.0.0.1-beta-d`, `3.0.0.0-full-r`.

The fourth number counts builds. Public builds may skip build numbers that stayed private, and snapshots name the source commit they were built from in their release notes or jar metadata. Jar names include the Minecraft version, for example `agartha-1.21.1-1.1.0.1-alpha-d.jar`.

## Versioning change — 2026-12-06

Version numbers changed after `alpha-0.2.2-dev`. `alpha-0.2.3`, which would have been the next release number under the old scheme, was folded into `1.1.0.0-alpha` together with several other additions. `1.1.0.0-alpha` was released only for Minecraft 26.1.2; on 1.21.1 its content ships in `1.1.0.1-alpha`, so this changelog has no `1.1.0.0` entries. After playtesting, the stable Alpha release will ship with a bumped patch number, and then Beta development begins. Earlier releases keep their original names.

## [1.1.0.2-alpha-prs — Minecraft 1.21.1] - 2026-12-07

Pre-release snapshot of the 1.21.1 backport for Modrinth and CurseForge, built from the same source as `1.1.0.2-alpha-d` below. Notes: [Release Notes 1.1.0.2 - 1.21.1](docs/releases/Release%20Notes%201.1.0.2%20-%201.21.1.md).

## [1.1.0.2-alpha-d — Minecraft 1.21.1] - 2026-12-07

**Development build of the 1.21.1 backport.** A fix on top of `1.1.0.1-alpha`, with the same requirements: Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6. Worlds from `1.1.0.1-alpha` carry over. Notes: [Release Notes 1.1.0.2 - 1.21.1](docs/releases/Release%20Notes%201.1.0.2%20-%201.21.1.md).

### Fixed

- Dreams are offered again on later nights. Skipping to night with `/time set night` reset the day count on 1.21.1, so every night set that way counted as the night already rolled and the dream was offered only once. Completing a sleep or setting the time now starts a new night; getting up and lying down again in the same night still gives no second roll.

## [1.1.0.1-alpha-prs — Minecraft 1.21.1] - 2026-12-07

Pre-release snapshot of the 1.21.1 backport for Modrinth and CurseForge, built from the same source as `1.1.0.1-alpha-d` below. Notes: [Release Notes 1.1.0.1 - 1.21.1](docs/releases/Release%20Notes%201.1.0.1%20-%201.21.1.md).

## [1.1.0.1-alpha-d — Minecraft 1.21.1] - 2026-12-07

**Development build of the 1.21.1 backport, and the first backport under the new version numbers.** Targets **Minecraft 1.21.1**, NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6. The previous 1.21.1 build was the `alpha-0.2.2-dev` backport. This one brings the 26.1.2 `1.1.0.0-alpha` content (the dream trials and the Guardian of the Threshold prototype) to 1.21.1, together with the fixes and additions made since. `1.1.0.0-alpha` was not released for 1.21.1, and its changes are included in this entry. Use a fresh world. Notes: [Release Notes 1.1.0.1 - 1.21.1](docs/releases/Release%20Notes%201.1.0.1%20-%201.21.1.md).

### Added

#### Guardian of the Threshold (prototype)

- After Ilsa's Keeper chapter, ask her about the Guardian. Sleeping in an Overworld or Agartha bed with at least 140 current Vril and 30 available attunement then has a 25% chance per night to offer a dream, which you can accept or decline. The view blacks out until the Astral realm is ready.
- Four dream trials, Air, Mirror, Fire and Water, are passed on separate nights before the Guardian appears. Passed trials persist, and passing the Trial of Fire earns the challenge advancement *Empedocles*.
- Failing costs 5% of current Vril, 2 available attunement and 2% corruption, and returns you safely to solid ground by your bed. Items dropped in a dream are returned on waking, kept until there is room if your inventory is full.

<details>
<summary><b>Spoilers:</b> the four dream trials (click to expand)</summary>

- **Air:** platforms flicker and fall away while gusts strengthen over time. Sprinting works at normal speed.
- **Mirror:** three mirrors in a dark corridor: cross your reflection, choose it over its corrupted shadow, then cross while the shadow fades. Reflections fill the walls and ceiling and hold items in the correct hand. You move at 45% speed and can't sprint.
- **Fire:** outrun a wall of fire along a 175-block path through a forest and up a volcano with an obsidian trail. The intro lights the path from the far end towards you. The wall holds for about 3 s, then moves at about 3.2 blocks/s. Lava pits slow you but don't fail the trial, and fire and lava don't damage you.
- **Water:** follow one of four silver lantern paths through a 240-block-wide, 44-block-deep ocean to a lit portal, against a gentle shifting current that you can always counter. Touching an air bubble or straying from the path ends the attempt: the warning starts at 14.5 blocks and you fail at 17. A rising chime and a silver trail lead you back. Swimming is equally fast in every direction.

</details>

<details>
<summary><b>Spoilers:</b> the Guardian fight and its reward (click to expand)</summary>

- **The fight:** one health pool of 438. *Astral* runs to 75%, *the forms* (including a slamming Sentinel) to 45%, and *the collapsing threshold* to the end, with a safe ring that shrinks and no time limit. The Guardian turns with you at once, so it always faces you.
  - The exposed blue core takes damage after a stagger, and hits on it flash red. Guarded hits spark and clang in every phase.
  - Below 25% health each threshold volley adds 1–2 random spells, and below 5% it adds 2–3, each with its own telegraph.
  - Stay off the platforms too long and the floor bursts into smokeless spirit fire until you reach one. Fire contact itself does no damage.
  - The arena is nearly pitch dark with black fog beyond 40 blocks, and the Guardian's eyes, core and all particles glow.
- Victory grants the Astral Core and a faction choice that you can recover later. Tier 3/4 magic is phase 6 content.

</details>

- **Journal → Dream status** shows progress and recovers pending rewards and choices. The dream HUD names the trials "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water".
- Operator commands: `/agartha boss guardian start | phase | chance | conditions | status | stop | debug clear`, plus `/agartha boss guardian trials pass <air|mirror|fire|water|all> [player]` to mark trials passed (with their advancements) and `/agartha boss guardian trials reset [player]` to undo them. Debug dreams grant no progress and charge no costs. The server config exposes chance and costs under `guardian_prototype`.
- `/agartha vril max <value>` sets maximum and current Vril for testing.

#### Polar Maws and the Keepers

- Items dropped into a Polar Maw fall through it and land on the return platform on the other side:
  - from the Overworld, the Agartha hub Maw
  - on the way back, the thrower's own Overworld Maw, or the world spawn if they never came through one
- Elder Ilsa (and the Keepers) turn and point toward the nearest Wayshrine when asked, while you talk and for about 10 seconds afterwards. A leyline node's Wayshrine counts too.

#### Shader packs (Iris)

- The Astral realm keeps its own sky (the dark End sky in trials, a black void for the Guardian) instead of the pack's End sky. Agartha draws it over the pack's frame.
- Each trial's fog is passed to the pack at the same distance and colour as without shaders.
- Mirror: the corridor stays dark, while your reflection and the shadows stay visible.

### Changed

- Wayshrines: widening your well takes one click and no longer puts out the shrine. Each Path level-up grants 30 extra maximum Vril and puts out the shrine.
- Spells: Shadow deals 9 magic damage (was 6) and Drain 6 (was 4).
- The Hollowed deal 6 damage (was 4), and killing one grants 1 attunement.
- Polar Maws are slightly more common in the Overworld and Agartha.
- Polar Compass recipe: a compass surrounded by 8 snowballs (no packed ice).
- The Vael sword and tools are held like tools in third person.
- Before your first crossing, the journal's first entry suggests exploring the polar regions or crafting a Polar Compass, instead of describing Agartha as already reached.

### Fixed

- Parts of a custom sky could drop out under shader packs and show the pack's sky in patches with straight edges.

### Minecraft 1.21.1

- Beds in Agartha let you sleep at night, so dreams can start there. Sleeping through the night in Agartha ends it, as in the Overworld.
- Astral realm without shader packs: vanilla's End sky.
- The Guardian fight's darkness comes from a dimmed lightmap, and your brightness setting is ignored during it.
- Dream clients send their movement keys to the server, so older clients cannot join a server running this build.
- Fixes from playtesting:
  - The game no longer crashes on launch.
  - The dream screens are no longer blurred.
  - The Guardian arena's blue floor fire is drawn with transparency.
  - The Keepers advancement tab shows its background.
- 5,671 Java tests and the headless dream validation pass. Distant Horizons and multiplayer are unverified.

### Performance

- World-generation benchmark on Minecraft 26.1.2 (seeds 12345, 24680, 37015, five runs each): Agartha runs at 1.03× vanilla median chunk throughput, with chunk p95 at 39.0 ms (vanilla 46.8 ms). It has not been rerun on 1.21.1. See [Benchmark History](docs/testing/Benchmark%20History.md).

### Known issues

- Dream arenas, the Guardian's model, effects and sounds are placeholders, as are the 0.2.2 structures and creature assets.
- The dreams are built for one player. Multiplayer and party fights are not supported yet.
- The dream trials have been checked only with Complementary Reimagined.
- A fed spirit deer occasionally doesn't lead you to a Wayshrine site.

## [alpha-0.2.2-dev — Minecraft 1.21.1 backport] - 2026-12-05

**First backport build of Agartha**, based on the Alpha 0.2.2 development content at `alpha` commit `3b65bae`. Targets Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6. Build: `agartha-1.21.1-alpha-0.2.2-dev.jar`. It brings the content prototype (roadmap phase 5): chapter 3 "The Keepers", the first creatures, two structures, the Wayfarer Path and two mounts, together with everything from the earlier 26.1.2 builds (worldgen, Polar Maws and the Vril magic prototype). The magic guide ([docs/magic/Vril Magic System.md](docs/magic/Vril%20Magic%20System.md)) covers the Wayfarer Path and Glyph Scrolls. Requires a fresh world; downgrading Minecraft 26.1.2 saves is unsupported.

### Backport changes

- Fixed the Polar Compass ignoring loaded Overworld Maws outside its predicted spawn locations. Cached searches now refresh periodically to discover newly built or loaded Maws.
- Ported sky, seam portals, day/night lighting, items, chests, Vael armour and wings, creature rendering and saved player data to Minecraft 1.21.1 APIs.
- Converted biome, world-generation, recipe, ritual and model resources for 1.21.1.
- Laced pale oak uses Agartha's pale wood; unsupported later-version vegetation is omitted.
- Verified 5,578 Java tests, dedicated-server chunk generation, and client rendering with vanilla and Iris/Complementary. Multiplayer and Distant Horizons remain unverified.
- Automated testing has been performed, and core mechanics have been tested manually in Creative mode. The full headless validation suite was stopped before completion; exhaustive Survival progression and multiplayer testing remain outstanding.


### Added

#### Questslice of Chapter 3: The Keepers

- **Elder Ilsa**, the first Vael NPC, waits on level ground beside the hub Maw the first time
  you arrive in Agartha (she comes back if she goes missing). Talking to her opens a dialog
  with her portrait and numbered choices; she explains the chapter, points the way to the
  nearest Wayshrine site, and answers questions about the Hollowed.
- The chapter: meet Ilsa, craft the Spiritwood Staff, kindle a first Wayshrine, awaken a Path,
  kindle three different shrines, and return to her for the **Spirit Skiff**. Progress is kept in
  advancements (a new "The Keepers" tab, with hidden discoveries). After each Kindling a message
  says how many different shrines count so far, or that this one was already kindled.
- **Journal** (`J`): a book with tabs (The Keepers, Discoveries) like the Wayshrine dialog. The
  left page lists the steps up to the current goal and your discoveries, a page at a time; click
  any entry, finished ones too, to read its page on the right, with live progress for "Three
  Flames".
- NPCs and their dialogue are data (`data/agartha/agartha/npc/`, `dialogue/`) with conditions
  and actions; the server checks every choice.

#### Creatures

- **Spirit deer**, rare and solitary, in the Mistwood and the Foggy Hills. Shy and quick: they
  flee sprinting players and anyone who hurt them. Feed one Deepwheat or a Spirit Bloom from your
  hand and it leads you to the nearest Vael Wayshrine site (up to about 512 blocks away),
  floating fast over drops, cliffs and water on a trail of light while you keep up. Offer it
  anything else and it tells you what it eats. Caught under an overhang, it turns
  see-through and passes through the rock. They drop **Spirit Hide**, rarely a
  spirit bloom.
- **The Hollowed**, emptied Vael, in the dark of the Hollowbone biomes. They smell Vril from
  32 blocks away and walk toward anyone carrying 10 or more. Each hit leaves 1% corruption.
  They drop bones and sometimes a Hollowbone Shard.
- Models and textures are placeholders; sounds are pitched vanilla sounds.

#### Structures

- **Vael Wayshrine site**, small and common on dry, level land away from leyline nodes: a dormant
  Wayshrine with its bowl, four unlit candles and a charged crystal already set out, and a
  Keeper's cache (Raw Vael, Deepwheat for a spirit deer, candles, often flint and steel and a Vril
  crystal, sometimes a Glyph Scroll, and a note). Everything needed for a first Kindling.
- **Abandoned Vael Outpost**, rarer and always off the leylines: a spiritwood lodge with a cold
  stove, a cache, a duty roster and deepwheat seeds.
- **Glyph Scroll**: teaches a glyph from your Paths for free, without a shrine lesson. Found in
  site caches, and given once by Ilsa when you tell her you have awakened a Path.

#### The Wayfarer Path

- A third Path to awaken at a lit shrine, with its own tiers and lessons. All its glyphs are
  Self only:
  - **Dash** (tier 1, 8 Vril): a burst the way you look, on the ground or in the air.
  - **Glide** (tier 1, 10 Vril): 20 seconds of slow drifting fall, no fall damage.
  - **Satchel** (tier 1, 6 Vril): the Wayfarer's Satchel, your own pack of 9 slots (18 at tier 2),
    kept on death.
  - **Steed** (tier 2, 20 Vril): calls the **Vril Steed**, a fast stag of light only you ride.
    After a jump or off a ledge it glides down gently. It drinks 0.4 Vril a second and fades
    when you run dry or stray 48 blocks from it. Casting it again while it is out sends it away,
    for free.

#### Mounts

- **Spirit Skiff**: Ilsa's reward for the chapter. The binding calls a glowing skiff onto water
  for 5 Vril, with a wisp that helps it along. It finds room on the water a little way from
  where you aim, so it can be called close to a shore. The binding is never used up; calling again sends
  the old skiff away wherever it is, and Ilsa gives a new binding if you lose it.
- **Vril Steed**: see the Wayfarer Path above.

#### Commands and docs

- `/agartha vril awaken` and `tier` accept `wayfarer`; `info` also counts the different shrines
  you have kindled. `reset` forgets them too.
- `/agartha npc ilsa` moves Elder Ilsa's home to where you stand; `/agartha npc place <profile>`
  places a Vael NPC.
- `tools/validate_seed.py --structures` finds, generates and checks both structures headless,
  and places Ilsa.
- The [content prototype playtest](docs/testing/agartha-content-prototype-playtest.md).

### Known issues

- A fed spirit deer occasionally doesn't lead to a Wayshrine site, without saying why (no "knows
  of no shrine nearby" message). The cause isn't found yet.

### Performance

- **Benchmark pending:** the world-generation benchmark has not yet been rerun with the new
  creatures and structures. Results will be added in a later development update.
