# Changelog

This repository uses audience-specific changelogs:

- [CHANGELOG_p.md](CHANGELOG_p.md): private history, including every private, development, snapshot and release entry.
- [CHANGELOG_d.md](CHANGELOG_d.md): public GitHub development history, including `d`, `s`, `prs` and stable `r` entries that have source visible on GitHub.
- [CHANGELOG_r.md](CHANGELOG_r.md): public release history for Modrinth/CurseForge, including stable releases (`r`) and public pre-release snapshots (`prs`).


Versions use `major.minor.patch.build-stage-channel`. The stage is `alpha`, `beta` or `full`, and the major number follows it: 1 for Alpha, 2 for Beta, 3 for the first full release, then one more for each later major release. A higher number always means a newer version, whatever the stage or channel. The channel says where a build goes:

- `p`: private build, never published.
- `d`: development build, GitHub only.
- `prs`: pre-release snapshot on GitHub, Modrinth and CurseForge, published before the first stable release of a major or minor version.
- `r`: stable release on GitHub, Modrinth and CurseForge.
- `s`: general snapshot that freezes one development state.

Examples: `1.1.0.0-alpha-d`, `1.1.0.0-alpha-prs`, `2.0.0.1-beta-d`, `3.0.0.0-full-r`.

The fourth number counts builds. Public builds may skip build numbers that stayed private, and snapshots name the source commit they were built from in their release notes or jar metadata. Jar names include the Minecraft version, for example `agartha-26.1.2-1.1.0.0-alpha-d.jar`.

## [3.2.1.0-full-prs] - 2027-01-02

Agartha’s own sound effects and biome sounds are back, now made from real recordings.

### Added

- Creatures, bosses, spells, shrines, puzzles, dream trials, climbing, tools and the journal have their own sounds again, 936 in all. You also hear the biome around you: wind, leaves, surf or crickets in the background, and now and then a bird, an owl, cracking ice or creaking roots.
- The ten small animals from 3.2.0.0 can be heard for the first time.
- **Resonance**, an enchantment for focuses with three levels: spells cast with the focus are 10, 15 or 20% stronger. You only find it as a book in Agartha’s richer chests or in the Wandering Mystic’s shop.
- The Verdant Canopy sounds like a jungle. Leaves rustle over distant birds by day and over crickets and frogs by night, and now and then a toucan, a macaw, a howler monkey or a gibbon calls through the trees.
- Galewood tumbleweeds roll away with the wind. They bounce, hop over steps and float, and after half a minute or so they come to rest somewhere else. Rain and thunder drive them faster. Hit one and it drops itself; one that you place stays put.
- **Copy saved spells to another focus:** on the Inscribe tab of a kindled Wayshrine you can copy the saved spells of the focus you hold to another kind of focus. The menu shows how many of them fit each focus, and which slots will be replaced before you confirm.
- **Send your Sky Whale away:** hold the golden whistle and press the Agartha action key (V) once everyone is off it. The deck and everything on it stay saved until you call it back.
- The Hollowed Warren has three new kinds of room: forges and crypts with Hollowed spawners, and refectories with another. Only newly generated Warrens.

### Changed

- The sounds are new: they used to be computed and are now cut and mixed from real recordings. The Sky Whale sings with the voice of humpback whales, the Tyrannosaurus roars like a grizzly bear, big cats and an alligator at once, and the geysers are Yellowstone’s. The [credits](Credits.md) name everyone who recorded them.
- Eruptions sound like a volcano instead of a thunderstorm: a blast you feel, gas roaring out of the crater, further blasts and a hail of stones, made from recordings of Mount Yasur in Vanuatu. The lightning in the ash no longer adds Minecraft’s thunder.
- The bookcase that hides a passage in the High Archive opens with the sound of a stone door instead of pistons.
- Agartha now needs **Agartha Assets 1.1.0**, which also holds the sound effects and grows to about 149 MB. Agartha itself stays at 31 MB. Servers still don’t need Agartha Assets.
- Atlantis is darker: about 2,700 lights instead of 14,000, since Tidebreath already lets you see there. The dry rooms, the three locks, the Pantheon and the lighthouses stay lit. Only newly generated cities change.
- The crystal puzzle in Atlantis gives you 4 seconds for each pattern instead of 5.
- The lever that changes the backdrop of the theatre in Atlantis is on the front of the stage wall. In cities that already exist it stays behind the wall and keeps working.
- Each tier of the Hollow Path after the first makes your Hollow spells corrupt you 10% less, up to 40% less at tier 5.
- Sleeping through the night removes 5% corruption.
- Sunken Sanctuaries are about half as common, in newly generated land.
- Blastpods are 3D at every stage of growth, and their ripe pods glow through the cracks. The client setting “3D Plants” switches them too.
- Dinosaurs and marine reptiles are 15% larger. Their strength and speed stay the same.
- Vanilla animals and other neutral or friendly creatures in Agartha are 1.2 to 1.4 times their usual size, down from 1.4 to 1.6. Those already in your world shrink too.
- The fog in the dreaming biomes is much denser. In the Dreaming Expanse you see about 30 blocks instead of 90, in the Dreaming Deep about 30 instead of 50, and over the Dreaming Ocean about 50 instead of 140 or more.
- Arrows and spells that do damage knock coconuts off their palms.
- Volcanic bombs give far less Vael: one raw Vael from one bomb in ten, instead of one to three from four in ten. Raw iron takes its place.
- **Hollow Omen:** it now lasts 60 minutes instead of 20, so there is more time to reach a settlement and start the raid.
- Minecraft’s own small plants are 3D too while you are in Agartha: grasses, ferns, bushes, flowers, mushrooms, sugar cane, seagrass and sweet berries. In other dimensions they look as always. The client setting “3D Plants” switches them too.
- 3D plants cost far less performance: about 40 blocks from you they change to simpler 3D models, and at twice that distance to pictures of themselves, which keep their size, shape and colours, so that you hardly see the change. The new client setting “3D Plant Distance” sets how far, from 16 to 256 blocks. At the default, test runs in the Verdant Canopy had 6 to 22% more FPS than with every plant in full detail.
- Plants that glow with “3D Plants” turned off glow as brightly in 3D, such as Azure Fronds, Crystal Sprouts and Ember Lilies. Fireflies glow in Firefly Bushes.
- Giant Ferns have a more natural, muted green instead of a bright bluish one.
- **Switched off for now:** 26 of Agartha’s older songs no longer play on land, at sea or in caves, and their switches are gone from the settings. Seven songs remain: A Skein of Silk, Houses Still Up, The Long Watch, The White Doe, Upward Snow, Wheat Overhead and White Lake. Boss themes and Minecraft’s pieces play as before.
- **Golden whistle:** it now takes you to your whale instead of calling the whale down to you. You land on the deck, or in the front seat without a harness. It has 64 durability and loses one point each time you board.
- The Sky Whale’s harness has a new look.
- **Sunwarden, Blade of Noon:** it can only be hurt while it charges a spear or a flare. It attacks every 1.6 seconds instead of 2, the spear lands after 0.5 seconds instead of 1.2, and the flare after 0.9 instead of 1.3, reaching 3.5 blocks instead of 4.
- **Sunwarden, Mirror Court:** it also attacks with spears and flares. Noon Glare comes every 5.6 seconds with 1.6 seconds of warning (7 and 2.5 before), and breaking the ward stuns it for 4 seconds instead of 7.
- **Sunwarden, Overcharge:** the floor burns in bursts of three to eight patterns, each with a warning that suits its shape, from 0.7 to 1.3 seconds.
- The Sunwarden has its own flames and sparks, and its name.
- **Hollow King, the Court:** standing guards no longer protect him for good. After every two waves he can be hurt for 6 seconds. His soul bolts give you 0.7 seconds of warning instead of 1.25.
- **Hollow King:** if you stay within 5 blocks of him for 2 seconds, he cleaves at you, except while he drinks Vril.
- **Hollow King, the Drain:** the dark outside the pools does 2.5 damage a second instead of 1, and 5 instead of 2 once your Vril is gone.
- **Hollow King, the Collapse:** it is much faster. He turns to follow the nearest player, his attacks come sooner with shorter warnings, and falling stone gives you 0.7 seconds instead of 1.5.
- The lanterns and glow fungi on the floor of the throne hall are gone, so bring your own light.
- The way through the Hollowed Warren is tighter, with shorter passages and fewer blind galleries, in newly generated land.
- The Guardian’s dream comes on 50% of eligible nights instead of 25%. An existing server config keeps its value.
- Dream openings are shorter: 4.5 seconds for the Test of Air, 6 for the Test of Fire and 2 for the others.
- Fog changes gradually when you pass from one biome into another.
- The setting for the curve of the land is now a slider.

### Fixed

- Shooting a ripe Blastpod makes it burst. Arrows used to fly through without setting it off.
- The Wandering Mystic’s patchwork cloak no longer flickers, nor do the clothes of other people in Agartha and of the Hollowed.
- Azurecap and Dreamcap Shelves no longer float beside the giant mushrooms: they grow out of the trunk as brackets. Shelves in existing worlds turn to their trunk within a few minutes of being near you.
- The Vril Rod, Moonglass Staff, Hollowbone Focus and Vril Gauntlet can now be enchanted. Until now only the Spiritwood Staff took Unbreaking and Mending.
- The ground around ruined portals matches its surroundings, such as snow or podzol, instead of always being grass. New portals only.
- A dream’s opening waits until your game has loaded the arena, so you no longer miss the start of it.
- The Sky Whale and its riders no longer vanish in third person, in dense fog or against Distant Horizons terrain, and the horizon stays steady while you ride.
- With the Hollow Path you can sleep in a whale’s deck bed by day.
- Cave lakes and crystal caverns no longer cut into the Hollowed Warren, in newly generated land.

## [3.2.0.0-full-prs] - 2026-12-30

Your corruption now spreads to the wildlife around you, and the Hollowed raid the settlements of the Vael. Six tropical fruits, ten small animals and dozens of plants bring the land to life, smaller structures are easier to find, and shrines match the climate they stand in. There is also a crop that explodes into gunpowder, a sealed archive in the Castle in the Sky, palms in many more shapes, and support for JEI and Jade. Agartha Assets stays at 1.0.1. [Full release notes](docs/releases/Release%20Notes%203.2.0.0-full-prs.md)

### Added

- Corrupted animals. From 50% corruption on, some of the animals that appear near you have glowing markings, move faster and attack on sight. Cleanse cures them.
- Hollow raids on Vael settlements. Kill a Hollow Captain or an elite corrupted animal to carry a Hollow Omen, then go near a settlement where someone lives: after 30 seconds the raiders come in three to five waves. A bar at the top shows the time to prepare, then the health of the wave. For the second half of a wave you can see the raiders through walls.
- During a raid the villagers run and hide in their houses, and the raiders hunt them. Anyone who is killed is gone, but after a win or a rebuild new people move in. If nobody is left, the raid is lost.
- The Vael golem. The villagers wake it from the ground before the first wave, and it fights beside you until the raid is over.
- Hollow Captains march with a patrol of two or three Hollowed, one of them an archer or a caster.
- The Blastpod, an exploding crop to farm for gunpowder. It grows wild in the Ember Basin, the Canyon and on Volcanoes (new chunks only), most of all along leylines, and on farmland anywhere. Shears take 2–3 gunpowder from a ripe plant, which stays and ripens again.
- Ripe Blastpods burst when someone walks into them without sneaking, when a projectile hits them, or on a redstone signal. A burst hurts whoever is near and sets off the ripe plants beside it, but breaks no blocks. It leaves 1–2 gunpowder for a hopper, so farms can run by themselves.
- JEI pages (optional): everything the Mill Grindstone makes, and every ritual with its offering, its circle, its place and its cost. Like the journal, JEI shows only the rites you have learned.
- Jade tooltips (optional): how many Kindlings a shrine has left, how full a Vril Crystal is, and when an animal can be harvested again and with which tool. Each can be turned off in Jade’s settings.
- Palms grow in eleven shapes instead of five. New are palms that lean towards a corner, curve one way and back, grow as a clump of two or three trunks, or stay low as dwarf palms. Tall royal palms with a double crown grow inland, and on the shore some palms run out low over the ground before they turn up. There are seven kinds of crown instead of three. New chunks only.
- Most palms on the shore lean towards the water.
- Palm saplings can grow into seven of the shapes instead of three.
- The whole inside of the Castle in the Sky is open. You can walk from the nave to every hall, maze, tower, cellar and rooftop greenhouse and back: down into the sphere under the castle, through the hollow hill under the terrace, and along the broken rings to the eighteen houses the chains hang from. New doors, winding stairs, ladders and footbridges lead there.
- Bare rooms in the castle are furnished, and the ways through it have light. The mazes, the lofts and the cellars stay dark and hold the better chests.
- All 532 chests and barrels in the castle have loot, from bread and paper in the houses to the hoard in the hall of the great tree’s roots. Castles in existing worlds open up when someone comes near: whatever players built or stored there stays as it is.
- The Sky Archive in the Castle in the Sky. On the lone pillar south of the terrace, three sighting markers turn by hand and a tablet says where each has to look. Set right, they open a round library under the terrace, with a ramp that joins the terrace to the garden below.
- In the archive, a fragment of the Sun-Song teaches each player one relic glyph. There is also a chart that leads to the nearest High Archive, books and supplies, and a stocked storehouse in the garden outside. Castles in existing worlds get the archive when someone comes near, unless something was built in its place.
- Six tropical fruits that grow wild in newly generated chunks. Mangoes hang under the leaves of their own trees, bananas grow in one great bunch, papayas cling to a slender trunk, pineapples sit on the ground, dragonfruit grows on cacti, and passionfruit hangs from vines under leaves. Pick a ripe one by hand: the plant stays and bears again. Each fruit is its own seed.
- Four dishes: Tropical Fruit Salad, Island Smoothie, Banana Bread and Grilled Pineapple. The salad and the smoothie are served in the new Coconut Bowl, which you keep. An eaten Coconut Half leaves one too.
- Ten small animals: Dawn Finches, Sunmote Hummingbirds, Fruit Toucans, Reef Gulls, Mire Herons, Pale Owls, Cinder Crows, Frost Penguins, Coconut Crabs and Glimmerwing butterflies. Their colours depend on the biome, 38 coats in all. Birds perch in the trees and take off together when you come too close; sneak, or hold their food. Owls fly and call at night, gulls circle, herons wade and penguins swim.
- 33 small plants, from steppe grass, bracken and frost tussocks to hibiscus, heliconias, ember lilies and pitcher plants. The 30 low ones also fit into flower pots.
- Small lakes in the Tropics, with sandy shores, lily pads and seagrass, among the hills as well (new chunks only).
- The client setting “3D Plants” under World & Sky. Turn it off to see Agartha’s small plants, passionfruit vines, pineapples, dragonfruit cacti and Deepwheat as flat pictures again. It takes effect at once and changes nothing for other players.

