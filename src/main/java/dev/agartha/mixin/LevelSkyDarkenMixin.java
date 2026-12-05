package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.world.AgarthaTimeline;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Agartha's sky light follows its day/dusk timeline, as 26.1's gameplay/sky_light_level did:
 * full light until tick 10000, falling to 0 by 19000, back by 24000. The sun stays overhead
 * (the sky renderer draws it there), so vanilla's sun-angle darkening does not apply.
 * skyDarken drives sky light levels, mob spawning and isDay() on both sides.
 */
@Mixin(Level.class)
public abstract class LevelSkyDarkenMixin {
    private static final ResourceLocation AGARTHA = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha");

    @Shadow
    private int skyDarken;

    @Inject(method = "updateSkyBrightness", at = @At("TAIL"))
    private void agartha$timelineSkyDarken(CallbackInfo ci) {
        Level level = (Level) (Object) this;
        if (!level.dimension().location().equals(AGARTHA)) return;
        skyDarken = AgarthaTimeline.skyDarken(level.getDayTime(), level.getRainLevel(1.0F), level.getThunderLevel(1.0F));
    }
}
