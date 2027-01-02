# Rituals

Rituals are workings you set up in the world with an Offering Bowl and a circle of candles, crystals or other blocks. Some draw on a leyline field. See the ritual list for the cost and conditions of each rite.

## Contents

1. [How every ritual works](#how-every-ritual-works)
2. [Ritual list](#ritual-list)
3. [Kindling](#kindling)
4. [The other shrines' wakings](#the-other-shrines-wakings)
5. [Cleansing](#cleansing)
6. [Binding](#binding)
7. [Rain](#rain)
8. [Return](#return)
9. [Sigil-making](#sigil-making)
10. [Rekindling](#rekindling)
11. [Unlearning](#unlearning)
12. [Faction passages](#faction-passages)
13. [The chant](#the-chant)
14. [Ritual data](#ritual-data)

## How every ritual works

The Kindling's rules (**Shipped**) are the template for all of them:

1. **A focus.** Only the Spiritwood Staff starts a ritual. Most rituals start at an **Offering Bowl** (on a Wayshrine, or on any solid block where the ritual allows it). Some have their own focus block.
2. **Offerings.** Right-click the bowl once per ingredient item. The bowl shows each kind it holds and reports the count as you add items. Right-click with an empty hand to take back the last stack.
3. **A circle**: lit candles and charged Vril crystals within 3 blocks of the bowl, plus any extra blocks the ritual names. Spent crystals don't count.
4. **A field**: the Vril field at the bowl must reach the ritual's minimum.
5. **Vril**, usually paid when the ritual starts, plus 5 staff durability. Faction passages charge Vril on arrival.
6. **Time.** The caster stays within 16 blocks and the circle stays whole for the whole duration. The bowl re-checks every second.
7. **Failure** (the circle breaks or the caster leaves): the offering burns with smoke and a hiss. Any Vril paid at the start stays spent.
8. **Success**: the result, a burst, and any attunement or reputation.

New rules for the full system:

- **Requirements** can name a Path and tier, a quest, or a standing.
- **Cooldowns** per player or per place keep rituals from becoming farms.
- The **chant** (optional, **not built**) can strengthen a ritual's result, never fail it.
- Open the journal with **J** and select the **Rituals** tab. It lists the bowl offerings, alternatives, quantities and circle materials for every rite you have **learned**. A dormant Wayshrine's dialog shows the live Kindling checklist.
- **Learning rites.** Kindling and Binding are known from the start. Every other rite shows in the journal as an *Unknown rite* with a vague hint about who keeps it, until you learn it:
  - **Perform it.** An unknown rite still works: a correct offering and circle run it, and finishing it writes it into the journal.
  - **Read its Rite Scroll** (`agartha:rite_scroll`, with the rite in its custom data). Scrolls are sold by the faction elders and turn up in chests:

| Rite | Sold by | Also found in |
| --- | --- | --- |
| Cleansing, Rekindling, Sanctum Passage, Unlearning | Elder Ilsa (Keeper Sanctum) | Cleansing: Keeper Library lessons. Unlearning: Hollow shrine ruins |
| Waymarking, Waymeet Passage | Tolo (Waymeet) | Waymarking: abandoned Vael outposts |
| Alignment, Archive Passage, Sigil-making | The Seekers' archivist | Alignment: Atlantis observatory. Sigil-making: Keeper Library lessons |
| Feeding, Feeding (Echo Shard), Penitent Passage | The Penitent | Feeding: Hollow shrine ruins. Feeding (Echo), Penitent Passage: Warren altars |
| Return, Rain | The polar expedition's trader | Expedition journals; Rain also in abandoned Vael outposts |

  Learning is per player and survives death. `/agartha vril rite learn <ritual|all>`, `rite forget` and `rite list` are for testing.
- **The bowl's glow.** An Offering Bowl's inlay glows only for a right offering: all or part of some ritual's offering, a puzzle bowl's answer, or a sea gift in a Sunken Sanctuary. It glows as soon as the first right item goes in and goes dark the moment anything that belongs to no ritual's offering is added, so players can feel their way to an unknown rite one item at a time.

## Ritual list

| Ritual | Focus | Offering | Circle | Field | Vril | Time | Result | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| [Kindling](#kindling) | Bowl on a dormant Wayshrine | Diamond or Raw Vael | 4 candles, 1 crystal | – (always a node) | 30 (20 for Keepers) | 5 s | Lights the shrine, +10 attunement | Shipped |
| [Feeding](Shrines.md#the-feeding) | Bowl on a dormant Hollow Altar | 2 Hollowbone Shards or an Echo Shard | 4 **unlit** candles, 2 Dead Vael Roots | Corruption field 0.2 | 20 and 4 health | 5 s | Feeds the altar, +10 attunement, +5% corruption | Shipped |
| [Waymarking](Shrines.md#the-waymarking) | Bowl on a dormant Waystone | A Feather or Spirit Hide | 4 lit lanterns; 1,500 blocks travelled | – | 25 | 5 s | Marks the Waystone, +10 attunement | Shipped |
| [Alignment](Shrines.md#the-alignment) | Bowl on a dormant Star Lens | Moonglass or a Glyph Fragment | 4 candles, 1 crystal, 1 amethyst cluster; open sky; lens turned to the Sun | – | 30 | 8 s | Aligns the lens, +10 attunement | Shipped |
| [Cleansing](#cleansing) | Bowl on a lit Wayshrine | 4 Lanternfruit and 1 Moonglass | 4 candles, 2 crystals | 0.6 | 40 | 10 s | −25% corruption | Shipped |
| [Binding](#binding) | Bowl on a lit Wayshrine | Depends on what is bound | 4 candles, 1 crystal | 0.6 | 30 | 8 s | Bonds a wisp, or changes the Steed's form | Shipped |
| [Rain](#rain) | Bowl anywhere | 2 Dreamroot and a water bucket | 6 candles, 2 crystals | 0.5 | 60 | 15 s | Vril rain for 5 minutes, radius 64 | Shipped |
| [Return](#return) | Bowl within 64 blocks of a Maw | 1 Crustglass and 1 Dreamroot | 4 candles, 1 crystal | – | 50 | 10 s | A Dream Door to the other side for 60 s | Shipped |
| [Sigil-making](#sigil-making) | Bowl at a leyline node | 1 Crustglass and 1 Rimeshard | 4 candles, 2 crystals | 0.9 | 40 | 10 s | One Turning Sigil | Shipped |
| [Rekindling](#rekindling) | An Exhausted Wayshrine | 1 Sunshard | 8 candles, 3 crystals | 0.9 | 100 | 20 s | The shrine returns, with 1–3 new Kindlings | Shipped, Keeper 5 |
| [Unlearning](#unlearning) | Bowl on a lit Wayshrine | 1 Dreamroot and 1 Sunshard | 4 candles, 2 crystals | 0.6 | 40 | 10 s | All Insight returned | Shipped |
| [Sanctum Passage](#faction-passages) | Lit Wayshrine | Vril Crystal, Diamond, Lanternfruit | 4 lit candles, 2 charged crystals | – | 50 | 12 s | Keeper Sanctum | Implemented |
| [Waymeet Passage](#faction-passages) | Marked Waystone | Vril Crystal, Spirit Hide, Ender Pearl | 4 lanterns | – | 45 | 12 s | Waymeet | Implemented |
| [Archive Passage](#faction-passages) | Awake Star Lens | Vril Crystal, Moonglass, Amethyst Block | 4 lit candles, 2 charged crystals | – | 50 | 12 s | The High Archive | Implemented |
| [Penitent Passage](#faction-passages) | Fed Hollow Altar | Vril Crystal, Hollowbone Shard, Obsidian | 4 unlit candles | – | 45 | 12 s | The Penitent's Rest | Implemented |

## Kindling

*Shipped.* Relights a dormant Wayshrine. Full detail is in the [player guide](Vril%20Magic%20System.md#shrines-and-waking-them).

Changes in the full system:

- **Keeper tier 1** pays 20 Vril instead of 30 (the Hearthkeeper passive).
- Each Kindling gives **+2 Keeper standing**.
- **Keeper tier 5** shrines roll their Kindling limit twice and keep the higher.
- Under the **Wake** ending Wayshrines no longer exhaust.

## The other shrines' wakings

Each faction's shrine has its own waking ritual, the counterpart of the Kindling. They follow the same rules (offering, circle, Vril, time, a limit of 1 to 5 wakings per shrine, +10 attunement) with a twist each:

| Ritual | Shrine | Its twist |
| --- | --- | --- |
| **Feeding** | Hollow Altar | The candles must be **unlit**, Dead Vael Roots replace the crystal, and it takes 4 of your health as well as Vril. It adds 5% corruption |
| **Waymarking** | Waystone | Lanterns replace candles and there is no crystal, but you must have **travelled 1,500 blocks** since your last Waymarking |
| **Alignment** | Star Lens | It needs open sky and the lens **turned toward the Black Sun** (one of four facings, hinted by the dialog) |

Full detail, and what each lit shrine gives, is in [Shrines](Shrines.md).

## Cleansing

*Shipped* (design §6, "removes corruption at high cost").

| Requirement | Value |
| --- | --- |
| Focus | Offering Bowl on a **lit** Wayshrine |
| Offering | 4 Lanternfruit and 1 Moonglass (both consumed) |
| Circle | 4 candles, 2 charged crystals |
| Field | 0.6 (a shrine's pocket is enough) |
| Vril | 40 |
| Time | 10 s |
| Cooldown | Once per in-game day per player |

**Result:** −25% corruption at any stage, down to 0. Clears the Marked stage's lingering effects at once.

**Gate:** at **Hollowing (75%) or worse**, the ritual only works after Elder Ilsa's quest *The Unbinding* ([Corruption](Corruption.md#cures)). At **Hollowed (100%)** the ritual alone is not enough: the major cleansing quest is needed first.

Another player can perform it for you: the cleansed player is whoever stands nearest the bowl when it ends (the caster, if alone). Cleansing someone else gives the caster +3 Keeper standing.

## Binding

*Shipped* (design §6, "bonds a spirit or Vril Steed").

| Bound | Offering | Extra | Result |
| --- | --- | --- | --- |
| **A wisp** | A Spirit Bloom | A wild wisp within 8 blocks | A wisp companion follows you: it lights its surroundings (light 10), and you can send it ahead to a Marked block. It is never lost: if it dies or is left behind, it returns at the next shrine you kindle |
| **Steed: tiger** | A Spirit Bloom | Shrine in the Verdant Canopy; Wayfarer tier 2 | Your Steed glyph calls the tiger form |
| **Steed: serpent** | A pearl | Shrine within 8 blocks of water; Wayfarer tier 2 | Your Steed glyph calls the serpent form |
| **Steed: stag** | Spiritwood sapling | Wayfarer tier 2 | Back to the stag |

Circle: 4 candles and 1 crystal, field 0.6, 30 Vril, 8 s.

The Spirit Skiff's wisp is already bound by Ilsa's gift (**Shipped**); Binding does not touch it.

## Rain

*Shipped* (design §6, "Warm Vril rain; boosts crops, fills ponds, gives slight Vril regeneration boost").

| Requirement | Value |
| --- | --- |
| Focus | Offering Bowl on any solid block |
| Offering | 2 Dreamroot and a water bucket (the bucket comes back empty) |
| Circle | 6 candles, 2 charged crystals |
| Field | 0.5 (on a leyline) |
| Vril | 60 |
| Time | 15 s |
| Cooldown | One Rain at a time within 256 blocks; each player once per in-game day |

**Result:** a warm, glowing rain falls within 64 blocks of the bowl for 5 minutes:

- crops and saplings grow twice as fast (random ticks doubled, capped per chunk);
- every player under it regenerates +0.3 Vril per second;
- cauldrons fill.

It **doesn't fill ponds**: design §13 forbids runtime fluid changes in Agartha, so the design's "fills ponds" becomes "fills cauldrons". Under the **Wake** ending, natural Vril rain also falls twice as often.

[TODO](../planning/TODO.md) asks for a debug command to start and stop Vril rain: `/agartha vril rain start|stop [radius]`.

## Return

*Shipped* (design §6: "Temporary Dream Door near a Maw, higher level second dream door to bed/spawnpoint").

| Requirement | Value |
| --- | --- |
| Focus | Offering Bowl on any solid block within 64 blocks of a Maw (either dimension) |
| Offering | 1 Crustglass and 1 Dreamroot |
| Circle | 4 candles, 1 charged crystal |
| Field | – |
| Vril | 50 |
| Time | 10 s |

**Result:** a **Dream Door** opens beside the bowl for 60 s. Walking through it plays the short return crossing (5 s, skippable) and puts you on the paired Maw's return platform, exactly as falling into the Maw would. Anyone can follow while it is open.

**Second form (Wayfarer or Seeker tier 4):** with a **bed** among the circle's blocks, the Door instead leads to your spawn point (bed or world spawn) in either dimension. 80 Vril, and a once-per-in-game-day cooldown.

## Sigil-making

*Shipped.* The ritual source the design names for the **Turning Sigil**, which is registered but has no source yet (design §5).

| Requirement | Value |
| --- | --- |
| Focus | Offering Bowl at a leyline node (within 48 blocks of the well) |
| Offering | 1 Crustglass and 1 Rimeshard |
| Circle | 4 candles, 2 charged crystals |
| Field | 0.9 |
| Vril | 40 |
| Time | 10 s |

**Result:** one **Turning Sigil**. Using it inside a ritual circle (4 lit candles around you) starts a crossing to the other dimension from where you stand, landing at the paired Maw. It is consumed.

**Rising Stairs** are restored by a quest version of this ritual, run at each stair's broken rest stop; its details belong to the Rising Stair structure design.

## Rekindling

*Shipped* (Keeper tier 5, "rekindle shrine").

| Requirement | Value |
| --- | --- |
| Focus | An **Exhausted Wayshrine** (the bowl on top) |
| Offering | 1 Sunshard |
| Circle | 8 candles, 3 charged crystals |
| Field | 0.9 (the node itself) |
| Vril | 100 |
| Time | 20 s |
| Requirement | Keeper tier 5, active |

**Result:** the Exhausted Wayshrine becomes a **dormant** Wayshrine again, with a fresh limit of 1 to 3 Kindlings (rolled twice, keep the higher, from the Keeper tier 5 passive). +10 Keeper standing.

Under the **Wake** ending shrines no longer exhaust, so Rekindling is obsolete (design §13); the ritual still works on shrines exhausted before the ending.

## Unlearning

*Shipped.* Resets [glyph mastery](Paths%20and%20Progression.md#glyph-mastery).

| Requirement | Value |
| --- | --- |
| Focus | Offering Bowl on a lit Wayshrine |
| Offering | 1 Dreamroot and 1 Sunshard |
| Circle | 4 candles, 2 charged crystals |
| Field | 0.6 |
| Vril | 40 |
| Time | 10 s |

**Result:** every mastery rank is removed and all spent Insight is returned. The shrine goes dormant afterwards. Glyphs themselves are never unlearned.

## Faction passages

1. In Agartha, place an Offering Bowl on an awake shrine and add one of each offering from its recipe in the [ritual list](#ritual-list). The Vril Crystal offered in the bowl is separate from any charged crystals placed in the circle.
2. Set up the circle within three blocks of the bowl. Leave Penitent Passage's candles unlit.
3. Use a Spiritwood Staff on the bowl and stay within 16 blocks for 12 seconds. Have the listed Vril available at both the start and the end. Starting the passage uses five staff durability.

The passage takes the caster one way to their shrine's faction hub. The ritual searches for the
hub around the Agartha world origin. Arrival consumes the three offerings and 45 or 50 Vril,
then starts that passage's three-minute player cooldown. A missing hub, blocked landing or
attempt from the destination leaves the caster in place and preserves their Vril and offerings.
Moving beyond 16 blocks or breaking the circle's requirements during the ritual still burns the offering.

The destinations are [Keeper Sanctum](../structures/Keeper%20Sanctum.md),
[Waymeet](../structures/Waymeet.md), [The High Archive](../structures/The%20High%20Archive.md),
and [The Penitent's Rest](../structures/The%20Penitent%27s%20Rest.md) inside the Hollowed Warren.
Waymeet Passage lands in the caravan market’s central square. Archive Passage lands on the Seeker Observatory’s
reading terrace. New observatories have a free two-way lodestone lift to the ground. Penitent Passage lands in the
Warren’s refuge at Y=42 in current layouts. The quarters and memorial generate with new Warrens.

Run `tools/validate_seed.sh 24680 faction_passages` to check the four destinations, payments,
cooldowns and blocked arrivals through an Offering Bowl in a fresh test world. This check also exercises both directions of the Archive lift.

## The chant

**Not built.** Rituals simply run; there is no chant and no `ritual_chant` option.

Design §6 offers an optional song or chant minigame. It is a strengthening, never a gate:

- For rituals of 10 s or longer, the circle's crystals sound a **four-note sequence** at the start. Halfway through, the caster repeats it by right-clicking the crystals in order (or pressing the glyph-wheel key on each beat, configurable).
- **Success** strengthens the result by 25% where it has a size: Cleansing −31%, Rain 6 minutes 15 seconds, Rekindling one more Kindling (up to 4).
- **Failure or ignoring it** gives the normal result. The ritual never fails because of the chant.
- The server checks the timing with latency tolerance (design §15.6).
- Client option `ritual_chant` (on by default); off, rituals simply run.

## Ritual data

Rituals live in the `agartha:ritual` registry (`data/<ns>/agartha/ritual/*.json`, server only). The shipped `kindling.json`:

```json
{
  "offering": ["minecraft:diamond", "agartha:raw_vael"],
  "candles": 4,
  "crystals": 1,
  "vril_cost": 30,
  "duration": 100,
  "attunement": 10,
  "result": "kindle_wayshrine"
}
```

New optional fields (all with defaults that keep `kindling.json` valid as it is):

| Field | Type | Default | Meaning |
| --- | --- | --- | --- |
| `offering` | list of item IDs | – | Any one of these (shipped) |
| `offering_all` | list of `{item, count}` | `[]` | All of these, consumed together (Cleansing's Lanternfruit and Moonglass) |
| `focus` | `wayshrine_dormant`, `wayshrine_lit`, `wayshrine_exhausted`, `altar_dormant`, `altar_lit`, `waystone_dormant`, `waystone_lit`, `lens_dormant`, `lens_lit`, `any`, `near_maw`, `node` | `wayshrine_dormant` | Where the bowl must stand. `faction_passage` uses the destination for its awake-shrine focus. |
| `extra_blocks` | list of `{block, count}` | `[]` | More circle blocks within 3 (Return's bed) |
| `min_field` | 0..1 | 0 | Field at the bowl |
| `requires` | `{path, tier, quest, standing}` | none | Gates |
| `cooldown` | `{scope: player\|place, ticks}` | none | Per player or per place |
| `chant` | bool | duration ≥ 200 | Offers the chant (not built) |
| `standing` | map of faction → change | `{}` | Reputation on success |
| `result` | ID | – | Java result handler. Values include `kindle_wayshrine`, `cleanse`, `bind`, `rain`, `dream_door`, `make_sigil`, `rekindle`, `unlearn` and `faction_passage`. |

The bowl's block entity runs every ritual the same way it runs the Kindling today (`OfferingBowlBlockEntity`): it picks the ritual whose offering and focus match, re-checks the circle each second, and dispatches the result by ID.
