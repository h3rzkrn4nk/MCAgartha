# Guardian boss fight: Alpha snapshot checklist

Use this list before publishing the Guardian boss fight (the four dream trials plus the fight) as a public Alpha development build (`-alpha-d`) or pre-release snapshot (`-alpha-prs`). Every box must be ticked on the exact commit you publish. Record the results in the [validation test record](agartha-validation-test-record.md). Use a fresh disposable world and Java 25, and repeat the multiplayer rows on a dedicated server.

Debug commands used below: `/agartha boss guardian start <air|mirror|fire|water|guardian>`, `/agartha boss guardian phase <astral_trials|guardian_forms|collapsing_threshold>`, `/agartha boss guardian stop`, `/agartha boss guardian debug effects <on|off>`.

## 1. Build gates

- [x] `./gradlew build` passes with Java 25, all tests green.
- [x] Headless dream validation passes: `python3 tools/validate_seed.py 12345 dreams --label snapshot` reports `passed: true`.
- [x] Note the water arena build time from that report (`water_build_intro_clear_ms`, about 4.4 s at 1.0.3.3). A large jump means the pocket layout regressed.
- [x] The packaged jar loads in a clean NeoForge 26.1.2.129 instance with only GeckoLib 5.5.2 installed.

## 2. Trials (one run each, normal effects on)

- [x] **Air:** sprint works (key and double-tap W). Touched platforms turn red, then fall away after about 1.5 s of standing; untouched platforms and rest islands stay. Reaching the doorway passes.
- [x] **Mirror:** all three mirrors show your reflection with items in the correct hand. The second mirror's shadow is faint and always stands inside the corrupted window, whichever side that is, as you move; the third mirror's shadow comes and goes behind your reflection. Wall and ceiling reflections drift, about 40% look corrupted, and only some copy your movement. The mirror frame looks correct. You walk a little faster than sneaking (45% of normal speed, was 30%; re-test the pace).
- [x] **Fire:**
  - [x] the intro ignites the path from far to near
  - [x] the chasing wall uses normal fire
  - [x] the smoke is dense
  - [x] the meadow path is grass and the volcano climb is obsidian
  - [x] leaving the path on the volcano says "You strayed from the path."
  - [x] the wall waits about 3 s, then speeds up to well under walking pace (about 3.2 blocks/s, reaching the summit after about 66 s; re-test after the third slow-down): a player who walks the forest, sprints the volcano and falls into a few lava pits still reaches the summit a few seconds ahead, while hesitating gets you caught
- [x] **Water:**
  - [x] W, A, S, D, jump and sneak do nothing from the teleport (re-test: the lock now starts while the arena is still preparing) until the intro ends, with no gap in between; afterwards all swim at about the same speed
  - [x] bubbles wrap each lantern path like a tube
  - [x] touching a bubble ends the attempt as you visibly reach its air, with no noticeable delay and not a block before
  - [x] the lantern paths are lit sparsely (about one lantern in four is kept)
  - [x] there are no figures below you
  - [x] the current is noticeable but always beatable
  - [x] bubbles come in different sizes and each is wrapped in a smooth, faint glassy shell, so the stepped water faces at the top and floor no longer read as the bubble's edge, also with Sodium installed
  - [x] each path starts at its own point and crosses another at most twice
  - [x] the portal is visible from a distance and opens when reached by any of the three portal paths
  - [x] sinking out of the bottom of the ocean ends the attempt (only reachable from the deep paths)
  - [x] drifting about 15 blocks from a path plays a rising chime and shows a silver trail back to it; at 17 blocks the attempt ends with "You strayed from the silver path." The start area (the whole width of the ocean before the paths, down to the deep paths) and the small chamber around the portal are free to swim in
  - [x] the ocean ends just behind the portal, with no large empty area past the paths
- [x] Each trial's failure messages read correctly and return you safely home.
- [x] While the dream offer is open, the arena is readied in the background: after a long read of the offer, accepting enters almost at once. Declining or letting the offer expire leaves no forced chunks behind.

