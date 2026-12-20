# Worn climbing tools and empty-hand controls

Paired Ice Axes fit the new **Climbing Tools** Curios slot. This slot is separate from the belt, so a Climbing Clip can remain equipped. Curios is optional: ordinary held axes continue to work, and rough-rock climbing needs no axes or clip.

With both real hands empty, alternate **left click** and **right click** to climb. Hold **Shift** to slide down; release the keys to hang. Space no longer automatically climbs rough rock. Crouch while standing on the ground to mine instead. On rough rock—cobblestone, mossy cobblestone, deepslate and cobbled deepslate—neither a clip nor worn tools are required. On ice, worn or held ice axes are required.

Worn tools appear as one Ice Axe in each hand on ice, together with the existing cooldown HUD. On rough rock there are no axe models or axe icons. These are rendered tools: no items are inserted into the real main/offhand slots. Accepted ice strokes damage the equipped paired axes; rock strokes do not. Breaking or unequipping the tools removes ice grip and its models/HUD.

Selecting a piton or expedition rope in the main hand enters a **gear hang**, shown by gold pause bars beside the stamina bar. Up/down climbing stops, including Shift and jump, while the actual main-hand item remains visible and available for normal use. Selecting an empty hotbar slot resumes climbing. One pick remains visible in the empty off hand when handling gear on ice.

## Isolated live test

```sh
./tools/validate_climbing_axes.sh
```

This launches **only this feature's** client acceptance with Curios enabled, in a disposable world. It does not invoke the full climbing mechanics validator or extended climbing suite. An optional first argument selects a fresh output directory under which screenshots, camera traces, assertions and logs are saved.

The check drives the actual climbing interaction event handlers and hotbar selection packets. It verifies Curios slot validators and coexistence with a belt clip, synchronized equipment, empty inventory hands, separate rock/ice rendering, alternating input and cooldown rejection, no automatic Space ascent, Shift descent, tool durability and breakage, and piton/rope hangs on both surfaces. A no-tools/no-clip rock case explicitly verifies independent bare-hand climbing. Screenshots are inspected for both hand models, hidden rock HUD and visible held gear/pause indicators.

The dedicated test remains separate while this control change is accepted. Historic full-suite results predate these new controls; old automatic-jump and clipped-rock expectations need updating before a new full-suite result is claimed.

## Result — 2026-12-20

The isolated `build/climbing-axes-feature-02` run passed on Main (26.1.2 with Curios 15) and the 1.21.1 port with its Curios runtime: **86 matching assertions and 11 screenshots per version**, no failures. Both piton-hang windows showed zero vertical motion. Ice screenshots show two rendered picks with empty inventory hands; rock screenshots show bare hands without axe icons; gear screenshots show the actual main-hand item and the gold pause indicator. Unequipping or breaking the worn tools removes ice support without leaving hand items behind.

Only this feature's isolated live test was run for acceptance. The full climbing suite was not run or integrated with this feature yet.
