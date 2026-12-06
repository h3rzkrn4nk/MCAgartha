# Paths and Progression

How a player grows in Vril: the four Paths, their tiers and passives, the two-Path limit, attunement, Insight and glyph mastery. Shipped rules are marked; the rest is the phase 6 target. The glyphs each tier unlocks are detailed in the [Glyph Compendium](Glyph%20Compendium.md).

## Contents

1. [The progression at a glance](#the-progression-at-a-glance)
2. [The four Paths](#the-four-paths)
3. [Active Paths: at most two](#active-paths-at-most-two)
4. [Tiers and their price](#tiers-and-their-price)
5. [Path passives](#path-passives)
6. [Attunement](#attunement)
7. [Glyph mastery](#glyph-mastery)
8. [Faction standing](#faction-standing)
9. [Pacing targets](#pacing-targets)

## The progression at a glance

Three currencies, each with one job:

| Currency | Earned by | Spent on | Status |
| --- | --- | --- | --- |
| **Attunement** | Kindlings, meditation, corrupted kills, quests | Glyph lessons, Path tiers, widening maximum Vril. Every point earned also adds 0.1 maximum Vril | Shipped (quests and kills planned) |
| **Experience levels** (vanilla) | Anything vanilla | Path tiers, alongside attunement | Shipped |
| **Insight** | Quests, bosses, discoveries | Glyph mastery ranks | Planned, from [IDEAS](../planning/IDEAS.md) ("skillpoints earned from quests, used to level up certain glyphs") |

Attunement is broad and renewable (more shrines, more meditation); Insight is scarce and fixed per playthrough, so mastery is a real choice and two players on the same Path end up playing differently.

## The four Paths

| Path | Faction | Theme | Corrupts | Status |
| --- | --- | --- | --- | --- |
| **Keeper** | Keepers | Light, healing, protection, growth, cleansing | No | Shipped to tier 2 |
| **Hollow** | Hollowed | Shadow, drain, fear, raw destruction | Every cast | Shipped to tier 2 |
| **Wayfarer** | Wayfarers | Movement, mounts, the Satchel | No | Shipped to tier 2 |
| **Seeker** | Seekers | Sensing, marking, revealing, gates, true sight | No (but Invert and Leyline are Seeker lore) | Planned |

### Awakening

On a lit shrine's **Paths** tab, free, and it doesn't put the shrine to sleep (**Shipped** at the Wayshrine). A new Path starts at tier 1 with no glyphs; every glyph is then a lesson, a scroll, a reward or a relic.

Each faction has its own shrine, and a Path is awakened at its own ([Shrines](Shrines.md)):

| Path | Awakened at | Extra requirement |
| --- | --- | --- |
| Keeper | A lit Wayshrine | None |
| Hollow | A fed Hollow Altar | None |
| Wayfarer | A marked Waystone | None |
| Seeker | An aligned Star Lens | You have found three leyline nodes. The Paths tab explains this while it is locked ("The lines have not yet spoken to you: 1 of 3 nodes found") |

A player with **no Path yet** can awaken any Path at a Wayshrine, as today, so the first hour works for everyone. Lessons, tiers and mastery for a Path are only offered at that Path's own shrine type.

### What each Path gets, by tier

| Tier | Keeper | Hollow | Wayfarer | Seeker |
| --- | --- | --- | --- | --- |
| **1 Awakened** | Light, Heal | Shadow, Devour | Dash, Glide, Satchel (9 slots), Stride | Sense, Mark, *Remembrance* |
| **2 Practiced** | Ward, Restore, Grow, Barrier | Drain, Fear, *Silence* ² | Steed, Push, Satchel 18 slots, *Waterstride* ² | Reveal, Far Eye |
| **3 Adept** | Cleanse, Bless, *Last Light* ² | Blast, Hollow Step, Thrall | Hover, Recall, double jump, Satchel 27 slots | Gate, Dispel |
| **4 Master** | **Dawn**, and the Rekindling ritual | Void Collapse | Rift | Truesight |

*Italic* glyphs are **relics**: found only as loot, never taught ([Relic glyphs](Glyph%20Compendium.md#relic-glyphs)). Each Path has exactly one, so a player who explores fully gets something no shrine can give.

**²** marks the relics that arrive in **2.0**. Everything else ships in **1.0**, the first release ([Release targets](Glyph%20Compendium.md#release-targets)).

These match design §6's table, with these changes: Glide moved to tier 1 (as shipped), "quick growth" became Grow, Hollow tier 1 gained Devour so a Hollow-only player has a way to refill without a shrine, the Keeper's tier 4 is now an Effect (Dawn) as well as the Rekindling, and every Path gained Effects (Barrier, Thrall, Stride, Recall, Far Eye, Dispel) so each tier has a real choice.

Each Path's count of Effects at 1.0 / 2.0: Keeper 9 / 10, Hollow 8 / 9, Wayfarer 9 / 10, Seeker 8 / 8 (Remembrance, the Seeker relic, is already in 1.0).

Forms and Modifiers belong to no Path. Anyone with an awakened Path can learn them, except where the compendium names a gate (Beam needs any Path at tier 2; Edge too). Four relic Effects (Frost, Ember, Tidebreath, Slumber) are Pathless too.

## Active Paths: at most two

From [ISSUES](../planning/ISSUES.md): today one player can hold all three awakened Paths at once. The full system allows **two active Paths**.

- **Awakening a third** opens a choice in the Paths tab: *Quiet the Keeper / Hollow / … Path*. You must quiet one of your two active Paths to awaken (or reopen) another.
- **A quieted Path keeps everything**: its tier, its learned glyphs and their mastery ranks. Nothing is refunded and nothing is lost.
- **Its Effects are sealed** while it is quiet:
  - the glyph wheel shows them dimmed with a seal mark ("Quieted: reopen the Hollow Path at a shrine");
  - casting, quick-casting and binding a saved spell that uses one is refused, and nothing is spent;
  - lasting effects already running (a Ward, a Steed) end when you quiet the Path;
  - the Path's passives stop.
- **Forms, Modifiers and Pathless Effects** stay usable whatever is quiet.
- **Reopening** a quieted Path is done the same way, at a lit shrine, and puts that shrine to sleep (the cost is one Kindling). So swapping is possible but not free, and you can't swap in the middle of a fight.
- **Lessons** only offer glyphs of active Paths. Glyph Scrolls for a quieted Path's glyph still teach it (it stays sealed until you reopen).
- **Tiers** of a quieted Path can't be bought.
- **Corruption** from Hollow passives stops while the Hollow Path is quiet, but corruption you already carry stays.
- In **creative mode** the limit still applies, so testers see the real flow; `/agartha vril awaken` ignores it.

Any pair is allowed, including Keeper and Hollow. That pair has a social cost instead of a rule: Hollow casts within 64 blocks of a Keeper NPC cost Keeper reputation, and Keeper reputation can't rise above Trusted while the Hollow Path is active.

## Tiers and their price

Bought on the **Level up** tab of a lit shrine of that Path's kind (Wayshrine, Hollow Altar, Waystone or Star Lens), with both attunement and experience levels (**Shipped** for tier 2, at any Wayshrine).

| Tier | Attunement | Levels | Also needs | Status |
| --- | --- | --- | --- | --- |
| 1 Awakened | – | – | Awakening | Shipped |
| 2 Practiced | 30 | 10 | – | Shipped |
| 3 Adept | 60 | 20 | The **Astral Core**, from defeating the Guardian of the Threshold ([Beyond the Threshold](../quests/Explorer%20Journal%20Quest.md)). One Core unlocks tier 3 for every Path; each Path still pays its own price | Planned |
| 4 Master | 100 | 30 | The faction choice after the Guardian, for **that Path's** faction. One player can reach tier 4 in one Path only | Planned |

Tier 4 is exclusive: the faction choice after the Guardian names one Path, and only that Path can go to tier 4. Its tier 4 glyph (Dawn, Void Collapse, Rift or Truesight) comes from the choice itself. The Mend ending also closes Hollow tier 4 to anyone who hasn't learned it (design §13).

In creative mode tiers are free (**Shipped**).

## Path passives

Each tier also grants a passive. Passives work only while the Path is active.

### Keeper

| Tier | Passive |
| --- | --- |
| 1 | **Hearthkeeper.** The Kindling costs you 20 Vril instead of 30 |
| 2 | **Shrinewarden.** Meditation's cooldown is 1 minute instead of 2 |
| 3 | **Sun-touched.** Hollowed and corrupted mobs take 15% more damage from you |
| 4 | **The Rekindling.** You can perform the [Rekindling](Rituals.md#rekindling), and a Wayshrine whose Kindling limit is first rolled by you rolls twice and keeps the higher |

### Hollow

| Tier | Passive |
| --- | --- |
| 1 | **Hunger.** Corrupted kills give you 5 Vril instead of attunement (the [Corrupted Mobs](../mobs/Corrupted%20Mobs.md) rule) |
| 2 | **Eyes of the Understory.** Night vision while in block light 4 or less |
| 3 | **Hollow tolerance.** Casting short of Vril costs 0.3% corruption per missing point instead of 0.4% |
| 4 | **The Embrace.** Hollowed are neutral to you unless you attack them; your corruption stage strength bonus is doubled and its cost discount goes one stage deeper (×0.8 / 0.65 / 0.5) |

### Wayfarer

| Tier | Passive |
| --- | --- |
| 1 | **Light step.** Fall damage −25% |
| 2 | **Deep skiff.** The Spirit Skiff can dive (from [IDEAS](../planning/IDEAS.md)); see [Focuses and Items](Focuses%20and%20Items.md#spirit-skiff) |
| 3 | **Double jump.** Jump again in the air, once per jump, for 2 Vril. Satchel 27 slots |
| 4 | **Leyline stride.** +20% speed on a leyline; Steed upkeep is free on a leyline |

### Seeker

| Tier | Passive |
| --- | --- |
| 1 | **Line-sense.** Crouching for 2 s shows a faint spark trail toward the nearest leyline node within 512 blocks whose Wayshrine isn't Exhausted (an exhausted node is skipped for the next nearest). You learn the Leyline modifier at your first node after awakening |
| 2 | **Lore-reader.** Vael tablets and murals read without the Archivist, and the first reading of each grants 1 attunement |
| 3 | **Gatewright.** Gate costs 25% less |
| 4 | **True cartography.** Your journal map marks every leyline node and shrine of any kind you have ever been within 256 blocks of, and their state |

## Attunement

| Source | Attunement | Status |
| --- | --- | --- |
| Completing a Kindling | +10 each | Shipped |
| Resting at a lit shrine (meditation, Communion, Respite or Study) | +1, once per in-game day across all shrines | Shipped (meditation) |
| Killing a corrupted mob | +1, soft cap 5 a day; none for active Hollow players | Planned ([Corrupted Mobs](../mobs/Corrupted%20Mobs.md)) |
| Purifying a corrupted mob with Cleanse | As a corrupted kill | Planned |
| Completing a story chapter | +15 | Planned |
| Completing a side quest | +5 | Planned |
| Reading a Vael tablet for the first time (Seeker 2) | +1 | Planned |
| Defending a Wayshrine in a Hollow raid | +10 | Planned ([Hollow Raid Storybeat](../story/Hollow%20Raid%20Storybeat.md)) |
| Visiting a leyline node | None | Shipped |

| Spend | Price | Status |
| --- | --- | --- |
| Glyph lesson | 10, shrine sleeps | Shipped |
| Widening maximum Vril | 10, 15, 20 …, shrine sleeps | Shipped |
| Tier 2 / 3 / 4 | 30 / 60 / 100, with 10 / 20 / 30 levels | Tier 2 shipped |
| Glyph Chisel copy | 5 | Planned ([Focuses and Items](Focuses%20and%20Items.md#glyph-chisel)) |

Earned and spent attunement stay tracked apart, and spending never lowers maximum Vril (**Shipped**).

## Glyph mastery

Mastery lets you deepen the glyphs you actually use. It answers the IDEAS note that "player choice and specialization matters".

### Ranks

Every Form and Effect has three mastery ranks. Modifiers have none. Each glyph's perks are listed in its [compendium entry](Glyph%20Compendium.md).

| Rank | Insight | Needs |
| --- | --- | --- |
| I | 1 | The glyph learned |
| II | 2 | The glyph's Path at tier 2 (Forms: any Path at tier 2) |
| III | 3 | The glyph's Path at tier 3 (Forms: any Path at tier 3) |

A glyph to rank III costs 6 Insight. Ranks are bought on a new **Mastery** tab at a lit shrine of the glyph's Path (any shrine for Forms and Pathless Effects), and don't put the shrine to sleep. A quieted Path's ranks are kept and sealed with it.

### Insight

| Source | Insight |
| --- | --- |
| Each story chapter (6) | 2 (12 in all) |
| Each boss: Sunwarden, Hollow King, Guardian of the Threshold, Black Sun's Avatar | 3 (12 in all) |
| Each named side quest (First Light, The Deer's Path, Echoes in Blue, The Archivist's Debt, A Hollowed Offer, Carry the Song, The Lost Sounding, The Hollow Raid …) | 1 (about 10) |
| A spirit bargain kept, the first time with each kind of spirit | 1 (about 3) |
| Each Path reaching tier 3, and the one Path at tier 4 | 1 (up to 3) |

About **40 Insight in a full playthrough**: enough for six or seven glyphs at rank III out of the 45 Forms and Effects in 1.0 (49 in 2.0), or a broad spread at rank I. Insight is never shown as a grind target: it comes from places the story already sends the player.

### Unlearning

The **Unlearning** ritual returns all spent Insight so you can rebuild; see [Rituals](Rituals.md#unlearning). It is deliberately costly, so mastery choices stick but are not a trap.

## Faction standing

Standing with each faction runs from −100 to 100 and changes that Path's Effect costs (see [Core Mechanics](Core%20Mechanics.md#faction-standing-and-cost)). It also gates some glyphs:

| Gate | Standing |
| --- | --- |
| Invert, from the Hollowed Penitent | Hollowed Trusted |
| Taint (inverted Cleanse) | Hollowed Trusted |
| Hollow Step, from the Penitent | Hollowed Trusted |
| Hover, from Tolo | Wayfarers Neutral or better |
| Gate, from Brann | Seekers Trusted |
| Cleanse, from *Carry the Song* | Keepers Neutral or better |

How standing moves, in brief (the full table belongs with the quest and dialogue design):

| Action | Change |
| --- | --- |
| Kindling a shrine | Keepers +2 |
| Purifying a corrupted mob | Keepers +2 |
| Hollow or inverted cast near a Keeper NPC | Keepers −1 |
| Buying from or helping the Spiritworld trader | Wayfarers +2 to +5 |
| Refusing or failing his quests, harming him or his animal | Wayfarers −5 to −25 |
| Hollow cast while Wayfarer standing is above Distrusted | Wayfarers −1 |
| Bringing Glyph Fragments or relics to Brann | Seekers +3 |
| Reaching the Hollow Path's tier 2 | Hollowed +10, Keepers −5 |
| Attacking in the Hollow raid | Hollowed +20, Keepers −30 |

## Pacing targets

| Milestone | Target, play time |
| --- | --- |
| First Path and first castable spell | First hour (**Shipped** flow) |
| Tier 2 in one Path | 4 to 6 hours |
| All tier 1 and 2 glyphs of one Path | 7 to 10 hours |
| Second Path at tier 2 | 10 to 14 hours |
| Tier 3 (after the Guardian) | 15 to 20 hours |
| Tier 4 in one Path | 20 to 25 hours |

These sit inside design §12's stages: tier 2 by the end of chapter 3, tiers 3 and 4 in the Mastery stage.
