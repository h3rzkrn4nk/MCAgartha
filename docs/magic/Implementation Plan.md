# Implementation Plan

How to build the full magic system (roadmap phase 6) on top of the shipped prototype. For developers. The design lives in the other documents in this folder; this one says what changes in code and data, in what order, and how to test it.

## Contents

1. [Principles](#principles)
2. [Data changes](#data-changes)
3. [Code changes](#code-changes)
4. [Player state](#player-state)
5. [Networking and UI](#networking-and-ui)
6. [Milestones](#milestones)
7. [Tests](#tests)
8. [Open questions](#open-questions)

## Principles

The prototype's rules stay binding (see the player guide's [For developers](Vril%20Magic%20System.md#for-developers)):

- **The server decides everything.** Clients send glyph IDs, slots and actions only.
- **A new glyph is data first.** JSON, icon, lang, and a Java case for new behaviour.
- **Balance lives in `VrilBalance` and the JSON files**, pinned by `VrilBalanceTest` and `GlyphDataTest`.
- **Shipped values don't move** without a playtest answer. Every new codec field has a default that keeps the twelve shipped glyph files and `kindling.json` valid unchanged.

## Data changes

### Glyph codec (`dev.agartha.vril.Glyph`)

New optional fields:

| Field | Type | Default | Used by |
| --- | --- | --- | --- |
| `tags` | list of `beneficial`, `harmful`, `utility`, `lasting`, `area`, `self_only`, `block`, `invertible` | derived (see below) | Targeting, binding, Modifier `applies_to` |
| `duration` | ticks | 0 | Effects whose duration is separate from magnitude (Fear, Bless, Mark, Edge) |
| `radius` | blocks | 0 | Area Effects (Sense, Reveal, Fear) |
| `upkeep` | Vril/s | 0 | Hover, Truesight (Steed keeps `STEED_UPKEEP_PER_SECOND`) |
| `strength` | float | 1.0 | Forms: per-target strength (Ring 0.7, Beam 0.35, Rune 1.25) |
| `reach` | blocks | 0 | Forms: Touch 4.5, Beam 16, Ring 4, Rune 3 |
| `pulse_cost` | float | 0 | Beam: the ×0.3 per-pulse factor |
| `applies_to` | list of tags or Form IDs | `[]` = all | Modifiers: Duration → `lasting`; Radius → `area`, Ring, Rune; Split → Projectile, Beam |
| `duration_multiplier`, `radius_multiplier`, `range_multiplier`, `cooldown_multiplier` | float | 1.0 | Duration, Radius, Range, Focus |
| `inverse` | glyph ID or omitted | none | Invertible Effects name their inverse behaviour key (`agartha:wither` etc., not registered glyphs) |
| `requires` | `{any_tier, standing, nodes}` | none | Beam and Edge (`any_tier: 2`), Seeker awakening (`nodes: 3`) |
| `mastery` | list of 3 perk IDs | `[]` | Ranks I–III; each perk ID is a Java-implemented modifier (see below) |

`tier` widens from 0–4 already; `learned_from` gains **`scroll`** (never offered by a shrine; only a fixed Glyph Scroll teaches it) and **`relic`** (only a Relic Tablet teaches it). A new field **`shrine`** (`wayshrine`, `hollow_altar`, `waystone`, `star_lens` or `any`) names which shrine type offers a `shrine` glyph; it defaults to the Path's own shrine, or `any` for Pathless glyphs, so `self.json`, `projectile.json` and `power.json` need no change. `leyline_node` is already supported and becomes live with the Leyline modifier.

**Derived tags** keep the shipped JSON unchanged: an Effect with a `corruption` above 0 and no `tags` is `harmful`; one whose `forms` are only `agartha:self` is `self_only`; Light, Heal and Ward are `beneficial`. Once every glyph file states its tags, drop derivation.

**Changed shipped files:** `shadow.json` and `drain.json` widen `forms` (Touch, Beam and, for Shadow, Ring and Rune). This changes behaviour, so it lands with the Form milestone and a playtest row.

### New glyph files

49 new files under `data/agartha/agartha/glyph/`:

- **Shrine, scroll and node glyphs (37):** `touch`, `ring`, `beam`, `rune`, `restore`, `grow`, `barrier`, `cleanse`, `bless`, `dawn`, `devour`, `fear`, `blast`, `hollow_step`, `thrall`, `void_collapse`, `stride`, `push`, `hover`, `recall`, `rift`, `sense`, `mark`, `reveal`, `far_eye`, `gate`, `dispel`, `truesight`, `edge`, `focus`, `duration`, `radius`, `range`, `linger`, `split`, `invert`, `leyline`.
- **Relics (12):** `cone`, `echo`, `delay`, `quicken`, `frost`, `ember`, `tidebreath`, `slumber`, `last_light`, `silence`, `waterstride`, `remembrance`.

Numbers from the [Glyph Compendium](Glyph%20Compendium.md). Each needs `glyph.agartha.<name>` and `.desc` in `en_us.json`, and an icon (27 new sprites from `dev/asset-generators/glyphs.py`; the rest exist).

Example, `restore.json`:

```json
{
  "kind": "effect",
  "path": "keeper",
  "tier": 2,
  "cost": 24,
  "magnitude": 4,
  "cooldown": 120,
  "tags": ["beneficial", "invertible"],
  "inverse": "agartha:wound",
  "learned_from": "shrine",
  "mastery": ["agartha:cooldown_5s", "agartha:overheal_absorb", "agartha:low_health_double"],
  "icon": "agartha:glyph/effect_restore"
}
```

Example, `leyline.json`:

```json
{
  "kind": "modifier",
  "cost_multiplier": 1.0,
  "min_field": 0.3,
  "learned_from": "leyline_node",
  "icon": "agartha:glyph/modifier_leyline"
}
```

(The Leyline factor `1 − 0.6 × field` and the ×1.25 at 0.9 are code, keyed on the glyph ID, like Power's off-field rule.)

### Ritual codec (`dev.agartha.vril.Ritual`)

New optional fields as listed in [Rituals: Ritual data](Rituals.md#ritual-data): `offering_all`, `focus`, `extra_blocks`, `min_field`, `requires`, `cooldown`, `chant`, `standing`. New files: `cleansing`, `binding_wisp`, `binding_cat`, `binding_serpent`, `binding_stag`, `rain`, `return`, `return_home`, `sigil`, `rekindling`, `unlearning`.

### Shrines

Three new shrine blocks beside `WayshrineBlock`, sharing its `kindlings`/`limit` block states and loot-table copy, each with a used-up block like `ExhaustedWayshrineBlock`:

| Block | Used up | Ritual `result` | Field contribution |
| --- | --- | --- | --- |
| `HollowAltarBlock` | `SatedAltarBlock` | `feed_altar` | Corruption field 0.4, r24 (`CorruptionField`) |
| `WaystoneBlock` | `FallenWaystoneBlock` | `mark_waystone` | None; regen pocket r16 |
| `StarLensBlock` (with a `facing` state of 4 and a seeded correct facing) | `CloudedLensBlock` | `align_lens` | Vril field 0.6, r24 (`VrilField`, as lit Wayshrines) |

- Lit shrines of every kind are POI types for the field and regen lookups (`VrilField.nearKindledShrine` grows a shrine-type parameter).
- `Wayshrines` (the dialog server side) becomes shrine-type aware: it filters `Spells.lessonPool` by the glyph's `shrine` field, restricts Awaken, Level up and Mastery to the shrine's Path, and keeps "any Path for a player with none" at Wayshrines.
- New ritual files: `feeding.json` (offering Hollowbone ×2 or `minecraft:echo_shard`, `candles_unlit: 4`, `extra_blocks` 2 Dead Vael Roots, `min_corruption_field: 0.2`, `health_cost: 4`), `waymarking.json` (`lanterns: 4`, `crystals: 0`, `travel: 1000`), `alignment.json` (`extra_blocks` amethyst cluster, `open_sky: true`, `aligned: true`). These add codec fields `candles_unlit`, `lanterns`, `health_cost`, `min_corruption_field`, `travel`, `open_sky`, `aligned`.
- `VrilData` tracks distance travelled since the last Waymarking (server only, sampled once a second).
- Worldgen: three new structure features (Hollowed shrine ruin, Wayfarer camp, Seeker camp) with the placements in [Shrines: Worldgen](Shrines.md#worldgen), validated with `/agartha find` targets and `ShrineValidation`.
- Config `shrines.wayshrine_teaches_all` (default on until the three new shrines generate) keeps today's behaviour.

### Relics

- New item `agartha:relic_tablet` with a `glyph` data component, and `agartha:weathered_relic` with a `relic_pool` component (resolved on translation).
- A loot function `agartha:per_player_relic`: the entry rolls once per player per container (tracked on the container's block entity by player UUID), so each player gets their own relic chance from shared chests. Boss loot tables drop one tablet per participating player.
- Suspicious sand and gravel loot tables at the listed ruins include the weathered relic.
- Reading a known relic grants 5 attunement.

### Other registries

- **`agartha:ending_profile`** (already planned in design §13): regen, leyline field bonus, corruption gain multipliers and locked glyph IDs.
- **`agartha:faction`** or a codec field set on `VrilData`: Keepers, Seekers, Hollowed, Wayfarers.

## Code changes

### `SpellGrammar`

- `MAX_MODIFIERS` becomes a parameter: `check(sequence, known, maxModifiers)`, with the focus supplying 1, 2 or 3. Keep a two-argument overload at 2 for tests.
- New `Problem` values: `MODIFIER_DOES_NOT_APPLY` (Modifier's `applies_to` excludes the Effect or Form), `TOO_MANY_FOR_FOCUS`, `PATH_QUIET`, `NOT_INVERTIBLE`.
- `cost(spell, field)` gains the Leyline factor and a standing factor: `cost(spell, field, standing)`. Corruption-stage cost multiplies in the same place: the Hollow discount (`HOLLOW_STAGE_COST`, from Touched) for spells whose Effect is a Hollow Effect, and the Keeper surcharge at Marked and Hollowing.
- `magnitude(spell)` multiplies the Form's `strength`.
- New `duration(spell)`, `radius(spell)`, `reach(spell)` and `cooldown(spell)` (with `cooldown_multiplier`).

All stay pure and testable.

### `Spells`

The `switch` on Effect ID grows; split it before it does:

- **`SpellForm`** (one class per Form): `Self`, `Touch` (ray-trace to reach), `Projectile` (existing `SpellBolt`), `Ring` (entity AABB query, filtered by targeting), `Beam` (a channel state on `VrilData`, ticked in `VrilEvents`), `Rune` (a new `SpellRune` entity, one per player).
- **`SpellEffect`** (one handler per Effect): `applyToEntity`, `applyToBlock`, `applyToSelf`, each optional. Registered in a map from glyph ID path; the existing `EFFECTS` set becomes that map's key set.
- **`Targeting`**: one place for the ally rule (shipped Ward rule), PvP, boss immunity and the beneficial/harmful/utility table in [Core Mechanics](Core%20Mechanics.md#targets-allies-and-friendly-fire).
- **Inversion**: an inverted cast swaps the handler for the `inverse` key's handler and its tags.
- **Mastery**: each perk ID is a small Java object that adjusts the computed numbers (cost, magnitude, cooldown, reach) or hooks the handler (pierce, homing, absorption). A registry from perk ID to object, so glyph JSON can name them.

New entities: `SpellRune`, `LingerZone`, `DreamDoor`, `GateEntity`, `BoundWisp`; `VrilSteed` gains a form (stag, cat, serpent).

New mob effects (in `VrilEffects`/`AgarthaMagic`, shown in the inventory like Ward): Blessing, Edge, Fear (flee goal), Bane, Hover, Truesight, Void scar, Burn-out, Marked (Seeker), Veil.

### Corruption

- `VrilBalance.CORRUPTION_CAP` → 1.0 and the constants in [Corruption: Balance values](Corruption.md#balance-values).
- `VrilBalance.stage` already returns 0–4.
- Meditation applies the Marked floor.
- `VrilEvents` drives stage effects: the stage's mob effect (as Touched does today), the Hollowed burn-out timer and vision trigger.
- **`CorruptionField`**, next to `VrilField`: structure, biome, root and timed-pocket sources; a short-lived chunk-level cache like the leyline cache. Pockets from Void Collapse and raids are stored in a level attachment with expiry.
- Client: the veil, desaturation and whisper rates per stage in `VrilHud`; pale eyes and cracks as a player render layer, all behind `corruption_effects`.

### Rituals

`OfferingBowlBlockEntity` already runs the Kindling; generalise its checks to the new codec fields and dispatch results through a `RitualResult` map (`kindle_wayshrine` existing, plus the new IDs). The chant is a small server-validated state on the block entity with a client screen hint.

### Paths

- `VrilPath` adds **`SEEKER` at the end** (the ordinal travels in `WayshrineActionPayload`, so it must be appended), and to `AWAKENABLE`.
- Tier 3 and 4 prices in `tierUpAttunement` / `tierUpLevels`; `MAX_TIER` → 4, gated by the Astral Core flag and the faction choice.
- Passives: one `PathPassive` per Path and tier, checked in the relevant event (`LivingFallEvent`, Kindling cost, meditation cooldown, corrupted kills).

## Player state

`VrilData` gains (all in the codec, copied on death, synced to the owner):

| Field | Type | Notes |
| --- | --- | --- |
| `quieted` | set of `VrilPath` | Awakened but sealed. Active = awakened − quieted, size ≤ 2 |
| `insight`, `insightSpent` | int | |
| `mastery` | map glyph ID → rank 0–3 | |
| `standing` | map faction → −100..100 | |
| `astralCore` | bool | Tier 3 gate |
| `masterPath` | `VrilPath` or none | Tier 4 Path from the faction choice |
| `runes` | list of UUIDs | Active `SpellRune` entities (server only, not synced) |
| `channel` | Beam state (server only) | |
| `burnoutUntil` | game time | Hollowed burn-out |
| `steedForm` | stag / cat / serpent | |
| `gauntletLoadout` | 3 spells | Like saved spells |
| `ritualCooldowns` | map ritual ID → game time | |
| `firstReadTablets` | set | Seeker 2 attunement, server only |

Bump the codec's data version and read old saves with defaults; `VrilDataCodecTest` covers both.

## Networking and UI

- **Glyph wheel:** the Effect step will hold up to 27 glyphs, so it pages by Path (a small Path tab row above the wheel, defaulting to the Path of the last Effect used). Sealed glyphs show a seal mark. Cost tooltips include standing and stage factors ("Vril 22, ×1.1 Keeper distrust").
- **Wayshrine dialog:** new **Mastery** tab; **Paths** tab gains Quiet/Reopen and the Seeker's locked state; **Level up** shows tiers 3 and 4 with their gates; **Inscribe** gains the Gauntlet loadout row once the Gauntlet is worn.
- **HUD:** channel bar for Beams and upkeep Effects; Burn-out marker on the Vril meter.
- **Payloads:** `WayshrineActionPayload` gains `QUIET_PATH`, `REOPEN_PATH`, `BUY_MASTERY`; new `ChannelPayload` (start/stop, the server times pulses); `GauntletCastPayload` (slot only).

## Milestones

Each milestone ends with `./gradlew test` green and new playtest rows in the [magic playtest](../testing/agartha-magic-prototype-playtest.md).

| # | Milestone | Contents | Depends on |
| --- | --- | --- | --- |
| 6.0 | **Close phase 4** | Finish the solo-balance playtest; Restore (already planned) | – |
| 6.1 | **Grammar and Forms** | Codec fields, tags, `applies_to`, focus slots; Touch, Ring, Rune; Shadow and Drain widened; `Targeting` | 6.0 |
| 6.2 | **Modifiers** | Focus, Duration, Radius, Range, Leyline (with the node lesson); Linger and Split last | 6.1 |
| 6.3 | **Two-Path limit** | Quiet/Reopen, sealed glyphs, quick-cast refusal (the [ISSUES](../planning/ISSUES.md) entry) | – (can run in parallel) |
| 6.4 | **Tier 2 complete** | Grow, Fear, Push, Devour, Edge; Beam form | 6.1 |
| 6.5 | **Seeker Path** | `SEEKER`, awakening by nodes, Sense, Mark, Reveal, Far Eye; Seeker passives 1–2 | 6.1, 6.3 |
| 6.5a | **Shrine types** | Hollow Altar, Waystone, Star Lens blocks, rituals and worldgen; shrine-filtered lessons; Barrier, Thrall, Stride, Recall, Dispel; spirit deer and Line-sense skip exhausted shrines (below) | 6.5, 6.7 for the ritual codec |
| 6.6 | **Corruption stages 2–4** | Cap to 1.0, Marked/Hollowing/Hollowed, corruption field, Invert, mist tea | 6.2 |
| 6.7 | **Rituals** | Codec, Cleansing, Rain (with the debug command from TODO), Binding (wisp, Steed forms), Return, Sigil-making | 6.6 for Cleansing |
| 6.8 | **Focuses and items** | Vril Rod, Moonglass Staff, Glyph Chisel, fixed scrolls, Glyph Fragments, Vril Lantern, brews, Vril foods, Skiff diving | 6.2 |
| 6.8a | **Relics** | Relic Tablet and Weathered Relic items, per-player loot function; the six 1.0 relics (Cone, Echo, Frost, Ember, Tidebreath, Remembrance) | 6.2 |
| 6.9 | **Factions and standing** | Standing on `VrilData`, cost factor, the gates; Spiritworld trader hooks | 6.3 |
| 6.10 | **Tiers 3–4 and mastery** | Astral Core gate, faction choice, tier 3 and 4 glyphs (Dawn among them), passives 3–4, Insight, Mastery tab, Unlearning, Rekindling, Gauntlet | Phase 8 bosses for the real gates; testable with debug commands first |
| 6.11 | **Endings** | `ending_profile` multipliers and locks | Phase 8 |

Milestones 6.0–6.11 deliver the **1.0** glyph set (55 glyphs). **2.0** is one more milestone after 1.0 ships:

| # | Milestone | Contents | Depends on |
| --- | --- | --- | --- |
| 10.1 | **The last relics** | Delay, Quicken, Slumber, Last Light, Silence, Waterstride, with their loot sources (Sunwarden and Hollow King drops, Dreaming Deep caches, wrecks, outposts, the Spiritworld trader) | 1.0 structures and bosses |

### Leading to living shrines

The spirit deer today (`SpiritDeer.site`) calls `findNearestMapStructure` for the Wayshrine-site structure, which returns the nearest site whatever its shrine's state. The new rule (deer and Line-sense lead only to shrines that aren't Exhausted) needs its own search:

- Candidates are leyline nodes (`Leylines`, deterministic, nearest first within about 512 blocks) and Wayshrine-site structure starts, nearest first.
- A candidate is skipped only if its chunk is loaded or saved and its shrine block is an `ExhaustedWayshrineBlock`. A shrine in an ungenerated chunk can't be exhausted (its limit is rolled on first use), so it counts as living without loading anything.
- Keep a small server-side cache of exhausted shrine positions (a level attachment, written by `Wayshrines.exhaust`), so the search never loads chunks.
- The same lookup serves Line-sense, and the Waystone variant for Wayfarer deer checks for `FallenWaystoneBlock`.
- The "no site" message becomes "knows of no living shrine nearby".

Because it touches shipped behaviour, this can land before phase 6 on its own.

### Debug commands to add

Under `/agartha vril`:

| Command | Does |
| --- | --- |
| `vril <n>` | Sets maximum and current Vril to `n` for testing |
| `tier <path> <0..4>` | Widen the shipped command to 4 (ignores gates) |
| `awaken seeker` | As the others |
| `quiet <path>` / `reopen <path>` | Path limit testing |
| `insight <n>` | Sets Insight to spend |
| `mastery <glyph> <0..3>` | Sets a rank |
| `standing <faction> <-100..100>` | Sets standing |
| `corruption <0..100>` | Widen the shipped 0..49 |
| `burnout` | Starts the Hollowed burn-out |
| `rain start\|stop [radius]` | Vril rain (from TODO) |
| `astral_core` | Grants the tier 3 gate |

## Tests

Extend the existing unit tests and add:

| Test | Pins |
| --- | --- |
| `SpellGrammarTest` | Focus slots, `applies_to`, sealed Paths, invertibility, Form strength in `magnitude`, Leyline and standing in `cost`, Focus's cooldown |
| `VrilBalanceTest` | New constants, tier 3–4 prices, stage bonuses and the Hollow stage discount (with and without The Embrace), the Marked meditation floor, burn-out reset |
| `GlyphDataTest` | All 61 files load; every `shrine` glyph names a shrine type; every relic has a loot source; every Effect has tags (or derives them); every `inverse`, `mastery` perk and `icon` resolves; every Effect without a Java handler fails the test (today it is refused at cast time; the test catches it earlier) |
| `RitualDataTest` | Every ritual file loads with its `result` registered, including the three shrine wakings |
| `ShrineLessonTest` | Each shrine type's lesson pool matches the [table in Shrines](Shrines.md#what-each-shrine-teaches); the guided first lessons work at every shrine type |
| `VrilDataCodecTest` | Old saves load with defaults; new fields round-trip |
| `TargetingTest` | The ally table for beneficial, harmful and utility Effects, with and without PvP |
| `BindingMatrixTest` | The compendium's [binding table](Glyph%20Compendium.md#form-and-effect-binding), row by row, against the shipped data |

Headless boot and the multiplayer smoke test (two players: Ring Heal, Ward rune, Gate, Cleansing someone else, standing per player) close each milestone that touches targeting.

## Open questions

Design choices made in these documents that are worth confirming before building:

| Question | This design's answer |
| --- | --- |
| One Effect per spell or several (design §15.6 says "one or more")? | One. Forms and Modifiers carry the combinations |
| Is the Wayfarers a faction with reputation? | Yes, from the Spiritworld trader idea; it gives the Wayfarer Path a standing track like the other three |
| Two active Paths: is swapping allowed? | Yes, at a shrine, costing that shrine's light |
| Tier 4 in one Path only? | Yes, tied to the faction choice after the Guardian |
| Should Light hurt Hollowed (2 damage as a bolt)? | Yes, a small change to a shipped glyph, so Keepers have an answer to the Hollowed without Hollow magic |
| Hollowed at 100%: how harsh? | Ten minutes without Vril, then 90%; not a death or a permanent loss |
| Insight total | About 40 per playthrough; enough for six or seven glyphs at rank III |
| 61 glyphs against a target of 30–40 | **1.0** ships 55 (all 49 core glyphs and 6 relics); **2.0** adds the last 6 relics ([Release targets](Glyph%20Compendium.md#release-targets)) |
| Should each faction have its own shrine? | Yes: Wayshrine, Hollow Altar, Waystone, Star Lens. A shrine teaches only its own faction's glyphs |
| Keeper tier 4: ritual or Effect? | Both: Dawn (Effect) from the faction choice, and the Rekindling ritual as a passive |
