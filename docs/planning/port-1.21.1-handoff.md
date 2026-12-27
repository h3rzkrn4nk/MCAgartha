# 1.21.1 backport: handoff

Branch `1.21.1-port` backports Agartha from Minecraft 26.1.2 to Minecraft 1.21.1.

| | From | To |
| --- | --- | --- |
| NeoForge | 26.1.2.129 | 21.1.268 |
| Java | 25 | 21 |
| GeckoLib | 5 | 4 |

The branch holds Alpha 0.2.2 (first backport) and, merged from `main`, Alpha 1.1.0.0 (second backport). See "1.1.0.0 backport" below.

## State at a glance

| Area | State |
| --- | --- |
| `compileJava` | Passes |
| `compileTestJava` / `test` | Passes: 5,578 tests, zero failures or skips |
| `benchmarkAgentJar` | Builds (rewritten for Java 21 and the obfuscated 1.21.1 server) |
| Data pack | Converted. Server starts cleanly; two 3×3 Agartha regions generated with zero failures |
| Client | Vanilla and Iris sky/seam surveys complete; compass, chest, enchanted armour/wings and creature/NPC/Skiff render check complete |

## How to verify

Run the dev server against a throwaway game directory, so no real world is touched. macOS has no `timeout` command, so the `sleep … echo stop` pipe stops the server instead:

```sh
G=/path/to/scratch/server   # needs eula.txt
rm -rf $G/world $G/logs $G/crash-reports
(sleep 400; echo stop) | AGARTHA_BENCHMARK_DIR=$G ./gradlew runServer --console=plain > $G/run.log 2>&1
grep -E "Done \(|/ERROR|/FATAL" $G/run.log
```

Then run the tests and the converter check:

```sh
./gradlew test --console=plain
python3 tools/port_to_1_21_1.py --check        # must print "0 file(s) would change"
python3 tools/feature_order.py --write         # after any change to biome feature lists
```

## Decisions already made (do not re-open)

- **Sky and seam portal: full rewrite** on 1.21.1 APIs, not stubbed out. The user chose this.
  - `AgarthaSkyboxRenderer` is now a `DimensionSpecialEffects`, using `ShaderInstance` and `VertexBuffer`.
  - `SeamPortalRenderer` draws at `RenderLevelStageEvent.AFTER_CUTOUT_BLOCKS`. Its cubemaps are built by `SeamCubeMap`, because 1.21.1 has no cubemap texture class.
- **Timelines and environment attributes** (26.1-only) are replaced by `dev.agartha.world.AgarthaTimeline`.
  - Mixins read it: `LevelSkyDarkenMixin` (common), plus `ClientLevelSkyDarkenMixin` and `DebugScreenLightMixin` (client).
  - `data/agartha/timeline/day_dusk.json` stays as the source of truth; `AgarthaTimelineTest` checks the Java keyframes against it.
- **Vanilla pale oak doesn't exist in 1.21.1.** Laced pale oak trees use Agartha's own pale wood: `agartha:pale_log` and the rest of that family.
  - `AgarthaFlora.vanillaBlock` maps `pale_oak` to `dark_oak` for block properties.
- **1.21.5+ vegetation is dropped:** bush, firefly bush, leaf litter, wildflowers, dry grass, and pale moss decorators.
  - Their placed features are removed from biomes.
  - `minecraft:patch_grass_meadow` maps to `patch_grass_plain`.
- **The seam's overworld night** now follows 1.21.1 vanilla sky brightness (`DimensionType.timeOfDay`) instead of 26.1's keyframes.
- **Bed rule:** beds set the spawn point and allow sleep at night (26.1 `can_sleep: when_dark` since 1.0.x). The 0.2.2 backport's `Agartha.onSleep` refusal was removed in the 1.1.0.0 backport.

## The data converter: `tools/port_to_1_21_1.py`

The converter is idempotent and has already been run. Re-run it after merging any 26.1-format data from `main`. It handles:

- **Biomes:**
  - Attributes move into `effects` as int colours, with defaults filled in, and music moves there too.
  - Carvers become `{"air": [...]}`.
  - Dropped and renamed features are applied.
- **Dimension type:** written in the 1.21.1 format, with `effects: agartha:radiant`.
- **Recipes:**
  - Ingredients become objects.
  - `crafting_transmute` becomes `agartha:crafting_transmute`, served by `recipe/TransmuteRecipe`.
- **Rituals:** offering ingredients become objects.
- **Worldgen:**
  - `below_trunk_provider` becomes `dirt_provider`.
  - `rule_based_state_provider` becomes its fallback, or the first rule's `then`.
  - Missing decorators are dropped.
  - `minecraft:tall_grass`, `large_fern` and `waterlily` are inlined as `simple_block`.
  - Int `trapezoid` spreads become an exact triangular `weighted_list`.
