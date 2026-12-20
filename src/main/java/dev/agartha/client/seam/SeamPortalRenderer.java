package dev.agartha.client.seam;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.Agartha;
import dev.agartha.client.compat.SodiumSections;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.world.PolarMawFeature;
import java.io.IOException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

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
    private static final ResourceLocation AGARTHA_DAY = texture("agartha_day");
    private static final ResourceLocation AGARTHA_NIGHT = texture("agartha_night");
    private static final ResourceLocation OVERWORLD_DAY = texture("overworld_day");
    private static final ResourceLocation OVERWORLD_NIGHT = texture("overworld_night");
    private static final ResourceLocation[] PANORAMAS = {AGARTHA_DAY, AGARTHA_NIGHT, OVERWORLD_DAY, OVERWORLD_NIGHT};
    private static final ResourceLocation BLOCK_ATLAS = ResourceLocation.withDefaultNamespace("textures/atlas/blocks.png");

    /** shaders/core/seam_portal. Drawn opaque and depth-tested, with vanilla's decal bias (as
     *  for block-breaking overlays) so the quad wins over the coplanar painted face at any
     *  distance. No culling: the shader discards fragments seen from below the seam plane. */
    private static ShaderInstance shader;
    /** Texture units for the panorama cubemaps, past the shader's two listed samplers. */
    private static final int DAY_UNIT = 4, NIGHT_UNIT = 5;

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
    /** Layers of the far shaft drawn above the return pad. The whole shaft would close the
     *  sky down to a few degrees overhead; above these layers the view is open sky. */
    static final int SHOWN_SHAFT_LAYERS = 16;
    /** The top layers of the shown shaft, over which its walls fade into the sky. */
    static final int SHAFT_FADE_LAYERS = 8;
    /** Lens factor maps the low return pad's small-seam edge onto the Black Sun, 18 degrees
     * from the far zenith; larger openings reveal a wider sweep of the panorama. */
    static final float SKY_SPREAD = 0.26F;
    private static final ResourceLocation WALL_SPRITE = ResourceLocation.withDefaultNamespace("block/packed_ice");

    /** Where the near light is read: two blocks east of the centre column, inside every
     *  shaft (radius 2 or more) and beside the 3 x 3 return pad rather than over it. */
    private static final int LIGHT_PROBE_OFFSET = 2;

    private static final Map<Long, SeamChunk> CHUNKS = new HashMap<>();
    private static ClientLevel indexedLevel;
    private static long indexedCenter = Long.MIN_VALUE;
    private static int ticksSinceScan;
    /** null until loaded; set when the panoramas are loaded and valid. */
    private static SeamCubeMap[] panoramas;
    private static boolean panoramasFailed;
    /** Set when drawing failed (a driver that rejects the shader, say): the painting stays. */
    private static boolean renderFailed;
    /** This frame's window, prepared among the terrain and drawn after translucent blocks and
     *  any shader pack have finished the frame (renderAfterLevel). */
    private static Prepared pending;

    private SeamPortalRenderer() {
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/environment/seam/" + name);
    }

    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "seam_portal"), DefaultVertexFormat.POSITION_TEX_COLOR),
                    loaded -> shader = loaded);
        } catch (IOException e) {
            Agartha.LOGGER.error("Could not load the seam portal shader; Maw seams keep their painted view", e);
        }
    }

    /** Loads the panoramas with every resource load, so the first seam on screen does not
     *  stall a frame and resource packs can replace them. */
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void ignored, ResourceManager resourceManager, ProfilerFiller profiler) {
                loadPanoramas(resourceManager);
            }
        });
    }

    private static void loadPanoramas(ResourceManager resources) {
        if (panoramas != null) {
            for (SeamCubeMap panorama : panoramas) panorama.close();
            panoramas = null;
        }
        SeamCubeMap[] loaded = new SeamCubeMap[PANORAMAS.length];
        try {
            for (int i = 0; i < PANORAMAS.length; i++) {
                loaded[i] = SeamCubeMap.load(resources, PANORAMAS[i]);
            }
            panoramas = loaded;
            panoramasFailed = false;
        } catch (IOException | RuntimeException e) {
            for (SeamCubeMap panorama : loaded) {
                if (panorama != null) panorama.close();
            }
            panoramasFailed = true;
            Agartha.LOGGER.error("Could not load the seam panoramas; Maw seams keep their painted view", e);
        }
    }

    private static boolean active() {
        return AgarthaConfig.seamPortal() && panoramas != null && shader != null && !renderFailed;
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
        long center = ChunkPos.asLong(centerX, centerZ);
        if (center == indexedCenter && ++ticksSinceScan < RESCAN_TICKS) return;
        indexedCenter = center;
        ticksSinceScan = 0;
        rescan(level, centerX, centerZ);
    }

    private static void rescan(ClientLevel level, int centerX, int centerZ) {
        int minY = level.getMinBuildHeight();
        Set<Long> kept = new HashSet<>();
        Map<SeamTiles.Shaft, float[]> lights = new HashMap<>();
        for (int x = centerX - SCAN_RADIUS_CHUNKS; x <= centerX + SCAN_RADIUS_CHUNKS; x++) {
            for (int z = centerZ - SCAN_RADIUS_CHUNKS; z <= centerZ + SCAN_RADIUS_CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                SeamTiles tiles = SeamTiles.scan(chunk, minY);
                if (tiles.isEmpty()) continue;
                long key = ChunkPos.asLong(x, z);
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
            samples[i] = level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos.getY())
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

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) return;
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
     * The matrices and fog are this frame's level ones, as they were when it was prepared.
     */
    public static void renderAfterLevel() {
        Prepared prepared = pending;
        pending = null;
        if (prepared == null || renderFailed || shader == null) return;
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        float[] fogColor = RenderSystem.getShaderFogColor().clone();
        var fogShape = RenderSystem.getShaderFogShape();
        try {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
            prepared.fog.apply();
            draw(prepared);
        } catch (RuntimeException e) {
            fail(e);
        } finally {
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogColor(fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
            RenderSystem.setShaderFogShape(fogShape);
        }
    }

    private static void fail(RuntimeException e) {
        renderFailed = true;
        pending = null;
        Agartha.LOGGER.error("Seam portals could not be drawn; Maw seams keep their painted view", e);
    }

    /** One frame's window: its draws and the level's matrices and fog to draw them with. */
    private record Prepared(List<Draw> draws, Matrix4f modelView, Matrix4f projection, Fog fog) {
    }

    /** The level's fog as it was among the terrain. */
    private record Fog(float start, float end, float[] color, com.mojang.blaze3d.shaders.FogShape shape) {
        static Fog capture() {
            return new Fog(RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(),
                    RenderSystem.getShaderFogColor().clone(), RenderSystem.getShaderFogShape());
        }

        void apply() {
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
            RenderSystem.setShaderFogColor(color[0], color[1], color[2], color[3]);
            RenderSystem.setShaderFogShape(shape);
        }
    }

    private static Prepared prepare(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level != indexedLevel) return null;
        int minY = level.getMinBuildHeight();
        Vec3 camera = event.getCamera().getPosition();
        // Draw on the face nearest the camera so the window is visible from above and during
        // the turn, when the camera is inside the return glass.
        if (camera.y <= minY + PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET) return null;
        int surfaceOffset = camera.y > minY + PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET
                ? PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET
                : PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET;

        long ticks = level.getDayTime();
        Vector4f agarthaColor = SeamSky.agartha(ticks, new Vector4f());
        Vector4f overworldColor = SeamSky.overworld(ticks, new Vector4f());
        TextureAtlas blocks = (TextureAtlas) minecraft.getTextureManager().getTexture(BLOCK_ATLAS);
        TextureAtlasSprite wall = blocks.getSprite(WALL_SPRITE);
        int sectionY = SectionPos.blockToSectionCoord(minY);
        Frustum frustum = event.getFrustum();

        List<Draw> draws = new ArrayList<>();
        for (SeamChunk chunk : CHUNKS.values()) {
            if (!sectionOnScreen(minecraft, frustum, chunk.chunkX, sectionY, chunk.chunkZ, minY)) continue;
            Vector3f offset = new Vector3f(
                    (float) ((chunk.chunkX << 4) - camera.x),
                    (float) (minY + surfaceOffset - SeamTiles.TOP - camera.y),
                    (float) ((chunk.chunkZ << 4) - camera.z));
            for (ShaftMesh mesh : chunk.meshes) {
                draws.add(new Draw(mesh, offset, mesh.agartha ? agarthaColor : overworldColor, shaftParameters(wall, mesh.light)));
            }
        }
        if (draws.isEmpty()) return null;
        return new Prepared(draws, new Matrix4f(event.getModelViewMatrix()), new Matrix4f(event.getProjectionMatrix()),
                Fog.capture());
    }

    private static void draw(Prepared prepared) {
        Minecraft minecraft = Minecraft.getInstance();
        int blocks = minecraft.getTextureManager().getTexture(BLOCK_ATLAS).getId();
        minecraft.gameRenderer.lightTexture().turnOnLightLayer();
        int lightmap = RenderSystem.getShaderTexture(2);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1.0F, -10.0F);
        try {
            shader.setSampler("BlockAtlas", blocks);
            shader.setSampler("Lightmap", lightmap);
            for (Draw draw : prepared.draws) {
                int day = panoramas[draw.mesh.agartha ? 0 : 2].id();
                int night = panoramas[draw.mesh.agartha ? 1 : 3].id();
                RenderSystem.setShaderColor(draw.color.x, draw.color.y, draw.color.z, draw.color.w);
                shader.safeGetUniform("ModelOffset").set(draw.offset.x, draw.offset.y, draw.offset.z);
                shader.safeGetUniform("ShaftParams").set(draw.shaft);
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, prepared.modelView, prepared.projection,
                        minecraft.getWindow());
                shader.apply();
                bindPanorama(DAY_UNIT, day, "PanoramaDay");
                bindPanorama(NIGHT_UNIT, night, "PanoramaNight");
                draw.mesh.buffer.bind();
                draw.mesh.buffer.draw();
                bindPanorama(DAY_UNIT, 0, null);
                bindPanorama(NIGHT_UNIT, 0, null);
                shader.clear();
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.polygonOffset(0.0F, 0.0F);
            RenderSystem.disablePolygonOffset();
            RenderSystem.enableCull();
            minecraft.gameRenderer.lightTexture().turnOffLightLayer();
        }
    }

    /** Binds a cubemap to a texture unit and points the shader's sampler at it; 1.21.1's
     *  ShaderInstance binds its listed samplers as 2D textures only. */
    private static void bindPanorama(int unit, int texture, String sampler) {
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL13.GL_TEXTURE_CUBE_MAP, texture);
        if (sampler != null) {
            Uniform.uploadInteger(Uniform.glGetUniformLocation(shader.getId(), sampler), unit);
        }
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
    }

    /**
     * One far shaft's parameters, passed in TextureMat (seam_portal.fsh reads its columns):
     * (depth, view height, unused, light 0), the wall sprite's atlas rectangle (u0, v0, u1,
     * v1), (shaft layers shown, fade layers, sky spread, unused), and (light 1-4): the packed
     * SeamLight samples.
     */
    private static Matrix4f shaftParameters(TextureAtlasSprite wall, float[] light) {
        return new Matrix4f(
                new Vector4f(FAR_DEPTH, VIEW_HEIGHT, 0.0F, light[0]),
                new Vector4f(wall.getU0(), wall.getV0(), wall.getU1(), wall.getV1()),
                new Vector4f(SHOWN_SHAFT_LAYERS, SHAFT_FADE_LAYERS, SKY_SPREAD, 0.0F),
                new Vector4f(light[1], light[2], light[3], light[4]));
    }

    /** Whether the terrain section holding a chunk's seam tiles is being drawn: the portal
     *  must not appear where the painted tiles (and the shaft around them) are not. */
    private static boolean sectionOnScreen(Minecraft minecraft, Frustum frustum, int chunkX, int sectionY, int chunkZ, int minY) {
        Boolean sodium = SodiumSections.sectionReady(chunkX, sectionY, chunkZ);
        if (sodium != null) return sodium;
        BlockPos corner = new BlockPos(chunkX << 4, minY, chunkZ << 4);
        return minecraft.levelRenderer.isSectionCompiled(corner)
                && frustum.isVisible(new AABB(corner.getX(), corner.getY(), corner.getZ(),
                        corner.getX() + 16, corner.getY() + 16, corner.getZ() + 16));
    }

    private record Draw(ShaftMesh mesh, Vector3f offset, Vector4f color, Matrix4f shaft) {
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
        final VertexBuffer buffer;
        final int quads;
        float[] light = SeamLight.pack(new int[SeamLight.LAYERS.length]);

        private ShaftMesh(SeamTiles.Shaft shaft, boolean agartha, VertexBuffer buffer, int quads) {
            this.shaft = shaft;
            this.agartha = agartha;
            this.buffer = buffer;
            this.quads = quads;
        }

        static ShaftMesh build(int chunkX, int chunkZ, SeamTiles.Shaft shaft, BitSet tiles, int topRadius, boolean agartha) {
            List<int[]> runs = SeamTiles.runs(tiles);
            int vertexSize = DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
            float centreU = shaft.centreX() - (chunkX << 4) + 0.5F;
            float centreV = shaft.centreZ() - (chunkZ << 4) + 0.5F;
            // topRadius is the near opening's width (farTopRadius): the far shaft starts as wide.
            int bottom = topRadius;
            int top = bottom > PolarMawFeature.SMALL_OPENING_RADIUS
                    ? PolarMawFeature.SMALL_OPENING_RADIUS : shaft.viewRadius();
            topRadius = top;
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(runs.size() * 4 * vertexSize)) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int[] run : runs) {
                    int x0 = run[0], z = run[1], x1 = run[2];
                    builder.addVertex(x0, SeamTiles.TOP, z).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x0, SeamTiles.TOP, z + 1).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x1, SeamTiles.TOP, z + 1).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                    builder.addVertex(x1, SeamTiles.TOP, z).setUv(centreU, centreV).setColor(bottom, topRadius, 0, 255);
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(builder.buildOrThrow());
                VertexBuffer.unbind();
                return new ShaftMesh(shaft, agartha, buffer, runs.size());
            }
        }
    }

    private record SeamChunk(int chunkX, int chunkZ, SeamTiles tiles, Map<SeamTiles.Shaft, Integer> tops,
                             List<ShaftMesh> meshes) {
        static SeamChunk build(int chunkX, int chunkZ, SeamTiles tiles, Map<SeamTiles.Shaft, Integer> tops) {
            List<ShaftMesh> meshes = new ArrayList<>();
            tiles.agartha().forEach((shaft, bits) -> meshes.add(
                    ShaftMesh.build(chunkX, chunkZ, shaft, bits, tops.getOrDefault(shaft, shaft.viewRadius()), true)));
            tiles.overworld().forEach((shaft, bits) -> meshes.add(
                    ShaftMesh.build(chunkX, chunkZ, shaft, bits, tops.getOrDefault(shaft, shaft.viewRadius()), false)));
            return new SeamChunk(chunkX, chunkZ, tiles, tops, meshes);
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
