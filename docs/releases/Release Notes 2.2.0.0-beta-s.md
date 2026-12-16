# Creatures & People Snapshot 1 — 2.2.0.0-beta-s

Agartha is no longer empty. Meet the people living in its camps and hubs, watch for a fish-shaped shadow on the ground, and ride the sky whale that casts it. The Hollowed come in new kinds, one of them waiting under the sea, and the Frostspire Monastery is back on the peaks.

**Beta snapshot for Minecraft 26.1.2** with NeoForge 26.1.2.129, Java 25 and GeckoLib 5.5 or later. Curios is optional.

## New since 2.1.0.0

### Sky whales

- Giant whales, over 100 blocks from nose to fluke, spawn and circle about 80 blocks above the terrain with a shoal of golden lantern fish and cast a fish-shaped shadow on the land.
- No whale shows itself until you have stepped into four of the rare fish shadows that glide over walls and ground at night.
- Step into a whale's shadow and it comes down to that spot for up to 20 seconds. Each whale makes a shadow visit at most once every two minutes. Hold lanternfruit, dreamroot, Aether Silk or a Whale Harness to lure a whale within 100 blocks of you and within 48 blocks horizontally.
- Feed a whale lanternfruit or dreamroot three times, or give it a Whale Harness, and up to four players can ride. The first rider steers, jump climbs and the Agartha action key (**V**) descends.
- A golden whistle calls your whale to you. You get one when a whale first trusts you.
- New items: Aether Silk, the Threshold Fragment, the Whale Harness and the Carpet for the Gale.

### People

- Keepers, Wayfarers, Seekers, the Hollowed, settlement villagers and polar explorers live at camps, faction hubs and intact settlements, including ones already in your world. Each has a random name, skin and height, with 42 new skins.
- Named voices keep a home at their hubs: Tolo at Waymeet, Brann and the Archivist at the High Archive, the Penitent in the Hollowed Warren, and a wandering mystic at some Wayfarer camps.
- **Barter** with them. Offers and prices are rolled fresh every day, and faction goods depend on your standing.
- Choose your friends with care. Everyone but the named voices can be hurt and killed, it costs you standing, and the dead don't return.

### The Hollowed

- Hollowed Archers with bows, Hollowed Casters that throw Shadow bolts and Hollowed Creepers that burst next to you (breaking blocks where mob griefing is on). The plain Hollowed now come in six looks, some carrying swords, axes or armor.
- **Drowned Hollowed** swim, walk the sea floor and drag swimmers toward them with a current. They are a rare sight in dark water, and Atlantis's spawners call them.

### Frostspire Monastery

- The monastery now generates near the summits of Jagged Peaks and Inland Jagged Peaks, and **Meditations on the Peak** can be earned. Built by [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/) ([Church of the Deposition of the Robe](https://www.planetminecraft.com/project/church-of-the-deposition-of-the-robe/)), used with permission. Look in chunks you have not explored yet.

### Atlantis

- The mosaics in the 14 small temples and the two forum galleries are now detailed pictures, and no picture repeats. Athena, Poseidon, Artemis, Apollo, Hermes and Juno (who replaces Hera) appear in varied poses, the paired walls show the contest for Athens, the twins' hunt and Juno sending Hermes out, and one long gallery wall shows Perseus rescuing Andromeda. They are made of a new block, Atlantean Mosaic, which keeps the wall's own stone on its other faces.
- The theatre has a painted backdrop and a lever on the east side of the stage wall, just above the centre doorway. It cycles through Odysseus and the Sirens, Theseus and the Minotaur, Aeneas fleeing Troy and Poseidon's chariot, and the chosen scene stays after a reload. The upper columns in front of it are gone.
- Both appear in newly generated cities. Atlantis chunks you already explored keep their old walls.

### Experimental OpenCL terrain

- Agartha can generate its terrain on the GPU through C2ME's OpenCL add-on `0.4.0-alpha.0.103`. It is off unless you add `-Dagartha.terrain.opencl=true` to the JVM arguments, and worldgen is unchanged without it.

## Changed

- The golden light shafts are gone from Verdant Canopy and from the meditation and Kindling bursts.
- Vanilla animals and other neutral or friendly creatures in Agartha are 1.4 to 1.6 times their usual size.
- The standalone Penitent's Rest is now a square loop of rooms. Ones already generated are unchanged.
- A Keeper who sees a Hollow cast now counts as a witness.

## Fixed

- Agartha's Maws are no longer dark: sea lanterns are set into their walls. Maws already generated get them when you next enter them.
- Twisted and Gape Maws are no longer sealed by rock around the return platform. Sealed ones already generated open when you enter them.
- Atlantis's spawners work: the vanilla Drowned they called were refused in Agartha. In cities already generated they stay as they were.
- Wrecked ships on dry shores no longer float in the air, and new Hollow Shrine ruins are no longer filled in with dirt. Ones already generated stay as they are.

## Performance

World generation in chunks per second on a test machine (higher is better), measured before this release's new mobs and people were added. The percentages compare with vanilla Minecraft.

| Setup | Chunks/s | vs vanilla |
| --- | ---: | ---: |
| Vanilla | 44.7 | |
| Agartha without C2ME | 50.9 | +8% |
| Agartha with C2ME | 43.6 | −11% |
| Agartha with C2ME and OpenCL | 61.8 | +30% |

**Performance will vary depending on your setup.** These figures come from a Ryzen 5 7600X limited to four processors, an RTX 3090 Ti, an 8 GB heap and Java 25. The test requests one chunk at a time, so it doesn't show how C2ME performs during pregeneration or normal play. With OpenCL, the slowest chunks took about 2.5 to 3 times as long as without C2ME, so you may notice stutter.

## Known issue

- With C2ME installed, with or without OpenCL, under 1% of Agartha's blocks generate differently than without it. Adding or removing C2ME on an existing world can leave small seams.

## Credits

- Castle in the Sky: theio25 ([Laputa: Castle in the Sky](https://www.planetminecraft.com/project/laputa-castle-in-the-sky-4457295/)), used with permission.
- Jungle Temple: BlockyNights ([Jungle Temple](https://www.planetminecraft.com/project/jungle-temple-3623375/)).
- Frostspire Monastery: [HolyPlanet](https://www.planetminecraft.com/member/holyplanet/) ([Church of the Deposition of the Robe](https://www.planetminecraft.com/project/church-of-the-deposition-of-the-robe/)), used with permission.
