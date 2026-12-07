# Unreleased fixes: test checklist

In-game checks for the playtest fixes in `1.1.0.1-alpha`, on 26.1.2 and on the 1.21.1 backport. Each check has a box for every version it applies to; port-only fixes have only a 1.21.1 box. Tick a box only after testing on that version's jar.

- **1.21.1:** NeoForge 21.1.268, Java 21, GeckoLib 4.9.6, jar `agartha-1.21.1-…`.
- **26.1.2:** NeoForge 26.1.2.129, Java 25, GeckoLib 5.5.2, jar `agartha-26.1.2-…`.

Use a fresh disposable creative world with cheats on. Guardian and trial checks use the debug commands under `/agartha boss guardian`.

## 1. Build gates

- `./gradlew build` passes, all tests green.
  - [x] 1.21.1
  - [ ] 26.1.2
- On the port, `python3 tools/port_to_1_21_1.py --check` reports `0 file(s) would change`.
  - [ ] 1.21.1
- The jar loads in a clean instance with only GeckoLib installed, with no crash on the title screen or on world load. On 1.21.1, the earlier crash came from the Guardian particle mixin.
  - [x] 1.21.1
  - [ ] 26.1.2

## 2. Dream screens and HUD

- Sleep with the dream conditions met (or use `/agartha boss guardian conditions off` and `chance off`) to get the dream offer. The text is sharp and readable, not blurred. "Drift into the trial" and "Wake up" work.
  - [x] 1.21.1
- Open the journal and its Dream status page. The text is sharp, not blurred. It scrolls when long, "Refresh" updates it, and Escape returns to the journal.
  - [x] 1.21.1
- `/agartha boss guardian start air`, then `mirror`, `fire` and `water`. The HUD title reads "Trial of Air", "Trial of Mirror", "Trial of Fire" and "Trial of Water". "Threshold …" appears nowhere.
  - [x] 1.21.1
  - [ ] 26.1.2

## 3. Trials: debug commands and Empedocles

- `/agartha boss guardian trials reset`. The status printout shows `Trials: 0/4; next: air`, and the trial advancements are gone from the Keepers tab.
  - [x] 1.21.1
  - [ ] 26.1.2
- `/agartha boss guardian trials pass air`. Status shows `1/4; next: mirror`, and the "Dream of Air" advancement toast appears.
  - [x] 1.21.1
  - [ ] 26.1.2
- `/agartha boss guardian trials pass fire`, with Mirror still unpassed:
  - Status shows `2/4; next: mirror`.
  - "Dream of Fire" and the challenge "Empedocles" are both awarded.
  - Empedocles is announced in chat, with a challenge frame and a magma block icon, under "Dream of Fire".
  - Checks:
    - [x] 1.21.1
    - [ ] 26.1.2
- `/agartha boss guardian trials pass all`. Status shows `4/4`, and the next dream offered is the Guardian.
  - [x] 1.21.1
  - [ ] 26.1.2
- Every form also works with a player argument (for example `trials pass water <name>`) and changes only that player. The server log has a `used Guardian debug trials …` line.
  - [ ] 1.21.1
  - [ ] 26.1.2
- Reset, then pass the Fire trial for real (complete the dream). Empedocles is awarded once, together with "Dream of Fire". A debug Fire run (`start fire`) awards nothing.
  - [x] 1.21.1
  - [ ] 26.1.2

## 4. Advancement tab

- Open Advancements, Keepers tab. The background is the quest-book tile, not pink and black squares.
  - [x] 1.21.1
  - [ ] 26.1.2 (regression check)

## 5. Journal before the first crossing

- In a fresh world, before entering Agartha, open the journal. The first entry reads "There is said to be a way down…" and suggests the polar regions or a Polar Compass (a compass surrounded by eight snowballs). It must not say "The Maw let me through…".
  - [x] 1.21.1
  - [ ] 26.1.2
- Cross into Agartha and open the journal again. The first entry is now done and reads "The Maw let me through. The air down here is warm…".
  - [x] 1.21.1
  - [ ] 26.1.2

## 6. Items through the Maw

- **Overworld to Agartha:** at a Polar Maw, drop or throw an item into the shaft, away from the return platform.
  - It stops briefly near the bottom while the other side loads, then appears on the Agartha hub Maw's return platform.
  - Go down and check that it's there and can be picked up.
  - Checks:
    - [x] 1.21.1
    - [ ] 26.1.2
- **Agartha to Overworld:** after crossing down through a Maw, throw an item into the Agartha hub Maw. It lands on the return platform of the Overworld Maw you came down through.
  - [x] 1.21.1
  - [ ] 26.1.2
- **On the platform:** an item dropped on the return platform itself stays there. An item that arrived on a platform is not sent back.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **First crossing in a new world:** throw an item into a Maw before anyone has crossed. The Agartha Maw is located and built, the item arrives, and the server shows no long freeze or error in the log.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Players unchanged:** player crossings work as before, in both directions.
  - [ ] 1.21.1
  - [ ] 26.1.2

## 7. Elder Ilsa points the way

- Talk to Ilsa and choose "Where is the nearest Wayshrine?":
  - Chat says "She points <direction>. About <n> blocks that way."
  - Ilsa turns that way and holds her right arm straight out. Her body may take about a second to come round.
  - Checks:
    - [ ] 1.21.1
    - [ ] 26.1.2
- She keeps pointing while the dialogue is open.
  - [ ] 1.21.1
  - [ ] 26.1.2
- Choose "Farewell", or close the dialogue with Escape. She keeps pointing for about 10 seconds, then lowers her arm and goes back to watching or wandering.
  - [ ] 1.21.1
  - [ ] 26.1.2
- Ask for the Wayshrine, then pick another topic that continues the conversation (for example ask about the staff, if offered). Her arm comes down at once.
  - [ ] 1.21.1
  - [ ] 26.1.2
- The direction is right. Walk that way, or compare with the Wayshrine site and with `/agartha vril node`. A leyline node's Wayshrine that is nearer than any Wayshrine site is the one she names.
  - [ ] 1.21.1
  - [ ] 26.1.2
- A Keeper NPC asked the same question also points.
  - [ ] 1.21.1
  - [ ] 26.1.2

## 8. Guardian fight

Start with `/agartha boss guardian start guardian`, and jump between phases with `/agartha boss guardian phase <astral_trials|guardian_forms|collapsing_threshold>`.

- **Blue groundfire:** in the astral trials, stay off the platforms until the floor ignites. The blue fire draws as flames with transparent gaps, not as solid blocks.
  - [ ] 1.21.1
- **Guarded hits, astral trials:** hit the Guardian while its core is not exposed. Each hit shows sparks where it landed and a light ring around the Guardian, and plays a dull anvil clang.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Guarded hits, Guardian forms:** the same, both after a natural transition from the astral trials and after a debug phase jump.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Guarded hits, collapsing threshold:** still works, also after jumping there from another phase.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Exposed-core hits:** still show the damage burst and the red flash.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Turning:** in the collapsing threshold, circle the Guardian quickly, sprinting. Its body always faces you, with no visible lag or slow swing.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Other phases:** after a teleport, the Guardian faces you at once.
  - [ ] 1.21.1
  - [ ] 26.1.2
- **Ordinary iron golems** (outside dreams) still walk, turn and animate normally.
  - [ ] 1.21.1
  - [ ] 26.1.2

## 9. Sign-off

| Version | Jar | Commit | Tester | Date | Result |
| --- | --- | --- | --- | --- | --- |
| 1.21.1 | | | | | |
| 26.1.2 | | | | | |