### Changed

- Palm leaves are bright green instead of teal. This includes the amber- and violet-laced leaves, the saplings and the potted saplings.
- Coconuts hang from palms as three round, solid coconuts on a green stalk. They used to be two flat pictures crossing each other. The clusters face different ways from tree to tree.
- New icons for the Coconut, Coconut Cluster, Coconut Half and Coconut Fish Stew.
- Mining Fatigue in the great structures now lies only around their sealed parts, where digging would get round a puzzle. The rest of the Castle in the Sky, the Heart of the Sun, the Icebound Pyramid, the Hollowed Warren and Atlantis is free of it, and so is the whole Frostspire Monastery. You dig and fight there at full speed. The Keeper Libraries, the Sun Temples, the Sunken Sanctuary and the High Archive keep it throughout.
- Mining Fatigue is lifted while you fight the Sunwarden, the Hollow King or the Black Sun’s Avatar, so your blows land at full speed. Until the fight is over, nobody in it can break the arena.
- The precious blocks these structures were built with, such as blocks of gold, diamond and netherite, and the shulker boxes, can’t be mined, blown up or moved in survival. The ones players place there can. Atlantis and the Hollowed Warren are not affected.
- In the top room of the High Archive’s big tower, the row of lamps comes on one by one at dusk and stays lit through the night. Until now the lamps went out at dusk. Only newly generated observatories change.
- Every land biome of Agartha has its own mix of grasses and flowers, and so have the three kinds of caves. The grass and flower patches from the Overworld, the same everywhere, are gone. Flowers grow in drifts of one kind that pass into the next. Only newly generated chunks change.
- Eighteen older plants, such as the Woodland Bell and the Shore Blossoms, have new pictures. Ten of them used to be the same stem with a different dot on top. Plants of beaches, snow and ash now also stand on sand, snow and ash.
- Lanternfruit is round, on the plant and in the inventory.
- Great Canopy Birds also eat the tropical fruits.
- Agartha’s small plants have depth, in the world and in flower pots: petals, cups, round mushroom caps and bending leaves instead of two crossed pictures. This covers the grasses, ferns, flowers, mushrooms, Dead Vael Roots, passionfruit vines and the litter under the trees; saplings and crops are unchanged.
- Smaller structures are easier to find: Wayshrine sites, Hollowed ruins, Wayfarer and Seeker camps, ruined portals, small and large Vael settlements, wrecked ships, sunken treasure, Volcano Ruins, Sunken Sanctuaries, Desert Pyramids, Icebound Pyramids and Penitent’s Rests stand closer together (new chunks only). The great structures keep their distances.
- Shrines are built from what their land offers: sandstone in dry country, packed ice and frostpine in the cold, blackstone by the volcanoes, moss and palm in the tropics, and darker stone in misty lands. The Hollowed ruins in the swamps and the standing stones at leyline nodes follow suit (new chunks only).
- Wayfarer and Seeker camps blend into their surroundings: they use the wood, leaves and stone of the biome and stand on its own ground, whether snow, podzol or grass (new chunks only).
- Wayfarer and Seeker camps no longer need flat ground: they also stand on slopes and in hilly biomes, with the ground around them graded to meet them (new chunks only).
- The ground around camps, shrines and other sites no longer has one-block holes with a flower at the bottom (new chunks only).
- Grass and flowers grow about a third thinner in every land biome (new chunks only).
- The cross-guard of the Sunblade’s icon is the same on both sides.
- The Verdant Canopy runs about 24% faster (813 to 1,007 fps on the test machine): giant ferns, split leaves, heliconias and healing herbs have fewer faces, and Agartha’s leaves are no longer drawn where other leaves or solid blocks enclose them.
- Fewer stutters while flying at a high render distance: about 15 instead of 22 per 45 seconds over new land, and 12 instead of 22 over existing land (render distance 32). Nearly all were garbage collection pauses. Chunks release their terrain caches once carved (about 270 MB less in use), light updates copy only the light that changed, empty sections are saved without a temporary copy, and the checks for the curved horizon and for structures near plants no longer create temporary objects.
- The seal of the observatory in Atlantis uses up the Threshold Fragment when it opens.
- Pineapple plants, dragonfruit cacti and Deepwheat are 3D at every stage of growth.
- Growing Deepwheat has some violet in its stalks and ears, like the harvested sheaf, in 3D and in 2D.
- Dying loses a boss fight. The fight ends at once when its last fighter falls, and the boss is whole again next time. In a group the others fight on, but the fallen can’t rejoin. This goes for every boss, including the Drowned Warden, the Crystal Colossus and quest bosses.
- Dying lowers your corruption by 25 points.
- The Unsung Gale lies on the rim long enough to be hit: at least 5 seconds, then until someone strikes it, 10 at most.
- The Unsung Gale is more dangerous in its first phase. It throws fans of wind blades across the ring, its gusts hurt unless you crouch or take shelter, and below 82% health it dives twice in a row.
- In the Gale’s second phase a marker counts only while it really points at the Gale, so set all three ahead of it. There is more lightning and it strikes faster, and fewer particles hide the Gale.
- Giant Ferns grow with bone meal.
- Elder Ilsa lives in every Keeper Sanctum, not only in the one nearest the arrival Maw. She also moves into sanctums that were already explored.
- Mist Moss hangs in long, ragged beards that taper to a point and join up where several hang below each other.

### Removed

- The lantern and its chain under the glass roof of the same room, for a clear view of the sky. Only newly generated observatories change.

### Fixed

- Giant Ferns no longer grow when you click them with an empty hand.
- Moonbirch Catkins and other hanging plants (Brinewood Coral Fruit, Bloomwillow Blossom Vine, Mist Moss) touch the leaves they hang from instead of hovering below them.
- With Distant Horizons, the Castle in the Sky, the Seeker Observatory and the floating Keeper Libraries no longer hang down to the ground in pillars when seen from far away.
- The Unsung Gale no longer hangs in the air after a lost fight. One that was left behind disappears when you come near. The same mistake could leave the Sunwarden or the Avatar’s echoes behind.
- Dinosaurs no longer appear on the Castle in the Sky, the floating Keeper Libraries or the Seeker Observatory.
- The largest floating islands of the Dreaming Expanse no longer have edges cut off at chunk borders, and no longer log “setBlock in a far chunk” errors. The very widest are slightly smaller. Only newly generated chunks change.
- The lamps in the domes of the Keeper Libraries hang from chains again instead of floating, on Minecraft 26.1.2. Only newly generated libraries change.
- The trunks of leaning, bent and forked palms are whole. Their pieces used to touch only at the edges. New palms only.
- The Vael Sword’s icon no longer has a hole between the blade and the guard, with or without enchantments.
- The Sunblade’s icon has a whole tip again.
- The Lanternfruit’s icon no longer has a gap between the fruit and its leaf.
- Great Canopy Birds spread their wings when they fly, and the legs of Cloud Spinners join at the knee. Both models were bent the wrong way.
- With climbing turned off, the stamina bar no longer stays on the screen, and the ice axe icons no longer appear next to ice.
- The wings of Glimmerwings no longer flicker, and the larger pair is in front. The flat feathers of the other small animals no longer flicker either.
- The Drowned Warden no longer appears on land. It rises only from water deep enough to cover it; at a wreck without such water it stays away, and the first encounter isn’t lost.
- The Halszkaraptor, Velociraptor, Great Canopy Bird, Moss-backed River Beast, Guardian of the Threshold and Spirit Skiff no longer flicker at their feathers, crests, moss, halo, mirror shards and fins.

## [3.1.1.0-full-prs] - 2026-12-29

Choose which music plays, hear far more of Minecraft’s own soundtrack in Agartha, and find your way around a clearer settings menu. Worlds and settings from 3.0 carry over, and Agartha Assets stays at 1.0.1. [Full release notes](docs/releases/Release%20Notes%203.1.1.0-full-prs.md)

### Added

- Agartha now plays 60 pieces from Minecraft’s own soundtrack instead of ten, by C418, Lena Raine, Kumi Tanioka, Aaron Cherof and Amos Roddy: 47 on land, 18 at sea and 24 in caves, with some shared. Minecraft 1.21.1 doesn’t have five of them yet. Their volume is matched to Agartha’s own music.
- *Vanilla Mix-In*, a slider in the client settings, sets how many of the pieces come from Minecraft, from 0% to 100%. It starts at 25%, about as many as before.
- *Agartha Music* and *Vanilla Music* turn all pieces of one kind on or off everywhere in Agartha.
- Every piece has a checkbox in the client settings, grouped by playlist: On Land, At Sea, In Caves and Boss Fights. Buttons above each playlist switch all of its Agartha or vanilla pieces at once. With everything off, no music plays there. While a boss theme is off, the area’s music plays instead.
- Changes to the music apply at once, and a piece you turn off stops playing. In singleplayer on Minecraft 1.21.1, that happens when you close the menu.
- `/agartha music current` names the piece that is playing, including Minecraft’s own music. Everyone can use it, with or without cheats.
- *Now Playing in Chat*, a switch on the Music page, names each new piece in your chat as soon as it starts, in every dimension. It’s off by default.

### Changed

- The client settings are sorted into World & Sky, Effects & Particles, Hints & Interface and Music. *Boss Music* is now under Music → Boss Fights. Your saved settings carry over.

### Fixed

- On Minecraft 1.21.1, music comes back after you turn the music volume down to 0 and up again. Until now it stayed silent, boss themes included, until you changed dimension or rejoined.

## [3.1.0.0-full-prs] - 2026-12-29

**Full Release Preview 2 · Music & Sound Update** brings music and sound to Agartha, moves the Unsung Gale’s arena and fixes a crash involving sleeping foxes on Minecraft 26.1.2. [Full release notes](docs/releases/Release%20Notes%203.1.0.0-full-prs.md)

### Added

- Agartha has 50 original tracks and ten from Minecraft’s first soundtrack. There are 33 tracks on land, 15 at sea and 14 in caves, with some shared across playlists. Each biome playlist plays through before repeating, even across restarts. Tracks finish across biome borders.
- Six bosses have 16 looping themes. Each boss has a melody that returns as the music changes with each phase. The Guardian of the Threshold fight stays silent. After a fight it stays quiet for two minutes before the area music returns. Turn off *Boss Music* in the client settings to keep the area music playing.
- Occasional sounds in all 58 biomes, from gentle swells on beaches to waves breaking against sea cliffs. Surf fades with height. Outdoor sounds quieten indoors and under water and give way to cave sounds underground.
- 825 custom effects and ambience clips cover creatures, boss attacks, dream trials, magic, puzzles, travel, tools, blocks and the journal. All 14 dinosaurs have distinct voices, and all 49 spell effects have distinct casting sounds.
- **Switched off for now:** Agartha's own sound effects and biome sounds are silent in this build and will return later. The music and Minecraft's own sounds play as usual.
- Minecraft's ambience now plays in Agartha. Caves and other dark places have the eerie cave sounds of the Overworld. Volcanic, shadowy and Dreaming biomes and the crystal caves sound like the Nether.
- Turn off *Show discoveries* in the client settings to hide the “New in your journal” message. The journal still records everything.
- Turn off *Vril Regeneration in other Dimensions* in the server settings to limit passive regeneration to Agartha. Items, spells, kills and Seeker exploration still restore Vril everywhere. Both settings default to on.
- Ash fog gathers around a rumbling volcano’s summit until the eruption blows it away. Volcanoes rumble, erupt and throw their bombs with Minecraft’s thunder, explosions and hissing lava.
- The Celestial Vault, the starry sky block of Atlantis, is in the creative menu. Every advancement has its own icon.
- The High Archive has an interior: a three-floor library inside the island, furnished houses and towers, a glass roof on the big tower, a copper pendulum with a lightning rod at its tip that swings on a thirty-block chain, and a winding stair down each of the four spires. Doors, stairs and bridges connect all of it, and one bookcase hides a passage that opens with the sound of pistons. Supply barrels hold more materials. Only observatories generated after the update have it.

### Changed

- Bosses have more health: Drowned Warden 120 → 240, Crystal Colossus 160 → 300, Sunwarden 600 → 800, Unsung Gale 640 → 850, Hollow King 720 → 900 and Black Sun’s Avatar 1,200 → 1,400. The Guardian of the Threshold takes about 13% less damage from each hit. Wardens and Colossi in existing worlds change too.
- The music and the sky moved to a second mod, **Agartha Assets**, which players now need as well. Agartha itself shrinks to about 30 MB, and the 116 MB of Agartha Assets only have to be downloaded again when they change. One file fits Minecraft 26.1.2 and 1.21.1. Servers don’t need it.
- Vael use slightly deeper vanilla villager voices for greetings, murmurs, trading, farewells, hurt and death. Men use 0.88× pitch and women use 0.94× pitch.
- Biome fog, fog banks and volcanic ash lift within about 160 blocks of the Heart of the Sun’s centre and return by 256 blocks.
- Eruptions are far more impressive. A volcano rumbles for a minute, then spits one to five times. Each blast throws a fountain of lava, a tall column of ash with lightning in it and dozens of burning rocks, visible from the foot of the volcano. Most rocks shatter where they land; a few with ore inside stay. The ground shakes nearby; *Distortion Effects* in the accessibility settings weakens it or turns it off. The puffs of ash around the summit are gone.
- Volcano, Ember Basin, Volcanic Cliffs and Volcanic Beach lose their permanent fog. Ash fall no longer limits visibility there.
- The Broken Ring now floats above the great tree at the top of the Castle in the Sky. A ladder inside the trunk leads up from the garden to a hatch near the middle of the arena. The loose copper arcs overhead are gone, and the crumbling rim takes the stone underneath with it. The Unsung Gale flies smoothly between its attacks instead of jumping, circles before the fight instead of hanging still, and runs one pose into the next. Approaching an existing castle moves the arena and removes the old ring and bridges. New castles over high ground can sit up to 22 blocks lower.
- Attack spells: the bonuses from Mastery ranks, spell levels and corruption now add up instead of multiplying one another. A fully raised Shadow bolt with Power and Echo deals about 62 damage instead of 105. Healing, wards and all other spells are unchanged.
- Agartha Stone and Blue-Gray Agartha Stone have new textures that look like layered rock instead of smooth concrete. Their ores, and those in Agartha cobble, lie in loose, uneven specks instead of tight round clumps.
- The journal’s hint toggle now sits above the book, to the right of the tabs.
- Volcanic Beach and Volcanic Cliffs are about twice as wide to fit more volcanoes. Coastlines may shift where new chunks meet old ones.
- Snow no longer settles on glass, in any dimension. Glass can’t hold snow layers you place by hand either. Snow already on glass stays until something next to it changes, then the whole connected sheet falls off.
- Curios now gives diving gear dedicated slots (`agartha_diving_hood`, `agartha_diving_vest`, `agartha_diving_leggings`, `agartha_diving_fins`). Gear worn in the old shared slots returns to your inventory. Re-equip it after updating.

