# Agartha: The Hollow Realm — 2.0.7.3-beta-s for Minecraft 1.21.1

**Minecraft:** 1.21.1 · **NeoForge:** 21.1.268 · **Java:** 21 · **Channel:** Beta snapshot

This snapshot brings the 1.21.1 port from the public `1.1.0.2-alpha-prs` baseline to the Beta feature set. The earlier Beta overview is [2.0.7.1-beta-s](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/releases/Release%20Notes%202.0.7.1-beta-s.md), which documents the transition from Alpha to Beta. The changes below cover the port's subsequent fixes and this snapshot's HUD and lesson updates.

## Features and changes

- Includes the Beta progression introduced since the Alpha baseline: four Paths, 68 glyphs, five tiers, spell levels and mastery, corruption and standing, Path shrines and rituals, lesson dreams, focuses and the Vril Gauntlet. See the [2.0.7.1 Beta notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/releases/Release%20Notes%202.0.7.1-beta-s.md) for the full feature list.
- Agartha cobble recipes, magma and blue-ice veins, rare sugar-cane springs, effect timers and cooldowns, six saved spells per focus, and the Agartha Action key for diving a Spirit Skiff.
- Tougher Guardian trials, lesson and shrine fixes, shrine structures and the expanded build height from the Beta feature set.
- Recent meditation raises lesson and Guardian dream chances; meditation history counts Overworld days including nights skipped by sleeping.
- Lesson dreams require a focus in the hotbar, off hand or worn Gauntlet. Operators can override lesson chance and focus conditions with `/agartha boss lesson chance off` and `/agartha boss lesson conditions off`.
- Wayfarer lesson: Glide casts on left click and Quick Cast 3; Dash is prepared and casts on Quick Cast 2. Lesson text and validation were updated.
- Scaled glyph-wheel slots with the wheel to avoid overlap at smaller wheel sizes.
- Darkened midnight in both shader and vanilla rendering; shader-pack night lighting is dimmed to one quarter of its prior contribution. Caves, dreams and the Darkness effect are unchanged.
- Waymarking tracks distance travelled in Agartha (including riding, excluding teleportation), consumes each 1,000-block requirement and banks excess distance for later Waystones.
- Grounded Keeper, Hollow, Wayfarer and Seeker shrine sites and graded node Wayshrine edges in newly generated chunks.
- Fixed world creation with five multi-item rituals, corrected crop and transparent block render layers, restored the glyph-wheel background and optional Curios support.
- Fixed the missing player skin while diving a Spirit Skiff in third person.
- Aligned the prepared-spell right-click icon with the left-click and quick-cast icons, accounting for the full glyph stack and effect timers.

## World compatibility

Back up existing worlds before updating. New or adjusted structures and terrain features appear in chunks that have not been generated yet. This is a Beta snapshot and may need further worldgen and balance changes.

## Benchmark

Minecraft 1.21.1, three repetitions each for seeds 12345, 24680 and 37015: vanilla generated 35.07 chunks/s and Agartha 34.82 chunks/s (0.993 ratio). The benchmark passed throughput and stage-time gates with no failing runs. The nine vanilla samples were reused from the completed baseline; only Agartha was rerun. [Benchmark history](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/testing/Benchmark%20History.md). Raw evidence: `run/validation/benchmark_agartha_only_20261210T141836Z_100612/summary.json`.
