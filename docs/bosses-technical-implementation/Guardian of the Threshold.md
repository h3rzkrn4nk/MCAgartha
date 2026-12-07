# Guardian of the Threshold: technical implementation

Status: **Alpha prototype implemented; round-two verification and in-game acceptance pending**. This specification covers the four prerequisite dreams and the Guardian encounter in the [encounter design](../bosses/Guardian%20of%20the%20Threshold.md). Arenas, models and effects remain placeholders. Follow the [Guardian Alpha snapshot checklist](../testing/Guardian%20Alpha%20Snapshot%20Checklist.md) before marking the Alpha milestone complete.

## Implemented Alpha behavior

- Server lifecycle: [DreamEncounterManager](../../src/main/java/dev/agartha/boss/DreamEncounterManager.java), persistent [DreamProgress](../../src/main/java/dev/agartha/boss/DreamProgress.java), [DreamArena](../../src/main/java/dev/agartha/boss/DreamArena.java), [DreamTrials](../../src/main/java/dev/agartha/boss/DreamTrials.java), [GuardianFight](../../src/main/java/dev/agartha/boss/GuardianFight.java).
- Client consent, dream HUD, results, faction choice and journal status button: [DreamClient](../../src/main/java/dev/agartha/client/dream/DreamClient.java). Operator controls: [BossCommands](../../src/main/java/dev/agartha/command/BossCommands.java).
- Initial tuning: 25% chance, at most one roll per origin-world night; 15% current Vril, 2 available attunement and +2 percentage points corruption on trial failure, clamped to existing bounds. Change chance and penalties under `guardian_prototype` in the server configuration. Eligibility remains 140 current Vril / 30 available attunement. The Air intro lasts 180 ticks; the other intros last 60 ticks. Air and Fire have a 180-second upper limit; Mirror and Water do not.
- Current playtest adjustments: Air transient platforms collapse after 26–34 accumulated contact ticks with a 10-tick warning; sprint is explicitly honored in Air. Mirror can reset the player 0–2 times per phase after 240–480 ticks, returns them to that phase's start, and uses a smaller final panel. Water is 240 blocks wide, 44 deep with no floor (sinking more than three blocks below it fails) and extends to z=304. Four generated waylight paths start at their own points around half depth, keep to their own lanes and depth bands, and cross each other at most twice, always at least 14 blocks apart in depth; three converge on the portal and one is a decoy that dead-ends. About 500 air pockets of radius 4–8, with water-filled barrier shells, wrap each path like a tube. The portal has a crying-obsidian frame, sea-lantern corners and a twelve-lantern halo, and swirls whenever the player is near; it opens after the 80-tick descent with no depth requirement. Currents change smoothly and stay counterable. Guardian hunger drains normally during combat; an invisible perimeter prevents falls, low-volume floor fog and local flame cues replace particle-heavy presentation, and the custom boss bar has no title below it.
- Initial sleep support includes Overworld and Agartha beds. Vanilla sleep completes before the offer, so a dream returns to an already-advanced morning without independently changing the shared server clock.
- Interrupted sessions safely abort on reconnect/restart rather than resuming traversal mid-jump; previous completed trials and settled outcomes remain saved. Debug overrides persist only within one server run. Trial failure costs are real in normal sessions; debug attempts show results without progressing or charging trial penalties. Guardian defeat currently has no trial resource penalty.
- Headless arena/registry smoke check: run the existing validator with `python3 tools/validate_seed.py 12345 dreams 0 --label guardian-prototype` using Java 25. This verifies dimension loading, command registration, all five arena build/intro/cleanup paths; it is not a substitute for player movement or multiplayer acceptance.

The remaining sections describe the engineering contract and intended behavior. Values identified as tuning decisions now have the provisional defaults above; final balance and art remain deferred.

## Alpha prototype scope

