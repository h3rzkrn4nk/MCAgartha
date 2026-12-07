# Guardian prototype — unreleased Alpha work

The Guardian of the Threshold and its four prerequisite dreams now have a functional prototype. **Arenas, models, visual effects and audio are placeholders; this is not final boss content.** Client survival and multiplayer acceptance remain pending in the [Guardian Alpha snapshot checklist](../testing/Guardian%20Alpha%20Snapshot%20Checklist.md).

After completing Ilsa's Keeper slice, ask her about the Guardian prototype. Overworld sleep can offer a dream with at least 140 current Vril and 30 available attunement. Complete Air, Mirror, Fire and Water on separate nights before facing the Guardian. Passed trials persist after failure; normal trial failures cost Vril, available attunement and corruption. Victory records the Astral Core entitlement and a recoverable faction choice, but full tier-3/4 magic remains phase 6 content.

The journal's **Dream status** button shows progress and recovers pending rewards/choices. Operators can use `/agartha boss guardian start`, `phase`, `chance`, `conditions`, `status`, `stop` and `debug clear` to test the flow. Debug attempts do not grant permanent progress or charge trial-failure penalties.

Initial defaults: 25% chance once per Overworld night; trial failure costs 15% current Vril, 2 available attunement and +2 percentage points corruption (capped by existing rules). Server configuration exposes chance and costs under `guardian_prototype`. Only Overworld sleep is supported initially. Interrupted sessions safely return rather than resuming mid-trial. Party fights, production Atlantis integration, final assets and final balance are deferred.
