package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.world.AgarthaTimeline;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The lightmap's sky brightness in Agartha: the timeline's visual/sky_light_factor (1 by day,
 * 0.02 at night) with vanilla's rain and thunder dimming, as 26.1's lightmap read it.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelSkyDarkenMixin {
    private static final ResourceLocation AGARTHA = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha");

    @Inject(method = "getSkyDarken(F)F", at = @At("HEAD"), cancellable = true)
    private void agartha$timelineSkyFactor(float partialTick, CallbackInfoReturnable<Float> callback) {
        ClientLevel level = (ClientLevel) (Object) this;
        if (!level.dimension().location().equals(AGARTHA)) return;
        float weather = (1.0F - level.getRainLevel(partialTick) * 5.0F / 16.0F)
                * (1.0F - level.getThunderLevel(partialTick) * 5.0F / 16.0F);
        callback.setReturnValue(AgarthaTimeline.skyLightFactor(level.getDayTime()) * weather);
    }
}