### Fixed

- On Minecraft 26.1.2, seeing a sleeping fox no longer crashes the game. The code for beds on whale decks now handles sleeping creatures without beds.
- Bosses no longer jump between places or snap between poses. The Sunwarden, Hollow King, Black Sun’s Avatar and Unsung Gale fly where they used to jump, and all of them and the Guardian of the Threshold turn smoothly. The Sunwarden’s sun step and the Guardian’s teleport are real vanishes instead of a slide across the arena.
- The Hollow King strikes with the edge of his sword instead of the flat.
- Frost now hurts the five big bosses. It counts as its caster’s magic, like every other attack spell.
- A mill’s wheel, shafts and grindstone turn the same way. Wheels facing north or west used to turn against their shafts, and all of them jerked about once a second.
- The Drowned Warden and the drowned Hollowed swim after their target at about 1.2 blocks a second and stop at arm’s length. Before, they hung almost still in the water and turned on the spot when they reached a player.
- A failed lighting update no longer freezes world generation when the light engine reads a chunk still being written. The game logs the failure and continues with the next update. Players encountered this issue on Apple Silicon.
- A volcano’s rocks with ore inside no longer hit the crater’s own rim or vanish on steep slopes. They reach the flanks and stay there.
- Projectile spells fly as far and as fast under water as in air. Currents and bubble columns no longer push them.
- New Seeker Observatories no longer contain 18,707 fletching tables. The tables filled the unfinished island and spires.
- Long journal hints are no longer cut off.
- A dormant shrine’s name and state no longer overlap in small windows or at large GUI scales.
- Bushes, grass and flowers no longer float above lava pools, lava streams and other places where the ground was dug away after they grew. New chunks only.
- Sugar cane now grows in clumps beside natural water, as in vanilla, instead of around one-block ponds. New chunks only.
- The far land and the sky no longer have a plain-coloured hole at a render distance below 8 chunks.

## [3.0.0.2-full-prs] - 2026-12-27

A sky and fog update that also fixes a crash in Foggy Hills. Worlds from 3.0.0.0-full-prs and 3.0.0.1-full-prs carry over. [Full release notes](docs/releases/Release%20Notes%203.0.0.2-full-prs.md)

### Changed

- Agartha's sky is taller: the land around you curves up more steeply, and the land overhead looks much further away.
- Foggy biomes now have one of three kinds of fog: haze (you see about 140 blocks), mist (about 90) or murk (about 50).
- Fog now also covers the sky overhead: lightly in haze, mostly in mist and almost completely in murk.

### Fixed

- On 1.21.1, the game no longer crashes when a Foggy Hills biome generates. One of its trees named a feature that Minecraft 1.21.1 doesn't have.
- The sides of the mill's grindstone no longer flicker where the shaft goes in.
- Two typos in Magnus's introduction.

## [3.0.0.1-full-prs] - 2026-12-27

Fixes for Full Release Preview 1. Worlds from 3.0.0.0-full-prs carry over. [Full release notes](docs/releases/Release%20Notes%203.0.0.1-full-prs.md)

### Changed

- New mod icon: Agartha as a hollow world around the Black Sun.

### Fixed

- Agartha's sky no longer shows through the sea under water, as a band of painted land where the loaded water ends, most visibly in Atlantis.
- A player who arrives a hair inside the sky whale's deck is lifted back onto it instead of sinking through.
- Boss floor markings no longer disappear beyond about 26 blocks in Agartha, where the floor is drawn curved. In the Heart of the Sun, half of the Black Sun's Avatar's burning floor could go unmarked.
- Shader packs' own clouds no longer show as cut-off white blocks in front of Agartha's mountains (Complementary Reimagined and Unbound).
- The time labels on active effects are now hidden with the rest of the HUD (F1).
- On 1.21.1, shipwreck chests now hold expedition supplies and a map to an expedition camp, and the journal chest there holds a map to a camp at a Polar Maw. None of these ever appeared there before.

## [3.0.0.0-full-prs] - 2026-12-23

Full Release Preview 1 for Minecraft 1.21.1, covering everything since 2.3.0.2-beta-s: [full release notes](docs/releases/Release%20Notes%203.0.0.0-full-prs.md)

Quests and faction reputation are off by default; `-Dagartha.quests=true` and `-Dagartha.reputation=true` turn them back on for development. Not yet played through in game: the unit tests and the seed validators (Sun sites, NPCs, Atlantis, Warren, puzzles, structures) pass, and so do server checks of the wildlife, caves, landmarks, compasses and Razor Cliffs on two seeds. The new content was also looked over with screenshots in a running client.

### Added

- Dinosaurs: fourteen kinds with their own models, animations and spawn eggs, each in biomes that suit it. On land Compsognathus, Velociraptor, Pachycephalosaurus, Triceratops, Pachyrhinosaurus, Stegosaurus, Ankylosaurus, Brachiosaurus and Tyrannosaurus; along the water Halszkaraptor and Spinosaurus; in the sea Ichthyosaurus, Elasmosaurus and Mosasaurus. Herds defend their own, hunters stalk players and, when hungry, smaller dinosaurs, livestock and fish (which then drop nothing), and all can be bred. Existing worlds get most land kinds in newly generated chunks.
- Wildlife: glow-jellyfish, dream ray, great canopy bird, moss-backed river beast, cloud-spinner and geode crawler, and vanilla animals and fish in the biomes that had none. Birds are brushed, river beasts and spinners shorn, crawlers mined, all without harm.
- Food: dinosaur meat and steak, glow jelly, lanternfruit tart, coconut fish stew, ember broth and wayfarer's hotpot, some with effects.
- Regional weather: ash fall in the volcanic biomes, fog banks in Mistwood and the swamps, aurora nights over the cold biomes, and Vril rain now and then by itself; `/agartha weather`.
- Eruptions: volcanoes rumble under a column of ash, then throw lava and volcanic bombs with ore in them; `/agartha eruption`.
- Caves: crystal caverns, underground lakes, and the Crystal Colossus asleep in the largest caverns.
- Cave entrances: now and then a walkable tunnel leads from a hillside down into a real cave, about one per 350 blocks of land.
- Two kinds of cave that never appeared under inland biomes now do: shallow ones close to the surface and wide ones in the Azure Caverns layer.
- Landmarks: natural arches, giant skeletons, fallen great trees, surface geodes and hermit huts.
- Five Pathfinder compasses, one for each megabuild, made with a Colossus Core.
- Nether portals work in Agartha, both ways. The server remembers which world you entered the Nether from, and any portal there takes you back to that world.
- Compasses work in the Nether: they lead to the spot that matches the place they seek. The Polar Compass seeks the Maws of the world you came from; the Tide Compass and the Pathfinder compasses need you to have entered from Agartha.
- Strongholds under most of Agartha's land, found with Eyes of Ender. New chunks only.
- Wandering Traders in Agartha, with saplings, plants and materials from the Overworld.
- Travel between Wayshrines you have kindled, for Vril. Each lit shrine can be given a name for the list.
- Vael Tidefarer: a ship for five with a 54-slot hold and a sail set in steps, about 11 blocks a second under full sail.
- Diving gear: hood, vest, leggings and fins, together 80% faster swimming. It holds no air. With Curios each piece also fits a slot under other armor. Players show the suit only under water.
- Sunken treasure in the deep seas, Drowned Coins, and a Tide Compass that leads from one treasure to the next.
- Mill shafts, wheels and a Mill Grindstone (`agartha:milling` recipes) that works only while a waterwheel drives it; the intact Vael mills have them in place of turning fences.
- Razor Cliffs, a rare inland biome of towering, blade-thin walls.
- Journal: Biomes and Creatures tabs that fill in as you find things.
- Sky whale deck: a harnessed whale carries a walkable deck that can be built on (up to 1,024 blocks over the whole harness plate, saved with the whale and its whistle bond), with joining fences and walls, chests and barrels that keep their contents, ender chests and crafting tables, dropped items and mobs that stand on it and ride along, and a new Whale Helm seat for flight controls that switches to third person.
- Journal progress hint: an optional, vague next-step hint below the journal book, off by default; toggle with its label or H.
- Sun Stages: the Sunwarden, the Guardian of the Threshold and the Hollow King each dim the Black Sun one stage for the whole world (Dimming, Eclipse, Black Noon), darkening the sky and strengthening new Hollowed; `/agartha sun` sets the stage, single wardens and the ending sky for testing.
- Boss fights: the Drowned Warden (wrecks; drops the Threshold Fragment), the Sunwarden (Sun Temple dome), the Hollow King (Hollowed Warren throne hall) and the Unsung Gale (on the Castle in the Sky's Broken Ring, bridged to the castle and lit; called by hanging the Windcaller Chime, crafted from three parts in chests about the castle), with boss bars and `/agartha boss` test commands.
- Four verses of the Sun-Song (Ember, Threshold, Hollow, Sky) from the four keepers; all four are needed to wake the Avatar.
- Boss relics, one per boss per player, worn in Curios slots (carried without Curios): Sunwarden's Signet, Threshold Ward, Bracelet of the Hollow Court, Galefeather Cloak, Corona Charm.
- The Sunblade (Vael Sword + Sunshard), the King's Executioner and the Hollow Crown (resting on the Hollow King's throne, taken up by choice by Hollow Path players; Curios head slot), with right-click specials (Sunburst, Sentence) and a cooldown slot on the HUD.
- A shop for every NPC, paid in emeralds, with daily restock and demand pricing; no two Agartha NPCs sell the same item.
- Overworld climbing trades: toolsmiths, shepherds, leatherworkers and Wandering Traders can sell climbing gear.
- Four specialised Vael armour sets, each made from Vael armour at a smithing table, slightly tougher than it and with its own full-set passive: Sun-forged (Sunfire), Hollowbone (Marrow Thirst), Galewoven (Tailwind) and Moonglass (Moonsight). A Winged Vael Chestplate keeps its wings.
- Sunheart Ember and Moonpearl, two rare finds that the Sun-forged and Moonglass sets are made with.
- Focus roles: per-Form cost and strength for each focus, and a signature each (Rooted, Charge, Weave, Overcast, Reflex) with a HUD mark.
- Steed forms with their own models and moves: stag (Antler Charge), tiger (wall climbing, Pounce, Roar) and serpent (water running, Breach, Dive), with a HUD cooldown slot and `/agartha vril steed`.
- An animated starfield in the Atlantis observatory; glow squid and nautilus spawns in Atlantis's waters.
- New advancements, among them Hier Kommt die Sonne, The King Is Dead, The Sound of Silence, History Never Ends, Sun and Steel, Reject Modernity, The Divine Right of Kings, Riding the Tiger and Icarus Was Right.
- The Hollow King's fall plays a throne cinematic; his regalia rest on the throne as a choice (take up, leave for good, or decide later) instead of dropping, and the Penitent and the Hollowed have new dialogue after his fall and for whoever takes the crown.
- Journal: the Keepers chapter tab is hidden in this build.
- Offering bowls glow only for a right offering (all or part of a ritual's offering, going dark at the first wrong item; a puzzle bowl's answer or a Sunken Sanctuary sea gift).
- Rituals are learned: Kindling and Binding from the start, the rest by performing them (unknown rites still work) or reading a Rite Scroll, sold by faction elders and found in chests. The journal shows unlearned rites as unknown, with a hint.
- New animations: the Executioner's swing, the Hollowed Archer's release, the Hollowed Drowned's swim and lash, the sky whale's glide and the Spirit Deer eating.
- **Boss attacks are painted on the ground** before they land, exactly where they will hit: red to leave, teal to stand in, dashed yellow to jump, violet where something is called up. The fill reaches the outline as the blow lands. It glows in the dark and shows at every particle setting (client setting *Boss Floor Markers*).
- `tools/package_textures.py` packs every texture for editing (Blockbench or any image editor) and puts edited ones back.
- [Player wiki](docs/wiki/README.md): how to get to Agartha, climb, cast, trade, travel and find the bosses, with tables of every biome, creature, glyph, shop and recipe. It comes with every release. The same guide is ready for [moddedmc.wiki](https://moddedmc.wiki), with a page for each item.

### Changed

- **Fairer warnings:** the shortest boss warnings last longer. The Avatar aims before it throws fireballs, holds still while it gathers a pulse, and shows which part of the floor will burn. The Unsung Gale's dive hurts when the Gale passes, not before. Its lightning and the Crystal Colossus's slam can be heard coming.
- Biomes come in three rarity tiers: volcanic biomes are more common, and vanilla ones make up far less of the land. New chunks will not line up with old ones.
- Structure spacing follows the new biomes. The five megabuilds are about equally rare, roughly one of each per 10,000 blocks; Vael mills are much more common and Vael Wayshrine sites much rarer.
- Boss health raised (Guardian 745 → 1,000; doubled for the others: Sunwarden 600, Gale 640, Hollow King 720, Avatar 1,200); spells no longer touch a boss while it can't be hurt; arena bosses resist Slumber, Fear and Thrall; Shadow, Radiance against light-fearing mobs and Truestrike on a Marked target hit a little less hard.
- The Black Sun's Avatar has its own model with six animated poses (idle, casting, pulse wind-up, shrouded, staggered, enraged).
- The King's Executioner deals 21 (was 16): swords now rank Netherite < Vael Sword < Sunblade < Executioner, per hit and per second.
- The Spirit Skiff can dive for anyone; it no longer needs the Wayfarer tier 2 passive (Deep skiff).
- The Spirit Skiff has a new model, textures and icon.
- Reject Modernity is earned by sitting on the Hollow Throne after the King falls (use the seat with an empty hand), instead of picking up the Hollow Crown.
- The Black Sun's Avatar is a classic three-phase fight (Corona, Eclipse, Black Noon); the ending is chosen at a pillar after it falls.
- The Guardian of the Threshold's Astral road opens at the Atlantis observatory (its seal or Star Lens) instead of through Elder Ilsa; Ilsa now gives directions to the observatory and the Heart of the Sun.
- Faction reputation is frozen: prices, greetings, shrines and spell costs no longer depend on standing.
- The Hollow King's Drain takes Vril and health together outside the pools of light.
- Less free safety from falls: a late double jump halves the fall instead of wiping it, and Skystep and launch pads only spare the fall back to where the leap began. A leap that ends in water no longer spares a later fall.
- The Hollow King sits on his throne until someone wakes him, and sits down again if the fight is abandoned; before, he only appeared as the fight began.
- The lava pillars in the Hollow King's throne hall run only once he has fallen. Halls already generated are drained when a player comes near, unless their King is beaten.
- Boss fights no longer explain themselves: the hints and most of the announcements during the Sunwarden, Hollow King, Unsung Gale and Avatar fights are gone.
- The Atlantis lantern lock takes three patterns, each within 5 seconds.
- Elder Ilsa lives in the Keeper Sanctum instead of beside the hub Maw; the first crossing no longer calls the player up the Maw.
- Only the Spiritwood Staff can lead rituals. The cat steed is now a tiger.
- Hollowed Drowned spawn far less often in open water.
- 42 textures redrawn: the 15 Vril status-effect icons, several items, laced barrels, offering bowls and the Duskwood sign.

### Fixed

- On 1.21.1, biome fog darkens at dusk and at night. It stayed as bright as by day, a white band behind the dark land.
- Boss warnings made of particles no longer vanish at the Minimal particle setting or more than 32 blocks away.
- The Hollow King rose again about a second after dying, while the throne cinematic was still playing.
- Vael armour can take the enchantments of its slot, which it refused: Respiration, Aqua Affinity, Swift Sneak, Feather Falling, Depth Strider, Soul Speed and Frost Walker. The Vael Sword can take Looting and Knockback.
- Leylines: healing herbs and glow fungi now grow along them on grass, moss and mud, not only on bare dirt.
- The Seeker's Salve did nothing; it now pushes biome fog back to three times its distance.
- Leaving a two-handed weapon returns the off-hand item it displaced.
- An Iron Piton set into rope keeps the line when broken, and a piton being set is cancelled if the line changes during the hold.
- Flickering faces on the Spirit Deer and the Vril Steed forms, standing and moving; their ears pointing into the head.
- Biome fog and particles sometimes missing after joining a world or teleporting, until you had walked a few blocks.
- The Sunblade's icon.

## [2.3.0.2-beta-s] - 2026-12-20

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.3.0.2-beta-s.md)

