# 1.21.1 backport: handoff

Branch `1.21.1-port` backports Agartha from Minecraft 26.1.2 to Minecraft 1.21.1.

| | From | To |
| --- | --- | --- |
| NeoForge | 26.1.2.129 | 21.1.268 |
| Java | 25 | 21 |
| GeckoLib | 5 | 4 |

Nothing on the branch is committed yet. The code, converted resources and generated 1.21.1 assets are in the working tree.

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
- **Bed rule** (`Agartha.onSleep`): beds set the spawn point, but sleeping is refused in Agartha.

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
