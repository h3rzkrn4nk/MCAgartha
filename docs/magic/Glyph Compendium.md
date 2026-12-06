# Glyph Compendium

Every glyph in the full Vril system: what it does with each Form, what it costs, where it is learned and how it can be mastered. The formulas these numbers plug into are in [Core Mechanics](Core%20Mechanics.md). Mastery ranks and Insight are explained in [Paths and Progression](Paths%20and%20Progression.md#glyph-mastery).

**Status:** *Shipped* means it is in `1.0.0.1-alpha-d` with the numbers shown. *Changed* means it is shipped, but this document widens it (usually more Forms). *Planned* means new.

## Contents

1. [Overview](#overview)
2. [Forms](#forms)
3. [Keeper Effects](#keeper-effects)
4. [Hollow Effects](#hollow-effects)
5. [Wayfarer Effects](#wayfarer-effects)
6. [Seeker Effects](#seeker-effects)
7. [Pathless Effects](#pathless-effects)
8. [Modifiers](#modifiers)
9. [Relic glyphs](#relic-glyphs)
10. [Form and Effect binding](#form-and-effect-binding)
11. [Sample spells by Path](#sample-spells-by-path)
12. [Icons](#icons)
13. [Release targets](#release-targets)

## Overview

61 glyphs: 7 Forms, 42 Effects and 12 Modifiers. **49** are taught by shrines, NPCs, quests, faction choices and the leylines; **12 are relics**, found only as loot (see [Relic glyphs](#relic-glyphs)).

**Releases.** **1.0**, the first release, ships **55**: all 49 core glyphs and 6 relics. **2.0** adds the last 6 relics, for all 61. The Release column says which; see [Release targets](#release-targets).

**Where glyphs are learned.** Each faction has its own shrine, and a shrine teaches only its own faction's glyphs plus the core Forms and Power (see [Shrines](Shrines.md#what-each-shrine-teaches)):

| Source | Meaning |
| --- | --- |
| **Any shrine** | A lesson at any lit shrine (10 attunement, the shrine sleeps) |
| **Wayshrine**, **Hollow Altar**, **Waystone**, **Star Lens** | A lesson at that kind of shrine only |
| A place, NPC or quest | A fixed Glyph Scroll from there; never offered by a shrine |
| **Relic** | A Relic Tablet found as loot; never offered by a shrine, NPC or quest |

| Glyph | Kind | Path, tier | Cost | Learned | Status | Release |
| --- | --- | --- | --- | --- | --- | --- |
| [Self](#self) | Form | – | 2 | Any shrine | Shipped | **1.0** |
| [Touch](#touch) | Form | – | 1 | Any shrine | Planned | **1.0** |
| [Projectile](#projectile) | Form | – | 6 | Any shrine | Shipped | **1.0** |
| [Ring](#ring) | Form | – | 8 | Any shrine | Planned | **1.0** |
| [Beam](#beam) | Form | – | 3 per pulse ×0.3 | Hollow Altar, after any Path reaches tier 2 | Planned | **1.0** |
| [Rune](#rune) | Form | – | 5 | Keeper Library or Sunken Sanctuary scroll | Planned | **1.0** |
| [Cone](#cone) | Form | – | 7 | Relic | Planned | **1.0** |
| [Light](#light) | Effect | Keeper 1 | 8 | Wayshrine | Changed | **1.0** |
| [Heal](#heal) | Effect | Keeper 1 | 18 | Wayshrine | Changed | **1.0** |
| [Ward](#ward) | Effect | Keeper 2 | 22 | Wayshrine | Changed | **1.0** |
| [Restore](#restore) | Effect | Keeper 2 | 24 | Wayshrine | Planned | **1.0** |
| [Grow](#grow) | Effect | Keeper 2 | 12 | Wayshrine | Planned | **1.0** |
| [Barrier](#barrier) | Effect | Keeper 2 | 20 | Wayshrine | Planned | **1.0** |
| [Cleanse](#cleanse) | Effect | Keeper 3 | 26 | Quest: *Carry the Song* | Planned | **1.0** |
| [Bless](#bless) | Effect | Keeper 3 | 34 | Sun Temple balcony | Planned | **1.0** |
| [Last Light](#last-light) | Effect | Keeper 3 | 40 | Relic | Planned | 2.0 |
| [Dawn](#dawn) | Effect | Keeper 4 | 90 | Keeper faction choice after the Guardian | Planned | **1.0** |
| [Shadow](#shadow) | Effect | Hollow 1 | 14 | Hollow Altar | Changed | **1.0** |
| [Devour](#devour) | Effect | Hollow 1 | 4 | Hollow Altar | Planned | **1.0** |
| [Drain](#drain) | Effect | Hollow 2 | 20 | Hollow Altar | Changed | **1.0** |
| [Fear](#fear) | Effect | Hollow 2 | 18 | Hollow Altar | Planned | **1.0** |
| [Silence](#silence) | Effect | Hollow 2 | 18 | Relic | Planned | 2.0 |
| [Blast](#blast) | Effect | Hollow 3 | 40 | Hollowed Warren vault | Planned | **1.0** |
| [Hollow Step](#hollow-step) | Effect | Hollow 3 | 16 | Hollowed Penitent (Trusted) | Planned | **1.0** |
| [Thrall](#thrall) | Effect | Hollow 3 | 30 | Hollow Altar | Planned | **1.0** |
| [Void Collapse](#void-collapse) | Effect | Hollow 4 | 90 | Hollow faction choice after the Guardian | Planned | **1.0** |
| [Dash](#dash) | Effect | Wayfarer 1 | 8 | Waystone | Shipped | **1.0** |
| [Glide](#glide) | Effect | Wayfarer 1 | 10 | Waystone | Shipped | **1.0** |
| [Satchel](#satchel) | Effect | Wayfarer 1 | 6 | Waystone | Shipped | **1.0** |
| [Stride](#stride) | Effect | Wayfarer 1 | 8 | Waystone | Planned | **1.0** |
| [Steed](#steed) | Effect | Wayfarer 2 | 20 + 0.4/s | Waystone | Shipped | **1.0** |
| [Push](#push) | Effect | Wayfarer 2 | 10 | Waystone | Planned | **1.0** |
| [Waterstride](#waterstride) | Effect | Wayfarer 2 | 10 | Relic | Planned | 2.0 |
| [Hover](#hover) | Effect | Wayfarer 3 | 14 + 1/s | Tolo the Wayfarer | Planned | **1.0** |
| [Recall](#recall) | Effect | Wayfarer 3 | 5, then 20 | Waystone | Planned | **1.0** |
| [Rift](#rift) | Effect | Wayfarer 4 | 60 | Wayfarer faction choice after the Guardian | Planned | **1.0** |
| [Sense](#sense) | Effect | Seeker 1 | 6 | Star Lens | Planned | **1.0** |
| [Mark](#mark) | Effect | Seeker 1 | 5 | Star Lens | Planned | **1.0** |
| [Remembrance](#remembrance) | Effect | Seeker 1 | 10 | Relic | Planned | **1.0** |
| [Reveal](#reveal) | Effect | Seeker 2 | 16 | Star Lens | Planned | **1.0** |
| [Far Eye](#far-eye) | Effect | Seeker 2 | 18 | Star Lens | Planned | **1.0** |
| [Gate](#gate) | Effect | Seeker 3 | 50 to 120 | Brann, or a Keeper Library vault | Planned | **1.0** |
| [Dispel](#dispel) | Effect | Seeker 3 | 22 | Star Lens | Planned | **1.0** |
| [Truesight](#truesight) | Effect | Seeker 4 | 30 + 1/s | Seeker faction choice after the Guardian | Planned | **1.0** |
| [Edge](#edge) | Effect | Pathless, any Path at tier 2 | 12 | Hollow Altar | Planned | **1.0** |
| [Frost](#frost) | Effect | Pathless | 12 | Relic | Planned | **1.0** |
| [Ember](#ember) | Effect | Pathless | 14 | Relic | Planned | **1.0** |
| [Tidebreath](#tidebreath) | Effect | Pathless | 10 | Relic | Planned | **1.0** |
| [Slumber](#slumber) | Effect | Pathless | 16 | Relic | Planned | 2.0 |
| [Power](#power) | Modifier | – | ×1.6 (×2.4 off-field) | Any shrine | Shipped | **1.0** |
| [Focus](#focus) | Modifier | – | ×0.75 | Waystone | Planned | **1.0** |
| [Duration](#duration) | Modifier | – | ×1.4 | Wayshrine | Planned | **1.0** |
| [Radius](#radius) | Modifier | – | ×1.5 | Wayshrine | Planned | **1.0** |
| [Range](#range) | Modifier | – | ×1.3 | Star Lens | Planned | **1.0** |
| [Linger](#linger) | Modifier | – | ×1.7 | Keeper Library scroll | Planned | **1.0** |
| [Split](#split) | Modifier | – | ×1.6 | Sunken Sanctuary scroll | Planned | **1.0** |
| [Invert](#invert) | Modifier | – | ×1.2, +1% corruption | Hollowed Penitent, or 3 Glyph Fragments | Planned | **1.0** |
| [Leyline](#leyline) | Modifier | – | × (1 − 0.6 × field) | Visiting your third leyline node (first, for Seekers) | Planned | **1.0** |
| [Echo](#echo) | Modifier | – | ×1.5 | Relic | Planned | **1.0** |
| [Delay](#delay) | Modifier | – | ×0.8 | Relic | Planned | 2.0 |
| [Quicken](#quicken) | Modifier | – | ×1.5 | Relic | Planned | 2.0 |

The shipped Wayshrine teaches every Path today; the Wayshrine, Hollow Altar, Waystone and Star Lens split above is the phase 6 target ([Shrines: moving from the prototype](Shrines.md#moving-from-the-prototype)).

### How to read an entry

| Field | Meaning |
| --- | --- |
| **Cost** | Vril added to the spell's base cost |
| **Magnitude** | The base strength (damage, health, seconds, blocks), before Form and Modifiers |
| **Cooldown** | Applies to this Effect only |
| **Corruption** | Added per cast (per pulse for Beams, at ×0.3) |
| **Forms** | The Forms it binds with |
| **Tags** | See [glyph tags](Core%20Mechanics.md#glyph-tags) |
| **Mastery** | Three ranks bought with Insight: I (1 Insight), II (2, Path tier 2), III (3, Path tier 3) |

---

## Forms

### Self

*Shipped.* The spell targets you.

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 2 | You | ×1.0 | See the [binding table](#form-and-effect-binding) |

Self Ward also covers allies within 4 blocks (shipped). Self Fear, Sense and Reveal are areas around you.

**Mastery.** I: Self costs 1. II: lasting Effects you cast on yourself last 15% longer. III: once every 60 s, a Self cast that would strain you does not.

### Touch

*Planned.* The spell lands on the entity or block under your crosshair, within reach. The cheapest Form, and the way to aim beneficial spells at one ally, or Grow, Mark, Reveal and Gate at a block.

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 1 | 4.5 blocks, needs line of sight | ×1.0 | See the [binding table](#form-and-effect-binding) |

A Touch cast with nothing in reach is refused before anything is spent ("Nothing within reach").

**Mastery.** I: reach 6. II: a beneficial Touch on an ally also gives you half its strength. III: strength ×1.15.

### Projectile

*Shipped.* A straight bolt with 30 ticks of flight; the Effect lands on the first entity or block it hits.

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 6 | About 30 blocks | ×1.0 | See the [binding table](#form-and-effect-binding) |

**Mastery.** I: 45 ticks of flight. II: harmful bolts pierce the first target and hit a second at 60%. III: bolts curve gently (up to 10°) toward a Marked target or the nearest enemy ahead.

### Ring

*Planned.* A pulse outward from you. It hits every target the Effect is allowed to hit (allies for beneficial Effects, enemies for harmful ones, everything but you for utility ones).

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 8 | Radius 4 around you | ×0.7 on each target | See the [binding table](#form-and-effect-binding) |

Beneficial Ring Effects include you. Harmful ones never do. The Radius modifier widens the ring.

**Mastery.** I: radius 5. II: strength ×0.8 on each target. III: a second, free pulse at 40% follows one second later.

### Beam

*Planned.* A channelled line. Hold the use key; it pulses every 10 ticks for up to 4 s (8 pulses), hitting the first entity on the line each time. See [Channelled spells](Core%20Mechanics.md#channelled-spells).

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 3, and the whole spell costs ×0.3 **per pulse** | 16 blocks | ×0.35 per pulse (×2.8 over a full channel) | See the [binding table](#form-and-effect-binding) |

You move at 40% speed while channelling. Pulses never overdraw: the beam stops when you can't pay. Beams can't be quick-cast (they need the key held).

**Mastery.** I: 24 blocks. II: a pulse every 8 ticks (10 pulses). III: channelling no longer slows you.

### Rune

*Planned.* Inscribes the spell as a glowing rune on the block face you look at. It triggers when a living thing the Effect may hit comes within 1.5 blocks, or by itself after 60 s, then acts as a Ring of radius 3 centred on the rune.

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 5 | Placed within 4.5 blocks | ×1.25 | See the [binding table](#form-and-effect-binding) |

You can have one rune at a time; placing another removes the first. Runes vanish if you leave the dimension or log out. A rune with a harmful Effect is visible to other players only within 4 blocks. Runes are the trap and defence Form: a Ward rune by a shrine during a Hollow raid, a Push rune as a launch pad, a Fear rune in a corridor.

**Mastery.** I: three runes at once. II: runes wait 180 s and are invisible to anyone but you and your allies. III: a triggered rune leaves a Linger zone at 25% for 3 s.

---

## Keeper Effects

The Keepers tend the Sun: light, healing, protection, growth and cleansing. No Keeper Effect corrupts.

### Light

*Changed* (more Forms; damage to Hollowed is new).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 8 | 120 s | 1 s | – | beneficial, lasting, block, invertible |

| Form | Does |
| --- | --- |
| Self | A light follows you for 120 s (*Lantern Glow*). Shipped |
| Touch | A fixed light on the block face you touch, for 120 s |
| Projectile | A fixed light where the bolt lands, for 120 s. Shipped. **New:** a bolt that hits a Hollowed, undead or corrupted mob deals 2 damage |
| Ring | Lantern Glow on you and each ally within 4, for 84 s |
| Rune | When triggered, a flash: hostile mobs within 3 lose their target for 3 s, and a fixed light stays for 150 s |

**Inverted: Gloom.** Darkness for 4 s on players and Blindness on mobs within the area (or the target), and nearby light from Light spells goes out.

**Mastery.** I: the light is one level brighter and follows twice as closely. II: Lantern Glow outlines invisible entities within 8 blocks. III: Light bolts deal 4 to Hollowed, undead and corrupted mobs and set them alight for 2 s.

### Heal

*Changed* (more Forms).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 18 | 4 health over 5 s (*Mending*) | 3 s | – | beneficial, lasting, invertible |

Heal binds with every Form; a healing rune triggers on the first ally who steps near it.

| Form | Does |
| --- | --- |
| Self | Mending on you. Shipped |
| Touch, Projectile | Mending on what it hits (shipped for Projectile). Heals enemies too, if you aim at them |
| Ring | 2.8 health over 5 s on you and each ally within 4 |
| Beam | 1.4 health per pulse to the ally on the line |
| Rune | 5 health over 5 s on allies within 3 |

**Inverted: Wither.** 4 damage over 5 s (undead are healed instead).

**Mastery.** I: Mending heals every second (4 over 4 s). II: when Mending ends, the target gains 2 absorption for 30 s. III: Heal also removes Poison and Wither.

### Ward

*Changed* (more Forms).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 22 | Damage taken ×0.75 for 30 s | 10 s | – | beneficial, lasting, invertible |

| Form | Does |
| --- | --- |
| Self | You and allies within 4 blocks. Shipped |
| Touch, Projectile | What it hits (shipped for Projectile) |
| Ring | You and allies within 4, for 21 s |
| Rune | Allies within 3 of the rune, for 37.5 s |

**Inverted: Bane.** The target takes ×1.25 damage for 15 s. Harmful, so it follows harmful targeting.

**Mastery.** I: damage taken ×0.7. II: the first projectile to hit a warded target is stopped completely (once per cast). III: anything that hits a warded target in melee is knocked back 2 blocks.

### Restore

*Planned* (from design §6, "the tier-2 answer to Heal's slow Mending").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 24 | 4 health at once | 6 s | – | beneficial, invertible |

| Form | Does |
| --- | --- |
| Self, Touch, Projectile | Instant heal on the target |
| Ring | 2.8 on you and each ally within 4 |
| Beam | 1.4 per pulse (Restore and Heal together make the Keeper's main beam choice: burst or efficient) |
| Rune | 5 on each ally within 3 |

**Inverted: Wound.** 4 damage at once that ignores armour.

**Mastery.** I: cooldown 5 s. II: healing beyond full health becomes absorption, up to 4. III: double healing on a target below 25% health.

### Grow

*Planned* (design §6 "Bloom"; Keeper tier 2 "quick growth").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 12 | 1 growth (one bone-meal application) per block | 2 s | – | utility, block, invertible |

Grows crops (including Deepwheat and Lanternfruit), saplings (including Spiritwood and laced saplings), grass into flowers, and ages baby animals by one minute per growth. It never grows Vril crystals (except at Mastery III) or blocks that bone meal can't grow. Up to 16 blocks are grown a tick.

| Form | Does |
| --- | --- |
| Touch | The touched block and the 8 around it on the same level |
| Projectile | The 3 × 3 where it lands |
| Ring | Every growable block within 4 has a 70% chance of one growth |
| Rune | Re-grows the 7 × 7 under it once a minute for 5 minutes (a planted rune for farms) |

Self doesn't bind. Grow doesn't stack with Vril rain: rain doubles natural growth, Grow forces it.

**Inverted: Blight.** Crops lose a stage, saplings wither to dead bushes, and mobs get Slowness II for 5 s. Blight on crops doesn't drop them.

**Mastery.** I: one more block of reach in every direction. II: harvesting a crop grown by Grow within 60 s sometimes (25%) drops an extra seed. III: Touch Grow on a Vril crystal restores one charge, once per crystal per in-game day.

### Cleanse

*Planned* (Keeper tier 3, "cleanse").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 26 | 8% corruption | 15 s | – | beneficial, invertible |

Removes harmful status effects (Poison, Wither, Darkness, Slowness, Weakness, Mining Fatigue and the Hollow effects) from the target and lowers a player's corruption by the magnitude. **On yourself it removes half** (4%): the Keepers teach that no one cleanses themselves alone.

Against Hollowed and corrupted mobs it is harmful: 8 damage. A corrupted mob brought below 30% health by Cleanse is **purified**: it turns back into its base mob, drops nothing, and you gain the corrupted-kill attunement reward and +2 Keeper reputation. Touch Cleanse on a Dead Vael Root dissolves it without corrupting you.

| Form | Does |
| --- | --- |
| Self | Cleanses you (4%) |
| Touch, Projectile, Beam | Cleanses or damages what it hits; Beam pulses 2.8% or 2.8 damage |
| Ring | Each ally within 4 (5.6%, 2.8% for you); each corrupted mob takes 5.6 |
| Rune | A cleansing circle that triggers on any player or corrupted mob |

**Inverted: Taint.** Adds 2% corruption to a player target and Weakness to mobs. Only castable with Hollowed standing Trusted or higher; otherwise Invert refuses.

**Mastery.** I: on yourself, 6% instead of 4%. II: cleansed players can't gain corruption from roots or the corruption field for 10 s. III: cooldown 10 s, and Ring Cleanse doesn't lose strength.

### Bless

*Planned* (Keeper tier 3, "group blessing").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 34 | 60 s | 60 s | – | beneficial, lasting, invertible |

**Blessing:** Regeneration I for the first 10 s, +0.5 Vril per second and Luck I for the whole duration.

| Form | Does |
| --- | --- |
| Self, Touch | Blessing on the target |
| Ring | Blessing on you and each ally within 4, for 42 s |
| Rune | Allies within 3, for 75 s |

**Inverted: Curse.** Weakness I and Mining Fatigue I for 30 s.

**Mastery.** I: blessed players' food doesn't drain for the duration. II: Blessing adds Resistance I for its first 5 s. III: 120 s.

### Barrier

*Planned* (Keeper tier 2, Wayshrine).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 20 | Absorbs 20 damage, for 10 s | 15 s | – | utility |

Raises a wall of light, 3 wide and 3 high. It is a temporary entity, never blocks. Mobs that aren't allies can't pass through it and projectiles stop against it; you and your allies walk through. It shatters when it has absorbed the magnitude in damage, or when its time ends. Bosses break it with one hit.

| Form | Does |
| --- | --- |
| Self | A ring of light panels at radius 3 around you, for 6 s |
| Touch, Projectile | A wall on the block you touch, or where the bolt lands, facing you |
| Ring | The ring around you, absorbing 14 |
| Rune | The wall rises across the rune when it triggers, absorbing 25 |

No inverse.

**Mastery.** I: 15 s. II: projectiles that hit the wall fly back toward whoever shot them. III: allies touching the wall regain 0.5 health a second.

### Dawn

*Planned* (Keeper tier 4). The Keeper's answer to Void Collapse: a small sunrise.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 90 | 30 damage to the Hollow, 12 healing to allies, over 3 s | 120 s | – | beneficial, area |

Two seconds after it lands (or the rune triggers, or you cast it on yourself), a sphere of sunlight of radius 6 burns for 3 s:

- you and allies inside heal the healing magnitude and lose their harmful status effects;
- Hollowed, undead and corrupted mobs inside take the damage magnitude; nothing else is harmed;
- the corruption field there is suppressed for 5 minutes.

**No block damage.** Self (centred on you), Projectile and Rune. Learned from the Keeper faction choice after the Guardian of the Threshold.

Keeper tier 4 also grants the **Rekindling** ritual, which brings an Exhausted Wayshrine back ([Rituals](Rituals.md#rekindling)).

**Mastery.** I: radius 7. II: corrupted mobs below 50% health are purified instead of burned (as Cleanse does). III: the sunrise leaves a shrine's pocket behind: Vril field 0.6 and +0.9 Vril/s within 12, for 5 minutes.

---

## Hollow Effects

The Hollowed believe the Sun asked for sacrifice. Their Effects are strong and every one of them corrupts. Hollow Effects grow stronger and cheaper as their caster's corruption rises: cost ×0.9 at Touched, ×0.8 at Marked and ×0.65 at Hollowing; strength ×1.15 at Marked and ×1.3 at Hollowing (see [Corruption](Corruption.md#the-hollow-path-and-corruption)).

### Shadow

*Changed* (more Forms than Projectile).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 14 | 6 magic damage | 1 s | +2% | harmful, invertible |

| Form | Does |
| --- | --- |
| Touch | 6 damage to what you touch |
| Projectile | 6 damage. Shipped |
| Ring | 4.2 damage to each enemy within 4 |
| Beam | 2.1 damage per pulse |
| Rune | 7.5 damage to each enemy within 3 |

**Inverted: Sunflare.** 6 damage only to Hollowed, undead and corrupted mobs; anything else is unharmed. Shadow's own 2% corruption is replaced by Invert's 1%: a Hollow caster's road back.

**Mastery.** I: Shadow gives players Darkness for 2 s and mobs Slowness I. II: 7 damage. III: a kill with Shadow returns 5 Vril.

### Devour

*Planned.* The Hollowed's answer to scarce Vril: take it from the world.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 4 | See below | 2 s | +1% (crystal), +2% (root) | harmful, block |

Touch only.

| Target | Result |
| --- | --- |
| A charged Vril crystal | Takes one charge at once: +25 Vril, +1% corruption. The crystal chimes and dims as when drawn on |
| A Dead Vael Root | Crumbles it: +5 Vril, +2% corruption |
| A Hollowed or corrupted mob | 3 damage, +10 Vril |
| Any other living mob | 2 damage, +4 Vril |
| A player (PvP on) | 2 damage, and up to 6 of their Vril becomes yours |
| A lit Wayshrine | Refused: "The flame will not feed you." |

**Mastery.** I: a crystal charge yields 30. II: Devour on a mob also heals you 2. III: Devour on a spent crystal yields 10 Vril and crumbles it away.

### Drain

*Changed* (Touch and Beam added).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 20 | 4 damage, heals you for what it dealt | 2 s | +3.5% | harmful, invertible |

| Form | Does |
| --- | --- |
| Touch | Drains what you touch |
| Projectile | Shipped |
| Beam | 1.4 per pulse, healing you the same |

Ring and Rune don't bind: Drain is personal.

**Inverted: Transfuse.** Gives up to 4 of your health to the target. Beneficial: it heals allies at your expense, and corrupts by Invert's 1% only.

**Mastery.** I: heals you for 125% of the damage. II: healing beyond full health becomes absorption, up to 4. III: also steals 5 Vril from the target (mobs give it freely).

### Fear

*Planned* (Hollow tier 2, "fear aura").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 18 | 6 s | 12 s | +2% | harmful, lasting, area, invertible |

Mobs flee from the centre for the magnitude. Players get Darkness for 3 s and Slowness I for the magnitude. Bosses are immune; Hollowed resist (half the time).

| Form | Does |
| --- | --- |
| Self | An aura of radius 5 around you |
| Projectile | Radius 3 where it lands |
| Ring | Radius 4, 4.2 s |
| Rune | Radius 3, 7.5 s |

**Inverted: Lure.** Mobs within the area walk toward the centre for the magnitude, without attacking until it ends.

**Mastery.** I: fleeing mobs take 20% more damage. II: radius +2. III: Hollowed no longer resist.

### Blast

*Planned* (Hollow tier 3, "raw blast").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 40 | 14 magic damage | 8 s | +5% | harmful |

An explosion of raw Vril with strong knockback. **It never breaks blocks.**

| Form | Does |
| --- | --- |
| Touch | 14 point-blank; you are knocked back too |
| Projectile | 14 at the centre, falling off to 7 at 2.5 blocks |
| Ring | 9.8 to each enemy within 4; the backlash costs you 2 health |
| Beam | 4.9 per pulse |
| Rune | 17.5 at the centre, a mine |

**Mastery.** I: no backlash from Ring or Touch. II: radius +1. III: +10% damage for each corruption stage you're in (on top of the Hollow stage bonus).

### Hollow Step

*Planned* (Hollow tier 3, "hollow step").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 16 | 12 blocks | 4 s | +2% | utility, self_only |

You step through shadow: a teleport up to 12 blocks the way you look, through up to 2 blocks of solid, to a spot with block light 7 or less. Toward a lit spot it is refused: "The light holds you back." It keeps your momentum and cancels fall damage.

**Mastery.** I: 16 blocks. II: you arrive invisible for 2 s. III: the spot you left takes a Shadow pulse (3 damage within 2).

### Thrall

*Planned* (Hollow tier 3, Hollow Altar).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 30 | 60 s | 90 s | +4% | harmful |

Touch or Projectile on a mob below 30% health (not a boss, not a player): it stops fighting you and fights for you for the magnitude, cracked with violet and trailing motes, then crumbles to ash and drops nothing. A target above 30% health takes 4 damage instead. One thrall at a time. Hollowed thralls last twice as long. A thrall counts as your ally (Ward, Ring heals and Ring harm all treat it so).

No inverse.

**Mastery.** I: 90 s. II: two thralls at a time. III: a thrall's hits deal 2 more magic damage.

### Void Collapse

*Planned* (Hollow tier 4).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 90 | 30 damage over 3 s | 120 s | +15% | harmful, area |

Two seconds after it lands (or the rune triggers), a sphere of radius 5 pulls everything in it toward the centre and deals the damage over 3 s. **No block damage.** It leaves a **Void scar**: your maximum Vril is 10 lower for 10 minutes, and the spot is a corruption pocket for 5 minutes (see [The corruption field](Corruption.md#the-corruption-field)).

Projectile and Rune only. Locked in the Release ending; can't be learned after the Mend ending.

**Mastery.** I: radius 6. II: the Void scar is halved (−5 for 5 minutes). III: +12% corruption instead of 15%.

---

## Wayfarer Effects

The Wayfarers travel: movement, mounts and the Satchel. They don't corrupt, and their Effects are almost all Self-only.

### Dash

*Shipped.*

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 8 | 1.3 blocks a tick (Power up to 2.2) | 1.5 s | – | utility, self_only, invertible |

Throws you the way you look, climbing at most 0.9 a tick. Works in the air.

**Inverted: Recoil.** Throws you backward, away from where you look.

**Mastery.** I: climbs up to 1.1. II: you knock aside mobs you dash through. III: two charges (dash twice before the cooldown).

### Glide

*Shipped.*

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 10 | 20 s (Power 35 s) | 5 s | – | utility, lasting, self_only |

Fall at most 0.12 blocks a tick, drift the way you look, no landing damage.

**Mastery.** I: fall at most 0.1. II: drift up to 0.7 blocks a tick. III: crouch to dive at three times the speed, and release to pull up.

### Satchel

*Shipped.* Opens the Wayfarer's Satchel.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 6 | 9 / 18 / 27 slots at tiers 1 / 2 / 3 | 0.5 s | – | utility, self_only |

Kept on death; holds what a bundle could; closed at Hollowing. Tier 3's 27 slots arrive with tier 3.

**Mastery.** I: costs 3. II: items you pick up go into the Satchel when your inventory is full. III: it opens even at 0 Vril.

### Stride

*Planned* (Wayfarer tier 1, Waystone).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 8 | 60 s | 10 s | – | beneficial, lasting, invertible |

Speed I, and you walk up single blocks without jumping, for the magnitude. The travelling party's spell.

| Form | Does |
| --- | --- |
| Self, Touch | The target |
| Ring | You and each ally within 4, for 42 s |
| Rune | Each ally who passes, for 75 s |

**Inverted: Hobble.** Slowness II for 10 s.

**Mastery.** I: Speed II for the first 10 s. II: sprinting uses no hunger while it lasts. III: 180 s.

### Steed

*Shipped* (stag). Cat and serpent forms are planned.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 20, then 0.4/s | Speed 0.4 | 5 s | – | utility, self_only |

Calls a Vril Steed under you (see the player guide). The **Binding** ritual chooses its form:

| Form | Movement | How to bind |
| --- | --- | --- |
| Stag | Fast on the ground, glides after jumps. Shipped | Default |
| Cat | Slower (0.35) but steps up 1.5 blocks and climbs vines | Binding with a Spirit Bloom at a lit shrine in the Verdant Canopy |
| Serpent | Swims at 0.4, slow on land, the rider breathes underwater | Binding with a pearl at a lit shrine by water |

**Mastery.** I: upkeep 0.3/s. II: speed +12%. III: the Steed grows with you, +1 heart per 50 attunement earned, and carries a second rider (an ally).

### Push

*Planned* (design §6 "Skystep"; Wayfarer tier 2).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 10 | 1.5 (launch strength) | 3 s | – | utility, invertible |

| Form | Does |
| --- | --- |
| Self | **Skystep:** a controlled leap, about 6 blocks up (10 with Power), with no fall damage from that leap |
| Touch, Projectile | Knocks the target back by the magnitude |
| Ring | Knocks everything but allies away from you |
| Beam | Pushes the target 0.5 a pulse (a held shove) |
| Rune | A launch pad: throws whoever steps on it (allies included) about 8 blocks up, and spares their landing |

**Inverted: Pull.** Draws the target toward you (Ring: toward the centre).

**Mastery.** I: Skystep +2 blocks. II: a mob pushed into a wall takes 2 damage. III: a Push rune lasts for 10 launches.

### Hover

*Planned* (Wayfarer tier 3, "hover").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 14, then 1/s | Up to 30 s | 10 s | – | utility, lasting, self_only |

You hold your height and move at walking speed. Jump rises and sneak sinks, 0.2 a tick. You can cast other spells while hovering. It ends when you recast it, run dry, reach 30 s or take more than 4 damage at once, and leaves you gliding down without fall damage. Mistwood fog and the Dreaming Deep hinder flight: upkeep doubles there.

Tier 3 also brings the Wayfarer's **double jump** passive; see [Paths](Paths%20and%20Progression.md#wayfarer).

**Mastery.** I: upkeep 0.75/s. II: up to 60 s. III: sprinting while hovering moves at sprint speed.

### Recall

*Planned* (Wayfarer tier 3, Waystone).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 5 to set the anchor, 20 to return | One anchor, for one in-game day | 600 s, from the return | – | utility, self_only |

The first cast sets an **anchor** where you stand: a faint glyph on the ground that only you can see. Casting again, within an in-game day and in the same dimension, starts a 3-second channel; stand still, and you return to the anchor. Damage breaks the channel and spends nothing. Crouch while casting to move the anchor instead of returning. The cooldown starts when you return.

**Mastery.** I: cooldown 300 s. II: choose any lit Waystone you have marked as the destination instead of the anchor. III: allies within 3 blocks come with you.

### Rift

*Planned* (Wayfarer tier 4, "leyline rift hop").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 60 | Up to the next node, at most 1,000 blocks | 60 s | – | utility, self_only |

Only on a leyline (field 0.5 or more). You dissolve into the line and race along it in the direction you look, to the next node, in about 3 seconds. You can't be hurt on the way, and arrive at the node's Vril well.

**Mastery.** I: costs 45. II: allies within 3 blocks come with you. III: release the use key to step out anywhere along the line.

---

## Seeker Effects

The Seekers hunt for knowledge: sensing, marking, revealing, gates and true sight. Seeker Effects don't corrupt, but the Seekers' **Invert** and **Leyline** lore makes them the Path most likely to brush against forbidden forms.

The Seeker Path is new in phase 6. It awakens at a lit shrine once you have found three leyline nodes.

### Sense

*Planned* (Seeker tier 1, "sense crystals"; design §6 "Pathfinder").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 6 | Radius 48 | 5 s | – | utility, area |

A pulse that shows, for 10 s:

- charged Vril crystals (glyph motes rising from them)
- the nearest leyline (a trail of sparks toward it) and any node in range
- Wayshrines, dormant and lit (a coloured pillar each)

Self and Ring both pulse around you (Ring at 70% radius). With Range, 96 blocks: "Pathfinder".

**Inverted: Veil.** For 10 s, mobs that haven't seen you don't notice you unless you attack or come within 3 blocks.

**Mastery.** I: also shows Vael structures (Wayshrine sites, outposts, settlements). II: also shows Glyph Fragments and scroll caches. III: radius ×1.5.

### Mark

*Planned.*

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 5 | 60 s | 1 s | – | utility, lasting, block, invertible |

| Target | Result |
| --- | --- |
| An entity | Glows (outline visible to you and your allies) for 60 s, including invisible ones. Your spells deal 10% more damage to it |
| A block | A waypoint: a thin beam of light only you and your allies see, from up to 256 blocks, for 10 minutes. At most 3 at a time; a fourth removes the oldest |

Touch, Projectile and Beam.

**Inverted: Obscure.** Removes Glowing and Mark from the target; on a mob that is hunting you, it loses track of you.

**Mastery.** I: waypoints last 60 minutes, up to 5. II: Marked targets take 20% more spell damage. III: your Projectiles always home on a Marked target in range.

### Reveal

*Planned* (Seeker tier 2, "scry chest or structure").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 16 | Radius 16 | 8 s | – | utility, area, block, invertible |

| Form | Does |
| --- | --- |
| Self | Containers, spawners, puzzle blocks (glyph locks, sequence plates) and traps within 16 glow for 15 s |
| Touch, on a container | Shows its contents, or "unopened: loot waits", without opening it |
| Touch, on a mob | Shows its health, armour and drops |
| Touch, on a Vael tablet or mural | Translates it (the full text, without the Archivist) |
| Projectile | Self's effect, radius 8 where it lands |

**Inverted: Conceal.** Invisibility for 10 s (Self or Touch on an ally).

**Mastery.** I: radius 24. II: also shows hidden structure entrances. III: Touch on any block of a structure names the structure and its unclaimed rewards.

### Far Eye

*Planned* (Seeker tier 2, Star Lens).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 18 | 15 s | 30 s | – | utility, lasting, self_only |

Pick one of your Mark waypoints, or a lit shrine you have woken, within 1,000 blocks. For the magnitude you see from it, as a slow free camera within 8 blocks of the point. Your body stays where it is and can't move; taking damage ends the vision. The server loads the view like a spectator at that point, at most 4 chunks around it.

**Mastery.** I: 25 s. II: you can follow a Marked entity instead, seeing from just above it. III: no distance limit within the dimension.

### Gate

*Planned* (Seeker tier 3, "portal between known shrines").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 50, +1 per 100 blocks of distance, at most 120 | 20 s | 300 s | – | utility, block |

Touch on a lit shrine of any kind that you have woken. The dialog lists the other lit shrines you have woken, in this dimension. Pick one: a gate opens beside both shrines for 20 s, and anyone can walk through either way. Both shrines must stay lit; if one goes dormant, the gate closes.

**Mastery.** I: the gate stays 40 s. II: at most 90 Vril. III: Stone Rings at leyline nodes you have found count as destinations, lit shrine or not.

### Dispel

*Planned* (Seeker tier 3, Star Lens).

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 22 | – | 8 s | – | utility |

Undoes magic. On what it hits, it:

- removes Agartha spell effects (Ward, Blessing, Edge, Stride, Fear, Bane, Hover and the rest);
- ends spell constructs: Runes, Linger zones, Barriers, Thralls and Steeds (the rider is set down gently);
- breaks channels (Beam, Recall, Far Eye), but never a ritual;
- strips Hollowed and corrupted mobs of their special abilities for 10 s (no current lash, no summons);
- removes one shield or buff from a boss; each boss's design names which.

It doesn't touch vanilla potion effects.

| Form | Does |
| --- | --- |
| Touch, Projectile, Beam | What it hits. A Beam pulse dispels one effect or construct |
| Ring | Every **hostile** spell effect and construct within 4. Your own and your allies' magic is spared |

No inverse.

**Mastery.** I: also removes vanilla harmful effects from allies and beneficial ones from enemies. II: each hostile effect or construct dispelled returns 5 Vril. III: Ring radius 6.

### Truesight

*Planned* (Seeker tier 4, "see through stone, true map").

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 30, then 1/s | Radius 24, up to 30 s | 60 s | – | utility, lasting, self_only |

You see ores, containers, entities and structure outlines through blocks within 24. When you cast it, every structure within 512 blocks is added to your journal map. The scan is spread over 10 ticks to stay cheap.

**Mastery.** I: radius 32. II: upkeep 0.5/s. III: allies within 8 share the sight.

---

## Pathless Effects

### Edge

*Planned.* The weapon amplifier asked for in [IDEAS](../planning/IDEAS.md). Magic damage and healing already have their amplifier: [Power](#power) (and Mastery). Edge is for swords, axes, bows and tridents.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 12 | +3 damage per melee hit, for 20 s | 15 s | – | beneficial, lasting |

Imbues the weapon held in the main hand: each melee hit deals the magnitude more; arrows and tridents it fires deal 30% more (scaled by the magnitude: with Power, +52%). It belongs to no Path, so faction standing never changes its cost, but it can only be learned once any Path has reached tier 2.

| Form | Does |
| --- | --- |
| Self | Your weapon |
| Touch | An ally's weapon |
| Ring | You and each ally within 4, at 70% |

**Mastery.** I: 30 s. II: each hit with an imbued weapon returns 1 Vril. III: the extra damage is magic and ignores armour.

---

## Modifiers

Modifiers have no Mastery. Their slots depend on the focus (2 with the Spiritwood Staff).

### Power

*Shipped.*

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.6 in a field of 0.3 or more, ×2.4 below | ×1.75 | Every Effect with a magnitude |

The magic amplifier: more damage, healing, duration or speed.

### Focus

*Planned.* The economy modifier.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×0.75 | ×0.75 | Every Effect |

Also shortens the cooldown to ×0.75 and halves the radius of area Forms. Cheap, quick, weaker casts: Focus Shadow is a 4.5-damage poke every 0.75 s for 15 Vril.

### Duration

*Planned* (design §6 "Lantern Glow = Self + Light + Duration").

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.4 | – (duration ×2) | `lasting` Effects only |

Doubles how long a lasting Effect lasts. For Heal, the same healing over twice the time; with Power, more healing over twice the time.

### Radius

*Planned* (design §6 "Bloom = Touch + Grow + Radius").

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.5 | – (radius ×1.75) | Ring and Rune, and `area` Effects with any Form |

Touch Grow with Radius grows a 7 × 7; Self Fear with Radius is an aura of 8.75.

### Range

*Planned* (design §6 "Pathfinder = Self + Sense + Range").

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.3 | – | Touch (reach 9), Projectile (twice as fast, 60 ticks), Beam (32 blocks), Sense (radius ×2), Mark (waypoints seen from 512) |

### Linger

*Planned.*

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.7 | – | Projectile, Ring and Rune, with any Effect that isn't Self-only |

Where the spell lands it leaves a zone of radius 3 for 6 s that applies the Effect again at 25% strength every second (about 1.5 times the total). A Linger Heal is a healing pool; a Linger Shadow a pool of dark; a Linger Push a field that keeps mobs out.

### Split

*Planned.*

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.6 | ×0.5 per bolt or target | Projectile and Beam |

Projectile: three bolts in a 20° fan. Beam: each pulse jumps to up to two more targets within 4 blocks of the first.

### Invert

*Planned.* A forbidden form: it turns an Effect into its opposite.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.2, and +1% corruption per cast | – | `invertible` Effects |

| Effect | Inverted | Effect | Inverted |
| --- | --- | --- | --- |
| Light | Gloom | Shadow | Sunflare |
| Heal | Wither | Drain | Transfuse |
| Restore | Wound | Fear | Lure |
| Ward | Bane | Dash | Recoil |
| Grow | Blight | Push | Pull |
| Cleanse | Taint (Hollowed Trusted only) | Sense | Veil |
| Bless | Curse | Mark | Obscure |
| Stride | Hobble | Reveal | Conceal |
| Frost | Thaw | Ember | Douse |

An inverted Effect's targeting follows its new nature: Wither is harmful, Transfuse beneficial. Satchel, Steed, Glide, Hover, Rift, Recall, Gate, Far Eye, Dispel, Truesight, Barrier, Dawn, Last Light, Devour, Blast, Hollow Step, Thrall, Silence, Void Collapse, Edge, Waterstride, Tidebreath, Slumber and Remembrance have no inverse.

The Keepers refuse to teach Invert. It comes from the Hollowed Penitent at Trusted standing, or from assembling three **Glyph Fragments** (see [Focuses and Items](Focuses%20and%20Items.md#glyph-fragments)). Keepers notice: each inverted cast within 64 blocks of a Keeper NPC costs 1 Keeper reputation.

### Leyline

*Planned.* Draws on the line instead of on you.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| × (1 − 0.6 × field) | ×1.25 at field 0.9 or more | Every Effect |

Refused below field 0.3 ("There is no line here to draw on"). On a leyline's centre (0.75) the spell costs 55%; at a node (1.0), 40%, with strength ×1.25. It stacks with Power, whose own discount also needs the field: Power and Leyline together at a node cost ×1.6 × 0.4 = ×0.64 for ×2.19 strength. This is the reason strong magic gathers at leylines, as the design asks.

Taught by the lines themselves: the first time you reach your **third** distinct leyline node, you learn it (`learned_from: leyline_node`, which the code already supports). Seekers learn it at their first node after awakening.

---

## Relic glyphs

Relics are glyphs that **no shrine, NPC or quest teaches**. They exist only as **Relic Tablets** in the world: in structure chests, as boss drops, from archaeology and in shrine-site caches. Reading a tablet teaches its glyph and uses it up. A relic of a Path's glyph can be read by anyone and stays sealed until that Path is active at the glyph's tier. Pathless relic Effects need any awakened Path. The item and its loot rules are in [Focuses and Items](Focuses%20and%20Items.md#relic-tablets).

| Relic | Kind | Path, tier | Cost | Found in | Release |
| --- | --- | --- | --- | --- | --- |
| [Cone](#cone) | Form | – | 7 | Sun Temple glyph vault (one per player); Keeper Library chests (5%) | **1.0** |
| [Echo](#echo) | Modifier | – | ×1.5 | *Echoes in Blue* reward; Azure Caverns singing-crystal geodes (8%) | **1.0** |
| [Delay](#delay) | Modifier | – | ×0.8 | Wrecked Explorer Ship captain's chests (15%) | 2.0 |
| [Quicken](#quicken) | Modifier | – | ×1.5 | Abandoned Vael Outposts (6%); the Spiritworld trader at Wayfarers Trusted | 2.0 |
| [Frost](#frost) | Effect | Pathless | 12 | Frostspire monasteries (20%), Auroral Den cairns (10%), Snowy Cliffs ice caves (8%) | **1.0** |
| [Ember](#ember) | Effect | Pathless | 14 | Ember Basin vent shrines (15%), Volcano rim ruins (10%) | **1.0** |
| [Tidebreath](#tidebreath) | Effect | Pathless | 10 | Sunken Sanctuaries (20%), Atlantis outer avenues (15%), Dreaming Ocean wrecks (8%) | **1.0** |
| [Slumber](#slumber) | Effect | Pathless | 16 | Dreaming Deep pearlcap caches (12%), Dreaming Ocean dream islets (12%) | 2.0 |
| [Last Light](#last-light) | Effect | Keeper 3 | 40 | The Sunwarden (one per player in the fight) | 2.0 |
| [Silence](#silence) | Effect | Hollow 2 | 18 | The Hollow King (one per player in the fight); Hollowed Warren vaults (20%) | 2.0 |
| [Waterstride](#waterstride) | Effect | Wayfarer 2 | 10 | Sunlit Shallows shrine-islands and Tropics Beach wrecks (12%); archaeology at coastal settlements | 2.0 |
| [Remembrance](#remembrance) | Effect | Seeker 1 | 10 | *The Lost Sounding* (guaranteed); archaeology at Abandoned Vael Settlements (10%) | **1.0** |

Six relics ship in 1.0 (Cone, Echo, Frost, Ember, Tidebreath, Remembrance); the other six (Delay, Quicken, Slumber, Last Light, Silence, Waterstride) come in 2.0. Percentages are per chest (or per suspicious block brushed), rolled per player. "One per player" means every player present gets their own tablet.

### Cone

*Planned relic.* A Form.

| Cost | Reach | Strength | Binds with |
| --- | --- | --- | --- |
| 7 | A 60° cone, 6 blocks ahead | ×0.8 on each target | Harmful and utility Effects that bind with Ring |

The Ring's forward-facing sibling: it never includes you or allies, so it binds with no beneficial Effect.

**Mastery.** I: 8 blocks. II: a 90° cone. III: strength ×0.9.

### Echo

*Planned relic.* A Modifier.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.5 | ×0.5 for the echo | Every Effect that isn't Self-only or channelled |

The spell repeats once, 1 s later, from the same origin, at half strength. The echo adds half the spell's corruption and no cooldown.

### Delay

*Planned relic.* A Modifier.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×0.8 | – | Every Effect except movement (Dash, Glide, Hover, Rift, Hollow Step, Recall) and channels |

The spell takes effect 3 s after the cast: a bolt sticks where it lands and goes off, a Touch spell waits on its target. Cheaper for patience; the setup spell for ambushes and for timing a Ward before a hit.

### Quicken

*Planned relic.* A Modifier.

| Cost multiplier | Strength multiplier | Applies to |
| --- | --- | --- |
| ×1.5 | – | Every Effect |

Halves the Effect's cooldown (never below 0.5 s). Stacks with Focus's ×0.75.

### Frost

*Planned relic.* Pathless.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 12 | 4 damage and Slowness II for 4 s | 2 s | – | harmful, invertible |

Freezing damage, with the vanilla freeze overlay on players. It never freezes water (no runtime fluid changes in Agartha). Cold-immune mobs (strays, snow golems) take nothing. The first combat Effect that doesn't corrupt and isn't tied to a Path.

| Form | Does |
| --- | --- |
| Touch, Projectile | The target |
| Ring, Cone | 2.8 (3.2 Cone) damage and the slow to each enemy |
| Beam | 1.4 a pulse; the slow deepens to Slowness III after 4 pulses |
| Rune | 5 damage to each enemy within 3 |

**Inverted: Thaw.** Removes freezing and Slowness and grants Fire Resistance for 30 s.

**Mastery.** I: Slowness III. II: a target hit by Frost three times within 10 s is frozen in place for 1.5 s. III: 5 damage.

### Ember

*Planned relic.* Pathless.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 14 | 3 damage and 4 s of fire | 2 s | – | harmful, invertible |

Sets the target alight. It **never** lights blocks. Fire-immune mobs take nothing. Binds like Frost.

**Inverted: Douse.** Puts out fire on the target and grants Fire Resistance for 10 s.

**Mastery.** I: 6 s of fire. II: +2 damage to a target already burning. III: Ember bolts burst on impact for 2 damage within 1.5 blocks (no block damage).

### Tidebreath

*Planned relic.* Pathless.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 10 | 120 s | 10 s | – | beneficial, lasting |

Water Breathing, faster swimming (as Dolphin's Grace) and clear sight underwater. The diver's spell for Sunken Sanctuaries, wrecks and Atlantis. Self, Touch, Ring and Rune.

**Mastery.** I: 300 s. II: you mine at full speed underwater. III: Ring Tidebreath loses no duration.

### Slumber

*Planned relic.* Pathless.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 16 | 8 s | 15 s | – | harmful, lasting |

The target mob falls asleep: it stops moving and attacking until the time ends or it is hurt. The hit that wakes it deals 50% more. Players instead get Slowness III and a blurred screen for 2 s. Bosses are immune; Hollowed sleep half as long. Touch, Projectile, Ring, Cone and Rune.

**Mastery.** I: 12 s. II: your first hit no longer wakes it (the second does). III: Ring, Cone and Rune reach 2 blocks farther.

### Last Light

*Planned relic.* Keeper tier 3.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 40 | 60 s | 300 s | – | beneficial, lasting |

For the magnitude, the next damage that would kill the target leaves it at 1 health instead, then heals 6 and grants Resistance V for 3 s, with a burst of sunlight, like a totem. Self and Touch. The Sunwarden carries it; every player in the fight receives a tablet.

**Mastery.** I: 120 s. II: it heals 10. III: when it triggers, Hollowed and corrupted mobs within 4 take 10.

### Silence

*Planned relic.* Hollow tier 2.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 18 | 6 s | 20 s | +2% | harmful |

Players can't cast or start rituals for the magnitude. Mobs lose their special abilities (Hollowed summons, the Drowned Hollowed's current lash, evoker fangs, witches' potions). Breaks a channel it hits. Touch, Projectile and Rune (radius 3). A Hollow Effect, so the corruption-stage discount applies.

**Mastery.** I: 9 s. II: silenced targets take 15% more damage from your Hollow Effects. III: a Silence rune reaches 4.

### Waterstride

*Planned relic.* Wayfarer tier 2.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 10 | 60 s | 10 s | – | beneficial, lasting |

Walk on water and powder snow as if they were solid; crouch to sink. Self, Touch and Ring.

**Mastery.** I: 180 s. II: +20% sprint speed on water. III: you can also cross lava for its first 5 s, without catching fire.

### Remembrance

*Planned relic.* Seeker tier 1.

| Cost | Magnitude | Cooldown | Corruption | Tags |
| --- | --- | --- | --- | --- |
| 10 | – | 30 s | – | utility, block |

Touch a Vael ruin block, mural, grave, tablet or a structure's record. A short vision, about 10 s of ghostly Vael figures and one line of text, shows what happened there, and the journal records it. The first vision at each structure gives +1 attunement. This is the Seeker's way into the lore: design §2's "short story-beat visions that never need to be read twice".

**Mastery.** I: it also works at Hollowed sites, with their side of the story. II: the vision Marks the structure's record and cache. III: the first vision at each structure gives +2 attunement.

---

## Form and Effect binding

✓ binds; – doesn't.

| Effect | Self | Touch | Projectile | Ring | Beam | Rune |
| --- | --- | --- | --- | --- | --- | --- |
| Light | ✓ | ✓ | ✓ | ✓ | – | ✓ |
| Heal | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Ward | ✓ | ✓ | ✓ | ✓ | – | ✓ |
| Restore | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Grow | – | ✓ | ✓ | ✓ | – | ✓ |
| Cleanse | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Bless | ✓ | ✓ | – | ✓ | – | ✓ |
| Barrier | ✓ | ✓ | ✓ | ✓ | – | ✓ |
| Last Light | ✓ | ✓ | – | – | – | – |
| Dawn | ✓ | – | ✓ | – | – | ✓ |
| Shadow | – | ✓ | ✓ | ✓ | ✓ | ✓ |
| Devour | – | ✓ | – | – | – | – |
| Drain | – | ✓ | ✓ | – | ✓ | – |
| Fear | ✓ | – | ✓ | ✓ | – | ✓ |
| Blast | – | ✓ | ✓ | ✓ | ✓ | ✓ |
| Silence | – | ✓ | ✓ | – | – | ✓ |
| Thrall | – | ✓ | ✓ | – | – | – |
| Hollow Step | ✓ | – | – | – | – | – |
| Void Collapse | – | – | ✓ | – | – | ✓ |
| Dash, Glide, Satchel, Steed, Hover, Recall, Rift | ✓ | – | – | – | – | – |
| Stride | ✓ | ✓ | – | ✓ | – | ✓ |
| Push | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Waterstride | ✓ | ✓ | – | ✓ | – | – |
| Sense | ✓ | – | – | ✓ | – | – |
| Mark | – | ✓ | ✓ | – | ✓ | – |
| Reveal | ✓ | ✓ | ✓ | – | – | – |
| Gate | – | ✓ | – | – | – | – |
| Remembrance | – | ✓ | – | – | – | – |
| Far Eye | ✓ | – | – | – | – | – |
| Dispel | – | ✓ | ✓ | ✓ | ✓ | – |
| Truesight | ✓ | – | – | – | – | – |
| Edge | ✓ | ✓ | – | ✓ | – | – |
| Frost, Ember | – | ✓ | ✓ | ✓ | ✓ | ✓ |
| Tidebreath | ✓ | ✓ | – | ✓ | – | ✓ |
| Slumber | – | ✓ | ✓ | ✓ | – | ✓ |

The relic Form **Cone** binds with every harmful or utility Effect that has ✓ under Ring.

## Sample spells by Path

Costs in a field of 0.3 or more, Neutral standing, no Mastery.

| Name | Glyphs | Cost | Result |
| --- | --- | --- | --- |
| Lantern Glow | Self · Light · Duration | 14 | A light follows you for 240 s |
| Mend | Touch · Heal · Power | 30.4 | 7 health over about 9 s to an ally |
| Triage | Ring · Restore | 32 | 2.8 health at once to you and each ally within 4 |
| Bloom | Touch · Grow · Radius | 19.5 | Growth across a 7 × 7 |
| Sanctuary | Rune · Ward · Linger | 45.9 | A warding circle that keeps re-warding allies for 6 s |
| Shadow Bolt | Projectile · Shadow · Power | 32 | 10.5 damage, +2% |
| Hollow Rain | Projectile · Shadow · Split | 32 | Three bolts of 3 damage, +2% |
| Feast | Touch · Devour | 5 | 25 Vril from a crystal charge, +1% |
| Leech Beam | Beam · Drain | 6.9 a pulse | Up to 11.2 damage and healing over 4 s, +1.05% a pulse |
| Terror | Self · Fear · Radius | 30 | Mobs within 8.75 flee for 6 s, +2% |
| Skystep | Self · Push · Power | 19.2 | A 10-block leap |
| Launch Pad | Rune · Push | 15 | Throws whoever steps on it 8 blocks up |
| Pathfinder | Self · Sense · Range | 10.4 | Crystals, lines and shrines within 96 |
| Hunter's Mark | Projectile · Mark | 11 | Glowing target, +10% spell damage, for 60 s |
| Strip the Veil | Self · Reveal · Radius | 27 | Containers and traps within 28 glow |
| Sharpened | Self · Edge · Duration | 19.6 | +3 melee damage for 40 s |
| Line-drawn Light | Projectile · Light · Leyline, at a node | 5.6 | A fixed light at 125% |
| Wall of Light | Touch · Barrier | 21 | A 3 × 3 wall that holds back mobs for 10 s |
| Sunrise | Projectile · Dawn | 96 | After 2 s, 30 damage to the Hollow and 12 healing to allies within 6 |
| Bound in Ash | Touch · Thrall | 31 | A weakened mob fights for you for 60 s, +4% |
| Caravan | Ring · Stride | 16 | Speed and a 1-block step for you and allies, 42 s |
| Unweave | Ring · Dispel | 30 | Strips hostile magic within 4 |
| Frostbolt | Projectile · Frost (relic) | 18 | 4 damage and Slowness II |
| Lullaby | Cone · Slumber (relics) | 23 | Mobs in front of you sleep for 6.4 s |
| Ambush | Projectile · Shadow · Delay (relic) | 16 | A bolt that waits 3 s where it lands, then strikes for 6, +2% |

## Icons

GUI sprites live under `textures/gui/sprites/glyph/`. 34 glyphs already have a sprite; 27 need one from `dev/asset-generators/glyphs.py`.

| Glyph | Sprite | Glyph | Sprite |
| --- | --- | --- | --- |
| Self | `form_self` | Dash | `effect_air` |
| Touch | `form_touch` | Glide | `effect_float` |
| Projectile | `form_projectile` | Satchel | `effect_portal` |
| Ring | `form_ring` | Steed | `form_summon` |
| Beam | `form_beam` | Push | `effect_push` |
| Rune | `form_target` | Hover | **new** |
| Light | `effect_light` | Rift | **new** |
| Heal | `effect_heal` | Sense | `effect_sense` |
| Ward | `effect_ward` | Mark | **new** |
| Restore | **new** (a sharper variant of `effect_heal`) | Reveal | `effect_reveal` |
| Grow | `effect_grow` | Gate | **new** (or move Satchel to a new sprite and give Gate `effect_portal`) |
| Cleanse | `effect_cleanse` | Truesight | **new** |
| Bless | **new** | Edge | **new** |
| Shadow | `effect_shadow` | Power | `modifier_power` |
| Devour | **new** | Focus | `modifier_focus` |
| Drain | `effect_drain` | Duration | `modifier_duration` |
| Fear | **new** | Radius | `modifier_radius` |
| Blast | `effect_harm` | Range | `modifier_range` |
| Hollow Step | **new** | Linger | `modifier_linger` |
| Void Collapse | **new** | Split, Invert, Leyline | `modifier_split`, `modifier_invert`, `modifier_leyline` |
| Cone | `form_cone` | Echo, Delay, Quicken | `modifier_echo`, `modifier_delay`, `modifier_speed` |

**New** sprites are also needed for: Barrier, Dawn, Last Light, Thrall, Silence, Stride, Recall, Waterstride, Far Eye, Dispel, Remembrance, Frost, Ember, Tidebreath and Slumber. Relic glyphs should share a visual mark (a worn, chipped border) so players can tell them apart on the wheel.

Unused sprites kept for the ritual dialog: `effect_bind` (Binding ritual), `effect_rain` (Rain ritual).

## Release targets

### 1.0: the first release (55 glyphs)

1.0 ships **every core glyph** (all 49 taught by shrines, NPCs, quests, faction choices and the leylines) and **six relics**:

| Kind | 1.0 | Count |
| --- | --- | --- |
| Forms | Self, Touch, Projectile, Ring, Beam, Rune; Cone (relic) | 7 |
| Modifiers | Power, Focus, Duration, Radius, Range, Linger, Split, Invert, Leyline; Echo (relic) | 10 |
| Keeper | Light, Heal, Ward, Restore, Grow, Barrier, Cleanse, Bless, Dawn | 9 |
| Hollow | Shadow, Devour, Drain, Fear, Blast, Hollow Step, Thrall, Void Collapse | 8 |
| Wayfarer | Dash, Glide, Satchel, Stride, Steed, Push, Hover, Recall, Rift | 9 |
| Seeker | Sense, Mark, Remembrance (relic), Reveal, Far Eye, Gate, Dispel, Truesight | 8 |
| Pathless | Edge; Frost, Ember, Tidebreath (relics) | 4 |
| | **Total** | **55** |

The six 1.0 relics come from places 1.0 already has: the Sun Temple and Keeper Libraries (Cone), the Azure Caverns and *Echoes in Blue* (Echo), Frostspire monasteries (Frost), the Ember Basin and Volcano ruins (Ember), Sunken Sanctuaries, Atlantis and the Dreaming Ocean wrecks (Tidebreath), and the explorer-journal quest (Remembrance).

This is past the design document's original 30 to 40; the design document's scope table now names 55 for 1.0.

### 2.0: every glyph (61)

2.0 adds the remaining six relics, with the content that holds them:

| Relic | Kind | Path, tier | Comes with |
| --- | --- | --- | --- |
| Delay | Modifier | – | Wrecked Explorer Ship captain's chests |
| Quicken | Modifier | – | Abandoned Vael Outposts, the Spiritworld trader |
| Slumber | Effect | Pathless | Dreaming Deep caches, dream islets |
| Last Light | Effect | Keeper 3 | The Sunwarden |
| Silence | Effect | Hollow 2 | The Hollow King, Hollowed Warren vaults |
| Waterstride | Effect | Wayfarer 2 | Sunlit Shallows shrine-islands, Tropics Beach wrecks, coastal archaeology |

With these, each Path gains its relic (Remembrance is the Seeker's in 1.0) and the boss fights gain a magical reward of their own. No 1.0 system changes: the relic item, loot function and tags already handle them.

### If 1.0 must shrink

Core cuts, in order, each leaving every Path whole: Split (overlaps Ring), Linger (complex zones), Fear (crowd control is the hardest to balance in multiplayer), Far Eye (chunk loading at a distance), Barrier (a new entity type). Relic cuts move a 1.0 relic to 2.0; Echo and Cone go first.
