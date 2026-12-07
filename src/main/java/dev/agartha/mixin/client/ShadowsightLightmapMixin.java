package dev.agartha.mixin.client;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.SpellLevels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shadowsight (Hollow): night vision that grows with the spell's level. Vanilla Night Vision is all
 * or nothing; this raises the lightmap's night-vision strength only as far as the effect's level
 * allows (a quarter at level 1, all of it at 10), and fades it out over the last second and a half.
 * Real Night Vision, if stronger, wins.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class ShadowsightLightmapMixin {
    @Inject(method = "extract", at = @At("RETURN"))
    private void agartha$shadowsight(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
        if (!state.needsUpdate) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var sight = player.getEffect(AgarthaMagic.SHADOWSIGHT);
        if (sight == null) return;
        float intensity = SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
        if (!sight.isInfiniteDuration()) {
            intensity *= Math.clamp((sight.getDuration() - partialTicks) / 30F, 0F, 1F);
        }
        state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, intensity);
    }
}
