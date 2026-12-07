# Agartha: The Hollow Realm — Beta 2.0.5.3 (development build)

**Version:** `2.0.5.3-beta-d` (jar `agartha-26.1.2-2.0.5.3-beta-d.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

> **Pre-release.** This is the first Beta development build, for playtesting. Numbers will change between builds, and parts of it have not been played through yet. It is published on GitHub only.

> **Update, 2026-12-07:** `2.0.5.3` replaces the `2.0.5.2` files. The only change: spells are much cheaper in the Guardian fight. Worlds carry over.

**The magic system is complete enough to build a character around.** The prototype's handful of glyphs is now 67, with a fourth Path, five tiers, spell levels and Mastery.

How it all works: **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v2.0.5.3-beta-d/docs/magic/Vril%20Magic%20System.md)**.

> **Worlds from `1.1.0.x-alpha`:** back up before you open one. Characters and Paths carry over. The new, flatter terrain appears only in chunks you haven't visited, so expect seams. A fresh world gives the best result.

## Magic

### Paths

- **A fourth Path, the Seeker.** It awakens at a Wayshrine after you have visited 3 leyline nodes.
- **Two Paths at a time.** The first is your primary Path. A third can only be awakened by quieting one; a quieted Path keeps its progress. If your save already has three, the lowest is quieted.
- **Five tiers.** Tier 4 needs the Guardian of the Threshold; tier 5 needs your faction choice.
- **The primary Path refills your Vril** in its own way: Keeper in bright light, Hollow in darkness, Wayfarer by travelling on foot, Seeker by discovering new ground. A new biome raises a Seeker's maximum Vril for good.
- **Hunger (Hollow):** every kill returns some Vril.

### Glyphs and spells

- **7 Forms, 48 Effects and 12 Modifiers.** New Forms include Touch, Ring, Beam, Rune and Cone.
- **Every Path can fight from tier 1**, with Radiance (Keeper), Shadow (Hollow), Windcut (Wayfarer) and Truestrike (Seeker).
- **Spell levels:** spend experience at a kindled Wayshrine to raise each Form and Effect from 1 to 10. Levels 5 and 10 each unlock something special.
- **Mastery:** spend Insight to make a glyph stronger, cheaper or quicker to recover.
- **Invert** turns an Effect into its opposite. The glyph wheel tells you what that will be.
- **Rare glyphs:** Vael Relic Tablets, found in Vael sites, teach glyphs no shrine does. Your faction choice grants one more.

### Corruption

- **Corruption now runs to 100%**, and each stage changes how you cast. Hollow magic grows stronger and cheaper; Keeper magic grows dearer.
- **At 100% your Vril burns out** for 10 minutes. A Hollow doesn't burn out, but pays more for every cast instead.

### Interface

- The glyph wheel shows each active Path on its own ring, and only the glyphs you can cast now.
- Saved spells are kept separately for each pair of Paths.
- The Vril and corruption bars show numbers, and quick-cast slots show their key bindings.
- Wayshrines have new Spell levels, Mastery and Progress tabs.

## Dreams and the Guardian

- **The trials have changed.** Some are harder, some shorter, and your primary Path can matter. A failed trial no longer tells you why.
- **Spells cost Vril in the Guardian fight**, less than in the waking world, and none regenerates while you dream.

<details>
<summary><b>Spoilers:</b> the Guardian</summary>

- It has 745 health (was 438), and spells cost 0.3× their usual Vril.
- It turns desperate at 30% health and makes its last stand at 12%. One hit can't carry it past a phase.

</details>

## World

- **Flatter land** with gentler slopes into the hills.
- Ominous Woods, Sunscorch Scrub and Hot Springs are much smaller; Verdant Canopy and Plains cover more.
- Elder Ilsa now keeps the Wayshrine she points you to marked until you kindle your first shrine.

## Commands (operators)

- `/agartha vril level <glyph> <1-10>` sets a spell level.
- `/agartha vril quiet|reopen|primary <path>` changes your Paths.
- `/agartha vril insight <n>` and `/agartha vril mastery <glyph> <rank>` set Mastery.
- The creative menu has a Debug Wayshrine and a Relic Tablet for each rare glyph.

## Known issues

- **Not fully playtested.** Many of the new glyphs and the latest changes have only been checked by automated tests. Please report what doesn't work or feels off.
- **Not tested in multiplayer.** The dreams are still built for one player.
- **Placeholders:** many glyph and status icons, the Relic Tablet, the dream arenas and the Guardian's model are temporary.
- **Trial Of Fire**: In the intro, minecraft fire and fire particles are not aligned properly (minor visual issue)
- **Trial Of Fire**: Intro animation pauses for too long before turning around

## Still missing/planned for magic system

These come from the design documents and are not in this build. Plans may change.

- **Shrines and rituals**
  - Different shrines for each path, at different locations, each requiring different rituals and offerings: the Hollow Altar, the Wayfarers' Waystone and the Seekers' Star Lens. For now everything happens at Wayshrines.
  - New rituals: Cleansing, Binding, Rain, Return, Sigil-making, Rekindling and Unlearning. The Kindling is the only one so far.
- **Paths and progression**
  - A passive ability for each Path at tiers 1, 2, 4 and 5. Only the Hollow's Hunger exists.
  - Faction standing, which makes a Path's spells cheaper or dearer.
  - Glyphs from quests and characters. Wayshrine lessons stand in for them.
  - More sources of attunement and Insight: story chapters, side quests, further bosses and corrupted creatures.
  - Endings that change how magic behaves.
- **Items**
  - The Vril Rod, Moonglass Staff and Vril Gauntlet.
  - The Glyph Chisel, Glyph Fragments, a Vril Lantern, brews and Vril-restoring food.
  - Vril crystals that slowly regrow on leylines.
  - A way to obtain and use the Turning Sigil, and a Spirit Skiff that can dive.
  - Items crafted from Hollowbone that corrupt their user.
- **Corruption**
  - Reactions from spirits and the Keepers, and more dangerous spawns around the corrupted.
  - Further visual changes, the Hollowed vision, and a Hollowed echo left behind when you die.
  - Quests that cure deep corruption, and corrupted places in the world.
- **Polish**
  - Polish of particles, animations, sounds
  - Balancing
  - Replacing placeholder textures, reworking/polishing most current textures

Full details: [Development changelog](../../CHANGELOG_d.md).
