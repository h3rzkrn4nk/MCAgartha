# Core Mechanics

The rules every spell, ritual and Path follows in the full Vril system (phase 6). They extend the shipped prototype without contradicting it: every number marked **Shipped** is what `1.0.0.1-alpha-d` does today, as described in the [Vril Magic System](Vril%20Magic%20System.md) player guide. Everything else is the target design.

All new numbers are first-pass and will change in playtesting. They are chosen to sit next to the shipped glyphs, which are the baseline.

## Contents

1. [Vril](#vril)
2. [The Vril field](#the-vril-field)
3. [Spell grammar](#spell-grammar)
4. [Forms](#forms)
5. [How a spell is computed](#how-a-spell-is-computed)
6. [Targets, allies and friendly fire](#targets-allies-and-friendly-fire)
7. [Lasting effects and stacking](#lasting-effects-and-stacking)
8. [Channelled spells](#channelled-spells)
9. [Paying for a spell](#paying-for-a-spell)
10. [Cooldowns](#cooldowns)
11. [Faction standing and cost](#faction-standing-and-cost)
12. [Endings and magic](#endings-and-magic)
13. [Server rules](#server-rules)

## Vril

Vril is the energy spells cost. The shipped rules stay as they are.

| Rule | Value | Status |
| --- | --- | --- |
| Starting maximum | 50 | Shipped |
| Maximum per attunement point earned | +0.1, no cap | Shipped |
| Widening at a shrine | +10 for 10, 15, 20 … attunement | Shipped |
| Regeneration anywhere | 0.5/s (0 on Hard) | Shipped |
| Lit Wayshrine pocket (24 blocks) | +0.9/s | Shipped |
| Aligned Star Lens (24 blocks) | +0.9/s | Planned, see [Shrines](Shrines.md) |
| Marked Waystone (16 blocks) | +0.9/s | Planned |
| Fed Hollow Altar (24 blocks) | +0.9/s, only with the Hollow Path active | Planned |
| Charged Vril crystal (4 blocks) | +1.5/s, uses up the crystal's charge | Shipped |
| Meditation (and the other shrines' rest: Communion, Respite, Study) | Refills to full | Shipped (meditation) |
| Vril Lantern (carried) | Draw up to 30 stored Vril at +1.5/s, like a crystal | Planned, see [Focuses and Items](Focuses%20and%20Items.md#vril-lantern) |
| Lanternfruit | +6 Vril, 60 s cooldown shared by all Vril foods | Planned |
| Blessing (Keeper) | +0.5/s for 60 s | Planned |
| Vril rain (ritual) | +0.3/s under the rain | Planned |
| Devour (Hollow) | +25 Vril from a crystal charge | Planned |

Vril regeneration sources add together. There is still no regeneration from standing on a leyline: leylines make spells cheaper (Power and the Leyline modifier) and power rituals, but they do not refill you.

## The Vril field

The field is a strength from 0 to 1 at every point in Agartha (**Shipped**: leylines up to 0.75, nodes up to 1, a lit Wayshrine's pocket 0.6, elsewhere 0). An aligned Star Lens also makes a 0.6 pocket; Waystones and Hollow Altars make none (a fed altar makes a 0.4 *corruption* field instead). The highest source counts.

New users of the field:

| Uses the field | Threshold | Effect |
| --- | --- | --- |
| Power modifier | 0.3 | ×1.6 cost at or above, ×2.4 below (**Shipped**) |
| Leyline modifier | 0.3 | Refused below. Above, cost × (1 − 0.6 × field); at 0.9 or more, strength ×1.25 |
| Rift (Wayfarer 4) | 0.5 | Only castable on a leyline or node |
| Rituals | Per ritual | Each ritual names its own minimum (see [Rituals](Rituals.md)) |
| Rekindling | 1.0 | Only at the node itself |
| Corruption field | Negative pockets | Planned: Hollow activity (Void Collapse, Warrens, corrupted nodes) makes a separate corruption field that blocks Power's discount and spawns corrupted mobs. See [Corruption](Corruption.md#the-corruption-field) |

## Spell grammar

A spell is a sentence of glyphs:

```
Form  →  Effect  →  Modifier  [→ Modifier  [→ Modifier]]
```

| Rule | Value | Status |
| --- | --- | --- |
| Exactly one Form, first | | Shipped |
| Exactly one Effect, second | | Shipped |
| Modifiers after the Effect, all different | | Shipped |
| Modifier slots | 2 with the Spiritwood Staff; depends on the focus (Rod 1, Moonglass Staff 3, Gauntlet 1) | Shipped for the staff; others planned |
| An Effect may limit its Forms | `forms` in the glyph JSON | Shipped |
| A Modifier may limit what it applies to | `applies_to` tags (new) | Planned |

The design document once allowed "one or more Effects". The full system keeps **one Effect per spell**. Combinations come from Forms and Modifiers instead, which keeps the glyph wheel readable and every spell's cost easy to predict.

### Glyph tags

Every Effect carries tags that decide which Forms and Modifiers it binds with. The wheel greys out anything that would not bind.

| Tag | Meaning | Examples |
| --- | --- | --- |
| `beneficial` | Helps its target; hits you and allies, never enemies | Heal, Ward, Bless, Light |
| `harmful` | Hurts its target; hits enemies, never you or allies | Shadow, Drain, Blast |
| `utility` | Neither; hits whatever it's aimed at | Push, Grow, Reveal, Mark |
| `lasting` | Has a duration (Duration modifier applies) | Light, Heal, Ward, Glide, Fear, Bless |
| `area` | Covers an area (Radius applies even with single-target Forms) | Sense, Reveal on Self, Fear, Void Collapse |
| `self_only` | Only binds with Self | Dash, Glide, Satchel, Steed, Hover, Rift, Hollow Step |
| `block` | Can target a block | Light, Grow, Mark, Reveal, Devour, Gate |
| `invertible` | Has an inverse (Invert applies) | See [Invert](Glyph%20Compendium.md#invert) |

## Forms

A Form decides how the Effect travels and how many things it reaches. Each has a **strength factor** applied to the Effect's magnitude per target.

| Form | Cost | Reach | Hits | Strength | Status |
| --- | --- | --- | --- | --- | --- |
| **Self** | 2 | You | You (and, for Ward, allies within 4) | ×1.0 | Shipped |
| **Touch** | 1 | 4.5 blocks, the entity or block under the crosshair | One target | ×1.0 | Planned |
| **Projectile** | 6 | Straight bolt, 30 ticks of flight | First thing hit | ×1.0 | Shipped |
| **Ring** | 8 | Pulse around you, radius 4 | Everything in the radius the Effect may hit | ×0.7 each | Planned |
| **Beam** | 3 | Instant line, 16 blocks | First entity on the line, every 10 ticks while held | ×0.35 per pulse | Planned |
| **Rune** | 5 | Inscribed on the block you look at (4.5 blocks) | Triggers when a living thing steps within 1.5 blocks, or after 60 s; then acts as a Ring of radius 3 centred on the rune | ×1.25 | Planned |
| **Cone** (relic) | 7 | A 60° cone, 6 blocks ahead | Every enemy or target in the cone; never you or allies | ×0.8 each | Planned |

Full per-Form detail, including which Effects bind with each, is in the [Glyph Compendium](Glyph%20Compendium.md#forms).

## How a spell is computed

These formulas extend `SpellGrammar` without changing its shipped results.

**Cost**

```
cost = (form.cost + effect.cost + Σ modifier.cost)
       × Π modifier.cost_multiplier
       × 1.5 for each glyph whose min_field isn't met         (shipped)
       × leyline_factor   (Leyline modifier only: 1 − 0.6 × field)
       × standing_factor  (faction standing for the Effect's Path; see below)
       × stage_factor     (corruption stage: Hollow Effects ×0.9 / 0.8 / 0.65 at Touched / Marked / Hollowing;
                           Keeper Effects ×1.1 / 1.25 at Marked / Hollowing; see Corruption)
```

Beams multiply the result by 0.3 and charge it per pulse.

**Strength**

```
strength = effect.magnitude
           × form.strength
           × Π modifier.magnitude_multiplier
           × mastery bonus (if any)
           × corruption bonus (Hollow Effects only, Marked or worse)
```

**Duration** (for `lasting` Effects with a separate duration from their magnitude)

```
duration = effect.duration × Duration modifier (×2) × mastery bonus
```

Shipped Effects whose magnitude *is* their duration (Light 120 s, Ward 30 s, Glide 20 s) keep that rule: Power lengthens them, Duration doubles them, and both together multiply (Light with Power and Duration lasts 120 × 1.75 × 2 = 420 s).

**Corruption** (unchanged): the sum of all glyphs' `corruption`, plus Invert's +1%, plus strain and overdraw.

### Worked examples

| Spell | Cost | Result |
| --- | --- | --- |
| Self · Light | 2 + 8 = **10** | Light follows you, 120 s (**Shipped**) |
| Touch · Heal | 1 + 18 = **19** | 4 health over 5 s to the ally you touch |
| Ring · Heal | 8 + 18 = **26** | 2.8 health over 5 s to you and each ally within 4 |
| Touch · Grow · Radius | (1 + 12) × 1.5 = **19.5** | Growth on every crop and sapling within 3.5 blocks of the touched block |
| Self · Sense · Range | (2 + 6) × 1.3 = **10.4** | "Pathfinder": pulses ruins, crystals and nodes within 96 blocks |
| Self · Push · Power | (2 + 10) × 1.6 = **19.2** in a field, 28.8 outside | "Skystep": a 10-block controlled leap |
| Projectile · Shadow · Split | (6 + 14) × 1.6 = **32** | Three bolts of 3 damage, +2% corruption |
| Beam · Drain | (3 + 20) × 0.3 = **6.9 per pulse** | 1.4 damage and heal per half second, up to 4 s (55 Vril, 11.2 damage) |
| Rune · Ward | 5 + 22 = **27** | When triggered, everyone friendly within 3 of the rune is warded for 37.5 s |
| Projectile · Light · Leyline at a node | 14 × 0.4 = **5.6** | A fixed light where the bolt lands, strength ×1.25 |
| Touch · Heal · Invert | (1 + 18) × 1.2 = **22.8** | Wither: 4 damage over 5 s, +1% corruption |

## Targets, allies and friendly fire

**Ally** keeps the shipped Ward definition: you, other players/npcs not on an opposing faction/scoreboard team, and your own tamed animals and summons (Steed, wisp).

| Effect tag | Self | Touch, Projectile, Beam | Ring, Rune |
| --- | --- | --- | --- |
| `beneficial` | You | Whatever it hits (heals enemies too, if aimed at them) | You and allies only |
| `harmful` | Not allowed | Whatever it hits; players only if PvP is on | Enemies only; never you or allies |
| `utility` | You | Whatever it hits | Everything in range except you |

Bosses ignore crowd control (Fear, Push beyond half strength, Hollow Step pulls). Shrine NPCs (Ilsa and other Vael) can't be targeted by `harmful` Effects.

## Lasting effects and stacking

- A lasting effect shows in the inventory with its time left, like a potion (**Shipped** for Lantern Glow, Mending and Ward).
- Recasting the same Effect on the same target **refreshes** it: the stronger magnitude and the longer remaining time win. It never stacks with itself.
- Different Effects stack (Ward and Bless together; Heal and Restore together).
- Mastery, Power and Duration change the instance that is applied; refreshing with a weaker cast never shortens a stronger one.

## Channelled spells

Beam spells, Truesight and Hover are channelled or sustained:

- **Beam:** hold the use key. A pulse fires every 10 ticks, up to 8 pulses (4 s). Each pulse pays its cost; if you can't pay, the beam stops (beams never overdraw). You move at 40% speed while channelling. The Effect's cooldown starts when the channel ends.
- **Sustained Effects** (Hover, Truesight, Steed) take an upfront cost and then **upkeep** per second (Steed: 0.4/s, **Shipped**). They end when you run dry, recast, take a big hit (Hover only: any damage over 4) or leave.

## Paying for a spell

The shipped order stays:

1. You pay from Vril.
2. If short, the rest becomes corruption at 0.4% per missing Vril (**Shipped**).
3. If corruption can't take it, the rest is health at 0.2 per missing Vril (**Shipped**). This can kill you.

Two rules change once corruption can go past 50% (phase 6):

- The cap rises from just under 50% to **100%**. Overdraw corruption can now push you into Marked and Hollowing; see [Corruption](Corruption.md).
- **Strain** stays at +1% for any cast that leaves you below 10% Vril.

Channelled pulses and upkeep never overdraw: they stop instead.

## Cooldowns

- Only the Effect cools down; Forms and Modifiers don't (**Shipped**).
- Minimum cooldown 0.5 s (**Shipped**).
- The **Focus** modifier shortens the cooldown to ×0.75.
- Mastery perks may shorten specific cooldowns.
- Cooldowns are tracked per Effect, so quick-casting two different saved spells back to back works (**Shipped**).

## Faction standing and cost

From [IDEAS](../planning/IDEAS.md): spell costs rise or fall with faction reputation. Each Path answers to one faction:

| Path | Faction |
| --- | --- |
| Keeper | Keepers (Elder Ilsa, the Sanctum) |
| Hollow | Hollowed (the Penitent, the Warrens) |
| Seeker | Seekers (Brann, the floating libraries) |
| Wayfarer | Wayfarers (Tolo, the Spiritworld trader) |

The Wayfarers are new as a reputation track. They follow the Spiritworld trader idea: buying from the trader or finishing his fetch quests raises it; refusing or failing his quests, or harming him or his animal, lowers it. Following the Hollow Path lowers Wayfarer standing over time (−1 per Hollow cast, to a floor of Distrusted while the Hollow Path is active).

| Standing | Reputation | Cost of that Path's Effects |
| --- | --- | --- |
| Revered | 75 to 100 | ×0.85 |
| Trusted | 25 to 74 | ×0.92 |
| Neutral | −24 to 24 | ×1.0 |
| Distrusted | −74 to −25 | ×1.1 |
| Hostile | −100 to −75 | ×1.25 |

Only the Effect's Path counts. Forms, Modifiers and Pathless Effects (Edge) are never affected. The glyph wheel shows the adjusted cost.

## Endings and magic

From [design document §13](../general/Agartha%20Design%20Document.md#13-endings). Each ending profile (`ending_profiles` registry) multiplies these values permanently once chosen:

| | Mend | Wake | Release |
| --- | --- | --- | --- |
| Regeneration | ×1.0; leylines +25% near lit shrines | ×1.5 | ×0.75 |
| Leyline modifier and Power discount | Unchanged | Field +0.25 everywhere on a leyline | Leylines optional: field halved |
| Corruption gained | ×1.0 | ×1.25 | ×0.5 |
| Meditation | Clears one stage | Unchanged | Unchanged |
| Glyphs removed | Hollow tier 4 can no longer be learned | Rekindling obsolete (shrines don't exhaust) | Void Collapse locked |
| Mounts | Unchanged | Unchanged | No Vril upkeep, 25% slower |

## Server rules

Unchanged from the prototype and binding on every new glyph:

- The client sends only glyph IDs, slot numbers or actions. The server re-checks grammar, knowledge, tier, active Paths, field, cooldown, cost, reach and line of sight.
- Every area Effect has a per-tick block cap (Grow: 16 blocks a tick; Truesight: scans spread over 10 ticks).
- No Effect destroys or places blocks permanently, except Grow (crop and sapling growth) and Light (the light block). Blast and Void Collapse never break blocks.
- No runtime fluid changes in Agartha (design §13): Rain fills cauldrons only.
