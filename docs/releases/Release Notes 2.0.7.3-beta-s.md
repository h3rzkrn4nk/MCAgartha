# Agartha 2.0.7.3-beta-s for Minecraft 26.1.2

Snapshot build for Minecraft 26.1.2. The source snapshot includes the current 26.1.2 branch work and the changes below.

## Fixed and changed

- All spell slots now use one shared outline, icon scale and vertical anchor: prepared spell, left click and every quick cast. This fixes cramped quick-cast spacing at narrow GUI scales and aligns left-click and right-click markers to the same height, including with modifier stacks and active-effect timers. The key label or click marker now has its own line above the active-duration timer. Quickcast slots also show the unavailable marker when their spell cost exceeds the player’s current Vril.
- Standalone active effects and their timers sit to the left of both mouse spell slots, with room for each timer. Mouse and keyboard indicators sit above any duration shown on their spell slot.
- In the Wayfarer lesson, Glide is available on left click and Quick Cast 3; Dash is prepared and on Quick Cast 2. Lesson instructions and validation match.
- Updated version metadata to `2.0.7.3-beta-s`.

## Benchmark

Minecraft 26.1.2, three repetitions for each of seeds 12345, 24680 and 37015: vanilla generated 42.54 chunks/s and Agartha 39.67 chunks/s, a 0.932 ratio. The benchmark passed the 0.85 gate with no failing runs. Full results: [Benchmark History](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/testing/Benchmark%20History.md). Raw evidence: `run/validation/benchmark_20261210T132119Z_68099/summary.json`.
