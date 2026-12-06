# Focuses and Items

The things a caster holds, carries and drinks: focuses that cast spells, items that teach or copy glyphs, Vril stores and brews. Shipped items are marked; the rest is the phase 6 target. Materials follow [design document §7](../general/Agartha%20Design%20Document.md#7-materials-and-crafting).

## Contents

1. [Focuses](#focuses)
2. [Glyph items](#glyph-items)
3. [Vril stores](#vril-stores)
4. [Brews and foods](#brews-and-foods)
5. [Mounts and travel items](#mounts-and-travel-items)
6. [Hollow items](#hollow-items)

## Focuses

A focus is what you cast with. Design §6 names three (rod, staff, Vril Gauntlet), and §7's gear tiers add a crystal focus. Each focus sets how many Modifiers a spell can carry.

| Focus | Hands | Modifier slots | Durability | Rituals | Tier | Status |
| --- | --- | --- | --- | --- | --- | --- |
| **Spiritwood Staff** | Either hand | 2 | 250 | Yes | Early | Shipped |
| **Vril Rod** | Either hand, made for the off hand | 1 | 150 | No | Early | Planned |
| **Moonglass Staff** | Either hand | 3 | 500 | Yes | Mid | Planned |
| **Vril Gauntlet** | Worn (off-hand slot) | 1 | 800 | Yes | Late | Planned |

All focuses lose 1 durability per cast and 5 per ritual started (**Shipped** for the staff), take Unbreaking and Mending, and don't wear in creative mode. A spell bound with more Modifiers than the held focus allows is refused: "This focus can't hold so many glyphs."

### Spiritwood Staff

*Shipped.* A Vril crystal on top of two Spiritwood logs. Repaired with Vril crystal. The all-round focus and the only early ritual focus.

### Vril Rod

*Planned.* A one-handed focus for casters who fight: hold a sword or shield in the main hand and the rod in the off hand, and the use key casts from the rod when the main hand has no use action of its own.

- **Recipe:** a Vril crystal on top of a stick on top of a Spiritwood plank, in a column.
- **Repair:** Vril crystal.
- **Limits:** one Modifier, can't start rituals, can't channel Beams longer than 2 s.

### Moonglass Staff

*Planned* (design §7 "crystal focus"). The mid-game upgrade.

- **Recipe:** smithing table: Spiritwood Staff + Moonglass + a Vril crystal (as the template slot item). Keeps the staff's enchantments and damage.
- **Repair:** Moonglass.
- **Bonuses:** three Modifier slots; Beams reach 4 blocks farther.

### Vril Gauntlet

*Planned* (design §7 "Vril Gauntlet (small spell loadout)"). A late focus for casting without holding anything.

- **Recipe:** 4 Vael Ingots, 2 Vril crystals and 1 Sunshard.
- **Repair:** Vael Ingot.
- **Use:** worn in the off-hand slot. It holds a **loadout of three spells**, set at a lit shrine's Inscribe tab (separate from the five saved spells). Three new key bindings (*Gauntlet 1–3*, unbound by default) cast them with any item, or nothing, in the main hand.
- **Limits:** one Modifier per loadout spell; no Beams, Runes or rituals; casts from the Gauntlet cost 10% more.

## Glyph items

### Glyph Scroll

*Shipped.* Using a scroll teaches a glyph as a shrine lesson would, without attunement or a sleeping shrine. Today a scroll teaches a random glyph from the lesson pool.

**Planned:** scrolls can also carry a **fixed glyph** (a `glyph` component). Every non-relic glyph whose source isn't a shrine (Rune, Linger, Split, Cleanse, Bless, Blast, Hollow Step, Hover, Gate and the tier 4 glyphs) is handed out as a fixed scroll by its structure, NPC or quest. Random scrolls from Wayshrine-site caches draw from the glyphs taught by **that site's shrine type**. Relic glyphs never come as scrolls; they come as [Relic Tablets](#relic-tablets). A fixed scroll for a glyph of a Path you haven't awakened, or have quieted, still teaches it; it stays sealed until the Path is active.

### Glyph Chisel

*Planned* (design §7 "Glyph Chisel (carves and copies glyphs)"). The texture exists.

- **Recipe:** a Vael Ingot on a stick, diagonal.
- **Copy:** with paper in the off hand and the chisel in the main hand at a lit shrine of any kind, choose a glyph you know: it makes a fixed **Glyph Scroll** of it. Costs 5 attunement, 1 Vril crystal (consumed) and 10 chisel durability (64 in all).
- **Limits:** only shrine-taught glyphs of tier 1 and 2, and Forms and Modifiers taught by shrines. Tier 3 and 4 glyphs, faction glyphs (Invert, Hollow Step, Hover, Gate), Leyline and every **relic** can't be copied: "This glyph won't hold to paper." Relics must be found.
- **Carve:** used on a Vael tablet in a structure, the chisel takes a rubbing that the Archivist (or a Seeker tier 2) can translate.

The chisel is the multiplayer sharing tool: a group's Keeper can give the Hollow player a Heal scroll, at an attunement cost to the giver.

### Glyph Fragments

*Planned.* The texture exists. Broken pieces of forbidden glyphs, found in Seeker camps, Keeper Library vaults, wrecked ships and Hollowed Warrens.

- Three fragments combine in a crafting grid into a fixed **Glyph Scroll of Invert**, the only way to learn Invert without the Hollowed Penitent.
- After Invert is known, three fragments make a random scroll of a tier 1 or 2 glyph you don't know yet, from any active Path.
- Brann buys fragments for +3 Seeker standing each.

### Relic Tablets

*Planned.* The only source of the twelve [relic glyphs](Glyph%20Compendium.md#relic-glyphs): small cracked stone tablets carved with one glyph, worn at the edges.

- **Reading:** use it to learn its glyph. The tablet crumbles. Anyone can read any relic; a Path relic stays sealed until that Path is active at the glyph's tier. Pathless relics need any awakened Path.
- **Already known:** reading a relic you know gives 5 attunement instead ("You know this one; its memory steadies you"), so duplicates are never worthless.
- **Not copyable:** the Glyph Chisel refuses relics. A relic can be **given** (it is an ordinary item until read), so a group can choose who learns it.
- **Per-player loot:** relic slots in structure chests are rolled per player, the first time each player opens that chest, like a personal loot roll. Boss relics drop one tablet per player who took part. Other chest loot stays shared as normal.
- **Tooltip:** shows the glyph's name, kind and Path, and "Read to learn". With Seeker Reveal (Touch) on a sealed chest, a relic inside is named.

#### Weathered relics

Archaeology in Vael ruins (suspicious sand and gravel at Abandoned Vael Settlements, coastal settlements and Sunken Sanctuaries) can turn up a **Weathered Relic**: a tablet too worn to read. It becomes a readable Relic Tablet (of a relic from that site's pool, rolled when translated) by any of:

- Seeker **Reveal** cast on it by Touch, placed on the ground;
- the **Archivist**, for free;
- a **Glyph Chisel** rubbing taken to the Archivist or read by a Seeker tier 2 (Lore-reader).

#### Where relics are found

Cone, Echo, Frost, Ember, Tidebreath and Remembrance ship in **1.0**; Delay, Quicken, Slumber, Last Light, Silence and Waterstride in **2.0**.

| Relic | Source |
| --- | --- |
| Cone | Sun Temple glyph vault (one per player); Keeper Library chests (5%) |
| Echo | *Echoes in Blue* reward; Azure Caverns singing-crystal geodes (8%) |
| Delay | Wrecked Explorer Ship captain's chests (15%) |
| Quicken | Abandoned Vael Outposts (6%); the Spiritworld trader at Wayfarers Trusted |
| Frost | Frostspire monasteries (20%), Auroral Den cairns (10%), Snowy Cliffs ice caves (8%) |
| Ember | Ember Basin vent shrines (15%), Volcano rim ruins (10%) |
| Tidebreath | Sunken Sanctuaries (20%), Atlantis outer avenues (15%), Dreaming Ocean wrecks (8%) |
| Slumber | Dreaming Deep pearlcap caches (12%), Dreaming Ocean dream islets (12%) |
| Last Light | The Sunwarden (one per player in the fight) |
| Silence | The Hollow King (one per player in the fight); Hollowed Warren vaults (20%) |
| Waterstride | Sunlit Shallows shrine-islands and Tropics Beach wrecks (12%); weathered relics at coastal settlements |
| Remembrance | *The Lost Sounding* (guaranteed); weathered relics at Abandoned Vael Settlements (10%) |

Shrine-site caches (all four kinds) also hold a relic at 3%, drawn from every relic whose structure the player hasn't yet found, so a player who never reaches the Dreaming Deep still has a slim chance at Slumber.

### Sun-Lens glyph

*Planned* (design §13). The texture exists. Not a castable glyph but a quest key: the Wake ending's pillar opens when the **Sun-Lens glyph** has been assembled from its halves in the Keeper Library and Sun Temple vaults. It can't be learned, copied or dropped on death.

## Vril stores

### Vril crystal

*Shipped.* Four charges, 25 Vril each, drawn by standing within 4 blocks (+1.5/s). Never refills, except:

- **Grow Mastery III** restores one charge, once per crystal per in-game day.
- **Wake ending:** Vril crystals grow on Maw rims.
- Design §7 says crystals regrow slowly near leylines and faster at nodes. **Planned:** a spent crystal standing on a leyline (field 0.3 or more) gains a charge every in-game day (every half day at a node), unless a corruption field of 0.3 covers it. Chunk must be loaded for this. The Release ending stops this.

### Vril Lantern

*Planned* (design §7 "Vril Lantern (light and small battery)").

- **Recipe:** an iron lantern frame (iron nuggets around) with a Vril crystal in the centre.
- **Light:** placed, light 15. Held, it glows in the hand but lights no blocks, to stay cheap.
- **Battery:** holds 30 Vril. In the hotbar, it releases it like a crystal (+1.5/s) while your Vril is below full. It refills at +1/s inside a lit Wayshrine's pocket or beside a charged crystal (which uses that crystal's charge).
- **Lantern Drifter:** design §8's lantern-borne conveyance burns Vril Lanterns as fuel.

## Brews and foods

Brewed in a vanilla brewing stand from an **awkward potion**, as design §7 lists.

| Brew | Ingredient | Effect | Status |
| --- | --- | --- | --- |
| **Keeper's draught** | Lanternfruit | Mending (2 health over 3 s) and Ward ×0.85 for 15 s | Planned |
| **Mist tea** | Pale hanging moss | −1% corruption every 30 s for 5 minutes; doesn't work at 75% or more | Planned |
| **Seeker's salve** | Moonglass dust | See through fog and foliage for 3 minutes (biome fog distance ×3, leaves rendered translucent) | Planned |
| **Dreamroot tonic** | Dreamroot | Reveals the nearest unexplored structure within 1,000 blocks as a waypoint for 10 minutes | Planned |
| **Vril tonic** | Vril crystal shard and glowstone | +20 Vril at once; shares the 60 s Vril-food cooldown | Planned |

| Food | Vril | Status |
| --- | --- | --- |
| Lanternfruit | +6 Vril, on top of its food value | Planned |
| Dried Lanternfruit | +3 Vril | Planned |
| Choir Bread | +10 Vril | Planned |

All Vril foods and the Vril tonic share **one 60 s cooldown**, so eating stacks can't replace regeneration (design §7).

## Mounts and travel items

### Spirit Skiff

*Shipped.* A bound item calls the Skiff onto water for 5 Vril.

**Planned, from [IDEAS](../planning/IDEAS.md): diving** (Wayfarer tier 2 passive, *Deep skiff*). Crouch while sailing to dive; jump to rise.

- An air bubble is drawn around the skiff and its riders; riders don't drown and can't be hurt by drowning while seated.
- Underwater speed ×0.7 of the surface speed.
- Costs **0.5 Vril per second** from the bound player while submerged. At 0 Vril the skiff floats back to the surface on its own. If it gets stuck on an underwater roof it becomes translucent and phases through (like spirit deer).
- Diving is refused in lava and in water less than 3 blocks deep.

### Vril Steed

*Shipped.* `Self · Steed`. The Binding ritual adds cat and serpent forms ([Rituals](Rituals.md#binding)).

### Turning Sigil

*Shipped as an item, planned as a use.* Made by the [Sigil-making ritual](Rituals.md#sigil-making); consumed inside a candle circle to cross from where you stand.

## Hollow items

### Hollowbone Shard

*Shipped.* About 1 in 25 Dead Vael Roots. Using it: +40 Vril, +10% corruption.
*Plynned* Can drop as Mob loot.

**Planned:** Hollowbone also crafts **Hollow-touched** items, each corrupting its user:

| Item | Recipe | Effect | Cost |
| --- | --- | --- | --- |
| **Hollowbone Charm** | 4 Hollowbone Shards and 4 vael ingots around a Vril crystal | Worn in the off hand: wearable with charms mod. Hollow Effects cost 15% less | +1% corruption every 2 minutes held |
| **Bone Focus** | 2 Hollowbone Shards and a Vril Rod | A Rod with 2 Modifier slots | Every  2 modifier cast with it +0.5% corruption |
| **Hollowbone Lantern** | A Vril Lantern with Hollowbone | Holds 60 Vril and refills from Devour as well | +2% corruption each time it is emptied |
