package dev.agartha.mixin.client;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.SpellLevels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Shadowsight (Hollow): night vision that grows with the spell's level. Vanilla Night Vision is all
 * or nothing; this raises the lightmap's night-vision strength only as far as the effect's level
 * allows (a quarter at level 1, all of it at 10), and fades it out over the last second and a half.
 * Real Night Vision, if stronger, wins.
 */
@Mixin(LightTexture.class)
public abstract class ShadowsightLightmapMixin {
    @Shadow @Final private Minecraft minecraft;

    // Apply after each branch that assigns the lightmap's vision strength, even without Night Vision.
    @ModifyVariable(method = "updateLightTexture", at = @At("STORE"), index = 9, require = 3)
    private float agartha$shadowsight(float vanilla, float partialTicks) {
        var player = minecraft.player;
        if (player == null) return vanilla;
        var sight = player.getEffect(AgarthaMagic.SHADOWSIGHT);
        if (sight == null) return vanilla;
        float intensity = SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
        if (!sight.isInfiniteDuration()) {
            intensity *= Math.clamp((sight.getDuration() - partialTicks) / 30F, 0F, 1F);
        }
        // Applied once to the finished lightmap instead, avoiding vanilla normalization.
        return vanilla;
    }
}
