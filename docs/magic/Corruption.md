# Corruption

Corruption ("Hollowing") is the price of pushing Vril too hard. It runs from 0% to 100% in four stages. The prototype builds stage one and caps corruption just under 50% (**Shipped**). This document defines all four stages for phase 6, when the cap rises to 100%.

The design rule: corruption **raises pressure and changes how the world treats you** before it does damage. It is a risk the Hollow Path chooses on purpose and other Paths stumble into, never a hidden fail state.

## Contents

1. [Stages](#stages)
2. [Sources](#sources)
3. [Cures](#cures)
4. [The Hollow Path and corruption](#the-hollow-path-and-corruption)
5. [The corruption field](#the-corruption-field)
6. [Presentation](#presentation)
7. [Balance values](#balance-values)

## Stages

| Stage | From | What changes | Status |
| --- | --- | --- | --- |
| Clean | 0% | – | Shipped |
| **Touched** | 25% | A dim purple veil breathing at the screen edges, whispers every 30–90 s. **New:** pale eyes on your player model, and Hollow casts cost ×0.9 | Shipped (pale eyes and the discount planned) |
| **Marked** | 50% | See below | Planned |
| **Hollowing** | 75% | See below | Planned |
| **Hollowed** | 100% | A vision event, then temporary loss of Vril | Planned |

### Marked (50%)

- **Vision:** the edges of the screen dim (a darker vignette than Touched) and colours desaturate by 15%.
- **Hollow Effects** are ×1.15 stronger for you, and Hollow casts cost ×0.8.
- **Keeper Effects** cost you 10% more.
- **Spirits** (spirit deer, wisps) won't come within 8 blocks; a fed spirit deer still leads, at a distance.
- **Corrupted mobs** spawn more often near you (see [Corrupted Mobs](../mobs/Corrupted%20Mobs.md#spawn-scaling)).
- **Meditation** only soothes: −5%, and never below 50%.

### Hollowing (75%)

Everything from Marked, and:

- **Vision:** heavier vignette, 30% desaturation, whispers every 15–40 s and the occasional false footstep behind you.
- **Hollow Effects** are ×1.3 stronger, and Hollow casts cost ×0.65.
- **Keeper Effects** cost 25% more, and healing **on yourself** heals 50%.
- **The Satchel** won't open (**Shipped** rule, now reachable).
- **Keepers distrust you:** Keeper standing can't rise above Distrusted; Ilsa speaks to you but won't teach or trade.
- **Spirit deer** flee you; wisps go dark.
- **Corrupted mobs** can form packs near you.
- **Hollowed** ignore you until you come within 6 blocks.

### Hollowed (100%)

Reaching 100% triggers the **Hollowed vision**, a short (about 20 s) story vision of the Hollowed feeding the Sun, which plays once per world and is skippable after the first time. Then:

- **Your Vril burns out:** Vril drops to 0 and doesn't regenerate for 10 minutes. You can't cast or start rituals, even by overdrawing.
- **Corruption drops to 90%**, so the event can't chain.
- **Hollowed** are neutral to you for the 10 minutes.
- **Your next death** in this state leaves a hostile **Hollowed echo** of you at the spot (it carries nothing; killing it is a Keeper-standing reward).
- **Curing it** needs the major cleansing quest (below) before Cleansing works again.

## Sources

| Source | Corruption | Status |
| --- | --- | --- |
| Shadow cast | +2% | Shipped |
| Drain cast | +3.5% | Shipped |
| Devour | +1% (crystal), +2% (root) | Planned |
| Fear cast | +2% | Planned |
| Silence cast (relic) | +2% | Planned |
| Thrall cast | +4% | Planned |
| Feeding a Hollow Altar | +5% | Planned |
| Blast cast | +5% | Planned |
| Hollow Step | +2% | Planned |
| Void Collapse | +15% | Planned |
| Any inverted cast (Invert modifier) | +1% | Planned |
| Beams | Their Effect's corruption ×0.3 per pulse | Planned |
| Any cast that leaves you below 10% Vril (strain) | +1% | Shipped |
| Casting short of Vril | +0.4% per missing Vril (0.3% at Hollow tier 3) | Shipped |
| Standing in Dead Vael Roots | +1% every 2 s per root, each root crumbles after 8 | Shipped |
| Hollowbone Shard | +10% | Shipped |
| Standing in a corruption pocket | +1% every 5 s | Planned |
| Hollowed hits (melee) | +0.5% per hit taken | Planned |
| Taint (inverted Cleanse) from another player | +2% | Planned |

Ending multipliers apply to every gain: Wake ×1.25, Release ×0.5.

## Cures

| Cure | Removes | Works at | Status |
| --- | --- | --- | --- |
| **Meditation** at a lit Wayshrine | −25%; at Marked or worse only −5% and never below 50% | Any stage | Shipped (the Marked limit is planned) |
| **Mist tea** (brew) | −1% every 30 s for 5 minutes (−10% in all) | Below 75% | Planned |
| **Cleanse** cast by another player | −8% (Ring 5.6%) | Any stage | Planned |
| **Cleanse** on yourself | −4% (6% at Mastery I) | Any stage | Planned |
| **Cleansing ritual** | −25%, down to 0 | Below 75%; at 75% or more after *The Unbinding*; at 100% after the major quest | Planned |
| **Communion** at a fed Hollow Altar | Removes nothing, but **Hollow Calm** halves corruption from Hollow casts for 10 minutes | Any stage | Planned |
| **Mend ending** | Meditation clears a whole stage at any level | After the ending | Planned (design §13) |

### *The Unbinding*

Elder Ilsa's quest for a player who reaches Hollowing. It opens when you first talk to her at 75% or more. She sends you to recover a lost verse fragment from a Keeper Library or a Sunken Sanctuary and to light two Wayshrines you have never kindled before. Completing it unlocks the Cleansing ritual at any stage, grants 1 Insight and puts Keeper standing back to at least Neutral.

### The major cleansing quest

For a player who has been Hollowed. Its shape is set here, its content belongs with the quest design: a pilgrimage to the Sanctum carrying a **Sunshard**, a Cleansing at the Sanctum's own shrine with Ilsa singing (the chant is mandatory here, and can be retried), and a choice to keep a **Hollow scar** (Hollow Effects stay ×1.15 stronger and cost ×0.9 for good, corruption never below 10%) or let it go. Completing it allows Cleansing again.

## The Hollow Path and corruption

The Hollow Path doesn't stop corruption; it makes corruption pay. The deeper you are, the stronger **and cheaper** Hollow magic gets:

| Stage | Hollow cast cost | Hollow strength | With The Embrace (Hollow tier 4) |
| --- | --- | --- | --- |
| Clean | ×1.0 | ×1.0 | – |
| Touched | ×0.9 | ×1.0 | Cost ×0.8 |
| Marked | ×0.8 | ×1.15 | Cost ×0.65, strength ×1.3 |
| Hollowing | ×0.65 | ×1.3 | Cost ×0.5, strength ×1.6 |
| Hollowed | – | – | You can't cast during the burn-out |

**The discount** multiplies the whole cost of any spell whose Effect is a Hollow Effect (Shadow, Devour, Drain, Fear, Silence, Blast, Hollow Step, Thrall, Void Collapse), Form and Modifiers included, and every Beam pulse. It applies after faction standing and the field, and before overdraw: a cheaper spell also means less overdraw. It counts for anyone who casts a Hollow Effect, not only Hollow-Path specialists, but only Hollow Effects; an inverted Keeper spell gets no discount. The Embrace takes the discount one stage further, as in the last column.

Examples, in a field, Neutral standing:

| Spell | Clean | Touched | Marked | Hollowing |
| --- | --- | --- | --- | --- |
| Projectile · Shadow | 20 | 18 | 16 | 13 |
| Projectile · Shadow · Power | 32 | 28.8 | 25.6 | 20.8 |
| Projectile · Blast · Power | 73.6 | 66.2 | 58.9 | 47.8 |
| Projectile · Void Collapse | 96 | 86.4 | 76.8 | 62.4 |

This is the Hollow spiral on purpose: every cast corrupts, corruption makes the next cast cheaper, so casting more gets easier the closer you are to burning out. The pull toward 100% is the cost.

The Hollow loop is: cast hard, sit at Marked or Hollowing for the cheap, strong casts, and manage the edge with meditation, mist tea and Sunflare (inverted Shadow, which replaces Shadow's +2% with Invert's +1%). A Hollow player who reaches 100% loses ten minutes of magic, so the danger is real but bounded.

Hollow players also don't get attunement from corrupted kills; they get 5 Vril (tier 1 Hunger passive).

## The corruption field

A second field, the opposite of the Vril field: a strength from 0 to 1 that marks places soaked in Hollowing.

| Source | Strength | Radius | Lasts |
| --- | --- | --- | --- |
| Hollowed Warren | 1.0 | The structure, plus 32 | Permanent |
| Understory biome | 0.3 | – | Permanent |
| Ominous Woods, Sadistic Swamp | 0.2 | – | Permanent |
| Dead Vael Roots | 0.4 | 3 per root | Until the roots crumble |
| Void Collapse scar | 0.8 | 5 | 5 minutes |
| A fed Hollow Altar | 0.4 | 24 | While fed |
| A Wayshrine extinguished by a Hollow raid | 0.6 | 24 | Until rekindled |
| Eclipse of Vril, at nodes | 0.5 | 48 | During the eclipse |

Effects:

- **0.3 or more:** Power loses its field discount (×2.4) even on a leyline, and the Leyline modifier is refused. Vril crystals don't regenerate (for the Wake ending's crystal regrowth).
- **0.5 or more:** a **corruption pocket**: +1% corruption every 5 s for anyone inside (Cleanse Mastery II grants immunity for 10 s), and corrupted mobs spawn ([Corrupted Mobs](../mobs/Corrupted%20Mobs.md)).
- A lit Wayshrine's pocket (Vril field 0.6) suppresses the corruption field within 24 blocks, except during an eclipse. Keeping shrines lit is how the Keepers hold the Hollowing back, which gives the Hollow raid its stakes.

## Presentation

| Element | Touched | Marked | Hollowing | Hollowed |
| --- | --- | --- | --- | --- |
| Screen veil | Dim purple, breathing (**Shipped**) | Darker, edges dim | Heavy, slow pulse | Black-violet, during the vision |
| Desaturation | – | 15% | 30% | 50%, during burn-out |
| Whispers | 30–90 s (**Shipped**) | 20–60 s | 15–40 s, false footsteps | Silence, then the vision |
| Player model | Pale eyes | Violet cracks at the hands | Cracks up the arms, drifting motes | Motes, dim Vril meter |
| Meter | Purple segment (**Shipped**) | Darker, with stage tick | Pulsing | Cracked, during burn-out |

Every visual and sound effect respects the client config `corruption_effects` (**Shipped**: off hides the veil and whispers but keeps the meter) and the vanilla Screen Effects slider.

## Balance values

New constants for `VrilBalance`:

| Constant | Value |
| --- | --- |
| `CORRUPTION_CAP` | 1.0 (from 0.499) |
| `MARKED`, `HOLLOWING`, `HOLLOWED` | 0.5, 0.75, 1.0 |
| `MARKED_MEDITATION_CLEANSE`, `MARKED_MEDITATION_FLOOR` | 0.05, 0.5 |
| `HOLLOW_STAGE_BONUS` | 1.15 at Marked, 1.3 at Hollowing |
| `HOLLOW_STAGE_COST` | 0.9 at Touched, 0.8 at Marked, 0.65 at Hollowing (The Embrace: 0.8, 0.65, 0.5) |
| `KEEPER_STAGE_COST` | 1.1 at Marked, 1.25 at Hollowing |
| `HOLLOWING_SELF_HEAL` | 0.5 |
| `BURNOUT_TICKS` | 12,000 (10 minutes) |
| `BURNOUT_RESET` | 0.9 |
| `POCKET_CORRUPTION`, `POCKET_INTERVAL` | 0.01, 100 ticks |
| `HOLLOWED_HIT_CORRUPTION` | 0.005 |
