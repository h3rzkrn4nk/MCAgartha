# Getting Started

What to install, which keys to know, and what to do in your first hours.

## Install

Agartha comes in two builds. Pick the one for your Minecraft version, and get everything else to match:

| | Minecraft 26.1.2 | Minecraft 1.21.1 |
| --- | --- | --- |
| Agartha jar | `agartha-26.1.2-….jar` | `agartha-1.21.1-….jar` |
| Agartha Assets (required, not on servers) | `agartha-assets-….jar` | the same file |
| NeoForge | 26.1.2.129 | 21.1.268 |
| Java | 25 | 21 |
| GeckoLib (required) | [5.5.2 for NeoForge 26.1.2](https://modrinth.com/mod/geckolib/version/xfVfPcoC) | [4.9.6 for NeoForge 1.21.1](https://modrinth.com/mod/geckolib/version/k7D9pAsm) |
| Curios API (optional) | 15.0.0+26.1.2 | 9.6.1 for 1.21.1 |

Put Agartha, Agartha Assets and GeckoLib in your `mods` folder. Agartha Assets holds the music, the sound effects and the sky, so that updates to Agartha stay small. Both builds have the same features, apart from a few plants and blocks: see [what differs on 1.21.1](FAQ.md#what-differs-on-minecraft-1211).

**With Curios**, boss relics, the Vril Gauntlet, the Climbing Clip, the Hollow Crown and diving gear get slots of their own. **Without it**, relics and the clip work from anywhere in your inventory, and the Gauntlet works from either hand.

**Start a new world.** Biomes, terrain and structures have moved since older versions, so new chunks won't line up with old ones. If you keep an old world, back it up first.

## Keys

All of these can be changed in Options → Controls, under *Agartha: Vril* and *Agartha: Climbing*.

| Key | Does |
| --- | --- |
| `C` | Glyph wheel. Hold and release, or tap to keep it open. Needs a [focus](Magic.md#focuses) in hand |
| `J` | Journal: your discoveries, the rites you know, and a field guide to biomes and creatures |
| `V` | Agartha Action. [Clip into a rope](Climbing.md#clipping-in), dive the Spirit Skiff, use a steed's move, steer a sky whale down |
| `H` | In the journal: show or hide a hint about where to go next (off at first) |
| Not set | Quick Cast 1–5: cast saved spells 2 to 6 at once |
| Not set | Toggle climbing |

## Your first hours

1. **In the Overworld,** gather climbing gear. Toolsmiths, shepherds and leatherworkers [sell it](People-and-Trading.md#climbing-gear-in-the-overworld), and you can [craft](Recipes.md#expedition-and-climbing) all of it.
2. **Find a Maw.** Look for an expedition camp in snowy country and follow a Sounding Line or a Polar Compass. See [Reaching Agartha](Reaching-Agartha.md).
3. **Climb down** with rope and pitons, and cross over. See [Climbing](Climbing.md).
4. **You arrive in the Frostspire Ranges.** Bring food and a bed; it is cold, high country. A shaft beside you leads back home.
5. **Find Elder Ilsa** in a Keeper Sanctum, in the forests and jungles below the mountains. She teaches, trades and points the way.
6. **Follow a leyline** to a ring of standing stones and [kindle the shrine](Magic.md#your-first-spell) there.
7. **Turn on the journal hint** (`J`, then `H`) if you're not sure what's next.

## Settings worth knowing

Open Mods → Agartha → Config → Client Settings. The same settings are in `config/agartha-client.toml`.

### World & Sky

| Setting | Does | At first |
| --- | --- | --- |
| Agartha Sky | The black sun, its corona and the far shore; off gives the vanilla sky | On |
| Hollow World Curvature | How strongly distant land curves up, from 0 (flat) to 2. Enter a decimal such as `1.2` or `1,2` | 1 |
| Biome Fog | Each biome's own fog | On |
| Shader Pack Fog | Keeps that haze under a shader pack | On |

### Effects & Particles

| Setting | Does | At first |
| --- | --- | --- |
| Atmosphere Particles | Ash, motes and rain in the air | On |
| Leyline Sparks | Sparks over leylines | On |
| Corruption Effects | The dark screen edge and the whispers | On |
| Crossing Effects | Fog, camera motion and overlays while crossing a Maw. Turn it off if motion bothers you | On |
| Seam Window | A Maw's seam shows the other side; off shows a painting | On |

### Hints & Interface

| Setting | Does | At first |
| --- | --- | --- |
| Boss Floor Markers | Shows boss attacks and safe zones on the floor before they land. See [reading an attack](Bosses.md#reading-an-attack) | On |
| Show Discoveries | Says "New in your journal" when you find a new biome or creature. Off: the journal still records them | On |
| Journal Progress Hints | The same as `H` in the journal | Off |
| Hide Effects That Don't Bind | The glyph wheel hides Effects your chosen Form can't carry | Off |

### Music

| Setting | Does | At first |
| --- | --- | --- |
| Agartha Music | All music written for Agartha, boss themes included | On |
| Vanilla Music | All pieces from Minecraft's own soundtrack in Agartha | On |
| Vanilla Mix-In | How many of the pieces on land, at sea and in caves come from Minecraft, from 0% to 100% | 25% |
| Now Playing in Chat | Says "Now playing" and the name of the piece in your chat whenever the music changes, in every dimension | Off |

On the same page, every piece has a checkbox, sorted by where it plays: **On Land**, **At Sea**, **In Caves** and **Boss Fights**. Some pieces play in more than one place, and you choose for each place separately.

- Buttons at the top of the first three playlists turn all of their Agartha or vanilla pieces on or off. *Boss Music* does the same for every boss theme.
- A piece stops when you turn it off, and another one follows. In singleplayer on Minecraft 1.21.1, that happens when you close the menu.
- With a whole playlist off, no music plays there. With a boss theme off, the area's music plays during that phase.
- `/agartha music current` tells you what is playing. It needs no cheats.

### Server settings

The server config sets how many hostile creatures may be loaded (`hostile_mob_cap`, 70), whether Wayshrines teach every Path (`wayshrine_teaches_all`, off), whether Vril comes back by itself outside Agartha (`vril_regeneration_other_dimensions`, on), and how often [dreams](Magic.md#dreams) come.

<!-- generated:nav -->

---

[Wiki home](README.md) · [Reaching Agartha](Reaching-Agartha.md) →

<!-- /generated -->
