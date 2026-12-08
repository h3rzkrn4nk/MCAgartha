# Agartha: The Hollow Realm — Beta 2.0.7.0 (development build)

**Version:** `2.0.7.0-beta-d` (jar `agartha-26.1.2-2.0.7.0-beta-d.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge) · optional: **Curios API** 15.0.0+26.1.2

> **Pre-release.** A Beta development build for playtesting, published on GitHub only.

> **Update, 2026-12-08:** the jar was replaced. The Jungle Temple no longer hangs in the air on slopes: it sits at the lowest ground beneath it and is cut into the higher side. Temples already generated stay as they are. Download the jar again; worlds carry over.

**The first big structures, a taller sky and faster world generation.** For the shrines, rituals and lesson dreams, see the [2.0.6.2 release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/v2.0.6.2-beta-d/docs/releases/Release%20Notes%202.0.6.2-beta-d.md).

> **Back up your worlds first.** Agartha's build limit rises from Y 383 to Y 767. Worlds from `2.0.6.3` open with the taller sky, and existing terrain stays as it is. The new structures appear only in chunks you haven't visited yet.

## New structures

- **Castle in the Sky.** A huge overgrown castle, 388 × 304 × 389 blocks, floating 280 blocks above Verdant Canopy. It's very rare: about one in every 12,000 × 12,000 blocks. Built by theio25 ([Laputa: Castle in the Sky on Planet Minecraft](https://www.planetminecraft.com/project/laputa-castle-in-the-sky-4457295/)) and used with permission.
- **Jungle Temple.** A stepped stone temple overgrown with leaves, with burning braziers and two chests of loot, in Verdant Canopy and Sparse Jungle. Built by BlockyNights ([Jungle Temple on Planet Minecraft](https://www.planetminecraft.com/project/jungle-temple-3623375/)).
- **Seeker Observatory.** A large observatory floating 64 blocks above Cloudbreak Highlands, Crystal Highlands and Jagged Peaks.

You'll need a way to fly to reach the floating ones. Their chests, barrels and lecterns are empty for now.

## Changes

- **Taller sky:** the build limit in Agartha is now Y 767, to make room for the floating structures. The terrain itself is unchanged.
- **Faster world generation:** Agartha now generates chunks about as fast as vanilla (1.007× vanilla's speed in our benchmark, up from 0.86× in earlier builds). Terrain is generated exactly as before.
- **Loot fixed:** the Hollowed shrine ruin, Wayfarer camp and Abandoned Vael Outpost caches have random loot again instead of the same items every time. The Hollowed ruin always holds the two black candles its ritual needs.

## Known issues

- **No way up yet** to the Seeker Observatory or the Castle in the Sky other than flying.
- **The Castle's water** can spill over its open edges.
- **Slower world generation around a Castle in the Sky:** the chunks around a castle generate about 12% slower than the same area without one, because each chunk places its 16 × 16 slice of the 3.4 million-block build. Expect a short stutter when you fly toward one, especially on slower machines. Elsewhere world generation is unaffected.
- **Wayfarer camps have no Offering Bowl.** Bring one for the Waymarking.
- **Rituals are hard to discover:** apart from waking a shrine, nothing in game lists them. The [2.0.6.2 release notes](https://github.com/h3rzkrn4nk/MCAgartha/blob/v2.0.6.2-beta-d/docs/releases/Release%20Notes%202.0.6.2-beta-d.md) have the tables.
- **Cleansing stops at 75% corruption:** from there it needs a quest that isn't in the game yet.
- **Not tested in multiplayer.** The dreams are still built for one player.
- **Placeholders:** many blocks, items and icons, the dream arenas and the Guardian's model use temporary art.

Full details: [Development changelog](../../CHANGELOG_d.md).