- **Noise router:** `preliminary_surface_level` becomes `initial_density_without_jaggedness`, a 3D density that crosses 0.390625 at the old surface.
- **Assets:**
  - The `chests` atlas becomes `chest`.
  - 26.1 `items/*.json` become `models/item` models with overrides (`agartha:enchanted`, compass `angle`).
  - Element `light_emission` becomes `neoforge_data.block_light`.

`tools/feature_order.py` now reads vanilla biomes from `neoforge-21.1.268-client-extra-aka-minecraft-resources.jar`.

## Done this session (after the last handoff point)

- **Worldgen and ritual conversion, plus server fixes.** Registries now load cleanly. Fixes along the way:
  - Mixin 0.8 refuses classes inside a mixin package, so the profiler mixins' nested records moved to `world/ChunkStageTimings`.
  - `#minecraft:replaceable_by_mushrooms` doesn't exist in 1.21.1; it was inlined into `agartha:not_mushroom_ground`.
- **Tests ported:**
  - An earlier bulk `getValue()` → `get()` rename had hit `Map.Entry` calls in tests; those are reverted.
  - The `SeamSky`, `SeamPanorama` and `SeamLight` tests are rewritten for the 1.21.1 shaders and loader.
  - Recipe, ritual, carver and emissive-model tests now expect the 1.21.1 formats.
  - `AgarthaTimelineTest` is new.
- **Benchmark:**
  - `VanillaBenchmarkAgent` uses ASM (shaded into the agent jar) instead of `java.lang.classfile`.
  - The new `validation/BenchmarkReflection` resolves Mojang names, through ProGuard mappings when inside the obfuscated vanilla server.
  - `tools/benchmark_worldgen.py` pins 1.21.1 and Java 21, downloads `server_mappings`, and passes them as the agent argument.
- **Wings:** new `client/VaelWingsLayer` draws the winged chestplate's wings, with the enchanted twin texture and glint. It's added to players, armour stands and humanoid mobs.

## User direction

The user explicitly said no benchmarks are needed (2026-12-05). Do not run further benchmarks or treat benchmark performance acceptance as required for this port.

## Continuation verification (2026-12-05)

- `./gradlew test build` passes: **5,578 tests, zero failures, zero skips**.
- `python3 tools/port_to_1_21_1.py --check` reports **0 file(s) would change**.
- `git diff --check` passes. All modified tracked JSON files have semantic changes; there are no formatting-only JSON diffs.
- Dedicated server starts and generates two separate 3×3 regions in Agartha (seed 12345): **18 requested FULL chunks, zero failures**.
- Vanilla client: compass check completes, resolves its Maw target, and captures hand, inventory and third-person views.
- Vanilla and Iris client surveys complete: day/night sky and seam portals in both dimensions.
  - Iris **1.8.12**, Sodium **0.6.13**, Complementary Reimagined **r5.10.1**.
  - Screenshots are under `build/port-validation/sky-survey-retry/` and `build/port-validation/shader-survey/`.
- Latest build: `build/libs/agartha-1.21.1-alpha-0.2.2-dev.jar`.

Additional fixes from runtime verification:

- Client chunk-receive profiler mixin takes `CompoundTag` heightmaps on 1.21.1, rather than a map. The old signature crashed on world entry.
- Screenshot capture sets the overworld clock; `DerivedLevelData.setDayTime` in Agartha is a no-op on 1.21.1.
- Converter moves zombie horses from monster to creature spawns.
- Converter emits GeckoLib 4 `geo/entity/*.geo.json` and `animations/entity/*.animation.json` assets. Merely keeping the GeckoLib 5 source paths makes creatures fail to render.
- GeckoLib render layers explicitly use the alpha's `_glow.png` textures, rather than GeckoLib's `_glowmask` convention.
- Iris 1.8's `getSunAngle()` takes no arguments and returns turns, rather than degrees.
- Expanded `AGARTHA_ITEM_CHECK` now equips enchanted Vael armour, renders wings and chest items, and spawns the creature/NPC/Skiff models for a client check.

## Expanded client check

- Expanded item/gear/creature check completed successfully (`build/port-validation/items-final/complete`): five screenshots include the compass, chest item, enchanted Vael armour, wings, and creature/NPC/Skiff scene. No missing-model, missing-texture or render exceptions.

## Remaining verification

- Other sky states, Distant Horizons, exhaustive terrain-height comparison with 26.1, and multiplayer remain manual follow-up checks. The default radiant sky and the two portal directions have runtime screenshot coverage.
- No benchmarks are required, per the user's explicit direction.
- Changes remain uncommitted. Do not commit or push without a user request.

## Gotchas

