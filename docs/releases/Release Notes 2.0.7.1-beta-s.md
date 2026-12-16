# Agartha: The Hollow Realm — Beta 2.0.7.1 (snapshot)

**Version:** `2.0.7.1-beta-s` · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · requires **GeckoLib 5.5.2** (NeoForge) · optional: **Curios API** 15.0.0+26.1.2

> **Beta snapshot for playtesting.** The first public build since `1.1.0.1-alpha`. It is the GitHub development build `2.0.7.0-beta-d` plus fixes and small additions. A large backport to 1.21.1 is planned only once all structures are finished.

> **Back up your worlds first.** Characters, Paths and glyphs from `1.1.0.x-alpha` carry over, but the new terrain and structures only appear in chunks you haven't visited, so expect seams. A fresh world gives the best result.

## The short version

Since `1.1.0.1-alpha`:

- **Magic is a full system.** 12 glyphs became **68**. There is a fourth Path (the **Seeker**), five tiers, spell levels, Mastery, faction standing, and corruption up to 100%. Magic is cast through **focuses**: three staffs, a rod and a worn Gauntlet.
- **Every Path has its own shrine** to find and wake with its own ritual: the Wayshrine, the Hollow Altar, the Waystone and the Star Lens. There are 11 rituals in all.
- **Six new structures:** the Hollowed shrine ruin, the Wayfarer camp, the Seeker camp, the floating Seeker Observatory, the Jungle Temple and the huge **Castle in the Sky**, built by theio25.
- **A taller sky:** Agartha's build limit is now Y 767, for the floating structures.
- **Flatter land**, with smaller Ominous Woods, Sunscorch Scrub and Hot Springs, and larger Verdant Canopy and Plains.
- **The Guardian is tougher** (745 health) and has changed trials 
- **Lesson Dreams** teach some spells that aren't learnable at shrines.
- **The Vril Gauntlet** can be worn in a Curios slot if you have the Curios API.
- **Every recipe can be made from what you find in Agartha:** Agartha cobble makes furnaces and stone tools, and magma, blue ice and sugar cane now generate there.
- **The Spirit Skiff dives** at Wayfarer tier 2, inside an lit air bubble, on the new **Agartha Action** key (V).

The magic guide: **[Vril Magic System](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/magic/Vril%20Magic%20System.md)**.

## Magic

### Paths and progression

- **Four Paths:** Keeper, Hollow, Wayfarer and the new **Seeker**, which awakens after you have visited 3 leyline nodes.
- **Two Paths at a time.** The first you awaken is your primary Path. A third can only be awakened by quieting one; a quieted Path keeps its progress.
- **Five tiers.** Tier 4 needs the Guardian of the Threshold; tier 5 needs your faction choice, for that Path only.
- **Your primary Path refills your Vril:** Keeper in bright light, Hollow in darkness, Wayfarer by travelling on foot, Seeker by discovering new ground. A Hollow also regains Vril from kills.
- **Path passives** at tiers 1, 2, 4 and 5 for every Path: for example Keepers pay less for the Kindling, Wayfarers get a double jump and a Spirit Skiff that dives, Seekers follow a spark trail to the nearest leyline node, and a Hollow at tier 5 is left alone by the Hollowed.
- **Faction standing** with the Keepers, Hollowed, Wayfarers and Seekers, from Hostile to Revered. It makes that Path's spells cheaper or dearer, gates some lessons, and at Hostile closes the faction's shrine. The factions' people aren't in the game yet; only the standing is.
- **Spell levels 1 to 10**, bought with experience at a shrine; levels 5 and 10 each unlock a special.
- **Mastery:** spend Insight to make a Form or Effect stronger, cheaper or quicker to recover.
- **Corruption now runs to 100%**, and each stage changes how you cast: Hollow magic grows stronger and cheaper, Keeper magic dearer. At 100% your Vril burns out for 10 minutes; a Hollow doesn't burn out but pays more for every cast.