### Fixed

- Right-clicking an existing rope with an Iron Piton starts setting the piton in either hand beside it. The existing rope is not consumed or replaced.
- Rope in either hand extends fixed lines and traverses without triggering retrieval. Right-clicking a rope or piton takes priority over climbing strokes.
- Holding rope or a piton alongside Paired Ice Axes enters a gear hang, preserving access to placement and stopping vertical movement until the gear is stowed.
- Holding rope or a piton while clipped in no longer stops a fall in mid-air: the gear hang takes over only once the rope has caught the fall.
- Rope keeps its impact damage with climbing toggled off, where it had become a plain ladder that caught falls for free.
- The climbing on/off setting survives death and returning from the End, and the client is told again on respawn. Turning climbing off unclips you and returns the rope out.
- Clipping through a piton that already has rope only attaches the lead; a second click extends the line.
- Mining protection covers unclipped climbers on a rope or traverse, and the whole fixed line between a clipped climber and their anchor, however long the lead.
- Rope pays out over snow layers, grass and vines; it stops at water with a message instead of failing silently. A junction made where the rope already ends now reports success.
- Fixed a singleplayer thread race on the clip state, and stamina is now saved only when it changes.
- Paired Ice Axes held in one hand are drawn as an ice axe in each hand, in first and third person (an empty other hand takes the second axe). Worn axes in use on ice now also show their picks in third person.

## [2.3.0.1-beta-s] - 2026-12-20

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.3.0.1-beta-s.md)

### Fixed

- Maw expedition camp journal chests always provide the complete climbing kit, including Paired Ice Axes, a Climbing Clip, a Rope Brake, 4–6 Iron Pitons and 32–48 Expedition Rope.
- Clipped-in free climbing and descent can pay out the rope carried in the inventory from a single anchor. The eight-length cap is removed, with movement still limited by the available rope.

## [2.3.0.0-beta-s] - 2026-12-20

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.3.0.0-beta-s.md)

### Added

- Sounding Line, expedition ropes, Iron Pitons, Rope Brake and Climbing Clip, with fixed pitches, traverses, floor/ceiling anchors, stamina, harness catches and rope retrieval.
- A separate **Climbing Tools** Curios slot for Paired Ice Axes, alongside the existing belt clip.
- Expedition Maw chests now contain one Paired Ice Axes item instead of two single axes.
- A focused live client test for worn tools, empty-hand controls, cooldowns, durability, breakage and gear hangs.
- `/agartha reload` reloads the current server settings and active data packs; startup-only settings still require a restart.

### Changed

- Players can disable or re-enable all climbing behavior with `/agartha toggle climbing` or an optional, unbound controls shortcut.
- Rough rock is climbed with empty hands and **no clip requirement**. Alternate left/right clicks to ascend; hold Shift to descend. Space no longer automatically climbs rough rock.
- On ice, worn paired axes render one pick in each empty hand and show the axe cooldown HUD. Rough rock shows bare hands without axe icons.
- Holding a piton or expedition rope enters a stable gear hang, blocks vertical climbing and shows a gold pause indicator while keeping the actual item available.
- Accepted ice strokes wear the equipped axes; rock strokes do not. Broken or removed tools release ice grip and remove their hand models/HUD.

### Fixed

- Hanging rope movement and saved catches retain their locked geometry; hauling does not leave a residual upward impulse when it stops.
- Restored harness rope rendering, the eight-block personal lead limit, version-correct climbing recipes and ordinary return-pad fall damage on the 1.21.1 port.
- Polar Maw crossings no longer rotate the camera: transformation particles lead into a fade to black, the dimension transfer happens, and a slower fade from black reveals the destination.

### Validation status

- The isolated Curios/empty-hand feature passed **86 matching live assertions and 11 screenshots per Minecraft version**.
- The expanded general climbing suite remains separate. Its historic results predate the final control changes; no updated full-suite or multiplayer acceptance is claimed for this snapshot.

## [2.2.1.0-beta-s] - 2026-12-17

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.2.1.0-beta-s.md)

### Changed

- World generation is faster, with or without C2ME, and with fewer slow chunks on the OpenCL path. Without C2ME, a seed generates the same terrain as in 2.2.0.0. On this 1.21.1 build, Agartha generates 55% more chunks per second than vanilla 1.21.1 without C2ME (2.1.0.0 was level with vanilla), and 35% more than the vanilla Overworld when pregenerating with Chunky. The 26.1.2 build measured about 32% faster without C2ME and 24% faster again with OpenCL.
- World generation on 1.21.1 skips the search for underground water and lava pockets in the open air high above the terrain, as later Minecraft versions do. The generated blocks are unchanged; this alone made Agartha about 23% faster with Chunky.
- Chunks unload and save with less work on 1.21.1, which also speeds up pregenerating the Overworld (7% faster than vanilla with Chunky).

### Fixed

- The far shore in Agartha's sky no longer has a hard line across it just below the horizon.
- Agartha Stone and Blue-Gray Agartha Stone show as blocks in the inventory and when dropped, not as flat squares.

## [2.2.0.0-beta-s] - 2026-12-16

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.2.0.0-beta-s.md)

### Added

