# Faction Shrines

The structures around the four faction shrines: the shipped **Vael Wayshrine site** (Keepers) as the reference, and the three planned sites for phase 6: the **Hollowed shrine ruin** (Hollow Altar), the **Wayfarer camp** (Waystone) and the **Seeker camp** (Star Lens).

This page is about how the sites look and are built. How each shrine is woken, what it teaches and where it generates are in [Shrines](../magic/Shrines.md); the ritual rules are in [Rituals](../magic/Rituals.md).

Status: the Wayshrine site is **Shipped** (`alpha-0.2.2-dev`). The other three are **Planned** for phase 6.

## Contents

1. [Shared design language](#shared-design-language)
2. [Vael Wayshrine site (Keepers)](#vael-wayshrine-site-keepers)
3. [Hollowed shrine ruin (Hollow Altar)](#hollowed-shrine-ruin-hollow-altar)
4. [Wayfarer camp (Waystone)](#wayfarer-camp-waystone)
5. [Seeker camp (Star Lens)](#seeker-camp-star-lens)
6. [New blocks](#new-blocks)
7. [Building and checking](#building-and-checking)

## Shared design language

All four factions came out of the same Vael culture, so the sites share a grammar and differ in material and mood.

| Rule | What it means in a build |
| --- | --- |
| **The shrine is the centre** | Every site is built around one shrine block on a raised base (dais, mound, plinth or pillar). Nothing taller than the shrine stands within 3 blocks, except the Star Lens pillar, which is the shrine |
| **The site teaches its ritual** | Part of the ritual circle is already set out within 3 blocks: candles, lanterns, roots or crystal. The offering can be found rarely in the site's cache (shipped Wayshrine-site rule) |
| **Four points around the shrine** | Circle pieces stand at the four diagonals or the four sides, 2 blocks from the shrine, so a player sees the pattern at a glance |
| **One cache, faction-made** | One container in the faction's material (spiritwood barrel, bone-filled pot, pack-saddle chest, writing desk), at the edge of the site, never on the base |
| **Dormant reads as asleep, not broken** | Dormant sites are intact but dark: unlit candles, empty niches, clouded glass. Ruin and moss come from age, not violence. The used-up forms (Exhausted, Sated, Fallen, Clouded) are the only broken states |
| **One colour of light per faction** | Keeper amber Vril light, Hollowed violet, Wayfarer pale blue, Seeker white-silver. A lit shrine is the brightest thing on its site and the only block in its light colour |
| **Small footprint** | Sites fit in 9 × 9 to 13 × 13 and stay under 8 blocks tall (the Star Lens pillar excepted), so they generate cheaply and sit on uneven ground with `beard_thin` |
| **Readable at 32 blocks** | One silhouette per faction: Keeper dais and posts, Hollowed low mound and root ring, Wayfarer tall cairn, Seeker pillar and disc |

| | Wayshrine site | Hollowed shrine ruin | Wayfarer camp | Seeker camp |
| --- | --- | --- | --- | --- |
| Silhouette | Low dais, four posts | Sunken mound, ring of roots | Tall cairn, lantern posts, lean-to | Pillar with disc, tent |
| Mood | Kept, quiet, ceremonial | Hidden, hungry, inward | Practical, weathered, open to the road | Studious, exposed, looking up |
| Main material | Grey Agartha stone, carved Vael stone | Hollowed stone, deepslate, bone | Stacked cobble, spiritwood | Pale Vael stone, copper |
| Light | Amber (Vril crystal, candles) | Violet (the fed altar only) | Pale blue (spirit flame, soul lanterns) | White-silver (the lens beam) |
| Footprint | 9 × 9 × 6 | 11 × 11 × 5 (2 sunk) | 11 × 13 × 8 | 13 × 13 × 12 |

## Vael Wayshrine site (Keepers)

**Shipped.** The reference for the others. Template `vael_wayshrine_site` from `dev/generators/generate_phase5_structures.py`, structure type `agartha:vael_site`.

The Keepers tended the leylines in the Long Day; their shrines were swept and candled every evening. The sites are small, orderly and symmetrical, and they still look cared for under the moss.

### Design language

- Square, symmetrical, on axis with the shrine.
- A worn cobble ring around a carved dais, with weathered gaps at the corners and edges.
- Spiritwood posts carry the candles at bowl height.
- The charged Vril crystal behind the shrine is the only source of light while dormant.

### Layout (as shipped)

```
 9 × 9, y0 = floor, y1 = shrine, y2 = bowl and candles
   x→ 0 1 2 3 4 5 6 7 8
 z0    s c c c s c c c s      s  weathered Agartha stone
 z1    c c c c c c c B c      c  Agartha cobble (grey)
 z2    c c P v v v P c c      v  carved Vael stone (dais)
 z3    c c v v v v v c c      P  spiritwood post, unlit candle on top
 z4    s c v v W v v c s      W  dormant Wayshrine, Offering Bowl on top
 z5    c c v v v v v c c      V  charged Vril crystal
 z6    c c P v V v P c c      B  spiritwood barrel (cache)
 z7    c c c c c c c c c
 z8    s c c c c c c c s
```

### Palette

| Role | Materials | Use |
| --- | --- | --- |
| Foundation | Agartha cobble (grey), Agartha stone (grey) | The ring; stone blocks as weathered gaps |
| Dais | Carved Vael stone | The 5 × 5 dais under the shrine |
| Shrine | Wayshrine, Offering Bowl | Centre; the bowl sits on the shrine |
| Posts | Spiritwood fence | Four candle posts at the dais corners |
| Light | Candles (unlit), Vril crystal (charge 4) | The Kindling circle |
| Cache | Spiritwood barrel | North-east, outside the dais |
| Variants (planned) | Mossy and cracked Vael stone, Agartha cobble (blue-grey) | Age and biome tint: blue-grey in the Mistwood and Foggy Hills, mossy in wet biomes |

**Palette balance:** about 60% grey cobble and stone, 30% carved Vael stone, 10% spiritwood, light and shrine.

**Color direction:** cool neutral grey stone, warm brown spiritwood, amber Vril light. The lit Wayshrine is the warmest thing on the site.

**Exhausted Wayshrine:** the shipped `exhausted_wayshrine` block in place of the shrine. Planned dressing: the candles knocked over, the crystal drained, cracked Vael stone in the dais.

## Hollowed shrine ruin (Hollow Altar)

**Planned.** In the Hollow biomes (Understory, Ominous Woods, Sadistic Swamp, Sadistic Swamp Hills), and one guaranteed deep in each Hollowed Warren ([placement](../magic/Shrines.md#worldgen)).

The Hollowed did not build shrines: they took one. Each altar is a Keeper shrine that was fed on until it hollowed out, then grown over with dead Vael root and heaped with bone. Where Keeper sites stand up into the light, these sink into the ground and turn inward. They should feel like a burrow around something that is still hungry.

### Design language

- **Sunk, not raised.** The altar sits in a shallow bowl dug 2 blocks into the ground, reached by a rough ramp. From a distance only the ring of roots and a bone heap show above the ground.
- **A Keeper site underneath.** Fragments of carved Vael stone and a cracked dais show through the floor, the same 5 × 5 as a Wayshrine site, so attentive players see what it used to be.
- **Asymmetric.** The ring of roots is broken on one side, the bone pile leans to one corner, the ramp comes in off axis. The Keeper square has been eaten into.
- **No light while dormant.** Not even a crystal: the altar's circle needs *unlit* candles, and the site has none of the amber that marks a Keeper site. Glow fungi at the rim are the only light, dim and green.
- **Violet only when fed.** The fed altar's violet flame is the one coloured light; the roots nearest it get `corruption_touched` stains.

### Layout

```
 11 × 11, floor sunk 2 blocks; y0 = floor, y1 = altar and circle
   x→ 0 1 2 3 4 5 6 7 8 9 10
 z0    . . r R r r r R r . .      .  ground (biome surface)
 z1    . r h h h h h h h r .      r  rooted dirt / mud rim
 z2    r h d d d d d h h h r      R  Dead Vael Roots (rim, decorative)
 z3    R h d k v v d D h b r      h  hollowed stone wall (2 high)
 z4    r h d v v v v d h b r      d  deepslate tiles / mud floor
 z5    r h d k v A v k h h ~      v  cracked carved Vael stone (old dais)
 z6    r h d v v v v d h h ~      A  dormant Hollow Altar
 z7    R h d D v v k d h h ~      k  unlit candle on the floor
 z8    r h h d d d d d h B r      D  Dead Vael Roots (circle, 2 within 3)
 z9    . r h h h h h h h r .      b  bone block pile (2 high)
 z10   . . r r R r r r r . .      B  cache: decorated pot of bone (or barrel)
                                  ~  ramp down (east side)
```

Four unlit candles stand on the old dais within 3 blocks of the altar, two of them off the pattern; two Dead Vael Roots grow inside the circle. The cache by the bone pile holds 1–2 Hollowbone Shards, the offering.

### Palette

| Role | Suggested materials | Use |
| --- | --- | --- |
| Primary structure | Hollowed stone, deepslate, cobbled deepslate | The sunken walls and the bowl's sides; hollowed stone is the dominant face |
| Old Keeper dais | Cracked carved Vael stone, cracked Vael stone, Agartha stone (blue-grey) | The 5 × 5 under the altar, broken and partly covered by mud |
| Floor | Deepslate tiles, mud, packed mud, rooted dirt | Floor of the bowl; mud and rooted dirt toward the walls |
| Bone | Bone blocks, Hollowbone (see [new blocks](#new-blocks)) | The leaning pile, ribs set into the wall, the altar's base |
| Roots and growth | Dead Vael Roots, hanging roots, pale log (fallen, rotting), ash flower | The rim ring and the ritual roots; a fallen pale log across the ramp |
| Shrine | Hollow Altar (new), Offering Bowl | Centre of the old dais |
| Circle | Candles (unlit, black or grey) | Four on the floor, none lit |
| Corruption marks | Corruption-touched blocks, sculk veins (sparingly) | Around the altar only; spread a little further when it is fed |
| Light | Glow fungi | Two or three clumps on the rim, the only light while dormant |
| Cache | Decorated pot with a bone pattern, or a dark-oak barrel | Corner opposite the ramp |

**Palette balance:** about 45% hollowed stone and deepslate, 20% mud and rooted dirt, 15% old Vael stone, 10% bone, 10% roots, candles and growth. Keep the bone in one pile and a few ribs: a site covered in bone reads as a dungeon, not a shrine.

**Color direction:** near-black blue-greys, wet brown mud, dead-white bone and grey root, with one violet light. No warm colours anywhere: no amber, no spiritwood, no lit candles. The faint green of glow fungi is the only other hue.

**Sated Altar:** the altar block turns to grey ash-crusted bone, the dead roots in the circle crumble to rooted dirt, and the bone pile collapses to half height.

## Wayfarer camp (Waystone)

**Planned.** On leylines halfway between two nodes, beside every Abandoned Vael Outpost, and at mountain passes and sea headlands ([placement](../magic/Shrines.md#worldgen)).

The Wayfarers carried messages and goods between the Vael cities. A Waystone is a cairn they raised where a road needed one: a place to light a lantern, rest a night and leave a mark that you passed. Each traveller added a stone, so the cairns are tall and uneven. The camp around it is practical and temporary-looking, built from what could be carried or found, and kept up by whoever came by last.

### Design language

- **Vertical.** The cairn is the tallest thing on the site (5–6 blocks) and stands to one side of the path, not in the middle, so the road runs past it.
- **Stacked, not carved.** Uneven courses of cobble and stone, each course a little offset, with stone slabs and walls to break the outline. Only the lantern niche near the top is cut cleanly.
- **Lantern posts, not a circle on a dais.** Four posts hang soul lanterns at head height around the cairn's foot. They burn even on a dormant site (the Waymarking needs them lit, and vanilla lanterns can't be unlit): the dark niche at the top of the cairn is what shows the Waystone is asleep.
- **Lived-in.** A spiritwood lean-to, a cold campfire ring, a hitching rail and a worn path through the site. It should look like someone left this morning.
- **Faces the road.** The lean-to's open side and the cairn's niche face the direction of travel (along the leyline, or down the pass).

### Layout

```
 11 × 13; cairn 5–6 tall at C; y0 = ground
   x→ 0 1 2 3 4 5 6 7 8 9 10
 z0    . . . . p p p . . . .      .  ground
 z1    . . . . p p p . . . .      p  path (coarse dirt, gravel, dirt path)
 z2    . . L . p p p . L . .      L  lantern post (spiritwood fence + chain + lantern)
 z3    . . . s s C s s . . .      C  Waystone (cairn, niche facing the path)
 z4    . . . s s s s s . . .      s  cobble footing around the cairn
 z5    . . L . p p p . L . .      F  campfire ring (unlit campfire in cobble)
 z6    . . . . p p p . . . .      T  lean-to (spiritwood frame, wool or hide roof)
 z7    . T T T p p p . . h .      h  hitching rail (spiritwood fence)
 z8    . T T T p p p . . h .      K  cache: spiritwood chest with a pack saddle
 z9    . T K T p F p . . . .
 z10   . . . . p p p . . . .
 z11   . . . . p p p . . . .
 z12   . . . . p p p . . . .
```

Four lantern posts stand 2 blocks from the cairn. The cache holds Feathers (the offering), food and a map fragment. A short line of stepping stones or a waymark post leads 8–12 blocks further along the road in each direction, so the camp points somewhere.

### Palette

| Role | Suggested materials | Use |
| --- | --- | --- |
| Cairn | Agartha cobble (grey and blue-grey), Agartha stone, cobblestone walls and slabs, mossy cobble | Stacked courses; walls and slabs on the outer edge to break the outline |
| Cairn niche | Carved Vael stone, Sun Inlay (one block, the capstone) | The only cut stone: the lantern niche and its lintel. The Sun Inlay capstone marks it as a Wayfarer stone from a distance |
| Shrine | Waystone (new): the niche block | Near the top, facing the path |
| Lantern posts | Spiritwood fence, chains, lanterns and soul lanterns | Four posts; soul lanterns preferred, so the lit circle matches the spirit flame |
| Lean-to and rail | Spiritwood log, stripped spiritwood log, spiritwood planks and fences | Frame, floor and rail |
| Cloth | Brown and light-blue wool or carpet, a Spirit Hide rug (see [new blocks](#new-blocks)) | The lean-to roof and bedroll |
| Path | Dirt path, coarse dirt, gravel | The worn road through the site |
| Camp | Campfire (unlit), hay bale, barrel, a placed map in an item frame | Cold fire, fodder at the rail, cache and route map |
| Cache | Spiritwood chest | Under the lean-to |
| Biome tint | Snow layers and packed ice (passes), sand and sea-worn stone (headlands), pale moss (leylines) | Ground dressing only; the cairn stays the same |

**Palette balance:** about 40% stacked cobble and stone, 25% path and ground, 20% spiritwood, 10% cloth and camp props, 5% lanterns and the niche. The cairn should look heavier and greyer than anything else on the site.

**Color direction:** cool grey and blue-grey stone, warm brown spiritwood and hide, faded blue cloth, with pale blue spirit flame as the light. Warmer and more lived-in than the other sites, but with no amber: the Wayfarers' light is soul blue.

**Fallen Waystone:** the cairn toppled into a heap of cobble and slabs 2 high, the niche block lying on its side and cold, the lantern posts bare.

## Seeker camp (Star Lens)

**Planned.** Beside the Wayshrine at one leyline node in four, on peaks above Y=220, in floating libraries, and in the Atlantis observatory ([placement](../magic/Shrines.md#worldgen)).

The Seekers read the Black Sun and the leylines the way others read books. A Star Lens is an instrument as much as a shrine: a Moonglass disc in a bronze armillary on a pillar of pale Vael stone, set where the sky is open. Seeker camps are temporary observation posts, a tent and a desk under a big sky, with the lens the only permanent thing. Where a camp stands beside a Keeper Wayshrine, the two sites sit together but do not share materials.

### Design language

- **The tallest, thinnest silhouette.** A 1 × 1 or plus-shaped pillar 6–8 blocks tall, crowned by the armillary and the lens. Everything else on the site is low (tent, desk, circle) so the pillar reads against the sky.
- **Instrument, not temple.** Precise geometry: polished stone, clean copper lines, right angles. Where Keeper sites are carved and Wayfarer cairns stacked, Seeker work is cut and measured.
- **Open to the sky.** The site needs sky light 15 over the lens; nothing overhangs, no trees within 4 blocks of the pillar. The camp is built to look up.
- **The circle on a sun-dial.** The four candles, crystal and amethyst cluster stand on a ring of polished stone around the pillar's foot, inlaid like a sundial, with a Sun Inlay at the point the lens should face (a second, quieter hint beside the dialog's).
- **Copper ages.** The armillary and fittings are copper, oxidised in most camps (weathered or oxidised), bright only on a camp someone has just aligned (planned: a fresh Alignment waxes the frame).

### Layout

```
 13 × 13; pillar at the centre, lens on top (y8–9); y0 = ground
   x→ 0 1 2 3 4 5 6 7 8 9 10 11 12
 z0    . . . . . . . . . . . . .      .  ground
 z1    . . . . . . . . . . . . .      o  polished Vael stone ring (sundial)
 z2    . . . . o o o o o . . . .      u  Sun Inlay (the right direction)
 z3    . . . o o k o k o o . . .      k  candle (unlit), on the ring
 z4    . . o o o o o o o o o . .      P  Vael stone pillar, armillary and Star Lens on top
 z5    . . o k o o P o o a o . .      V  Vril crystal (charged)
 z6    . . u o o o o o o o o . .      a  amethyst cluster
 z7    . . o k o o V o o k o . .      E  tent (white or light-grey wool, spiritwood poles)
 z8    . . . o o o o o o o . . .      D  writing desk (lectern + barrel or a desk block)
 z9    . . . . o o o o o . . . .      K  cache: barrel with Moonglass dust and candles
 z10   . . . . . . . . . E E E .
 z11   . . . . . . . D . E E E .
 z12   . . . . . . . K . E E E .
```

The Sun Inlay sits in the ring on the side the lens should face. The desk holds a lectern with a journal page (a written book: a Seeker's notes on the Sun's position). The cache holds Moonglass dust, candles and often a Glyph Fragment.

### Palette

| Role | Suggested materials | Use |
| --- | --- | --- |
| Pillar | Vael stone, carved Vael stone, Vael bricks (see [new blocks](#new-blocks)) | Shaft and base; carved bands every 2–3 blocks |
| Sundial ring | Polished Vael stone (new), smooth stone, Sun Inlay | The ring around the pillar's foot; the Inlay marks the lens direction |
| Armillary | Copper (weathered and oxidised), cut copper, copper bars or chains, lightning rod | The frame holding the lens; lightning rods as the ring spokes |
| Lens | Star Lens (new): a Moonglass disc block | Top of the pillar |
| Circle | Candles (white), Vril crystal, amethyst cluster | Set into the ring |
| Glass | Moonglass (new), tinted glass, light-blue stained glass panes | The lens, a small skylight panel on the desk, the Clouded Lens's milky state |
| Tent | White and light-grey wool, carpets, spiritwood poles | Low A-frame on the side opposite the Sun Inlay |
| Study | Lectern, bookshelf (one, half-empty), spiritwood barrel, candles on the desk | The writing desk and the cache |
| Ground | Gravel, smooth stone slabs, short grass or snow (peaks) | Around the ring; trampled path to the tent |

**Palette balance:** about 45% pale Vael stone (pillar and ring), 20% ground, 15% copper, 10% cloth, 10% glass, candles and crystal. Copper should read as fine linework, never as large planes.

**Color direction:** pale warm-ivory stone, oxidised teal copper, white cloth, violet amethyst, with a white-silver beam when aligned. The coolest, cleanest site of the four, and the only one with a strong vertical light.

**Clouded Lens:** the lens block cracked and milky, the beam gone, the copper fully oxidised and one ring spoke fallen. The tent collapses to carpets on the ground.

## New blocks

The three planned sites need these blocks that don't exist yet. Everything else in the palettes is shipped (Agartha stone and cobble, carved and cracked Vael stone, hollowed stone, corruption-touched, Dead Vael Roots, pale log, ash flower, glow fungi, Sun Inlay, spiritwood, Vril crystal, Offering Bowl) or vanilla.

| Block | Site | Notes |
| --- | --- | --- |
| Hollow Altar, Sated Altar | Hollowed shrine ruin | Shrine blocks with dormant and fed states, like `wayshrine` / `exhausted_wayshrine` |
| Waystone, Fallen Waystone | Wayfarer camp | The niche block; the cairn itself is ordinary stone |
| Star Lens, Clouded Lens | Seeker camp | Shrine blocks with a `facing` state for the four lens directions and an `aligned` state |
| Hollowbone block | Hollowed shrine ruin | Optional: a dark bone block crafted from Hollowbone Shards; bone blocks work until then |
| Polished Vael stone, Vael bricks | Seeker camp (also the Castle in the Sky) | Optional: carved and plain Vael stone work until then |
| Moonglass | Seeker camp | Needed by phase 6 anyway (offering, Moonglass Staff); a glass block variant for the lens and panes |
| Spirit Hide rug | Wayfarer camp | Optional dressing; brown carpet works until then |

## Building and checking

- Templates come from the structure generator, as for the Wayshrine site and the outpost: add `hollow_shrine_ruin()`, `wayfarer_camp()` and `seeker_camp()` to `dev/generators/generate_phase5_structures.py` (or a phase 6 generator), each with its cache loot table.
- Each site is an `agartha:vael_site` structure with its own biome tag, spacing and leyline rule ([placement](../magic/Shrines.md#worldgen)). The Seeker camp at a node places beside the existing Wayshrine ring, never on it.
- Living shrines: the spirit deer and Line-sense lead only to shrines that aren't used up, so each used-up block needs to be recognisable to the search (see [Implementation Plan](../magic/Implementation%20Plan.md#leading-to-living-shrines)).
- Check each site with `tools/validate_seed.py --structures` and in a fresh world: it reads at 32 blocks, the circle works without moving anything, the offering is in the cache, and the dormant and used-up states look right. Benchmark after adding each one.
