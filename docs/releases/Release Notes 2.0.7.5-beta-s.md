# Agartha 2.0.7.5-beta-s for Minecraft 26.1.2

Snapshot update from **2.0.7.4-beta-s**, dated 11 December 2026. Multiplayer clients and servers both need this version for the updated spell sync.

## Spawns and wildlife

- Hollowed can rarely spawn in dark areas of Agartha away from leylines. Ominous Woods, Sadistic Swamps and the Understory retain their usual Hollowed spawn rules.
- Agartha blocks ambient monster spawns once 70 monsters are loaded in the dimension. The cap covers natural spawns, chunk generation, structures and spawners. Commands, spawn eggs and dispensers can still spawn monsters. Set `hostile_mob_cap = 0` in `agartha-server.toml` to disable the cap.
- Spirit Deer flee more slowly from sprinting or hostile players, giving a sprinting player a chance to catch up.

## Vril and shrines

- Each focus remembers its own prepared spell for each set of active Paths, just like saved spells. Switching focus or changing active Paths restores that profile. Older saves carry their previous prepared spell into Spiritwood Staff profiles.
- After the first Waymarking, kindling another Waystone costs **1,500 blocks** of banked travel in Agartha. The checklist shows the full balance, including travel beyond the cost.
- Dormant Wayshrines, Hollow Altars, Waystones and Star Lenses emit light level 4. Activated shrines keep their existing light levels.
- Crouch-right-click a dormant Star Lens with an empty main hand to rotate it, even when your off hand holds an item.
- Daytime sleep requires Hollow to be active in either Path slot. With Hollow quieted, regular nighttime sleep rules apply.

## Night lighting

- Agartha retains a faint glow at midnight with vanilla lighting and shader packs.
- Suppressed the moonlight shafts in Complementary Reimagined that caused a pale band across distant terrain at night.
- Shader lighting follows Agartha’s day and night cycle. Aligning the sun, moon and shadow directions removes bright block edges in affected shader packs.

## Validation

- Headless Minecraft clients verified rare Hollowed placement away from leylines and regular placement in Ominous Woods and the Understory. The cap check covered the 70th monster, ambient spawn rejection at the cap, player-directed spawn reasons and the disabled setting.
- The clients received independent staff and rod preparations, restored them after switching active Paths, and accepted all 55 prepared-spell profiles. A sprinting survival player closed about 2.6 blocks on the fleeing Spirit Deer in each build.
- All 5,889 automated tests passed. In three passes across three seeds, Agartha generated **42.08 chunks/s** against **44.90 chunks/s** in vanilla Minecraft (**93.7%**). The slowest generation stage had a p95 of 13.75 ms. Both release gates passed.
