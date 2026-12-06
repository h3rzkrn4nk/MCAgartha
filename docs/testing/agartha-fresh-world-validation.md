# Fresh-world validation guide

Use this guide to validate the current Agartha world-generation changes in a **new world**.
It covers the in-game checks that the headless [validation record](./agartha-validation-test-record.md)
cannot settle. The [mega plan](../planning/Agartha%20mega%20plan.md) defines the acceptance criteria.

## Set up the test

1. Build or install one fixed Agartha build. Use Minecraft 26.1.2, NeoForge 26.1.2.129,
   Java 25, and the matching GeckoLib build described in the [README](../README.md#load-a-packaged-test-build).
   Record the Agartha version or JAR hash. Do not change mods or settings halfway through a
   comparison.
2. Create a **new creative world with cheats enabled** for each seed: `12345`, `24680`,
   `37015`, `48150`, and `59285`. Use the same world settings for all five. Do not use chunks
   explored before installing this build: world-generation changes do not rewrite old chunks.
3. Enter Agartha with `/agartha tp`. For a target biome, use `/agartha find <biome_id>` to
   locate it or `/agartha tp <biome_id>` to travel there. Record the coordinates and confirm
   the biome with the F3 screen before judging it. A search may miss a rare biome within its
   search radius; record **not found**, move to another unexplored area or seed, and retry.
4. Start with the vanilla renderer. Repeat the shader checks in a separate profile with Iris,
   Complementary Reimagined, and the pinned mod versions in
   [`tools/lod-instance/lod-instance.lock`](../tools/lod-instance/lod-instance.lock). Keep a
   no-Iris launch and a non-waving shader pack as controls. Record the exact renderer, shader
   pack/version, render distance, and whether LOD is enabled.
5. Fly slowly through several newly generated chunks and inspect from ground level and from
   above. For terrain, also look across the region from a distance; a single column cannot
   establish the shape of a cliff or volcano. Save coordinates and screenshots for failures.

Run the biome fly-through checklist in each of the five seed worlds where the biome can be
found. Repeat the Phase 1 canopy and broader climate checks in every seed. A missing rare
biome is **not tested**, not a pass; record the search attempt and use another location or seed.

## What to check

| Area and command | Expected observation | Failure to record |
| --- | --- | --- |
| Frost Heath: `/agartha tp frost_heath` | Snow and ice dominate the exposed surface; bare grass is limited. | Large grass-covered stretches or isolated snow/ice patches that do not read as frozen terrain. |
| Mistwood: `/agartha tp mistwood` | Dense, near fog visibly shortens the view through the forest; cold Mistwood has snow on exposed ground and snowfall in precipitation. The sky near the horizon fades into the fog up to a little above eye level; the far shore overhead stays clear. | A clear long view, a hard-edged band or the far shore's horizon showing through the fog, the whole sky fogged, an abrupt fog seam, or rain/grass dominating the cold forest. Check fog without shaders and with the pinned shader profile. |
| Dreaming Expanse: `/agartha tp dreaming_expanse` | Open ground between sparse Dreambloom trees; multiple floating islands across a wider fly-through, with inverted waterfalls below some islands. | Dense surface vegetation, no islands in a substantial fresh region, absent waterfalls, or broken/free-floating water. Record distance flown and number seen. |
| Volcano: `/agartha tp volcano` | A broad, fairly even volcanic apron surrounds an occasional high, pointed caldera with a visible crater. The caldera is a landmark, not the shape of every chunk. | No caldera after surveying a large fresh Volcano region, giant basalt columns or frequent abrupt steps across the apron, or a crater without a rim. Capture side-on views and surface Y ranges away from the caldera. |
| Volcanic Beach / Volcanic Cliffs: `/agartha tp volcanic_beach` or `/agartha tp volcanic_cliffs` | Occasional small cinder cones rise from the coast; their radius and height are much smaller than the inland Volcano calderas. | Large stratovolcanoes dominate the beach or cliffs, cones obscure the coastal terrain, or lava flows leave dry gaps. Capture side-on views and compare cone height with nearby terrain. |
| Leylines: `/agartha tp leyline`, `/agartha tp leyline_node` or `/agartha tp leyline_far` (or `validate_seed.py <seed> <biome> --leylines` for a node position) | Along a line and around its node: trees laced throughout and visibly taller, denser plants with tall grass and flowers, very rare Vril crystal, sparse sparks along the line and a thick drift at the node, and no biome fog or atmosphere particles while standing on the line; sun inlays only on the well rim, uncovered; the forest either side is noticeably sparser. At `leyline_far`: scattered trees, almost none laced. | Unlaced trees with laced forms on a line, no density contrast, floating or cut trees from the extra placements, a stone ring missing at a node, trees inside a ring, or Vril crystal standing on plants or mushrooms. |
| Deepwheat: plant Deepwheat Seeds on grass, on dry farmland and on farmland next to water, then on watered farmland on a leyline | Seeds only plant on farmland; dry farmland stays at the first stage; watered farmland ripens, noticeably faster on a leyline. Placed Vril crystal glows brightly and its veins link across stacked blocks. | Seeds planting on grass, growth with no water, no leyline speed-up, or a straight line instead of a + on the crystal's top. |
| Icy Seas: `/agartha tp icy_seas`, then follow landward coast | A continuous cold shore, usually Snowy Beach, between icy water and cold inland terrain. | Icy water directly meeting an unrelated warm beach or a long coast with no suitable shore. Check more than one coastline. |
| Windward Steppe: `/agartha tp windward_steppe` | Angled Galewood trunks lean in several horizontal directions across a group of trees. | Every angled trunk leaning the same compass direction. Count at least ten trunks and note direction counts. |
| Lush Forest: `/agartha tp lush_forest` | Bloomwillow has a continuous 2×2 lower trunk for its first four layers. | Missing corners, a 1×1 base, or disconnected trunk blocks. Inspect naturally generated trees and a grown sapling separately. |
| Snowy Cliffs / Stony Shore: `/agartha tp snowy_cliffs` or `/agartha tp stony_shore` | Cragpine grows with a straight, centered trunk rather than a palm-like offset. | Leaning or displaced trunk. Check a natural tree and a grown sapling. |
| Ordinary hills, Jagged Peaks, Canyon | Non-lowland terrain has varied slopes and ridges; Jagged Peaks read as mountains with high summits; Canyon has a clearly incised floor below raised rims. | Rounded hills in place of mountains, a canyon that reads as ordinary hills, broad flat terrain, or abrupt artificial steps. Note summit/base and rim/floor Y. |
| Snowy Cliffs, Stony Shore, and temperate coastal Cliffs | From the sea, steep rock faces show connected ledges and visible undercuts/overhangs. The roof connects to inland terrain. | A smooth sloped wall, no overhang after a long coastal pass, isolated floating rock, exposed aquifer seams, or fluid leaks. Inspect both from sea level and from below the lip. |
| Crystal Highlands: `/agartha tp crystal_highlands` | Amethyst is visibly exposed in frequent small ground deposits among dirt/calcite, with rarer tall crystal spires. | Only dirt/calcite and tiny spires, no visible surface amethyst across several chunks, or floating deposits. |
| Ember Basin: `/agartha tp ember_basin` | Small basalt columns remain, but giant column fields do not dominate the basin. | Large basalt fields obscuring the rest of the terrain. |
| Volcanic biomes: Canyon, Ember Basin, Volcanic Beach, Volcanic Cliffs, Volcano | Obsidian forms clearly visible compact surface patches embedded in host rock; crying obsidian is much rarer. | Only isolated 1–2-block specks, floating patches, plate-like coverage, fluid leaks, or no ordinary obsidian after checking several chunks. |
| Crustglass floor: dig to the Overworld floor (Y −64) with a diamond pickaxe, mine a hole and drop in; repeat from Agartha's floor (Y 0) | The floor is Crustglass, not bedrock; the crossing plays and you land in an open, dry cave low in the other dimension near the same X and Z. | Bedrock on a fresh floor, a fall into the void, or a landing in water, lava or solid rock. |
| Hot Springs: `/agartha tp hot_springs` | Sealed pools with grass and moss rims, some lower satellites fed by a stepped stream from a higher pool, neighbouring springs joined the same way, streams one or two blocks wide, Regeneration while in the water, occasional natural vents, and visibly abundant splash/cloud eruptions with sound. Nearby vents start at different times. | Partial shells, leaks, sparse or synchronized-looking jets, a vent that never erupts while loaded, or an eruption that never stops. Watch multiple vents for at least 30 seconds; the cycle is 240 game ticks. |

For biome transitions, fly a continuous route from cold ocean through shore and inland terrain,
then another from temperate forest toward warm/volcanic terrain. Note abrupt one-chunk ribbons,
unexpected hot/cold neighbors, or repeated tiny biome islands. The target is a readable regional
climate pattern with varied but coherent terrain, not a particular border shape at one coordinate.

### Trees and canopy

In Mistwood, Lush Forest, Woodland Edge, Mystic Grove, Verdant Canopy, Foggy Hills, Ominous
Woods, Sadistic Swamp and its hills, and Tropics, confirm that native Agartha trees remain the
main canopy and vanilla trees appear occasionally. Inspect an approximately 64×64-block area
of each biome in each seed. The plan's quantitative limit is **under 30% vanilla leaf blocks**
within target-biome columns; use the headless canopy survey for the actual percentage rather
than estimating leaves by eye. Record a visual impression too. Dreaming Expanse and Tropics
Beach should have no vanilla-tree background. Mystic Grove previously reached about 38% in
headless surveys, so do not mark Phase 1 accepted on appearance alone.

In Tropics, palms should be separated enough to walk between them rather than form a nearly
continuous palm grove. In Verdant Canopy, check for a denser mix of Agartha great trees and
vanilla jungle trees/undergrowth. Follow several climate-zone transitions and look for the
added vanilla Grove, Stony Peaks, Desert, and Mangrove Swamp pockets; record any tiny isolated
patches or a hot biome touching a cold one without a plausible transition.

Check that Bloomwillow trunks use `agartha:bloomwillow_wood` rather than
`agartha:bloomwillow_log`. Check that the 16 new families have their intended shapes, complete textures, and no missing
models or purple/black blocks. Use the home-biome list in the [mega plan](../planning/Agartha%20mega%20plan.md#phase-2--sixteen-new-tree-families)
to choose locations. Grow representative saplings in a clear test area, especially Bloomwillow,
Cragpine, Azurecap, Dreamcap, Hollowwood, Frostpine, and Galewood. Separate natural-generation
failures from sapling-growth failures in the record.

### Shader and night pass

At night, test Agartha coal-ore variants beside vanilla coal ore using Complementary Reimagined.
They should remain dark/coal-colored in shadow, not turn white from the emissive material alias.
Inspect Cinderthorn, Azurecap, Dreamcap and Glassroot for intended emissive layers without a
bright opaque base. Walk past leaves, saplings, flowers, vines and crops: foliage intended to
wave should wave; roots, caps, shelves and mineral crusts should stay stationary. Reload the
shader pack and revisit one location. Then repeat with a non-waving pack and launch once with
Iris absent; record crashes, missing textures, or changed block appearance.

## Optional headless cross-check

The seed validator creates disposable worlds and writes JSON under `run/validation/`. Run it
from the repository root with Java 25 when a visual finding needs block counts or a canopy
percentage:

```bash
tools/validate_seed.sh 12345 mystic_grove 4 24000
tools/validate_seed.sh 12345 hot_springs 4 24000
```

The radius `4` surveys a 9×9-chunk region. Read `canopy_survey`, `biome_coverage`, feature
evidence, transects, and cross-sections in the resulting `result.json`. These reports establish
generated block/state evidence; they cannot prove fog, shader appearance, audible effects,
or the perceived shape of a whole region. A full performance result requires the separate
multi-seed protocol in the [validation record](./agartha-validation-test-record.md#91--headless-worldgen-speed-benchmark).

## Record each result

Copy this row for every location or failure. Use **Pass**, **Fail**, or **Not tested**; never
turn an unfound biome into a pass. Add screenshots or video paths only when captured.

| Field | Value |
| --- | --- |
| Status and check | Pass / Fail / Not tested; name of check |
| Build and seed | Agartha version/JAR hash; world seed |
| Location | Dimension, biome ID from F3, X/Y/Z, approximate fresh area inspected |
| Client | Minecraft/NeoForge/Java; renderer, Iris and shader pack versions; render distance/LOD |
| Observation | Expected behavior, actual behavior, counts or Y span, duration watched |
| Evidence | Screenshot/video path, headless `result.json` path if used, reproduction steps |

Keep the completed rows with the [validation record](./agartha-validation-test-record.md).
For a failure, include the shortest repeatable route from `/agartha tp <biome_id>` and say
whether the same result occurs without shaders. This separates world-generation faults from
renderer-specific ones.
