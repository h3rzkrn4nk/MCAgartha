# Vril Magic System

How magic works in the current build. The first part is for players and playtesters; [For developers](#for-developers) at the end lists where each rule lives. All numbers are first-pass solo balance and will change.

## Contents

1. [The short version](#the-short-version)
2. [Vril](#vril)
3. [Shrines and waking them](#shrines-and-waking-them)
4. [The shrine dialog](#the-shrine-dialog)
5. [Paths](#paths)
6. [Path passives](#path-passives)
7. [Faction standing](#faction-standing)
8. [Attunement, tiers and widening](#attunement-tiers-and-widening)
9. [Learning glyphs](#learning-glyphs)
10. [Focuses](#focuses)
11. [Building and casting spells](#building-and-casting-spells)
12. [The glyphs](#the-glyphs)
13. [Spell levels and Mastery](#spell-levels-and-mastery)
14. [Rest and meditation](#rest-and-meditation)
15. [Rituals](#rituals)
16. [Corruption](#corruption)
17. [Items](#items)
18. [Magic in dreams](#magic-in-dreams)
19. [A first hour](#a-first-hour)
20. [Debug commands](#debug-commands)
21. [For developers](#for-developers)

## The short version

- **Vril** is the energy spells cost.
- **Paths** decide which Effects you can cast: Keeper, Hollow, Wayfarer and Seeker. Two can be active at once.
- **Shrines**, one kind per Path, stand dormant in the world. Waking one with its ritual lets you awaken and deepen that Path, learn glyphs, raise spells and rest.
- **Glyphs** are the words of a spell: one Form, one Effect, then Modifiers. Build them on the glyph wheel (`C`) and cast with a **focus**.
- **Rituals** are larger workings done with an Offering Bowl.
- **Corruption** is the price of Hollow magic and of casting beyond your Vril.

## Vril

The Vril meter sits above the hunger bar once you have awakened a Path, with your current and maximum Vril written in it.

| | Value |
| --- | --- |
| Starting maximum | 50, with no ceiling |
| Each attunement point ever earned | +0.1 maximum |
| Each widening, and each tier-up | +10 and +30 maximum |
| Regeneration anywhere (not on Hard) | 0.5 a second |
| Near a lit shrine (24 blocks; Waystone 16) | +0.9 a second |
| Within 4 blocks of a charged Vril crystal | +1.5 a second |
| Resting at a lit shrine | Refills to full |
| Hollowbone Shard | +40 Vril and +10% corruption |

**Your primary Path also refills you**, on every difficulty:

| Primary Path | Refills while | Gain |
| --- | --- | --- |
| Keeper | In bright light (12 or more) | 0.4 a second |
| Hollow | In darkness (light 4 or less) | 0.4 a second |
| Wayfarer | Travelling on foot | 0.08 a block, at most 0.6 a second |
| Seeker | Entering new ground | 1 a new chunk, 6 a new structure; each new biome adds +1 **maximum** Vril for good |

A **Hollow** with that Path active also regains Vril from every kill (**Hunger**): a quarter of the victim's maximum health, from 1 to 10.

**Vampyrism** is active from Hollow tier 2: each creature you kill removes 0.5 percentage points of corruption, even at full Vril. It uses the same kill credit as Hunger; player kills do not count. Hollow no longer grants passive Night Vision; cast Shadowsight to see in the dark.

**Vril crystals** hold 4 charges of 25 Vril. A spent crystal goes dark. On a leyline it regrows about one charge a day (twice that at a node), unless corruption covers it.

**The Vril field** is how strongly the leylines reach you: up to 0.75 on a line, up to 1 near a node, 0.6 within 24 blocks of a lit Wayshrine or Star Lens, 0 elsewhere. It makes the Power and Leyline modifiers cheaper. A fed Hollow Altar makes a corruption field of 0.4 around it instead, where crystals don't regrow.

## Shrines and waking them

| Shrine | Path | Found at | Woken by |
| --- | --- | --- | --- |
| **Wayshrine** | Keeper | Every leyline node, and Vael Wayshrine sites | The Kindling |
| **Hollow Altar** | Hollow | Hollowed shrine ruins, sunk into dark biomes | The Feeding |
| **Waystone** | Wayfarer | Wayfarer camps, on leylines between nodes | The Waymarking |
| **Star Lens** | Seeker | Seeker camps, in open high country | The Alignment |

To wake a shrine, place an **Offering Bowl** on top of it, build the circle within 3 blocks, put the offering in one item at a time, and use a **Spiritwood Staff** on the bowl; no other focus can lead a ritual. Stay within 16 blocks until it ends; if the circle breaks or you leave, the offering and Vril are lost. The shrine's dialog lists what is still missing.

| Ritual | Offering | Circle and conditions | Vril |
| --- | --- | --- | --- |
| **Kindling** | Diamond or Raw Vael (up to five) | 4 lit candles, 1 charged Vril crystal (a node's crystal spire counts) | 30 (20 for Keepers) |
| **Feeding** | 2 Hollowbone Shards, or 1 Echo Shard | 4 **unlit** candles, 2 Dead Vael Roots, corrupted ground. Also costs 4 health and adds 5% corruption | 20 |
| **Waymarking** | Feather or Spirit Hide | 4 lit lanterns; 1,500 blocks of banked road (each Waymarking uses up 1,500) | 25 |
| **Alignment** | Moonglass or Glyph Fragment | 4 lit candles, 1 crystal, 1 amethyst cluster; open sky, lens turned to the Black Sun | 30 |

Waking gives **+10 attunement** (+12 at Revered standing). Each structure site has its circle already set out and a cache holding the offering. Wayfarer camps have no Offering Bowl, so bring one.

Each shrine can only be woken **1 to 5 times**, ever. When it has used its last and goes dormant, it falls into a used-up form for good (Exhausted Wayshrine, Sated Hollow Altar, Fallen Waystone, Clouded Star Lens). At a Wayshrine, the first Kindling rolls the number once for each item offered and keeps the best. Mining a shrine (diamond pickaxe) keeps its count.

## The shrine dialog

| Tab | What you do there |
| --- | --- |
| **Rest** | Rest (see [Rest and meditation](#rest-and-meditation)), travel to another shrine, name this one, or extinguish the flame |
| **Paths** | Awaken, quiet or reopen a Path, and choose your primary |
| **Level up** | Deepen the shrine's Path, or widen your maximum Vril |
| **Learn a glyph** | Take a random lesson |
| **Inscribe spells** | Save spells for your focus; hide Effects your Form can't carry |
| **Mastery** | Spend Insight on a glyph |
| **Spell levels** | Spend experience on a glyph |
| **Progress** | Your Paths, glyphs and where unlearned glyphs come from |

Learning a glyph, deepening a Path, widening, reopening a Path, changing your primary Path and extinguishing all **put the shrine to sleep**; it needs waking again.

## Paths

| Path | Theme | Awakened at |
| --- | --- | --- |
| **Keeper** | Light, healing, protection | A lit Wayshrine |
| **Hollow** | Shadow, fear, raw force. Corrupts you | A fed Hollow Altar |
| **Wayfarer** | Movement and travel | A marked Waystone |
| **Seeker** | Sensing, marking, revealing, gates | An aligned Star Lens, after you have found 3 leyline nodes |

- **Your first Path** can be any of the four, at a Wayshrine, so you don't need to find the other shrines first.
- **Two active Paths.** To awaken or reopen a third, you quiet one of the two. A quieted Path keeps its tier, glyphs, spell levels and Mastery, but its Effects are sealed and can't be raised.
- **Primary Path.** The first one you awaken. It decides your passive Vril. While **Hollow is active**, as primary or secondary, you sleep only by day, until nightfall. Quieting Hollow restores normal nighttime sleep.
- Awakening teaches no glyphs by itself.

## Path passives

Passives work while their Path is active.

| Tier | Keeper | Hollow | Wayfarer | Seeker |
| --- | --- | --- | --- | --- |
| 1 | **Hearthkeeper:** the Kindling costs 20 Vril | **Hunger:** kills restore Vril | **Light step:** a quarter less fall damage | **Line-sense:** crouch 2 s for a spark trail to the nearest living node |
| 2 | **Shrinewarden:** you can rest again twice as soon | **Vampyrism:** creature kills remove 0.5 percentage points of corruption | None (diving the Spirit Skiff is open to everyone) | **Lore-reader:** 1 attunement the first time you enter each Vael site |
| 4 | **Sun-touched:** 15% more damage to the Hollowed and corrupted | **Hollow tolerance:** casting short of Vril corrupts less | **Double jump**, for 2 Vril | **Gatewright:** Gate costs a quarter less |
| 5 | **Rekindling:** the ritual, and shrines you wake first roll their limit twice | **The Embrace:** the Hollowed leave you alone unless struck; corruption's Hollow bonuses go one stage further | **Leyline stride:** 20% faster on a leyline, where the Steed costs nothing | **True cartography:** Line-sense reaches 2,048 blocks and tells the shrine's state |

## Faction standing

**Off in this build.** Everyone counts as Neutral, nothing raises or lowers standing, and no lesson, ritual or shrine waits for it. The rest of this section applies only with `-Dagartha.reputation=true`.

You have a standing with each of the four factions, from −100 to 100.

| Level | Standing | That Path's spells cost | Also |
| --- | --- | --- | --- |
| Revered | 75 and up | ×0.85 | Waking its shrine gives 12 attunement |
| Trusted | 25 to 74 | ×0.92 | |
| Neutral | −24 to 24 | ×1 | |
| Distrusted | −74 to −25 | ×1.1 | Lessons cost 15 attunement |
| Hostile | −75 and below | ×1.25 | Its shrine won't answer you |

- Some lessons wait for trust: **Hover** needs Wayfarers Neutral or better, **Cleanse** Keepers Neutral or better, **Gate** Seekers Trusted.
- Hollow casts cost you Wayfarer standing (never down to Hostile), and Keeper standing if a villager sees them.
- With the Hollow active, Keeper standing can't reach Revered; from 75% corruption it can't rise above Distrusted.

## Attunement, tiers and widening

**Attunement** comes from waking shrines (+10), resting (+1 a day), most other rituals, and killing Hollowed (+1). You spend it on lessons, tiers and widening. Spending it never lowers your maximum Vril.

**Tiers** are bought on the Level up tab with attunement **and** experience levels:

| Tier | Attunement | Levels | Also needs |
| --- | --- | --- | --- |
| 1 | – | – | Awakening |
| 2 | 30 | 10 | – |
| 3 | 45 | 15 | – |
| 4 | 60 | 20 | The Guardian of the Threshold defeated |
| 5 | 100 | 30 | Your faction choice, for that Path only |

Each tier-up adds 30 maximum Vril and 1 Insight. The faction choice also grants its Path's own glyph.

**Widen your well:** spend attunement alone for +10 maximum Vril. The price starts at 10 and rises by 5 each time.

## Learning glyphs

| Source | Which glyphs |
| --- | --- |
| **Shrine lesson** (10 attunement) | A random one that your tier can cast. A shrine teaches its own Path's Effects and the Forms; see the glyph tables for which Modifiers and Pathless glyphs each teaches. Your first two lessons always give you a castable spell, and a Keeper learns Invert early |
| **Glyph Scroll** | A free lesson. Found at Vael Wayshrine sites, in Keeper Libraries, Atlantis, Sun Temples, Hollowed Warrens and other large structures. Three Glyph Fragments make a scroll of Invert |
| **Glyph Chisel** | Copies a glyph you know onto a scroll, for 5 attunement |
| **Vael Relic Tablet** | A relic glyph, which no shrine teaches. Found at Vael Wayshrine sites, abandoned outposts and many larger structures ([where](Focuses%20and%20Items.md#where-relics-are-found)); the Hollow King leaves one, and the Archivist sells them |
| **Leyline node** | The Leyline modifier, at your third node (your first as a Seeker) |
| **Faction choice** | Dawn, Void Collapse, Rift or Hindsight |
| **Lesson dream** | Shadowsight, Hollow Step, Light, Dash, Glide and Far Eye. A dream can come on any sleep while an active Path has one of these you haven't learned. It lends you its glyphs; reach the end to keep them. Failing costs nothing |
| **Deed** (after awakening the Seeker) | Truesight: mine three of each ore. Reveal: open twenty chests, barrels or minecarts found in the world |

## Focuses

You cast through a focus. The glyph wheel opens only with one to hand.

| Focus | Made from | Modifiers | Notes |
| --- | --- | --- | --- |
| **Spiritwood Staff** | A Vril crystal over two Spiritwood logs | 2 | The only focus that starts rituals. Durability 250 |
| **Moonglass Staff** | Spiritwood Staff, Moonglass and a Vril crystal at a smithing table | 3 | Beams reach 4 blocks farther. No rituals. Durability 500 |
| **Vril Rod** | Vril crystal, stick, Spiritwood planks | 1 | One-handed; Beams last 2 s. No rituals. Durability 150 |
| **Hollowbone Focus** | A Vril Rod and two Hollowbone Shards | 2 | Using both adds 0.5% corruption a cast. Beams last 2 s. No rituals. Durability 200 |
| **Vril Gauntlet** | Vael ingots, Vril crystals and a Sunshard | 1 | Held in either hand, or a **Curios** hands slot if Curios API is installed. Holds three spells at 10% extra cost. No Beams, Runes or rituals. Durability 800 |

Each focus also has Forms it is better or worse at, and a **signature**. A small mark on the prepared-spell slot shows when the signature is ready:

| Focus | Stronger or cheaper | Weaker or dearer | Signature |
| --- | --- | --- | --- |
| **Spiritwood Staff** | Rune, Self: +15% strength | – | **Rooted:** stand still for 1 s and your next spell costs 20% less |
| **Vril Rod** | Touch, Projectile: −15% cost | – | **Charge:** each weapon hit stores a charge, up to 3; the next spell is 10% stronger for each |
| **Moonglass Staff** | Beam, Projectile: +15% strength | Touch, Ring: +15% cost | **Weave:** cast two different Forms within 3 s, and the next spell of another Form costs 30% less and is 15% stronger |
| **Hollowbone Focus** | Touch, Ring: +15% strength | Projectile, Beam: −25% range | **Overcast:** cast a spell still on cooldown for double Vril and 1% corruption, once every 10 s |
| **Vril Gauntlet** | – | Everything: +10% cost | **Reflex:** for 1 s after you are hurt, its spells skip their cooldown, once every 8 s |

**Repair:** Spiritwood Staff, Vril Rod and Gauntlet with Vril crystal; Moonglass Staff with Moonglass; Hollowbone Focus with Hollowbone Shards.

## Building and casting spells

A spell is **Form, then Effect, then different Modifiers**, as many as your focus carries.

- **Hold `C`**, hover glyphs and release, or **tap `C`** to keep the wheel open (left-click adds, right-click undoes, Enter confirms). Each active Path has its own ring.
- **With a focus in your main hand**, right click casts the spell bound on the wheel and left click casts saved spell 1. Left click doesn't attack or break blocks while you hold one.
- **Saved spells:** inscribe up to six at a lit shrine. Each kind of focus keeps its own six, for each pair of active Paths. Bind them with `1`–`6` in the wheel, or set the five *Quick Cast* keys in Controls to cast saved spells 2 to 6 at once.
- **Gauntlet:** with no focus in either hand, *Quick Cast 1–3* cast its three spells, and the HUD beside the hotbar shows them.
- **Cooldowns:** a recast of the same Effect waits; other Effects don't.
- **Cost** is the Form's plus the Effect's, times each Modifier's factor.
- **Wear:** a cast takes 1 durability, a ritual 5.

**Casting short of Vril** still works: each missing point becomes 0.6% corruption. Once corruption is full, the rest is paid in health (0.2 per point, half that with the Hollow Path active). A cast that leaves you below 10% Vril adds 1% corruption.

## The glyphs

**7 Forms, 49 Effects and 12 Modifiers.** Hover a glyph in game for its full description. *Source* is where it is learned (a Path's own Effects are taught at its shrine); *tier* is the Path tier needed to cast it.

### Forms

| Form | Cost | Source | Does |
| --- | --- | --- | --- |
| **Self** | 2 | Shrine | The spell takes hold of you. |
| **Touch** | 1 | Shrine | The spell lands on what you touch, within reach: one ally, one enemy, or (for Light) a block. |
| **Projectile** | 6 | Shrine | The spell flies where you look. |
| **Ring** | 8 | Shrine | A pulse around you, at 70% strength on each target: helpful spells reach you and your allies, harmful ones everything else. |
| **Beam** | 3 | Shrine (Hollow Altar), tier 2 | Hold the spell on a line: it pulses every half second for up to 4 s at 35% strength a pulse, and costs 30% a pulse. |
| **Rune** | 5 | Shrine | Inscribes the spell on a block face; it goes off when something comes close, or after 60 s. |
| **Cone** | 7 | Relic | A 60° cone ahead of you, 6 blocks deep, at 80% on each target. Never touches you or allies. |

### Keeper Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Heal** | 1 | 18 | 3 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune | Mends wounds over a few seconds. |
| **Light** | 1 | 8 | 1 s | Dream | Self, Touch, Projectile, Ring, Rune | A floating light for two minutes. |
| **Radiance** | 1 | 10 | 1 s | Shrine | Touch, Projectile, Beam, Cone | A shaft of clean light. 5 damage, 1.5× against what fears the light (the undead and the Hollowed; 1.75× from spell level 5); the target glows for 3 s. |
| **Barrier** | 2 | 20 | 15 s | Shrine | Self, Touch, Projectile, Ring, Rune | Raises a wall of light that keeps mobs and projectiles out and lets allies through. |
| **Grow** | 2 | 12 | 2 s | Shrine | Touch, Projectile, Ring, Rune, Cone | Bone-meals the blocks it reaches. Inverted: Blight, crops wither and mobs slow. |
| **Restore** | 2 | 24 | 6 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune | Heals at once. Inverted: Wound, damage that ignores armour. |
| **Ward** | 2 | 22 | 10 s | Shrine | Self, Touch, Projectile, Ring, Rune | Turns aside a quarter of all harm for a while. Cast on yourself, it shields allies close by. |
| **Bless** | 4 | 34 | 1 min | Shrine | Self, Touch, Ring, Rune | Regeneration at first, then Luck and +0.5 Vril a second. Inverted: Curse. |
| **Cleanse** | 4 | 26 | 15 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune | Removes harmful effects and lowers corruption; burns the Hollowed. Inverted: Taint. |
| **Last Light** | 4 | 40 | 5 min | Relic | Self, Touch | The next blow that would kill the target leaves it at 1 health, heals it and shields it. |
| **Dawn** | 5 | 90 | 2 min | Faction | Self, Projectile, Rune | A small sunrise: two seconds later it heals allies and burns the Hollowed, undead and corrupted. |

### Hollow Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Devour** | 1 | 4 | 2 s | Shrine | Touch | Takes Vril from what you touch: a crystal, a dead root, a living thing. |
| **Shadow** | 1 | 14 | 1 s | Shrine | Touch, Projectile, Ring, Beam, Rune, Cone | Hollow harm. Darkens you a little. |
| **Shadowsight** | 1 | 8 | Duration + 5 s (minimum 95 s before cooldown modifiers) | Dream | Self, Touch, Ring | See a little in the dark for 90 s: brightness rises from 6% of Night Vision at level 1 to 35% at level 10. Cast on yourself or on those beside you. |
| **Shadowstep** | 1 | 12 | 10 s | Shrine | Self | Step into the shadows: for 1 s nothing can harm you, and you move 25% faster. Cast on yourself; cast again to step out early. |
| **Drain** | 2 | 20 | 2 s | Shrine | Touch, Projectile, Beam | Takes life and gives it to you. Darkens you a little. |
| **Fear** | 2 | 18 | 12 s | Shrine | Self, Projectile, Ring, Rune, Cone | Mobs flee and players are shaken. Inverted: Lure, mobs walk to the centre. |
| **Silence** | 2 | 18 | 20 s | Relic | Touch, Projectile, Rune | Players can't cast; mobs are muted. |
| **Blast** | 4 | 40 | 8 s | Shrine | Touch, Projectile, Ring, Beam, Rune, Cone | An explosion of raw Vril with strong knockback. It never breaks blocks. |
| **Hollow Step** | 4 | 16 | 4 s | Dream | Self | Step through shadow to a dark spot up to 12 blocks ahead, even through thin walls. |
| **Thrall** | 4 | 30 | 1.5 min | Shrine | Touch, Projectile | A weakened mob fights for you for a while, mended to 65% of its health, then crumbles to ash. A failed binding costs no cooldown. |
| **Void Collapse** | 5 | 90 | 2 min | Faction | Projectile, Rune | Two seconds later, a sphere pulls everything in and tears at it. Scars your Vril. |

### Wayfarer Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Dash** | 1 | 8 | 1.5 s | Dream | Self | Throws you the way you look: a burst along the ground or a short hop up. |
| **Glide** | 1 | 10 | 5 s | Dream | Self | Slows your fall to a drift for twenty seconds and spares you the landing. |
| **Satchel** | 1 | 6 | 0.5 s | Shrine | Self | Opens the Wayfarer's Satchel: 9 slots for each Wayfarer tier, 9 more at spell levels 5 and 10. Kept on death; closed to the Hollowing. |
| **Stride** | 1 | 8 | 10 s | Shrine | Self, Touch, Ring, Rune | Speed and step-up for the road. Inverted: Hobble. |
| **Windcut** | 1 | 8 | 1.5 s | Shrine | Touch, Projectile, Ring, Cone | The air you carry, sharpened. 4 damage, plus up to 6 more the faster you move: strongest straight out of a Dash or a Glide. |
| **Homeward** | 2 | 30 | 10 min | Shrine | Self | Carries you at once to your bed or respawn point, or the world spawn without one. Only within this world until level 10. |
| **Push** | 2 | 10 | 3 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune, Cone | On yourself a high leap; on others a shove that deals 2 damage. Inverted: Pull. |
| **Steed** | 2 | 20 | – | Shrine | Self | Calls a Vril Steed under you, with no cooldown: a stag, or the tiger or serpent once a Binding has changed its form ([moves](Glyph%20Compendium.md#steed)). It drinks your Vril while it runs and fades when you have none. Cast again to dismiss it. |
| **Waterstride** | 2 | 10 | 10 s | Relic | Self, Touch, Ring | Walk on water; crouch to sink. |
| **Hover** | 4 | 14 | 10 s | Shrine | Self | Hold your height: jump rises, crouch sinks. Costs 1 Vril a second. |
| **Recall** | 4 | 5 | 10 min | Shrine | Self | First cast sets an anchor; the next returns you to it after a 3 s stand. Crouch to move the anchor. |
| **Rift** | 5 | 60 | 1 min | Faction | Self | On a leyline, race along it to the next node the way you look. |

### Seeker Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Mark** | 1 | 2 | 1 s | Shrine | Touch, Projectile, Beam | Outlines a creature for you, or sets a waypoint beam on a block. Inverted: Obscure. |
| **Remembrance** | 1 | 10 | 30 s | Relic | Touch | Touch a Vael structure to see a vision of what happened there. |
| **Sense** | 1 | 6 | 5 s | Shrine | Self, Ring | Shows Vril crystals, Wayshrines and the nearest leyline around you. Inverted: Veil. |
| **Truestrike** | 1 | 10 | 1 s | Shrine | Touch, Projectile, Beam | Knowing exactly where to strike. 5 damage that ignores armour, 1.6× against a Marked target (2× from spell level 5), whose mark it renews. |
| **Far Eye** | 2 | 18 | 30 s | Dream | Self | See from a waypoint or a shrine you kindled, while your body waits. |
| **Reveal** | 2 | 16 | 8 s | Deed | Self, Touch, Projectile | Shows containers and spawners nearby, or what a chest or creature holds. Inverted: Conceal. |
| **Hindsight** | 5 | 60 | 1 min | Faction | Self | Step back to where you stood a moment ago, with the health you had then: 1 s back at level 1, up to 9 s at level 9. |
| **Dispel** | 4 | 22 | 8 s | Shrine | Touch, Projectile, Ring, Beam, Cone | Undoes Agartha magic: effects, runes, zones, barriers, thralls, steeds. |
| **Gate** | 4 | 50 | 5 min | Shrine | Touch | Touch a lit shrine you kindled: a gate opens to another one, both ways, for a short while. |
| **Truesight** | 2 | 10 | 1 min | Deed | Self | A short ping that outlines ores, chests and barrels through the stone around you. |

### Effects of no Path

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Ember** | – | 14 | 2 s | Relic | Touch, Projectile, Ring, Beam, Rune, Cone | Sets the target alight; never lights blocks. Inverted: Douse. |
| **Frost** | – | 12 | 2 s | Relic | Touch, Projectile, Ring, Beam, Rune, Cone | Freezing damage and slowness. Inverted: Thaw. |
| **Slumber** | – | 16 | 15 s | Relic | Touch, Projectile, Ring, Rune, Cone | The target mob falls asleep until hurt; players slow to a crawl. |
| **Tidebreath** | – | 10 | 10 s | Relic | Self, Touch, Ring, Rune | Breathe, swim fast and see clearly underwater. |
| **Edge** | 2 | 12 | 15 s | Shrine (Hollow Altar) | Self, Touch, Ring | Your weapon deals more damage for a while: melee hits and arrows alike. |

### Modifiers

| Modifier | Cost factor | Source | Does |
| --- | --- | --- | --- |
| **Delay** | ×0.8 | Relic | The spell takes effect 3 s after the cast. Cheaper for patience. |
| **Duration** | ×1.4 | Shrine (Wayshrine) | Lasting Effects last twice as long. |
| **Echo** | ×1.5 | Relic | The spell repeats once, a second later, at half strength. |
| **Focus** | ×0.75 | Shrine (Waystone) | Cheaper, quicker and weaker: cost, strength and cooldown ×0.75; area Forms at half radius. |
| **Invert** | ×1.2 | Shrine (Wayshrine) | Turns an Effect into its opposite. Forbidden: +1% corruption a cast. |
| **Leyline** | ×1 | Node | Draws on the line: cheaper the stronger the field, stronger at nodes. Refused off the lines. |
| **Linger** | ×1.7 | Shrine | Where the spell lands, a zone repeats it at 25% every second for 6 s. |
| **Power** | ×1.6 | Shrine | Strength ×1.75 for ×1.6 the Vril on a leyline or near a kindled shrine; elsewhere it still works, for ×2.4. |
| **Quicken** | ×1.5 | Relic | Halves the Effect's cooldown. |
| **Radius** | ×1.5 | Shrine (Wayshrine) | Ring, Rune and area Effects reach 75% farther. |
| **Range** | ×1.3 | Shrine (Star Lens) | Touch reaches 9, bolts fly twice as fast, Beams reach 32, Sense twice as far. |
| **Split** | ×1.6 | Shrine | Three bolts in a fan, or a Beam that jumps to two more targets, each at half strength. |

## Spell levels and Mastery

**Spell levels** (Spell levels tab) raise each Form and Effect from 1 to 10 with experience. Reaching level N costs N levels (54 in all). Each level adds 3% strength, and **levels 5 and 10 each unlock a special**, listed on the tab. On attack spells the bonuses of levels, Mastery and corruption add up; on all other spells they multiply.

**Mastery** (Mastery tab) gives a Form or Effect up to three ranks. Each rank is your choice of:

| Choice | Per rank |
| --- | --- |
| Strength | +20% damage, or ×1.2 on a spell that does none |
| Cooldown | ×0.7 |
| Cost | ×0.75 |

Ranks I, II and III cost 1, 2 and 3 **Insight** and need the Path at tier 1, 2 and 3. Insight comes from certain advancements and from tier-ups.

## Rest and meditation

At a lit shrine, use the Rest tab, or crouch and use the shrine. It takes 3 seconds, refills your Vril, gives 1 attunement once a day, and can be repeated after 2 minutes. Resting on recent days raises the chance of a Guardian dream.

| Shrine | Rest also |
| --- | --- |
| **Wayshrine** (Meditate) | Removes 25 points of corruption below 50%. From 50% it removes only 5, and never below 50% |
| **Hollow Altar** | For 10 minutes, Hollow spells corrupt you half as much |
| **Waystone** | Can be set as your respawn point |
| **Star Lens** | Marks lit shrines and structures within 256 blocks as waypoints |

### Travelling between shrines

A lit Wayshrine's Rest tab has a **Travel** button. It lists the 30 nearest shrines you have kindled in that dimension; the far one must still be lit. A journey costs 5 Vril plus 1 for every 150 blocks, at most 60. **Name this shrine** on the same tab gives it a name for your list.

## Rituals

Rituals work like [waking a shrine](#shrines-and-waking-them): an Offering Bowl, a circle within 3 blocks, the offering, then a Spiritwood Staff. Candles are lit and crystals charged.

| Ritual | Effect | Where the bowl goes | Offering | Candles / crystals | Vril |
| --- | --- | --- | --- | --- | --- |
| **Cleansing** | −25% corruption, once a day | On a lit Wayshrine | 4 Lanternfruit, 1 Moonglass | 4 / 2 | 40 |
| **Binding** | A wisp companion, or a new Vril Steed form | On a lit Wayshrine | Spirit Bloom, Ender Pearl or Spiritwood Sapling | 4 / 1 | 30 |
| **Unlearning** | Returns all Insight spent on Mastery; the shrine goes dormant | On a lit Wayshrine | 1 Dreamroot, 1 Sunshard | 4 / 2 | 40 |
| **Rain** | Vril rain for 5 minutes within 64 blocks: faster crops, more Vril; once a day | Anywhere on a leyline | 2 Dreamroot, 1 water bucket | 6 / 2 | 60 |
| **Return** | A Dream Door to the other side for 60 s | Within 64 blocks of a Maw | 1 Crustglass, 1 Dreamroot | 4 / 1 | 50 |
| **Sigil-making** | One Turning Sigil | Near a leyline node | 1 Crustglass, 1 Rimeshard | 4 / 2 | 40 |
| **Rekindling** | An Exhausted Wayshrine can be kindled again; needs Keeper tier 5 | On an Exhausted Wayshrine | 1 Sunshard | 8 / 3 | 100 |

- **Binding:** a Spirit Bloom gives a wisp. In the Verdant Canopy, a Wayfarer of tier 2 gets the tiger Steed instead. An Ender Pearl gives the serpent (water nearby) and a Spiritwood Sapling the stag, both Wayfarer tier 2.
- **Return:** with a bed in the circle and Wayfarer or Seeker tier 4, the door leads to your spawn point, for 80 Vril.
- **Turning Sigil:** used inside a circle of lit candles, it starts a crossing from where you stand.
- **Learning rites:** the journal's Rituals tab writes out every rite you know. Kindling and Binding are known from the start; the rest show as *Unknown rites* with a hint. Performing a rite teaches it, and so does reading its **Rite Scroll**, sold by faction elders and found in some chests ([list](Rituals.md#how-every-ritual-works)). An unknown rite still works.
- **The bowl glows** only while everything in it belongs to some ritual's offering.

### Faction passages

An awake shrine in Agartha can send you directly to its faction hub.

| Shrine | Passage | Destination | Vril |
| --- | --- | --- | --- |
| Lit Wayshrine | Sanctum Passage | Keeper Sanctum | 50 |
| Marked Waystone | Waymeet Passage | Waymeet | 45 |
| Awake Star Lens | Archive Passage | The High Archive | 50 |
| Fed Hollow Altar | Penitent Passage | The Penitent's Rest inside the Hollowed Warren | 45 |

Use a Spiritwood Staff on the bowl after adding the offerings and setting up the circle. Each passage takes
12 seconds and has a three-minute player cooldown. A successful arrival consumes the three offerings
and the listed Vril. A missing hub or blocked landing preserves both. See the [passage recipes](Rituals.md#faction-passages).

## Corruption

While Hollow is active as either primary or secondary Path, natural health regeneration from hunger and saturation restores half as much health. Healing spells, potions and the Regeneration effect are unaffected. Quieting Hollow restores normal natural regeneration.

| Stage | From | Effect |
| --- | --- | --- |
| Touched | 25% | A purple veil and whispers. Hollow casts ×0.9 cost and ×1.1 strength |
| Marked | 50% | Hollow casts ×0.8 cost and ×1.2 strength; Keeper casts cost ×1.1. Darker veil |
| Hollowing | 75% | Hollow ×0.65 cost and ×1.35 strength; Keeper ×1.25. Your own healing spells heal you half. The Satchel closes |
| Hollowed | 100% | **Burn-out:** Vril drops to 0 for 10 minutes, no casting or rituals, and the Hollowed leave you alone. Corruption falls to 90% |

**With the Hollow Path active you don't burn out.** Instead, from 75% every cast costs more, rising to ×1.5 at 100%.

**It comes from:** Hollow Effects (1.5× the figure in their data; Shadow +3%), Invert (+1%), Devour (+1% or +2%), casting short of Vril, strain, standing in Dead Vael Roots, each hit from a Hollowed (+1%), and Hollowbone Shards.

**It goes down with:** meditating at a Wayshrine, the Cleanse Effect, the Cleansing ritual (not from 75%) and Mist Tea (not from 75%).

## Items

### Focus recipes

Craft these in a crafting table unless a smithing table is specified. Patterns list rows from top to bottom; dots are empty slots.

| Focus | Recipe |
| --- | --- |
| Spiritwood Staff | Diagonal: `..C / .S. / S..`, C = Vril Crystal, S = Spiritwood Log |
| Vril Rod | One column: Vril Crystal, Stick, Spiritwood Planks |
| Hollowbone Focus | Shapeless: Vril Rod + 2 Hollowbone Shards |
| Moonglass Staff | Smithing table: Vril Crystal in the template slot, Spiritwood Staff as base, Moonglass as addition |
| Vril Gauntlet | `VCV / VSV / .C.`, V = Vael Ingot, C = Vril Crystal, S = Sunshard |

**Bloodletting:** hold a Hollowbone Focus in either hand and press Agartha Action (default V) to sacrifice 5 hearts and remove 5 percentage points of corruption. It has a 30-second cooldown and requires more than 5 hearts remaining. Armour and absorption do not pay the health cost. It works at every corruption stage. A burst of damage and draining particles, a hurt sound and an escaping-soul sound mark a successful sacrifice.

### Other crafting recipes

| Item | Recipe |
| --- | --- |
| Offering Bowl | `PCP / .P.`, P = Spiritwood Planks, C = Vril Crystal |
| Vril Lantern | Surround a Vril Crystal with 8 Iron Nuggets |
| Hollowbone Lantern | Shapeless: Vril Lantern + 2 Hollowbone Shards |
| Hollowbone Charm | `SVS / VCV / SVS`, S = Hollowbone Shard, V = Vael Ingot, C = Vril Crystal |
| Moonglass | Shapeless: Glass + Amethyst Shard + Snowball |
| Moonglass Dust | Craft 1 Moonglass into 2 dust |
| Sunshard | Shapeless: Gold Ingot + Magma Block + Amethyst Shard |
| Rimeshard | Shapeless: Blue Ice + Amethyst Shard |
| Deep Bread | 3 Deepwheat in a horizontal row |
| Choir Bread (2) | Deepwheat, Lanternfruit, Deepwheat in a horizontal row |
| Dried Lanternfruit | Cook Lanternfruit in a furnace, smoker or campfire |

### Brewing recipes and ingredients

Fuel a vanilla brewing stand with Blaze Powder. Brew Water Bottles with Nether Wart to make Awkward Potions, then add one of these ingredients:

| Brew | Ingredient added to an Awkward Potion |
| --- | --- |
| Keepers' Draught | Lanternfruit |
| Mist Tea | Pale Hanging Moss |
| Seeker's Salve | Moonglass Dust |
| Dreamroot Tonic | Dreamroot |
| Vril Tonic | Vril Crystal |

Pale Hanging Moss grows on pale trees in Mistwood, Mystic Grove and Foggy Hills. Hollowed drop Hollowbone Shards. Collect Vril Crystals at leyline sites. Nether Wart comes from Nether fortresses and grows on Soul Sand.

| Item | Does |
| --- | --- |
| **Vril Lantern**, **Hollowbone Lantern** | Store 30 or 60 Vril. Draining the Hollowbone one adds 2% corruption |
| **Vril foods** | Lanternfruit +6, Dried Lanternfruit +3, Choir Bread +10 Vril |
| **Brews** | Keepers' Draught, Mist Tea, Seeker's Salve, Dreamroot Tonic, Vril Tonic (+20 Vril) |
| **Hollowbone Charm** | Hollow spells cost 15% less; holding it slowly corrupts |
| **Moonglass, Sunshard, Rimeshard** | Ritual and crafting materials |

## Magic in dreams

Shadowsight brightness follows a quadratic curve from 6% at level 1 to 35% at level 10, with gentler gains through levels 2–9.

Hollow lessons give Shadowsight a minimum brightness of 25% so the borrowed spell is usable in the pitch-black labyrinth.

Shadowsight's cooldown is at least 5 seconds longer than its actual effect duration, including duration modifiers and the level 5 duration bonus.

The Hollow labyrinth lessons are pitch black without Shadowsight; cast it to navigate. In the Hollow Step lesson, Shadowsight is bound to left click/saved slot 1 and Quick Cast 3. Hollow Step is on right click and Quick Cast 2.

Magic is mostly unavailable in the dream trials. Lesson dreams lend you their glyphs for free. Against the Guardian you can cast, at **0.3×** the usual Vril, and none regenerates while you dream.

## A first hour

1. Craft a **Spiritwood Staff** (a Vril crystal over two Spiritwood logs) and an **Offering Bowl** (Spiritwood planks around a crystal). Bring Diamonds or Raw Vael and 4 candles.
2. Follow a leyline to its node and **kindle** the shrine.
3. **Awaken** a Path.
4. **Take a lesson** (a Form), kindle again, and take another (an Effect).
5. Hold `C`, draw Form then Effect, and cast.
6. Keep some attunement and experience for **tier 2**.

## Debug commands

Under `/agartha vril`; they need operator permission and act on you.

| Command | Does |
| --- | --- |
| `info`, `fill`, `reset` | Show your state; refill Vril and clear cooldowns; clear all Vril data |
| `max <n>` | Set maximum and current Vril |
| `attunement <n>`, `insight <n>` | Set attunement to spend, or Insight |
| `corruption <percent>` | Set corruption |
| `awaken <path>`, `tier <path> <n>` | Awaken a Path, or set its tier |
| `quiet`, `reopen`, `primary <path>` | Change active and primary Paths |
| `learn_all` | Teach every glyph |
| `level <glyph> <1-10>` | Set a spell level |
| `mastery <glyph> <rank>`, `mastery reset` | Set or clear Mastery |
| `node` | Show the nearest leyline node |
| `standing <faction> <value>` | Set faction standing |
| `rain start\|stop [radius]` | Start or stop Vril rain |
| `rite learn <ritual\|all>`, `rite forget`, `rite list` | Teach, forget or list rites |
| `steed <stag\|tiger\|serpent>`, `steed summon`, `steed dismiss` | Bind a Steed form; call or dismiss the Steed |
| `unbound true\|false` | Mark the Unbinding as done, for testing |

`/agartha boss guardian start lesson_hollow|lesson_hollow_step|lesson_keeper|lesson_wayfarer|lesson_seeker` starts a lesson dream.

The creative menu also has a **Debug Wayshrine** (always lit, no Kindling needed; awakens any Path, the Seeker without leyline nodes; never runs out or goes dark, and its lessons draw from every glyph you don't know yet, whatever its usual source, Path, tier or standing) and a Relic Tablet for each glyph no shrine teaches.

## For developers

| Rule | Where |
| --- | --- |
| Capacity, regeneration, tiers, meditation, corruption, passives | `dev.agartha.vril.VrilBalance` |
| Glyph cost, strength, cooldown, Path, tier, source, Forms | `data/agartha/agartha/glyph/*.json` |
| Rituals | `data/agartha/agartha/ritual/*.json`, `OfferingBowlBlockEntity`, `RitualResults` |
| Shrines and resting | `ShrineType`, `ShrineRest` |
| Path passives, faction standing, deeds | `PathPassives`, `Standing`, `Deeds` |
| Focuses | `item.VrilFocusItem`, `item.VrilGauntletItem`, `FocusSignatures` |
| Known rites | `RitualKnowledge`, `item.RiteScrollItem` |
| Travel between shrines | `ShrineTravel` |
| Lesson dreams | `boss.DreamLessons`, `boss.LessonArenas` |
| Grammar | `SpellGrammar` |
| Casting, lessons, Paths, tiers, widening | `Spells` |
| Effects and Forms | `GlyphEffects`, `GlyphEvents`, `BeamChannels`, `Thralls` |
| Spell levels, Mastery, Insight | `SpellLevels`, `Mastery`, `Insight` |
| Passive Vril and Hunger | `PassiveVril` |
| Player state | `VrilData` |
| Shrine dialog | `Wayshrines`, `client.vril.WayshrineScreen` |
| Glyph wheel and HUD | `client.vril.GlyphWheelScreen`, `VrilHud` |

The server decides everything: clients send only glyph IDs, slot numbers and actions. After a balance change, run `./gradlew test`.
