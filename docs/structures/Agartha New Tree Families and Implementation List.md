# Agartha: New Tree Families and Implementation List

Dec 2, 2026 · @ds

## Overview

This batch adds eight new tree families, each built around a biome the first guide left bare or served only by vanilla trees: Frostpine, Galewood, Cinderthorn, Cloudcedar, Brinewood, Sinterwood, Azurecap and Hollowwood. Together they come to 278 new PNGs (16×16 block and item textures, plus chest and sign entity sheets) in the same `assets/agartha/textures/` layout as before, so the new files drop in beside the existing ones without any renames.

Each family has a log side and top, stripped log side and top, planks, leaves (a cap for Azurecap, roots for Hollowwood), a sapling and a potted sapling, one or two biome extras, and a full decorative set: doors, trapdoor, ladder, bookshelf, barrel, chest, sign, and door, sign and boat item icons. Emissive overlays (`*_e.png`) exist where a family glows: Cinderthorn embers, Azurecap veins and cap, and the Azurecap shelf. Biome names and feature ids come from `Agartha_Biome_Matrix.md`, so the implementation list uses the `flora_<name>_trees` pattern the mod already follows.

Names are suggestions, as in the first guide. The textures are pre-coloured, so none of these needs a biome colour handler.

## The eight families

| Family | Look | Home biomes | Glow | Extras |
| --- | --- | --- | --- | --- |
| Frostpine | Blue-grey bark with frost flecks, teal needles tipped white | Frost Heath (sparse), Snowy Beach, Snowy Cliffs, Frostspire Ranges, Auroral Den | None | Snowy leaves variant, frostpine cone |
| Galewood | Spiral-grained tan bark, flat wind-swept olive foliage | Windward Steppe | None | Tumbleweed |
| Cinderthorn | Charred near-black bark with ember cracks, sparse rust leaves | Sunscorch Scrub, Canyon, Volcanic Cliffs, Ember Basin edges | Ember cracks, ember leaf specks | Cinderthorn thorns (glowing) |
| Cloudcedar | Red-brown fibrous bark with moss at the foot, drooping teal foliage | Cloudbreak Highlands | None | Mist moss (hanging) |
| Brinewood | Bleached salt-white bark with teal stains, teal leaves with coral fruit | Reefstrand, Sunlit Shallows, Tropics Beach | None | Coral fruit |
| Sinterwood | Banded mineral-crust bark in cream and teal, sage leaves | Hot Springs | None | Sinter crust block |
| Azurecap | Deep blue stem with cyan veins, spongy glowing cap | Azure Caverns | Stem veins, log top, cap | Azurecap shelf (wall fungus) |
| Hollowwood | Petrified grey-violet trunk with a hollow top, violet root curtains | Understory | None | Stalagwood (floor stalk) |

Cinderthorn and Azurecap are the two glowing families, so they need the emissive layer from the first guide's technical conventions. Hollowwood's log top is a dark hollow, which reads as a hollow trunk when placed upright.

## Texture inventory

Every family `F` ships these files (block textures unless noted). Replace `F` with the family name; the leaf slot is `F_leaves` except where noted.

| Files | Purpose |
| --- | --- |
| `F_log`, `F_log_top` | Log sides and ends |
| `stripped_F_log`, `stripped_F_log_top` | Stripped log |
| `F_planks` | Planks, also slabs, stairs, fences, gates, buttons, plates |
| `F_leaves` | Leaves. Azurecap uses `azurecap_cap`; Hollowwood uses `hollowwood_roots` |
| `F_sapling`, `potted_F_sapling` | Sapling and pot |
| `F_door_top`, `F_door_bottom`, `F_trapdoor` | Doors and trapdoor |
| `F_ladder`, `F_bookshelf` | Ladder, bookshelf side |
| `F_barrel_side`, `_top`, `_top_open`, `_bottom` | Barrel |
| `item/F_door`, `_sign`, `_hanging_sign`, `_boat`, `_chest_boat` | Item icons |
| `entity/chest/F.png`, `entity/signs/F.png` | Chest 64×64, sign 64×32 |