- **`ShaderInstance.setDefaultUniforms`** overwrites any `Sampler0`–`Sampler11` uniform, and binds listed samplers only as 2D textures.
  - The seam samplers are therefore named `PanoramaDay`/`PanoramaNight`/`BlockAtlas`/`Lightmap`.
  - The cubemaps are bound by hand and are deliberately not listed in `seam_portal.json`.
- **BSD `sed`** on macOS has no `\b`: use perl or Python for word-boundary edits.
- **The 1.21.1 noise router finds the preliminary surface** by scanning down from the top in cell-height steps. So the converted surface is only accurate to the cell size.
- **`DialogueAction.GiveItem`** holds an `ItemStack`: 26.1's `ItemStackTemplate` doesn't exist in 1.21.1.
- **`dev.agartha.compat.ValueInput`/`ValueOutput`** are a shim over `CompoundTag` that stands in for 26.1's value I/O API.

## 1.1.0.0 backport (2026-12-07)

`main` (`f49bd3e`, 1.1.0.0-alpha) was merged into `1.21.1-port`. The 26.1 changes since 0.2.2 (`3b65bae`) were applied as a three-way patch. The merge records `main` as a parent, so the next `git merge main` starts from `f49bd3e`.

### How it was ported

- `Identifier` → `ResourceLocation` and the other mechanical renames, as for 0.2.2: `ChunkPos.asLong`, `getForcedChunks`, `getSharedSpawnPos`, `getMinBuildHeight`, `MobEffects.MOVEMENT_SPEED`/`JUMP`, `ServerPlayer.serverLevel()`, the 1.21.1 `teleportTo` without the camera flag, and `hurt` for `hurtServer`.
- `tools/port_to_1_21_1.py` now also converts `dimension_type/agartha_astral_real.json` (End-like, `effects: agartha:astral`, `fixed_time` 6000). `bed_works` follows the 26.1 `bed_rule.can_set_spawn`.

### Decisions

- **Astral sky:** `client/sky/AstralSkyRenderer` is a `DimensionSpecialEffects` with the vanilla End sky. Without a shader pack, it returns `false` (vanilla End sky), or `true` with nothing drawn during the Guardian fight (black fog background). Under Iris it queues an End-sky box, or a black one, through `AgarthaSkyboxRenderer.queueAfterShaders`. The pending after-shaders sky is now a functional interface that both skies share.
- **Guardian darkness:** 26.1 dimmed `LightmapRenderState`. On 1.21.1, `AstralSkyRenderer.adjustLightmapColors` rebuilds each lightmap texel with sky ×0.12, block ×0.8 and ambient ×0.15. `GuardianDarkLightmapMixin` redirects `Options.gamma()` in `LightTexture.updateLightTexture` to 0 during the fight.
- **Client movement input:** 26.1 servers know a walking player's keys (`getLastClientInput`); 1.21.1 servers only know them while the player rides. `compat/Input` replaces 26.1's `Input` record. `DreamClient.movement` sends `network/DreamInputPayload` when the keys change during a dream, and `DreamTrials` reads `Input.last(player)`.
- **Mirror figures:** `DreamMirrorRenderer` draws the local player through a `PlayerRenderer` subclass. Its `MirrorModel` swaps and reflects the left and right parts after animation (x, yRot and zRot negated), and `SwappedItemLayer` swaps the held items. 26.1 instead mirrored an `AvatarRenderState`. Per-figure sway and freeze go through `Adjust`. Translucent shadows draw no layers.
- **Guardian golem:** `GuardianIronGolemRenderer` uses a model subclass that zeroes walk and head animation, a crackiness layer that skips the Guardian, and an `eyes` emissive layer drawn twice.
- **Water dream:** `WaterDreamFluidHeightMixin` targets `LiquidBlockRenderer`. The Sodium mixin targets `fluidHeight` and `fluidCornerHeight`, whose signatures are the same in Sodium 0.6.13 and 0.8.13 for 1.21.1.
- **Bubbles:** `DreamBubbleRenderer` draws at `RenderLevelStageEvent.AFTER_TRANSLUCENT_BLOCKS` through the buffer source, with `RenderType.entityTranslucent`.
- **Fog:** `DreamClient.fog` uses `FogType.NONE` for air. It applies the 26.1 `skyEnd` limit to the `FOG_SKY` pass and cancels `RenderFog`, as `AgarthaClient.adjustBiomeFog` does.
- **Blackout:** 26.1's `nextStratum()` became a `flush()` plus a z = 2000 translate.
- **Dream structures:** the dream structures (`structure/dream/*.nbt`) are DataVersion 4790. Every block they use exists in 1.21.1, and DataFixers leave newer data unchanged.

