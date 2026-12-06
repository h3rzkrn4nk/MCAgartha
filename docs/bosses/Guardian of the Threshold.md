# Guardian of the Threshold

Engineering plan: [Guardian of the Threshold and its trials](../bosses-technical-implementation/Guardian%20of%20the%20Threshold.md).

The Guardian of the Threshold is a late-game miniboss encountered through recurring dreams. After the player follows the explorer journals to Atlantis and begins **Beyond the Threshold**, sleeping can pull them into a timeless reflection of the Threshold when the encounter conditions are met.

## Dream encounter

The dream can occur only when all of the following are true:

- **Story progress:** the player has begun **Beyond the Threshold** and has reached the point where the Astral Realm route is revealed.
- **Vril:** the player has at least 140 Vril when going to sleep.
- **Attunement:** the player has at least 30 attunement to spend.

The chance is checked when the player sleeps. It is a chance encounter, not a guaranteed event on the first eligible night. The player wakes in a timeless dimension: no day/night cycle advances and the dream arena is isolated from the normal world. Hunger is preserved during trials, then drains normally during Guardian combat so natural regeneration remains hunger-limited. The player's bed remains the anchor for leaving the dream.

At the start of each fight dream (after the 4 trials), the player chooses:

- **Face your fears:** enter the next unfinished trial. Once all four trials are passed, this leads to the Guardian's arena.
- **Wake up:** leave the timeless dimension and return to the bed in the morning without starting the fight.

Choosing **Wake up** does not consume the opportunity permanently. The dream can occur again on a later eligible sleep. The same applies if the player leaves or is defeated: the Guardian remains undefeated, and eligible dreams continue until the player chooses to face it and wins.

## The four trials

The Guardian does not appear immediately. It first puts the player through four minor dreams, each testing a different response to fear. The trials are completed in a fixed order: Air, Mirror, Fire and Water. A successful trial stays passed between dreams, so a player who fails the second trial resumes at the second on the next eligible night. All four must be passed before the Guardian can be faced.

Before each trial a dialogue  with two options appears: "You feel yourself drifting off to some other place.", "You force yourself back to conciousness and awake with a sweat"

The trial spaces are readable traversal challenges rather than combat arenas. They should feel like fragments of a memory that is being assembled around the player: each begins with an animation that removes the obvious escape route.

### Test of Air

The player stands on a chain of 31 pale, floating platforms stretching about 150 blocks over absolute blackness. During a 180-tick intro, they face the retreating gate until tick 160, then turn toward the route during the last 20 ticks. The gate physically retreats from local z=-20 to z=-28 during the intro while the occupied foothold remains safe; no perspective illusion or approach-triggered chase is implemented. Transient platforms turn red for 12 ticks, then physically disappear after 42–54 accumulated standing ticks; stable rest islands remain. Sprint input works during Air, and wind grows as the player advances.

The objective is to follow the route without falling. The route assembles checkpoint by checkpoint as the player advances; stable rests remain available and visual phasing never removes support. The final jump reaches a silent doorway hanging in the air; stepping through it passes the trial.

Falling into the blackness does not kill the player. The dream cuts to the player waking in bed, applies the standard dream-failure cost, and marks the Test of Air as unfinished. The next eligible dream repeats this trial until it is passed.

### Test of the Mirror

The player enters a fog-filled corridor. In the opening animation, the corridor's entrance folds shut like a page turning, the fog seals the doorway, and a tall, dark mirror rises at the far end. The trial has three sequential segments: the first 24 blocks introduce the mirror, followed by 64 blocks of paired normal and corrupted reflections on randomized sides, then a 112-block final passage with a timed shadow gap. Their player-skin reflection appears immediately with translucent corruption; dense fog and unsettling audio surround the corridor. Sprinting is disabled. A large monster silhouette moves behind the reflection and occasionally becomes visible through the fog. By the time control is returned, the only visible route is forward into the mirror.

The rule is strict: keep looking toward the mirror, including avoiding a sideways gaze. The monster threatens the player when they look sideways or away, or retreat. The reflection slowly copies the player's fear, stepping closer whenever the player hesitates, while the corridor behind them fills with fog and false footsteps. The player must keep facing the mirror and walk forward into the reflection. The trial may reset the player zero to two times per phase after substantial progress, returning them to that phase's start without counting a failure; the last mirror is smaller. On contact, the corruption and the monster collapse into a still surface, and the player is woken up, with the test of the mirror marked as completed.

