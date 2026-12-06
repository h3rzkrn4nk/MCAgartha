# Guardian prototype playtest

Status: **manual checks pending**. This script validates [Alpha milestone D](../planning/Alpha%20Roadmap.md#d-1-boss-prototype), not final art. All five arenas and boss/reflection presentation are placeholders. Use a fresh disposable world and Java 25; repeat multiplayer rows on a dedicated server. Record actual results in the validation test record, not by treating this checklist as a claim of success.

## Normal progression

1. Complete Ilsa's Keeper slice and receive the Spirit Skiff. Choose her Guardian prototype dialogue. Check that the journal records the route and discloses placeholder content.
2. Reach 140 **current** Vril and 30 **available** attunement through normal play. Sleep in an Overworld or Agartha bed at night. Default chance is 25%, once per night. Failed bed interactions and interrupted sleep must not offer a dream.
3. Decline an offer or close it with Escape: no cost, no progress, no transfer. Accept another eligible night's offer: blackout begins immediately and remains until the Astral scene is visible; preparation must finish before transfer; the intro must play without failing the player.
   Re-test expired/missing-session accepts and eligibility changes: receive a closed reply, not an indefinite blackout. A stale token for a current offer reopens that offer without extending its expiry. Duplicate accepts during loading or play acknowledge rejection and re-send the valid encounter state without aborting it.
4. Complete each trial on a separate night. After a failure, confirm earlier trial flags remain passed. After all four, the next successful offer must be the Guardian fight, not another trial.

| Trial | Pass/fall | Optional details |
| --- | --- | --- |
| Air | [ ] Pass: traverse ordered platforms to the doorway.<br>[ ] Fall: missing a checkpoint or falling between platforms fails and returns the player safely. | [ ] Transient platforms turn red for 10 ticks, then become actual air after 26–34 accumulated standing ticks; untouched platforms and stable islands remain solid.<br>[ ] Sprint input works in Air, including when Sprint is bound to Shift. Wind modifies strafe speed only while A or D is held; W plus mouse steering causes no lateral wind drift. |
| Mirror | [ ] Pass: cross the first mirror, second reflection section and timed-shadow gap in order at local feet z=23/63/111.<br>[ ] Fall: turning away, attacking, or sustained retreat fails; brief retreat jitter is tolerated. | [ ] Main reflection is centered with a faint side shadow; first-chamber side/ceiling reflections scale and move.<br>[ ] Check 0–2 phase resets after 240–480 ticks; each returns the player to that phase's start without failure. The final mirror panel is smaller. Verify idle footsteps, no timeout, sneak-equivalent speed without crouch/eye-height changes, disabled sprinting, and escalating fog/sound. |
| Fire | [ ] Pass: follow the route, climb to the summit and descend into the volcano throat.<br>[ ] Fall: the advancing blue Dreamfire catches the player; leaving the pass or missing the final jump fails. | [ ] Check the distant doorway, animated blue Dreamfire ribbon instead of a glass wall, taper over 40 blocks, 175-block length, summit height 20 and caldera center z=184.<br>[ ] Verify the custom DreamFire blocks extinguish behind the front, intro has no spread, two-block pits are recoverable, damage is sound-only, and debug effects do not hide the warning. |
| Water | [ ] Pass: descend from z=64 to y≤-25, reach the release at z=264, then enter the submerged portal at x=0/y=-18/z=292.<br>[ ] Fall: verify failure only on pocket contact, leaving/falling out of the water basin, or reaching the surface after diving. | [ ] Check the 32-block depth, 192-block width, and four generated winding waylight paths: three reach the portal and one is a decoy. Horizontal and vertical turns should be visible; the basin's random current changes about every 18 ticks and stays counterable.<br>[ ] Verify 54 sealed radius-six pockets, the center stays clear, the portal aperture is unobstructed, and gaze/idle/attacks do not fail the trial. |

Arena-local bounds to check: Air x±24, z=-40..154; Mirror envelope x±5, z=-8..230, walls x±4 and ceiling y=5; Fire x±96, z=-24..232; Water basin x±96, z=-12..304, depth 33 (cleanup envelope x±98); Guardian envelope x/z±34, floor radius 32 with a two-block-wide, five-block-high invisible perimeter.

## Latest trial retest

- [ ] Fire: the blue front advances at 1.7 blocks/second. Confirm lighter starting particles/fog, hilly forest terrain, and mixed Agartha wood/leaves including both laced colours. Hills must not obstruct the walking route.
- [ ] Air: wait near an untouched platform and confirm it stays visible. Stand on a transient platform: it turns red for 10 ticks, then collapses after 26–34 accumulated contact ticks. Leaving pauses its contact timer. Sprint works with the configured Sprint key; rest islands remain solid.
- [ ] Mirror: verify the narrower room and lower ceiling; wall/ceiling copies remain attached to their surfaces. The final mirror panel is smaller. Confirm random resets occur deeper into phases, set the player back to the current phase start, and never count as failure. Check the clearer/quieter opening, no amethyst idle footsteps, and varied footstep bursts.
- [ ] Water: verify the radius-six air pockets merge into tubes around the four visible generated waylight paths (335 pockets); three paths reach the portal and one is a decoy. Touching a pocket ends the attempt at once. The basin is wider and longer, the route winds horizontally and vertically, and currents shift direction/strength rapidly while remaining counterable. Sprint stays disabled; vertical swimming controls still work.

Fire crash regression: start Fire, let the intro finish and verify the animated flame HUD renders without `Invalid atlas id`. Repeat after a resource reload (F3+T).

Dream audio regression: start each trial with music playing beforehand; verify the existing track stops on entry and no vanilla music starts until the player leaves the dream. Scripted ambient and hazard sounds should remain audible.

With `/agartha boss guardian debug effects off`, verify cosmetic fog/HUD/particles/emissives disappear but the advancing blue Fire warning and Guardian attack rings remain visible.

Dream dialogue regression: verify the consent and faction dialogue uses the full viewport and keeps its buttons reachable at small window sizes.

Normal trial failure should drain the configured fraction of current Vril, spend configured available attunement and add configured corruption, once. Lifetime-earned attunement and maximum Vril must not decrease. Default costs: 15%, 2 and +2 percentage points respectively. Guardian defeat returns safely without these trial costs. Replenish resources if failure drops below eligibility.

## Guardian and rewards

- [ ] Astral phase: verify the radius-32 arena and invisible perimeter prevent falls, with sparse flame cues on the dangerous ground. Fog and attack particles remain readable without frame drops; the boss bar has no title text beneath it. Dodge 4–7 attacks before an 80-tick vulnerability window; verify the count rerolls after each window. Check random glass platform positions with nine-second lifetimes. Standing on a platform blocks current pushes and resets floor exposure; remaining off platforms over twelve seconds causes recurring damage. No vanilla golem animations, sounds, cracks or red flashes, including when hit.
- [ ] Guardian survival: hunger drains normally during combat. At low hunger, verify natural health regeneration stops; eating restores hunger and normal regeneration rules. Hunger remains frozen in trial stages and is restored on return.
- [ ] Forms phase: test Sentinel, Reflection and water attacks; dodge a newly rolled 5–8 attacks for each vulnerability window. Repulsion is stronger than Astral and weaker than the final phase.
- [ ] Final phase: shrinking safe area, a rerolled 4–7 dodge requirement for each exposure, and timeout all function. Waiting without dodging must never expose the boss. Attacks must damage its exposed core.
- [ ] Defeat/falling returns alive to the origin and permits a later retry; all four trials stay complete.
- [ ] Victory records tier-3 entitlement, delivers one Astral Core and opens faction choice. Full inventory defers delivery until space is available and Dream status is reopened.
- [ ] Choose a faction or defer and reopen from the journal or Ilsa; entitlement persists through reconnect. Tier-4 choice is not an automatic tier purchase.
- [ ] Reopen status repeatedly and reconnect after victory: no duplicate Core and no more natural Guardian dreams.

## Operator test matrix

Use `/agartha boss guardian start air`, `mirror`, `fire`, `water`, or `guardian`; accept the offer. Use `/agartha boss guardian phase astral_trials`, `guardian_forms` or `collapsing_threshold` to test each fight phase. `stop` aborts debug sessions; `status` prints saved state and overrides. Console must name the player after the command arguments. Non-operators must be denied.

| Chance | Conditions | Expected sleep behavior |
| --- | --- | --- |
| on | on | Normal resource/story checks and configured random roll |
| off | on | Guaranteed offer on eligible completed sleep |
| on | off | Configured random roll without story/resource checks |
| off | off | Guaranteed offer without story/resource checks |

Debug-start and bypass sessions must show their debug label, apply no trial penalties and never change permanent trial/victory/faction/reward state. Clear settings with `/agartha boss guardian debug clear`; reconnect preserves settings within one server run, restart restores defaults. Normal saved progression is tested with both toggles on, not via a bypass.

## Recovery, isolation and presentation

- [ ] Two players can occupy different solo cells without seeing/hitting each other's boss or entering the other's arena; a target player's debug toggles do not affect the other.
- [ ] Disconnect during preparation, intro, traversal, combat, result and pending faction choice. Rejoin safely with no duplicated outcome or lost earlier progress. Repeat with server restart.
- [ ] Exercise drop return on failure, success and abort with item components intact. Fill the inventory and verify saved remainders retry every second, on status request and on login. Break/obstruct the bed while the participant dreams; return to a safe fallback, never void/lava or an Astral respawn point.
- [ ] Test spells, quickcast, pearls, chorus fruit, elytra/Glide, mounts, block placement/breaking and teleport attempts for trial bypasses. On return confirm active flight and Glide are cleared; creative players retain native mayfly but are not left flying.
- [ ] Verify non-Air intros last 60 ticks and turn forward during the final 20. During each trial the only HUD is a top-centered title, with no hints, timer or bar.
- [ ] GUI scales 2–4 and small window: consent/faction buttons remain accessible, status text scrolls, HUD/fog does not hide route/telegraphs, no overlays remain after return.
- [ ] Inspect client/server logs for errors; verify released arena chunk tickets and no lingering cosmetic/Guardian entities after stop, failure or victory.

## Automated checks

- `./gradlew build`: full compilation and unit/data tests.
- `python3 tools/validate_seed.py 12345 dreams 0 --label guardian-prototype`: dedicated-server registry/command and arena build/intro/cleanup smoke check in a new disposable world. This does not exercise human movement, live multiplayer or full sleep UI.
