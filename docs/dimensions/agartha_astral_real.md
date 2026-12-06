# `agartha_astral_real`

`agartha_astral_real` is the Astral Realm used for the Guardian of the Threshold and its four prerequisite dream trials. It is a registered void dimension with temporary, isolated encounter cells, not a second explorable world. **Alpha prototype: placeholder arenas and assets; final art and balance are pending.** See the [technical implementation](../bosses-technical-implementation/Guardian%20of%20the%20Threshold.md).

## Access

- The production story milestone reveals the Astral route during **Beyond the Threshold**. Alpha substitutes an explicit Guardian prototype dialogue with Ilsa after receiving the Spirit Skiff.
- Completed Overworld sleep can offer a dream with at least 140 current Vril and 30 available attunement. The initial chance is 25%, checked at most once per night.
- Consent assigns a solo cell for the first unfinished trial (Air, Mirror, Fire, Water), or the Guardian once all four are passed. Each trial ends with waking; progress persists between nights.
- The older physical Atlantis gate/observatory-return design is superseded by sleep entry and bed return. Party fights are deferred.
- Normal Maw, Crustglass and Overworld-to-Agartha crossing logic never targets this dimension.
- Arena preparation must finish before transfer. Scripted intro and server-owned rules begin only after consent; operator debug commands use the same arena/session infrastructure.

## Dimension contract

| Property | Specification |
| --- | --- |
| Registry ID | `agartha:agartha_astral_real` |
| Persistence | Shared registered dimension; clear temporary cell geometry/entities and release tickets after attempts. Never delete the shared world to reset one encounter |
| Respawn | Never set as a bed or respawn-anchor dimension; outcomes return to the recorded bed-adjacent wake position or safe fallback |
| Time | Fixed dream lighting/End-sky placeholder; no normal day/night cycle. Origin-world time follows ordinary multiplayer sleep |
| Weather | Disabled; visual cloud and water movement are controlled by the arena |
| Gravity | Normal gravity on stable platforms, with short scripted low-gravity zones during astral trials |
| World border | Per-session server-enforced bounds in separated cells; no assumption of a separate vanilla world border per player |
| Building | Block placement and destruction disabled except for encounter-owned temporary blocks |
| Mob spawning | Natural spawning disabled; only encounter-controlled Astral mobs and the Guardian may appear |
| Inventory | Ordinary player inventory and equipment; quest state and rewards are server-authoritative |

## World generation

The prototype uses bounded generated greyboxes in cells spaced 512 blocks apart:

- **Air:** forming, crumbling jump platforms over void with stable rests and wind.
- **Mirror:** sealed fog corridor, assembling mirror plane and delayed corrupted reflection.
- **Fire:** burning pass between intact forest and water, volcanic climb and jump throat.
- **Water:** sinking shore, a 192-block-wide swim volume extending to local z=304, forced descent/release, and four generated winding waylight paths; three reach the portal and one is a decoy.
- **Guardian:** radius-32 combat platform with an invisible perimeter, three outer anchors, temporary platforms, sparse floor/telegraph particles, a burning-ground cue and contracting safe area.

Temporary geometry illustrates mechanics, not final production dressing. Final arena composition can add ship silhouettes and inverted water without changing the saved stage/return contract.

Use the Dreaming Ocean palette—dark prismarine, blue-grey Vael masonry, calcite, pale blue Moonglass, amethyst and restrained Vril light—but make the arena readable against the darkness. The horizon should suggest an endless ocean without generating an explorable ocean or additional structures.

## Safety and lifecycle

- Save the origin, abilities, survival snapshot and any suspended movement effects before entry; restore encounter-owned overrides on return. Hunger is preserved during intros and trials, then follows normal drain and regeneration rules during Guardian combat.
- On disconnect/restart, safely abort the interrupted attempt and return on login, retaining completed trials and already-settled outcomes. Do not invent a failure penalty for an administrative abort.
- Prevent normal dream death/item drops; trial failure uses the configured Vril/available-attunement/corruption costs instead. Guardian defeat currently has no trial resource penalty.
- Prevent duplicate sessions, other-player boss damage, trial teleport/mount/spell shortcuts and block harvesting. Persist victory/Core claim/faction choice independently.
- Clear temporary blocks, cosmetics and boss state before releasing the cell's tickets. Stop callbacks and client fog/overlays on every exit.

## Encounter integration

The [Guardian of the Threshold](../bosses/Guardian%20of%20the%20Threshold.md) owns the phase machine, arena lock and Astral Core reward. The [Hollow King](../bosses/Hollow%20King.md) remains an Agartha Understory boss and does not use this dimension; its Hollowed story consequences may alter the Guardian's dialogue and post-fight choice, but not the arena's core rules.