### Glyphs and spells

- **7 Forms, 49 Effects and 12 Modifiers.** New Forms: Touch, Ring, Beam, Rune and Cone. New Modifiers: Focus, Duration, Radius, Range, Linger, Split, Invert, Leyline, Echo, Delay and Quicken.
- **Every Path can fight from tier 1:** Radiance (Keeper), Shadow (Hollow), Windcut (Wayfarer) and Truestrike (Seeker).
- **Invert** turns an Effect into its opposite; the glyph wheel tells you which. A Keeper learns it early, so Heal can turn into Wither.
- **Rare glyphs:** Vael Relic Tablets, found at Vael sites, teach glyphs that no shrine does. Your faction choice grants one more.
- **Lesson dreams** teach Shadowsight, Hollow Step, Light, Dash, Glide and Far Eye. Deeds teach Truesight and Reveal.
- **Glyph Chisel and Glyph Scrolls** copy a glyph you know onto a scroll for someone else; three Glyph Fragments make a scroll of Invert.

### Focuses

You cast through a focus; the glyph wheel opens only with one to hand.

| Focus | Modifiers | Notes |
| --- | --- | --- |
| **Spiritwood Staff** | 2 | The all-round focus, and the only one besides the Moonglass Staff that starts rituals |
| **Moonglass Staff** | 3 | Longer Beams; made at a smithing table from a Spiritwood Staff |
| **Vril Rod** | 1 | One-handed |
| **Hollowbone Focus** | 2 | Casting with both corrupts you a little |
| **Vril Gauntlet** | 1 | Held in either hand, or worn in a **Curios** hands slot if the Curios API is installed. Holds three spells for the Quick Cast 1–3 keys, shown above the hotbar while no other focus is in hand |

Each kind of focus keeps its own six saved spells. With a focus in your main hand, left click casts saved spell 1 (a small mouse marks it on the HUD), the five quick-cast keys cast saved spells 2-6 (your existing key bindings carry over), and right click casts the spell bound on the wheel; left click no longer attacks or breaks blocks while you hold one.

### Interface

