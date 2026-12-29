package dev.agartha.client.sky;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.Agartha;
import dev.agartha.client.CrossingAnimation;
import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.client.compat.IrisSkyDepth;
import dev.agartha.client.compat.IrisSkyPipelines;
import dev.agartha.client.hollow.HollowCurve;
import dev.agartha.config.AgarthaConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class AgarthaSkyboxRenderer implements CustomSkyboxRenderer {
    private static final int LONGITUDE_SEGMENTS = 64;
    private static final int LATITUDE_SEGMENTS = 32;
    private static final int CORONA_FRAMES = 32;
    private static final int ISLAND_COUNT = 8;
    private static final int DOME_INDEX_COUNT = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS * 6;
    private static final float SKY_RADIUS = 512.0F;
    private static final float SUN_DISTANCE = 360.0F;
    private static final float SUN_DISC_WIDTH = 154.0F;
    /** Fixed eastward tilt from overhead. Match SUN_TILT_DEGREES in seam_panoramas.py. */
    public static final float SUN_TILT_DEGREES = 18.0F;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    /** Fixed downward shift as a fraction of the dome radius to hide the shore seam. */
    private static final float SHORE_DIP = (float) Math.tan(Math.toRadians(1.5));
    private static final Vector3f ZERO = new Vector3f();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Map<String, Identifier> TEXTURE_IDS = new HashMap<>();

    private static final RenderPipeline ADDITIVE_SKY_PIPELINE = RenderPipelines.END_SKY.toBuilder()
        .withLocation(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "pipeline/sky_additive"))
        .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
        .build();
    private static final RenderPipeline CLOUD_SKY_PIPELINE = RenderPipelines.END_SKY.toBuilder()
        .withLocation(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "pipeline/sky_clouds"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .build();

    private static final SkyPipelines VANILLA = new SkyPipelines(RenderPipelines.END_SKY, CLOUD_SKY_PIPELINE, ADDITIVE_SKY_PIPELINE);
    private static final SkyPipelines AFTER_SHADERS = afterShadersPipelines(false);
    private static final SkyPipelines AFTER_SHADERS_WITH_LODS = afterShadersPipelines(true);
    private static PendingSky pendingSky;

    private static GpuBuffer domeBuffer;
    /** The upper half of the shore's sphere. The shore is painted as seen from inside the hollow
     *  (dev/asset-generators/far_shore.py), the zenith included, so it needs no cap; the mesh is
     *  finer than the other domes' to keep the texture straight where its columns converge.
     *  {@link ShoreShape} joins it to the rim of the visible land. */
    private static GpuBuffer shoreDomeBuffer;
    private static final int SHORE_LONGITUDES = 128, SHORE_LATITUDES = 73;
    private static final int SHORE_INDEX_COUNT = SHORE_LONGITUDES * SHORE_LATITUDES * 6;
    /** The fog veil: opaque below the horizon and up to {@link #VEIL_SOLID_TO} above the rim of
     *  the loaded land, fading out by {@link #VEIL_CLEAR_FROM}, so fog hides the low sky and the
     *  far shore's foot. Higher up {@link SkyFogOcclusion#overhead} decides how much of it there is. */
    private static GpuBuffer veilBuffer;
    private static final float VEIL_SOLID_TO = (float) Math.toRadians(4.0), VEIL_CLEAR_FROM = (float) Math.toRadians(16.0);
    /** Mean colours of the painted land a few hundred blocks out, day, bleached and starry (ShoreShapeTest). */
    static final int NEAR_LAND = 0xFF6B794C, NEAR_LAND_BLEACHED = 0xFF9D9E80, NEAR_LAND_STARRY = 0xFF2E454B;
    /** How opaque the sky_fog texture is over that land. */
    private static final float NEAR_LAND_AIR = 0.5F;
    private static int landColor = NEAR_LAND;

    /** The far shore's colour at the rim of the loaded land, as last drawn. */
    public static int landColor() {
        return landColor;
    }

    /** The rim haze: the same in every biome, but only a thin band. The land curving up fades into
     *  fog at the render distance; this lets the far shore rise out of that fog. */
    private static GpuBuffer rimBuffer;
    private static final float RIM_SOLID_TO = (float) Math.toRadians(-0.5), RIM_CLEAR_FROM = (float) Math.toRadians(4.0);
    /** Below the rim the haze fades out again over this angle: the painted land goes on there. */
    private static final float RIM_FOOT = (float) Math.toRadians(5.0);
    private static final float RIM_OPACITY = 0.96F;
    /** Elevation of the land's rim (HollowCurve) the two bands were last built for. */
    private static float bandRim = Float.NaN;
    private static GpuBuffer sunQuadBuffer;
    private static GpuBuffer coronaFramesBuffer;
    private static GpuBuffer islandBuffer;
    private static GpuBuffer quadIndexBuffer;
    private static VertexFormat.IndexType quadIndexType;

    private final State state;
    private final Matrix4f transform = new Matrix4f();
    private final Vector4f color = new Vector4f();
    private final Quaternionf sunRotation = new Quaternionf()
        .rotationZ((float) Math.toRadians(-SUN_TILT_DEGREES))
        .rotateX(-(float) Math.PI / 2.0F);
    private final Vector3f sunDirection = sunRotation.transform(new Vector3f(0.0F, 0.0F, 1.0F));
    private float cycleRed = 1, cycleGreen = 1, cycleBlue = 1;
    /** This frame's downward shift of the shore dome (blocks at sky scale). */

    public AgarthaSkyboxRenderer(State state) {
        this.state = state;
    }

    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(ADDITIVE_SKY_PIPELINE);
        event.registerPipeline(CLOUD_SKY_PIPELINE);
        AFTER_SHADERS.register(event);
        AFTER_SHADERS_WITH_LODS.register(event);
    }

    private static SkyPipelines afterShadersPipelines(boolean lods) {
        return new SkyPipelines(
            afterShadersPipeline(RenderPipelines.END_SKY, "sky", lods),
            afterShadersPipeline(CLOUD_SKY_PIPELINE, "sky_clouds", lods),
            afterShadersPipeline(ADDITIVE_SKY_PIPELINE, "sky_additive", lods)
        );
    }

    private static RenderPipeline afterShadersPipeline(RenderPipeline base, String name, boolean lods) {
        Identifier shader = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "core/sky_after_shaders");
        var builder = base.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "pipeline/" + name + (lods ? "_after_shaders_lod" : "_after_shaders")))
            .withVertexShader(shader)
            .withDepthStencilState(new DepthStencilState(CompareOp.EQUAL, false));
        if (!lods) {
            builder.withFragmentShader(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "core/sky_after_shaders_plain"));
        } else {
            builder.withFragmentShader(shader)
                .withUniform("Globals", UniformType.UNIFORM_BUFFER)
                .withSampler("DhDepth")
                .withSampler("VoxyOpaqueDepth")
                .withSampler("VoxyTranslucentDepth");
        }
        return builder.build();
    }

    public static void clearPendingSky() {
        pendingSky = null;
    }

    public static void renderAfterShaders(Object irisPipeline) {
        PendingSky pending = pendingSky;
        clearPendingSky();
        if (pending == null) {
            return;
        }
        GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType projectionType = RenderSystem.getProjectionType();
        try (IrisSkyDepth depth = IrisSkyDepth.open(irisPipeline)) {
            RenderSystem.setProjectionMatrix(pending.projection, pending.projectionType);
            pending.draw.draw(depth.hasLods() ? AFTER_SHADERS_WITH_LODS : AFTER_SHADERS, depth);
        } finally {
            RenderSystem.setProjectionMatrix(projection, projectionType);
        }
    }

    /**
     * Queues a sky to be drawn over the shader pack's finished frame, on the pixels where no
     * terrain was drawn: packs build their own sky in composite passes and would replace ours.
     */
    static void queueAfterShaders(AfterShadersSky draw) {
        pendingSky = new PendingSky(draw, RenderSystem.getProjectionMatrixBuffer(), RenderSystem.getProjectionType());
    }

    @FunctionalInterface
    interface AfterShadersSky {
        void draw(SkyPipelines pipelines, IrisSkyDepth depth);
    }

    record SkyPipelines(RenderPipeline sky, RenderPipeline clouds, RenderPipeline additive) {
        void register(RegisterRenderPipelinesEvent event) {
            event.registerPipeline(sky);
            event.registerPipeline(clouds);
            event.registerPipeline(additive);
        }
    }

    private record PendingSky(AfterShadersSky draw, GpuBufferSlice projection, ProjectionType projectionType) {}

    @Override
    public boolean renderSky(
        LevelRenderState levelRenderState,
        SkyRenderState skyRenderState,
        Matrix4fc modelViewMatrix,
        Runnable setupFog
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !AgarthaConfig.customSkybox()) {
            return false;
        }

        setupFog.run();
        CameraRenderState camera = levelRenderState.cameraRenderState;
        // Under water only the water's fog colour belongs behind the terrain, and the frame is already cleared to it.
        // The sky takes no fog, so it would show wherever the loaded water ends.
        if (camera.fogType != FogType.NONE) return true;
        if (IrisSkyPipelines.shaderPackInUse()) {
            long gameTime = levelRenderState.gameTime;
            float starAngle = skyRenderState.starAngle, starBrightness = skyRenderState.starBrightness;
            Matrix4f modelView = new Matrix4f(modelViewMatrix);
            queueAfterShaders((pipelines, depth) ->
                drawSky(camera, modelView, gameTime, starAngle, starBrightness, pipelines, depth));
        } else {
            drawSky(camera, modelViewMatrix, levelRenderState.gameTime, skyRenderState.starAngle,
                skyRenderState.starBrightness, VANILLA, null);
        }
        return true;
    }

    private void drawSky(CameraRenderState camera, Matrix4fc modelViewMatrix, long gameTime, float starAngle,
                         float starBrightness, SkyPipelines pipelines, IrisSkyDepth depth) {
        Minecraft minecraft = Minecraft.getInstance();
        long timeOfDay = Math.floorMod(minecraft.level.getOverworldClockTime(), 24_000L);
        float vanillaDarkness = Math.clamp(minecraft.level.getSkyDarken() / 11.0F, 0.0F, 1.0F);
        float lightLevel = Math.max(0.30F, 1.0F - vanillaDarkness);
        float nightProgress = nightProgress(timeOfDay);
        String ending = minecraft.player == null ? "" :
                minecraft.player.getData(dev.agartha.crossing.AgarthaAttachments.SUN_ENDING.get());
        int sunStage = minecraft.player == null ? 0
                : minecraft.player.getData(dev.agartha.crossing.AgarthaAttachments.SUN_STAGE.get());
        State state = switch (ending) {
            case "wake" -> State.WAKE;
            case "release" -> State.RELEASE;
            case "mend" -> nightProgress >= 1F ? State.RELEASE : State.RADIANT;
            default -> staged(this.state, sunStage);
        };
        // The Sun's stages (SunStages) dim the whole sky until an ending is chosen.
        if (ending.isEmpty()) lightLevel *= stageLight(sunStage);
        if (ending.equals("release")) {
            nightProgress = 1F;
            lightLevel = .42F;
        } else if (ending.equals("wake")) {
            nightProgress = 0F;
            lightLevel = 1F;
            starBrightness = 0F;
        }
        float warmth = nightProgress;
        cycleRed = lightLevel + 0.04F * warmth;
        cycleGreen = lightLevel - 0.02F * warmth;
        cycleBlue = lightLevel - 0.08F * warmth;
        float starAlpha = Math.max(state.starAlpha, Math.max(nightProgress, starBrightness));
        float clampedStarAlpha = Math.clamp(Math.max(state.starAlpha, nightProgress), 0.0F, 1.0F);
        float starryShoreAlpha = clampedStarAlpha * clampedStarAlpha * (3.0F - 2.0F * clampedStarAlpha);
        ensureBuffers();
        ensureIndexBuffer();

        AgarthaBiomeVisuals visuals = AgarthaBiomeVisuals.forPosition(
            minecraft.level,
            camera.blockPos
        );
        boolean mawInterior = CrossingAnimation.isInMawInterior();
        if (mawInterior) followRim(0.0F, (float) ShoreShape.EYE, 0.0F);
        else followRim(HollowCurve.rimElevation(), HollowCurve.heightAboveRim(), HollowCurve.riseAtRim());
        float atmosphere = mawInterior
            ? 0.0F
            : Math.clamp((1.0F - visuals.fogFar()) * 0.20F, 0.04F, 0.16F);
        float atmosphereOpacity = mawInterior
            ? 0.0F
            : Math.clamp((1.0F - visuals.fogFar()) * 0.55F, 0.02F, 0.38F);
        float shoreRed = fogTint(state.red, visuals.fog(), 16, atmosphere);
        float shoreGreen = fogTint(state.green, visuals.fog(), 8, atmosphere);
        float shoreBlue = fogTint(state.blue, visuals.fog(), 0, atmosphere);
        // What the painted land looks like where the loaded land ends, for the fog that joins them.
        int land = state.shoreTexture.endsWith("bleached") ? NEAR_LAND_BLEACHED
            : state.shoreTexture.endsWith("starry") ? NEAR_LAND_STARRY
            : ARGB.linearLerp(starryShoreAlpha, NEAR_LAND, NEAR_LAND_STARRY);
        float fogColorRed = ((visuals.fog() >> 16) & 0xFF) / 255.0F;
        float fogColorGreen = ((visuals.fog() >> 8) & 0xFF) / 255.0F;
        float fogColorBlue = (visuals.fog() & 0xFF) / 255.0F;
        // As drawn: dimmed by the day cycle, under the thin haze of the atmosphere.
        float air = atmosphereOpacity * NEAR_LAND_AIR;
        landColor = ARGB.colorFromFloat(1.0F,
            Math.clamp((ARGB.redFloat(land) * shoreRed * (1.0F - air) + fogColorRed * air) * cycleRed, 0.0F, 1.0F),
            Math.clamp((ARGB.greenFloat(land) * shoreGreen * (1.0F - air) + fogColorGreen * air) * cycleGreen, 0.0F, 1.0F),
            Math.clamp((ARGB.blueFloat(land) * shoreBlue * (1.0F - air) + fogColorBlue * air) * cycleBlue, 0.0F, 1.0F));
        float fogRed = fogTint(1.0F, visuals.fog(), 16, atmosphere);
        float fogGreen = fogTint(1.0F, visuals.fog(), 8, atmosphere);
        float fogBlue = fogTint(1.0F, visuals.fog(), 0, atmosphere);
        AbstractTexture atmosphereTexture = texture("sky_fog");
        GpuBufferSlice atmosphereTransform = shoreTransform(
            modelViewMatrix,
            SKY_RADIUS - 0.5F,
            0.0F,
            fogColorRed,
            fogColorGreen,
            fogColorBlue,
            atmosphereOpacity
        );
        // Hazy biomes' fog veils the low sky as it does terrain: a fog-coloured band from below
        // the horizon to a little above eye level, and in foggy biomes the whole sky.
        float occlusion = SkyFogOcclusion.amount(visuals, mawInterior);
        AbstractTexture occlusionTexture = occlusion > 0.004F ? texture("sky_occlusion") : null;
        GpuBufferSlice occlusionTransform = occlusionTexture != null
            ? fogVeilTransform(modelViewMatrix, SKY_RADIUS - 9.0F, occlusion)
            : null;
        float overhead = SkyFogOcclusion.overhead();
        GpuBufferSlice overheadTransform = occlusionTexture != null && overhead > 0.004F
            ? fogVeilTransform(modelViewMatrix, SKY_RADIUS - 8.5F, overhead)
            : null;
        GpuBufferSlice rimTransform = mawInterior ? null
            : fogVeilTransform(modelViewMatrix, SKY_RADIUS - 8.0F, RIM_OPACITY);
        AbstractTexture rimTexture = rimTransform == null ? null : texture("sky_occlusion");
        boolean lowDetail = minecraft.options.graphicsPreset().get() == GraphicsPreset.FAST;
        GpuBufferSlice farSkyTransform;
        GpuBufferSlice starryShoreTransform = null;
        GpuBufferSlice fallbackCloudTransform = null;
        GpuBufferSlice fallbackSunTransform = null;
        AbstractTexture farSkyTexture;
        AbstractTexture starryShoreTexture = null;
        AbstractTexture fallbackCloudTexture = null;
        AbstractTexture fallbackSunTexture = null;
        if (lowDetail) {
            farSkyTexture = texture(state.shoreTexture + "_low");
            farSkyTransform = shoreTransform(modelViewMatrix, SKY_RADIUS, 0.0F, shoreRed, shoreGreen, shoreBlue, 1.0F);
            if (!state.shoreTexture.equals("far_shore_starry") && starryShoreAlpha > 0.0F) {
                starryShoreTexture = texture("far_shore_starry_low");
                starryShoreTransform = shoreTransform(
                    modelViewMatrix, SKY_RADIUS - 1.0F, 0.0F,
                    shoreRed, shoreGreen, shoreBlue, starryShoreAlpha
                );
            }
            fallbackCloudTexture = texture("cloud_river_1");
            fallbackCloudTransform = domeTransform(
                modelViewMatrix,
                SKY_RADIUS - 3.0F,
                0.0F,
                fogRed,
                fogGreen,
                fogBlue,
                0.68F
            );
            if (state.sunVisible) {
                fallbackSunTexture = texture("fallback_sun");
                fallbackSunTransform = sunTransform(modelViewMatrix, SUN_DISTANCE, SUN_DISC_WIDTH * 1.55F, 1.0F, 1.0F, 1.0F, 1.0F);
            }
            var target = minecraft.getMainRenderTarget();
            try (RenderPass pass = createRenderPass(target, "Agartha low-detail sky")) {
                if (depth != null) depth.bind(pass);
                drawShore(pass, pipelines, farSkyTexture, farSkyTransform, true);
                if (starryShoreTexture != null) {
                    drawShore(pass, pipelines, starryShoreTexture, starryShoreTransform, false);
                }
                pass.setPipeline(pipelines.clouds);
                RenderSystem.bindDefaultUniforms(pass);
                if (!mawInterior) {
                    draw(pass, fallbackCloudTexture, domeBuffer, 0, DOME_INDEX_COUNT, fallbackCloudTransform);
                }
                if (state.sunVisible) {
                    pass.setPipeline(pipelines.sky);
                    RenderSystem.bindDefaultUniforms(pass);
                    draw(pass, fallbackSunTexture, sunQuadBuffer, 0, 6, fallbackSunTransform);
                }
                pass.setPipeline(pipelines.clouds);
                RenderSystem.bindDefaultUniforms(pass);
                if (!mawInterior) {
                    draw(pass, atmosphereTexture, shoreDomeBuffer, 0, SHORE_INDEX_COUNT, atmosphereTransform);
                }
                if (rimTexture != null) {
                    draw(pass, rimTexture, rimBuffer, 0, DOME_INDEX_COUNT, rimTransform);
                }
                if (overheadTransform != null) {
                    draw(pass, occlusionTexture, domeBuffer, 0, DOME_INDEX_COUNT, overheadTransform);
                }
                if (occlusionTexture != null) {
                    draw(pass, occlusionTexture, veilBuffer, 0, DOME_INDEX_COUNT, occlusionTransform);
                }
            }
            return;
        }

        AbstractTexture shoreTexture = texture(state.shoreTexture);
        if (!state.shoreTexture.equals("far_shore_starry") && starryShoreAlpha > 0.0F) {
            starryShoreTexture = texture("far_shore_starry");
            starryShoreTransform = shoreTransform(
                modelViewMatrix, SKY_RADIUS - 1.0F, 0.0F,
                shoreRed, shoreGreen, shoreBlue, starryShoreAlpha
            );
        }
        AbstractTexture starsTexture = starAlpha > 0.0F ? texture("stars") : null;
        AbstractTexture cloud1Texture = texture("cloud_river_1");
        AbstractTexture cloud2Texture = texture("cloud_river_2");
        AbstractTexture cloud3Texture = texture("cloud_river_3");
        AbstractTexture islandsTexture = texture("floating_islands");
        AbstractTexture sunTexture = state.sunVisible ? texture("black_sun_disc") : null;
        AbstractTexture coronaTexture = state.sunVisible && state.coronaTexture != null ? texture(state.coronaTexture) : null;
        AbstractTexture glowTexture = coronaTexture != null && state.glowStrength > 0.0F ? texture("sun_glow") : null;

        GpuBufferSlice shoreTransform = shoreTransform(modelViewMatrix, SKY_RADIUS, 0.0F, shoreRed, shoreGreen, shoreBlue, 1.0F);
        GpuBufferSlice starsTransform = starAlpha > 0.0F
            ? domeTransform(modelViewMatrix, SKY_RADIUS - 1.0F, starAngle, state.red, state.green, state.blue, starAlpha)
            : null;
        GpuBufferSlice cloud1Transform = domeTransform(
            modelViewMatrix, SKY_RADIUS - 3.0F, 0.0F,
            fogTint(1.0F, visuals.fog(), 16, atmosphere),
            fogTint(1.0F, visuals.fog(), 8, atmosphere),
            fogTint(1.0F, visuals.fog(), 0, atmosphere),
            0.68F
        );
        GpuBufferSlice cloud2Transform = domeTransform(
            modelViewMatrix, SKY_RADIUS - 5.0F, 0.0F,
            fogTint(1.0F, visuals.fog(), 16, atmosphere),
            fogTint(1.0F, visuals.fog(), 8, atmosphere),
            fogTint(1.0F, visuals.fog(), 0, atmosphere),
            0.48F
        );
        GpuBufferSlice cloud3Transform = domeTransform(
            modelViewMatrix, SKY_RADIUS - 7.0F, 0.0F,
            fogTint(1.0F, visuals.fog(), 16, atmosphere),
            fogTint(1.0F, visuals.fog(), 8, atmosphere),
            fogTint(1.0F, visuals.fog(), 0, atmosphere),
            0.36F
        );

        // The aurora: two curtains drifting past each other.
        float aurora = mawInterior ? 0.0F : dev.agartha.client.biome.RegionalWeatherView.aurora();
        AbstractTexture auroraTexture = aurora > 0.004F ? texture("aurora") : null;
        float drift = (gameTime % 72_000L) * (float) (Math.PI * 2.0 / 72_000.0);
        GpuBufferSlice auroraTransform = auroraTexture == null ? null
            : domeTransform(modelViewMatrix, SKY_RADIUS - 2.0F, drift * 3.0F, 1.6F, 1.6F, 1.6F,
                aurora * (0.80F + 0.20F * (float) Math.sin(gameTime * 0.021)));
        GpuBufferSlice auroraTransform2 = auroraTexture == null ? null
            : domeTransform(modelViewMatrix, SKY_RADIUS - 2.5F, 2.1F - drift * 2.0F, 1.1F, 1.3F, 1.8F,
                aurora * (0.45F + 0.25F * (float) Math.sin(gameTime * 0.013 + 1.7)));

        transform.set(modelViewMatrix);
        GpuBufferSlice islandsTransform = writeTransform(1.0F, 1.0F, 1.0F, 0.88F);
        GpuBufferSlice sunTransform = state.sunVisible
            ? sunTransform(modelViewMatrix, SUN_DISTANCE, SUN_DISC_WIDTH, state.red, state.green, state.blue, 1.0F)
            : null;
        int coronaFrame = state.coronaFrameTicks > 0 ? (int) (gameTime / state.coronaFrameTicks) % CORONA_FRAMES : 0;
        GpuBufferSlice coronaTransform = coronaTexture != null
            ? sunTransform(
                modelViewMatrix,
                SUN_DISTANCE - 1.0F,
                SUN_DISC_WIDTH * state.coronaScale,
                state.red,
                state.green,
                state.blue,
                state.coronaStrength
            )
            : null;
        GpuBufferSlice glowTransform = glowTexture != null
            ? sunTransform(
                modelViewMatrix,
                SUN_DISTANCE - 2.0F,
                SUN_DISC_WIDTH * 4.0F,
                state.red,
                state.green,
                state.blue,
                state.glowStrength
            )
            : null;

        var target = minecraft.getMainRenderTarget();
        try (RenderPass pass = createRenderPass(target, "Agartha sky")) {
            if (depth != null) depth.bind(pass);
            drawShore(pass, pipelines, shoreTexture, shoreTransform, true);
            if (starryShoreTexture != null) {
                drawShore(pass, pipelines, starryShoreTexture, starryShoreTransform, false);
            }
            pass.setPipeline(pipelines.sky);
            RenderSystem.bindDefaultUniforms(pass);
            if (starsTexture != null) {
                draw(pass, starsTexture, domeBuffer, 0, DOME_INDEX_COUNT, starsTransform);
            }
            if (auroraTexture != null) {
                pass.setPipeline(pipelines.additive);
                RenderSystem.bindDefaultUniforms(pass);
                draw(pass, auroraTexture, domeBuffer, 0, DOME_INDEX_COUNT, auroraTransform);
                draw(pass, auroraTexture, domeBuffer, 0, DOME_INDEX_COUNT, auroraTransform2);
            }
            pass.setPipeline(pipelines.clouds);
            RenderSystem.bindDefaultUniforms(pass);
            if (!mawInterior) {
                draw(pass, cloud1Texture, domeBuffer, 0, DOME_INDEX_COUNT, cloud1Transform);
                draw(pass, cloud2Texture, domeBuffer, 0, DOME_INDEX_COUNT, cloud2Transform);
                draw(pass, cloud3Texture, domeBuffer, 0, DOME_INDEX_COUNT, cloud3Transform);
            }

            pass.setPipeline(pipelines.sky);
            RenderSystem.bindDefaultUniforms(pass);
            drawIslands(pass, islandsTexture, islandsTransform);
            if (sunTexture != null) {
                draw(pass, sunTexture, sunQuadBuffer, 0, 6, sunTransform);
            }

            if (coronaTexture != null) {
                pass.setPipeline(pipelines.additive);
                RenderSystem.bindDefaultUniforms(pass);
                draw(pass, coronaTexture, coronaFramesBuffer, coronaFrame * 4, 6, coronaTransform);
                if (glowTexture != null) {
                    draw(pass, glowTexture, sunQuadBuffer, 0, 6, glowTransform);
                }
            }
            pass.setPipeline(pipelines.clouds);
            RenderSystem.bindDefaultUniforms(pass);
            if (!mawInterior) {
                draw(pass, atmosphereTexture, shoreDomeBuffer, 0, SHORE_INDEX_COUNT, atmosphereTransform);
            }
            if (rimTexture != null) {
                draw(pass, rimTexture, rimBuffer, 0, DOME_INDEX_COUNT, rimTransform);
            }
            if (overheadTransform != null) {
                draw(pass, occlusionTexture, domeBuffer, 0, DOME_INDEX_COUNT, overheadTransform);
            }
            if (occlusionTexture != null) {
                draw(pass, occlusionTexture, veilBuffer, 0, DOME_INDEX_COUNT, occlusionTransform);
            }
        }
    }

    private static float fogTint(float base, int fogColor, int shift, float strength) {
        float fogComponent = ((fogColor >> shift) & 0xFF) / 255.0F;
        return base * (1.0F - strength) + fogComponent * strength;
    }

    /** Agartha's night: fades in over ticks 16000-19000, holds, and fades out over 23000-24000. */
    public static float nightProgress(long timeOfDay) {
        return AgarthaDayCycle.nightProgress(timeOfDay);
    }

    /** Clock-based shader orbit in Iris degrees: 90 noon, 270 midnight.
     * Keep lighting vectors and the shader's shadow projection consistent. */
    public static float shaderSunAngle(long timeOfDay) {
        // Vanilla's eased celestial orbit, also reconstructed by Complementary from worldTime.
        double phase = Math.floorMod(timeOfDay, 24_000L) / 24_000.0 - 0.25;
        phase -= Math.floor(phase);
        double eased = phase + (0.5 - Math.cos(phase * Math.PI) * 0.5 - phase) / 3.0;
        return (float) ((eased * 360.0 + 90.0) % 360.0);
    }

    private GpuBufferSlice domeTransform(
        Matrix4fc modelViewMatrix,
        float radius,
        float rotation,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        transform.set(modelViewMatrix).rotateY(rotation).scale(radius);
        return writeTransform(red, green, blue, alpha);
    }

    /** A fixed, camera-centred dome for the far shore and its horizon haze. */
    private GpuBufferSlice shoreTransform(
        Matrix4fc modelViewMatrix,
        float radius,
        float rotation,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        // Only directions matter for the sky, so shrink the lowered sphere to keep its far
        // side within the original radius (inside the far clip plane); the dip is unchanged.
        float scaled = radius / (1.0F + SHORE_DIP);
        transform.set(modelViewMatrix).translate(0.0F, -scaled * SHORE_DIP, 0.0F)
            .rotateY(rotation).scale(scaled);
        return writeTransform(red, green, blue, alpha);
    }

    private GpuBufferSlice sunTransform(
        Matrix4fc modelViewMatrix,
        float distance,
        float width,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        transform.set(modelViewMatrix)
            .translate(sunDirection.x * distance, sunDirection.y * distance, sunDirection.z * distance)
            .rotate(sunRotation)
            .scale(width, width, 1.0F);
        return writeTransform(red, green, blue, alpha);
    }

    /** The fog veil: this frame's fog colour as is (it already follows the day cycle). */
    private GpuBufferSlice fogVeilTransform(Matrix4fc modelViewMatrix, float radius, float alpha) {
        transform.set(modelViewMatrix).scale(radius);
        color.set(SkyFogOcclusion.red(), SkyFogOcclusion.green(), SkyFogOcclusion.blue(), alpha);
        return RenderSystem.getDynamicUniforms().writeTransform(transform, color, ZERO, IDENTITY);
    }

    private GpuBufferSlice writeTransform(float red, float green, float blue, float alpha) {
        color.set(red * cycleRed, green * cycleGreen, blue * cycleBlue, alpha);
        return RenderSystem.getDynamicUniforms().writeTransform(transform, color, ZERO, IDENTITY);
    }

    private void drawIslands(RenderPass pass, AbstractTexture texture, GpuBufferSlice dynamicTransforms) {
        pass.setUniform("DynamicTransforms", dynamicTransforms);
        pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
        pass.setVertexBuffer(0, islandBuffer);
        pass.setIndexBuffer(quadIndexBuffer, quadIndexType);
        for (int island = 0; island < ISLAND_COUNT; island++) {
            pass.drawIndexed(island * 4, 0, 6, 1);
        }
    }

    /** The far shore. Leaves the translucent pipeline bound. {@code opaque} is false for overlays (starry shore). */
    private void drawShore(RenderPass pass, SkyPipelines pipelines, AbstractTexture texture, GpuBufferSlice transform, boolean opaque) {
        pass.setPipeline(opaque ? pipelines.sky : pipelines.clouds);
        RenderSystem.bindDefaultUniforms(pass);
        draw(pass, texture, shoreDomeBuffer, 0, SHORE_INDEX_COUNT, transform);
        if (opaque) {
            pass.setPipeline(pipelines.clouds);
            RenderSystem.bindDefaultUniforms(pass);
        }
    }

    private void draw(
        RenderPass pass,
        AbstractTexture texture,
        GpuBuffer vertexBuffer,
        int baseVertex,
        int indexCount,
        GpuBufferSlice dynamicTransforms
    ) {
        pass.setUniform("DynamicTransforms", dynamicTransforms);
        pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
        pass.setVertexBuffer(0, vertexBuffer);
        pass.setIndexBuffer(quadIndexBuffer, quadIndexType);
        pass.drawIndexed(baseVertex, 0, indexCount, 1);
    }

    private static RenderPass createRenderPass(RenderTarget target, String name) {
        return RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(
                () -> name,
                target.getColorTextureView(),
                OptionalInt.empty(),
                target.getDepthTextureView(),
                OptionalDouble.empty()
            );
    }

    private AbstractTexture texture(String name) {
        Identifier id = TEXTURE_IDS.computeIfAbsent(
            name,
            textureName -> Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/environment/" + textureName + ".png")
        );
        return Minecraft.getInstance().getTextureManager().getTexture(id);
    }

    private static void ensureIndexBuffer() {
        // Other renderers can grow the shared index buffer and close its previous allocation.
        var quadIndices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        quadIndexBuffer = quadIndices.getBuffer(Math.max(DOME_INDEX_COUNT, SHORE_INDEX_COUNT));
        quadIndexType = quadIndices.type();
    }

    private static void ensureBuffers() {
        if (domeBuffer != null) {
            return;
        }

        domeBuffer = buildDome();
        sunQuadBuffer = buildSunQuad();
        coronaFramesBuffer = buildCoronaFrames();
        islandBuffer = buildIslands();
    }

    private static GpuBuffer buildDome() {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int latitude = 0; latitude < LATITUDE_SEGMENTS; latitude++) {
                float v0 = latitude / (float) LATITUDE_SEGMENTS;
                float v1 = (latitude + 1) / (float) LATITUDE_SEGMENTS;
                for (int longitude = 0; longitude < LONGITUDE_SEGMENTS; longitude++) {
                    float u0 = longitude / (float) LONGITUDE_SEGMENTS;
                    float u1 = (longitude + 1) / (float) LONGITUDE_SEGMENTS;
                    addSphereVertex(builder, u0, v0, u0, v0);
                    addSphereVertex(builder, u1, v0, u1, v0);
                    addSphereVertex(builder, u1, v1, u1, v1);
                    addSphereVertex(builder, u0, v1, u0, v1);
                }
            }
            return upload("Agartha sky dome", builder);
        }
    }

    private static GpuBuffer buildShoreDome(float height, float rise) {
        int quads = SHORE_LONGITUDES * SHORE_LATITUDES;
        float[] east = new float[SHORE_LONGITUDES + 1], south = new float[SHORE_LONGITUDES + 1];
        for (int i = 0; i <= SHORE_LONGITUDES; i++) {
            east[i] = (float) Math.sin(i * TWO_PI / SHORE_LONGITUDES);
            south[i] = (float) Math.cos(i * TWO_PI / SHORE_LONGITUDES);
        }
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int latitude = 0; latitude < SHORE_LATITUDES; latitude++) {
                boolean below = latitude == SHORE_LATITUDES - 1;      // the last row only closes the sky underneath
                double from = ShoreShape.row(latitude, SHORE_LATITUDES - 1);
                double to = ShoreShape.row(Math.min(latitude + 1, SHORE_LATITUDES - 1), SHORE_LATITUDES - 1);
                float v0 = 0.5F - (float) (ShoreShape.painted(from) / Math.PI);
                float v1 = below ? 1.0F : 0.5F - (float) (ShoreShape.painted(to) / Math.PI);
                float e0 = (float) ShoreShape.drawn(from, height, rise);
                float e1 = below ? (float) (-Math.PI / 2.0) : (float) ShoreShape.drawn(to, height, rise);
                float y0 = (float) Math.sin(e0), r0 = (float) Math.cos(e0), y1 = (float) Math.sin(e1), r1 = (float) Math.cos(e1);
                for (int i = 0; i < SHORE_LONGITUDES; i++) {
                    float u0 = i / (float) SHORE_LONGITUDES, u1 = (i + 1) / (float) SHORE_LONGITUDES;
                    // At the zenith both upper corners are one point: give it the middle column.
                    float top0 = latitude == 0 ? (u0 + u1) / 2.0F : u0, top1 = latitude == 0 ? top0 : u1;
                    builder.addVertex(east[i] * r0, y0, south[i] * r0).setUv(top0, v0).setColor(-1);
                    builder.addVertex(east[i + 1] * r0, y0, south[i + 1] * r0).setUv(top1, v0).setColor(-1);
                    builder.addVertex(east[i + 1] * r1, y1, south[i + 1] * r1).setUv(u1, v1).setColor(-1);
                    builder.addVertex(east[i] * r1, y1, south[i] * r1).setUv(u0, v1).setColor(-1);
                }
            }
            return upload("Agartha shore dome", builder);
        }
    }

    /** The shore's foot and the bands of fog follow the rim of the land, which moves with the
     *  render distance and with the camera's height above the land. */
    private static void followRim(float rim, float height, float rise) {
        if (veilBuffer != null && Math.abs(rim - bandRim) < 1.0E-3F) return;
        if (veilBuffer != null) {
            shoreDomeBuffer.close();
            veilBuffer.close();
            rimBuffer.close();
        }
        shoreDomeBuffer = buildShoreDome(height, rise);
        veilBuffer = buildBand("Agartha fog veil", rim * 0.5F + VEIL_SOLID_TO, rim * 0.5F + VEIL_CLEAR_FROM, 0.0F);
        rimBuffer = buildBand("Agartha rim haze", rim + RIM_SOLID_TO, rim + RIM_CLEAR_FROM, RIM_FOOT);
        bandRim = rim;
    }

    /** @param foot angle over which the band fades out below {@code solidTo}; 0 keeps it solid all the way down */
    private static GpuBuffer buildBand(String name, float solidTo, float clearFrom, float foot) {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        int rows = LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int latitude = 0; latitude < rows; latitude++) {
                float v0 = bandRow(latitude, rows, solidTo - foot, clearFrom);
                float v1 = bandRow(latitude + 1, rows, solidTo - foot, clearFrom);
                for (int longitude = 0; longitude < LONGITUDE_SEGMENTS; longitude++) {
                    float u0 = longitude / (float) LONGITUDE_SEGMENTS;
                    float u1 = (longitude + 1) / (float) LONGITUDE_SEGMENTS;
                    addSphereVertex(builder, u0, v0, 0.5F, 0.5F, bandAlpha(v0, solidTo, clearFrom, foot));
                    addSphereVertex(builder, u1, v0, 0.5F, 0.5F, bandAlpha(v0, solidTo, clearFrom, foot));
                    addSphereVertex(builder, u1, v1, 0.5F, 0.5F, bandAlpha(v1, solidTo, clearFrom, foot));
                    addSphereVertex(builder, u0, v1, 0.5F, 0.5F, bandAlpha(v1, solidTo, clearFrom, foot));
                }
            }
            return upload(name, builder);
        }
    }

    /** Dome v of a band's mesh row: most rows go where the band fades, the last closes it below. */
    private static float bandRow(int row, int rows, float lowest, float clearFrom) {
        float top = 0.5F - clearFrom / (float) Math.PI, foot = 0.5F - lowest / (float) Math.PI;
        return row == rows ? 1.0F : top + (foot - top) * row / (rows - 1);
    }

    /** Band opacity at dome v (0 = zenith): elevation above eye level decides. */
    private static int bandAlpha(float v, float solidTo, float clearFrom, float foot) {
        float elevation = (0.5F - v) * (float) Math.PI;
        float t = Math.clamp((elevation - solidTo) / (clearFrom - solidTo), 0.0F, 1.0F);
        float below = foot <= 0.0F ? 0.0F : Math.clamp((solidTo - elevation) / foot, 0.0F, 1.0F);
        int alpha = Math.round(255.0F * (1.0F - t * t * (3.0F - 2.0F * t)) * (1.0F - below * below * (3.0F - 2.0F * below)));
        return alpha << 24 | 0xFFFFFF;
    }

    private static void addSphereVertex(BufferBuilder builder, float u, float v, float textureU, float textureV) {
        addSphereVertex(builder, u, v, textureU, textureV, -1);
    }

    private static void addSphereVertex(BufferBuilder builder, float u, float v, float textureU, float textureV, int color) {
        float longitude = u * TWO_PI;
        float latitude = v * (float) Math.PI;
        float sinLatitude = (float) Math.sin(latitude);
        builder.addVertex(
            (float) Math.sin(longitude) * sinLatitude,
            (float) Math.cos(latitude),
            (float) Math.cos(longitude) * sinLatitude
        ).setUv(textureU, textureV).setColor(color);
    }

    private static GpuBuffer buildSunQuad() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            addQuad(builder, 0.0F, 0.0F, 1.0F, 1.0F);
            return upload("Agartha sun quad", builder);
        }
    }

    private static GpuBuffer buildCoronaFrames() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(CORONA_FRAMES * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int frame = 0; frame < CORONA_FRAMES; frame++) {
                int column = frame % 8;
                int row = frame / 8;
                addQuad(builder, column / 8.0F, row / 4.0F, (column + 1) / 8.0F, (row + 1) / 4.0F);
            }
            return upload("Agartha corona frames", builder);
        }
    }

    private static void addQuad(BufferBuilder builder, float u0, float v0, float u1, float v1) {
        builder.addVertex(-0.5F, -0.5F, 0.0F).setUv(u0, v1).setColor(-1);
        builder.addVertex(-0.5F, 0.5F, 0.0F).setUv(u0, v0).setColor(-1);
        builder.addVertex(0.5F, 0.5F, 0.0F).setUv(u1, v0).setColor(-1);
        builder.addVertex(0.5F, -0.5F, 0.0F).setUv(u1, v1).setColor(-1);
    }

    private static GpuBuffer buildIslands() {
        float[] headings = {0.14F, 0.32F, 0.47F, 0.63F, 0.78F, 0.91F, 0.25F, 0.72F};
        float[] elevations = {0.19F, 0.33F, 0.24F, 0.40F, 0.16F, 0.29F, 0.37F, 0.21F};
        float[] widths = {70.0F, 52.0F, 66.0F, 58.0F, 74.0F, 60.0F, 54.0F, 68.0F};
        float[] heights = {34.0F, 29.0F, 38.0F, 30.0F, 32.0F, 35.0F, 28.0F, 33.0F};
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(ISLAND_COUNT * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int island = 0; island < ISLAND_COUNT; island++) {
                float heading = headings[island] * TWO_PI;
                float elevation = elevations[island] * (float) Math.PI;
                float cosElevation = (float) Math.cos(elevation);
                float sinElevation = (float) Math.sin(elevation);
                float directionX = (float) Math.sin(heading) * cosElevation;
                float directionY = sinElevation;
                float directionZ = (float) Math.cos(heading) * cosElevation;
                float rightX = (float) Math.cos(heading);
                float rightZ = -(float) Math.sin(heading);
                float upX = -(float) Math.sin(heading) * sinElevation;
                float upY = cosElevation;
                float upZ = -(float) Math.cos(heading) * sinElevation;
                float halfWidth = widths[island] / 2.0F;
                float halfHeight = heights[island] / 2.0F;
                float centerX = directionX * (SKY_RADIUS - 18.0F);
                float centerY = directionY * (SKY_RADIUS - 18.0F);
                float centerZ = directionZ * (SKY_RADIUS - 18.0F);
                float u0 = (island % 4) / 4.0F;
                float u1 = (island % 4 + 1) / 4.0F;
                float v0 = (island / 4) / 2.0F;
                float v1 = (island / 4 + 1) / 2.0F;
                addIslandVertex(builder, centerX - rightX * halfWidth - upX * halfHeight, centerY - upY * halfHeight, centerZ - rightZ * halfWidth - upZ * halfHeight, u0, v1);
                addIslandVertex(builder, centerX - rightX * halfWidth + upX * halfHeight, centerY + upY * halfHeight, centerZ - rightZ * halfWidth + upZ * halfHeight, u0, v0);
                addIslandVertex(builder, centerX + rightX * halfWidth + upX * halfHeight, centerY + upY * halfHeight, centerZ + rightZ * halfWidth + upZ * halfHeight, u1, v0);
                addIslandVertex(builder, centerX + rightX * halfWidth - upX * halfHeight, centerY - upY * halfHeight, centerZ + rightZ * halfWidth - upZ * halfHeight, u1, v1);
            }
            return upload("Agartha floating islands", builder);
        }
    }

    private static void addIslandVertex(BufferBuilder builder, float x, float y, float z, float u, float v) {
        builder.addVertex(x, y, z).setUv(u, v).setColor(-1);
    }

    private static GpuBuffer upload(String name, BufferBuilder builder) {
        try (MeshData mesh = builder.buildOrThrow()) {
            return RenderSystem.getDevice().createBuffer(() -> name, 32, mesh.vertexBuffer());
        }
    }

    /** The sky of a stage: never brighter than the biome's own, darker as the wardens fall. */
    static State staged(State biome, int stage) {
        State byStage = switch (Math.clamp(stage, 0, 3)) {
            case 0 -> State.WANING;
            case 1 -> State.DIMMED;
            default -> State.ECLIPSE;
        };
        if (darkness(biome) < 0) return biome;
        return darkness(byStage) > darkness(biome) ? byStage : biome;
    }

    private static int darkness(State state) {
        return switch (state) {
            case RADIANT -> 0;
            case WANING -> 1;
            case DIMMED -> 2;
            case ECLIPSE -> 3;
            default -> -1; // the endings' skies and the starry release are never replaced
        };
    }

    /** How much light the sky keeps at each stage; Black Noon is the Eclipse at its darkest. */
    static float stageLight(int stage) {
        return switch (Math.clamp(stage, 0, 3)) { case 0 -> 1F; case 1 -> .9F; case 2 -> .8F; default -> .62F; };
    }

    public enum State {
        RADIANT("far_shore", "corona_radiant", 2, 2.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, true),
        WANING("far_shore", "corona_waning", 2, 2.0F, 1.0F, 0.70F, 0.80F, 0.90F, 0.0F, 0.45F, true),
        ECLIPSE("far_shore", "corona_eclipse", 3, 2.0F, 1.0F, 0.32F, 0.55F, 0.58F, 0.25F, 0.15F, true),
        DIMMED("far_shore", "corona_dimmed", 4, 2.0F, 1.0F, 0.52F, 0.68F, 0.74F, 0.12F, 0.30F, true),
        WAKE("far_shore_bleached", "corona_blazing", 1, 3.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, true),
        RELEASE("far_shore_starry", null, 0, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, false);

        private final String shoreTexture;
        private final String coronaTexture;
        private final int coronaFrameTicks;
        private final float coronaScale;
        private final float coronaStrength;
        private final float red;
        private final float green;
        private final float blue;
        private final float starAlpha;
        private final float glowStrength;
        private final boolean sunVisible;

        State(
            String shoreTexture,
            String coronaTexture,
            int coronaFrameTicks,
            float coronaScale,
            float coronaStrength,
            float red,
            float green,
            float blue,
            float starAlpha,
            float glowStrength,
            boolean sunVisible
        ) {
            this.shoreTexture = shoreTexture;
            this.coronaTexture = coronaTexture;
            this.coronaFrameTicks = coronaFrameTicks;
            this.coronaScale = coronaScale;
            this.coronaStrength = coronaStrength;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.starAlpha = starAlpha;
            this.glowStrength = glowStrength;
            this.sunVisible = sunVisible;
        }
    }
}
