# Content prototype playtest (phase 5)

Use this checklist to test the phase 5 content: chapter 3 "The Keepers", Elder Ilsa, the spirit
deer and the Hollowed, the Vael Wayshrine site and the Abandoned Vael Outpost, the Wayfarer Path,
the Vril Steed and the Spirit Skiff. It is also the script for the roadmap's exit criterion: **a
new survival player reaches the quest slice, finishes it, meets the creatures and uses the mount
without debug commands.**

Unit tests already check the data: profiles and dialogues decode, every quest event has an
advancement, the journal names real advancements and has page text for each, Ilsa's reward needs
all three steps, the structure templates hold a dormant shrine, four candles, a charged crystal,
a loot cache and the outpost's stove, and every shrine-site cache holds spirit deer food.
`tools/validate_seed.py <seed> shrines 2 --structures` finds and generates both structures
headless and places Ilsa. None of that shows the screens, the models, the sounds, or whether the
chapter can be found and finished.

## Set up

1. Use one fixed build and a **new survival world, cheats off** for row 0. The other rows may use
   a second world with cheats on.
2. Note the seed, the build and the GUI scale (check scales 2 to 4).
3. `/agartha vril reset` also forgets which Wayshrines you kindled, so "Three Flames" counts from
   zero again after it. Avoid it during part A.

## Checklist

Fill each row's **Check** cell with **Pass**, **Fail** or **Not tested**, and add a note for anything that feels off.

Rows that passed in earlier rounds have been removed (see [Rounds](#rounds)); every row left is
new, failed, or changed after the last round. Earlier notes that led to a change are listed under
[Changes from the last round](#changes-from-the-last-round).

### A. The survival run

| # | Do this | Expect | Check |
| --- | --- | --- | --- |
| 0 | **The exit criterion.** In a new survival world with cheats off, play from the Overworld through the Maw to Ilsa's reward: meet Ilsa, find a site, craft the staff, kindle three different shrines, awaken a Path, get the Skiff, meet a spirit deer and a Hollowed, and use a mount | Possible with no command at all. Note the time it took and anything you had to look up | Round 2: passed in creative; the survival run and its time are still open |
| 6 | Find spirit deer in the Mistwood or Foggy Hills, walk far away and come back; feed one Deepwheat or a Spirit Bloom and follow it, keeping close, then falling back; past an overhang if you can | **Rare but there:** about one spawn attempt in three succeeds, always alone, never within 48 blocks of another deer; deer you saw are still there when you return (they no longer despawn). Fed, it leads to the nearest Wayshrine site within 32 chunks (about 512 blocks); fed again after "knows of no shrine nearby", it searches again. It floats fast (0.42 blocks a tick, faster than sprinting) while you stay within 6 blocks, slows when you fall back, and waits past 10. A deer that has set out finishes the lead even if its 5 minutes of trust run out, and never flees from you mid-lead (unless you hit it). Stuck, it turns see-through and passes through blocks. Every right-click answers. Food, **in chat**: "…Follow it." only when it then leads; "…knows of no shrine nearby." when it finds none within 32 chunks; "…The shrine it knows is right here…" when fed at a site. Each feeding searches again from where the deer stands; an empty hand, other food or Deepwheat Seeds give "The deer sniffs your hand. It eats Deepwheat and Spirit Blooms."; a deer you hurt in the last 30 seconds "shies away from you". A name tag still works | |

## Rounds

### Round 1

December 4, 2026, `alpha-0.2.2-dev`, ATLauncher instance (Sodium, GeckoLib), world "New World (11)".
Debug commands were used to travel and to switch game modes, so the exit criterion (row 0) was not
shown.

Passed: 1 arrival message and advancement tab, 2 Ilsa beside the hub Maw, 4 dialogue, 5 Ilsa
points the way, 7 shrine site and its cache, 8 staff, 9 Kindling with the cache's offering, 10
Path and Ilsa's scroll, 11 Glyph Scroll, 15 calling the Skiff again, 17 the Hollowed, 19 to 22 the
Wayfarer glyphs, 24 to 26 the debug helpers. The client log has no Agartha errors.

### Round 2

December 4, 2026, `alpha-0.2.2-dev` with the round 1 fixes.

Passed: 3 the journal's tabs, pages and reading page; 6 feeding and leading (with notes below); 12
the Kindling count messages and Three Flames; 13 Ilsa's reward; 14 Skiff placement and smooth
turning; 16 a lost binding; 18 the outpost's furnace; 23 riding the Steed; 23b a free dismiss;
23c no steed after reloading. Row 0 passed in creative.

### Round 3

December 4, 2026, `alpha-0.2.2-dev` with the round 2 fixes.

Passed: 23d the faster, gliding Steed. Failed: 6 (no natural spawns; deer slow and finding no
shrines).

## Changes from the last round

Notes from round 3 and what changed (rows reset for retesting):

| Row | Note | Change |
| --- | --- | --- |
| 0 | Survival timing outstanding | Retest in survival |
| 6 | Spirit deer don't spawn naturally any more | The deer was built on the monster base class and despawned like one (every deer more than 128 blocks from a player, and idle ones from 32): together with round 2's 1-in-6 chance, almost none were left. Deer now stay like vanilla animals; one spawn attempt in three succeeds, 48 blocks apart |
| 6 | Not fast | Leading speed 0.27 → 0.42 blocks a tick while you keep within 6 blocks (0.24 further back); walking speed 0.33 → 0.38 |
| 6 | No "knows of no shrine nearby" message | That message was in the action bar, which isn't logged, so the round can't show what happened. Most likely the deer never ate: seeds, an empty hand, other items, or a deer you had hurt got no answer at all. Every case now answers, and the deer's feeding messages go to chat. A deer also said "Follow it" when it would not lead (fed while standing at its site) and kept its first search result after wandering off; it now searches at every feeding and says "Follow it" only when it leads |
| 6 | Can't find shrines | A deer looked for a site only within 16 chunks (256 blocks), while sites can lie 700 blocks apart, and never looked again after finding none. It now searches 32 chunks (about 512 blocks), again at each feeding until it finds one; trust lasts 5 minutes and a lead in progress is finished |

Report the build, seed, coordinates and any failing row number.

## Not covered here

- The world-generation benchmark with spawning and structures enabled must still run on the Linux
  benchmark machine (`tools/benchmark_worldgen.sh --full`).
- Textures and models are placeholders; sounds are pitched vanilla sounds.