- **Scripted placement:** 26.1 `Block.UPDATE_SKIP_ON_PLACE` has no 1.21.1 counterpart. `compat/SkipOnPlace.FLAG` (bit 4096) is part of `DreamArena.SCRIPTED_FLAGS`. `mixin/ScriptedPlacementMixin` (on `Level.setBlock`) and `mixin/SkipOnPlaceChunkMixin` (on `LevelChunk.setBlockState`) skip `onPlace` for those placements. Without this, dream fire was removed before its ground existed, and water placed next to the air pockets would flow into them.

### Verification (2026-12-07)

- `./gradlew test`: **5,671 tests, zero failures, zero skips**.
- `python3 tools/port_to_1_21_1.py --check`: 0 files would change. `python3 tools/feature_order.py --check`: no reordering needed.
- The dedicated server starts cleanly. With `AGARTHA_VALIDATE=dreams` (seed 12345) the headless dream validation reports `passed: true`. Arena build times: Air 33 ms, Mirror 28 ms, Fire 693 ms, Water 4.2 s, Guardian 11.0 s.
  - The validation runs inside `ServerStartedEvent`, so the server needs `max-tick-time=-1`, as `tools/validate_seed.py` writes. Otherwise the watchdog stops it.
- `tools/validate_seed.sh 12345 npcs`, `puzzles`, `warren` and `atlantis`: no problems. `none --structures --heap 8G`: no problems; the Gale fight runs all three phases and clears its ring.
- The validators needed two fixes, also in `main` where they apply: `PuzzleValidation` checks Sun Lens trust only with reputation on, and `Quests.onDeath` no longer returns early with quests off, so the Drowned Warden drops its fragment.
- Known log noise: worldgen logs "Block-attached entity at invalid position: 0,0,0" for the item frames and paintings in some templates (Castle in the Sky tile 7_16, Frostspire Monastery, Vael village). The templates store `block_pos`, which 1.21.1 doesn't read; the placer moves each entity to its real spot right after, so they still appear. This predates the sync.
- **Not run:** a client. The astral sky (vanilla and Iris), Guardian lightmap and gamma, mirror figures, bubbles, Sodium water, dream fog, HUD and boss bar compile but have not been seen in game. Use `docs/testing/Guardian Alpha Snapshot Checklist.md`.

## 2.1.0.0 sync (2026-12-16)

Merged everything on `main` since 2.0.7.5, including its uncommitted working tree. Uncommitted here.

- The converter now also converts `offering_all` rituals, `filtered` loot functions and structure templates (sign, book and command-block text, armour stand gear and attributes, blocks newer than 1.21.1). Re-run it after copying any `.nbt` from `main`.
- Copper lightning rods place as plain lightning rods, `iron_chain` as `chain`, stripped pale oak as stripped birch.
- Frostspire Monastery is suppressed (empty biome tag) until the builder gives permission. Its template still ships.
- `ItemRenderCheck` keeps the 1.21.1 version: the new 26.1 screenshot modes are not ported.
- `--structures` keeps every checked chunk loaded: pass `--heap 8G`, or the run deadlocks out of memory.
- Verified: tests, all biomes, structures, faction passages, offering bowl, warren settlements, puzzles, Atlantis, and the item render check.
- Known, unchanged by this sync: `DreamingExpanseFeature` logs "setBlock in a far chunk" for wide islands.

## Non-RPG build sync (2026-12-23)

Merged `main`'s uncommitted working tree on top of 2.3.0.2-beta-s: the four structure bosses (Sunwarden, Hollow King, Unsung Gale, classic Black Sun's Avatar), Sun Stages, frozen reputation, the NPC shops with demand pricing, the focus rework, steed forms and moves, two-handed weapons, the Atlantis lantern lock, the Drowned Warden and the docs. Uncommitted here.

### How it was ported

- A binary three-way patch of `main`'s working tree, with `geckolib/models|animations/*.json` remapped to `geo/*.geo.json` and `animations/*.animation.json`. Docs the port had already dropped (`quest_story_text.json`, three old dialogue scripts) were skipped.
- Java conflicts took `main`'s side, then the usual renames, plus: `hurtServer` → `hurt`, `sendOverlayMessage` → `displayClientMessage(…, true)`, the camera flag dropped from `teleportTo`, `ServerBossEvent` without a UUID, `sendParticles` without the two flags, `ChunkPos.containing` → `new ChunkPos`, 26.1 `MobEffects` names, and `compat/Dust.rgb` for dust colours given as packed ints.
- The `ValueInput` shim keeps 26.1's `getIntOr`/`getBooleanOr`/`getStringOr`; plain `CompoundTag` reads use the 1.21.1 getters.
- `port_to_1_21_1.py` has a new step, `convert_biome_modifiers`, that drops spawners for mobs added after 1.21.1 (the Atlantis ocean nautilus).
- The port's `geckolib/` folder now mirrors `main`'s in full; the converter copies it to `geo/` and `animations/`. Copy GeckoLib sources from `main` there, not to `geo/`, or the next converter run overwrites them.
- Two climbing advancements the 2.3.0 sync missed (`keepers/on_rope`, `keepers/no_bottom`) were added.

