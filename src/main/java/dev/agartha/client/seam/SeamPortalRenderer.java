package dev.agartha.client.seam;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.Agartha;
import dev.agartha.client.compat.SodiumSections;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.world.PolarMawFeature;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Polar Maw seams as windows up the far side's Maw.
 *
 * <p>A seam is the floor of Maw sky-view tiles at the bottom of a Maw. The return glass sits
 * one block above it; this draws over the glass's nearest face, so the far Maw is visible through
 * the platform both while standing on it and during the bottom turn. Crossing a seam keeps the
 * heading and flips up and down, so a ray going down
 * into the seam continues upward on the far side: up the far Maw's shaft. The view is the one
 * from the far return pad, where a crossing arrives: the shader traces the shaft from the
 * pad's top upward, block layer by block layer (packed ice walls), and, where the ray clears
 * them, looks up a pre-rendered panorama of the far side's sky. Day and night panoramas
 * are crossfaded by the shared clock (SeamSky).
 *
 * <p>The view is not strictly the real one: a true window down a deep shaft would show only
 * a speck of sky straight overhead. Only the shaft's lowest {@link #SHOWN_SHAFT_LAYERS}
 * layers are drawn, fading into the sky, and the sky is spread like a wide-angle lens
 * ({@link #SKY_SPREAD}), so a seam shows a broad piece of the far sky.
 *
 * <p>The far Maw continues the near one through the seam: its bottom opening is as wide as
 * the near shaft just above the seam, so a wide opening looks into a wide far shaft and a
 * narrow one into a narrow shaft, and it tapers as the near shaft does (a wide bottom
 * narrows towards the far top; a narrow bottom of a large Maw widens). The tiles cover the
 * wider opening of the two shafts. Its layers
 * are lit as the near shaft's layers at the same height (SeamLight), through the lightmap as
 * terrain is, so the two halves of the view match. Its depth is not known on this side;
 * {@link #FAR_DEPTH} stands in for it.
 *
 * <p>Under a shader pack (Iris) the window is drawn after the pack has composited the
 * frame: the pack's final pass would overwrite anything drawn among the terrain, and Iris
 * keeps the scene depth in the main depth texture, so the window is still hidden behind
 * whatever stands in front of the seam. It is drawn as it is without a pack, unlit by the
 * pack's lighting.
 *
 * <p>The painting stays as the fallback: with the option off, and for tiles whose terrain
 * section is not on screen.
 */
public final class SeamPortalRenderer {
    private static final Identifier AGARTHA_DAY = texture("agartha_day");
    private static final Identifier AGARTHA_NIGHT = texture("agartha_night");
    private static final Identifier OVERWORLD_DAY = texture("overworld_day");
    private static final Identifier OVERWORLD_NIGHT = texture("overworld_night");
    private static final Identifier[] PANORAMAS = {AGARTHA_DAY, AGARTHA_NIGHT, OVERWORLD_DAY, OVERWORLD_NIGHT};

    /** Opaque, depth-tested, with vanilla's decal bias (as for block-breaking overlays) so the
     *  quad wins over the coplanar painted face at any distance. No culling: the shader
     *  discards fragments seen from below the seam plane instead. */
    static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "pipeline/seam_portal"))
            .withVertexShader(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "core/seam_portal"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "core/seam_portal"))
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withSampler("Sampler2")
            .withSampler("Sampler3")
            .withSampler("Sampler4")
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, -1.0F, -10.0F))
            .build();

    /** Chunks indexed around the camera. A seam is seen down a deep shaft, so only from close
     *  above it; beyond this the painting shows. */
    static final int SCAN_RADIUS_CHUNKS = 4;
    /** Rescan interval (ticks), so seam tiles placed or removed by commands are picked up. */
    private static final int RESCAN_TICKS = 10;
    /** Depth of the far Maw in block layers, seam to surface. Overworld Maws stand on ground
     *  at Y 48 or higher, 112+ layers above the overworld's floor; Agartha's mirror them. */
    static final int FAR_DEPTH = 128;
    /** Where the view up the far Maw starts: the top of its return pad, this many blocks
     *  above the far seam block's base. */
    static final int VIEW_HEIGHT = PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET;
    /** Layers of the far shaft drawn above the return pad, with a distant sky opening. */
    static final int SHOWN_SHAFT_LAYERS = 64;
    /** The upper shaft walls fade into the distant sky. */
    static final int SHAFT_FADE_LAYERS = 12;
    /** Lens factor maps the low return pad's small-seam edge onto the Black Sun, 18 degrees
     * from the far zenith; larger openings reveal a wider sweep of the panorama. */
    static final float SKY_SPREAD = 0.26F;
    private static final Identifier GLASS_TEXTURE = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/block/maw_return_glass.png");
    private static final Identifier WALL_SPRITE = Identifier.withDefaultNamespace("block/packed_ice");

    /** Where the near light is read: two blocks east of the centre column, inside every
     *  shaft (radius 2 or more) and beside the 3 x 3 return pad rather than over it. */
    private static final int LIGHT_PROBE_OFFSET = 2;

    private static final Map<Long, SeamChunk> CHUNKS = new HashMap<>();
    private static ClientLevel indexedLevel;
    private static long indexedCenter = Long.MIN_VALUE;
    private static int ticksSinceScan;
    /** null until loaded; set when the panoramas are registered and valid. */
    private static AbstractTexture[] panoramas;
    private static boolean panoramasFailed;
    /** Set when drawing failed (a driver that rejects the shader, say): the painting stays. */
    private static boolean renderFailed;
    /** This frame's window, prepared among the terrain and drawn after translucent blocks and
     *  any shader pack have finished the frame (renderAfterLevel). */
    private static Prepared pending;

    private SeamPortalRenderer() {
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/environment/seam/" + name);
    }

    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    /** Loads the panoramas at the end of the first resource load, so the first seam on screen
     *  does not stall a frame. Once registered, the texture manager reloads them with every
     *  later resource reload. */
    public static void registerReloadListener(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "seam_panoramas"),
                new SimplePreparableReloadListener<Void>() {
                    @Override
                    protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                        return null;
                    }

                    @Override
                    protected void apply(Void ignored, ResourceManager resourceManager, ProfilerFiller profiler) {
                        if (panoramas == null && !panoramasFailed) loadPanoramas(Minecraft.getInstance().getTextureManager());
                    }
                });
    }

    private static void loadPanoramas(TextureManager textures) {
        AbstractTexture[] loaded = new AbstractTexture[PANORAMAS.length];
        try {
            for (int i = 0; i < PANORAMAS.length; i++) {
                textures.registerAndLoad(PANORAMAS[i], new CubeMapTexture(PANORAMAS[i]));
                loaded[i] = textures.getTexture(PANORAMAS[i]);
                var gpu = loaded[i].getTexture();
                // A missing face loads as the 16x16 missing texture, which is no cube.
                if (gpu == null || gpu.getWidth(0) != gpu.getHeight(0) || gpu.getWidth(0) < 16) {
                    throw new IllegalStateException("Seam panorama " + PANORAMAS[i] + " is not a square cubemap");
                }
            }
            panoramas = loaded;
        } catch (RuntimeException e) {
            panoramasFailed = true;
            Agartha.LOGGER.error("Could not load the seam panoramas; Maw seams keep their painted view", e);
        }
    }

    private static boolean active() {
        return AgarthaConfig.seamPortal() && panoramas != null && !renderFailed;
    }

    // ------------------------------------------------------------------ index

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != indexedLevel) {
            clear();
            indexedLevel = level;
        }
        if (level == null || !AgarthaConfig.seamPortal()) {
            if (!CHUNKS.isEmpty()) clear();
            return;
        }
        Entity camera = minecraft.getCameraEntity() != null ? minecraft.getCameraEntity() : minecraft.player;
        if (camera == null) return;
        int centerX = SectionPos.blockToSectionCoord(camera.getBlockX());
        int centerZ = SectionPos.blockToSectionCoord(camera.getBlockZ());
        long center = ChunkPos.pack(centerX, centerZ);
        if (center == indexedCenter && ++ticksSinceScan < RESCAN_TICKS) return;
        indexedCenter = center;
        ticksSinceScan = 0;
        rescan(level, centerX, centerZ);
    }

    private static void rescan(ClientLevel level, int centerX, int centerZ) {
        int minY = level.getMinY();
        Set<Long> kept = new HashSet<>();
        Map<SeamTiles.Shaft, float[]> lights = new HashMap<>();
        for (int x = centerX - SCAN_RADIUS_CHUNKS; x <= centerX + SCAN_RADIUS_CHUNKS; x++) {
            for (int z = centerZ - SCAN_RADIUS_CHUNKS; z <= centerZ + SCAN_RADIUS_CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                SeamTiles tiles = SeamTiles.scan(chunk, minY);
                if (tiles.isEmpty()) continue;
                long key = ChunkPos.pack(x, z);
                kept.add(key);
                Map<SeamTiles.Shaft, Integer> tops = new HashMap<>();
                for (var kind : List.of(tiles.agartha(), tiles.overworld())) {
                    for (SeamTiles.Shaft shaft : kind.keySet()) {
                        tops.put(shaft, farTopRadius(level, shaft, minY));
                        lights.computeIfAbsent(shaft, ignored -> nearLight(level, shaft, minY));
                    }
                }
                SeamChunk existing = CHUNKS.get(key);
                if (existing != null && existing.tiles.equals(tiles) && existing.tops.equals(tops)) {
                    existing.updateLight(lights);
                    continue;
                }
                if (existing != null) existing.close();
                SeamChunk built = SeamChunk.build(x, z, tiles, tops);
                built.updateLight(lights);
                CHUNKS.put(key, built);
            }
        }
        CHUNKS.entrySet().removeIf(entry -> {
            if (kept.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
    }

    /**
     * Width of this shaft just above the seam, which the far shaft's bottom opening matches:
     * measured from the centre column out to the
     * walls. Where that cannot be read (a neighbouring chunk not loaded, a centre that is no
     * shaft) the far shaft takes the width of the view tiles.
     */
    static int farTopRadius(ClientLevel level, SeamTiles.Shaft shaft, int minY) {
        BlockPos centre = new BlockPos(shaft.centreX(), minY + 1, shaft.centreZ());
        if (!level.hasChunkAt(centre) || !level.getBlockState(centre).isAir()) return shaft.viewRadius();
        int radius = Integer.MAX_VALUE;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            int open = 0;
            BlockPos.MutableBlockPos pos = centre.mutable();
            while (open <= PolarMawFeature.LARGE_OPENING_RADIUS) {
                pos.move(direction);
                if (!level.hasChunkAt(pos)) return shaft.viewRadius();
                if (!level.getBlockState(pos).isAir()) break;
                open++;
            }
            radius = Math.min(radius, open);
        }
        return Math.clamp(radius, PolarMawFeature.SMALL_OPENING_RADIUS, PolarMawFeature.LARGE_OPENING_RADIUS);
    }

    /** The near shaft's light at SeamLight's layers, packed for the shader. */
    static float[] nearLight(ClientLevel level, SeamTiles.Shaft shaft, int minY) {
        int[] samples = new int[SeamLight.LAYERS.length];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < samples.length; i++) {
            pos.set(shaft.centreX() + LIGHT_PROBE_OFFSET, minY + SeamLight.LAYERS[i], shaft.centreZ());
            samples[i] = level.hasChunkAt(pos) && level.isInsideBuildHeight(pos.getY())
                    ? SeamLight.sample(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos))
                    : SeamLight.sample(0, 15);
        }
        return SeamLight.pack(samples);
    }

    private static void clear() {
        CHUNKS.values().forEach(SeamChunk::close);
        CHUNKS.clear();
        indexedCenter = Long.MIN_VALUE;
        ticksSinceScan = 0;
    }

    // ------------------------------------------------------------------ drawing

    public static void render(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        pending = null;
        if (CHUNKS.isEmpty() || !active()) return;
        try {
            Prepared prepared = prepare(event);
            if (prepared == null) return;
            pending = prepared;
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    /**
     * Draws the window prepared this frame after the level and any shader pack have rendered.
     * The projection and fog are this frame's level ones, as they were when it was prepared.
     */
    public static void renderAfterLevel() {
        Prepared prepared = pending;
        pending = null;
        if (prepared == null || renderFailed) return;
        GpuBufferSlice fog = RenderSystem.getShaderFog();
        RenderSystem.backupProjectionMatrix();
        try {
            RenderSystem.setProjectionMatrix(prepared.projection, prepared.projectionType);
            if (prepared.fog != null) RenderSystem.setShaderFog(prepared.fog);
            draw(prepared);
        } catch (RuntimeException e) {
            fail(e);
        } finally {
            RenderSystem.restoreProjectionMatrix();
            if (fog != null) RenderSystem.setShaderFog(fog);
        }
    }

    private static void fail(RuntimeException e) {
        renderFailed = true;
        pending = null;
        Agartha.LOGGER.error("Seam portals could not be drawn; Maw seams keep their painted view", e);
    }

    /** One frame's window: its draws with their uniforms already written, and the level's
     *  projection and fog to draw them with. */
    private record Prepared(List<Draw> draws, int maxQuads, GpuBufferSlice projection,
                            com.mojang.blaze3d.ProjectionType projectionType, GpuBufferSlice fog) {
    }

    private static Prepared prepare(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level != indexedLevel) return null;
        int minY = level.getMinY();
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        // Draw on the face nearest the camera so the window is visible from above and during
        // the turn, when the camera is inside the return glass.
        if (camera.y <= minY + PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET) return null;
        int surfaceOffset = camera.y > minY + PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET
                ? PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET
                : PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET;

        long ticks = level.getOverworldClockTime();
        Vector4f agarthaColor = SeamSky.agartha(ticks, new Vector4f());
        Vector4f overworldColor = SeamSky.overworld(ticks, new Vector4f());
        TextureAtlas blocks = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite wall = blocks.getSprite(WALL_SPRITE);
        int sectionY = SectionPos.blockToSectionCoord(minY);

        // Everything that writes GPU memory happens before the pass opens: the command
        // encoder refuses buffer writes while a render pass is open.
        List<Draw> draws = new ArrayList<>();
        int maxQuads = 0;
        for (SeamChunk chunk : CHUNKS.values()) {
            if (!sectionOnScreen(minecraft, chunk.chunkX, sectionY, chunk.chunkZ, minY)) continue;
            for (ShaftMesh mesh : chunk.meshes) {
                // Only real glass blocks lift the portal onto the platform surface.
                float faceY = mesh.glass ? minY + surfaceOffset : minY + SeamTiles.TOP;
                Vector3f offset = new Vector3f(
                        (float) ((chunk.chunkX << 4) - camera.x),
                        (float) (faceY - SeamTiles.TOP - camera.y),
                        (float) ((chunk.chunkZ << 4) - camera.z));
                Matrix4f shaft = shaftParameters(wall, mesh.light, mesh.glass);
                draws.add(new Draw(mesh, RenderSystem.getDynamicUniforms().writeTransform(
                        event.getModelViewMatrix(), mesh.agartha ? agarthaColor : overworldColor, offset, shaft)));
                maxQuads = Math.max(maxQuads, mesh.quads);
            }
        }
        if (draws.isEmpty()) return null;
        return new Prepared(draws, maxQuads, RenderSystem.getProjectionMatrixBuffer(), RenderSystem.getProjectionType(),
                RenderSystem.getShaderFog());
    }

    private static void draw(Prepared prepared) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlas blocks = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(prepared.maxQuads * 6);
        GpuSampler sampler = RenderSystem.getSamplerCache()
                .getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        GpuSampler lightmapSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        AbstractTexture glass = minecraft.getTextureManager().getTexture(GLASS_TEXTURE);
        GpuSampler glassSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        RenderTarget target = minecraft.getMainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Agartha seam portal",
                target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.bindTexture("Sampler2", blocks.getTextureView(), blocks.getSampler());
            pass.bindTexture("Sampler3", minecraft.gameRenderer.lightmap(), lightmapSampler);
            pass.bindTexture("Sampler4", glass.getTextureView(), glassSampler);
            for (Draw draw : prepared.draws) {
                AbstractTexture day = panoramas[draw.mesh.agartha ? 0 : 2];
                AbstractTexture night = panoramas[draw.mesh.agartha ? 1 : 3];
                pass.setUniform("DynamicTransforms", draw.transform);
                pass.bindTexture("Sampler0", day.getTextureView(), sampler);
                pass.bindTexture("Sampler1", night.getTextureView(), sampler);
                pass.setVertexBuffer(0, draw.mesh.buffer);
                pass.drawIndexed(0, 0, draw.mesh.quads * 6, 1);
            }
        }
    }

    /**
     * One far shaft's parameters, passed in TextureMat (seam_portal.fsh reads its columns):
     * (depth, view height, glass flag, light 0), the wall sprite's atlas rectangle (u0, v0, u1,
     * v1), (shaft layers shown, fade layers, sky spread, unused), and (light 1-4): the packed
     * SeamLight samples.
     */
    private static Matrix4f shaftParameters(TextureAtlasSprite wall, float[] light, boolean glass) {
        return new Matrix4f(
                new Vector4f(FAR_DEPTH, VIEW_HEIGHT, glass ? 1.0F : 0.0F, light[0]),
                new Vector4f(wall.getU0(), wall.getV0(), wall.getU1(), wall.getV1()),
                new Vector4f(SHOWN_SHAFT_LAYERS, SHAFT_FADE_LAYERS,
                        dev.agartha.client.CrossingAnimation.isMawFadeOutPhase() ? 0.65F : SKY_SPREAD, 0.0F),
                new Vector4f(light[1], light[2], light[3], light[4]));
    }

    /** Whether the terrain section holding a chunk's seam tiles is being drawn: the portal
     *  must not appear where the painted tiles (and the shaft around them) are not. */
    private static boolean sectionOnScreen(Minecraft minecraft, int chunkX, int sectionY, int chunkZ, int minY) {
        Boolean sodium = SodiumSections.sectionReady(chunkX, sectionY, chunkZ);
        if (sodium != null) return sodium;
        return minecraft.levelRenderer.isSectionCompiledAndVisible(new BlockPos(chunkX << 4, minY, chunkZ << 4));
    }

    private record Draw(ShaftMesh mesh, GpuBufferSlice transform) {
    }

    /**
     * The tiles of one chunk that open into one far shaft, as a vertex buffer: positions
     * relative to the chunk's corner on the seam tile (the renderer moves it onto the nearest
     * return-glass face with the camera-relative
     * offset). Each vertex carries the shaft: its centre column's middle (UV0, relative to the
     * chunk's corner) and the radii of its bottom and top openings (colour red and green, in
     * blocks). Its light changes without the tiles changing, so it is kept beside them.
     */
    private static final class ShaftMesh {
        final SeamTiles.Shaft shaft;
        final boolean agartha;
        final boolean glass;
        final GpuBuffer buffer;
        final int quads;
        float[] light = SeamLight.pack(new int[SeamLight.LAYERS.length]);

        private ShaftMesh(SeamTiles.Shaft shaft, boolean agartha, boolean glass, GpuBuffer buffer, int quads) {
            this.shaft = shaft;
            this.agartha = agartha;
            this.glass = glass;
            this.buffer = buffer;
            this.quads = quads;
        }

        static ShaftMesh build(int chunkX, int chunkZ, SeamTiles.Shaft shaft, BitSet tiles, int topRadius, boolean agartha, boolean glass) {
            List<int[]> runs = SeamTiles.runs(tiles);
            int vertexSize = DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
            float centreU = shaft.centreX() - (chunkX << 4) + 0.5F;
            float centreV = shaft.centreZ() - (chunkZ << 4) + 0.5F;
            // topRadius is the near opening's width (farTopRadius): the far shaft starts as wide.
            int bottom = topRadius;
            int top = bottom > PolarMawFeature.SMALL_OPENING_RADIUS
                    ? PolarMawFeature.SMALL_OPENING_RADIUS : shaft.viewRadius();
            topRadius = top;
            try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(runs.size() * 4 * vertexSize)) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int[] run : runs) {
                    int x0 = run[0], z = run[1], x1 = run[2];
                    builder.addVertex(x0, SeamTiles.TOP, z).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x0, SeamTiles.TOP, z + 1).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x1, SeamTiles.TOP, z + 1).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x1, SeamTiles.TOP, z).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                }
                try (MeshData mesh = builder.buildOrThrow()) {
                    GpuBuffer buffer = RenderSystem.getDevice()
                            .createBuffer(() -> "Agartha seam portal tiles", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                    return new ShaftMesh(shaft, agartha, glass, buffer, runs.size());
                }
            }
        }
    }

    private record SeamChunk(int chunkX, int chunkZ, SeamTiles tiles, Map<SeamTiles.Shaft, Integer> tops,
                             List<ShaftMesh> meshes) {
        static SeamChunk build(int chunkX, int chunkZ, SeamTiles tiles, Map<SeamTiles.Shaft, Integer> tops) {
            List<ShaftMesh> meshes = new ArrayList<>();
            tiles.agartha().forEach((shaft, bits) -> addMeshes(meshes, chunkX, chunkZ, shaft, bits,
                    tiles.glass(), tops.getOrDefault(shaft, shaft.viewRadius()), true));
            tiles.overworld().forEach((shaft, bits) -> addMeshes(meshes, chunkX, chunkZ, shaft, bits,
                    tiles.glass(), tops.getOrDefault(shaft, shaft.viewRadius()), false));
            return new SeamChunk(chunkX, chunkZ, tiles, tops, meshes);
        }

        private static void addMeshes(List<ShaftMesh> meshes, int chunkX, int chunkZ, SeamTiles.Shaft shaft,
                BitSet tiles, BitSet glass, int topRadius, boolean agartha) {
            BitSet covered = (BitSet) tiles.clone();
            covered.and(glass);
            BitSet exposed = (BitSet) tiles.clone();
            exposed.andNot(glass);
            if (!covered.isEmpty()) meshes.add(ShaftMesh.build(chunkX, chunkZ, shaft, covered, topRadius, agartha, true));
            if (!exposed.isEmpty()) meshes.add(ShaftMesh.build(chunkX, chunkZ, shaft, exposed, topRadius, agartha, false));
        }

        void updateLight(Map<SeamTiles.Shaft, float[]> lights) {
            for (ShaftMesh mesh : meshes) {
                float[] light = lights.get(mesh.shaft);
                if (light != null) mesh.light = light;
            }
        }

        void close() {
            meshes.forEach(mesh -> mesh.buffer.close());
        }
    }
}
