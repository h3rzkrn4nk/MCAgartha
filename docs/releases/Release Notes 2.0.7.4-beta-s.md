# Agartha 2.0.7.4-beta-s for Minecraft 1.21.1

Various magic balancing updates.
Snapshot update from **2.0.7.3-beta-s**, dated 10 December 2026.

- Shadowsight now uses a quadratic brightness curve: levels 2–9 brighten more slowly, from 6% at level 1 to 35% at level 10.

## Hollow progression and Bloodletting

- **Vampyrism** replaces Eyes of the Understory at Hollow tier 2. Creature kills remove **0.5 percentage points of corruption**, even at full Vril. Player kills do not count.
- Hollow no longer grants passive Night Vision. Cast Shadowsight to see in the dark.
- Natural health regeneration restores **half the normal health** while Hollow is active, whether primary or secondary. Quieting Hollow restores normal regeneration. Healing spells, potions and Regeneration are unaffected.
- **Bloodletting:** hold a Hollowbone Focus in either hand and press Agartha Action (default **V**) to sacrifice **5 hearts** and remove **5 percentage points of corruption**. Cooldown: **30 seconds**. Requires more than 5 hearts; armour and absorption do not pay the cost.
- Successful Bloodletting produces hurt and escaping-soul sounds with damage and drain particles. The caster also receives a hurt animation, a focus swing and particles near eye level for first-person feedback.

## Shadowsight and Hollow lessons

- Shadowsight brightness rises from **6% at level 1** to **35% at level 10**. Hollow lessons provide a **25% minimum**.
- Its cooldown is at least **5 seconds longer than its actual duration**, including duration modifiers and the level 5 duration bonus.
- Hollow labyrinth lessons are pitch black without Shadowsight.
- In the Hollow Step lesson, Shadowsight is bound to **left click/saved slot 1** and **Quick Cast 3**. Hollow Step remains on **right click** and **Quick Cast 2**.
- Corrected Shadowsight lighting in vanilla rendering and exposed its strength to Iris shader packs. Shader night dimming now leaves room for the spell's light.

## Agartha night lighting

- Unlit terrain becomes black at midnight while nearby block lights and vision effects remain usable.
- Shader nights use stronger dimming and fade distant terrain to black sooner. Nearby block light reduces the dimming.
- Vanilla and shader darkening share a smooth dusk/dawn curve, reaching full darkness at midnight.
- Preserved full-bright hotbar icons and text during dark lessons.
- Fixed Hollow daytime sleep advancing to morning after the first world day: it now advances to the next nightfall on the shared Overworld clock.

## Guide

- Daytime sleep requires an active Hollow Path in either slot. Quieted Hollow uses normal nighttime sleep.

- Hollow sleep eligibility now follows the clock rather than cached sky brightness, so daytime and noon permit sleep regardless of weather or lighting updates.

- Fixed crouch-right-clicking a dormant Star Lens with an empty main hand being skipped in 1.21.1, including when the off hand holds an item. The lens now turns for alignment.

- Added focus recipes, magic crafting recipes and all five brewing recipes to the Vril Magic System guide, including how to obtain Mist Tea.

## Validation

- Both snapshot builds and automated tests passed. Rendering and sound changes require in-game checks with the player's shader pack.

