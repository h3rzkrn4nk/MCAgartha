# 26.2 port: handoff

Branch `port/26.2` ports Agartha from Minecraft 26.1.2 to Minecraft 26.2. It follows `main`: merge `main` in, fix what breaks, build a separate jar. One jar cannot serve both versions; 26.2 moved or renamed several hundred of the APIs Agartha uses.

| | `main` | `port/26.2` |
| --- | --- | --- |
| Minecraft | 26.1.2 | 26.2 (`[26.2,26.3)`) |
| NeoForge | 26.1.2.129 | 26.2.0.95 |
| ModDevGradle | 2.0.141 | 2.0.149 (2.0.141 fails to recompile 26.2) |
| GeckoLib | 5.5.2 | 5.5.8 (Modrinth `bJFLNISP`) |
| Java | 25 | 25 |

Branched from `main` at `f70023ee` (1.1.0.1-alpha-p).

## State at a glance

| Area | State |
| --- | --- |
| `compileJava` / `compileTestJava` | Pass |
| `test` | Passes: 5,668 tests, no failures or skips |
| Jar | `agartha-26.2-1.1.0.1-alpha-p.jar` builds |
| Mixins | Vanilla targets checked against the 26.2 sources. Iris/Sodium mixins are `@Pseudo` with `require = 0` |
| Data pack | **Not yet loaded.** No server or client start on 26.2 so far |
| Client | **Not yet run.** Sky, seam portal, signs and Iris paths are untested in game |

## How to verify

1. Start the dev server against a throwaway game directory (it needs its own `eula.txt`) and check the log for errors, as on the 1.21.1 port:

   ```sh
   (sleep 400; echo stop) | AGARTHA_BENCHMARK_DIR=$G ./gradlew runServer --console=plain > $G/run.log 2>&1
   grep -E "Done \(|/ERROR|/FATAL" $G/run.log
   ```

2. Start the client. Check:
   - the Agartha sky, with and without a shader pack;
   - the Maw seam portal;
   - the Astral sky and the Guardian fight;
   - Agartha signs (standing and wall), including the sign edit screen;
   - the Maw bounce pad.

## What changed, by area

### Build

- `gradle.properties`, `build.gradle` and `neoforge.mods.toml`, per the table above.

### Renamed or moved APIs (mechanical)

| Area | 26.1.2 | 26.2 |
| --- | --- | --- |
| Screens | `minecraft.screen`, `setScreen` | `minecraft.gui.screen()`, `gui.setScreen` |
| Overlay | `getOverlay()` | `gui.overlay()` |
| Render target, camera | `getMainRenderTarget()`, `getMainCamera()` | `gameRenderer.mainRenderTarget()`, `mainCamera()` |
| HUD | `options.hideGui`, `Gui.rightHeight` | `gui.hud.isHidden()` / `toggle()`, `gui.hud.rightHeight` |
| Entity types | `EntityType.*` | `EntityTypes.*` |
| Block entity types | `BlockEntityType.*` | `BlockEntityTypes.*` |
| Coloured blocks | `Blocks.RED_STAINED_GLASS` | `Blocks.STAINED_GLASS.red()` (also terracotta and concrete) |
| Block centre | `BlockPos.getCenter()` | `Vec3.atCenterOf(pos)` |
| Post-processing | `markPosForPostprocessing` | `markPosForPostProcessing` |
| Advancements | `advancements.criterion.*` | `advancements.triggers.*`, `advancements.predicates.*` |
| Spawn processor | `PostSpawnProcessor.accept` | `PostSpawnProcessor.apply` |
| Section dispatcher | `getSectionRenderDispatcher()` | `sectionRenderDispatcher()` |
| Visible sections | `getVisibleSections()` | `visibleSections()` |

### Density functions

- `mapAll` is now a default method that walks the tree.
- Each Agartha density function overrides `mapChildren(Visitor)` instead. It rebuilds itself from `visitor.apply(child)`, without applying the visitor to the result.
- `HOLDER_HELPER_CODEC` became `DensityFunction.CODEC`.

### Bounce pad (seam ring rim)

- `updateEntityMovementAfterFallOn` is gone. The pad now returns a restitution of 0.25 from NeoForge's `getBounceRestitution`.
- NeoForge scales that by 0.8 for non-living entities, so items still rebound at 0.20.
- The old 0.35 rebound cap and the 0.08 cut-off are not reproduced. Check in game that the pad doesn't bounce higher after long falls.

### Signs

- 26.2 draws the sign board as a block model; `Sheets.addWoodType` is gone.
- For each of the 33 wood families:
  - `textures/entity/signs/<family>.png` was converted to `textures/block/<family>_sign.png` (the 32×32 block layout) and `textures/gui/signs/<family>.png` (the edit screen).
  - The blockstates were rewritten to vanilla's form: 16 rotations over `_sign_rot_0…3`, and four facings for `_wall_sign`, parented on vanilla's `template_sign_rot_N` and `template_wall_sign`.
- The pixel mapping was derived from vanilla's 26.1.2 and 26.2 sign textures and reproduces all 12 vanilla woods exactly.
- `tools/audit_resources.py` now checks the two new textures.

### Blaze3d rendering (sky, Astral sky, seam portal, Iris LOD depth)

- `VertexFormat.Mode` became `com.mojang.blaze3d.PrimitiveTopology`; `VertexFormat.IndexType` became `com.mojang.blaze3d.IndexType`.
- Pipelines declare samplers and uniforms through `BindGroupLayout`. `withVertexFormat` became `withVertexBinding(0, format)` plus `withPrimitiveTopology`.
  - `END_SKY` already carries `Globals`. The LOD sky pipelines add only the three depth samplers, because a duplicate name throws.
- `RenderPass` changes:
  - `drawIndexed` is now `(indexCount, instanceCount, firstIndex, vertexOffset, firstInstance)`;
  - vertex buffers are passed as `GpuBuffer.slice()`;
  - the clear colour is `Optional<Vector4fc>`.
- `DynamicUniforms.writeTransform` takes a `Matrix4f`, so callers copy the `Matrix4fc`.
- `IrisSkyDepth.BorrowedDepth` uses `GpuFormat.D32_FLOAT` and a private `FrameBufferCache`. It is only bound as a sampler, so it never needs the device's FBO cache.
- The mod's GLSL is unchanged; vanilla's shader includes are identical in 26.2.

### Mixins

- `LevelRenderer.renderLevel` became `render`. Retargeted in `CustomSkyboxWithoutVanillaSkyMixin` and `SeamPortalLevelEndMixin`.

### Worldgen screenshot tool

- `LevelRenderer.countRenderedSections()` and `RenderSection.hasAllNeighbors()` are gone. `WorldgenScreenshotCapture` checks `visibleSections()` and the eight neighbouring chunks itself.

## Open questions

- Do Iris and Sodium have 26.2 builds, and do their internal class names still match the `@Pseudo` mixins? With `require = 0` a mismatch only disables a feature, but `IrisSkyCompositeMixin`'s `finalizeLevelRendering` inject has no `require = 0`.
- 26.2 data-format changes (worldgen, recipes, loot tables, advancements) are untested until the server loads the data pack.
- NeoForge warns that `logoFile` in `neoforge.mods.toml` is deprecated in favour of `bannerFile` / `iconFile`.