- The **Frostspire Monastery** now generates near the summits of Jagged Peaks and Inland Jagged Peaks, and **Meditations on the Peak** can be earned. Built by [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/) ([Church of the Deposition of the Robe](https://www.planetminecraft.com/project/church-of-the-deposition-of-the-robe/)), used with permission. Look in chunks you have not explored yet.
- **Drowned Hollowed**: they swim, walk the sea floor and drag swimmers toward them with a current. Some carry tridents. They are a rare sight in dark water in Agartha's oceans, and Atlantis's spawners call them.
- Fixed wrecked ships on dry shores floating in the air. Ones already generated stay where they are.
- The standalone Penitent's Rest is now a square: the ladder room, refuge, memorial and quarters joined in a loop. Ones already generated are unchanged.
- Quests: 81 of them are written, covering the campaign through its three endings, all four factions, side quests and daily errands. **They are switched off for now**. Until they return, the Carpet for the Gale, the Whale Harness and the Threshold Fragment have temporary crafting recipes.
- **Sky whales** spawn and circle about 80 blocks above the terrain with a shoal of golden lantern fish. Step into a whale's shadow and it briefly descends to that spot, at most once every two minutes per whale. Held lures only draw whales that are within 48 blocks horizontally. Feed a whale three times or harness it and up to four can ride, climbing with jump and descending with the Agartha action key. No whale shows itself until you have stepped into four of the rare night shadows. A golden whistle then calls your whale to you.
- Shadow fish glide over walls and ground at night.
- Aether Silk, the Threshold Fragment, the Whale Harness and the Carpet for the Gale.
- Hollowed kinds: the Hollowed now come in six looks, some still carrying swords, axes or armor. Among them are Hollowed Archers with bows, Hollowed Casters that throw Shadow bolts and Hollowed Creepers that burst next to you (breaking blocks where mob griefing is on). All of them leave corruption when they hurt you. In the Hollow biomes and the Understory they spawn together about as often as the Hollowed did before, and all the kinds now also wander the rest of Agartha.
- People: Keepers, Wayfarers, Seekers, the Hollowed, settlement villagers and polar explorers now live at camps, faction hubs and intact settlements, including ones already in your world. Each has a random name, skin and height, and 42 new skins.
- Named voices: Tolo at Waymeet, Brann and the Archivist at the High Archive, the Penitent in the Hollowed Warren, and a wandering mystic at some Wayfarer camps. Like Elder Ilsa, the named voices keep a home at their hub and are always there.
- Harm: everyone but the named voices can be hurt and killed. Hurting one of a faction's people costs 5 standing with them and killing one costs 25. The dead don't return. Killing a settlement villager also costs 25 standing with the Keepers, Wayfarers and Seekers.
- Waymeet has a Wayfarer in each of its eight market stalls.
- Barter: what each person has on offer, and the price, is rolled fresh every day. Faction goods depend on your standing. Distrusted and Hostile players are refused, Trusted players see more, and the Revered pay a quarter less. The first trade of the day with a Wayfarer gives +2 Wayfarer standing.

### Changed

- Removed the golden light shaft particles from Verdant Canopy and from the meditation and Kindling bursts.
- A Keeper who sees a Hollow cast now counts as a witness.
- An NPC who points the way lowers their arm after ten seconds.
- Vanilla animals and other neutral or friendly creatures in Agartha are 1.4 to 1.6 times their usual size. Villagers and wandering traders are unchanged.
- Lighter skin on the older Brann, Seeker, Tolo and wandering mystic textures.

### Fixed

- Agartha's Maws are no longer dark: sea lanterns are set into their walls. Maws already generated get them when you next enter them.
- Fixed Twisted and Gape Maws being sealed by rock around the return platform, which you had to dig through to cross.
- Atlantis's spawners work: the vanilla Drowned they called were refused in Agartha. In cities already generated they stay as they were.
- Newly generated Hollow Shrine ruins are no longer filled in with dirt. Ones already in your world stay as they are.

### Atlantis

- The mosaics in the 14 small temples and the two forum galleries are now detailed pictures, and no picture repeats. Athena, Poseidon, Artemis, Apollo, Hermes and Juno (who replaces Hera) appear in varied poses, the paired walls show the contest for Athens, the twins' hunt and Juno sending Hermes out, and one long gallery wall shows Perseus rescuing Andromeda. They are made of a new block, Atlantean Mosaic, which keeps the wall's own stone on its other faces.
- The theatre has a painted backdrop and a lever on the east side of the stage wall, just above the centre doorway. It cycles through Odysseus and the Sirens, Theseus and the Minotaur, Aeneas fleeing Troy and Poseidon's chariot, and the chosen scene stays after a reload. The upper columns in front of it are gone.
- Both appear in newly generated cities. Atlantis chunks you already explored keep their old walls.

### Experimental OpenCL terrain

- Agartha can generate its terrain on the GPU through C2ME's OpenCL add-on `0.4.0-alpha.0.124`. The add-on runs on Java 25. It is off unless you add `-Dagartha.terrain.opencl=true` to the JVM arguments, and worldgen is unchanged without it. See the [README](README.md#experimental-opencl-terrain-generation).

### Known issue

- With C2ME installed, with or without OpenCL, under 1% of Agartha's blocks generate differently than without it. Adding or removing C2ME on an existing world can leave small seams.

### Credits

- Frostspire Monastery: [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/), used with permission.

## [2.1.1.0-beta-s] - 2026-12-16

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.1.1.0-beta-s.md)

### Atlantis

- The mosaics in the 14 small temples and the two forum galleries are now detailed pictures of Athena, Poseidon, Artemis, Apollo, Hermes and Juno (who replaces Hera). They are made of a new block, Atlantean Mosaic, which keeps the wall's own stone on its other faces.
- The theatre has a painted backdrop and a lever on the east side of the stage wall, just above the centre doorway. It cycles through Odysseus and the Sirens, Theseus and the Minotaur, Aeneas fleeing Troy and Poseidon's chariot, and the chosen scene stays after a reload. The upper columns in front of it are gone.
- Both appear in newly generated cities. Atlantis chunks you already explored keep their old walls.

### Experimental OpenCL terrain

- Agartha can generate its terrain on the GPU through C2ME's OpenCL add-on `0.4.0-alpha.0.124`. It is off unless you add `-Dagartha.terrain.opencl=true` to the JVM arguments, and worldgen is unchanged without it. The add-on needs the game to run on **Java 25**, not Java 21. See the [README](README.md#experimental-opencl-terrain-generation).

### Known issue

- With C2ME installed, with or without OpenCL, under 1% of Agartha's blocks generate differently than without it. Adding or removing C2ME on an existing world can leave small seams.

## [2.1.0.0-beta-s] - 2026-12-16

Beta snapshot for Minecraft 1.21.1. [Full release notes](docs/releases/Release%20Notes%202.1.0.0-beta-s.md)

### Faction passages

- Added four one-way shrine rituals in Agartha. Sanctum Passage takes a lit Wayshrine's caster to Keeper Sanctum, Waymeet Passage takes a marked Waystone's caster to Waymeet, Archive Passage takes an awake Star Lens's caster to the High Archive, and Penitent Passage takes a fed Hollow Altar's caster to the Penitent's Rest.
- Each passage takes 12 seconds, costs 45 or 50 Vril and three offerings on arrival, and has a three-minute cooldown per player. A missing hub or blocked landing leaves the caster at the shrine with their Vril and offerings. See the [passage recipes](docs/magic/Rituals.md#faction-passages).
- Turned the Seeker Observatory into the High Archive. Archive Passage now lands on the floating reading terrace. New observatories have survey supplies, an awake Star Lens and a two-way lodestone lift.
- Built Waymeet as a 49-block-wide market with wagon camp and paddocks. Built the Penitent's Rest in the Warren with quarters and a candlelit memorial branching off the refuge.

### Dreaming Ocean

- Dreaming Ocean layers now have thick separating strata with much rarer vertical passages, prominent amethyst patches and scattered underwater lights. Downpulls and updrafts form wider vent patches inside flooded caves as well as open water, with more placement attempts. Air pockets are more frequent and sit above the seabed with accessible underwater entrances. These terrain changes require newly generated chunks.
- Dreaming Ocean terrain now has connected, flooded Swiss-cheese chambers, calcite-lined passages, arches and rock bridges beneath its shelves and islets.
- Added localized magma downpulls and soul-sand updrafts using native bubble columns, plus rare sealed air chambers with underwater entrances for breathing stops. Generates in newly explored chunks.

### Structures

- Added two dormant, overgrown ruined portal variants in Agartha, inspired by vanilla ruined portals with broken white quartz arches, green Vael stone, moss, vines and scattered rubble. They generate in newly explored chunks across seven green surface biomes.
- Discovering a ruined portal for the first time awards **Steiners;Gate**.
- Softened the Castle in the Sky's broad dark shadow with diffuse skylight beneath it. Local foliage filters the light, while roofs, caves and nighttime lighting stay dark. Existing castles receive the change when their chunks reload; shader packs may still cast their own sun shadows.

### Fixes

- **Atlantis**: working the spring lock's levers no longer drains the flooded entrance shaft under the cascade room. An already drained shaft refills when you come back to it.
- The Vael river mill's waterwheel turns the other way.
- Grey and blue-grey Agartha cobble inventory icons now use the actual block models and textures.

### Star Lens telescopes

- Added a copper telescope with a Moonglass lens, a stepped barrel, an eyepiece and a fixed stand mounted on a nearby Vril crystal. Seeker camps generate with the telescope above their crystal.
- Shift-right-click the Star Lens altar or its linked telescope with an empty main hand to cycle north, east, south, west and straight up. The stand stays attached to the crystal; an item in the off hand does not prevent rotation. Rotation is locked while a ritual runs.
- Added a telescope inventory icon, a placeable block item and an entry in the Agartha creative tab.
- Each Alignment kindling cycle chooses a random target direction, including straight up, different from the previous target. The target stays fixed during alignment and survives mining and replacement.

### Advancements

- **TheBoyInTheBubble:** dive underwater in a Spirit Skiff.
- **A seed fallen to earth:** plant Deepseed (Deepwheat Seeds).
- **Regained Dynamism:** travel 20,000 blocks in Agartha. Travel progress persists across logout and death.
- **Glow in the dark:** awaken a shrine at night.
- **Children who chase lost voices:** discover the Castle in the Sky.
- **Night Owls:** stay awake for 14 consecutive full nights without an active Hollow Path. Sleeping, skipped nights or activating the Hollow Path resets the streak. Moving between Agartha and the Overworld preserves it.
- **Dogwhistler:** tame a wolf in Agartha.
- All seven advancements have icons and journal entries, and stay hidden in the L advancement view until earned.
- Taming a wolf in Agartha awards Dogwhistler without awarding vanilla **Best Friends Forever**.

## [1.1.0.2-alpha-p — Minecraft 1.21.1 backport] - 2026-12-07

**Patch build of the 1.21.1 backport.** Build: `agartha-1.21.1-1.1.0.2-alpha-p.jar`.

- Dreams: a dream is offered again on later nights. On 1.21.1, `/time set night` resets the day count, so every night set that way counted as the night already rolled and the dream was offered only once. A night is now identified by the game tick its day began, so completing a sleep or setting the time starts a new night, while lying down again in the same night still gives no second roll. 1.21.1 only.

## [1.1.0.1-alpha-p — Minecraft 1.21.1 backport] - 2026-12-07

**Patch build of the 1.21.1 backport.** Playtest fixes on top of the 1.1.0.0-alpha backport, with gameplay fixes that also go to `main`. Targets Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6. Build: `agartha-1.21.1-1.1.0.1-alpha-p.jar`. Verified: 5,671 Java tests pass. Checklist: [Unreleased fixes checklist](docs/testing/Unreleased%20Fixes%20Checklist.md).

- Polar Maws: items dropped into a Maw fall through it and land on the return platform on the other side: the Agartha hub Maw from the Overworld, and on the way back the thrower's own Overworld Maw (the world spawn when the thrower never came down through a Maw).
- Journal: before your first crossing, the first entry no longer describes Agartha as already reached. It suggests exploring the polar regions or crafting a Polar Compass.
- Elder Ilsa (and the Keepers) point to the nearest Wayshrine: they turn and hold an arm out toward it while the conversation lasts and for about 10 seconds after it closes. Leyline node shrines count as well as Wayshrine sites.
- Dreams: the HUD names the trials "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water" (was "Threshold Air" and so on).
- Advancements: passing the Trial of Fire earns the challenge "Empedocles".
- Debug: `/agartha boss guardian trials pass <air|mirror|fire|water|all> [player]` marks trials passed and awards their advancements, as a real pass would. `/agartha boss guardian trials reset [player]` marks every trial unpassed and takes those advancements back.
- Guardian:
  - The Guardian's body now turns with its head, so in the collapsing threshold it always faces you.
  - Hits on a guarded Guardian spark and clang again after a phase change. The deflect throttle kept the old phase's timer, which silenced guarded hits for minutes in the forms phase and after debug phase jumps.
- Minecraft 1.21.1 only:
  - The dream status and dream offer screens are no longer blurred.
  - Sleeping through the night in Agartha now ends it, as in the Overworld. Before, the night never passed there, so after the first sleep no further dream could be offered that night.
  - The Guardian arena's blue floor fire renders with transparency instead of as solid blocks.
  - The Keepers advancement tab shows its background instead of the missing texture.
  - Fixed a client crash on launch: a mixin targeted a particle method that only exists on 26.1.

## [1.1.0.0-alpha-p] - 2026-12-07

Playtest round on the dream trials and the Guardian fight, and shader-pack support for the Astral realm.

- Dreams: returning from a dream always lands you on the ground. A debug dream started while flying, also in Agartha, used to send you to the overworld spawn, where an unloaded chunk read as empty and dropped you into the void. You now land on the first ground below where you started, then at your respawn point, then at the world spawn, with chunks loaded before each search.
- Mirror: you walk a little faster (45% of normal speed, was 30%). The second mirror's shadow now stands in the middle of its corrupted window on either side; the two windows are not symmetric, and on one side it sat partly outside the glass. It sways only a little as you move.
- Fire: the wall holds behind the start for about 3 seconds, then speeds up to about 3.2 blocks per second, reaching the summit after about 66 seconds. A player who walks the forest, sprints the volcano and falls into a few lava pits still arrives a few seconds ahead of it.
- Water:
  - Movement is locked from the teleport, while the arena is still preparing, until the intro ends, with no gap in between.
  - Each bubble has a faint, smooth glassy shell, so the stepped water faces no longer read as its edge. With Sodium installed, the water around the bubbles is drawn as full blocks with flat walls, as it already was without Sodium.
  - Touching a bubble ends the attempt as you visibly reach its air: contact follows the air blocks you see, stepped edges included, and counts a fraction of a block early to cover server lag.
  - Straying is more forgiving: the warning starts 14.5 blocks from the nearest path and the attempt ends at 17. The open start area now spans the whole width of the ocean before the paths, down to the deep paths.
- Guardian:
  - Health is one pool of 438. Astral runs from full health to 75%, the forms to 45%, and the collapsing threshold to the end. The collapsing threshold has no time limit; its safe ring still shrinks.
  - Desperation: below 25% health each threshold volley casts 1–2 random spells (any of the Guardian's attacks, each with its own telegraph), below 5% 2–3. The first lands on you, the others a few blocks away, so there is always a way out.
  - The Sentinel form's slam covers a wider ring (radius 5), and before most slams the Guardian reappears 4–7 blocks from you.
  - Every hit deals half a heart on top of the scaled damage, the same on every difficulty.
  - Particles from past attacks live at most 24 ticks (about a second), so they no longer blur the next telegraph. Telegraph rings are re-sent and stay solid; the falling water still reaches the floor.
- Shader packs (Iris):
  - The Astral realm keeps its own sky instead of the pack's End sky, which showed a purple nebula and end flashes: the trials show the plain dark End sky and the Guardian fight a black void. It is drawn over the pack's finished frame, as the Agartha sky is.
  - Each trial's fog (Mirror, Fire, Water, Guardian) is passed to the pack at about the same distance and colour as without shaders.
  - Mirror: before the first mirror the pack's bright purple End lighting is dimmed and the fog closes in like the rest of the corridor, while your reflection stays fully lit. The second and third mirrors' shadows are drawn at full light in a lighter violet, so they no longer vanish in the dark corridor.
  - Fixed: parts of a custom sky could drop out and let the pack's sky show through in patches with straight edges. The after-shaders sky now writes its depth per pixel instead of forcing it in the vertex shader, which broke for large faces reaching behind the camera.
- Docs: the Guardian prototype playtest was merged into the Guardian Alpha snapshot checklist, which is now the single acceptance list for the dream trials and the fight.
- Validation: 5668 unit tests pass and the headless dream validation (seed 12345) passes. The shader-pack, Mirror, Fire pace and return-landing changes still need the in-game checks in the checklist.

## [1.0.4.0-alpha-p] - 2026-12-06

- Dreams: the arena is built in the background while the dream offer is open, so accepting enters almost at once. Declining or letting the offer expire releases everything it had readied, and chunks left over from an interrupted offer are released on the next login.
- Water: you can no longer swim around the paths. Slipping between bubbles or swimming over or under a path ends the attempt with "You strayed from the silver path."; only the start area and a small chamber around the portal are open water. Before that, once you drift past a path's bubble wall, a chime that rises and quickens and a silver trail back to the path warn you. The ocean now ends just behind the portal.
- Guardian: the sky is pitch black, and black fog starts 40 blocks out, so the whole arena stays visible. "Guardian of the Threshold" is shown above the boss bar. The Guardian is brightly lit, its eyes and core glow, and it carries a soft glow that lights the floor around it. Platforms glow softly. Every particle is drawn at full brightness, so the attacks and the falling water stay readable. The rain attack winds up longer (1.3 s) and comes less often (every 3 s).
- Feature lock: the behavior of the dream trials and the Guardian fight in this build is locked in for the upcoming public pre-release snapshot (`-alpha-prs`). Only playtesting, small balancing changes, fixes and benchmarking remain before it.

## [1.0.3.3-alpha-p] - 2026-12-06

- Guardian: the fight takes place in near darkness (sky and ambient light almost off, brightness setting ignored), so fire and the Guardian's glowing eyes and core stand out. The Guardian's emissive textures are drawn in every phase, even with dream effects off. The collapsing-water attack rains much more heavily, both while it gathers and when it lands. You can open your inventory during the fight.
- Water: bubble surfaces are flat and flush; water in the dream dimension renders as full blocks instead of stepped, sloped faces. Touching a bubble now counts only once you reach its visible air, not a block before. Movement is locked during the intro, and the paths keep only every fourth lantern.

## [1.0.3.2-alpha-p] - 2026-12-06

- Water: the ocean is wider (240 blocks) and deeper (44), with no floor: sinking out of the bottom ends the attempt. The four paths start at their own points around half depth, keep to their own lanes and cross each other at most twice, always well apart in depth. Air bubbles come in sizes from radius 4 to 8 and hold water in their shells, so their surfaces render cleanly. The portal is now clearly visible (crying-obsidian frame, sea-lantern halo, a swirl whenever you are near) and opens for every portal path; the hidden depth requirement is gone. Building the water arena now takes about 4.5 s during the loading blackout.
- Guardian: all hint texts removed. Hits now clearly show whether they hurt: guarded hits spark and clang, while hits on the exposed core (blue flames in its chest) flash red with damage hearts. While the core is exposed on a burning floor, platforms still spawn near you. The fight opens with a 3-second calm, the arena has no pillars, no particles float under the floor, and the Guardian can no longer be set on fire.
- The return-platform pad at a Seam ring no longer drops itself when broken, since it is rebuilt; a rim block you placed yourself still drops.

## [1.0.3.1-alpha-p] - 2026-12-06

- Water: air pockets now wrap each of the four paths like a tube (335 merged bubbles, about 0.16 s extra build time). Touching a bubble ends the attempt immediately, including resting on top of it. The figures below the swimmer are gone, and the current is twice as strong while staying counterable.
- Fire: much denser smoke along the path; the path turns to obsidian where it climbs the volcano.
- Guardian: astral currents channel slightly longer (25 ticks), come every 80 ticks and in volleys of 1–3. Every attack has its own wind-up and release effects, and the Guardian swings its arm when it casts. The vulnerability platform appears beside the Guardian instead of under it. In the collapsing threshold the Guardian stays in the arena center. No smoke under the floor, no "astral current reverses" notice, and the Dream HUD no longer draws a title behind the boss bar. Defeat now reads "You were unable to overcome the threshold."
- Dream validation checks updated for the shorter Air platform lifetime and the Fire path's burning grid.
- Added the Guardian Alpha snapshot checklist (`docs/testing/Guardian Alpha Snapshot Checklist.md`).

## [1.0.3.0-alpha-p] - 2026-12-06

- Spells: Shadow deals 9 magic damage (was 6) and Drain 6 (was 4).
- Guardian: 160% more health (438, 146 per phase), casts faster, no glowing outline, and its name no longer shows under the boss bar. The collapsing-threshold phase now shrinks to a safe ring you can always reach; standing outside it burns and pulls you inward instead of pushing you to your death.
- Fire: more natural hills on the left; the chasing wall uses the normal Minecraft fire animation; lava patches are one block longer and wider; the path is ordinary grass; leaving the path on the volcano says "You strayed from the path."
- Mirror: subtler shadow in the second mirror; the third mirror's shadow stands visibly behind your reflection again. Wall and ceiling reflections are spaced further apart, scale up to 3.2× and drift slowly and independently; about 40% are corrupted shadows, and only some copy your movements while the rest stand still. The mirror frame is built correctly.
- Water: swimming is equally fast in every direction (W/A/S/D, jump and sneak), and rising and sinking are much easier.
- Air: transient platforms physically disappear sooner (26–34 ticks of standing, 10-tick warning).
- Vael sword and tools are held like tools in third person.
- Polar Compass recipe: a compass surrounded by 8 snowballs (no packed ice).

## [1.0.2.6-alpha-p] - 2026-12-06

- Wayshrine: widening your well no longer asks for a confirming click.
- Fixed sprinting in dreams: the sprint key and double-tap W now work in Air, Fire and the Guardian fight (Mirror and Water still disable sprint). Air runs at normal Overworld speed.
- Hollowed deal more damage (6, was 4), and killing one grants 1 attunement.
- Mirror: the third mirror now shows your reflection and the appearing/disappearing shadow. Wall and roof reflections are fixed in place instead of following you, and there are far more of them (176). Reflections hold items in the correct hand and render them properly.
- Water: the current is much weaker, and many more air pockets now flank all four paths without blocking them.
- Fire: the intro ignites the route in sequence from the far end towards the player, with the camera turning at 8 seconds. The paths have more fire and smoke particles.
- Guardian: phase textures load again (the phase marker is back, never shown as a nametag). Astral currents are much weaker and its damage is about 15% lower. No platform is spawned during the vulnerable window after phase 1.
- Guardian burning floor: halfway to the burn, embers appear across the whole floor; when the floor burns it ignites with smokeless spirit fire, which clears when you reach a platform. Fire contact itself no longer damages you.
- Dream fire no longer turns into vanilla fire when a neighbouring block changes.

## [1.0.2.5-alpha-p] - 2026-12-06

- Renamed `/agartha vril vril <value>` to `/agartha vril max <value>` and made it set maximum and current Vril directly for testing.
- Polar Maws are slightly more common in both the Overworld and Agartha.
- Widening a Wayshrine no longer extinguishes it; leveling up a Path grants 30 bonus maximum Vril and extinguishes the shrine.
- Trial and Guardian failure Vril loss is now 5% instead of 15%.
- Fixed Air sprint suppression and restored sprint input during the Air trial.
- The final Mirror plane now shows no duplicate player reflection; the corrupted-second-mirror shadow stays aligned behind the reflection.
- Water lights are spaced farther apart, route-side air pockets are generated around four full-width paths, portal currents stop near the release portal, and a physical basin floor prevents falling below the arena.
- Fire's 240-tick intro ignites the distant route before advancing toward the player, with sparse block ignition.
- Guardian exposure lasts 110 ticks, exposure stays open for one more hit if no damage lands, stagger/vulnerability spawns a platform near the Guardian, and the Guardian gains 40% HP.
- Burning-ground flame cues start halfway to the floor exposure threshold, and the Guardian name no longer renders under the boss bar.

## [1.0.2.4-alpha-p] - 2026-12-06

- Added `/agartha vril vril <value>` to set a player's maximum and current Vril directly for testing.

- Private version bump from `1.0.2.3-alpha-p` to `1.0.2.4-alpha-p`.
- Created exact tag `v1.0.2.3-alpha-p` and major/minor alias `v1.0` for the previous private build commit.
- Updated release tooling, changelogs and documentation for the `p/d/prs/r/s` channel model and commit-at-bump discipline.

## [1.0.2.3-alpha-p] - 2026-12-06

- **Versioning note:** `1.0.2.3-alpha-p` is a guesstimate: the private build had been receiving many changes without disciplined commits or version bumps. From now on, every new patch/build index will be committed to GitHub at the time it is bumped, so private, public GitHub, pre-release and stable version records can be traced consistently.
- Sleep-triggered Guardian of the Threshold prototype: four prerequisite dream trials, a fixed-time Astral dimension, three boss phases, persistent progress, failure costs, safe returns, Astral Core entitlement and recoverable faction choice.
- Ilsa prototype entry, journal Dream status, consent/result UI and operator `/agartha boss guardian` controls for stages, phases, chance and conditions.
- Accepting a dream now blacks out the view immediately and keeps it covered until the Astral dimension is ready. Stale or rejected accepts receive an explicit reply so loading cannot stay black indefinitely; duplicate accepts do not cancel a valid encounter.
- Air platforms phase independently at randomized intervals while remaining solid. Gusts, wind sounds and directional overlays grow stronger over time; transient platforms now warn briefly before disappearing faster.
- Mirror now has three consecutive tests in one dream: the first crossing, a normal-versus-corrupted reflection choice, and a final crossing while the shadow disappears. Sprinting is disabled.
- Fire has a narrower, 175-block path with a larger ocean directly left and an intact grassy forest right. The 180-tick intro gradually ignites the path while the player looks toward it; dense flame effects thin as fatigue slows the player. Removed soul lanterns and added burning/lava hurt feedback.
- Water has a much larger ocean, a distant pulsing light, enforced depth limits, stronger shifting lateral currents and sparse sealed air pockets that must be avoided. The final ascent is the only permitted surface exit after the entry grace period.
- Items tossed in any trial are saved with their components and returned on waking. Full-inventory remainders stay saved and return when space becomes available; temporary trial movement restrictions are cleared on exit.
- Fixed a Fire-trial client crash caused by looking up the flame atlas using its texture path instead of its registered atlas ID.
- The entire dry Fire path now burns with vanilla fire. Shallow lava pits have dry stepped exits and do not fail the trial. Fire/lava health damage and the vanilla player-burning animation are disabled; hurt sounds remain.
- **Placeholder arenas and assets; final art/balance and full survival/multiplayer acceptance are pending.** See [prototype notes](docs/releases/Guardian%20Prototype%20Notes.md) and playtest.

## Versioning change — 2026-12-06

Version numbers changed after `alpha-0.2.2-dev`. `alpha-0.2.3`, which would have been the next release number under the old scheme, was folded into `1.1.0.0-alpha` together with several other additions. After playtesting, the stable Alpha release will ship with a bumped patch number, and then Beta development begins. Earlier releases keep their original names.

In this repository the new scheme started on 2026-12-06 with build `1.0.0.1`; all 1.0.x builds stayed private.

## [1.1.0.0-alpha — Minecraft 1.21.1 backport] - 2026-12-07

**Second backport build**, merging `main` at `f49bd3e` (1.1.0.0-alpha) into `1.21.1-port`. Targets Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and GeckoLib 4.9.6. Build: `agartha-1.21.1-1.1.0.0-alpha-p.jar`. The content changes are the 1.0.2.x–1.1.0.0 entries above.

- Ported the dream trials and the Guardian of the Threshold to 1.21.1. This covers the Astral realm's End sky (also under shader packs), the Guardian's dark lightmap, mirror reflections, water bubbles, flat dream water (vanilla and Sodium), dream fog, HUD and boss bar.
- Beds in Agartha now allow sleep at night, so dreams can start there. The 0.2.2 backport refused it.
- Dream clients send their movement keys to the server, because 1.21.1 servers do not receive them otherwise.
- Arena blocks are placed without their placement side effects, as on 26.1.
- Verified: 5,671 Java tests and the headless dream validation (seed 12345) pass. The client-side dream rendering has not yet been checked in game.

See the [1.21.1 release notes](docs/releases/Release%20Notes%201.1.0.0%20-%201.21.1.md).

## [alpha-0.2.2-dev — Minecraft 1.21.1 backport] - 2026-12-5

**First backport build of Agartha**, based on the Alpha 0.2.2 development content at
`alpha` commit `3b65bae`. Targets Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and
GeckoLib 4.9.6. Build: `agartha-1.21.1-alpha-0.2.2-dev.jar`.

Development prioritizes **Minecraft 26.1.2**. Backports will release only at larger
milestones, with approximately **1–2 builds per major release phase** (Alpha, Beta,
the 1.0 release, etc.). Backports may lag behind the current development branch.

### Backport changes

- Fixed the Polar Compass ignoring loaded Overworld Maws outside its predicted spawn
  locations. Cached searches now refresh periodically to discover newly built or loaded Maws.
- Ported sky, seam portals, day/night lighting, items, chests, Vael armour and wings,
  creature rendering and saved player data to Minecraft 1.21.1 APIs.
- Converted biome, world-generation, recipe, ritual and model resources for 1.21.1.
- Laced pale oak uses Agartha's pale wood; unsupported later-version vegetation is omitted.
- Verified 5,578 Java tests, dedicated-server chunk generation, and client rendering
  with vanilla and Iris/Complementary. Multiplayer and Distant Horizons remain unverified.
- Automated testing has been performed, and core mechanics have been tested manually
  in Creative mode. The full headless validation suite was stopped before completion;
  exhaustive Survival progression and multiplayer testing remain outstanding.
- Requires a fresh world; downgrading Minecraft 26.1.2 saves is unsupported.

See the [1.21.1 release notes](docs/releases/Release%20Notes%200.2.2%20-%201.21.1.md) for installation,
content and compatibility details. The shared Alpha 0.2.2 content changes follow below.

## [alpha-0.2.2-dev] - 2026-12-05

**Development build of the `alpha` branch.** It brings the content prototype (roadmap phase 5):
chapter 3 "The Keepers", the first creatures, two structures, the Wayfarer Path and two mounts.
It is still being playtested; use a fresh world. The magic guide
([docs/magic/Vril Magic System.md](docs/magic/Vril%20Magic%20System.md)) covers the Wayfarer
Path and Glyph Scrolls.

### Added

#### Questslice of Chapter 3: The Keepers

- **Elder Ilsa**, the first Vael NPC, waits on level ground beside the hub Maw the first time
  you arrive in Agartha (she comes back if she goes missing). Talking to her opens a dialog
  with her portrait and numbered choices; she explains the chapter, points the way to the
  nearest Wayshrine site, and answers questions about the Hollowed.
- The chapter: meet Ilsa, craft the Spiritwood Staff, kindle a first Wayshrine, awaken a Path,
  kindle three different shrines, and return to her for the **Spirit Skiff**. Progress is kept in
  advancements (a new "The Keepers" tab, with hidden discoveries). After each Kindling a message
  says how many different shrines count so far, or that this one was already kindled.
- **Journal** (`J`): a book with tabs (The Keepers, Discoveries) like the Wayshrine dialog. The
  left page lists the steps up to the current goal and your discoveries, a page at a time; click
  any entry, finished ones too, to read its page on the right, with live progress for "Three
  Flames".
- NPCs and their dialogue are data (`data/agartha/agartha/npc/`, `dialogue/`) with conditions
  and actions; the server checks every choice.

#### Creatures

- **Spirit deer**, rare and solitary, in the Mistwood and the Foggy Hills. Shy and quick: they
  flee sprinting players and anyone who hurt them. Feed one Deepwheat or a Spirit Bloom from your
  hand and it leads you to the nearest Vael Wayshrine site (up to about 512 blocks away),
  floating fast over drops, cliffs and water on a trail of light while you keep up. Offer it
  anything else and it tells you what it eats. Caught under an overhang, it turns
  see-through and passes through the rock. They drop **Spirit Hide**, rarely a
  spirit bloom.
- **The Hollowed**, emptied Vael, in the dark of the Hollowbone biomes. They smell Vril from
  32 blocks away and walk toward anyone carrying 10 or more. Each hit leaves 1% corruption.
  They drop bones and sometimes a Hollowbone Shard.
- Models and textures are placeholders; sounds are pitched vanilla sounds.

#### Structures

- **Vael Wayshrine site**, small and common on dry, level land away from leyline nodes: a dormant
  Wayshrine with its bowl, four unlit candles and a charged crystal already set out, and a
  Keeper's cache (Raw Vael, Deepwheat for a spirit deer, candles, often flint and steel and a Vril
  crystal, sometimes a Glyph Scroll, and a note). Everything needed for a first Kindling.
- **Abandoned Vael Outpost**, rarer and always off the leylines: a spiritwood lodge with a cold
  stove, a cache, a duty roster and deepwheat seeds.
- **Glyph Scroll**: teaches a glyph from your Paths for free, without a shrine lesson. Found in
  site caches, and given once by Ilsa when you tell her you have awakened a Path.

#### The Wayfarer Path

- A third Path to awaken at a lit shrine, with its own tiers and lessons. All its glyphs are
  Self only:
  - **Dash** (tier 1, 8 Vril): a burst the way you look, on the ground or in the air.
  - **Glide** (tier 1, 10 Vril): 20 seconds of slow drifting fall, no fall damage.
  - **Satchel** (tier 1, 6 Vril): the Wayfarer's Satchel, your own pack of 9 slots (18 at tier 2),
    kept on death.
  - **Steed** (tier 2, 20 Vril): calls the **Vril Steed**, a fast stag of light only you ride.
    After a jump or off a ledge it glides down gently. It drinks 0.4 Vril a second and fades
    when you run dry or stray 48 blocks from it. Casting it again while it is out sends it away,
    for free.

#### Mounts

- **Spirit Skiff**: Ilsa's reward for the chapter. The binding calls a glowing skiff onto water
  for 5 Vril, with a wisp that helps it along. It finds room on the water a little way from
  where you aim, so it can be called close to a shore. The binding is never used up; calling again sends
  the old skiff away wherever it is, and Ilsa gives a new binding if you lose it.
- **Vril Steed**: see the Wayfarer Path above.

#### Commands and docs

- `/agartha vril awaken` and `tier` accept `wayfarer`; `info` also counts the different shrines
  you have kindled. `reset` forgets them too.
- `/agartha npc ilsa` moves Elder Ilsa's home to where you stand; `/agartha npc place <profile>`
  places a Vael NPC.
- `tools/validate_seed.py --structures` finds, generates and checks both structures headless,
  and places Ilsa.
- The content prototype playtest.

### Known issues

- A fed spirit deer occasionally doesn't lead to a Wayshrine site, without saying why (no "knows
  of no shrine nearby" message). The cause isn't found yet.

### Performance

- **Benchmark pending:** the world-generation benchmark has not yet been rerun with the new
  creatures and structures. Results will be added in a later development update.

## [alpha-0.2.1-dev] - 2026-12-04

**Pre-release: a development build published only on GitHub**, not on CurseForge or Modrinth.
It is the first build of the `alpha` branch and includes everything from the unpublished
0.2.0-alpha. It brings the Vril magic prototype (roadmap phase 4), which is still being
playtested: numbers will change, and worlds from this build may not carry over. Use a fresh
world. The full player guide is [docs/magic/Vril Magic System.md](docs/magic/Vril%20Magic%20System.md).

### Added

#### Wayshrines and the Kindling

- Every **leyline node** now has a dormant **Wayshrine**, standing level with the Vril well on a
  small cleared terrace (a calcite platform over water). No vegetation grows within 6 blocks of
  it. Checked headless on 98 nodes over two seeds: all present, none covered.
- The **Kindling** ritual wakes a shrine: set an **Offering Bowl** on it, put a **Diamond or a
  Raw Vael** in the bowl, light 4 candles within 3 blocks (the well's Vril crystal spire counts as
  the circle's crystal), and use the Spiritwood Staff on the bowl. It costs 30 Vril and takes
  5 seconds; stay within 16 blocks. Runes spiral in and a chime rises each second. The shrine
  wakes with a pillar of light, rings of runes and a fountain of sparks, visible from afar, and
  gives +10 attunement. A broken ritual burns the offering in a cloud of smoke.
- The bowl shows the offering lying in it. Right-click with an empty hand takes it back;
  left-click knocks it out.
- **Each Wayshrine bears 1 to 5 Kindlings, ever**, rolled at random per shrine on first use. The
  dialog shows how many are left. Mining and replacing a shrine keeps its limit and count.
- **Exhausted Wayshrine** (new block and item): a shrine that goes dormant with no Kindlings left
  cracks into one. It answers nothing and drops as itself.
- Wayshrines drop only when mined with a diamond or netherite pickaxe.

#### The Wayshrine dialog

- Using a Wayshrine opens a parchment dialog that doesn't pause the game. A dormant shrine shows
  a live Kindling checklist (bowl, offering, candles, crystal, Vril) and the ritual's progress.
- A lit shrine has six tabs:
  - **Rest**: meditate, or extinguish the flame (asks twice).
  - **Paths**: awaken the Keeper or the Hollow, with how-to text.
  - **Level up**: buy Path tier 2 (30 attunement and 10 experience levels), or **widen your
    well** for +10 maximum Vril (10 attunement, rising by 5 each time; the shrine goes dormant).
  - **Learn a glyph**: a random lesson for 10 attunement; the shrine goes dormant after.
  - **Inscribe spells**: save the bound spell into one of 5 slots.
  - **Progress**: attunement, Vril, Path tiers, every glyph known or still to find, shrines
    kindled, nodes found, and a hint for the next step.
- On short screens the header shrinks and the text scrolls; long labels wrap.

#### Paths, attunement and glyphs

- **Paths**: Keeper (light, healing, protection) and Hollow (shadow and drain, which corrupt),
  awakened at a lit shrine. One player can follow both.
- **Attunement** comes from Kindling (+10) and meditation (+1 a day). It is spent on lessons,
  tiers and widenings; every point ever gained also adds 0.1 maximum Vril, so spending never
  lowers it. The UI shows the attunement you have to spend.
- **Eight glyphs**: Self and Projectile (Forms); Light, Heal and Ward (Keeper); Shadow and Drain
  (Hollow, projectile only); Power (strength ×1.75 for ×1.6 the Vril on a leyline or near a lit
  shrine, ×2.4 elsewhere). You start with none. All are shrine lessons; the first two give a
  Form, then an Effect that binds with it, so two Kindlings give a first spell.

#### Casting

- **Spiritwood Staff** (a Vril crystal on two Spiritwood logs) casts the bound spell. It has
  250 durability (1 per cast, 5 per ritual), repairs with Vril crystal, and takes Unbreaking and
  Mending.
- **Glyph wheel** (`C`): hold, pick Form → Effect → up to two Modifiers, release. Tap `C` to keep
  it open. `1`–`5` binds a saved spell.
- **Quick cast** keys (Controls → Agartha: Vril, unbound by default) cast saved spells 1–5 with a
  staff in either hand.
- **Cooldowns belong to the Effect**: spells with different Effects can be cast back to back.
- **Casting short of Vril** still works: the missing Vril becomes corruption (0.4% per point),
  and at the corruption cap it is paid in health (0.2 damage per point).
- The HUD shows the Vril and corruption meters above the hunger bar and the bound spell beside
  the hotbar, with a cooldown sweep and a low-Vril warning. **Ward**, **Lantern Glow** and
  **Mending** show in the inventory with their time left.

#### Vril and its sources

- **Maximum Vril** starts at **50** and has no cap. Each earned attunement point adds **0.1**
  and each widening adds **10**.
- **Regeneration depends on difficulty.** Peaceful to Normal: 0.5/s anywhere, +0.9/s within
  24 blocks of a lit Wayshrine, +1.5/s within 4 blocks of a charged Vril crystal. **Hard**: only
  near a lit Wayshrine or a charged crystal. Leylines don't speed it up.
- **Vril crystals run dry**: 4 charges, one lost per 25 Vril drawn; a spent crystal goes dark and
  never refills. Mining it keeps the charge.
- **Meditation** at a lit Wayshrine (from the dialog, or crouch-use with anything in hand):
  3 seconds of spiralling runes and light, then Vril refills and corruption drops 25 points;
  2-minute cooldown.

#### Corruption

- **Stage one, Touched (25%)**: a breathing purple veil at the screen edges and faint whispers
  (both can be turned off in the client config). Corruption is capped just below 50% for now.
- Sources: Hollow spells, casts that leave you below 10% Vril, casting short of Vril,
  **Hollowbone Shards** (+40 Vril, +10% corruption; a 4% drop from Dead Vael Roots in the
  Understory, Ominous Woods and Sadistic Swamp) and **standing in Dead Vael Roots** (+1% every
  2 seconds; the roots crumble after 8).

#### Commands and docs

- `/agartha vril` debug commands: `info`, `fill`, `attunement`, `awaken`, `tier`,
  `corruption`, `learn_all`, `reset`, `node`.
- The magic system guide ([docs/magic/Vril Magic System.md](docs/magic/Vril%20Magic%20System.md)), and
  planned designs for the Wayfarer's Satchel (a backpack spell) and Restore (an instant heal) in
  the design document.

### Changed

- Leylines stand out more clearly from the land beside them. Just past a line's edge,
  vegetation drops to half density, gets no extra placements, and only some trees are laced
  (30%) or large (20%). On the line nothing changed. Further out it still thins with distance.
  Applies to newly generated chunks.

### Fixed

- Agartha's stone mines like vanilla stone. Agartha stone and cobble, Vael stone (plain, cracked,
  mossy, carved), Sun inlay, Hollowed and Floating stone, Maw standing stones and the seam ring
  rim need a pickaxe to drop anything and are slow by hand; several of them were also missing
  from the pickaxe tag, so a pickaxe didn't speed them up.
- The view through a Polar Maw's seam no longer shows a brown haze around the Black Sun.

### Performance

- The two-pass headless world generation benchmark across three seeds passed the performance gate.
  Agartha generated **43.01 chunks/s**, or **95.4%** of vanilla Minecraft 26.1.2's **45.06 chunks/s**.
  The highest Agartha generation-stage p95 was **15.25 ms** (noise), below the **20 ms** limit.
  All 12 runs completed without warmup or measured chunk failures.

## [0.1.3.0-pre-alpha] - 2026-12-04

**This is the last pre-alpha release. Alpha development has begun. Woohoo!
Worldgen and leylines will still be fine-tuned during alpha and beta.**

Leylines across Agartha, deepwheat farming and new foods, cascading and healing hot springs,
a Crustglass world floor you can fall through, far rarer Polar Maws, shader-pack fog and a
fog-veiled horizon in Agartha's hazy biomes, and far more varied volcanoes. **Use a fresh
world** to see the world generation changes (leylines, volcanoes, hot springs, the Crustglass
floor, Maw placement): existing chunks are not regenerated.

This is the public release of the devrepo work committed as `0.1.2.0` (6728124: leylines, deepwheat
and foods, shader-pack biome fog, livelier spring water, varied volcanoes, Vael tool actions),
which was never released on its own, together with everything since.

### Added

- **Leylines**: a seed-hashed network of nodes linked by lines across Agartha, standing out as
  lush, glowing bands about 60 blocks wide, with a node roughly every 4,000 blocks and gaps of
  up to a few thousand blocks between lines. Each node holds a standing-stone ring around a
  Vril well rimmed with sun inlays, the only place sun inlays generate; no trees grow within
  18 blocks of the well, and the well and its rim stay clear of plants and overhanging ground.
  Violet sparks drift up thickly around nodes and sparsely along lines. On and near a line
  (within about 30 blocks):
  - every tree with a laced form grows laced, and in a larger shape: trunks half again as tall,
    crowns a block wider, and 75% of logs and leaves laced (45% on other laced trees). Oak,
    jungle, mangrove and pine trees grow as their big forms. Natural palms are laced and taller.
  - surface vegetation grows two to three times as densely, grass, ferns and vanilla flowers
    grow into their tall forms, and glowing flora and, very rarely, Vril crystal surface.
    Vril crystal only stands on natural ground (soil, stone, sand, gravel), never on plants,
    mushrooms or trees.
  - deepwheat grows up to about 3.5 times as fast.
  - Dead Vael Roots, down into the Understory, become laced.
  - the air is clear: biome fog (including shader-pack fog) and atmosphere particles fade out
    while the player stands on a line.
- **Leylines are found by following the land.** A line's influence eases from full at its edge
  to nothing about 1,200 blocks away, with no sharp boundary:
  - surface plants and trees are all kept at a line's edge, with up to one extra placement in
    the inner half of the taper, thinning to about 15% far from any line, varied by a soft
    noise so the thinning is patchy. Far from any line, forests open into scattered trees. The
    Verdant Canopy keeps 55%. Cave and seabed vegetation is unchanged.
  - the chance that a tree with a laced form grows laced falls from every one at the edge to
    1 in 20 far away.
  - the chance that a tree grows in its larger leyline shape falls with the square of the
    influence (unlaced oak, jungle, mangrove and pine trees grow as their vanilla big forms).
  In a test world, 74% of tree tops just off a line near a node were laced, much as on the
  line itself (76%), against 3% about 3,900 blocks from any line.
- **`/agartha find leyline` and `/agartha tp leyline`** find or teleport to the nearest point
  on a leyline; `leyline_node` targets the nearest node (standing-stone ring and Vril well).
  The debug target `leyline_far` finds the surface point within about 4,000 blocks that lies
  furthest from every line.
- **The Overworld's floor is Crustglass.** Bedrock at the bottom of the Overworld generates as
  Crustglass instead, so the world floor can be mined with a diamond pickaxe.
- **Falling through the world floor.** Mining through the Crustglass floor (outside a Maw) and
  dropping in, in the Overworld or Agartha, crosses to the other dimension: the player lands in
  an open, dry cave low down near the same coordinates, away from water and lava, or on the
  nearest safe surface if no cave is near. Before, the fall led into the void.
- **Deepwheat farming and new foods.** Deepwheat Seeds plant the crop; harvested Deepwheat is
  a separate item. Three deepwheat in a row bake **Deep Bread** (6 hunger, 0.7 saturation),
  and one deepwheat crafts into 2 seeds. A coconut splits into 2 edible **Coconut Halves**
  (3 hunger). All four items have dark violet textures, and each recipe unlocks in the
  recipe book.
- **Healing hot springs.** Standing or swimming in water in the Hot Springs gives a gentle
  Regeneration I that lasts about 5 seconds after you leave.
- **Agartha's fog veils the low sky.** In hazy biomes the sky near the horizon fades into the
  fog colour as terrain does, from below the horizon to a little above eye level (solid to 6°,
  gone by 24°), so the far shore's horizon disappears into the haze while the sky overhead
  stays clear. The veil is solid in Mistwood, the Dreaming Expanse and the Ominous Woods,
  about half strength over volcanoes and the Ember Basin, and absent in clear biomes. It eases
  between biomes, lifts over leylines with the fog, stays off in Maws, and follows the Biome
  Fog setting.
- **Shader packs keep biome fog** in the Dreaming Deep, Dreaming Expanse, Azure Caverns,
  Mistwood and Foggy Hills. Each biome's fog colour and distance reach the pack, and blend
  smoothly between biomes. Under a shader pack, Mistwood's fog sits twice as far out as
  without one (thickest at about 125 blocks), since packs thicken fog. These biomes also keep
  their fog distance with Distant Horizons. Packs that fade fog through the Darkness effect
  fade to black rather than the biome colour.
- **Agartha settings in the Mods menu.** Mods → Agartha → Config edits the client settings
  (atmosphere particles, Agartha sky, biome fog, shader-pack fog, crossing effects, seam
  window, leyline sparks) and, in a world, the server's debug setting. Shader-pack fog and
  leyline sparks are new toggles.
- Vael axes strip logs and scrape/wax-remove blocks, Vael hoes till soil, and Vael shovels
  flatten dirt or extinguish campfires, like their vanilla counterparts.

### Changed

- **More, bigger, deeper, cascading hot springs.** Springs are larger (wider lobes, up to five
  per pool), settle into rolling ground, and are deeper: pools 2–4 blocks deep (was 1–3) and
  basins 4–6 (was 3–5), stepping down a block at a time from the shore. Most (70%) come in
  clusters of up to three smaller satellite pools set just past the main pool's shore where the
  ground falls away, each fed from the main pool by a stepped stream, so higher springs spill
  down into lower ones. Neighbouring springs join up too: where another spring's pool lies
  within about 26 blocks, the higher one spills into the lower. About half of all streams run
  two blocks wide. Rims are grass, moss, or a mix of both, with mossy raised edges. Geysers are
  placed first, so they keep their spots. Pool steam rises about three times as often, and open
  spring water steams, bubbles and splashes around the player. In a test area (seed 12345, 4
  regions) the Hot Springs held 69 main pools, 37 satellites and 72 streams (43 joining main
  pools, 29 to satellites; 29 two blocks wide), against 39 streams before.
- **Polar Maws are far rarer.** 1 chunk in 23,040 is a candidate in both dimensions (was 1 in
  360 in the Overworld and 1 in 400 in Agartha), roughly one Maw for every 16 snowy biome
  areas. Every crossing still arrives at Agartha's hub Maw, and the Polar Compass still finds
  Maws generated at the old rates. With Maws this rare, the compass (4,096-block range) often
  finds none nearby.
- **The Maw crossing starts lower**: two blocks below the top of the return platform, in both
  dimensions (it started three blocks above it).
- **No fog in Maws.** The shaft stays clear; the Maw's fog only closes in during the crossing
  itself.
- Maws that open wide at the bottom show a seam window as wide as their opening.
- **Deepwheat needs water.** Like wheat, Deepwheat Seeds plant only on farmland, and the crop
  grows only on hydrated farmland (wild plants on grass: water within 4 blocks, or rain).
- **Vril crystal glows brighter** (light level 12, was 4), and its top and bottom faces carry a
  + of the vein, so the veins of stacked crystal link up.
- Volcanoes hosted by Volcanic Beach and Volcanic Cliffs are now small cinder cones
  (roughly 14–35 blocks in radius and 20–33 blocks tall before biome-edge shrinking).
- Volcano-biome cones now vary much more: small cinder cones, mid-sized cones and giants up to
  1.3× the old reference size, some broad and squat, some giants with wide calderas.

### Fixed

- No brown smudge around the Black Sun: the sky straight overhead was one flat brown colour;
  the far shore now continues as land across the zenith, with every sky variant and graphics
  preset.
- Trees no longer grow into each other at biome edges (or among a leyline's extra trees): a
  tree is skipped where another trunk already stands within 3 blocks.
- Cloudcedar mist moss no longer generates resting on leaves or the forest floor, where it
  looked like dropped clumps: hanging curtains (mist moss, catkins, coral fruit, blossom vines)
  only hang where at least two blocks of open air stay below them.
- **Wild Deepwheat, Dreamroot and Lanternfruit generate again.** None had been generating:
  the crops refused grass and moss, and their light check failed during world generation,
  before light exists. They now grow on grass, dirt, podzol, moss and farmland, and generate
  in small patches of mixed ages, from young to ripe, under the canopy. In a test world, wild
  Deepwheat went from none to about one plant per Verdant Canopy chunk. Planted crops still
  need light to grow; on moist farmland Deepwheat ripens in about an hour.
- Fully grown deepwheat drops deepwheat and 0–3 seeds (more with Fortune), like wheat;
  unripe deepwheat drops one seed. Deepwheat items in existing worlds become harvested
  deepwheat, which no longer plants.
- Coconut clusters drop 1–3 coconuts.

### Known issues

- The Dreaming Expanse's floating islands can write blocks outside their chunk's write area
  during generation ("setBlock in a far chunk" in the log). This predates 0.1.3.

### Performance

- After optimization work, World-generation throughput rose **9.5%**, from **35.57 to 38.95 chunks/s**, across five Agartha runs on each of three seeds. Agartha reached **92.2%** of the previous suite’s vanilla median of **42.24 chunks/s**, up from **84.2%** against the same baseline. All 15 Agartha runs completed without chunk failures. Five-pass comparison
- Caching climate noise by column reduced median biome-generation time per run from **4.93 to 2.93 seconds**. Skipping dry sections during fluid activation and distant leyline checks helped reduce feature time from **5.64 to 4.41 seconds**.
- Large Duskwood crowns reuse chunk and block-state reads during foliage placement. The profiler showed no measurable speedup for Duskwood itself.

## [0.1.2-pre-alpha] - 2026-12-03

Laced forms for nearly every tree, a winged Vael chestplate, glowing enchanted Vael gear,
rougher seabeds, ice floes, irregular hot springs, toxic swamp water, and a Maw window
that shows more of the far sky. **Use a fresh world** to see the world generation
changes: chunks that already exist are not regenerated.

### Added

- **More laced trees.** Frostpine, Bonewood, Crimson Maple, Moonbirch, Brinewood,
  Sinterwood, Cloud Cedar, Galewood and Cinderthorn now have Vael- and Amber-laced forms.
  So do the vanilla trees that grow in Agartha: oak, birch, spruce, jungle, acacia, dark
  oak, mangrove, cherry and pale oak. Palms have a Vael-laced form and Dreambloom has an
  Amber-laced form. Each set has a log, a wood, stripped forms of both, leaves and a
  sapling. Logs glow at light 4 (Vael) or 6 (Amber), and leaves at 2 or 3. Laced trees grow
  naturally: about 2 in 5 trees of these kinds are laced. The colour follows the biome
  where the original laced trees do, and is otherwise split evenly. The saplings grow
  laced trees.
- **Laced blocks can be mined.** Every laced log, wood and leaf block, old and new, drops
  itself when mined with Silk Touch. Without Silk Touch, logs and wood drop the unlaced
  block, and leaves drop as their unlaced leaves do.
- **Enchanted Vael gear glows.** Enchanted Vael tools and armour show glowing violet
  laced veins in the inventory and, for armour, when worn.
- **Winged Vael Chestplate.** Craft a Vael chestplate with an elytra, or combine them in an
  anvil (chestplate left, elytra right, 5 levels). The new chestplate keeps the armour,
  enchantments and damage of the Vael chestplate you used, and glides like an elytra.

### Changed

- **Hot spring pools are irregular and more common.** Pools have lobed, uneven shores and
  deepen towards the middle. Each Hot Springs chunk now tries for a pool, instead of 1 chunk
  in 4. In a test world, pools were about 5 times as common as before.
- **Sadistic Swamp water is toxic.** Standing or swimming in water in the Sadistic Swamp
  and Sadistic Swamp Hills poisons you. Creative and spectator players are unaffected.
- **Icy seas freeze in floes.** The sea surface is a patchwork of ice and open water
  instead of one sheet of ice.
- **Ocean floors are rougher.** Seabeds have ridges, hollows and mounds. Their height grows with
  depth, up to about 16 blocks in deep water, so shallow floors stay gentle.
- **Vael ore is easy to find in Agartha.** Veins are larger (size 6 instead of 3), get four
  placement attempts per chunk (up from three), and spread over Y 30–110 instead of
  Y 45–93. Fewer veins are lost where they touch caves.
- **Polar Maw placement.** Maws are just as rare in the Overworld (1 chunk in 360), but
  only form in snowy and icy land biomes, including Snowy Taiga. In Agartha they form in
  the Frostspire Ranges, 1 chunk in 400. Which chunks get one is decided by the world seed,
  so the compass can find them before they generate. Gape-shaped Maws whose rim would be
  open become a plain shaft instead of no Maw.
- **The Polar Maw seam is a window.** Looking down at the seam, you see what you will see
  after crossing: the view from the far Maw's return pad up its shaft to the sky, as if
  through an opening. The far shaft's packed ice walls are lit like the shaft you stand
  in, and the far sky shows day or night. It moves
  with you as a real opening would. Only the lowest part of the far shaft is drawn, fading
  into the sky, and the sky is widened like a wide-angle lens, so even from high above the
  seam you see the Black Sun or the overworld sun and the sky around it, not just a small
  patch of sky. Under Iris, the window renders after the shader pack finishes the frame;
  the painting remains with the client option `seam_portal` (in `agartha-client.toml`)
  turned off.
- **The Black Sun sits 18° east of overhead** instead of straight overhead.
- Agartha's custom skybox renders even when ShaderBlocks disables the vanilla skybox.
  The skybox and Black Sun render after Iris composites the scene, so shader packs such
  as Solas v3.9 no longer replace them.
- **Maws no longer build the mirrored shaft section above the seam.** The window shows the
  far Maw instead. Crustglass now floors the bottom layer around the seam. Maws generated
  before this update keep their mirrored section.

### Fixed

- Sinterwood crust around hot springs had see-through gaps in its texture. It is now
  fully opaque.

### Performance

- Full world-generation benchmark (3 seeds × 3 runs against vanilla Minecraft 26.1.2):
  Agartha generates **37.26 chunks/s**, **87.9%** of vanilla's 42.37 chunks/s, above the
  85% release gate. Per seed the ratio is 0.91, 0.80 and 0.90; seed 24680, where vanilla is
  fastest, is still the weak spot. The slowest generation stage (noise) peaks at 17.47 ms
  at the 95th percentile, under the 20 ms limit. The rougher seabeds and the new trees and
  pools cost about 5% more noise time and 9% more feature time than 0.1.1.

## [0.1.1-pre-alpha] - 2026-12-03

Recipes that failed to load now work, the Polar Compass arrives, and the cave layers are
rebalanced. **Use a fresh world:** cave biomes and Polar Maw positions change in newly
generated chunks, and existing chunks are not regenerated.

### Added

- **Polar Compass.** Craft a compass surrounded by 4 packed ice and 4 snowballs. It points
  to the nearest Polar Maw within 4,096 blocks, including Maws in chunks you have not
  explored yet, and spins when none is that close. Inside Agartha it points to the Maw hub
  you arrive at, your way home.
- Recipes for all 66 wood and stripped wood blocks (4 logs make 3).
- Vael ore blocks (for example, mined with Silk Touch) can be smelted or blasted into Vael
  ingots.
- **Agartha recipes appear in the recipe book.** Each recipe unlocks when you pick up one of
  its key ingredients, as vanilla recipes do.
- Source release tools: `compress_screenshots.py` (shrinks PNG screenshots below an upload
  size limit), `feature_order.py` (checks biome feature order) and `sample_screenshots.py`,
  which the README already described but the source release left out.

### Changed

- **Cave biomes are shared about evenly.** Under land, the Understory, Azure Caverns and the
  Dreaming Deep each take about a third of the caves. The Understory fills the deep layer
  (below about Y 52), Azure Caverns the high layer (about Y 56–92), and the Dreaming Deep
  runs in connected pockets through both. Before, Azure Caverns took most of the cave space
  and the Understory was rare.
- **Polar Maw placement.** Maws are just as rare (1 chunk in 320), but which chunks get one
  is now decided by the world seed, so the compass can find them before they generate.
  Gape-shaped Maws whose rim would be open become a plain shaft instead of no Maw.
- **Polar Maws follow the terrain in both dimensions.** Shaft walls follow the local
  slope, and marker pillars extend down to lower ground.
- **Polar Maws in Agartha are as common as in the overworld.** In the Frostspire Ranges a
  chunk gets a Maw 1 time in 356, which gives the same number of Maws per area of suitable
  terrain as overworld cold biomes.
- **Laced trees are common where they grow.** About 2 in 5 trees are Vael- or Amber-laced
  in the biomes that have them (and Vael-laced near leyline markers), instead of 1 in 50
  (1 in 10 near markers). Where both kinds can grow, they split about evenly. Natural
  tropical palms are Amber-laced 2 times in 5 too. Saplings are unchanged.
- Old-growth spruce taiga is less common (about 2% of the surface instead of a large share
  of the cold forest climate).
- Each wood's sign is crafted from that wood's planks, and each wood's ladder needs one of
  its planks in the middle. Before, every sign used oak planks and every ladder recipe was
  the same as vanilla's, so only one of them could ever be crafted.
- Updated Vael Robes textures.

### Fixed

- Vael tool, armour and raw Vael smelting recipes failed to load and could not be crafted.
- Fog, sky and water colours now change when you go down into a cave biome. Before, they
  kept the colours of the surface biome above until you moved sideways.
- Plants no longer grow on top of Agartha trees and giant mushrooms, and bone/froglight
  mushrooms no longer grow on other plants or under tree canopies. (The 0.1.0 changelog
  listed these, but the 0.1.0 jar was built just before they were added.)
- **Biome generation is deterministic.** Where two biomes claimed exactly the same climate,
  the one you got depended on which chunks had generated before, so the same seed could
  give different biomes. Each overlap now has one winner: Icy Seas, Woodland Edge and
  Volcano win theirs, and native Agartha biomes win over vanilla ones elsewhere.
- Vael ore and the other Agartha ores now generate in every biome of the dimension. The
  vanilla-style biomes (for example badlands, desert, snowy slopes and stony peaks) had none.
- Finding a Polar Maw with `/agartha find polar_maw` no longer logs "Unprimed heightmap"
  errors.
- The Agartha creative tab shows the Agartha logo. Before, its icon texture sat outside
  the item texture atlas, so the tab showed the missing-texture pattern.

### Performance

- Full world-generation benchmark (3 seeds × 5 runs against vanilla Minecraft 26.1.2):
  Agartha generates **37.95 chunks/s**, **85.5%** of vanilla's 44.41 chunks/s, just above
  the 85% release gate. Per seed the ratio is 0.95, 0.83 and 0.87. Seed 24680, where
  vanilla is fastest, is the weak spot. The slowest generation stage (noise) stays at
  16.68 ms at the 95th percentile, under the 20 ms limit.

## [0.1.0-pre-alpha] - 2026-12-03

First public release. Agartha is in Pre-Alpha: the dimension, its world generation
and the way into it are playable. Magic, creatures, structures, quests and the story
are not in yet (see the roadmap in the README).

### Requirements

- Minecraft 26.1.2 with NeoForge 26.1.2.129
- Java 25
- GeckoLib 5.5.2 for NeoForge (the Fabric build does not work)

### Added

**The Hollow Realm dimension**
- A hollow tropical inner world beneath the polar ice, with its own terrain, caves,
  oceans and sky.
- 56 Agartha biomes across cold peaks, fog forests, jungles, shores, oceans, cliffs,
  highlands, wetlands, volcanic regions and caves, including 12 Agartha versions of
  vanilla biomes. The full list is in the README.
- Climate-based biome selection. Ocean, coast and inland biomes are kept apart, so
  shores ease from sea to land, and biomes blend gradually at their borders.
- Three cave layers with their own biomes: Azure Caverns, the Dreaming Deep and the
  Understory. Fog and atmosphere change as you descend into them.
- Volcanoes with craters and lava flows, canyons, coastal cliffs, hot springs,
  geysers, crystal deposits and floating Dreaming Expanse islands.
- Agartha tree families and giant mushrooms (Dreamcap, Azurecap, Pearlcap and
  bone/froglight mushrooms). Forests are mostly Agartha trees, with some vanilla
  trees mixed in. Plants do not grow on top of Agartha trees or mushrooms, and the
  bone/froglight mushrooms do not grow on other plants or under tree canopies.
- Agartha stone, ores and flora.

**Getting there: Polar Maws and the Threshold**
- Rare Polar Maws in cold Overworld regions: a dim blue entrance and an open shaft
  down to the world seam.
- The Threshold crossing: the fall slows, mist and drifting light fill the view, and
  you arrive at a mirrored Maw hub in the Frostspire Ranges.
- An alternative way in or out by mining Crustglass at the seam (diamond-tier pickaxe
  or better).
- Elytra flight, leashed animals, tamed companions and mounts travel through with you.
  Return trips are shorter after the first crossing.
- The crossing respects reduced-motion settings.

**Sky and atmosphere**
- A fixed-position Black Sun sky that keeps the vanilla day/night light cycle.
- Biome-specific fog, sky and water colours.

**World rules**
- Vanilla monsters do not spawn naturally in Agartha, including from spawners.
  Passive wildlife still spawns, and commands and spawn eggs still work.
- Vanilla structures such as villages do not generate in Agartha.

**Commands** (cheats or operator required)
- `/agartha tp` to travel to the dimension.
- `/agartha find <biome>` to locate any Agartha biome, and `/agartha find polar_maw`
  to locate a Maw in nearby explored Overworld terrain.
- `/agartha debug ...` for surface, world-generation profiling and crossing tests.

**Tools for testing**
- Headless seed validation and a world-generation benchmark against vanilla
  (`tools/validate_seed.sh`, `tools/benchmark_worldgen.sh`).
- A screenshot script for vanilla, Complementary Reimagined and Distant Horizons
  set-ups (`tools/sample_screenshots.py`).

### Performance

In the full headless benchmark, Agartha generated chunks at 94.3% of vanilla's
median speed (39.76 vs 42.17 chunks/s) over 15 runs on three seeds.

### Compatibility

- Tested with Complementary Reimagined: glowing ores and waving foliage work. The
  custom sky and lighting may not load correctly in other shaderpacks.
- Tested with Distant Horizons, with and without Complementary Reimagined. No other
  LOD mods are supported yet.

### Known limitations

- Not every combination of biome, cave, ocean and Maw has been checked in-game.
- Multiplayer crossing is implemented but untested.
- Performance and shader behaviour vary with hardware and modpack.
- Textures, biome tuning, caves and tree types will still change. Vanilla-based
  biomes may be reworked or replaced.
- Updates may need a fresh world: chunks that already exist are not regenerated.

[0.1.2-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.2-pre-alpha
[0.1.1-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.1-pre-alpha
[0.1.0-pre-alpha]: https://github.com/h3rzkrn4nk/MCAgartha/releases/tag/v0.1.0-pre-alpha
