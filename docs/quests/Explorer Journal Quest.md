# Explorer Journal Quest

This quest turns the Overworld explorer journals into a discoverable route toward Agartha. It uses advancements for durable, per-player discovery state and a journal view for readable progress. Finding entries out of order is valid; the advancement tree records the discovery without forcing a fixed structure seed.

## Advancement tree

| Advancement | Trigger | Visible result | Reward or next step |
| --- | --- | --- | --- |
| **A Cold Lead** | Read any Departure Log | Adds the expedition to the journal view | Points toward an abandoned explorer camp or northern coastline |
| **Surveyors' Camp** | Enter an abandoned Overworld explorer camp | Reveals the camp icon and marks compass loot as searchable | Unlocks the Sounding Log objective |
| **A Needle in the Snow** | Pick up a normal compass from an explorer camp or shipwreck | Explains that ordinary compasses drift near the pole | The compass remains useful for general navigation; Polar Compass remains optional |
| **The Hollow Sounding** | Read the Sounding Log | Records the first impossible depth and cold-region clue | Points toward a polar camp and enables the Night-Sky Log objective |
| **Under the White Crown** | Enter the explorer camp near a Polar Maw | Reveals Maw warning text and a safe-return hint | Increases the chance for the camp's Polar Compass loot to be found |
| **Stars Beneath the Ice** | Read the Night-Sky Log | Adds the broken-ring symbol and Threshold imagery to the journal | Points toward the Polar Maw; allows the Rimeshard/Cairn route to complete the navigation step |
| **The Maw Is Looking Back** | Reach the safe platform or standing stones at a Polar Maw | Confirms the Overworld route into Agartha | Unlocks the crossing chapter and records the expedition's last known location |
| **The Last Sounding** | Read the Last Entry | Reveals the lost Threshold Fragment and Dreaming Ocean lead | Starts **The Lost Sounding** |
| **The Lost Sounding** | Read all four journal entries and enter Agartha | Shows the four-entry map overlay and broken-ring clue | Points toward Dreaming Ocean wrecks and Atlantis |
| **A City Below the Reflection** | Discover Atlantis's public archive | Adds the Atlantis route to the quest journal | Unlocks the observatory objective when the Threshold Fragment is held |
| **Beyond the Threshold** | Present the Threshold Fragment at the Atlantis observatory | Opens the Astral Realm route | Unlocks the Guardian of the Threshold encounter and late magic progression |

## Advancement implementation

- Reading a journal should use a custom `read_explorer_journal` trigger with the entry ID, source structure and expedition sequence number as conditions.
- Entering a camp, wreck or Atlantis should use a location trigger with structure tags rather than exact coordinates.
- Picking up a compass should use an inventory trigger filtered to `minecraft:compass` or the Agartha Polar Compass item. A normal compass must never satisfy the Polar Maw arrival criterion by itself.
- Repeated entries grant no duplicate reward. The advancement remains complete, while the journal view stores the newest copy's source and discovery date.
- Criteria are per player. In multiplayer, one player's discovery can reveal a structure to the group, but each player must read or enter the relevant location to complete their own advancement.
- If a structure is absent within a reasonable search radius, a catch-up objective can point to the next valid source without spawning a duplicate structure.

## Reward policy

Advancements grant knowledge, map markers and quest state rather than large material rewards. Camp and wreck loot tables handle normal compasses, the occasional Polar Compass, cold gear, maps and supplies. The Threshold Fragment is never granted by an advancement; it remains a special drop from the corrupted-elite encounter pool, with the journals providing context and alternate search clues.

## Failure and replay handling

The player cannot permanently fail the sequence by missing a camp, destroying a journal or reading entries out of order. A lost journal can be reconstructed at the Atlantis archive after the player has entered Agartha, but the reconstruction gives no compass or special drop. This preserves the story for exploration-focused players without turning the quest into a mandatory scavenger hunt.
