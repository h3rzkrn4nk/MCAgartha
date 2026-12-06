# Guardian boss fight: Alpha snapshot checklist

Use this list before publishing the Guardian boss fight (the four dream trials plus the fight) as a public Alpha development build (`-alpha-d`) or pre-release snapshot (`-alpha-prs`). Every box must be ticked on the exact commit you publish. Record the results in the [validation test record](agartha-validation-test-record.md). For step-by-step test details, see the [Guardian prototype playtest](agartha-guardian-prototype-playtest.md).

Debug commands used below: `/agartha boss guardian start <air|mirror|fire|water|guardian>`, `/agartha boss guardian phase <astral_trials|guardian_forms|collapsing_threshold>`, `/agartha boss guardian stop`, `/agartha boss guardian debug effects <on|off>`.

## 1. Build gates

- [ ] `./gradlew build` passes with Java 25, all tests green.
- [ ] Headless dream validation passes: `python3 tools/validate_seed.py 12345 dreams --label snapshot` reports `passed: true`.
- [ ] Note the water arena build time from that report (`water_build_intro_clear_ms`, about 4.4 s at 1.0.3.3). A large jump means the pocket layout regressed.
- [ ] The packaged jar loads in a clean NeoForge 26.1.2.129 instance with only GeckoLib 5.5.2 installed.

## 2. Trials (one run each, normal effects on)

- [ ] **Air:** sprint works (key and double-tap W). Touched platforms turn red, then fall away after about 1.5 s of standing; untouched platforms and rest islands stay. Reaching the doorway passes.
- [ ] **Mirror:** all three mirrors show your reflection with items in the correct hand. The second mirror's shadow is faint; the third mirror's shadow comes and goes behind your reflection. Wall and ceiling reflections drift, about 40% look corrupted, and only some copy your movement. The mirror frame looks correct.
- [ ] **Fire:**
  - [ ] the intro ignites the path from far to near
  - [ ] the chasing wall uses normal fire
  - [ ] the smoke is dense
  - [ ] the meadow path is grass and the volcano climb is obsidian
  - [ ] leaving the path on the volcano says "You strayed from the path."
- [ ] **Water:**
  - [ ] W, A, S, D, jump and sneak do nothing during the intro, then all swim at about the same speed
  - [ ] bubbles wrap each lantern path like a tube
  - [ ] touching a bubble ends the attempt at once, but only when you visibly reach its air, not a block before
  - [ ] the lantern paths are lit sparsely (about one lantern in four is kept)
  - [ ] there are no figures below you
  - [ ] the current is noticeable but always beatable
  - [ ] bubbles come in different sizes, and their tops and floors look clean, without stepped or sloped water faces
  - [ ] each path starts at its own point and crosses another at most twice
  - [ ] the portal is visible from a distance and opens when reached by any of the three portal paths
  - [ ] sinking out of the bottom of the ocean ends the attempt
  - [ ] drifting past a path's bubble wall plays a rising chime and shows a silver trail back to the path before the attempt ends
  - [ ] slipping between bubbles or swimming over or under a path says "You strayed from the silver path."; the start area and the small chamber around the portal are free to swim in
  - [ ] the ocean ends just behind the portal, with no large empty area past the paths
- [ ] Each trial's failure messages read correctly and return you safely home.
- [ ] While the dream offer is open, the arena is readied in the background: after a long read of the offer, accepting enters almost at once. Declining or letting the offer expire leaves no forced chunks behind.

## 3. Guardian fight

- [ ] The arena has no pillars. After the intro there are about 3 seconds before the first attack.
- [ ] The arena is very dark and the sky is completely black; a glow surrounds the Guardian and lights the floor near it; the Guardian itself is fully lit and stays visible from across the arena, and its eyes and core glow brightly in every phase. Platforms glow softly. All attack particles, including the falling water, stay bright and readable. The inventory opens (E) during the fight.
- [ ] The Guardian never catches fire: not from the burning floor, a fire-aspect blade or flame arrows.
- [ ] Boss bar shows the Guardian textures, with **no** text under or behind it (also with Jade installed).
- [ ] **Astral phase:**
  - [ ] 1–3 currents per volley, each telegraphed (outer ring, growing inner ring, rising blue flames)
  - [ ] there is always a way out of the circles
  - [ ] the vulnerability platform appears beside the Guardian, not under it
  - [ ] the burning floor has no smoke and clears when you reach a platform
- [ ] **Forms phase:** Sentinel, Reflection and Collapsing water (a heavy curtain of falling water, with a longer wind-up and wider gaps than the other forms) each have their own wind-up and release effects, and the Guardian swings its arm when casting.
- [ ] **Collapsing threshold:** the Guardian stays in the center and turns toward you. The safe ring shrinks; outside it you burn and are pulled inward, never pushed out.
- [ ] Hit feedback: a hit while guarded shows sparks, a light shell and a clang and does no damage. A hit while the core is exposed (blue flames in its chest) flashes red with damage hearts and a crack. Spell projectiles behave the same way.
- [ ] Defeat says "You were unable to overcome the threshold." and returns you alive.
- [ ] Victory gives exactly one Astral Core and opens the faction choice. Reconnecting does not give a second Core.
- [ ] Rough balance: a player in iron gear with food can win in a few attempts (see the [TODO](../planning/TODO.md)).

## 4. Survival path

- [ ] A survival playthrough reaches the dreams through normal sleep: Ilsa's route, 140 current Vril and 30 available attunement. Cheats only for iron tools/armor and food.
- [ ] Trial failure costs (Vril, attunement, corruption) are applied once. Guardian defeat applies none.
- [ ] Completed trials stay completed after failures, deaths and reconnects.

## 5. Compatibility and performance

- [ ] No crash or missing textures after a resource reload (F3+T) in Fire and in the Guardian fight.
- [ ] With `debug effects off`, cosmetic particles disappear but Fire warnings and Guardian attack rings stay visible.
- [ ] Frame rate stays playable in Mirror (many reflections) and in the Guardian fight (attack particles).
- [ ] Distant Horizons and a common shader pack: trials and fight still render and remain readable. Do this last, once everything above passes.

## 6. Publishing

- [ ] `gradle.properties`, README, Alpha Roadmap and release index show the snapshot version with the right channel (`d` or `prs`).
- [ ] Changelog entry written. For `prs`, release notes exist in `docs/releases/`.
- [ ] Known limitations listed: placeholder arenas and boss model, solo sessions only.
- [ ] Exact tag created with `tools/tag_version.sh`. `p` builds stay private. Publish `d` to GitHub; publish `prs` to GitHub plus Modrinth/CurseForge, with the jar attached.
