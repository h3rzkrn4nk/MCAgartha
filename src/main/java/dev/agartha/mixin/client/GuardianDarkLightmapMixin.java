package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Guardian fight takes place in near darkness: sky and ambient light are almost off, and
 * the brightness option is ignored. Fire and the Guardian's glowing core stay the main lights.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class GuardianDarkLightmapMixin {
    @Inject(method = "extract", at = @At("RETURN"))
    private void agartha$darkGuardianWorld(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
        // Only freshly extracted values are dimmed; skipped frames keep the dimmed ones.
        if (!state.needsUpdate) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level != null && mc.level.dimension().identifier().equals(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha", "agartha"))) {
            float daylight = mc.gameRenderer.getMainCamera().attributeProbe().getValue(
                    net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, partialTicks);
            float darkness = Math.clamp((0.05F - daylight) / 0.03F, 0F, 1F);
            state.skyFactor *= 1F - darkness;
            state.ambientColor = new Vector3f(state.ambientColor).mul(1F - darkness)
                    .max(new Vector3f(0.000001F));
            state.brightness *= 1F - darkness;
        }
        if (DreamClient.darkLessonWorld()) {
            // The lesson labyrinths are pitch black: only block light (Light) and night vision (Shadowsight) see.
            state.skyFactor = 0F;
            state.ambientColor = new Vector3f(0F, 0F, 0F);
            state.brightness = 0F;
            state.blockFactor *= .15F;
            if (DreamClient.hollowLessonWorld()) {
                state.blockFactor = 0F;
                // Avoid the vanilla shader's zero-colour gamma division while remaining visually black.
                state.ambientColor = new Vector3f(0.000001F);
            }
            return;
        }
        if (!DreamClient.darkGuardianWorld()) return;
        state.skyFactor *= .12F;
        state.ambientColor = new Vector3f(state.ambientColor).mul(.15F);
        state.blockFactor *= .8F;
        state.brightness = 0F;
    }
}
