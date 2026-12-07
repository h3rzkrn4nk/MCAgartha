# Agartha: The Hollow Realm — Design Document

## 1. Overview

A core mod (dimension, Vril magic, sky, quests) plus a light, magic-focused modpack. Beneath the polar ice the world is hollow and lit by a **Black Sun**. Players descend through a polar shaft, turn over as they cross the seam, and explore a tropical inner world of temples, singing crystals and the ancient Vael. Influences: *The Coming Race*, Atlantis, Shambhala, *Journey to the Center of the Earth*, Zelda-style temple puzzles. The focus is learning the world over building machines.

Nothing is explained for the player: they learn Agartha like a language, by listening, noticing patterns and being taught. Every hour should offer something to find, read or understand, not only something to fight. Story and place come before loot, magic is learned through glyphs and rituals instead of mana tanks, and the sky, crossing and sound are core features.

**Platform:** Minecraft 26.1.2, NeoForge 26.1.2.x, Java 25, singleplayer first.

### Pillars

1. **Wonder before danger.** The Black Sun, the first crystal choir and the first temple land before any serious threat.
2. **Knowledge is power.** Progress comes from glyphs, leylines and trust more than from grinding.
3. **The world is the puzzle.** Landmarks, light and sound guide the player. Waypoints are a last resort.
4. **Choices with weight.** Three endings, gated by earlier decisions.
5. **Respect the player's time and setup.** Sky, camera motion and particles can be turned down, and the mod plays well with others.

### Scope targets (validate in the vertical slice)