### Decisions

- **Saved data:** `SunStages` and `Endings` use `SavedData.Factory` with hand-written NBT (`agartha_sun_stages`, `agartha_sun_state`).
- **Weapons:** `AbilityWeaponItem` is a `SwordItem`. The Executioner's 26.1 `attack_range` component becomes +2 entity interaction range on the main hand. The Hollow Crown is `item/HeadItem` (`Equipable`, head slot) instead of an equippable component.
- **Boss models:** `ArenaModel` (Gale, Sunwarden), `HollowKingModel` and `ThresholdModel` (Guardian) are `HierarchicalModel`s. Each keeps a small pose-state class (`ArenaRenderers.PoseState`, `HollowKingRenderer.State`, `GuardianIronGolemRenderer.State`) filled from the entity in `setupAnim`, so the 26.1 model tests run unchanged. The phantom, blaze and golem renderers hand the entity to a second renderer while a fight poses it.
- **Steeds:** one GeckoLib model picks the stag, tiger or serpent model, animations and glow from `VrilSteed.form()`.
- **Curios crown:** `CrownRenderer` uses Curios 9's `CuriosRendererRegistry` and renders the item on the head.
- `ItemRenderCheck` keeps the 1.21.1 version (no entity subjects).

### Verification (2026-12-23)

- `./gradlew test`: **6,371 tests, zero failures, zero skips**.
- `python3 tools/port_to_1_21_1.py --check`: 0 files would change. `python3 tools/feature_order.py --check`: no reordering needed.
- `tools/validate_seed.sh 12345 sun_sites`: no problems; the Avatar fight starts, seals 104 doorway blocks, has 600 health, summons 3 echoes in the Eclipse, is won and the chamber is put back.
- **Not run:** a client. The boss models, steed forms, HUD slots and the Curios crown compile but have not been seen in game.

## 2.4.0.0-beta-prs sync (2026-12-23)

Merged everything `main` added after the non-RPG sync: boss relics and verses (Curios), the observatory road to the Guardian, climbing villager trades, the Drain taking health, Ilsa's move to the Keeper Sanctum, the journal progress hint, the Hollow throne seat, the whale deck (building, railings, chests, cargo, helm camera), ritual unlocking with Rite Scrolls, bowl glow for valid offerings and puzzle answers, the throne cinematic, the regalia choice and the Hollow dialogue after the King. Also the user's parallel work in `main`: the piton-in-rope climbing fixes, `ExecutionerSwing`, `WreckEncounters`, the reviewed textures and the Drowned Warden textures. Uncommitted here.

### How it was ported

- Same three-way patch as before (`git diff` of `main`'s working tree between the two syncs, applied with `git apply --3way` against a temporary index of the port's working tree). 131 files applied cleanly, 26 conflicted.
- Four `main` files the port never had were skipped: `dev/generators/generate_expedition_gear.py`, `docs/dialogue/Agartha-Minecraft.md`, `docs/general/Climbing Balance.md`, `docs/general/Sounding and Climbing.md`.
- Java renames on top of the usual ones: `entityTags()` → `getTags()`, `snapTo` → `moveTo`, `SUCCESS_SERVER` → `SUCCESS`, `ContainerUser` → `Player`, `TooltipDisplay`/`Consumer` tooltips → `List<Component>`, `IdentifierArgument` → `ResourceLocationArgument`, `ResourceKey.identifier()` → `location()`, `ChunkPos.pack()` → `toLong()`, `getHomePosition()` → `getRestrictCenter()`, item cooldowns keyed by `Item`, and `player.serverLevel()` where 26.1's `level()` returned a `ServerLevel`.

### Decisions

