# Release Notes 2.3.0.2-beta-s

## Climbing fixes

- **Piton placement:** right-click an existing rope with an Iron Piton in either hand to place the piton beside it. The existing rope stays in place and is not consumed or replaced.
- **Rope interactions:** hold Expedition Rope in either hand to extend a fixed line or traverse. Right-clicking a rope or piton takes priority over climbing strokes, so you can extend, retrieve or set your climbing gear reliably.
- **Gear hang:** holding an Iron Piton or Expedition Rope alongside Paired Ice Axes keeps you hanging in place while you use the gear. Stow it to resume climbing or descending. Clipped in, it holds you only once the rope has caught your fall: gear in hand no longer stops a fall in mid-air.
- **Fall damage:** catching yourself on a traverse, or jumping onto rope just overhead, now deals the fall's normal damage, as rope, ice walls and rough rock already did. A short slip within the safe fall distance costs nothing. Rope keeps its impact damage when climbing is toggled off.
- **Climbing toggle:** the on/off setting is kept through death and returning from the End. Turning climbing off unclips you and returns the rope you had out.
- **Spent in the harness:** without a Rope Brake, your arms now slowly come back to 25 stamina while you hang still (about 7 seconds), enough to haul up or grip again. The Rope Brake is still the only real rest off the ground.
- **Clipping through a roped piton** only attaches your lead; click again to extend the line.
- **Line protection:** other players cannot break a rope or traverse that someone is climbing, clipped in or not, or the fixed line between a clipped climber and their anchor, however long the lead.
- **Paying out:** rope now hangs over snow layers, grass and vines, and stops at water with a message. A junction made where the rope already ends now reports success.
- Fixed a rare singleplayer thread race in the clip state. Stamina is saved only when it changes.
- **Paired Ice Axes in hand:** held in one hand, they are drawn as an ice axe in each hand (when the other hand is empty), in first and third person. Worn axes in use on ice now show their picks in third person too.
