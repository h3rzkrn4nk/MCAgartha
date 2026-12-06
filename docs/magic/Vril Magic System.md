# Vril Magic System

How magic works in Agartha as of `1.0.0.1-alpha-d`. The first part is for players and playtesters. [For developers](#for-developers) at the end lists where each rule lives in the code and data.

All numbers are first-pass solo balance and will change after the playtest. The design intent behind them is in [design document §6](../general/Agartha%20Design%20Document.md#6-vril-magic).

## Contents

1. [The short version](#the-short-version)
2. [Vril](#vril)
3. [The Vril field: leylines and shrines](#the-vril-field-leylines-and-shrines)
4. [Wayshrines and the Kindling](#wayshrines-and-the-kindling)
5. [The Wayshrine dialog](#the-wayshrine-dialog)
6. [Paths](#paths)
7. [Attunement and Path tiers](#attunement-and-path-tiers)
8. [Glyphs](#glyphs)
9. [Building and casting spells](#building-and-casting-spells)
10. [Saved spells](#saved-spells)
11. [Meditation](#meditation)
12. [Corruption](#corruption)
13. [A first hour, step by step](#a-first-hour-step-by-step)
14. [Debug commands](#debug-commands)
15. [For developers](#for-developers)

## The short version

- **Vril** is the energy that spells cost. You start with a maximum of 50. It has no ceiling. Every attunement point earned adds 0.1, and widening at a shrine adds 10.
- **Wayshrines** stand dormant at every leyline node in Agartha. Waking one with the **Kindling** ritual makes it the centre of your magic. A lit shrine lets you:
  - awaken a **Path**
  - buy Path **tiers**
  - learn **glyphs**
  - save **spells**
  - **meditate**
- **Paths** decide which glyphs you can use:
  - **Keeper**: light, healing, protection.
  - **Hollow**: shadow and drain. Strong, but it corrupts you.
  - **Wayfarer**: movement. Dash, Glide, a Vril-bound satchel and the Vril Steed.
  - You can follow more than one (the Seeker comes later).
- **Glyphs** are the words of a spell. You draw them on the **glyph wheel** (`C`) in order: Form, Effect, Modifiers. You cast with the **Spiritwood Staff**.
- **Attunement** comes from kindling shrines and meditating:
  - It raises your maximum Vril.
  - You spend it on lessons (10 each), on Path tiers (with experience levels), and on widening your maximum Vril.
- **Corruption** builds up from Hollow magic, from casting with too little Vril, and from standing in Dead Vael Roots. Meditation at a shrine cleanses it.

The loop: find a leyline node, kindle its shrine, then do **one** of these:

- learn a glyph (10 attunement): the shrine goes back to sleep
- widen your maximum Vril (rising attunement price): the shrine goes back to sleep
- awaken or deepen a Path
- rest

Then kindle again, or move on to the next node. Every shrine bears only 1 to 5 Kindlings in all, so sooner or later you move on.

## Vril

Vril is your mana. The meter sits above the hunger bar and appears once you have awakened a Path.

| | Value |
| --- | --- |
| Starting maximum | 50 (enough for the first Kindling's 30) |
| Per attunement point earned | +0.1, with no limit |
| Widening at a shrine | +10 each, as often as you can pay the rising attunement price (see [Widening your maximum Vril](#widening-your-maximum-vril)) |
| Highest maximum | None |
| Regeneration, anywhere (not on Hard) | 0.5 per second |
| Within 24 blocks of a lit Wayshrine | +0.9 per second (1.4 in all; 0.9 on Hard) |
| Within 4 blocks of a charged Vril crystal | +1.5 per second (2.0 in all; 1.5 on Hard), and it wears the crystal down |
| Refill | Completing a meditation refills Vril to full |
| Hollowbone Shard | +40 Vril (and corruption, see [Corruption](#corruption)) |

On **Hard**, Vril only comes back near a lit shrine or a charged Vril crystal; anywhere else it stays where it is. On the other difficulties it trickles back everywhere.

Shrines and crystals speed up regeneration. A leyline node is where a shrine stands, and it powers strong magic (the [Power modifier](#glyphs) is cheaper there, and rituals need it), but standing on one doesn't refill you.

Your maximum Vril counts every attunement point you have ever gained, not what you have left: spending attunement never lowers your maximum. The game only ever shows you the attunement you have **to spend**.

## The Vril field: leylines and shrines

The Vril field is a strength from 0 to 1 at every point of Agartha. Some magic checks it.

| Source | Field strength |
| --- | --- |
| Leyline (the glowing lines between nodes) | Up to 0.75 at the centre of a line, falling to 0 about 40 blocks either side |
| Leyline node (the stone ring and Vril well) | Up to 1 within 48 blocks |
| Within 24 blocks of a lit Wayshrine | 0.6 |
| Elsewhere, or outside Agartha | 0 |

The highest source counts. What the field does:

| Uses the field | Needs |
| --- | --- |
| The **Power** modifier | Works anywhere. At 0.3 or more (on a leyline, at a node, or near a lit shrine) it costs ×1.6; below that ×2.4 |
| Rituals with a minimum field | The ritual's own minimum (the Kindling has none, because a shrine always stands on a node) |
| Vril regeneration | Not the field: only the lit-shrine pocket and charged crystals count; leylines don't |

### Vril crystals run dry

A Vril crystal holds **4 charges** when it forms. Standing within 4 blocks of one while your Vril is below full draws on it: glyph motes fly from the crystal to you. Every **25 Vril** the crystal gives up costs it a charge (a chime), so a fresh crystal gives 100 Vril in all. At 0 it goes dark, with a breaking sound, and gives no more, and it no longer counts toward a ritual circle. Crystals don't refill.

Mining a crystal that has been drawn on keeps its charge on the item: placing it again does not restore it. A full crystal drops a plain Vril crystal that stacks as usual. Spent crystals still work as crafting ingredients and for staff repair.

Leyline nodes are found with `/agartha find leyline_node` in a test world. In survival, follow a line: the glow flora, laced trees and sparks run along it to the node.

**First visit to a node.** The first time you come within 48 blocks of each node, you get a message and a chime. Nodes teach no glyphs (Power is a shrine lesson) and give no attunement.

## Wayshrines and the Kindling

Every leyline node has a **Wayshrine**, a carved stone pillar that starts dormant. Using it (right-click) opens [the Wayshrine dialog](#the-wayshrine-dialog). A Wayshrine drops only when mined with a diamond or netherite pickaxe, and keeps its Kindling count when moved (see [How many Kindlings](#how-many-kindlings)).

### What you need

| Item | Recipe or source |
| --- | --- |
| **Spiritwood Staff** | A Vril crystal on top of two Spiritwood logs, in a column. It wears with use; see [The staff wears](#the-staff-wears) |
| **Offering Bowl** | Spiritwood planks around a Vril crystal: `P C P` over ` P ` |
| **An offering**: a Diamond **or** a Raw Vael | Diamond: vanilla. Raw Vael: mined from Vael ore, rare purplish veins in deep Agartha stone (needs a diamond pickaxe) |
| **4 candles** | Vanilla candles, any colour, lit |
| **1 Vril crystal** | The node's Vril well already has a crystal spire, which counts. It must still hold charge (see [Vril crystals run dry](#vril-crystals-run-dry)) |
| **30 Vril** | Spent when the ritual starts |

### Performing it

1. Place the Offering Bowl on top of the dormant Wayshrine.
2. Put the offering in the bowl: right-click the bowl with a Diamond or a Raw Vael. Either one works, and the dialog's checklist names both. Right-click with an empty hand to take it back, or left-click the bowl once to knock it out onto the ground. Neither works while the ritual runs.
3. Place 4 candles within 3 blocks of the bowl and light them.
4. Use the staff on the bowl (30 Vril and 5 staff durability). The ritual takes **5 seconds**: three arms of runes spiral in from the circle to the bowl, enchanting glyphs rise over it, and a chime rises in pitch each second.
5. Stay within 16 blocks and keep the candles lit until it ends. If the circle breaks or you walk away, the ritual falters in a cloud of smoke: **the offering burns** and the 30 Vril is spent.

The dormant shrine's dialog shows this as a live checklist (bowl, offering, candle pips, crystal pip, Vril) while you set it up.

### When it wakes

- The shrine lights up with a **burst**:
  - a tall pillar of light
  - rings of runes racing out across the circle
  - a fountain of sparks
  - a deep chime

  It shows from far off, so other players can see where a shrine was woken.
- You gain **+10 attunement**.
- The lit shrine gives off light, and everything within 24 blocks counts as a 0.6 Vril field.
- The Kindling **does not** awaken a Path on its own; you choose one in the dialog.

You can kindle the same shrine again later, after it has gone dormant. Each Kindling gives the +10 attunement again and costs a new offering.

### How many Kindlings

**Each shrine bears only so many Kindlings, ever: between 1 and 5, rolled at random for each shrine** the first time anyone uses it (opens its dialog or kindles it). After each Kindling the shrine tells you how many it can still bear, and its dialog header shows it (for example "Kindled · 3 Kindlings left"), so you see a shrine's limit before you spend an offering on it. Once a shrine has used its last Kindling and goes dormant (after a lesson, a widening or Extinguish), its stone cracks: it turns into an **Exhausted Wayshrine**, grey and cold for good, with ash and smoke. An Exhausted Wayshrine opens no dialog and answers no ritual ("This Wayshrine is spent."). Mined with a diamond pickaxe it drops as itself, for decoration or as a marker. Then find another node. The limit and the count are kept in the block: mining the shrine keeps both on the dropped item, and placing that item puts them back, so moving a shrine doesn't reset or reroll them.

## The Wayshrine dialog

Right-click a Wayshrine within 6 blocks. The dialog doesn't pause the game. The header shows the shrine's state and the Kindlings it has left ("Dormant · 2 Kindlings left"). Its buttons (Meditate, Extinguish, Awaken, Deepen, Widen, Learn, Leave) always sit at the bottom of the panel; a label too long for one line wraps and the button grows. On a short screen (for example GUI scale 4 at 1080p) the header shrinks to one line, and if the text still doesn't fit it scrolls with the mouse wheel, with a thin bar at the right edge. A **dormant** shrine shows only the Kindling checklist and the ritual's progress (or, with no Kindlings left, that it can bear no more). A **lit** shrine shows six tabs above the panel. Switch tabs with a click, or with `Tab` / `Shift`+`Tab`.

| Tab | What it does |
| --- | --- |
| **Rest** | Your Vril and corruption meters, the **Meditate** button (see [Meditation](#meditation)), and **Extinguish the flame**, which puts the shrine back to dormant (or exhausts it, after its last Kindling). It asks for a second click within 3 seconds, because relighting costs a new Kindling and offering |
| **Paths** | Keeper and Hollow, each with a description and its state. Awaken either one here |
| **Level up** | Your attunement to spend and experience levels; each awakened Path's next tier and its price, with a tick or a cross; and **Widen your well** (see [Widening your maximum Vril](#widening-your-maximum-vril)) |
| **Learn a glyph** | Every glyph you still have to learn, with the ones the next lesson can be marked (hover for details). A lesson costs 10 attunement and puts the shrine to sleep; see [Shrine lessons](#shrine-lessons) |
| **Inscribe spells** | Five saved-spell slots. See [Saved spells](#saved-spells) |
| **Progress** | Your whole journey at a glance; see below |

### The Progress tab

- **Attunement to spend**, with a bar that fills toward the next widening's price.
- **Vril**: current out of maximum, as a bar, with the number of widenings bought.
- **Keeper** and **Hollow**: dormant, or pips for the tiers reached.
- **Every glyph** in the game. The ones you know are bright; the others are dimmed. Hover an icon for:
  - its name, Path and tier, and what it does
  - for a glyph you don't know yet, where it comes from: a shrine lesson or a leyline node
- Counts of **shrines kindled** and **leyline nodes found**, and your **corruption**.
- A **next step** hint:
  - awaken a Path
  - raise a tier you can now afford
  - learn a glyph the flame can teach
  - gather the attunement and levels for the next tier
  - try the other Path
  - or that you have learned everything there is for now

## Paths

A Path is a tradition of Vril. Awakening one is what lets you use the staff at all. Before that, "The staff is only wood to you."

| Path | Theme | Glyphs | Cost to you |
| --- | --- | --- | --- |
| **Keeper** | Light, healing, protection | Light, Heal (tier 1); Ward (tier 2) | None beyond Vril |
| **Hollow** | Shadow and life-drain | Shadow (tier 1); Drain (tier 2) | Every Hollow cast adds corruption |
| **Wayfarer** | Movement and travel | Dash, Glide, Satchel (tier 1); Steed (tier 2) | None beyond Vril. All four are Self-only |

- **Awakening.** Open a lit shrine's **Paths** tab and choose *Awaken the Keeper Path*, *Awaken the Hollow Path* or *Awaken the Wayfarer Path* at the bottom of the panel. It's free and doesn't put the shrine to sleep. A new Path starts at **tier 1**. The Kindling itself awakens nothing; the Paths tab explains this too.
- **You start with no glyphs.** Awakening teaches nothing by itself; every Form and Effect is a [shrine lesson](#shrine-lessons). Your first two lessons always add up to a castable spell (a Form, then an Effect).
- **More than one Path.** One player can awaken several and use glyphs from each. Their tiers are separate.
- **Hollowbone Shards** (about 1 in 25 Dead Vael Roots in the Understory, Ominous Woods and Sadistic Swamp) don't awaken the Hollow. Using one breaks it for +40 Vril and +10% corruption.

## Attunement and Path tiers

**Attunement** is how deeply you are tuned to Vril.

| Source | Attunement |
| --- | --- |
| Completing a Kindling | +10 each time |
| Meditating at a lit Wayshrine | +1, at most once per in-game day (20 minutes) |
| Killing a corrupted mob | Low amount; disabled for Hollow-path players |
| Visiting a leyline node | none |

Attunement is tracked two ways:

- Every point you gain adds 0.1 to maximum Vril and keeps contributing after you spend it.
- What you see everywhere (Level up tab, Progress tab, `/agartha vril info`) is your attunement **to spend**: what you've gained minus what you've paid for lessons, tiers and widenings.

**Tiers** are bought on the **Level up** tab with *both* attunement and vanilla experience levels:

| Tier | Name | Price | Unlocks |
| --- | --- | --- | --- |
| 1 | Awakened | Free, on awakening | Keeper: Light, Heal. Hollow: Shadow. Wayfarer: Dash, Glide, Satchel (9 slots) |
| 2 | Practiced | 30 attunement + 10 experience levels | Keeper: Ward. Hollow: Drain. Wayfarer: Steed, Satchel 18 slots |
| 3 | Adept | Unlocked by the Threshold Fragment quest and Guardian victory | Keeper: group blessing and cleanse; Seeker: shrine portals; Wayfarer: hover; Hollow: raw blast |
| 4 | Master | Complete the post-Guardian faction choice | Keeper: rekindle shrine; Seeker: true map; Wayfarer: leyline rift hop; Hollow: Void collapse |

The prototype stops at tier 2. In the full progression, tiers 3 and 4 are locked behind [Beyond the Threshold](../general/Agartha%20Design%20Document.md#11-quests-and-npcs). A rare **Threshold Fragment** from corrupted elite mobs starts the quest. The Atlantis observatory reveals the Astral Realm route, and the **Guardian of the Threshold** must be defeated there before tier 3 can be learned. Completing the faction-specific choice after the fight unlocks tier 4. In creative mode tiers are free.

The fragment is a quest key, not a normal attunement source. Its low drop rate should make the discovery feel special without requiring a grind: exploration, the explorer journals and the Atlantis archive all provide alternate clues toward the same quest.

What it takes: every Kindling gives 10 attunement and every lesson costs 10, so a Kindling spent on a lesson leaves you even. Tier 2 (30 attunement and ten levels) takes three Kindlings that you don't spend on lessons, or daily meditation. The 10 attunement from each Kindling also adds 1 to maximum Vril. With 1 to 5 Kindlings per shrine (3 on average), growing means moving between shrines.

### Widening your maximum Vril

The **Level up** tab also offers **Widen your well**: spend attunement alone for **+10 maximum Vril**. The price rises by 5 with each widening (10, 15, 20, 25 …), with no last one: maximum Vril has no ceiling. The shrine pours its light into you and **goes dormant**, as after a lesson, so the button asks for a second click within 3 seconds. Widenings count on top of earned attunement and are never lost. In creative mode they're free.

## Glyphs

A glyph is one word of a spell. There are three kinds:

| Kind | Role | Rule |
| --- | --- | --- |
| **Form** | How the spell travels | Always first; exactly one |
| **Effect** | What it does | Second; exactly one |
| **Modifier** | Changes cost and strength | After the Effect; up to two, each different |

### The glyphs

| Glyph | Kind | Path, tier | Learned | Cost | Does | Cooldown | Corruption |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Self** | Form | any | Shrine lesson | 2 | Targets you | – | – |
| **Projectile** | Form | any | Shrine lesson | 6 | A straight bolt (30 ticks of flight); the effect lands on what it hits | – | – |
| **Light** | Effect | Keeper 1 | Shrine lesson | 8 | On Self: a light follows you for 120 s (the *Lantern Glow* effect). As a bolt: a fixed light where it lands | 1 s | – |
| **Heal** | Effect | Keeper 1 | Shrine lesson | 18 | Heals 4 health over 5 s (the *Mending* effect: 1 health every 1.25 s). As a bolt: heals what it hits | 3 s | – |
| **Ward** | Effect | Keeper 2 | Shrine lesson | 22 | Damage taken ×0.75 for 30 s. On Self: you and allies within 4 blocks (other players not on an opposing team, and your own tamed animals). As a bolt: what it hits | 10 s | – |
| **Shadow** | Effect | Hollow 1 | Shrine lesson | 14 | 9 magic damage. **Projectile only** | 1 s | +2% |
| **Drain** | Effect | Hollow 2 | Shrine lesson | 20 | 6 damage, and heals you for what it dealt. **Projectile only** | 2 s | +3.5% |
| **Dash** | Effect | Wayfarer 1 | Shrine lesson | 8 | Throws you the way you look at 1.3 blocks a tick (with Power 2.2, the most), climbing at most 0.9. Works in the air. **Self only** | 1.5 s | – |
| **Glide** | Effect | Wayfarer 1 | Shrine lesson | 10 | For 20 s (with Power 35 s) you fall at most 0.12 blocks a tick, drift the way you look and are spared the landing. **Self only** | 5 s | – |
| **Satchel** | Effect | Wayfarer 1 | Shrine lesson | 6 | Opens the **Wayfarer's Satchel**, your own pack: 9 slots at Wayfarer tier 1, 18 at tier 2. Kept on death; holds only what a bundle could (no shulker boxes). Closes at corruption stage Hollowing. **Self only** | 0.5 s | – |
| **Steed** | Effect | Wayfarer 2 | Shrine lesson | 20 | Calls a **Vril Steed** under you, a fast stag of light (speed 0.4) only you ride. After a jump or a drop of more than a block it glides, sinking at most 0.1 blocks a tick while you steer, and lands without fall damage. It drinks 0.4 Vril a second and fades when you run dry, go more than 48 blocks from it, leave or die. Casting Steed again while it is out only sends it away: no Vril, no cooldown. Never kept in the world, so it can't be lost. **Self only** | 5 s | – |
| **Power** | Modifier | any | Shrine lesson | ×1.6 | Strength ×1.75 (more healing, damage, light time or ward time) anywhere. The cost is ×1.6 in a Vril field of 0.3 or more, and ×2.4 (half as much again) outside one | – | – |

### Shrine lessons

The **Learn a glyph** tab of a lit shrine:

- **What it offers.** Every glyph you don't know yet from the Paths you have awakened, at **any tier**, plus the Forms (Self, Projectile) and the Power modifier, which belong to no Path. Each shows as an icon; hover for details.
- **Your first spell comes first.** You start with no glyphs, so the first lessons are guided:
  1. While you know no Form, the lesson is a Form that works with one of your Paths' Effects. A Hollow-only player gets Projectile, because Shadow and Drain can't be cast on Self; a Wayfarer-only player gets Self.
  2. While you know no Effect you could cast with your Forms, the lesson is one: Light or Heal for the Keeper, Shadow for the Hollow, Dash, Glide or Satchel for the Wayfarer. Tier 2 Effects don't count until you buy the tier.
  3. After that, any glyph on offer, at random.

  The tab shows every glyph you still have to learn; the ones the next lesson can be are bright and underlined, the rest dimmed (hover: "Comes after your first Form and Effect").
- **Tier-locked glyphs.** Glyphs above your current tier are dimmed. You can learn them now, but you can't cast them until you buy the tier.
- **Learning.** Choose *Learn a glyph (10 attunement)*. It costs **10 attunement to spend** (free in creative); without it the button is greyed out. The flame picks one of the marked glyphs **at random** and teaches it to you.
- **The shrine goes dormant.** It goes dark with smoke and needs a new Kindling, with a new offering, before it will do anything else.
- **Glyph scrolls.** Vael caches at Wayshrine sites sometimes hold a **Glyph Scroll**, and Elder Ilsa gives one the first time you tell her you have awakened a Path. Using a scroll teaches a glyph exactly as a lesson would, but costs no attunement and puts no shrine to sleep. It needs an awakened Path; with nothing left to learn, the scroll stays whole.
- **Nothing left to teach.** When you know everything your Paths offer, the tab says so and the button is greyed out.

## Building and casting spells

### The glyph wheel

Press `C` (rebind it in Controls → Agartha: Vril). The game keeps running.

- **Hold `C`**, hover glyphs, release: the spell you drew is bound.
- **Tap `C`**: the wheel stays open. Left-click adds a glyph, right-click undoes the last one, and Enter or a click on the centre confirms. Esc cancels.
- The wheel steps through **Form → Effect → Modifiers**. Glyphs that don't fit the current step are greyed out, and so are Effects that won't bind with the chosen Form (Shadow and Drain with Self). Hover a glyph for its name, description and cost.
- **`1`–`5`** binds a [saved spell](#saved-spells) and closes the wheel.

The bound spell's glyphs show beside the hotbar, on the side away from the offhand slot. A cooldown sweep (for that spell's Effect) and a no-Vril marker show on them.

### Casting

Hold the **Spiritwood Staff** and use it (right-click). The server checks, in order:

1. You have awakened a Path.
2. A spell is bound, and it still follows the grammar with glyphs you know.
3. Your Path is deep enough for every glyph in it.
4. The spell's **Effect** is off cooldown. Only Effects cool down; Forms and modifiers don't. So spells with different Effects can be cast back to back (for example Self + Heal right after Projectile + Shadow, or from quick-cast keys), and only recasting the same Effect waits.
5. You have the Vril, or can pay the rest in corruption. The cost depends on where you stand if the spell has Power; the glyph wheel shows both costs, "Vril 48 here (32 on a leyline)".

If any check fails you get a short message and nothing is spent.

**Casting on too little Vril.** When you're short, the spell still goes off: it takes all the Vril you have, and every missing point becomes **0.4% corruption** (25 short = +10%), with a soul sound and the message "Short of Vril: the spell takes 25 from you, as corruption." The no-Vril marker on the HUD now warns of this. When corruption is at its cap (just under 50%) and can't take the rest, the rest is paid in **health** instead: 0.2 damage per missing Vril (25 short = 5 damage, two and a half hearts), with "Short of Vril, and corruption can hold no more: the spell takes 25 from your body." It can kill you.

### The staff wears

The Spiritwood Staff has **250 durability**. Each successful cast takes 1, and starting a ritual takes 5; refused casts cost nothing. At 0 it breaks. Repair it in an anvil with **Vril crystal**, or combine two staffs. It takes Unbreaking and Mending. In creative mode it doesn't wear.

**Cost** = the sum of the glyphs' costs × every modifier's cost multiplier, × 1.5 more for Power outside a Vril field.

**Strength** = the effect's base × every modifier's strength multiplier.

**Cooldown** = the Effect's own cooldown, at least 0.5 s, on that Effect only.

Examples:

| Spell | Cost | Result |
| --- | --- | --- |
| Self + Light | 2 + 8 = **10** | Light follows you for 120 s |
| Projectile + Light | 6 + 8 = **14** | A fixed light where the bolt lands |
| Self + Heal | 2 + 18 = **20** | 4 health over 5 s |
| Self + Heal + Power | (2 + 18) × 1.6 = **32** in a field, × 2.4 = **48** outside | 7 health over about 9 s |
| Self + Ward | 2 + 22 = **24** | You and allies within 4 blocks take ×0.75 damage for 30 s |
| Projectile + Shadow | 6 + 14 = **20** | 9 damage, +2% corruption |
| Projectile + Shadow + Power | (6 + 14) × 1.6 = **32** in a field, × 2.4 = **48** outside | 10.5 damage, +2% corruption |
| Projectile + Drain | 6 + 20 = **26** | 4 damage and 4 health back, +3.5% corruption |

**Strain.** A cast that leaves you below **10%** of your maximum Vril adds **+1% corruption**, whatever the Path. Don't run your meter dry.

### Spell effects in the inventory

Lasting spell effects show in the inventory with their time left, like potion effects:

| Effect | From |
| --- | --- |
| Lantern Glow | Self + Light. It ends early if the light is removed, and recasting resets it |
| Mending | Heal |
| Ward | Ward |

## Saved spells

You have **five slots** for spells you use often.

- **Save** at a lit Wayshrine, on the **Inscribe spells** tab, within 6 blocks of the shrine:
  - Bind the spell on the wheel first.
  - Then press `1`–`5`, or click a slot, to save it there.
  - `Ctrl`+`1`–`5`, or a right-click, clears a slot.
  - With no spell bound, the slots refuse and tell you why.
- **Use** anywhere: open the glyph wheel and press `1`–`5`, or click a slot in its *Saved spells* column. The spell is bound and the wheel closes.
- **Quick cast** without the wheel: Options → Controls → Key Binds → *Agartha: Vril* has *Quick Cast: Saved Spell 1*–*5*, unbound by default. Bind a key, hold a Spiritwood Staff in either hand, and press it: the saved spell is cast at once. Your bound spell doesn't change. Quick casts follow the same checks and costs and wear the staff like any cast. Cooldowns belong to each Effect, so two saved spells with different Effects can be quick-cast back to back.

Saved spells are per player and survive death and rejoining. A saved spell is checked like any other when you cast it. If you lose a glyph, or a datapack changes one, the cast is refused and the slot stays as it was.

## Meditation

Rest at a **lit** Wayshrine:

- **From the dialog.** On the **Rest** tab, choose *Meditate*, then keep the dialog open and stay within reach. The tab shows a progress bar.
- **By crouching.** Crouch and use the shrine (with anything or nothing in your hand), then stay within 2.5 blocks.

It takes **3 seconds**:

- A chime starts it.
- **Runes spiral in** around you, closing tighter as the meditation deepens.
- A **stream of light** arcs from the shrine's flame into you.
- A chime **rises in pitch** each second.
- At the end, a ring of light **bursts outward**.

When it completes:

| | |
| --- | --- |
| Vril | Refilled to full |
| Corruption | −25 points (one stage) |
| Attunement | +1, at most once per in-game day |
| Cooldown | 2 minutes before the next meditation; the Meditate button shows "Rested" with a countdown |

Closing the dialog early, walking away, or the shrine going dark breaks the meditation, with no reward.

## Corruption

Corruption runs from 0% to 100%, in four stages. The prototype builds only the first stage and **caps corruption just below 50%**.

| Stage | From | In the prototype |
| --- | --- | --- |
| Clean | 0% | – |
| **Touched** | 25% | A dim purple veil that breathes (about 5 seconds a cycle) at the screen edges, heavier toward 49%, and whispers every 30–90 seconds |
| Marked | 50% | Not reachable yet |
| Hollowing | 75% | Not reachable yet |
| Hollowed | 100% | Not reachable yet |

Where it comes from:

| Source | Corruption |
| --- | --- |
| Shadow cast | +2% |
| Drain cast | +3.5% |
| Any cast that leaves you below 10% Vril | +1% |
| Casting short of Vril | +0.4% per missing Vril |
| Standing in Dead Vael Roots (survival) | +1% every 2 seconds per root; each root crumbles after 8 (+8%) |
| Hollowbone Shard | +10% |

Where it goes: each **meditation** removes 25 points. Nothing else lowers it in the prototype.

The corruption meter appears beside the Vril meter once you have any. The overlay and whispers can be turned off in the Agartha client config (`corruption_effects`); the meter stays.

## A first hour, step by step

1. **Gear up.** Craft a Spiritwood Staff and an Offering Bowl. Bring a few Diamonds (or Raw Vael) and 4 candles with flint and steel. On your first arrival, **Elder Ilsa** waits beside the hub Maw: talk to her for the chapter "The Keepers" (journal on `J`). The cache at a Vael Wayshrine site holds Raw Vael, candles and Deepwheat, often a Vril crystal and sometimes a Glyph Scroll. Feed the Deepwheat to a spirit deer and it leads you to the next site.
2. **Find a node.** Follow a leyline in Agartha to its stone ring and Vril well. The dormant Wayshrine stands there. You get a message for your first node.
3. **First Kindling.** Set it up as in [Performing it](#performing-it). You start with 50 Vril, and the ritual costs 30. The shrine bursts into light, and you have 10 attunement.
4. **Awaken.** Open the dialog (**Paths** tab) and awaken the Keeper, the Hollow, the Wayfarer, or several. The Vril meter appears. You know no glyphs yet.
5. **First lesson.** On the **Learn a glyph** tab, take a lesson: a Form. The shrine goes dark.
6. **Rekindle, second lesson.** Kindle it again (+10 attunement, 10 to spend again) and take the next lesson: an Effect you can cast with that Form. If the shrine's header said it had only one Kindling, move to the next node first.
7. **Cast.** Hold `C`, draw your Form → your Effect (Self → Light, or Projectile → Shadow), and use the staff. Each further Kindling gives +10 attunement; a lesson costs 10.
8. **Tier 2.** With 30 attunement to spend and 10 levels, deepen a Path on **Level up**. Ward or Drain becomes castable once learned. Spare attunement can also widen your maximum Vril.
9. **Save your favourites** on **Inscribe spells**, and bind them anywhere with `C` then `1`–`5`.
10. **Check the Progress tab** whenever you are at a shrine. It says what to do next.

## Debug commands

All under `/agartha vril`. They need operator permission and act on yourself.

| Command | Does |
| --- | --- |
| `info` | Vril and maximum, attunement to spend, widenings, tiers, corruption and its stage, glyph count, nodes found, kindlings and how many different shrines they were at, the bound spell |
| `fill` | Refills Vril and clears every Effect's cooldown |
| `vril <n>` | Sets maximum Vril to `n` and fills current Vril to the new maximum for testing |
| `attunement <n>` | Sets attunement to spend to `n`. Previously spent points still count toward maximum Vril at 0.1 per point. |
| `awaken <keeper\|hollow\|wayfarer>` | Awakens a Path without a shrine |
| `tier <keeper\|hollow\|wayfarer> <0..2>` | Sets a Path's tier (0 makes it dormant) |
| `corruption <percent 0..49>` | Sets corruption in percent and updates the Touched state |
| `learn_all` | Teaches every glyph |
| `reset` | Clears all Vril data, including which Wayshrines you kindled (so "Three Flames" counts from zero) |
| `node` | Shows the nearest leyline node |

`/agartha find leyline_node` and `/agartha tp leyline_node` find the nearest node. `/agartha npc ilsa` moves Elder Ilsa's home to where you stand (in Agartha), and `/agartha npc place <profile>` places a Vael NPC where you stand.

## For developers

| Rule | Where |
| --- | --- |
| Capacity, regeneration, tier prices, meditation, corruption cap and strain, Power field and its off-field cost (`WEAK_FIELD_COST_MULTIPLIER`), shrine pocket | `dev.agartha.vril.VrilBalance` |
| Glyph costs, strengths, cooldowns, Paths, tiers, sources, allowed forms, icons | `data/agartha/agartha/glyph/*.json` (`agartha:glyph` registry, synced to clients) |
| Kindling offering, circle, Vril cost, duration, attunement | `data/agartha/agartha/ritual/kindling.json` (`agartha:ritual` registry, server only) |
| Spell grammar, cost, strength and cooldown (the Effect's only) | `dev.agartha.vril.SpellGrammar` |
| Casting (overdraw into corruption, then health), effects, awakening, tiers, lessons, widening, saved spells | `dev.agartha.vril.Spells` |
| Wayfarer numbers: dash speed and climb, glide fall and drift, satchel slots and closing stage, steed speed, glide, upkeep and leash, Skiff call cost | `DASH_*`, `GLIDE_*`, `SATCHEL_*`, `STEED_*`, `SKIFF_CALL_COST` in `VrilBalance`; `dev.agartha.vril.Satchel`, `dev.agartha.entity.VrilSteed` |
| Glyph scrolls | `Spells.learnFromScroll`, `dev.agartha.item.GlyphScrollItem` |
| Player state (attached, copied on death, synced to its owner; per-Effect cooldowns are synced but not saved) | `dev.agartha.vril.VrilData` |
| Regeneration (difficulty, shrine pocket, crystal draw), node visits, meditation and its particles, corruption effect | `dev.agartha.vril.VrilEvents` |
| The field (`strength` for Power and rituals; `nearKindledShrine` for regeneration) | `dev.agartha.vril.VrilField` |
| Crystal charge, light and draining (`charge` 0–4; the loot table copies it) | `dev.agartha.vril.VrilCrystalBlock` |
| Shrine Kindling count and limit (`kindlings` 0–5, `limit` 0–5 with 0 = not rolled yet; the loot table copies both) | `dev.agartha.vril.WayshrineBlock` (`rolled`), `MIN_/MAX_KINDLINGS_PER_SHRINE` in `VrilBalance` |
| Lesson price, widening price and size, overdraw corruption and damage, Dead Vael Roots corruption | `LESSON_ATTUNEMENT`, `wideningCost`, `VRIL_PER_WIDENING`, `OVERDRAW_CORRUPTION_PER_VRIL`, `OVERDRAW_DAMAGE_PER_VRIL`, `overdraw`, `ROOT_*` in `VrilBalance`; roots in `dev.agartha.vril.DeadVaelRootsBlock` |
| Exhausted Wayshrine (a shrine with no Kindlings left, once dormant) | `dev.agartha.vril.ExhaustedWayshrineBlock`, `Wayshrines.exhaust` |
| Ritual run, circle check, Kindling burst | `dev.agartha.vril.OfferingBowlBlockEntity` |
| Shrine dialog, server side (status and actions) | `dev.agartha.vril.Wayshrines`, `WayshrineStatusPayload`, `WayshrineActionPayload`, `SaveSpellPayload` |
| Shrine dialog, client | `dev.agartha.client.vril.WayshrineScreen` |
| Glyph wheel, HUD, overlay | `dev.agartha.client.vril.GlyphWheelScreen`, `VrilHud` |

Rules the code keeps:

- **The server decides everything.**
  - The wheel and the dialog send only glyph IDs, a slot number, or an action with a Path.
  - The server re-checks grammar, knowledge, tier, field, cooldown, Vril, shrine state and reach.
- **A new glyph is data only**:
  - add a JSON file
  - add its icon under `textures/gui/sprites/glyph/`
  - add `glyph.agartha.<name>` and `.desc` to the lang file
  - and, for a new effect, add a case in `Spells`

  `learned_from` is one of `awakening` (granted with a player's first Path; no shipped glyph uses it now), `shrine` or `leyline_node`. A `shrine` glyph with a Path needs a tier of at least 1; one without a Path is taught to anyone with a Path. The first-spell guidance is `Spells.lessonPool`.
- **Balance changes** go in `VrilBalance` or the JSON files. Then rerun `./gradlew test`: `VrilBalanceTest` and `GlyphDataTest` pin the values and the shipped data.