- **Villager trades:** 1.21.1 has no `villager_trade` registry. `climbing/ClimbingTrades.java` adds the same nine offers (price, stock, xp, discount) through `VillagerTradesEvent` and `WandererTradesEvent`. The converter's new first step, `drop_villager_trades`, deletes the data copies the next sync brings in. Wandering trader "uncommon" maps to its rare list.
- **Saved data:** `ThroneRegalia.State` (`agartha_hollow_regalia`, overworld storage, like 26.1's server storage) and `WreckEncounters` (`agartha_wreck_encounters`, per level) use `SavedData.Factory`, encoding their 26.1 codecs through `NbtOps`. `KeeperCamp` is main's retire-only version on the port's existing `agartha_keeper_camp` NBT.
- **Known rites attachment:** saved as a plain list of ids (26.1 wraps it in a `rituals` field). Port saves only, so nothing reads both.
- **Whale deck rendering:** GeckoLib 4 has no render-state data tickets. The whale renderer reads the deck from the entity in `render()` and draws each cell with `BlockRenderDispatcher.renderSingleBlock`; culling uses the box inflated 75×30×75, as in `main`.
- **Whale deck networking:** the client handler for `WhaleDeckPayload` is registered inline in `AgarthaNetwork` and calls `WhaleDeckClient.receive`, since 1.21.1 has no `RegisterClientPayloadHandlersEvent`. Deck actions use `PacketDistributor.sendToServer`.
- **Deck helpers:** `WhaleDeck.axisStepOrder` copies 26.1's `Direction.axisStepOrder` (Y, then the larger horizontal step last); `WhaleHelmBlock.rotateHorizontal` stands in for `Shapes.rotateHorizontal`; railings read `PipeBlock.PROPERTY_BY_DIRECTION`.
- **Executioner swing:** the third-person pose hooks 1.21.1's `HumanoidModel.setupAttackAnimation(LivingEntity, float)` and reads the swing from the model and entity. The tip glint uses the entity interaction range (the Executioner's +2) and a copy of the private swing-duration rule.
- **Drowned Warden:** uses the reviewed `drowned_warden` textures with the Hollowed model, as `main` does. `positionAtWreck` stays public for the quest path.
- `ItemRenderCheck` still keeps the 1.21.1 version, so `main`'s `whaledeck` scenario is not available here.

### Verification (2026-12-23)

- `./gradlew test`: **6,405 tests, zero failures, zero skips**.
- `python3 tools/port_to_1_21_1.py --check`: 0 files would change.
- `tools/validate_seed.sh 12345 <mode>` with Gradle's JDK 21: `npcs`, `puzzles`, `warren`, `atlantis` and `sun_sites` report no problems. The Hollow King runs court → drain → collapse, opens the way out and leaves both regalia resting on the throne.
- **Not run:** a client. The whale deck, helm camera, executioner swing, throne cinematic and regalia compile but have not been seen in game on 1.21.1.

## 2.4.0.0 part 3 sync (2026-12-25)

Brought over everything in `main`'s three 2.4.0.0 commits (up to `adddee04`) that the sync above did not have: the 14 dinosaurs, the Broken Ring as part of the Castle in the Sky with the Windcaller Chime, the Avatar's own model and poses, boss health and spell balance, shielded bosses ignoring spells, the free Skiff dive, the piton look, bowl glow for partial offerings, and the docs. Uncommitted here.

### How it was ported

