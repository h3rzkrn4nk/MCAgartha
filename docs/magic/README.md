# Magic

Vril magic in Agartha: what ships today, and the full system planned for roadmap phase 6.

## Documents

| Document | For | What it covers |
| --- | --- | --- |
| [Vril Magic System](Vril%20Magic%20System.md) | Players, playtesters | The player guide to the **shipped** prototype (`1.0.0.1-alpha-d`): every rule and number as it is in game today |
| [Core Mechanics](Core%20Mechanics.md) | Design | The full rules: Vril, the field, spell grammar, Forms, cost and strength formulas, targeting, channelling, overdraw, faction cost, endings |
| [Shrines](Shrines.md) | Design | The four faction shrines (Wayshrine, Hollow Altar, Waystone, Star Lens): where they stand, how each is woken, what each teaches, worldgen |
| [Glyph Compendium](Glyph%20Compendium.md) | Design | All 61 glyphs, including 12 relics found only as loot: what each does with every Form, cost, cooldown, corruption, source, mastery perks, inversions, binding table, sample spells, icons |
| [Paths and Progression](Paths%20and%20Progression.md) | Design | The four Paths, tiers 1–4 and their prices, passives, the two-Path limit, attunement, Insight and glyph mastery, faction standing, pacing |
| [Rituals](Rituals.md) | Design | Kindling and the other shrines' wakings, Cleansing, Binding, Rain, Return, Sigil-making, Rekindling, Unlearning, the chant, ritual data |
| [Corruption](Corruption.md) | Design | All four stages, sources, cures, the Hollow Path's relationship to corruption, the corruption field, presentation |
| [Focuses and Items](Focuses%20and%20Items.md) | Design | Staff, Rod, Moonglass Staff, Gauntlet; Glyph Scrolls, Chisel and Fragments; Relic Tablets and where relics are found; Vril Lantern; brews and Vril foods; Skiff diving; Hollowbone items |
| [Implementation Plan](Implementation%20Plan.md) | Developers | Codec and code changes, player state, UI, milestones 6.0–6.11, debug commands, tests, open questions |

Related elsewhere: [design document §6](../general/Agartha%20Design%20Document.md#6-vril-magic) (the original design intent), the [magic playtest](../testing/agartha-magic-prototype-playtest.md), [Corrupted Mobs](../mobs/Corrupted%20Mobs.md), and the [Guardian of the Threshold](../bosses/Guardian%20of%20the%20Threshold.md), who gates tier 3.

## The system in one page

**Vril** is the energy spells cost: a meter that starts at 50, grows with attunement and widening, and refills slowly anywhere (not on Hard), faster at lit Wayshrines and charged Vril crystals.

**Spells are sentences of glyphs:** one **Form** (how it travels: Self, Touch, Projectile, Ring, Beam, Rune, and the relic Cone), one **Effect** (what it does), then up to two **Modifiers** (three with a Moonglass Staff) that change cost and strength: Power, Focus, Duration, Radius, Range, Linger, Split, Invert, Leyline, and the relics Echo, Delay and Quicken. You draw them on the glyph wheel and cast with a focus.

**Four Paths** decide which Effects you can learn. You can keep two active at once. *Italic* glyphs are relics:

| Path | Tier 1 | Tier 2 | Tier 3 | Tier 4 |
| --- | --- | --- | --- | --- |
| Keeper | Light, Heal | Ward, Restore, Grow, Barrier | Cleanse, Bless, *Last Light* ² | Dawn, and the Rekindling ritual |
| Hollow | Shadow, Devour | Drain, Fear, *Silence* ² | Blast, Hollow Step, Thrall | Void Collapse |
| Wayfarer | Dash, Glide, Satchel, Stride | Steed, Push, *Waterstride* ² | Hover, Recall | Rift |
| Seeker | Sense, Mark, *Remembrance* | Reveal, Far Eye | Gate, Dispel | Truesight |

Plus Pathless **Edge** (a weapon imbue) and the Pathless relics *Frost*, *Ember*, *Tidebreath* and *Slumber* ².

**Releases:** **1.0**, the first release, ships 55 glyphs: every core glyph and 6 relics. **2.0** adds the last 6 relics for all 61; ² marks them. See [Release targets](Glyph%20Compendium.md#release-targets).

**Each faction has its own shrine**, and a shrine only teaches its own faction's glyphs: the Keepers' **Wayshrine** at every leyline node, the Hollowed's **Hollow Altar** in the dark biomes, the Wayfarers' **Waystone** on the roads, and the Seekers' **Star Lens** at their camps. **Relic glyphs** are never taught at all: they are found as Relic Tablets in chests, ruins and boss drops.

**Progress** runs on three currencies: **attunement** (Kindlings, meditation, quests) for lessons, tiers and maximum Vril; **experience levels** for tiers; and scarce **Insight** (quests and bosses) for glyph **mastery** ranks that specialise how each glyph works. Tier 3 needs the Astral Core from the Guardian of the Threshold; tier 4 comes from the faction choice after it, in one Path only.

**The leylines** make strong magic cheap: Power and the Leyline modifier cost far less on a line or at a node, and rituals need the field.

**Rituals** are the large workings: candles, crystals and an offering in a bowl, powered by the field. The Kindling wakes Wayshrines; others cleanse corruption, bind spirits and steeds, call Vril rain, open Dream Doors, make Turning Sigils, rekindle exhausted shrines and reset mastery.

**Corruption** builds up from Hollow magic, inverted spells, overdrawing and Hollowed places. Four stages (Touched, Marked, Hollowing, Hollowed) change how the world treats you, make Hollow magic stronger and cheaper the deeper you go (down to ×0.65 cost at Hollowing) and Keeper magic dearer, and at 100% burn out your Vril for ten minutes. Meditation, mist tea, Cleanse and the Cleansing ritual bring it down.

## Status

| Part | Status |
| --- | --- |
| Vril, regeneration, crystals, widening | Shipped |
| 12 glyphs: Self, Projectile, Light, Heal, Ward, Shadow, Drain, Dash, Glide, Satchel, Steed, Power | Shipped |
| Keeper, Hollow and Wayfarer to tier 2 | Shipped |
| Kindling ritual, Wayshrine dialog, meditation, saved spells, quick cast | Shipped |
| Corruption stage 1 (Touched), capped below 50% | Shipped |
| 43 more glyphs for the 1.0 set of 55 (6 of them relics), Seeker Path, tiers 3–4, two-Path limit, mastery, standing | Planned for 1.0 (phase 6) |
| The last 6 relics | Planned for 2.0 |
| Hollow Altar, Waystone and Star Lens shrines | Planned (phase 6) |
| Ten new rituals (three shrine wakings and seven others), corruption stages 2–4, new focuses and items | Planned (phase 6) |

Where this folder and [design document §6](../general/Agartha%20Design%20Document.md#6-vril-magic) disagree, this folder is the newer design. The [Implementation Plan's open questions](Implementation%20Plan.md#open-questions) list the decisions it makes that §6 left open.
