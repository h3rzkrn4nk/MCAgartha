# Agartha 2.0.7.3-beta-s for Minecraft 26.1.2

**Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · **GeckoLib** 5.5.2 for NeoForge · **Optional Curios API** 15.0.0+26.1.2

This Beta snapshot covers changes since the public 2.0.7.1 Beta snapshot. [Previous release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/releases/Release%20Notes%202.0.7.1-beta-s.md)

## Spell HUD and focuses

- Prepared, left-click and quickcast slots use the same style of outline and sit on the same baseline. Quickcast slots are spaced more tightly and resize to fit smaller GUI widths.
- The right-click indicator appears only while a casting focus is held in either hand. When you put a focus away, its prepared and quickcast slots remain visible until their cooldowns end. Their input markers disappear. Equipped Gauntlets and lessons that allow casting without a held focus still show their available slots. Mouse and keyboard indicators have a separate line above active spell duration. Standalone effects sit to the left of both mouse spell slots, with room for each timer. Cooldowns still appear on the Effect glyph.
- A red X marks spells whose glyphs require an unavailable or quieted Path. The lesson spells you borrow remain available. Quickcast slots also indicate when a spell costs more Vril than you have.
- The client now accepts all 43 supported saved spell profiles. Saved slots are selected by focus type and active Path combination.
- Glyph-wheel slots scale with the wheel to avoid overlap at smaller sizes.

## Dreams and progression

- Recent meditation now raises the chance of both lesson and Guardian dreams. Meditation uses Overworld days, including nights skipped by sleeping. Older meditation histories are migrated approximately.
- Lesson dreams require a focus in the hotbar or off hand, or a worn Vril Gauntlet. Operators can override the chance and conditions using `/agartha boss lesson chance off` and `/agartha boss lesson conditions off`.
- In the Wayfarer lesson, Glide is on left click and Quick Cast 3. Dash is the prepared right-click spell and is also on Quick Cast 2. The lesson supports pathless debug sessions.
- Hollow spells now gain 10%, 20% and 35% strength at Touched, Marked and Hollowing respectively.
- Waymarking tracks horizontal distance travelled in Agartha, including riding. Large position jumps are excluded. The first Waymarking requires no travel. Later Waymarkings use 1,000 blocks each and bank the remainder.

## World and lighting

- Keeper, Hollow, Wayfarer and Seeker shrine sites are grounded more reliably. Terrain around leyline node Wayshrines slopes away from the shrine. These changes apply in newly generated chunks.
- Midnight is darker with and without shaders. With a shader pack, night light is reduced to about a quarter of the pack's original level. Caves, dreams and the Darkness effect keep their lighting.

- The skybox horizon stays fixed as you jump, climb or fly. The Black Sun is drawn closer and appears larger in the sky and in Polar Maw views.

## Benchmark

The three-pass world-generation benchmark used seeds 12345, 24680 and 37015 on Minecraft 26.1.2. Agartha generated **39.67 chunks/s** against vanilla's **42.54 chunks/s**, or **93.2%** of vanilla throughput. The benchmark passed. [Benchmark history](https://github.com/h3rzkrn4nk/MCAgartha/blob/main/docs/testing/Benchmark%20History.md)
