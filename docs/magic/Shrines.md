# Shrines

In the full system each faction has its own kind of shrine, and **a shrine only teaches the glyphs of its own faction**. The Keepers' Wayshrine (**Shipped**) is one of four. To learn Hollow magic you find and feed a Hollow Altar; to learn Wayfarer magic you travel to a Waystone; to learn Seeker magic you align a Star Lens. Following a Path means going where its people worshipped.

The shipped Wayshrine currently teaches every Path's glyphs. That is the prototype's simplification; this document replaces it for phase 6.

## Contents

1. [The four shrines](#the-four-shrines)
2. [Rules all shrines share](#rules-all-shrines-share)
3. [What each shrine teaches](#what-each-shrine-teaches)
4. [Wayshrine (Keeper)](#wayshrine-keeper)
5. [Hollow Altar (Hollowed)](#hollow-altar-hollowed)
6. [Waystone (Wayfarer)](#waystone-wayfarer)
7. [Star Lens (Seeker)](#star-lens-seeker)
8. [Shrines and other systems](#shrines-and-other-systems)
9. [Worldgen](#worldgen)
10. [Moving from the prototype](#moving-from-the-prototype)

## The four shrines

| Shrine | Faction | Where | Waking ritual | Lit, it gives | Rest action | Used up as | Status |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Wayshrine** | Keepers | Every leyline node | **Kindling**: a Diamond or Raw Vael, 4 lit candles, 1 crystal | Light, Vril field 0.6 within 24, +0.9 Vril/s | **Meditate**: refill, −25% corruption, +1 attunement a day | Exhausted Wayshrine | Shipped |
| **Hollow Altar** | Hollowed | Understory, Ominous Woods, Sadistic Swamp, Hollowed Warrens | **Feeding**: Hollowbone or an Echo Shard, 4 *unlit* candles, 2 Dead Vael Roots, your blood | Violet flame, corruption field 0.4 within 24, +0.9 Vril/s for Hollow casters | **Communion**: refill, +1 attunement a day, Hollow Calm | Sated Altar | Planned |
| **Waystone** | Wayfarers | Mountain passes, outposts, headlands, leylines halfway between nodes | **Waymarking**: a Feather or Spirit Hide, 4 lit lanterns, 1,000 blocks travelled | Spirit lantern, +0.9 Vril/s within 16 | **Respite**: refill, +1 attunement a day, optionally set your respawn | Fallen Waystone | Planned |
| **Star Lens** | Seekers | Seeker camps at one node in four, floating libraries, high peaks, the Atlantis observatory | **Alignment**: Moonglass or a Glyph Fragment, 4 candles, 1 crystal, 1 amethyst cluster, open sky, the lens turned to the Sun | A beam to the sky, Vril field 0.6 within 24, +0.9 Vril/s | **Study**: refill, +1 attunement a day, shrines and structures within 256 added to your map | Clouded Lens | Planned |

## Rules all shrines share

These are the shipped Wayshrine rules, applied to every shrine type:

- **Waking.** Each shrine is woken by its own ritual at an Offering Bowl placed on top. Waking gives **+10 attunement** and lights the shrine.
- **Limit.** Each shrine can be woken only 1 to 5 times in all, rolled the first time anyone uses it, and kept on the block if it is mined and moved. Once it has used its last waking and goes dark, it becomes its used-up form for good.
- **One lesson, then sleep.** A lesson (10 attunement) or a widening (rising attunement price) puts the shrine back to sleep; it needs waking again.
- **Dialog.** The same dialog as the Wayshrine, with the shrine's own colours and portrait. A sleeping shrine shows its ritual checklist; a lit one shows tabs.
- **Mining.** Only with a diamond or netherite pickaxe; the drop keeps its waking count and limit.

What differs between them:

| | Wayshrine | Hollow Altar | Waystone | Star Lens |
| --- | --- | --- | --- | --- |
| Lessons | Keeper glyphs and its own Pathless glyphs | Hollow glyphs and its own Pathless glyphs | Wayfarer glyphs and its own Pathless glyphs | Seeker glyphs and its own Pathless glyphs |
| Awakens | Keeper; **any Path** for a player with no Path yet | Hollow | Wayfarer | Seeker (after three nodes found) |
| Path tiers bought here | Keeper | Hollow | Wayfarer | Seeker |
| Mastery ranks bought here | Keeper glyphs and Pathless glyphs | Hollow glyphs and Pathless glyphs | Wayfarer glyphs and Pathless glyphs | Seeker glyphs and Pathless glyphs |
| Widening maximum Vril | Yes | Yes | Yes | Yes |
| Saved spells (Inscribe) | Yes | Yes | Yes | Yes |
| Standing needed | Keepers not Hostile | Hollowed not Hostile | Wayfarers not Hostile | Seekers not Hostile |

- **Standing.** At **Hostile** standing, the faction's shrine opens no dialog and accepts no ritual ("The stone turns its face from you"). At **Distrusted**, its lessons cost 15 attunement instead of 10. At **Revered**, waking it gives +12 attunement.
- **Any shrine's tabs for anyone.** A player without that shrine's Path can still wake it (for the attunement), rest at it, widen, and inscribe spells. They just get no lessons or tiers there.
- **Corruption and the Wayshrine.** At Hollowing (75%) or worse, a Wayshrine still lets you meditate (it is how you get clean) but refuses lessons and tiers: the Keepers distrust you.

## What each shrine teaches

**Every** shrine teaches the four core Forms and Power: **Self, Touch, Projectile, Ring, Power**. Beyond those, each teaches only its own:

| Shrine | Path Effects (shrine-taught ones) | Its own Pathless glyphs |
| --- | --- | --- |
| **Wayshrine** | Light, Heal (tier 1); Ward, Restore, Grow, Barrier (tier 2) | Duration, Radius |
| **Hollow Altar** | Shadow, Devour (tier 1); Drain, Fear (tier 2); Thrall (tier 3) | Beam, Edge |
| **Waystone** | Dash, Glide, Satchel, Stride (tier 1); Steed, Push (tier 2); Recall (tier 3) | Focus |
| **Star Lens** | Sense, Mark (tier 1); Reveal, Far Eye (tier 2); Dispel (tier 3) | Range |

Glyphs not in this table are never taught by a shrine. They come from quests, NPCs, faction choices, the leylines themselves (Leyline) or loot (**relic glyphs**). See the [Glyph Compendium](Glyph%20Compendium.md#overview) for each glyph's source.

**Your first spell still comes first** (the shipped guided lessons, per shrine): while you know no Form, a shrine's lesson is a core Form that works with one of its Path's Effects (Projectile at a Hollow Altar, since Shadow and Devour can't be cast on Self; Self at a Waystone). While you know no castable Effect of that Path, the lesson is one. After that, lessons are random among the shrine's glyphs you don't know.

## Wayshrine (Keeper)

*Shipped.* The carved stone pillar at every leyline node. Its ritual, dialog and limits are in the [player guide](Vril%20Magic%20System.md#wayshrines-and-the-kindling).

Changes in phase 6:

- Lessons only offer Keeper glyphs, the core Forms and Power, Duration and Radius.
- Its Paths tab awakens the Keeper, and any Path for a player who has none yet, so the shipped first hour keeps working for every Path. After that, Hollow, Wayfarer and Seeker are awakened at their own shrines.
- Kindling a Wayshrine gives +2 Keeper standing.
- Hollow raids can turn a Wayshrine into a Hollow Altar (see [Shrines and other systems](#shrines-and-other-systems)).

## Hollow Altar (Hollowed)

*Planned.* A low altar of fused bone and dead Vael root, with a dark basin where the bowl sits. Dormant, it is grey and silent; fed, a violet flame burns in it and the roots around it twitch.

### The Feeding

| Requirement | Value |
| --- | --- |
| Offering | 2 Hollowbone Shards **or** an Echo Shard (vanilla, from the Deep Dark) |
| Circle | 4 candles within 3 blocks, **unlit** (a lit candle near the altar breaks the ritual), and 2 Dead Vael Roots within 3 blocks |
| Field | Corruption field 0.2 or more (any Hollow biome; the altar's own roots count) |
| Vril | 20 |
| Blood | 4 health, taken a heart at a time over the ritual. It can't kill you: at 1 health the ritual falters instead |
| Time | 5 s |
| Failure | The offering crumbles, the Vril is spent, the blood is not returned |

**Result:** +10 attunement, +5% corruption, +2 Hollowed standing, −2 Keeper standing. The flame shows from far off in violet, as the Kindling's burst does in gold.

### Fed

- **Corruption field 0.4** within 24 blocks: below a corruption pocket (no corruption just for standing there), but it cancels Power's field discount and refuses Leyline.
- **+0.9 Vril/s** within 24 blocks, **only for players with the Hollow Path active**. Others get nothing.
- Corrupted mobs don't spawn within 24 blocks of a fed altar: the Hollowed keep their own ground clear.

### Communion

The altar's rest action, from the dialog or by crouching and using it, 3 s:

- Vril refilled to full.
- +1 attunement, once per in-game day (shared with meditation: one a day from any shrine).
- **Hollow Calm** for 10 minutes: corruption from Hollow casts is halved. This is how a Hollow player holds a stage instead of sliding through it.
- It **doesn't** remove corruption. 2 minutes' cooldown.

**Used up:** a **Sated Altar**, cracked and ashen. Dead Vael Roots stop growing around it.

## Waystone (Wayfarer)

*Planned.* A tall cairn of stacked, carved stones with a lantern niche near the top, built by Wayfarers to mark the roads. Dormant, the niche is dark; marked, a pale blue spirit flame burns in it.

### The Waymarking

| Requirement | Value |
| --- | --- |
| Offering | A Feather **or** a Spirit Hide (spirit deer drop) |
| Circle | 4 **lit lanterns** (any lantern or soul lantern) within 3 blocks. No crystal |
| Travel | You have travelled **1,000 blocks** across the ground (or water, or air) in Agartha since your last Waymarking. The checklist shows "Road travelled: 640 / 1,000". Your first Waymarking needs none |
| Field | – (Waystones stand off the nodes) |
| Vril | 25 |
| Time | 5 s |

**Result:** +10 attunement, +2 Wayfarer standing. The Waystone is added to your journal map.

### Marked

- **+0.9 Vril/s** within 16 blocks, for everyone.
- No Vril field: Waystones are for the road, not for strong magic.
- Every Waystone you have marked shows on your journal map, lit or not. **Recall** Mastery II can anchor to any marked, lit Waystone.

### Respite

The rest action, 3 s:

- Vril refilled to full.
- +1 attunement, once per in-game day (shared across shrines).
- An optional second button, **Rest here**, sets your respawn point at the Waystone, like the expedition camp's Warden's Cairn (design §5). It is lost if the Waystone falls.
- It doesn't remove corruption. 2 minutes' cooldown.

**Used up:** a **Fallen Waystone**, a toppled heap with a cold niche.

## Star Lens (Seeker)

*Planned.* A disc of Moonglass held in a bronze armillary frame on a Vael pillar, turned toward the Black Sun. Dormant, the lens is clouded; aligned, it catches the Sun and throws a thin beam of light straight up.

### The Alignment

| Requirement | Value |
| --- | --- |
| Offering | 1 Moonglass **or** 1 Glyph Fragment |
| Circle | 4 lit candles, 1 charged Vril crystal and 1 amethyst cluster within 3 blocks |
| Sky | Open sky above the lens (sky light 15) |
| The lens | Turned to the Sun: using the frame with an empty hand turns it one of four ways. Each Star Lens has one right way, from the seed. The dialog hints ("The light falls short to the east") and the lens glints when it is right. Turn it before you start; turning it during the ritual breaks it |
| Vril | 30 |
| Time | 8 s |

**Result:** +10 attunement, +2 Seeker standing. The beam rises.

### Aligned

- **Vril field 0.6** within 24 blocks, like a lit Wayshrine.
- **+0.9 Vril/s** within 24 blocks, for everyone.

### Study

The rest action, 3 s:

- Vril refilled to full.
- +1 attunement, once per in-game day (shared across shrines).
- Every shrine, of any kind, and every structure within 256 blocks is added to your journal map.
- It doesn't remove corruption. 2 minutes' cooldown.

**Used up:** a **Clouded Lens**, the Moonglass cracked and milky.

## Shrines and other systems

| System | Rule |
| --- | --- |
| Chapter 3, "three shrines kindled" | Any three shrines of any kind, so every Path finishes the chapter with its own shrines |
| Gate (Seeker 3) | Opens between any two lit shrines you have woken, of any kind |
| Meditation, Communion, Respite, Study | One +1 attunement a day across all of them, not one per kind |
| Hollow raid (attack route) | The Wayshrine at the raided settlement becomes a fed **Hollow Altar** with its remaining wakings. Defending keeps it a Wayshrine. See [Hollow Raid Storybeat](../story/Hollow%20Raid%20Storybeat.md) |
| Rekindling (Keeper 4) | Works on an Exhausted Wayshrine only. The other factions have no such rite: their used-up shrines stay used up |
| Corruption field | A fed Hollow Altar is a 0.4 source; a lit Wayshrine's pocket suppresses the corruption field around it (see [Corruption](Corruption.md#the-corruption-field)). An altar and a Wayshrine within 48 blocks of each other both work, and the stronger field wins at each point |
| Endings | Mend: Wayshrines chime and Choir Gate links lit Stone Rings. Wake: Wayshrines no longer get used up (the others still do). Release: Hollow Altars go quiet but still teach; corruption field halved |
| Spirit deer | A fed deer leads to the nearest leyline node or Vael Wayshrine site **whose Wayshrine isn't Exhausted**; exhausted ones are skipped for the next nearest. With Wayfarer active, it leads to the nearest Waystone that hasn't fallen instead. If nothing within its search range qualifies, it says so ("knows of no living shrine nearby"). Today (shipped) it leads to the nearest Wayshrine site, exhausted or not |
| Line-sense (Seeker 1) | Points to the nearest leyline node whose Wayshrine isn't Exhausted, by the same rule |
| Cleansing, Binding, Unlearning rituals | Need a lit Wayshrine (Keeper rites). Rain, Return and Sigil-making don't need a shrine |

## Worldgen

| Shrine | Placement | Site |
| --- | --- | --- |
| Wayshrine | One at every leyline node (shipped), plus Vael Wayshrine sites (shipped) | Stone ring and Vril well (shipped) |
| Hollow Altar | Hollow biomes (Understory, Ominous Woods, Sadistic Swamp, Sadistic Swamp Hills): about one per 800 × 800 blocks of those biomes, at least 400 apart; one guaranteed deep in each Hollowed Warren | **Hollowed shrine ruin**: the altar in a ring of Dead Vael Roots and snuffed candles, a bone pile with 1–2 Hollowbone Shards, a cache with candles and sometimes a relic tablet |
| Waystone | On leylines halfway between two nodes (55% of links), beside every Abandoned Vael Outpost, and at mountain passes and sea headlands (Frostspire Ranges, Snowy Cliffs, Cliffs): about one per 1,500 blocks of travel along a route | **Wayfarer camp**: the cairn, a lean-to, 4 soul lanterns hung on posts (the niche stays dark until marked), a cache with Feathers, food and a map fragment |
| Star Lens | Beside the Wayshrine at one leyline node in four (the node gets a Seeker camp); on peaks above Y=220; in floating libraries; one in the Atlantis observatory | **Seeker camp**: the lens on its pillar, a tent, a writing desk with a journal page, a cache with Moonglass dust, candles and often a Glyph Fragment |

Every site follows the shipped Wayshrine-site rule: the ritual's circle is already set out (candles, lanterns, roots or crystal), so the site teaches its own ritual. Design language, layouts and block palettes for each site are in [Faction Shrines](../structures/Faction%20Shrines.md).

## Moving from the prototype

| Today (`1.0.0.1-alpha-d`) | Phase 6 |
| --- | --- |
| The Wayshrine teaches every Path's glyphs | It teaches Keeper glyphs; each Path has its own shrine |
| The Wayshrine awakens any Path | It awakens the Keeper, and any Path for a player with none |
| Tiers bought at any Wayshrine | At your Path's shrine |
| Glyphs already learned | Kept. Nothing learned is lost |
| Shrine dialog | Same screen, themed per shrine; the Paths and Learn tabs filter by shrine |

Until Hollow Altars, Waystones and Star Lenses generate in worlds, a config option `shrines.wayshrine_teaches_all` (on until those shrines are in) keeps today's behaviour.
