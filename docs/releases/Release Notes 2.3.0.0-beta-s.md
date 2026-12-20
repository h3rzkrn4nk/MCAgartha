# Sounding and Climbing Snapshot — 2.3.0.0-beta-s

**Beta snapshot for Minecraft 26.1.2, dated 2026-12-20.** Requires NeoForge 26.1.2.129, Java 25 and GeckoLib 5.5 or newer; optional Curios 15.0.0+26.1.2. Use only the jar matching your Minecraft version. Curios is needed for worn axes and the dedicated equipment slots and while it remains optional, installing it is strongly recommended.

While I'm working on preparing the bigger structures for bossfights and writing the story, dialogue and quests (future updates will take a lot longer than the current release frequency), I have a small treat for you: The Sounding (maritime archaeology ) and Climbing (unambiguous) Snapshot!

## Sounding

- Craft a **Sounding Line** from four string and one iron ingot, or find one in expedition loot.
- Use it through ice, snow or open water. Hold it to pay out the lead; the reading reports the depth in fathoms and compares it with your previous sounding.
- A Polar Maw changes the reading: the line runs deeper as you approach, and within 160 blocks it finds no bottom at all.
- A bell answers from the Maw's direction. The echo arrives later from farther away, and the line keeps its most recent soundings so you can compare positions and depth.

## Climbing

- **Toggle climbing:** `/agartha toggle climbing` is available to every player and saves the setting. An optional **Toggle climbing** shortcut is also available in Controls, but is unbound by default.
- **Rough rock:** leave both hands empty and face cobblestone, mossy cobblestone, deepslate or cobbled deepslate. Alternate **left click** and **right click** to pull up. Hold **Shift** to slide down and release the movement controls to hang. The Climbing Clip, axes and Curios are not required. **Space does not climb rock automatically**.
- **Ice:** wear Paired Ice Axes in Curios' new **Climbing Tools** slot and leave both real hands empty. Facing ice shows one rendered axe in each hand and the axe cooldown HUD. Left click swings the main-hand axe; right click swings the off-hand axe. Alternate swings pull you up, Shift slides you down and no input hangs you. Held axes also work. Rough rock stays bare-handed and does not show axe icons.
- **Gear hang:** select an Iron Piton or Expedition Rope. Vertical climbing stops while gold pause bars appear beside the stamina meter. The item stays visible and usable, so you can place or feed gear from the wall. Select an empty hotbar slot to climb again.
- **Piton and free climbing:** place Iron Pitons in sturdy walls, ceilings or floors. A piton can anchor a fixed rope, and a clipped climber can thread rope through additional pitons to extend the route. Bare hands can grip rough rock without a clip or axes; free climbing remains a separate control from the gear hang.
- **Clipping and falling:** press the Agartha action key near a rope or piton to clip in or out. A clipped fall is caught by the harness and stops after a bounded distance, with a small damage hit past two blocks. Hold Jump to haul up, hold Shift to rest and recover stamina, or unclip to return to free climbing.
- **Traverses and junctions:** use rope on a piton while looking along the wall to stretch a traverse between two pitons at the same height. Hang at head height and move hand-over-hand; Shift lets go. A vertical fixed line crossing a traverse becomes a junction piton, so Jump can transfer from the traverse onto the vertical rope and continue upward.
- **Fixed rope:** use an Expedition Rope on a piton or underside to pay a fixed line down the wall. A piton under the end starts the next pitch, and a floor piton can carry a line over an edge. Rope through a piton is climbed like a ladder; the line can be retrieved or reeled back into the inventory.
- The **Rope Brake** is the rest control: hold it and keep still on rope or in the harness to recover stamina. The **stamina bar** tracks grip under the crosshair; at zero you let go and cannot grip again until you recover to 25.
- **Pitons** wear under hard catches and can bend or tear out. An overloaded anchor passes the shock to the next surviving piton on the chain.
- **Mining:** crouch while standing on the ground to use ordinary attack/use behavior instead of starting a wall stroke or use /agartha toggle climbing.
- Worn tools and the belt clip occupy different Curios slots. Ice strokes consume stamina and tool durability; rock strokes do not wear the axes. Unequipping or breaking the axes removes ice support without inserting or leaving fake inventory items.

## Changed: crossings and Maws

- The translucent return platform now sits at the lowest Maw layer, one block above the seam marker. Standing on it is solid; crouching or holding Shift passes through it to cross.
- Maw crossing no longer rotates the camera or changes the player's vertical position. Transformation particles remain visible through the transition, then the screen fades to black before the dimension transfer and fades from black more slowly after arrival.
- The player stays anchored on the return platform during the pre-transfer fade, and arrives at the paired Maw's return platform without a vertical-position reset.
- Fresh Maws provide ice gullies interrupted by stone and deepslate ribs, old expedition anchors, 1–3-block resting ledges along all four walls, and short ropes or traverses. The paired Maw remains visible through the translucent return glass.

