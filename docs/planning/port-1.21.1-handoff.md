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