Looking sideways or away beyond the permitted tolerance, attacking the reflection, or retreating along the corridor counts as failure. The monster reaches the player, the screen blacks out, and the player wakes in bed with the standard dream-failure cost. The trial remains unfinished.

### Test of Fire

The player wakes at the edge of a forest under a red, starless sky. The intro begins without fire; afterward a 175-block-long, three-block-wide dirt path runs between an ocean immediately to the left that follows the curve and intact grass and forest on the right. Dense early particles fade with progress, and movement slows progressively up to 45% over 1,800 ticks, clearing on exit. Scripted fire blocks and burning trees intensify the journey without soul lights or global fire spread. Fire and lava cause real hurt within a nonlethal health floor of two; health is restored on return.

The player must stay on the burning pass. The intact forest is an apparent refuge, but stepping off the pass into it makes the trees close around the player; entering the water pulls them beneath the surface. Neither is a valid shortcut.  Both wake the player and fail the trial. The pass rises out of the trees and becomes a steep volcanic slope. At the summit, the only way forward is to jump into the volcano's open throat. The descent continues close to the lava before success wakes the player and marks the trial as done.

Leaving the burning pass for the intact forest or the water, stopping until the fire closes around the player, or refusing the final jump causes the dream to consume the scene. The player wakes in bed and pays the standard dream-failure cost. The Fire trial must be completed again; reaching the volcano does not count as a partial pass.

### Test of Water

The player begins in a 192-block-wide, 32-block-deep ocean beneath low clouds. The shore recedes, the foothold sinks, and a water wall removes the dry route. Four seeded, winding sea-lantern routes branch through the basin: three reach the submerged portal at local z=292 and one is a decoy. Their horizontal and vertical turns make route selection part of the traversal. Strong lateral currents change direction and strength every 18 ticks; 54 sealed spherical air pockets remain hazards rather than safe rests.

The swimmer descends after local z=64, reaches the deep layer, and continues after the release at z=264. The portal is at x=0, y=-18, z=292. Deep monsters and their sounds remain visual pressure; gaze changes the presentation but does not itself fail the trial. Forward swimming retains a bounded boost, while sprint remains disabled.

Touching an air-pocket shell, leaving the basin, falling below its bottom, or returning to the surface after diving fails the trial. Gaze, idle movement and attacks do not cause failure. The player wakes in bed and pays the standard dream-failure cost; Water repeats until passed.

### Dream-failure cost

The dream feeds on unsuccessful attempts. A failed trial wakes the player and applies all three costs:

- **Vril:** a fixed portion of the player's current Vril is drained.
- **Attunement:** a small amount of attunement to spend is lost.
- **Corruption:** corruption rises, with the increase making repeated failures increasingly dangerous.

Choosing **Wake up** at the opening choice, or leaving after successfully passing a trial, does not apply the failure cost. The cost is paid only when the player breaks a trial's rule or fails its traversal. Exact values should be tuned so that failure is painful but does not permanently prevent another attempt.

## Arena

The arena is a temporary reflection of the Dreaming Ocean. The Guardian's radius-32 floor has an invisible perimeter to prevent falls, temporary glass platforms, and a burning unsupported surface with flame cues. Fog and attack particles are intentionally sparse; the custom boss bar has no title below it. A safe return point is recorded before the fight. The timeless dimension is not a permanent resource dimension; leaving the dream returns the player to the bed in the morning.

## Phases

1. **Astral trials:** the Guardian tests movement with short-lived platforms and current reversals.
2. **Guardian forms:** it changes between a close-range Vael sentinel, a ranged reflection and a collapsing-water form. Each form teaches a readable counter rather than requiring one specific Path.
3. **Collapsing threshold:** the arena contracts, the Guardian exposes its core after predictable attacks, and the player must finish the fight before the return route closes.

## Reward gate

The Guardian drops the **Astral Core**, which unlocks Path tier 3. Completing the faction-specific choice after the victory unlocks tier 4. Victory ends the recurring dream encounters for that player. The encounter does not guarantee a Threshold Fragment; that item begins the quest and is sourced from corrupted elite encounters and exploration.

Keeper, Seeker, Wayfarer and Hollow builds should all have a viable solution. The dialogue, visual framing and post-fight choice change with the player's faction path, but the mechanical reward remains equivalent.
