package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.SpellLevels;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Iris bypasses the vanilla lightmap when exposing night vision to shader packs. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisShadowsightMixin {
    @Inject(method = "getNightVision()F", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void agartha$shadowsight(CallbackInfoReturnable<Float> cir) {
        var player = Minecraft.getInstance().player;
        var sight = player == null ? null : player.getEffect(AgarthaMagic.SHADOWSIGHT);
        if (sight == null) return;
        float strength = SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
        if (DreamClient.hollowLessonWorld()) strength = Math.max(.25F, strength);
        if (!sight.isInfiniteDuration()) strength *= Math.clamp(sight.getDuration() / 30F, 0F, 1F);
        cir.setReturnValue(Math.max(cir.getReturnValueF(), strength));
    }
}
