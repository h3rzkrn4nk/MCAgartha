# Climbing and Sounding — 2.3.0.0-beta-s

**Beta snapshot for Minecraft 1.21.1, dated 2026-12-20.** Requires NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6; optional Curios 9.6.1+1.21.1. Use only the jar matching your Minecraft version. Curios is needed for worn axes and the dedicated equipment slots; held axes and bare-hand rock climbing also work without Curios.

This snapshot freezes the current climbing work. It includes the expedition kit, mixed climbing routes around Polar Maws, and the newly verified empty-hand/worn-tool controls. The rest of the 2.2.1.0 Beta content remains available; this release does not claim new world-generation benchmarks or a completed campaign.

## Sounding

- Craft a **Sounding Line** from four string and one iron ingot, or find one in expedition loot.
- Use it through ice, snow or open water. Hold it to pay out the lead; the reading reports the depth in fathoms and compares it with your previous sounding.
- A Polar Maw changes the reading: the line runs deeper as you approach, and within 160 blocks it finds no bottom at all.
- A bell answers from the Maw's direction. The echo arrives later from farther away, and the line keeps its most recent soundings so you can compare positions and depth.

## Climbing controls

- **Toggle climbing:** `/agartha toggle climbing` is available to every player and saves the setting. An optional **Toggle climbing** shortcut is also available in Controls, but is unbound by default.
- **Rough rock:** both hands empty, alternate **left click** and **right click** to climb. Hold **Shift** to slide down; release input to hang. No Climbing Clip or axes are required. Rough surfaces include cobblestone, mossy cobblestone, deepslate and cobbled deepslate.
- **Ice:** wear Paired Ice Axes in Curios' new **Climbing Tools** slot and leave both real hands empty. The same click/Shift controls apply, with a rendered axe in each hand and cooldown icons. Held axes remain supported. No axe models or axe icons appear on rough rock.
- **Gear hang:** select an Iron Piton or Expedition Rope. Up/down climbing stops and gold pause bars appear beside the stamina meter. The selected item stays visible and usable; on ice, the free off hand keeps its rendered pick. Return to an empty hotbar slot to climb again.
- **Piton and free climbing:** place Iron Pitons in sturdy walls, ceilings or floors. A piton can anchor a fixed rope, and a clipped climber can thread rope through additional pitons to extend the route. Bare hands can grip rough rock without a clip or axes; free climbing remains a separate control from the gear hang.
- **Clipping and falling:** press the Agartha action key near a rope or piton to clip in or out. A clipped fall is caught by the harness and stops after a bounded distance, with a small damage hit past two blocks. Hold Jump to haul up, hold Shift to rest and recover stamina, or unclip to return to free climbing.
- **Traverses and junctions:** use rope on a piton while looking along the wall to stretch a traverse between two pitons at the same height. Hang at head height and move hand-over-hand; Shift lets go. A vertical fixed line crossing a traverse becomes a junction piton, so Jump can transfer from the traverse onto the vertical rope and continue upward.
- **Fixed rope:** use an Expedition Rope on a piton or underside to pay a fixed line down the wall. A piton under the end starts the next pitch, and a floor piton can carry a line over an edge. Rope through a piton is climbed like a ladder; the line can be retrieved or reeled back into the inventory.
- **Mining:** crouch while standing on the ground to use ordinary attack/use behavior instead of starting a wall stroke.
- Worn tools and the belt clip occupy different Curios slots. Ice strokes consume stamina and tool durability; rock strokes do not wear the axes. Unequipping or breaking the axes removes ice support without inserting or leaving fake inventory items.

## Changed: crossings and Maws

- The translucent return platform now sits at the lowest Maw layer, one block above the seam marker. Standing on it is solid; crouching or holding Shift passes through it to cross.
- Maw crossing no longer rotates the camera or changes the player's vertical position. Transformation particles remain visible through the transition, then the screen fades to black before the dimension transfer and fades from black more slowly after arrival.
- The player stays anchored on the return platform during the pre-transfer fade, and arrives at the paired Maw's return platform without a vertical-position reset.
- Fresh Maws provide ice gullies interrupted by stone and deepslate ribs, old expedition anchors, 1–3-block resting ledges along all four walls, and short ropes or traverses. The paired Maw remains visible through the translucent return glass.

## Expedition kit and fixes

- Sounding Line, expedition ropes, Iron Pitons, Rope Brake and Climbing Clip, with fixed pitches, traverses, floor/ceiling anchors, stamina, harness catches and rope retrieval.
- A separate **Climbing Tools** Curios slot for Paired Ice Axes, alongside the existing belt clip.
- Expedition Maw chests contain one Paired Ice Axes item instead of two single axes.
- A focused live client test for worn tools, empty-hand controls, cooldowns, durability, breakage and gear hangs.
- Hanging rope movement and saved catches retain their locked geometry; hauling does not leave a residual upward impulse when it stops.

The Sounding Line records depth readings and helps track a Polar Maw. Pitons and rope support multiple pitches, traverses, floor/ceiling anchors, harness catches, hauling and retrieval. Stamina, falls, anchor wear and failure still matter. Fresh Maws now have more frequent one-to-three-block resting ledges along all four walls. The translucent return platform sits at the lowest Maw layer, one block above the seam marker; the paired Maw renders through the glass. Sneak through it to transfer: transformation particles lead to a fade to black, then the destination appears from a slower fade from black without rotating the camera.

## Port-specific changes

- Restored harness rope rendering, the eight-block personal lead limit, version-correct climbing recipes and ordinary return-pad fall damage.
- `/agartha reload` reloads the current server settings and active data packs; startup-only settings still require a restart.
- Experimental tuning hooks exist only in `p` and `d` builds. They are **not included in this `s` snapshot jar**, which uses checked-in defaults.

## Verified state and remaining work

- Release build verification: `./gradlew build` passed, including **6,296 unit tests**, with no failures or skipped tests.
- The isolated worn-tools/empty-hand live feature test passed on both Minecraft versions: **86 matching assertions and 11 screenshots each**. It checks slot validation, real empty hand slots, bare-hand rock climbing without a clip, alternating clicks, cooldown rejection, Shift descent, tool wear/breakage, and piton/rope hangs. Recorded piton-hang windows had zero vertical motion.
- The earlier expanded climbing pass and its camera traces are historical evidence. The final control changes have **not** been integrated into or accepted by the complete climbing suite yet; automatic-jump and clipped-rock expectations need updating first.
- Multi-client multiplayer, shader/Curios combinations beyond the focused run and subjective climbing balance remain unverified. Quests are disabled by default on both versions. On Main, use `-Dagartha.quests=true` to enable them explicitly. Quest progression was not part of this focused live run.
- Existing C2ME/OpenCL terrain caveats from [2.2.1.0](Release%20Notes%202.2.1.0-beta-s.md) still apply; no new compatibility or performance result is claimed here.

[Current controls and focused test](../testing/worn-climbing-tools.md) · [General climbing validation](../testing/climbing-live-validation.md)

## Build provenance

Built from the current `1.21.1-port` working tree based on commit `e5f7edc04913`, including local changes. This is not a clean-commit snapshot. The release bundle contains the source tree, required build files, SHA-256 checksums and a manifest identifying the base commit and dirty state. Historical live-test artifacts were produced before the version bump and the Main quest-default change; the quest-default change does not constitute a new live climbing run.

Jar: `agartha-1.21.1-2.3.0.0-beta-s.jar`.
