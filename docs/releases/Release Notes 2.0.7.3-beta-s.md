# Agartha 2.0.7.3-beta-s for Minecraft 1.21.1

**Minecraft** 1.21.1 · **NeoForge** 21.1.268 · **Java** 21 · **GeckoLib** 4.9.6 for NeoForge · **Optional Curios API** 9.6.1

This snapshot takes the 1.21.1 port from public Alpha 1.1.0.2 to Beta. Back up existing worlds before updating. New terrain, resources and structures appear in unvisited chunks and may form seams with older terrain. [Previous 1.21.1 release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/port/1.12.1/docs/releases/Release%20Notes%201.1.0.2%20-%201.21.1.md)

## Magic, gear and progression

- There are now 68 glyphs across Keeper, Hollow, Wayfarer and the new Seeker Path. Visit three leyline nodes to unlock Seeker. Up to two Paths can be active, and quieted Paths keep their progress. The primary Path governs passive Vril recovery. Path tiers add passives and unlock glyphs.
- Progress through five Path tiers, ten spell levels and three Mastery choices. Guardian victory opens tier 4 and faction choice opens tier 5. Faction standing affects casting costs, some lesson requirements and shrine access. Corruption now reaches 100% and can cause Vril burnout.
- Relic Tablets, Glyph Scrolls, deeds, faction choice and lesson dreams provide glyphs outside normal shrine progression. The Debug Wayshrine can awaken any Path and teach every glyph.
- Spiritwood and Moonglass Staffs, the Vril Rod and Hollowbone Focus each keep six saved spells for each active Path combination. Left click casts saved spell 1 and the five quickcast keys cast slots 2–6. Right click casts the bound spell. The Vril Gauntlet has three separately inscribed spells and supports the optional Curios hands slot.
- Added the Glyph Chisel and Glyph Fragments, Vril and Hollowbone Lanterns, Hollowbone Charm, Moonglass and Moonglass Dust, Sunshard and Rimeshard, five brews, Dried Lanternfruit, Choir Bread and Deepwheat Bales. Leyline crystals slowly replenish their charge.
- Agartha cobble can craft furnaces, brewing stands and the stone tools available in Minecraft 1.21.1. [Full Beta feature inventory](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/releases/Release%20Notes%202.0.7.1-beta-s.md)

## Shrines and world

- Each Path has its own shrine, rest benefits and awakening ritual. Kindle the Wayshrine, perform the Feeding at the Hollow Altar, Waymark at the Waystone or align the Star Lens. Seven further rituals add Cleansing, Binding, Unlearning, Rain, Return, Sigil-making and Rekindling. Shrine menus now include spell levels, Mastery and progression.
- Waymarking counts horizontal travel in Agartha, including riding, and excludes large position jumps. The first Waymarking requires no travel. Later Waymarkings use 1,000 blocks each and save any excess.
- Added Hollowed shrine ruins, Wayfarer and Seeker camps, the floating Seeker Observatory, Jungle Temple and Castle in the Sky. Existing Vael sites were reworked, shrine sites are more common and grounded more reliably, and terrain around leyline node Wayshrines is graded. Elder Ilsa's marked Wayshrine remains visible until your first Kindling.
- Agartha's build limit rises from Y 383 to Y 767. Land is gentler, with smaller Ominous Woods, Sunscorch Scrub and Hot Springs, and larger Verdant Canopy and Plains. Volcanoes are less frequent. Added magma and blue-ice veins and rare sugar cane springs. Grove leaves now count as leaves.
- The skybox horizon stays fixed as you jump, climb or fly. The Black Sun is drawn closer and appears larger in the sky and in Polar Maw views.
- Agartha's midnight is darker with and without shaders. The shader version dims night light to about a quarter of the pack's original level.

## Dreams, HUD and travel

- The Guardian has 745 health and revised trials and phase thresholds. Spells cost 30% of their usual Vril in the fight. Lessons teach Shadowsight, Hollow Step, Light, Dash, Glide and Far Eye. Players with Hollow as their primary Path sleep during the day.
- Recent meditation raises lesson and Guardian dream chances, and it counts skipped nights on the Overworld day clock. Lessons require a focus in the hotbar or off hand, or a worn Gauntlet. Operators can override the chance and conditions using `/agartha boss lesson chance off` and `/agartha boss lesson conditions off`.
- Glide is on left click and Quick Cast 3 in the Wayfarer lesson. Dash is on right click and Quick Cast 2. These controls also work in pathless debug sessions.
- The glyph wheel filters available glyphs and scales its slots with the wheel. Prepared, left-click and quickcast slots use the 26.1.2 layout with matching outlines, a shared baseline and tighter spacing. A red X marks spells locked by an unavailable or quieted Path. The HUD shows spell cooldowns, status durations and input labels. The right-click indicator appears only while a casting focus is held in either hand. Without a held focus, the prepared spell and saved slots 1–6 are visible only while cooling down. Their input markers disappear. Equipped Gauntlets and lessons that allow casting without a held focus still show their available slots. Mouse and keyboard indicators sit above active spell durations. Standalone effects and their timers sit to the left of both mouse spell slots, with enough space for each timer.
- The Spirit Skiff is faster and no longer makes a rowing sound. At Wayfarer tier 2, hold Agartha Action (default V) to dive and Jump to rise. Its lit air bubble stays around the skiff while submerged, and the empty skiff hovers. Diving uses 2 Vril per second. Riders stay seated underwater in third person, and an underwater skiff accepts riders while its owner can sustain the bubble.
- Fixed five multi-item rituals that could stop world creation. Corrected crop and transparent block rendering, restored the glyph-wheel background and restored optional Curios support.

## Benchmark

The three-pass world-generation benchmark used seeds 12345, 24680 and 37015 on Minecraft 1.21.1. Agartha generated **34.82 chunks/s** against vanilla's **35.07 chunks/s**, or **99.3%** of vanilla throughput. The benchmark passed both gates. All nine Agartha samples were rerun against nine previously collected vanilla samples. [Benchmark history for the port](https://github.com/h3rzkrn4nk/MCAgartha/blob/port/1.12.1/docs/testing/Benchmark%20History.md#1211-port-benchmark)