- The glyph wheel shows one ring per active Path, only castable glyphs, and only the Modifiers that apply.
- Saved spells are kept for each pair of Paths.
- The Vril and corruption bars show numbers, and quick-cast slots show their key bindings.
- Shrines have tabs for Spell levels, Mastery and Progress, and each shrine's dialog lists what its ritual still needs.
- **Effect timers:** while a spell's own effect lasts (Glide, Ward, Light's glow, Heal's Mending and the like), its time left shows directly above that spell beside the hotbar. Brews and effects whose spell is not on the HUD show their icon and time left left of the prepared spell. Other status effects show their time left on their usual top-right icon. The last 10 seconds turn red.
- **Cooldowns on the icon:** a cooling spell beside the hotbar shows its seconds left on its icon.
- **Lesson dreams** need a focus somewhere in your hotbar; with one there the wheel opens and left click and the quick-cast keys cast. In the Wayfarer lesson Dash is on left click and Glide on the first quick-cast key.
- A new **Agartha Action** key (default V, under the mod's controls) does special actions on Agartha things. For now it makes the Spirit Skiff dive.

## Shrines and rituals

| Shrine | Path | Where | Woken by |
| --- | --- | --- | --- |
| **Wayshrine** | Keeper | Every leyline node, and Vael Wayshrine sites | The Kindling |
| **Hollow Altar** | Hollow | Hollowed shrine ruins, sunk into dark biomes | The Feeding |
| **Waystone** | Wayfarer | Wayfarer camps, on leylines between nodes | The Waymarking |
| **Star Lens** | Seeker | Seeker camps, in open high country | The Alignment |

Each shrine awakens and deepens its own Path and teaches its own glyphs. A Wayshrine still awakens any Path for someone who has none yet. Resting at a lit shrine refills your Vril, and each kind adds something: the Wayshrine soothes corruption, the Hollow Altar halves Hollow corruption for a while, the Waystone sets your respawn point, and the Star Lens marks lit shrines and structures nearby. A shrine can only be woken 1 to 5 times; then it falls into a used-up form (Exhausted Wayshrine, Sated Hollow Altar, Fallen Waystone, Clouded Star Lens).

Rituals use an **Offering Bowl** (Spiritwood planks around a Vril crystal) and a circle of candles, crystals or lanterns within 3 blocks. Use a Spiritwood or Moonglass Staff on the bowl and stay nearby until it ends. Besides the four wakings there are seven more:

- **Cleansing** takes 25% off corruption, once a day.
- **Binding** gives a wisp companion or a new form of the Vril Steed.
- **Unlearning** returns all the Insight you spent on Mastery.
- **Rain** brings Vril rain for 5 minutes: faster crops and more Vril.
- **Return** opens a Dream Door to the other side of a Maw for a minute.
- **Sigil-making** makes a Turning Sigil that starts a crossing from where you stand.
- **Rekindling** restores an Exhausted Wayshrine (Keeper tier 5).

The magic guide lists every offering, circle and cost.

## Structures

Six new structures, all unvisited-chunks only:

- **Hollowed shrine ruin:** a sunken ruin around a Hollow Altar, in the Understory, Ominous Woods and the Sadistic Swamps.
- **Wayfarer camp:** a travellers' camp with a Waystone, on leylines in open and wooded biomes. Very common.
- **Seeker camp:** an observation post with a Star Lens, in high country and plains.
- **Seeker Observatory:** a large observatory (83 × 134 × 83) floating 64 blocks above Cloudbreak Highlands, Crystal Highlands and Jagged Peaks.
- **Jungle Temple:** a stepped, overgrown stone temple with braziers and two loot chests, in Verdant Canopy and Sparse Jungle. Built by BlockyNights ([Planet Minecraft](https://www.planetminecraft.com/project/jungle-temple-3623375/)).
- **Castle in the Sky:** a megastructure (388 × 304 × 389 blocks) floating 280 blocks above Verdant Canopy. Very rare: about one in every 12,000 × 12,000 blocks. Built by theio25 ([Laputa: Castle in the Sky on Planet Minecraft](https://www.planetminecraft.com/project/laputa-castle-in-the-sky-4457295/)), used with permission. Chunks around it generate about 12% slower than usual.

Vael Wayshrine sites are more common, and the Wayfarer camp, Hollowed shrine ruin, Abandoned Vael Outpost and Seeker camp were rebuilt by hand. Floating structures are in the sky and need a way to fly; their chests, barrels and lecterns are empty for now.

## World

- **Taller sky:** Agartha's build limit is now Y 767 (was 383). Terrain keeps its 384-block height, so nothing about the ground changes; the extra height is for floating structures. `/agartha` teleport accepts Y up to 767.
- **Flatter land** with gentler slopes into the hills.
- **Ominous Woods, Sunscorch Scrub and Hot Springs** are much smaller; **Verdant Canopy and Plains** cover more.
- **Generation speed:** still about vanilla's in our benchmark (99.4% over six runs per seed, with the taller world and all structures).
- **Fewer volcanoes:** about half as many cones as before in Volcano regions.
- **New in the ground:** magma block veins in the volcanic biomes, blue ice veins in the icy biomes (Silk Touch, as in vanilla), and rare sugar cane springs (a one-block spring with cane on its banks) in warm and temperate land biomes. Vanilla's shoreline cane almost never generated in Agartha.
- **The Jungle Temple sits level:** the ground around it is shaped for 8 blocks, within a block of the floor next to the walls.
- **Vril crystals** on a leyline slowly regrow their charge.

### The Spirit Skiff

- Faster: about 15 blocks a second forwards on water and about 4 backwards, and no rowing sound.
- **Diving** (Wayfarer tier 2): hold the Agartha Action key to go down and Jump to come up, in water at least 3 blocks deep. A softly glowing air bubble surrounds the Skiff and its riders, lighting them up, and they keep their air; it stays around the Skiff when you get out. It dives at about 7 blocks a second and rises at about 6.
- Diving costs the bound player 2 Vril a second. Out of Vril, the riders are thrown off where they are; the empty Skiff hovers there, and you can swim back in.
- **Elder Ilsa's marked Wayshrine** glows through the terrain from any distance, until you kindle your first shrine.

## Dreams and the Guardian

- **The trials have changed.** Some are harder, some shorter, and your primary Path can matter. A failed trial no longer says why.
- **Recent meditation raises the chance** of a Guardian dream, and lesson dreams can come on any sleep while a Path has a glyph to teach. With the Hollow as your primary Path, you can only sleep by day.

<details>
<summary><b>Spoilers:</b> the Guardian and the lesson dreams</summary>

- **The Guardian** has 745 health (was 438), turns desperate at 30% and makes its last stand at 12%. One hit can't carry it past a phase. Spells cost 0.3× their usual Vril in the fight, and none regenerates while you dream. Victory opens tier 4.
- **Lesson dreams:**
  - Hollowed: a pitch-black labyrinth (Shadowsight); from tier 4 the way out lies behind a double wall that only Hollow Step gets through.
  - Keepers: a pitch-black labyrinth, lit only by Light.
  - Wayfarers: a floating course whose jumps need Dash and Glide.
  - Seekers: an open labyrinth, seen from above with Far Eye.

</details>

## Items

- **Materials:** Moonglass, Moonglass Dust, Sunshard, Rimeshard and Glyph Fragments.
- **Lanterns:** Vril Lantern and Hollowbone Lantern store Vril. **Hollowbone Charm** makes Hollow spells cheaper at a cost.
- **Brews:** Keepers' Draught, Mist Tea, Seeker's Salve, Dreamroot Tonic and Vril Tonic. **Foods:** Lanternfruit, Dried Lanternfruit and Choir Bread.
- **Deepwheat Bale:** a hay bale made from nine deepwheat; it breaks back into nine and feeds horses and llamas.
- **Agartha cobble** (grey and blue-grey) crafts a furnace, a brewing stand and stone tools, like cobblestone.

## Fixes

- Lanternfruit Great Tree leaves and the Spiritwood and Dreambloom grove leaves count as leaves (they were missing from the leaves tags).

## Commands (operators)

Under `/agartha vril`: `quiet`, `reopen`, `primary <path>`, `level <glyph> <1-10>`, `insight <n>`, `mastery <glyph> <rank>`, `standing <faction> <value>`, `rain start|stop [radius]`, and `unbound true|false`. `/agartha boss guardian start lesson_<path>` starts a lesson dream. The creative menu has a Debug Wayshrine, always lit with no Kindling needed, that awakens any Path and teaches every glyph you don't know yet, and a Relic Tablet for each rare glyph.

## Known issues

- **Not fully playtested.** Much of this build has only been checked by automated tests. Please report what doesn't work or feels off.
- **Rituals are hard to discover:** apart from waking a shrine, nothing in game lists them yet. The magic guide has the tables.
- **Cleansing stops at 75% corruption:** from there it needs a quest that isn't in the game yet.
- **Wayfarer camps have no Offering Bowl.** Bring one for the Waymarking. Hollowed shrine ruins set out two of the Feeding's four candles; the other two are in the barrel.
- **No way up yet** to the Seeker Observatory and the Castle in the Sky other than flying. 
- **Factions' people, quests and the story beyond a slice of Ilsa's chapter** are not in the game yet.
- **Not tested in multiplayer.** The dreams are built for one player.
- **Placeholders:** many blocks, items and icons, the dream arenas and the Guardian's model use temporary art.
- **Trial of Fire:** in the intro, the fire and its particles don't line up, and the turn-around pauses too long.

Full details: [Release changelog](../../CHANGELOG_r.md).
