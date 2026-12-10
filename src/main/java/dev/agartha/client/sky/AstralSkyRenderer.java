package dev.agartha.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.Agartha;
import dev.agartha.client.compat.IrisSkyPipelines;
import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Astral realm's sky (dimension_type "effects": "agartha:astral"). Without a shader pack it
 * is vanilla's End sky, or no sky at all in the Guardian fight, whose cleared background is its
 * black fog. Shader packs draw their own End sky for the realm (a purple nebula, end flashes),
 * so with a pack the same End sky, or the Guardian fight's black void, is drawn over the pack's
 * finished frame, the way the Agartha skybox is.
 */
public final class AstralSkyRenderer extends DimensionSpecialEffects {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "astral");
    private static final ResourceLocation END_SKY = ResourceLocation.withDefaultNamespace("textures/environment/end_sky.png");
    /** Vanilla's End sky tint. */
    static final int END_SKY_COLOR = 0xFF282828;
    private static final float BOX = 100.0F;
    private static VertexBuffer boxBuffer;

    public AstralSkyRenderer() {
        // Vanilla's End effects: no clouds, End sky, constant ambient light.
        super(Float.NaN, false, SkyType.END, true, false);
    }

    public static void registerEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ID, new AstralSkyRenderer());
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor.scale(0.15F);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    /**
     * The Guardian fight's near darkness: sky light at 12%, block light at 80% and the ambient
     * glow at 15%, so fire and the Guardian's glowing core stay the main lights (26.1 dimmed
     * the lightmap's skyFactor, blockFactor and ambient colour the same way). The brightness
     * option is ignored there too (GuardianDarkLightmapMixin).
     */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker,
                                     float skyLight, int pixelX, int pixelY, Vector3f colors) {
        boolean lesson = DreamClient.darkLessonWorld();
        if (!lesson && !DreamClient.darkGuardianWorld()) return;
        float block = LightTexture.getBrightness(level.dimensionType(), pixelX) * blockLightRedFlicker;
        if (!lesson) block *= 0.8F;
        colors.set(block, block * ((block * 0.6F + 0.4F) * 0.6F + 0.4F), block * (block * block * 0.6F + 0.4F));
        if (lesson) {
            // Remove the dimension's ambient floor; Shadowsight restores visibility explicitly.
            float light = pixelX / 15F;
            light = light / (4F - 3F * light);
            colors.set(light, light, light);
            var player = net.minecraft.client.Minecraft.getInstance().player;
            var sight = player == null ? null : player.getEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
            if (sight != null) {
                float strength = dev.agartha.vril.SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
                if (!sight.isInfiniteDuration()) strength *= Math.clamp((sight.getDuration() - partialTicks) / 30F, 0F, 1F);
                colors.lerp(new Vector3f(1F, 1F, 1F), strength);
            } else if (player != null && player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)) {
                colors.set(1F, 1F, 1F);
            }
            return;
        }
        Vector3f sky = new Vector3f(skyDarken, skyDarken, 1.0F).lerp(new Vector3f(1.0F, 1.0F, 1.0F), 0.35F);
        colors.add(sky.mul(skyLight * 0.12F));
        colors.lerp(new Vector3f(0.75F, 0.75F, 0.75F), 0.04F * 0.15F);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        boolean guardianVoid = DreamClient.darkGuardianWorld();
        if (!afterShaders(IrisSkyPipelines.shaderPackInUse(), level != null)) {
            // true: no sky for the Guardian's void; false: vanilla draws the End sky.
            return guardianVoid;
        }
        setupFog.run();
        if (camera.getFluidInCamera() == FogType.NONE) {
            Matrix4f modelView = new Matrix4f(modelViewMatrix);
            Matrix4f projection = new Matrix4f(projectionMatrix);
            AgarthaSkyboxRenderer.queueAfterShaders((shader, depth) -> draw(modelView, projection, guardianVoid, shader));
        }
        return true;
    }

    /** Vanilla draws the sky itself unless a shader pack would replace it. */
    static boolean afterShaders(boolean shaderPack, boolean inLevel) {
        return shaderPack && inLevel;
    }

    /** The colour the sky is multiplied by: the End sky as is, or nothing left for the Guardian's void. */
    static float skyBrightness(boolean guardianVoid) {
        return guardianVoid ? 0.0F : 1.0F;
    }

    private static void draw(Matrix4f modelView, Matrix4f projection, boolean guardianVoid, ShaderInstance shader) {
        if (boxBuffer == null) boxBuffer = buildBox();
        float brightness = skyBrightness(guardianVoid);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            RenderSystem.setShaderColor(brightness, brightness, brightness, 1.0F);
            RenderSystem.setShaderTexture(0, END_SKY);
            boxBuffer.bind();
            boxBuffer.drawWithShader(modelView, projection, shader);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
    }

    /** Vanilla's End sky box: six faces, the texture tiled 16 times across each. */
    private static VertexBuffer buildBox() {
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                Matrix4f rotation = switch (face) {
                    case 1 -> new Matrix4f().rotationX((float) Math.PI / 2);
                    case 2 -> new Matrix4f().rotationX(-(float) Math.PI / 2);
                    case 3 -> new Matrix4f().rotationX((float) Math.PI);
                    case 4 -> new Matrix4f().rotationZ((float) Math.PI / 2);
                    case 5 -> new Matrix4f().rotationZ(-(float) Math.PI / 2);
                    default -> new Matrix4f();
                };
                builder.addVertex(rotation, -BOX, -BOX, -BOX).setUv(0, 0).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, -BOX, -BOX, BOX).setUv(0, 16).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, BOX, -BOX, BOX).setUv(16, 16).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, BOX, -BOX, -BOX).setUv(16, 0).setColor(END_SKY_COLOR);
            }
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            try (MeshData mesh = builder.buildOrThrow()) {
                buffer.bind();
                buffer.upload(mesh);
            }
            VertexBuffer.unbind();
            return buffer;
        }
    }
}
