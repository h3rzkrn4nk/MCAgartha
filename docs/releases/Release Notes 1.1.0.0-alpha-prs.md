# Agartha: The Hollow Realm — Alpha 1.1.0.0 (pre-release snapshot)

**Version:** `1.1.0.0-alpha-prs` (jar `agartha-26.1.2-1.1.0.0-alpha-prs.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

> **Pre-release snapshot.** This is a public test build ahead of the first stable Alpha release, not the finished Alpha. It is for playtesting: numbers will change between builds, and worlds made with it may not carry over to later ones. It is built from the same source as the GitHub development build `1.1.0.0-alpha-d`.

Your dreams turn against you. Once you have walked with the Keepers, a night's sleep can pull you into the Astral realm: four dream trials, then the **Guardian of the Threshold**, Agartha's first boss.

> **Use a fresh world.**

The magic guide is **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v1.1.0.0-alpha-d/docs/magic/Vril%20Magic%20System.md)**.

## New version numbers
Versions now read `major.minor.patch.build-stage-channel`, for example `1.1.0.0-alpha-d`. The first number is the stage: 1 is Alpha, 2 Beta, 3 the full release. The last part says where a build is published:
- `d`: development build, GitHub only.
- `prs`: pre-release snapshot, on Modrinth and CurseForge too.
- `r`: stable release.
- `s`: general snapshot.

`alpha-0.2.3`, which would have been the next release number under the old scheme, was folded into `1.1.0.0-alpha` together with several other additions. After playtesting, the stable Alpha release will ship with a bumped patch number, and then Beta development begins. Earlier releases keep their original names.

## Highlights

### The Guardian of the Threshold (prototype)
- **How to start:** finish Ilsa's Keeper chapter and ask her about the Guardian. Then sleep in an Overworld or Agartha bed with at least 140 current Vril and 30 available attunement. There is a 25% chance each night of being offered a dream; accept or decline it.
- **Four trials, one a night:** Air, Mirror, Fire and Water must be passed on separate nights before the Guardian appears. Trials you pass stay passed.
- **Failing** costs 5% of your current Vril, 2 available attunement and 2% corruption. You always wake safely in your bed. Items you drop in a dream are returned when you wake.
- **Journal → Dream status** shows your progress and recovers any pending reward or choice.

### The dream trials

<details>
<summary><b>Spoilers:</b> what each trial asks of you (click to expand)</summary>

- **Air:** cross platforms that flicker and fall away, against gusts that grow stronger over time. Sprinting works.
- **Mirror:** three mirrors in a dark corridor. Walk through your reflection, choose the true reflection over its corrupted shadow, then cross while the shadow fades. Reflections fill the walls and ceiling around you. You walk slowly and can't sprint.
- **Fire:** outrun a wall of fire along a 175-block path through a forest and up a volcano. It holds for about 3 seconds, then follows you. Lava pits slow you down but don't end the trial, and fire doesn't hurt you here.
- **Water:** follow one of four silver lantern paths through a deep, wide ocean to a portal, and push against a gentle shifting current. Touching an air bubble or straying from the path ends the attempt; a rising chime and a silver trail warn you first.

</details>

### The fight

<details>
<summary><b>Spoilers:</b> how the Guardian fights and what winning grants (click to expand)</summary>

- **One health pool of 438** across three phases:
  - *Astral*, down to 75%: dodge astral currents.
  - *The forms*, down to 45%: the Guardian takes new shapes, including a Sentinel that slams the ground.
  - *The collapsing threshold*: a safe ring keeps shrinking.
- **Its core is exposed after it staggers.** Hits on the blue core flash red; guarded hits spark and clang.
- **Below 25% health** it casts desperate extra spells, each with its own warning.
- **Platforms:** stay off the floor for too long and it bursts into spirit fire, until you climb onto a platform.
- **The arena** is almost pitch dark, so the Guardian's glowing eyes and core, the fire and every attack stand out.
- **Winning** grants the Astral Core and a faction choice; you can recover the choice later from the journal. The tier 3 and 4 magic it unlocks comes in a later phase.

</details>

### Magic and the world
- **Wayshrines:** widening your well takes one click and no longer puts out the shrine. Each Path level-up grants 30 extra maximum Vril and puts out the shrine.
- **Spells:** Shadow deals 9 damage (was 6) and Drain 6 (was 4).
- **The Hollowed** hit harder (6 damage, was 4), and killing one grants 1 attunement.
- **Polar Maws** are slightly more common in the Overworld and in Agartha.
- **Polar Compass recipe:** a compass surrounded by 8 snowballs (packed ice is no longer needed).
- **Vael sword and tools** are held like tools in third person.

### Shader packs (Iris)
- **Sky:** the Astral realm keeps its own sky instead of the pack's End sky.
- **Fog:** each trial's fog matches the look without shaders.
- **Mirror:** the corridor stays dark, while your reflection and the shadows stay visible.
- **Fixed:** patches of the shader pack's sky with straight edges could show through custom skies.

### Commands (operators)
- `/agartha boss guardian start | phase | chance | conditions | status | stop | debug clear` tests the dream flow. Debug dreams don't grant progress or charge failure costs.
- `/agartha vril max <value>` sets your maximum and current Vril.

### Performance
A world-generation benchmark (three seeds, five runs each) puts Agartha at **1.03×** vanilla chunk throughput.

## Known issues
- **Being playtested.** Please report what feels off, especially trial difficulty and the Guardian's balance.
- **Placeholders:** the dream arenas, the Guardian's model and its effects and sounds are temporary, as are the structures, creature models and creature sounds from 0.2.2.
- **Single player only:** the dreams are built for one player. Multiplayer and party fights are not supported yet.
- **Shader packs:** the dream trials have been checked only with Complementary Reimagined.
- **Spirit deer:** a fed deer occasionally doesn't lead you to a Wayshrine site and gives no message.

Full details: [Changelog](../../CHANGELOG_r.md) · [Development changelog](../../CHANGELOG_d.md).
