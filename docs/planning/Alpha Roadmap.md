# Alpha Development Roadmap

Status as of December 7, 2026. Branch `alpha`, current private build `1.1.0.0-alpha-p`;  cutover version `1.0.0.1-alpha-d`; this is the versioning cutover build. Old `Alpha 0.2.3.x` maps to `1.0.y.z-alpha-p/d/prs/r/s`, old `0.2.4.x` maps to `1.1.y.z-alpha-p/d/prs/r/s`, and old `0.2.N.x` maps to `1.(N-3).y.z-alpha-p/d/prs/r/s`. Historical `alpha-0.2.1-dev` and `alpha-0.2.2-dev` labels remain archival. Public Alpha is `1.0.0.0-alpha-r` or may have interim pre-release test builds under `-alpha-prs` and general snapshots under `-alpha-s`;  Beta development starts at `2.0.0.1-beta-d`, Beta release is `2.0.0.0-beta-r`, full development starts at `3.0.0.1-full-d`, and the first full release is `3.0.0.0-full-r`. Earlier development build: `alpha-0.2.2-dev` (December 5, content prototype).

The `alpha` branch of this development repo now uses the Alpha `1.0.0.x` development line from the 2026-12-06 versioning cutover. This roadmap adds **1 Boss prototype** after phase 5 and before the public Alpha release, bringing forward one encounter from the later boss work in [design document §17](../general/Agartha%20Design%20Document.md#17-plan). This roadmap covers everything between the last Pre-Alpha release (0.1.3.0) and that public release:

| Milestone | Roadmap phase | Status |
| --- | --- | --- |
| [A. World close-out](#a-world-close-out-phase-3) | 3. World and biomes | In progress: implemented; in-game verification remains |
| [B. Magic prototype](#b-magic-prototype-phase-4) | 4. Magic prototype | In progress: implemented; playtest and solo balance remain |
| [C. Content prototype](#c-content-prototype-phase-5) | 5. Content prototype | In progress: implemented and published in `alpha-0.2.2-dev`; survival playtest, deer fix and benchmark remain |
| [D. 1 Boss prototype](#d-1-boss-prototype) | Alpha addition: Guardian and four trials | Implemented prototype; in-game and multiplayer acceptance pending; placeholder arenas/assets |
| [E. Alpha release](#e-alpha-release) | Release gate | Not started |
| [After Alpha: phase 6](#after-alpha-magic-in-full-phase-6) | 6. Magic in full | Designed ([docs/magic](../magic/README.md)); not started |

Milestones A, B and C are now all implemented and finish in parallel: what remains in each is in-game checking, balance and fixes. C was built before B's solo-balance pass, so C's numbers (Steed drain, Skiff call, deer bait) are rechecked after B's balance adjustments. D adds one mechanically complete boss prototype; E starts when A, B, C and D meet their exit criteria.

### Where things stand

| Area | State |
| --- | --- |
| Builds | `alpha-0.2.1-dev` (magic prototype) and `alpha-0.2.2-dev` (content prototype) published on GitHub |
| World (phase 3) | Implemented; the fresh-world validation hasn't been run |
| Magic playtest | Rows 1–33e pass except **23a** (failed: Dead Vael Roots should corrupt at once, not after 20 seconds) and **33e** (not checked); solo-balance questions unanswered |
| Content playtest | Rounds 1–3 passed in creative after fixes; row 6 (deer, retest after the round 3 change) and row 0 (timed survival run without commands) open |
| 1 Boss prototype | Guardian and four dreams implemented with placeholder arenas/assets; player-flow and multiplayer playtest pending |
| Benchmark | `alpha-0.2.1-dev` passed (0.954 of vanilla, worst p95 15.25 ms); `alpha-0.2.2-dev` not benchmarked (needs the Linux machine) |
| Open issues ([ISSUES](ISSUES.md)) | Spirit deer sometimes doesn't lead; hanging moss; a player can have three active Paths |
| Docs drift | README phase table still shows phase 5 as Planned; biome counts disagree (README 56, design document 32) |

Public-release repositories may omit private development builds or skip patch/build numbers while publishing the matching milestone snapshot. Private development history keeps the monotonic build indexes. How to use the checklists: tick an item when it is merged on `alpha` and, where it says so, checked in-game. Record in-game results in the [validation test record](../testing/agartha-validation-test-record.md). If an item turns out not to be needed, strike it through and say why.

## A. World close-out (phase 3)

Phase 3 is implemented but not verified in fresh worlds. The public Alpha should not ship with world generation that hasn't been seen in-game.

**Exit criteria:** every biome, cave type, ocean and Maw form has been seen in a fresh world without blocking issues, and the release benchmark passes.

- [ ] Run the [fresh-world validation](../testing/agartha-fresh-world-validation.md) on seeds `12345`, `24680` and `37015`.
- [ ] Visit every Agartha surface and cave biome with `/agartha find <biome>`. Check terrain, features, fog and atmosphere.
- [ ] Check ocean fill, shore boundaries, land above sea level, and that cave types don't overlap.
- [ ] Check every Maw form, with and without shaders: atmosphere, seam window, arrival platform, return path.
- [ ] Check the 0.1.3 world features in-game: leylines and node wells, Crustglass floor fall-through, hot-spring cascades, healing water, volcano variety.
- [ ] Reconcile biome counts in the docs. The design document says 32 biomes; the README says 56 surface and cave biomes.
- [ ] Mark phase 3 **Done** in the design document and README.

## B. Magic prototype (phase 4)

### Implemented

- [x] Attunement and maximum Vril (50 at the start, +0.1 per point earned, no cap), regeneration that scales with the Vril field.
- [x] Spiritwood Staff and the glyph wheel (default key `C`, hold or tap).
- [x] Twelve glyphs: Self, Projectile, Light, Heal, Ward, Shadow, Drain, Power, and from phase 5 the Wayfarer glyphs Dash, Glide, Satchel, Steed.
- [x] Keeper and Hollow Paths, each with two tiers; one player can follow both (Wayfarer added in phase 5).
- [x] Hollowbone Shard (Hollow awakening) from Dead Vael Roots.
- [x] Kindling ritual: Offering Bowl, dormant Wayshrine at every leyline node, candle and crystal circle.
- [x] Wayshrine dialog: live Kindling checklist; once kindled, tabs for Rest, Paths, Level up, Learn a glyph, Inscribe spells and Progress.
- [x] Leylines no longer speed Vril regeneration or give attunement; regen is faster near a lit shrine. Power is a shrine lesson like every other glyph.
- [x] Regen by difficulty: slow everywhere off Hard, only near lit shrines and Vril crystals on Hard. Crystals hold 4 charges and run dry.
- [x] Each Wayshrine takes 1–5 Kindlings (rolled per shrine), kept through mining and replacing it.
- [x] Widen your well: attunement for +10 maximum Vril at a rising price (Level up tab).
- [x] Lessons cost 10 attunement; casting short of Vril costs corruption; Dead Vael Roots corrupt and crumble.
- [ ] **Restore** (instant heal, Keeper tier 2, planned in §6): an instant counterpart to Heal's Mending over time. Needs a glyph JSON, icon, lang and an `EFFECTS` entry. Specified in the [Glyph Compendium](../magic/Glyph%20Compendium.md); phase 6 milestone 6.0 picks it up if it isn't done here.
- [x] Meditation animation (rune spiral, light stream, rising chime, completion burst) and a large Kindling burst visible from afar.
- [x] [Vril Magic System](../magic/Vril%20Magic%20System.md) player guide.
- [x] Shrine progression: Paths awakened at a shrine; tier 2 bought with 30 attunement and 10 levels; random glyph lessons that put the shrine back to sleep.
- [x] Meditation at a lit Wayshrine, from the dialog or by crouching.
- [x] Corruption stage one (Touched): meter, screen-edge overlay, whispers; capped below 50%.
- [x] HUD: Vril and corruption meters, prepared spell beside the hotbar.
- [x] Spell effects in the inventory with their time left: Ward, Lantern Glow, Mending.
- [x] Five saved spells: inscribed at a kindled Wayshrine, bound from the glyph wheel with `1`–`5`.
- [x] Wayshrines drop only with a diamond or netherite pickaxe.
- [x] `/agartha vril` debug commands (corruption in percent).
- [x] Unit tests for spell grammar, balance, the player-data codec and the shipped glyph and ritual data.

### Remaining

**Exit criteria:** every row of the playtest passes in a client, the solo-balance questions have answers, and the balance values have been adjusted from those answers.

- [x] Play through the [magic prototype playtest](../testing/agartha-magic-prototype-playtest.md), rows 1–33e. All pass except 23a and 33e.
- [ ] Fix row 23a: the tester's note says the corruption from Dead Vael Roots "should be instant, not after 20 seconds". Make the first corruption pulse land on contact, then retest.
- [ ] Check row 33e: staff durability (5 per ritual start, 1 per cast) and anvil repair with a Vril crystal.
- [ ] Check the new screens in a client at GUI scales 2, 3 and 4, and in a small window:
  - [ ] Wayshrine dialog, dormant and kindled (all six tabs). It must fit at GUI scale 3 on 1080p, tabs included.
  - [ ] Glyph wheel with the saved-spell column, including the narrow-screen fallback to the left side.
  - [ ] Corruption overlay strength from 25% to 49%.
- [ ] Do the solo-balance pass, about 30 minutes without commands, and answer the questions at the end of the playtest.
- [ ] Adjust `VrilBalance` and the glyph JSON files from the balance answers, then rerun `./gradlew test`.
- [ ] Multiplayer smoke test on a dedicated server with two players: Ward on allies, the Kindling caster leaving, two players at one shrine, saved spells per player.
- [ ] Replace the placeholder assets, or record them as known Alpha placeholders:
  - [ ] Wayshrine, Offering Bowl and Hollowbone Shard textures (`dev/generators/generate_vril_placeholders.py`).
  - [ ] The whisper sound (vanilla soul sand valley mood sound for now).
- [ ] Update design document §6 "Phase 4 prototype" to match what shipped:
  - [x] Heal is Mending, not Regeneration II.
  - [x] Meditation from the dialog.
  - [x] Saved spells.
  - [x] Glyph wheel key `C`.
  - [x] Lantern Glow.
  - [x] Shrine progression: awakening, bought tiers, random glyph lessons (replaces auto-awakening and tier-by-attunement).
  - [x] Leylines no longer drive regen or attunement.
- [x] Move the player guide to [docs/magic](../magic/Vril%20Magic%20System.md) beside the phase 6 design.
- [ ] Mark phase 4 **Done** in the design document and README.

## C. Content prototype (phase 5)

Phase 5 adds "a mount, representative creatures, one structure, and a playable quest slice" (design document §17). The content is implemented and published in `alpha-0.2.2-dev` (December 5, 2026); the exit criteria still need the survival playtest ([playtest script](../testing/agartha-content-prototype-playtest.md)) and the full benchmark on the Linux benchmark machine.

### Scope decisions (decided December 4, 2026)

- [x] **Mounts: both.** The Spirit Skiff is the reward for chapter 3, a bound item that summons or calls the Skiff. The Vril Steed is cast with a Wayfarer tier 2 glyph, as §8 says.
- [x] **Creatures:** spirit deer (passive; leads players to Wayshrine sites) and the Hollowed (hostile; drawn to Vril, drops Hollowbone).
- [x] **Structures:** the Vael Wayshrine site (small, everywhere, a dormant Wayshrine to kindle) and the Abandoned Vael Outpost (off leylines, §9 rules).
- [x] **Quest slice:** chapter 3 "The Keepers": meet Elder Ilsa, choose a Path, craft the staff, light three Wayshrines ("First Light"), receive the Skiff.
- [x] **Wayfarer Path in full**, brought forward from phase 6: awakening, tiers, lesson pool, Air-dash, Glide, Wayfarer's Satchel and the Steed.
- [x] **Quest state:** advancements with custom criteria and an in-mod journal. No FTB Quests dependency.
- [x] **Art:** existing textures where they exist (Ilsa, Hollowed, spirit deer, Skiff item, glyph icons, dialogue and journal sprites); generated placeholders only for what is missing.

### Foundations

- [x] Creature entity base on GeckoLib (already a dependency): model, animation and spawn-rule pipeline. One generic renderer (`client/entity/AgarthaEntityRenderers`) with an optional `_glow` layer; spawn placements registered in `registry/AgarthaEntities`.
- [ ] Spawn placement per biome, with a headless benchmark check that spawning doesn't cost worldgen time. Placement is done (NeoForge biome modifiers `spirit_deer_spawns`, `hollowed_spawns`); the benchmark check is still open: `tools/benchmark_worldgen.py` uses `os.sched_getaffinity` and runs only on Linux.
- [x] Structure pipeline: templates and jigsaw pools, terrain adaptation (`beard_thin`), placement and spacing. A custom structure type `agartha:vael_site` wraps a jigsaw start and refuses water, slopes over `max_slope`, and either leyline node rings or all leylines (§9). Templates come from `dev/generators/generate_phase5_structures.py`. `tools/validate_seed.py --structures` finds, generates and checks both structures headless.
- [x] NPC entity with data-driven profiles (§15.7): `VaelNpc`, profiles in `data/agartha/agartha/npc/` (`agartha:npc` registry, server only).
- [x] JSON dialogue with conditions and actions (`data/agartha/agartha/dialogue/`, `agartha:dialogue` registry). The client sends a choice index; the server checks range, index and conditions again. The dialog reuses the Wayshrine dialog sprites.
- [x] Quest and story state stored in advancements (`advancement/keepers/*`, custom criteria `agartha:quest`, `wayshrine_kindled`, `path_awakened`), with a journal view on `J`.

### Content

- [x] The mounts. **Spirit Skiff:** a bound item that calls the Skiff onto water for 5 Vril; calling again (from anywhere) dismisses the old one, and Ilsa gives the binding again if it is lost. **Vril Steed:** `Self · Steed`, never saved, 0.4 Vril a second.
- [ ] Spirit deer: fix the fed deer that sometimes doesn't lead and gives no message ([ISSUES](ISSUES.md), known issue in the 0.2.2 notes). With it, the deer should lead only to a site whose Wayshrine isn't exhausted, the first step of [living shrines](../magic/Implementation%20Plan.md#leading-to-living-shrines); that change can land before phase 6.
- [ ] Fix the three-active-Paths bug ([ISSUES](ISSUES.md)): Alpha keeps "follow all you awaken", but the two-Path limit arrives in phase 6, so record what the Alpha rule is.
- [x] The creatures. **Spirit deer:** rare and solitary (one spawn attempt in three, 48 blocks apart; they don't despawn), in the Mistwood and Foggy Hills; flee sprinting or hostile players; fed Deepwheat or a Spirit Bloom, float ahead of the feeder to the nearest Wayshrine site, phasing through blocks when stuck; drop spirit hide. **Hollowed:** Hollowbone biomes in the dark, smell Vril from 32 blocks, each hit leaves 1% corruption; drop bones and Hollowbone Shards. Sounds are pitched vanilla placeholders.
- [x] The structures. **Vael Wayshrine site:** a dormant Wayshrine with bowl, 4 unlit candles and a charged crystal already set out, so the site itself teaches the Kindling; the cache (Raw Vael, candles, flint and steel, often a crystal, sometimes a Glyph Scroll) is the non-combat reward. **Abandoned Vael Outpost:** a spiritwood lodge off the leylines with a cache and a duty roster.
- [ ] The quest slice, playable from start to finish in survival without commands. Implemented (Ilsa appears beside the hub Maw on first arrival; the journal and her dialogue lead through every step). Playtest rounds 1 and 2 (December 4, 2026) passed the slice in creative after fixes to the journal, deer, Skiff and Steed; round 3 passed the Steed; the deer changed again (row 6 to retest), and a timed survival run without commands (row 0) is still open.
- [ ] Update the README phase table: phase 4 and 5 implemented, published as development builds.
- [x] Glyphs learned from structures, NPCs or quests: the **Glyph Scroll** (site caches, and Ilsa's lesson for reporting a Path).

### Wayfarer Path (brought forward from phase 6)

- [x] Wayfarer Path: awakening in the Paths tab, tier pricing, lesson pool, and `WAYFARER` in `VrilPath.AWAKENABLE`. Seeker stays in phase 6.
- [x] **Wayfarer's Satchel** (§6): `Self · Satchel`, 6 Vril, 9 / 18 slots at tiers 1 / 2 (27 at tier 3 later). Stored on its own player attachment, kept on death, refuses what a bundle refuses (shulker boxes); closed at corruption stage Hollowing.
- [x] Air-dash and Glide as the first movement glyphs.
- [x] The Vril Steed as the Wayfarer tier 2 glyph.

**Exit criteria:** a new survival player can reach the quest slice, finish it, meet the creatures and use the mount without debug commands. The benchmark still passes with creature spawning and structures enabled.

## D. 1 Boss prototype

Implement the **Guardian of the Threshold**, including Air, Mirror, Fire and Water dreams, as a playable end-to-end Alpha prototype. See the [encounter design](../bosses/Guardian%20of%20the%20Threshold.md) and [Alpha implementation scope](../bosses-technical-implementation/Guardian%20of%20the%20Threshold.md#alpha-prototype-scope).

**Prototype, not final content:** the Astral dimension, all five arenas, boss/reflection models, textures, animation art, sounds and effects may use visibly labelled placeholders. Triggering, UI flow, traversal and failure rules, boss phases, persistence, penalties, rewards and safe returns must work; placeholder presentation does not mean stubbed mechanics.

- [x] Implement accepted-sleep triggering, story eligibility, 140 current Vril / 30 available attunement checks and one chance roll per eligible sleep. Prototype rolls once per Overworld night after vanilla sleep completes.
- [x] Provide the prototype story-milestone interaction and journal entry while the complete Atlantis quest is unavailable; keep the real story predicate and a separate operator-only test override.
- [x] Register the fixed-time Astral dimension and build bounded, isolated placeholder arenas for all four trials and the boss, with loading, cleanup and safe bed-return recovery.
- [x] Implement trial consent, fight consent, loading and intro states, trial/fight HUD, failure summaries, morning wake and post-victory faction-choice UI.
- [x] Implement every trial's intro escape closure, movement/gaze rules, completion/failure checks and persistent progress across separate nights.
- [x] Implement Vril/attunement/corruption failure settlement once per failure, dream movement/build restrictions and restoration of temporary overrides.
- [x] Implement all three Guardian phases, damaging attacks, readable telegraphs, counter windows, boss bar, arena contraction, victory and recoverable defeat.
- [x] Persist victory, deliver the Astral Core entitlement once, record the faction-choice gate and stop future dreams. Keep full tier-3/4 magic content in phase 6; do not make reward validation depend on those glyphs shipping early.
- [x] Add operator diagnostics and start/phase/stop controls, independent chance/conditions toggles and `debug clear`.
- [ ] Validate the normal playable path without debug commands as well as forced test cases in a real client.
- [ ] Pass the implementation plan's focused state/recovery tests, dedicated-server isolation checks and full trial-to-boss playtest; disclose all placeholder content in the journal and release notes.

Implementation is present, but the milestone is **not accepted as complete** until the [Guardian Alpha snapshot checklist](../testing/Guardian%20Alpha%20Snapshot%20Checklist.md) passes. See [prototype notes](../releases/Guardian%20Prototype%20Notes.md) for limitations.

**Exit criteria:** a player can use the prototype's normal story entry, sleep into and pass each trial on separate nights, decline or fail and retry, fight all Guardian phases, receive the reward and faction-choice state once, and wake safely. Recovery and two simultaneous solo sessions work on a dedicated server. All core mechanics are implemented; only final art, arena dressing, production quest integration and balance polish are deferred.

## E. Alpha release

**Exit criteria:** everything below is ticked, and the release is published on the public repo.

### Quality gates

- [ ] Full headless world-generation benchmark: Agartha at least 85% of vanilla's median throughput, worst generation-stage p95 under 20 ms ([benchmark history](../testing/Benchmark%20History.md)).
- [ ] `./gradlew build` passes with all tests and no datagen diff.
- [ ] A fresh survival playthrough from the Overworld to the end of the quest slice, without commands.
- [ ] Complete milestone D's Guardian prototype playtest, including all four trials, defeat/retry, victory, rewards and safe return; document placeholder arenas and assets.
- [ ] Compatibility:
  - [ ] Complementary Reimagined
  - [ ] Distant Horizons, with and without shaders
  - [ ] Sodium
  - [ ] JEI
  - [ ] Jade
- [ ] Multiplayer: two players on a dedicated server cross a Maw, kindle a shrine, cast spells and finish the quest slice.
- [ ] No errors or new warnings from Agartha in a clean client and server log.

### Release tasks

- [ ] Publish a public Alpha pre-release snapshot as `1.1.0.0-alpha-prs` when ready for public playtesting, then publish the official stable Alpha as `1.0.0.0-alpha-r`. Use `-s` for a general-purpose snapshot artifact.
- [ ] Set `release_number`, `release_stage`, `release_channel`, `release_version`, `mod_version`, and `mod_name` in `gradle.properties`. Alpha development remains `-alpha-d`; use `-prs` for public pre-release test builds, `-s` for general-purpose snapshots, and `-r` for the official stable release.
- [ ] Changelog: date the release section, add its link at the bottom, and fold in the development entries.
- [ ] Release notes (`docs/releases/Release Notes <version>.md`), following the 0.1.3 notes.
- [ ] README:
  - [ ] current version and phase statuses
  - [ ] known limitations
  - [ ] the "Subject to change in alpha" list
  - [ ] benchmark snapshot
- [ ] Settle or update the design document's open questions. The Crustglass tool gate is already in the diamond-tool tag; record that as decided.
- [ ] Keep `p` builds private, publish `d` builds to public GitHub, publish `prs` and `r` to public GitHub source/release plus Modrinth/CurseForge, and publish `s` as general-purpose snapshots. Publish to the public repo (`origin`). Its history is separate from this repo's, so publish as a release snapshot commit, as with 0.1.3. Public releases may skip private patch/build numbers to preserve milestone parity with the private development repository. Do not push `alpha` directly.
- [ ] Tag the release and attach the jar.

## After Alpha: magic in full (phase 6)

Not part of the Alpha release, but designed now so Alpha decisions don't block it. The full design is in [docs/magic](../magic/README.md); the milestones 6.0–6.11 are in its [Implementation Plan](../magic/Implementation%20Plan.md#milestones).

| Target | Scope |
| --- | --- |
| 1.0 (first release) | 55 glyphs: all 49 core glyphs and 6 relics (Cone, Echo, Frost, Ember, Tidebreath, Remembrance); the Seeker Path; tiers 3–4; the two-Path limit; glyph mastery and faction standing; corruption stages 2–4; ten new rituals; new focuses |
| 2.0 | All 61 glyphs: adds the relics Delay, Quicken, Slumber, Last Light, Silence and Waterstride |

Faction shrines: the Wayshrine teaches Keeper glyphs only, and three new shrines teach the other Paths: the **Hollow Altar** (Hollowed), the **Waystone** (Wayfarers) and the **Star Lens** (Seekers). Rules in [Shrines](../magic/Shrines.md); structures, design language and block palettes in [Faction Shrines](../structures/Faction%20Shrines.md).

Before phase 6 starts:

- [ ] Finish milestone B (6.0 depends on the solo-balance answers).
- [ ] Settle the [open questions](../magic/Implementation%20Plan.md#open-questions) in the Implementation Plan.
- [ ] Build placeholder templates for the three new shrine structures with the generator, so their worldgen can be benchmarked early.

## Known risks for Alpha

| Risk | Mitigation |
| --- | --- |
| Phase 5 scope grows (many creatures or structures) | Scope is locked and implemented. Phase 6 shrines and glyphs wait until after Alpha; only the deer's living-shrine rule lands early |
| Boss prototype expands into final boss content or full phase 6 | Limit milestone D to one Guardian encounter and four functional placeholder trials; defer final assets, full Atlantis integration, other bosses and tier-3/4 glyph content |
| Content numbers were set before the magic balance pass | Recheck Steed drain, Skiff cost and deer bait after the `VrilBalance` adjustments in milestone B |
| Content changes break worlds made with 0.2.x development builds | Expect fresh worlds for Alpha, and say so in the release notes |
| New UI doesn't fit small screens | Check at GUI scales 2–4 before release (milestone B) |
| Creature spawning or structures cost worldgen performance | Benchmark after each structure and spawn change, not only at the end. Phase 5 has not been benchmarked yet (the benchmark needs Linux) |