Emissive overlays: `cinderthorn_log_e`, `cinderthorn_leaves_e`, `cinderthorn_thorns_e`, `azurecap_log_e`, `azurecap_log_top_e`, `azurecap_cap_e`, `azurecap_shelf_e`.

Extras: `frostpine_leaves_snowy`, `frostpine_cone`, `galewood_tumbleweed`, `cinderthorn_thorns`, `cloudcedar_mist_moss`, `brinewood_coral_fruit`, `sinterwood_crust`, `azurecap_shelf`, `hollowwood_stalagwood`.

`wood_sets_new.json` lists the textures behind each family in the same format as `wood_sets.json`, so datagen can build block families from either file.

## Implementation list

Work per family, in this order. Feature ids follow the existing `flora_<name>_trees` pattern from the biome matrix; check the exact registry names against the 26.1.2 build.

1. **Copy textures.** Extract the pack over `assets/agartha/textures/`. Nothing overwrites existing files, because every name starts with a new family name.
2. **Register blocks.** For each family: log, stripped log, wood and stripped wood (reusing the log textures), planks with slab, stairs, fence, gate, button and pressure plate, leaves (or cap, or roots), sapling, potted sapling, door, trapdoor, sign, hanging sign, ladder, bookshelf, barrel and chest. Use `wood_sets_new.json` to drive datagen.
3. **Render types.** Cutout mipped for leaves, saplings, doors, trapdoors, ladders and the extras. Cinderthorn and Azurecap need an emissive layer for their `_e` files.
4. **Block light.** Starting values: Cinderthorn log 5, Cinderthorn leaves 3, Cinderthorn thorns 4, Azurecap cap 10, Azurecap log 6, Azurecap shelf 7. Tune in play.
5. **Tree features.** Add `flora_frostpine_trees`, `flora_galewood_trees`, `flora_cinderthorn_trees`, `flora_cloudcedar_trees`, `flora_brinewood_trees`, `flora_sinterwood_trees`, `flora_azurecap_trees` and `flora_hollowwood_trees`. Shapes: Frostpine and Cloudcedar are conifers (Cloudcedar taller), Galewood leans one way with a flat canopy, Cinderthorn is a short crooked trunk with a sparse crown, Brinewood is a leaning shore tree, Sinterwood is a squat trunk on mineral crust, Azurecap is a giant mushroom (stem plus cap), Hollowwood is a thick trunk with root curtains hanging from its top.
6. **Biome wiring.** Add each feature to the biome JSON files listed in the next section, at low counts so the vanilla and existing trees stay dominant.
7. **Tags.** Logs, leaves, saplings, planks, wooden doors and trapdoors, signs and the usual flammable and fuel tags. Add Azurecap cap and roots to the mushroom-block tags if you want them harvestable.
8. **Boats.** Boat and chest boat icons exist, but the design document names the Spirit Skiff as the vessel, so register boats only if you want them.
9. **Lang and datagen.** Names and loot tables are generated; add a sapling drop and a stick drop to each leaves table.
10. **Test.** Fresh-seed fly-through of each home biome, a night pass for the two glowing families, and a Sodium and Iris check on the emissive layers.

## Biome by biome

Biome names come from `Agartha_Biome_Matrix.md`. Sea level there is Y=105, which matters for Brinewood on the shore.

