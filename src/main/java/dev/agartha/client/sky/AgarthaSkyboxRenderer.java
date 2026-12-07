package dev.agartha.client.sky;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.Agartha;
import dev.agartha.client.CrossingAnimation;
import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.client.compat.IrisSkyDepth;
import dev.agartha.client.compat.IrisSkyPipelines;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.world.AgarthaTimeline;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Agartha's sky: the far shore dome, star field, cloud rivers, floating islands and the
 * Black Sun with its corona, under a fog veil. One instance per sky {@link State}, registered
 * as the dimension's special effects (dimension_type "effects": "agartha:radiant", ...).
 *
 * <p>On 1.21.1 the sky's day cycle comes from {@link AgarthaTimeline}: the star field's angle
 * and brightness, the fog colour multiplier and the lightmap's warm dusk tint, which 26.1 read
 * from the day_dusk timeline. The sky light level itself is set by LevelSkyDarkenMixin.
 *
 * <p>Under an Iris shader pack the sky is drawn after the pack has composited the frame
 * (IrisSkyCompositeMixin), only where the scene's depth is still clear, because pack
 * deferred/composite programs may paint the whole sky without sampling what was drawn here.
 */
public final class AgarthaSkyboxRenderer extends DimensionSpecialEffects {
    private static final int LONGITUDE_SEGMENTS = 64;
    private static final int LATITUDE_SEGMENTS = 32;
    private static final int CORONA_FRAMES = 32;
    private static final int ISLAND_COUNT = 8;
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
    private static final Map<String, ResourceLocation> TEXTURE_IDS = new HashMap<>();

    /** position_tex_color without vanilla's 0.1 alpha cutoff (shaders/core/sky). */
    private static ShaderInstance skyShader;
    /** The same, drawn at the far plane against a depth test of EQUAL, with optional LOD
     *  depth masks (shaders/core/sky_after_shaders). */
    private static ShaderInstance afterShadersShader;
    private static AfterShadersSky pendingSky;

    private static VertexBuffer domeBuffer;
    /** The shore dome with vertex alpha fading out toward the zenith, and the cap drawn
     *  under it. The shore texture is a flat painted map: on a sphere its top rows converge
     *  to one point and swirl, and they are painted as a brown band. The cap instead maps a
     *  plain patch of mid-latitude terrain flat across the zenith, at the shore's own scale,
     *  so the sky overhead (and around the Black Sun) shows land rather than a brown smudge. */
    private static VertexBuffer shoreDomeBuffer;
    private static VertexBuffer shoreCapBuffer;
    /** The fog veil: opaque below the horizon and up to {@link #VEIL_SOLID_TO} above eye
     *  level, fading out by {@link #VEIL_CLEAR_FROM}, so fog hides the low sky and the far
     *  shore's horizon while the sky overhead stays clear. */
    private static VertexBuffer veilBuffer;
    private static final float VEIL_SOLID_TO = (float) Math.toRadians(6.0), VEIL_CLEAR_FROM = (float) Math.toRadians(24.0);
    private static VertexBuffer sunQuadBuffer;
    private static VertexBuffer[] coronaFrameBuffers;
    private static VertexBuffer islandBuffer;

    private final State state;
    private final Matrix4f transform = new Matrix4f();
    private final Quaternionf sunRotation = new Quaternionf()
        .rotationZ((float) Math.toRadians(-SUN_TILT_DEGREES))
        .rotateX(-(float) Math.PI / 2.0F);
    private final Vector3f sunDirection = sunRotation.transform(new Vector3f(0.0F, 0.0F, 1.0F));
    private float cycleRed = 1, cycleGreen = 1, cycleBlue = 1;
    /** This frame's downward shift of the shore dome (blocks at sky scale). */
    private float shoreDrop;

    public AgarthaSkyboxRenderer(State state) {
        // No vanilla clouds (26.1: cloud_color fully clear); the overworld sky stands in when
        // the custom sky is switched off.
        super(Float.NaN, true, SkyType.NORMAL, false, false);
        this.state = state;
    }

