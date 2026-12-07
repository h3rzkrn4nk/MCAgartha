package dev.agartha.client.sky;

import com.mojang.blaze3d.pipeline.BindGroupLayout;
import java.util.Optional;
import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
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
import dev.agartha.config.AgarthaConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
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
    private static final float SUN_DISTANCE = 480.0F;
    private static final float SUN_DISC_WIDTH = 154.0F;
    /** Fixed eastward tilt from overhead. Match SUN_TILT_DEGREES in seam_panoramas.py. */
    public static final float SUN_TILT_DEGREES = 18.0F;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    /** Minimum angle (radians) of the far shore's painted horizon below eye level, so the
     *  seam stays behind near terrain even on the ground. */
    private static final float SHORE_BASE_DIP = (float) Math.toRadians(1.5);
    /** Largest downward shift of the shore dome, as a fraction of its radius. */
    private static final float SHORE_MAX_DROP = 0.7F;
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
    /** The shore dome with vertex alpha fading out toward the zenith, and the cap drawn
     *  under it. The shore texture is a flat painted map: on a sphere its top rows converge
     *  to one point and swirl, and they are painted as a brown band. The cap instead maps a
     *  plain patch of mid-latitude terrain flat across the zenith, at the shore's own scale,
     *  so the sky overhead (and around the Black Sun) shows land rather than a brown smudge. */
    private static GpuBuffer shoreDomeBuffer;
    private static GpuBuffer shoreCapBuffer;
    /** The fog veil: opaque below the horizon and up to {@link #VEIL_SOLID_TO} above eye
     *  level, fading out by {@link #VEIL_CLEAR_FROM}, so fog hides the low sky and the far
     *  shore's horizon while the sky overhead stays clear. */
    private static GpuBuffer veilBuffer;
    private static final float VEIL_SOLID_TO = (float) Math.toRadians(6.0), VEIL_CLEAR_FROM = (float) Math.toRadians(24.0);
    private static GpuBuffer sunQuadBuffer;
    private static GpuBuffer coronaFramesBuffer;
    private static GpuBuffer islandBuffer;
    private static GpuBuffer quadIndexBuffer;
    private static IndexType quadIndexType;

    private final State state;
    private final Matrix4f transform = new Matrix4f();
    private final Vector4f color = new Vector4f();
    private final Quaternionf sunRotation = new Quaternionf()
        .rotationZ((float) Math.toRadians(-SUN_TILT_DEGREES))
        .rotateX(-(float) Math.PI / 2.0F);
    private final Vector3f sunDirection = sunRotation.transform(new Vector3f(0.0F, 0.0F, 1.0F));
    private float cycleRed = 1, cycleGreen = 1, cycleBlue = 1;
    /** This frame's downward shift of the shore dome (blocks at sky scale). */
    private float shoreDrop;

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
            // Globals already comes with the End sky pipeline's own bind groups.
            builder.withFragmentShader(shader)
                .withBindGroupLayout(BindGroupLayout.builder()
                    .withSampler("DhDepth")
                    .withSampler("VoxyOpaqueDepth")
                    .withSampler("VoxyTranslucentDepth")
                    .build());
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
        if (IrisSkyPipelines.shaderPackInUse()) {
            if (camera.fogType == FogType.NONE) {
                long gameTime = levelRenderState.gameTime;
                float starAngle = skyRenderState.starAngle, starBrightness = skyRenderState.starBrightness;
                Matrix4f modelView = new Matrix4f(modelViewMatrix);
                queueAfterShaders((pipelines, depth) ->
                    drawSky(camera, modelView, gameTime, starAngle, starBrightness, pipelines, depth));
            }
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
        float warmth = nightProgress;
        cycleRed = lightLevel + 0.04F * warmth;
        cycleGreen = lightLevel - 0.02F * warmth;
        cycleBlue = lightLevel - 0.08F * warmth;
        float starAlpha = Math.max(state.starAlpha, Math.max(nightProgress, starBrightness));
        float clampedStarAlpha = Math.clamp(Math.max(state.starAlpha, nightProgress), 0.0F, 1.0F);
        float starryShoreAlpha = clampedStarAlpha * clampedStarAlpha * (3.0F - 2.0F * clampedStarAlpha);
        ensureBuffers();
        ensureIndexBuffer();
        shoreDrop = shoreDrop(minecraft, camera);

        AgarthaBiomeVisuals visuals = AgarthaBiomeVisuals.forPosition(
            minecraft.level,
            camera.blockPos
        );
        boolean mawInterior = CrossingAnimation.isInMawInterior();
        float atmosphere = mawInterior
            ? 0.0F
            : Math.clamp((1.0F - visuals.fogFar()) * 0.20F, 0.04F, 0.16F);
        float atmosphereOpacity = mawInterior
            ? 0.0F
            : Math.clamp((1.0F - visuals.fogFar()) * 0.55F, 0.02F, 0.38F);
        float shoreRed = fogTint(state.red, visuals.fog(), 16, atmosphere);
        float shoreGreen = fogTint(state.green, visuals.fog(), 8, atmosphere);
        float shoreBlue = fogTint(state.blue, visuals.fog(), 0, atmosphere);
        float fogColorRed = ((visuals.fog() >> 16) & 0xFF) / 255.0F;
        float fogColorGreen = ((visuals.fog() >> 8) & 0xFF) / 255.0F;
        float fogColorBlue = (visuals.fog() & 0xFF) / 255.0F;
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
        // the horizon to a little above eye level.
        float occlusion = SkyFogOcclusion.amount(visuals, mawInterior);
        AbstractTexture occlusionTexture = occlusion > 0.004F ? texture("sky_occlusion") : null;
        GpuBufferSlice occlusionTransform = occlusionTexture != null
            ? fogVeilTransform(modelViewMatrix, SKY_RADIUS - 9.0F, occlusion)
            : null;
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
            var target = minecraft.gameRenderer.mainRenderTarget();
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
                    draw(pass, atmosphereTexture, domeBuffer, 0, DOME_INDEX_COUNT, atmosphereTransform);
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

        var target = minecraft.gameRenderer.mainRenderTarget();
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
                draw(pass, atmosphereTexture, domeBuffer, 0, DOME_INDEX_COUNT, atmosphereTransform);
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

    /** Shader sun angle in Iris degrees (90 noon, 180 sunset, 270 midnight, 0/360 sunrise).
     *  It follows the world's own sky light (the timeline dims it over ticks 10000-19000
     *  and restores it by 24000), so shader lighting matches block light levels: the sun
     *  sets while the light falls and rises while it returns. Always increasing. */
    public static float shaderSunAngle(long timeOfDay, float skyLight) {
        float night = 1.0F - Math.clamp(skyLight, 0.0F, 1.0F);
        return timeOfDay >= 19_000L ? (450.0F - 180.0F * night) % 360.0F : 90.0F + 180.0F * night;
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

    /** A dome transform for the far shore and its horizon haze, shifted down by this
     *  frame's {@link #shoreDrop} so the painted horizon sits where real terrain ends. */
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
        float drop = shoreDrop / SKY_RADIUS;
        float scaled = radius / (1.0F + drop);
        transform.set(modelViewMatrix).translate(0.0F, -scaled * drop, 0.0F)
            .rotateY(rotation).scale(scaled);
        return writeTransform(red, green, blue, alpha);
    }

    /** How far to lower the shore dome. Seen from altitude, rendered terrain ends below eye
     *  level, at about atan(height above sea level / render distance). A camera-centred
     *  dome keeps its painted horizon at eye level, so from high up the far shore floated
     *  above the real terrain's edge. Lowering the dome by R*tan(dip) puts its horizon
     *  ring at that same dip angle; a small base dip keeps the seam hidden on the ground. */
    private static float shoreDrop(Minecraft minecraft, CameraRenderState camera) {
        double altitude = Math.max(0.0, camera.pos.y - minecraft.level.getSeaLevel());
        double horizon = Math.max(64.0, minecraft.options.getEffectiveRenderDistance() * 16.0);
        double dip = SHORE_BASE_DIP + Math.atan(altitude / horizon);
        return (float) Math.min(SKY_RADIUS * Math.tan(dip), SKY_RADIUS * SHORE_MAX_DROP);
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
        pass.setVertexBuffer(0, islandBuffer.slice());
        pass.setIndexBuffer(quadIndexBuffer, quadIndexType);
        for (int island = 0; island < ISLAND_COUNT; island++) {
            pass.drawIndexed(6, 1, 0, island * 4, 0);
        }
    }

    /** Solid top-colour cap, then the shore fading in away from the zenith. Leaves the
     *  translucent pipeline bound. {@code opaque} is false for overlays (starry shore). */
    private void drawShore(RenderPass pass, SkyPipelines pipelines, AbstractTexture texture, GpuBufferSlice transform, boolean opaque) {
        pass.setPipeline(opaque ? pipelines.sky : pipelines.clouds);
        RenderSystem.bindDefaultUniforms(pass);
        draw(pass, texture, shoreCapBuffer, 0, DOME_INDEX_COUNT, transform);
        pass.setPipeline(pipelines.clouds);
        RenderSystem.bindDefaultUniforms(pass);
        draw(pass, texture, shoreDomeBuffer, 0, DOME_INDEX_COUNT, transform);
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
        pass.setVertexBuffer(0, vertexBuffer.slice());
        pass.setIndexBuffer(quadIndexBuffer, quadIndexType);
        pass.drawIndexed(indexCount, 1, 0, baseVertex, 0);
    }

    private static RenderPass createRenderPass(RenderTarget target, String name) {
        return RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(
                () -> name,
                target.getColorTextureView(),
                Optional.empty(),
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
        var quadIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        quadIndexBuffer = quadIndices.getBuffer(DOME_INDEX_COUNT);
        quadIndexType = quadIndices.type();
    }

    private static void ensureBuffers() {
        if (domeBuffer != null) {
            return;
        }

        domeBuffer = buildDome();
        shoreDomeBuffer = buildShoreDome(false);
        shoreCapBuffer = buildShoreDome(true);
        veilBuffer = buildVeil();
        sunQuadBuffer = buildSunQuad();
        coronaFramesBuffer = buildCoronaFrames();
        islandBuffer = buildIslands();
    }

    private static GpuBuffer buildDome() {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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

    /** Polar angle (as dome v, 0 = zenith) where the shore starts fading in, and where it is opaque. */
    private static final float SHORE_FADE_START = 14.0F / 180.0F, SHORE_FADE_END = 34.0F / 180.0F;

    private static GpuBuffer buildShoreDome(boolean cap) {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int latitude = 0; latitude < LATITUDE_SEGMENTS; latitude++) {
                float v0 = latitude / (float) LATITUDE_SEGMENTS;
                float v1 = (latitude + 1) / (float) LATITUDE_SEGMENTS;
                for (int longitude = 0; longitude < LONGITUDE_SEGMENTS; longitude++) {
                    float u0 = longitude / (float) LONGITUDE_SEGMENTS;
                    float u1 = (longitude + 1) / (float) LONGITUDE_SEGMENTS;
                    if (cap) {
                        addCapVertex(builder, u0, v0);
                        addCapVertex(builder, u1, v0);
                        addCapVertex(builder, u1, v1);
                        addCapVertex(builder, u0, v1);
                    } else {
                        addSphereVertex(builder, u0, v0, u0, v0, shoreFade(v0));
                        addSphereVertex(builder, u1, v0, u1, v0, shoreFade(v0));
                        addSphereVertex(builder, u1, v1, u1, v1, shoreFade(v1));
                        addSphereVertex(builder, u0, v1, u0, v1, shoreFade(v1));
                    }
                }
            }
            return upload(cap ? "Agartha shore cap" : "Agartha shore dome", builder);
        }
    }

    /** Centre (texture u, v) of the terrain patch the zenith cap shows: plain land in the
     *  lower half of the map, clear of the v = 0.5 seam and of landmarks (glades, ice, volcanoes). */
    private static final float CAP_U = 0.22F, CAP_V = 0.69F;
    /** Beyond this planar radius (sin of the polar angle, about 44 degrees) the opaque shore
     *  hides the cap; clamping keeps its samples inside the patch. */
    private static final float CAP_MAX_RADIUS = 0.7F;

    /** A cap vertex whose texture coordinates project the dome straight down onto the patch:
     *  one radian of arc near the zenith covers 1/(2 pi) of the map's width and 1/pi of its
     *  height, as at the equator, so the patch has the shore's scale. */
    private static void addCapVertex(BufferBuilder builder, float u, float v) {
        float longitude = u * TWO_PI;
        float radius = Math.min((float) Math.sin(v * (float) Math.PI), CAP_MAX_RADIUS);
        float x = (float) Math.sin(longitude) * radius, z = (float) Math.cos(longitude) * radius;
        addSphereVertex(builder, u, v, CAP_U + x / TWO_PI, CAP_V + z / (float) Math.PI, -1);
    }

    private static GpuBuffer buildVeil() {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        int rows = LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int latitude = 0; latitude < rows; latitude++) {
                float v0 = latitude / (float) rows;
                float v1 = (latitude + 1) / (float) rows;
                for (int longitude = 0; longitude < LONGITUDE_SEGMENTS; longitude++) {
                    float u0 = longitude / (float) LONGITUDE_SEGMENTS;
                    float u1 = (longitude + 1) / (float) LONGITUDE_SEGMENTS;
                    addSphereVertex(builder, u0, v0, 0.5F, 0.5F, veilAlpha(v0));
                    addSphereVertex(builder, u1, v0, 0.5F, 0.5F, veilAlpha(v0));
                    addSphereVertex(builder, u1, v1, 0.5F, 0.5F, veilAlpha(v1));
                    addSphereVertex(builder, u0, v1, 0.5F, 0.5F, veilAlpha(v1));
                }
            }
            return upload("Agartha fog veil", builder);
        }
    }

    /** Veil opacity at dome v (0 = zenith): elevation above eye level decides. */
    private static int veilAlpha(float v) {
        float elevation = (0.5F - v) * (float) Math.PI;
        float t = Math.clamp((elevation - VEIL_SOLID_TO) / (VEIL_CLEAR_FROM - VEIL_SOLID_TO), 0.0F, 1.0F);
        int alpha = Math.round(255.0F * (1.0F - t * t * (3.0F - 2.0F * t)));
        return alpha << 24 | 0xFFFFFF;
    }

    private static int shoreFade(float v) {
        float t = Math.clamp((v - SHORE_FADE_START) / (SHORE_FADE_END - SHORE_FADE_START), 0.0F, 1.0F);
        int alpha = Math.round(255.0F * t * t * (3.0F - 2.0F * t));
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
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            addQuad(builder, 0.0F, 0.0F, 1.0F, 1.0F);
            return upload("Agartha sun quad", builder);
        }
    }

    private static GpuBuffer buildCoronaFrames() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(CORONA_FRAMES * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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

    public enum State {
        RADIANT("far_shore", "corona_radiant", 2, 2.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, true),
        WANING("far_shore", "corona_waning", 2, 2.0F, 1.0F, 0.70F, 0.80F, 0.90F, 0.0F, 0.45F, true),
        ECLIPSE("far_shore", "corona_eclipse", 3, 2.0F, 1.0F, 0.32F, 0.55F, 0.58F, 0.25F, 0.15F, true),
        DIMMED("far_shore", "corona_dimmed", 4, 2.0F, 1.0F, 0.42F, 0.42F, 0.56F, 0.90F, 0.25F, true),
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