| Biome | Feature | Density | Notes |
| --- | --- | --- | --- |
| Frost Heath | `flora_frostpine_trees` | Sparse, 1 in 3 chunks | Cold, dry, low relief; lone trees among taiga grass |
| Snowy Beach | `flora_frostpine_trees` | Rare | Alongside the existing grove trees; use the snowy leaves variant |
| Snowy Cliffs | `flora_frostpine_trees` | Clumps on ledges | Snowy leaves variant |
| Frostspire Ranges | `flora_frostpine_trees` | Small stands | Keep clear of ice spikes |
| Auroral Den | `flora_frostpine_trees` | Moderate | Replaces some vanilla spruce |
| Windward Steppe | `flora_galewood_trees` | Scattered | Tumbleweed beside them; lean all trees the same direction |
| Sunscorch Scrub | `flora_cinderthorn_trees` | Sparse | Dead bush and dry grass beneath |
| Canyon | `flora_cinderthorn_trees` | Clumps on ledges | Pairs with obsidian veins |
| Volcanic Cliffs | `flora_cinderthorn_trees` | Rare | Thorns at the base |
| Ember Basin | `flora_cinderthorn_trees` | Edges only | Keep the basin floor bare |
| Cloudbreak Highlands | `flora_cloudcedar_trees` | Dense stands | Mist moss hangs from branches; grows beside large ferns |
| Reefstrand | `flora_brinewood_trees` | Moderate | Coral fruit; shore blossom beneath |
| Sunlit Shallows | `flora_brinewood_trees` | Rare, on islands | Shrine islands only |
| Tropics Beach | `flora_brinewood_trees` | Sparse | Between palm stands |
| Hot Springs | `flora_sinterwood_trees` | Moderate | Sinter crust under trunks; beside toadstool and spring moss |
| Azure Caverns | `flora_azurecap_trees` | Clusters | Cave floors only; the cap lights the cavern |
| Understory | `flora_hollowwood_trees` | Sparse | Stalagwood on the floor; fits the corruption theme |

Mistwood, Foggy Hills, Mystic Grove, the swamp and the jungle biomes are unchanged, since their trees come from the first guide.

## Checklist, open questions and more ideas

- [ ] Textures copied and loading in the resource pack
- [ ] Blocks and families registered from `wood_sets_new.json`
- [ ] Emissive layers working for Cinderthorn and Azurecap
- [ ] Eight `flora_*_trees` features written and wired to biomes
- [ ] Tags, loot tables and lang generated
- [ ] Fresh-seed and night test pass

**Open questions**

- Do you want laced (Vael or amber) variants of the new families? None are included yet; Azurecap and Hollowwood would suit Vael best.
- Should Azurecap be a tree or a huge mushroom? The texture works either way; I assumed a mushroom.
- Do the new biomes want their own ground cover (Frost Heath heath, Windward Steppe tussock)? The pack has none for them yet.

**Further ideas**

- Resin from Cinderthorn and Sinterwood as a crafting item
- Frostpine cones as a bone-meal alternative
- A Brinewood driftwood variant for beaches
- Hollowwood trunks as small cave shelters with loot

## Second batch: eight more families

Same file layout and same implementation steps as the first eight (logs, stripped logs, planks, leaves, sapling, potted sapling, full decorative set). Manifest: `wood_sets_new2.json`. Feature ids follow `flora_<name>_trees`.

| Family | Look | Home biomes | Glow | Extra |
| --- | --- | --- | --- | --- |
| Moonbirch | White banded bark, silver-blue leaves | Foggy Hills, Mistwood | None | Catkin |
| Crimsonmaple | Brown bark, red to amber leaves | Woodland Edge, Lush Forest | None | Fallen leaf |
| Goldenash | Tan bark, golden needle-like leaves | Windward Steppe edge, Woodland Edge | None | Seedpod |
| Cragpine | Stone-grey cracked bark, dark green needles | Cliffs, Stony Shore, Snowy Cliffs | None | Boulder moss |
| Bloomwillow | Olive bark, drooping green leaves with pink blossoms | Lush Forest, Sadistic Swamp Hills | None | Blossom vine |
| Glassroot | Near-black glassy bark, sparse violet-flecked crown | Volcanic Beach, Volcano slopes | Crown flecks, shard | Glassroot shard |
| Dreamcap | Magenta stem with glowing veins, pink spongy cap | Dreaming Deep | Veins, log top, cap, shelf | Dreamcap shelf |
| Bonewood | Pale knotted bark, grey sparse leaves | Ominous Woods, Canyon | None | Bone ribs |

**Notes**

- Moonbirch, Crimsonmaple and Goldenash are the first autumn-and-forest trees; they suit mixed stands next to Spiritwood, at low density.
- Dreamcap is the Dreaming Deep counterpart of Azurecap, so reuse the same mushroom tree feature with a different block set. Apply the emissive layer to `dreamcap_log_e`, `dreamcap_log_top_e`, `dreamcap_cap_e` and `dreamcap_shelf_e`.
- Glassroot also has `glassroot_leaves_e` and `glassroot_shard_e`. Starting light: cap 10, log 6, shard 5.
- Bonewood fits the Ominous Woods mood and should stay sparse so Duskwood remains the main tree there.\


