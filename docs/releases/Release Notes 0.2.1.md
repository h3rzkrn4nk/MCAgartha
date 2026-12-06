# Agartha: The Hollow Realm — Alpha 0.2.1 (development build)

**Version:** `alpha-0.2.1-dev` (jar `agartha-26.1.2-alpha-0.2.1-dev.jar`) · **Minecraft** 26.1.2 · **NeoForge** 26.1.2.129 · **Java** 25 · requires **GeckoLib 5.5.2** (NeoForge)

> **Pre-release.** This is a development build from the `alpha` branch, published **only on GitHub**. It is not on CurseForge or Modrinth, and it is not the public Alpha release. It is for playtesting the magic prototype: numbers will change between builds, and worlds made with it may not carry over to later ones.

The first taste of Vril magic. Every leyline node now holds a Wayshrine; wake it with the Kindling ritual and it becomes the centre of your magic: choose a Path, learn glyphs, build spells on a glyph wheel and cast them with a Spiritwood Staff. Mind your corruption.

> **Use a fresh world.** Wayshrines generate only in new chunks, and the magic data of earlier development builds isn't migrated.

The full player guide, with every number, is **[Vril Magic System](../magic/Vril%20Magic%20System.md)**.

## Highlights

### Wayshrines and the Kindling
- **Find a node.** Follow a leyline to its stone ring and Vril well; the dormant Wayshrine stands beside the well.
- **Kindle it.** Place an Offering Bowl on the shrine, put in a **Diamond or a Raw Vael**, light **4 candles** within 3 blocks (the well's crystal counts as the circle's crystal), and use the **Spiritwood Staff** on the bowl. It costs 30 Vril and takes 5 seconds. Break the circle and the offering burns.
- **It wakes** with a pillar of light and rings of runes, visible from far away, and gives you **+10 attunement**.
- **Shrines run out.** Each bears 1 to 5 Kindlings, ever, rolled per shrine; its dialog shows how many are left. A shrine that has used them all cracks into an **Exhausted Wayshrine** when it goes dormant. Moving a shrine doesn't reset it.

### The shrine is your hub
Right-click a lit shrine for its dialog:
- **Paths:** awaken the **Keeper** (light, healing, protection), the **Hollow** (shadow and drain, which corrupt you), or both.
- **Learn a glyph:** 10 attunement for a random lesson. You start with no glyphs; the first two lessons give you a Form and then an Effect that works with it, so two Kindlings give you a first spell. A lesson puts the shrine to sleep until it is kindled again.
- **Level up:** buy Path tier 2 with 30 attunement and 10 experience levels, or **widen your well** for +10 maximum Vril at a price that keeps rising (this also puts the shrine to sleep).
- **Rest:** meditate for 3 seconds to refill Vril and cleanse a quarter of your corruption.
- **Inscribe spells:** save up to five spells. **Progress:** everything at a glance, with a hint for what to do next.

### Spells
- Hold **`C`** for the glyph wheel and draw a spell: **Form** (Self or Projectile), then **Effect** (Light, Heal, Ward, Shadow or Drain), then up to two **Modifiers** (Power). Right-click with the staff to cast.
- Saved spells bind with `1`–`5` on the wheel, or fire straight away from **quick-cast keys** (unbound by default, under Controls → Agartha: Vril).
- Cooldowns belong to each Effect, so different spells can be chained.
- The staff wears (250 uses) and repairs with Vril crystal.

### Vril
- Your maximum starts at **50** and has **no cap**. Each earned attunement point adds 0.1 and each widening adds 10.
- **Difficulty matters.** On Peaceful to Normal, Vril trickles back everywhere and faster near a lit shrine or a Vril crystal. On **Hard** it only comes back near a lit shrine or a charged crystal.
- **Crystals run dry**: each gives 100 Vril, then goes dark for good.
- Casting with too little Vril still works, but the missing Vril becomes corruption, and once corruption is full, damage.

### Corruption
- Hollow spells, running your Vril dry, Hollowbone Shards and standing in **Dead Vael Roots** corrupt you.
- At 25% you are **Touched**: a breathing purple veil and whispers (both can be turned off in the client config). For now corruption stops just below 50%. Meditation cleanses it.

## Also changed
- **Leylines** stand out more from the land beside them: just past a line, plants thin to half and fewer trees are laced or large.
- **Fixes:**
  - Agartha's stones need a pickaxe and mine at vanilla stone speed.
  - The Polar Maw's seam window no longer shows a brown haze around the Black Sun.

## Known issues
- **Being playtested.** The magic prototype hasn't had a full in-game playtest yet, and its balance is a first pass. Please report what feels off.
- **Placeholder art:** the Wayshrine, Exhausted Wayshrine, Offering Bowl and Hollowbone Shard textures and the whisper sound are temporary.
- **Only the first stage of corruption** exists; the Seeker and Wayfarer Paths are still to come.
- **Floating islands:** the Dreaming Expanse's floating islands can log "setBlock in a far chunk" errors during generation. They predate this build and are harmless to play.
- **Multiplayer** is still untested.

Full details: [Development changelog](../../CHANGELOG_d.md).
