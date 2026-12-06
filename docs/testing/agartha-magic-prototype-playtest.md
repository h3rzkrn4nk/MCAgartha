# Magic prototype playtest (phase 4)

Use this checklist to test the Vril magic prototype in game and to run its first solo-balance
pass. Unit tests and a headless server boot already cover the glyph grammar, balance formulas,
data files and registry loading. They cannot show the glyph wheel, the HUD, particles, sound,
or how the numbers feel in play. The [design document](../general/Agartha%20Design%20Document.md#phase-4-prototype-implemented-020-alpha)
lists every glyph and balance value.

## Set up

- [x] 1. Use one fixed build and a **new survival world with cheats enabled**. Switch game modes with
  `/gamemode`. Creative makes spells and rituals free and hides the Vril meters, so test costs,
  meters and corruption in survival.
- [x] 2. Enter Agartha with `/agartha tp`. Run `/agartha vril node` for the nearest leyline node's
  X/Z coordinates. Travel there with `/tp`. The node has a standing-stone ring around a Vril
  well with a crystal spire, and a dormant Wayshrine 3 blocks east of the well.
- [ ] 3. Fetch the test items: Spiritwood Staff, Offering Bowl, a few Diamonds or Raw Vael, 4 candles,
  a flint and steel, and a Hollowbone Shard. Craft the staff and bowl once in survival to check their
  recipes. Test on **Normal** unless a row says otherwise.
- [x] 4. `/agartha vril info` prints the full state at any time. `/agartha vril reset` starts again
  from nothing.

## Checklist

Fill each row's **Check** cell with **Pass**, **Fail** or **Not tested**, and add a note for anything that feels off.

Rows that passed in the last round have been removed; every row left is new, or changed after that round (alpha-0.2.1-dev). Earlier notes that led to a change are listed under [Changes from the last round](#changes-from-the-last-round).

### Awakening and Kindling

| # | Do this | Expect | Check |
| --- | --- | --- | --- |
| 2 | Right-click the dormant Wayshrine, again after steps 3 and 6 | The Wayshrine dialog opens (parchment panel, shrine portrait, "Dormant · N Kindlings left", N from 1 to 5). Its Kindling checklist updates live: bowl, offering (Diamond / Raw Vael, with both icons), candle and crystal pips, and the Vril cost, each with a tick or a cross. Esc or Leave closes it | pass |
| 3 | Place the bowl on the Wayshrine, then put a Diamond in it (right-click with it) | The Diamond lies flat in the bowl. Right-clicking with an empty hand takes it back; left-clicking the bowl once knocks it out onto the ground | pass |
| 6 | Place 4 candles within 3 blocks of the bowl and light them (the well's crystal spire counts as the Vril crystal). Start the Kindling, then put out a candle or walk more than 16 blocks away before it ends | "The ritual falters: …" with a heavy cloud of smoke and an extinguish hiss. **The offering burns** (the bowl is empty), and the 30 Vril and 5 staff durability are spent | pass |
| 7 | Put in a new offering, light the candles again and use the staff on the bowl. Stay close | For 5 seconds three arms of runes spiral in from the circle to the bowl (each rune lasts a few seconds and drifts up), with enchanting glyphs over the bowl and a chime that rises each second. Then the shrine lights up with a burst: a tall pillar of light, rune rings racing outward, a fountain of sparks and motes, and a deep chime, visible from 30+ blocks away. "Kindlings this shrine can still bear: N." No Path awakens. The dialog shows six tabs: Rest, Paths, Level up, Learn a glyph, Inscribe spells, Progress (click, or `Tab` / `Shift`+`Tab`) | pass |
| 8 | After a fresh player’s first Kindling, run `/agartha vril info` and check the shrine’s Progress tab. Run `/agartha vril attunement 11` and check both again, then restore it to 10 for the next step. | Both show 10 attunement to spend and 51 maximum Vril after Kindling. Adding one attunement brings the maximum to 51.1. The Progress tab shows zero widenings, one shrine kindled, one node found, and both Paths dormant. | pass |
| 8b | Awaken the Keeper on the Paths tab. Then, on the Learn a glyph tab, read the text, hover the icons, then choose Learn a glyph (10 attunement) | The text says the first lesson gives a Form and the second an Effect. The tab lists **every** glyph still to learn from the start, Ward and Power included. The ones the next lesson can be (Self, Projectile) are bright and underlined; the rest are dimmed, and hover says "Comes after your first Form and Effect" (Ward also "Castable from tier 2"). A Form is learned; attunement to spend drops by 10; the shrine goes dark with smoke and the dialog shows the dormant checklist again | pass |
| 8c | Kindle the shrine again (new offering) and learn glyphs until Light and Heal are known, or run `/agartha vril learn_all` | Each Kindling gives +10 attunement and each lesson costs 10, shown on the button. With less than 10 to spend the button is greyed out, and so is it when nothing is left (the tab says so). Watch the header's Kindlings left: when it reaches 0 the shrine stays cold (see 33d) | pass |

### Glyph wheel and spells

| # | Do this | Expect | Check |
| --- | --- | --- | --- |
| 13 | **In a dark cave** (block light shows nothing in daylight), cast Self + Light, walk around, crouch under a 2-high ceiling; then cast Projectile + Light at a wall. Open the inventory | A light follows you and lights the cave around you without flickering as you walk, also under the low ceiling. The bolt leaves a fixed light where it lands. The inventory lists Lantern Glow with the light's time left; recasting resets it | pass |
| 16 | Cast until Vril runs low, then keep casting | The no-Vril marker appears beside the hotbar glyphs as a warning. The cast still goes off: a soul sound, "Short of Vril: the spell takes N from you, as corruption", Vril at 0 and corruption up by 0.4% per missing Vril (check with `/agartha vril info`). Near 49% corruption the cast is refused: "Not enough Vril (…), and your corruption can bear no more." | pass |

### Attunement, tiers and the Power modifier

| # | Do this | Expect | Check |
| --- | --- | --- | --- |
| 18 | With at least 30 attunement to spend (`/agartha vril attunement 40`) and 10 experience levels (`/xp add @s 10 levels`), open the Level up tab of a lit shrine and deepen the Keeper Path | Tier 2 is announced. Attunement **to spend** drops by 30 (Level up tab, Progress tab and `/agartha vril info`'s "to spend"); **earned** attunement and maximum Vril don't change; levels drop by 10. Without enough of either, the button is greyed out and the cost row shows a cross. Ward can now be cast once learned | pass |
| 18a | On the Level up tab, click "Widen your well (+10 max Vril, 10 attunement)" once, then again within 3 seconds; repeat at a new Kindling | The first click arms it ("Click again: the shrine will sleep"). The second adds 10 to maximum Vril ("Your well of Vril widens: N maximum."), spends 10 attunement, and the shrine goes dormant with smoke. The next widening costs 15, then 20 …, rising by 5 each time without end; there is no maximum | pass |
| 22 | On Normal, watch the meter on a leyline far from any lit shrine or crystal, then within 24 blocks of a lit shrine | On the leyline Vril refills at the base rate (0.5/s, no faster than off it). Near the lit shrine about 1.4/s | pass |

### Hollow Path and corruption

| # | Do this | Expect | Check |
| --- | --- | --- | --- |
| 23 | In survival, break Dead Vael Roots in the Understory, Ominous Woods or Sadistic Swamp | Rarely (about 1 in 25) a Hollowbone Shard drops. No shards drop from roots elsewhere | pass |
| 23a | In survival, stand still in a patch of Dead Vael Roots for 20 seconds | Every 2 seconds: dark ink motes, a soul-sand sound and +1% corruption per root you stand in. After 8 of those a root crumbles with soul particles and drops nothing. Nothing happens in creative | fail, amd should be instant, not after 20 seconds |
| 26 | Push corruption past 25% (`/agartha vril corruption 30`, in percent) | Stage one (Touched) at once: a dim purple veil at the screen edges that visibly breathes (about 5 seconds a cycle), heavier toward 49%, and occasional whispers every 30–90 seconds | pass |
| 29 | Right-click the lit Wayshrine and choose Meditate, keeping the dialog open for 3 seconds; then crouch-use it instead | A resonating chime starts it; runes spiral in around you, closing as it deepens, a stream of green light arcs from the shrine to you, and a chime rises in pitch each second. At the end a ring of motes bursts outward. The dialog shows Vril and corruption meters and a progress bar while meditating. Vril refills, corruption drops by 25 points, and the overlay goes away. Closing the dialog early or walking away breaks it. Meditate then shows "Rested" with a countdown, and crouch-use is refused, for 2 minutes. Crouch-use works with the staff or any item in hand | pass |
| 33a | Bind keys under Options → Controls → Agartha: Vril → Quick cast 1–5 (unbound by default), then press one with the staff in either hand | The saved spell in that slot is cast at once, without changing the bound spell. With no staff in hand, or an empty slot, nothing happens | pass |
| 33b | On Normal, spend some Vril and stand far from any shrine or crystal; then within 4 blocks of a Vril crystal; then `/difficulty hard` and repeat | Normal: the meter creeps back (0.5/s) away from everything and faster (2/s) at the crystal, with glyph motes flying from it to you. Hard: nothing comes back away from shrines and crystals; at a crystal 1.5/s, at a lit shrine 0.9/s | pass |
| 33c | Keep casting while standing by one crystal (or place a nearly spent one: `/setblock ~1 ~ ~ agartha:vril_crystal[charge=1]`) | A chime each 25 Vril drawn; after 100 it goes dark with a breaking sound and stops refilling. Mine it and place it again: it stays dark. A spent crystal doesn't count for the Kindling circle | pass |
| 33d | Kindle one shrine until it is used up (Extinguish in between); then mine it with a diamond pickaxe and place it again | Its limit (1–5) shows in the header from the first opening. Each Kindling reports what's left. After the last, extinguishing leaves it cold: the dialog says it has been kindled as often as it can bear, and the ritual refuses. Placed again, it is still cold and shows 0 left. A different node's shrine has its own limit | pass |
| 33e | Use the staff on the bowl and cast spells until the staff breaks; repair it in an anvil with a Vril crystal | A ritual start takes 5 durability, a cast 1; at 0 it breaks. The anvil repairs it | not checked |

## Solo-balance pass

Play about 30 minutes in survival without debug commands after setting up. Tick each question once answered and note your answer under it:

- [ ] Does a full meter last long enough for a fight with two or three hostile mobs?
- [ ] Is Heal worth its 18 Vril against eating food? Is Light too cheap or too expensive?
- [ ] Does Shadow outdamage a Vael sword, and does Drain feel worth the corruption it adds?
- [ ] How long does it take to afford tier 2 (30 attunement and 10 levels) and learn every glyph of one Path without commands, now that a lesson costs 10 attunement and a shrine bears 1–5 Kindlings? (Target: a few play sessions.)
- [ ] Is widening (10, 15, 20 … attunement for +10 maximum Vril) worth a shrine's light compared to a lesson? Does starting at 50 maximum Vril feel too tight before the first few Kindlings?
- [ ] On Hard, do shrines and crystals give enough Vril to play, or does it feel starved? Do crystals run dry too fast?
- [ ] Is reaching Touched by normal Hollow casting rare, common, or impossible to avoid?
- [ ] Is meditation a fair way to cleanse, or too easy?

## Changes from the last round

Notes from the previous round and what changed (rows reset for retesting):

| Row | Note | Change |
| --- | --- | --- |
| 6 | More smoke; consume the offering | Heavier smoke and a hiss; a broken ritual burns the offering |
| 7 | No chimes, one rune, runes flash | Runes were the Maw crossing's particle and removed themselves at once outside a crossing; fixed (meditation and the Kindling burst benefit too). Three rune arms, enchant glyphs, a louder rising chime |
| 8b | Ward hidden at first; text should say Form, then Effect | The tab lists every glyph left and marks the next possible ones; text reworded |
| 8c | Lessons should cost 10 attunement, shown on the button | "Learn a glyph (10 attunement)" spends 10 |
| 13 | Self + Light gives no light | The light now falls back to free blocks at your head or feet (it needed air above your head) and doesn't flicker while moving |
| 16 | Cost corruption at low Vril | Overdraw: 0.4% corruption per missing Vril, refused only at the cap |
| 18 | Attunement doesn't drop | It does drop from *to spend*; `info` showed only *earned*. It now shows both |
| 23 | Rarer shards; roots corrupt and wear out | Shards 12% → 4%; roots corrupt (row 23a) |
| 26 | Not pulsing | The pulse is now about three times as strong |
| 29 | Crouch-use only with an empty hand | Works with an item in hand |

Report the build, seed, node coordinates and any failing row number. Balance values live in
`dev.agartha.vril.VrilBalance` and `data/agartha/agartha/glyph/*.json`.