- Three-way patch from `main` tree `fefe1a3e` (the last sync's base) to `adddee04`. The next sync can start from `adddee04`.
- Copy only the castle tiles that changed on `main`. The converter re-encodes every tile it is given, so copying the whole folder dirties about 110 files for nothing.

### Decisions

- **Dinosaur renderer:** GeckoLib 4 shares one baked model between all animals of a kind and keeps what is set on its bones. `DinosaurRenderer.renderRecursively` turns the neck and enlarges a baby's head while drawing, then puts each bone back and calls `resetStateChanges()`.
- **Dinosaurs in water:** `travel` is overridden, since 1.21.1 has no `travelInWater`. `canBreatheUnderwater` is final here, so breathing comes from `#minecraft:can_breathe_under_water` alone.
- **Swimming pitch:** `ShoreDinosaur.SwimmingLook` keeps the pitch the move control sets. Vanilla's `LookControl` levels it every tick, so nothing could dive steeply, and shore kinds sometimes circled above a waypoint below them. `main` has the same fix since 2026-12-25 (uncommitted there at the time), so skip it in the next delta.
- **Avatar:** `AvatarModel` is a `HierarchicalModel`; `ArenaRenderers.Avatar` keeps each Avatar's pose blend and hands it to the model before drawing.
- **King's Executioner:** 15 damage as on `main`, still with the port's +2 entity interaction range.
- **Not taken:** `main`'s `ItemRenderCheck` scenarios (and the `sunstages` instructions and `AGARTHA_ITEM_CHECK_VIEWS` that need them), and its deletion of 14 `docs/testing` files. Six of those hold 1.21.1 records, and the README and release script here use the folder.

### Verification (2026-12-25)

- `./gradlew test`: **6,427 tests, zero failures, zero skips**. `python3 tools/port_to_1_21_1.py --check`: 0 files would change.
- `tools/validate_seed.sh 12345 <mode>`: `dinosaurs`, `structure_terrain` (castle, ring, chests and the Gale fight) and `sun_sites` (Avatar) report no problems.
- Client (`AGARTHA_SCREENSHOT_JOB`): all 14 dinosaurs, babies, glow, swimming tilt, the Avatar's six poses and the chime stand were seen in game.
- **Not seen in game:** the piton look, and dinosaurs walking, striking or turning their heads (the staged ones had no AI).

## 2.4.0.0 part 5 sync (2026-12-26)

Brought over `main`'s commits "2.4.0.0 part 4" and "part 5" (up to `b2f41613`): biome tiers and structure frequencies, Razor Cliffs, wildlife, foods, weather, cave entrances and caverns, the Crystal Colossus, eruptions, landmarks, compasses, shrine travel and naming, the field guide, and the four Vael armour sets with their winged versions. Uncommitted here.

### How it was ported

- Three-way patch from `adddee04` to `b2f41613`, applied with a temporary `GIT_INDEX_FILE`. The next sync can start from `b2f41613`.
- **Not included:** the Hollow World Curvature work, which was uncommitted on `main` at the time.
- The converter now also handles `minecraft:smithing_transform` (ingredients become objects, `category` is dropped) and the loot type `minecraft:entity_interact` (becomes `minecraft:gift`).

### Decisions

- **Shrine travel and naming:** 1.21.1 has no server dialogs. `ShrineTravelPayload` and `ShrineNamePayload` open `ShrineTravelScreen` and `ShrineNameScreen` on the client instead.
- **Vael sets:** `VaelSet` builds 1.21.1 `ArmorMaterial`s. Winged pieces glide through `WingedVaelArmorItem.flies/fly`, and `VaelWingsLayer` draws the wings in the set's colours.
- **Compass needles:** the `angle` item property is registered in `AgarthaItemProperties`.
- **Wildlife renderer:** rewritten for GeckoLib 4. Babies are scaled by `getAgeScale`, and head bones are put back after drawing, as for the dinosaurs.
- **Cave entrances:** 1.21.1 has no 2D surface level, so `CaveEntranceCarver` works it out from the initial density at y = 0.
- **Biome carvers:** lists sit under `carvers.air` here, so the inland cave types are listed there in `understory` and `dreaming_deep`.
- **Leyline plants:** on 1.21.1 `#minecraft:dirt` already includes grass, moss and mud, so they were never limited to bare dirt. The lower `FLORA_CHANCE` still applies.

### Mills, seas and hunting (uncommitted on `main` when ported)

Brought over from `main`'s working tree on 2026-12-27, on top of `b2f41613`: mill shafts, Mill Grindstone and milling recipes, the redrawn Spirit Skiff and its longer bubble, the Vael Sloop, diving gear, sunken treasure and the Tide Compass, and hunters that take animals when hungry. The next sync must skip these.

- **Milling:** `MillingRecipe` extends 1.21.1's `SingleItemRecipe`. The converter turns `agartha:milling` ingredients into objects.
- **Enchantable tags:** `main` uses `melee_weapon` and `sweeping`, which are one tag here, `sword`. The converter writes `sword.json` from `sweeping.json`.
- **Diving gear in Curios:** `DivingGearRenderer` draws the armor layers itself with the player's armor models. `DivingGear.wearCurios` is the same as on `main`. This Curios has no feet slot, so the port adds `curios/slots/feet.json` and its name. The suit shows under water only: `DivingGearLook` is an `IClientItemExtensions` here, a render-state modifier on `main`.
- **Not included:** the Hollow World Curvature work and the rename to 3.0.0.0.
- **Biome fog at night:** `colorBiomeFog` replaced the night-darkened colour with the biome's daytime one. It now applies `AgarthaTimeline.fogColor`. `main` reads the attribute, which includes the timeline, so there is nothing to bring back.

### Verification (2026-12-27)

- `./gradlew test`: **6,939 tests, zero failures, zero skips**.
- `python3 tools/port_to_1_21_1.py --check`: 0 files would change. `python3 tools/feature_order.py --check`: no reordering needed.
- Muted client with Curios (master volume 0 from the title screen to the end), 99 screenshots: mill, Skiff and bubble, Sloop, diving gear, sunken treasure, compasses, hunting, armor sets and passives, loot rates, leylines, wildlife, the Colossus, landmarks, weather, eruptions, Razor Cliffs, cave entrances, shrine names and travel, journal. The numbers match `main`.
- **Not run:** shader packs, a real Colossus fight, multiplayer, and how anything sounds.

## 3.0.0.0 sync (2026-12-27)

Brought over everything on `main` up to `8c1eafae` ("3.0.0.0 fixes 2"), including the Hollow World Curvature, the boss floor markers, whale decks and the rename to 3.0.0.0. Uncommitted here. The next sync can start from `8c1eafae`.

### How it was ported

- The delta since `b2f41613` first, with the usual three-way patch. Then the whole tree was compared with `main`, not only the delta: `main`'s resources were run through the converter and compared file by file (structure templates block by block), and so were the shared Java files. That turned up the older gaps below.
- **Older gaps, now closed:** nine side quests and `the_hollow_sounding`, `SurvivalJobs`, names for camp residents (Byrd and Magnus), dialogue after a raid, camp maps and Maw camp maps, the paired ice axes recipe, and ten structure templates that differed.
- `PolarMawMapFunction` and its map were the port's own stand-in for the camp maps. `main`'s chain replaces them: a shipwreck map leads to a camp, and that camp's journal chest can lead to a camp at a Maw.

### Decisions

- **Loot modifiers:** NeoForge 21.1 loads only the ones listed in `data/neoforge/loot_modifiers/global_loot_modifiers.json`. The port never had that file, so none of Agartha's loot modifiers worked before this sync. The converter now writes it (`list_loot_modifiers`).
- **Item text in data:** 1.21.1 wants `custom_name`, `item_name` and `lore` as JSON strings. The converter's `convert_item_text` does that for quests and recipes.
- **Standing on a whale's deck:** positions arrive rounded to 1/4096 block, which can put a player 0.00002 inside the deck, where vanilla collision ignores it and they sink. `WhaleDeck.collide` lifts feet that are up to `SINK` inside a surface. `main` has the same code without this.
- **Item models:** the six `minecraft:select` item models are ported by hand. The converter stops on them.
- **Still different on purpose:** climbing and rope balance (see `docs/testing/climbing-live-validation.md`), the night brightness in `timeline/day_dusk.json`, the Maw crossing and its return platform, `curios/slots/feet.json`, trades in Java, `/agartha reload`.
- **Shader pack clouds:** Complementary's own clouds showed as cut-off white blocks in front of Agartha's mountains, on `main` too. `ShaderPackClouds` and `IrisPackCloudsMixin` give the pack's `GetClouds` a switch, and `IrisNightLightingUniformsMixin` feeds it every frame. It has to be a switch: Iris 1.11 on 26.1.2 uses the Overworld's compiled shaders for Agartha as well, so changing the shader text only for Agartha did nothing there. The code is the same in both trees apart from `ResourceLocation`. Other pack families are not covered.
- **Wiki:** `docs/wiki` and `docs/moddedmc-wiki` no longer list the curvature, floor markers, Hollow King changes and the Tidefarer's name as missing on 1.21.1. `main` needs the same edit. `generate_wiki.py --check` reports every recipe picture and the README as out of date here, because the port's recipe JSON and version differ. The pictures are `main`'s and are right. Build both folders from `main`'s generators and data.

### Verification (2026-12-27)

- `./gradlew test`: **7,021 tests, zero failures**.
- `python3 tools/port_to_1_21_1.py --check`: 0 files would change. `python3 tools/feature_order.py --check`: no reordering needed.
- `tools/validate_seed.sh 12345 <mode>`: `world_links`, `npcs` (Byrd and Magnus live at the Maw camp), `dinosaurs`, `sun_sites` and `wrecks` report no problems.
- `shipwreck_loot`: every map chest held a camp map, and every camp journal chest a Maw camp map. The first search took 0.7 to 2.4 s per chest on a busy 8 GB Mac. The default 2,000 journal rolls take far too long; pass `JAVA_TOOL_OPTIONS="-Dagartha.validate.rolls=30 -Dagartha.validate.map_rolls=12"`.
- `quests`: all 93 can be finished. It reports four problems that are out-of-date checks, on `main` too: the Sunwarden quest now waits for `sunwarden_victory`, and a harnessed whale is boarded on foot and steered from its helm.
- `warren`: one run found a stone in a doorway (-1887, 60, -2504), the next on the same seed none. It depends on the order chunks generate in, probably a cave lake reaching into a finished chunk. The code is the same on `main`.
- Client, `AGARTHA_WHALE_DECK_CHECK`: boarding, standing, sleeping, turning with the whale, door, lamp, smelting, cargo, a second walker, placing a block and the helm all work.
- Client, `AGARTHA_SCREENSHOT_JOB`: curvature at 0, 1 and 2, all four floor markers by day and night (the new `!markers` command) and the sky, each in vanilla, with Sodium 0.6.13 and Iris 1.8.12, and with Complementary Reimagined r5.1.1.
- Shader pack clouds, `AGARTHA_SCREENSHOT_JOB`: gone in Agartha and still there in the Overworld, here with Complementary Reimagined r5.1.1 and on `main` with r5.3. Unbound uses the same cloud function but was not run.
- Boss floor markers about 50 blocks away with the curvature on lie flat on the ground, by day and night, in vanilla and with Sodium, Iris and Complementary Reimagined r5.1.1.
- **Known gap:** with Sodium, part of the ground can stay as it was before a big `/fill` made in the same moment as a teleport and a turn. Seen once in twelve shots, with the curvature off. Probably Sodium's own; not tried on `main`.
- **Not run:** a real boss fight in a client, multiplayer, the config screen, and how anything sounds.