    public static void registerEffects(RegisterDimensionSpecialEffectsEvent event) {
        for (State state : State.values()) {
            String name = state.name().toLowerCase(java.util.Locale.ROOT);
            event.register(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name), new AgarthaSkyboxRenderer(state));
        }
    }

    /** A shader that fails to load leaves its field null: the vanilla sky stands in. */
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sky"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> skyShader = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sky_after_shaders"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> afterShadersShader = shader);
        } catch (IOException e) {
            Agartha.LOGGER.error("Could not load Agartha's sky shaders; the vanilla sky stands in", e);
        }
    }

    // ------------------------------------------------------------------ dimension effects

    /** The dimension's fog colour times the timeline's fog_color track (white by day, dusky
     *  violet at dusk, near black at night), as 26.1's visual/fog_color did. */
    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return fogColor;
        float[] tint = AgarthaTimeline.fogColor(level.getDayTime());
        return fogColor.multiply(tint[0], tint[1], tint[2]);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    /** The timeline's warm sky light (visual/sky_light_color) on the sky-lit part of the
     *  lightmap; block light keeps its colour. */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker,
                                     float skyLight, int pixelX, int pixelY, Vector3f colors) {
        float[] tint = AgarthaTimeline.skyLightColor(level.getDayTime());
        float sky = pixelY / 15.0F;
        float block = pixelX / 15.0F;
        float share = sky <= 0.0F ? 0.0F : sky / (sky + block);
        colors.mul(1.0F + (tint[0] - 1.0F) * share, 1.0F + (tint[1] - 1.0F) * share, 1.0F + (tint[2] - 1.0F) * share);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        if (!AgarthaConfig.customSkybox() || skyShader == null) {
            return false;
        }
        setupFog.run();
        Frame frame = new Frame(camera.getPosition(), camera.getBlockPosition(), new Matrix4f(modelViewMatrix),
            new Matrix4f(projectionMatrix), level.getGameTime(), level.getDayTime());
        if (IrisSkyPipelines.shaderPackInUse()) {
            if (camera.getFluidInCamera() == FogType.NONE) {
                queueAfterShaders((shader, depth) -> drawSky(frame, shader, depth));
            }
        } else {
            drawSky(frame, skyShader, null);
        }
        return true;
    }

    // ------------------------------------------------------------------ after shaders

    public static void clearPendingSky() {
        pendingSky = null;
    }

    public static void renderAfterShaders(Object irisPipeline) {
        AfterShadersSky pending = pendingSky;
        clearPendingSky();
        if (pending == null || afterShadersShader == null) {
            return;
        }
        IrisSkyDepth depth = IrisSkyDepth.open(irisPipeline);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        afterShadersShader.safeGetUniform("UseLods").set(depth.hasLods() ? 1 : 0);
        depth.bind(afterShadersShader);
        RenderSystem.depthFunc(GL11.GL_EQUAL);
        try {
            pending.draw(afterShadersShader, depth);
        } finally {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
    }

    /**
     * Queues a sky to be drawn over the shader pack's finished frame, on the pixels where no
     * terrain was drawn: packs build their own sky in composite passes and would replace ours.
     */
    static void queueAfterShaders(AfterShadersSky draw) {
        if (afterShadersShader != null) pendingSky = draw;
    }

    @FunctionalInterface
    interface AfterShadersSky {
        void draw(ShaderInstance shader, IrisSkyDepth depth);
    }

    /** What one frame's sky needs, captured when the level asks for it. */
    private record Frame(Vec3 cameraPos, BlockPos cameraBlock, Matrix4f modelView, Matrix4f projection,
                         long gameTime, long dayTime) {
    }

    // ------------------------------------------------------------------ drawing

    private enum Blend { SKY, CLOUDS, ADDITIVE }

    private void drawSky(Frame frame, ShaderInstance shader, IrisSkyDepth depth) {
        Minecraft minecraft = Minecraft.getInstance();
        Matrix4fc modelViewMatrix = frame.modelView;
        long timeOfDay = Math.floorMod(frame.dayTime, 24_000L);
        float vanillaDarkness = Math.clamp(minecraft.level.getSkyDarken() / 11.0F, 0.0F, 1.0F);
        float lightLevel = Math.max(0.30F, 1.0F - vanillaDarkness);
        float nightProgress = nightProgress(timeOfDay);
        float warmth = nightProgress;
        cycleRed = lightLevel + 0.04F * warmth;
        cycleGreen = lightLevel - 0.02F * warmth;
        cycleBlue = lightLevel - 0.08F * warmth;
        float starAngle = AgarthaTimeline.starAngle(frame.dayTime);
        float starBrightness = AgarthaTimeline.starBrightness(frame.dayTime);
        float starAlpha = Math.max(state.starAlpha, Math.max(nightProgress, starBrightness));
        float clampedStarAlpha = Math.clamp(Math.max(state.starAlpha, nightProgress), 0.0F, 1.0F);
        float starryShoreAlpha = clampedStarAlpha * clampedStarAlpha * (3.0F - 2.0F * clampedStarAlpha);
        ensureBuffers();
        shoreDrop = shoreDrop(minecraft, frame.cameraPos);

        AgarthaBiomeVisuals visuals = AgarthaBiomeVisuals.forPosition(minecraft.level, frame.cameraBlock);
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
        // Hazy biomes' fog veils the low sky as it does terrain: a fog-coloured band from below
        // the horizon to a little above eye level.
        float occlusion = SkyFogOcclusion.amount(visuals, mawInterior);
        boolean lowDetail = minecraft.options.graphicsMode().get() == GraphicsStatus.FAST;

        beginSky();
        try {
            if (lowDetail) {
                drawShore(shader, frame, state.shoreTexture + "_low", SKY_RADIUS, shoreRed, shoreGreen, shoreBlue, 1.0F, true);
                if (!state.shoreTexture.equals("far_shore_starry") && starryShoreAlpha > 0.0F) {
                    drawShore(shader, frame, "far_shore_starry_low", SKY_RADIUS - 1.0F,
                        shoreRed, shoreGreen, shoreBlue, starryShoreAlpha, false);
                }
                if (!mawInterior) {
                    domeTransform(modelViewMatrix, SKY_RADIUS - 3.0F, 0.0F);
                    draw(shader, frame, Blend.CLOUDS, "cloud_river_1", domeBuffer, fogRed, fogGreen, fogBlue, 0.68F, true);
                }
                if (state.sunVisible) {
                    sunTransform(modelViewMatrix, SUN_DISTANCE, SUN_DISC_WIDTH * 1.55F);
                    draw(shader, frame, Blend.SKY, "fallback_sun", sunQuadBuffer, 1.0F, 1.0F, 1.0F, 1.0F, true);
                }
                drawHaze(shader, frame, mawInterior, fogColorRed, fogColorGreen, fogColorBlue, atmosphereOpacity, occlusion);
                return;
            }

            drawShore(shader, frame, state.shoreTexture, SKY_RADIUS, shoreRed, shoreGreen, shoreBlue, 1.0F, true);
            if (!state.shoreTexture.equals("far_shore_starry") && starryShoreAlpha > 0.0F) {
                drawShore(shader, frame, "far_shore_starry", SKY_RADIUS - 1.0F,
                    shoreRed, shoreGreen, shoreBlue, starryShoreAlpha, false);
            }
            if (starAlpha > 0.0F) {
                domeTransform(modelViewMatrix, SKY_RADIUS - 1.0F, starAngle);
                draw(shader, frame, Blend.SKY, "stars", domeBuffer, state.red, state.green, state.blue, starAlpha, true);
            }
            if (!mawInterior) {
                float[] alphas = {0.68F, 0.48F, 0.36F};
                for (int layer = 0; layer < 3; layer++) {
                    domeTransform(modelViewMatrix, SKY_RADIUS - 3.0F - 2.0F * layer, 0.0F);
                    draw(shader, frame, Blend.CLOUDS, "cloud_river_" + (layer + 1), domeBuffer,
                        fogRed, fogGreen, fogBlue, alphas[layer], true);
                }
            }

            transform.set(modelViewMatrix);
            draw(shader, frame, Blend.SKY, "floating_islands", islandBuffer, 1.0F, 1.0F, 1.0F, 0.88F, true);
            if (state.sunVisible) {
                sunTransform(modelViewMatrix, SUN_DISTANCE, SUN_DISC_WIDTH);
                draw(shader, frame, Blend.SKY, "black_sun_disc", sunQuadBuffer, state.red, state.green, state.blue, 1.0F, true);
                if (state.coronaTexture != null) {
                    int coronaFrame = state.coronaFrameTicks > 0
                        ? (int) (frame.gameTime / state.coronaFrameTicks) % CORONA_FRAMES : 0;
                    sunTransform(modelViewMatrix, SUN_DISTANCE - 1.0F, SUN_DISC_WIDTH * state.coronaScale);
                    draw(shader, frame, Blend.ADDITIVE, state.coronaTexture, coronaFrameBuffers[coronaFrame],
                        state.red, state.green, state.blue, state.coronaStrength, true);
                    if (state.glowStrength > 0.0F) {
                        sunTransform(modelViewMatrix, SUN_DISTANCE - 2.0F, SUN_DISC_WIDTH * 4.0F);
                        draw(shader, frame, Blend.ADDITIVE, "sun_glow", sunQuadBuffer,
                            state.red, state.green, state.blue, state.glowStrength, true);
                    }
                }
            }
            drawHaze(shader, frame, mawInterior, fogColorRed, fogColorGreen, fogColorBlue, atmosphereOpacity, occlusion);
        } finally {
            endSky();
        }
    }

    /** The horizon haze over everything, then the fog veil. */
    private void drawHaze(ShaderInstance shader, Frame frame, boolean mawInterior, float red, float green, float blue,
                          float atmosphereOpacity, float occlusion) {
        if (!mawInterior) {
            shoreTransform(frame.modelView, SKY_RADIUS - 0.5F, 0.0F);
            draw(shader, frame, Blend.CLOUDS, "sky_fog", domeBuffer, red, green, blue, atmosphereOpacity, true);
        }
        if (occlusion > 0.004F) {
            // The fog veil: this frame's fog colour as is (it already follows the day cycle).
            transform.set(frame.modelView).scale(SKY_RADIUS - 9.0F);
            draw(shader, frame, Blend.CLOUDS, "sky_occlusion", veilBuffer,
                SkyFogOcclusion.red(), SkyFogOcclusion.green(), SkyFogOcclusion.blue(), occlusion, false);
        }
    }

    /** Solid top-colour cap, then the shore fading in away from the zenith. {@code opaque}
     *  is false for overlays (starry shore). */
    private void drawShore(ShaderInstance shader, Frame frame, String texture, float radius,
                           float red, float green, float blue, float alpha, boolean opaque) {
        shoreTransform(frame.modelView, radius, 0.0F);
        draw(shader, frame, opaque ? Blend.SKY : Blend.CLOUDS, texture, shoreCapBuffer, red, green, blue, alpha, true);
        draw(shader, frame, Blend.CLOUDS, texture, shoreDomeBuffer, red, green, blue, alpha, true);
    }

    private static void beginSky() {
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
    }

    private static void endSky() {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        VertexBuffer.unbind();
    }

    /** Draws {@code buffer} with this renderer's {@link #transform}; {@code cycled} colours
     *  follow the day cycle's light. */
    private void draw(ShaderInstance shader, Frame frame, Blend blend, String texture, VertexBuffer buffer,
                      float red, float green, float blue, float alpha, boolean cycled) {
        switch (blend) {
            case ADDITIVE -> RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            default -> RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        }
        if (cycled) {
            RenderSystem.setShaderColor(red * cycleRed, green * cycleGreen, blue * cycleBlue, alpha);
        } else {
            RenderSystem.setShaderColor(red, green, blue, alpha);
        }
        RenderSystem.setShaderTexture(0, textureId(texture));
        buffer.bind();
        buffer.drawWithShader(transform, frame.projection, shader);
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

    private void domeTransform(Matrix4fc modelViewMatrix, float radius, float rotation) {
        transform.set(modelViewMatrix).rotateY(rotation).scale(radius);
    }

    /** A dome transform for the far shore and its horizon haze, shifted down by this
     *  frame's {@link #shoreDrop} so the painted horizon sits where real terrain ends. */
    private void shoreTransform(Matrix4fc modelViewMatrix, float radius, float rotation) {
        // Only directions matter for the sky, so shrink the lowered sphere to keep its far
        // side within the original radius (inside the far clip plane); the dip is unchanged.
        float drop = shoreDrop / SKY_RADIUS;
        float scaled = radius / (1.0F + drop);
        transform.set(modelViewMatrix).translate(0.0F, -scaled * drop, 0.0F)
            .rotateY(rotation).scale(scaled);
    }

    /** How far to lower the shore dome. Seen from altitude, rendered terrain ends below eye
     *  level, at about atan(height above sea level / render distance). A camera-centred
     *  dome keeps its painted horizon at eye level, so from high up the far shore floated
     *  above the real terrain's edge. Lowering the dome by R*tan(dip) puts its horizon
     *  ring at that same dip angle; a small base dip keeps the seam hidden on the ground. */
    private static float shoreDrop(Minecraft minecraft, Vec3 camera) {
        double altitude = Math.max(0.0, camera.y - minecraft.level.getSeaLevel());
        double horizon = Math.max(64.0, minecraft.options.getEffectiveRenderDistance() * 16.0);
        double dip = SHORE_BASE_DIP + Math.atan(altitude / horizon);
        return (float) Math.min(SKY_RADIUS * Math.tan(dip), SKY_RADIUS * SHORE_MAX_DROP);
    }

    private void sunTransform(Matrix4fc modelViewMatrix, float distance, float width) {
        transform.set(modelViewMatrix)
            .translate(sunDirection.x * distance, sunDirection.y * distance, sunDirection.z * distance)
            .rotate(sunRotation)
            .scale(width, width, 1.0F);
    }

    private static ResourceLocation textureId(String name) {
        return TEXTURE_IDS.computeIfAbsent(
            name,
            textureName -> ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/environment/" + textureName + ".png")
        );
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
        coronaFrameBuffers = buildCoronaFrames();
        islandBuffer = buildIslands();
    }

    private static VertexBuffer buildDome() {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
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
            return upload(builder);
        }
    }

    /** Polar angle (as dome v, 0 = zenith) where the shore starts fading in, and where it is opaque. */
    private static final float SHORE_FADE_START = 14.0F / 180.0F, SHORE_FADE_END = 34.0F / 180.0F;

    private static VertexBuffer buildShoreDome(boolean cap) {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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
            return upload(builder);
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

    private static VertexBuffer buildVeil() {
        int quads = LONGITUDE_SEGMENTS * LATITUDE_SEGMENTS;
        int rows = LATITUDE_SEGMENTS;
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(quads * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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
            return upload(builder);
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

    private static VertexBuffer buildSunQuad() {
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            addQuad(builder, 0.0F, 0.0F, 1.0F, 1.0F);
            return upload(builder);
        }
    }

    /** One quad per frame of the 8 x 4 corona sheet: 1.21.1 vertex buffers draw whole. */
    private static VertexBuffer[] buildCoronaFrames() {
        VertexBuffer[] frames = new VertexBuffer[CORONA_FRAMES];
        for (int frame = 0; frame < CORONA_FRAMES; frame++) {
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                int column = frame % 8;
                int row = frame / 8;
                addQuad(builder, column / 8.0F, row / 4.0F, (column + 1) / 8.0F, (row + 1) / 4.0F);
                frames[frame] = upload(builder);
            }
        }
        return frames;
    }

    private static void addQuad(BufferBuilder builder, float u0, float v0, float u1, float v1) {
        builder.addVertex(-0.5F, -0.5F, 0.0F).setUv(u0, v1).setColor(-1);
        builder.addVertex(-0.5F, 0.5F, 0.0F).setUv(u0, v0).setColor(-1);
        builder.addVertex(0.5F, 0.5F, 0.0F).setUv(u1, v0).setColor(-1);
        builder.addVertex(0.5F, -0.5F, 0.0F).setUv(u1, v1).setColor(-1);
    }

    private static VertexBuffer buildIslands() {
        float[] headings = {0.14F, 0.32F, 0.47F, 0.63F, 0.78F, 0.91F, 0.25F, 0.72F};
        float[] elevations = {0.19F, 0.33F, 0.24F, 0.40F, 0.16F, 0.29F, 0.37F, 0.21F};
        float[] widths = {70.0F, 52.0F, 66.0F, 58.0F, 74.0F, 60.0F, 54.0F, 68.0F};
        float[] heights = {34.0F, 29.0F, 38.0F, 30.0F, 32.0F, 35.0F, 28.0F, 33.0F};
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(ISLAND_COUNT * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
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
            return upload(builder);
        }
    }

    private static void addIslandVertex(BufferBuilder builder, float x, float y, float z, float u, float v) {
        builder.addVertex(x, y, z).setUv(u, v).setColor(-1);
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(builder.buildOrThrow());
        VertexBuffer.unbind();
        return buffer;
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
