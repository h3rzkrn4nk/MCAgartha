# FAQ and Troubleshooting

## Versions

**Which Minecraft versions does Agartha run on?**
26.1.2 and 1.21.1, both on NeoForge. Each has its own jar, and its own versions of Java, GeckoLib and Curios. Agartha Assets is the same file for both: see [Install](Getting-Started.md#install).

**The game says a mod is missing or has the wrong version.**
Nearly always it is GeckoLib or Agartha for the other Minecraft version, or Agartha Assets is missing. Compare your files with the [table](Getting-Started.md#install).

**Can I move a world between 1.21.1 and 26.1.2?**
Don't count on it. Going back to 1.21.1 never works, and going forward is untested. Start a new world.

### What differs on Minecraft 1.21.1

The 1.21.1 build has the same world, magic, bosses and gear.

Plants, animals and blocks that Minecraft itself only added after 1.21.1 are missing or replaced: no nautiluses, copper chests, firefly bushes, wildflowers or leaf litter, and Agartha's own pale wood stands in for pale oak.

## Getting there

**I can't find a Polar Maw.**
They are very rare. Go to snowy or icy land, take soundings every few hundred blocks and follow the deeper readings. Or use a Polar Compass, moving on whenever the needle spins. See [Reaching Agartha](Reaching-Agartha.md).

**Is there another way in?**
Yes. Dig down to the bottom of the Overworld with a diamond pickaxe and break through the Crustglass.

**I'm in Agartha. How do I get back?**
Your Polar Compass points to the Maw you came by. See [Getting home](Reaching-Agartha.md#getting-home).

## Playing

**What should I do next?**
Open the journal (`J`) and press `H` for a hint. The overall goal is on [The Black Sun](The-Black-Sun.md).

**Where are the quests? What about faction reputation?**
Both are switched off in this version. You can finish the game without them, and every trader treats everyone the same. They are planned to get implemented as a separate add-on.

**My spell won't cast.**
Check that the Effect [accepts your Form](Glyphs.md), that its Path is active and high enough, and that it isn't still on cooldown. The Leyline modifier only works on a leyline.

**The ritual doesn't start.**
Only a **Spiritwood Staff** starts rituals. The bowl glows while its contents belong to some rite; if it is dark, something in it is wrong. Spent crystals don't count. See [Shrines and Rituals](Shrines-and-Rituals.md#how-a-rite-works).

**My shrine went to sleep.**
That's normal. Learning a glyph, raising a tier and a few other things put it to sleep until you wake it again. Every shrine can be woken only 1 to 5 times.

**I lost the Threshold Fragment.**
You can [craft another](Recipes.md#focuses-and-magic).

**I lost a verse.**
Beat its boss again. The Guardian of the Threshold can only be fought once, but its verse comes back when you open *Dream status* in the journal.

**A boss fight reset.**
An arena left empty for 30 seconds resets.

**Can I play on Peaceful?**
Yes. Four of the bosses give way without a fight and still count.

**Do vanilla monsters live in Agartha?**
Not by themselves, not even from spawners. The Hollowed do. See [Creatures](Creatures.md#the-hollowed).

**Is there multiplayer?**
It is built to work, but hardly tested. Bosses are tuned for one player and the dreams are made for one dreamer.

## Graphics and other mods

**Why does the land look flat?**
With Distant Horizons or Voxy, it stays flat. Otherwise check *Hollow World Curvature* in the [settings](Getting-Started.md#settings-worth-knowing).

**Do shader packs work?**
Yes; Complementary Reimagined is the tested one. If a pack's fog looks wrong, turn off *Shader Pack Fog*.

**The crossing makes me dizzy.**
Turn off *Crossing Effects*, and set the curvature to 0.

**Where is the music?**
Six bosses have music that loops and changes with each phase. The Guardian of the Threshold stays silent. After a boss fight it stays quiet for two minutes. Land, sea and caves each have their own playlist. The playlists mix Agartha's own music with pieces from Minecraft's first soundtrack, and no track repeats until the rest of its playlist has played. There are three to seven minutes of quiet between tracks. Agartha's own sound effects are switched off for now, and final textures are still planned.

## Worlds and updates

**Can I update an old world?**
Start a new one for this version if you can. If not, back it up first: new chunks won't line up with old ones, and structures only appear in chunks you haven't visited.

**Can I use C2ME?**
Yes, but it changes a small share of the terrain. Adding or removing it later can leave small seams. Its OpenCL add-on needs Java 25, on Minecraft 1.21.1 too.

**How do I report a bug?**
See [Contributing](../../README.md#contributing) in the README.

<!-- generated:nav -->

---

← [Climbing](Climbing.md) · [Wiki home](README.md) · [The Hollow World](World.md) →

<!-- /generated -->