## 3. Guardian fight
- [x] The arena has no pillars. After the intro there are about 3 seconds before the first attack.
- [x] The arena is very dark and the sky is completely black; a glow surrounds the Guardian and lights the floor near it; the Guardian itself is fully lit and stays visible from across the arena, and its eyes and core glow brightly in every phase. Platforms glow a little brighter than before (light 8). All attack particles, including the falling water, stay bright and readable. The inventory opens (E) during the fight.
- [x] Particles from past attacks fade out within about a second, so they no longer blur the next telegraph. Telegraph rings stay solid while they last, and the falling water still reaches the floor.
- [x] The Guardian never catches fire: not from the burning floor, a fire-aspect blade or flame arrows.
- [x] Boss bar shows the Guardian textures, with the title "Guardian of the Threshold" just above the bar and no other text under or behind it (also with Jade installed).
- [x] **Astral phase:**
  - [x] 1–3 currents per volley, each telegraphed (outer ring, growing inner ring, rising blue flames)
  - [x] there is always a way out of the circles
  - [x] the vulnerability platform appears beside the Guardian, not under it
  - [x] the burning floor has no smoke and clears when you reach a platform
- [x] **Forms phase:** Sentinel, Reflection and Collapsing water (a heavy curtain of falling water, with a longer wind-up and wider gaps than the other forms) each have their own wind-up and release effects, and the Guardian swings its arm when casting.
- [x] **Sentinel form:** its slam covers a wider ring (radius 5), and the Guardian often teleports close to you (4–7 blocks) between casts.
- [x] **Collapsing threshold:** there is no time limit; the phase lasts until one side wins.
- [x] **Phase split:** Astral runs from full health to 75%, the forms to 45%, the collapsing threshold to the end. Every attack hit deals half a heart more than before (was one heart; nerfed by half a heart after playtest).
- [x] **Desperation:** below 25% health each threshold volley is 1–2 random spells (any of the Guardian's attacks, each with its own telegraph), below 5% 2–3. The first lands on you, the others a few blocks away; there is always a way out.
- [x] **Collapsing threshold:** the Guardian stays in the center and turns toward you. The safe ring shrinks; outside it you burn and are pulled inward, never pushed out.
- [x] Hit feedback: a hit while guarded shows sparks, a light shell and a clang and does no damage. A hit while the core is exposed (blue flames in its chest) flashes red with damage hearts and a crack. Spell projectiles behave the same way.
- [x] Defeat says "You were unable to overcome the threshold." and returns you alive.
- [ ] Victory gives exactly one Astral Core and opens the faction choice. Reconnecting does not give a second Core.
- [ ] Rough balance: a player in iron gear with food and diamond sword can win in a few attempts (see the [TODO](../planning/TODO.md)).
  - Developer run: about 12 minutes, the boss reached 10% health, and it would have been won on the first attempt by a player who already knew every move. Possible on normal. Re-test after the changes, and get independent playtests from players who haven't seen the fight.

## 4. Survival path — deferred to before alpha release 

- [ ] A survival playthrough reaches the dreams through normal sleep: Ilsa's route, 140 current Vril and 30 available attunement. Cheats only for iron tools/armor and food.
- [ ] Offers come only from a completed night's sleep in an Overworld or Agartha bed (default chance 25%, once per night). A failed bed interaction or interrupted sleep gives no offer.
- [ ] Declining or closing the offer with Escape costs nothing and changes nothing. Accepting blacks the screen out until the dream is visible.
- [ ] Each trial is a separate night. After all four are complete, the next offer is the Guardian fight.
- [ ] Failure costs (default: 15% of current Vril, 2 available attunement, +2 percentage points of corruption) are applied once, both for a failed trial and for a Guardian defeat. Lifetime attunement and maximum Vril never drop.
- [ ] Completed trials stay completed after failures, deaths and reconnects.
- [ ] Hunger is frozen in the trials and restored on return. In the Guardian fight it drains normally, and at low hunger natural regeneration stops.
- [ ] After victory, choosing a faction can be deferred and reopened from the journal or from Ilsa. The choice survives reconnects. No more Guardian dreams are offered.

## 5. Debug controls

`/agartha boss guardian start <stage>` and `phase <phase>` start test sessions; `stop` aborts them; `status` prints the saved state and overrides. Non-operators are denied, and console use must name the player.

| Chance | Conditions | Expected sleep behavior |
| --- | --- | --- |
| on | on | Normal story/resource checks and the random roll |
| off | on | Guaranteed offer on an eligible completed sleep |
| on | off | Random roll without story/resource checks |
| off | off | Guaranteed offer without any checks |

- [x] Debug and bypass sessions show their debug label, apply no failure costs and never change saved trial, victory, faction or reward state.
- [x] `debug clear` resets the settings. They survive a reconnect within one server run; a restart restores the defaults.

## 6. Recovery and isolation 

- [not tested, see details] Two players run separate solo dreams on a dedicated server without seeing or hitting each other's Guardian or entering each other's arena. One player's debug toggles do not affect the other. — not tested, planned change anyway: if multiple players sleepand are at the same trial, roll with the highest chance. If one it hits, teleport both players to seperate trial arenas (same arena/multiplayer fight for guardian)
- [x] Disconnect during the offer, loading, intro, trial, fight, result and pending faction choice. Rejoining is safe, with no duplicated outcome and no lost progress. Repeat with a server restart.
- [ ] Expired or stale accepts get a closed reply, never an endless blackout. A duplicate accept while loading or playing does not abort the dream.
- [x] Items dropped in a dream come back on failure, success and abort, with their components intact. With a full inventory they are retried every second, on status requests and on login.
- [ ] Break or block the bed while dreaming: you wake at a safe fallback, never in the void, lava or the Astral dimension.
- [ ] Start a debug dream while flying high in creative (also in Agartha), then fail it: you land on the ground below where you started, in the same dimension, not at the overworld spawn or in the void.
- [x] Spells, quickcast, ender pearls, chorus fruit, elytra/Glide, mounts, building and teleports cannot bypass a trial. On return, flight and Glide are cleared; creative players keep their normal flight but are not left flying.
- [x] After stop, failure or victory the logs show no errors, the arena's chunks are released, and no dream entities remain.

## 7. Compatibility and performance

- [x] No crash or missing textures after a resource reload (F3+T) in Fire and in the Guardian fight.
- [x] With `debug effects off`, cosmetic particles disappear but Fire warnings and Guardian attack rings stay visible.
- [x] Music playing before entry stops in the dream, and no vanilla music starts until you leave. Scripted ambient and hazard sounds stay audible.
- [x] At GUI scales 2–4 and in a small window the offer and faction buttons stay reachable, status text scrolls, and nothing remains on screen after waking.
- [x] Frame rate stays playable in Mirror (many reflections) and in the Guardian fight (attack particles).
- [ ] With a shader pack (Iris), the Astral realm keeps its own sky instead of the pack's End sky: the trials show the plain dark End sky, with no purple nebula or end flashes, and the Guardian fight's sky is completely black. Each trial's fog (Mirror, Fire, Water, Guardian) closes in at about the same distance and color as without shaders. Before the first mirror, the Mirror corridor is as dark as after it, with no bright purple light, and the smoke looks solid, with the first mirror coming out of the fog as you walk up, like the later mirrors. Your reflection in the first mirror is clearly visible, not dark. The second mirror's shadow is visible as a violet trace in its corrupted window. The third mirror's shadow shows faintly behind your reflection as it comes and goes, noticeable but not obvious. No purple patches with straight edges show through (re-test: the sky's depth is now written per pixel). The Agartha sky with shaders still looks as before, since it uses the same draw.
- [ ] Distant Horizons and a common shader pack: trials and fight still render and remain readable. Do this last, once everything above passes.

## 8. Publishing

- [ ] `gradle.properties`, README, Alpha Roadmap and release index show the snapshot version with the right channel (`d` or `prs`).
- [ ] Changelog entry written. For `prs`, release notes exist in `docs/releases/`.
- [ ] Known limitations listed: placeholder arenas and boss model, solo sessions only.
- [ ] Exact tag created with `tools/tag_version.sh`. `p` builds stay private. Publish `d` to GitHub; publish `prs` to GitHub plus Modrinth/CurseForge, with the jar attached.