## Second batch: implementation list

The steps in the first implementation list apply unchanged (copy textures, register blocks and wood sets from `wood_sets_new2.json`, render types, tags, loot, lang). This section adds what differs: tree shapes, features and biome wiring. Check feature and registry names against the 26.1.2 build.

**Tree shapes**

| Family | Feature id | Shape | Trunk | Foliage | Height |
| --- | --- | --- | --- | --- | --- |
| Moonbirch | `flora_moonbirch_trees` | Slim birch with a few short side limbs | 1 wide, straight | Rounded blob crown, thin at the top | 7 to 11 |
| Crimsonmaple | `flora_crimsonmaple_trees` | Broad spreading maple | 1 wide with forked upper trunk | Wide dome, 2 layers wider than tall | 8 to 12 |
| Goldenash | `flora_goldenash_trees` | Tall oval ash | 1 wide, slight lean | Narrow oval crown, denser at the top | 10 to 15 |
| Cragpine | `flora_cragpine_trees` | Wind-bent conifer on rock | 1 wide, curved toward the cliff edge | Layered tiers, flat and one-sided | 6 to 10 |
| Bloomwillow | `flora_bloomwillow_trees` | Weeping willow | 2 wide at the base, leaning | Dome with leaf curtains hanging 3 to 5 blocks, blossoms scattered | 7 to 10 |
| Glassroot | `flora_glassroot_trees` | Gnarled, glassy snag | 1 to 2 wide, twisted | Sparse tufts at branch tips only | 5 to 8 |
| Dreamcap | `flora_dreamcap_trees` | Giant mushroom | 2 wide stem | Flat wide cap 6 to 9 across, shelf fungi on the stem | 8 to 14 |
| Bonewood | `flora_bonewood_trees` | Dead, rib-like snag | 1 wide, bare lower half | A few grey leaf clumps near the top | 5 to 9 |

**Biome wiring**

| Biome | Features | Density | Notes |
| --- | --- | --- | --- |
| Foggy Hills | Moonbirch | Moderate | Pair with Pale trees; keep the crown sparse in fog |
| Mistwood | Moonbirch | Low | Mixed stands with Pale trees |
| Woodland Edge | Crimsonmaple, Goldenash | Low each | Mixed stands; add fallen leaf and seedpod ground cover |
| Lush Forest | Crimsonmaple, Bloomwillow | Low | Bloomwillow near water |
| Windward Steppe | Goldenash | Scattered | Along the edge toward Woodland Edge |
| Cliffs | Cragpine | Ledges only | Lean toward the open edge |
| Stony Shore | Cragpine | Rare | Boulder moss at the base |
| Snowy Cliffs | Cragpine | Rare | Shares ledges with Frostpine |
| Sadistic Swamp Hills | Bloomwillow | Low | Keep Mire trees dominant |
| Volcanic Beach | Glassroot | Sparse | Shard beside trunks |
| Volcano | Glassroot | Lower slopes only | Keep the crater bare |
| Dreaming Deep | Dreamcap | Clusters | Cave floors; mirrors Azurecap in Azure Caverns |
| Ominous Woods | Bonewood | Sparse | Duskwood stays the main tree |
| Canyon | Bonewood | Rare | Ledges and dry washes |

**Build notes**

1. **Reuse shapes.** Dreamcap can share the Azurecap feature with a different block set. Moonbirch, Crimsonmaple and Goldenash can share one broadleaf feature with different trunk and crown parameters.
2. **Leaf curtains.** Bloomwillow's hanging leaves are a decoration pass after the crown, not part of the foliage placer.
3. **Leaning trunks.** Cragpine and Bloomwillow need a trunk placer that leans; write one lean placer and reuse it for Brinewood and Galewood from the first batch.
4. **Glow and light.** Dreamcap cap 10, log 6, shelf 7; Glassroot crown and shard 5. Both need the emissive layer.
5. **Sparse crowns.** Glassroot and Bonewood have a high leaf hole fraction, so keep the leaf distance and decay settings loose or the crowns will vanish.
6. **Test.** Fly through each home biome on a fresh seed and check Dreamcap and Glassroot at night.
