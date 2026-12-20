# Release Notes 2.3.0.1-beta-s

Beta snapshot for Minecraft 1.21.1, released December 20, 2026.

## Climbing fixes

- Every Maw expedition camp journal chest contains Paired Ice Axes, a Climbing Clip, a Rope Brake, 4–6 Iron Pitons and 32–48 Expedition Rope. The kit is guaranteed in both camp layouts.
- When clipped in and climbing or descending without a fixed rope, Expedition Rope pays out from the inventory for as long as there is rope available. The eight-length limit is gone. Rope still returns to the player when they move closer to the anchor or unclip, and falls still lock the rope at the length previously paid out.
- Fixed-rope pitch lengths continue to depend on the material supporting the piton.

## Validation

- The earlier 2.3.0.1 Gradle build passed all 6,299 JUnit tests.
- The focused free-descent check passed with 12 rope lengths, available-rope enforcement and rope recovery.

Snapshot source base: `c2c9048b`, with the 2.3.0.1 changes in the worktree.
