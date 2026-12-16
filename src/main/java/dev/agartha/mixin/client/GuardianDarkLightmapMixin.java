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
        if (DreamClient.darkLessonWorld()) {
            // The lesson labyrinths are pitch black: only block light (Light) and night vision (Shadowsight) see.
            state.skyFactor = 0F;
            // Near zero rather than zero: the vanilla shader divides by it for the brightness curve.
            state.ambientColor = new Vector3f(0.000001F);
            // Block light stays at full strength, on the brightest curve whatever the brightness
            // option: in the Keeper's labyrinth Light is the only way to see. Unlit blocks stay black.
            state.brightness = 1F;
            if (DreamClient.hollowLessonWorld()) {
                state.blockFactor = 0F;
                state.brightness = 0F;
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
