# Wrecked ships and explorer journals

Wrecked ships are small, readable exploration structures found in ocean biomes, with the highest concentration in the Dreaming Ocean. They are evidence that surface explorers reached Agartha's waters and failed to return.

## Structure variants

- **Coastal wreck:** broken hull on a reef or shelf, reachable without special equipment.
- **Deep wreck:** split hull on the seabed, with air pockets and a damaged cargo hold.
- **Dreaming wreck:** a ship suspended at an impossible angle or partially duplicated in the water; used for the final journal clue.

Each wreck has a visible approach cue, one navigable route to its interior, an ordinary supply cache, and one journal location. Wrecks must never require the player to guess which block to break to enter.

## Overworld journal sources

The explorer sequence begins entirely in the Overworld. The player does not need to find one exact structure, but each source has a different likelihood and environmental context:

| Source | Journal entries | Compass loot |
| --- | --- | --- |
| Ordinary Overworld shipwreck | Departure Log or Sounding Log | Normal compass chance; ordinary ship supplies |
| Abandoned Overworld explorer camp | Sounding Log or Night-Sky Log | Normal compass chance, with a smaller chance of a Polar Compass |
| Explorer camp near a Polar Maw | Night-Sky Log or Last Entry | Highest chance of a Polar Compass; cold gear, maps and a Maw warning |
| Dreaming Ocean wreck | Last Entry, once the player reaches Agartha | Quest clue and map fragment; never the first source of the sequence |

Every camp has a readable approach cue: a collapsed tent ring, a cold fire, a flag or a trail of survey stakes. The player can find the journals in any order, but the journal UI shows missing entries and adds a short recap when an entry is read out of sequence.

## Explorer journal sequence

### 1. Departure Log — Overworld shipwreck or coastal camp

**Physical presentation:** a salt-stained book inside a captain's chest or under a camp bedroll. The first page has a hand-drawn map of a northern coastline, with several routes crossed out and a circle around a phrase translated as “below the white crown.”

**Content:** The expedition leader Marlo records that the crew left after finding repeated references to the Vael in old mining ledgers and polar folklore. They believe the stories describe a real refuge beneath the ice rather than a burial myth. The crew has no proof yet, only a recurring dream of a black sun seen through blue ice.

> We sail north because every old account puts the light below the ice. The stories disagree about the people, the tunnels and the age of the place, but they agree on the sun. If there is a kingdom under the world, it has been waiting in the dark for someone to remember its name.

The entry establishes the expedition, the Black Sun mystery and the northern direction. Reading it adds the first quest marker toward an abandoned explorer camp, but not a Maw location.

### 2. Sounding Log — Abandoned Overworld explorer camp

**Physical presentation:** a waterproof field notebook beside a ruined surveying tripod. Nearby stakes mark a line that stops at a cliff or frozen lake. A normal compass may be in the camp's supply crate; a Polar Compass is possible but uncommon.

**Content:** The expedition reached an area where compasses drift and sound travels through the ice. Their depth measurements contradict the terrain: the deeper they drill, the warmer the stone becomes, while the echo returns from below instead of from the opposite wall. The crew names the phenomenon a “hollow sounding” and realizes the polar stories may refer to a world beneath the surface.

> The plumb line came back warm. That should be impossible. We lowered it through twenty fathoms of blue ice and heard a bell answer from below us. Not at the bottom of the lake—below the lake, below the mountain. The needle turns whenever the bell sounds, so we have marked the direction rather than trusting north.

The entry teaches the player why a normal compass is unreliable and points toward colder terrain. The camp's compass loot gives practical navigation without guaranteeing the quest-critical Polar Compass.

### 3. Night-Sky Log — Explorer camp near a Polar Maw

**Physical presentation:** a sealed notebook in a half-buried polar tent. The site has a broken compass frame, a bedroll and a warning cairn. This camp has the best Polar Compass chance.

**Content:** The explorers found a Maw but could not agree whether it was an entrance or an eye. At night, stars appeared in the ice below them, and a black disc became visible through the shaft. One member descended far enough to see the Threshold mist and returned changed, speaking of water flowing upward. The entry gives the player a clear but dangerous route: follow the compass to a Maw, then look for the standing stones and safe landing platform.

> At midnight the ice showed stars. I covered it with my coat and the stars remained, moving beneath the cloth. The shaft is not a mine. It is looking back. We have left the Polar Compass in the dry chest for whoever comes after us, because the ordinary needle points everywhere once the Maw begins to sing.

The entry unlocks the Polar Maw objective and the visual language of the Threshold. If the camp generates a Polar Compass, it is an optional shortcut; the quest remains completable through the Rimeshard and Cairn route.

### 4. Last Entry — Polar-Maw camp, lost expedition cache or Dreaming Ocean wreck

**Physical presentation:** a damaged journal wrapped in oilskin, usually found in the polar camp's abandoned cache. If that camp is not generated nearby, the same entry can appear in the later Dreaming Ocean wreck chain, where the pages are preserved in a sealed chest.

**Content:** Marlo explains that the expedition reached the Maw's Threshold and saw a reflection of an ocean that could not exist beneath the ice. A Vael voice offered them a way through, but the crew's Vril instrument fractured. The Threshold Fragment—the special drop needed to begin the late mastery quest—was lost when a corrupted guardian attacked the camp. Mara hides the remaining route clues in the journal's margin rather than naming the fragment as ordinary treasure.

> The water was above us and below us at once. In it I saw a city, towers turned toward a sun that was not ours. The Vael voice said the door opens for those who carry a piece of the crossing. We carried one piece until the dark thing came through the ice. If this book survives, search the drowned ships for the mark of the broken ring. Do not follow the voice without a way home.

The entry starts or advances **The Lost Sounding**, identifies the broken-ring symbol used by Atlantis and points toward the Dreaming Ocean wrecks. It never directly grants the Threshold Fragment, preventing the journal chain from replacing the corrupted-elite exploration reward.

## Sequence handling

Duplicate or out-of-order finds should still make sense. Each journal records its sequence number in hover text and gives a two-sentence recap of any earlier missing entries. Once all four are read, the player receives a map overlay showing the polar direction, the broken-ring symbol and the Dreaming Ocean lead without revealing exact structure coordinates.

## Rewards

Wrecks provide food, maps, rope, lanterns and biome materials. Camps provide cold gear, bedroll supplies, survey stakes and compass loot. The journal sequence provides knowledge and quest progress, not an early replacement for the special drop. One late wreck can contain a map fragment that narrows the search for the quest item without directly spawning it.

The quest and advancement criteria for this sequence are defined in [Explorer Journal Quest](../quests/Explorer%20Journal%20Quest.md).

## Story function

The journals make the player's arrival part of a longer cycle of failed expeditions. They also give the Seeker storyline a discoverable lead while allowing Keeper and Hollow players to interpret the same evidence differently through dialogue.
