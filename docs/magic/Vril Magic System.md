# Vril Magic System

How magic works in Agartha as of `2.0.5.3-beta`. The first part is for players and playtesters; [For developers](#for-developers) at the end lists where each rule lives. All numbers are first-pass solo balance and will change.

## Contents

1. [The short version](#the-short-version)
2. [Vril](#vril)
3. [Wayshrines and the Kindling](#wayshrines-and-the-kindling)
4. [The Wayshrine dialog](#the-wayshrine-dialog)
5. [Paths](#paths)
6. [Attunement, tiers and widening](#attunement-tiers-and-widening)
7. [Learning glyphs](#learning-glyphs)
8. [Building and casting spells](#building-and-casting-spells)
9. [The glyphs](#the-glyphs)
10. [Spell levels and Mastery](#spell-levels-and-mastery)
11. [Meditation](#meditation)
12. [Corruption](#corruption)
13. [Magic in dreams](#magic-in-dreams)
14. [A first hour](#a-first-hour)
15. [Debug commands](#debug-commands)
16. [For developers](#for-developers)

## The short version

- **Vril** is the energy spells cost.
- **Wayshrines** stand dormant at leyline nodes. Waking one with the **Kindling** ritual lets you awaken Paths, deepen them, learn glyphs, raise spells and meditate.
- **Paths** decide which Effects you can cast: Keeper, Hollow, Wayfarer and Seeker. Two can be active at once.
- **Glyphs** are the words of a spell: one Form, one Effect, up to two Modifiers. Build them on the glyph wheel (`C`) and cast with the **Spiritwood Staff**.
- **Corruption** is the price of Hollow magic and of casting beyond your Vril.

## Vril

The Vril meter sits above the hunger bar once you have awakened a Path, with your current and maximum Vril written in it.

| | Value |
| --- | --- |
| Starting maximum | 50, with no ceiling |
| Each attunement point ever earned | +0.1 maximum |
| Each widening, and each tier-up | +10 and +30 maximum |
| Regeneration anywhere (not on Hard) | 0.5 a second |
| Within 24 blocks of a lit Wayshrine | +0.9 a second |
| Within 4 blocks of a charged Vril crystal | +1.5 a second |
| Meditation | Refills to full |
| Hollowbone Shard | +40 Vril and +10% corruption |

**Your primary Path also refills you**, on every difficulty:

| Primary Path | Refills while | Gain |
| --- | --- | --- |
| Keeper | In bright light (12 or more) | 0.4 a second |
| Hollow | In darkness (light 4 or less) | 0.4 a second |
| Wayfarer | Travelling on foot | 0.08 a block, at most 0.6 a second |
| Seeker | Entering new ground | 1 a new chunk, 6 a new structure; each new biome adds +1 **maximum** Vril for good |

A **Hollow** with that Path active also regains Vril from every kill (**Hunger**): a quarter of the victim's maximum health, from 1 to 10.

**Vril crystals** hold 4 charges of 25 Vril. A spent crystal goes dark and doesn't refill.

**The Vril field** is how strongly the leylines reach you: up to 0.75 on a line, up to 1 near a node, 0.6 within 24 blocks of a lit shrine, 0 elsewhere. It makes the Power and Leyline modifiers cheaper.

## Wayshrines and the Kindling

Every leyline node has a dormant Wayshrine. To wake it:

1. Place an **Offering Bowl** on the shrine.
2. Put in a **Diamond** or **Raw Vael** (up to five).
3. Light **4 candles** within 3 blocks. A charged **Vril crystal** must be in the circle (the node's crystal spire counts).
4. Use the staff on the bowl. It costs **30 Vril** and takes 5 seconds. Stay within 16 blocks; if the circle breaks, the offering burns.

You gain **+10 attunement**.

Each shrine bears only **1 to 5 Kindlings**, ever. The first Kindling rolls the number once for each item offered and keeps the best, so offering more helps. When a shrine has used its last one and goes dormant, it cracks into an **Exhausted Wayshrine** for good. Mining a shrine (diamond pickaxe) keeps its count.

## The Wayshrine dialog

| Tab | What you do there |
| --- | --- |
| **Rest** | Meditate, or extinguish the flame |
| **Paths** | Awaken, quiet or reopen a Path, and choose your primary |
| **Level up** | Deepen a Path, or widen your maximum Vril |
| **Learn a glyph** | Take a random lesson |
| **Inscribe spells** | Save up to five spells; hide Effects your Form can't carry |
| **Mastery** | Spend Insight on a glyph |
| **Spell levels** | Spend experience on a glyph |
| **Progress** | Your Paths, glyphs and where unlearned glyphs come from |

Learning a glyph, deepening a Path, widening, reopening a Path, changing your primary Path and extinguishing all **put the shrine to sleep**; it needs a new Kindling.

## Paths

| Path | Theme | Awakening |
| --- | --- | --- |
| **Keeper** | Light, healing, protection | At any lit Wayshrine |
| **Hollow** | Shadow, fear, raw force. Corrupts you | At any lit Wayshrine |
| **Wayfarer** | Movement and travel | At any lit Wayshrine |
| **Seeker** | Sensing, marking, revealing, gates | After you have found 3 leyline nodes |

- **Two active Paths.** To awaken or reopen a third, you quiet one of the two. A quieted Path keeps its tier, glyphs, spell levels and Mastery, but its Effects are sealed and can't be raised.
- **Primary Path.** The first one you awaken. It decides your passive Vril, and it can matter elsewhere.
- Awakening teaches no glyphs by itself.

## Attunement, tiers and widening

**Attunement** comes from Kindlings (+10), meditation (+1 a day) and killing Hollowed (+1). You spend it on lessons, tiers and widening. Spending it never lowers your maximum Vril.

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
| **Shrine lesson** (10 attunement) | A random one of those your active Paths' tiers can cast, plus the Forms and Modifiers shrines teach. Your first two lessons always give you a castable spell |
| **Glyph Scroll** | A free lesson. Found at Vael Wayshrine sites; Elder Ilsa gives you one |
| **Vael Relic Tablet** | A relic glyph, which no shrine teaches. Found at Vael Wayshrine sites and abandoned outposts |
| **Leyline node** | The Leyline modifier, at your third node (your first as a Seeker) |
| **Faction choice** | Dawn, Void Collapse or Rift |
| **Lesson dream** | Shadowsight, Hollow Step, Light, Dash, Glide and Far Eye: a dream of their Path, sometimes dreamt in sleep once your tier allows them. Failing costs nothing |
| **Deed** (after awakening the Seeker) | Truesight: mine three of each ore. Reveal: open twenty world chests |

## Building and casting spells

A spell is **Form, then Effect, then up to two different Modifiers**.

- **Hold `C`**, hover glyphs and release, or **tap `C`** to keep the wheel open (left-click adds, right-click undoes, Enter confirms). Each active Path has its own ring.
- **Cast** by using the Spiritwood Staff. A recast of the same Effect waits for its cooldown; other Effects don't.
- **Saved spells:** inscribe up to five at a lit shrine. Bind them with `1`–`5` in the wheel, or set *Quick Cast* keys in Controls to cast them at once. Each pair of Paths keeps its own five.
- **Cost** is the Form's plus the Effect's, times each Modifier's factor.
- **The staff** has 250 durability. A cast takes 1, a ritual 5. Repair it with Vril crystal.

**Casting short of Vril** still works: each missing point becomes 0.4% corruption. Once corruption is full, the rest is paid in health (0.2 per point, half that with the Hollow Path active). A cast that leaves you below 10% Vril adds 1% corruption.

## The glyphs

**7 Forms, 48 Effects and 12 Modifiers.** Hover a glyph in game for its full description. *Source* is where it is learned; *tier* is the Path tier needed to cast it.

### Forms

| Form | Cost | Source | Does |
| --- | --- | --- | --- |
| **Self** | 2 | Shrine | The spell takes hold of you. |
| **Touch** | 1 | Shrine | The spell lands on what you touch, within reach: one ally, one enemy, or (for Light) a block. |
| **Projectile** | 6 | Shrine | The spell flies where you look. |
| **Ring** | 8 | Shrine | A pulse around you, at 70% strength on each target: helpful spells reach you and your allies, harmful ones everything else. |
| **Beam** | 3 | Shrine, tier 2 | Hold the spell on a line: it pulses every half second for up to 4 s at 35% strength a pulse, and costs 30% a pulse. |
| **Rune** | 5 | Shrine | Inscribes the spell on a block face; it goes off when something comes close, or after 60 s. |
| **Cone** | 7 | Relic | A 60° cone ahead of you, 6 blocks deep, at 80% on each target. Never touches you or allies. |

### Keeper Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Heal** | 1 | 18 | 3 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune | Mends wounds over a few seconds. |
| **Light** | 1 | 8 | 1 s | Shrine | Self, Touch, Projectile, Ring, Rune | A floating light for two minutes. |
| **Radiance** | 1 | 10 | 1 s | Shrine | Touch, Projectile, Beam, Cone | A shaft of clean light. 5 damage, 1.6× against what fears the light (the undead and the Hollowed); the target glows for 3 s. |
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
| **Shadowsight** | 1 | 8 | 10 s | Shrine | Self, Touch, Ring | See a little in the dark, as the Hollowed do, for 90 s; each spell level sees further into it, until level 10 sees as clearly as Night Vision. Cast on yourself or on those beside you. |
| **Shadowstep** | 1 | 12 | 10 s | Shrine | Self | Step into the shadows: for 1 s nothing can harm you, and you move 25% faster. Cast on yourself; cast again to step out early. |
| **Drain** | 2 | 20 | 2 s | Shrine | Touch, Projectile, Beam | Takes life and gives it to you. Darkens you a little. |
| **Fear** | 2 | 18 | 12 s | Shrine | Self, Projectile, Ring, Rune, Cone | Mobs flee and players are shaken. Inverted: Lure, mobs walk to the centre. |
| **Silence** | 2 | 18 | 20 s | Relic | Touch, Projectile, Rune | Players can't cast; mobs are muted. |
| **Blast** | 4 | 40 | 8 s | Shrine | Touch, Projectile, Ring, Beam, Rune, Cone | An explosion of raw Vril with strong knockback. It never breaks blocks. |
| **Hollow Step** | 4 | 16 | 4 s | Shrine | Self | Step through shadow to a dark spot up to 12 blocks ahead, even through thin walls. |
| **Thrall** | 4 | 30 | 1.5 min | Shrine | Touch, Projectile | A weakened mob fights for you for a while, mended to 65% of its health, then crumbles to ash. A failed binding costs no cooldown. |
| **Void Collapse** | 5 | 90 | 2 min | Faction | Projectile, Rune | Two seconds later, a sphere pulls everything in and tears at it. Scars your Vril. |

### Wayfarer Effects

| Effect | Tier | Cost | Cooldown | Source | Forms | Does |
| --- | --- | --- | --- | --- | --- | --- |
| **Dash** | 1 | 8 | 1.5 s | Shrine | Self | Throws you the way you look: a burst along the ground or a short hop up. |
| **Glide** | 1 | 10 | 5 s | Shrine | Self | Slows your fall to a drift for twenty seconds and spares you the landing. |
| **Satchel** | 1 | 6 | 0.5 s | Shrine | Self | Opens the Wayfarer's Satchel: 9 slots for each Wayfarer tier, 9 more at spell levels 5 and 10. Kept on death; closed to the Hollowing. |
| **Stride** | 1 | 8 | 10 s | Shrine | Self, Touch, Ring, Rune | Speed and step-up for the road. Inverted: Hobble. |
| **Windcut** | 1 | 8 | 1.5 s | Shrine | Touch, Projectile, Ring, Cone | The air you carry, sharpened. 4 damage, plus up to 6 more the faster you move: strongest straight out of a Dash or a Glide. |
| **Homeward** | 2 | 30 | 10 min | Shrine | Self | Carries you at once to your bed or respawn point, or the world spawn without one. Only within this world until level 10. |
| **Push** | 2 | 10 | 3 s | Shrine | Self, Touch, Projectile, Ring, Beam, Rune, Cone | On yourself a high leap; on others a shove that deals 2 damage. Inverted: Pull. |
| **Steed** | 2 | 20 | – | Shrine | Self | Calls a Vril stag under you, with no cooldown. It drinks your Vril while it runs and fades when you have none. Cast again to dismiss it. |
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
| **Truestrike** | 1 | 10 | 1 s | Shrine | Touch, Projectile, Beam | Knowing exactly where to strike. 5 damage that ignores armour, doubled against a Marked target, whose mark it renews. |
| **Far Eye** | 2 | 18 | 30 s | Shrine | Self | See from a waypoint or a shrine you kindled, while your body waits. |
| **Reveal** | 2 | 16 | 8 s | Shrine | Self, Touch, Projectile | Shows containers and spawners nearby, or what a chest or creature holds. Inverted: Conceal. |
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
| **Edge** | 2 | 12 | 15 s | Shrine | Self, Touch, Ring | Your weapon deals more damage for a while: melee hits and arrows alike. |

### Modifiers

| Modifier | Cost factor | Source | Does |
| --- | --- | --- | --- |
| **Delay** | ×0.8 | Relic | The spell takes effect 3 s after the cast. Cheaper for patience. |
| **Duration** | ×1.4 | Shrine | Lasting Effects last twice as long. |
| **Echo** | ×1.5 | Relic | The spell repeats once, a second later, at half strength. |
| **Focus** | ×0.75 | Shrine | Cheaper, quicker and weaker: cost, strength and cooldown ×0.75; area Forms at half radius. |
| **Invert** | ×1.2 | Shrine | Turns an Effect into its opposite. Forbidden: +1% corruption a cast. |
| **Leyline** | ×1 | Node | Draws on the line: cheaper the stronger the field, stronger at nodes. Refused off the lines. |
| **Linger** | ×1.7 | Shrine | Where the spell lands, a zone repeats it at 25% every second for 6 s. |
| **Power** | ×1.6 | Shrine | Strength ×1.75 for ×1.6 the Vril on a leyline or near a kindled shrine; elsewhere it still works, for ×2.4. |
| **Quicken** | ×1.5 | Relic | Halves the Effect's cooldown. |
| **Radius** | ×1.5 | Shrine | Ring, Rune and area Effects reach 75% farther. |
| **Range** | ×1.3 | Shrine | Touch reaches 9, bolts fly twice as fast, Beams reach 32, Sense twice as far. |
| **Split** | ×1.6 | Shrine | Three bolts in a fan, or a Beam that jumps to two more targets, each at half strength. |

## Spell levels and Mastery

**Spell levels** (Spell levels tab) raise each Form and Effect from 1 to 10 with experience. Reaching level N costs N levels (54 in all). Each level adds 3% strength, and **levels 5 and 10 each unlock a special**, listed on the tab.

**Mastery** (Mastery tab) gives a Form or Effect up to three ranks. Each rank is your choice of:

| Choice | Per rank |
| --- | --- |
| Strength | ×1.2 |
| Cooldown | ×0.7 |
| Cost | ×0.75 |

Ranks I, II and III cost 1, 2 and 3 **Insight** and need the Path at tier 1, 2 and 3. Insight comes from certain advancements and from tier-ups.

## Meditation

At a lit shrine, choose *Meditate* on the Rest tab, or crouch and use the shrine. It takes 3 seconds.

- Vril refills, and you gain 1 attunement once a day.
- Below 50% corruption it removes 25 points. From 50% it removes only 5, and never below 50%.
- You can meditate again after 2 minutes.
- Meditating on recent days raises the chance of a Guardian dream.

## Corruption

| Stage | From | Effect |
| --- | --- | --- |
| Touched | 25% | A purple veil and whispers. Hollow casts cost ×0.9 |
| Marked | 50% | Hollow casts ×0.8 cost and ×1.15 strength; Keeper casts cost ×1.1. Darker veil |
| Hollowing | 75% | Hollow ×0.65 cost and ×1.3 strength; Keeper ×1.25. Your own healing spells heal you half. The Satchel closes |
| Hollowed | 100% | **Burn-out:** Vril drops to 0 for 10 minutes, no casting or rituals, and the Hollowed leave you alone. Corruption falls to 90% |

**With the Hollow Path active you don't burn out.** Instead, from 75% every cast costs more, rising to ×1.5 at 100%.

**It comes from:** Hollow Effects (1.5× the figure in their data; Shadow +3%), Invert (+1%), Devour (+1% or +2%), casting short of Vril, strain, standing in Dead Vael Roots, and Hollowbone Shards.

**It goes down with:** meditation and the Cleanse Effect.

## Magic in dreams

Magic is mostly unavailable in the dream trials. Against the Guardian you can cast, at **0.3×** the usual Vril (1.3× in 2.0.5.2), and none regenerates while you dream.

## A first hour

1. Craft a **Spiritwood Staff** (a Vril crystal over two Spiritwood logs) and an **Offering Bowl** (planks around a crystal). Bring Diamonds or Raw Vael and 4 candles.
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

The creative menu also has a **Debug Wayshrine** (never runs out or goes dark, and its lessons draw from every glyph you don't know yet, whatever its usual source, Path, tier or standing) and a Relic Tablet for each glyph no shrine teaches.

## For developers

| Rule | Where |
| --- | --- |
| Capacity, regeneration, tiers, meditation, corruption, passives | `dev.agartha.vril.VrilBalance` |
| Glyph cost, strength, cooldown, Path, tier, source, Forms | `data/agartha/agartha/glyph/*.json` |
| The Kindling | `data/agartha/agartha/ritual/kindling.json`, `OfferingBowlBlockEntity` |
| Grammar | `SpellGrammar` |
| Casting, lessons, Paths, tiers, widening | `Spells` |
| Effects and Forms | `GlyphEffects`, `GlyphEvents`, `BeamChannels`, `Thralls` |
| Spell levels, Mastery, Insight | `SpellLevels`, `Mastery`, `Insight` |
| Passive Vril and Hunger | `PassiveVril` |
| Player state | `VrilData` |
| Shrine dialog | `Wayshrines`, `client.vril.WayshrineScreen` |
| Glyph wheel and HUD | `client.vril.GlyphWheelScreen`, `VrilHud` |

The server decides everything: clients send only glyph IDs, slot numbers and actions. After a balance change, run `./gradlew test`.
