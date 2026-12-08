# Agartha: The Hollow Realm — Beta 2.0.6.2 (development build)

**Version:** `2.0.6.2-beta-d` (jar `agartha-26.1.2-2.0.6.2-beta-d.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge) · optional: **Curios API** 15.0.0+26.1.2

> **Pre-release.** A Beta development build for playtesting, published on GitHub only. Numbers will change between builds, and parts of it have not been played through yet.

**Every Path now has its own shrine.** The Hollowed, the Wayfarers and the Seekers join the Keepers' Wayshrine, each with a shrine of their own, a site to find it at and a ritual to wake it. With them come seven new rituals, passive abilities for every Path, faction standing, three new focuses and the Vril Gauntlet, and lesson dreams that teach what no shrine does.

How it all works: **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/v2.0.6.2-beta-d/docs/magic/Vril%20Magic%20System.md)**.

> **Worlds from `2.0.5.x-beta`:** back up before you open one. Characters, Paths and glyphs carry over. The new shrine sites only appear in chunks you haven't visited yet. Your saved spells now belong to the Spiritwood Staff (see *Focuses* below). If you bound the old *Gauntlet 1–3* keys, they are gone: the Gauntlet now uses Quick Cast 1–3.

## Shrines

- **Three new shrines**, each woken by its own ritual:
  - the **Hollow Altar**, fed by the Feeding, in Hollowed shrine ruins sunk into Hollow biomes;
  - the **Wayfarers' Waystone**, marked by the Waymarking, at Wayfarer camps on leylines between nodes;
  - the **Seekers' Star Lens**, aligned by the Alignment, at Seeker camps in open high country.
- Each site has its ritual's circle already set out, and a cache holding the offering it needs.
- **Each shrine awakens and deepens its own Path** and teaches that Path's glyphs. The Wayshrine still awakens any Path for someone who has none yet.
- **Resting** at any lit shrine refills your Vril. Each shrine adds something of its own:
  - Wayshrine: soothes corruption.
  - Hollow Altar: for a while, Hollow spells corrupt you half as much.
  - Waystone: you can make it your respawn point.
  - Star Lens: marks the lit shrines and structures around it as waypoints.
- A shrine that has given all it can falls into a used-up form (Sated Altar, Fallen Waystone, Clouded Lens).
- Each shrine's dialog has its own look, and lists what its ritual still needs: unlit candles, lanterns, roots, travel, open sky, the lens direction.

## Rituals

Place an Offering Bowl, build the circle within 3 blocks of it, right-click the offering into the bowl one item at a time, then right-click the bowl with a Spiritwood or Moonglass Staff. Stay within 16 blocks until it ends; if the circle breaks or you leave, the offering and Vril are lost. Candles mean lit candles and crystals mean charged Vril crystals, unless said otherwise.

### Waking a shrine

The bowl goes on top of the dormant shrine, and the shrine's dialog shows what is still missing. Each waking gives attunement.

| Ritual | Shrine | Offering | Circle and conditions | Vril |
| --- | --- | --- | --- | --- |
| **Kindling** | Wayshrine | Diamond or Raw Vael | 4 candles, 1 crystal | 30 (20 for Keepers) |
| **Feeding** | Hollow Altar | 2 Hollowbone Shards or 1 Echo Shard | 4 **unlit** candles, 2 Dead Vael Roots, corrupted ground; also costs 4 health and adds 5% corruption | 20 |
| **Waymarking** | Waystone | Feather or Spirit Hide | 4 lit lanterns; 1,000 blocks travelled since your last one | 25 |
| **Alignment** | Star Lens | Moonglass or Glyph Fragment | 4 candles, 1 crystal, 1 amethyst cluster; open sky, lens turned to the Black Sun | 30 |

### Workings

| Ritual | Effect | Where the bowl goes | Offering | Candles / crystals | Vril |
| --- | --- | --- | --- | --- | --- |
| **Cleansing** | −25% corruption, once a day | On a lit Wayshrine | 4 Lanternfruit, 1 Moonglass | 4 / 2 | 40 |
| **Binding** | A wisp companion, or a new Vril Steed form | On a lit Wayshrine | Spirit Bloom, Ender Pearl or Spiritwood Sapling | 4 / 1 | 30 |
| **Unlearning** | Returns all Insight spent on Mastery; the shrine goes dormant | On a lit Wayshrine | 1 Dreamroot, 1 Sunshard | 4 / 2 | 40 |
| **Rain** | Vril rain for 5 minutes within 64 blocks: faster crops, more Vril; once a day | Anywhere on a leyline | 2 Dreamroot, 1 water bucket | 6 / 2 | 60 |
| **Return** | A Dream Door through to the other side for 60 s | Within 64 blocks of a Maw | 1 Crustglass, 1 Dreamroot | 4 / 1 | 50 |
| **Sigil-making** | One Turning Sigil | Near a leyline node in Agartha | 1 Crustglass, 1 Rimeshard | 4 / 2 | 40 |
| **Rekindling** | An Exhausted Wayshrine can be kindled again; needs Keeper tier 5 | On an Exhausted Wayshrine | 1 Sunshard | 8 / 3 | 100 |

- **Binding:** a Spirit Bloom gives a wisp. In the Verdant Canopy, a Wayfarer of tier 2 gets the cat Steed instead. An Ender Pearl gives the serpent (needs water nearby) and a Spiritwood Sapling the stag, both Wayfarer tier 2.
- **Return:** with a bed in the circle and Wayfarer or Seeker tier 4, the door leads to your spawn point, for 80 Vril.
- **Turning Sigil:** using one inside a circle of lit candles starts a crossing from where you stand.
- **New ingredients:** Moonglass (glass, amethyst shard, snowball), Sunshard (gold ingot, magma block, amethyst shard), Rimeshard (blue ice, amethyst shard).

## Paths

- **Passive abilities** for every Path at tiers 1, 2, 4 and 5.
- **Faction standing**, from Hostile to Revered, with the Keepers, the Hollowed, the Wayfarers and the Seekers. Good standing makes a Path's spells cheaper, bad standing dearer. Some lessons wait for trust, and at Hostile a faction's shrine won't answer you. Hollow magic costs you standing with the Wayfarers, and with the Keepers if a villager sees it. The factions themselves aren't in the game yet; only the standing is.
- **The Hollow sleeps by day.** With the Hollow as your primary Path you can only sleep while it's light, and a day's sleep lasts until nightfall. Dreams come by day instead.

## Glyphs

- **Lesson dreams** teach six Effects that no shrine teaches any more: Shadowsight, Hollow Step, Light, Dash, Glide and Far Eye. One can come on any sleep while one of your active Paths has a dream glyph you haven't learned yet.
  - The dream lends you its glyphs for free. Reach the end to keep them.
  - Failing or waking up costs nothing, and the dream comes back on a later night.
- **Deeds** teach two Seeker glyphs: Truesight (now tier 2) and Reveal.
- **Invert comes early for the Keeper**, right after Heal, so Heal can turn into Wither, the Keeper's first way to hurt.
- **Hindsight**, the Seekers' faction glyph (see the spoiler below).
- **Glyph Scrolls** can now teach Invert.

<details>
<summary><b>Spoilers:</b> lesson dreams, deeds and Hindsight</summary>

- **The lesson dreams:**
  - Hollowed: a pitch-black labyrinth (Shadowsight). From Hollow tier 4, the way out lies behind a double wall that only Hollow Step gets through.
  - Keepers: a pitch-black labyrinth, lit only by Light.
  - Wayfarers: a floating course whose jumps need Dash and Glide.
  - Seekers: an open labyrinth, seen from above with Far Eye.
- **The deeds:** after awakening the Seeker, mine three each of coal, copper, iron, gold, redstone, lapis, diamond and emerald ore for Truesight, and open twenty chests, barrels or minecarts you find in the world for Reveal.
- **Hindsight** steps you back to where you stood a moment ago, with the health you had then. Burning and falling are undone, and effects gained since are removed. It reaches 1 second back at level 1, and a second more each level up to 9 seconds.
  - Level 5: the spells you cast in between are ready again.
  - Level 10: the Vril you spent in between comes back. You can also choose the moment: cast while sneaking to mark it, then cast again within 30 seconds to return there.

</details>

## Focuses and items

- **New focuses:**
  - **Vril Rod:** carries one Modifier.
  - **Moonglass Staff:** three Modifiers and longer Beams. Made at a smithing table.
  - **Hollowbone Focus:** its second Modifier is paid for in corruption.
- **Vril Gauntlet:** worn in the off hand, or in a **Curios** hands slot if the Curios API is installed. It holds three spells, set at a lit shrine's Inscribe tab. With no focus in either hand, the **Quick Cast 1–3** keys cast them.
- **Each kind of focus keeps its own five saved spells.** The focus in your hand decides which set the glyph wheel, the HUD, quick cast and the Inscribe tab use. Spells you saved before now belong to the Spiritwood Staff.
- **Mouse with a focus in your main hand:** left click casts saved spell 1, and right click casts the spell bound on the glyph wheel. While you hold a focus, left click no longer attacks or breaks blocks.
- **The glyph wheel opens only with a focus to hand:** in either hand, or a worn Vril Gauntlet. It closes if you put the focus away. Lesson dreams are the exception.
- **Glyph Chisel** copies a glyph you know onto a scroll. Three **Glyph Fragments** make a Glyph Scroll of Invert.
- **Vril Lantern** and **Hollowbone Lantern**: stores of Vril.
- **Brews:** Keepers' Draught, Mist Tea, Seeker's Salve, Dreamroot Tonic and Vril Tonic.
- **Vril foods:** Lanternfruit, Dried Lanternfruit and Choir Bread.
- **Hollowbone Charm**, and the materials Moonglass, Moonglass Dust, Sunshard and Rimeshard.
- **Deepwheat Bale:** a hay bale of deepwheat. Nine deepwheat make one, and it breaks back into nine. Horses and llamas eat it.

## World

- Vril crystals on a leyline slowly regrow their charge, unless corruption covers them.
- At Wayfarer tier 2 the **Spirit Skiff can dive**: sprint to go down, jump to come up. It draws Vril while under water.
- The Wayfarer camp, Hollowed shrine ruin, Abandoned Vael Outpost and Seeker camp were rebuilt by hand.
- **Elder Ilsa's marked Wayshrine glows from any distance**: a soft amber glow and a column of light show through the terrain until you kindle your first shrine.

## Commands (operators)

- `/agartha boss guardian start lesson_hollow|lesson_hollow_step|lesson_keeper|lesson_wayfarer|lesson_seeker` starts a lesson dream.
- `/agartha vril standing <faction> <value>` sets faction standing.
- `/agartha vril rain start|stop [radius]` starts or stops Vril rain.
- `/agartha vril unbound true|false` marks the Unbinding as done or not, for testing.
- The creative-only Debug Wayshrine now teaches every glyph you don't know yet, whatever its usual source.

## Known issues

- **Rituals are hard to discover:** apart from waking a shrine, nothing in game lists them. Use the tables above.
- **Cleansing stops at 75% corruption:** from there it needs the Unbinding, a quest that isn't in the game yet.
- **Not fully playtested.** Much of this build has only been checked by automated tests. Please report what doesn't work or feels off.
- **The rebuilt Abandoned Vael Outpost's cache is fixed:** it always holds the same items, and no longer the outpost's record book or Deepwheat seeds.
- **Ilsa's marker glow** hasn't been seen in game at every render distance yet.
- **Not tested in multiplayer.** The dreams are still built for one player.
- **Placeholders:** the new blocks and items, many glyph and status icons, the dream arenas and the Guardian's model use temporary art.
- **Trial of Fire:** in the intro, the fire and its particles don't line up, and the turn-around pauses too long.

## Still missing/planned for the magic system

These come from the design documents and are not in this build. Plans may change.

- **Paths and progression**
  - The factions themselves: their people, camps and quests. Only standing exists so far.
  - Glyphs from quests and characters. Shrine lessons, dreams and deeds stand in for them.
  - More sources of attunement and Insight: story chapters, side quests, further bosses and corrupted creatures.
  - Endings that change how magic behaves.
- **Corruption**
  - Reactions from spirits and the Keepers, and more dangerous spawns around the corrupted.
  - Further visual changes, the Hollowed vision, and a Hollowed echo left behind when you die.
  - Quests that cure deep corruption, and corrupted places in the world.
- **Polish**
  - Particles, animations and sounds.
  - Balancing.
  - Replacing placeholder textures, and reworking most of the current ones.

Full details: [Development changelog](../../CHANGELOG_d.md).
