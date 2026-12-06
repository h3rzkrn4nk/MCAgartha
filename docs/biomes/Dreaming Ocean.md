# Dreaming Ocean

The Dreaming Ocean is a rare surface ocean biome where the Black Sun's reflection behaves like a second sky. It is not simply a deeper ocean: the horizon bends, distant terrain appears briefly in the water, and sound travels in the wrong direction. The biome is a late-exploration route and a natural location for wrecked expedition ships.

## Identity

| Element | Direction |
| --- | --- |
| Climate | Mild to warm, humid, offshore; uncommon and separated from ordinary ocean bands |
| Terrain | Broad calm water, submerged shelves, isolated dream-islets and deep vertical sinkholes |
| Palette | Midnight teal water, pearl-white foam, violet glassy highlights and pale dream coral |
| Ambient life | Glow-jellyfish, dream rays, sleeping reef creatures and rare astral visitors |
| Resources | Dreamroot, pearl, dream coral, astral kelp and fragments of explorer journals |
| Hazards | False horizons, undertow currents, drowned ruins and short-lived hostile manifestations |

## Generation rules

- Keep the biome rare enough that a player can encounter several ordinary ocean regions before finding one.
- Place it in broad offshore cells so the player can recognize the boundary from the water color and altered ambient music.
- Generate wrecked ships near the transition between Dreaming Ocean and ordinary ocean, with a smaller chance in the biome interior.
- Use dream islets and submerged shelves as navigation landmarks, but keep a clear deep-water route for boats and the Spirit Skiff.
- Avoid putting the biome directly beside the Astral Realm access point; the ocean should foreshadow astral travel without replacing its quest gate.

## Player experience

The first crossing is quiet and navigable. After the player reads a wrecked-ship journal, the ocean gains occasional impossible details: a ship sailing below the surface, stars reflected at noon, or a distant island that disappears when approached. These are telegraphing effects, not random teleports or unavoidable damage.

The final journal points toward the special drop required to begin the late magic quest. It should identify a place and a symbol, not reveal the entire solution.

## Implementation notes

Add the biome to the biome matrix only when its climate cell, terrain profile, placed features and water behavior are implemented. Until then, this page is the content specification and acceptance target. Validate it across fresh seeds for navigation, ship visibility, ocean-floor continuity and the absence of accidental soft-locks.
