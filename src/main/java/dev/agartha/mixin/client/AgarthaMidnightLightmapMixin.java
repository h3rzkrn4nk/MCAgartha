package dev.agartha.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply darkness at the final vanilla lightmap upload, using the shared world clock. */
@Mixin(Lightmap.class)
public abstract class AgarthaMidnightLightmapMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void agartha$midnight(LightmapRenderState state, CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (!state.needsUpdate || level == null) return;
        if (level.dimension().identifier().equals(Identifier.fromNamespaceAndPath("agartha", "agartha"))) {
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        float darkness = Math.clamp((time - 16000F) / 2000F, 0F, 1F)
                * Math.clamp((24000F - time) / 3000F, 0F, 1F);
        // Keep only a faint ambient contribution at midnight instead of absolute black.
        float retained = 1F - 0.83F * darkness;
        state.brightness *= retained;
        // Keep explicit vision effects, including Shadowsight, while dimming ambient light.
        var player = Minecraft.getInstance().player;
        boolean sight = player != null && player.hasEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
        if (!sight) state.ambientColor = new Vector3f(state.ambientColor).mul(retained)
                .max(new Vector3f(0.000001F));
        }
        boolean lesson = dev.agartha.client.dream.DreamClient.hollowLessonWorld();
        if (lesson) {
            state.skyFactor = 0F;
            state.blockFactor = 0F;
            state.brightness = 0F;
            state.ambientColor = new Vector3f(0.000001F);
            state.nightVisionEffectIntensity = 0F;
        }
        var player = Minecraft.getInstance().player;
        var effect = player == null ? null : player.getEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
        if (effect != null) {
            float strength = dev.agartha.vril.SpellLevels.shadowsightIntensity(effect.getAmplifier() + 1);
            if (lesson) strength = Math.max(.25F, strength);
            if (!effect.isInfiniteDuration()) strength *= Math.clamp(effect.getDuration() / 30F, 0F, 1F);
            // This is the last state before upload, after all extraction-time darkness hooks.
            state.ambientColor = new Vector3f(state.ambientColor).max(new Vector3f(strength));
            state.nightVisionColor = new Vector3f(1F);
            state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength);
            state.darknessEffectScale = 0F;
        }
    }
}