Scheduled as [D. 1 Boss prototype](../planning/Alpha%20Roadmap.md#d-1-boss-prototype). **This is a prototype with placeholder arenas and assets, but all core mechanics must be implemented.** The dimension is real and playable; “placeholder dimension” means temporary visual/world layout, not a simulated teleport or menu-only encounter.

### Implementation sequence

| Step | Deliverable | Acceptance |
| --- | --- | --- |
| P1. Triggering and state | Persistent progress/session records, accepted-sleep event hook, story predicate, 140 current Vril / 30 available attunement checks, configurable chance and repeat policy | Failed sleep never rolls; one roll per accepted attempt; declines are free; reconnects cannot reroll or reset progress |
| P2. Dimension and arenas | Registered Astral dimension/type, bounded void cells, five generated/template greybox arenas, chunk preparation and recovery anchor | Transfer waits for a safe loaded spawn; simultaneous sessions remain isolated; broken beds and restarts have safe fallbacks |
| P3. UI flow | Trial/fight offers, preparation overlay, timed intro, trial HUD or boss bar, result/wake summary and faction-choice screen | Every state is reachable through normal play; stale choices are rejected; controls and overlays reset on every exit |
| P4. Four trials | Air checkpoint assembly and visual phasing, Mirror player-skin reflection and gaze/retreat checks, Fire pass/forest/water volumes and volcano jump, Water currents/gaze exposure/swimming checks | Real server-authoritative success and failure, intro escape removal, one trial per night, earlier passes retained |
| P5. Settlement and restrictions | Once-only Vril/attunement/corruption costs, nonlethal trial exits, shortcut prevention, session cleanup | Failure has the actual cost; no duplicated debits, item loss, stranded players or leaked movement/camera overrides |
| P6. Guardian | All three combat phases with functional attacks, counters, telegraphs, health, boss bar, platform/current changes and final contraction | Boss can genuinely win or lose; defeat allows retry without repeating passed trials; no scripted auto-victory |
| P7. Rewards and hardening | Astral Core claim/entitlement, pending faction choice, tier-gate flags, journal updates, diagnostics and recovery tests | Victory/reward exactly once; dreams cease after victory; two concurrent solo sessions and reconnect/restart cases pass |

### Playable prototype entry and UI

The full Atlantis/explorer quest is not a prerequisite for implementing this prototype. Add a clearly labelled **Guardian prototype** dialogue interaction to the existing Elder Ilsa quest slice, available after that slice is complete. It records a prototype Astral-route milestone and explains sleeping, resource requirements and placeholder content. Route eligibility through one story predicate accepting the production milestone or this explicit Alpha milestone; remove the substitute when full quest integration lands. Do not silently enable dreams for every player or require console commands for the normal prototype path. Round-two bounds and tuning are recorded below; verification and manual acceptance remain pending.

The journal shows entry requirements, completed trial flags, the next dream and reward/faction-choice status. Keep hidden dream rules out of unsolicited solution text; trial feedback can explain the reason after failure. The default UI flow is:

```text
Prototype story entry → eligible sleep → chance roll → trial consent
  → prepare arena → escape-closing intro → trial → result → morning wake
  → later eligible sleeps repeat until four trials passed
  → fight consent → prepare arena → Guardian phases → defeat or victory
  → defeat: morning wake, retry later
  → victory: Core entitlement → faction choice → morning wake, dreams stop
```

Declining either offer wakes without penalty. Passing any trial wakes rather than loading the next immediately. Closing the faction screen leaves a pending choice recoverable from the journal/prototype interaction. Reward and faction state are actual saved progression, not just congratulatory UI. Keep tier-3/4 spells, pricing expansions and full faction services in phase 6; expose earned entitlements now for later tier validation without raising Alpha's current tier cap merely to demonstrate a reward.

### Placeholder arena and asset contract

| Space | Minimum functional greybox |
| --- | --- |
| Air | Supported start, retracting rear doorway/platforms, 31 ordered platforms over roughly 150 blocks, stable rest points, 26–34 tick contact lifetime with a 10-tick warning, void plane and goal doorway |
| Mirror | Sealed corridor, mirror plane/goal, immediate player-skin reflection, translucent corruption, dense fog and monster silhouette; backward and gaze checks active |
| Fire | Burning pass with visible intact-forest and water alternatives, corresponding failure volumes, ascent checkpoints, summit and volcano descent goal |
| Water | Sinking start/shore, rear water wall, ordinary swimming space, controlled descent/release/ascent, gaze-driven fog/silhouettes and surface goal |
| Guardian | Staging platform, radius-32 combat floor with a physical perimeter, combat anchors, temporary platforms, current zones, form attack spaces and shrinking safe region |

Build these from simple reusable blocks/templates and explicit trigger volumes. Label the encounter **PROTOTYPE — placeholder arenas and assets** in its entry/journal and release notes, not as intrusive repeated combat text. Existing/temporary models, flat colors, basic particles and vanilla placeholder sounds are acceptable. Timed doors, sinking platforms, reflection movement, threat feedback and attack telegraphs must still animate or visibly change; a missing final asset cannot remove a gameplay cue.

Tune and record initial chance, penalties, timers, gaze tolerances, boss health/damage and phase transitions during implementation; unspecified numbers below are not permission to leave mechanics stubbed. Operator-only start/reset/status commands support deterministic testing without replacing the real sleep flow. No additional bosses, polished cinematics, final arena art, production Atlantis content or party combat are required for this milestone.

### Placeholder asset inventory

Generated by `dev/generators/generate_guardian_placeholders.py` (Pillow; rerun to regenerate). All are placeholders under the contract above. Paths are under `src/main/resources/`. None of them is wired into code yet.

| Asset | Files | Notes for wiring |
| --- | --- | --- |
| Guardian model | `assets/agartha/geckolib/models/entity/boss/guardian_of_the_threshold.json`, `textures/entity/boss/guardian_of_the_threshold(_glow).png` | `DefaultedEntityGeoModel(id("boss/guardian_of_the_threshold"))` with the existing `_glow` renderer. One model, three forms: show exactly one of the bones `form_sentinel` (blades), `form_reflection` (four shards) or `form_tide` (water body); show `plinth` for sentinel and reflection. `core` is the exposed hit target |
| Guardian animations | `geckolib/animations/entity/boss/guardian_of_the_threshold.json` | `misc.idle`, `move.drift`, `attack.sentinel_windup/strike/recover`, `attack.reflection_windup/cast`, `attack.tide_windup/collapse`, `misc.form_shift`, `misc.core_exposed`, `misc.phase_transition`, `misc.hurt`, `misc.defeat`. Wind-ups hold their last frame so the server sets telegraph length |
| Dream silhouette | `geckolib/models/entity/dream/dream_silhouette.json` and `geckolib/animations/entity/dream/dream_silhouette.json`, `textures/entity/dream/dream_silhouette(_glow).png` | Mirror monster, water shapes, closing trees (scale per use). `misc.idle`, `move.drift`, `misc.lunge` (Mirror failure), `misc.rush` (Water gaze), `misc.fade` |
| Reflection overlay | `textures/entity/dream/reflection_cracks.png` | 64 × 64 violet cracks drawn translucently over the immediate player-skin reflection |
| Astral Core | `textures/item/astral_core.png`, `items/astral_core.json`, `models/item/astral_core.json` | Item id `agartha:astral_core`; lang `item.agartha.astral_core(.desc)` |
| GUI | `textures/gui/sprites/dream/`: `panel`, `faction_card(_selected/_disabled)` (nine-slice), `divider`, `trial_{air,mirror,fire,water,guardian,locked,passed}`, `trial_progress_*`, `gaze_meter_*`, `deadline_meter_*` (81 × 9, like the Vril meter), `gaze_icon`, `deadline_icon`, `wake_icon`; `boss_bar/guardian_{background,progress}` | Faction choice reuses the existing `path/{keeper,hollow,wayfarer,seeker}` icons |
| Screen overlays | `textures/misc/dream_vignette.png`, `dream_fog.png`, `dream_deep_water.png` | Entry and wake; Mirror fog; Water gaze exposure (alpha scales with exposure). Fire reuses `misc/heat_overlay.png` |
| Particles | `particles/{astral_mote,dream_waylight,dream_current,mirror_shard,guardian_telegraph}.json` + frames | Need particle types registered under the same ids |
| Sounds | `sounds.json`: `dream.*` (offer, enter, wake, intro, pass, fail, and per trial) and `entity.guardian_of_the_threshold.*` | Vanilla sounds, re-pitched; subtitles in lang. Need `SoundEvent`s registered under the same ids |
| Text | `lang/en_us.json`: `dream.agartha.*`, `screen.agartha.dream.*`, `screen.agartha.faction_choice.*`, `hud.agartha.dream.*`, `journal.agartha.dream.*`, `commands.agartha.boss.guardian.*`, `message.agartha.dream.*`, failure reasons `dream.agartha.failure.<trial>.<reason>` | The offer choices use the design's wording |
| Dimension | `data/agartha/dimension_type/agartha_astral_real.json`, `data/agartha/dimension/agartha_astral_real.json` | Void flat level, fixed time, no sleep or respawn, twilight fog and sky. Loads as soon as it is in the data pack |
| Arenas | `data/agartha/structure/dream/{air,mirror,fire,water,guardian}.nbt` | Greybox templates (Vael and blue-grey stone, dream-glass, mist, calcite ash path, dark prismarine) |
| Arena data | `data/agartha/agartha/dream_arena/{air,mirror,fire,water,guardian}.json` | Spawn, rear (escape) volume, checkpoints and order, goal, failure volumes and bounds, platform phases, water zones and currents, anchors, contraction radii, platform slots. Positions are relative to the template origin and come from the same code as the blocks |

## Required debug commands: `/agartha boss`

Implement these commands as part of the Alpha prototype, not a later tooling task. All require operator permission level 2. Scope the initial command tree to `guardian`, leaving room for other bosses. Optional `[player]` defaults to the executing player; the console must specify one online player. Use explicit arguments and tab completion.

| Command | Behavior |
| --- | --- |
| `/agartha boss guardian start <air\|mirror\|fire\|water\|guardian> [player]` | Start a debug attempt at the selected trial or Guardian staging area, including its normal consent, loading and intro flow, regardless of earlier trial completion |
| `/agartha boss guardian phase <astral_trials\|guardian_forms\|collapsing_threshold> [player]` | Start directly in the selected Guardian combat phase; if already in a debug Guardian fight, reset into that phase |
| `/agartha boss guardian chance <on\|off> [player]` | Enable or bypass the random roll for this player's normal sleep-triggered dreams |
| `/agartha boss guardian conditions <on\|off> [player]` | Enable or bypass this player's story, 140-current-Vril and 30-available-attunement eligibility checks for sleep-triggered dreams |
| `/agartha boss guardian debug effects <on\|off> [player]` | Toggle this player's cosmetic dream particles, fog, HUD effects and emissive rendering; essential Fire warnings and Guardian attack rings remain visible |
| `/agartha boss guardian status [player]` | Show trial flags, victory/reward/faction state, active session and phase, effective chance/condition/effect settings and whether a debug attempt is active |
| `/agartha boss guardian stop [player]` | Abort a debug attempt without penalties or rewards, restore temporary overrides and return safely to its recorded origin |
| `/agartha boss guardian debug clear [player]` | Restore all debug toggles to `on` and clear overrides; safely stop any debug attempt first |

### Toggle semantics and scope

Both toggles default to **on**, independently. `chance off` means **skip the random roll and guarantee the offer on an otherwise eligible sleep**, not disable encounters. `conditions off` bypasses only the three story/resource requirements; it does not alter balances, advance story or mark trials complete. With both off, each accepted sleep offers the next unfinished trial or Guardian deterministically. With only conditions off, the normal random roll still applies. With only chance off, normal story/resource requirements still apply.

Never bypass successful-sleep validation, existing-session exclusion, arena capacity/loading checks, return-anchor safety or duplicate-reward protection. Previously defeated Guardians do not resume recurring dreams through these toggles; use an explicit debug start to replay them. Preserve one roll/offer per accepted sleep and next-unfinished-trial selection. Revalidate effective settings before entry. Command output must state the resulting behavior in plain language, for example: “Random chance OFF: every eligible sleep offers a dream; conditions ON.”

Store overrides per player UUID for the current server run, not as global gameplay configuration or permanent progression. Keep them through reconnects within that run; clear them on restart or `debug clear`. Display active overrides in status and log operator changes. Explicit starts/phases bypass chance, eligibility and prerequisite order for that attempt only; they do not silently change either sleep toggle.

### Phase initialization and progression isolation

Direct phase entry must use the real session manager, dimension allocation and controllers. Initialize appropriate health, form/attack timers, anchors, platforms, current zones and remaining contraction time from that phase's balance data. Clear outgoing attacks and phase-owned entities before a phase switch. Do not merely change the phase label, omit telegraphs or leave a player on missing geometry. Load and position safely before enabling damage. Refuse an explicit debug start/phase change while a normal encounter is active; require finishing that attempt rather than silently discarding it.

Mark explicit starts, direct phase entries and sleep sessions entered with either debug bypass active as **debug attempts**. They exercise actual success/failure mechanics and display calculated penalties/rewards, but do not spend resources, grant Core items, mutate permanent trial/victory/faction flags or fire story-completion events. Show a “Debug attempt — progression and costs not saved” label. This permits replaying phases after victory without corrupting progression. Test real settlement/reward persistence separately through the normal sleep flow with both toggles on and genuine requirements satisfied.

Acceptance checks: permission denial; console targeting; invalid/offline targets; each trial and all three boss phases independently reachable; all four toggle combinations; settings restored by `debug clear`/restart; reconnect retention within one run; duplicate commands; phase-switch cleanup; safe stop; and unchanged permanent progression after debug victory or failure.

## Source of truth and existing infrastructure

Use the latest boss design for sleep access, the **140 current Vril / 30 available attunement** requirements, separate trial nights, failure costs and returning to bed. The [Astral Realm contract](../dimensions/agartha_astral_real.md) now reflects this sleep-entry/bed-return flow, replacing the older physical Atlantis gate and observatory return. Preserve the registry ID `agartha:agartha_astral_real`; do not invent a second spelling.

Existing integration points:

| Existing code | Reuse / required extension |
| --- | --- |
| [AgarthaAttachments](../../src/main/java/dev/agartha/crossing/AgarthaAttachments.java) | Register a separate persistent dream-progress attachment; use the existing owner-only Vril synchronization pattern |
| [VrilData](../../src/main/java/dev/agartha/vril/VrilData.java) | Read current Vril and available attunement; spend penalties without reducing lifetime earned attunement |
| [Spells](../../src/main/java/dev/agartha/vril/Spells.java) | Sync Vril changes; centralize dream restrictions so normal and quick casts cannot bypass trials |
| [QuestEvents](../../src/main/java/dev/agartha/quest/QuestEvents.java) | Add named story, trial-completion and Guardian-victory events and matching advancement data |
| [AgarthaNetwork](../../src/main/java/dev/agartha/network/AgarthaNetwork.java) | Register bounded dream lifecycle and choice payloads |
| [AgarthaCrossing](../../src/main/java/dev/agartha/crossing/AgarthaCrossing.java) | Reference safe asynchronous transfer patterns; keep dream sessions separate from Maw state |
| [Agartha](../../src/main/java/dev/agartha/Agartha.java) | Register common encounter services and server listeners |

The prototype now adds the sleep-driven manager and Astral dimension resources. Agartha dimension beds allow sleeping, and the encounter manager accepts bed sleep in both Agartha and the Overworld. The Atlantis milestone (or the explicit Alpha substitute) unlocks later dreams; it does not teleport the player directly into them.

## Subsystem ownership

The common-side boss/dream package implements these responsibilities:

- `DreamProgress`: persistent player progress, terminal outcomes and recovery record.
- `DreamEncounterManager`: sleep eligibility, session lifecycle, transfer, recovery and completion.
- `DreamArenaManager`: bounded arena allocation, templates, chunk tickets and cleanup.
- `DreamTrials`: shared intro/running/success/failure contract with stage-specific trial logic.
- `GuardianFight`: server phase logic, attacks, health and boss bar, using a vanilla Iron Golem as a peaceful-safe placeholder entity. A dedicated final Guardian entity/model remains future art work.
- `DreamBalance` and `AgarthaConfig`: initial tuning, configurable chance/penalties and bounds; trial-specific timing constants live in `DreamTrials`.
- Client dream presentation: dialogue, camera tracks, reflection rendering, fog, silhouettes and sound.

Common code must not load client rendering classes on a dedicated server. Trial silhouettes and reflections are presentation objects, not normal loot-bearing combat mobs.

## Sleep eligibility and dialogue

On an actually accepted sleep, record the bed dimension, position, safe adjacent wake position, eligibility values and a unique sleep-attempt token. Do not roll on right-click, failed sleep, each sleeping tick or repeated packets. Require the story milestone revealing the Astral route, at least 140 **current** Vril, at least 30 **available** attunement, no Guardian victory and no active/pending dream session. Entry does not spend these resources.

Roll once per eligible sleep attempt with a configurable probability. Persist the rolled attempt so reconnecting cannot reroll the same sleep. Chance and repeat cooldown are tuning decisions; do not silently make every sleep a guaranteed encounter. Recheck story and resources before committing entry.

Select the first incomplete trial in Air → Mirror → Fire → Water order; select Guardian only when all four are complete. Before a trial, show the design's two choices: drift into the dream, or force yourself awake. For a fight dream, show **Face your fears** / **Wake up**. Closing the prompt declines without penalty. No trial begins before the player accepts.

The design's fight-choice bullet still mentions entering an unfinished trial despite locating that choice after all four trials. Resolve this by keeping trial consent and fight consent separate as above. Each completed trial wakes the player; never chain Mirror, Fire or Water directly into another trial in the same night.

## Persistent state and session lifecycle

Store completion flags, Guardian victory, faction-choice status and reward claim independently. Include a schema version with safe defaults for old saves. Keep progress through ordinary death; a failed trial never clears earlier successes.

Persist an active-session recovery record containing session UUID, stage, arena slot, origin dimension/bed/wake position, intro/run state, outcome, penalty amounts and settlement markers. Keep encounter runtime counters server-side; persist enough to settle or safely abort after restart. Never serialize temporary entity references as the sole recovery mechanism.

```text
ELIGIBLE_SLEEP → OFFER → PREPARE → INTRO → RUNNING
                   ↓                       ↓
                DECLINED            SUCCESS / FAILURE
                   ↓                       ↓
                 WAKE ←──────────── SETTLE → RETURN
```

Black out the client immediately when an offer is accepted and maintain the blackout until the Astral scene is visible. Load the bounded arena and safe spawn before transfer. Persist the recovery anchor before removing the player from bed. Run intros on server ticks and enable failure checks only when the running stage begins. A client animation acknowledgement cannot start or complete gameplay.

On trial success, persist its completion before waking. On failure, record one terminal outcome and settle one penalty. Administrative aborts, loading errors and broken resources return without penalty or progression. A voluntary decline is never a failure.

Treat penalties and rewards as recoverable transactions keyed by session ID: store calculated values and before/after balances, reconcile incomplete settlement on load, and never apply the same debit or reward twice. Disconnect during an active attempt leaves a recoverable session, not a fresh roll or a free retry. On reconnect, resume only if the arena is valid; otherwise settle an already-recorded outcome or abort safely without inventing a failure.

## Timeless dimension and multiplayer

Use one registered void Astral dimension with isolated, allocated arena cells. This is logical instancing: do not assume one dynamically registered dimension or one world border per player. Use server-enforced cell bounds, spacing and session ownership; block unauthorized teleportation and inter-cell travel. Start with solo sessions. Party participation from the older dimension contract is deferred until ownership and reward semantics are designed.

Fixed twilight, no weather, no natural spawning, no random world activity and no resource harvesting. Restrict changes to encounter-owned temporary blocks. Use scripted fire blocks within encounter-owned space, with no global fire spread, and use scripted currents. Preserve hunger during intros and trials; allow ordinary hunger drain and regeneration rules during the running Guardian fight. Reset drowning/air exposure while participants are in the dream. All trial survival damage, including fire and lava, is suppressed; Fire uses hurt audio only, with no vanilla burning animation. Suppress vanilla music throughout every dream. Normal combat damage is enabled for the Guardian fight, with lethal damage intercepted as defeat before normal death and item drops occur.

“Timeless” applies to the dream space and its participants, not a pause of the entire multiplayer server. Preserve ordinary sleep advancement in the origin world. Return at a morning wake opportunity, respecting time already advanced by others; do not rewind or independently skip a shared world's clock for each dream exit. Verify an origin-local sleep/wake policy before enabling non-Overworld origins.

Record a per-session snapshot of temporarily altered abilities, effects and movement state. On return clear active flight, including Glide; preserve native creative-mode mayfly without re-enabling flight. Restore other encounter-owned overrides without a full inventory/Vril rollback that would erase penalties or legitimate changes.

## Trial implementation

Arena-local bounds: Air x±24, z=-40..154; Mirror x±8, z=-8..230; Fire x±96, z=-24..232; Water cleanup envelope x±98, z=-12..304 with a 192-block-wide basin and 32-block depth.

During trial play show only a top-centered title: no hints, timer or bar. Preserve the separate consent and result flows.

All intros assemble a memory fragment. Air’s gate physically retreats during the intro; it does not use a perspective illusion or an approach-triggered chase. DreamArena.introTicks sets Air to 180 ticks, facing the rear through tick 160 and turning forward during the last 20; the other trials to 60 ticks and turn forward during the last 20. Keep a safe supporting volume beneath the player until control returns. Intro camera turns must not trigger Mirror/Water rules. Geometry, checkpoint positions, gaze thresholds and timers belong in encounter data. Each trial is brief and completable with ordinary movement, no Path-specific glyph or equipment requirement.

During trials, reject teleport, flight, mount summoning, block placement/breaking and movement-spell shortcuts at their server entry points. Disable sprinting in Mirror and apply a careful 45% movement speed (a little faster than sneaking) without setting crouch pose or eye height. Apply the intended progressive Fire slowdown. Suppress equipment/passive movement overrides that would skip traversal; clear active flight and Glide on return while preserving native creative mayfly. Normal accessibility camera settings must not change success criteria; reduced-motion presentation may replace camera tracks without skipping the server intro.

### Air

- **Intro:** for 180 ticks show the retreating gate from the rear-facing camera through tick 160, then turn forward over the final 20 ticks. The gate physically moves from local z=-20 to z=-28 during the intro; there is no perspective illusion or approach-triggered chase. Retain the occupied foothold.
- **State:** 31 ordered platforms over approximately 150 blocks assemble checkpoint by checkpoint. Each transient platform counts accumulated standing time only: blue initially, red for the last 10 ticks, then actual air after a session-specific 26–34 ticks of contact. Untouched platforms stay visible, and collapsed platforms do not reappear. Stable rest islands remain supported. Sprint input is allowed in Air. Wind grows along the route but only modifies A/D strafe speed while A or D is held; W alone never receives lateral impulse. Keep route platforms non-luminous.
- **Success:** reach the final doorway trigger after traversing ordered segment checkpoints. Wake and mark Air complete.
- **Failure:** cross the void-failure plane or leave arena bounds; cancel falling damage and return with the standard penalty.
- Checkpoint order prevents flight/teleport skips. Warning and collapse must match the supporting block's actual collision.

### Mirror

Current playtest tuning: allow zero to two randomized resets per phase, scheduled 240–480 ticks apart so they occur after meaningful forward progress; each returns the player to that phase's start without increasing failure or retreat state. The final mirror panel is smaller than the first two. Wall and ceiling reflections remain unchanged.

The corridor has walls at x=±4 and ceiling at y=5. Wall and ceiling copies stay attached to their visible surfaces; they do not move in depth with the player. Preserve their distributed positions rather than stacking them at the player's z. Only the three main mirrors reflect depth as `2 * plane - playerCoordinate`. Use transparent walls and ceiling. Start with clearer fog and quieter, sparser effects. Idle footsteps use calcite/deepslate sounds in random bursts of 1–6 steps with varied pauses, positions and pitch; never use amethyst footsteps.

- **Intro:** seal the corridor entrance like a turning page, raise fog and assemble the mirror. End with the player facing the mirror before enabling gaze checks.
- **Presentation:** divide the route into three sequential segments: an initial 24-block section, a 64-block section with one broad mirror and a shadow on the selected side, and a 112-block final section with a timed shadow gap. Crossing checks use feet at local z=23, 63 and 111 for the respective segments. Fill the first chamber's side walls and ceiling with player reflections; vary their vertical scale and let selected copies drift and look around. The final shadow is visible for 140 ticks and absent for 60 in a 200-tick period with a random offset; animate its gait and body independently and keep it faint. Disable sprinting and floor lights. Start with clearer fog and quieter audio, then increase reflection smoke, fog density and sound frequency/volume after each crossing. Play varied, positional footsteps behind a stationary player. Use cosmetic equipment copies only; never clone the inventory into an interactable entity.
- **State:** corridor-forward axis, progress toward the mirror, signed backward movement and turn-away tolerance. Detect retreat from server-observed motion along this axis, not a literal S key: rebinding, gamepads and camera movement must behave consistently. Allow brief retreat jitter; enforce slow movement without crouching or changing eye height. Mirror has no elapsed-time failure.
- **Success:** enter the mirror trigger while facing it. Collapse the reflection and silhouette, mark Mirror complete and wake.
- **Failure:** sideways or away-facing gaze beyond the strict tolerance, sustained backward movement or an attack directed at the reflection. Allow small view/movement jitter with bounded tolerances, but no retreat loophole. The monster's lunge is a failure animation, not an ordinary lethal attack.

### Fire

- **Intro:** use a 180-tick intro. Place the closing doorway farther back, then gradually ignite the visible path while the player looks toward it. Start no global fire spread and do not build a blue glass wall. Start without fire and leave the alternatives visible.
- **State:** a much longer path, large water on the left and intact grass/forest on the right, with ordered pass and failure volumes. Start wide and taper gradually to the current three-block width. Dense early particles fade with progress. Fire fatigue rises from 0 to 45% over 1,800 ticks and is removed cleanly on exit. Do not use soul lights.
- **Geometry:** the 175-block path tapers to three blocks wide, with its summit at height 20 and the caldera centered at local z=184. The ocean lies immediately left and follows the curve; hilly grass and forest lie right. Trees randomly mix spiritwood, great tree, pale, dreambloom and duskwood, including amber and violet laced variants. Hills stay outside the walking route. Intro fire and global fire spread are disabled; fire uses scripted encounter blocks. The blue front advances at 0.085 blocks/tick; initial particles and fog are reduced.
- **Continuous fire and recoverable lava:** after the intro, every dry path column is covered by the registered, non-spreading `DREAM_FIRE` block using the reusable animated `fire_0`/`fire_1` sheets. The advancing blue Dreamfire extinguishes those blocks behind it. Four two-block-long side-lane lava pits interrupt the ground. Their solid bottoms and dry half-slab middle exits allow stepping back onto the route. Lava contact is an obstacle, never a failure condition; the final caldera jump remains a separate success check.
- **Client flame atlas:** resolve animated fire sprites through `AtlasManager.getAtlasOrThrow(AtlasIds.BLOCKS)` (`minecraft:blocks`). `TextureAtlas.LOCATION_BLOCKS` is a GPU texture path, not an atlas registration key; passing it to `AtlasManager` crashes Minecraft 26.1.2 as soon as the Fire HUD renders.
- **Success:** traverse the pass and climb, then jump from the amethyst caldera summit into the volcano throat. Validate launch and descent through the goal volume; success occurs near the lava after the validated descent. Fire and lava cause sound feedback only, not health damage. Mark Fire complete and wake. It does not transition directly to Water.
- **Failure:** leave the pass into intact forest or water, let the visibly advancing fire overtake the player, or remain at the final jump beyond a clearly telegraphed deadline. Trees closing in or a downward water pull stage the failure before waking.
- Suppress fire/lava health damage, clear burning flags server-side and client-side, and cancel the vanilla `FIRE` screen overlay only for Fire-trial participants. Keep scripted hurt/burning audio and the separate dream heat/smoke effects. Use scripted encounter-owned fire blocks without global fire spread. Boundary checks allow standing in the shallow lava and using its exit; ordinary off-route failures still apply.

### Water

- **Intro:** retreating shore, sinking foothold and a rising water wall remove the dry escape. Return control only once swimming is possible.
- **State:** a 32-block-deep, extended bottomless swim basin with forced descent, deep release and forward swimming to a submerged portal. Gaze/exposure and inactivity may drive presentation only; neither causes failure. No elapsed-time failure.
- **Gaze:** accumulate exposure while looking down and decay it while looking ahead. Drive fog and approaching silhouettes from that exposure without failing the player for gaze duration.
- **Bounds and progression:** descent begins at z=64 and reaches y≤-25; release travel begins at z=264. The 192-block-wide basin ends at z=304. Fifty-four spherical air pockets with radius six blocks and radius-five interiors are distributed across x, y and z while the center corridor remains clear. Shells never overlap or breach the basin. Four seeded, winding sea-lantern routes are generated per arena; three reach the obsidian-framed portal at local x=0, y=-18, z=292 and one is a decoy. Keep its entry aperture clear. Sprinting is disabled on both client and server; ordinary forward swimming retains its bounded boost.
- **Movement:** reselect a signed lateral current target every 18 ticks and smoothly interpolate between targets, with magnitude bounded at 0.085 blocks/tick. This changes direction and strength rapidly while remaining counterable. Keep deep monsters and audio. Forward swimming receives a bounded speed boost. Measure progress separately from current; do not fail for idle, attacks or gaze. Keep drowning intercepted.
- **Success:** reach the release phase and enter the submerged portal aperture. Mark Water complete and wake; the next eligible dream offers the Guardian.
- **Failure:** touching a spherical air pocket, leaving/falling out of the water basin, or reaching the surface after diving. Underwater silhouettes are cues, not enemies or equipment checks.

## Failure settlement

Trial failure drains a configurable fraction of current Vril, spends a small configured amount of available attunement and increases corruption. Compute all three once at failure and clamp at valid bounds. Use the existing attunement-spending operation, not the debug setter: penalties must not reduce lifetime-earned attunement or maximum Vril. Clamp corruption through existing Vril rules; do not add a separate cap.

Chance, Vril fraction, attunement debit, corruption increment, trial deadlines and gaze tolerances remain **tunable, unspecified values**. Declare their units and bounds and test boundary cases before choosing release defaults. Restore any suppressed dream regeneration consistently so it cannot erase a penalty before the wake summary is shown.

After waking, summarize the failure reason and actual debits. Lower resources may require recovery before the 140/30 entry gate is met again; retain completed trials. Do not delete progress or impose an unrecoverable debt. The encounter design specifies these costs for trial failures; whether Guardian defeat uses the same costs remains an explicit design decision.

## Guardian combat and rewards

After four completed trials, **Face your fears** starts a fresh boss attempt. Preserve all trial flags after defeat. Server authority owns health, target selection, hit validation, phase timing and arena contraction; clients only render telegraphs and animation.

Implemented prototype combat behavior: a motionless Iron Golem mesh uses phase-specific emissive Guardian textures and faces the player on spawn. Suppress vanilla walk, flower and hurt animations, crack layers and sounds; the arm swing plays when it casts and strikes. The Guardian entity is never flagged invulnerable: every hit from its owner reaches the damage handler. While guarded, the hit is cancelled with sparks where it landed, a brief shell of light and an anvil clang. While the core is exposed, blue flames glow in its chest, and a hit that hurts shows the red flash, damage hearts, crits and a cracking sound. Exposure opens with a crack and a burst of soul fire; the guard returns with a chime and a flash of light. Keep the arena dark; it has no pillars. The fight opens with a 60-tick calm after the intro in which the Guardian only turns to watch. The Guardian never burns: fire is cleared every tick, fire damage is cancelled, and the burning floor leaves a ring around its feet. The arena has a 32-block radius, a transparent floor and a two-block-wide, five-block-high invisible perimeter. No fog or smoke particles are emitted around the floor, for clarity. Every attack is telegraphed by an outer ring, an inner ring that grows to it as the strike nears, an attack-specific cue (rising soul flames for astral currents, sparks drawn into the Sentinel, a thickening beam for the Reflection, falling water for Collapsing water, rising portal motes in the threshold) and a release burst with sound. Astral currents channel for 25 ticks every 80 ticks and come 1–3 at a time: one under the player, extras 5–7 blocks away on separated bearings. The Astral vulnerability platform appears three blocks beside the Guardian, toward the player. In the collapsing threshold the Guardian stays at the arena center and turns to follow the player. Three flame particles appear every six ticks while the player stands on unsupported ground, identifying the surface that begins damaging them after 240 ticks. Hunger drains normally during combat so natural regeneration follows vanilla hunger rules. The custom boss bar draws no title below its bar. Proximity repulsion strengthens through the phases. Every phase requires a random number of successful dodges before an 80-tick attack pause and vulnerability window: Astral 4–7, Forms 5–8, final 4–7. Reroll when immunity returns.

| Phase | Server behavior | Completion / fairness |
| --- | --- | --- |
| Astral trials | Stronger telegraphed currents; random groups of three glass platforms last 180 ticks. Standing on them blocks current pushes and resets floor exposure. After 240 ticks off platforms, take 3 magic damage every 40 ticks. Dodge 4–7 attacks to expose the core | Damage is blocked outside the exposure window; platforms remain reachable from the player's current position |
| Guardian forms | Sentinel melee, ranged reflection and collapsing-water form; dodge 5–8 attacks to expose the core | Stable forms and clear telegraphs; all Paths can counter |
| Collapsing threshold | Contract bounded safe zones; dodge 4–7 attacks to expose the core. Below 25% health each volley casts 1–2 random telegraphed spells, below 5% 2–3; the first targets the player, the rest land a few blocks away | Minimum safe radius eight blocks; no time limit, the phase lasts until one side wins; a desperation volley always leaves a way out |

Prototype balance: one 438-health pool; Astral runs to 75%, the forms to 45%, the collapsing threshold to the end. Hits are scaled by 0.85 and gain half a heart flat on every difficulty. The Sentinel slam has a 5-block radius, and before most slams the Guardian reappears 4–7 blocks from the player. Particles in the arena live at most 24 ticks. Telegraph lengths and the remaining attack values still need explicit balance data; the narrative does not yet supply all values. No attack requires one specific Path, tier-3 ability or gear obtained after this encounter.

On victory, persist Guardian completion and grant the Astral Core entitlement once. Materialize the Core as a recoverable quest reward with claim state rather than relying solely on a floor drop that can be lost during transfer. An absent physical item must not relock an already-earned tier-3 entitlement. Full inventories and reconnects must not duplicate or destroy it. Fire the victory quest event once; stop future dream rolls for this player.

Keep the post-victory faction choice separate from combat completion. Persist its pending state before leaving the arena and provide a later recovery interaction if interrupted. That choice enables the selected Path's tier-4 gate; victory alone enables tier 3. Neither event automatically purchases tiers or bypasses their normal prices. Do not award a guaranteed Threshold Fragment.

## Network and presentation contract

Proposed clientbound session snapshots include session ID, stage, sequence, server start tick, animation duration and bounded visual parameters. Proposed serverbound choice requests include session ID, offer ID and choice enum only. Reject stale, duplicate, foreign-session and out-of-stage requests; rate-limit choices. Do not accept client-reported success, failures, balances, reward claims or camera completion as authority.

Position and gaze checks use server-observed player updates, with latency/jitter tolerances. Send visual exposure/progress corrections at bounded intervals; avoid every-tick full snapshots. Late clients/reconnects receive the current snapshot instead of replaying obsolete intros. Clear fog, camera locks, sound loops and reflection actors on every exit, disconnect and dimension change.

## Recovery and arena cleanup

Stash actual dropped item stacks, including their components, and return them on wake. Full-inventory remainders remain saved and retry each second, on status request, and on login. Validate the origin bed on return. If broken, obstructed or unavailable, use a safe adjacent position, then a valid respawn/world-spawn fallback outside the Astral dimension. Never let a dream replace the player's real respawn anchor. Keep the return record until transfer is acknowledged server-side.

Server restarts, forced dimension changes and invalid sessions must not strand players, repeat penalties or grant completion. Tag temporary entities and blocks by session; recycle cells only after occupants and pending returns are resolved. DreamProgress persists the forced-chunk IDs acquired by the encounter so cleanup releases only those chunks and preserves preexisting administrator-forced chunks. Bound active sessions and template sizes. Never delete the shared dimension or unrelated player data to clean a single arena.

## Delivery milestones and acceptance checks

1. **Foundation:** progress/recovery codecs, eligibility and once-per-sleep roll, consent UI, safe transfer and wake. Verify rejected sleep, repeated packets, declines, broken beds and simultaneous sleepers.
2. **Arena lifecycle:** void resources, isolated cells, loading failure handling, timed intros and presentation cleanup. Test dedicated server, disconnect/restart and two concurrent participants in separate cells.
3. **Four trials:** implement in order with independent success/failure states. Verify independent Air phasing and growing wind, the three Mirror segments and sprint restriction, Fire boundaries, recoverable lava and sound-only fire/lava feedback, and the Water depth band, lateral currents and stable air pockets. Confirm one trial per night and persistent successes.
4. **Costs and restrictions:** validate one settlement per failure, unchanged lifetime attunement/max Vril, bounded corruption, restored temporary overrides and no spell/mount/build bypasses. Inject crashes around settlement boundaries.
5. **Guardian and progression:** implement all phases, safe defeat, once-only Core entitlement, tier-3 check and recoverable faction choice. Verify no tier-4 unlock before choice and no recurrent dreams after victory.
6. **Playtest and tuning:** test all four Paths, ordinary movement without special equipment, latency, alternate controls and reduced-motion rendering. Record chance, attempt duration, failure frequency and resource recovery before choosing default costs and timers.

Use focused unit tests for pure state transitions, geometry/gaze predicates and settlement reconciliation, plus in-game integration tests for sleeping, movement, transfers and visuals. A successful build alone cannot validate a dream trial's readability.
