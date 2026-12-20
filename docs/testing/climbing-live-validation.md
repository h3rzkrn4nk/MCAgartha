# Climbing live validation (Main and Minecraft 1.21.1)

Run from the repository root with a working desktop/OpenGL session:

```sh
./tools/validate_climbing_live.sh
```

An optional argument selects a fresh output directory. The default is a unique directory under `build/`. The runner creates a disposable survival world, closes the client when finished, and fails unless both the mechanics report and live client report pass. Existing test worlds are refused so a rerun cannot accidentally reuse modified fixtures. Normal `runClient` launches do not enable these hooks.

The mechanics suite comes from the 26.1.2 Main branch, adapted to 1.21.1 item interaction dispatch, NBT, player movement and login invulnerability. Sections clean up their player state independently and report failures without skipping subsequent sections. A fake player applies tether correction teleports locally because NeoForge's fake network handler ignores them. Impact damage uses a real server player with a mock connection after its login protection expires.

The live scenarios additionally cover all grip/equipment combinations, looking away and unsuitable rock, exhausted controls, rejected same-hand and low-stamina swing packets, synchronized tool wear, packet-driven clipping/unclipping, conservation of personal rope, occupied retrieval, anchor removal, early release and completion of real client piton placement, client pitch payout/retrieval, floor and ceiling controls, braked and grounded recovery, actual disconnect/save/reopen, resource reload while hanging, dimension transitions and death/respawn. The fixture briefly uses creative flight until its chunks arrive, then runs the assertions in survival. The disposable world is marked as having confirmed its experimental-settings warning to keep reopening unattended.

Coverage includes sounding toward a generated Polar Maw; its mixed surfaces, abandoned anchors and resting ledges; rope pitch limits, knots, placement, extension, occupied-line protection and retrieval; axe grip, alternating swings, cooldown, durability, stamina and mantling; clipped rough-wall climbing and gear handling; rope accounting, inventory-limited free descent and correction, harness catches, hauling, rest, persistence and anchor loss; traverses, floor and ceiling pitons, junctions, anchor wear/failure and backup anchors; and ordinary fall damage on the return pad.

The gear interaction matrix invokes the normal client right-click dispatcher with fixture block hits. It checks both hands, vertical and horizontal rope extension, piton insertion, bare-hand retrieval and turning, adjacent piton placement, paired-axe gear hangs and a clipped descent beyond eight blocks. `AGARTHA_CLIMBING_GEAR_ONLY=true` runs the focused interaction matrix, junction transfer and mechanics suite without repeating the other extended scenarios. Fixtures discard item drops from previous teardown before testing inventory changes.

The live portion uses the local player, normal client movement, the integrated server, climbing payloads and rendered OpenGL frames. It checks rope idle/sneak/jump controls, paired axe swings and stamina synchronization, harness catches/hauling/rest stability, rough-wall climbing and traverses. Camera traces include position, stamina, grip state, rotation, health and fall distance. Screenshots cover the gear and harness in first and third person.

Artifacts in the output directory:

- `mechanics.json`: detailed mechanics observations, section failures and overall `ok`.
- `results.txt`, `status.txt` and `summary.json`: live assertions, version, frame count and overall result.
- `progress.txt`: assertions written as they finish, including failures before shutdown.
- `camera.csv`: rendered frame trace.
- `*.png`: client screenshots.
- `launcher.log` and `logs/latest.log`: launch and runtime logs.

This is automated survival and rendering coverage on the default vanilla renderer. Separate multiplayer clients, optional Curios/shader integrations and subjective controls/visual readability still require manual playtesting. Reconnect now closes the real connection, saves the world, reopens it and verifies the restored player, anchor chain, caught height and rope accounting. Each extended scenario has a three-minute timeout; the full run has a twenty-minute timeout.

Compare completed runs from the two branches with:

```sh
python3 tools/compare_climbing_live.py /path/to/port/run /path/to/main/run
```

This requires both mechanics suites and live runs to pass, and the same multiset of successful live assertion names on both versions. It compares behavior rather than timing or FPS.

## Initial port result — 2026-12-20

Passed on the vanilla renderer in `build/climbing-live-07`: all 18 mechanics sections, 21 live assertions, 2,674 rendered frame samples and seven screenshots. The mechanics report contains 185 observations and no section failures. The junction fixture rose 4.19 blocks and ended on vertical rope; the live junction transfer also passed. The settled harness showed zero player position or camera rotation drift in its rest window.

Fixed three differences from Main: missing harness rope rendering, uncapped personal rope reach/payout beyond eight blocks, and the old return-pad cushioning/bounce. The current harness recovery behavior was retained; the imported validator was updated to test it correctly.

`./gradlew test` passed all 6,296 tests, with no failures, errors or skips. This test run includes the production fixes; the subsequent change only expanded the opt-in junction validation. Expected optional Iris/Sodium class warnings and an existing ignored `.DS_Store` resource-path warning were present in the client log; no climbing exceptions occurred in the passing run.

## 2.3.0.2 interaction sweep — 2026-12-20

The full live sweep recorded 162 assertions on Minecraft 26.1.2. The remaining 5 reported failures in that run were traced to drops from fixture teardown and stale mechanics assertions. The final focused run passed all 63 matching live checks, rendered 1,804 frames, and passed the complete mechanics suite. The final test rechecks both hands, rope accounting, gear hangs, free descent, and the junction transfer.

- Full sweep artifacts: `build/climbing-live-interactions-fixed-WlJlhd`.
- Final focused artifacts: `build/climbing-live-gear-final-prJHTP`.

## 2.3.0.2 audit fixes — 2026-12-20

An audit found that the mechanics suite above had not actually passed on this tree: `pitonIntoPitch` and `junctionPlacement` still expected a piton to replace rope, and the suite stopped at its first failure, so later sections never ran. Each section now runs independently and records its own failure (`failures` in `mechanics.json`). The two stale sections were updated to the new piton placement, and these were added:

- `impact_damage` covers every catch: rope (also with climbing toggled off), a short slip under the safe fall distance, a traverse, jumping onto rope overhead, two ice axes on ice, bare hands on cobblestone, and the climbing toggle surviving a respawn.
- `gear_hang_fall`: a clipped climber holding a piton falls until the rope catches (3.9 blocks), then hangs.
- `line_protection`: unclipped climbers' ropes and long clipped leads are protected; rope pays out over a snow layer and refuses water.
- `clip`: spent in the harness without a brake, the climber recovers to the grip threshold and no further.
- `rope_on_piton_click`: clipping through an already roped piton attaches the lead without extending; a second click extends.

Full run with game audio muted: all 169 live assertions and all 21 mechanics sections passed. Artifacts: `build/climbing-live-fix2-203735`.

Paired Ice Axes rendering (same day): held in one hand, they now show an ice axe in each hand, and worn axes show their picks in third person. The axes check asserts and screenshots this (`build/climbing-axes-render-211006`, 92 checks passed). A muted rerun of the full live suite passed all 169 checks and every mechanics section (`build/climbing-live-final-211235`).