| Item | Target |
| --- | --- |
| Players | Survival-adventure and exploration-pack players, solo or small servers |
| Main story | 15 to 25 hours, plus side content |
| Biomes | 26 |
| Structure types | 8 to 10 |
| Bosses | 3, plus optional minibosses |
| Spell glyphs | 55 at 1.0 (all 49 core glyphs and 6 relics); all 61 at 2.0. See [Release targets](../magic/Glyph%20Compendium.md#release-targets) |
| Conveyances | 6 |
| Named NPCs | 6 core, plus rotating visitors |

## 2. Lore

The **Vael** sank beneath the ice before a surface cataclysm. They did not build the Black Sun; they woke it through ritual, song and the shaping of **Vril**, a living life-force. The Sun is now dimming, and the player is called by dreams, omens or an old expedition journal.

### History

1. **Descent:** the Vael sink beneath the ice as the cataclysm begins.
2. **Waking:** they wake the dark star with a choral ritual, the Sun-song.
3. **Long Day:** centuries of peace without night.
4. **Schism:** disagreement over how far to push Vril splits them into three paths.
5. **Dimming:** the Keepers dwindle, voices leave the song and the light falls.

### Central mystery (spoilers)

The Sun is not dying. It is a living thing sustained by the song, and too few voices remain. The Hollowed tried to feed it their own Vril instead. The player discovers this gradually.

### Factions

| Faction | Belief | Home | Offers | Wants | Danger | Ending |
| --- | --- | --- | --- | --- | --- | --- |
| **Keepers** | Tend and remember the Sun | Sun Temples, Wayshrines, jungle Sanctum | Healing, wards, growth, main story | Offerings, restored shrines, lost verses | Rigid, and hiding how few remain | Mend |
| **Seekers** | Old forbidden forms hold the answer | Floating libraries, leyline-node camps | Divination, maps, portal glyphs, forbidden lore | Glyph fragments, relics, safe passage | Reckless curiosity | Wake |
| **Hollowed** | The Sun asked for sacrifice | Understory, Warrens | Raw power, the Hollow Path, bleak honesty | Vril, remembrance, an end to silence | Corruption | Release |

Lore reaches the player through murals and statues, tablets and journals (including the expedition's), faction- and reputation-specific dialogue, and short story-beat visions that never need to be read twice.

## 3. World

### Biomes

| Biome | Climate | Look and sound | Life | Resource | Hook or hazard |
| --- | --- | --- | --- | --- | --- |
| **Verdant Canopy** | Hot, humid | Immense jungle, glowing fruit; birdsong, dripping leaves | Giant ferns, great birds | Spiritwood seedlings, herbs | Getting lost, leyline groves |
| **Lush Forest** | Mild, damp | Layered mixed woodland, clearings and streams | Oak, birch and Spiritwood varieties | Herbs, Spiritwood | Gentle transition between Mistwood and Verdant Canopy |
| **Woodland Edge** | Mild, humid | Broken woodland canopy, fern glades and soft clearings | Mixed oak, birch and grove trees | Herbs, Spiritwood | Transition between Lush Forest and Verdant Canopy |
| **Sunlit Shallows** | Warm | Lagoons, floating shrine-islands; surf, chimes | Seagrass and coastal flowers | Pearls, Dreamroot seeds | Drowned shrines, currents |
| **Coral Reef** | Hot, humid | Bright, shallow reef shelves and turquoise water | Warm-ocean plants, coral and sea pickles | Pearls, submerged ruins | Drowned shrines, currents |
| **Tropics Beach** | Hot, humid | Warm sandy coast, palms and turquoise shallows | Palms, seagrass and coastal flowers | Pearls, Dreamroot seeds | Exposed shore, currents |
| **Volcanic Beach** | Hot, dry | Dark basalt shore, ash and occasional lava vents | Sparse dry grasses and ash flowers | Sunshard fragments | Heat, lava and surf |
| **Stony Shore** | Variable | Rocky beaches and low stone shelves | Lichen and sparse grasses | — | Exposed shore, steep drops |
| **Snowy Beach** | Cold | Snow-dusted sand, ice patches and a cold coast | Sparse grove trees and hardy grasses | — | Freeze exposure, surf |
| **Deep Ocean** | Cool, or warm far offshore | Deep teal trenches and broad seafloor | Sparse kelp, seagrass and sea pickles | Pearls, submerged ruins | Darkness, drowned shrines |
| **Kelp Forest** | Temperate | Dense underwater kelp stands | Cold kelp, seagrass and sea pickles | Pearls, submerged ruins | Low visibility, drowned shrines |
| **Ocean Shelf** | Warm | Broad, rising shelf between trenches and shallows | Warm-ocean vegetation, seagrass and sea pickles | Pearls, submerged ruins | Currents and exposed reefs |
| **Icy Seas** | Very cold | Blue-green ocean with a frozen surface, packed and blue-ice bergs, and gradually rising seabed | Cold kelp, seagrass and sea pickles | Pearls, submerged ruins | Icebergs, thin ice, cold exposure |
| **Dreaming Ocean** | Mild to warm, humid | Midnight-teal water, pearl foam, false horizons and dream islets | Glow-jellyfish, dream rays, astral kelp | Dreamroot, pearls, journal fragments | Wrecks, undertow currents, drowned visions |
| **Mistwood** | Cool, damp | Fog forest; drones, whispers | Wisps, pale trees, spirit deer | Spiritwood | Hidden structures, spirit bargains |
| **Foggy Hills** | Cool, very damp | Mossy, mist-bound ridges and rolling high ground | Spiritwood, pale trees, herbs | Herbs, Spiritwood | Fog, steep slopes |
| **Frostspire Ranges** | Cold | Blue ice, aurora, monasteries; wind, bells | — | Moonglass | Cold exposure, steep ice |
| **Snowy Cliffs** | Very cold, dry | High snowbound escarpments, packed ice and blue-ice faces | Sparse spruce and frost-hardy growth | Moonglass | Falls, ice exposure |
| **Azure Caverns** | Cool | Blue light, still lakes; crystal choir | Glow fungi, singing crystals | Vril Crystal | Echo puzzles |
| **Understory** | Warm, dark | Roots and ruins; silence, scraping | Hollowed, Shade Stalkers | Hollowbone | Combat, darkness |
| **Ember Basin** | Very hot | Volcanic heat-wells; deep rumbles | Vent pools, ash flowers | Sunshard fragments | Heat, ash, late bosses |
| **Ember Canyon** | Hot, dry | Orange ravines, layered cliffs and shadowed cuts | Sparse grasses and ash flowers | Sunshard fragments | Exposed drops, heat |
| **Cliffs** | Temperate to warm | Sheer grey-stone sea cliffs (about 35–45-block vertical faces with an overhanging lip and a wave-cut notch), broken plateau country behind them and sheer headland ends | Sparse grasses and glow lichen | — | Long falls, exposed routes |
| **Volcanic Cliffs** | Hot, dry | Basalt escarpments, ash slopes and lava vents | Ash flowers and sparse dry grasses | Sunshard fragments | Heat, lava and falls |
| **Dreaming Expanse** (rare surface) | Mild | Violet reaches, amethyst outcrops; warped music | Cherry-like trees, Dreamroot | Dreamroot | Disorienting terrain, visions |
| **Dreaming Deep** (rare cave) | Mild | Vast caverns, floating stones, inverted waterfalls; warped music | White-stemmed pearlcap mushrooms | Dreamroot | Disorienting terrain, visions |
| **Auroral Den** | Very cold | Rare, snowbound flower glades beneath auroras | Frost-hardy flowers and spruce | Moonglass | Ice spires and deep snow |
| **Mystic Grove** | Mild, humid | Color-shifting grove, soft violet haze | Cherry, Spiritwood and pale trees; herbs | Healing herbs, Lanternfruit | Hidden clearings |
| **Volcano** | Extremely hot, dry | Pointed stratovolcano cones of varied size (radius about 80–130 blocks, about 70–130 blocks tall) with a lava crater lake that spills through one to three rim notches into lava streams down the flank; basalt, tuff and blackstone slopes | Sparse ash flowers | Sunshard fragments | Lava and steep calderas |
| **Ominous Woods** | Mild, dim | Dark canopy, dusky soil and muted violet fog | Dense dark trees, mushrooms and dead Vael roots | Hollowbone | Low visibility and caves |
| **Sadistic Swamp Hills** | Mild, very humid | Dry, hilly muddy wetlands, stagnant pools and purple fog | Swamp trees, mushrooms and dead Vael roots | Hollowbone, herbs | Low visibility, bogs and caves |
| **Sadistic Swamp** | Mild, very humid | Flat dark wetlands with shallow standing water and water lilies | Swamp trees, water lilies, mushrooms and dead Vael roots | Hollowbone, herbs | Low visibility, shallow bogs |
| **Tropics** | Hot, humid | Warm coastal jungle, turquoise shallows and broad beaches | Jungle trees, vines, bamboo and giant ferns | Pearls, Dreamroot seeds | Flooded lowlands |
| **Hot Springs** | Cool, humid | Mossy woodland scattered with mineral pools and rising steam | Grove trees, berries and herbs | Healing herbs | Cave systems and hot pools |

The [Dreaming Ocean specification](../biomes/Dreaming%20Ocean.md) defines its rare climate cell, dream-islet landmarks and wreck placement. It is the intended ocean setting for the explorer-journal quest chain.

#### Surface-biome placement

> **Out of date (December 2026):** most rows and the paragraph after this table predate the current terrain graph. The sea level is now Y=105 (not 68), the coast band is C -0.42 … -0.32, and erosion now drives cliff and highland placement. The cliff rows are current. The authoritative sources are `src/main/resources/data/agartha/dimension/agartha.json` (climate points) and `dev/generators/generate_terrain.py` (terrain). See §15.2 for the current terrain systems.

The climate values below are inclusive at the lower end and exclusive at the upper end. T = temperature, H = humidity, C = continentalness, and W = weirdness; erosion spans -1 to 1 and depth spans 0 to 1 for these entries. Adjacencies are expected climate transitions, not hard borders. Noise varies each column, so land heights are profile minimums rather than fixed elevations.

| Biome | T / H / C / W ranges | Terrain height | Expected neighboring biomes |
| --- | --- | --- | --- |
| Tropics Beach | T 0.68–1; H 0.30–1; C -0.50–-0.32; W -1–1 | Shore eases from below sea level at the coast up to the Y=74 land baseline at C=-0.32 | Tropics, Sunlit Shallows, Deep Ocean |
| Volcanic Beach | T 0.68–1; H -1–0.15; C -0.50–-0.32; W -1–1 | Shore eases from below sea level at the coast up to the Y=74 land baseline at C=-0.32 | Volcano, Ember Basin, Deep Ocean |
| Stony Shore | T/H/W -1–1; C -0.50–-0.32 | Shore eases from below sea level at the coast up to the Y=74 land baseline at C=-0.32 | Snowy Beach, Tropics Beach, ocean biomes |
| Snowy Beach | T -1–-0.55; H -1–1; C -0.50–-0.32; W -1–0.82 | Snowy shore eases from below sea level at the coast up to the Y=74 land baseline at C=-0.32 | Frostspire Ranges, Snowy Cliffs, Icy Seas |
| Sunlit Shallows | T 0.20–0.44; H 0.20–1; C -0.50–-0.32; W -1–0.90 | Seabed rises from about Y=54 at the coast to Y=68 at C=-0.32; water to Y=68 | Coral Reef, Ocean Shelf, Tropics Beach |
| Coral Reef | T 0.44–0.68; H 0.20–1; C -0.50–-0.32; W -1–0.90 | Seabed rises from about Y=54 at the coast to Y=68 at C=-0.32; water to Y=68 | Sunlit Shallows, Ocean Shelf, Tropics Beach |
| Deep Ocean | T -0.55–-0.20 at C -1–-0.62; warm offshore band T 0.20–1 at C -1–-0.62 | Deep basin about Y=34, rising to Y=54 at the ocean edge; water to Y=68 | Kelp Forest, Ocean Shelf, Icy Seas |
| Kelp Forest | T -0.20–0.20; H -1–1; C -1–-0.62; W -1–1 | Deep basin about Y=34–54; water to Y=68 | Deep Ocean, Ocean Shelf, Icy Seas |
| Ocean Shelf | T -0.55–1; H -1–1; C -0.62–-0.50; W -1–1 | Seabed about Y=49–54; water to Y=68 | Deep Ocean, Kelp Forest, Sunlit Shallows, Coral Reef |
| Icy Seas | T -1–-0.55; H -1–1; C -1–-0.50; W -1–1 | Seabed about Y=54; water to Y=68 | Snowy Beach, Snowy Cliffs, cold inland biomes |
| Woodland Edge | T -0.34–0.55; H 0.40–1; C 0.10–0.85; W 0.55–0.82, plus a C -0.20–0.05 transition point | Mixed forest terrain, at least Y=74 | Mistwood, Lush Forest, Verdant Canopy, Mystic Grove |
| Foggy Hills | T -0.72–-0.34; H 0.20–1; C -0.40–1; W 0.82–1 | Raised hills, minimum profile Y=78 | Mistwood, Frostspire Ranges, Lush Forest |
| Snowy Cliffs | T -1–-0.76; C -0.42–-0.32; E -1–-0.35 | Same sheer sea-cliff profile as Cliffs, with snow, packed ice and blue ice | Snowy Beach, Frostspire Ranges and cold highlands |
| Cliffs | T -0.76–0.68; C -0.42–-0.32; E -1–-0.35 (wins by fallback up to about E 0) | Sea face at the `C = -0.405` contour; cliff top about 30–46 blocks above held land level (about Y=140–175) | Deep Ocean, Sunlit Shallows, temperate forests and foothills |
| Volcanic Cliffs | T 0.68–1; C -0.42–-0.32; E -1–-0.35 | Same sheer sea-cliff profile as Cliffs, in basalt and blackstone | Volcano, Ember Basin, Ember Canyon |
| Sadistic Swamp Hills | T -0.05–0.12; H 0.45–1; C 0.08–0.65; W 0.50–1 | Dry hilly lowlands, at least Y=74 | Lush Forest, Mystic Grove, Sadistic Swamp |
| Sadistic Swamp | T -0.34–-0.05; H 0.45–1; C 0.08–0.65; W 0.50–1 | Flat wet lowlands, Y=66–68 with 0–2 blocks of standing water | Lush Forest, Mystic Grove, Sadistic Swamp Hills |

### Biome palettes

Suggested starting points. Hex colours are base / secondary / accent. Vanilla blocks fill terrain; **bold** blocks are custom.

| Biome | Colours | Ground and stone | Wood and plants | Accent and light |
| --- | --- | --- | --- | --- |
| Verdant Canopy | `#398B43` `#75A94B` `#FFC247` | Moss block, rooted dirt, mossy Vael bricks | Branched Great Trees with green **Great Tree Leaves**, vines, **Lanternfruit**, **giant fern** | Ochre froglight, **Lanternfruit** glow |
| Lush Forest | `#5B8C4B` `#79A85B` `#829A68` | Grass, dirt, mossy Vael bricks | Mixed oak, birch, grove and Spiritwood trees; herbs and ferns | Warm woodland light |
| Woodland Edge | `#609C66` `#A6BF88` `#8EB562` | Grass, coarse dirt, podzol and grey Agartha stone | Mixed oak, birch, grove trees, ferns and herbs | Dappled forest light |
| Sunlit Shallows | `#2FB8AC` `#E8D5A3` `#FF7F6E` | Sand, sandstone | Seagrass and warm-ocean plants | Prismarine, sea lantern |
| Coral Reef | `#36B5A7` `#A6D8C2` `#FF917C` | Sand, sandstone and calcite | Warm-ocean vegetation, coral and sea pickles | Turquoise water, reef colors |
| Tropics Beach | `#2FB8AC` `#A7D2BD` `#D2C17C` | Sand, sandstone | Palms, warm-ocean vegetation, seagrass | Turquoise water |
| Volcanic Beach | `#7F493B` `#B56D50` `#9B5B40` | Blackstone, basalt and red terracotta | Ash flowers and sparse dry grasses | Lava vents, warm dark surf |
| Stony Shore | `#426D78` `#B2C2C5` `#84978A` | Stone, gravel and grey Agartha stone | Glow lichen and sparse grasses | Cool sea haze |
| Snowy Beach | `#8FA8BD` `#D5E1E9` `#B7C7C4` | Sand, sandstone and packed ice | Sparse grove trees, snow and ice patches | Cold surf, sea haze |
| Deep Ocean | `#145D71` `#397A75` `#245C6A` | Gravel, dark prismarine, Vael bricks | Kelp, cold seagrass, sea pickles | Blue-green water haze |
| Kelp Forest | `#1C6670` `#4F8A8C` `#5E9B80` | Gravel, clay and dark prismarine | Dense cold kelp, seagrass and sea pickles | Deep green water haze |
| Ocean Shelf | `#267E88` `#86C4C3` `#73B79A` | Gravel, dark prismarine and Vael bricks | Warm-ocean plants, seagrass and sea pickles | Brighter water and gentle currents |
| Icy Seas | `#3E657A` `#B9D2DB` `#1E607A` | Gravel, clay and dark prismarine | Cold kelp, seagrass and sea ice | Packed- and blue-ice bergs |
| Mistwood | `#71877E` `#526C63` `#A8BEB0` | Pale moss block, tuff, coarse dirt | **Spiritwood**, pale hanging moss, ferns | **Wisp lantern**, soul lantern |
| Foggy Hills | `#617E81` `#B2C7C1` `#88998B` | Moss, coarse dirt, cracked Vael stone | Spiritwood, pale trees and herbs | Dense pale fog |
| Frostspire Ranges | `#BFE3F5` `#5F9EB8` `#CCE8EC` | Snow, packed ice, blue ice, ice spires | Spruce for shelters | **Moonglass**, sea lantern |
| Snowy Cliffs | `#718FAA` `#D8E5EC` `#CFDADF` | Snow, packed ice, blue ice and grey stone | Sparse spruce and frost growth | Ice spires, cold haze |
| Azure Caverns | `#14243F` `#2E6FD1` `#7FE9FF` | Amethyst, deepslate, tuff, clay | Glow lichen, luminous **glow fungi** | **Vril Crystal**, **singing crystal** |
| Understory | `#17131C` `#3B2A2A` `#8E7BA8` | Deepslate, mud, rooted dirt | Mangrove roots, **dead Vael roots** | **Hollowbone**, sparse dim violet lamps |
| Ember Basin | `#2A2224` `#B8431F` `#FFD66B` | Blackstone, orange terracotta, basalt | **Ash flowers**, lava pools and basalt columns | Magma block, **Sunshard cluster** |
| Ember Canyon | `#8B4835` `#C56E43` `#C47749` | Orange and red terracotta, red sandstone | Sparse dry grasses and ash flowers | Sunshard fragments |
| Cliffs | `#8493A0` `#C1C8C9` `#929080` | Exposed stone, grey Agartha stone | Glow lichen and sparse grasses | High ridges and open sky |
| Volcanic Cliffs | `#463634` `#D08C62` `#A65D3C` | Basalt, blackstone and red terracotta | Ash flowers and dry grasses | Lava vents, ember haze |
| Dreaming Expanse | `#625080` `#A984C7` `#B7A0D4` | Amethyst block, purpur | Cherry-like trees, **Dreamroot** | Violet haze |
| Dreaming Deep | `#382D4D` `#625080` `#A984C7` | Amethyst block, purpur, **floating stone** | White-stemmed pearlcap mushrooms, **Dreamroot** | Pearlescent froglight, inverted water columns |
| Auroral Den | `#5A7294` `#BDD9E7` `#8BBFAE` | Snow, packed ice, blue ice | Spruce and frost-hardy flowers | Aurora haze, ice spires |
| Mystic Grove | `#9878A8` `#D2A4C4` `#A57AA2` | Moss, coarse dirt, purple earth | Cherry, Spiritwood, pale trees and herbs | Violet mist, Lanternfruit |
| Volcano | `#382C31` `#A34B34` `#FF8A3D` | Smooth basalt, basalt, blackstone and orange terracotta | Ash flowers and sparse growth | Lava calderas, magma |
| Ominous Woods | `#252733` `#51445D` `#413746` | Podzol, coarse dirt, hollowed stone | Dark canopy, mushrooms and dead Vael roots | Violet fog, dim clearings |
| Sadistic Swamp | `#2C2733` `#6B596F` `#696174` | Mud, rooted dirt and clay | Swamp trees, water lilies, mushrooms and dead Vael roots | Dark fog, stagnant pools |
| Tropics | `#48A890` `#8BC9AA` `#35A99C` | Grass, sand, sandstone and red sand | Jungle trees, vines, bamboo and giant ferns | Turquoise water, warm reefs |
| Hot Springs | `#789B88` `#B2C7B3` `#68B5A4` | Moss, tuff, calcite | Grove trees, berries and herbs | Mineral pools and steam |

Tropics Beach, Volcanic Beach and Stony Shore use original Agartha biome definitions, terrain rules and features. Broader secondary climate points keep small and specialty biomes findable without allowing the Lush Forest catch-all to dominate; the final climate-space tuning was checked against the ocean-routing thresholds, though the sample is only a proxy for in-game noise frequencies. Ocean floors are continuous: the Deep Ocean basin reaches about Y=34 and rises to Y=54 at its edge, the shelf spans about Y=49–54, and the inner shallows rise from Y=54 to Y=62; ocean water fills to sea level Y=68. Dry coast columns ease from below sea level at C=-0.50 up to the Y=74 land baseline at C=-0.32, closing the abrupt shoreline step. The smooth shore band (C -0.50 … -0.32) is beach-only: it never carries a cliff profile. Where a column has cliff-class ridges (≥ 0.82) and high erosion, the rough cliff route in `land_surface.json` (C -0.62 … -0.05) skips the beach entirely and drops the cliff face straight into the ocean, selecting the snowy / temperate / volcanic cliff family by temperature. Snowy Cliffs border Icy Seas through snowy shore terrain and cold inland biomes. Icy Seas now generate packed- and blue-ice bergs. Deep Ocean remains free of cave density, and carver breaches are sealed below seabed. Lush Forest climate coverage is narrowed, with a higher-offset inland fallback; the land and shore climate points distribute terrain away from this biome. Dedicated highland and cliff profiles remain elevated. Frostspire and Auroral Den are separated by moisture; Dreaming Expanse occupies a mild, dry inland climate rather than appearing wherever ridge noise peaks. Biome fog uses the biome at the camera, without blending colors from distant neighboring regions. Surface noise patches add secondary and accent materials across all 32 biomes. Agartha has a 384-block build range (Y=0–383).

- **Agartha stone:** the legacy Vael terrain state renders as 64% grey stone, 21% grey cobble, 11% blue-grey stone and 4% blue-grey cobble, preserving an 85% grey / 15% blue-grey palette while mixing smooth and rough surfaces. The four registered blocks have dedicated inventory icons.
- Natural Agartha stone retains Vael bricks as its base material, with grey and blue-grey stone and cobble exposed in biome-specific surface patches.

### Geography

- One enormous inner landmass that visibly curves up into the distance.
- Climate runs from cold at the polar rim through temperate forest to tropical middle bands. Ember Basin is near the hottest zone.
- The dimension build range is Y=0–383 (384 blocks total); the upper build boundary at Y=384 is 316 blocks above the Y=68 sea-level coordinate.
- Layers: surface (Y ≥ 90) and a cave zone split about evenly between three biomes. Deep layer (Y ≤ ~52): Understory, with Dreaming Deep in high-weirdness pockets. High layer (Y ~56–92): Azure Caverns, with Dreaming Deep in high-weirdness pockets. Dreaming Deep columns connect both layers. All three are land-only (Understory also reaches the shore edge) and never generate beneath ocean.
- Players arrive at the Frostspire edge and descend toward the jungle.
- **Landmarks:** the Great Tree above the Canopy, Sun Pillars marking temples, and a column of light rising from the Seam Ring in the ground, showing the way home.
- **Leylines:** where lines of pooled Vril cross, flora grows larger and brighter, creatures gather and secrets hide.

### Weather

No harsh storms. Mistwood has cool drifting wisps; Understory, Azure Caverns, Dreaming Deep and Ominous Woods use the strongest colored fog. Dreaming Expanse has a lighter violet haze, Hot Springs steam locally above pools, and Ember Basin and Volcano carry a light ash-and-ember haze. Deep Ocean fog becomes dense only underwater. Auroras span Frostspire Ranges and Auroral Den; crystals, fungi, pearlescent mushrooms and lava provide localized lights, with occasional golden light shafts in Verdant Canopy. The **Eclipse of Vril** is the only dramatic weather event and is story-tied.

## 4. Sky and Black Sun

No blue sky: the far inner surface hangs overhead. The Black Sun is a dark disc ringed in pale gold and violet fire, pulsing like a heartbeat. Time is fixed at day, with no phantoms or night spawns.

**Layers, back to front:** far shore (curved land and haze), state-dependent stars, slow cloud rivers, aurora over Frostspire and Auroral Den, distant floating islands, then the Black Sun disc, corona and glow. Crossing mist, motes and biome fog remain separate effects.

### Sun states

| State | When | Sky and corona | Fog and light | Gameplay |
| --- | --- | --- | --- | --- |
| **Radiant** | Start | Full corona, slow pulse, gold and violet | Warm, clear, long view | Baseline |
| **Waning** | Chapter 4 begins | Thinner, flickering corona | Cooler, closer fog | More Hollowed at edges |
| **Eclipse** | Scripted | Disc covers corona, thin ring | Deep teal, strong fog | Hollowed bolder, Vril surges at nodes |
| **Dimmed** | Chapter 5 | Faint corona, stars on far shore | Dusk-like, lanterns matter | Shrines need tending, some regions go quiet |
| **Ending** | After final choice | See §13 | See §13 | Permanent change |

- Warm amber-teal grade even when dim. Fog varies by biome (Mistwood close, Canopy open).
- The Sun's heartbeat is a low pulse in the music that changes speed with its state.
- Caves and temples use block light only.
- Music: ambient and chant-driven, with soft choirs, deep drums and crystal chimes.

**Settings:** sky detail low/medium/high (low uses a reduced-resolution far-shore panorama, one cloud layer and a simple disc), corona animation on/off, cloud layers 0 to 3, aurora on/off, and a high-contrast sun outline for low vision.

The NeoForge custom skybox renderer uses the far-shore dome at every graphics preset, with lower-resolution panorama assets and one cloud-river layer on Fast. The Black Sun and native directional lighting remain fixed overhead while sky brightness and warmth follow the day-to-dusk timeline; the starry far-shore asset blends in as dusk falls. An optional Iris hook keeps shader-pack day/night uniforms synchronized with dusk without changing the fixed shadow direction. Agartha selects `agartha:radiant`, while the other state-specific skyboxes are registered for future story-state synchronization. Native world lightmap changes remain unimplemented; crossing mist and transition fog are integrated with the crossing below.

## 5. Entrances and the Threshold

### Overworld entrances

| Entrance | Where | Frequency | Function |
| --- | --- | --- | --- |
| **Polar Maw** | Frozen Peaks, Ice Spikes, Snowy Plains | Rare, wide spacing | Main route: open shaft with standing stones and camp |
| **Whispering Cairn** | Snowy and icy biomes | Uncommon | Hums nearby; gives lore and Vael language fragments. Not an entrance |
| **Dream Door** | Ice caves | Very rare | Puzzle shortcut, opens by moon phase or ritual |

**Discovery:** a Cairn or expedition journal points poleward → the Cairn grants one **Rimeshard** → craft the **Polar Compass** (Rimeshard, compass, cold-biome materials) → follow it to the nearest Maw. It hums louder near leylines.

*Implemented (0.1.1):* the Polar Compass points to the nearest Maw within 4,096 blocks (Maw chunks are chosen from the seed, so unexplored Maws count) and, in Agartha, to the crossing hub. Until the Cairn exists its recipe is a compass surrounded by 8 snowballs; the Rimeshard and leyline hum are still to come.

*Implemented (0.1.3.0):* natural Maws are candidates in 1 chunk in 23,040 in both dimensions (the seed-hashed `agartha:polar_maw_chunk` filter; Overworld in `#agartha:overworld_polar_maws`, Agartha in the Frostspire Ranges), so a Maw is roughly one per 16 snowy biome areas and the compass often spins. `PolarMawLocator` still searches the older rates (Overworld 1,440, 360, 320; Agartha 1,600, 400, 356) so Maws already generated stay findable.

**Expedition camp:** ruined tents, journal, basic cold gear, warning note, a Warden's Cairn that sets respawn on first visit, and occasionally a lost Seeker or watching Keeper scout. Abandoned Overworld camps can contain a normal compass, with a smaller chance of a Polar Compass; the dedicated camp near a Polar Maw has the highest Polar Compass chance and carries the late journal entries. The full sequence and entry content are in [Wrecked ships and explorer journals](../structures/Wrecked%20Ships.md).

**Safety:** falling past the trigger layer two blocks below the top of a Maw's return platform (in either dimension) starts a server-controlled movement sequence before the player can fall past it. Their descent slows to a stop in the fog without lifting them; WASD and looking remain enabled while jump and sneak are disabled. Players can return immediately, Maws avoid spawn areas, and servers get a configurable, short-lived grief-protection zone.

**Maw forms:** five silhouettes are distributed between generated Maws: the current small shaft, a five-block-wide and five-block-high enclosed cave that coils down through the terrain and opens into the fog above the return platform, a 16–23-block-long and three-block-wide ice rift that meanders down to the return platform, a large opening that narrows toward the seam, and an inverse large opening that widens toward the seam. Every Maw's connected lower shaft is anchored at the dimension's minimum Y and extends upward to its surface opening. Surface placement uses the ground heightmap and skips isolated high columns, such as ice spikes, so entrances do not perch above nearby terrain. The large forms have a wider 19-block opening. Frostspire Ranges in Agartha also contain the mirrored forms: the tapered profiles, twisted cave's handedness, and Gape rift's meander reverse across the seam. Each form has a distinct `/agartha find` and `/agartha tp` target: `polar_maw_current`, `polar_maw_twisted`, `polar_maw_gape`, `polar_maw_large`, and `polar_maw_inverse_large`.

**Maw surfaces:** Gape openings generate only when their top rim is enclosed by solid, non-fluid terrain on every side. In cold surrounding biomes, any Maw may have snow across its upper walls; snow coverage gradually decreases with depth so it blends into packed ice. Maw features generate after biome decoration and clear the airspace above their openings, preventing foliage and other features from covering them. A dim blue fog and occasional faint glimmers mark each Maw entrance.

### Elytra and Crustglass crossings

| Method | Entering Agartha | Returning |
| --- | --- | --- |
| **Elytra + firework rockets** | Glide or boost down a Maw into the iris | Dive down into the Seam Ring; rockets help climb out in the Overworld |
| **Mining Crustglass** | Dig down to the world bottom (normally y=-64, where Crustglass replaces bedrock), mine through and drop in; no Maw needed | Dig down to the seam at Agartha y=0, mine through and drop in |

- Crustglass forms the seam layer. Mining it needs a diamond pickaxe or better and drops Crustglass. The Maw iris stays open, so falling in needs no tool.
- A mined opening stays until blocks are placed back.
- Both methods need no Rising Stair, Sigil or toll. Elytra descents through a Maw take the normal crossing. Falling through a mined Crustglass hole (outside a Maw) holds the player under the seam while the far side loads, then lands them in an open cave low in the other dimension near the same X and Z (`AgarthaCrossing.findCave`: within 32 blocks, 4–56 blocks above the floor, lowest first; two blocks of air on a sturdy dry floor, out of the sky, no water, lava, magma or fire in the 5 × 4 × 5 space around, at least 45 of its 75 upper blocks air), or on the nearest safe surface if there is none.
- The Overworld's bedrock floor generates as Crustglass (`CrustglassFloorFeature`, added to `#minecraft:is_overworld` at `raw_generation`); chunks generated before keep their bedrock.
- Arrival is at the low-Y return platform at the bottom of the paired Agartha Maw; its open shaft leads up to the Agartha surface.
- Every Maw has a small return platform 44 blocks above the seam, with fog only while the crossing plays (the open shaft is clear). The mirrored lower shaft runs from just above the seam up to min-Y+24, where the player stops and flips; its profile widens toward the world bottom and meets a Crustglass rim. A full-aperture sky view at the bottom matches the mirrored opening's scale and shows the opposite dimension's skybox. Falling past the trigger layer two blocks below the top of the return platform smoothly slows the player's fall to a stop, followed by the flip and dimension transfer; returns land on the corresponding entry platform.
- Return from a mined opening exits at its stored safe position.
- The Agartha Maw panel uses a zoomed upper-region crop of the far-shore skybox, excluding the lower fog bank.

### The crossing

The Vael called it "the world dreaming itself inside out".

| Time | Beat |
| --- | --- |
| 0 s | Fall past the trigger layer two blocks below the top of the return platform; the fall begins to slow and wind softens |
| 3 s | Threshold: glowing mist, light shafts, drifting runes, voices, near-zero gravity |
| 8 s | Colors warm, horizon tilts, a sustained chord builds |
| 10 s | Turning: the camera reaches its inverted apex as the player levitates in the fog |
| 14 s | The flip finishes, then transfer to the paired Maw platform |

- Return by **Rising Stair**, ritual circle, **Turning Sigil**, elytra or mining (below). The return is shorter and skippable after the first time.
- Each multiplayer player crosses individually.
- Leashed and tamed companions follow. Items stay with the player.
- Elytra and firework rockets work throughout the Threshold. The first crossing plays in full, whatever the method.
- Death there respawns at bed or Overworld spawn under normal gear rules.
- Logging out mid-crossing resumes on the shrine platform.

### The Seam Ring

The Seam Ring lies **below** the player in Agartha: a glowing, Crustglass-rimmed opening at y=0, at the bottom of a polar shaft in the Frostspire Ranges. The land and Black Sun are above it. A column of light rising from the shaft marks it from afar.

**Implementation:** both dimensions use normal gravity. The turnover happens only during the crossing, as a camera roll and controlled movement (§15.3).

**Crossing implementation:** entry is server-authoritative and triggers as an airborne player falls past the layer two blocks below the top of a Maw's return platform (either dimension), before normal movement can carry them through it. The server guides the player down at a controlled speed to min-Y+24 (Y=24 in Agartha), the flip level; below it the shaft runs on to min-Y. At min-Y, collisionless seam tiles span the far Maw's bottom opening, floored around with Crustglass. The client draws them as a window showing the view from the far Maw's return pad (min-Y+45, where a crossing arrives) up its shaft, its packed ice walls each lit like the near shaft's layer at that height, to a pre-rendered day or night panorama of the far sky: Agartha's in the Overworld, the Overworld's in Agartha. Under shader packs, or with the `seam_portal` client option off, the tiles show a flat painted sky view. The camera flip plays to completion before the dimension transfer. Dense, near-black fog fills the shaft and rises above the return platform at min-Y+44; a brief full-screen veil marks the turn without a bright center-screen line or changing movement. A fast fall that bypasses the trigger is caught at the seam and returned to the fog before descent. WASD and mouse-look remain available; jump and sneak input are suppressed during the crossing. Maw returns use the shorter flip animation. The trigger only rearms after the player leaves the return platform, preventing an immediate reverse transfer on arrival. The rare Maw feature makes one of five packed-ice forms, including the winding Gape rift, type-marked standing stones, shaft lights above the iris, and an open Crustglass rim. Overworld Maws carve to min-Y; Agartha's Frostspire Maws mirror the surface forms. Overworld Maws skip a 512-block radius around world spawn. Maws do not trigger while a player stands on the return platform and cancel fall damage at the trigger layer. Crustglass requires a diamond-tier pickaxe and drops itself.

The destination is a Frostspire Maw hub at the bottom of Agartha. If no generated Maw is at its anchor, a mirrored portal shaft is built there; every Overworld Maw can use this portal regardless of coordinate alignment, and its open shaft connects the low-Y platform to the Agartha surface. The player's source dimension and return platform are persisted in an entity attachment, so returning through the Agartha Maw exits at that player's matching Overworld Maw. Mount passengers, leashed mobs and tamed animals are transferred with the player; flight velocity is redirected on exit. A no-gravity fog hold, fall protection and the Maw anchor cover the transition and logout recovery. Death still follows normal respawn rules.

The client receives a per-player payload and plays the first crossing for 14 seconds, later entries for 6 seconds and returns for 5 seconds; the server waits for the corresponding animation to finish before transferring dimensions. The effect uses `threshold_mist.png`, animated rune/light-shaft particles, fog grading, a camera roll and crystal/portal cues. Press Space to skip repeat/return effects. The vanilla Screen Effects slider scales the visuals and camera movement for reduced motion. The Turning Sigil and Rising Stair are registered as single-stack crossing items; ritual/quest acquisition is not wired yet. Expedition-camp discovery, Dream Doors, Whispering Cairns, journal progression, configurable grief protection, voice/music production and renderer compatibility testing remain separate follow-up work.

### The Astral Realm

The Astral Realm is the temporary [`agartha_astral_real`](../dimensions/agartha_astral_real.md) dimension, reached through the Atlantis observatory after the **Beyond the Threshold** quest has begun. It contains the Guardian of the Threshold and is not a general-purpose dimension for building or resource farming. The player arrives with ordinary inventory rules, but the arena restores a safe return point before the fight. The realm uses drifting platforms, inverted water and fragments of the Dreaming Ocean to test movement and spell sequencing. Defeating the Guardian returns the player to Atlantis, awards the Astral Core and unlocks the late Path progression described in the [Vril Magic System](../magic/Vril%20Magic%20System.md).

## 6. Vril Magic

> The full magic design (all glyphs, four Paths to tier 4, rituals, corruption stages, focuses and the implementation plan) is in the [magic folder](../magic/README.md). This section keeps the original intent and the prototype record.

Vril is the progression spine, used for spells, healing, world-shaping, tools and vehicles. **Attunement** grows through rituals, leyline visits and shrine meditation, unlocking path tiers.

### Paths

| Tier | Keeper (healing, wards, growth, light) | Seeker (divination, mapping, portals) | Wayfarer (movement, flight, steeds) | Hollow (destruction, corrupts) |
| --- | --- | --- | --- | --- |
| **1 Awakened** | Light, minor heal | Sense crystals | Air-dash, Wayfarer's Satchel (9 slots) | Shadow bolt |
| **2 Practiced** | Ward ring, quick growth | Scry chest or structure | Glide, spirit steed, Satchel 18 slots | Drain life, fear aura |
| **3 Adept** | Group blessing, cleanse | Portal between known shrines | Hover, double jump, Satchel 27 slots | Raw blast, hollow step |
| **4 Master** | Rekindle shrine | See through stone, true map | Leyline rift hop | Void collapse (heavy corruption) |

Path abilities are illustrative targets.

**Wayfarer's Satchel (planned, not in the prototype).** A Wayfarer spell (`Self` + a new `Satchel` effect) that opens a Vril-bound pack: a per-player inventory kept on the player attachment, like an ender chest that grows with the Path (9 slots at tier 1, 18 at tier 2, 27 at tier 3). Opening it costs a little Vril (about 6) and has a short cooldown; it can't open with less Vril than that, so on Hard it ties travel to shrines and crystals. Contents survive death (they live in the Vril, not on the body) but can't hold another Satchel-bound item or shulker boxes, to avoid nested storage. With the corruption stage Hollowing (75%), the Satchel refuses to open until the player is cleansed. Needs the Wayfarer Path first.

### Casting

- **Glyphs** from ruins, NPCs and quests are drawn or combined in order: Form, Effect, Modifiers.
- **Focuses:** rod, staff, Vril Gauntlet.
- **Ritual circles:** candles, crystals and offerings for large effects. An optional song/chant minigame uses rhythm or sequences.
- Strong magic requires leyline proximity or Vril Wells.

| Sample spell | Glyphs | Result | Cost |
| --- | --- | --- | --- |
| Lantern Glow | Self + Light + Duration | Floating light for minutes | Low |
| Bloom | Touch + Grow + Radius | Speeds nearby crops and saplings | Low–medium |
| Mend | Self/Touch + Heal + Power | Heals over seconds | Medium |
| Pathfinder | Self + Sense + Range | Pulses ruins and nodes | Medium |
| Skystep | Self + Push + Power | Short controlled leap | Medium |
| Shadow Bolt | Projectile + Harm + Power | Ranged damage | Medium + corruption |

| Ritual | Effect |
| --- | --- |
| Kindling | Relights a Wayshrine and restores a small leyline pocket |
| Return | Temporary Dream Door near a Maw, higher level second dream door to bed/spawnpoint |
| Rain | Warm Vril rain; boosts crops, fills ponds, gives slight vril regeneration boost |
| Binding | Bonds a spirit or Vril Steed |
| Cleansing | Removes corruption at high cost |

### Corruption (Hollowing)

Overusing Vril, especially the Hollow Path, builds corruption.

| Stage | Meter | Effects | Cure |
| --- | --- | --- | --- |
| Touched | 25% | Faint whispers, pale eyes | Rest at shrine |
| Marked | 50% | Dim vision edges, stronger Hollow spells | Cleansing ritual or herbal brew |
| Hollowing | 75% | Heavy whispers, spirits avoid you, Keepers distrust you | Quest cure and ritual |
| Hollowed | 100% | Vision event, temporary loss of Vril | Major cleansing quest |

### Phase 4 prototype (implemented, 0.2.0-alpha)

The prototype ships two Paths (Keeper and Hollow), eight glyphs, the Kindling ritual and stage one of corruption. A player can follow both Paths. All numbers below are first-pass solo balance, kept in `dev.agartha.vril.VrilBalance` and the glyph JSON files.

| Glyph | Kind | Learned | Cost | Effect | Cooldown | Corruption |
| --- | --- | --- | --- | --- | --- | --- |
| Self | Form | Shrine lesson | 2 | Targets the caster | – | – |
| Projectile | Form | Shrine lesson | 6 | A straight bolt, 30 ticks of flight | – | – |
| Light | Effect | Keeper 1 | 8 | A light that follows you for 120 s, shown as the Lantern Glow effect (fixed where a bolt lands) | 1 s | – |
| Heal | Effect | Keeper 1 | 18 | Heals 4 health over 5 s (Mending, 1 health every 25 ticks) | 3 s | – |
| Ward | Effect | Keeper 2 | 22 | Damage taken × 0.75 for 30 s; on Self, also allies within 4 blocks | 10 s | – |
| Shadow | Effect | Hollow 1 | 14 | 6 magic damage (projectile only) | 1 s | +0.02 |
| Drain | Effect | Hollow 2 | 20 | 4 damage; heals you for what it deals (projectile only) | 2 s | +0.035 |
| *Restore (planned)* | Effect | Keeper 2 | Shrine lesson | ~24 | Instant heal of 4 health (the tier-2 answer to Heal's slow Mending) | 6 s | – |
| Power | Modifier | Shrine lesson | ×1.6 (×2.4 in a field below 0.3) | Magnitude ×1.75 anywhere | – | – |

| Rule | Value |
| --- | --- |
| Vril | 50 max at the start, +0.1 per attunement point earned and +10 per widening, with no cap. Regen 0.5/s anywhere (0 on Hard), +0.9/s within 24 blocks of a lit Wayshrine, +1.5/s within 4 blocks of a charged Vril crystal (4 charges, −1 per 25 Vril drawn, never refills; charge kept on the dropped item). Leylines don't speed regen. Each Wayshrine takes 1–5 Kindlings for life, rolled per shrine on first use (`limit` and `kindlings` block states, kept on the dropped item). Widening: +10 max Vril for 10, 15, 20 … attunement (+5 each time, unlimited), the shrine sleeps after. A lesson costs 10 attunement. Casting short of Vril pays 0.4% corruption per missing point, and 0.2 damage per point corruption can't hold at its cap. Cooldowns come from the Effect glyph only and are tracked per Effect. A shrine with no Kindlings left becomes an Exhausted Wayshrine (own block and item) when it goes dormant. Dead Vael Roots: +1% corruption per 2 s stood in, each root crumbles after 8; shards 4% |
| Vril field | Leyline strength in Agartha, or 0.6 within 24 blocks of a lit Wayshrine. Makes the Power modifier cheaper and gates rituals |
| Attunement | Kindling +10; meditation +1 per in-game day. Earned and spent are tracked apart; spending doesn't lower max Vril |
| Path tiers | Tier 1 on awakening; tier 2 bought at a lit Wayshrine for 30 attunement and 10 experience levels (prototype stops at tier 2) |
| Awakening | Either Path, at a lit Wayshrine's Paths tab. Hollowbone Shards (+40 Vril, +0.10 corruption; 12% from Dead Vael Roots in the Understory, Ominous Woods and Sadistic Swamp) awaken nothing |
| Glyph lessons | Players start with no glyphs. A lit Wayshrine teaches one random unlearned glyph of the player's awakened Paths (any tier) or a Form, then goes dormant until kindled again. The first lessons are guided: a Form that binds with one of the player's Effects, then an Effect castable with it |
| Wayshrine dialog | Dormant: live Kindling checklist. Lit: tabs Rest, Paths, Level up, Learn a glyph, Inscribe spells (5 saved spells, bound from the glyph wheel with `1`–`5`), Progress |
| Spiritwood Staff | 250 durability; 1 per cast, 5 per ritual started; repaired with Vril crystal; takes Unbreaking and Mending, per staff saves spells, so lose saved spells on death/breaking  |
| Glyph wheel | Hold or tap `C` (rebindable). Build Form, Effect, then Modifiers; `1`–`5` binds a saved spell |
| Spell grammar | Form, one Effect, up to two different Modifiers; an Effect may limit its Forms; cooldown at least 10 ticks |
| Strain | A cast that leaves you below 10% of max Vril adds 0.01 corruption |
| Kindling | Offering Bowl on a dormant Wayshrine (one per leyline node), 4 lit candles and 1 Vril crystal within 3 blocks, Diamond or Raw Vael offering, 30 Vril, 100 ticks; the caster stays within 16 blocks |
| Meditation | 3 s at a lit Wayshrine, from its dialog or by crouching and using it: refills Vril, −0.25 corruption, 2 min cooldown |

The full player-facing explanation is in [Vril Magic System](../magic/Vril%20Magic%20System.md).

Deviations from the design for now: Glyphs are learned at a Wayshrine and, since phase 5, from Glyph Scrolls (Wayshrine-site caches and Elder Ilsa); not yet from tablets or quests directly. Corruption is capped just below 50%, so only Touched can be reached. Touched shows whispers (vanilla soul sand valley mood sounds as a placeholder) and a faint screen overlay. Pale eyes are not implemented. Ritual circles are checked by block counts within the radius, not structure templates. The Wayshrine, Offering Bowl and Hollowbone Shard textures are generated placeholders (`dev/generators/generate_vril_placeholders.py`).

### Other magic mods

At most one companion (Occultism, or none). Vril keeps its own resource and UI and remains how players learn and cast in Agartha. The companion gets a clear niche, and cross-mod crafting is gated behind Agartha materials.

## 7. Materials and Crafting

| Tier | Material | Source | Use |
| --- | --- | --- | --- |
| Surface | Rimeshard | Whispering Cairn | Polar Compass |
| Early | Spiritwood | Mistwood | Staves, saddles, ritual bowls |
| Early | Lanternfruit | Verdant Canopy trees; farmable | Food, offerings, brews |
| Early | Crustglass | World-bottom seam (mined) | Crossing rituals |
| Mid | Vril Crystal | Azure Caverns, leyline nodes | Core resource, focuses, spell fuel |
| Mid | Moonglass | Frostspire | Scrying and divination |
| Mid | Aether Silk | Cloud-spinners | Robes, banners, flying gear |
| Late | Sunshard | Bosses, eclipses | Artifacts, blessings |
| Late | Dreamroot | Dreaming Deep | Brewing, visions, soul-bound items |
| Late, risky | Hollowbone | Understory | Powerful items that add corruption |
| Post-Netherite | Vael Ore | Rare veins in deep Agartha stone | Vael tools, sword, and armor |

**Gear by tier:** cold gear (surface); Spiritwood staff and basic robes (early); crystal focus, scrying lens and flying-steed gear (mid); Sun-forged artifacts and soul-bound items (late); Vael tools, sword, and armor (post-Netherite).

### Ore-bearing stone and Vael equipment

Coal, copper, iron, gold, redstone, lapis, diamond, emerald, Nether quartz, Nether gold, and ancient debris generate in ore-bearing variants of Vael Stone and all four Agartha stone/cobble appearances. Their models retain the host block's palette; Vael Stone keeps its existing weighted mix of those four appearances. Veins are added to all 32 Agartha biomes and replace only those five host blocks. Drops follow vanilla ore behavior, including Fortune and Silk Touch where applicable; raw vanilla materials use their normal smelting recipes.

The Agartha dimension spans Y=0–383. Ore height ranges are absolute:

| Ore | Y range | Vein size / placements |
| --- | --- | --- |
| Coal | 8–160 | 11 / 18 |
| Copper | 8–136 | 10 / 12 |
| Iron | 8–136 | 9 / 13 |
| Gold | 8–88 | 8 / 8 |
| Redstone | 8–56 | 8 / 8 |
| Lapis | 8–112 | 7 / 6 |
| Diamond | 8–40 | 7 / 4 |
| Emerald | 56–168 | 3 / 3 |
| Nether quartz | 8–128 | 9 / 9 |
| Nether gold | 8–112 | 8 / 6 |
| Ancient debris | 4–32 | 3 / 2 |
| Vael Ore | 8–56 | 3 / 2 |

Vael Ore is rare and purplish. A diamond-tier pickaxe can mine it, avoiding a progression loop; smelting or blasting Raw Vael produces Vael Ingots. The post-Netherite Vael set is craftable from those ingots: pickaxe, axe, shovel, hoe, sword, helmet, chestplate, leggings, and boots. Its tools have 3,200 durability, 12 mining speed, and a 5-point material damage bonus. The armor provides 24 defense across the full set, with 4.5 toughness and 0.2 knockback resistance per piece. Vael Ingots repair the gear, which can be enchanted.

### Food: Lanternfruit

The glowing fruit of the Verdant Canopy. Vael lore calls it the first thing to ripen after the Waking: fruit that stored the Black Sun's light, which Keepers shared during the Sun-song and left at Wayshrines.

| Form | Recipe or source | Effect (starting values, to balance) |
| --- | --- | --- |
| Lanternfruit | Pick ripe fruit; it regrows | Restores 2 hunger points (4 half-icons) and a little Vril |
| Dried Lanternfruit | Smoke or furnace | Restores 3 hunger points; travel ration |
| Choir Bread | Lanternfruit and Deepwheat | Restores 4 hunger points with high saturation |

- **Farming:** ripe fruit sometimes drops a seed. Plant it on Spiritwood or jungle logs. A custom crop block; leylines and Vril rain speed growth.
- **World use:** an offering for Wayshrines and spirit bargains, and a Keeper trade good. Great canopy birds eat it, so flocks mark ripe groves.
- **Limit:** Vril restoration has a cooldown, so eating stacks cannot replace regeneration or leylines.

### Deepwheat

The Vael carried wheat down during the Descent. Under the Black Sun it became **Deepwheat**, grown from **Deepseed**. It survives wild in warm clearings and in old Keeper plots.

- **Texture:** darker than vanilla wheat, with deep teal-green young stalks ripening to dark bronze and dusky amber heads. Ripe heads stay distinct from earlier stages in dim light.
- **Use:** Deepwheat substitutes for wheat in food recipes; Deepseed plants Deepwheat.

| Location | Generates as | Frequency |
| --- | --- | --- |
| Verdant Canopy | Wild patches in leyline clearings | Uncommon |
| Sunlit Shallows | Small shore and shrine-island patches | Uncommon |
| Vael Wayshrine (warm biomes) | Overgrown offering plot | Some variants |
| Sun Temple (Canopy only) | Terraced fields along the approach | Common |
| Keeper Library (Canopy only) | Tended garden beds | Some variants |
| Rising Stair (Frostspire) | Sheltered, lantern-lit planter at a rest stop | One per stair |

- No natural wheat in Mistwood, Azure Caverns, Understory, Ember Basin or Dreaming Deep. Frostspire has it only in the stair planter, which gives arriving players their first seeds.
- Wild patches mix growth stages and drop Deepwheat and Deepseed.
- Deepwheat is a custom crop block.

**Supply:** Lanternfruit, Spiritwood, herbs, Dreamroot seeds and Aether Silk (tamed spinners) are renewable. Vril Crystal regrows slowly near leylines, faster at nodes. Sunshard and Moonglass come from set pieces, bosses and events.

**Signature items:** Polar Compass; Glyph Chisel (carves and copies glyphs); Vril Lantern (light and small battery); Turning Sigil (consumable crossing from a ritual circle); Vril Gauntlet (small spell loadout); Offering Bowl.

**Brews:** Dreamroot tonic (reveals a hidden structure), Keeper's draught (heal and short ward), mist tea (slowly reduces corruption), Seeker's salve (sight through foliage and fog).

## 8. Travel

| Conveyance | Unlock | Movement | Capacity | Cost | Limit |
| --- | --- | --- | --- | --- | --- |
| **Spirit Skiff** | Early quest, Spiritwood | Fast on water/mist, slow on land | 1–2 | Bound wisp, low upkeep | Water and mist only |
| **Lantern Drifter** | Mid game, Vril Lanterns | Slow flight, altitude control | 2 + cargo | Lanterns burn down | Wind drift |
| **Vril Steed** (stag, cat or serpent) | Wayfarer tier 2 | Quick ground travel, small gaps; grows with Attunement | 1 | Constant Vril | Vanishes without Vril |
| **Rune-Carpet / Sky Sled** | Mid game, Aether Silk, runes | Medium flight, limited height | 1–2 | Vril per minute | Cannot cross the Threshold |
| **Great Sky-Whale** | Late taming quest | Fast, high, long-range; deck | 4–6 | Offerings and food | Needs open sky and care |
| **Rising Stairs** | Found, restored by ritual | Fixed route across seam | Any, one at a time | Small Vril toll | Set points only |

- Every conveyance costs Vril or needs a living bond. Faster travel unlocks later, so early biomes are explored on foot.
- Mistwood fog and the Dreaming Deep hinder flight.
- Mounts can be summoned or called, so they are never lost.
- Rising Stairs are the only conveyance in this table that crosses the Threshold. Elytra with rockets can also cross (§5).

*Implemented (phase 5, alpha-0.2.2-dev):* the **Spirit Skiff** (`SpiritSkiff`, an `AbstractBoat`) is the chapter 3 reward: a bound item calls it onto water for `SKIFF_CALL_COST` (5) Vril and is never consumed; one skiff per player (`ACTIVE_SKIFF` attachment), a new call dismisses the old one wherever it is, and Ilsa re-gives a lost binding. A wisp adds a little forward pull on water; mist travel is not done yet. The **Vril Steed** is the stag form only: `Self · Steed` (Wayfarer tier 2), rider-only, never saved, 0.4 Vril a second, fades beyond 48 blocks; casting it again while it is out dismisses it for free; it does not grow with Attunement yet.

## 9. Structures

| Structure | Location | Size / difficulty | Reward | Mechanic |
| --- | --- | --- | --- | --- |
| Vael Wayshrine | Everywhere | Small / easy | Blessing, tablet, quest hook | Relight with offering |
| Standing Stone Ring | Leyline nodes | Small–medium / easy | Fast travel, Vril boost | Align to Sun |
| Abandoned Vael Outpost | Off leylines, forest ridges, cold passes and canyon shelves | Small / easy | Trail notes, food and building supplies | Read route markers and search a disused shelter |
| Abandoned Vael Settlement | Off leylines, forest terraces, river benches and sheltered lowlands | Hamlet to village / easy to medium | Deepwheat seeds, household goods and evacuation records | Trace streets, dry irrigation channels and field paths to piece together what happened |
| Wrecked Explorer Ship | Dreaming Ocean and other ocean shelves | Small / easy to medium | Journals, maps, supplies and a late quest clue | Navigate the broken hull and read entries in any order |
| Atlantis | Dreaming Ocean | Large / medium to hard | City archive, faction choice and Astral Realm route | Restore pressure seals, follow currents and open the Choir Dome |
| Sunken Sanctuary | Shallows | Medium / medium | Glyphs, pearls | Air pockets, flooded puzzles |
| Keeper Library | Floating; Canopy, Frostspire | Medium / medium | Scrolls, recipes | Riddle-locked rooms |
| Sun Temple | Canopy, Ember Basin | Large / hard | Sunshard, boss, major unlock | Light-and-shadow and glyph puzzles |
| Rising Stair | Frostspire edge, descending to y=0 | Deep / medium | Threshold access | Pilgrimage stair with rest stops |
| Hollowed Warren | Understory | Large maze / hard | Hollowbone, cursed relics | Corruption, darkness |
| Heart of the Sun | Ember Basin | Huge / final | Ending choice | Bosses, ritual finale |

**Sun Temple layout:** ceremonial approach → outer court (teaches the rule, e.g. redirecting light) → hall of shadows (fixed Sun and mirrors) → glyph vault → Sunwarden chamber → sun balcony (reward and blessing).

**Rules:** every structure has a non-combat reward; generous spacing and terrain adaptation; puzzles teach in the first room, then escalate; large structures have a post-boss exit shortcut; templates and jigsaw pools let others add rooms.

Detailed specifications: [wrecked ships](../structures/Wrecked%20Ships.md) and [Atlantis](../structures/Atlantis.md).

### Abandoned structures off leylines

During the Long Day, Vael households farmed sheltered ground and staffed posts along passes and trade routes. As the Sun dimmed, the Keepers drew crews and families back toward maintained shrines. A roster with names crossed out, a packed sled left under a lean-to, or a storehouse inventory marked for transfer tells that story through places the player can walk through.

- **Outposts** occupy roughly 9 × 13 to 15 × 17 blocks. A Mistwood trail lodge has a broken sign and a roofline visible below the canopy. A Frostspire pass shelter uses a cairn and a windbreak to mark its doorway. An Ember Canyon lookout has a low stone parapet visible from the valley floor and a path up from the same shelf. Each has one sheltered room, a trail note or duty roster, and a small supply cache. The approach leads from the landmark to the door on foot.
- **Hamlets** occupy roughly 24 × 24 to 40 × 40 blocks. Two to four homes cluster around a shared yard with a cistern, drying racks and a storehouse. In Lush Forest and Woodland Edge, root growth breaks up the paths and old field rows. In the Tropics, raised homes and broken boardwalks show where floodwater used to reach. An inventory tablet in a home marks the communal store with a grain symbol repeated above its side door. The store can be reached through that door or through a collapse in the wall.
- **Villages** are rarer settlements, roughly 48 × 48 to 72 × 72 blocks including their nearest fields. Five to eight homes flank a main lane that joins a communal cistern, a raised granary and a threshing yard. In Lush Forest and Woodland Edge, the lane runs along a low terrace with fields on the gentler slope below. In Ember Canyon, a retaining wall holds a narrow row of houses above stepped fields, with a walkable ramp between levels. From the approach, the granary or the field walls give the player a landmark to head toward. From the main lane, paths branch naturally to kitchens, storage rooms and the fields.
- **Dried-out fields** sit at village edges or beside an isolated farmhouse. A walled plot or terraced strip has shallow furrows, faded fence lines and an intake that leads downhill from a catchment or a silted cistern. Use dry farmland and biome-matched dirt for the rows, with sparse dead vegetation, exposed stones and patches of scrub where the pattern is breaking up. Keep living Deepwheat out of the dry rows and put a few viable seeds in sheltered storage. The shape of the terraces, the continuous ditch and the worn path between field and granary show how the farm worked. A detached farm has a shed or farmhouse where that path ends.
- **Discovery** starts with a silhouette, a gap in the vegetation or a short run of worn paving that leads to the first doorway. Keep one cue visible from walkable terrain in the biome's normal fog. Inside, furnishings and short journal entries show what happened. A departure note might describe the nearest kept road by a visible ridge or saddle when that route exists.
- **Rewards and hazards** suit an early expedition on foot. Each site has a readable record and one useful cache, such as provisions, torches, local timber or a few Deepwheat seeds. More intact buildings can serve as camps. Collapsed floors, ice and shallow floodwater leave a walkable route to the record and cache. These are optional stops with no spell requirement, required fight or chapter gate. The caches contain ordinary supplies and the buildings have no Vril Wells or fast-travel anchors.

#### Environmental storytelling

Give each settlement a reason people lived there, a visible sign of what went wrong, and a trace of what they did next. Put the clues along routes players can follow in either direction. A tablet or journal can supply a name, a date or a destination after the surroundings have conveyed the event.

| What happened | What the player can follow |
| --- | --- |
| A farming village ran out of water | Start at a catchment with a stain below its old waterline, follow a silted intake past a patch where the furrows nearest the gate held out longest, then find seed jars labelled for transfer in the granary. |
| A hamlet left for a maintained shrine during the Dimming | Empty wall pegs and rolled bedding lead from the homes to a swept yard. Bundles marked with household symbols sit beside a loaded handcart facing out of the settlement. A tally tablet at the gate names the families who left together. |
| An isolated farm was taken over by roots after its owners left | A repaired fence and a stack of stakes show where the household kept expanding its rows. Roots now buckle the fence from below and split the irrigation ditch. A seed jar in the shuttered farmhouse shows what was set aside for the next planting. |

Keep the clues to a given event together when varying a layout. Roofs, walls and vegetation can weather differently between sites. The ditch still needs to lead to the fields, and a cart loaded for departure needs an exit lane.

## 10. Creatures and Bosses

Nothing is hostile by default except the listed threats.

| Creature | Biome | Behavior and use |
| --- | --- | --- |
| Great canopy bird | Canopy | Passive glider; drops molted feathers, tameable late |
| Glow-jellyfish | Shallows | Passive schools; dye and light |
| Dream ray | Dreaming Ocean | Passive swimmer; lights wrecks and drops Dreamroot materials |
| Moss-backed river beast | Rivers, lagoons | Neutral grazer; defends herd |
| Spirit deer | Mistwood | Shy; leads players to shrines |
| Winged lizard | Canopy edges | Tameable flying companion |
| Cloud-spinner | Cliffs, sky islands | Neutral; Aether Silk |
| Giant Skywhale | High sky, cliffs, sky islands and leyline routes | Rare neutral leviathan; late-game bonded travel mount with a fixed deck |
| Wisp | Mistwood, shrines | Responds to light; bargain or bind |
| Hollowed | Understory, Warrens, eclipses | Hostile, drawn to Vril; drops Hollowbone |
| Drowned Hollowed | Dreaming Ocean, wrecks, Atlantis | Waterlogged Hollowed ambusher; current lash, drowned vellum and Hollowbone |
| Shade Stalker | Understory | Hostile ambusher; avoids bright lanterns |
| Spore-Touched | Azure Caverns edges | Hostile in groups, slow and sturdy; weak to fire and light |
| Corrupted variants | Any biome under a corruption field | Base mobs altered by Hollowing; low attunement reward unless the player follows Hollow |

Forest guardians, will-o-lanterns and shrine spirits round out the spirits.

The spawn tables and drops for the new passive roster are maintained in the [Creature Roster](../creatures/Creature%20Roster.md); corruption-driven variants are specified in [Corrupted Mobs](../mobs/Corrupted%20Mobs.md).

Detailed encounter specifications are maintained in the [bosses folder](../bosses/README.md).

**Spirit bargains:** place an offering (flower, note, crystal) in a shrine bowl, complete the spirit's request (light lanterns, carry a message), receive a blessing, glyph or temporary companion. Breaking a promise gives a short curse.

| Boss | Location | Phases | Tests |
| --- | --- | --- | --- |
| Sunwarden | Sun Temples | Combat → light-beam puzzle → enrage | Light and shadow |
| Hollow King | Understory throne | Summons Hollowed → drains Vril → collapses arena | Corruption and mobility |
| Guardian of the Threshold | Astral Realm | Astral trials → guardian forms → collapsing threshold | Late magic, movement and faction commitment |
| Black Sun's Avatar | Heart of the Sun | Depends on pursued ending (§13) | The final choice |

## 11. Quests and NPCs

| Chapter | Goal and key quests | Milestone |
| --- | --- | --- |
| 1. The Call | Read journal, craft compass, reach camp | Entry to Agartha |
| 2. The Turning | Cross, meet Elder Ilsa | Keeper contact, journal |
| 3. The Keepers | Choose Path, craft staff, light 3 Wayshrines | Glyph casting, Skiff |
| 4. The Dimming | Libraries, wrecked ships, Sun Temple, Sunwarden | Sun wanes; steed and carpet; Astral clue recovered |
| 5. The Hollow War | Hollow raid, Atlantis, choose sides, enter Warrens, defeat Hollow King | Dimmed sky; Heart revealed |
| 6. Heart of the Sun | Gather 3 keys, choose ending | Permanent world state |

Quest types: ritual, pilgrimage, glyph collection, spirit bargain, exploration, puzzle, boss.

*Implemented (phase 5 slice, alpha-0.2.2-dev):* chapter 3 "The Keepers" as advancements (`advancement/keepers/`): meet Elder Ilsa (she stands beside the hub Maw from the first arrival, so chapter 2's meeting is folded in), craft the staff, First Light, choose a Path, three different shrines kindled, then Ilsa gives the Skiff. Side entries: Ilsa's lesson (a Glyph Scroll), The Deer's Path (a spirit deer fed Deepwheat or a Spirit Bloom floats ahead of its feeder to the nearest site), Emptied (a Hollowed), and finding a Wayshrine site or an outpost. First Light uses the Kindling's offering (Raw Vael or a Diamond), not a Rimeshard. Chapters 1, 2 and 4 onward are not built.

| Sample quest | Task | Type, stage |
| --- | --- | --- |
| First Light | Relight a Wayshrine with Rimeshard and offering | Ritual, early |
| The Deer's Path | Follow a spirit deer to a shrine | Exploration, early |
| Echoes in Blue | Match crystal tones in Azure Caverns | Puzzle, mid |
| The Archivist's Debt | Recover a scroll from a Sunken Sanctuary | Retrieval, mid |
| A Hollowed Offer | Accept or refuse a Penitent's gift | Moral choice, mid |
| Carry the Song | Escort a Keeper across Mistwood to restore a verse | Escort, late |
| The Lost Sounding | Assemble explorer journal entries and recover a Threshold Fragment | Exploration, late; see [quest and advancement criteria](../quests/Explorer%20Journal%20Quest.md) |
| Beyond the Threshold | Follow the Atlantis observatory route and defeat the Guardian of the Threshold in the Astral Realm | Quest and miniboss, late |
| The Hollow Raid | Defend a settlement or attack it with the Hollowed, based on the chosen storyline | Faction storybeat, late |

| NPC | Role |
| --- | --- |
| Elder Ilsa, Keeper of the Flame | Main guide, lore, path training |
| Tolo the Wayfarer | Steeds and travel rituals |
| Brann the Seeker | Divination, hidden places, forbidden knowledge |
| The Archivist | Glyph library, translation puzzles |
| Hollowed Penitent | Morally gray source of dangerous power |
| Wandering Mystic | Rotating ritual goods |

| Reputation | Keepers | Seekers | Hollowed |
| --- | --- | --- | --- |
| High | Discounts, blessings, main story | Hidden maps, portal glyphs | Forbidden glyphs, safe Understory passage |
| Neutral | Standard trades | Standard trades | Wary but talkative |
| Low | Some temples closed | Lore withheld | Ambushes |

Dialogue choices affect the ending, and settlements bloom as Vril is restored to them.

The faction-dependent raid is specified in [Hollow Raid Storybeat](../story/Hollow%20Raid%20Storybeat.md), with combat-time lines in [Hollow Raid Dialogue](../dialogue/Hollow%20Raid%20Dialogue.md).

## 12. Progression and Pacing

| Stage | Gate | Opens | Hours |
| --- | --- | --- | --- |
| Surface | Start | Maws, Cairns, compass | 1–2 |
| Arrival | Cross Threshold | Frostspire edge, Keepers | 1–2 |
| Early | Attune, pick Path | Spiritwood tools, Skiff, jungle, shallows | 3–4 |
| Mid | Finish chapter 3 | Leylines, Libraries, Temples, steed | 5–7 |
| Late | Defeat Sunwarden | Sky-Whale, terrain rituals, Ember Basin | 4–6 |
| Mastery | Complete The Lost Sounding and defeat the Guardian of the Threshold | Path tiers 3 and 4, Astral Realm access | 3–5 |
| End | Defeat Hollow King | Heart of the Sun | 2–3 |

**First hour:** Rimeshard → compass → Maw → camp → crossing → Ilsa and first glyph → first Wayshrine blessing → downhill toward the first temple spires.

**Rules:** something new at least hourly; always a goal within 15 minutes and a chapter-length goal; hard spikes only on optional bosses; no single style (combat, exploration, puzzle) for more than about an hour.

## 13. Endings

- **Mend:** restore the chorus, stabilize the Sun, keep the Vael hidden.
- **Wake:** push the Sun to full radiance and open Agartha to the surface.
- **Release:** free the Sun and the Vael from their duty; the realm becomes ordinary.

One `SunState.ending` flag plus data drives all three. Each stays within one sky, a handful of NPC lines, one new area and one cosmetic.

### Gates

Each ending has a pillar in the Heart of the Sun antechamber.

| Ending | Opens when | Pillar |
| --- | --- | --- |
| Mend | Keeper reputation Neutral or higher, all 3 lost verses recovered, corruption below 75% | Song |
| Wake | Seeker reputation High and Sun-Lens glyph assembled from Library and Sun Temple vaults | Light |
| Release | Hollowed reputation High, or *A Hollowed Offer* accepted | Silence |

Unlit pillars show a one-line riddle about what is missing. Every gate has a catch-up quest so no save is locked out of any ending. The game backs up the world before the final choice.

### Consequences

| | Mend | Wake | Release |
| --- | --- | --- | --- |
| Avatar fight | Trial of Song: sustain chant with shrine spirits, no damage race | Trial of Light: Sunwarden-style mirror beams into the Sun's lens | Trial of Silence: snuff Vael lanterns while Hollowed echoes attack |
| Sun and sky | STEADY: full corona, slowest pulse, warm gold | BLAZING: oversized corona, fast pulse, hazy bleached far shore | SUNLESS: no disc, stars on far shore and aurora |
| Light and weather | Endless day; eclipses become an optional scheduled Vigil (about 4 min per play hour) | Brighter day; no more eclipses; Vril rain twice as often | Permanent star-dusk via lightmap tint only; skylight and crops unchanged |
| Hostiles and hazards | Hollowed only in Understory and Warrens; no edge raids | Hollowed only in Warrens; heat exposure at Ember Basin; no cold exposure at Frostspire | Hollowed become peaceful "Freed"; Stalkers and Spore-Touched remain as wildlife |
| Vril and magic | Baseline regen; leylines +25% near lit shrines; shrine rest clears one corruption stage | Regen ×1.5; leylines ×1.25 everywhere; corruption gain ×1.25; Keeper Rekindle obsolete | Leylines optional; regen ×0.75; corruption half rate; Void collapse locked |
| Materials and travel | Sunshard renewable via Vigil; Choir Gate fast travel between lit Stone Rings | Sunshard finite; Vril Crystal grows on Maw rims; Great Maws walk-in, no toll | Vril Crystal stops regrowing; no new Sunshards; mounts need no Vril upkeep but are slower |
| Agartha | Settlements reach final bloom; shrines chime within 48 blocks | Frostspire thaws (blocks and visuals only) | Only lanterns and crystals light it; Sun Temples dormant |
| Overworld | Unchanged; Maws stay rare | Each Maw becomes a Great Maw on next chunk load, with light pillar, ~96-block thaw ring, Vril clusters; new polar chunks get about 3× Maws | No new Maws; existing ones lose their scripted crossing effect, so crossing needs Rising Stair, Sigil, elytra or mining; Polar Compass dies |
| New area | Sanctum Choir, with a Chorus Wall naming all you restored | Sun Gate causeway over the Seam Ring | Quiet Garden: Heart of the Sun reborn under stars |
| Cosmetic | Chorister's Mantle, chimes near shrines | Corona Halo, pulses with Sun | Starcloak, one star per Wayshrine lit |
| Cost | Forbidden stacks close (no learning Hollow tier 4 afterwards); Vael stay bound | Keepers' song ends; Vael exposed; quiet cold landing zone lost | Eternal day, leyline magic, renewable Vril Crystal |

### NPC fates

| NPC | Mend | Wake | Release |
| --- | --- | --- | --- |
| Elder Ilsa | Leads Choir, stays guide | Walks up Sun Gate; last line at rim | Retires; final dialogue only |
| Tolo | Keeps selling steeds | Caravan stall at Great Maw | Gives away herd; steeds bond-only |
| Brann | Leaves with Seekers; lore withdrawn | Leads surface expeditions, sells maps | Sells remaining maps at cost, leaves |
| Archivist | Seals forbidden stacks | Opens all stacks | Keeps open reading room |
| Penitent | Stays at Warren gate | Burns away at Great Maw dawn, leaves relic | Walks free, sells last Hollow glyph |
| Mystic | Adds Vigil offerings | Adds surface ingredients | Final visit, limited stock |

### Implementation

- Regen, corruption and leyline multipliers live in an `ending_profiles` datapack registry (`mend.json`, `wake.json`, `release.json`). Sky, fog, lightmap and music read the ending flag.
- Great Maws and thaw rings apply once per chunk (chunk attachment flag, per-tick budget). New chunks use a flag-aware placement modifier.
- No runtime fluid changes in Agartha; the crossing may build its shared Maw hub once if no generated Maw already exists at the anchor.

## 14. Platform and Dependencies

### Version choice

**Minecraft 26.1.2, NeoForge 26.1.2.x, Java 25.** The newest build seen listed was 26.1.2.129.

Voxy decides the version. It is a Fabric mod; the **Foxy** shim reads the unmodified Voxy jar and bridges Fabric APIs to NeoForge. Foxy 1.1.0 covers 26.1.2 and 26.2. Its tested 26.1.2 pairing, also reported tested by LOD Server Support, is NeoForge 26.1.2.48-beta or newer, Sodium 0.8.12 and Voxy 0.2.16-beta.

| Alternative | Why rejected |
| --- | --- |
| 1.21.1 | No upstream Voxy build; community backports build from source because the All Rights Reserved licence blocks jar distribution |
| 26.2 | Viable (Sodium 0.9.1, Voxy 0.2.18-beta), but Sodium 0.9 moved rendering to Blaze3D, adding churn for the custom sky and crossing camera |
| 26.3 | Voxy 0.2.20-beta supports Fabric; one maintainer reports no NeoForge port |

NeoForge expected 26.1 to be the next stable modding version, and the Iron's Spells developer calls 26.1.2 the latest stable one.

### Dependencies

| Role | Choice | Status |
| --- | --- | --- |
| Mod hard dependencies | NeoForge 26.1.2.x, GeckoLib 5.5.2 | Required |
| Rendering | Sodium 0.8.12 (NeoForge) | LOD stack |
| LOD | Foxy 1.1.0 + Voxy 0.2.16-beta | LOD stack, client |
| LOD fallback | Distant Horizons (published for 26.1.2 and 26.2) | Fallback only; never alongside Voxy |
| Shaders | Iris 1.10.9 | Optional; LODs shaded only by Voxy-aware packs |
| Pregeneration | Chunky (Foxy auto-ingest) or Ultra Fast Pregen | Needed for vistas, since Voxy shows only visited chunks |
| Quests | FTB Quests 26.1.2.x with Architectury, FTB Library, Teams, XMod Compat | Pack |
| Quality of life | Jade 26.1.5, JEI 29.x, Xaero's Minimap 25.3.12 | Pack; Xaero's World Map unverified |
| Magic companion | Occultism (26.1.x) | Optional |
| Terrain, tropical flora, fauna (e.g. Alex's Mobs), ambient audio | Candidates | Optional; 26.1.2 support unchecked |

**Dropped:** Embeddium (Voxy hooks Sodium); Heracles (no official 26.1 NeoForge build found, only the unofficial Theseus fork); Ars Nouveau and Iron's Spells (not on 26.1.2 as of 23 November 2026); Botania (unofficial port only); KubeJS (unverified; datapacks suffice).

### Pack rules

- Keep the mod count small and technology mods minimal; reskin or gate any as "artifice of the Vael".
- Disable other mods' recipes that bypass progression or the Threshold (vanilla elytra and rockets are allowed). Rebalance with datapacks.
- External terrain and fauna mods must not override Agartha biomes; restrict their spawns to the Overworld or add Agartha-specific entries.
- Ship default and low-end config profiles. Default: medium sky and particles, full crossing roll (reduced available), normal corruption and leyline density, reduce-motion off but prominently offered.

### Caveats

- A third-party wiki says there is no NeoForge 26.x Voxy route, contradicting Foxy's releases. Smoke-test a clean instance first.
- Voxy is All Rights Reserved. Resolve it as a launcher dependency, not a bundled jar (inference, unconfirmed).
- Voxy needs OpenGL 4.6 (unavailable on macOS) and does not support Sodium's Vulkan backend.
- Singleplayer is best supported. Multiplayer LODs depend on LOD Server Support, whose NeoForge support is best-effort.

## 15. Technical Design

Some API names below come from a 1.21.x-era draft. Verify them against 26.1.2, which is unobfuscated (e.g. `Identifier`).

### 15.1 Architecture

NeoForge only. Packages: `dimension`, `crossing`, `vril`, `world`, `entity`, `quest`, `npc`, `compat`, `client`, `client.sky`. Crossing and sky are isolated so config can simplify or swap them.

**Data first:** content lives in datapacks; Java holds mechanics.

| Area | Data | Code |
| --- | --- | --- |
| Dimension | Dimension, type, noise settings, density functions, biomes | Special effects |
| Worldgen | Features, structures, template pools, biome modifiers | Custom pieces, leylines |
| Magic | Glyphs, rituals, paths, thresholds | Spell pipeline, attunement |
| NPCs | Profiles, dialogue, trades, schedules | Entity, screen, handlers |
| Quests | Advancements, quest book | Criteria, task types |
| Audio/visual | Sounds, models, textures, lang | Renderer, shaders |

### 15.2 Dimension and worldgen

- **Dimension type:** permanent day (`fixed_time`), `bed_works: false`, respawn anchor and `natural` as desired, custom `effects` id, enough `ambient_light` to keep interiors readable.
- **Layout:** `min_y = 0`, height about 384, normal gravity. Seam at y=0, rock above it, land higher up, open sky toward the build limit. Polar shafts connect the surface to the seam.
- **Terrain:** density functions in custom `noise_settings`. Extra noise for floating stones and waterfalls; cheese/spaghetti caves and aquifers for Azure Caverns. Cave density, carver starts and underground decorations are raised 24 blocks to clear the lower Maw crossing; biome climate bands remain unchanged so surface biome placement is preserved.
- **Cave bands:** a deep layer (Y ≤ ~52, depth ≤ -0.70) and a high layer (Y ~56–92, depth -0.70 … -0.075), from the linear depth formula `depth = clamp(-1.5 + 0.015·y, -1, 1)`. Weirdness splits each: Understory W ≤ 0.075 in the deep layer, Azure Caverns W ≤ 0.27 in the high layer, Dreaming Deep above those thresholds in both, giving each about a third of the cave zone. Selection is in `AgarthaBiomeSource`; see [Biome Generation Tuning](../biomes/Biome%20Generation%20Tuning.md).
- **Erosion verticality:** the custom `agartha:erosion` noise defines three verticality classes — high (E -1.00 … -0.35, strong relief/cliffs/ravines), medium (E -0.35 … 0.35, rolling terrain), low (E 0.35 … 1.00, flat/low relief). `erosion_verticality.json` outputs -1/0/1 for these classes. Every surface biome carries a verticality-appropriate erosion range (Medium/Low biomes have one source entry per class), and `land_surface_terrain.json` branches on it: high-erosion land keeps the ridge-based highland/cliff routing, medium uses `land_surface_base`, low uses `land_surface_flat`. Ocean bathymetry does not use erosion.
- **Coastal cliffs:** cliff faces are placed in blocks, not climate units. The custom `agartha:contour_distance` density function turns a noise field into an approximate signed distance in blocks (value divided by its gradient). The sea face follows the `C = -0.405` contour, and a second contour on erosion ends cliffs in sheer headland walls where cliff biomes stop winning. Climate gradients vary about tenfold across the world, so the earlier climate-unit ramps made 16–60-block sloped walls. The lift starts from held land level, not the falling seabed, and carries ridged hill relief, so cliff tops vary along the coast. Near the face a 3D term (`cliff_overhang`, only evaluated within about 14 blocks of it) moves the face with height: an overhanging lip near the top, a 3–4-block wave-cut notch at Y 110–122, and ±2-block ledges.
- **Relief:** non-lowland country gains ridged 64-block hills (`rugged_hills`). Jagged Peaks add ridged spires (`peak_spires`) and reach about Y=225–350, with a soft cap above Y=300. Canyon is a flat-topped table about 70 blocks above the lowland, cut by stepped gorges (`canyon_channels`, three wall terraces) down to about Y=130–146.
- **Volcanoes:** `agartha:volcano_cone` places cones on a jittered 352-block grid. Inland Volcano cones come in three size classes (pre-shrink radius as a share of the 116-block reference): cinder cones 0.28–0.48 (30%), mid-sized cones 0.55–0.9 (45%) and giants 0.95–1.3, capped at about 151 blocks (25%). Height grows with radius times a per-cone steepness, up to about 148 blocks; about one cone in six is a squat shield at 0.6 of that height, and nearly half of the giants have a crater 1.8 times wider. Volcanic Beach and Volcanic Cliffs host much smaller cinder cones, about 14–35 blocks in radius and 20–33 blocks tall before shrinking to fit. The profile is concave (pointed summit) with a crater bowl. Every cone has one to three breaches: a notch cut 5.5 blocks into the crater rim and a meandering channel cut into the flank whose bed always falls downhill. The cone is terrain, so it is seamless across chunks. `VolcanoCalderaFeature` runs in the lakes step for Volcano, Ember Basin, Volcanic Beach, Volcanic Cliffs and adjacent ocean chunks. It fills the crater lake to the notch level, so the lake drains into the channel, and fills each chunk's own channel columns with still lava on a basalt and magma bed with blackstone levees. Flows end near the first biome that does not run the feature, so they never break into dry gaps. Vanilla basalt columns are removed from Volcano and Ember Basin because they buried the flows.
- **Vanilla filler biomes:** 16 vanilla biomes (taigas, forests, plains, savanna, badlands, sparse jungle, snowy slopes and others) fill climate gaps with offset 0.25, so Agartha biomes keep priority. They have Agartha surface rules and cover about 22% of land. The 12 that carry trees are Agartha copies (`agartha:<name>`, generated by `dev/generators/vanilla_fillers.py` from the vanilla JAR). In each copy, Agartha tree families replace the vanilla tree feature, alongside a thinner vanilla tree background. Desert, stony peaks, badlands and snowy slopes stay vanilla. Inland picks more than 0.15 outside a biome's temperature range are re-chosen among biomes that fit, so fallback no longer puts snowy biomes beside warm ones. Minecraft refuses to load a dimension whose biomes list shared features in contradicting orders, so `tools/feature_order.py` keeps every Agartha biome's feature lists in one global order compatible with vanilla (`--check` / `--write`; `dev/generators/generate_flora.py` runs it). Vanilla structures (villages, outposts, ruined portals, etc.) do not generate in Agartha: `ChunkGeneratorStructureStateMixin` drops every `minecraft:` structure set for dimensions using the Agartha biome source, leaving vanilla biome tags and the Overworld untouched.
- **Biomes:** author polar belts through `noise_router` using very-low-frequency noise (large negative `firstOctave`), since density functions lack direct x/z. Write a custom `BiomeSource` only for exact ring geometry.
- **Initial terrain pass:** `data/agartha/dimension/agartha.json` selects the surface biomes from low-frequency climate noise and depth bands, including the additional surface biomes listed above. Dreaming Deep occupies a broadened underground climate band with wider and taller carved vaults; its high-weirdness range is separated from Azure Caverns and Understory so those biomes do not take its underground samples. Broader climate noise reduces jagged biome edges; Woodland Edge and the kelp, shelf, and reef bands bridge major forest and ocean climates. `worldgen/noise_settings/agartha.json` generates one 0–384 world with much higher, more rugged cold ranges, aquifer-fed low basins, and carved underground chambers. The custom cave density, carver start ranges, lava levels and cave decorations are raised 24 blocks from the seam, leaving the low crossing shaft clear without changing surface-biome climate bands. Agartha's stone and Dreaming Deep surface blocks are included in the cave-carver replaceable tag so vanilla and custom carvers can open these chambers. Frostspire uses packed/blue ice, snow and ice spikes, with no amethyst geode feature. Ember Basin exposes orange terracotta and generates surface lava vents; Ember Canyon uses layered orange terrain and ravine carving. Deep Ocean, Kelp Forest, Ocean Shelf, Icy Seas, Sunlit Shallows and Coral Reef fill eligible ocean columns to sea level 68 over continuous continentalness-based seabed profiles; deep ocean biomes suppress caves and seal carver breaches beneath their floors, while land remains above sea level. Azure Caverns places Vril Crystal ore and cave-floor Glow Fungi rather than scattering fungi attempts through solid stone. Dreaming Deep forms floating-stone islands, pearlcap mushrooms and pearlescent froglight caps; its inverted waterfall columns use the animated `waterfall_inverted` texture and lift entities upward unless they crouch. Verdant Canopy combines branched Great Trees, persistent green leaves, vines and dense giant ferns; Mistwood uses pale trees without birch, while Lush Forest has a vanilla-plus mix of oak, birch, grove and Spiritwood varieties. The layout remains broad climate belts rather than exact radial rings; exact rings remain a reason to add the custom `BiomeSource` described above. These data-driven changes apply to newly generated chunks, so testing them requires exploring fresh terrain or using a new world.
- **Surface features:**
  - **Vanilla tree layer:** Agartha forests carry a per-biome vanilla tree background (`vanilla_tree_background_*`, placed on real ground, never on canopy). Verdant Canopy has a dense jungle mid-storey of jungle trees, mega jungle trees and bushes at about five placements per chunk.
  - **Palms:** natural palms keep at least 5 blocks between trunks.
  - **Crystal Highlands:** amethyst deposits are partly buried amethyst cores with a calcite rim and crystal buds, following the slope column by column.
  - **Volcanic obsidian:** patches are stretched 10–25-block blobs sunk into the host rock.
  - **Geysers:** each vent has its own eruption phase, a bubbling build-up and large splash, falling-water and steam bursts.
  - **Snow:** cold Mistwood is snow-covered.
- **Lighting and fog:** fixed-day skylight and modest dimension ambient light keep interiors legible. Glow Fungi emit block light and can grow on cave stone; lava and pearlescent crystal caps add local light. Biome fog colors and distances are applied client-side for misty, cold, deep, volcanic, and dream regions, with a 192-block range cap so fog remains visible at high render distances.
- **Spawning:** keep hostile spawner lists empty in open biomes. Hollowed come only from Understory/Warren biomes, spawners and eclipses.
- **Phantoms:** custom dimensions should not spawn them by default; verify and blacklist as insurance.
- **Time:** schedules use `getGameTime() % cycle`, not day time.
- Biome modifiers inject Agartha-only ores and flora.

### 15.3 Crossing spike

No persistent gravity change is needed. The server detects a player's crossing of the trigger layer beneath a Maw platform (two blocks below the top of the platform in either dimension), guides them to the lowest safe point above the source dimension's minimum Y, then starts the camera roll. The server transfers dimensions at the flip apex.

**Acceptance criteria:**

1. Every method (Maw, elytra, mining, Rising Stair, Sigil) crosses both ways.
2. The player exits clear of blocks and does not immediately re-trigger the crossing.
3. The scripted movement lifts and holds the player in the fog before transfer; the player cannot fall out of the world, and arrival causes no fall damage.
4. Elytra flight and rocket boosts carry through, with velocity redirected on exit.
5. Pets, mounts, logout and death follow §5.
6. A reduced-motion option replaces the camera roll.
7. Multiplayer, Sodium, Iris and Voxy show no desync or rendering errors.

### 15.4 Sky rendering

- NeoForge `neoforge:custom_skybox` selects a registered renderer; it returns true to suppress the vanilla sky. The Agartha dimension selects `agartha:radiant`.
- In hazy biomes a fog-coloured band veils the low sky (`SkyFogOcclusion`, the renderer's veil dome: vertex alpha 1 up to 6° above eye level, smoothstep to 0 at 24°): opacity 1 at a biome fog distance (`fogFar`) of 0.30 or less, easing (smoothstep) to 0 at 0.80, times (1 − leyline clearing), eased at 2.5/s, off inside Maws and with Biome Fog off; its colour is the frame's fog colour.
- The renderer uses an equirectangular far-shore dome (fading out above 34° from the zenith, where the map pinches; beneath it a cap projects a plain mid-latitude patch of the same map flat across the zenith at the shore's scale, `AgarthaSkyboxRenderer.CAP_U`/`CAP_V`), scrolling cloud rivers, frame-animated aurora, floating-island sprites and the fixed overhead Black Sun's alpha disc with additive corona/glow. Fast graphics uses lower-resolution far-shore assets and one cloud layer.
- The dimension follows the synchronized `agartha:day_dusk` timeline. Its sun angle stays fixed overhead for stable shadow direction, while sky brightness, color and star visibility transition through the cycle.
- Other Sun-state skyboxes (Waning, Eclipse, Dimmed, Wake and Release) are registered, but story progression and server synchronization are still future work. Crossing mist, native world-lightmap grading, configurable layer counts and the high-contrast outline also remain future work.

### 15.5 Entrances and traversal

- **Maws:** structure set over `#agartha:has_polar_maw`, wide spacing and exclusion zone. Custom piece carves to the dimension's min-Y, adds a return platform, rim, camp and Crustglass iris.
- **Crustglass:** a mineable block layer at the seam. Entering the iris, a mined opening or the Seam Ring volume triggers the crossing. Check fast-moving elytra players along their whole movement path so they cannot skip the trigger, and carry flight state and velocity (redirected on exit) through the dimension swap. Persist mined openings and prevent immediate re-triggering on arrival.
- **Threshold:** a crossing trigger starts the teleport and a client payload. Visuals are client-side; server controls position and gravity. Swap dimensions while mist hides chunk loading.
- **Landing shrines:** cold-edge structure set. Locate the nearest on first entry (throttled, cached in `SavedData`), generate and land.
- **Return:** to the stored entry position (player attachment), else nearest Maw. Both dimensions have a physical seam; Agartha's is at y=0.
- **Compass:** data-component target; throttled cached server search; hum scales with `leylineStrength`.
- **Cairns, Dream Doors:** block entities granting fragments or timed portals, gated by advancement or moon phase.

### 15.6 Vril systems

- **Player attachment** (synced, kept on death): attunement, paths, vril/maxVril, regen modifiers, corruption (0–1), known glyphs, cooldowns, faction reputation. Server-authoritative.
- **Leylines** (deterministic, unsaved): seed-hashed nodes on a jittered grid, linked to 2–3 neighbors. `leylineStrength(x, z)` falls off from segments and peaks at nodes; it drives worldgen, regen, rituals, particles and compass. Cache per chunk. Vril Wells and Stone Rings generate at nodes.
  *Implemented (0.1.3.0):* `dev.agartha.world.Leylines` (4,000-block cells, links east/south 55%, diagonal 15%; lines reach 40 blocks either side at strength 0.75 on the centre, nodes peak at 1 within 48 blocks). Worldgen (`LeylineFeature`): glow flora along lines, stone ring and Vril well (sun-inlay rim, levelled and cleared above; no vegetation within 3.5 blocks) at each node; no trees within 18 blocks of a node. Vril crystal (`LeylineOvergrowthFeature`, 0.06% × strength of columns from strength 0.3) only on natural ground, after vegetation, and extra on-line placements keep their feature's placement filters so nothing overwrites it. `/agartha find|tp leyline` and `leyline_node` use `Leylines.nearestPoint`/`nearestNode`; the debug target `leyline_far` uses `Leylines.farthestPoint` (a 50-block then 5-block grid search within one cell of the player). Vegetation (`LeylineGrowth`, `PlacedFeatureLeylineMixin`, `LeylineOvergrowthFeature`): at strength ≥ 0.15 trees with laced forms are always laced and use generated `_large` shapes (`dev/generators/generate_leyline_trees.py`: trunks ×1.5, crowns +1, 75% laced blocks); vegetal-step surface placements get one extra (two from strength 0.5) within 4 blocks. Off the lines everything follows one influence per chunk, 1 at 30 blocks from the line's centre easing (smoothstep) to 0 at 1,200: with a clear step at the line's edge (0.2.0-alpha): the kept share is 0.15 + 0.35 × influence (0.5 at the edge; Verdant Canopy 0.55), off-line positions get no extra placements, the laced chance is 0.05 + 0.25 × influence (`lacedChance`), and the larger shape comes at 0.2 × influence² (`LeylineGrowth.big`). `PlacedFeatureLeylineMixin` also skips a tree whose origin has a log within 3 blocks (biome edges, extra placements); grass, ferns and vanilla flowers grow tall; Dead Vael Roots become laced. Server-sent leyline sparks (lines: 6 samples every 8 ticks; node pool: 12 every 2 ticks, plus the well column). `LeylineStatePayload` sends the strength under each player when it changes; the client (`LeylineClearing`) fades biome fog, shader fog and atmosphere particles from strength 0.08 (clear at 0.3). Deepwheat grows (1 + 3 × strength) times as fast on a line. Regen and rituals read leyline strength (phase 4) and each node now also holds a dormant Wayshrine; the compass hum is still to come.
- **Spells:** datapack glyph registry (type, requirement, cost, tier, icon, parameters). Grammar: one Form, one or more Effects, then Modifiers. Client sends IDs only; server validates and dispatches. UI is a hold-to-draw glyph wheel.
- **Rituals:** structure-template patterns matched by a focus block entity. `ritual` recipes define offerings, pattern, leyline strength, cost, duration and result. Pause when unloaded.
- **Chant:** server validates timing with latency tolerance.
- **Corruption:** staged effects via mob effects or attributes; vignette, desaturation, whispers, eye overlay; data-defined cleansing.
  *Implemented (phase 4 prototype, 0.1.3):* `VrilData` player attachment (copied on death, synced to its owner only: Vril, attunement, awakened Paths, corruption, glyphs, prepared spell, cooldown; leyline node visits and Kindling count stay on the server). `agartha:glyph` datapack registry (synced) and `agartha:ritual` registry (server-only) under `data/<ns>/agartha/`. The glyph wheel sends glyph IDs only (`PrepareSpellPayload`); the server checks grammar, knowledge, tier, field, cost and cooldown on every cast. Rituals run in the Offering Bowl block entity, which re-checks the circle and caster every second and keeps its progress when unloaded. Lit Wayshrines are a POI type for the field lookup. Touched is a hidden infinite mob effect that drives the overlay and whispers (client config `corruption_effects`). No chant yet.

### 15.7 Structures, entities, quests

- **Structures:** NBT templates, jigsaw pools and processors. Sun Temples add custom exterior pieces.
- **Abandoned structures (planned):** use an Agartha-only, seed-based structure set with weighted outpost, hamlet, village and detached farm layouts. Start with one potential site per 32 × 32 chunk region, weighted toward outposts with villages rarest, then tune the surviving density in fresh worlds. Choose biome-tagged templates by local terrain and use processors for snow, roots and decay. Choose the settlement's story before assembling its pieces so the landmarks, field condition and props agree. Before accepting a start, require zero strength from `Leylines` across the full placed footprint, including fields, irrigation, yards, attached paths and a four-block margin. Reject candidates with unsupported foundations, unsafe entrances or overlap with the landing area or other major structures. Keep entrances at grade and adapt foundations to the terrain. Preserve the entrance, journal, cache and story clues when applying decay.
- **Puzzles:** reusable block entities (glyph lock, mirrors, sequence plates, weighted offerings) wired by data. The fixed Sun keeps shadow puzzles deterministic.
- **Loot and lore:** structure loot tables; tablets grant journal entries by advancement.
- **Entities:** GeckoLib animation; custom herd, flight and swim goals. Skiff is a hovering boat-like entity; Drifter and Carpet are simple flyers; Steed lifetime depends on Vril.
- **Sky-Whale:** scope risk. Use a fixed deck (e.g. 7×7×3 attachment grid in entity data, custom renderer) unless a physics-structure mod is worth the compatibility cost.
- **Bosses:** server phase machine, data thresholds, boss bar, arena lock, reset on wipe.
- **Quest state:** advancements with custom `CriterionTrigger`s, read by FTB Quests with a few custom task types and a parchment/glyph skin. *Phase 5 decision:* no FTB Quests dependency; an in-mod journal (`J`, `quest/Journal`) reads the advancements instead.
- **NPCs:** custom non-villager entity with data profiles. JSON dialogue with conditions and actions; client sends choice index, server validates. Schedules use game time.
- **Settlements:** per-settlement `SavedData` stage; place templates in loaded chunks over several ticks.
- **Multiplayer (recommended, undecided):** global Sun state, per-player quests, shared contribution rewards.

*Implemented (phase 5, alpha-0.2.2-dev):* the custom structure type `agartha:vael_site` (`world/structure/VaelSiteStructure`) wraps a single-piece jigsaw start, rejects water and slopes over `max_slope`, and can avoid leyline node rings (`avoid_nodes`, Wayshrine sites) or require zero leyline strength over the footprint plus a margin (`avoid`, the Abandoned Vael Outpost, as planned above). Templates are generated by `dev/generators/generate_phase5_structures.py`; no processors or decay yet. Entities use GeckoLib with one generic renderer and placeholder models (`dev/generators/generate_phase5_placeholders.py`). NPCs: `VaelNpc` with `agartha:npc` profiles and `agartha:dialogue` JSON (conditions: advancement, Path, item, kindled shrines; actions: quest event, give item, point to a structure tag); no schedules. Ilsa's spot is kept in the `keeper_camp` `SavedData`.

### 15.8 Networking, persistence, performance

- Custom payloads with stream codecs; server-authoritative gameplay state.
- `SavedData` for world state, attachments for player/chunk state, no ad-hoc NBT files.
- Static sky meshes, capped and toggleable particles, throttled structure searches, per-tick block caps on spells, profiling of density functions and cave noise.
- **Worldgen benchmark:** `tools/benchmark_worldgen.sh --full` measures Agartha against vanilla over three seeds. The release gate is a median throughput ratio of at least 0.85 with every generation stage at or below 20 ms p95. Pre-Alpha 0.1.0 passed at 0.871 (39.04 vs 44.80 chunks/s, 15 runs per build). Results per release are in [Benchmark History](../testing/Benchmark%20History.md).
- Configs: sky quality, crossing motion, corruption severity, leyline density, particle density.

### 15.9 Manual validation

- Manually review crossing behavior, rituals, spells, dialogue, leylines, and ending gates in game.
- Crossing test arena and leyline debug overlay.
- For abandoned sites, survey fresh chunks across several seeds for biome fit, spacing and zero leyline strength across each footprint and margin. Check sites at chunk boundaries in different generation orders. Approach on foot in normal biome fog and verify that the entrance, record and cache remain reachable across decay variants.
- Walk from a village approach through its fields and granary, then repeat from the opposite direction. Check that the irrigation follows the terrain, the dry rows stay dry and the main events can be inferred from the layout and props before reading the records.
- Compatibility: vanilla renderer, Sodium, Iris with 2–3 packs, Voxy + Foxy + Sodium 0.8.12, Distant Horizons separately, Occultism and quest mods.
- Test multiplayer early, especially crossing and Sun sync.

**Voxy tests (Sprint 1, then every release candidate).** The first three have no reports found:

1. Crossing camera: LODs render, cull and depth-mask correctly during the roll.
2. Lighting: LODs match the custom lightmap.
3. Fog: distant chunks can vanish unless environmental fog is off.
4. `min_y: 0` and dimension switching; an old issue reports broken LODs after switching.

## 16. Repository and Development Setup

One NeoForge Gradle project. The Voxy stack stays in a separate launcher instance, never in the build.

| Tool | Setting |
| --- | --- |
| NeoForge | Newest 26.1.2.x, pinned as `neoforge_version`; at least 26.1.2.48-beta |
| Java | `JavaLanguageVersion.of(25)` |
| Gradle | 9.1.0+, wrapper committed ([required for 26.1](https://neoforged.net/news/26.1release/)) |
| Plugin | `net.neoforged.moddev`, newest 2.x (2.0.141 at 26.1 launch) |
| Names | Official Mojang names, no Parchment |
| Mixins | `compatibilityLevel` JAVA_25 |
| Client code | Client-only entrypoint (`FMLEnvironment.dist` removed, per [port notes](https://github.com/SvinPepe/opac-warfare/releases)) |

Start from the [mod generator](https://github.com/neoforged/mod-generator) or [26.1.1 MDK](https://github.com/NeoForgeMDKs/MDK-26.1.1-ModDevGradle), bumped to 26.1.2.

```text
agartha/
  build.gradle  gradle.properties  settings.gradle  gradlew
  src/main/java/.../agartha/      packages from §15.1
  src/main/resources/
    META-INF/neoforge.mods.toml
    assets/agartha/               models, textures, sounds.json, lang, geckolib
    data/agartha/                 dimension, worldgen, structure, glyph, ritual,
                                  ending_profiles, advancement, loot_table
  src/generated/resources/        datagen output, committed
  src/test/java/                  pure-logic unit tests
  tools/lod-instance/             Voxy test scripts and lockfile
  docs/
  .github/workflows/
```

| Build dependency | Scope |
| --- | --- |
| NeoForge | `neoForge { version }` |
| GeckoLib 5.5.2 | `implementation`, required in `neoforge.mods.toml`; packages now under `com.geckolib` |
| NeoForge `testframework` | `testImplementation`; check [ModDevGradle readme](https://github.com/NeoForged/ModDevGradle) for coordinates |
| Sodium 0.8.12 | `runtimeOnly` behind a Gradle property; never compile against it |
| FTB Quests and dependencies, Jade, JEI | `runtimeOnly`, same property |
| Voxy, Foxy, Iris | Not in build |

Resolve GeckoLib through Modrinth Maven (`maven.modrinth:<project id>:<version id>`); Curse Maven does not support it.

**Run configurations** (copy from MDK): `runClient` with vanilla renderer; `runClient` with extras property on; `runData`.

**Debug commands** (requires game-master permission):
- `/agartha tp` teleports the executing player to the surface near the dimension origin.
- `/agartha tp <x> <y> <z>` teleports to explicit coordinates in Agartha.
- `/locate biome agartha:<biome>` uses Minecraft's biome-source search for registered Agartha biome IDs. Vanilla samples 32 blocks horizontally and 64 blocks vertically, so its vertical sampling can skip Agartha's narrow underground biome bands depending on the command's starting Y.
- `/agartha find <biome>` searches for a biome present in Agartha's active biome source out to 16,000 blocks. Its suggestions are derived from that source, it samples every 32 blocks horizontally and 16 vertically, and therefore searches all underground depth bands independently of the starting Y.
- `/agartha find polar_maw_current|polar_maw_twisted|polar_maw_large|polar_maw_inverse_large` and matching `/agartha tp` targets search loaded chunks for an individual Maw form. `/agartha find polar_maw` still locates any form.

### LOD test instance

Foxy generates metadata for Voxy at load time and extracts files to `.foxy/`, so Voxy cannot be a normal dev dependency.

1. `./gradlew build`.
2. Create a NeoForge 26.1.2 / Java 25 launcher profile.
3. `tools/lod-instance/sync` downloads pinned Sodium, Foxy, Voxy and GeckoLib, verifies hashes against `lod-instance.lock`, and symlinks the jar from `build/libs`.
4. Pregenerate the test area.
5. Run the Voxy tests (§15.9) manually. No Distant Horizons.
6. Git-ignore the instance and `.foxy/`; commit scripts and lockfile.

### Data, CI, releases

- Datagen covers registries, tags and lang; density functions are hand-written. CI fails on datagen diffs.
- GitHub Actions on JDK 25: `./gradlew build`, upload jar.
- Declare dependency ranges for the 26.1 line, not an exact build ([as other mods do](https://github.com/Sablednah/MobHealth-NeoForge/releases/tag/v2.5.1)).
- `main` targets 26.1.2; later versions use `port/<mc version>` branches. Expect sky and camera changes per version.
- Pre-full-release versions use `major.minor.patch.index-stage-channel`; stages are `alpha`, `beta`, or `full`, and channels are `p` (private), `d` (public GitHub development), `prs` (public pre-release test build), `r` (official stable release), or `s` (general-purpose snapshot). A snapshot freezes a private source/build state, may skip private patch numbers, and should record the private commit/build identifier. Pre-Alpha history remains `0.1.x-pre-alpha`; jar names include the Minecraft version.
- Versioning change: the current scheme started on 2026-12-06 with private build `1.0.0.1`. `alpha-0.2.3`, which would have been the next release number under the old scheme, was folded into `1.1.0.0-alpha` together with several other additions. After playtesting, the stable Alpha release will ship with a bumped patch number, and then Beta development begins. Earlier `alpha-0.2.1-dev` and `alpha-0.2.2-dev` keep their names.

## 17. Plan

### Phases

| Phase | Exit criteria | Status |
| --- | --- | --- |
| 1. Prototype | Enter Agartha through a Maw, cross the Threshold, and reach a playable surface | Done |
| 2. Vertical slice | Deliver the sky, Maws, and a playable three-biome slice (attunement moved to phase 4) | Done |
| 3. World and biomes | Generate all 32 biomes with their climate, terrain, and features; verify ocean fill, cave separation, surface heights, and Maw atmosphere in fresh chunks | In progress; in-game verification remains |
| 4. Magic prototype | Ship attunement, glyph UI, two Paths, one ritual, and corruption stage one; complete solo-balance testing | In progress: implemented; in-game GUI and solo-balance testing remain |
| 5. Content prototype | Add a mount, representative creatures, one structure, and a playable quest slice | In progress: implemented (two mounts, spirit deer and Hollowed, two structures, chapter 3, the Wayfarer Path); survival playtest and benchmark remain |
| 6. Magic implementation | Complete the remaining magic systems and progression, with multiplayer and balance tests | Planned |
| 7. Structures | Build and integrate the planned structures, loot, and biome landmarks, including abandoned off-leyline sites | Planned |
| 8. Narrative and content | Complete all chapters, NPCs and dialogue, three bosses, and three endings | Planned |
| 9. Release polish | Finish music and sound, shaders, balance, performance, texture polish, compatibility, modpack testing, documentation, and translation of player-facing text (UI, item and block names, dialogue, quests, and tooltips) | Planned |

Releases: **Pre-Alpha** after phase 3, **Alpha** after phase 5, **Beta** across phases 6–8, and the first full release is `3.0.0.0-full-r`. Before each first official stage release, a `prs` pre-release snapshot may be published to GitHub, Modrinth and CurseForge for playtesting after final polish. The stable Alpha ships as `1.1.x.0-alpha-r` with a bumped patch number; Beta releases as `2.0.0.0-beta-r`. Subsequent major releases count upward and complete later content, including the final relic-glyph work ([release targets](../magic/Glyph%20Compendium.md#release-targets)). The `alpha` branch moved to the new scheme on 2026-12-06; the stable Alpha release follows phase 5.

### Sprints

| Sprint | Goal | Exit criteria |
| --- | --- | --- |
| 1 | Dimension foundation | Agartha loads with fixed day, correct build limits, no phantoms, and working debug travel; run the dimension and LOD smoke tests |
| 2 | Maw and crossing | Generate the Maw forms, safe arrival platform, Threshold crossing, and return path; confirm the entire Maw is free of fog |
| 3 | Sky and rendering | Complete the far shore, Black Sun, Sun uniforms, low-detail fallback, and vanilla/Iris checks |
| 4 | World generation | Validate all 32 biome regions and their terrain/features in fresh chunks; check ocean water and shore boundaries, land above sea level, non-overlapping cave types, Dreaming features, and the wide Volcano caldera with connected lava flows |
| 5 | Magic prototype | Deliver attunement, 6–8 glyphs, two Paths, one ritual, corruption stage one, and the first pass of solo balance |
| 6 | First quest slice | Build the Sun Temple puzzle loop, add Ilsa's dialogue, and complete the first quest chapter |
| 7 | Structures and field content | Expand structures, mounts, creatures, loot, and biome landmarks; verify progression and worldgen placement |
| 8 | Story completion | Complete the remaining chapters, NPC dialogue, three bosses, and three endings; test every ending path |
| 9 | Release candidate | Profile performance, test compatibility and multiplayer, finish audio, polish, and documentation, verify translations in game, and validate a clean modpack install |


### Risks

| Risk | Likelihood / impact | Mitigation | Act when |
| --- | --- | --- | --- |
| Crossing misfires or causes motion discomfort | Medium / high | Time-boxed spike, safe-exit checks, reduced motion | Criteria missed |
| Scope growth | High / high | Lock vertical slice; cut biomes and mounts before story | Phase slips over a quarter |
| Sky conflicts with shaders | Medium / high | Vanilla-based default, Iris check, low mode | Popular pack breaks sky |
| Magic overlap | Medium / medium | One companion at most, separate UI | Players ask which system to learn |
| Worldgen performance | Medium / medium | Profile density functions, lighter profiles | Mid-range stutter |
| Multiplayer desync | Medium / medium | Server authority, early tests | Sky or crossing mismatch |
| Quest or companion API change | Medium / low | Story state in advancements | Required API updates |

## 18. Open Questions

| Question | Conflict or gap |
| --- | --- |
| Does the Polar Compass need a Rimeshard or a Vril Crystal? | Both appear in the original; a Vril Crystal can't be had before reaching Agartha, so §5 uses Rimeshard |
| What counts as a runtime terrain change in Agartha? | §13 forbids them, yet Wake thaws Frostspire blocks and §15.7 places settlement structures at runtime |
| Does Crustglass mining bypass too much? | It skips the Cairn, compass and Maw steps. A higher tool gate or an attunement requirement would limit this -> crustgate mining limit to diamond+ tools |
| Is Release permanent star-dusk or a real day cycle? | §13 assumes dusk |
| Are chapter 6's "3 keys" the lost verses or something else? | The ending gates define different requirements per pillar |
| Where does Moonglass come from? | Listed as a Frostspire resource, but also limited to set pieces, bosses and events. Wake also thaws Frostspire |
| Can Sunshard be found in Ember Basin? | Biome entry says fragments occur there; supply rules name bosses and events |
| What if the player lacks Wayfarer tier 2? | Chapter 4 unlocks the steed, but the steed requires that Path tier |

## Sources

- Foxy: [loader](https://github.com/Leclowndu93150/Foxy), [releases](https://github.com/VoX/Foxy/releases)
- LOD Server Support: [Modrinth](https://modrinth.com/project/lKiXKLvv), [GitHub](https://github.com/VoX/lod-server-support), [sky-light fix](https://github.com/VoX/lod-server-support/pull/431)
- Voxy: [changelog](https://modrinth.com/mod/voxy/changelog), [0.2.20-beta](https://modrinth.com/mod/voxy/version/0.2.20-beta), [1.21.1 ports and licence note](https://github.com/j-shelfwood/voxy-neoforge), [visited chunks](https://modrinth.com/project/Sef2SVSK), [OpenGL note](https://github.com/srjefers/voxy-mseries-support), [dimension issue](https://github.com/MCRcortex/voxy/issues/232)
- [Chunksmith supported renderers](https://github.com/Kishku7/Chunksmith/wiki/Supported-Renderers)
- NeoForge: [26.1 post](https://neoforged.net/news/26.1release/), [builds](https://ftb.fandom.com/wiki/NeoForge), [toolchain notes](https://github.com/imndllnuri/easy-sort/releases)
- Rendering: [Sodium 0.9.0-beta.3](https://github.com/CaffeineMC/sodium/releases/tag/mc26.2r1-0.9.0-beta.3), [Sodium 0.8.12](https://www.curseforge.com/minecraft/mc-mods/sodium/files/8111040), [Iris 1.10.9](https://modrinth.com/mod/iris/version/1.10.9+26.1-neoforge)
- Mods: [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib/files/8327201), [FTB Quests](https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge/files/8574626), [FTB dependencies](https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge/relations/dependencies), [Jade](https://www.curseforge.com/minecraft/mc-mods/jade/files/8281992), [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap/version/xRJQlxdX), [Ultra Fast Pregen](https://www.curseforge.com/minecraft/mc-mods/ultra-fast-pregen)
- Magic and quests: [Iron's Spells roadmap](https://www.patreon.com/Iron431/posts/june-2026-update-161961851), [RPG mod list](https://www.minecraft-guides.com/mod-lists/best-rpg-mods-for-neoforge-26-1/), [magic mod list](https://minecraft.how/blog/post/best-magic-mods-minecraft-2026), [Botania Revived](https://www.curseforge.com/minecraft/mc-mods/botania-revived), [Theseus](https://modrinth.com/project/fx73ivjN)
